package com.revenuecat.purchases.ui.revenuecatui.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.revenuecat.purchases.paywalls.components.ButtonComponent
import com.revenuecat.purchases.paywalls.components.HeaderComponent
import com.revenuecat.purchases.paywalls.components.PartialStickyFooterComponent
import com.revenuecat.purchases.paywalls.components.StackComponent
import com.revenuecat.purchases.paywalls.components.StickyFooterComponent
import com.revenuecat.purchases.paywalls.components.TextComponent
import com.revenuecat.purchases.paywalls.components.common.ComponentOverride
import com.revenuecat.purchases.paywalls.components.common.ComponentOverride.ComparisonOperator.GREATER_THAN_OR_EQUAL
import com.revenuecat.purchases.paywalls.components.common.ComponentOverride.Condition.WindowWidthRule
import com.revenuecat.purchases.paywalls.components.common.LocaleId
import com.revenuecat.purchases.paywalls.components.common.LocalizationData
import com.revenuecat.purchases.paywalls.components.common.LocalizationKey
import com.revenuecat.purchases.paywalls.components.properties.ColorInfo
import com.revenuecat.purchases.paywalls.components.properties.ColorScheme
import com.revenuecat.purchases.paywalls.components.properties.Dimension
import com.revenuecat.purchases.paywalls.components.properties.Size
import com.revenuecat.purchases.paywalls.components.properties.SizeConstraint.Fill
import com.revenuecat.purchases.paywalls.components.properties.SizeConstraint.Fixed
import com.revenuecat.purchases.paywalls.components.properties.TwoDimensionalAlignment
import com.revenuecat.purchases.ui.revenuecatui.data.MockPurchasesType
import com.revenuecat.purchases.ui.revenuecatui.data.PaywallState
import com.revenuecat.purchases.ui.revenuecatui.data.WorkflowPaywallUiState
import com.revenuecat.purchases.ui.revenuecatui.data.WorkflowPendingTransition
import com.revenuecat.purchases.ui.revenuecatui.helpers.FakePaywallState
import com.revenuecat.purchases.ui.revenuecatui.helpers.PaywallComponentInteractionTracker
import com.revenuecat.purchases.ui.revenuecatui.helpers.nonEmptyMapOf
import com.revenuecat.purchases.ui.revenuecatui.workflow.NavigationDirection
import org.assertj.core.api.Assertions.assertThat
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(qualifiers = "w800dp-h600dp")
internal class WorkflowHeaderFooterLayoutTests {
    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun `Arabic workflow uses RTL in an LTR app when the footer splits`() {
        val state = state(
            preferredLocale = "ar-SA",
            overrides = listOf(
                ComponentOverride(
                    conditions = listOf(WindowWidthRule(GREATER_THAN_OR_EQUAL, 700.0)),
                    properties = PartialStickyFooterComponent(layout = StickyFooterComponent.Layout.SPLIT_TRAILING),
                ),
            ),
            headerHeight = 240u,
            footerStack = StackComponent(
                components = listOf(button("footer")),
                dimension = Dimension.ZLayer(TwoDimensionalAlignment.TOP_LEADING),
            ),
        )
        var width by mutableStateOf(800.dp)
        composeTestRule.setContent {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                Workflow(WorkflowPaywallUiState("step", mapOf("step" to state)), Modifier.width(width).height(600.dp))
            }
        }

        val splitHeader = headerMatchingBody()
        assertThat(splitHeader.width).isEqualTo(paywallBounds().width / 2)
        assertThat(bounds("footer").right).isEqualTo(splitHeader.left)
        assertThat(bounds("footer").top).isEqualTo(splitHeader.top)

