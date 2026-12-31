package com.revenuecat.purchases.common.offlineentitlements

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.revenuecat.purchases.CustomerInfo
import com.revenuecat.purchases.PurchasesError
import com.revenuecat.purchases.PurchasesErrorCode
import com.revenuecat.purchases.Store
import com.revenuecat.purchases.common.AppConfig
import com.revenuecat.purchases.common.caching.DeviceCache
import com.revenuecat.purchases.common.diagnostics.DiagnosticsTracker
import com.revenuecat.purchases.common.remoteconfig.RemoteConfigManager
import com.revenuecat.purchases.common.remoteconfig.RemoteConfigTopic
import io.mockk.Runs
import io.mockk.clearMocks
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.invoke
import io.mockk.just
import io.mockk.mockk
import io.mockk.slot
import io.mockk.verify
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.api.Assertions.fail
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(manifest = Config.NONE)
@OptIn(ExperimentalCoroutinesApi::class)
class OfflineEntitlementsManagerTest {

    private val appUserID = "test-app-user-id"

    private lateinit var deviceCache: DeviceCache
    private lateinit var offlineEntitlementsCalculator: OfflineCustomerInfoCalculator
    private lateinit var appConfig: AppConfig
    private lateinit var diagnosticsTracker: DiagnosticsTracker

    private lateinit var offlineEntitlementsManager: OfflineEntitlementsManager

    @Before
    fun setUp() {
        deviceCache = mockk()
        offlineEntitlementsCalculator = mockk()
        appConfig = mockk()
        diagnosticsTracker = mockk<DiagnosticsTracker>().apply {
            every { trackEnteredOfflineEntitlementsMode() } just Runs
        }

        every {
            deviceCache.getCachedAppUserID()
        } returns appUserID
        every {
            deviceCache.clearCustomerInfoCache(appUserID)
        } just Runs
        every { deviceCache.getProductEntitlementMapping() } returns null
        every {
            appConfig.finishTransactions
        } returns true
        every {
            appConfig.customEntitlementComputation
        } returns false
        every {
            appConfig.enableOfflineEntitlements
        } returns true
        every {
            appConfig.store
        } returns Store.PLAY_STORE

        offlineEntitlementsManager = OfflineEntitlementsManager(
            offlineEntitlementsCalculator,
            deviceCache,
            appConfig,
            diagnosticsTracker,
            productEntitlementMappingTopicProvider = null,
        )
    }

    // region shouldCalculateOfflineCustomerInfoInGetCustomerInfoRequest

    @Test
    fun `shouldCalculateOfflineCustomerInfoInGetCustomerInfoRequest returns true if server error and cached customer info is null`() {
        every { deviceCache.getCachedCustomerInfo(appUserID) } returns null
        val isServerError = true
        val result = offlineEntitlementsManager.shouldCalculateOfflineCustomerInfoInGetCustomerInfoRequest(
            isServerError,
            appUserID
        )
        assertThat(result).isTrue
    }

    @Test
    fun `shouldCalculateOfflineCustomerInfoInGetCustomerInfoRequest returns false if not finishing transactions`() {
        every { appConfig.finishTransactions } returns false
        every { deviceCache.getCachedCustomerInfo(appUserID) } returns null
        val isServerError = true
        val result = offlineEntitlementsManager.shouldCalculateOfflineCustomerInfoInGetCustomerInfoRequest(
            isServerError,
            appUserID
        )
        assertThat(result).isFalse
    }

    @Test
    fun `shouldCalculateOfflineCustomerInfoInGetCustomerInfoRequest returns false if offline entitlements disabled`() {
        every { appConfig.enableOfflineEntitlements } returns false
        every { deviceCache.getCachedCustomerInfo(appUserID) } returns null
        val isServerError = true
        val result = offlineEntitlementsManager.shouldCalculateOfflineCustomerInfoInGetCustomerInfoRequest(
            isServerError,
            appUserID
        )
        assertThat(result).isFalse
    }

    @Test
    fun `shouldCalculateOfflineCustomerInfoInGetCustomerInfoRequest returns false if server error and cached customer info is not null`() {
        every { deviceCache.getCachedCustomerInfo(appUserID) } returns mockk()
        val isServerError = true
        val result = offlineEntitlementsManager.shouldCalculateOfflineCustomerInfoInGetCustomerInfoRequest(
            isServerError,
            appUserID
        )
        assertThat(result).isFalse
    }

    @Test
    fun `shouldCalculateOfflineCustomerInfoInGetCustomerInfoRequest returns false if not server error and cached customer info is null`() {
        every { deviceCache.getCachedCustomerInfo(appUserID) } returns null
        val isServerError = false
        val result = offlineEntitlementsManager.shouldCalculateOfflineCustomerInfoInGetCustomerInfoRequest(
            isServerError,
            appUserID
        )
        assertThat(result).isFalse
    }

