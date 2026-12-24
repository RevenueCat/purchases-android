package com.revenuecat.purchases.ui.revenuecatui.views

import android.app.Activity
import android.os.Looper
import android.widget.FrameLayout
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.lifecycle.ViewModelProvider
import com.revenuecat.purchases.CacheFetchPolicy
import com.revenuecat.purchases.CustomerInfo
import com.revenuecat.purchases.DangerousSettings
import com.revenuecat.purchases.InternalRevenueCatAPI
import com.revenuecat.purchases.Offering
import com.revenuecat.purchases.Offerings
import com.revenuecat.purchases.PresentedOfferingContext
import com.revenuecat.purchases.Purchases
import com.revenuecat.purchases.Store
import com.revenuecat.purchases.PurchasesAreCompletedBy
import com.revenuecat.purchases.checkpoints.CheckpointResolution
import com.revenuecat.purchases.checkpoints.StandardCheckpointIdentifier
import com.revenuecat.purchases.common.offlineentitlements.ProductEntitlementMapping
import com.revenuecat.purchases.common.workflows.PublishedWorkflow
import com.revenuecat.purchases.common.workflows.WorkflowResolution
import com.revenuecat.purchases.common.workflows.WorkflowScreen
import com.revenuecat.purchases.common.workflows.WorkflowStep
import com.revenuecat.purchases.common.workflows.WorkflowTrigger
import com.revenuecat.purchases.common.workflows.WorkflowTriggerAction
import com.revenuecat.purchases.common.workflows.WorkflowTriggerType
import com.revenuecat.purchases.interfaces.PurchaseCallback
import com.revenuecat.purchases.interfaces.ReceiveCustomerInfoCallback
import com.revenuecat.purchases.interfaces.ReceiveOfferingsCallback
import com.revenuecat.purchases.paywalls.components.StackComponent
import com.revenuecat.purchases.paywalls.components.common.Background
import com.revenuecat.purchases.paywalls.components.common.ComponentsConfig
import com.revenuecat.purchases.paywalls.components.common.ExitOffer
import com.revenuecat.purchases.paywalls.components.common.ExitOffers
import com.revenuecat.purchases.paywalls.components.common.LocaleId
import com.revenuecat.purchases.paywalls.components.common.LocalizationData
import com.revenuecat.purchases.paywalls.components.common.LocalizationKey
import com.revenuecat.purchases.paywalls.components.common.PaywallComponentsConfig
import com.revenuecat.purchases.paywalls.components.common.PaywallComponentsData
import com.revenuecat.purchases.paywalls.components.properties.ColorInfo
import com.revenuecat.purchases.paywalls.components.properties.ColorScheme
import com.revenuecat.purchases.ui.revenuecatui.PaywallListener
import com.revenuecat.purchases.ui.revenuecatui.PaywallOptions
import com.revenuecat.purchases.ui.revenuecatui.checkpoints.CheckpointWorkflowPresenter
import com.revenuecat.purchases.ui.revenuecatui.checkpoints.CheckpointsManager
import com.revenuecat.purchases.ui.revenuecatui.checkpoints.FlowDismissalSource
import com.revenuecat.purchases.ui.revenuecatui.checkpoints.StandardCheckpointCoordinator
import com.revenuecat.purchases.ui.revenuecatui.data.PaywallState
import com.revenuecat.purchases.ui.revenuecatui.data.PaywallViewModelImpl
import com.revenuecat.purchases.ui.revenuecatui.data.testdata.TestData
import com.revenuecat.purchases.ui.revenuecatui.helpers.UiConfig
import com.revenuecat.purchases.ui.revenuecatui.helpers.nonEmptyMapOf
import io.mockk.Runs
import io.mockk.clearMocks
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.just
import io.mockk.mockk
import io.mockk.mockkObject
import io.mockk.unmockkAll
import io.mockk.verify
import kotlinx.coroutines.flow.MutableSharedFlow
import org.assertj.core.api.Assertions.assertThat
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import java.net.URL

@OptIn(InternalRevenueCatAPI::class)
@RunWith(RobolectricTestRunner::class)
class PaywallViewExitOfferTest {

    private companion object {
        const val PRELOAD_POLLS = 500
        const val PRELOAD_POLL_MILLIS = 10L
    }