        composeTestRule.runOnIdle { width = 600.dp }
        composeTestRule.onNodeWithText("footer").assertExists()
        assertThat(headerMatchingBody().width).isEqualTo(paywallBounds().width)
    }

    @Test
    fun `leaving Arabic header stays in its outgoing body column when entering an English step`() {
        val outgoing = state(layout = StickyFooterComponent.Layout.SPLIT_TRAILING, preferredLocale = "ar-SA")
        val incoming = state(layout = StickyFooterComponent.Layout.SPLIT_TRAILING, hasHeader = false)
        startForwardTransition(outgoing, incoming)
        composeTestRule.mainClock.advanceTimeBy(100)

        val header = bounds("header")
        val paywall = paywallBounds()
        assertThat(header.width).isEqualTo(paywall.width / 2)
        assertThat(header.left).isEqualTo(paywall.center.x)
        composeTestRule.runOnIdle { assertThat(incoming.headerHeightPx).isZero() }
    }

    @Test
    fun `entering workflow header stays clear of the split footer during the transition`() {
        val outgoing = state(hasHeader = false, footerStack = StackComponent(emptyList()))
        val incoming = state(layout = StickyFooterComponent.Layout.SPLIT_TRAILING, headerHeight = 120u)
        startForwardTransition(outgoing, incoming) {
            composeTestRule.onNodeWithText("header").assertDoesNotExist()
        }
        composeTestRule.mainClock.advanceTimeBy(WorkflowTransitionState.SLIDE_DURATION_MS * 2L / 3)

        val paywall = paywallBounds()
        val header = bounds("header")
        val footer = bounds("footer")
        assertThat(header.left).isEqualTo(paywall.left)
        assertThat(header.right).isEqualTo(paywall.center.x)
        assertThat(footer.width).isGreaterThan(0f)
        assertThat(footer.top).isLessThan(header.bottom)
        assertThat(footer.left).isGreaterThan(header.right).isLessThan(paywall.right)
    }

    private fun startForwardTransition(
        outgoing: PaywallState.Loaded.Components,
        incoming: PaywallState.Loaded.Components,
        beforeTransition: () -> Unit = {},
    ) = with(composeTestRule) {
        val steps = mapOf("from" to outgoing, "to" to incoming)
        var workflow by mutableStateOf(WorkflowPaywallUiState("from", steps))
        mainClock.autoAdvance = false
        setContent {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                Workflow(workflow, Modifier.fillMaxSize())
            }
        }
        beforeTransition()
        runOnIdle {
            workflow = WorkflowPaywallUiState(
                "to", steps,
                pendingTransition = WorkflowPendingTransition("from", NavigationDirection.FORWARD, 1),
            )
        }
        mainClock.advanceTimeByFrame()
        waitForIdle()
    }

    @Composable
    private fun Workflow(workflow: WorkflowPaywallUiState, modifier: Modifier) {
        Box(modifier.testTag("paywall")) {
            LoadedWorkflowPaywall(
                workflowState = workflow,
                onTransitionComplete = {},
                clickHandler = {},
                componentInteractionTracker = PaywallComponentInteractionTracker {},
            )
        }
    }

    private fun headerMatchingBody(): Rect {
        val header = bounds("header")
        val body = bounds("body")
        assertThat(header.left).isEqualTo(body.left)
        assertThat(header.width).isEqualTo(body.width)
        assertThat(body.top).isGreaterThanOrEqualTo(header.bottom)
        return header
    }

    private fun paywallBounds() = composeTestRule.onNodeWithTag("paywall").fetchSemanticsNode().boundsInRoot

    private fun bounds(text: String): Rect = composeTestRule.onNodeWithText(text).fetchSemanticsNode().boundsInRoot

    private fun state(
        layout: StickyFooterComponent.Layout = StickyFooterComponent.Layout.NORMAL,
        hasHeader: Boolean = true,
        overrides: List<ComponentOverride<PartialStickyFooterComponent>> = emptyList(),
        headerHeight: UInt = 40u,
        footerStack: StackComponent = StackComponent(listOf(button("footer"))),
        preferredLocale: String? = null,
    ): PaywallState.Loaded.Components {
        val labels = nonEmptyMapOf(
            LocalizationKey("header") to LocalizationData.Text("header"),
            LocalizationKey("body") to LocalizationData.Text("body"),
            LocalizationKey("footer") to LocalizationData.Text("footer"),
        )
        return FakePaywallState(
            components = listOf(button("body")),
            header = if (hasHeader) HeaderComponent(StackComponent(listOf(button("header", headerHeight)))) else null,
            stickyFooter = StickyFooterComponent(footerStack, layout, overrides),
            localizations = nonEmptyMapOf(LocaleId("en_US") to labels, mapOf(LocaleId("ar_SA") to labels)),
            purchases = MockPurchasesType(preferredUILocaleOverride = preferredLocale),
        )
    }

    private fun button(value: String, height: UInt = 40u) = ButtonComponent(
        action = ButtonComponent.Action.RestorePurchases,
        stack = StackComponent(
            components = listOf(TextComponent(
                text = LocalizationKey(value),
                color = ColorScheme(ColorInfo.Hex(0xFF000000.toInt())),
            )),
            size = Size(width = Fill(), height = Fixed(height)),
        ),
    )
}