    @Test
    fun `shouldCalculateOfflineCustomerInfoInGetCustomerInfoRequest returns false if not server error and cached customer info is not null`() {
        every { deviceCache.getCachedCustomerInfo(appUserID) } returns mockk()
        val isServerError = false
        val result = offlineEntitlementsManager.shouldCalculateOfflineCustomerInfoInGetCustomerInfoRequest(
            isServerError,
            appUserID
        )
        assertThat(result).isFalse
    }

    @Test
    fun `shouldCalculateOfflineCustomerInfoInGetCustomerInfoRequest returns false if custom entitlement computation`() {
        every { deviceCache.getCachedCustomerInfo(appUserID) } returns null
        every { appConfig.customEntitlementComputation } returns true
        val isServerError = true
        val result = offlineEntitlementsManager.shouldCalculateOfflineCustomerInfoInGetCustomerInfoRequest(
            isServerError,
            appUserID
        )
        assertThat(result).isFalse
    }

    // endregion

    // region shouldCalculateOfflineCustomerInfoInPostReceipt

    @Test
    fun `shouldCalculateOfflineCustomerInfoInPostReceipt returns true if server error `() {
        val isServerError = true
        assertThat(offlineEntitlementsManager.shouldCalculateOfflineCustomerInfoInPostReceipt(isServerError)).isTrue
    }

    @Test
    fun `shouldCalculateOfflineCustomerInfoInPostReceipt returns true if server error but not finishing transactions`() {
        val isServerError = true
        every { appConfig.finishTransactions } returns false
        assertThat(offlineEntitlementsManager.shouldCalculateOfflineCustomerInfoInPostReceipt(isServerError)).isFalse
    }

    @Test
    fun `shouldCalculateOfflineCustomerInfoInPostReceipt returns false if offline entitlements disabled`() {
        val isServerError = true
        every { appConfig.enableOfflineEntitlements } returns false
        assertThat(offlineEntitlementsManager.shouldCalculateOfflineCustomerInfoInPostReceipt(isServerError)).isFalse
    }

    @Test
    fun `shouldCalculateOfflineCustomerInfoInPostReceipt returns false if not server error`() {
        val isServerError = false
        assertThat(offlineEntitlementsManager.shouldCalculateOfflineCustomerInfoInPostReceipt(isServerError)).isFalse
    }

    @Test
    fun `shouldCalculateOfflineCustomerInfoInPostReceipt returns false if custom entitlements computation mode`() {
        every { appConfig.customEntitlementComputation } returns true
        val isServerError = true
        assertThat(offlineEntitlementsManager.shouldCalculateOfflineCustomerInfoInPostReceipt(isServerError)).isFalse
    }

    @Test
    fun `shouldCalculateOfflineCustomerInfoInPostReceipt returns false if using test store`() {
        every { appConfig.store } returns Store.TEST_STORE
        val isServerError = true
        assertThat(offlineEntitlementsManager.shouldCalculateOfflineCustomerInfoInPostReceipt(isServerError)).isFalse
    }

    // endregion

    // region resetOfflineCustomerInfoCache

    @Test
    fun `resetOfflineCustomerInfoCache does nothing if offline customer info is null`() {
        assertThat(offlineEntitlementsManager.getOfflineCustomerInfo(appUserID)).isNull()
        offlineEntitlementsManager.resetOfflineCustomerInfoCache(appUserId = null)
        assertThat(offlineEntitlementsManager.getOfflineCustomerInfo(appUserID)).isNull()
    }

    @Test
    fun `resetOfflineCustomerInfoCache changes offline customer info cache to null`() {
        val customerInfo = mockk<CustomerInfo> { every { originalAppUserId } returns appUserID }
        mockCalculateOfflineEntitlements(successCustomerInfo = customerInfo)
        offlineEntitlementsManager.calculateAndCacheOfflineCustomerInfo(
            appUserID,
            onSuccess = {},
            onError = { fail("Should succeed") })
        assertThat(offlineEntitlementsManager.getOfflineCustomerInfo(appUserID)).isEqualTo(customerInfo)
        offlineEntitlementsManager.resetOfflineCustomerInfoCache(appUserId = null)
        assertThat(offlineEntitlementsManager.getOfflineCustomerInfo(appUserID)).isNull()
    }

    @Test
    fun `only an online response for the cached user clears offline customer info`() {
        val info = mockk<CustomerInfo> { every { originalAppUserId } returns appUserID }
        mockCalculateOfflineEntitlements(successCustomerInfo = info)
        offlineEntitlementsManager.calculateAndCacheOfflineCustomerInfo(appUserID, {}, { fail("Should succeed") })

        offlineEntitlementsManager.resetOfflineCustomerInfoCache("previous-user")
        assertThat(offlineEntitlementsManager.getOfflineCustomerInfo(appUserID)).isSameAs(info)

        offlineEntitlementsManager.resetOfflineCustomerInfoCache(appUserID)
        assertThat(offlineEntitlementsManager.getOfflineCustomerInfo(appUserID)).isNull()
    }

    // endregion

    // region calculateAndCacheOfflineCustomerInfo

