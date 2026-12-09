package com.revenuecat.purchases.ui.revenuecatui.components.video

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.revenuecat.purchases.paywalls.components.VideoComponent
import com.revenuecat.purchases.paywalls.components.properties.FitMode
import com.revenuecat.purchases.paywalls.components.properties.Size
import com.revenuecat.purchases.paywalls.components.properties.SizeConstraint.Fixed
import com.revenuecat.purchases.paywalls.components.properties.ThemeVideoUrls
import com.revenuecat.purchases.paywalls.components.properties.VideoUrls
import com.revenuecat.purchases.ui.revenuecatui.components.LoadedPaywallComponents
import com.revenuecat.purchases.ui.revenuecatui.data.MockPurchasesType
import com.revenuecat.purchases.ui.revenuecatui.data.PurchasesType
import com.revenuecat.purchases.ui.revenuecatui.helpers.FakePaywallState
import org.assertj.core.api.Assertions.assertThat
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.net.URL

@RunWith(AndroidJUnit4::class)
internal class VideoComponentViewPreviewTests {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun `VideoComponentView renders in preview mode without configured Purchases`() {
        val state = FakePaywallState(
            components = listOf(videoComponent()),
            purchases = MockPurchasesType(),
        )

        composeTestRule.setContent {
            CompositionLocalProvider(LocalInspectionMode provides true) {
                LoadedPaywallComponents(state, clickHandler = {})
            }
        }
        composeTestRule.waitForIdle()
    }

    @Test
    fun `VideoComponentView skips repository in preview mode`() {
        val url = URL("https://example.com/video.mp4")
        val repository = FakeFileRepository(mapOf(url to url.toURI()))
        val state = FakePaywallState(
            components = listOf(videoComponent(url)),
            purchases = object : PurchasesType by MockPurchasesType() {
                override val fileRepositoryOverride = repository
            },
        )

        composeTestRule.setContent {
            CompositionLocalProvider(LocalInspectionMode provides true) {
                LoadedPaywallComponents(state, clickHandler = {})
            }
        }
        composeTestRule.waitForIdle()

        assertThat(repository.getFileRequests).isEmpty()
        assertThat(repository.generateRequests).isEmpty()
        assertThat(repository.streamingRequests).isEmpty()
    }

    @Test
    fun `VideoComponentView renders without configured Purchases outside preview mode`() {
        val state = FakePaywallState(
            components = listOf(videoComponent()),
            purchases = MockPurchasesType(),
        )

        composeTestRule.setContent {
            LoadedPaywallComponents(state, clickHandler = {})
        }
        composeTestRule.waitForIdle()
    }

    private fun videoComponent(url: URL = URL("https://example.com/video.mp4")) = VideoComponent(
        source = ThemeVideoUrls(light = VideoUrls(160u, 88u, url), dark = null),
        fallbackSource = null,
        visible = true,
        showControls = false,
        autoplay = true,
        loop = true,
        muteAudio = true,
        size = Size(Fixed(160u), Fixed(88u)),
        fitMode = FitMode.FIT,
        maskShape = null,
        colorOverlay = null,
        padding = null,
        margin = null,
        border = null,
        shadow = null,
        overrides = null,
    )
}
