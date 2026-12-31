package com.revenuecat.purchases.common.offlineentitlements

import com.revenuecat.purchases.CustomerInfo
import com.revenuecat.purchases.InternalRevenueCatAPI
import com.revenuecat.purchases.PurchasesError
import com.revenuecat.purchases.PurchasesErrorCode
import com.revenuecat.purchases.Store
import com.revenuecat.purchases.common.AppConfig
import com.revenuecat.purchases.common.caching.DeviceCache
import com.revenuecat.purchases.common.debugLog
import com.revenuecat.purchases.common.diagnostics.DiagnosticsTracker
import com.revenuecat.purchases.common.errorLog
import com.revenuecat.purchases.common.warnLog
import com.revenuecat.purchases.strings.OfflineEntitlementsStrings
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

@OptIn(InternalRevenueCatAPI::class)
@Suppress("LongParameterList")
internal class OfflineEntitlementsManager(
    private val offlineCustomerInfoCalculator: OfflineCustomerInfoCalculator,
    private val deviceCache: DeviceCache,
    private val appConfig: AppConfig,
    private val diagnosticsTracker: DiagnosticsTracker?,
    private val productEntitlementMappingTopicProvider: ProductEntitlementMappingTopicProvider?,
    private val scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.IO),
) {
    private var cachedOfflineCustomerInfo: CustomerInfo? = null

    private val offlineCustomerInfoCallbackCache = mutableMapOf<String, List<OfflineCustomerInfoCallback>>()

    private val productEntitlementMappingUpdateLock = Any()
    private var productEntitlementMappingUpdateJob: Job? = null
    private var isClosed = false

    // For offline CustomerInfo, originalAppUserId always matches the requesting app user ID.
    @Synchronized
    fun getOfflineCustomerInfo(appUserId: String): CustomerInfo? =
        cachedOfflineCustomerInfo?.takeIf { it.originalAppUserId == appUserId }

    // Identity changes reset unconditionally. Online responses only supersede the requesting user's offline info.
    @Synchronized
    fun resetOfflineCustomerInfoCache(appUserId: String?) {
        val cached = cachedOfflineCustomerInfo ?: return
        if (appUserId != null && cached.originalAppUserId != appUserId) return

        debugLog { OfflineEntitlementsStrings.RESETTING_OFFLINE_CUSTOMER_INFO_CACHE }
        cachedOfflineCustomerInfo = null
    }

    fun shouldCalculateOfflineCustomerInfoInGetCustomerInfoRequest(
        isServerError: Boolean,
        appUserId: String,
    ) = isServerError &&
        isOfflineEntitlementsEnabled &&
        deviceCache.getCachedCustomerInfo(appUserId) == null

    fun shouldCalculateOfflineCustomerInfoInPostReceipt(
        isServerError: Boolean,
    ) = isServerError && isOfflineEntitlementsEnabled

    fun calculateAndCacheOfflineCustomerInfo(
        appUserId: String,
        onSuccess: (CustomerInfo) -> Unit,
        onError: (PurchasesError) -> Unit,
    ) {
        if (!appConfig.enableOfflineEntitlements) {
            onError(
                PurchasesError(
                    PurchasesErrorCode.UnsupportedError,
                    OfflineEntitlementsStrings.OFFLINE_ENTITLEMENTS_NOT_ENABLED,
                ),
            )
            return
        }
        synchronized(this@OfflineEntitlementsManager) {
            val alreadyProcessing = offlineCustomerInfoCallbackCache.containsKey(appUserId)
            val callbacks = offlineCustomerInfoCallbackCache[appUserId] ?: emptyList()
            offlineCustomerInfoCallbackCache[appUserId] = callbacks + listOf(onSuccess to onError)
            if (alreadyProcessing) {
                debugLog { OfflineEntitlementsStrings.ALREADY_CALCULATING_OFFLINE_CUSTOMER_INFO.format(appUserId) }
                return
            }
        }
        val mappingUpdateJob = if (deviceCache.getProductEntitlementMapping() == null) {
            synchronized(productEntitlementMappingUpdateLock) { productEntitlementMappingUpdateJob }
        } else {
            null
        }
        if (mappingUpdateJob == null) {
            calculateAndCacheOfflineCustomerInfo(appUserId)
        } else {
            mappingUpdateJob.invokeOnCompletion {
                calculateAndCacheOfflineCustomerInfo(appUserId)
            }
        }
    }

    private fun calculateAndCacheOfflineCustomerInfo(appUserId: String) {
        offlineCustomerInfoCalculator.computeOfflineCustomerInfo(
            appUserId,
            onSuccess = { customerInfo ->
                synchronized(this@OfflineEntitlementsManager) {
                    if (deviceCache.getCachedAppUserID() == appUserId) {
                        warnLog { OfflineEntitlementsStrings.USING_OFFLINE_ENTITLEMENTS_CUSTOMER_INFO }
                        diagnosticsTracker?.trackEnteredOfflineEntitlementsMode()
                        cachedOfflineCustomerInfo = customerInfo
                        deviceCache.clearCustomerInfoCache(appUserId)
                    }
                    val callbacks = offlineCustomerInfoCallbackCache.remove(appUserId)
                    callbacks?.forEach { (onSuccess, _) ->
                        onSuccess(customerInfo)
                    }
                }
            },
            onError = {
                synchronized(this@OfflineEntitlementsManager) {
                    val callbacks = offlineCustomerInfoCallbackCache.remove(appUserId)
                    callbacks?.forEach { (_, onError) ->
                        onError(it)
                    }
                }
            },
        )
    }

    fun updateProductEntitlementMappingCache(): Job? {
        if (!isOfflineEntitlementsEnabled) return null
        return productEntitlementMappingTopicProvider?.let { startProductEntitlementMappingUpdate(it) }
    }

    fun close() {
        synchronized(productEntitlementMappingUpdateLock) {
            isClosed = true
            productEntitlementMappingUpdateJob = null
        }
        scope.cancel()
    }

    private fun startProductEntitlementMappingUpdate(
        topicProvider: ProductEntitlementMappingTopicProvider,
    ): Job? {
        fun finishUpdate(updateJob: Job) =
            synchronized(productEntitlementMappingUpdateLock) {
                if (productEntitlementMappingUpdateJob === updateJob) {
                    productEntitlementMappingUpdateJob = null
                }
            }

        val updateJob = synchronized(productEntitlementMappingUpdateLock) {
            if (isClosed) {
                return@synchronized null
            }
            productEntitlementMappingUpdateJob?.let { return@synchronized it }

            scope.launch(start = CoroutineStart.LAZY) {
                val currentJob = coroutineContext[Job] ?: return@launch
                try {
                    updateMappingFromRemoteConfig(topicProvider, currentJob)
                } catch (error: CancellationException) {
                    throw error
                } catch (@Suppress("TooGenericExceptionCaught") error: Exception) {
                    errorLog { OfflineEntitlementsStrings.ERROR_UPDATING_PRODUCT_ENTITLEMENTS.format(error) }
                } finally {
                    finishUpdate(currentJob)
                }
            }.also {
                productEntitlementMappingUpdateJob = it
            }
        }
        updateJob?.start()
        return updateJob
    }

    private suspend fun updateMappingFromRemoteConfig(
        topicProvider: ProductEntitlementMappingTopicProvider,
        currentJob: Job,
    ) {
        // A generation change after the provider's read can invalidate the snapshot for all joined callers.
        repeat(2) {
            val snapshot = topicProvider.getProductEntitlementMapping()
            synchronized(productEntitlementMappingUpdateLock) {
                val isCurrentJob = !isClosed && !currentJob.isCancelled &&
                    productEntitlementMappingUpdateJob === currentJob
                if (!isCurrentJob || snapshot == null) return
                if (!topicProvider.isCurrent(snapshot)) return@repeat

                deviceCache.cacheProductEntitlementMapping(snapshot.mapping)
            }
            debugLog { OfflineEntitlementsStrings.SUCCESSFULLY_UPDATED_PRODUCT_ENTITLEMENTS }
            return
        }
    }

    // We disable offline entitlements in observer mode (finishTransactions = false) since it doesn't
    // provide any value and simplifies operations in that mode. Also on test store, since we don't have a store
    // to store purchases in the client.
    private val isOfflineEntitlementsEnabled: Boolean
        get() = appConfig.finishTransactions &&
            appConfig.enableOfflineEntitlements &&
            !appConfig.customEntitlementComputation &&
            appConfig.store != Store.TEST_STORE
}

private typealias OfflineCustomerInfoCallback = Pair<(CustomerInfo) -> Unit, (PurchasesError) -> Unit>
