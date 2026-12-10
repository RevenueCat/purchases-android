package com.revenuecat.purchases

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.revenuecat.purchases.ads.events.AdEvent
import com.revenuecat.purchases.ads.events.AdTracker
import com.revenuecat.purchases.ads.events.types.AdFormat
import com.revenuecat.purchases.ads.events.types.AdMediatorName
import com.revenuecat.purchases.ads.events.types.AdRewardEarnedUnverifiedData
import com.revenuecat.purchases.common.BaseHTTPClientTest
import com.revenuecat.purchases.common.JsonProvider
import com.revenuecat.purchases.common.createResult
import com.revenuecat.purchases.common.events.EventsManager
import com.revenuecat.purchases.common.events.EventsRequest
import com.revenuecat.purchases.common.events.toBackendEvent
import com.revenuecat.purchases.common.events.toBackendStoredEvent
import com.revenuecat.purchases.common.networking.Endpoint
import com.revenuecat.purchases.common.networking.HTTPResult
import com.revenuecat.purchases.utils.asMap
import io.mockk.every
import io.mockk.justRun
import io.mockk.mockk
import io.mockk.slot
import kotlinx.serialization.json.encodeToJsonElement
import org.assertj.core.api.Assertions.assertThat
import org.json.JSONObject
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(manifest = Config.NONE)
internal class RewardVerificationEnvironmentTest : BaseHTTPClientTest() {

    @Test
    fun `production token matches the SDK event`() {
        assertEnvironmentMatches(store = Store.PLAY_STORE, isDebugBuild = false, expectSandbox = false)
    }

    @Test
    fun `debug token matches the SDK event`() {
        assertEnvironmentMatches(store = Store.PLAY_STORE, isDebugBuild = true, expectSandbox = false)
    }

    @Test
    fun `Test Store release token matches the SDK event`() {
        assertEnvironmentMatches(store = Store.TEST_STORE, isDebugBuild = false, expectSandbox = true)
    }

    private fun assertEnvironmentMatches(store: Store, isDebugBuild: Boolean, expectSandbox: Boolean) {
        val appConfig = createAppConfig(store = store, isDebugBuild = isDebugBuild)
        val trackedEvent = slot<AdEvent.RewardEarnedUnverified>()
        val eventsManager = mockk<EventsManager>()
        justRun { eventsManager.track(capture(trackedEvent)) }
        val configuration = mockk<PurchasesConfiguration>()
        every { configuration.apiKey } returns "api-key"
        val orchestrator = mockk<PurchasesOrchestrator>()
        every { orchestrator.currentConfiguration } returns configuration
        every { orchestrator.appUserID } returns "app-user-id"
        every { orchestrator.appConfig } returns appConfig
        every { orchestrator.adTracker } returns AdTracker(eventsManager)
        val purchases = Purchases(orchestrator)

        val impressionId = "impression-id"
        val token = purchases.generateRewardVerificationToken(impressionId)
        purchases.adTracker.trackAdRewardEarnedUnverified(
            AdRewardEarnedUnverifiedData(
                networkName = null,
                mediatorName = AdMediatorName.AD_MOB,
                adFormat = AdFormat.REWARDED,
                placement = null,
                adUnitId = "ad-unit-id",
                impressionId = impressionId,
                rewardVerificationEnabled = true,
            ),
        )

        val adEvent = trackedEvent.captured.toBackendStoredEvent(token.appUserID, "session-id").toBackendEvent()
        val body = JsonProvider.defaultJson.encodeToJsonElement(EventsRequest(listOf(adEvent))).asMap()
        val httpClient = createClient(
            appConfig = appConfig,
            signingManager = mockk { every { shouldVerifyEndpoint(any()) } returns false },
        )
        val endpoint = Endpoint.PostEvents
        enqueue(endpoint.getPath(), HTTPResult.createResult())
        httpClient.performRequest(baseURL, endpoint, body, postFieldsToSign = null, emptyMap())

        val request = server.takeRequest()
        val postedEvent = JSONObject(request.body.readUtf8()).getJSONArray("events").getJSONObject(0)
        val customData = JSONObject(token.customData)
        assertThat(customData.getString("impression_id")).isEqualTo(postedEvent.getString("impression_id"))
        assertThat(customData.get("is_sandbox")).isEqualTo(expectSandbox)
        assertThat(request.getHeader("X-Is-Sandbox")).isEqualTo(if (expectSandbox) "true" else null)
        assertThat(customData.get("is_debug")).isEqualTo(isDebugBuild)
        assertThat(request.getHeader("X-Is-Debug-Build")).isEqualTo(isDebugBuild.toString())
    }
}
