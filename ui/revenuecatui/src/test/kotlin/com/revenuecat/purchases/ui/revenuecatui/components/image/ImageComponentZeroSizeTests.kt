package com.revenuecat.purchases.ui.revenuecatui.components.image

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.revenuecat.purchases.paywalls.components.ImageComponent
import com.revenuecat.purchases.paywalls.components.properties.ImageUrls
import com.revenuecat.purchases.paywalls.components.properties.Size
import com.revenuecat.purchases.paywalls.components.properties.SizeConstraint
import com.revenuecat.purchases.paywalls.components.properties.SizeConstraint.Fill
import com.revenuecat.purchases.paywalls.components.properties.SizeConstraint.Fit
import com.revenuecat.purchases.paywalls.components.properties.SizeConstraint.Fixed
import com.revenuecat.purchases.paywalls.components.properties.ThemeImageUrls
import com.revenuecat.purchases.ui.revenuecatui.components.LoadedPaywallComponents
import com.revenuecat.purchases.ui.revenuecatui.helpers.FakePaywallState
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.net.URL

@RunWith(AndroidJUnit4::class)
internal class ImageComponentZeroSizeTests {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun `Fixed zero width renders`() {
        render(width = Fixed(0u), height = Fixed(16u))
    }

    @Test
    fun `Fixed zero width and height renders`() {
        render(width = Fixed(0u), height = Fixed(0u))
    }

    @Test
    fun `Fit width with zero image height renders`() {
        render(width = Fit(), height = Fixed(16u), imageWidthPx = 19u, imageHeightPx = 0u)
    }

    @Test
    fun `Fit height with zero image width renders`() {
        render(width = Fixed(16u), height = Fit(), imageWidthPx = 0u, imageHeightPx = 19u)
    }

    @Test
    fun `Fit width next to Fill height with zero image height renders`() {
        render(width = Fit(), height = Fill(), imageWidthPx = 19u, imageHeightPx = 0u)
    }

    private fun render(
        width: SizeConstraint,
        height: SizeConstraint,
        imageWidthPx: UInt = 19u,
        imageHeightPx: UInt = 38u,
    ) {
        val state = FakePaywallState(
            ImageComponent(
                source = ThemeImageUrls(
                    light = ImageUrls(
                        original = URL("https://example.com/line.png"),
                        webp = URL("https://example.com/line.webp"),
                        webpLowRes = URL("https://example.com/line-small.webp"),
                        width = imageWidthPx,
                        height = imageHeightPx,
                    ),
                ),
                size = Size(width, height),
            ),
        )
        composeTestRule.setContent {
            CompositionLocalProvider(LocalInspectionMode provides true) {
                LoadedPaywallComponents(state, clickHandler = {})
            }
        }
    }
}