    @Test
    fun `calculateAndCacheOfflineCustomerInfo does nothing if offline entitlements disabled`() {
        every { appConfig.enableOfflineEntitlements } returns false
        var receivedError: PurchasesError? = null
        offlineEntitlementsManager.calculateAndCacheOfflineCustomerInfo(
            appUserID,
            onSuccess = { fail("Should error") },
            onError = { receivedError = it }
        )
        verify(exactly = 0) { offlineEntitlementsCalculator.computeOfflineCustomerInfo(
            appUserID = any(),
            onSuccess = any(),
            onError = any()
        ) }
        assertThat(receivedError?.code).isEqualTo(PurchasesErrorCode.UnsupportedError)
    }

    @Test
    fun `calculateAndCacheOfflineCustomerInfo returns customer info on success callback`() {
        val customerInfo = mockk<CustomerInfo>()
        mockCalculateOfflineEntitlements(successCustomerInfo = customerInfo)
        var customerInfoFromCallback: CustomerInfo? = null
        offlineEntitlementsManager.calculateAndCacheOfflineCustomerInfo(
            appUserID,
            onSuccess = { customerInfoFromCallback = it },
            onError = { fail("Should succeed") }
        )
        assertThat(customerInfoFromCallback).isEqualTo(customerInfo)
    }

    @Test
    fun `calculateAndCacheOfflineCustomerInfo waits for product entitlement mapping update`() = runTest {
        val topicProvider = mockk<ProductEntitlementMappingTopicProvider>()
        val remoteResult = CompletableDeferred<ProductEntitlementMappingSnapshot?>()
        val mapping = createProductEntitlementMapping()
        val managerScope = CoroutineScope(SupervisorJob() + StandardTestDispatcher(testScheduler))
        offlineEntitlementsManager = managerWithTopicProvider(topicProvider, managerScope)
        every { deviceCache.cacheProductEntitlementMapping(mapping) } just Runs
        coEvery { topicProvider.getProductEntitlementMapping() } coAnswers { remoteResult.await() }
        every { topicProvider.isCurrent(any()) } returns true
        every {
            offlineEntitlementsCalculator.computeOfflineCustomerInfo(appUserID, any(), any())
        } just Runs

        offlineEntitlementsManager.updateProductEntitlementMappingCache()
        testScheduler.runCurrent()
        offlineEntitlementsManager.calculateAndCacheOfflineCustomerInfo(appUserID, {}, {})

        verify(exactly = 0) { offlineEntitlementsCalculator.computeOfflineCustomerInfo(any(), any(), any()) }

        remoteResult.complete(ProductEntitlementMappingSnapshot(mapping, 0))
        testScheduler.advanceUntilIdle()

        verify(exactly = 1) { offlineEntitlementsCalculator.computeOfflineCustomerInfo(appUserID, any(), any()) }
    }

    @Test
    fun `calculateAndCacheOfflineCustomerInfo uses cached mapping without waiting for update`() = runTest {
        val topicProvider = mockk<ProductEntitlementMappingTopicProvider>()
        val remoteResult = CompletableDeferred<ProductEntitlementMappingSnapshot?>()
        val cachedMapping = createProductEntitlementMapping()
        val managerScope = CoroutineScope(SupervisorJob() + StandardTestDispatcher(testScheduler))
        offlineEntitlementsManager = managerWithTopicProvider(topicProvider, managerScope)
        every { deviceCache.getProductEntitlementMapping() } returns cachedMapping
        coEvery { topicProvider.getProductEntitlementMapping() } coAnswers { remoteResult.await() }
        every {
            offlineEntitlementsCalculator.computeOfflineCustomerInfo(appUserID, any(), any())
        } just Runs

        offlineEntitlementsManager.updateProductEntitlementMappingCache()
        testScheduler.runCurrent()
        offlineEntitlementsManager.calculateAndCacheOfflineCustomerInfo(appUserID, {}, {})

        verify(exactly = 1) { offlineEntitlementsCalculator.computeOfflineCustomerInfo(appUserID, any(), any()) }
        assertThat(remoteResult.isCompleted).isFalse()
        offlineEntitlementsManager.close()
    }

    @Test
    fun `calculateAndCacheOfflineCustomerInfo caches computed customer info on success`() {
        val customerInfo = mockk<CustomerInfo> { every { originalAppUserId } returns appUserID }
        mockCalculateOfflineEntitlements(successCustomerInfo = customerInfo)
        offlineEntitlementsManager.calculateAndCacheOfflineCustomerInfo(
            appUserID,
            onSuccess = {},
            onError = { fail("Should succeed") }
        )
        assertThat(offlineEntitlementsManager.getOfflineCustomerInfo(appUserID)).isEqualTo(customerInfo)
    }

