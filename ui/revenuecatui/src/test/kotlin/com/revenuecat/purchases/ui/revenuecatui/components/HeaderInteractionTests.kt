package com.revenuecat.purchases.ui.revenuecatui.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.revenuecat.purchases.paywalls.components.ButtonComponent
import com.revenuecat.purchases.paywalls.components.HeaderComponent
import com.revenuecat.purchases.paywalls.components.StackComponent
import com.revenuecat.purchases.paywalls.components.TextComponent
import com.revenuecat.purchases.paywalls.components.common.LocaleId
import com.revenuecat.purchases.paywalls.components.common.LocalizationData
import com.revenuecat.purchases.paywalls.components.common.LocalizationKey
import com.revenuecat.purchases.paywalls.components.properties.ColorInfo
import com.revenuecat.purchases.paywalls.components.properties.ColorScheme
import com.revenuecat.purchases.paywalls.events.PaywallComponentInteractionData
import com.revenuecat.purchases.paywalls.events.PaywallComponentType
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

@RunWith(AndroidJUnit4::class)
internal class HeaderInteractionTests {
    @get:Rule
    val composeTestRule = createComposeRule()

    private val interactions = mutableListOf<PaywallComponentInteractionData>()
    private val tracker = PaywallComponentInteractionTracker { interactions += it }
    private val restoreInteraction = PaywallComponentInteractionData(
        componentType = PaywallComponentType.BUTTON,
        componentName = "header_button",
        componentValue = "restore_purchases",
    )

    @Test
    fun `header button in a standalone paywall is tracked`(): Unit = with(composeTestRule) {
        setContent {
            LoadedPaywallComponents(state = state(), clickHandler = {}, componentInteractionTracker = tracker)
        }

        onNodeWithText("header").performClick()

        runOnIdle { assertThat(interactions).containsExactly(restoreInteraction) }
    }

    @Test
    fun `header button in a flow is tracked`(): Unit = with(composeTestRule) {
        setContent { Workflow(WorkflowPaywallUiState("step", mapOf("step" to state()))) }

        onNodeWithText("header").performClick()

        runOnIdle { assertThat(interactions).containsExactly(restoreInteraction) }
    }

    @Test
    fun `button in a leaving header is not tracked`(): Unit = with(composeTestRule) {
        val steps = mapOf("from" to state(), "to" to state(hasHeader = false))
        var workflow by mutableStateOf(WorkflowPaywallUiState("from", steps))
        mainClock.autoAdvance = false
        setContent { Workflow(workflow) }
        runOnIdle {
            workflow = WorkflowPaywallUiState(
                "to",
                steps,
                pendingTransition = WorkflowPendingTransition("from", NavigationDirection.FORWARD, 1),
            )
        }
        mainClock.advanceTimeByFrame()
        waitForIdle()
        mainClock.advanceTimeBy(100)

        onNodeWithText("header").performClick()
        mainClock.advanceTimeBy(100)

        onNodeWithText("header").assertExists()
        runOnIdle { assertThat(interactions).isEmpty() }
    }

    @Composable
    private fun Workflow(workflow: WorkflowPaywallUiState) = LoadedWorkflowPaywall(
        workflowState = workflow,
        onTransitionComplete = {},
        clickHandler = {},
        componentInteractionTracker = tracker,
    )

    private fun state(hasHeader: Boolean = true): PaywallState.Loaded.Components = FakePaywallState(
        components = listOf(text("body")),
        header = if (hasHeader) {
            HeaderComponent(
                StackComponent(
                    listOf(
                        ButtonComponent(
                            action = ButtonComponent.Action.RestorePurchases,
                            name = "header_button",
                            stack = StackComponent(listOf(text("header"))),
                        ),
                    ),
                ),
            )
        } else {
            null
        },
        localizations = nonEmptyMapOf(
            LocaleId("en_US") to nonEmptyMapOf(
                LocalizationKey("header") to LocalizationData.Text("header"),
                LocalizationKey("body") to LocalizationData.Text("body"),
            ),
        ),
    )

    private fun text(value: String) = TextComponent(
        text = LocalizationKey(value),
        color = ColorScheme(ColorInfo.Hex(0xFF000000.toInt())),
    )
}
