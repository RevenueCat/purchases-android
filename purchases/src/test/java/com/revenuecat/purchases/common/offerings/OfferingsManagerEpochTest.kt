package com.revenuecat.purchases.common.offerings

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.revenuecat.purchases.InternalRevenueCatAPI
import com.revenuecat.purchases.Offering
import com.revenuecat.purchases.PackagePurchaseReference
import com.revenuecat.purchases.Offerings
import com.revenuecat.purchases.PurchasesError
import com.revenuecat.purchases.PurchasesErrorCode
import com.revenuecat.purchases.common.Backend
import com.revenuecat.purchases.common.DefaultLocaleProvider
import com.revenuecat.purchases.common.GetOfferingsErrorHandlingBehavior
import com.revenuecat.purchases.common.HTTPResponseOriginalSource
import com.revenuecat.purchases.common.caching.DeviceCache
import com.revenuecat.purchases.common.caching.PayloadFileStore
import com.revenuecat.purchases.common.workflows.WorkflowManager
import com.revenuecat.purchases.common.workflows.WorkflowMappingCheck
import com.revenuecat.purchases.utils.ONE_OFFERINGS_RESPONSE
import com.revenuecat.purchases.utils.SyncDispatcher
import com.revenuecat.purchases.utils.stubOfferings
import io.mockk.Runs
import io.mockk.every
import io.mockk.just
import io.mockk.mockk
import io.mockk.verify
import org.assertj.core.api.Assertions.assertThat
import org.json.JSONObject
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import java.io.Reader
import java.io.StringReader

/** A late offerings response for the previous user mustn't overwrite the cache wiped by an identity change. */
@RunWith(AndroidJUnit4::class)
@Config(manifest = Config.NONE)
@OptIn(InternalRevenueCatAPI::class)
class OfferingsManagerEpochTest {

    private val offerings = stubOfferings("product").second
    private val deviceCache = mockk<DeviceCache>().apply {
        every { offeringsResponseFileKey } returns "offerings_response_key"
        every { getOfferingsResponseChecksum() } returns null
        every { cacheOfferingsResponseChecksum(any()) } just Runs
        every { clearOfferingsResponseChecksum() } just Runs
    }
    private val responseStore = mockk<PayloadFileStore>(relaxed = true)
    private val cache = OfferingsCache(
        deviceCache,
        responseStore = responseStore,
        ioDispatcher = SyncDispatcher(),
        localeProvider = DefaultLocaleProvider(),
    )
    private val backend = mockk<Backend>()
    private val offeringsFactory = mockk<OfferingsFactory>().apply {
        every { createOfferings(any(), any(), any(), any(), any()) } answers {
            arg<(OfferingsResultData) -> Unit>(4)(OfferingsResultData(offerings, emptySet(), emptySet()))
        }
    }
    private val workflowManager = mockk<WorkflowManager>(relaxed = true).apply {
        every { onPaywallConfigReady(onComplete = any()) } answers { firstArg<() -> Unit>().invoke() }
    }
    private val manager = OfferingsManager(
        offeringsCache = cache,
        backend = backend,
        offeringsFactory = offeringsFactory,
        offeringImagePreDownloader = mockk(relaxed = true),
        diagnosticsTrackerIfEnabled = null,
        offeringFontPreDownloader = mockk(relaxed = true),
        offeringWebViewPrewarmer = mockk(relaxed = true),
        dispatcher = SyncDispatcher(),
        workflowManager = workflowManager,
    )

    private var respond: (() -> Unit)? = null
    private var respondWithError: (() -> Unit)? = null

    init {
        every { backend.getOfferings(any(), any(), any(), any()) } answers {
            val onSuccess = thirdArg<(JSONObject, HTTPResponseOriginalSource, String) -> Unit>()
            val onError = arg<(PurchasesError, GetOfferingsErrorHandlingBehavior) -> Unit>(3)
            respond = { onSuccess(JSONObject(ONE_OFFERINGS_RESPONSE), HTTPResponseOriginalSource.MAIN, "payload") }
            respondWithError = {
                onError(
                    PurchasesError(PurchasesErrorCode.NetworkError),
                    GetOfferingsErrorHandlingBehavior.SHOULD_FALLBACK_TO_CACHED_OFFERINGS,
                )
            }
        }
    }