    @Test
    fun `late offline result completes the original request without changing caches after user switch`() {
        val finish = slot<(CustomerInfo) -> Unit>()
        every {
            offlineEntitlementsCalculator.computeOfflineCustomerInfo(appUserID, capture(finish), any())
        } just Runs
        val otherUser = "other-user"
        every { deviceCache.clearCustomerInfoCache(otherUser) } just Runs
        var result: CustomerInfo? = null
        offlineEntitlementsManager.calculateAndCacheOfflineCustomerInfo(
            appUserID,
            onSuccess = { result = it },
            onError = { fail("Should succeed") },
        )

        every { deviceCache.getCachedAppUserID() } returns otherUser
        offlineEntitlementsManager.resetOfflineCustomerInfoCache(appUserId = null)
        val otherInfo = mockk<CustomerInfo> { every { originalAppUserId } returns otherUser }
        every {
            offlineEntitlementsCalculator.computeOfflineCustomerInfo(otherUser, captureLambda(), any())
        } answers { lambda<(CustomerInfo) -> Unit>().captured.invoke(otherInfo) }
        offlineEntitlementsManager.calculateAndCacheOfflineCustomerInfo(otherUser, {}, { fail("Should succeed") })
        assertThat(offlineEntitlementsManager.getOfflineCustomerInfo(otherUser)).isSameAs(otherInfo)

        // Ignore the cache clear from the new user's own offline calculation.
        clearMocks(deviceCache, answers = false)
        val info = mockk<CustomerInfo> { every { originalAppUserId } returns appUserID }
        finish.invoke(info)

        assertThat(result).isSameAs(info)
        assertThat(offlineEntitlementsManager.getOfflineCustomerInfo(otherUser)).isSameAs(otherInfo)
        assertThat(offlineEntitlementsManager.getOfflineCustomerInfo(appUserID)).isNull()
        verify(exactly = 0) { deviceCache.clearCustomerInfoCache(any()) }
    }

    @Test
    fun `offline result is hidden as soon as the user changes even before cache reset`() {
        val info = mockk<CustomerInfo> { every { originalAppUserId } returns appUserID }
        mockCalculateOfflineEntitlements(successCustomerInfo = info)
        offlineEntitlementsManager.calculateAndCacheOfflineCustomerInfo(appUserID, {}, { fail("Should succeed") })
        assertThat(offlineEntitlementsManager.getOfflineCustomerInfo(appUserID)).isSameAs(info)

        every { deviceCache.getCachedAppUserID() } returns "other-user"
        assertThat(offlineEntitlementsManager.getOfflineCustomerInfo("other-user")).isNull()
    }

    @Test
    fun `calculateAndCacheOfflineCustomerInfo clears customer info cache on success`() {
        val customerInfo = mockk<CustomerInfo>()
        mockCalculateOfflineEntitlements(successCustomerInfo = customerInfo)
        offlineEntitlementsManager.calculateAndCacheOfflineCustomerInfo(
            appUserID,
            onSuccess = {},
            onError = { fail("Should succeed") }
        )
        verify(exactly = 1) {
            deviceCache.clearCustomerInfoCache(appUserID)
        }
    }

    @Test
    fun `calculateAndCacheOfflineCustomerInfo only computes offline customer info one at a time and calls all success callbacks`() {
        val customerInfo = mockk<CustomerInfo>()
        val successCallbackSlot = slot<(CustomerInfo) -> Unit>()
        every {
            offlineEntitlementsCalculator.computeOfflineCustomerInfo(
                appUserID,
                onSuccess = capture(successCallbackSlot),
                onError = any()
            )
        } just Runs
        var callback1CustomerInfo: CustomerInfo? = null
        offlineEntitlementsManager.calculateAndCacheOfflineCustomerInfo(
            appUserID,
            onSuccess = { callback1CustomerInfo = it },
            onError = { fail("Should succeed") }
        )
        var callback2CustomerInfo: CustomerInfo? = null
        offlineEntitlementsManager.calculateAndCacheOfflineCustomerInfo(
            appUserID,
            onSuccess = { callback2CustomerInfo = it },
            onError = { fail("Should succeed") }
        )
        assertThat(callback1CustomerInfo).isNull()
        assertThat(callback2CustomerInfo).isNull()
        verify(exactly = 1) { offlineEntitlementsCalculator.computeOfflineCustomerInfo(any(), any(), any()) }
        successCallbackSlot.invoke(customerInfo)
        assertThat(callback1CustomerInfo).isEqualTo(customerInfo)
        assertThat(callback2CustomerInfo).isEqualTo(customerInfo)
        verify(exactly = 1) { offlineEntitlementsCalculator.computeOfflineCustomerInfo(any(), any(), any()) }
    }

    @Test
    fun `calculateAndCacheOfflineCustomerInfo does not cache computed customer info on error`() {
        mockCalculateOfflineEntitlements(error = PurchasesError(PurchasesErrorCode.UnknownError))
        offlineEntitlementsManager.calculateAndCacheOfflineCustomerInfo(
            appUserID,
            onSuccess = { fail("Should error") },
            onError = {}
        )
        assertThat(offlineEntitlementsManager.getOfflineCustomerInfo(appUserID)).isNull()
    }

    @Test
    fun `calculateAndCacheOfflineCustomerInfo does not clear customer info cache on error`() {
        mockCalculateOfflineEntitlements(error = PurchasesError(PurchasesErrorCode.UnknownError))
        offlineEntitlementsManager.calculateAndCacheOfflineCustomerInfo(
            appUserID,
            onSuccess = { fail("Should error") },
            onError = {}
        )
        verify(exactly = 0) {
            deviceCache.clearCustomerInfoCache(any())
        }
    }