    // Gives the recomposers of the activities built below their own frame clock. Without it, recompositions after the
    // first one depend on a process-wide Choreographer that Robolectric resets between tests, so re-targeting only
    // worked when this class ran first in its JVM.
    @get:Rule
    val composeTestRule = createEmptyComposeRule()

    private val mockPurchases = mockk<Purchases>()

    private val exitOffering = TestData.template2Offering
    private val defaultLocaleIdentifier = LocaleId("en_US")
    private val offeringWithExitOffer = Offering(
        identifier = "offering-with-exit-offer",
        serverDescription = "description",
        metadata = emptyMap(),
        availablePackages = listOf(TestData.Packages.monthly),
        paywallComponents = Offering.PaywallComponents(
            UiConfig(),
            PaywallComponentsData(
                id = "paywall_id",
                templateName = "template",
                assetBaseURL = URL("https://assets.pawwalls.com"),
                componentsConfig = ComponentsConfig(
                    base = PaywallComponentsConfig(
                        // Need to have at least one PackageComponent for the PaywallState to be valid.
                        stack = StackComponent(components = listOf(TestData.Components.monthlyPackageComponent)),
                        background = Background.Color(ColorScheme(light = ColorInfo.Hex(Color.White.toArgb()))),
                        stickyFooter = null,
                    ),
                ),
                componentsLocalizations = nonEmptyMapOf(
                    defaultLocaleIdentifier to nonEmptyMapOf(
                        LocalizationKey("dummy_text") to LocalizationData.Text("dummy text"),
                    ),
                ),
                defaultLocaleIdentifier = defaultLocaleIdentifier,
                exitOffers = ExitOffers(dismiss = ExitOffer(offeringId = exitOffering.identifier)),
            ),
        ),
    )

    @Before
    fun setUp() {
        val all = listOf(offeringWithExitOffer, exitOffering, TestData.template1Offering)
        val offerings = Offerings(current = offeringWithExitOffer, all = all.associateBy { it.identifier })
        mockkObject(Purchases)
        every { Purchases.sharedInstance } returns mockPurchases
        every { mockPurchases.internalCpManagerSlot } returns null
        every { mockPurchases.purchasesAreCompletedBy } returns PurchasesAreCompletedBy.REVENUECAT
        every { mockPurchases.storefrontCountryCode } returns "US"
        every { mockPurchases.preferredUILocaleOverride } returns null
        every { mockPurchases.track(any()) } just Runs
        every { mockPurchases.currentConfiguration } returns mockk {
            every { dangerousSettings } returns DangerousSettings()
        }
        every { mockPurchases.getOfferings(any()) } answers {
            firstArg<ReceiveOfferingsCallback>().onReceived(offerings)
        }
        coEvery { mockPurchases.resolveWorkflowForPresentation(any()) } returns WorkflowResolution.NoWorkflow
    }

    @After
    fun tearDown() {
        unmockkAll()
    }

    @Test
    fun `exit offer handler receives the exit offering instead of the dismiss handler`() {
        val receivedExitOfferings = mutableListOf<Offering>()
        var dismissCount = 0
        val viewModel = attachPaywallView(
            offering = offeringWithExitOffer,
            onDismiss = { dismissCount++ },
            onExitOffer = { receivedExitOfferings += it },
        )
        awaitExitOfferPreloaded(viewModel)

        viewModel.closePaywall()

        assertThat(receivedExitOfferings.map { it.identifier }).containsExactly(exitOffering.identifier)
        assertThat(dismissCount).isZero()
    }

    @Test
    fun `without an exit offer handler the dismiss handler is called and no exit offering is preloaded`() {
        var dismissCount = 0
        val viewModel = attachPaywallView(
            offering = offeringWithExitOffer,
            onDismiss = { dismissCount++ },
            onExitOffer = null,
        )

        assertThat(viewModel.preloadedExitOffering).isNull()
        viewModel.closePaywall()

        assertThat(dismissCount).isEqualTo(1)
    }

    @Test
    fun `exit offer handler is not called when the offering has no exit offer`() {
        val receivedExitOfferings = mutableListOf<Offering>()
        var dismissCount = 0
        val viewModel = attachPaywallView(
            offering = TestData.template1Offering,
            onDismiss = { dismissCount++ },
            onExitOffer = { receivedExitOfferings += it },
        )

        viewModel.closePaywall()

        assertThat(receivedExitOfferings).isEmpty()
        assertThat(dismissCount).isEqualTo(1)
    }

