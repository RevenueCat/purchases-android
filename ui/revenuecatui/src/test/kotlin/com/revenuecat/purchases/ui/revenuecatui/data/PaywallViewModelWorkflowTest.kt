@file:OptIn(InternalRevenueCatAPI::class, ExperimentalPreviewRevenueCatUIPurchasesAPI::class)

package com.revenuecat.purchases.ui.revenuecatui.data

import com.revenuecat.purchases.ui.revenuecatui.PaywallMode
import com.revenuecat.purchases.ColorAlias
import android.app.Activity
import android.os.Looper
import androidx.arch.core.executor.testing.InstantTaskExecutorRule
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.revenuecat.purchases.Purchases
import com.revenuecat.purchases.checkpoints.CheckpointResolution
import com.revenuecat.purchases.interfaces.ReceiveCustomerInfoCallback
import com.revenuecat.purchases.ui.revenuecatui.checkpoints.FlowDismissalSource
import com.revenuecat.purchases.ui.revenuecatui.checkpoints.DismissalCompletion
import com.revenuecat.purchases.ui.revenuecatui.checkpoints.ExitOfferDismissalHandoff
import com.revenuecat.purchases.ui.revenuecatui.checkpoints.CheckpointsManager
import com.revenuecat.purchases.ui.revenuecatui.checkpoints.CheckpointResult
import com.revenuecat.purchases.ui.revenuecatui.checkpoints.CheckpointContext
import com.revenuecat.purchases.ui.revenuecatui.checkpoints.CheckpointListener
import com.revenuecat.purchases.ui.revenuecatui.checkpoints.CheckpointListenerEvent
import com.revenuecat.purchases.CacheFetchPolicy
import com.revenuecat.purchases.CustomerInfo
import com.revenuecat.purchases.EntitlementInfo
import com.revenuecat.purchases.InternalRevenueCatAPI
import com.revenuecat.purchases.Offering
import com.revenuecat.purchases.Offerings
import com.revenuecat.purchases.PackageType
import com.revenuecat.purchases.PresentedOfferingContext
import com.revenuecat.purchases.PurchaseResult
import com.revenuecat.purchases.PurchasesAreCompletedBy
import com.revenuecat.purchases.PurchasesError
import com.revenuecat.purchases.PurchasesErrorCode
import com.revenuecat.purchases.PurchasesException
import com.revenuecat.purchases.Store
import com.revenuecat.purchases.models.StoreTransaction
import com.revenuecat.purchases.paywalls.components.PackageComponent
import com.revenuecat.purchases.ui.revenuecatui.CustomVariableValue
import com.revenuecat.purchases.ui.revenuecatui.ExperimentalPreviewRevenueCatUIPurchasesAPI
import com.revenuecat.purchases.common.workflows.PublishedWorkflow
import com.revenuecat.purchases.common.workflows.WorkflowResolution
import com.revenuecat.purchases.common.workflows.WorkflowScreen
import com.revenuecat.purchases.common.workflows.WorkflowScreenType
import com.revenuecat.purchases.common.workflows.WorkflowStep
import com.revenuecat.purchases.common.workflows.WorkflowTrigger
import com.revenuecat.purchases.common.workflows.WorkflowTriggerAction
import com.revenuecat.purchases.common.workflows.WorkflowTriggerType
import com.revenuecat.purchases.common.events.FeatureEvent
import com.revenuecat.purchases.common.localrules.RulesDimensionValue
import com.revenuecat.purchases.common.offlineentitlements.ProductEntitlementMapping
import com.revenuecat.purchases.common.workflows.events.WorkflowEvent
import com.revenuecat.purchases.paywalls.events.ExitOfferType
import com.revenuecat.purchases.paywalls.events.PaywallComponentType
import com.revenuecat.purchases.paywalls.events.PaywallEvent
import com.revenuecat.purchases.paywalls.events.PaywallEventType
import com.revenuecat.purchases.paywalls.components.StackComponent
import com.revenuecat.purchases.paywalls.components.common.Background
import com.revenuecat.purchases.paywalls.components.common.ComponentsConfig
import com.revenuecat.purchases.paywalls.components.common.ExitOffer
import com.revenuecat.purchases.paywalls.components.common.ExitOffers
import com.revenuecat.purchases.paywalls.components.common.LocaleId
import com.revenuecat.purchases.paywalls.components.common.LocalizationData
import com.revenuecat.purchases.paywalls.components.common.LocalizationKey
import com.revenuecat.purchases.paywalls.components.common.PaywallComponentsConfig
import com.revenuecat.purchases.paywalls.components.properties.ColorInfo
import com.revenuecat.purchases.paywalls.components.properties.ColorScheme
import com.revenuecat.purchases.ui.revenuecatui.FlowEvent
import com.revenuecat.purchases.ui.revenuecatui.PaywallInteractionEvent
import com.revenuecat.purchases.ui.revenuecatui.PaywallListener
import com.revenuecat.purchases.ui.revenuecatui.PaywallDismissReason
import com.revenuecat.purchases.ui.revenuecatui.PaywallErrorPresenter
import com.revenuecat.purchases.ui.revenuecatui.PaywallOptions
import com.revenuecat.purchases.ui.revenuecatui.PaywallPurchaseLogic
import com.revenuecat.purchases.ui.revenuecatui.PaywallPurchaseLogicParams
import com.revenuecat.purchases.ui.revenuecatui.PurchaseLogicResult
import com.revenuecat.purchases.ui.revenuecatui.activity.PaywallResult
import com.revenuecat.purchases.ui.revenuecatui.checkpoints.CheckpointFailureKind
import com.revenuecat.purchases.ui.revenuecatui.checkpoints.CheckpointWorkflowPresenter
import com.revenuecat.purchases.ui.revenuecatui.checkpoints.DefaultPaywallPresenter
import com.revenuecat.purchases.ui.revenuecatui.checkpoints.FlowPresentationMode
import com.revenuecat.purchases.ui.revenuecatui.checkpoints.PaywallPresenter
import com.revenuecat.purchases.ui.revenuecatui.checkpoints.ErrorPresenter
import com.revenuecat.purchases.ui.revenuecatui.checkpoints.CheckpointGateContext
import com.revenuecat.purchases.ui.revenuecatui.checkpoints.CheckpointGateOutcome
import com.revenuecat.purchases.ui.revenuecatui.components.style.WebViewComponentStyle
import com.revenuecat.purchases.ui.revenuecatui.components.webview.webViewContextSnapshot
import com.revenuecat.purchases.ui.revenuecatui.utils.Resumable
import com.revenuecat.purchases.ui.revenuecatui.data.testdata.MockResourceProvider
import com.revenuecat.purchases.ui.revenuecatui.data.testdata.TestData
import com.revenuecat.purchases.ui.revenuecatui.helpers.PaywallLegacyComponentInteraction
import com.revenuecat.purchases.ui.revenuecatui.helpers.UiConfig
import com.revenuecat.purchases.ui.revenuecatui.workflow.NavigationDirection
import com.revenuecat.purchases.ui.revenuecatui.helpers.toFlowEvent
import io.mockk.Runs
import io.mockk.clearAllMocks
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.just
import io.mockk.mockk
import io.mockk.mockkStatic
import io.mockk.runs
import io.mockk.unmockkStatic
import io.mockk.verify
import io.mockk.verifyOrder
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineDispatcher
import com.revenuecat.purchases.common.workflows.WorkflowStepID
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import com.revenuecat.purchases.paywalls.components.common.StateDeclaration
import com.revenuecat.purchases.withPresentedCheckpointIdentifier
import kotlinx.serialization.json.JsonPrimitive
import org.assertj.core.api.Assertions.assertThat
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import java.net.URL
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import kotlin.coroutines.CoroutineContext

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(AndroidJUnit4::class)
class PaywallViewModelWorkflowTest {

    @get:Rule
    var instantExecutorRule = InstantTaskExecutorRule()

    private val testDispatcher = StandardTestDispatcher()

    private lateinit var purchases: PurchasesType

    // Both steps share one offering; screen1 and screen2 differ only by ID.
    private val offeringId = "test_offering"
    private val screenId1 = "screen-1"
    private val screenId2 = "screen-2"

    private val defaultLocaleId = LocaleId("en_US")
    private val localizations = mapOf(
        defaultLocaleId to mapOf(
            LocalizationKey("dummy_text") to LocalizationData.Text("dummy"),
        ),
    )
    private val componentsConfig = ComponentsConfig(
        base = PaywallComponentsConfig(
            // At least one PackageComponent is required for calculateState to produce
            // PaywallState.Loaded.Components instead of PaywallState.Error.
            stack = StackComponent(components = listOf(TestData.Components.monthlyPackageComponent)),
            background = Background.Color(ColorScheme(light = ColorInfo.Hex(Color.White.toArgb()))),
            stickyFooter = null,
        ),
    )

    private fun makeScreen(screenId: String) = WorkflowScreen(
        name = screenId,
        templateName = "template_v2",
        revision = 1,
        assetBaseURL = URL("https://assets.pawwalls.com"),
        componentsConfig = componentsConfig,
        componentsLocalizations = localizations,
        defaultLocaleIdentifier = defaultLocaleId,
        offeringIdentifier = offeringId,
    )

    private val step1 = WorkflowStep(
        id = "step-1",
        type = "screen",
        screenId = screenId1,
        triggers = listOf(
            WorkflowTrigger(
                name = "Next",
                type = WorkflowTriggerType.ON_PRESS,
                actionId = "action-next",
                componentId = "btn-next",
            ),
        ),
        triggerActions = mapOf("action-next" to WorkflowTriggerAction.Step(stepId = "step-2")),
        paramValues = offeringParams(offeringId),
    )
    private val step2 = WorkflowStep(
        id = "step-2",
        type = "screen",
        screenId = screenId2,
        triggers = emptyList(),
        triggerActions = emptyMap(),
        paramValues = offeringParams(offeringId),
    )

    // Two-package fixture: monthly (default) + annual, for propagation tests.
    private val annualPackageComponent = PackageComponent(
        packageId = PackageType.ANNUAL.identifier!!,
        isSelectedByDefault = false,
        stack = StackComponent(components = emptyList()),
    )
    // PackageComponent uses @Poko (not a data class), so reconstruct rather than .copy().
    private val monthlyPackageComponentDefault = PackageComponent(
        packageId = PackageType.MONTHLY.identifier!!,
        isSelectedByDefault = true,
        stack = StackComponent(components = emptyList()),
    )
    private val twoPackageComponentsConfig = ComponentsConfig(
        base = PaywallComponentsConfig(
            stack = StackComponent(
                components = listOf(monthlyPackageComponentDefault, annualPackageComponent),
            ),
            background = Background.Color(ColorScheme(light = ColorInfo.Hex(Color.White.toArgb()))),
            stickyFooter = null,
        ),
    )

    // Component config with NO PackageComponent — simulates an early "info" screen.
    private val noPackagesComponentsConfig = ComponentsConfig(
        base = PaywallComponentsConfig(
            stack = StackComponent(components = emptyList()),
            background = Background.Color(ColorScheme(light = ColorInfo.Hex(Color.White.toArgb()))),
            stickyFooter = null,
        ),
    )

    @Test
    fun `a step that only branches does not report itself as the last step`() {
        val captured = mutableListOf<FeatureEvent>()
        every { purchases.track(any()) } answers { captured.add(firstArg()) }

        // Counting Step actions alone would read this as terminal.
        val branchStep = step1.copy(
            triggerActions = mapOf(
                "action-next" to WorkflowTriggerAction.Branch(
                    routes = emptyList(),
                    fallbackStepId = "step-2",
                ),
            ),
        )
        val wfl = workflow.copy(steps = mapOf("step-1" to branchStep, "step-2" to step2))

        val vm = createVm()
        vm.startWorkflowPresentationFromResult(wfl, testOfferings, null, uiConfig)

        val started = captured.filterIsInstance<WorkflowEvent.StepStarted>()
        assertThat(started).hasSize(1)
        assertThat(started.first().isLastStep).isFalse
    }

    @Test
    fun `a colour rebuild does not resolve a step's branches again`() {
        var resolves = 0
        coEvery { purchases.resolveBranches(any(), any(), any()) } answers {
            resolves++
            mapOf("action-next" to "step-2")
        }
        val branchStep = step1.copy(
            triggerActions = mapOf(
                "action-next" to WorkflowTriggerAction.Branch(routes = emptyList(), fallbackStepId = "step-2"),
            ),
        )
        val wfl = workflow.copy(steps = mapOf("step-1" to branchStep, "step-2" to step2))

        val vm = createVm()
        vm.startWorkflowPresentationFromResult(wfl, testOfferings, null, uiConfig)
        testDispatcher.scheduler.advanceUntilIdle()
        assertThat(resolves).isOne()

        // The same visit: re-resolving here would cancel the answer in flight and could route elsewhere.
        vm.refreshStateIfColorsChanged(
            colorScheme = TestData.Constants.currentColorScheme.copy(primary = Color.Black),
            isDark = true,
        )
        testDispatcher.scheduler.advanceUntilIdle()

        assertThat(resolves).isOne()
    }

    @Test
    fun `an audience-routed first step shows a skeleton until the branch resolves`() {
        val gate = CompletableDeferred<WorkflowStepID>()
        coEvery { purchases.resolveBranch(any(), any(), any()) } coAnswers { gate.await() }
        val wfl = workflow.copy(
            steps = mapOf("step-1" to step1, "step-2" to step2.copy(paramValues = offeringParams(exitOfferingId))),
            initialTrigger = WorkflowTriggerAction.Branch(routes = emptyList(), fallbackStepId = "step-1"),
        )

        val vm = createVm()
        vm.startWorkflowPresentationFromResult(wfl, testOfferingsWithExitOffer, null, uiConfig)
        testDispatcher.scheduler.advanceUntilIdle()

        // Nothing is known yet, so the fallback renders as a skeleton and does not count as a real visit.
        assertThat(vm.workflowState.value?.isSkeleton).isTrue
        assertThat(vm.displayedOffering).isNull()
        assertThat(vm.workflowState.value?.currentStepId).isEqualTo("step-1")

        gate.complete("step-2")
        testDispatcher.scheduler.advanceUntilIdle()

        assertThat(vm.workflowState.value?.isSkeleton).isFalse
        assertThat(vm.displayedOffering?.identifier).isEqualTo(exitOfferingId)
        assertThat(vm.workflowState.value?.currentStepId).isEqualTo("step-2")
    }

    @Test
    fun `displayed offering follows the rendered step through forward and back transitions`() {
        val alternateStep = step2.copy(paramValues = offeringParams(exitOfferingId))
        val wfl = workflow.copy(steps = mapOf("step-1" to step1, "step-2" to alternateStep))
        val vm = createVm()
        assertThat(vm.displayedOffering).isNull()
        vm.startWorkflowPresentationFromResult(wfl, testOfferingsWithExitOffer, null, uiConfig)
        assertThat(vm.displayedOffering?.identifier).isEqualTo(offeringId)

        vm.handleWorkflowAction("btn-next", WorkflowTriggerType.ON_PRESS)

        assertThat(vm.workflowState.value?.pendingTransition).isNotNull
        assertThat(vm.displayedOffering?.identifier).isEqualTo(exitOfferingId)
        vm.onTransitionComplete(vm.workflowState.value!!.pendingTransition!!.id)
        assertThat(vm.displayedOffering?.identifier).isEqualTo(exitOfferingId)
        assertThat(vm.handleBackNavigation()).isTrue
        assertThat(vm.displayedOffering?.identifier).isEqualTo(offeringId)
    }

    @Test
    fun `displayed offering is absent when a load error hides the workflow`() {
        val vm = createVm()
        vm.startWorkflowPresentationFromResult(fetchResult, testOfferings, null, uiConfig)
        assertThat(vm.displayedOffering?.identifier).isEqualTo(offeringId)
        coEvery { purchases.awaitOfferings() } throws PurchasesException(
            PurchasesError(PurchasesErrorCode.NetworkError, "Could not reload offerings"),
        )

        vm.updateOptions(
            PaywallOptions.Builder(dismissRequest = {})
                .setShouldDisplayDismissButton(true)
                .build(),
        )
        testDispatcher.scheduler.advanceUntilIdle()

        assertThat(vm.state.value).isInstanceOf(PaywallState.Error::class.java)
        assertThat(vm.workflowState.value).isNotNull
        assertThat(vm.displayedOffering).isNull()
    }

    @Test
    fun `custom variables changing with the gate context reload the workflow`() {
        val vm = createVm()
        vm.startWorkflowPresentationFromResult(fetchResult, testOfferings, null, uiConfig)
        testDispatcher.scheduler.advanceUntilIdle()
        coEvery { purchases.awaitOfferings() } throws PurchasesException(
            PurchasesError(PurchasesErrorCode.NetworkError, "Could not reload offerings"),
        )

        vm.updateOptions(
            PaywallOptions.Builder(dismissRequest = {})
                .setCustomVariables(mapOf("tier" to CustomVariableValue.String("gold")))
                .setCheckpointGateContext(CheckpointGateContext {})
                .build(),
        )
        testDispatcher.scheduler.advanceUntilIdle()

        // Only a reload applies the new gate context, and here the reload fails.
        assertThat(vm.state.value).isInstanceOf(PaywallState.Error::class.java)
    }

    @Test
    fun `custom variables changing after a load error reload instead of redrawing the old step`() {
        val vm = createVm()
        vm.startWorkflowPresentationFromResult(fetchResult, testOfferings, null, uiConfig)
        coEvery { purchases.awaitOfferings() } throws PurchasesException(
            PurchasesError(PurchasesErrorCode.NetworkError, "Could not reload offerings"),
        )
        vm.updateOptions(PaywallOptions.Builder(dismissRequest = {}).setShouldDisplayDismissButton(true).build())
        testDispatcher.scheduler.advanceUntilIdle()

        vm.updateOptions(
            PaywallOptions.Builder(dismissRequest = {})
                .setShouldDisplayDismissButton(true)
                .setCustomVariables(mapOf("tier" to CustomVariableValue.String("gold")))
                .build(),
        )
        testDispatcher.scheduler.advanceUntilIdle()

        assertThat(vm.state.value).isInstanceOf(PaywallState.Error::class.java)
        coVerify(exactly = 2) { purchases.awaitOfferings() }
    }

    @Test
    fun `a first step with no branch renders straight away`() {
        val vm = createVm()
        vm.startWorkflowPresentationFromResult(fetchResult, testOfferings, null, uiConfig)
        testDispatcher.scheduler.advanceUntilIdle()

        assertThat(vm.workflowState.value?.isSkeleton).isFalse
        assertThat(vm.workflowState.value?.currentStepId).isEqualTo("step-1")
        coVerify(exactly = 0) { purchases.resolveBranch(any(), any(), any()) }
    }

    @Test
    fun `a skeleton does not record a paywall impression for a step nobody reached`() {
        val captured = mutableListOf<FeatureEvent>()
        every { purchases.track(any()) } answers { captured.add(firstArg()) }
        val gate = CompletableDeferred<WorkflowStepID>()
        coEvery { purchases.resolveBranch(any(), any(), any()) } coAnswers { gate.await() }
        val wfl = workflow.copy(
            initialTrigger = WorkflowTriggerAction.Branch(routes = emptyList(), fallbackStepId = "step-1"),
        )

        val vm = createVm()
        vm.startWorkflowPresentationFromResult(wfl, testOfferings, null, uiConfig)
        testDispatcher.scheduler.advanceUntilIdle()
        vm.trackPaywallImpressionIfNeeded()

        assertThat(captured.filterIsInstance<PaywallEvent>()).isEmpty()

        // The branch lands on its own fallback, which is the usual no-match outcome.
        gate.complete("step-1")
        testDispatcher.scheduler.advanceUntilIdle()

        // Composition asks again once the real step is on screen, and that one must land.
        vm.trackPaywallImpressionIfNeeded()
        assertThat(captured.filterIsInstance<PaywallEvent>()).hasSize(1)
    }

    @Test
    fun `a colour rebuild during the wait keeps the skeleton`() {
        val gate = CompletableDeferred<WorkflowStepID>()
        var resolves = 0
        coEvery { purchases.resolveBranch(any(), any(), any()) } coAnswers { resolves++; gate.await() }
        val wfl = workflow.copy(
            initialTrigger = WorkflowTriggerAction.Branch(routes = emptyList(), fallbackStepId = "step-1"),
        )

        val vm = createVm()
        vm.startWorkflowPresentationFromResult(wfl, testOfferings, null, uiConfig)
        testDispatcher.scheduler.advanceUntilIdle()

        vm.refreshStateIfColorsChanged(
            colorScheme = TestData.Constants.currentColorScheme.copy(primary = Color.Black),
            isDark = true,
        )
        testDispatcher.scheduler.advanceUntilIdle()

        // The live fallback takes taps on a screen the audience can still route away from.
        assertThat(vm.workflowState.value?.isSkeleton).isTrue
        assertThat(resolves).isOne()

        gate.complete("step-1")
        testDispatcher.scheduler.advanceUntilIdle()
    }

    @Test
    fun `a dismiss while the skeleton is up attributes no step to the fallback`() {
        val captured = mutableListOf<FeatureEvent>()
        every { purchases.track(any()) } answers { captured.add(firstArg()) }
        val gate = CompletableDeferred<WorkflowStepID>()
        coEvery { purchases.resolveBranch(any(), any(), any()) } coAnswers { gate.await() }
        val wfl = workflow.copy(
            initialTrigger = WorkflowTriggerAction.Branch(routes = emptyList(), fallbackStepId = "step-1"),
        )

        val vm = createVm()
        vm.startWorkflowPresentationFromResult(wfl, testOfferings, null, uiConfig)
        testDispatcher.scheduler.advanceUntilIdle()
        vm.closePaywall()
        testDispatcher.scheduler.advanceUntilIdle()

        // Nobody saw step-1, so it completed nothing.
        assertThat(captured.filterIsInstance<WorkflowEvent.StepCompleted>()).isEmpty()

        gate.complete("step-1")
        testDispatcher.scheduler.advanceUntilIdle()
    }

    @Test
    fun `checkpoint presentation supplies the identifier to the initial branch and branches after navigation`() = runTest {
        val initialBranch = WorkflowTriggerAction.Branch(routes = emptyList(), fallbackStepId = step2.id)
        val nextBranch = WorkflowTriggerAction.Branch(routes = emptyList(), fallbackStepId = step1.id)
        val firstStep = step1.copy(triggerActions = mapOf("action-next" to nextBranch))
        val branchedWorkflow = workflow.copy(
            initialTrigger = initialBranch,
            steps = mapOf(step1.id to firstStep, step2.id to step2),
        )
        coEvery { purchases.resolveBranch(initialBranch, any(), "settings") } returns step1.id
        coEvery { purchases.resolveBranches(firstStep, any(), "settings") } returns mapOf("action-next" to step2.id)

        val vm = createInjectedWorkflowVm(null, branchedWorkflow, entryCheckpointIdentifier = "settings")
        assertThat(vm.workflowState.value?.currentStepId).isEqualTo(step1.id)
        vm.handleWorkflowAction("btn-next", WorkflowTriggerType.ON_PRESS)
        assertThat(vm.workflowState.value?.currentStepId).isEqualTo(step2.id)
        assertThat(vm.handleBackNavigation()).isTrue()
        advanceUntilIdle()
        vm.handleWorkflowAction("btn-next", WorkflowTriggerType.ON_PRESS)
        assertThat(vm.workflowState.value?.currentStepId).isEqualTo(step2.id)
    }

    @Test
    fun `presenting the same offering from another checkpoint updates the branch`() = runTest {
        val branch = WorkflowTriggerAction.Branch(routes = emptyList(), fallbackStepId = step1.id)
        coEvery {
            purchases.resolveWorkflowForPresentation(match { it.identifier == offeringId })
        } returns WorkflowResolution.Found(workflow.id)
        coEvery { purchases.awaitGetWorkflow(workflow.id) } returns workflow.copy(initialTrigger = branch)
        coEvery { purchases.awaitGetUiConfig() } returns uiConfig
        coEvery { purchases.awaitOfferings() } returns testOfferings
        coEvery { purchases.resolveBranch(branch, any(), any()) } returns step1.id
        coEvery { purchases.resolveBranch(branch, any(), "settings") } returns step2.id
        val vm = createVm()
        advanceUntilIdle()

        fun optionsFor(checkpoint: String): PaywallOptions {
            val offering = testOffering.withPresentedCheckpointIdentifier(checkpoint, traceId = null)
            return PaywallOptions.Builder(dismissRequest = {}).setOffering(offering).build()
        }
        val settings = optionsFor("settings")
        val profile = optionsFor("profile")

        vm.updateOptions(settings)
        advanceUntilIdle()
        assertThat(vm.workflowState.value?.currentStepId).isEqualTo(step2.id)

        vm.updateOptions(profile)
        advanceUntilIdle()
        assertThat(vm.workflowState.value?.currentStepId).isEqualTo(step1.id)
        coVerify { purchases.resolveBranch(branch, any(), "profile") }

        vm.updateOptions(settings)
        advanceUntilIdle()
        assertThat(vm.workflowState.value?.currentStepId).isEqualTo(step2.id)
        coVerify(exactly = 2) { purchases.resolveBranch(branch, any(), "settings") }

        val direct = PaywallOptions.Builder(dismissRequest = {}).setOffering(testOffering).build()
        vm.updateOptions(direct)
        advanceUntilIdle()
        coVerify { purchases.resolveBranch(branch, any(), null) }
        assertThat(vm.workflowState.value?.currentStepId).isEqualTo(step1.id)
    }

    @Test
    fun `the step a branch picks reports itself as the first step`() {
        val captured = mutableListOf<FeatureEvent>()
        every { purchases.track(any()) } answers { captured.add(firstArg()) }
        coEvery { purchases.resolveBranch(any(), any(), any()) } returns "step-2"
        val wfl = workflow.copy(
            initialTrigger = WorkflowTriggerAction.Branch(routes = emptyList(), fallbackStepId = "step-1"),
        )

        val vm = createVm()
        vm.startWorkflowPresentationFromResult(wfl, testOfferings, null, uiConfig)
        testDispatcher.scheduler.advanceUntilIdle()

        // step-2 is not initialStepId, but it is the first screen the user sees.
        val started = captured.filterIsInstance<WorkflowEvent.StepStarted>().single()
        assertThat(started.stepId).isEqualTo("step-2")
        assertThat(started.isFirstStep).isTrue
    }

    @Test
    fun `a step routed past the package step still gets its default package`() {
        val (base, offerings) = makeContextPackageWorkflow()
        // The package step is also the first step, so nothing else prebuilds it.
        val wfl = base.copy(
            initialStepId = "step-2",
            initialTrigger = WorkflowTriggerAction.Branch(routes = emptyList(), fallbackStepId = "step-2"),
        )
        coEvery { purchases.resolveBranch(any(), any(), any()) } returns "step-1"

        val vm = createVm()
        vm.startWorkflowPresentationFromResult(wfl, offerings, null, uiConfig)
        testDispatcher.scheduler.advanceUntilIdle()

        val routed = vm.workflowState.value?.stepStates?.get("step-1")
        assertThat(routed?.selectedPackageInfo?.rcPackage?.identifier)
            .isEqualTo(PackageType.MONTHLY.identifier)
    }

    @Test
    fun `a broken fallback step does not stop the step the branch picks`() {
        // step-1 has no screen, so it cannot render. The audience routes past it.
        val wfl = workflow.copy(
            screens = mapOf(screenId2 to makeScreen(screenId2)),
            initialTrigger = WorkflowTriggerAction.Branch(routes = emptyList(), fallbackStepId = "step-1"),
        )
        coEvery { purchases.resolveBranch(any(), any(), any()) } returns "step-2"

        val vm = createVm()
        vm.startWorkflowPresentationFromResult(wfl, testOfferings, null, uiConfig)
        testDispatcher.scheduler.advanceUntilIdle()

        assertThat(vm.workflowState.value?.currentStepId).isEqualTo("step-2")
        assertThat(vm.workflowState.value?.isSkeleton).isFalse
    }

    @Test
    fun `a key two screens declare differently resolves by screen id, not by build order`() {
        // screen-1 sorts first, so its default wins wherever the workflow starts.
        val declared = { value: String ->
            mapOf("tier" to StateDeclaration(StateDeclaration.ValueType.STRING, JsonPrimitive(value)))
        }
        // Starting on step-2, and it is also the package step, so nothing builds screen-1 first.
        val wfl = workflow.copy(
            initialStepId = "step-2",
            singleStepFallbackId = "step-2",
            screens = mapOf(
                screenId1 to makeScreen(screenId1).copy(stateDeclarations = declared("one")),
                screenId2 to makeScreen(screenId2).copy(stateDeclarations = declared("two")),
            ),
        )

        val vm = createVm()
        vm.startWorkflowPresentationFromResult(wfl, testOfferings, null, uiConfig)
        testDispatcher.scheduler.advanceUntilIdle()

        val state = vm.workflowState.value?.stepStates?.get("step-2") as PaywallState.Loaded.Components
        assertThat(state.stateStore.currentValueOrDefault("tier")).isEqualTo(JsonPrimitive("one"))
    }

    private fun makeTwoPackageWorkflow(): Pair<PublishedWorkflow, Offerings> {
        val screen1 = makeScreen(screenId1).copy(componentsConfig = twoPackageComponentsConfig)
        val screen2 = makeScreen(screenId2).copy(componentsConfig = twoPackageComponentsConfig)
        val wfl = workflow.copy(
            screens = mapOf(screenId1 to screen1, screenId2 to screen2),
        )
        val offering = Offering(
            identifier = offeringId,
            serverDescription = "",
            metadata = emptyMap(),
            availablePackages = listOf(TestData.Packages.monthly, TestData.Packages.annual),
            paywallComponents = null,
            webCheckoutURL = null,
        )
        val offerings = Offerings(offering, mapOf(offeringId to offering))
        return wfl to offerings
    }

    private fun offeringParams(offeringId: String): Map<String, JsonObject> =
        mapOf("offering" to JsonObject(mapOf("identifier" to JsonPrimitive(offeringId))))

    private fun screenTypeMetadata(vararg types: String): JsonObject =
        JsonObject(mapOf(WorkflowScreenType.METADATA_KEY to JsonArray(types.map { JsonPrimitive(it) })))

    private fun makeContextPackageWorkflow(): Pair<PublishedWorkflow, Offerings> {
        val earlyScreen = makeScreen(screenId1).copy(
            componentsConfig = noPackagesComponentsConfig,
            offeringIdentifier = null,
        )
        val terminalScreen = makeScreen(screenId2).copy(componentsConfig = twoPackageComponentsConfig)

        val earlyStep = WorkflowStep(
            id = "step-1",
            type = "screen",
            screenId = screenId1,
            triggers = listOf(
                WorkflowTrigger(
                    name = "Next",
                    type = WorkflowTriggerType.ON_PRESS,
                    actionId = "action-next",
                    componentId = "btn-next",
                ),
            ),
            triggerActions = mapOf("action-next" to WorkflowTriggerAction.Step(stepId = "step-2")),
            // Neither this step nor its screen names an offering, so it renders without one.
            paramValues = emptyMap(),
            // Context (non-paywall) step: tagged with an empty screen_type so it suppresses paywall events.
            metadata = screenTypeMetadata(),
        )
        val terminalStep = WorkflowStep(
            id = "step-2",
            type = "screen",
            screenId = screenId2,
            triggers = emptyList(),
            triggerActions = emptyMap(),
            paramValues = offeringParams(offeringId),
            // Paywall step: tagged so it reports paywall events.
            metadata = screenTypeMetadata(WorkflowScreenType.PAYWALL),
        )
        val wfl = workflow.copy(
            steps = mapOf("step-1" to earlyStep, "step-2" to terminalStep),
            screens = mapOf(screenId1 to earlyScreen, screenId2 to terminalScreen),
            singleStepFallbackId = "step-2",
        )
        val offering = Offering(
            identifier = offeringId,
            serverDescription = "",
            metadata = emptyMap(),
            availablePackages = listOf(TestData.Packages.monthly, TestData.Packages.annual),
            paywallComponents = null,
            webCheckoutURL = null,
        )
        val offerings = Offerings(offering, mapOf(offeringId to offering))
        return wfl to offerings
    }