    @Test
    fun `calculateAndCacheOfflineCustomerInfo returns error`() {
        val error = PurchasesError(PurchasesErrorCode.UnknownError)
        mockCalculateOfflineEntitlements(error = error)
        var receivedError: PurchasesError? = null
        offlineEntitlementsManager.calculateAndCacheOfflineCustomerInfo(
            appUserID,
            onSuccess = { fail("Should error") },
            onError = { receivedError = it }
        )
        assertThat(receivedError).isEqualTo(error)
    }

    @Test
    fun `calculateAndCacheOfflineCustomerInfo only computes offline customer info one at a time and calls all error callbacks`() {
        val error = PurchasesError(PurchasesErrorCode.UnknownError)
        val errorCallbackSlot = slot<(PurchasesError) -> Unit>()
        every {
            offlineEntitlementsCalculator.computeOfflineCustomerInfo(
                appUserID,
                onSuccess = any(),
                onError = capture(errorCallbackSlot)
            )
        } just Runs
        var callback1Error: PurchasesError? = null
        offlineEntitlementsManager.calculateAndCacheOfflineCustomerInfo(
            appUserID,
            onSuccess = { fail("Should error") },
            onError = { callback1Error = it }
        )
        var callback2Error: PurchasesError? = null
        offlineEntitlementsManager.calculateAndCacheOfflineCustomerInfo(
            appUserID,
            onSuccess = { fail("Should error") },
            onError = { callback2Error = it }
        )
        assertThat(callback1Error).isNull()
        assertThat(callback2Error).isNull()
        verify(exactly = 1) { offlineEntitlementsCalculator.computeOfflineCustomerInfo(any(), any(), any()) }
        errorCallbackSlot.invoke(error)
        assertThat(callback1Error).isEqualTo(error)
        assertThat(callback2Error).isEqualTo(error)
        verify(exactly = 1) { offlineEntitlementsCalculator.computeOfflineCustomerInfo(
            appUserID = any(),
            onSuccess = any(),
            onError = any()
        ) }
    }

    @Test
    fun `calculateAndCacheOfflineCustomerInfo tracks entering offline customer info mode when successful`() {
        mockCalculateOfflineEntitlements(successCustomerInfo = mockk())
        offlineEntitlementsManager.calculateAndCacheOfflineCustomerInfo(
            appUserID,
            onSuccess = {},
            onError = { fail("Should succeed") }
        )
        verify(exactly = 1) { diagnosticsTracker.trackEnteredOfflineEntitlementsMode() }
    }

    @Test
    fun `calculateAndCacheOfflineCustomerInfo does not track entering offline customer info mode when error`() {
        mockCalculateOfflineEntitlements(error = PurchasesError(PurchasesErrorCode.UnknownError))
        offlineEntitlementsManager.calculateAndCacheOfflineCustomerInfo(
            appUserID,
            onSuccess = { fail("Should error") },
            onError = {}
        )
        verify(exactly = 0) { diagnosticsTracker.trackEnteredOfflineEntitlementsMode() }
    }

    // endregion

    // region updateProductEntitlementMappingCache

    @Test
    fun `remote config replaces a recently cached mapping`() = runTest {
        val topicProvider = mockk<ProductEntitlementMappingTopicProvider>()
        offlineEntitlementsManager = managerWithTopicProvider(topicProvider, this)
        var cached = createProductEntitlementMapping()
        val updated = createProductEntitlementMapping(
            mapOf("monthly" to ProductEntitlementMapping.Mapping("monthly", null, listOf("plus"))),
        )
        every { deviceCache.getProductEntitlementMapping() } answers { cached }
        every { deviceCache.cacheProductEntitlementMapping(any()) } answers { cached = firstArg() }
        coEvery { topicProvider.getProductEntitlementMapping() } returns ProductEntitlementMappingSnapshot(updated, 1)
        every { topicProvider.isCurrent(any()) } returns true

        offlineEntitlementsManager.updateProductEntitlementMappingCache()?.join()

        assertThat(cached.mappings).isEqualTo(updated.mappings)
    }

    @Test
    fun `updateProductEntitlementMappingCache caches remote config mapping`() {
        val topicProvider = mockk<ProductEntitlementMappingTopicProvider>()
        val mapping = createProductEntitlementMapping()
        offlineEntitlementsManager = managerWithTopicProvider(topicProvider)
        every { deviceCache.cacheProductEntitlementMapping(mapping) } just Runs
        coEvery { topicProvider.getProductEntitlementMapping() } returns
            ProductEntitlementMappingSnapshot(mapping, 0)
        every { topicProvider.isCurrent(any()) } returns true
        val updateJob = offlineEntitlementsManager.updateProductEntitlementMappingCache()

        assertThat(updateJob?.isCompleted).isTrue()
        coVerify(exactly = 1) { topicProvider.getProductEntitlementMapping() }
        verify(exactly = 1) { deviceCache.cacheProductEntitlementMapping(mapping) }
    }