    @Test
    fun `purchase lookup after identity change fetches instead of returning previous user cache`() {
        cache.cacheOfferings(offerings, responsePayload = null)
        cache.clearCache()
        val pendingReadiness = mutableListOf<() -> Unit>()
        every { workflowManager.onPaywallConfigReady(capture(pendingReadiness)) } just Runs
        var callbacks = 0

        manager.getPackagesForPurchase(
            "new-user", false,
            PackagePurchaseReference(offerings.current!!.identifier, "\$rc_monthly"),
            emptyList(),
            onError = { throw AssertionError(it) },
            onSuccess = { _, _ -> callbacks++ },
        )

        verify(exactly = 1) { backend.getOfferings("new-user", false, any(), any()) }
        assertThat(callbacks).isZero()
        respond!!()
        assertThat(callbacks).isZero()
        pendingReadiness.forEach { it() }
        assertThat(callbacks).isEqualTo(1)
    }

    @Test
    fun `only the current placement and fallback workflows are checked once per offerings response`() {
        fun target(id: String) = Offering(id, "Test", emptyMap(), emptyList()).apply { hasPaywallComponents = true }
        val current = target("current")
        val plain = Offering("plain", "Test", emptyMap(), emptyList())
        val response = Offerings(
            current = current,
            all = listOf(current, target("launch"), target("fallback"), target("unused"), plain)
                .associateBy { it.identifier },
            placements = Offerings.Placements(
                fallbackOfferingId = "fallback",
                offeringIdsByPlacement = mapOf(
                    "app_launch" to "launch",
                    "duplicate" to "launch",
                    "disabled" to null,
                    "settings" to "plain",
                ),
            ),
        )
        every { offeringsFactory.createOfferings(any(), any(), any(), any(), any()) } answers {
            arg<(OfferingsResultData) -> Unit>(4)(OfferingsResultData(response, emptySet(), emptySet()))
        }
        val expected = setOf("current", "launch", "fallback")
        every { workflowManager.onWorkflowOfferingsReady(expected, any(), any(), any(), any()) } answers {
            assertThat(arg<() -> Boolean>(3).invoke()).isTrue()
            arg<(WorkflowMappingCheck) -> Unit>(4).invoke(WorkflowMappingCheck.UseReadinessGate)
        }
        manager.fetchAndCacheOfferings("old-user", appInBackground = true)
        respond!!()
        verify(exactly = 1) { workflowManager.onWorkflowOfferingsReady(expected, true, true, any(), any()) }

        var cached: Offerings? = null
        manager.getOfferings("old-user", appInBackground = false, onSuccess = { cached = it })
        verify(exactly = 1) { workflowManager.onWorkflowOfferingsReady(expected, false, false, any(), any()) }
        assertThat(cached?.getCurrentOfferingForPlacement("app_launch")?.hasPaywall).isTrue()
    }

    @Test
    fun `a placement response from before an identity change cannot trigger a repair`() {
        val checks = capturePlacementRepairChecks()
        manager.fetchAndCacheOfferings("old-user", appInBackground = false)
        cache.clearCache()
        respond!!()
        assertThat(checks.single().invoke()).isFalse()
    }

    @Test
    fun `a same-user disk fallback cannot cancel the pending fresh placement repair`() {
        val checks = capturePlacementRepairChecks()
        manager.fetchAndCacheOfferings("old-user", appInBackground = false)
        respond!!()
        val fresh = requireNotNull(cache.cachedOfferings)

        every { deviceCache.getOfferingsResponseChecksum() } returns 1L
        every { responseStore.readStreaming<JSONObject?>(any(), 1L, any()) } answers {
            thirdArg<(Reader) -> JSONObject?>().invoke(StringReader(ONE_OFFERINGS_RESPONSE))
        }
        manager.fetchAndCacheOfferings("old-user", appInBackground = false)
        respondWithError!!()

        assertThat(requireNotNull(cache.cachedOfferings)).isNotSameAs(fresh)
        val canRepair = checks.single()
        assertThat(canRepair()).isTrue()
        cache.clearCache()
        assertThat(canRepair()).isFalse()
    }