    @Test
    fun `clearing the exit offer handler restores plain dismissal`() {
        val receivedExitOfferings = mutableListOf<Offering>()
        var dismissCount = 0
        val activity = Robolectric.buildActivity(PaywallViewHostActivity::class.java).setup().get()
        val container = FrameLayout(activity)
        activity.setContentView(container)
        val paywallView = PaywallView(activity)
        paywallView.setOfferingId(
            offeringWithExitOffer.identifier,
            PresentedOfferingContext(offeringWithExitOffer.identifier),
        )
        paywallView.setDismissHandler { dismissCount++ }
        paywallView.setExitOfferHandler { receivedExitOfferings += it }
        paywallView.setExitOfferHandler(null)
        container.addView(paywallView)
        shadowOf(Looper.getMainLooper()).idle()

        viewModelFor(activity).closePaywall()

        assertThat(receivedExitOfferings).isEmpty()
        assertThat(dismissCount).isEqualTo(1)
    }

    @Test
    fun `back press goes through the exit offer path when an exit offer handler is set`() {
        val receivedExitOfferings = mutableListOf<Offering>()
        var dismissCount = 0
        val activity = Robolectric.buildActivity(PaywallViewHostActivity::class.java).setup().get()
        val container = FrameLayout(activity)
        activity.setContentView(container)
        val paywallView = PaywallView(activity)
        paywallView.setOfferingId(
            offeringWithExitOffer.identifier,
            PresentedOfferingContext(offeringWithExitOffer.identifier),
        )
        paywallView.setDismissHandler { dismissCount++ }
        paywallView.setExitOfferHandler { receivedExitOfferings += it }
        container.addView(paywallView)
        shadowOf(Looper.getMainLooper()).idle()

        awaitExitOfferPreloaded(viewModelFor(activity))

        paywallView.onBackPressed()

        assertThat(receivedExitOfferings.map { it.identifier }).containsExactly(exitOffering.identifier)
        assertThat(dismissCount).isZero()
    }

    @Test
    fun `re-targeting the view to the exit offering shows it and its close reaches the dismiss handler`() {
        // Mirrors the Unity SDK's Dialog presenter, which re-targets the same PaywallView instead of swapping views.
        var dismissCount = 0
        val activity = Robolectric.buildActivity(PaywallViewHostActivity::class.java).setup().get()
        val container = FrameLayout(activity)
        activity.setContentView(container)
        val paywallView = PaywallView(activity)
        paywallView.setOfferingId(
            offeringWithExitOffer.identifier,
            PresentedOfferingContext(offeringWithExitOffer.identifier),
        )
        paywallView.setDismissHandler { dismissCount++ }
        paywallView.setExitOfferHandler { exit ->
            paywallView.setOfferingId(exit.identifier, PresentedOfferingContext(exit.identifier))
        }
        container.addView(paywallView)
        shadowOf(Looper.getMainLooper()).idle()
        val originalViewModel = viewModelFor(activity)
        awaitExitOfferPreloaded(originalViewModel)

        originalViewModel.closePaywall()
        // Re-targeting recomposes the view with a new view model.
        composeTestRule.waitForIdle()

        val exitViewModel = exitViewModelOrNull(activity, originalViewModel)
        assertThat(exitViewModel)
            .withFailMessage(
                "No exit view model. dismissCount=%s, viewModelKeys=%s",
                dismissCount,
                activity.viewModelStore.keys(),
            )
            .isNotNull
        exitViewModel!!
        val exitState = exitViewModel.state.value
        assertThat(exitState).isInstanceOf(PaywallState.Loaded::class.java)
        assertThat((exitState as PaywallState.Loaded).offering.identifier).isEqualTo(exitOffering.identifier)
        assertThat(dismissCount).isZero()

        exitViewModel.closePaywall()

        assertThat(dismissCount).isEqualTo(1)
    }

    @Test
    fun `qualifying restore in a separate exit offer view suppresses the originating follow-up`() {
        verifyExitOfferCompletion(allowFollowUp = false) { it.restorePurchases() }
    }

