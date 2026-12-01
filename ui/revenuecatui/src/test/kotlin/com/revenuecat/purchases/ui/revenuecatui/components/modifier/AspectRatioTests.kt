package com.revenuecat.purchases.ui.revenuecatui.components.modifier

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertHeightIsEqualTo
import androidx.compose.ui.test.assertWidthIsEqualTo
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class AspectRatioTests {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun `Zero ratio does not crash`() {
        assertRatioDoesNotCrash(0f)
    }

    @Test
    fun `Negative ratio does not crash`() {
        assertRatioDoesNotCrash(-1f)
    }

    @Test
    fun `NaN ratio does not crash`() {
        assertRatioDoesNotCrash(Float.NaN)
    }

    @Test
    fun `Infinite ratio does not crash`() {
        assertRatioDoesNotCrash(Float.POSITIVE_INFINITY)
    }

    @Test
    fun `Valid ratio is applied`() {
        composeTestRule.setContent {
            Box(
                modifier = Modifier
                    .testTag("box")
                    .width(100.dp)
                    .aspectRatio(AspectRatio(ratio = 2f, matchHeightConstraintsFirst = false)),
            )
        }

        composeTestRule.onNodeWithTag("box")
            .assertWidthIsEqualTo(100.dp)
            .assertHeightIsEqualTo(50.dp)
    }

    private fun assertRatioDoesNotCrash(ratio: Float) {
        composeTestRule.setContent {
            Box(
                modifier = Modifier
                    .testTag("box")
                    .size(width = 0.dp, height = 16.dp)
                    .aspectRatio(AspectRatio(ratio = ratio, matchHeightConstraintsFirst = true)),
            )
        }

        composeTestRule.onNodeWithTag("box")
            .assertWidthIsEqualTo(0.dp)
            .assertHeightIsEqualTo(16.dp)
    }
}
