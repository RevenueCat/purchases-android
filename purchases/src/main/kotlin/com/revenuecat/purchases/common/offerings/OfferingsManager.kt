package com.revenuecat.purchases.common.offerings

import android.os.Handler
import android.os.Looper
import com.revenuecat.purchases.InternalRevenueCatAPI
import com.revenuecat.purchases.Offerings
import com.revenuecat.purchases.Package
import com.revenuecat.purchases.PackagePurchaseReference
import com.revenuecat.purchases.PurchasesError
import com.revenuecat.purchases.PurchasesErrorCode
import com.revenuecat.purchases.common.Backend
import com.revenuecat.purchases.common.DateProvider
import com.revenuecat.purchases.common.DefaultDateProvider
import com.revenuecat.purchases.common.Dispatcher
import com.revenuecat.purchases.common.GetOfferingsErrorHandlingBehavior
import com.revenuecat.purchases.common.HTTPResponseOriginalSource
import com.revenuecat.purchases.common.LogIntent
import com.revenuecat.purchases.common.between
import com.revenuecat.purchases.common.diagnostics.DiagnosticsTracker
import com.revenuecat.purchases.common.log
import com.revenuecat.purchases.common.warnLog
import com.revenuecat.purchases.common.workflows.WorkflowManager
import com.revenuecat.purchases.common.workflows.WorkflowMappingCheck
import com.revenuecat.purchases.paywalls.OfferingFontPreDownloader
import com.revenuecat.purchases.strings.OfferingStrings
import com.revenuecat.purchases.utils.OfferingImagePreDownloader
import com.revenuecat.purchases.utils.OfferingWebViewPrewarmer
import com.revenuecat.purchases.utils.prewarmTargetOfferings
import org.json.JSONObject
import java.util.Date
import kotlin.time.Duration