    @Test
    fun `purchase in a separate exit offer view suppresses the originating follow-up`() {
        every { mockPurchases.store } returns Store.PLAY_STORE
        every { mockPurchases.purchase(any(), any()) } answers {
            secondArg<PurchaseCallback>().onCompleted(mockk(), mockk(relaxed = true))
        }
        verifyExitOfferCompletion(allowFollowUp = false) { it.purchaseSelectedPackage(mockk<Activity>(relaxed = true)) }
    }

    @Test
    fun `ordinary dismissal of a separate exit offer view allows the originating follow-up`() {
        verifyExitOfferCompletion(allowFollowUp = true) { it.closePaywall() }
    }

    private fun verifyExitOfferCompletion(allowFollowUp: Boolean, finishExitOffer: (PaywallViewModelImpl) -> Unit) {
        val coordinator = mockk<StandardCheckpointCoordinator>(relaxed = true)
        every { mockPurchases.internalCpManagerSlot } returns CheckpointsManager().apply {
            standardCheckpointCoordinator = coordinator
        }
        every { mockPurchases.appUserID } returns "user-a"
        val product = exitOffering.availablePackages.first().product.id
        every { mockPurchases.internalProductEntitlementMapping() } returns ProductEntitlementMapping(
            mapOf(product to ProductEntitlementMapping.Mapping(product, null, listOf("pro"))),
        )
        val restored = mockk<CustomerInfo> { every { entitlements.active } returns mapOf("pro" to mockk()) }
        every { mockPurchases.restorePurchases(any()) } answers {
            firstArg<ReceiveCustomerInfoCallback>().onReceived(restored)
        }

        val (exitModel, completion) = openExitOfferInSeparateView()
        finishExitOffer(exitModel)
        shadowOf(Looper.getMainLooper()).idle()
        completion()
        completion()

        verify(exactly = 1) {
            coordinator.flowDismissed(mockPurchases, match { it.appUserID == "user-a" }, FlowDismissalSource.FLOW_PAYWALL_STEP, allowFollowUp)
        }
    }

    @Test
    fun `configured exit offer view keeps the displayed offering context`() {
        val preloadedContext = PresentedOfferingContext(exitOffering.identifier, "preloaded", null)
        val displayedContext = PresentedOfferingContext(exitOffering.identifier, "displayed", null)
        val displayedOffering = exitOffering.copy(displayedContext)
        val offerings = Offerings(displayedOffering, mapOf(displayedOffering.identifier to displayedOffering))
        every { mockPurchases.getOfferings(any()) } answers {
            firstArg<ReceiveOfferingsCallback>().onReceived(offerings)
        }

        val activity = Robolectric.buildActivity(PaywallViewHostActivity::class.java).setup().get()
        val exitView = PaywallView(activity)
        PaywallView.ExitOfferCompletion(exitOffering.copy(preloadedContext), null) {}.configure(exitView)
        activity.setContentView(exitView)
        composeTestRule.waitForIdle()

        val state = viewModelFor(activity).state.value as PaywallState.Loaded
        assertThat(state.offering.presentedOfferingContext).isEqualTo(displayedContext)
    }

    @Test
    fun `standalone dismissal through a separate exit offer records one paywall close`() = withRestoreCheckpoints {
        val (exitModel, completion) = openExitOfferInSeparateView(fromFlow = false)
        exitModel.closePaywall()
        exitModel.onPaywallDismissed()
        completion()
        shadowOf(Looper.getMainLooper()).idle()
        coVerify(exactly = 1) {
            mockPurchases.internalResolveStandardCheckpointAtTime(StandardCheckpointIdentifier.PAYWALL_CLOSED, any<String>(), "user-a", any())
        }
        coVerify(exactly = 0) {
            mockPurchases.internalResolveStandardCheckpointAtTime(StandardCheckpointIdentifier.FLOW_CLOSED, any<String>(), "user-a", any())
        }
    }

