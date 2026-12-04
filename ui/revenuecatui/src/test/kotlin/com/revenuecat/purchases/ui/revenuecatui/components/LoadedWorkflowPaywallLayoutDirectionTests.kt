package com.revenuecat.purchases.ui.revenuecatui.components

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.revenuecat.purchases.Offering
import com.revenuecat.purchases.paywalls.components.StackComponent
import com.revenuecat.purchases.paywalls.components.TextComponent
import com.revenuecat.purchases.paywalls.components.common.Background
import com.revenuecat.purchases.paywalls.components.common.ComponentsConfig
import com.revenuecat.purchases.paywalls.components.common.LocaleId
import com.revenuecat.purchases.paywalls.components.common.LocalizationData
import com.revenuecat.purchases.paywalls.components.common.LocalizationKey
import com.revenuecat.purchases.paywalls.components.common.PaywallComponentsConfig
import com.revenuecat.purchases.paywalls.components.common.PaywallComponentsData
import com.revenuecat.purchases.paywalls.components.properties.ColorInfo
import com.revenuecat.purchases.paywalls.components.properties.ColorScheme
import com.revenuecat.purchases.paywalls.components.properties.Dimension
import com.revenuecat.purchases.paywalls.components.properties.FlexDistribution
import com.revenuecat.purchases.paywalls.components.properties.HorizontalAlignment
import com.revenuecat.purchases.paywalls.components.properties.Size
import com.revenuecat.purchases.paywalls.components.properties.SizeConstraint.Fill
import com.revenuecat.purchases.paywalls.components.properties.SizeConstraint.Fit
import com.revenuecat.purchases.ui.revenuecatui.data.PaywallState
import com.revenuecat.purchases.ui.revenuecatui.data.WorkflowPaywallUiState
import com.revenuecat.purchases.ui.revenuecatui.extensions.toComponentsPaywallState
import com.revenuecat.purchases.ui.revenuecatui.extensions.validatePaywallComponentsDataOrNull
import com.revenuecat.purchases.ui.revenuecatui.helpers.PaywallComponentInteractionTracker
import com.revenuecat.purchases.ui.revenuecatui.helpers.UiConfig
import com.revenuecat.purchases.ui.revenuecatui.helpers.getOrThrow
import org.assertj.core.api.Assertions.assertThat
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import java.net.URL

/** The host is LTR; the paywall's own locale decides the layout direction. */
@RunWith(AndroidJUnit4::class)
@Config(qualifiers = "en-rUS-w400dp-h800dp")
internal class LoadedWorkflowPaywallLayoutDirectionTests {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun `RTL paywall locale lays leading content out against the right edge in an LTR host`() {
        val (left, right) = textBoundsInRoot(LocaleId("ar_SA"))

        assertThat(left).isGreaterThan(ROOT_WIDTH_DP / 2)
        assertThat(right).isGreaterThan(ROOT_WIDTH_DP - EDGE_TOLERANCE_DP)
    }

    @Test
    fun `LTR paywall locale lays leading content out against the left edge`() {
        val (left, right) = textBoundsInRoot(LocaleId("en_US"))

        assertThat(left).isLessThan(EDGE_TOLERANCE_DP)
        assertThat(right).isLessThan(ROOT_WIDTH_DP / 2)
    }

    private fun textBoundsInRoot(locale: LocaleId): Pair<Float, Float> {
        val state = createState(locale)

        composeTestRule.setContent {
            LoadedWorkflowPaywall(
                workflowState = WorkflowPaywallUiState(currentStepId = "step", stepStates = mapOf("step" to state)),
                onTransitionComplete = { },
                clickHandler = { },
                componentInteractionTracker = PaywallComponentInteractionTracker { _ -> },
                modifier = Modifier.fillMaxSize(),
            )
        }

        val bounds = composeTestRule.onNodeWithText(TEXT).getBoundsInRoot()
        return bounds.left.value to bounds.right.value
    }

    private fun createState(locale: LocaleId): PaywallState.Loaded.Components {
        val textKey = LocalizationKey("text")
        val data = PaywallComponentsData(
            id = "rtl-paywall",
            templateName = "components",
            assetBaseURL = URL("https://assets.pawwalls.com"),
            componentsConfig = ComponentsConfig(
                base = PaywallComponentsConfig(
                    stack = StackComponent(
                        components = listOf(
                            TextComponent(
                                text = textKey,
                                color = ColorScheme(ColorInfo.Hex(Color.Black.toArgb())),
                                horizontalAlignment = HorizontalAlignment.LEADING,
                            ),
                        ),
                        dimension = Dimension.Vertical(HorizontalAlignment.LEADING, FlexDistribution.START),
                        size = Size(width = Fill(), height = Fit()),
                    ),
                    background = Background.Color(ColorScheme(ColorInfo.Hex(Color.White.toArgb()))),
                    stickyFooter = null,
                ),
            ),
            componentsLocalizations = mapOf(locale to mapOf(textKey to LocalizationData.Text(TEXT))),
            defaultLocaleIdentifier = locale,
        )
        val offering = Offering(
            identifier = "rtl-offering",
            serverDescription = "Layout direction test",
            metadata = emptyMap(),
            availablePackages = emptyList(),
            paywallComponents = Offering.PaywallComponents(
                UiConfig(localizations = mapOf(locale to variableLocalizationKeysForEnUs())),
                data,
            ),
        )
        val validated = offering.validatePaywallComponentsDataOrNull()?.getOrThrow()!!
        return offering.toComponentsPaywallState(validated)
    }

    private companion object {
        const val TEXT = "Paywall content"
        const val ROOT_WIDTH_DP = 400f
        const val EDGE_TOLERANCE_DP = 40f
    }
}