    @Test
    fun `joined update retries mapping invalidated before cache write`() = runTest {
        val provider = mockk<ProductEntitlementMappingTopicProvider>()
        offlineEntitlementsManager = managerWithTopicProvider(provider, this)
        val release = CompletableDeferred<Unit>()
        val stale = ProductEntitlementMappingSnapshot(createProductEntitlementMapping(), 0)
        val updated = ProductEntitlementMappingSnapshot(
            createProductEntitlementMapping(
                mapOf("monthly" to ProductEntitlementMapping.Mapping("monthly", null, listOf("pro"))),
            ),
            1,
        )
        var current = stale
        coEvery { provider.getProductEntitlementMapping() } coAnswers {
            val snapshot = current
            release.await()
            snapshot
        }
        every { provider.isCurrent(any()) } answers { firstArg<ProductEntitlementMappingSnapshot>() == current }
        every { deviceCache.cacheProductEntitlementMapping(any()) } just Runs

        val first = offlineEntitlementsManager.updateProductEntitlementMappingCache()
        testScheduler.runCurrent()
        current = updated
        val joined = offlineEntitlementsManager.updateProductEntitlementMappingCache()
        release.complete(Unit)
        checkNotNull(joined).join()

        assertThat(joined).isSameAs(first)
        verify { deviceCache.cacheProductEntitlementMapping(updated.mapping) }
        verify(exactly = 0) { deviceCache.cacheProductEntitlementMapping(stale.mapping) }
    }

    @Test
    fun `repeated invalidation stops after one retry and preserves the cache`() = runTest {
        val provider = mockk<ProductEntitlementMappingTopicProvider>()
        offlineEntitlementsManager = managerWithTopicProvider(provider, this)
        val snapshot = ProductEntitlementMappingSnapshot(createProductEntitlementMapping(), 0)
        coEvery { provider.getProductEntitlementMapping() } returns snapshot
        every { provider.isCurrent(snapshot) } returns false

        offlineEntitlementsManager.updateProductEntitlementMappingCache()?.join()

        coVerify(exactly = 2) { provider.getProductEntitlementMapping() }
        verify(exactly = 0) { deviceCache.cacheProductEntitlementMapping(any()) }
    }

    @Test
    fun `remote config generation change after read retries and caches the current mapping`() {
        val remoteConfigManager = mockk<RemoteConfigManager>()
        val topicProvider = ProductEntitlementMappingTopicProvider(remoteConfigManager)
        val remoteMapping = ProductEntitlementMapping(
            mapOf("remote" to ProductEntitlementMapping.Mapping("remote", null, listOf("pro"))),
        )
        val blob = remoteMapping.toJson().toString().toByteArray()
        offlineEntitlementsManager = managerWithTopicProvider(topicProvider)
        every { deviceCache.cacheProductEntitlementMapping(remoteMapping) } just Runs
        every { remoteConfigManager.configGeneration } returnsMany listOf(0, 0, 1)
        coEvery {
            remoteConfigManager.committedTopicAfterInFlightRefresh(RemoteConfigTopic.ProductEntitlementMapping)
        } returns mockk()
        coEvery {
            remoteConfigManager.blobData(
                RemoteConfigTopic.ProductEntitlementMapping,
                "default",
                any<(ByteArray) -> ProductEntitlementMappingSnapshot?>(),
            )
        } answers {
            thirdArg<(ByteArray) -> ProductEntitlementMappingSnapshot?>().invoke(blob)
        }

        offlineEntitlementsManager.updateProductEntitlementMappingCache()

        verify(exactly = 1) { deviceCache.cacheProductEntitlementMapping(remoteMapping) }
    }

    @Test
    fun `valid empty remote config mapping is cached`() {
        val remoteConfigManager = mockk<RemoteConfigManager>()
        val topicProvider = ProductEntitlementMappingTopicProvider(remoteConfigManager)
        val emptyMapping = ProductEntitlementMapping(emptyMap())
        val blob = """{"product_entitlement_mapping":{}}""".toByteArray()
        offlineEntitlementsManager = managerWithTopicProvider(topicProvider)
        every { deviceCache.cacheProductEntitlementMapping(emptyMapping) } just Runs
        every { remoteConfigManager.configGeneration } returns 0
        coEvery {
            remoteConfigManager.committedTopicAfterInFlightRefresh(RemoteConfigTopic.ProductEntitlementMapping)
        } returns mockk()
        coEvery {
            remoteConfigManager.blobData(
                RemoteConfigTopic.ProductEntitlementMapping,
                "default",
                any<(ByteArray) -> ProductEntitlementMappingSnapshot?>(),
            )
        } answers {
            thirdArg<(ByteArray) -> ProductEntitlementMappingSnapshot?>().invoke(blob)
        }

        offlineEntitlementsManager.updateProductEntitlementMappingCache()

        verify(exactly = 1) { deviceCache.cacheProductEntitlementMapping(emptyMapping) }
    }