@OptIn(InternalRevenueCatAPI::class)
@Suppress("LongParameterList", "TooManyFunctions")
internal class OfferingsManager(
    private val offeringsCache: OfferingsCache,
    private val backend: Backend,
    private val offeringsFactory: OfferingsFactory,
    private val offeringImagePreDownloader: OfferingImagePreDownloader,
    private val diagnosticsTrackerIfEnabled: DiagnosticsTracker?,
    private val offeringFontPreDownloader: OfferingFontPreDownloader,
    private val offeringWebViewPrewarmer: OfferingWebViewPrewarmer,
    private val dispatcher: Dispatcher,
    private val uiPreviewMode: Boolean = false,
    private val dateProvider: DateProvider = DefaultDateProvider(),
    // This is nullable due to: https://github.com/RevenueCat/purchases-flutter/issues/408
    private val mainHandler: Handler? = Handler(Looper.getMainLooper()),
    private val workflowManager: WorkflowManager,
) {

    private val emptyOfferings: Offerings = Offerings(current = null, all = emptyMap())

    private data class WorkflowCheckKey(val epoch: Int, val offeringIds: Set<String>)

    // Guarded by offeringsCache so readers see the check and its offerings together.
    private val pendingWorkflowChecks = mutableMapOf<WorkflowCheckKey, MutableList<(WorkflowMappingCheck) -> Unit>>()

    val cachedCurrentOfferingIdentifier: String?
        get() = offeringsCache.cachedOfferings?.current?.identifier

    val cachedOfferings: Offerings?
        get() = offeringsCache.cachedOfferings

    fun getOfferings(
        appUserID: String,
        appInBackground: Boolean,
        onError: ((PurchasesError) -> Unit)? = null,
        onSuccess: ((Offerings) -> Unit)? = null,
        fetchCurrent: Boolean = false,
    ) {
        getOfferingsInternal(
            appUserID = appUserID,
            appInBackground = appInBackground,
            fetchCurrent = fetchCurrent,
            waitForCachedPaywallConfig = true,
            onError = onError,
            onSuccess = onSuccess,
        )
    }

    private fun getOfferingsInternal(
        appUserID: String,
        appInBackground: Boolean,
        fetchCurrent: Boolean,
        waitForCachedPaywallConfig: Boolean,
        onError: ((PurchasesError) -> Unit)?,
        onSuccess: ((Offerings) -> Unit)?,
    ) {
        if (uiPreviewMode) {
            dispatch { onSuccess?.invoke(emptyOfferings) }
            return
        }
        trackGetOfferingsStartedIfNeeded()
        val startTime = dateProvider.now
        val (onErrorTracked, onSuccessTracked) = createTrackedOfferingsCallbacks(startTime, onError, onSuccess)
        // A cached response must only join checks for the user it was cached for.
        val (cachedOfferings, cachedEpoch) = synchronized(offeringsCache) {
            offeringsCache.cachedOfferings to offeringsCache.epoch
        }

        when {
            fetchCurrent -> fetchOfferingsFromNetwork(
                appUserID,
                appInBackground,
                DiagnosticsTracker.CacheStatus.NOT_CHECKED,
                onErrorTracked,
                onSuccessTracked,
            )
            cachedOfferings == null -> fetchOfferingsFromNetwork(
                appUserID,
                appInBackground,
                DiagnosticsTracker.CacheStatus.NOT_FOUND,
                onErrorTracked,
                onSuccessTracked,
            )
            else -> vendCachedOfferingsAndMaybeRefresh(
                appUserID,
                appInBackground,
                cachedOfferings,
                cachedEpoch,
                startTime,
                onSuccess,
                waitForPaywallConfig = waitForCachedPaywallConfig,
            )
        }
    }

    fun getPackagesForPurchase(
        appUserID: String,
        appInBackground: Boolean,
        packageReference: PackagePurchaseReference,
        addOnPackageReferences: List<PackagePurchaseReference>,
        onError: (PurchasesError) -> Unit,
        onSuccess: (Package, List<Package>) -> Unit,
    ) {
        getOfferingsInternal(
            appUserID = appUserID,
            appInBackground = appInBackground,
            fetchCurrent = false,
            waitForCachedPaywallConfig = false,
            onError = onError,
        ) { offerings ->
            val main = offerings[packageReference.offeringIdentifier]?.availablePackages?.firstOrNull {
                it.identifier.equals(packageReference.packageIdentifier, ignoreCase = true)
            }
            if (main == null) {
                onError(
                    PurchasesError(
                        PurchasesErrorCode.ProductNotAvailableForPurchaseError,
                        "Couldn't find product for package ${packageReference.packageIdentifier}",
                    ),
                )
            } else {
                val addOnPackages = try {
                    addOnPackageReferences.map { resolveAddOnPackage(offerings, it) }
                } catch (error: IllegalArgumentException) {
                    onError(PurchasesError(PurchasesErrorCode.PurchaseInvalidError, error.message))
                    return@getOfferingsInternal
                }
                onSuccess(main, addOnPackages)
            }
        }
    }

    private fun resolveAddOnPackage(offerings: Offerings, reference: PackagePurchaseReference): Package {
        val offering = offerings[reference.offeringIdentifier]
            ?: throw IllegalArgumentException(
                "Could not find offering with identifier ${reference.offeringIdentifier} " +
                    "for add-on package ${reference.packageIdentifier}",
            )
        return offering.availablePackages.firstOrNull { it.identifier == reference.packageIdentifier }
            ?: throw IllegalArgumentException(
                "Could not find package with identifier ${reference.packageIdentifier}" +
                    " in offering with identifier ${reference.offeringIdentifier}",
            )
    }

    private fun createTrackedOfferingsCallbacks(
        startTime: Date,
        onError: ((PurchasesError) -> Unit)?,
        onSuccess: ((Offerings) -> Unit)?,
    ): Pair<
        (PurchasesError, DiagnosticsTracker.CacheStatus) -> Unit,
        (OfferingsResultData, DiagnosticsTracker.CacheStatus) -> Unit,
        > {
        val onErrorWithTracking: (PurchasesError, DiagnosticsTracker.CacheStatus) -> Unit = { error, cacheStatus ->
            trackGetOfferingsResultIfNeeded(startTime, cacheStatus, error, null, null)
            onError?.invoke(error)
        }
        val onSuccessWithTracking: (
            OfferingsResultData,
            DiagnosticsTracker.CacheStatus,
        ) -> Unit = { result, cacheStatus ->
            trackGetOfferingsResultIfNeeded(
                startTime,
                cacheStatus,
                null,
                result.requestedProductIds,
                result.notFoundProductIds,
            )
            onSuccess?.invoke(result.offerings)
        }
        return Pair(onErrorWithTracking, onSuccessWithTracking)
    }

    private fun fetchOfferingsFromNetwork(
        appUserID: String,
        appInBackground: Boolean,
        cacheStatus: DiagnosticsTracker.CacheStatus,
        onErrorTracked: (PurchasesError, DiagnosticsTracker.CacheStatus) -> Unit,
        onSuccessTracked: (OfferingsResultData, DiagnosticsTracker.CacheStatus) -> Unit,
    ) {
        log(LogIntent.DEBUG) {
            when (cacheStatus) {
                DiagnosticsTracker.CacheStatus.NOT_CHECKED -> OfferingStrings.FORCE_OFFERINGS_FETCHING_NETWORK
                DiagnosticsTracker.CacheStatus.NOT_FOUND -> OfferingStrings.NO_CACHED_OFFERINGS_FETCHING_NETWORK
                else -> throw IllegalArgumentException("Unexpected cache status for fetch: $cacheStatus")
            }
        }
        fetchAndCacheOfferings(
            appUserID,
            appInBackground,
            { onErrorTracked(it, cacheStatus) },
            { onSuccessTracked(it, cacheStatus) },
        )
    }

    private fun vendCachedOfferingsAndMaybeRefresh(
        appUserID: String,
        appInBackground: Boolean,
        cachedOfferings: Offerings,
        cachedEpoch: Int,
        startTime: Date,
        onSuccess: ((Offerings) -> Unit)?,
        waitForPaywallConfig: Boolean,
    ) {
        log(LogIntent.DEBUG) { OfferingStrings.VENDING_OFFERINGS_CACHE }
        val isCacheStale = offeringsCache.isOfferingsCacheStale(appInBackground)
        trackGetOfferingsResultIfNeeded(
            startTime,
            if (isCacheStale) DiagnosticsTracker.CacheStatus.STALE else DiagnosticsTracker.CacheStatus.VALID,
            null,
            null,
            null,
        )
        val onComplete = { dispatch { onSuccess?.invoke(cachedOfferings) } }
        if (waitForPaywallConfig) {
            deliverWhenReady(cachedOfferings, fresh = false, appInBackground, cachedEpoch, onComplete = onComplete)
        } else {
            onComplete()
        }
        if (isCacheStale) {
            log(LogIntent.DEBUG) {
                if (appInBackground) {
                    OfferingStrings.OFFERINGS_STALE_UPDATING_IN_BACKGROUND
                } else {
                    OfferingStrings.OFFERINGS_STALE_UPDATING_IN_FOREGROUND
                }
            }
            fetchAndCacheOfferings(appUserID, appInBackground)
        }
    }

    fun clearInMemoryOfferingsCache() {
        offeringsCache.clearInMemoryOfferingsCache()
    }

    fun onAppForeground(appUserID: String) {
        if (uiPreviewMode) return
        if (offeringsCache.isOfferingsCacheStale(appInBackground = false)) {
            log(LogIntent.DEBUG) { OfferingStrings.OFFERINGS_STALE_UPDATING_IN_FOREGROUND }
            fetchAndCacheOfferings(appUserID, appInBackground = false)
        }
    }

    fun fetchAndCacheOfferings(
        appUserID: String,
        appInBackground: Boolean,
        onError: ((PurchasesError) -> Unit)? = null,
        onSuccess: ((OfferingsResultData) -> Unit)? = null,
    ) {
        if (uiPreviewMode) {
            dispatch { onSuccess?.invoke(OfferingsResultData(emptyOfferings, emptySet(), emptySet())) }
            return
        }
        log(LogIntent.RC_SUCCESS) { OfferingStrings.OFFERINGS_START_UPDATE_FROM_NETWORK }
        // A response that arrives after an identity change still reaches its callers, but isn't cached.
        val requestEpoch = offeringsCache.epoch
        backend.getOfferings(
            appUserID,
            appInBackground,
            { body, originalDataSource, responsePayload ->
                createAndCacheOfferings(
                    offeringsJSON = body,
                    originalDataSource = originalDataSource,
                    responsePayloadToCache = responsePayload,
                    appInBackground = appInBackground,
                    requestEpoch,
                    onError,
                    onSuccess,
                )
            },
            { backendError, errorBehavior ->
                when (errorBehavior) {
                    GetOfferingsErrorHandlingBehavior.SHOULD_FALLBACK_TO_CACHED_OFFERINGS -> {
                        val cachedOfferingsResponse = offeringsCache.cachedOfferingsResponse
                        if (cachedOfferingsResponse == null) {
                            handleErrorFetchingOfferings(backendError, onError)
                        } else {
                            warnLog { OfferingStrings.ERROR_FETCHING_OFFERINGS_USING_DISK_CACHE }
                            createAndCacheOfferings(
                                offeringsJSON = cachedOfferingsResponse,
                                // Unknown: the source of the response that originally populated the
                                // disk cache is not persisted.
                                originalDataSource = null,
                                responsePayloadToCache = null,
                                appInBackground = appInBackground,
                                requestEpoch,
                                onError,
                                onSuccess,
                            )
                        }
                    }
                    GetOfferingsErrorHandlingBehavior.SHOULD_NOT_FALLBACK -> {
                        handleErrorFetchingOfferings(backendError, onError)
                    }
                }
            },
        )
    }

    private fun createAndCacheOfferings(
        offeringsJSON: JSONObject,
        originalDataSource: HTTPResponseOriginalSource?,
        /** Null when this parse came from the disk cache; see [OfferingsCache.cacheOfferings]. */
        responsePayloadToCache: String?,
        appInBackground: Boolean,
        requestEpoch: Int,
        onError: ((PurchasesError) -> Unit)? = null,
        onSuccess: ((OfferingsResultData) -> Unit)? = null,
    ) {
        val loadedFromDiskCache = responsePayloadToCache == null
        offeringsFactory.createOfferings(
            offeringsJSON,
            originalDataSource,
            loadedFromDiskCache,
            onError = { error ->
                handleErrorFetchingOfferings(error, onError)
            },
            onSuccess = { offeringsResultData ->
                val current = offeringsResultData.offerings.current
                current?.let(offeringImagePreDownloader::preDownloadOfferingImages)
                offeringFontPreDownloader.preDownloadOfferingFontsIfNeeded(offeringsResultData.offerings)
                deliverWhenReady(
                    offeringsResultData.offerings,
                    fresh = !loadedFromDiskCache,
                    appInBackground,
                    requestEpoch,
                    cache = {
                        offeringsCache.cacheOfferings(
                            offeringsResultData.offerings,
                            responsePayloadToCache,
                            requestEpoch,
                        )
                    },
                ) {
                    dispatch { onSuccess?.invoke(offeringsResultData) }
                }
                // Enqueued, not just written last: dispatch() only posts the callback, so running this
                // inline would hold the backend response thread for a component-tree decode per target.
                dispatcher.enqueue({
                    val prewarmTargets = offeringsResultData.offerings.prewarmTargetOfferings()
                    prewarmTargets.filterNot { it.identifier == current?.identifier }
                        .forEach(offeringImagePreDownloader::preDownloadOfferingImages)
                    offeringWebViewPrewarmer.prewarmWebViews(prewarmTargets)
                })
            },
        )
    }

    private fun deliverWhenReady(
        offerings: Offerings,
        fresh: Boolean,
        appInBackground: Boolean,
        requestEpoch: Int,
        cache: () -> Unit = {},
        onComplete: () -> Unit,
    ) {
        val expectedIds = offerings.prewarmTargetOfferings()
            .filter { it.hasPaywallComponents && it.paywall == null && it.paywallComponents == null }
            .mapTo(mutableSetOf()) { it.identifier }
        if (expectedIds.isEmpty()) {
            cache()
            workflowManager.onPaywallConfigReady(onComplete)
            return
        }

        val key = WorkflowCheckKey(requestEpoch, expectedIds)
        val isSameUser = { offeringsCache.epoch == requestEpoch }
        val onJoinedCheck: (WorkflowMappingCheck) -> Unit = { result ->
            // The first sync can commit before its UI config is warm. Keep the original check's decision.
            if (!fresh && result == WorkflowMappingCheck.InitialSync && isSameUser()) {
                workflowManager.onPaywallConfigReady(onComplete)
            } else {
                onComplete()
            }
        }

        synchronized(offeringsCache) {
            val pending = pendingWorkflowChecks[key]
            if (pending != null) {
                pending.add(onJoinedCheck)
            } else if (fresh) {
                pendingWorkflowChecks[key] = mutableListOf()
            }
            cache()
            if (pending != null) return
        }

        workflowManager.onWorkflowOfferingsReady(
            expectedIds,
            fresh,
            appInBackground,
            isSameUser = isSameUser,
        ) { result ->
            if (fresh) {
                val callbacks = synchronized(offeringsCache) { pendingWorkflowChecks.remove(key).orEmpty() }
                callbacks.forEach { it(result) }
            }
            onComplete()
        }
    }

    private fun handleErrorFetchingOfferings(
        error: PurchasesError,
        onError: ((PurchasesError) -> Unit)?,
    ) {
        val errorCausedByPurchases = setOf(
            PurchasesErrorCode.ConfigurationError,
            PurchasesErrorCode.UnexpectedBackendResponseError,
        )
            .contains(error.code)

        log(if (errorCausedByPurchases) LogIntent.RC_ERROR else LogIntent.GOOGLE_ERROR) {
            OfferingStrings.FETCHING_OFFERINGS_ERROR.format(error)
        }

        offeringsCache.forceCacheStale()
        dispatch {
            onError?.invoke(error)
        }
    }

    private fun dispatch(action: () -> Unit) {
        if (Thread.currentThread() != Looper.getMainLooper().thread) {
            val handler = mainHandler ?: Handler(Looper.getMainLooper())
            handler.post(action)
        } else {
            action()
        }
    }

    private fun trackGetOfferingsStartedIfNeeded() {
        diagnosticsTrackerIfEnabled?.trackGetOfferingsStarted()
    }

    private fun trackGetOfferingsResultIfNeeded(
        startTime: Date,
        cacheStatus: DiagnosticsTracker.CacheStatus,
        error: PurchasesError?,
        requestedProductIds: Set<String>?,
        notFoundProductIds: Set<String>?,
    ) {
        if (diagnosticsTrackerIfEnabled == null) return
        val responseTime = Duration.between(startTime, dateProvider.now)
        diagnosticsTrackerIfEnabled.trackGetOfferingsResult(
            requestedProductIds = requestedProductIds,
            notFoundProductIds = notFoundProductIds,
            errorMessage = error?.message,
            errorCode = error?.code?.code,
            // WIP Add verification result property once we expose verification result in Offerings object
            verificationResult = null,
            cacheStatus = cacheStatus,
            responseTime = responseTime,
        )
    }
}