    private fun openExitOfferInSeparateView(fromFlow: Boolean = true): Pair<PaywallViewModelImpl, PaywallView.ExitOfferCompletion> {
        val before = mockk<CustomerInfo> { every { entitlements.active } returns emptyMap() }
        every { mockPurchases.getCustomerInfo(CacheFetchPolicy.CACHE_ONLY, any()) } answers {
            secondArg<ReceiveCustomerInfoCallback>().onReceived(before)
        }
        val activity = Robolectric.buildActivity(PaywallViewHostActivity::class.java).setup().get()
        val container = FrameLayout(activity)
        activity.setContentView(container)
        val original = PaywallView(activity)
        val exit = PaywallView(activity)
        lateinit var completion: PaywallView.ExitOfferCompletion
        original.setOfferingId(offeringWithExitOffer.identifier)
        original.setExitOfferHandlerWithCompletion { _, handoff ->
            completion = handoff
            container.removeView(original)
            handoff.configure(exit)
            container.addView(exit)
        }
        container.addView(original)
        shadowOf(Looper.getMainLooper()).idle()
        val model = viewModelFor(activity)
        val host = mockk<Activity>(relaxed = true) { every { taskId } returns 7 }
        every { mockPurchases.currentActivity } returns host
        model.onPaywallPresented(host)
        if (fromFlow) {
            val offerings = Offerings(offeringWithExitOffer, listOf(offeringWithExitOffer, exitOffering).associateBy { it.identifier })
            model.startWorkflowPresentationFromResult(workflowWithExitOffer(), offerings, null, UiConfig())
        }
        awaitExitOfferPreloaded(model)
        model.closePaywall()
        composeTestRule.waitForIdle()
        val exitModel = requireNotNull(exitViewModelOrNull(activity, model))
        exitModel.onPaywallPresented(host)
        return exitModel to completion
    }

    @Test
    fun `only the originating Flow records close hits and presents after the exit offer is gone`() {
        val presented = mutableListOf<String>()
        val presenter = mockk<CheckpointWorkflowPresenter>(relaxed = true)
        val manager = CheckpointsManager(presenterFactory = { callId, _, _ ->
            presented += callId
            presenter
        })
        val coordinator = StandardCheckpointCoordinator()
        every { mockPurchases.internalCpManagerSlot } returns manager
        every { mockPurchases.internalCheckpointForegrounds } returns MutableSharedFlow()
        every { Purchases.sharedInstanceOrNull } returns mockPurchases
        every { mockPurchases.appUserID } returns "user-a"
        val customer = mockk<CustomerInfo> { every { entitlements.active } returns emptyMap() }
        every { mockPurchases.getCustomerInfo(CacheFetchPolicy.CACHED_OR_FETCHED, any()) } answers {
            secondArg<ReceiveCustomerInfoCallback>().onReceived(customer)
        }
        val offerings = Offerings(exitOffering, mapOf(exitOffering.identifier to exitOffering))
        coEvery { mockPurchases.internalResolveStandardCheckpointAtTime(any(), any<String>(), "user-a", any()) } coAnswers {
            CheckpointResolution.MatchedWorkflow(workflowWithExitOffer(), UiConfig(), offerings, null, secondArg(), null)
        }

        coordinator.initialize(mockPurchases)
        try {
            val (exitModel, completion) = openExitOfferInSeparateView()
            exitModel.closePaywall()
            exitModel.onPaywallDismissed()
            shadowOf(Looper.getMainLooper()).idle()
            coVerify(exactly = 0) {
                mockPurchases.internalResolveStandardCheckpointAtTime(StandardCheckpointIdentifier.PAYWALL_CLOSED, any<String>(), "user-a", any())
            }
            assertThat(presented).isEmpty()

            completion()
            shadowOf(Looper.getMainLooper()).idle()
            coVerify(exactly = 1) {
                mockPurchases.internalResolveStandardCheckpointAtTime(StandardCheckpointIdentifier.PAYWALL_CLOSED, any<String>(), "user-a", any())
            }
            coVerify(exactly = 1) {
                mockPurchases.internalResolveStandardCheckpointAtTime(StandardCheckpointIdentifier.FLOW_CLOSED, any<String>(), "user-a", any())
            }
            assertThat(manager.presentation(presented.single())?.checkpointIdentifier)
                .isEqualTo(StandardCheckpointIdentifier.FLOW_CLOSED.value)
        } finally {
            coordinator.close(mockPurchases)
        }
    }