    @Test
    fun `empty remote config blob preserves cached mapping`() {
        val remoteConfigManager = mockk<RemoteConfigManager>()
        val topicProvider = ProductEntitlementMappingTopicProvider(remoteConfigManager)
        val cachedMapping = createProductEntitlementMapping()
        offlineEntitlementsManager = managerWithTopicProvider(topicProvider)
        every { deviceCache.getProductEntitlementMapping() } returns cachedMapping
        every { deviceCache.cacheProductEntitlementMapping(any()) } just Runs
        every { remoteConfigManager.configGeneration } returns 0
        coEvery {
            remoteConfigManager.committedTopicAfterInFlightRefresh(RemoteConfigTopic.ProductEntitlementMapping)
        } returns mockk()
        coEvery {
            remoteConfigManager.blobData(
                RemoteConfigTopic.ProductEntitlementMapping,
                "default",
                any<(ByteArray) -> ProductEntitlementMappingSnapshot?>(),
            )
        } answers {
            thirdArg<(ByteArray) -> ProductEntitlementMappingSnapshot?>().invoke(byteArrayOf())
        }

        offlineEntitlementsManager.updateProductEntitlementMappingCache()

        assertThat(deviceCache.getProductEntitlementMapping()).isEqualTo(cachedMapping)
        verify(exactly = 0) { deviceCache.cacheProductEntitlementMapping(any()) }
    }

    @Test
    fun `mapping update returns the current job when a remote config job is already pending`() = runTest {
        val topicProvider = mockk<ProductEntitlementMappingTopicProvider>()
        val result = CompletableDeferred<ProductEntitlementMappingSnapshot?>()
        val mapping = createProductEntitlementMapping()
        val managerScope = CoroutineScope(SupervisorJob() + StandardTestDispatcher(testScheduler))
        offlineEntitlementsManager = managerWithTopicProvider(topicProvider, managerScope)
        every { deviceCache.cacheProductEntitlementMapping(mapping) } just Runs
        coEvery { topicProvider.getProductEntitlementMapping() } coAnswers { result.await() }
        every { topicProvider.isCurrent(any()) } returns true
        val firstUpdateJob = offlineEntitlementsManager.updateProductEntitlementMappingCache()
        val secondUpdateJob = offlineEntitlementsManager.updateProductEntitlementMappingCache()
        testScheduler.runCurrent()

        assertThat(secondUpdateJob).isSameAs(firstUpdateJob)
        result.complete(ProductEntitlementMappingSnapshot(mapping, 0))
        testScheduler.advanceUntilIdle()

        coVerify(exactly = 1) { topicProvider.getProductEntitlementMapping() }
        verify(exactly = 1) { deviceCache.cacheProductEntitlementMapping(mapping) }
        assertThat(firstUpdateJob?.isCompleted).isTrue()
    }

    @Test
    fun `mapping update handles remote config read failure`() = runTest {
        val topicProvider = mockk<ProductEntitlementMappingTopicProvider>()
        val managerScope = CoroutineScope(SupervisorJob() + StandardTestDispatcher(testScheduler))
        offlineEntitlementsManager = managerWithTopicProvider(topicProvider, managerScope)
        coEvery { topicProvider.getProductEntitlementMapping() } throws IllegalStateException("boom")
        val firstUpdateJob = offlineEntitlementsManager.updateProductEntitlementMappingCache()
        val secondUpdateJob = offlineEntitlementsManager.updateProductEntitlementMappingCache()
        testScheduler.advanceUntilIdle()

        coVerify(exactly = 1) { topicProvider.getProductEntitlementMapping() }
        assertThat(secondUpdateJob).isSameAs(firstUpdateJob)
        assertThat(firstUpdateJob?.isCompleted).isTrue()
    }

    @Test
    fun `unavailable remote config mapping preserves cached mapping`() {
        val topicProvider = mockk<ProductEntitlementMappingTopicProvider>()
        val cachedMapping = createProductEntitlementMapping()
        offlineEntitlementsManager = managerWithTopicProvider(topicProvider)
        every { deviceCache.getProductEntitlementMapping() } returns cachedMapping
        every { deviceCache.cacheProductEntitlementMapping(any()) } just Runs
        coEvery { topicProvider.getProductEntitlementMapping() } returns null
        val updateJob = offlineEntitlementsManager.updateProductEntitlementMappingCache()

        coVerify(exactly = 1) { topicProvider.getProductEntitlementMapping() }
        assertThat(deviceCache.getProductEntitlementMapping()).isEqualTo(cachedMapping)
        assertThat(updateJob?.isCompleted).isTrue()
        verify(exactly = 0) { deviceCache.cacheProductEntitlementMapping(any()) }
    }