    // PublishedWorkflow no longer carries its own ui_config: startWorkflowPresentationFromResult now takes it
    // as a separate argument (mirroring purchases.awaitGetUiConfig() in the real fetch path). Reuse the same
    // fixture across every direct-injection call site below so screens keep resolving their variable
    // localizations the way they did when this lived on the workflow itself.
    private val uiConfig = UiConfig()

    private val workflow = PublishedWorkflow(
        id = "wfl-test",
        displayName = "Test",
        initialStepId = "step-1",
        steps = mapOf("step-1" to step1, "step-2" to step2),
        screens = mapOf(screenId1 to makeScreen(screenId1), screenId2 to makeScreen(screenId2)),
        metadata = emptyMap(),
        singleStepFallbackId = "step-1",
    )
    private val fetchResult = workflow

    private val testOffering = Offering(
        identifier = offeringId,
        serverDescription = "",
        metadata = emptyMap(),
        availablePackages = listOf(TestData.Packages.monthly),
        paywallComponents = null,
        webCheckoutURL = null,
    )
    private val testOfferings = Offerings(testOffering, mapOf(offeringId to testOffering))

    private val exitOfferingId = "exit-offering-id"
    private val exitOffering = Offering(
        identifier = exitOfferingId,
        serverDescription = "",
        metadata = emptyMap(),
        availablePackages = listOf(TestData.Packages.monthly),
        paywallComponents = null,
        webCheckoutURL = null,
    )
    private val testOfferingsWithExitOffer = Offerings(
        testOffering,
        mapOf(offeringId to testOffering, exitOfferingId to exitOffering),
    )

    private fun makeScreenWithExitOffer(screenId: String) = WorkflowScreen(
        name = screenId,
        templateName = "template_v2",
        revision = 1,
        assetBaseURL = URL("https://assets.pawwalls.com"),
        componentsConfig = componentsConfig,
        componentsLocalizations = localizations,
        defaultLocaleIdentifier = defaultLocaleId,
        offeringIdentifier = offeringId,
        exitOffers = ExitOffers(dismiss = ExitOffer(offeringId = exitOfferingId)),
    )

    private val workflowWithExitOffer = PublishedWorkflow(
        id = "wfl-test-exit",
        displayName = "Test Exit",
        initialStepId = "step-1",
        steps = mapOf("step-1" to step1, "step-2" to step2),
        screens = mapOf(
            screenId1 to makeScreen(screenId1),
            screenId2 to makeScreenWithExitOffer(screenId2),
        ),
        metadata = emptyMap(),
        singleStepFallbackId = "step-2",
    )
    private val fetchResultWithExitOffer = workflowWithExitOffer

    private val singleStep = WorkflowStep(
        id = "step-only",
        type = "screen",
        screenId = screenId1,
        triggers = emptyList(),
        triggerActions = emptyMap(),
        paramValues = offeringParams(offeringId),
    )

    private val singleStepWorkflowWithExitOffer = PublishedWorkflow(
        id = "wfl-single",
        displayName = "Single Step",
        initialStepId = "step-only",
        steps = mapOf("step-only" to singleStep),
        screens = mapOf(screenId1 to makeScreenWithExitOffer(screenId1)),
        metadata = emptyMap(),
        singleStepFallbackId = "step-only",
    )
    private val singleStepFetchResultWithExitOffer = singleStepWorkflowWithExitOffer

    // Exit offer is on step-1's screen, not step-2's (the terminal step). Without
    // single_step_fallback_id, the traversal would land on step-2 and miss the exit offer.
    private val workflowWithFallbackPointingToFirstStep = PublishedWorkflow(
        id = "wfl-fallback",
        displayName = "Fallback Test",
        initialStepId = "step-1",
        steps = mapOf("step-1" to step1, "step-2" to step2),
        screens = mapOf(
            screenId1 to makeScreenWithExitOffer(screenId1),
            screenId2 to makeScreen(screenId2),
        ),
        metadata = emptyMap(),
        singleStepFallbackId = "step-1",
    )
    private val fetchResultWithFallback = workflowWithFallbackPointingToFirstStep

    // An offering with no packages — validateStep passes but calculateState returns PaywallState.Error.
    private val emptyOfferingId = "empty_offering"
    private val emptyOffering = Offering(
        identifier = emptyOfferingId,
        serverDescription = "",
        metadata = emptyMap(),
        availablePackages = emptyList(),
        paywallComponents = null,
        webCheckoutURL = null,
    )
    private val testOfferingsWithEmpty = Offerings(
        testOffering,
        mapOf(offeringId to testOffering, emptyOfferingId to emptyOffering),
    )

    private val screenEmptyId = "screen-empty"
    private val screenWithEmptyOffering = WorkflowScreen(
        name = "screen-empty",
        templateName = "template_v2",
        revision = 1,
        assetBaseURL = URL("https://assets.pawwalls.com"),
        componentsConfig = componentsConfig,
        componentsLocalizations = localizations,
        defaultLocaleIdentifier = defaultLocaleId,
    )

    private val step3EmptyOffering = WorkflowStep(
        id = "step-3",
        type = "screen",
        screenId = screenEmptyId,
        triggers = emptyList(),
        triggerActions = emptyMap(),
        paramValues = offeringParams(emptyOfferingId),
    )

    private val step1ToStep3 = WorkflowStep(
        id = "step-1",
        type = "screen",
        screenId = screenId1,
        triggers = listOf(
            WorkflowTrigger(
                name = "Next",
                type = WorkflowTriggerType.ON_PRESS,
                actionId = "action-next",
                componentId = "btn-next",
            ),
        ),
        triggerActions = mapOf("action-next" to WorkflowTriggerAction.Step(stepId = "step-3")),
        paramValues = offeringParams(offeringId),
    )

    private val screenWithEmptyOffering2 = WorkflowScreen(
        name = "screen-empty-initial",
        templateName = "template_v2",
        revision = 1,
        assetBaseURL = URL("https://assets.pawwalls.com"),
        componentsConfig = componentsConfig,
        componentsLocalizations = localizations,
        defaultLocaleIdentifier = defaultLocaleId,
    )

    private val step1WithEmptyOffering = WorkflowStep(
        id = "step-1",
        type = "screen",
        screenId = "screen-empty-initial",
        triggers = emptyList(),
        triggerActions = emptyMap(),
        paramValues = offeringParams(emptyOfferingId),
    )

    private val workflowFailingInitial = PublishedWorkflow(
        id = "wfl-failing",
        displayName = "Failing",
        initialStepId = "step-1",
        steps = mapOf("step-1" to step1WithEmptyOffering),
        screens = mapOf("screen-empty-initial" to screenWithEmptyOffering2),
        metadata = emptyMap(),
    )
    private val fetchResultFailingInitial = workflowFailingInitial