    @Test
    fun `legacy exit offer handler records one flow closed hit without presenting a matching follow-up`() {
        val presenterFactory = mockk<(String) -> CheckpointWorkflowPresenter>()
        val manager = CheckpointsManager(presenterFactory = { callId, _, _ -> presenterFactory(callId) })
        val coordinator = StandardCheckpointCoordinator()
        val activity = mockk<Activity>(relaxed = true) { every { taskId } returns 7 }
        every { mockPurchases.internalCpManagerSlot } returns manager
        every { mockPurchases.internalCheckpointForegrounds } returns MutableSharedFlow()
        every { Purchases.sharedInstanceOrNull } returns mockPurchases
        every { mockPurchases.currentActivity } returns activity
        every { mockPurchases.appUserID } returns "user-a"
        val workflow = workflowWithExitOffer()
        val offerings = Offerings(
            current = offeringWithExitOffer,
            all = listOf(offeringWithExitOffer, exitOffering).associateBy { it.identifier },
        )
        coEvery {
            mockPurchases.internalResolveStandardCheckpointAtTime(StandardCheckpointIdentifier.FLOW_CLOSED, any<String>(), "user-a", any())
        } returns CheckpointResolution.MatchedWorkflow(workflow, UiConfig(), offerings, null, "trace", null)

        val receivedExitOfferings = mutableListOf<Offering>()
        coordinator.initialize(mockPurchases)
        try {
            val viewModel = attachPaywallView(
                offering = offeringWithExitOffer,
                onDismiss = { error("The legacy handler should receive the exit offer") },
                onExitOffer = { receivedExitOfferings += it },
            )
            viewModel.onPaywallPresented(activity)
            viewModel.startWorkflowPresentationFromResult(workflow, offerings, null, UiConfig())
            awaitExitOfferPreloaded(viewModel)
            clearMocks(mockPurchases, answers = false)

            viewModel.closePaywall()
            viewModel.onPaywallDismissed()
            viewModel.onPaywallDismissed()
            shadowOf(Looper.getMainLooper()).idle()

            assertThat(receivedExitOfferings).containsExactly(exitOffering)
            coVerify(exactly = 1) {
                mockPurchases.internalResolveStandardCheckpointAtTime(
                    StandardCheckpointIdentifier.FLOW_CLOSED,
                    any<String>(),
                    "user-a",
                    any(),
                )
            }
            verify(exactly = 0) { mockPurchases.getCustomerInfo(CacheFetchPolicy.CACHED_OR_FETCHED, any()) }
            verify(exactly = 0) { presenterFactory(any()) }
        } finally {
            coordinator.close(mockPurchases)
        }
    }

    @Test
    fun `Back navigates within a Flow and closes it once at the root without an exit offer handler`() {
        val coordinator = mockk<StandardCheckpointCoordinator>(relaxed = true)
        val manager = CheckpointsManager().apply { standardCheckpointCoordinator = coordinator }
        every { mockPurchases.internalCpManagerSlot } returns manager
        every { mockPurchases.appUserID } returns "user-a"
        val controller = Robolectric.buildActivity(PaywallViewHostActivity::class.java).setup()
        val activity = controller.get()
        val container = FrameLayout(activity)
        activity.setContentView(container)
        val view = PaywallView(activity)
        view.setOfferingId(offeringWithExitOffer.identifier, PresentedOfferingContext(offeringWithExitOffer.identifier))
        container.addView(view)
        shadowOf(Looper.getMainLooper()).idle()
        val viewModel = viewModelFor(activity)
        val workflow = workflowWithExitOffer()
        val firstStep = workflow.steps.getValue(workflow.initialStepId)
        val secondStep = firstStep.copy(id = "next")
        val twoStepWorkflow = workflow.copy(
            steps = mapOf(
                firstStep.id to firstStep.copy(
                    triggers = listOf(WorkflowTrigger("Next", WorkflowTriggerType.ON_PRESS, "next", "next-button")),
                    triggerActions = mapOf("next" to WorkflowTriggerAction.Step(secondStep.id)),
                ),
                secondStep.id to secondStep,
            ),
        )
        val offerings = Offerings(offeringWithExitOffer, mapOf(offeringWithExitOffer.identifier to offeringWithExitOffer))
        viewModel.startWorkflowPresentationFromResult(twoStepWorkflow, offerings, null, UiConfig())
        viewModel.handleWorkflowAction("next-button", WorkflowTriggerType.ON_PRESS)
        assertThat(viewModel.workflowState.value?.currentStepId).isEqualTo(secondStep.id)

        view.onBackPressed()

        assertThat(viewModel.workflowState.value?.currentStepId).isEqualTo(firstStep.id)
        assertThat(view.parent).isSameAs(container)
        verify(exactly = 0) { coordinator.flowDismissed(any(), any(), any(), any()) }

        view.onBackPressed()
        shadowOf(Looper.getMainLooper()).idle()

        assertThat(view.parent).isNull()
        verify(exactly = 1) { coordinator.flowDismissed(mockPurchases, match { it.appUserID == "user-a" }, any(), true) }
        controller.pause().stop().destroy()
    }