    @Test
    fun `close cancels an in-flight remote config mapping read`() = runTest {
        val topicProvider = mockk<ProductEntitlementMappingTopicProvider>()
        val result = CompletableDeferred<ProductEntitlementMappingSnapshot?>()
        val managerScope = CoroutineScope(SupervisorJob() + StandardTestDispatcher(testScheduler))
        offlineEntitlementsManager = managerWithTopicProvider(topicProvider, managerScope)
        coEvery { topicProvider.getProductEntitlementMapping() } coAnswers { result.await() }

        val updateJob = offlineEntitlementsManager.updateProductEntitlementMappingCache()
        testScheduler.runCurrent()
        offlineEntitlementsManager.close()
        result.complete(ProductEntitlementMappingSnapshot(createProductEntitlementMapping(), 0))
        testScheduler.advanceUntilIdle()

        verify(exactly = 0) { deviceCache.cacheProductEntitlementMapping(any()) }
        assertThat(updateJob?.isCancelled).isTrue()
    }

    @Test
    fun `close after remote config read returns prevents the cache write`() = runTest {
        val topicProvider = mockk<ProductEntitlementMappingTopicProvider>()
        val mapping = createProductEntitlementMapping()
        val managerScope = CoroutineScope(SupervisorJob() + StandardTestDispatcher(testScheduler))
        offlineEntitlementsManager = managerWithTopicProvider(topicProvider, managerScope)
        every { deviceCache.cacheProductEntitlementMapping(mapping) } just Runs
        coEvery { topicProvider.getProductEntitlementMapping() } coAnswers {
            offlineEntitlementsManager.close()
            ProductEntitlementMappingSnapshot(mapping, 0)
        }

        offlineEntitlementsManager.updateProductEntitlementMappingCache()
        testScheduler.advanceUntilIdle()

        verify(exactly = 0) { deviceCache.cacheProductEntitlementMapping(any()) }
    }

    @Test
    fun `updateProductEntitlementMappingCache does nothing if not finishing transactions`() {
        val topicProvider = mockk<ProductEntitlementMappingTopicProvider>()
        offlineEntitlementsManager = managerWithTopicProvider(topicProvider)
        every { appConfig.finishTransactions } returns false

        val updateJob = offlineEntitlementsManager.updateProductEntitlementMappingCache()

        assertThat(updateJob).isNull()
        coVerify(exactly = 0) { topicProvider.getProductEntitlementMapping() }
        verify(exactly = 0) { deviceCache.cacheProductEntitlementMapping(any()) }
    }

    @Test
    fun `updateProductEntitlementMappingCache does nothing if offline entitlements disabled`() {
        val topicProvider = mockk<ProductEntitlementMappingTopicProvider>()
        offlineEntitlementsManager = managerWithTopicProvider(topicProvider)
        every { appConfig.enableOfflineEntitlements } returns false

        val updateJob = offlineEntitlementsManager.updateProductEntitlementMappingCache()

        assertThat(updateJob).isNull()
        coVerify(exactly = 0) { topicProvider.getProductEntitlementMapping() }
        verify(exactly = 0) { deviceCache.cacheProductEntitlementMapping(any()) }
    }

    @Test
    fun `updateProductEntitlementMappingCache completes when remote config is disabled`() {
        val updateJob = offlineEntitlementsManager.updateProductEntitlementMappingCache()

        assertThat(updateJob).isNull()
        verify(exactly = 0) { deviceCache.cacheProductEntitlementMapping(any()) }
    }

    @Test
    fun `updateProductEntitlementMappingCache does nothing in custom entitlement computation mode`() {
        val topicProvider = mockk<ProductEntitlementMappingTopicProvider>()
        offlineEntitlementsManager = managerWithTopicProvider(topicProvider)
        every { appConfig.customEntitlementComputation } returns true

        val updateJob = offlineEntitlementsManager.updateProductEntitlementMappingCache()

        assertThat(updateJob).isNull()
        coVerify(exactly = 0) { topicProvider.getProductEntitlementMapping() }
        verify(exactly = 0) { deviceCache.cacheProductEntitlementMapping(any()) }
    }

    // endregion

    // region helpers

    private fun managerWithTopicProvider(
        topicProvider: ProductEntitlementMappingTopicProvider,
        managerScope: CoroutineScope = CoroutineScope(UnconfinedTestDispatcher()),
    ): OfflineEntitlementsManager = OfflineEntitlementsManager(
        offlineEntitlementsCalculator,
        deviceCache,
        appConfig,
        diagnosticsTracker,
        topicProvider,
        managerScope,
    )

    private fun mockCalculateOfflineEntitlements(
        successCustomerInfo: CustomerInfo? = null,
        error: PurchasesError? = null
    ) {
        if (successCustomerInfo != null) {
            every {
                offlineEntitlementsCalculator.computeOfflineCustomerInfo(
                    appUserID,
                    onSuccess = captureLambda(),
                    onError = any()
                )
            } answers {
                lambda<(CustomerInfo) -> Unit>().captured.invoke(successCustomerInfo)
            }
        } else if (error != null) {
            every {
                offlineEntitlementsCalculator.computeOfflineCustomerInfo(
                    appUserID,
                    onSuccess = any(),
                    onError = captureLambda()
                )
            } answers {
                lambda<(PurchasesError) -> Unit>().captured.invoke(error)
            }
        }
    }

    // endregion
}