    private val workflowToError = PublishedWorkflow(
        id = "wfl-to-error",
        displayName = "Test",
        initialStepId = "step-1",
        steps = mapOf("step-1" to step1ToStep3, "step-3" to step3EmptyOffering),
        screens = mapOf(screenId1 to makeScreen(screenId1), screenEmptyId to screenWithEmptyOffering),
        metadata = emptyMap(),
    )
    private val fetchResultToError = workflowToError


    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
        purchases = mockk {
            every { flowDismissalWork(any(), any()) } returns null
            every { storefrontCountryCode } returns "US"
            every { appUserID } returns "user-a"
            every { preferredUILocaleOverride } returns null
            every { purchasesAreCompletedBy } returns PurchasesAreCompletedBy.REVENUECAT
            every { track(any()) } just Runs
            coEvery { awaitOfferings() } returns testOfferings
            coEvery { awaitWorkflowBlobRef(any()) } returns null
            coEvery { awaitCustomerInfo(any()) } returns mockk {
                every { activeSubscriptions } returns setOf()
                every { nonSubscriptionTransactions } returns listOf()
                every { entitlements.active } returns emptyMap()
            }
        }
        coEvery { purchases.awaitPaywallPurchase(any(), any()) } coAnswers {
            purchases.awaitPurchase(firstArg())
        }
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
        clearAllMocks()
    }

    private fun createVm(
        dismissRequest: () -> Unit = {},
        dismissRequestWithExitOffering: ((Offering?, PaywallResult?, PaywallDismissReason) -> Unit)? = null,
        listener: PaywallListener? = null,
        errorPresenter: PaywallErrorPresenter? = null,
        gateContext: CheckpointGateContext? = null,
        purchaseLogic: PaywallPurchaseLogic? = null,
        shouldDisplayBlock: ((CustomerInfo) -> Boolean)? = null,
        exitOfferHandoff: ((DismissalCompletion) -> Unit)? = null,
        mode: PaywallMode = PaywallMode.default,
    ): PaywallViewModelImpl {
        val builder = PaywallOptions.Builder(dismissRequest = dismissRequest).setMode(mode)
        dismissRequestWithExitOffering?.let { builder.setDismissRequestWithExitOffering(it) }
        listener?.let { builder.setListener(it) }
        errorPresenter?.let { builder.setErrorPresenter(it) }
        builder.setOnExitOfferDismissalHandoff(exitOfferHandoff)
        builder.setCheckpointGateContext(gateContext)
        builder.setPurchaseLogic(purchaseLogic)
        return PaywallViewModelImpl(
            resourceProvider = MockResourceProvider(),
            purchases = purchases,
            options = builder.build(),
            colorScheme = TestData.Constants.currentColorScheme,
            isDarkMode = false,
            shouldDisplayBlock = shouldDisplayBlock,
            // Run the step-state pre-warm on the test scheduler so advanceUntilIdle() awaits it
            // instead of it escaping to Dispatchers.Default and resuming after resetMain().
            backgroundDispatcher = testDispatcher,
        )
    }

    private fun TestScope.createInjectedWorkflowVm(
        traceId: String?,
        injectedWorkflow: PublishedWorkflow = workflow,
        workflowBlobRef: String? = null,
        entryCheckpointIdentifier: String? = null,
    ): PaywallViewModelImpl {
        val vm = PaywallViewModelImpl(
            resourceProvider = MockResourceProvider(),
            purchases = purchases,
            options = PaywallOptions.Builder(dismissRequest = {})
                .injectedWorkflow(
                    injectedWorkflow, testOfferings, uiConfig, traceId, workflowBlobRef,
                    entryCheckpointIdentifier,
                )
                .build(),
            colorScheme = TestData.Constants.currentColorScheme,
            isDarkMode = false,
            shouldDisplayBlock = null,
            backgroundDispatcher = testDispatcher,
        )
        advanceUntilIdle()
        return vm
    }

    private fun makeListener(): PaywallListener = mockk {
        every { onPurchasePackageInitiated(any(), any()) } answers {
            val resume = secondArg<Resumable>()
            resume(true)
        }
        every { onRestoreInitiated(any()) } answers {
            val resume = firstArg<Resumable>()
            resume(true)
        }
        every { onPurchaseStarted(any()) } just runs
        every { onPurchaseCompleted(any(), any()) } just runs
        every { onPurchaseCancelled() } just runs
        every { onPurchaseError(any()) } just runs
        every { onRestoreStarted() } just runs
        every { onRestoreCompleted(any()) } just runs
        every { onRestoreError(any()) } just runs
        every { onFlowEvent(any()) } just runs
    }

    private fun WorkflowStep.withHardGate() = copy(paramValues = paramValues + ("gating" to JsonObject(mapOf(
        "type" to JsonPrimitive("hard"),
        "entitlement_identifiers" to JsonArray(listOf(JsonPrimitive("pro"), JsonPrimitive("premium"))),
    ))))

    private fun gatedCustomerInfo(vararg entitlements: String): CustomerInfo = mockk {
        every { this@mockk.entitlements.active } returns entitlements.associateWith { mockk() }
    }

    private fun PaywallViewModelImpl.startHardGate() {
        startWorkflowPresentationFromResult(
            workflow.copy(steps = mapOf(step1.id to step1.withHardGate(), step2.id to step2)),
            testOfferings, null, uiConfig,
        )
        runGateRead()
    }

    /** The customer read when a gate is reached. */
    private fun customerHasEntitlements(vararg ids: String) {
        coEvery { purchases.awaitCustomerInfo(CacheFetchPolicy.CACHED_OR_FETCHED) } returns
            gatedCustomerInfo(*ids)
    }

    /** Lets the customer read of a gate being entered land. */
    private fun runGateRead() = testDispatcher.scheduler.runCurrent()

    @Test
    fun `restore on earlier soft step does not suppress later blocked hard gate abandonment`() = runTest {
        val onDismissed = mockk<() -> Unit>(relaxed = true)
        every { purchases.flowDismissalWork(any(), any()) } answers { { _: Boolean -> onDismissed() } }
        coEvery { purchases.awaitRestore() } returns gatedCustomerInfo("unrelated")
        val outcomes = mutableListOf<CheckpointGateOutcome>()
        val events = mutableListOf<FeatureEvent>()
        every { purchases.track(capture(events)) } just Runs
        val reasons = mutableListOf<PaywallDismissReason>()
        val vm = createVm(
            gateContext = CheckpointGateContext(outcomes::add),
            dismissRequestWithExitOffering = { _, _, reason -> reasons.add(reason) },
        )
        vm.startWorkflowPresentationFromResult(
            workflow.copy(steps = mapOf(step1.id to step1, step2.id to step2.withHardGate())),
            testOfferings, null, uiConfig,
        )
        vm.handleRestorePurchases()
        vm.handleWorkflowAction("btn-next", WorkflowTriggerType.ON_PRESS)
        runGateRead()
        vm.closePaywall()
        vm.closePaywall()

        assertThat(events.filterIsInstance<WorkflowEvent.Close>().map { it.stepId }).containsExactly("step-1")
        assertThat(outcomes.last()).isEqualTo(CheckpointGateOutcome.NOT_PASSED)
        assertThat(reasons).containsExactly(PaywallDismissReason.CLOSE)
        vm.onPaywallDismissed()
        verify(exactly = 1) { onDismissed() }
    }

    @Test
    fun `RevenueCat qualifying purchase passes hard gate and completes visible step once`() = runTest {
        val customerInfo = gatedCustomerInfo("pro")
        val transaction = mockk<StoreTransaction>()
        coEvery { purchases.awaitPurchase(any()) } returns PurchaseResult(transaction, customerInfo)
        val listener = makeListener()
        val outcomes = mutableListOf<CheckpointGateOutcome>()
        val events = mutableListOf<FeatureEvent>()
        every { purchases.track(capture(events)) } just Runs
        var dismissals = 0
        val vm = createVm(
            dismissRequest = { dismissals++ }, listener = listener,
            gateContext = CheckpointGateContext(outcomes::add),
        )
        vm.startHardGate()

        vm.handlePackagePurchase(mockk<Activity>(), TestData.Packages.monthly)

        verify(exactly = 1) { listener.onPurchaseCompleted(customerInfo, transaction) }
        assertThat(outcomes.last()).isEqualTo(CheckpointGateOutcome.PASSED)
        assertThat(dismissals).isEqualTo(1)
        assertThat(vm.purchaseCompleted.value).isTrue()
        assertThat(vm.workflowState.value).isNull()
        assertThat(events.filterIsInstance<WorkflowEvent.StepCompleted>().map { it.stepId })
            .containsExactly("step-1")
        assertThat(events.filterIsInstance<WorkflowEvent.Close>()).isEmpty()
    }

    @Test
    fun `RevenueCat unrelated purchase succeeds but keeps hard gate unresolved`() = runTest {
        val customerInfo = gatedCustomerInfo("unrelated")
        val transaction = mockk<StoreTransaction>()
        coEvery { purchases.awaitPurchase(any()) } returns PurchaseResult(transaction, customerInfo)
        val listener = makeListener()
        val outcomes = mutableListOf<CheckpointGateOutcome>()
        val events = mutableListOf<FeatureEvent>()
        every { purchases.track(capture(events)) } just Runs
        var dismissals = 0
        val vm = createVm(
            dismissRequest = { dismissals++ }, listener = listener,
            gateContext = CheckpointGateContext(outcomes::add),
        )
        vm.startHardGate()

        vm.handlePackagePurchase(mockk<Activity>(), TestData.Packages.monthly)

        verify(exactly = 1) { listener.onPurchaseCompleted(customerInfo, transaction) }
        assertThat(outcomes.last()).isEqualTo(CheckpointGateOutcome.NOT_PASSED)
        assertThat(dismissals).isZero()
        assertThat(vm.purchaseCompleted.value).isTrue()
        assertThat(vm.workflowState.value?.currentStepId).isEqualTo("step-1")
        assertThat(events.filterIsInstance<WorkflowEvent.StepCompleted>()).isEmpty()
        vm.closePaywall()
        assertThat(events.filterIsInstance<WorkflowEvent.Close>()).hasSize(1)
    }

    @Test
    fun `RevenueCat qualifying restore passes hard gate without display predicate`() = runTest {
        val customerInfo = gatedCustomerInfo("pro")
        coEvery { purchases.awaitRestore() } returns customerInfo
        val listener = makeListener()
        val outcomes = mutableListOf<CheckpointGateOutcome>()
        val events = mutableListOf<FeatureEvent>()
        every { purchases.track(capture(events)) } just Runs
        var dismissals = 0
        val vm = createVm(
            dismissRequest = { dismissals++ }, listener = listener,
            gateContext = CheckpointGateContext(outcomes::add),
        )
        vm.startHardGate()

        vm.handleRestorePurchases()

        verify(exactly = 1) { listener.onRestoreCompleted(customerInfo) }
        assertThat(outcomes.last()).isEqualTo(CheckpointGateOutcome.PASSED)
        assertThat(dismissals).isEqualTo(1)
        assertThat(vm.workflowState.value).isNull()
        assertThat(events.filterIsInstance<WorkflowEvent.StepCompleted>().map { it.stepId })
            .containsExactly("step-1")
        assertThat(events.filterIsInstance<WorkflowEvent.Close>()).isEmpty()
    }

    @Test
    fun `RevenueCat unrelated restore succeeds but does not complete hard gate session`() = runTest {
        val customerInfo = gatedCustomerInfo("unrelated")
        coEvery { purchases.awaitRestore() } returns customerInfo
        val listener = makeListener()
        val outcomes = mutableListOf<CheckpointGateOutcome>()
        val events = mutableListOf<FeatureEvent>()
        every { purchases.track(capture(events)) } just Runs
        var dismissals = 0
        val vm = createVm(
            dismissRequest = { dismissals++ }, listener = listener,
            gateContext = CheckpointGateContext(outcomes::add),
        )
        vm.startHardGate()

        vm.handleRestorePurchases()

        verify(exactly = 1) { listener.onRestoreCompleted(customerInfo) }
        assertThat(outcomes.last()).isEqualTo(CheckpointGateOutcome.NOT_PASSED)
        assertThat(dismissals).isZero()
        assertThat(vm.workflowState.value?.currentStepId).isEqualTo("step-1")
        assertThat(events.filterIsInstance<WorkflowEvent.StepCompleted>()).isEmpty()
        vm.closePaywall()
        assertThat(events.filterIsInstance<WorkflowEvent.Close>()).hasSize(1)
    }

    @Test
    fun `RevenueCat purchase from older presentation cannot complete replacement hard gate`() = runTest {
        assertOldCompletionCannotPassGate(isPurchase = true)
    }

    @Test
    fun `RevenueCat restore from older presentation cannot complete replacement hard gate`() = runTest {
        assertOldCompletionCannotPassGate(isPurchase = false)
    }

    private suspend fun TestScope.assertOldCompletionCannotPassGate(
        isPurchase: Boolean,
        myApp: Boolean = false,
    ) {
        val result = CompletableDeferred<CustomerInfo>()
        val transaction = mockk<StoreTransaction>()
        coEvery { purchases.awaitPurchase(any()) } coAnswers { PurchaseResult(transaction, result.await()) }
        coEvery { purchases.awaitRestore() } coAnswers { result.await() }
        coEvery { purchases.awaitSyncPurchases() } coAnswers { result.await() }
        if (myApp) every { purchases.purchasesAreCompletedBy } returns PurchasesAreCompletedBy.MY_APP
        val listener = makeListener()
        val outcomes = mutableListOf<CheckpointGateOutcome>()
        val events = mutableListOf<FeatureEvent>()
        every { purchases.track(capture(events)) } just Runs
        var dismissals = 0
        val vm = createVm(
            dismissRequest = { dismissals++ }, listener = listener,
            gateContext = CheckpointGateContext(outcomes::add),
            purchaseLogic = if (myApp) successfulPurchaseLogic else null,
        )
        vm.startHardGate()
        val operation = launch {
            if (isPurchase) vm.handlePackagePurchase(mockk<Activity>(), TestData.Packages.monthly)
            else vm.handleRestorePurchases()
        }
        runCurrent()
        vm.closePaywall()
        vm.startHardGate()
        val replacementState = vm.state.value as PaywallState.Loaded.Components
        replacementState.sheet.show(backgroundBlur = false, content = {})
        events.clear()
        outcomes.clear()
        val customerInfo = gatedCustomerInfo("pro")
        result.complete(customerInfo)
        operation.join()

        if (!myApp) {
            if (isPurchase) verify(exactly = 1) { listener.onPurchaseCompleted(customerInfo, transaction) }
            else verify(exactly = 1) { listener.onRestoreCompleted(customerInfo) }
        }
        assertThat(vm.purchaseCompleted.value).isFalse()
        assertThat(replacementState.sheet.visible).isTrue()
        assertThat(dismissals).isEqualTo(1)
        assertThat(outcomes).doesNotContain(CheckpointGateOutcome.PASSED)
        assertThat(vm.workflowState.value?.currentStepId).isEqualTo("step-1")
        assertThat(events.filterIsInstance<WorkflowEvent.StepCompleted>()).isEmpty()
        vm.closePaywall()
        assertThat(events.filterIsInstance<WorkflowEvent.Close>()).hasSize(1)
    }

    @Test
    fun `purchase errors and cancellation do not pass hard gate`() = runTest {
        val listener = makeListener()
        val outcomes = mutableListOf<CheckpointGateOutcome>()
        var dismissals = 0
        val vm = createVm(
            dismissRequest = { dismissals++ }, listener = listener,
            gateContext = CheckpointGateContext(outcomes::add),
        )
        vm.startHardGate()
        val error = PurchasesError(PurchasesErrorCode.NetworkError)
        coEvery { purchases.awaitPurchase(any()) } throws PurchasesException(error)
        vm.handlePackagePurchase(mockk<Activity>(), TestData.Packages.monthly)
        coEvery { purchases.awaitPurchase(any()) } throws PurchasesException(
            PurchasesError(PurchasesErrorCode.PurchaseCancelledError),
        )
        vm.handlePackagePurchase(mockk<Activity>(), TestData.Packages.monthly)

        verify(exactly = 1) { listener.onPurchaseError(error) }
        verify(exactly = 1) { listener.onPurchaseCancelled() }
        assertThat(outcomes.last()).isEqualTo(CheckpointGateOutcome.NOT_PASSED)
        assertThat(dismissals).isZero()
        assertThat(vm.purchaseCompleted.value).isFalse()
        assertThat(vm.workflowState.value?.currentStepId).isEqualTo("step-1")
    }

    @Test
    fun `restore error does not pass hard gate`() = runTest {
        val listener = makeListener()
        val outcomes = mutableListOf<CheckpointGateOutcome>()
        var dismissals = 0
        val vm = createVm(
            dismissRequest = { dismissals++ }, listener = listener,
            gateContext = CheckpointGateContext(outcomes::add),
        )
        vm.startHardGate()
        val error = PurchasesError(PurchasesErrorCode.NetworkError)
        coEvery { purchases.awaitRestore() } throws PurchasesException(error)
        vm.handleRestorePurchases()

        verify(exactly = 1) { listener.onRestoreError(error) }
        assertThat(outcomes.last()).isEqualTo(CheckpointGateOutcome.NOT_PASSED)
        assertThat(dismissals).isZero()
        assertThat(vm.workflowState.value?.currentStepId).isEqualTo("step-1")
    }

    @Test
    fun `web checkout notification does not pass hard gate`() {
        val outcomes = mutableListOf<CheckpointGateOutcome>()
        var dismissals = 0
        var notifications = 0
        val listener = object : PaywallListener {
            override fun onWebCheckoutOpened() { notifications++ }
        }
        val vm = createVm(
            dismissRequest = { dismissals++ }, listener = listener,
            gateContext = CheckpointGateContext(outcomes::add),
        )
        vm.startHardGate()
        vm.notifyWebCheckoutOpened()

        assertThat(notifications).isEqualTo(1)
        assertThat(outcomes.last()).isEqualTo(CheckpointGateOutcome.NOT_PASSED)
        assertThat(dismissals).isZero()
        assertThat(vm.purchaseCompleted.value).isFalse()
        assertThat(vm.workflowState.value?.currentStepId).isEqualTo("step-1")
    }

    private val successfulPurchaseLogic = object : PaywallPurchaseLogic {
        override suspend fun performPurchase(activity: Activity, params: PaywallPurchaseLogicParams) =
            PurchaseLogicResult.Success
        override suspend fun performRestore(customerInfo: CustomerInfo) = PurchaseLogicResult.Success
    }

    @Test
    fun `MY_APP qualifying purchase passes hard gate and completes visible step once`() = runTest {
        assertMyAppGateCompletion(isPurchase = true, entitlement = "pro", shouldPass = true)
    }

    @Test
    fun `MY_APP unrelated purchase succeeds but keeps hard gate unresolved`() = runTest {
        assertMyAppGateCompletion(isPurchase = true, entitlement = "unrelated", shouldPass = false)
    }

    @Test
    fun `MY_APP qualifying restore passes hard gate without display predicate`() = runTest {
        assertMyAppGateCompletion(isPurchase = false, entitlement = "pro", shouldPass = true)
    }

    @Test
    fun `MY_APP unrelated restore succeeds but does not complete hard gate session`() = runTest {
        assertMyAppGateCompletion(isPurchase = false, entitlement = "unrelated", shouldPass = false)
    }

    private suspend fun assertMyAppGateCompletion(isPurchase: Boolean, entitlement: String, shouldPass: Boolean) {
        every { purchases.purchasesAreCompletedBy } returns PurchasesAreCompletedBy.MY_APP
        coEvery { purchases.awaitSyncPurchases() } returns gatedCustomerInfo(entitlement)
        val outcomes = mutableListOf<CheckpointGateOutcome>()
        val events = mutableListOf<FeatureEvent>()
        every { purchases.track(capture(events)) } just Runs
        var dismissals = 0
        val vm = createVm(
            dismissRequest = { dismissals++ }, purchaseLogic = successfulPurchaseLogic,
            gateContext = CheckpointGateContext(outcomes::add),
        )
        vm.startHardGate()
        if (isPurchase) vm.handlePackagePurchase(mockk<Activity>(), TestData.Packages.monthly)
        else vm.handleRestorePurchases()

        assertThat(vm.purchaseCompleted.value).isEqualTo(isPurchase)
        if (shouldPass) {
            assertThat(outcomes.last()).isEqualTo(CheckpointGateOutcome.PASSED)
            assertThat(dismissals).isEqualTo(1)
            assertThat(vm.workflowState.value).isNull()
            assertThat(events.filterIsInstance<WorkflowEvent.StepCompleted>().map { it.stepId })
                .containsExactly("step-1")
            assertThat(events.filterIsInstance<WorkflowEvent.Close>()).isEmpty()
        } else {
            assertThat(outcomes.last()).isEqualTo(CheckpointGateOutcome.NOT_PASSED)
            assertThat(dismissals).isZero()
            assertThat(vm.workflowState.value?.currentStepId).isEqualTo("step-1")
            assertThat(events.filterIsInstance<WorkflowEvent.StepCompleted>()).isEmpty()
            vm.closePaywall()
            assertThat(events.filterIsInstance<WorkflowEvent.Close>()).hasSize(1)
        }
    }

    @Test
    fun `MY_APP purchase from older presentation cannot complete replacement hard gate`() = runTest {
        assertOldCompletionCannotPassGate(isPurchase = true, myApp = true)
    }

    @Test
    fun `MY_APP restore from older presentation cannot complete replacement hard gate`() = runTest {
        assertOldCompletionCannotPassGate(isPurchase = false, myApp = true)
    }

    @Test
    fun `restore display predicate cannot bypass an unresolved hard gate`() = runTest {
        coEvery { purchases.awaitRestore() } returns gatedCustomerInfo("unrelated")
        var dismissals = 0
        val outcomes = mutableListOf<CheckpointGateOutcome>()
        val vm = createVm(
            dismissRequest = { dismissals++ }, shouldDisplayBlock = { false },
            gateContext = CheckpointGateContext(outcomes::add),
        )
        vm.startHardGate()
        vm.handleRestorePurchases()

        assertThat(dismissals).isZero()
        assertThat(outcomes.last()).isEqualTo(CheckpointGateOutcome.NOT_PASSED)
        assertThat(vm.workflowState.value?.currentStepId).isEqualTo("step-1")
    }

    @Test
    fun `operation gate outcome callback cannot dismiss replacement presentation`() = runTest {
        coEvery { purchases.awaitRestore() } returns gatedCustomerInfo("pro")
        var dismissals = 0
        lateinit var vm: PaywallViewModelImpl
        vm = createVm(
            dismissRequest = { dismissals++ },
            gateContext = CheckpointGateContext { outcome ->
                if (outcome == CheckpointGateOutcome.PASSED) {
                    vm.startWorkflowPresentationFromResult(workflow, testOfferings, null, uiConfig)
                }
            },
        )
        vm.startHardGate()
        vm.handleRestorePurchases()

        assertThat(dismissals).isZero()
        assertThat(vm.workflowState.value?.currentStepId).isEqualTo("step-1")
    }

    @Test
    fun `successful soft restore listener can close without reporting workflow abandonment`() = runTest {
        coEvery { purchases.awaitRestore() } returns mockk<CustomerInfo>()
        val events = mutableListOf<FeatureEvent>()
        every { purchases.track(capture(events)) } just Runs
        lateinit var vm: PaywallViewModelImpl
        val listener = object : PaywallListener {
            override fun onRestoreCompleted(customerInfo: CustomerInfo) { vm.closePaywall() }
        }
        vm = createVm(listener = listener)
        vm.startWorkflowPresentationFromResult(workflow, testOfferings, null, uiConfig)
        vm.handleRestorePurchases()

        assertThat(events.filterIsInstance<WorkflowEvent.Close>()).isEmpty()
        assertThat(events.filterIsInstance<WorkflowEvent.StepCompleted>().map { it.stepId })
            .containsExactly("step-1")
    }

    @Test
    fun `RevenueCat restore display predicate cannot dismiss replacement hard gate`() = runTest {
        assertRestorePredicateCannotDismissReplacement(PurchasesAreCompletedBy.REVENUECAT)
    }

    @Test
    fun `MY_APP restore display predicate cannot dismiss replacement hard gate`() = runTest {
        assertRestorePredicateCannotDismissReplacement(PurchasesAreCompletedBy.MY_APP)
    }

    private suspend fun assertRestorePredicateCannotDismissReplacement(completedBy: PurchasesAreCompletedBy) {
        every { purchases.purchasesAreCompletedBy } returns completedBy
        val customerInfo = gatedCustomerInfo("unrelated")
        coEvery { purchases.awaitRestore() } returns customerInfo
        coEvery { purchases.awaitSyncPurchases() } returns customerInfo
        val listener = makeListener()
        val outcomes = mutableListOf<CheckpointGateOutcome>()
        val events = mutableListOf<FeatureEvent>()
        every { purchases.track(capture(events)) } just Runs
        var dismissals = 0
        var predicateCalls = 0
        lateinit var vm: PaywallViewModelImpl
        vm = createVm(
            dismissRequest = { dismissals++ }, listener = listener,
            purchaseLogic = if (completedBy == PurchasesAreCompletedBy.MY_APP) successfulPurchaseLogic else null,
            gateContext = CheckpointGateContext(outcomes::add),
            shouldDisplayBlock = {
                predicateCalls++
                vm.closePaywall()
                vm.startHardGate()
                events.clear()
                false
            },
        )
        vm.startWorkflowPresentationFromResult(workflow, testOfferings, null, uiConfig)
        vm.handleRestorePurchases()

        if (completedBy == PurchasesAreCompletedBy.REVENUECAT) {
            verify(exactly = 1) { listener.onRestoreCompleted(customerInfo) }
        }
        assertThat(predicateCalls).isEqualTo(1)
        assertThat(dismissals).isEqualTo(1)
        assertThat(vm.purchaseCompleted.value).isFalse()
        assertThat(vm.workflowState.value?.currentStepId).isEqualTo("step-1")
        assertThat(outcomes.last()).isEqualTo(CheckpointGateOutcome.NOT_PASSED)
        assertThat(events.filterIsInstance<WorkflowEvent.StepCompleted>()).isEmpty()
        assertThat(events.filterIsInstance<WorkflowEvent.Close>()).isEmpty()
        vm.closePaywall()
        assertThat(events.filterIsInstance<WorkflowEvent.Close>()).hasSize(1)
    }

    @Test
    fun `satisfied initial hard gate dismisses without rendering or step and paywall events`() {
        customerHasEntitlements("premium")
        var dismissals = 0
        val events = mutableListOf<FeatureEvent>()
        every { purchases.track(capture(events)) } just Runs
        val outcomes = mutableListOf<CheckpointGateOutcome>()
        val vm = createVm(
            dismissRequest = { dismissals++ },
            gateContext = CheckpointGateContext(outcomes::add),
        )
        vm.startWorkflowPresentationFromResult(
            workflow.copy(steps = mapOf(step1.id to step1.withHardGate(), step2.id to step2)),
            testOfferings, null, uiConfig,
        )
        runGateRead()
        vm.trackPaywallImpressionIfNeeded()
        assertThat(dismissals).isEqualTo(1)
        assertThat(vm.workflowState.value).isNull()
        assertThat(events).isEmpty()
        assertThat(outcomes.last()).isEqualTo(CheckpointGateOutcome.PASSED)
    }

    @Test
    fun `unsatisfied initial hard gate renders and reports not passed`() {
        val outcomes = mutableListOf<CheckpointGateOutcome>()
        val vm = createVm(gateContext = CheckpointGateContext(outcomes::add))
        vm.startWorkflowPresentationFromResult(
            workflow.copy(steps = mapOf(step1.id to step1.withHardGate(), step2.id to step2)),
            testOfferings, null, uiConfig,
        )
        runGateRead()
        assertThat(vm.workflowState.value?.currentStepId).isEqualTo("step-1")
        assertThat(outcomes.last()).isEqualTo(CheckpointGateOutcome.NOT_PASSED)
    }

    @Test
    fun `satisfied later hard gate completes only the prior visible step`() {
        customerHasEntitlements("pro")
        var dismissals = 0
        val events = mutableListOf<FeatureEvent>()
        every { purchases.track(capture(events)) } just Runs
        val vm = createVm(
            dismissRequest = { dismissals++ },
            gateContext = CheckpointGateContext {},
        )
        vm.startWorkflowPresentationFromResult(
            workflow.copy(steps = mapOf(step1.id to step1, step2.id to step2.withHardGate())),
            testOfferings, null, uiConfig,
        )
        vm.handleWorkflowAction("btn-next", WorkflowTriggerType.ON_PRESS)
        runGateRead()
        assertThat(dismissals).isEqualTo(1)
        assertThat(vm.workflowState.value).isNull()
        assertThat(events.filterIsInstance<WorkflowEvent.StepStarted>().map { it.stepId }).containsExactly("step-1")
        assertThat(events.filterIsInstance<WorkflowEvent.StepCompleted>().map { it.stepId }).containsExactly("step-1")
        assertThat(events.filterIsInstance<WorkflowEvent.Close>()).isEmpty()
        assertThat(events.filterIsInstance<PaywallEvent>()).isEmpty()
    }

    @Test
    fun `invalid gate fails closed like a hard gate that never passes`() {
        customerHasEntitlements("pro")
        val outcomes = mutableListOf<CheckpointGateOutcome>()
        val invalidStep = step1.copy(paramValues = step1.paramValues + ("gating" to JsonNull))
        val vm = createVm(gateContext = CheckpointGateContext { outcomes += it })
        val invalidWorkflow = workflow.copy(steps = mapOf(step1.id to invalidStep, step2.id to step2))
        vm.startWorkflowPresentationFromResult(invalidWorkflow, testOfferings, null, uiConfig)
        runGateRead()
        vm.handleWorkflowAction("btn-next", WorkflowTriggerType.ON_PRESS)
        assertThat(vm.workflowState.value?.currentStepId).isEqualTo("step-1")
        assertThat(outcomes.last()).isEqualTo(CheckpointGateOutcome.NOT_PASSED)
    }

    @Test
    fun `blocked initial hard step ignores forward triggers`() {
        val vm = createVm(gateContext = CheckpointGateContext {})
        vm.startWorkflowPresentationFromResult(
            workflow.copy(steps = mapOf(step1.id to step1.withHardGate(), step2.id to step2)),
            testOfferings, null, uiConfig,
        )
        runGateRead()
        vm.handleWorkflowAction("btn-next", WorkflowTriggerType.ON_PRESS)
        assertThat(vm.workflowState.value?.currentStepId).isEqualTo("step-1")
    }

    @Test
    fun `close on blocked initial step preserves close reason without exit offer`() {
        val reasons = mutableListOf<PaywallDismissReason>()
        val exitOfferings = mutableListOf<Offering?>()
        val vm = createVm(
            dismissRequestWithExitOffering = { offering, _, reason -> exitOfferings.add(offering); reasons.add(reason) },
            gateContext = CheckpointGateContext {},
        )
        vm.startWorkflowPresentationFromResult(
            workflow.copy(steps = mapOf(step1.id to step1.withHardGate(), step2.id to step2)),
            testOfferings, null, uiConfig,
        )
        runGateRead()
        vm.closePaywall()
        assertThat(reasons).containsExactly(PaywallDismissReason.CLOSE)
        assertThat(exitOfferings).containsExactly(null)
        assertThat(vm.workflowState.value).isNull()
    }

    @Test
    fun `close on blocked later step goes back and closing earlier cannot bypass gate`() {
        val reasons = mutableListOf<PaywallDismissReason>()
        val outcomes = mutableListOf<CheckpointGateOutcome>()
        val vm = createVm(
            dismissRequestWithExitOffering = { _, _, reason -> reasons.add(reason) },
            gateContext = CheckpointGateContext(outcomes::add),
        )
        vm.startWorkflowPresentationFromResult(
            workflow.copy(steps = mapOf(step1.id to step1, step2.id to step2.withHardGate())),
            testOfferings, null, uiConfig,
        )
        vm.handleWorkflowAction("btn-next", WorkflowTriggerType.ON_PRESS)
        runGateRead()
        vm.closePaywall()
        assertThat(vm.workflowState.value?.currentStepId).isEqualTo("step-1")
        assertThat(reasons).isEmpty()
        vm.handleWorkflowAction("btn-next", WorkflowTriggerType.ON_PRESS)
        runGateRead()
        assertThat(vm.workflowState.value?.currentStepId).isEqualTo("step-2")
        vm.closePaywall()
        vm.closePaywall()
        assertThat(reasons).containsExactly(PaywallDismissReason.CLOSE)
        assertThat(outcomes.last()).isEqualTo(CheckpointGateOutcome.NOT_PASSED)
    }

    @Test
    fun `system back on a blocked gate stays available and preserves the unresolved outcome`() {
        val outcomes = mutableListOf<CheckpointGateOutcome>()
        val vm = createVm(gateContext = CheckpointGateContext(outcomes::add))
        vm.startWorkflowPresentationFromResult(
            workflow.copy(steps = mapOf(step1.id to step1, step2.id to step2.withHardGate())),
            testOfferings, null, uiConfig,
        )
        vm.handleWorkflowAction("btn-next", WorkflowTriggerType.ON_PRESS)
        runGateRead()
        assertThat(vm.handleBackNavigation()).isTrue()
        assertThat(vm.workflowState.value?.currentStepId).isEqualTo("step-1")
        assertThat(vm.handleBackNavigation()).isFalse()
        assertThat(outcomes.last()).isEqualTo(CheckpointGateOutcome.NOT_PASSED)
    }

    @Test
    fun `gate completion callback cannot dismiss a replacement presentation`() {
        customerHasEntitlements("pro")
        var dismissals = 0
        lateinit var vm: PaywallViewModelImpl
        vm = createVm(
            dismissRequest = { dismissals++ },
            gateContext = CheckpointGateContext { outcome ->
                if (outcome == CheckpointGateOutcome.PASSED) {
                    vm.startWorkflowPresentationFromResult(workflow, testOfferings, null, uiConfig)
                }
            },
        )
        vm.startWorkflowPresentationFromResult(
            workflow.copy(steps = mapOf(step1.id to step1.withHardGate(), step2.id to step2)),
            testOfferings, null, uiConfig,
        )
        runGateRead()
        assertThat(dismissals).isZero()
        assertThat(vm.workflowState.value?.currentStepId).isEqualTo("step-1")
    }

    @Test
    fun `a later hard gate reads the customer's entitlements when it is reached`() {
        var dismissals = 0
        val outcomes = mutableListOf<CheckpointGateOutcome>()
        val vm = createVm(dismissRequest = { dismissals++ }, gateContext = CheckpointGateContext(outcomes::add))
        vm.startWorkflowPresentationFromResult(
            workflow.copy(steps = mapOf(step1.id to step1, step2.id to step2.withHardGate())),
            testOfferings, null, uiConfig,
        )
        coVerify(exactly = 0) { purchases.awaitCustomerInfo(any()) }
        // The customer gains the entitlement after the checkpoint was presented, e.g. through another device.
        customerHasEntitlements("pro")

        vm.handleWorkflowAction("btn-next", WorkflowTriggerType.ON_PRESS)
        runGateRead()

        coVerify(exactly = 1) { purchases.awaitCustomerInfo(CacheFetchPolicy.CACHED_OR_FETCHED) }
        assertThat(dismissals).isEqualTo(1)
        assertThat(outcomes.last()).isEqualTo(CheckpointGateOutcome.PASSED)
    }

    @Test
    fun `a gate cannot pass with entitlements read for the previous user`() {
        val read = CompletableDeferred<CustomerInfo>()
        coEvery { purchases.awaitCustomerInfo(CacheFetchPolicy.CACHED_OR_FETCHED) } coAnswers { read.await() }
        var dismissals = 0
        val outcomes = mutableListOf<CheckpointGateOutcome>()
        val vm = createVm(dismissRequest = { dismissals++ }, gateContext = CheckpointGateContext(outcomes::add))
        vm.startHardGate()

        every { purchases.appUserID } returns "user-b"
        read.complete(gatedCustomerInfo("pro"))
        runGateRead()

        assertThat(dismissals).isZero()
        assertThat(outcomes.last()).isEqualTo(CheckpointGateOutcome.NOT_PASSED)
        assertThat(vm.workflowState.value?.currentStepId).isEqualTo("step-1")
        assertThat(vm.workflowState.value?.isSkeleton).isFalse()
    }

    @Test
    fun `a purchase for the previous user cannot pass a hard gate`() = runTest {
        assertPreviousUserCannotPassGate(isPurchase = true)
    }

    @Test
    fun `a restore for the previous user cannot pass a hard gate`() = runTest {
        assertPreviousUserCannotPassGate(isPurchase = false)
    }

    private suspend fun TestScope.assertPreviousUserCannotPassGate(isPurchase: Boolean) {
        val result = CompletableDeferred<CustomerInfo>()
        val transaction = mockk<StoreTransaction>()
        coEvery { purchases.awaitPurchase(any()) } coAnswers { PurchaseResult(transaction, result.await()) }
        coEvery { purchases.awaitRestore() } coAnswers { result.await() }
        val listener = makeListener()
        var dismissals = 0
        val outcomes = mutableListOf<CheckpointGateOutcome>()
        val vm = createVm(
            dismissRequest = { dismissals++ }, listener = listener,
            gateContext = CheckpointGateContext(outcomes::add),
        )
        vm.startHardGate()
        val operation = launch {
            if (isPurchase) vm.handlePackagePurchase(mockk<Activity>(), TestData.Packages.monthly)
            else vm.handleRestorePurchases()
        }
        runCurrent()

        every { purchases.appUserID } returns "user-b"
        val customerInfo = gatedCustomerInfo("pro")
        result.complete(customerInfo)
        operation.join()

        if (isPurchase) verify { listener.onPurchaseCompleted(customerInfo, transaction) }
        else verify { listener.onRestoreCompleted(customerInfo) }
        assertThat(dismissals).isZero()
        assertThat(outcomes.last()).isEqualTo(CheckpointGateOutcome.NOT_PASSED)
        assertThat(vm.workflowState.value?.currentStepId).isEqualTo("step-1")
    }

    @Test
    fun `a gate whose customer read fails fails closed`() {
        coEvery { purchases.awaitCustomerInfo(CacheFetchPolicy.CACHED_OR_FETCHED) } throws
            PurchasesException(PurchasesError(PurchasesErrorCode.NetworkError))
        var dismissals = 0
        val outcomes = mutableListOf<CheckpointGateOutcome>()
        val vm = createVm(dismissRequest = { dismissals++ }, gateContext = CheckpointGateContext(outcomes::add))

        vm.startHardGate()

        assertThat(dismissals).isZero()
        assertThat(vm.workflowState.value?.isSkeleton).isFalse
        assertThat(vm.workflowState.value?.currentStepId).isEqualTo("step-1")
        assertThat(outcomes.last()).isEqualTo(CheckpointGateOutcome.NOT_PASSED)
    }

    @Test
    fun `a gated first step shows a skeleton until the customer read lands`() {
        val read = CompletableDeferred<CustomerInfo>()
        coEvery { purchases.awaitCustomerInfo(CacheFetchPolicy.CACHED_OR_FETCHED) } coAnswers { read.await() }
        val events = mutableListOf<FeatureEvent>()
        every { purchases.track(capture(events)) } just Runs
        val vm = createVm(gateContext = CheckpointGateContext {})

        vm.startHardGate()

        // A customer who already passes must never see the hard paywall.
        assertThat(vm.workflowState.value?.isSkeleton).isTrue
        vm.trackPaywallImpressionIfNeeded()
        assertThat(events).isEmpty()

        read.complete(gatedCustomerInfo("unrelated"))
        runGateRead()

        assertThat(vm.workflowState.value?.isSkeleton).isFalse
        assertThat(vm.workflowState.value?.currentStepId).isEqualTo("step-1")
        assertThat(events.filterIsInstance<WorkflowEvent.StepStarted>().map { it.stepId }).containsExactly("step-1")
    }

    @Test
    fun `workflow actions wait for a pending gate read and back abandons it`() {
        val read = CompletableDeferred<CustomerInfo>()
        coEvery { purchases.awaitCustomerInfo(CacheFetchPolicy.CACHED_OR_FETCHED) } coAnswers { read.await() }
        val outcomes = mutableListOf<CheckpointGateOutcome>()
        val vm = createVm(gateContext = CheckpointGateContext(outcomes::add))
        vm.startWorkflowPresentationFromResult(
            workflow.copy(steps = mapOf(step1.id to step1, step2.id to step2.withHardGate())),
            testOfferings, null, uiConfig,
        )

        vm.handleWorkflowAction("btn-next", WorkflowTriggerType.ON_PRESS)
        vm.handleWorkflowAction("btn-next", WorkflowTriggerType.ON_PRESS)
        runGateRead()

        // The gated step is not entered until its gate is known.
        assertThat(vm.workflowState.value?.currentStepId).isEqualTo("step-1")
        coVerify(exactly = 1) { purchases.awaitCustomerInfo(CacheFetchPolicy.CACHED_OR_FETCHED) }

        assertThat(vm.handleBackNavigation()).isFalse()
        read.complete(gatedCustomerInfo("unrelated"))
        runGateRead()

        assertThat(vm.workflowState.value?.currentStepId).isEqualTo("step-1")
        assertThat(outcomes).containsExactly(
            CheckpointGateOutcome.NOT_APPLICABLE,
            CheckpointGateOutcome.NOT_PASSED,
        )
    }

    @Test
    fun `closing a pending later hard gate preserves its unresolved outcome`() {
        val read = CompletableDeferred<CustomerInfo>()
        coEvery { purchases.awaitCustomerInfo(CacheFetchPolicy.CACHED_OR_FETCHED) } coAnswers { read.await() }
        val outcomes = mutableListOf<CheckpointGateOutcome>()
        val reasons = mutableListOf<PaywallDismissReason>()
        val vm = createVm(
            gateContext = CheckpointGateContext(outcomes::add),
            dismissRequestWithExitOffering = { _, _, reason -> reasons.add(reason) },
        )
        vm.startWorkflowPresentationFromResult(
            workflow.copy(steps = mapOf(step1.id to step1, step2.id to step2.withHardGate())),
            testOfferings, null, uiConfig,
        )
        vm.handleWorkflowAction("btn-next", WorkflowTriggerType.ON_PRESS)
        runGateRead()
        assertThat(vm.workflowState.value?.currentStepId).isEqualTo(step1.id)

        vm.closePaywall()
        read.complete(gatedCustomerInfo("pro"))
        runGateRead()

        assertThat(outcomes.last()).isEqualTo(CheckpointGateOutcome.NOT_PASSED)
        assertThat(reasons).containsExactly(PaywallDismissReason.CLOSE)
        assertThat(vm.workflowState.value).isNull()
    }

    @Test
    fun `a later hard gate blocks passage before its read coroutine starts`() {
        val outcomes = mutableListOf<CheckpointGateOutcome>()
        val vm = createVm(gateContext = CheckpointGateContext(outcomes::add))
        vm.startWorkflowPresentationFromResult(
            workflow.copy(steps = mapOf(step1.id to step1, step2.id to step2.withHardGate())),
            testOfferings, null, uiConfig,
        )

        vm.handleWorkflowAction("btn-next", WorkflowTriggerType.ON_PRESS)
        vm.closePaywall()

        assertThat(outcomes.last()).isEqualTo(CheckpointGateOutcome.NOT_PASSED)
        assertThat(vm.workflowState.value).isNull()
    }

    @Test
    fun `later unresolved gate callback cannot overwrite a replacement presentation`() {
        lateinit var vm: PaywallViewModelImpl
        vm = createVm(gateContext = CheckpointGateContext { outcome ->
            if (outcome == CheckpointGateOutcome.NOT_PASSED) {
                vm.startWorkflowPresentationFromResult(
                    workflow.copy(initialStepId = step2.id), testOfferings, null, uiConfig,
                )
            }
        })
        vm.startWorkflowPresentationFromResult(
            workflow.copy(steps = mapOf(step1.id to step1, step2.id to step2.withHardGate())),
            testOfferings, null, uiConfig,
        )

        vm.handleWorkflowAction("btn-next", WorkflowTriggerType.ON_PRESS)
        runGateRead()

        assertThat(vm.workflowState.value?.currentStepId).isEqualTo(step2.id)
        assertThat(vm.workflowState.value?.isSkeleton).isFalse()
    }

    @Test
    fun `closing a pending initial hard gate preserves its unresolved outcome`() {
        val read = CompletableDeferred<CustomerInfo>()
        coEvery { purchases.awaitCustomerInfo(CacheFetchPolicy.CACHED_OR_FETCHED) } coAnswers { read.await() }
        val outcomes = mutableListOf<CheckpointGateOutcome>()
        val reasons = mutableListOf<PaywallDismissReason>()
        val vm = createVm(
            gateContext = CheckpointGateContext(outcomes::add),
            dismissRequestWithExitOffering = { _, _, reason -> reasons.add(reason) },
        )
        vm.startHardGate()

        // Sheet scrim taps and swipe-to-dismiss close the paywall, including while loading.
        vm.closePaywall()
        read.complete(gatedCustomerInfo("pro"))
        runGateRead()

        assertThat(outcomes.last()).isEqualTo(CheckpointGateOutcome.NOT_PASSED)
        assertThat(reasons).containsExactly(PaywallDismissReason.CLOSE)
        assertThat(vm.workflowState.value).isNull()
    }

    @Test
    fun `an initial hard gate blocks passage before its read coroutine starts`() {
        val outcomes = mutableListOf<CheckpointGateOutcome>()
        val vm = createVm(gateContext = CheckpointGateContext(outcomes::add))
        vm.startWorkflowPresentationFromResult(
            workflow.copy(steps = mapOf(step1.id to step1.withHardGate(), step2.id to step2)),
            testOfferings, null, uiConfig,
        )

        vm.closePaywall()

        assertThat(outcomes.last()).isEqualTo(CheckpointGateOutcome.NOT_PASSED)
        assertThat(vm.workflowState.value).isNull()
    }

    @Test
    fun `closing an audience-selected initial gate blocks passage while its read is pending`() {
        val branch = CompletableDeferred<WorkflowStepID>()
        val read = CompletableDeferred<CustomerInfo>()
        coEvery { purchases.resolveBranch(any(), any(), any()) } coAnswers { branch.await() }
        coEvery { purchases.awaitCustomerInfo(CacheFetchPolicy.CACHED_OR_FETCHED) } coAnswers { read.await() }
        val outcomes = mutableListOf<CheckpointGateOutcome>()
        val vm = createVm(gateContext = CheckpointGateContext(outcomes::add))
        vm.startWorkflowPresentationFromResult(
            workflow.copy(
                initialTrigger = WorkflowTriggerAction.Branch(routes = emptyList(), fallbackStepId = step1.id),
                steps = mapOf(step1.id to step1, step2.id to step2.withHardGate()),
            ),
            testOfferings, null, uiConfig,
        )
        branch.complete(step2.id)
        runGateRead()

        vm.closePaywall()

        assertThat(outcomes.last()).isEqualTo(CheckpointGateOutcome.NOT_PASSED)
        assertThat(vm.workflowState.value).isNull()
    }

    @Test
    fun `closing before the initial branch resolves preserves its unresolved outcome`() {
        val branch = CompletableDeferred<WorkflowStepID>()
        coEvery { purchases.resolveBranch(any(), any(), any()) } coAnswers { branch.await() }
        val outcomes = mutableListOf<CheckpointGateOutcome>()
        val vm = createVm(gateContext = CheckpointGateContext(outcomes::add))
        vm.startWorkflowPresentationFromResult(
            workflow.copy(
                initialTrigger = WorkflowTriggerAction.Branch(routes = emptyList(), fallbackStepId = step1.id),
                steps = mapOf(step1.id to step1, step2.id to step2.withHardGate()),
            ),
            testOfferings, null, uiConfig,
        )
        runGateRead()

        vm.closePaywall()
        assertThat(outcomes.last()).isEqualTo(CheckpointGateOutcome.NOT_PASSED)

        branch.complete(step2.id)
        runGateRead()
        assertThat(outcomes.last()).isEqualTo(CheckpointGateOutcome.NOT_PASSED)
        assertThat(vm.workflowState.value).isNull()
    }

    @Test
    fun `checkpoint callback does not run when closed before the initial branch resolves`() {
        val branch = CompletableDeferred<WorkflowStepID>()
        val (vm, results) = startBranchedCheckpoint(branch, gatedCustomerInfo())

        vm.closePaywall()
        runGateRead()
        assertThat(results).isEmpty()

        branch.complete(step2.id)
        runGateRead()
        assertThat(results).isEmpty()
    }

    @Test
    fun `checkpoint callback runs when the initial branch selects a gate with a required entitlement`() {
        val branch = CompletableDeferred<WorkflowStepID>()
        val customer = gatedCustomerInfo("pro")
        val (_, results) = startBranchedCheckpoint(branch, customer)
        assertThat(results).isEmpty()

        branch.complete(step2.id)
        runGateRead()

        assertThat(results).hasSize(1)
        assertThat(results.single().customer).isSameAs(customer)
    }

    @Test
    fun `checkpoint callback runs when the initial branch selects an ungated step`() {
        val branch = CompletableDeferred<WorkflowStepID>()
        val (vm, results) = startBranchedCheckpoint(branch, gatedCustomerInfo())

        branch.complete(step1.id)
        runGateRead()
        vm.closePaywall()
        runGateRead()

        assertThat(results).hasSize(1)
    }

    @Test
    fun `closing checkpoint workflow emits flow close before completion and passed`() {
        val customer = gatedCustomerInfo()
        every { customer.snapshotForCheckpointResult() } returns customer
        every { customer.getPurchaseDateForProductId(any()) } returns null
        val corePurchases = mockk<Purchases> {
            every { appUserID } returns "user"
            every { currentActivity } returns mockk(relaxed = true)
            every { getCustomerInfo(any(), any()) } answers {
                secondArg<ReceiveCustomerInfoCallback>().onReceived(customer)
            }
            coEvery { internalResolveCheckpoint(any(), any(), any()) } answers {
                CheckpointResolution.MatchedWorkflow(
                    workflow, uiConfig, testOfferings, checkpointRuleId = null,
                    traceId = thirdArg(), workflowBlobRef = null,
                )
            }
        }
        lateinit var callId: String
        val manager = CheckpointsManager(presenterFactory = { id, _, _ ->
            callId = id
            mockk(relaxed = true)
        })
        val events = mutableListOf<String>()
        val listener = object : CheckpointListener {
            override fun onFlowEvent(context: CheckpointListenerEvent.FlowEvent) {
                events.add(context.type.value)
            }

            override fun onCheckpointCompleted(context: CheckpointListenerEvent.CheckpointCompleted) {
                events.add("completed")
            }
        }
        manager.checkpoint(corePurchases, "test_checkpoint", null, listener, { events.add("passed") }) {
            events.add("end")
        }
        runGateRead()
        val options = manager.paywallOptions(callId) { navigatedBack ->
            manager.onPresentationFinished(callId, navigatedBack)
        }!!
        val vm = PaywallViewModelImpl(
            resourceProvider = MockResourceProvider(),
            purchases = purchases,
            options = options,
            colorScheme = TestData.Constants.currentColorScheme,
            isDarkMode = false,
            shouldDisplayBlock = null,
            backgroundDispatcher = testDispatcher,
        )
        runGateRead()
        events.clear()

        vm.closePaywall(result = null)
        runGateRead()

        assertThat(events).containsExactly("flow_step_completed", "flow_close", "completed", "passed", "end")
    }

    private fun startBranchedCheckpoint(
        branch: CompletableDeferred<WorkflowStepID>,
        customer: CustomerInfo,
    ): Pair<PaywallViewModelImpl, List<CheckpointResult>> {
        customer.entitlements.active.forEach { (id, entitlement) ->
            every { entitlement.identifier } returns id
        }
        every { customer.getPurchaseDateForProductId(any()) } returns null
        val branchedWorkflow = workflow.copy(
            initialTrigger = WorkflowTriggerAction.Branch(routes = emptyList(), fallbackStepId = step1.id),
            steps = mapOf(step1.id to step1, step2.id to step2.withHardGate()),
        )
        coEvery { purchases.resolveBranch(any(), any(), any()) } coAnswers { branch.await() }
        coEvery { purchases.awaitCustomerInfo(CacheFetchPolicy.CACHED_OR_FETCHED) } returns customer
        val corePurchases = mockk<Purchases> {
            every { appUserID } returns "user"
            every { currentActivity } returns mockk(relaxed = true)
            every { getCustomerInfo(any(), any()) } answers {
                secondArg<ReceiveCustomerInfoCallback>().onReceived(customer)
            }
            coEvery { internalResolveCheckpoint(any(), any(), any()) } returns CheckpointResolution.MatchedWorkflow(
                branchedWorkflow, uiConfig, testOfferings, checkpointRuleId = null,
                traceId = "trace-id", workflowBlobRef = null,
            )
        }
        lateinit var callId: String
        val manager = CheckpointsManager(presenterFactory = { id, _, _ ->
            callId = id
            mockk(relaxed = true)
        })
        val results = mutableListOf<CheckpointResult>()
        manager.checkpoint(corePurchases, "test_checkpoint", null) { results += it }
        runGateRead()
        val options = manager.paywallOptions(callId) { navigatedBack ->
            manager.onPresentationFinished(callId, navigatedBack)
        }!!
        val vm = PaywallViewModelImpl(
            resourceProvider = MockResourceProvider(),
            purchases = purchases,
            options = options,
            colorScheme = TestData.Constants.currentColorScheme,
            isDarkMode = false,
            shouldDisplayBlock = null,
            backgroundDispatcher = testDispatcher,
        )
        runGateRead()
        return vm to results
    }

    @Test
    fun `initial unresolved gate callback cannot overwrite a replacement presentation`() {
        lateinit var vm: PaywallViewModelImpl
        vm = createVm(gateContext = CheckpointGateContext { outcome ->
            if (outcome == CheckpointGateOutcome.NOT_PASSED) {
                vm.startWorkflowPresentationFromResult(
                    workflow.copy(initialStepId = step2.id), testOfferings, null, uiConfig,
                )
            }
        })

        vm.startHardGate()

        assertThat(vm.workflowState.value?.currentStepId).isEqualTo(step2.id)
        assertThat(vm.workflowState.value?.isSkeleton).isFalse()
    }

    @Test
    fun `backing out of an unresolved initial hard gate preserves back reason`() {
        val reasons = mutableListOf<PaywallDismissReason>()
        val vm = createVm(
            gateContext = CheckpointGateContext {},
            dismissRequestWithExitOffering = { _, _, reason -> reasons.add(reason) },
        )
        vm.startHardGate()

        vm.closePaywall(reason = PaywallDismissReason.NAVIGATED_BACK)

        assertThat(reasons).containsExactly(PaywallDismissReason.NAVIGATED_BACK)
    }

    @Test
    fun `branch resolution during a gate read keeps the destination chosen at tap time`() = runTest {
        val read = CompletableDeferred<CustomerInfo>()
        val branch = CompletableDeferred<Map<String, String>>()
        coEvery { purchases.awaitCustomerInfo(CacheFetchPolicy.CACHED_OR_FETCHED) } coAnswers { read.await() }
        coEvery { purchases.resolveBranches(any(), any(), any()) } coAnswers { branch.await() }
        coEvery { purchases.awaitRestore() } returns gatedCustomerInfo("vip")
        val branchStep = step1.copy(triggerActions = mapOf(
            "action-next" to WorkflowTriggerAction.Branch(routes = emptyList(), fallbackStepId = "step-2"),
        ))
        val vipStep = step2.copy(
            id = "step-vip",
            paramValues = step2.paramValues + ("gating" to JsonObject(mapOf(
                "type" to JsonPrimitive("hard"),
                "entitlement_identifiers" to JsonArray(listOf(JsonPrimitive("vip"))),
            ))),
        )
        var dismissals = 0
        val outcomes = mutableListOf<CheckpointGateOutcome>()
        val vm = createVm(dismissRequest = { dismissals++ }, gateContext = CheckpointGateContext(outcomes::add))
        vm.startWorkflowPresentationFromResult(
            workflow.copy(steps = mapOf(step1.id to branchStep, step2.id to step2.withHardGate(), vipStep.id to vipStep)),
            testOfferings, null, uiConfig,
        )
        runGateRead()
        vm.handleWorkflowAction("btn-next", WorkflowTriggerType.ON_PRESS)
        runGateRead()
        branch.complete(mapOf("action-next" to "step-vip"))
        runGateRead()
        read.complete(gatedCustomerInfo())
        runGateRead()

        // The tap selected the fallback, whose gate requires pro or premium.
        assertThat(vm.workflowState.value?.currentStepId).isEqualTo("step-2")
        vm.handleRestorePurchases()
        assertThat(dismissals).isZero()
        assertThat(outcomes.last()).isEqualTo(CheckpointGateOutcome.NOT_PASSED)

        coEvery { purchases.awaitRestore() } returns gatedCustomerInfo("pro")
        vm.handleRestorePurchases()
        assertThat(dismissals).isEqualTo(1)
        assertThat(outcomes.last()).isEqualTo(CheckpointGateOutcome.PASSED)
    }

    // region forward navigation

    @Test
    fun `forward navigation sets FORWARD on pendingTransition`() {
        val vm = createVm()
        vm.startWorkflowPresentationFromResult(fetchResult, testOfferings, null, uiConfig)

        vm.handleWorkflowAction("btn-next", WorkflowTriggerType.ON_PRESS)

        assertThat(vm.workflowState.value?.pendingTransition?.direction)
            .isEqualTo(NavigationDirection.FORWARD)
    }

    @Test
    fun `forward navigation sets fromStepId to the step navigated away from`() {
        val vm = createVm()
        vm.startWorkflowPresentationFromResult(fetchResult, testOfferings, null, uiConfig)

        vm.handleWorkflowAction("btn-next", WorkflowTriggerType.ON_PRESS)

        assertThat(vm.workflowState.value?.pendingTransition?.fromStepId).isEqualTo("step-1")
    }

    // endregion

    // region back navigation

    @Test
    fun `back navigation sets BACKWARD on pendingTransition`() {
        val vm = createVm()
        vm.startWorkflowPresentationFromResult(fetchResult, testOfferings, null, uiConfig)
        vm.handleWorkflowAction("btn-next", WorkflowTriggerType.ON_PRESS)
        vm.onTransitionComplete(vm.workflowState.value!!.pendingTransition!!.id)

        vm.handleBackNavigation()

        assertThat(vm.workflowState.value?.pendingTransition?.direction)
            .isEqualTo(NavigationDirection.BACKWARD)
    }

    @Test
    fun `back navigation sets fromStepId to the step navigated away from`() {
        val vm = createVm()
        vm.startWorkflowPresentationFromResult(fetchResult, testOfferings, null, uiConfig)
        vm.handleWorkflowAction("btn-next", WorkflowTriggerType.ON_PRESS)
        vm.onTransitionComplete(vm.workflowState.value!!.pendingTransition!!.id)

        vm.handleBackNavigation()

        assertThat(vm.workflowState.value?.pendingTransition?.fromStepId).isEqualTo("step-2")
    }

    // endregion

    // region cache

    @Test
    fun `second visit to a step returns the cached state instance`() {
        val vm = createVm()
        vm.startWorkflowPresentationFromResult(fetchResult, testOfferings, null, uiConfig)

        // First visit to step-2: state is computed and cached.
        vm.handleWorkflowAction("btn-next", WorkflowTriggerType.ON_PRESS)
        val firstState = vm.workflowState.value?.stepStates?.get("step-2")
        assertThat(firstState).isNotNull()

        // Navigate back to step-1, then forward to step-2 again.
        vm.onTransitionComplete(vm.workflowState.value!!.pendingTransition!!.id)
        vm.handleBackNavigation()
        vm.onTransitionComplete(vm.workflowState.value!!.pendingTransition!!.id)
        vm.handleWorkflowAction("btn-next", WorkflowTriggerType.ON_PRESS)

        assertThat(vm.workflowState.value?.stepStates?.get("step-2")).isSameAs(firstState)
    }

    @Test
    fun `each step's state carries the identity of the step it renders`() {
        val wfl = workflow.copy(
            steps = mapOf(
                "step-1" to step1.copy(metadata = screenTypeMetadata(WorkflowScreenType.PAYWALL)),
                "step-2" to step2.copy(type = "survey"),
            ),
        )
        val vm = createVm()
        vm.startWorkflowPresentationFromResult(wfl, testOfferings, null, uiConfig)

        vm.handleWorkflowAction("btn-next", WorkflowTriggerType.ON_PRESS)
        vm.onTransitionComplete(vm.workflowState.value!!.pendingTransition!!.id)

        assertThat(vm.workflowScreenOf("step-1")).isEqualTo(
            WorkflowScreenContext(
                workflowId = "wfl-test",
                stepId = "step-1",
                stepType = "screen",
                screenType = listOf(WorkflowScreenType.PAYWALL),
            ),
        )
        assertThat(vm.workflowScreenOf("step-2")).isEqualTo(
            WorkflowScreenContext(
                workflowId = "wfl-test",
                stepId = "step-2",
                stepType = "survey",
                screenType = null,
            ),
        )
    }

    @Test
    fun `back navigation returns step state with the selection the user left on it`() {
        val (fetchResult2, offerings2) = makeTwoPackageWorkflow()
        val vm = createVm()
        vm.startWorkflowPresentationFromResult(fetchResult2, offerings2, null, uiConfig)

        // Switch step-1 to annual before navigating forward.
        val step1State = vm.workflowState.value?.stepStates?.get("step-1")!!
        step1State.update(PackageType.ANNUAL.identifier!!)

        // Navigate to step-2 and complete the transition.
        vm.handleWorkflowAction("btn-next", WorkflowTriggerType.ON_PRESS)
        vm.onTransitionComplete(vm.workflowState.value!!.pendingTransition!!.id)

        // Navigate back to step-1.
        vm.handleBackNavigation()

        // The cached step-1 state object must be the exact same instance with annual still selected.
        val step1StateAfterBack = vm.workflowState.value?.stepStates?.get("step-1")
        assertThat(step1StateAfterBack).isSameAs(step1State)
        assertThat(step1StateAfterBack?.selectedPackageInfo?.uniqueId)
            .isEqualTo(PackageType.ANNUAL.identifier)
    }

    @Test
    fun `changing custom variables keeps the package the user selected`() {
        val (twoPackageWorkflow, twoPackageOfferings) = makeTwoPackageWorkflow()
        val vm = createVm()
        vm.startWorkflowPresentationFromResult(twoPackageWorkflow, twoPackageOfferings, null, uiConfig)
        testDispatcher.scheduler.advanceUntilIdle()
        vm.workflowState.value?.stepStates?.get("step-1")!!.update(PackageType.ANNUAL.identifier!!)

        vm.updateOptions(
            PaywallOptions.Builder(dismissRequest = {})
                .setCustomVariables(mapOf("tier" to CustomVariableValue.String("gold")))
                .build(),
        )
        testDispatcher.scheduler.advanceUntilIdle()

        assertThat(vm.workflowState.value?.stepStates?.get("step-1")?.selectedPackageInfo?.uniqueId)
            .isEqualTo(PackageType.ANNUAL.identifier)
    }

    @Test
    fun `two rapid forward navigations from same step do not corrupt state`() {
        val vm = createVm()
        vm.startWorkflowPresentationFromResult(fetchResult, testOfferings, null, uiConfig)

        // Two calls before any transition completes.
        vm.handleWorkflowAction("btn-next", WorkflowTriggerType.ON_PRESS)
        val firstPendingId = vm.workflowState.value?.pendingTransition?.id
        vm.handleWorkflowAction("btn-next", WorkflowTriggerType.ON_PRESS)

        // The second tap is a no-op: currentStep is already step-2, which has no triggers.
        // The pending transition ID must not have changed.
        assertThat(vm.workflowState.value?.currentStepId).isEqualTo("step-2")
        assertThat(vm.workflowState.value?.pendingTransition?.id).isEqualTo(firstPendingId)
    }

    @Test
    fun `changing custom variables mid-flow keeps the step and re-routes its branches`() {
        val captured = mutableListOf<FeatureEvent>()
        every { purchases.track(any()) } answers { captured.add(firstArg()) }
        val step3 = step2.copy(id = "step-3")
        val firstStep = step1.copy(
            triggerActions = mapOf(
                "action-next" to WorkflowTriggerAction.Branch(routes = emptyList(), fallbackStepId = step2.id),
            ),
        )
        val branchedWorkflow = workflow.copy(
            steps = mapOf(step1.id to firstStep, step2.id to step2, step3.id to step3),
        )
        val gold = CustomVariableValue.String("gold")
        coEvery { purchases.resolveBranches(firstStep, any(), any()) } returns emptyMap()
        coEvery {
            purchases.resolveBranches(firstStep, mapOf("tier" to RulesDimensionValue.StringValue("gold")), any())
        } returns mapOf("action-next" to step3.id)
        val vm = createVm()
        vm.startWorkflowPresentationFromResult(branchedWorkflow, testOfferings, null, uiConfig)
        testDispatcher.scheduler.advanceUntilIdle()
        captured.clear()

        vm.updateOptions(PaywallOptions.Builder(dismissRequest = {}).setCustomVariables(mapOf("tier" to gold)).build())
        testDispatcher.scheduler.advanceUntilIdle()

        assertThat(vm.workflowState.value?.currentStepId).isEqualTo(step1.id)
        assertThat(vm.workflowState.value?.stepStates?.get(step1.id)?.mergedCustomVariables?.get("tier"))
            .isEqualTo(gold)
        assertThat(captured.filterIsInstance<WorkflowEvent>()).isEmpty()
        assertThat(captured.filterIsInstance<PaywallEvent>()).isEmpty()

        vm.handleWorkflowAction("btn-next", WorkflowTriggerType.ON_PRESS)
        assertThat(vm.workflowState.value?.currentStepId).isEqualTo(step3.id)
    }

    @Test
    fun `custom variables from options are visible on step 2`() {
        val customVars = mapOf("highlight_color" to CustomVariableValue.String("gold"))
        val vmWithVars = PaywallViewModelImpl(
            resourceProvider = MockResourceProvider(),
            purchases = purchases,
            options = PaywallOptions.Builder(dismissRequest = {})
                .setCustomVariables(customVars)
                .build(),
            colorScheme = TestData.Constants.currentColorScheme,
            isDarkMode = false,
            shouldDisplayBlock = null,
            // Run the step-state pre-warm on the test scheduler so advanceUntilIdle() awaits it
            // instead of it escaping to Dispatchers.Default and resuming after resetMain().
            backgroundDispatcher = testDispatcher,
        )
        vmWithVars.startWorkflowPresentationFromResult(fetchResult, testOfferings, null, uiConfig)

        vmWithVars.handleWorkflowAction("btn-next", WorkflowTriggerType.ON_PRESS)

        val step2State = vmWithVars.workflowState.value?.stepStates?.get("step-2")
        assertThat(step2State).isNotNull()
        assertThat(
            (step2State!!.mergedCustomVariables["highlight_color"] as? CustomVariableValue.String)?.value,
        ).isEqualTo("gold")
    }

    @Test
    fun `swapping workflow sessions before the previous prewarm starts does not pollute the new cache`() = runTest {
        val vm = createVm()

        vm.startWorkflowPresentationFromResult(fetchResult, testOfferings, null, uiConfig)
        val staleStore = (vm.state.value as PaywallState.Loaded.Components).stateStore

        // A second session starts before the first session's prewarm job has run at all: cancel() marks the
        // still-unscheduled job so its body (and any writes tied to staleStore) never executes.
        vm.startWorkflowPresentationFromResult(fetchResult, testOfferings, null, uiConfig)
        val currentStore = (vm.state.value as PaywallState.Loaded.Components).stateStore
        assertThat(currentStore).isNotSameAs(staleStore)

        advanceUntilIdle()

        val cachedStep2Store = vm.workflowState.value?.stepStates?.get("step-2")?.stateStore
        assertThat(cachedStep2Store).isSameAs(currentStore)
    }

    // endregion

    // region onTransitionComplete

    @Test
    fun `onTransitionComplete clears pendingTransition for the matching id`() {
        val vm = createVm()
        vm.startWorkflowPresentationFromResult(fetchResult, testOfferings, null, uiConfig)
        vm.handleWorkflowAction("btn-next", WorkflowTriggerType.ON_PRESS)
        val id = vm.workflowState.value!!.pendingTransition!!.id

        vm.onTransitionComplete(id)

        assertThat(vm.workflowState.value?.pendingTransition).isNull()
    }

    @Test
    fun `onTransitionComplete with stale id does not clear a newer transition`() {
        val vm = createVm()
        vm.startWorkflowPresentationFromResult(fetchResult, testOfferings, null, uiConfig)
        vm.handleWorkflowAction("btn-next", WorkflowTriggerType.ON_PRESS)
        val staleId = vm.workflowState.value!!.pendingTransition!!.id
        vm.onTransitionComplete(staleId)

        // A new transition starts (back navigation).
        vm.handleBackNavigation()
        val currentId = vm.workflowState.value!!.pendingTransition!!.id
        assertThat(currentId).isNotEqualTo(staleId)

        vm.onTransitionComplete(staleId)

        assertThat(vm.workflowState.value?.pendingTransition?.id).isEqualTo(currentId)
    }

    // endregion

    // region context package

    @Test
    fun `singleStepFallbackId package is applied as context on step with no own packages`() {
        val (result, offerings) = makeContextPackageWorkflow()
        val vm = createVm()

        vm.startWorkflowPresentationFromResult(result, offerings, null, uiConfig)

        val step1State = vm.workflowState.value?.stepStates?.get("step-1")
        assertThat(step1State).isNotNull()
        // Step-1 has no PackageComponents → ownSelection is null → defaultPackageInfo from
        // singleStepFallbackId (step-2) is used. Step-2 defaults to MONTHLY.
        assertThat(step1State!!.selectedPackageInfo?.rcPackage?.identifier)
            .isEqualTo(PackageType.MONTHLY.identifier)
    }

    @Test
    fun `back navigation does not overwrite early step context on return`() {
        val (result, offerings) = makeContextPackageWorkflow()
        val vm = createVm()
        vm.startWorkflowPresentationFromResult(result, offerings, null, uiConfig)

        // Step-1 initial context is MONTHLY (from singleStepFallbackId → step-2 default).
        val step1StateBefore = vm.workflowState.value?.stepStates?.get("step-1")
        assertThat(step1StateBefore?.selectedPackageInfo?.rcPackage?.identifier)
            .isEqualTo(PackageType.MONTHLY.identifier)

        // Navigate to terminal step (step-2) and select ANNUAL (different from default MONTHLY).
        vm.handleWorkflowAction("btn-next", WorkflowTriggerType.ON_PRESS)
        vm.onTransitionComplete(vm.workflowState.value!!.pendingTransition!!.id)
        val terminalState = vm.workflowState.value?.stepStates?.get("step-2")
        assertThat(terminalState).isNotNull()
        terminalState!!.update(PackageType.ANNUAL.identifier!!)

        // Navigate back — step-1's context must remain the initial MONTHLY default.
        vm.handleBackNavigation()
        val step1StateAfter = vm.workflowState.value?.stepStates?.get("step-1")
        assertThat(step1StateAfter?.selectedPackageInfo?.rcPackage?.identifier)
            .isEqualTo(PackageType.MONTHLY.identifier)
    }

    @Test
    fun `back navigation preserves initial context on packageless steps`() {
        // Build a three-step workflow:
        // step-A: no packages, screen-A
        // step-B: no packages, screen-B
        // step-C: terminal with two packages (MONTHLY default + ANNUAL), screen-C
        // singleStepFallbackId = "step-C"
        val screenAId = "screen-A"
        val screenBId = "screen-B"
        val screenCId = "screen-C"
        val threeStepOfferingId = "three_step_offering"

        val earlyScreen1 = WorkflowScreen(
            name = screenAId,
            templateName = "template_v2",
            revision = 1,
            assetBaseURL = URL("https://assets.pawwalls.com"),
            componentsConfig = noPackagesComponentsConfig,
            componentsLocalizations = localizations,
            defaultLocaleIdentifier = defaultLocaleId,
            offeringIdentifier = threeStepOfferingId,
        )
        val earlyScreen2 = WorkflowScreen(
            name = screenBId,
            templateName = "template_v2",
            revision = 1,
            assetBaseURL = URL("https://assets.pawwalls.com"),
            componentsConfig = noPackagesComponentsConfig,
            componentsLocalizations = localizations,
            defaultLocaleIdentifier = defaultLocaleId,
            offeringIdentifier = threeStepOfferingId,
        )
        val terminalScreen3 = WorkflowScreen(
            name = screenCId,
            templateName = "template_v2",
            revision = 1,
            assetBaseURL = URL("https://assets.pawwalls.com"),
            componentsConfig = twoPackageComponentsConfig,
            componentsLocalizations = localizations,
            defaultLocaleIdentifier = defaultLocaleId,
            offeringIdentifier = threeStepOfferingId,
        )

        val stepA = WorkflowStep(
            id = "step-A",
            type = "screen",
            screenId = screenAId,
            triggers = listOf(
                WorkflowTrigger(
                    name = "Next",
                    type = WorkflowTriggerType.ON_PRESS,
                    actionId = "action-next",
                    componentId = "btn-next",
                ),
            ),
            triggerActions = mapOf("action-next" to WorkflowTriggerAction.Step(stepId = "step-B")),
            paramValues = emptyMap(),
        )
        val stepB = WorkflowStep(
            id = "step-B",
            type = "screen",
            screenId = screenBId,
            triggers = listOf(
                WorkflowTrigger(
                    name = "Next",
                    type = WorkflowTriggerType.ON_PRESS,
                    actionId = "action-next",
                    componentId = "btn-next",
                ),
            ),
            triggerActions = mapOf("action-next" to WorkflowTriggerAction.Step(stepId = "step-C")),
            paramValues = emptyMap(),
        )
        val stepC = WorkflowStep(
            id = "step-C",
            type = "screen",
            screenId = screenCId,
            triggers = emptyList(),
            triggerActions = emptyMap(),
            paramValues = offeringParams(threeStepOfferingId),
        )
        val threeStepWorkflow = PublishedWorkflow(
            id = "wfl-three-step",
            displayName = "Three Step",
            initialStepId = "step-A",
            steps = mapOf("step-A" to stepA, "step-B" to stepB, "step-C" to stepC),
            screens = mapOf(screenAId to earlyScreen1, screenBId to earlyScreen2, screenCId to terminalScreen3),
            metadata = emptyMap(),
            singleStepFallbackId = "step-C",
        )
        val threeStepOffering = Offering(
            identifier = threeStepOfferingId,
            serverDescription = "",
            metadata = emptyMap(),
            availablePackages = listOf(TestData.Packages.monthly, TestData.Packages.annual),
            paywallComponents = null,
            webCheckoutURL = null,
        )
        val threeStepOfferings = Offerings(threeStepOffering, mapOf(threeStepOfferingId to threeStepOffering))
        val wflResult = threeStepWorkflow

        val vm = createVm()
        vm.startWorkflowPresentationFromResult(wflResult, threeStepOfferings, null, uiConfig)

        // Navigate step-A → step-B → step-C.
        vm.handleWorkflowAction("btn-next", WorkflowTriggerType.ON_PRESS)
        vm.onTransitionComplete(vm.workflowState.value!!.pendingTransition!!.id)
        vm.handleWorkflowAction("btn-next", WorkflowTriggerType.ON_PRESS)
        vm.onTransitionComplete(vm.workflowState.value!!.pendingTransition!!.id)

        // Select ANNUAL on terminal step-C (different from the MONTHLY default the packageless steps use).
        val terminalState = vm.workflowState.value?.stepStates?.get("step-C")!!
        terminalState.update(PackageType.ANNUAL.identifier!!)

        // Back step-C → step-B: context must stay at initial MONTHLY, not change to ANNUAL.
        vm.handleBackNavigation()
        assertThat(vm.workflowState.value?.stepStates?.get("step-B")?.selectedPackageInfo?.rcPackage?.identifier)
            .isEqualTo(PackageType.MONTHLY.identifier)

        // Complete the transition then back step-B → step-A: still MONTHLY, not ANNUAL.
        vm.onTransitionComplete(vm.workflowState.value!!.pendingTransition!!.id)
        vm.handleBackNavigation()
        assertThat(vm.workflowState.value?.stepStates?.get("step-A")?.selectedPackageInfo?.rcPackage?.identifier)
            .isEqualTo(PackageType.MONTHLY.identifier)
    }

    @Test
    fun `own package selection on packaged step is preserved through back-and-forward navigation`() {
        val (result, offerings) = makeContextPackageWorkflow()
        val vm = createVm()
        vm.startWorkflowPresentationFromResult(result, offerings, null, uiConfig)

        // Navigate to terminal step-2 (has packages, default is MONTHLY).
        vm.handleWorkflowAction("btn-next", WorkflowTriggerType.ON_PRESS)
        vm.onTransitionComplete(vm.workflowState.value!!.pendingTransition!!.id)

        val step2State = vm.workflowState.value?.stepStates?.get("step-2")
        assertThat(step2State).isNotNull()
        assertThat(step2State!!.selectedPackageInfo?.rcPackage?.identifier)
            .isEqualTo(PackageType.MONTHLY.identifier)

        // Select ANNUAL, then navigate back.
        step2State.update(PackageType.ANNUAL.identifier!!)
        vm.handleBackNavigation()

        // Navigate forward to step-2 again — cached selection (ANNUAL) must be preserved.
        vm.handleWorkflowAction("btn-next", WorkflowTriggerType.ON_PRESS)
        vm.onTransitionComplete(vm.workflowState.value!!.pendingTransition!!.id)

        val step2StateAgain = vm.workflowState.value?.stepStates?.get("step-2")
        assertThat(step2StateAgain?.selectedPackageInfo?.rcPackage?.identifier)
            .isEqualTo(PackageType.ANNUAL.identifier)
    }

    @Test
    fun `singleStepFallbackId pointing to missing step produces no context and does not crash`() {
        val (result, offerings) = makeContextPackageWorkflow()
        val brokenResult = result.copy(singleStepFallbackId = "non-existent-step")
        val vm = createVm()

        vm.startWorkflowPresentationFromResult(brokenResult, offerings, null, uiConfig)

        val step1State = vm.workflowState.value?.stepStates?.get("step-1")
        assertThat(step1State).isNotNull()
        assertThat(step1State!!.selectedPackageInfo).isNull()
    }

    @Test
    fun `singleStepFallbackId equal to initialStepId does not crash and own selection is used`() {
        // Edge case: the fallback step IS the initial step — no earlier packageless steps exist,
        // so the pre-computation guard skips re-building the step. The step's own selection
        // (ownSelection) must still win over the self-referential defaultPackageInfo.
        val (twoPackageResult, twoPackageOfferings) = makeTwoPackageWorkflow()
        val singleFallbackResult = twoPackageResult.copy(singleStepFallbackId = "step-1")
        val vm = createVm()

        vm.startWorkflowPresentationFromResult(singleFallbackResult, twoPackageOfferings, null, uiConfig)

        val step1State = vm.workflowState.value?.stepStates?.get("step-1")
        assertThat(step1State).isNotNull()
        // monthlyPackageComponentDefault has isSelectedByDefault = true → MONTHLY wins.
        assertThat(step1State!!.selectedPackageInfo?.rcPackage?.identifier)
            .isEqualTo(PackageType.MONTHLY.identifier)
    }

    // endregion

    // region memory-first single-path (no Loading flash)

    @Test
    fun `Unavailable workflow resolution falls back to the default paywall instead of erroring`() = runTest {
        // This models a workflow offering whose paywall data was skipped during the workflows-enabled parse,
        // with no cached workflows topic available.
        coEvery {
            purchases.resolveWorkflowForPresentation(match { it.identifier == offeringId })
        } returns WorkflowResolution.Unavailable

        val vm = createVm()
        advanceUntilIdle()

        assertThat(vm.state.value).isInstanceOf(PaywallState.Loaded.Legacy::class.java)
        assertThat(vm.state.value).isNotInstanceOf(PaywallState.Error::class.java)
        assertThat(vm.workflowState.value).isNull()
        coVerify(exactly = 0) { purchases.awaitGetWorkflow(any()) }
    }

    @Test
    fun `a missing initial step falls back to the default paywall`() = runTest {
        assertFallsBackToDefaultPaywall(workflow.copy(initialStepId = "missing-step"))
    }

    @Test
    fun `an initial step without a screen id falls back to the default paywall`() = runTest {
        assertFallsBackToDefaultPaywall(
            workflow.copy(steps = workflow.steps + ("step-1" to step1.copy(screenId = null))),
        )
    }

    @Test
    fun `an initial step whose screen is missing falls back to the default paywall`() = runTest {
        assertFallsBackToDefaultPaywall(workflow.copy(screens = workflow.screens - screenId1))
    }

    @Test
    fun `a fetched workflow with a broken fallback step renders the step the branch picks`() = runTest {
        stubFetchedWorkflow(
            workflow.copy(
                screens = workflow.screens - screenId1,
                initialTrigger = WorkflowTriggerAction.Branch(routes = emptyList(), fallbackStepId = "step-1"),
            ),
        )
        coEvery { purchases.resolveBranch(any(), any(), any()) } returns "step-2"

        val vm = createVm()
        advanceUntilIdle()

        assertThat(vm.workflowState.value?.currentStepId).isEqualTo("step-2")
    }

    private fun TestScope.assertFallsBackToDefaultPaywall(fetchedWorkflow: PublishedWorkflow) {
        stubFetchedWorkflow(fetchedWorkflow)

        val vm = createVm()
        advanceUntilIdle()

        assertThat(vm.state.value).isInstanceOf(PaywallState.Loaded.Legacy::class.java)
        assertThat(vm.workflowState.value).isNull()
    }

    private fun stubFetchedWorkflow(fetchedWorkflow: PublishedWorkflow) {
        coEvery {
            purchases.resolveWorkflowForPresentation(match { it.identifier == offeringId })
        } returns WorkflowResolution.Found(fetchedWorkflow.id)
        coEvery { purchases.awaitGetWorkflow(fetchedWorkflow.id) } returns fetchedWorkflow
        coEvery { purchases.awaitGetUiConfig() } returns uiConfig
        coEvery { purchases.awaitOfferings() } returns testOfferings
    }

    @Test
    fun `an offering whose topic workflow is an offering step renders its own paywall`() = runTest {
        // A checkpoint's terminal offering workflow is mapped to its offering in the workflows topic, but it has
        // no screen to render: presenting the offering must not try to render it as a UI workflow.
        val offeringStep = WorkflowStep(id = "offering-step", type = "offering")
        val offeringWorkflow = PublishedWorkflow(
            id = "wfl-offering",
            displayName = "Offering",
            initialStepId = offeringStep.id,
            steps = mapOf(offeringStep.id to offeringStep),
            screens = emptyMap(),
            metadata = emptyMap(),
            singleStepFallbackId = null,
        )
        coEvery {
            purchases.resolveWorkflowForPresentation(match { it.identifier == offeringId })
        } returns WorkflowResolution.Found(offeringWorkflow.id)
        coEvery { purchases.awaitGetWorkflow(offeringWorkflow.id) } returns offeringWorkflow
        // Fetched alongside the workflow body; the fallback decision cancels them.
        coEvery { purchases.awaitGetUiConfig() } returns uiConfig
        coEvery { purchases.awaitOfferings() } returns testOfferings

        val vm = createVm()
        advanceUntilIdle()

        assertThat(vm.state.value).isInstanceOf(PaywallState.Loaded.Legacy::class.java)
        assertThat(vm.state.value).isNotInstanceOf(PaywallState.Error::class.java)
        assertThat(vm.workflowState.value).isNull()
    }

    @Test
    fun `warm cache renders the workflow on the first composition with no Loading state`() {
        // Model Dispatchers.Main.immediate with an unconfined main dispatcher so viewModelScope.launch runs
        // eagerly, as in production. On a warm cache every suspend read resolves without suspending (mockk
        // stubs don't suspend), so the single presentWorkflow path completes inside init and sets Loaded
        // before the first composition would read state — no LoadingPaywall frame.
        val immediateMain = UnconfinedTestDispatcher()
        Dispatchers.setMain(immediateMain)
        try {
            coEvery {
                purchases.resolveWorkflowForPresentation(match { it.identifier == offeringId })
            } returns WorkflowResolution.Found(workflow.id)
            coEvery { purchases.awaitGetWorkflow(workflow.id) } returns fetchResult
            coEvery { purchases.awaitGetUiConfig() } returns uiConfig
            coEvery { purchases.awaitOfferings() } returns testOfferings

            val vm = createVm()

            assertThat(vm.state.value).isInstanceOf(PaywallState.Loaded.Components::class.java)
            assertThat(vm.workflowState.value).isNotNull
            // It is the same single suspend path — the reads are invoked, they just resolve synchronously.
            coVerify(exactly = 1) { purchases.awaitGetWorkflow(workflow.id) }
        } finally {
            Dispatchers.setMain(testDispatcher)
        }
    }

    @Test
    fun `warm cache pre-warm does not write step state inside the composition snapshot`() {
        // Real Looper-backed Main, so viewModelScope behaves as on a device.
        Dispatchers.resetMain()
        val uncaught = mutableListOf<Throwable>()
        val mainThread = Thread.currentThread()
        val previousHandler = mainThread.uncaughtExceptionHandler
        mainThread.uncaughtExceptionHandler = Thread.UncaughtExceptionHandler { _, e -> uncaught += e }
        val backgroundDispatcher = FinishBeforeReturnDispatcher()
        try {
            coEvery {
                purchases.resolveWorkflowForPresentation(match { it.identifier == offeringId })
            } returns WorkflowResolution.Found(workflow.id)
            coEvery { purchases.awaitGetWorkflow(workflow.id) } returns fetchResult
            coEvery { purchases.awaitGetUiConfig() } returns uiConfig

            // Mirrors Recomposer.composing(): viewModel() constructs the VM inside a mutable snapshot.
            val snapshot = Snapshot.takeMutableSnapshot()
            val vm = snapshot.enter {
                PaywallViewModelImpl(
                    resourceProvider = MockResourceProvider(),
                    purchases = purchases,
                    options = PaywallOptions.Builder(dismissRequest = {}).build(),
                    colorScheme = TestData.Constants.currentColorScheme,
                    isDarkMode = false,
                    shouldDisplayBlock = null,
                    backgroundDispatcher = backgroundDispatcher,
                )
            }
            snapshot.apply().check()
            snapshot.dispose()
            shadowOf(Looper.getMainLooper()).idle()

            assertThat(uncaught).isEmpty()
            assertThat(vm.workflowState.value?.stepStates?.keys).containsExactlyInAnyOrder("step-1", "step-2")
        } finally {
            mainThread.uncaughtExceptionHandler = previousHandler
            backgroundDispatcher.close()
            Dispatchers.setMain(testDispatcher)
        }
    }

    @Test
    fun `a cold cache shows Loading then the loaded workflow after the async read`() = runTest {
        // A cold read really suspends; the same single path shows Loading until it resolves.
        val gate = CompletableDeferred<Unit>()
        coEvery { purchases.resolveWorkflowForPresentation(any()) } returns WorkflowResolution.Found(workflow.id)
        coEvery { purchases.awaitGetWorkflow(any()) } coAnswers { gate.await(); fetchResult }
        coEvery { purchases.awaitGetUiConfig() } returns uiConfig
        coEvery { purchases.awaitOfferings() } returns testOfferings

        val vm = createVm()
        advanceUntilIdle()
        assertThat(vm.state.value).isEqualTo(PaywallState.Loading)

        gate.complete(Unit)
        advanceUntilIdle()
        assertThat(vm.state.value).isInstanceOf(PaywallState.Loaded.Components::class.java)
    }

    // endregion

    // region exit offers

    @Test
    fun `preloadExitOffering reads exit offer from singleStepFallbackId step`() = runTest {
        coEvery { purchases.awaitOfferings() } returns testOfferingsWithExitOffer

        val vm = createVm()
        vm.startWorkflowPresentationFromResult(fetchResultWithExitOffer, testOfferingsWithExitOffer, null, uiConfig)
        vm.preloadExitOffering()
        advanceUntilIdle()

        assertThat(vm.preloadedExitOffering?.identifier).isEqualTo(exitOfferingId)
    }

    @Test
    fun `preloadExitOffering without singleStepFallbackId does not set preloaded offering`() = runTest {
        val vm = createVm()
        vm.startWorkflowPresentationFromResult(fetchResult, testOfferings, null, uiConfig)
        vm.preloadExitOffering()
        advanceUntilIdle()

        assertThat(vm.preloadedExitOffering).isNull()
    }

    @Test
    fun `preloadExitOffering with unknown exit offering id leaves preloaded offering null`() = runTest {
        // testOfferings does NOT include exitOfferingId
        coEvery { purchases.awaitOfferings() } returns testOfferings

        val vm = createVm()
        vm.startWorkflowPresentationFromResult(fetchResultWithExitOffer, testOfferings, null, uiConfig)
        vm.preloadExitOffering()
        advanceUntilIdle()

        assertThat(vm.preloadedExitOffering).isNull()
    }

    @Test
    fun `preloadExitOffering not-found result is not re-attempted when same offerings are re-set`() = runTest {
        val vm = createVm()
        vm.startWorkflowPresentationFromResult(fetchResultWithExitOffer, testOfferings, null, uiConfig)
        vm.preloadExitOffering()
        assertThat(vm.preloadedExitOffering).isNull()

        // Simulate locale/colour/options refresh pushing the same workflow data again.
        vm.startWorkflowPresentationFromResult(fetchResultWithExitOffer, testOfferings, null, uiConfig)

        // Still null — carry-forward prevented a redundant lookup and a duplicate error log.
        assertThat(vm.preloadedExitOffering).isNull()
    }

    @Test
    fun `preloadExitOffering re-resolves when offerings are refreshed and now contain the exit offering`() = runTest {
        val vm = createVm()
        // First update: exit offering absent.
        vm.startWorkflowPresentationFromResult(fetchResultWithExitOffer, testOfferings, null, uiConfig)
        vm.preloadExitOffering()
        assertThat(vm.preloadedExitOffering).isNull()

        // Second update: fresh offerings that now include the exit offering.
        vm.startWorkflowPresentationFromResult(fetchResultWithExitOffer, testOfferingsWithExitOffer, null, uiConfig)

        assertThat(vm.preloadedExitOffering?.identifier).isEqualTo(exitOfferingId)
    }

    @Test
    fun `closePaywall with preloaded exit offer calls dismissRequestWithExitOffering`() = runTest {
        coEvery { purchases.awaitOfferings() } returns testOfferingsWithExitOffer

        var receivedExitOffering: Offering? = null
        val vm = createVm(
            dismissRequestWithExitOffering = { offering, _, _ ->
                receivedExitOffering = offering
            },
        )
        vm.startWorkflowPresentationFromResult(fetchResultWithExitOffer, testOfferingsWithExitOffer, null, uiConfig)
        vm.preloadExitOffering()
        advanceUntilIdle()
        vm.handleWorkflowAction("btn-next", WorkflowTriggerType.ON_PRESS)

        // Confirm the offering was preloaded before testing the close behaviour.
        assertThat(vm.preloadedExitOffering?.identifier).isEqualTo(exitOfferingId)

        vm.closePaywall()

        assertThat(receivedExitOffering?.identifier).isEqualTo(exitOfferingId)
    }

    @Test
    fun `closePaywall before exit offer workflow step does not call dismissRequestWithExitOffering with offering`() = runTest {
        coEvery { purchases.awaitOfferings() } returns testOfferingsWithExitOffer

        var receivedExitOffering: Offering? = exitOffering
        val vm = createVm(
            dismissRequestWithExitOffering = { offering, _, _ ->
                receivedExitOffering = offering
            },
        )
        vm.startWorkflowPresentationFromResult(fetchResultWithExitOffer, testOfferingsWithExitOffer, null, uiConfig)
        vm.preloadExitOffering()
        advanceUntilIdle()

        // The exit offer is preloaded, but the current workflow step is still step-1.
        assertThat(vm.preloadedExitOffering?.identifier).isEqualTo(exitOfferingId)

        vm.closePaywall()

        assertThat(receivedExitOffering).isNull()
    }

    @Test
    fun `preloadExitOffering called before workflow data arrives still preloads once data is set`() = runTest {
        // Mirrors PaywallActivity's LaunchedEffect ordering: preloadExitOffering() fires before
        // the async workflow fetch has populated currentWorkflowResult.
        coEvery { purchases.awaitOfferings() } returns testOfferingsWithExitOffer

        val vm = createVm()
        vm.preloadExitOffering()
        vm.startWorkflowPresentationFromResult(fetchResultWithExitOffer, testOfferingsWithExitOffer, null, uiConfig)
        advanceUntilIdle()

        assertThat(vm.preloadedExitOffering?.identifier).isEqualTo(exitOfferingId)
    }

    @Test
    fun `startWorkflowPresentationFromResult with same workflow data reloads preloaded exit offering`() = runTest {
        val vm = createVm()
        vm.preloadExitOffering()
        vm.startWorkflowPresentationFromResult(fetchResultWithExitOffer, testOfferingsWithExitOffer, null, uiConfig)
        assertThat(vm.preloadedExitOffering?.identifier).isEqualTo(exitOfferingId)

        vm.startWorkflowPresentationFromResult(fetchResultWithExitOffer, testOfferingsWithExitOffer, null, uiConfig)
        assertThat(vm.preloadedExitOffering?.identifier).isEqualTo(exitOfferingId)
    }

    @Test
    fun `preloadExitOffering uses singleStepFallbackId to locate exit offer`() = runTest {
        coEvery { purchases.awaitOfferings() } returns testOfferingsWithExitOffer

        val vm = createVm()
        vm.startWorkflowPresentationFromResult(fetchResultWithFallback, testOfferingsWithExitOffer, null, uiConfig)
        vm.preloadExitOffering()
        advanceUntilIdle()

        assertThat(vm.preloadedExitOffering?.identifier).isEqualTo(exitOfferingId)
    }

    @Test
    fun `preloadExitOffering reads exit offer from single-step workflow`() = runTest {
        coEvery { purchases.awaitOfferings() } returns testOfferingsWithExitOffer

        val vm = createVm()
        vm.startWorkflowPresentationFromResult(singleStepFetchResultWithExitOffer, testOfferingsWithExitOffer, null, uiConfig)
        vm.preloadExitOffering()
        advanceUntilIdle()

        assertThat(vm.preloadedExitOffering?.identifier).isEqualTo(exitOfferingId)
    }

    // endregion exit offers

    // region event tracking

    @Test
    fun `workflow load tracks StepStarted with start entryReason`() {
        val captured = mutableListOf<FeatureEvent>()
        every { purchases.track(any()) } answers {
            captured.add(firstArg())
        }

        val vm = createVm()
        vm.startWorkflowPresentationFromResult(fetchResult, testOfferings, null, uiConfig)

        val started = captured.filterIsInstance<WorkflowEvent.StepStarted>()
        assertThat(started).hasSize(1)
        assertThat(started.first().workflowId).isEqualTo("wfl-test")
        assertThat(started.first().stepId).isEqualTo("step-1")
        assertThat(started.first().entryReason).isEqualTo("start")
        assertThat(started.first().fromStepId).isNull()
        assertThat(started.first().isFirstStep).isTrue
        assertThat(started.first().isLastStep).isFalse
        assertThat(started.first().traceId).isNotEmpty()
    }

    @Test
    fun `workflow load from a checkpoint offering uses the checkpoint trace id`() = runTest {
        val captured = mutableListOf<FeatureEvent>()
        every { purchases.track(any()) } answers {
            captured.add(firstArg())
        }
        val checkpointContext = testOfferings.all.values.first()
            .withPresentedCheckpointIdentifier("app_start", traceId = "hit_trace")
            .availablePackages.first().presentedOfferingContext

        val vm = createVm()
        vm.startWorkflowPresentationFromResult(fetchResult, testOfferings, checkpointContext, uiConfig)
        advanceUntilIdle()

        assertThat(captured.filterIsInstance<WorkflowEvent.StepStarted>().single().traceId).isEqualTo("hit_trace")
        val loadedOffering = (vm.state.value as PaywallState.Loaded.Components).offering
        assertThat(loadedOffering.availablePackages.first().presentedOfferingContext.traceId).isEqualTo("hit_trace")
    }

    @Test
    fun `color scheme rebuild during workflow does not track another StepStarted`() {
        val captured = mutableListOf<FeatureEvent>()
        every { purchases.track(any()) } answers { captured.add(firstArg()) }

        val vm = createVm()
        vm.startWorkflowPresentationFromResult(fetchResult, testOfferings, null, uiConfig)
        val initialTraceId = captured.filterIsInstance<WorkflowEvent.StepStarted>().single().traceId
        captured.clear()

        vm.refreshStateIfColorsChanged(
            colorScheme = TestData.Constants.currentColorScheme.copy(primary = Color.Black),
            isDark = true,
        )

        assertThat(captured.filterIsInstance<WorkflowEvent>()).isEmpty()
        assertThat(vm.workflowState.value?.currentStepId).isEqualTo("step-1")

        vm.handleWorkflowAction("btn-next", WorkflowTriggerType.ON_PRESS)

        val navigationTraceIds = captured.filterIsInstance<WorkflowEvent>().map { it.traceId }.distinct()
        assertThat(navigationTraceIds).isEqualTo(listOf(initialTraceId))
    }

    @Test
    fun `failed initial step after successful fallback cache build does not complete fallback step`() {
        val captured = mutableListOf<FeatureEvent>()
        every { purchases.track(any()) } answers { captured.add(firstArg()) }
        val workflowWithFailingInitialAndSuccessfulFallback = PublishedWorkflow(
            id = "wfl-failing-with-fallback",
            displayName = "Failing with fallback",
            initialStepId = "step-1",
            steps = mapOf("step-1" to step1WithEmptyOffering, "step-2" to step2),
            screens = mapOf(
                "screen-empty-initial" to screenWithEmptyOffering2,
                screenId2 to makeScreen(screenId2),
            ),
            metadata = emptyMap(),
            singleStepFallbackId = "step-2",
        )

        val vm = createVm()
        vm.startWorkflowPresentationFromResult(
            workflowWithFailingInitialAndSuccessfulFallback,
            testOfferingsWithEmpty,
            null,
            uiConfig,
        )

        assertThat(captured.filterIsInstance<WorkflowEvent>()).isEmpty()
        assertThat(vm.workflowState.value).isNull()
        assertThat(vm.state.value).isInstanceOf(PaywallState.Error::class.java)
    }

    @Test
    fun `forward navigation fires StepCompleted for current step and StepStarted for next`() {
        val captured = mutableListOf<FeatureEvent>()
        every { purchases.track(any()) } answers { captured.add(firstArg()) }

        val vm = createVm()
        vm.startWorkflowPresentationFromResult(fetchResult, testOfferings, null, uiConfig)
        captured.clear()

        vm.handleWorkflowAction("btn-next", WorkflowTriggerType.ON_PRESS)

        val workflowEvents = captured.filterIsInstance<WorkflowEvent>()
        // Expect: StepCompleted(step-1, to=step-2), StepStarted(step-2, forward)
        assertThat(workflowEvents).hasSize(2)
        val completed = workflowEvents[0] as WorkflowEvent.StepCompleted
        assertThat(completed.stepId).isEqualTo("step-1")
        assertThat(completed.toStepId).isEqualTo("step-2")
        assertThat(completed.isFirstStep).isTrue
        assertThat(completed.isLastStep).isFalse
        val nextStarted = workflowEvents[1] as WorkflowEvent.StepStarted
        assertThat(nextStarted.stepId).isEqualTo("step-2")
        assertThat(nextStarted.entryReason).isEqualTo("forward")
        assertThat(nextStarted.fromStepId).isEqualTo("step-1")
        assertThat(nextStarted.isFirstStep).isFalse
        assertThat(nextStarted.isLastStep).isTrue
        assertThat(completed.traceId).isEqualTo(nextStarted.traceId)
    }

    @Test
    fun `back navigation fires StepCompleted for current step and StepStarted for previous with back reason`() {
        val captured = mutableListOf<FeatureEvent>()
        every { purchases.track(any()) } answers { captured.add(firstArg()) }

        val vm = createVm()
        vm.startWorkflowPresentationFromResult(fetchResult, testOfferings, null, uiConfig)
        vm.handleWorkflowAction("btn-next", WorkflowTriggerType.ON_PRESS)
        vm.onTransitionComplete(vm.workflowState.value!!.pendingTransition!!.id)
        captured.clear() // clear load + forward nav events

        vm.handleBackNavigation()

        val workflowEvents = captured.filterIsInstance<WorkflowEvent>()
        assertThat(workflowEvents).hasSize(2)
        val completed = workflowEvents[0] as WorkflowEvent.StepCompleted
        assertThat(completed.stepId).isEqualTo("step-2")
        assertThat(completed.toStepId).isEqualTo("step-1")
        assertThat(completed.isFirstStep).isFalse
        assertThat(completed.isLastStep).isTrue
        val started = workflowEvents[1] as WorkflowEvent.StepStarted
        assertThat(started.stepId).isEqualTo("step-1")
        assertThat(started.entryReason).isEqualTo("back")
        assertThat(started.fromStepId).isEqualTo("step-2")
        assertThat(started.isFirstStep).isTrue
        assertThat(started.isLastStep).isFalse
    }

    @Test
    fun `closePaywall during workflow fires StepCompleted with null toStepId`() {
        val captured = mutableListOf<FeatureEvent>()
        every { purchases.track(any()) } answers { captured.add(firstArg()) }

        val vm = createVm()
        vm.startWorkflowPresentationFromResult(fetchResult, testOfferings, null, uiConfig)
        captured.clear() // clear load event

        vm.closePaywall(result = null)

        val completed = captured.filterIsInstance<WorkflowEvent.StepCompleted>().single()
        assertThat(completed.stepId).isEqualTo("step-1")
        assertThat(completed.toStepId).isNull()
    }

    @Test
    fun `no experiment is reported without the workflow blob ref`() {
        val experimentStep1 = step1.copy(
            paramValues = mapOf(
                "experiment_id" to JsonPrimitive("exp_abc"),
                "experiment_variant" to JsonPrimitive("b"),
            ),
        )
        val experimentWorkflow = workflow.copy(steps = mapOf("step-1" to experimentStep1, "step-2" to step2))
        val captured = mutableListOf<FeatureEvent>()
        every { purchases.track(any()) } answers { captured.add(firstArg()) }

        val vm = createVm()
        vm.startWorkflowPresentationFromResult(experimentWorkflow, testOfferings, null, uiConfig)

        val started = captured.filterIsInstance<WorkflowEvent.StepStarted>().single()
        assertThat(started.experiment).isNull()
    }

    @Test
    fun `step events carry the step experiment data and the workflow blob ref`() {
        val experimentStep1 = step1.copy(
            paramValues = mapOf(
                "experiment_id" to JsonPrimitive("exp_abc"),
                "experiment_variant" to JsonPrimitive("b"),
            ),
        )
        val experimentWorkflow = workflow.copy(steps = mapOf("step-1" to experimentStep1, "step-2" to step2))
        val captured = mutableListOf<FeatureEvent>()
        every { purchases.track(any()) } answers { captured.add(firstArg()) }

        val vm = createVm()
        vm.startWorkflowPresentationFromResult(
            experimentWorkflow,
            testOfferings,
            null,
            uiConfig,
            workflowBlobRef = "blob-ref-1",
        )
        vm.handleWorkflowAction("btn-next", WorkflowTriggerType.ON_PRESS)
        vm.onTransitionComplete(vm.workflowState.value!!.pendingTransition!!.id)
        vm.handleBackNavigation()
        vm.closePaywall(result = null)

        val started = captured.filterIsInstance<WorkflowEvent.StepStarted>()
        val completed = captured.filterIsInstance<WorkflowEvent.StepCompleted>()
        val close = captured.filterIsInstance<WorkflowEvent.Close>().single()

        val step1Started = started.filter { it.stepId == "step-1" }
        assertThat(step1Started).hasSize(2)
        assertThat(step1Started.map { it.experiment?.experimentId }).containsOnly("exp_abc")
        assertThat(step1Started.map { it.experiment?.experimentVariant }).containsOnly("b")
        assertThat(step1Started.map { it.workflowBlobRef }).containsOnly("blob-ref-1")
        // step-1 completes twice: once on forward navigation, once from closePaywall.
        val step1Completed = completed.filter { it.stepId == "step-1" }
        assertThat(step1Completed).hasSize(2)
        assertThat(step1Completed.map { it.experiment?.experimentId }).containsOnly("exp_abc")
        assertThat(step1Completed.map { it.experiment?.experimentVariant }).containsOnly("b")
        assertThat(close.stepId).isEqualTo("step-1")
        assertThat(close.experiment?.experimentId).isEqualTo("exp_abc")
        assertThat(close.experiment?.experimentVariant).isEqualTo("b")
        assertThat(close.workflowBlobRef).isEqualTo("blob-ref-1")

        val step2Started = started.single { it.stepId == "step-2" }
        assertThat(step2Started.experiment).isNull()
        val step2Completed = completed.single { it.stepId == "step-2" }
        assertThat(step2Completed.experiment).isNull()
    }

    @Test
    fun `step events carry the workflow blob ref outside an experiment`() {
        val captured = mutableListOf<FeatureEvent>()
        every { purchases.track(any()) } answers { captured.add(firstArg()) }

        val vm = createVm()
        vm.startWorkflowPresentationFromResult(
            fetchResult,
            testOfferings,
            null,
            uiConfig,
            workflowBlobRef = "blob-ref-1",
        )
        vm.handleWorkflowAction("btn-next", WorkflowTriggerType.ON_PRESS)
        vm.onTransitionComplete(vm.workflowState.value!!.pendingTransition!!.id)
        vm.closePaywall(result = null)

        val workflowEvents = captured.filterIsInstance<WorkflowEvent>()
        assertThat(workflowEvents).isNotEmpty
        workflowEvents.forEach { event ->
            val (blobRef, experiment) = when (event) {
                is WorkflowEvent.StepStarted -> event.workflowBlobRef to event.experiment
                is WorkflowEvent.StepCompleted -> event.workflowBlobRef to event.experiment
                is WorkflowEvent.Close -> event.workflowBlobRef to event.experiment
            }
            assertThat(blobRef).`as`(event::class.simpleName).isEqualTo("blob-ref-1")
            assertThat(experiment).`as`(event::class.simpleName).isNull()
        }
    }

    @Test
    fun `fallback copy events report the raw step id and the original step id`() {
        val copyStepId = "step-2~f"
        val entryStep = step1.copy(
            triggerActions = mapOf("action-next" to WorkflowTriggerAction.Step(stepId = copyStepId)),
        )
        val copyStep = step2.copy(
            id = copyStepId,
            metadata = JsonObject(mapOf("fallback_original_step_id" to JsonPrimitive("step-2"))),
        )
        val fallbackWorkflow = workflow.copy(steps = mapOf("step-1" to entryStep, copyStepId to copyStep))
        val captured = mutableListOf<FeatureEvent>()
        every { purchases.track(any()) } answers { captured.add(firstArg()) }

        val vm = createVm()
        vm.startWorkflowPresentationFromResult(
            fallbackWorkflow,
            testOfferings,
            null,
            uiConfig,
            workflowBlobRef = "blob-ref-1",
        )
        vm.handleWorkflowAction("btn-next", WorkflowTriggerType.ON_PRESS)
        vm.onTransitionComplete(vm.workflowState.value!!.pendingTransition!!.id)
        vm.closePaywall(result = null)

        val entryCompleted = captured.filterIsInstance<WorkflowEvent.StepCompleted>().first { it.stepId == "step-1" }
        assertThat(entryCompleted.toStepId).isEqualTo(copyStepId)
        assertThat(entryCompleted.fallbackOriginalStepId).isNull()

        val copyStarted = captured.filterIsInstance<WorkflowEvent.StepStarted>().single { it.stepId == copyStepId }
        assertThat(copyStarted.fromStepId).isEqualTo("step-1")
        assertThat(copyStarted.fallbackOriginalStepId).isEqualTo("step-2")
        assertThat(copyStarted.workflowBlobRef).isEqualTo("blob-ref-1")
        assertThat(copyStarted.experiment).isNull()

        val close = captured.filterIsInstance<WorkflowEvent.Close>().single()
        assertThat(close.stepId).isEqualTo(copyStepId)
        assertThat(close.fallbackOriginalStepId).isEqualTo("step-2")
    }

    @Test
    fun `closePaywall without a purchase fires workflows Close for the current step`() {
        val captured = mutableListOf<FeatureEvent>()
        every { purchases.track(any()) } answers { captured.add(firstArg()) }

        val vm = createVm()
        vm.startWorkflowPresentationFromResult(fetchResult, testOfferings, null, uiConfig)
        captured.clear() // clear load event

        vm.closePaywall(result = null)

        val close = captured.filterIsInstance<WorkflowEvent.Close>().single()
        assertThat(close.workflowId).isEqualTo(workflow.id)
        assertThat(close.stepId).isEqualTo("step-1")
        assertThat(close.isFirstStep).isTrue
        // step-1 has a trigger to step-2, so it is not the terminal step.
        assertThat(close.isLastStep).isFalse
    }

    @Test
    fun `closePaywall after navigating forward fires workflows Close for the non-initial step`() {
        val captured = mutableListOf<FeatureEvent>()
        every { purchases.track(any()) } answers { captured.add(firstArg()) }

        val vm = createVm()
        vm.startWorkflowPresentationFromResult(fetchResult, testOfferings, null, uiConfig)
        // Navigate step-1 → step-2 (the terminal step) and settle the transition.
        vm.handleWorkflowAction("btn-next", WorkflowTriggerType.ON_PRESS)
        vm.onTransitionComplete(vm.workflowState.value!!.pendingTransition!!.id)
        captured.clear() // clear load + forward nav events

        vm.closePaywall(result = null)

        val close = captured.filterIsInstance<WorkflowEvent.Close>().single()
        assertThat(close.workflowId).isEqualTo(workflow.id)
        assertThat(close.stepId).isEqualTo("step-2")
        // step-2 is reached via a trigger and has none of its own, so it is the last (terminal) step.
        assertThat(close.isFirstStep).isFalse
        assertThat(close.isLastStep).isTrue
    }

    @Test
    fun `closePaywall fires Close even on a non-paywall step that suppresses paywall events`() {
        val captured = mutableListOf<FeatureEvent>()
        every { purchases.track(any()) } answers { captured.add(firstArg()) }
        // step-1 is a context (non-paywall) step: paywall_close is suppressed, but workflow_close
        // is a workflow-level abandonment signal and must still fire.
        val (result, offerings) = makeContextPackageWorkflow()

        val vm = createVm()
        vm.startWorkflowPresentationFromResult(result, offerings, null, uiConfig)
        captured.clear()

        vm.closePaywall(result = null)

        assertThat(captured.filterIsInstance<PaywallEvent>().filter { it.type == PaywallEventType.CLOSE })
            .isEmpty()
        val close = captured.filterIsInstance<WorkflowEvent.Close>().single()
        assertThat(close.stepId).isEqualTo("step-1")
    }

    @Test
    fun `directly opened flows report one standard dismissal after leaving composition from any step type`() {
        val (contextWorkflow, offerings) = makeContextPackageWorkflow()
        val onDismissed = mockk<() -> Unit>(relaxed = true)
        every { purchases.flowDismissalWork(any(), any()) } answers { { _: Boolean -> onDismissed() } }

        val vm = createVm()
        val sources = listOf(fetchResult to testOfferings, contextWorkflow to offerings)
        sources.forEachIndexed { index, (workflow, workflowOfferings) ->
            vm.onPaywallPresented()
            vm.startWorkflowPresentationFromResult(workflow, workflowOfferings, null, uiConfig)

            vm.closePaywall()
            vm.closePaywall()
            verify(exactly = index) { onDismissed() }

            vm.onPaywallDismissed()
            vm.onPaywallDismissed()
            verify(exactly = index + 1) { onDismissed() }
        }
        verify(exactly = 1) { purchases.flowDismissalWork(any(), FlowDismissalSource.FLOW_PAYWALL_STEP) }
        verify(exactly = 1) { purchases.flowDismissalWork(any(), FlowDismissalSource.FLOW_NON_PAYWALL_STEP) }
    }

    @Test
    fun `a confirmed Flow close records one standard dismissal with the hosting task`() {
        val onDismissed = mockk<() -> Unit>(relaxed = true)
        val activity = mockk<Activity>(relaxed = true)
        every { activity.taskId } returns 12
        every { purchases.flowDismissalWork(12, any()) } answers { { _: Boolean -> onDismissed() } }
        val vm = createVm()
        vm.onPaywallPresented(activity)
        vm.startWorkflowPresentationFromResult(fetchResult, testOfferings, null, uiConfig)

        vm.closePaywall()
        verify(exactly = 0) { onDismissed() }

        vm.onPaywallDismissed()
        vm.onPaywallDismissed()
        verify(exactly = 1) { onDismissed() }
    }

    @Test
    fun `host removal without a confirmed Flow close does not record a standard dismissal`() {
        val vm = createVm()
        vm.onPaywallPresented()
        vm.startWorkflowPresentationFromResult(fetchResult, testOfferings, null, uiConfig)

        vm.onPaywallDismissed()

        verify(exactly = 0) { purchases.flowDismissalWork(any(), any()) }
    }

    @Test
    fun `a Flow dismissal with an exit offer waits for the host to complete the handoff`() = runTest {
        val onDismissed = mockk<() -> Unit>(relaxed = true)
        every { purchases.flowDismissalWork(any(), any()) } answers { { _: Boolean -> onDismissed() } }
        coEvery { purchases.awaitOfferings() } returns testOfferingsWithExitOffer
        val handoff = ExitOfferDismissalHandoff()
        val vm = createVm(
            dismissRequestWithExitOffering = { offering, _, _ ->
                assertThat(offering?.identifier).isEqualTo(exitOfferingId)
            },
            exitOfferHandoff = handoff::stage,
        )
        vm.onPaywallPresented()
        vm.startWorkflowPresentationFromResult(fetchResultWithExitOffer, testOfferingsWithExitOffer, null, uiConfig)
        vm.preloadExitOffering()
        advanceUntilIdle()
        vm.handleWorkflowAction("btn-next", WorkflowTriggerType.ON_PRESS)

        vm.closePaywall()
        vm.onPaywallDismissed()
        verify(exactly = 0) { onDismissed() }

        val complete = handoff.takeCompletion()
        complete(true)
        complete(true)
        handoff.complete()
        verify(exactly = 1) { onDismissed() }
    }

    @Test
    fun `in-flow back and recreation do not stage a standard dismissal`() {
        val vm = createVm()
        vm.startWorkflowPresentationFromResult(fetchResult, testOfferings, null, uiConfig)
        vm.onPaywallPresented()
        vm.handleWorkflowAction("btn-next", WorkflowTriggerType.ON_PRESS)

        assertThat(vm.handleBackNavigation()).isTrue()
        vm.onPaywallDismissed(isChangingConfigurations = true)
        vm.onPaywallPresented()

        verify(exactly = 0) { purchases.flowDismissalWork(any(), any()) }
    }

    @Test
    fun `recreation does not confirm a pending direct flow dismissal`() {
        val onDismissed = mockk<() -> Unit>(relaxed = true)
        every { purchases.flowDismissalWork(any(), any()) } answers { { _: Boolean -> onDismissed() } }
        val vm = createVm()
        vm.startWorkflowPresentationFromResult(fetchResult, testOfferings, null, uiConfig)
        vm.onPaywallPresented()

        vm.closePaywall()
        vm.onPaywallDismissed(isChangingConfigurations = true)
        vm.onPaywallPresented()
        vm.onPaywallDismissed()

        verify(exactly = 1) { purchases.flowDismissalWork(any(), any()) }
        verify(exactly = 0) { onDismissed() }
    }

    @Test
    fun `closePaywall clears workflowState`() {
        val vm = createVm()
        vm.startWorkflowPresentationFromResult(fetchResult, testOfferings, null, uiConfig)
        assertThat(vm.workflowState.value).isNotNull()

        vm.closePaywall(result = null)

        assertThat(vm.workflowState.value).isNull()
    }

    @Test
    fun `dismissed retained ViewModel resets to Loading then reopens at initial step`() = runTest {
        coEvery {
            purchases.resolveWorkflowForPresentation(match { it.identifier == offeringId })
        } returns WorkflowResolution.Found(workflow.id)
        coEvery { purchases.awaitGetWorkflow(workflow.id) } returns workflow
        coEvery { purchases.awaitGetUiConfig() } returns uiConfig

        val vm = createVm()
        advanceUntilIdle()
        assertThat(vm.workflowState.value?.currentStepId).isEqualTo("step-1")
        val initialVisitId = requireNotNull(vm.workflowState.value).visitId

        vm.handleWorkflowAction("btn-next", WorkflowTriggerType.ON_PRESS)
        assertThat(vm.workflowState.value?.currentStepId).isEqualTo("step-2")
        val renderedState = vm.state.value

        vm.closePaywall(result = null)
        assertThat(vm.state.value).isSameAs(renderedState)

        vm.onPaywallDismissed()
        assertThat(vm.state.value).isEqualTo(PaywallState.Loading)

        vm.onPaywallPresented()
        advanceUntilIdle()

        assertThat(vm.workflowState.value?.currentStepId).isEqualTo("step-1")
        assertThat(vm.workflowState.value?.visitId).isEqualTo(initialVisitId)
    }

    @Test
    fun `refresh requested during teardown cannot overwrite Loading after disposal`() = runTest {
        val refreshGate = CompletableDeferred<Unit>()
        coEvery { purchases.awaitOfferings() } coAnswers {
            refreshGate.await()
            Offerings(
                current = TestData.template1Offering,
                all = mapOf(TestData.template1Offering.identifier to TestData.template1Offering),
            )
        }
        val vm = PaywallViewModelImpl(
            resourceProvider = MockResourceProvider(),
            purchases = purchases,
            options = PaywallOptions.Builder(dismissRequest = {})
                .setOffering(TestData.template1Offering)
                .build(),
            colorScheme = TestData.Constants.currentColorScheme,
            isDarkMode = false,
            shouldDisplayBlock = null,
            backgroundDispatcher = testDispatcher,
        )
        advanceUntilIdle()
        assertThat(vm.state.value).isInstanceOf(PaywallState.Loaded::class.java)

        vm.closePaywall(result = null)
        vm.updateOptions(PaywallOptions.Builder(dismissRequest = {}).build())
        runCurrent()
        vm.onPaywallDismissed()

        assertThat(vm.state.value).isEqualTo(PaywallState.Loading)
        refreshGate.complete(Unit)
        advanceUntilIdle()
        assertThat(vm.state.value).isEqualTo(PaywallState.Loading)
    }

    @Test
    fun `impression is not tracked from stale state after closePaywall`() {
        val captured = mutableListOf<FeatureEvent>()
        every { purchases.track(any()) } answers { captured.add(firstArg()) }

        val vm = createVm()
        vm.startWorkflowPresentationFromResult(fetchResult, testOfferings, null, uiConfig)
        vm.trackPaywallImpressionIfNeeded()
        vm.closePaywall(result = null)
        captured.clear()

        vm.trackPaywallImpressionIfNeeded()

        val impressions = captured.filterIsInstance<PaywallEvent>()
            .filter { it.type == PaywallEventType.IMPRESSION }
        assertThat(impressions).isEmpty()
    }

    @Test
    fun `impression after closePaywall from non-paywall step is not suppressed`() {
        val captured = mutableListOf<FeatureEvent>()
        every { purchases.track(any()) } answers { captured.add(firstArg()) }
        val (result, offerings) = makeContextPackageWorkflow()

        val vm = createVm()
        vm.startWorkflowPresentationFromResult(result, offerings, null, uiConfig)
        // step-1 is a context (non-paywall) step, so currentWorkflowStepTracksPaywallEvents = false
        vm.trackPaywallImpressionIfNeeded()
        assertThat(captured.filterIsInstance<PaywallEvent>()).isEmpty()

        vm.closePaywall(result = null)
        captured.clear()

        // After close, simulate the VM being re-presented at step-2 and verify impression is tracked normally
        // (not suppressed by stale state).
        vm.onPaywallPresented()
        vm.startWorkflowPresentationFromResult(fetchResult, testOfferings, null, uiConfig)
        vm.trackPaywallImpressionIfNeeded()

        val impressions = captured.filterIsInstance<PaywallEvent>()
            .filter { it.type == PaywallEventType.IMPRESSION }
        assertThat(impressions).isNotEmpty()
    }

    @Test
    fun `a failed purchase during a workflow is handed to the error presenter`() = runTest {
        coEvery { purchases.awaitPurchase(any()) } throws
            PurchasesException(PurchasesError(PurchasesErrorCode.StoreProblemError))
        val presented = mutableListOf<CheckpointFailureKind>()
        val vm = createVm(errorPresenter = { _, kind, _ -> presented += kind })
        vm.startWorkflowPresentationFromResult(fetchResult, testOfferings, null, uiConfig)
        advanceUntilIdle()

        vm.handlePackagePurchase(activity = mockk<Activity>(), pkg = TestData.Packages.monthly)

        assertThat(presented).containsExactly(CheckpointFailureKind.FLOW_ACTION_FAILED)
        assertThat(vm.actionError.value).isNull()
    }

    @Test
    fun `completing the error presenter mid-flow keeps the current step`() = runTest {
        coEvery { purchases.awaitPurchase(any()) } throws
            PurchasesException(PurchasesError(PurchasesErrorCode.StoreProblemError))
        var completion: ErrorPresenter.Completion? = null
        val dismissals = mutableListOf<PaywallDismissReason>()
        val vm = createVm(
            dismissRequestWithExitOffering = { _, _, reason -> dismissals += reason },
            errorPresenter = { _, _, c -> completion = c },
        )
        vm.startWorkflowPresentationFromResult(fetchResult, testOfferings, null, uiConfig)
        vm.handleWorkflowAction("btn-next", WorkflowTriggerType.ON_PRESS)
        vm.onTransitionComplete(vm.workflowState.value!!.pendingTransition!!.id)
        advanceUntilIdle()
        vm.handlePackagePurchase(activity = mockk<Activity>(), pkg = TestData.Packages.monthly)

        completion!!.complete()
        advanceUntilIdle()

        assertThat(dismissals).isEmpty()
        assertThat(vm.workflowState.value?.currentStepId).isEqualTo("step-2")
        assertThat(vm.workflowState.value?.pendingTransition).isNull()
    }

    @Test
    fun `RevenueCat purchase completion during workflow fires StepCompleted with null toStepId`() = runTest {
        val captured = mutableListOf<FeatureEvent>()
        every { purchases.track(any()) } answers { captured.add(firstArg()) }
        coEvery { purchases.awaitPurchase(any()) } returns PurchaseResult(
            storeTransaction = mockk<StoreTransaction>(),
            customerInfo = mockk<CustomerInfo>(),
        )

        val vm = createVm()
        vm.startWorkflowPresentationFromResult(fetchResult, testOfferings, null, uiConfig)
        advanceUntilIdle()
        captured.clear()

        vm.handlePackagePurchase(activity = mockk<Activity>(), pkg = TestData.Packages.monthly)

        val workflowEvents = captured.filterIsInstance<WorkflowEvent>()
        val completed = workflowEvents.filterIsInstance<WorkflowEvent.StepCompleted>()
        assertThat(completed).hasSize(1)
        assertThat(completed[0].stepId).isEqualTo("step-1")
        assertThat(completed[0].toStepId).isNull()
    }

    @Test
    fun `closePaywall after a completed purchase does not fire workflows Close`() = runTest {
        val captured = mutableListOf<FeatureEvent>()
        every { purchases.track(any()) } answers { captured.add(firstArg()) }
        coEvery { purchases.awaitPurchase(any()) } returns PurchaseResult(
            storeTransaction = mockk<StoreTransaction>(),
            customerInfo = mockk<CustomerInfo>(),
        )

        val vm = createVm()
        vm.startWorkflowPresentationFromResult(fetchResult, testOfferings, null, uiConfig)
        advanceUntilIdle()
        vm.handlePackagePurchase(activity = mockk<Activity>(), pkg = TestData.Packages.monthly)
        captured.clear()

        // A close after the purchase completed is not an abandonment, so no workflow_close.
        vm.closePaywall(result = null)
        vm.onPaywallDismissed()

        verify(exactly = 0) { purchases.flowDismissalWork(any(), any()) }
        assertThat(captured.filterIsInstance<WorkflowEvent.Close>()).isEmpty()
    }

    @Test
    fun `closePaywall after a successful restore does not fire workflows Close`() = runTest {
        val captured = mutableListOf<FeatureEvent>()
        every { purchases.track(any()) } answers { captured.add(firstArg()) }
        coEvery { purchases.awaitRestore() } returns mockk<CustomerInfo>()

        // shouldDisplayBlock is null in createVm, so a successful REVENUECAT restore does NOT auto-dismiss
        // and does NOT set purchaseCompleted: the paywall stays up and the user dismisses manually.
        val vm = createVm()
        vm.startWorkflowPresentationFromResult(fetchResult, testOfferings, null, uiConfig)
        advanceUntilIdle()
        vm.handleRestorePurchases()
        advanceUntilIdle()
        captured.clear()

        // Premise: the purchase-completed gate alone would not have suppressed Close here.
        assertThat(vm.purchaseCompleted.value).isFalse

        // A successful restore is a natural exit, not an abandonment, so no workflow_close.
        vm.closePaywall(result = null)

        assertThat(captured.filterIsInstance<WorkflowEvent.Close>()).isEmpty()
        // The workflow was still live (StepCompleted fires on close), so Close was specifically
        // suppressed by the restore flag, not because there was no current step to report.
        assertThat(captured.filterIsInstance<WorkflowEvent.StepCompleted>()).hasSize(1)
    }

    @Test
    fun `a restore that keeps a conditional workflow open still counts as abandonment on close`() = runTest {
        val captured = mutableListOf<FeatureEvent>()
        every { purchases.track(any()) } answers { captured.add(firstArg()) }
        coEvery { purchases.awaitRestore() } returns mockk<CustomerInfo>()
        var dismissals = 0
        val vm = createVm(dismissRequest = { dismissals++ }, shouldDisplayBlock = { true })
        vm.startWorkflowPresentationFromResult(fetchResult, testOfferings, null, uiConfig)
        advanceUntilIdle()
        captured.clear()

        vm.handleRestorePurchases()
        advanceUntilIdle()

        assertThat(dismissals).isZero()
        assertThat(vm.purchaseCompleted.value).isFalse
        assertThat(captured.filterIsInstance<WorkflowEvent.StepCompleted>()).isEmpty()
        vm.closePaywall(result = null)
        assertThat(captured.filterIsInstance<WorkflowEvent.StepCompleted>()).hasSize(1)
        assertThat(captured.filterIsInstance<WorkflowEvent.Close>()).hasSize(1)
    }

    @Test
    fun `default checkpoint restore completes the workflow before reporting Continued`() = runTest {
        val captured = mutableListOf<FeatureEvent>()
        every { purchases.track(any()) } answers { captured.add(firstArg()) }
        val restored = mockk<CustomerInfo> {
            every { entitlements.active } returns mapOf("pro" to mockk<EntitlementInfo>())
        }
        coEvery { purchases.awaitRestore() } returns restored
        val corePurchases = mockk<Purchases>(relaxed = true)
        every { corePurchases.currentActivity } returns mockk(relaxed = true)
        every { corePurchases.getCustomerInfo(CacheFetchPolicy.CACHE_ONLY, any()) } answers {
            secondArg<ReceiveCustomerInfoCallback>().onReceived(mockk {
                every { entitlements.active } returns emptyMap()
            })
        }
        val productId = TestData.Packages.monthly.product.id
        every { corePurchases.internalProductEntitlementMapping() } returns ProductEntitlementMapping(
            mapOf(productId to ProductEntitlementMapping.Mapping(productId, null, listOf("pro"))),
        )
        lateinit var vm: PaywallViewModelImpl
        val window = mockk<CheckpointWorkflowPresenter>(relaxed = true) {
            every { displayedOffering } answers { vm.displayedOffering }
        }
        val presenter = DefaultPaywallPresenter(corePurchases, errorPresenter = { _, _ -> }) { _, _, _ -> window }
        val results = mutableListOf<PaywallPresenter.Completion.Result>()
        var completedStepsBeforeReport = 0
        presenter.present(
            PaywallPresenter.Params(testOffering, "test", emptyMap(), FlowPresentationMode.MODAL_FULL_SCREEN),
        ) { result ->
            completedStepsBeforeReport = captured.filterIsInstance<WorkflowEvent.StepCompleted>().size
            results += result
        }
        val options = presenter.paywallOptions("test") { back -> presenter.onPresentationFinished("test", back) }!!
        vm = PaywallViewModelImpl(
            resourceProvider = MockResourceProvider(), purchases = purchases, options = options,
            colorScheme = TestData.Constants.currentColorScheme, isDarkMode = false,
            shouldDisplayBlock = options.shouldDisplayBlock, backgroundDispatcher = testDispatcher,
        )
        vm.startWorkflowPresentationFromResult(fetchResult, testOfferings, null, uiConfig)
        advanceUntilIdle()
        captured.clear()

        vm.handleRestorePurchases()
        advanceUntilIdle()

        assertThat(results).containsExactly(PaywallPresenter.Completion.Result.Continued)
        assertThat(completedStepsBeforeReport).isOne()
        assertThat(vm.purchaseCompleted.value).isTrue
        assertThat(captured.filterIsInstance<WorkflowEvent.StepCompleted>()).hasSize(1)
        assertThat(captured.filterIsInstance<WorkflowEvent.Close>()).isEmpty()
    }

    @Test
    fun `closePaywall after restore then a re-presentation refresh does not fire workflows Close`() = runTest {
        val captured = mutableListOf<FeatureEvent>()
        every { purchases.track(any()) } answers { captured.add(firstArg()) }
        coEvery { purchases.awaitRestore() } returns mockk<CustomerInfo>()

        val vm = createVm()
        vm.startWorkflowPresentationFromResult(fetchResult, testOfferings, null, uiConfig)
        advanceUntilIdle()
        // Successful restore with shouldDisplayBlock null: the paywall stays open, completion recorded.
        vm.handleRestorePurchases()
        advanceUntilIdle()

        // A refresh re-presents the SAME open session (e.g. updateOptions -> presentWorkflow ->
        // startWorkflowPresentation). The user has NOT dismissed, so the restore completion must survive
        // and still suppress workflow_close on the eventual manual dismiss.
        vm.startWorkflowPresentationFromResult(fetchResult, testOfferings, null, uiConfig)
        advanceUntilIdle()
        captured.clear()

        vm.closePaywall(result = null)

        assertThat(captured.filterIsInstance<WorkflowEvent.Close>()).isEmpty()
    }

    @Test
    fun `closePaywall on a new session after an earlier purchase-dismiss still fires workflows Close`() = runTest {
        val captured = mutableListOf<FeatureEvent>()
        every { purchases.track(any()) } answers { captured.add(firstArg()) }
        every { purchases.purchasesAreCompletedBy } returns PurchasesAreCompletedBy.MY_APP
        coEvery { purchases.awaitSyncPurchases() } returns mockk<CustomerInfo> {
            every { activeSubscriptions } returns setOf()
            every { nonSubscriptionTransactions } returns listOf()
        }
        val myAppPurchaseLogic = object : PaywallPurchaseLogic {
            override suspend fun performPurchase(activity: Activity, params: PaywallPurchaseLogicParams) =
                PurchaseLogicResult.Success
            override suspend fun performRestore(customerInfo: CustomerInfo) = PurchaseLogicResult.Success
        }

        val vm = PaywallViewModelImpl(
            resourceProvider = MockResourceProvider(),
            purchases = purchases,
            options = PaywallOptions.Builder(dismissRequest = {}).setPurchaseLogic(myAppPurchaseLogic).build(),
            colorScheme = TestData.Constants.currentColorScheme,
            isDarkMode = false,
            shouldDisplayBlock = null,
            backgroundDispatcher = testDispatcher,
        )
        vm.startWorkflowPresentationFromResult(fetchResult, testOfferings, null, uiConfig)
        advanceUntilIdle()
        // MY_APP purchase completes and auto-dismisses the paywall (closePaywall -> clearWorkflowState),
        // which ends the session.
        vm.handlePackagePurchase(activity = mockk<Activity>(), pkg = TestData.Packages.monthly)
        advanceUntilIdle()

        // The same ViewModel later presents a NEW workflow session. _purchaseCompleted stays true (sticky),
        // but this session had no purchase, so abandoning it must still emit workflow_close.
        vm.startWorkflowPresentationFromResult(fetchResult, testOfferings, null, uiConfig)
        advanceUntilIdle()
        captured.clear()

        vm.closePaywall(result = null)

        val close = captured.filterIsInstance<WorkflowEvent.Close>().single()
        assertThat(close.stepId).isEqualTo("step-1")
    }

    @Test
    fun `closePaywall on a new session after a REVENUECAT purchase-dismiss still fires workflows Close`() = runTest {
        val captured = mutableListOf<FeatureEvent>()
        every { purchases.track(any()) } answers { captured.add(firstArg()) }
        coEvery { purchases.awaitPurchase(any()) } returns PurchaseResult(
            storeTransaction = mockk<StoreTransaction>(),
            customerInfo = mockk<CustomerInfo>(),
        )

        val vm = createVm()
        vm.startWorkflowPresentationFromResult(fetchResult, testOfferings, null, uiConfig)
        advanceUntilIdle()
        // REVENUECAT purchase completes and dismisses via options.dismissRequest() (not closePaywall),
        // which ends the session on an embedded ViewModel that is not destroyed.
        vm.handlePackagePurchase(activity = mockk<Activity>(), pkg = TestData.Packages.monthly)
        advanceUntilIdle()

        // The same ViewModel later presents a NEW workflow session with no purchase, so abandoning it
        // must still emit workflow_close (the completion must not stick past the dismiss).
        vm.startWorkflowPresentationFromResult(fetchResult, testOfferings, null, uiConfig)
        advanceUntilIdle()
        captured.clear()

        vm.closePaywall(result = null)

        val close = captured.filterIsInstance<WorkflowEvent.Close>().single()
        assertThat(close.stepId).isEqualTo("step-1")
    }

    @Test
    fun `MY_APP purchase success during workflow fires StepCompleted with null toStepId`() = runTest {
        val captured = mutableListOf<FeatureEvent>()
        every { purchases.track(any()) } answers { captured.add(firstArg()) }
        every { purchases.purchasesAreCompletedBy } returns PurchasesAreCompletedBy.MY_APP
        coEvery { purchases.awaitSyncPurchases() } returns mockk<CustomerInfo> {
            every { activeSubscriptions } returns setOf()
            every { nonSubscriptionTransactions } returns listOf()
        }

        val myAppPurchaseLogic = object : PaywallPurchaseLogic {
            override suspend fun performPurchase(
                activity: Activity,
                params: PaywallPurchaseLogicParams,
            ): PurchaseLogicResult = PurchaseLogicResult.Success

            override suspend fun performRestore(customerInfo: CustomerInfo): PurchaseLogicResult =
                PurchaseLogicResult.Success
        }

        val vm = PaywallViewModelImpl(
            resourceProvider = MockResourceProvider(),
            purchases = purchases,
            options = PaywallOptions.Builder(dismissRequest = {})
                .setPurchaseLogic(myAppPurchaseLogic)
                .build(),
            colorScheme = TestData.Constants.currentColorScheme,
            isDarkMode = false,
            shouldDisplayBlock = null,
            backgroundDispatcher = testDispatcher,
        )
        vm.startWorkflowPresentationFromResult(fetchResult, testOfferings, null, uiConfig)
        advanceUntilIdle()
        captured.clear()

        vm.handlePackagePurchase(activity = mockk<Activity>(), pkg = TestData.Packages.monthly)

        val workflowEvents = captured.filterIsInstance<WorkflowEvent>()
        val completed = workflowEvents.filterIsInstance<WorkflowEvent.StepCompleted>()
        assertThat(completed).hasSize(1)
        assertThat(completed[0].stepId).isEqualTo("step-1")
        assertThat(completed[0].toStepId).isNull()
    }

    @Test
    fun `RevenueCat restore dismiss during workflow fires StepCompleted with null toStepId`() = runTest {
        val captured = mutableListOf<FeatureEvent>()
        every { purchases.track(any()) } answers { captured.add(firstArg()) }
        coEvery { purchases.awaitRestore() } returns mockk<CustomerInfo>()

        val vm = PaywallViewModelImpl(
            resourceProvider = MockResourceProvider(),
            purchases = purchases,
            options = PaywallOptions.Builder(dismissRequest = {}).build(),
            colorScheme = TestData.Constants.currentColorScheme,
            isDarkMode = false,
            shouldDisplayBlock = { false },
            backgroundDispatcher = testDispatcher,
        )
        vm.startWorkflowPresentationFromResult(fetchResult, testOfferings, null, uiConfig)
        advanceUntilIdle()
        captured.clear()

        vm.handleRestorePurchases()
        advanceUntilIdle()

        val completed = captured.filterIsInstance<WorkflowEvent.StepCompleted>()
        assertThat(completed).hasSize(1)
        assertThat(completed[0].stepId).isEqualTo("step-1")
        assertThat(completed[0].toStepId).isNull()
    }

    @Test
    fun `failed initial workflow load does not fire StepStarted`() {
        val captured = mutableListOf<FeatureEvent>()
        every { purchases.track(any()) } answers { captured.add(firstArg()) }

        val vm = createVm()
        vm.startWorkflowPresentationFromResult(fetchResultFailingInitial, testOfferingsWithEmpty, null, uiConfig)

        val started = captured.filterIsInstance<WorkflowEvent.StepStarted>()
        assertThat(started).isEmpty()
    }

    @Test
    fun `a step that cannot be shown keeps the current step and fires no navigation events`() {
        val captured = mutableListOf<FeatureEvent>()
        every { purchases.track(any()) } answers { captured.add(firstArg()) }

        val vm = createVm()
        vm.startWorkflowPresentationFromResult(fetchResultToError, testOfferingsWithEmpty, null, uiConfig)
        captured.clear() // clear load event

        // Navigate to step-3: computeStateForStep returns Error since its offering has no packages
        vm.handleWorkflowAction("btn-next", WorkflowTriggerType.ON_PRESS)

        assertThat(captured.filterIsInstance<WorkflowEvent>()).isEmpty()
        assertThat(vm.workflowState.value?.currentStepId).isEqualTo("step-1")
        assertThat(vm.state.value).isInstanceOf(PaywallState.Loaded.Components::class.java)
        assertThat(vm.actionError.value?.underlyingErrorMessage).contains("No packages available")
    }

    @Test
    fun `initial step without an offering uses its screen's offering`() {
        val stepWithoutOffering = step1.copy(paramValues = emptyMap())
        val workflowWithoutOffering = workflow.copy(steps = mapOf("step-1" to stepWithoutOffering, "step-2" to step2))

        val vm = createVm()
        vm.startWorkflowPresentationFromResult(workflowWithoutOffering, testOfferings, null, uiConfig)

        val loaded = vm.state.value as PaywallState.Loaded.Components
        assertThat(loaded.workflowScreen?.hasOffering).isTrue
        assertThat(loaded.offering.identifier).isEqualTo(offeringId)
        assertThat(loaded.offering.availablePackages).isEqualTo(testOffering.availablePackages)
    }

    @Test
    fun `step's own offering takes precedence over its screen's offering`() {
        val stepWithOwnOffering = step1.copy(paramValues = offeringParams(exitOfferingId))
        val wfl = workflow.copy(steps = mapOf("step-1" to stepWithOwnOffering, "step-2" to step2))

        val vm = createVm()
        vm.startWorkflowPresentationFromResult(wfl, testOfferingsWithExitOffer, null, uiConfig)

        val loaded = vm.state.value as PaywallState.Loaded.Components
        assertThat(loaded.offering.identifier).isEqualTo(exitOfferingId)
    }

    @Test
    fun `initial step renders without an offering when neither the step nor its screen names one`() {
        val stepWithoutOffering = step1.copy(paramValues = emptyMap())
        val wfl = workflow.copy(
            steps = mapOf("step-1" to stepWithoutOffering, "step-2" to step2),
            screens = workflow.screens + (screenId1 to makeScreen(screenId1).copy(offeringIdentifier = null)),
        )

        val vm = createVm()
        vm.startWorkflowPresentationFromResult(wfl, testOfferings, null, uiConfig)

        assertThat(vm.workflowState.value?.currentStepId).isEqualTo("step-1")
        val loaded = vm.state.value as PaywallState.Loaded.Components
        assertThat(loaded.workflowScreen?.hasOffering).isFalse
        assertThat(loaded.offering.availablePackages).isEmpty()
        every { purchases.store } returns Store.PLAY_STORE
        val webViewStyle = mockk<WebViewComponentStyle> { every { rcPackage } returns null }
        assertThat(webViewContextSnapshot(loaded, webViewStyle, darkMode = false).getValue("offering"))
            .isEqualTo(JsonNull)
    }

    @Test
    fun `a step without an offering gets the fallback step's default package as context`() {
        val (base, offerings) = makeContextPackageWorkflow()
        val vm = createVm()
        vm.startWorkflowPresentationFromResult(base, offerings, null, uiConfig)

        val step1State = vm.workflowState.value?.stepStates?.get("step-1")
        assertThat(step1State).isNotNull
        assertThat(step1State!!.workflowScreen?.hasOffering).isFalse
        assertThat(vm.displayedOffering).isNull()
        assertThat(step1State.offering.availablePackages).isEmpty()
        assertThat(step1State.selectedPackageInfo?.rcPackage?.identifier).isEqualTo(PackageType.MONTHLY.identifier)
    }

    @Test
    fun `a step without an offering emits no paywall events even when tagged as a paywall`() {
        val captured = mutableListOf<FeatureEvent>()
        every { purchases.track(any()) } answers { captured.add(firstArg()) }
        val (base, offerings) = makeContextPackageWorkflow()
        val taggedStep1 = base.steps.getValue("step-1").copy(metadata = screenTypeMetadata(WorkflowScreenType.PAYWALL))
        val wfl = base.copy(
            steps = base.steps + ("step-1" to taggedStep1),
        )

        val vm = createVm()
        vm.startWorkflowPresentationFromResult(wfl, offerings, null, uiConfig)
        vm.trackPaywallImpressionIfNeeded()

        assertThat(captured.filterIsInstance<PaywallEvent>()).isEmpty()

        vm.handleWorkflowAction("btn-next", WorkflowTriggerType.ON_PRESS)
        vm.trackPaywallImpressionIfNeeded()

        val impressions = captured.filterIsInstance<PaywallEvent>().filter { it.type == PaywallEventType.IMPRESSION }
        assertThat(impressions).hasSize(1)
    }

    @Test
    fun `a paywall step that fails validation reports the default paywall revision`() {
        val captured = mutableListOf<FeatureEvent>()
        every { purchases.track(any()) } answers { captured.add(firstArg()) }
        val invalidConfig = ComponentsConfig(
            base = PaywallComponentsConfig(
                stack = StackComponent(components = listOf(TestData.Components.monthlyPackageComponent)),
                background = Background.Color(ColorScheme(light = ColorInfo.Alias(ColorAlias("missing")))),
                stickyFooter = null,
            ),
        )
        val invalidWorkflow = workflow.copy(
            screens = workflow.screens + (screenId1 to makeScreen(screenId1).copy(componentsConfig = invalidConfig)),
        )

        val vm = createVm()
        vm.startWorkflowPresentationFromResult(invalidWorkflow, testOfferings, null, uiConfig)
        vm.trackPaywallImpressionIfNeeded()

        assertThat(vm.state.value).isInstanceOf(PaywallState.Loaded.Legacy::class.java)
        val impressions = captured.filterIsInstance<PaywallEvent>().filter { it.type == PaywallEventType.IMPRESSION }
        assertThat(impressions.map { it.data.paywallRevision }).containsExactly(-1)
        assertThat(impressions.single().data.stepId).isEqualTo("step-1")
    }

    @Test
    fun `a paywall step shown in footer mode reports the default paywall revision`() {
        val captured = mutableListOf<FeatureEvent>()
        every { purchases.track(any()) } answers { captured.add(firstArg()) }

        val vm = createVm(mode = PaywallMode.FOOTER)
        vm.startWorkflowPresentationFromResult(workflow, testOfferings, null, uiConfig)
        vm.trackPaywallImpressionIfNeeded()

        assertThat(vm.state.value).isInstanceOf(PaywallState.Loaded.Legacy::class.java)
        val impressions = captured.filterIsInstance<PaywallEvent>().filter { it.type == PaywallEventType.IMPRESSION }
        assertThat(impressions.map { it.data.paywallRevision }).containsExactly(-1)
        assertThat(impressions.single().data.stepId).isEqualTo("step-1")
    }

    @Test
    fun `a theme change on a default paywall step does not report another impression`() {
        val captured = mutableListOf<FeatureEvent>()
        every { purchases.track(any()) } answers { captured.add(firstArg()) }

        val vm = createVm(mode = PaywallMode.FOOTER)
        vm.startWorkflowPresentationFromResult(workflow, testOfferings, null, uiConfig)
        vm.trackPaywallImpressionIfNeeded()
        vm.refreshStateIfColorsChanged(
            colorScheme = TestData.Constants.currentColorScheme.copy(primary = Color.Black),
            isDark = true,
        )
        vm.trackPaywallImpressionIfNeeded()

        val impressions = captured.filterIsInstance<PaywallEvent>().filter { it.type == PaywallEventType.IMPRESSION }
        assertThat(impressions).hasSize(1)
    }

    @Test
    fun `initial step whose offering is not in offerings errors instead of rendering`() {
        val stepWithUnknownOffering = step1.copy(paramValues = offeringParams("unknown_offering"))
        val workflowWithUnknownOffering =
            workflow.copy(steps = mapOf("step-1" to stepWithUnknownOffering, "step-2" to step2))

        val vm = createVm()
        vm.startWorkflowPresentationFromResult(workflowWithUnknownOffering, testOfferings, null, uiConfig)

        assertThat(vm.workflowState.value).isNull()
        val error = vm.state.value as PaywallState.Error
        assertThat(error.errorMessage).contains("Offering 'unknown_offering' not found for step 'step-1'")
    }

    @Test
    fun `an injected workflow resolves each step's offering from the injected offerings`() = runTest {
        val secondOfferingId = "second_offering"
        val secondOffering = Offering(
            identifier = secondOfferingId,
            serverDescription = "",
            metadata = emptyMap(),
            availablePackages = listOf(TestData.Packages.monthly),
            paywallComponents = null,
            webCheckoutURL = null,
        )
        val twoOfferingWorkflow = workflow.copy(
            steps = mapOf("step-1" to step1, "step-2" to step2.copy(paramValues = offeringParams(secondOfferingId))),
        )
        val offerings = Offerings(
            testOffering,
            mapOf(offeringId to testOffering, secondOfferingId to secondOffering),
        )

        val vm = PaywallViewModelImpl(
            resourceProvider = MockResourceProvider(),
            purchases = purchases,
            options = PaywallOptions.Builder(dismissRequest = {})
                .injectedWorkflow(twoOfferingWorkflow, offerings, uiConfig, traceId = null, workflowBlobRef = null)
                .build(),
            colorScheme = TestData.Constants.currentColorScheme,
            isDarkMode = false,
            shouldDisplayBlock = null,
            backgroundDispatcher = testDispatcher,
        )
        advanceUntilIdle()
        vm.handleWorkflowAction("btn-next", WorkflowTriggerType.ON_PRESS)

        assertThat(vm.workflowState.value?.stepStates?.get("step-1")?.offering?.identifier).isEqualTo(offeringId)
        assertThat(vm.workflowState.value?.stepStates?.get("step-2")?.offering?.identifier)
            .isEqualTo(secondOfferingId)
        coVerify(exactly = 0) { purchases.awaitOfferings() }
    }

    @Test
    fun `a checkpoint workflow adds its identifier only to the offering resolved for a step`() = runTest {
        val checkpointIdentifier = "test_checkpoint"
        val unrelatedOffering = Offering(
            identifier = "unrelated_offering",
            serverDescription = "",
            metadata = emptyMap(),
            availablePackages = listOf(TestData.Packages.monthly),
        )
        val sourceOfferings = Offerings(
            current = testOffering,
            all = mapOf(
                testOffering.identifier to testOffering,
                unrelatedOffering.identifier to unrelatedOffering,
            ),
        )
        val vm = PaywallViewModelImpl(
            resourceProvider = MockResourceProvider(),
            purchases = purchases,
            options = PaywallOptions.Builder(dismissRequest = {})
                .injectedWorkflow(
                    workflow,
                    sourceOfferings,
                    uiConfig,
                    traceId = null,
                    workflowBlobRef = null,
                    checkpointIdentifier = checkpointIdentifier,
                )
                .build(),
            colorScheme = TestData.Constants.currentColorScheme,
            isDarkMode = false,
            shouldDisplayBlock = null,
            backgroundDispatcher = testDispatcher,
        )
        advanceUntilIdle()

        val loadedOffering = (vm.state.value as PaywallState.Loaded.Components).offering
        assertThat(loadedOffering.presentedOfferingContext?.checkpointIdentifier)
            .isEqualTo(checkpointIdentifier)
        assertThat(sourceOfferings.all.values.map { it.presentedOfferingContext?.checkpointIdentifier })
            .containsOnlyNulls()
    }

    @Test
    fun `navigation to a step whose offering is not in offerings keeps the current step with the error`() {
        val stepWithUnknownOffering = step2.copy(paramValues = offeringParams("unknown_offering"))
        val workflowToStepWithUnknownOffering =
            workflow.copy(steps = mapOf("step-1" to step1, "step-2" to stepWithUnknownOffering))

        val captured = mutableListOf<FeatureEvent>()
        every { purchases.track(any()) } answers { captured.add(firstArg()) }
        val vm = createVm()
        vm.startWorkflowPresentationFromResult(workflowToStepWithUnknownOffering, testOfferings, null, uiConfig)
        captured.clear()

        vm.handleWorkflowAction("btn-next", WorkflowTriggerType.ON_PRESS)

        assertThat(vm.workflowState.value?.currentStepId).isEqualTo("step-1")
        assertThat(vm.workflowState.value?.pendingTransition).isNull()
        val error = vm.actionError.value!!
        assertThat(error.code).isEqualTo(PurchasesErrorCode.ConfigurationError)
        assertThat(error.underlyingErrorMessage).contains("Offering 'unknown_offering' not found for step 'step-2'")
        assertThat(captured.filterIsInstance<WorkflowEvent>()).isEmpty()
    }

    @Test
    fun `a step that cannot be shown is handed to the error presenter as an error during the flow`() {
        val stepWithUnknownOffering = step2.copy(paramValues = offeringParams("unknown_offering"))
        val workflowToStepWithUnknownOffering =
            workflow.copy(steps = mapOf("step-1" to step1, "step-2" to stepWithUnknownOffering))
        val presented = mutableListOf<CheckpointFailureKind>()
        var completion: ErrorPresenter.Completion? = null
        val dismissals = mutableListOf<PaywallDismissReason>()
        val vm = createVm(
            dismissRequestWithExitOffering = { _, _, reason -> dismissals += reason },
            errorPresenter = { _, kind, c ->
                presented += kind
                completion = c
            },
        )
        vm.startWorkflowPresentationFromResult(workflowToStepWithUnknownOffering, testOfferings, null, uiConfig)

        vm.handleWorkflowAction("btn-next", WorkflowTriggerType.ON_PRESS)
        completion!!.complete()

        assertThat(presented).containsExactly(CheckpointFailureKind.FLOW_ACTION_FAILED)
        assertThat(vm.actionError.value).isNull()
        assertThat(dismissals).isEmpty()
        assertThat(vm.workflowState.value?.currentStepId).isEqualTo("step-1")
    }

    @Test
    fun `navigation to a step whose screen is missing keeps the current step with the error`() {
        val stepWithMissingScreen = step2.copy(screenId = "missing-screen")
        val workflowToMissingScreen =
            workflow.copy(steps = mapOf("step-1" to step1, "step-2" to stepWithMissingScreen))

        val vm = createVm()
        vm.startWorkflowPresentationFromResult(workflowToMissingScreen, testOfferings, null, uiConfig)

        vm.handleWorkflowAction("btn-next", WorkflowTriggerType.ON_PRESS)

        assertThat(vm.workflowState.value?.currentStepId).isEqualTo("step-1")
        assertThat(vm.actionError.value?.underlyingErrorMessage).contains("Screen 'missing-screen' not found")
    }

    @Test
    fun `all events within one impression share the same traceId, new impression gets a new one`() {
        val captured = mutableListOf<FeatureEvent>()
        every { purchases.track(any()) } answers { captured.add(firstArg()) }

        val vm = createVm()
        vm.startWorkflowPresentationFromResult(fetchResult, testOfferings, null, uiConfig)
        vm.handleWorkflowAction("btn-next", WorkflowTriggerType.ON_PRESS)

        val firstImpressionTraceId = captured.filterIsInstance<WorkflowEvent>().map { it.traceId }.distinct().single()

        captured.clear()
        vm.startWorkflowPresentationFromResult(fetchResult, testOfferings, null, uiConfig)

        // The abandoned step's StepCompleted carries the old trace ID; the new StepStarted gets a fresh one.
        val secondImpressionEvents = captured.filterIsInstance<WorkflowEvent>()
        val abandoned = secondImpressionEvents.filterIsInstance<WorkflowEvent.StepCompleted>().single()
        assertThat(abandoned.traceId).isEqualTo(firstImpressionTraceId)
        val newStarted = secondImpressionEvents.filterIsInstance<WorkflowEvent.StepStarted>().single()
        assertThat(newStarted.traceId).isNotEqualTo(firstImpressionTraceId)
    }

    @Test
    fun `workflows Close carries the same traceId as the StepStarted from the same impression`() {
        val captured = mutableListOf<FeatureEvent>()
        every { purchases.track(any()) } answers { captured.add(firstArg()) }

        val vm = createVm()
        vm.startWorkflowPresentationFromResult(fetchResult, testOfferings, null, uiConfig)
        val startedTraceId = captured.filterIsInstance<WorkflowEvent.StepStarted>().single().traceId

        vm.closePaywall(result = null)

        // The abandonment Close belongs to the same impression, so it shares the load's trace ID.
        val close = captured.filterIsInstance<WorkflowEvent.Close>().single()
        assertThat(close.traceId).isEqualTo(startedTraceId)
        // And the whole impression (StepStarted, StepCompleted, Close) shares one trace ID.
        assertThat(captured.filterIsInstance<WorkflowEvent>().map { it.traceId }.distinct())
            .containsExactly(startedTraceId)
    }

    @Test
    fun `paywall impression carries the same traceId as the StepStarted from the same impression`() {
        val captured = mutableListOf<FeatureEvent>()
        every { purchases.track(any()) } answers { captured.add(firstArg()) }

        val vm = createVm()
        vm.startWorkflowPresentationFromResult(fetchResult, testOfferings, null, uiConfig)
        vm.trackPaywallImpressionIfNeeded()

        // The equality is the load-bearing half: traceId defaults to null on PaywallEvent.Data, so
        // dropping the wiring would compile clean and silently ship trace_id: null.
        val startedTraceId = captured.filterIsInstance<WorkflowEvent.StepStarted>().single().traceId
        val impression = captured.filterIsInstance<PaywallEvent>()
            .single { it.type == PaywallEventType.IMPRESSION }
        assertThat(impression.data.traceId).isNotNull()
        assertThat(impression.data.traceId).isEqualTo(startedTraceId)
    }

    @Test
    fun `an injected workflow reports the trace id it was given`() = runTest {
        val captured = mutableListOf<FeatureEvent>()
        every { purchases.track(any()) } answers { captured.add(firstArg()) }

        val vm = createInjectedWorkflowVm(traceId = "checkpoint-trace")
        vm.trackPaywallImpressionIfNeeded()

        assertThat(captured.filterIsInstance<WorkflowEvent.StepStarted>().single().traceId)
            .isEqualTo("checkpoint-trace")
        val impression = captured.filterIsInstance<PaywallEvent>()
            .single { it.type == PaywallEventType.IMPRESSION }
        assertThat(impression.data.traceId).isEqualTo("checkpoint-trace")
    }

    @Test
    fun `an injected workflow's step events carry its blob ref and experiment data`() = runTest {
        val experimentStep1 = step1.copy(
            paramValues = mapOf(
                "experiment_id" to JsonPrimitive("exp_abc"),
                "experiment_variant" to JsonPrimitive("b"),
            ),
        )
        val experimentWorkflow = workflow.copy(steps = mapOf("step-1" to experimentStep1, "step-2" to step2))
        val captured = mutableListOf<FeatureEvent>()
        every { purchases.track(any()) } answers { captured.add(firstArg()) }

        val vm = createInjectedWorkflowVm(
            traceId = "checkpoint-trace",
            injectedWorkflow = experimentWorkflow,
            workflowBlobRef = "blob-ref-1",
        )
        vm.closePaywall(result = null)

        val workflowEvents = captured.filterIsInstance<WorkflowEvent>()
        assertThat(workflowEvents.map { it::class }).containsExactlyInAnyOrder(
            WorkflowEvent.StepStarted::class,
            WorkflowEvent.StepCompleted::class,
            WorkflowEvent.Close::class,
        )
        workflowEvents.forEach { event ->
            val (blobRef, experiment) = when (event) {
                is WorkflowEvent.StepStarted -> event.workflowBlobRef to event.experiment
                is WorkflowEvent.StepCompleted -> event.workflowBlobRef to event.experiment
                is WorkflowEvent.Close -> event.workflowBlobRef to event.experiment
            }
            assertThat(blobRef).`as`(event::class.simpleName).isEqualTo("blob-ref-1")
            assertThat(experiment?.experimentId).`as`(event::class.simpleName).isEqualTo("exp_abc")
            assertThat(experiment?.experimentVariant).`as`(event::class.simpleName).isEqualTo("b")
        }
    }

    @Test
    fun `an injected workflow without a trace id still gets one`() = runTest {
        val captured = mutableListOf<FeatureEvent>()
        every { purchases.track(any()) } answers { captured.add(firstArg()) }

        createInjectedWorkflowVm(traceId = null)

        assertThat(captured.filterIsInstance<WorkflowEvent.StepStarted>().single().traceId).isNotBlank()
    }

    @Test
    fun `RevenueCat purchase auto-dismiss starts a fresh paywall event session on re-presentation`() = runTest {
        val captured = mutableListOf<FeatureEvent>()
        every { purchases.track(any()) } answers { captured.add(firstArg()) }
        coEvery { purchases.awaitPurchase(any()) } returns PurchaseResult(
            storeTransaction = mockk<StoreTransaction>(),
            customerInfo = mockk<CustomerInfo>(),
        )

        lateinit var vm: PaywallViewModelImpl
        var stateWhenDismissRequested: PaywallState? = null
        vm = createVm(
            dismissRequest = {
                stateWhenDismissRequested = vm.state.value
                vm.onPaywallDismissed()
            },
        )
        vm.startWorkflowPresentationFromResult(fetchResult, testOfferings, null, uiConfig)
        vm.trackPaywallImpressionIfNeeded()
        val firstImpression = captured.filterIsInstance<PaywallEvent>()
            .single { it.type == PaywallEventType.IMPRESSION }

        vm.handlePackagePurchase(activity = mockk<Activity>(), pkg = TestData.Packages.monthly)
        assertThat(stateWhenDismissRequested).isInstanceOf(PaywallState.Loaded::class.java)
        assertThat(vm.state.value).isEqualTo(PaywallState.Loading)
        vm.onPaywallPresented()
        vm.startWorkflowPresentationFromResult(fetchResult, testOfferings, null, uiConfig)
        vm.trackPaywallImpressionIfNeeded()

        val impressions = captured.filterIsInstance<PaywallEvent>()
            .filter { it.type == PaywallEventType.IMPRESSION }
        assertThat(impressions).hasSize(2)
        val secondImpression = impressions.last()
        val secondStepStarted = captured.filterIsInstance<WorkflowEvent.StepStarted>().last()
        assertThat(secondImpression.data.sessionIdentifier)
            .isNotEqualTo(firstImpression.data.sessionIdentifier)
        assertThat(secondImpression.data.workflowId).isEqualTo(fetchResult.id)
        assertThat(secondImpression.data.stepId).isEqualTo("step-1")
        assertThat(secondImpression.data.traceId).isEqualTo(secondStepStarted.traceId)
        assertThat(secondImpression.data.traceId).isNotEqualTo(firstImpression.data.traceId)
    }

    @Test
    fun `RevenueCat restore auto-dismiss starts a fresh paywall event session on re-presentation`() = runTest {
        val captured = mutableListOf<FeatureEvent>()
        every { purchases.track(any()) } answers { captured.add(firstArg()) }
        coEvery { purchases.awaitRestore() } returns mockk<CustomerInfo>()
        lateinit var vm: PaywallViewModelImpl
        var stateWhenDismissRequested: PaywallState? = null
        vm = PaywallViewModelImpl(
            resourceProvider = MockResourceProvider(),
            purchases = purchases,
            options = PaywallOptions.Builder(
                dismissRequest = {
                    stateWhenDismissRequested = vm.state.value
                    vm.onPaywallDismissed()
                },
            ).build(),
            colorScheme = TestData.Constants.currentColorScheme,
            isDarkMode = false,
            shouldDisplayBlock = { false },
            backgroundDispatcher = testDispatcher,
        )
        vm.startWorkflowPresentationFromResult(fetchResult, testOfferings, null, uiConfig)
        vm.trackPaywallImpressionIfNeeded()
        val firstImpression = captured.filterIsInstance<PaywallEvent>()
            .single { it.type == PaywallEventType.IMPRESSION }

        vm.handleRestorePurchases()
        assertThat(stateWhenDismissRequested).isInstanceOf(PaywallState.Loaded::class.java)
        assertThat(vm.state.value).isEqualTo(PaywallState.Loading)
        vm.onPaywallPresented()
        vm.startWorkflowPresentationFromResult(fetchResult, testOfferings, null, uiConfig)
        vm.trackPaywallImpressionIfNeeded()

        val impressions = captured.filterIsInstance<PaywallEvent>()
            .filter { it.type == PaywallEventType.IMPRESSION }
        assertThat(impressions).hasSize(2)
        val secondImpression = impressions.last()
        val secondStepStarted = captured.filterIsInstance<WorkflowEvent.StepStarted>().last()
        assertThat(secondImpression.data.sessionIdentifier)
            .isNotEqualTo(firstImpression.data.sessionIdentifier)
        assertThat(secondImpression.data.workflowId).isEqualTo(fetchResult.id)
        assertThat(secondImpression.data.stepId).isEqualTo("step-1")
        assertThat(secondImpression.data.traceId).isEqualTo(secondStepStarted.traceId)
        assertThat(secondImpression.data.traceId).isNotEqualTo(firstImpression.data.traceId)
    }

    @Test
    fun `paywall impression traceId survives forward navigation within one presentation`() {
        val captured = mutableListOf<FeatureEvent>()
        every { purchases.track(any()) } answers { captured.add(firstArg()) }

        val vm = createVm()
        vm.startWorkflowPresentationFromResult(fetchResult, testOfferings, null, uiConfig)
        vm.trackPaywallImpressionIfNeeded()
        val firstTraceId = captured.filterIsInstance<PaywallEvent>()
            .single { it.type == PaywallEventType.IMPRESSION }.data.traceId

        vm.handleWorkflowAction("btn-next", WorkflowTriggerType.ON_PRESS)
        vm.trackPaywallImpressionIfNeeded()

        // The trace id identifies the traversal, not the step, so every paywall event in the
        // presentation reports the same one.
        val traceIds = captured.filterIsInstance<PaywallEvent>().map { it.data.traceId }.distinct()
        assertThat(firstTraceId).isNotNull()
        assertThat(traceIds).containsExactly(firstTraceId)
    }

    @Test
    fun `a new workflow presentation starts a fresh paywall impression with its traceId`() {
        val captured = mutableListOf<FeatureEvent>()
        every { purchases.track(any()) } answers { captured.add(firstArg()) }

        val vm = createVm()
        vm.startWorkflowPresentationFromResult(fetchResult, testOfferings, null, uiConfig)
        vm.trackPaywallImpressionIfNeeded()
        val firstImpression = captured.paywallEventsOfType(PaywallEventType.IMPRESSION).single()
        captured.clear()
        vm.startWorkflowPresentationFromResult(fetchResult, testOfferings, null, uiConfig)
        vm.trackPaywallImpressionIfNeeded()
        val secondStartedTraceId = captured.filterIsInstance<WorkflowEvent.StepStarted>().single().traceId
        assertThat(secondStartedTraceId).isNotEqualTo(firstImpression.data.traceId)
        val secondImpression = captured.paywallEventsOfType(PaywallEventType.IMPRESSION).single()
        assertThat(secondImpression.data.sessionIdentifier).isNotEqualTo(firstImpression.data.sessionIdentifier)
        assertThat(secondImpression.data.traceId).isEqualTo(secondStartedTraceId)

        vm.trackComponentInteraction(
            componentType = PaywallComponentType.BUTTON,
            componentName = PaywallLegacyComponentInteraction.RESTORE_BUTTON_NAME,
            componentValue = PaywallLegacyComponentInteraction.Value.RESTORE_PURCHASES,
        )

        val interaction = captured.filterIsInstance<PaywallEvent>()
            .single { it.type == PaywallEventType.COMPONENT_INTERACTION }
        assertThat(interaction.data.traceId).isEqualTo(secondStartedTraceId)
    }

    @Test
    fun `paywall impression outside a workflow presentation carries no traceId`() = runTest {
        val captured = mutableListOf<FeatureEvent>()
        every { purchases.track(any()) } answers { captured.add(firstArg()) }

        val vm = createVm()
        vm.startWorkflowPresentationFromResult(fetchResult, testOfferings, null, uiConfig)
        vm.trackPaywallImpressionIfNeeded()
        val renderedWorkflowOffering = (vm.state.value as PaywallState.Loaded.Components).offering
        vm.closePaywall(result = null)
        captured.clear()

        val standaloneOffering = Offering(
            identifier = "standalone-offering",
            serverDescription = "",
            metadata = emptyMap(),
            availablePackages = renderedWorkflowOffering.availablePackages,
            paywallComponents = renderedWorkflowOffering.paywallComponents,
            webCheckoutURL = null,
        )
        coEvery {
            purchases.resolveWorkflowForPresentation(standaloneOffering)
        } returns WorkflowResolution.NoWorkflow
        vm.onPaywallPresented()
        vm.updateOptions(
            PaywallOptions.Builder(dismissRequest = {})
                .setOffering(standaloneOffering)
                .build(),
        )
        advanceUntilIdle()
        vm.trackPaywallImpressionIfNeeded()

        // The backing trace id field is always populated, so an ungated read would leak a meaningless
        // one here and force presented_offering_context to serialize on standalone paywall traffic.
        val impression = captured.filterIsInstance<PaywallEvent>()
            .first { it.type == PaywallEventType.IMPRESSION }
        assertThat(impression.data.workflowId).isNull()
        assertThat(impression.data.traceId).isNull()
    }

    @Test
    fun `re-presenting workflow while on step-2 fires StepCompleted for the abandoned step`() {
        val captured = mutableListOf<FeatureEvent>()
        every { purchases.track(any()) } answers { captured.add(firstArg()) }

        val vm = createVm()
        vm.startWorkflowPresentationFromResult(fetchResult, testOfferings, null, uiConfig)
        vm.handleWorkflowAction("btn-next", WorkflowTriggerType.ON_PRESS)
        captured.clear()

        vm.startWorkflowPresentationFromResult(fetchResult, testOfferings, null, uiConfig)

        val workflowEvents = captured.filterIsInstance<WorkflowEvent>()
        val completed = workflowEvents.filterIsInstance<WorkflowEvent.StepCompleted>().single()
        assertThat(completed.stepId).isEqualTo("step-2")
        assertThat(completed.toStepId).isNull()
        val started = workflowEvents.filterIsInstance<WorkflowEvent.StepStarted>().single()
        assertThat(started.stepId).isEqualTo("step-1")
    }

    @Test
    fun `first workflow presentation with no prior step does not fire a spurious StepCompleted`() {
        val captured = mutableListOf<FeatureEvent>()
        every { purchases.track(any()) } answers { captured.add(firstArg()) }

        val vm = createVm()
        vm.startWorkflowPresentationFromResult(fetchResult, testOfferings, null, uiConfig)

        assertThat(captured.filterIsInstance<WorkflowEvent.StepCompleted>()).isEmpty()
    }

    @Test
    fun `workflow impression event carries workflowId from loaded workflow`() {
        val captured = mutableListOf<FeatureEvent>()
        every { purchases.track(any()) } answers { captured.add(firstArg()) }

        val vm = createVm()
        vm.startWorkflowPresentationFromResult(fetchResult, testOfferings, null, uiConfig)
        vm.trackPaywallImpressionIfNeeded()

        val impressions = captured.filterIsInstance<PaywallEvent>()
            .filter { it.type == PaywallEventType.IMPRESSION }
        assertThat(impressions).isNotEmpty()
        assertThat(impressions.first().data.workflowId).isEqualTo(fetchResult.id)
    }

    @Test
    fun `purchase initiated after same paywall workflow re-presentation carries current step metadata`() = runTest {
        val captured = mutableListOf<FeatureEvent>()
        every { purchases.track(any()) } answers { captured.add(firstArg()) }
        coEvery { purchases.awaitPurchase(any()) } returns PurchaseResult(
            storeTransaction = mockk<StoreTransaction>(),
            customerInfo = mockk(relaxed = true),
        )
        val vm = createVm()

        // Both steps render the same screen, but events after re-presentation belong to the new step.
        val sharedScreenSteps = mapOf(
            "step-1" to step1.copy(screenId = screenId2),
            "step-2" to step2.copy(screenId = screenId2),
        )
        val step1Result = workflow.copy(
                initialStepId = "step-1",
                singleStepFallbackId = "step-1",
                steps = sharedScreenSteps,
            )
        val step2Result = workflow.copy(
                initialStepId = "step-2",
                singleStepFallbackId = "step-2",
                steps = sharedScreenSteps,
            )

        vm.startWorkflowPresentationFromResult(step1Result, testOfferings, null, uiConfig)
        vm.trackPaywallImpressionIfNeeded()
        captured.clear()

        vm.startWorkflowPresentationFromResult(step2Result, testOfferings, null, uiConfig)
        vm.trackPaywallImpressionIfNeeded()
        assertThat(captured.paywallEventsOfType(PaywallEventType.IMPRESSION).single().data.stepId)
            .isEqualTo("step-2")
        vm.handlePackagePurchase(activity = mockk<Activity>(), pkg = TestData.Packages.monthly)
        advanceUntilIdle()

        val purchaseInitiated = captured.filterIsInstance<PaywallEvent>()
            .single { it.type == PaywallEventType.PURCHASE_INITIATED }
        assertThat(purchaseInitiated.data.workflowId).isEqualTo(step2Result.id)
        assertThat(purchaseInitiated.data.stepId).isEqualTo("step-2")
    }

    @Test
    fun `exit offer after same paywall workflow re-presentation carries current step metadata`() = runTest {
        val captured = mutableListOf<FeatureEvent>()
        every { purchases.track(any()) } answers { captured.add(firstArg()) }
        val vm = createVm()

        // Both steps render the same screen, but events after re-presentation belong to the new step.
        val sharedScreenSteps = mapOf(
            "step-1" to step1.copy(screenId = screenId2),
            "step-2" to step2.copy(screenId = screenId2),
        )
        val step1Result = workflow.copy(
                initialStepId = "step-1",
                singleStepFallbackId = "step-1",
                steps = sharedScreenSteps,
            )
        val step2Result = workflow.copy(
                initialStepId = "step-2",
                singleStepFallbackId = "step-2",
                steps = sharedScreenSteps,
            )

        vm.startWorkflowPresentationFromResult(step1Result, testOfferings, null, uiConfig)
        vm.trackPaywallImpressionIfNeeded()
        captured.clear()

        vm.startWorkflowPresentationFromResult(step2Result, testOfferings, null, uiConfig)
        vm.trackPaywallImpressionIfNeeded()
        assertThat(captured.paywallEventsOfType(PaywallEventType.IMPRESSION).single().data.stepId)
            .isEqualTo("step-2")
        vm.trackExitOffer(ExitOfferType.DISMISS, exitOfferingIdentifier = "exit-offering-id")
        advanceUntilIdle()

        val exitOffer = captured.filterIsInstance<PaywallEvent>()
            .single { it.type == PaywallEventType.EXIT_OFFER }
        assertThat(exitOffer.data.workflowId).isEqualTo(step2Result.id)
        assertThat(exitOffer.data.stepId).isEqualTo("step-2")
    }

    @Test
    fun `packageless workflow steps do not emit paywall events`() {
        val captured = mutableListOf<FeatureEvent>()
        every { purchases.track(any()) } answers { captured.add(firstArg()) }
        val (result, offerings) = makeContextPackageWorkflow()

        val vm = createVm()
        vm.startWorkflowPresentationFromResult(result, offerings, null, uiConfig)
        vm.trackPaywallImpressionIfNeeded()

        assertThat(captured.filterIsInstance<PaywallEvent>()).isEmpty()

        vm.handleWorkflowAction("btn-next", WorkflowTriggerType.ON_PRESS)
        vm.trackPaywallImpressionIfNeeded()

        val impressions = captured.filterIsInstance<PaywallEvent>()
            .filter { it.type == PaywallEventType.IMPRESSION }
        val closes = captured.filterIsInstance<PaywallEvent>()
            .filter { it.type == PaywallEventType.CLOSE }
        assertThat(impressions).hasSize(1)
        assertThat(closes).isEmpty()

        vm.onTransitionComplete(vm.workflowState.value!!.pendingTransition!!.id)
        vm.handleBackNavigation()
        vm.trackPaywallImpressionIfNeeded()

        val paywallEvents = captured.filterIsInstance<PaywallEvent>()
        assertThat(paywallEvents.filter { it.type == PaywallEventType.IMPRESSION }).hasSize(1)
        assertThat(paywallEvents.filter { it.type == PaywallEventType.CLOSE }).isEmpty()

        vm.closePaywall(result = null)

        assertThat(captured.filterIsInstance<PaywallEvent>().filter { it.type == PaywallEventType.IMPRESSION })
            .hasSize(1)
        assertThat(captured.filterIsInstance<PaywallEvent>().filter { it.type == PaywallEventType.CLOSE })
            .isEmpty()
    }

    // endregion

    // region purchase/restore callbacks

    @Test
    fun `onPurchaseStarted fires from initial workflow step`() = runTest {
        val listener = makeListener()
        val transaction = mockk<StoreTransaction>()
        coEvery { purchases.awaitPurchase(any()) } returns PurchaseResult(transaction, mockk(relaxed = true))
        val activity = mockk<Activity>()
        val vm = createVm(listener = listener)
        vm.startWorkflowPresentationFromResult(fetchResult, testOfferings, null, uiConfig)

        vm.handlePackagePurchase(activity, TestData.Packages.monthly)
        advanceUntilIdle()

        verify { listener.onPurchaseStarted(TestData.Packages.monthly) }
    }

    @Test
    fun `onPurchaseCompleted fires from initial workflow step`() = runTest {
        val listener = makeListener()
        val transaction = mockk<StoreTransaction>()
        val customerInfo = mockk<CustomerInfo>(relaxed = true)
        coEvery { purchases.awaitPurchase(any()) } returns PurchaseResult(transaction, customerInfo)
        val activity = mockk<Activity>()
        val vm = createVm(listener = listener)
        vm.startWorkflowPresentationFromResult(fetchResult, testOfferings, null, uiConfig)

        vm.handlePackagePurchase(activity, TestData.Packages.monthly)
        advanceUntilIdle()

        verifyOrder {
            listener.onPurchaseStarted(TestData.Packages.monthly)
            listener.onPurchaseCompleted(customerInfo, transaction)
        }
    }

    @Test
    fun `onPurchaseCancelled fires from initial workflow step`() = runTest {
        val listener = makeListener()
        val cancelError = PurchasesError(PurchasesErrorCode.PurchaseCancelledError)
        coEvery { purchases.awaitPurchase(any()) } throws PurchasesException(cancelError)
        val activity = mockk<Activity>()
        val vm = createVm(listener = listener)
        vm.startWorkflowPresentationFromResult(fetchResult, testOfferings, null, uiConfig)

        vm.handlePackagePurchase(activity, TestData.Packages.monthly)
        advanceUntilIdle()

        verify { listener.onPurchaseCancelled() }
        verify(exactly = 0) { listener.onPurchaseError(any()) }
    }

    @Test
    fun `onPurchaseError fires from initial workflow step`() = runTest {
        val listener = makeListener()
        val purchaseError = PurchasesError(PurchasesErrorCode.ProductNotAvailableForPurchaseError)
        coEvery { purchases.awaitPurchase(any()) } throws PurchasesException(purchaseError)
        val activity = mockk<Activity>()
        val vm = createVm(listener = listener)
        vm.startWorkflowPresentationFromResult(fetchResult, testOfferings, null, uiConfig)

        vm.handlePackagePurchase(activity, TestData.Packages.monthly)
        advanceUntilIdle()

        verify { listener.onPurchaseError(purchaseError) }
        verify(exactly = 0) { listener.onPurchaseCancelled() }
    }

    @Test
    fun `onRestoreStarted fires from initial workflow step`() = runTest {
        val listener = makeListener()
        coEvery { purchases.awaitRestore() } returns mockk(relaxed = true)
        val vm = createVm(listener = listener)
        vm.startWorkflowPresentationFromResult(fetchResult, testOfferings, null, uiConfig)

        vm.handleRestorePurchases()
        advanceUntilIdle()

        verify { listener.onRestoreStarted() }
    }

    @Test
    fun `onRestoreCompleted fires from initial workflow step`() = runTest {
        val listener = makeListener()
        val customerInfo = mockk<CustomerInfo>(relaxed = true)
        coEvery { purchases.awaitRestore() } returns customerInfo
        val vm = createVm(listener = listener)
        vm.startWorkflowPresentationFromResult(fetchResult, testOfferings, null, uiConfig)

        vm.handleRestorePurchases()
        advanceUntilIdle()

        verifyOrder {
            listener.onRestoreStarted()
            listener.onRestoreCompleted(customerInfo)
        }
    }

    @Test
    fun `onRestoreError fires from initial workflow step`() = runTest {
        val listener = makeListener()
        val restoreError = PurchasesError(PurchasesErrorCode.NetworkError)
        coEvery { purchases.awaitRestore() } throws PurchasesException(restoreError)
        val vm = createVm(listener = listener)
        vm.startWorkflowPresentationFromResult(fetchResult, testOfferings, null, uiConfig)

        vm.handleRestorePurchases()
        advanceUntilIdle()

        verify { listener.onRestoreError(restoreError) }
        verify(exactly = 0) { listener.onRestoreCompleted(any()) }
    }

    // endregion purchase/restore callbacks

    // region screen_type paywall-event gating

    private fun singleStepScreenTypeWorkflow(metadata: JsonObject?): PublishedWorkflow {
        val step = WorkflowStep(
            id = "step-only",
            type = "screen",
            screenId = screenId1,
            triggers = emptyList(),
            triggerActions = emptyMap(),
            paramValues = offeringParams(offeringId),
            metadata = metadata,
        )
        return workflow.copy(
            initialStepId = "step-only",
            steps = mapOf("step-only" to step),
            screens = mapOf(screenId1 to makeScreen(screenId1)),
            singleStepFallbackId = "step-only",
        )
    }

    private fun List<FeatureEvent>.paywallEventsOfType(type: PaywallEventType) =
        filterIsInstance<PaywallEvent>().filter { it.type == type }

    private fun PaywallViewModelImpl.workflowScreenOf(stepId: String): WorkflowScreenContext? =
        workflowState.value?.stepStates?.get(stepId)?.workflowScreen

    @Test
    fun `step tagged paywall reports impression and close`() = runTest {
        val captured = mutableListOf<FeatureEvent>()
        every { purchases.track(any()) } answers { captured.add(firstArg()) }

        val vm = createVm()
        vm.startWorkflowPresentationFromResult(
            singleStepScreenTypeWorkflow(screenTypeMetadata(WorkflowScreenType.PAYWALL)),
            testOfferings,
            null,
            uiConfig,
        )
        vm.trackPaywallImpressionIfNeeded()
        assertThat(captured.paywallEventsOfType(PaywallEventType.IMPRESSION)).hasSize(1)

        vm.closePaywall(result = null)
        assertThat(captured.paywallEventsOfType(PaywallEventType.CLOSE)).hasSize(1)
    }

    @Test
    fun `step tagged non-paywall suppresses impression and close`() = runTest {
        val captured = mutableListOf<FeatureEvent>()
        every { purchases.track(any()) } answers { captured.add(firstArg()) }

        val vm = createVm()
        // Empty screen_type means "explicitly not a paywall".
        vm.startWorkflowPresentationFromResult(
            singleStepScreenTypeWorkflow(screenTypeMetadata()),
            testOfferings,
            null,
            uiConfig,
        )
        vm.trackPaywallImpressionIfNeeded()
        vm.closePaywall(result = null)

        assertThat(captured.filterIsInstance<PaywallEvent>()).isEmpty()
    }

    @Test
    fun `untagged fallback step reports impression to preserve behavior`() = runTest {
        val captured = mutableListOf<FeatureEvent>()
        every { purchases.track(any()) } answers { captured.add(firstArg()) }

        val vm = createVm()
        // No metadata → stepScreenType is null (untagged / pre-rollout) → falls back to the structural
        // inference `id == singleStepFallbackId`. Here the only step is the fallback, so it reports.
        vm.startWorkflowPresentationFromResult(
            singleStepScreenTypeWorkflow(metadata = null),
            testOfferings,
            null,
            uiConfig,
        )
        vm.trackPaywallImpressionIfNeeded()

        assertThat(captured.paywallEventsOfType(PaywallEventType.IMPRESSION)).hasSize(1)
    }

    @Test
    fun `untagged non-fallback step suppresses impression matching pre-rollout behavior`() = runTest {
        // When no step carries screen_type (pre-rollout / legacy backend), gating falls back to the
        // prior structural inference: only the singleStepFallbackId step reports. step-1 (initial) is
        // NOT the fallback here (step-2 is), so it suppresses — matching the behavior on main before the
        // screen_type rollout, rather than over-reporting on every step.
        val captured = mutableListOf<FeatureEvent>()
        every { purchases.track(any()) } answers { captured.add(firstArg()) }

        val vm = createVm()
        // Base workflow steps carry no screen_type; point the fallback at step-2 so step-1 is a
        // non-fallback initial step.
        val untaggedMultiStep = workflow.copy(singleStepFallbackId = "step-2")
        vm.startWorkflowPresentationFromResult(untaggedMultiStep, testOfferings, null, uiConfig)
        vm.trackPaywallImpressionIfNeeded()

        assertThat(captured.paywallEventsOfType(PaywallEventType.IMPRESSION)).isEmpty()
    }

    // endregion

    // region onFlowEvent

    @Test
    fun `checkpoint forwards real paywall dismissal events before completion`() = runTest(testDispatcher) {
        val flow = singleStepScreenTypeWorkflow(screenTypeMetadata(WorkflowScreenType.PAYWALL))
        val trackedEvents = mutableListOf<FeatureEvent>()
        every { purchases.track(any()) } answers { trackedEvents.add(firstArg<FeatureEvent>()) }
        val customer = mockk<CustomerInfo>(relaxed = true) {
            every { entitlements.active } returns emptyMap()
            every { snapshotForCheckpointResult() } returns this
        }
        val checkpointPurchases = mockk<Purchases> {
            every { appUserID } returns "user"
            every { currentActivity } returns mockk(relaxed = true)
            every { getCustomerInfo(any(), any()) } answers {
                secondArg<ReceiveCustomerInfoCallback>().onReceived(customer)
            }
            coEvery { internalResolveCheckpoint(any(), any(), any()) } answers {
                CheckpointResolution.MatchedWorkflow(flow, uiConfig, testOfferings, null, thirdArg(), null)
            }
        }
        lateinit var callId: String
        val manager = CheckpointsManager(presenterFactory = { id, _, _ ->
            callId = id
            mockk(relaxed = true)
        })
        val order = mutableListOf<String>()
        val contexts = mutableListOf<CheckpointContext>()
        val listener = object : CheckpointListener {
            override fun onCheckpointHit(context: CheckpointListenerEvent.CheckpointHit) {
                contexts += context.checkpoint
            }
            override fun onFlowEvent(context: CheckpointListenerEvent.FlowEvent) {
                contexts += context.checkpoint
                order += context.type.value + ":" + context.scope?.value
            }
            override fun onCheckpointCompleted(context: CheckpointListenerEvent.CheckpointCompleted) {
                contexts += context.checkpoint
                order += "completed"
            }
        }
        manager.checkpoint(checkpointPurchases, "test_checkpoint", null, listener, { order += "passed" }) {
            order += "end"
        }
        advanceUntilIdle()
        val options = manager.paywallOptions(callId) { back -> manager.onPresentationFinished(callId, back) }!!
        val vm = PaywallViewModelImpl(
            resourceProvider = MockResourceProvider(), purchases = purchases, options = options,
            colorScheme = TestData.Constants.currentColorScheme, isDarkMode = false,
            shouldDisplayBlock = null, backgroundDispatcher = testDispatcher,
        )
        advanceUntilIdle()
        vm.trackPaywallImpressionIfNeeded()
        vm.closePaywall(result = null)
        advanceUntilIdle()
        assertThat(order).noneMatch { it.startsWith("paywall_") }
        assertThat(order.filterNot { it.startsWith("flow_step_") })
            .containsExactly("flow_close:flow", "flow_close:paywall", "completed", "passed", "end")
        assertThat(trackedEvents.mapNotNull { it.expectedFlowEventType() })
            .containsSubsequence("paywall_impression", "flow_close", "paywall_close")
        assertThat(contexts).allSatisfy { assertThat(it).isSameAs(contexts.first()) }
        assertThat(trackedEvents.filterIsInstance<WorkflowEvent.Close>().single().traceId)
            .isEqualTo(contexts.first().traceId)
    }

    private class FlowEventRecorder : PaywallListener {
        val events = mutableListOf<FlowEvent>()
        val interactions = mutableListOf<PaywallInteractionEvent>()
        override fun onInteraction(event: PaywallInteractionEvent) {
            interactions.add(event)
        }
        override fun onFlowEvent(event: FlowEvent) {
            events.add(event)
        }
    }

    private fun FeatureEvent.expectedFlowEventType(): String? = when (this) {
        is WorkflowEvent.StepStarted -> FlowEvent.EventTypes.FLOW_STEP_STARTED
        is WorkflowEvent.StepCompleted -> FlowEvent.EventTypes.FLOW_STEP_COMPLETED
        is WorkflowEvent.Close -> FlowEvent.EventTypes.FLOW_CLOSE
        is PaywallEvent -> when (type) {
            PaywallEventType.IMPRESSION -> FlowEvent.EventTypes.PAYWALL_IMPRESSION
            PaywallEventType.CLOSE -> FlowEvent.EventTypes.PAYWALL_CLOSE
            else -> null
        }
        else -> null
    }

    @Test
    fun `each visit to identical paywall steps reports one impression and a fresh session`() {
        val captured = mutableListOf<FeatureEvent>()
        every { purchases.track(any()) } answers { captured.add(firstArg()) }
        val recorder = FlowEventRecorder()
        val vm = createVm(listener = recorder)
        val paywall = screenTypeMetadata(WorkflowScreenType.PAYWALL)
        val result = workflow.copy(
            steps = mapOf(
                "step-1" to step1.copy(metadata = paywall),
                "step-2" to step2.copy(screenId = screenId1, metadata = paywall),
            ),
        )

        vm.startWorkflowPresentationFromResult(result, testOfferings, null, uiConfig)
        repeat(2) { vm.trackPaywallImpressionIfNeeded() }
        vm.handleWorkflowAction("btn-next", WorkflowTriggerType.ON_PRESS)
        repeat(2) { vm.trackPaywallImpressionIfNeeded() }
        vm.onTransitionComplete(vm.workflowState.value!!.pendingTransition!!.id)
        vm.handleBackNavigation()
        repeat(2) { vm.trackPaywallImpressionIfNeeded() }

        val impressions = captured.paywallEventsOfType(PaywallEventType.IMPRESSION)
        assertThat(impressions.map { it.data.stepId }).containsExactly("step-1", "step-2", "step-1")
        val sessionIds = impressions.map { it.data.sessionIdentifier.toString() }
        assertThat(sessionIds).doesNotHaveDuplicates()
        assertThat(captured.paywallEventsOfType(PaywallEventType.CLOSE)).isEmpty()
        val callbackSessionIds = recorder.events
            .filter { it.getProperty(FlowEvent.Keys.EVENT_TYPE) == FlowEvent.EventTypes.PAYWALL_IMPRESSION }
            .map { it.getProperty(FlowEvent.Keys.SESSION_ID) }
        assertThat(callbackSessionIds).containsExactlyElementsOf(sessionIds)
    }

    @Test
    fun `returning from a non-paywall step starts a new paywall impression`() {
        val captured = mutableListOf<FeatureEvent>()
        every { purchases.track(any()) } answers { captured.add(firstArg()) }
        val vm = createVm()
        val result = workflow.copy(
            steps = mapOf(
                "step-1" to step1.copy(metadata = screenTypeMetadata(WorkflowScreenType.PAYWALL)),
                "step-2" to step2.copy(metadata = screenTypeMetadata()),
            ),
        )

        vm.startWorkflowPresentationFromResult(result, testOfferings, null, uiConfig)
        vm.trackPaywallImpressionIfNeeded()
        vm.handleWorkflowAction("btn-next", WorkflowTriggerType.ON_PRESS)
        vm.trackPaywallImpressionIfNeeded()
        vm.onTransitionComplete(vm.workflowState.value!!.pendingTransition!!.id)
        vm.handleBackNavigation()
        vm.trackPaywallImpressionIfNeeded()

        val impressions = captured.paywallEventsOfType(PaywallEventType.IMPRESSION)
        assertThat(impressions.map { it.data.stepId }).containsExactly("step-1", "step-1")
        assertThat(impressions.map { it.data.sessionIdentifier }).doesNotHaveDuplicates()
        assertThat(captured.paywallEventsOfType(PaywallEventType.CLOSE)).isEmpty()
    }

    @Test
    fun `onFlowEvent mirrors every tracked step and close event in order`() {
        val captured = mutableListOf<FeatureEvent>()
        every { purchases.track(any()) } answers { captured.add(firstArg()) }
        val recorder = FlowEventRecorder()

        val viewModel = createVm(listener = recorder)
        viewModel.startWorkflowPresentationFromResult(fetchResult, testOfferings, null, uiConfig)
        viewModel.trackPaywallImpressionIfNeeded()
        viewModel.handleWorkflowAction("btn-next", WorkflowTriggerType.ON_PRESS)
        viewModel.onTransitionComplete(viewModel.workflowState.value!!.pendingTransition!!.id)
        viewModel.trackPaywallImpressionIfNeeded()
        viewModel.handleBackNavigation()
        viewModel.closePaywall(result = null)

        val expected = captured.mapNotNull { it.expectedFlowEventType() }
        assertThat(expected).contains(
            FlowEvent.EventTypes.FLOW_STEP_STARTED,
            FlowEvent.EventTypes.FLOW_STEP_COMPLETED,
            FlowEvent.EventTypes.FLOW_CLOSE,
        )
        assertThat(recorder.events.map { it.getProperty(FlowEvent.Keys.EVENT_TYPE) }).isEqualTo(expected)
    }

    @Test
    fun `onFlowEvent step events carry flow context with flow naming`() {
        val recorder = FlowEventRecorder()

        val viewModel = createVm(listener = recorder)
        viewModel.startWorkflowPresentationFromResult(fetchResult, testOfferings, null, uiConfig)
        recorder.events.clear()
        viewModel.handleWorkflowAction("btn-next", WorkflowTriggerType.ON_PRESS)

        assertThat(recorder.events).hasSize(2)
        val (completed, started) = recorder.events
        assertThat(completed.rawProperties)
            .containsEntry("event_type", "flow_step_completed")
            .containsEntry("flow_id", workflow.id)
            .containsEntry("flow_name", workflow.displayName)
            .containsEntry("step_id", "step-1")
            .containsEntry("to_step_id", "step-2")
            .containsEntry("is_first_step", true)
            .containsEntry("is_last_step", false)
            .doesNotContainKeys("from_step_id", "entry_reason", "workflow_id")
        assertThat(started.rawProperties)
            .containsEntry("event_type", "flow_step_started")
            .containsEntry("step_id", "step-2")
            .containsEntry("from_step_id", "step-1")
            .containsEntry("entry_reason", "forward")
            .containsEntry("step_type", step2.type)
            .containsKeys("timestamp", "trace_id", "locale")
            .doesNotContainKeys("to_step_id")
        assertThat(started.getProperty(FlowEvent.Keys.TRACE_ID))
            .isEqualTo(completed.getProperty(FlowEvent.Keys.TRACE_ID))
    }

    @Test
    fun `onFlowEvent paywall impression and close carry paywall and flow context`() = runTest {
        val captured = mutableListOf<FeatureEvent>()
        every { purchases.track(any()) } answers { captured.add(firstArg()) }
        val recorder = FlowEventRecorder()

        val viewModel = createVm(listener = recorder)
        viewModel.startWorkflowPresentationFromResult(
            singleStepScreenTypeWorkflow(screenTypeMetadata(WorkflowScreenType.PAYWALL)),
            testOfferings,
            null,
            uiConfig,
        )
        viewModel.trackPaywallImpressionIfNeeded()
        viewModel.closePaywall(result = null)

        val tracked = captured.paywallEventsOfType(PaywallEventType.IMPRESSION).single()
        val impression = recorder.events.single {
            it.getProperty(FlowEvent.Keys.EVENT_TYPE) == FlowEvent.EventTypes.PAYWALL_IMPRESSION
        }
        assertThat(impression.rawProperties)
            .containsEntry("flow_id", workflow.id)
            .containsEntry("step_id", "step-only")
            .containsEntry("flow_name", workflow.displayName)
            .containsEntry("screen_name", screenId1)
            .containsEntry("offering_id", tracked.data.presentedOfferingContext.offeringIdentifier)
            .containsEntry("paywall_revision", tracked.data.paywallRevision)
            .containsEntry("session_id", tracked.data.sessionIdentifier.toString())
            .containsEntry("display_mode", tracked.data.displayMode)
            .containsEntry("dark_mode", tracked.data.darkMode)
            .containsEntry("locale", tracked.data.localeIdentifier)
            .doesNotContainKeys("step_type", "screen_type")
        tracked.data.paywallIdentifier?.let { assertThat(impression.rawProperties).containsEntry("paywall_id", it) }
        val close = recorder.events.single {
            it.getProperty(FlowEvent.Keys.EVENT_TYPE) == FlowEvent.EventTypes.PAYWALL_CLOSE
        }
        assertThat(close.rawProperties)
            .containsEntry("flow_name", workflow.displayName)
            .containsEntry("screen_name", screenId1)
            .containsEntry("session_id", tracked.data.sessionIdentifier.toString())
    }

    private fun PaywallViewModelImpl.selectTab(tabId: String) = trackComponentInteraction(
        componentType = PaywallComponentType.TAB,
        componentName = "answers",
        componentValue = tabId,
    )

    private fun FlowEventRecorder.componentEvents() = events.filter {
        it.getProperty(FlowEvent.Keys.EVENT_TYPE) == FlowEvent.EventTypes.FLOW_COMPONENT_INTERACTED
    }

    @Test
    fun `interaction on a non-paywall step only notifies onFlowEvent`() = runTest {
        val captured = mutableListOf<FeatureEvent>()
        every { purchases.track(any()) } answers { captured.add(firstArg()) }
        val recorder = FlowEventRecorder()
        val viewModel = createVm(listener = recorder)
        viewModel.startWorkflowPresentationFromResult(
            singleStepScreenTypeWorkflow(screenTypeMetadata()),
            testOfferings,
            null,
            uiConfig,
        )
        viewModel.trackPaywallImpressionIfNeeded()
        captured.clear()

        viewModel.selectTab("tab-2")

        assertThat(captured).isEmpty()
        assertThat(recorder.interactions).isEmpty()
        assertThat(recorder.componentEvents().single().rawProperties)
            .containsEntry("flow_id", workflow.id)
            .containsEntry("flow_name", workflow.displayName)
            .containsEntry("step_id", "step-only")
            .containsEntry("step_type", "screen")
            .containsEntry("screen_name", screenId1)
            .containsEntry("component_type", "tab")
            .containsEntry("component_name", "answers")
            .containsEntry("component_value", "tab-2")
            .containsKeys("event_id", "timestamp", "trace_id", "locale")
            .doesNotContainKeys("session_id", "paywall_id", "offering_id")
    }

    @Test
    fun `interaction right after leaving a paywall step reports only the non-paywall step`() {
        val captured = mutableListOf<FeatureEvent>()
        every { purchases.track(any()) } answers { captured.add(firstArg()) }
        val recorder = FlowEventRecorder()
        val viewModel = createVm(listener = recorder)
        val result = workflow.copy(
            steps = mapOf(
                "step-1" to step1.copy(metadata = screenTypeMetadata(WorkflowScreenType.PAYWALL)),
                "step-2" to step2.copy(metadata = screenTypeMetadata()),
            ),
        )
        viewModel.startWorkflowPresentationFromResult(result, testOfferings, null, uiConfig)
        viewModel.trackPaywallImpressionIfNeeded()
        viewModel.handleWorkflowAction("btn-next", WorkflowTriggerType.ON_PRESS)

        viewModel.selectTab("tab-2")

        assertThat(captured.paywallEventsOfType(PaywallEventType.COMPONENT_INTERACTION)).isEmpty()
        assertThat(recorder.interactions).isEmpty()
        assertThat(recorder.componentEvents().single().rawProperties)
            .containsEntry("step_id", "step-2")
            .doesNotContainKey("session_id")
    }

    @Test
    fun `interaction after moving to another paywall step is ignored until its impression`() {
        val captured = mutableListOf<FeatureEvent>()
        every { purchases.track(any()) } answers { captured.add(firstArg()) }
        val recorder = FlowEventRecorder()
        val viewModel = createVm(listener = recorder)
        val result = workflow.copy(
            steps = mapOf(
                "step-1" to step1.copy(metadata = screenTypeMetadata(WorkflowScreenType.PAYWALL)),
                "step-2" to step2.copy(metadata = screenTypeMetadata(WorkflowScreenType.PAYWALL)),
            ),
        )
        viewModel.startWorkflowPresentationFromResult(result, testOfferings, null, uiConfig)
        viewModel.trackPaywallImpressionIfNeeded()
        viewModel.handleWorkflowAction("btn-next", WorkflowTriggerType.ON_PRESS)

        viewModel.selectTab("tab-1")
        viewModel.trackPaywallImpressionIfNeeded()
        viewModel.selectTab("tab-2")

        assertThat(captured.paywallEventsOfType(PaywallEventType.COMPONENT_INTERACTION)).hasSize(1)
        assertThat(recorder.interactions).hasSize(1)
        assertThat(recorder.componentEvents().single().rawProperties)
            .containsEntry("step_id", "step-2")
            .containsEntry("component_value", "tab-2")
    }

    @Test
    fun `interaction on a paywall step notifies both callbacks with the same id and timestamp`() = runTest {
        val captured = mutableListOf<FeatureEvent>()
        every { purchases.track(any()) } answers { captured.add(firstArg()) }
        val recorder = FlowEventRecorder()
        val viewModel = createVm(listener = recorder)
        viewModel.startWorkflowPresentationFromResult(
            singleStepScreenTypeWorkflow(screenTypeMetadata(WorkflowScreenType.PAYWALL)),
            testOfferings,
            null,
            uiConfig,
        )
        viewModel.trackPaywallImpressionIfNeeded()

        viewModel.selectTab("tab-2")

        assertThat(captured.paywallEventsOfType(PaywallEventType.COMPONENT_INTERACTION)).hasSize(1)
        assertThat(recorder.componentEvents().single().rawProperties)
            .containsAllEntriesOf(recorder.interactions.single().rawProperties)
            .containsKeys("event_id", "timestamp", "session_id")
            .containsEntry("step_id", "step-only")
            .containsEntry("step_type", "screen")
            .containsEntry("screen_type", listOf("paywall"))
    }

    @Test
    fun `interaction is tracked before onInteraction and onFlowEvent even when they throw`() {
        val order = mutableListOf<String>()
        every { purchases.track(any()) } answers {
            if ((firstArg<FeatureEvent>() as? PaywallEvent)?.type == PaywallEventType.COMPONENT_INTERACTION) {
                order += "track"
            }
        }
        val listener = object : PaywallListener {
            override fun onInteraction(event: PaywallInteractionEvent) {
                order += "onInteraction"
                error("developer callback failure")
            }
            override fun onFlowEvent(event: FlowEvent) {
                if (event.getProperty(FlowEvent.Keys.EVENT_TYPE) == FlowEvent.EventTypes.FLOW_COMPONENT_INTERACTED) {
                    order += "onFlowEvent"
                }
                error("developer callback failure")
            }
        }
        val viewModel = createVm(listener = listener)
        viewModel.startWorkflowPresentationFromResult(
            singleStepScreenTypeWorkflow(screenTypeMetadata(WorkflowScreenType.PAYWALL)),
            testOfferings,
            null,
            uiConfig,
        )
        viewModel.trackPaywallImpressionIfNeeded()

        viewModel.selectTab("tab-2")

        assertThat(order).containsExactly("track", "onInteraction", "onFlowEvent")
    }

    @Test
    fun `closing the paywall in onInteraction still notifies onFlowEvent with the tapped step`() {
        lateinit var viewModel: PaywallViewModelImpl
        val events = mutableListOf<FlowEvent>()
        val listener = object : PaywallListener {
            override fun onInteraction(event: PaywallInteractionEvent) {
                viewModel.closePaywall(result = null)
            }
            override fun onFlowEvent(event: FlowEvent) {
                events += event
            }
        }
        viewModel = createVm(listener = listener)
        viewModel.startWorkflowPresentationFromResult(
            singleStepScreenTypeWorkflow(screenTypeMetadata(WorkflowScreenType.PAYWALL)),
            testOfferings,
            null,
            uiConfig,
        )
        viewModel.trackPaywallImpressionIfNeeded()

        viewModel.selectTab("tab-2")

        val event = events.last()
        assertThat(event.getProperty(FlowEvent.Keys.EVENT_TYPE))
            .isEqualTo(FlowEvent.EventTypes.FLOW_COMPONENT_INTERACTED)
        assertThat(event.getProperty(FlowEvent.Keys.STEP_ID)).isEqualTo("step-only")
        assertThat(event.getProperty(FlowEvent.Keys.COMPONENT_VALUE)).isEqualTo("tab-2")
    }

    @Test
    fun `failing to create the flow event does not affect interaction tracking or onInteraction`() {
        val captured = mutableListOf<FeatureEvent>()
        every { purchases.track(any()) } answers { captured.add(firstArg()) }
        val recorder = FlowEventRecorder()
        val viewModel = createVm(listener = recorder)
        viewModel.startWorkflowPresentationFromResult(
            singleStepScreenTypeWorkflow(screenTypeMetadata(WorkflowScreenType.PAYWALL)),
            testOfferings,
            null,
            uiConfig,
        )
        viewModel.trackPaywallImpressionIfNeeded()
        val mapper = "com.revenuecat.purchases.ui.revenuecatui.helpers.FlowEventMapperKt"
        mockkStatic(mapper)
        try {
            every { any<PaywallEvent>().toFlowEvent(any()) } throws IllegalStateException("mapping failure")
            viewModel.selectTab("tab-2")
        } finally {
            unmockkStatic(mapper)
        }

        assertThat(captured.paywallEventsOfType(PaywallEventType.COMPONENT_INTERACTION)).hasSize(1)
        assertThat(recorder.interactions).hasSize(1)
        assertThat(recorder.componentEvents()).isEmpty()
    }

    @Test
    fun `repeated interactions with the same option have different ids`() {
        val recorder = FlowEventRecorder()
        val viewModel = createVm(listener = recorder)
        viewModel.startWorkflowPresentationFromResult(
            singleStepScreenTypeWorkflow(screenTypeMetadata()),
            testOfferings,
            null,
            uiConfig,
        )

        repeat(2) { viewModel.selectTab("tab-2") }

        assertThat(recorder.componentEvents().map { it.getProperty(FlowEvent.Keys.EVENT_ID) })
            .hasSize(2)
            .doesNotContainNull()
            .doesNotHaveDuplicates()
    }

    @Test
    fun `interaction on a paywall step without a paywall session does not notify any callback`() {
        val recorder = FlowEventRecorder()
        val viewModel = createVm(listener = recorder)
        viewModel.startWorkflowPresentationFromResult(
            singleStepScreenTypeWorkflow(screenTypeMetadata(WorkflowScreenType.PAYWALL)),
            testOfferings,
            null,
            uiConfig,
        )

        viewModel.selectTab("before-impression")
        viewModel.trackPaywallImpressionIfNeeded()
        viewModel.closePaywall(result = null)
        viewModel.selectTab("after-close")

        assertThat(recorder.componentEvents()).isEmpty()
        assertThat(recorder.interactions).isEmpty()
    }

    private fun PaywallViewModelImpl.pressWorkflowButton() = trackComponentInteraction(
        componentType = PaywallComponentType.BUTTON,
        componentName = "continue",
        componentValue = "workflow",
    )

    @Test
    fun `workflow button on a paywall step only notifies onFlowEvent`() {
        val captured = mutableListOf<FeatureEvent>()
        every { purchases.track(any()) } answers { captured.add(firstArg()) }
        val recorder = FlowEventRecorder()
        val viewModel = createVm(listener = recorder)
        viewModel.startWorkflowPresentationFromResult(
            singleStepScreenTypeWorkflow(screenTypeMetadata(WorkflowScreenType.PAYWALL)),
            testOfferings,
            null,
            uiConfig,
        )

        viewModel.pressWorkflowButton()
        assertThat(recorder.componentEvents()).isEmpty()

        viewModel.trackPaywallImpressionIfNeeded()
        viewModel.pressWorkflowButton()

        assertThat(captured.paywallEventsOfType(PaywallEventType.COMPONENT_INTERACTION)).isEmpty()
        assertThat(recorder.interactions).isEmpty()
        assertThat(recorder.componentEvents().single().rawProperties)
            .containsEntry("component_type", "button")
            .containsEntry("component_value", "workflow")
            .containsEntry("component_name", "continue")
            .containsEntry("step_id", "step-only")
            .containsKeys("event_id", "session_id")

        viewModel.closePaywall(result = null)
        viewModel.pressWorkflowButton()
        assertThat(recorder.componentEvents()).hasSize(1)
    }

    @Test
    fun `interaction after the flow closes does not notify onFlowEvent`() {
        val recorder = FlowEventRecorder()
        val viewModel = createVm(listener = recorder)
        viewModel.startWorkflowPresentationFromResult(
            singleStepScreenTypeWorkflow(screenTypeMetadata()),
            testOfferings,
            null,
            uiConfig,
        )
        viewModel.closePaywall(result = null)

        viewModel.selectTab("tab-2")

        assertThat(recorder.componentEvents()).isEmpty()
    }

    @Test
    fun `a throwing onFlowEvent does not affect interaction tracking or onInteraction`() {
        val captured = mutableListOf<FeatureEvent>()
        every { purchases.track(any()) } answers { captured.add(firstArg()) }
        val interactions = mutableListOf<PaywallInteractionEvent>()
        val listener = object : PaywallListener {
            override fun onFlowEvent(event: FlowEvent) {
                error("developer callback failure")
            }
            override fun onInteraction(event: PaywallInteractionEvent) {
                interactions.add(event)
            }
        }
        val viewModel = createVm(listener = listener)
        viewModel.startWorkflowPresentationFromResult(
            singleStepScreenTypeWorkflow(screenTypeMetadata(WorkflowScreenType.PAYWALL)),
            testOfferings,
            null,
            uiConfig,
        )
        viewModel.trackPaywallImpressionIfNeeded()

        viewModel.selectTab("tab-2")

        assertThat(captured.paywallEventsOfType(PaywallEventType.COMPONENT_INTERACTION)).hasSize(1)
        assertThat(interactions).hasSize(1)
    }

    @Test
    fun `a throwing onFlowEvent does not affect tracking or dismissal`() {
        val captured = mutableListOf<FeatureEvent>()
        every { purchases.track(any()) } answers { captured.add(firstArg()) }
        var dismissals = 0
        val listener = object : PaywallListener {
            override fun onFlowEvent(event: FlowEvent) {
                error("developer callback failure")
            }
        }

        val viewModel = createVm(dismissRequest = { dismissals++ }, listener = listener)
        viewModel.startWorkflowPresentationFromResult(fetchResult, testOfferings, null, uiConfig)
        viewModel.handleWorkflowAction("btn-next", WorkflowTriggerType.ON_PRESS)
        viewModel.closePaywall(result = null)

        assertThat(captured.filterIsInstance<WorkflowEvent.StepStarted>()).hasSize(2)
        assertThat(captured.filterIsInstance<WorkflowEvent.Close>()).hasSize(1)
        assertThat(dismissals).isEqualTo(1)
    }

    @Test
    fun `onFlowEvent step completed reports the locale of the step it completes`() {
        every { purchases.preferredUILocaleOverride } returns "es_ES"
        val spanishLocalizations = localizations + (
            LocaleId("es_ES") to mapOf(LocalizationKey("dummy_text") to LocalizationData.Text("ficticio"))
        )
        val workflowWithSpanishFirstScreen = workflow.copy(
            screens = mapOf(
                screenId1 to makeScreen(screenId1).copy(componentsLocalizations = spanishLocalizations),
                screenId2 to makeScreen(screenId2),
            ),
        )
        val recorder = FlowEventRecorder()

        val viewModel = createVm(listener = recorder)
        viewModel.startWorkflowPresentationFromResult(workflowWithSpanishFirstScreen, testOfferings, null, uiConfig)
        recorder.events.clear()
        viewModel.handleWorkflowAction("btn-next", WorkflowTriggerType.ON_PRESS)

        val (completed, started) = recorder.events
        assertThat(completed.getProperty(FlowEvent.Keys.LOCALE)).isEqualTo("es-ES")
        assertThat(started.getProperty(FlowEvent.Keys.LOCALE)).isEqualTo("en-US")
    }

    // endregion

    /**
     * Returns from dispatch() only after the block has run on another thread, so withContext's result is ready
     * before its caller reaches the suspension point and it returns without suspending.
     */
    private class FinishBeforeReturnDispatcher : CoroutineDispatcher(), AutoCloseable {
        private val executor = Executors.newSingleThreadExecutor()
        override fun dispatch(context: CoroutineContext, block: Runnable) {
            executor.submit(block).get(10, TimeUnit.SECONDS)
        }
        override fun close() = executor.shutdown()
    }
}