    @Test
    fun `restore leaves the standalone paywall open until user close records one paywall closed hit`() {
        verifyStandaloneRestore(closeInCallback = false)
    }

    @Test
    fun `closing a standalone paywall inside onRestoreCompleted emits no checkpoint hits`() {
        verifyStandaloneRestore(closeInCallback = true)
    }

    private fun verifyStandaloneRestore(closeInCallback: Boolean) {
        val checkpoint = StandardCheckpointIdentifier.PAYWALL_CLOSED
        var dismissals = 0
        withRestoreCheckpoints {
            lateinit var model: PaywallViewModelImpl
            val listener = object : PaywallListener {
                override fun onRestoreCompleted(customerInfo: CustomerInfo) {
                    if (closeInCallback && "pro" in customerInfo.entitlements.active) model.closePaywall()
                }
            }
            model = attachPaywallView(
                offering = TestData.template1Offering,
                onDismiss = { dismissals++ },
                onExitOffer = null,
                listener = listener,
            )
            model.restorePurchases()
            shadowOf(Looper.getMainLooper()).idle()

            verify(exactly = 1) { mockPurchases.restorePurchases(any()) }
            coVerify(exactly = 0) { mockPurchases.internalResolveStandardCheckpointAtTime(any(), any<String>(), any(), any()) }
            if (!closeInCallback) {
                assertThat(dismissals).isZero()
                assertThat(model.state.value).isInstanceOf(PaywallState.Loaded::class.java)
                model.closePaywall()
            }
            model.onPaywallDismissed()
            model.onPaywallDismissed()
            shadowOf(Looper.getMainLooper()).idle()

            assertThat(dismissals).isEqualTo(1)
            if (closeInCallback) {
                coVerify(exactly = 0) { mockPurchases.internalResolveStandardCheckpointAtTime(any(), any<String>(), any(), any()) }
            } else {
                coVerify(exactly = 1) { mockPurchases.internalResolveStandardCheckpointAtTime(checkpoint, any<String>(), "user-a", any()) }
            }
        }
    }

    @Test
    fun `a Flow loaded after a standalone restore records both close hits once`() = withRestoreCheckpoints {
        val model = attachPaywallView(TestData.template1Offering, onDismiss = {}, onExitOffer = null)
        assertThat(model.workflowState.value).isNull()
        model.restorePurchases()
        shadowOf(Looper.getMainLooper()).idle()
        verify(exactly = 1) { mockPurchases.restorePurchases(any()) }
        assertThat(model.state.value).isInstanceOf(PaywallState.Loaded::class.java)

        val workflow = workflowWithExitOffer()
        coEvery {
            mockPurchases.resolveWorkflowForPresentation(offeringWithExitOffer)
        } returns WorkflowResolution.Found(workflow.id)
        coEvery { mockPurchases.awaitGetWorkflow(workflow.id) } returns workflow
        coEvery { mockPurchases.awaitGetUiConfig() } returns UiConfig()
        coEvery { mockPurchases.awaitWorkflowBlobRef(workflow.id) } returns null
        model.updateOptions(PaywallOptions.Builder {}.setOffering(offeringWithExitOffer).build())
        shadowOf(Looper.getMainLooper()).idle()
        assertThat(model.workflowState.value?.currentStepId).isEqualTo("paywall")
        coVerify(exactly = 0) { mockPurchases.internalResolveStandardCheckpointAtTime(any(), any<String>(), any(), any()) }

        model.closePaywall()
        model.onPaywallDismissed()
        model.onPaywallDismissed()
        shadowOf(Looper.getMainLooper()).idle()
        for (checkpoint in listOf(StandardCheckpointIdentifier.FLOW_CLOSED, StandardCheckpointIdentifier.PAYWALL_CLOSED)) {
            coVerify(exactly = 1) { mockPurchases.internalResolveStandardCheckpointAtTime(checkpoint, any<String>(), "user-a", any()) }
        }
    }