    @Test
    fun `a new user with the same placement never joins the previous user's check`() {
        val checks = capturePlacementRepairChecks()
        manager.fetchAndCacheOfferings("old-user", appInBackground = false)
        respond!!()
        cache.clearCache()
        manager.fetchAndCacheOfferings("new-user", appInBackground = false)
        respond!!()

        assertThat(checks).hasSize(2)
        assertThat(checks.first().invoke()).isFalse()
        assertThat(checks.last().invoke()).isTrue()
    }

    @Test
    fun `a joined callback can start a new check for the same placement outside the cache lock`() {
        stubPlacementOfferings()
        val checks = mutableListOf<(WorkflowMappingCheck) -> Unit>()
        every {
            workflowManager.onWorkflowOfferingsReady(setOf("launch"), true, false, any(), capture(checks))
        } just Runs
        manager.fetchAndCacheOfferings("user", false)
        respond!!()
        var delivered = 0
        manager.getOfferings("user", false, onSuccess = {
            assertThat(Thread.holdsLock(cache)).isFalse()
            delivered++
            manager.fetchAndCacheOfferings("user", false, onSuccess = { delivered++ })
            respond!!()
        })

        assertThat(delivered).isZero()
        checks.single()(WorkflowMappingCheck.Missing(1))
        assertThat(delivered).isEqualTo(1)
        assertThat(checks).hasSize(2)
        checks.last()(WorkflowMappingCheck.UseReadinessGate)
        assertThat(delivered).isEqualTo(2)
    }

    private fun stubPlacementOfferings() {
        every { offeringsFactory.createOfferings(any(), any(), any(), any(), any()) } answers {
            val launch = Offering("launch", "Test", emptyMap(), emptyList()).apply { hasPaywallComponents = true }
            val response = Offerings(
                current = null,
                all = mapOf("launch" to launch),
                placements = Offerings.Placements(null, mapOf("app_launch" to "launch")),
            )
            arg<(OfferingsResultData) -> Unit>(4)(OfferingsResultData(response, emptySet(), emptySet()))
        }
    }

    private fun capturePlacementRepairChecks(): List<() -> Boolean> {
        stubPlacementOfferings()
        val checks = mutableListOf<() -> Boolean>()
        every {
            workflowManager.onWorkflowOfferingsReady(setOf("launch"), true, false, capture(checks), any())
        } just Runs
        return checks
    }

    @Test
    fun `a response for the current user is cached`() {
        manager.fetchAndCacheOfferings("old-user", appInBackground = false)
        respond!!()

        assertThat(cache.cachedOfferings).isEqualTo(offerings)
        verify { responseStore.write(any(), "payload") }
    }

    @Test
    fun `a response arriving after an identity change is not cached`() {
        manager.fetchAndCacheOfferings("old-user", appInBackground = false)
        cache.clearCache()
        respond!!()

        assertThat(cache.cachedOfferings).isNull()
        verify(exactly = 0) { responseStore.write(any(), any()) }
    }

    @Test
    fun `a late response still reaches the caller that asked for it`() {
        var received: Offerings? = null
        manager.fetchAndCacheOfferings("old-user", appInBackground = false, onSuccess = { received = it.offerings })
        cache.clearCache()
        respond!!()

        assertThat(received).isEqualTo(offerings)
    }

    @Test
    fun `a late disk fallback after an identity change is not cached`() {
        manager.fetchAndCacheOfferings("old-user", appInBackground = false)
        cache.clearCache()
        every { deviceCache.getOfferingsResponseChecksum() } returns 1L
        every { responseStore.readStreaming<JSONObject?>(any(), 1L, any()) } answers {
            thirdArg<(Reader) -> JSONObject?>().invoke(StringReader(ONE_OFFERINGS_RESPONSE))
        }
        respondWithError!!()

        assertThat(cache.cachedOfferings).isNull()
    }

    @Test
    fun `a fetch started after the identity change is cached`() {
        manager.fetchAndCacheOfferings("old-user", appInBackground = false)
        val oldResponse = respond!!
        cache.clearCache()
        manager.fetchAndCacheOfferings("new-user", appInBackground = false)
        val newResponse = respond!!

        oldResponse()
        assertThat(cache.cachedOfferings).isNull()
        newResponse()
        assertThat(cache.cachedOfferings).isEqualTo(offerings)
    }
}
