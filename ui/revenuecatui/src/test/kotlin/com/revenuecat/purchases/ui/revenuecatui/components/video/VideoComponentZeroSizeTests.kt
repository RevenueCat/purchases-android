package com.revenuecat.purchases.ui.revenuecatui.components.video

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.revenuecat.purchases.paywalls.components.VideoComponent
import com.revenuecat.purchases.paywalls.components.properties.FitMode
import com.revenuecat.purchases.paywalls.components.properties.Size
import com.revenuecat.purchases.paywalls.components.properties.SizeConstraint
import com.revenuecat.purchases.paywalls.components.properties.SizeConstraint.Fit
import com.revenuecat.purchases.paywalls.components.properties.SizeConstraint.Fixed
import com.revenuecat.purchases.paywalls.components.properties.ThemeVideoUrls
import com.revenuecat.purchases.paywalls.components.properties.VideoUrls
import com.revenuecat.purchases.ui.revenuecatui.components.LoadedPaywallComponents
import com.revenuecat.purchases.ui.revenuecatui.data.MockPurchasesType
import com.revenuecat.purchases.ui.revenuecatui.data.PurchasesType
import com.revenuecat.purchases.ui.revenuecatui.helpers.FakePaywallState
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.net.URL

@RunWith(AndroidJUnit4::class)
internal class VideoComponentZeroSizeTests {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun `Fixed zero width renders`() {
        render(width = Fixed(0u), height = Fixed(16u))
    }

    @Test
    fun `Fit width with zero video height renders`() {
        render(width = Fit(), height = Fixed(16u), videoWidthPx = 19u, videoHeightPx = 0u)
    }

    @Test
    fun `Fit height with zero video width renders`() {
        render(width = Fixed(16u), height = Fit(), videoWidthPx = 0u, videoHeightPx = 19u)
    }

    private fun render(
        width: SizeConstraint,
        height: SizeConstraint,
        videoWidthPx: UInt = 19u,
        videoHeightPx: UInt = 38u,
    ) {
        val url = URL("file:///video.mp4")
        val video = VideoComponent(
            source = ThemeVideoUrls(light = VideoUrls(videoWidthPx, videoHeightPx, url), dark = null),
            fallbackSource = null,
            visible = true,
            showControls = false,
            autoplay = false,
            loop = false,
            muteAudio = true,
            size = Size(width, height),
            fitMode = FitMode.FIT,
            maskShape = null,
            colorOverlay = null,
            padding = null,
            margin = null,
            border = null,
            shadow = null,
            overrides = null,
        )
        val state = FakePaywallState(
            components = listOf(video),
            purchases = object : PurchasesType by MockPurchasesType() {
                override val fileRepositoryOverride = FakeFileRepository(mapOf(url to url.toURI()))
            },
        )
        composeTestRule.setContent { LoadedPaywallComponents(state, clickHandler = {}) }
    }
}
