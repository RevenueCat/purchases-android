package com.revenuecat.purchases.ui.revenuecatui.snapshottests

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import com.revenuecat.purchases.paywalls.components.PartialStickyFooterComponent
import com.revenuecat.purchases.paywalls.components.StackComponent
import com.revenuecat.purchases.paywalls.components.StickyFooterComponent
import com.revenuecat.purchases.paywalls.components.TextComponent
import com.revenuecat.purchases.paywalls.components.common.ComponentOverride
import com.revenuecat.purchases.paywalls.components.common.LocaleId
import com.revenuecat.purchases.paywalls.components.common.LocalizationData
import com.revenuecat.purchases.paywalls.components.common.LocalizationKey
import com.revenuecat.purchases.paywalls.components.properties.ColorInfo
import com.revenuecat.purchases.paywalls.components.properties.ColorScheme
import com.revenuecat.purchases.paywalls.components.properties.Padding
import com.revenuecat.purchases.ui.revenuecatui.components.LoadedPaywallComponents
import com.revenuecat.purchases.ui.revenuecatui.components.previewWindowSizeConditionsState
import com.revenuecat.purchases.ui.revenuecatui.helpers.FakePaywallState
import com.revenuecat.purchases.ui.revenuecatui.helpers.nonEmptyMapOf
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.Parameterized

@RunWith(Parameterized::class)
internal class WindowSizeConditionsSnapshotTest(testConfig: TestConfig) : BasePaparazziTest(testConfig) {

    /**
     * The preview fixture stacks two panes until both width ≥ 700dp and height ≥ 480dp.
     * The portrait phone fails the width rule, and the landscape phone fails the height rule.
     */
    @Test
    fun splitLayoutFollowsWindowSize() {
        screenshotTest {
            LoadedPaywallComponents(
                state = previewWindowSizeConditionsState(),
                clickHandler = { },
                modifier = Modifier.fillMaxSize(),
            )
        }
    }

    @Test
    fun responsiveFooterMovesFromBottomToTrailing() {
        val title = LocalizationKey("title")
        val action = LocalizationKey("action")
        val state = FakePaywallState(
            components = listOf(StackComponent(
                components = listOf(TextComponent(
                    text = title,
                    color = ColorScheme(light = ColorInfo.Hex(0xFF112B3C.toInt())),
                    fontSize = 32,
                )),
                padding = Padding.default,
            )),
            stickyFooter = StickyFooterComponent(
                stack = StackComponent(
                    components = listOf(TextComponent(
                        text = action,
                        color = ColorScheme(light = ColorInfo.Hex(0xFFFFFFFF.toInt())),
                        fontSize = 24,
                    )),
                    backgroundColor = ColorScheme(light = ColorInfo.Hex(0xFF005A66.toInt())),
                    padding = Padding.default,
                ),
                layout = StickyFooterComponent.Layout.NORMAL,
                overrides = listOf(ComponentOverride(
                    conditions = listOf(ComponentOverride.Condition.WindowWidthRule(
                        operator = ComponentOverride.ComparisonOperator.GREATER_THAN_OR_EQUAL,
                        value = 700.0,
                    )),
                    properties = PartialStickyFooterComponent(layout = StickyFooterComponent.Layout.SPLIT_TRAILING),
                )),
            ),
            localizations = nonEmptyMapOf(
                LocaleId("en_US") to nonEmptyMapOf(
                    title to LocalizationData.Text("Unlock Pro"),
                    action to LocalizationData.Text("Continue"),
                ),
            ),
        )
        screenshotTest {
            LoadedPaywallComponents(state = state, clickHandler = { }, modifier = Modifier.fillMaxSize())
        }
    }

    companion object {
        @JvmStatic
        @Parameterized.Parameters(name = "{0}")
        fun data(): Collection<Array<Any>> = testConfigs
            .filter { it.name in setOf("pixel6", "pixel6_landscape", "nexus10") }
            .map { arrayOf<Any>(it) }
    }
}