    private fun withRestoreCheckpoints(block: () -> Unit) {
        val coordinator = StandardCheckpointCoordinator()
        val manager = CheckpointsManager()
        every { mockPurchases.internalCpManagerSlot } returns manager
        every { mockPurchases.internalCheckpointForegrounds } returns MutableSharedFlow()
        every { Purchases.sharedInstanceOrNull } returns mockPurchases
        every { mockPurchases.currentActivity } returns null
        every { mockPurchases.appUserID } returns "user-a"
        val restored = mockk<CustomerInfo> { every { entitlements.active } returns mapOf("pro" to mockk()) }
        every { mockPurchases.restorePurchases(any()) } answers {
            firstArg<ReceiveCustomerInfoCallback>().onReceived(restored)
        }
        coEvery { mockPurchases.internalResolveStandardCheckpointAtTime(any(), any<String>(), "user-a", any()) } returns
            CheckpointResolution.NoAction(CheckpointResolution.NoAction.Reason.NO_MATCH, "trace")

        coordinator.initialize(mockPurchases)
        try {
            block()
        } finally {
            coordinator.close(mockPurchases)
        }
    }

    private fun workflowWithExitOffer(): PublishedWorkflow {
        val data = requireNotNull(offeringWithExitOffer.paywallComponents).data.getOrThrow()
        val step = WorkflowStep(id = "paywall", type = "screen", screenId = "screen")
        return PublishedWorkflow(
            id = "workflow",
            displayName = "Workflow with an exit offer",
            initialStepId = step.id,
            steps = mapOf(step.id to step),
            screens = mapOf(
                "screen" to WorkflowScreen(
                    templateName = data.templateName,
                    assetBaseURL = data.assetBaseURL,
                    componentsConfig = data.componentsConfig,
                    componentsLocalizations = data.componentsLocalizations,
                    defaultLocaleIdentifier = defaultLocaleIdentifier,
                    offeringIdentifier = offeringWithExitOffer.identifier,
                    exitOffers = data.exitOffers,
                ),
            ),
            singleStepFallbackId = step.id,
        )
    }

    private fun attachPaywallView(
        offering: Offering,
        onDismiss: () -> Unit,
        onExitOffer: ((Offering) -> Unit)?,
        listener: PaywallListener? = null,
    ): PaywallViewModelImpl {
        val activity = Robolectric.buildActivity(PaywallViewHostActivity::class.java).setup().get()
        val container = FrameLayout(activity)
        activity.setContentView(container)
        val paywallView = PaywallView(activity)
        paywallView.setOfferingId(offering.identifier, PresentedOfferingContext(offering.identifier))
        paywallView.setPaywallListener(listener)
        paywallView.setDismissHandler(onDismiss)
        paywallView.setExitOfferHandler(onExitOffer)
        container.addView(paywallView)
        shadowOf(Looper.getMainLooper()).idle()
        return viewModelFor(activity)
    }

    // The exit offering resolves asynchronously; closing before it is ready dismisses instead of showing it.
    private fun awaitExitOfferPreloaded(viewModel: PaywallViewModelImpl) {
        repeat(PRELOAD_POLLS) {
            if (viewModel.preloadedExitOffering != null) return
            shadowOf(Looper.getMainLooper()).idle()
            Thread.sleep(PRELOAD_POLL_MILLIS)
        }
        assertThat(viewModel.preloadedExitOffering).isNotNull
    }

    private fun exitViewModelOrNull(
        activity: PaywallViewHostActivity,
        originalViewModel: PaywallViewModelImpl,
    ): PaywallViewModelImpl? =
        activity.viewModelStore.keys()
            .filter { key -> key.toIntOrNull() != null }
            .map { key -> ViewModelProvider(activity).get(key, PaywallViewModelImpl::class.java) }
            .firstOrNull { it !== originalViewModel }

    private fun viewModelFor(activity: PaywallViewHostActivity): PaywallViewModelImpl {
        val viewModelKey = activity.viewModelStore.keys().single { key -> key.toIntOrNull() != null }
        val viewModel = ViewModelProvider(activity).get(viewModelKey, PaywallViewModelImpl::class.java)
        assertThat(viewModel.state.value).isInstanceOf(PaywallState.Loaded::class.java)
        return viewModel
    }
}
