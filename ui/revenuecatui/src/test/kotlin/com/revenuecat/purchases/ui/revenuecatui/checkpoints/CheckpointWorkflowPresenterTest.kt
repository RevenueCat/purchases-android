@file:OptIn(ExperimentalCoroutinesApi::class, InternalRevenueCatAPI::class)

package com.revenuecat.purchases.ui.revenuecatui.checkpoints

import android.app.Activity
import android.app.Application
import androidx.activity.ComponentDialog
import android.os.Looper
import android.view.View
import android.view.WindowManager
import android.widget.EditText
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.findViewTreeViewModelStoreOwner
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.revenuecat.purchases.CacheFetchPolicy
import com.revenuecat.purchases.CustomerInfo
import com.revenuecat.purchases.DangerousSettings
import com.revenuecat.purchases.EntitlementInfo
import com.revenuecat.purchases.PurchasesAreCompletedBy
import com.revenuecat.purchases.Purchases
import com.revenuecat.purchases.InternalRevenueCatAPI
import com.revenuecat.purchases.Offerings
import com.revenuecat.purchases.PurchasesError
import com.revenuecat.purchases.PurchasesErrorCode
import com.revenuecat.purchases.checkpoints.CheckpointResolution
import com.revenuecat.purchases.checkpoints.StandardCheckpointIdentifier
import com.revenuecat.purchases.common.offlineentitlements.ProductEntitlementMapping
import com.revenuecat.purchases.common.workflows.PublishedWorkflow
import com.revenuecat.purchases.interfaces.ReceiveCustomerInfoCallback
import com.revenuecat.purchases.models.StoreTransaction
import com.revenuecat.purchases.ui.revenuecatui.PaywallDismissReason
import com.revenuecat.purchases.ui.revenuecatui.FlowEvent
import com.revenuecat.purchases.ui.revenuecatui.PaywallOptions
import com.revenuecat.purchases.ui.revenuecatui.R
import com.revenuecat.purchases.ui.revenuecatui.activity.PaywallResult
import com.revenuecat.purchases.ui.revenuecatui.composables.ModalSheetState
import com.revenuecat.purchases.ui.revenuecatui.data.PaywallViewModelImpl
import com.revenuecat.purchases.ui.revenuecatui.data.testdata.TestData
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import io.mockk.slot
import io.mockk.mockkObject
import io.mockk.unmockkObject
import io.mockk.just
import io.mockk.Runs
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.assertj.core.api.Assertions.assertThat
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.Shadows.shadowOf
import org.robolectric.android.controller.ActivityController
import org.robolectric.shadows.ShadowDialog

@RunWith(AndroidJUnit4::class)
class CheckpointWorkflowPresenterTest {

    private val dispatcher = UnconfinedTestDispatcher()

    private lateinit var controller: ActivityController<Activity>
    private lateinit var mockPurchases: Purchases
    private lateinit var manager: CheckpointsManager

    private val presentedCallIds = mutableListOf<String>()
    private var lastOptions: PaywallOptions? = null
    private var lastSheet: ModalSheetState? = null
    private var result: CheckpointRun? = null
    private var contentFactory: (Activity) -> View = { activity -> View(activity) }
    private val contentViews = mutableListOf<View>()

    private fun emptyCustomerInfo(): CustomerInfo = mockk {
        every { entitlements.active } returns emptyMap()
        every { snapshotForCheckpointResult() } returns this
    }

    @Before
    fun setup() {
        Dispatchers.setMain(dispatcher)
        controller = Robolectric.buildActivity(Activity::class.java).setup()
        mockPurchases = mockk {
            every { currentActivity } answers { controller.get() }
            every { appUserID } returns "user"
            every { preferredUILocaleOverride } returns null
            every { internalProductEntitlementMapping() } returns null
            coEvery { internalResolveCheckpoint(any(), any(), any()) } returns
                CheckpointResolution.MatchedWorkflow(
                    mockk<PublishedWorkflow> { every { steps } returns emptyMap() },
                    mockk(),
                    mockk<Offerings> { every { all } returns emptyMap() },
                    checkpointRuleId = null,
                    traceId = "trace-id",
                    workflowBlobRef = null,
                )
            every { getCustomerInfo(CacheFetchPolicy.CACHED_OR_FETCHED, any()) } answers {
                secondArg<ReceiveCustomerInfoCallback>()
                    .onReceived(emptyCustomerInfo())
            }
            // A passed run reads the cached copy to deliver; tests that care override this.
            every { getCustomerInfo(CacheFetchPolicy.CACHE_ONLY, any()) } answers {
                secondArg<ReceiveCustomerInfoCallback>()
                    .onReceived(emptyCustomerInfo())
            }
        }
        manager = CheckpointsManager(
            presenterFactory = { callId, manager, mode ->
                presentedCallIds += callId
                CheckpointWorkflowPresenter(callId, manager, mode) { activity, options, sheet ->
                    lastOptions = options
                    lastSheet = sheet
                    contentFactory(activity).also { contentViews += it }
                }
            },
        )
    }

    @Test
    fun `checkpoint forwards workflow events in order before completion and end`() {
        every { mockPurchases.getCustomerInfo(CacheFetchPolicy.CACHE_ONLY, any()) } answers {
            secondArg<ReceiveCustomerInfoCallback>()
                .onReceived(emptyCustomerInfo())
        }
        val traceId = slot<String>()
        val resolution = CheckpointResolution.MatchedWorkflow(
            mockk<PublishedWorkflow> { every { steps } returns emptyMap() },
            mockk(),
            mockk<Offerings> { every { all } returns emptyMap() },
            checkpointRuleId = null,
            traceId = "unused",
            workflowBlobRef = null,
        )
        coEvery { mockPurchases.internalResolveCheckpoint(any(), any(), capture(traceId)) } answers {
            resolution.copy(traceId = traceId.captured)
        }
        val events = mutableListOf<String>()
        val contexts = mutableListOf<CheckpointContext>()
        val listener = object : CheckpointListener {
            override fun onCheckpointHit(context: CheckpointListenerEvent.CheckpointHit) {
                events.add("hit")
                contexts.add(context.checkpoint)
            }
            override fun onCheckpointResolved(context: CheckpointListenerEvent.CheckpointResolved) {
                events.add("resolved")
                contexts.add(context.checkpoint)
            }
            override fun onFlowEvent(context: CheckpointListenerEvent.FlowEvent) {
                events.add(context.type.value + ":" + context.scope?.value)
                contexts.add(context.checkpoint)
                assertThat(context.flowIdentifier).isEqualTo("flow")
                assertThat(context.stepIdentifier).isEqualTo("step")
                assertThat(context.getProperty(FlowEvent.Keys.FLOW_NAME)).isEqualTo("Flow name")
                assertThat(context.getProperty(FlowEvent.Keys.TRACE_ID)).isNull()
                assertThat(context.timestamp.time).isEqualTo(1234L)
            }
            override fun onCheckpointCompleted(context: CheckpointListenerEvent.CheckpointCompleted) {
                events.add("completed")
                contexts.add(context.checkpoint)
            }
        }

        manager.checkpoint(mockPurchases, "test_checkpoint", null, listener, { events.add("passed") }) {
            events.add("end")
        }
        val sourceListener = lastOptions!!.listener!!
        val sourceTypes = listOf(
            "flow_step_started", "paywall_impression", "paywall_impression",
            "flow_component_interacted", "flow_step_completed", "flow_close", "paywall_close", "future_event",
        )
        sourceTypes.forEach { type ->
            sourceListener.onFlowEvent(
                FlowEvent(
                    mapOf(
                        "event_type" to type, "timestamp" to 1234L, "flow_id" to "flow",
                        "step_id" to "step", "flow_name" to "Flow name", "trace_id" to traceId.captured,
                    ),
                ),
            )
        }
        lastOptions!!.dismissRequest()

        assertThat(events).containsExactly(
            "hit", "resolved", "flow_step_started:flow", "flow_component_interacted:flow",
            "flow_step_completed:flow",
            "flow_close:flow", "flow_close:paywall", "future_event:null", "completed", "passed", "end",
        )
        assertThat(contexts).allSatisfy { context ->
            assertThat(context).isSameAs(contexts.first())
            assertThat(context.traceId).isEqualTo(traceId.captured)
        }
        sourceListener.onFlowEvent(FlowEvent(mapOf("event_type" to "flow_close", "timestamp" to 1234L)))
        assertThat(events.last()).isEqualTo("end")
    }

    @Test
    fun `one listener cannot mutate screen types observed by another`() {
        val observed = mutableListOf<List<String>?>()
        val first = object : CheckpointListener {
            override fun onFlowEvent(context: CheckpointListenerEvent.FlowEvent) {
                runCatching { (context.getProperty(FlowEvent.Keys.SCREEN_TYPE) as MutableList<String>).clear() }
            }
        }
        val second = object : CheckpointListener {
            override fun onFlowEvent(context: CheckpointListenerEvent.FlowEvent) {
                observed += context.getProperty(FlowEvent.Keys.SCREEN_TYPE)
            }
        }
        manager.addCheckpointListener(first)
        manager.addCheckpointListener(second)
        manager.checkpoint(mockPurchases, "test_checkpoint", null, null, {}) {}
        lastOptions!!.listener!!.onFlowEvent(
            FlowEvent(mapOf("event_type" to "flow_step_started", "timestamp" to 1234L,
                "screen_type" to mutableListOf("paywall", "onboarding"))),
        )
        assertThat(observed).containsExactly(listOf("paywall", "onboarding"))
        lastOptions!!.dismissRequest()
    }

    @Test
    fun `one listener cannot mutate the timestamp observed by another`() {
        every { mockPurchases.getCustomerInfo(CacheFetchPolicy.CACHE_ONLY, any()) } answers {
            secondArg<ReceiveCustomerInfoCallback>()
                .onReceived(emptyCustomerInfo())
        }
        val observed = mutableListOf<Pair<Long, Long?>>()
        val first = object : CheckpointListener {
            override fun onFlowEvent(context: CheckpointListenerEvent.FlowEvent) {
                context.timestamp.time = 9999L
            }
        }
        val second = object : CheckpointListener {
            override fun onFlowEvent(context: CheckpointListenerEvent.FlowEvent) {
                observed.add(context.timestamp.time to context.getProperty(FlowEvent.Keys.TIMESTAMP))
            }
        }
        manager.addCheckpointListener(first)
        manager.addCheckpointListener(second)
        manager.checkpoint(mockPurchases, "test_checkpoint", null, null, {}) {}

        lastOptions!!.listener!!.onFlowEvent(
            FlowEvent(mapOf("event_type" to "flow_step_started", "timestamp" to 1234L)),
        )

        assertThat(observed).containsExactly(1234L to 1234L)
        lastOptions!!.dismissRequest()
    }

    @Test
    fun `window exposes the composed offering only while its paywall is visible`() {
        val offering = TestData.template1Offering
        val options = PaywallOptions.Builder(dismissRequest = {}).setOffering(offering).build()
        val host = mockk<CheckpointPresentationHost>(relaxed = true) {
            every { paywallOptions(any(), any()) } returns options
        }
        mockPurchasesForRendering()
        try {
            listOf(FlowPresentationMode.MODAL_FULL_SCREEN, FlowPresentationMode.MODAL_SHEET).forEach { mode ->
                val window = CheckpointWorkflowPresenter("rendered", host, mode)
                assertThat(window.displayedOffering).isNull()

                window.show(controller.get())
                shadowOf(Looper.getMainLooper()).idle()

                assertThat(window.displayedOffering).isSameAs(offering)
                window.abandon()
                assertThat(window.displayedOffering).isNull()
            }
        } finally {
            unmockkObject(Purchases)
        }
    }

    @Test
    fun `host dismissal of the default paywall tracks once and presents after the old window and slot clear`() {
        val offering = TestData.template1Offering
        val coordinator = StandardCheckpointCoordinator()
        mockPurchasesForRendering()
        every { Purchases.sharedInstanceOrNull } returns mockPurchases
        every { mockPurchases.internalCpManagerSlot } returns manager
        every { mockPurchases.internalCheckpointForegrounds } returns emptyFlow()
        val sync = slot<ReceiveCustomerInfoCallback>()
        every { mockPurchases.getCustomerInfo(CacheFetchPolicy.FETCH_CURRENT, capture(sync)) } just Runs
        coEvery { mockPurchases.internalResolveCheckpoint(any(), any(), any()) } returns
            CheckpointResolution.MatchedOffering(offering, checkpointRuleId = null, traceId = "origin")
        val paywallClosed = StandardCheckpointIdentifier.PAYWALL_CLOSED
        val resolution = CheckpointResolution.MatchedWorkflow(
            mockk<PublishedWorkflow> { every { steps } returns emptyMap() },
            mockk(),
            mockk<Offerings> { every { all } returns emptyMap() },
            checkpointRuleId = null,
            traceId = "follow-up",
            workflowBlobRef = null,
        )
        coordinator.initialize(mockPurchases)
        val originalCall = launchCheckpoint()
        try {
            shadowOf(Looper.getMainLooper()).idle()
            val oldWindow = ShadowDialog.getLatestDialog()
            assertThat(oldWindow.isShowing).isTrue()

            controller.recreate()
            shadowOf(Looper.getMainLooper()).idle()
            val origin = ShadowDialog.getLatestDialog()
            assertThat(origin).isNotSameAs(oldWindow)
            assertThat(origin.isShowing).isTrue()
            coVerify(exactly = 0) { mockPurchases.internalResolveStandardCheckpointAtTime(paywallClosed, any<String>(), "user", any()) }

            coEvery { mockPurchases.internalResolveStandardCheckpointAtTime(paywallClosed, any<String>(), "user", any()) } coAnswers {
                assertThat(origin.isShowing).isFalse()
                resolution
            }
            origin.dismiss()
            shadowOf(Looper.getMainLooper()).idle()
            origin.dismiss()
            shadowOf(Looper.getMainLooper()).idle()

            coVerify(exactly = 1) { mockPurchases.internalResolveStandardCheckpointAtTime(paywallClosed, any<String>(), "user", any()) }
            assertThat(presentedCallIds).hasSize(1)
            assertThat(manager.presentation(presentedCallIds.single())?.checkpointIdentifier).isEqualTo("\$paywall_closed")
            assertThat(ShadowDialog.getLatestDialog().isShowing).isTrue()
            assertThat(sync.isCaptured).isTrue()
            assertThat(result).isNull()
        } finally {
            originalCall.cancel()
            coordinator.close(mockPurchases)
            unmockkObject(Purchases)
        }
    }

    @Test
    fun `a granting restore between activity windows completes a full screen checkpoint`() {
        assertRestoreDuringRecreation(FlowPresentationMode.MODAL_FULL_SCREEN, grantsAccess = true)
    }

    @Test
    fun `a granting restore between activity windows completes a sheet checkpoint`() {
        assertRestoreDuringRecreation(FlowPresentationMode.MODAL_SHEET, grantsAccess = true)
    }

    @Test
    fun `an unrelated restore between activity windows still allows backing out`() {
        assertRestoreDuringRecreation(FlowPresentationMode.MODAL_FULL_SCREEN, grantsAccess = false)
    }

    private fun assertRestoreDuringRecreation(mode: FlowPresentationMode, grantsAccess: Boolean) {
        val offering = TestData.template1Offering
        val entitlement = if (grantsAccess) "pro" else "unrelated"
        val restored = mockk<CustomerInfo> {
            every { snapshotForCheckpointResult() } returns this
            every { entitlements.active } returns mapOf(
                entitlement to mockk<EntitlementInfo> { every { identifier } returns entitlement },
            )
        }
        val results = mutableListOf<PaywallPresenter.Completion.Result>()
        lateinit var window: CheckpointWorkflowPresenter
        val presenter = DefaultPaywallPresenter(mockPurchases, errorPresenter = { _, _ -> }) { callId, host, mode ->
            CheckpointWorkflowPresenter(callId, host, mode).also { window = it }
        }
        every { mockPurchases.getCustomerInfo(CacheFetchPolicy.CACHE_ONLY, any()) } answers {
            secondArg<ReceiveCustomerInfoCallback>()
                .onReceived(emptyCustomerInfo())
        }
        every { mockPurchases.internalProductEntitlementMapping() } returns ProductEntitlementMapping(
            offering.availablePackages.associate { pkg ->
                pkg.product.id to ProductEntitlementMapping.Mapping(pkg.product.id, null, listOf("pro"))
            },
        )
        lateinit var restoreCallback: ReceiveCustomerInfoCallback
        every { mockPurchases.restorePurchases(any()) } answers { restoreCallback = firstArg() }
        mockPurchasesForRendering()
        val application = controller.get().application
        val lifecycle = mockk<Application.ActivityLifecycleCallbacks>(relaxed = true)
        try {
            presenter.present(PaywallPresenter.Params(offering, "restore", emptyMap(), mode)) { results += it }
            shadowOf(Looper.getMainLooper()).idle()
            assertThat(window.displayedOffering).isSameAs(offering)
            val owner = ShadowDialog.getLatestDialog().window!!.decorView.findViewTreeViewModelStoreOwner()!!
            val viewModel = ViewModelProvider(owner).get(
                owner.viewModelStore.keys().single { it.toIntOrNull() != null },
                PaywallViewModelImpl::class.java,
            )
            viewModel.restorePurchases()

            // Registered after the presenter: finish the pending restore after it removes the old window,
            // before the replacement activity starts and composes another paywall.
            every { lifecycle.onActivityDestroyed(any()) } answers {
                assertThat(ShadowDialog.getLatestDialog().isShowing).isFalse
                restoreCallback.onReceived(restored)
            }
            application.registerActivityLifecycleCallbacks(lifecycle)
            controller.recreate()
            shadowOf(Looper.getMainLooper()).idle()

            if (grantsAccess) {
                assertThat(results).containsExactly(PaywallPresenter.Completion.Result.Continued)
            } else {
                assertThat(results).isEmpty()
                assertThat(window.displayedOffering).isSameAs(offering)
                viewModel.closePaywall(reason = PaywallDismissReason.NAVIGATED_BACK)
                assertThat(results).containsExactly(PaywallPresenter.Completion.Result.NavigatedBack)
            }
            assertThat(ShadowDialog.getLatestDialog().isShowing).isFalse
            assertThat(window.displayedOffering).isNull()
        } finally {
            application.unregisterActivityLifecycleCallbacks(lifecycle)
            window.abandon()
            unmockkObject(Purchases)
        }
    }

    @After
    fun tearDown() {
        // A sheet dismissal writes snapshot state outside any composition. Compose's global snapshot manager
        // reacts by posting to the main looper through AndroidUiDispatcher; if the test ends with that message
        // still queued, Robolectric drops it and the dispatcher stays marked as scheduled, wedging every Compose
        // test that runs afterwards in this JVM.
        shadowOf(Looper.getMainLooper()).idle()
        Dispatchers.resetMain()
    }

    @Test
    fun `presenting a checkpoint workflow shows a dialog window over the current activity`() {
        launchCheckpoint()

        val dialog = ShadowDialog.getLatestDialog()
        assertThat(dialog).isNotNull
        assertThat(dialog.isShowing).isTrue
        assertThat(result).isNull()
    }

    @Test
    fun `the presenter receives the resolved workflow and invocation trace`() {
        val resolution = CheckpointResolution.MatchedWorkflow(
            mockk<PublishedWorkflow> { every { steps } returns emptyMap() },
            mockk(),
            mockk<Offerings> { every { all } returns emptyMap() },
            checkpointRuleId = null,
            traceId = "trace-id",
            workflowBlobRef = null,
        )
        val traceId = slot<String>()
        coEvery { mockPurchases.internalResolveCheckpoint(any(), any(), capture(traceId)) } answers {
            resolution.copy(traceId = traceId.captured)
        }

        launchCheckpoint()

        assertThat(lastOptions!!.injectedWorkflowTraceId).isEqualTo(traceId.captured)

        assertThat(lastOptions!!.injectedWorkflow).isSameAs(resolution.workflow)
        assertThat(lastOptions!!.injectedWorkflowOfferings).isSameAs(resolution.offerings)
        assertThat(lastOptions!!.injectedWorkflowUiConfig).isSameAs(resolution.uiConfig)
    }

    @Test
    fun `showing a stale callId does not present and does not disturb the live call`() {
        launchCheckpoint()
        val liveDialog = ShadowDialog.getLatestDialog()

        CheckpointWorkflowPresenter("call-id-from-a-previous-presentation", manager) { activity, _, _ ->
            View(activity)
        }.show(controller.get())

        assertThat(ShadowDialog.getLatestDialog()).isSameAs(liveDialog)
        assertThat(liveDialog.isShowing).isTrue
        assertThat(manager.presentation(currentCallId())).isNotNull
    }

    @Test
    fun `a dismiss request completes the call as Dismissed`() {
        launchCheckpoint()

        lastOptions!!.dismissRequest()
        finishPresentation()

        assertThat(ShadowDialog.getLatestDialog().isShowing).isFalse
        assertThat(paywallOutcome()).isEqualTo(CheckpointFlowOutcome.Dismissed)
        assertThat(backedOut()).isFalse
    }

    @Test
    fun `a dismissal with a close reason completes the call as Dismissed`() {
        launchCheckpoint()

        lastOptions!!.dismissRequestWithExitOffering!!(null, null, PaywallDismissReason.CLOSE)
        finishPresentation()

        assertThat(ShadowDialog.getLatestDialog().isShowing).isFalse
        assertThat(paywallOutcome()).isEqualTo(CheckpointFlowOutcome.Dismissed)
        assertThat(backedOut()).isFalse
    }

    @Test
    fun `a dismissal carrying an error result completes the call with that error`() {
        launchCheckpoint()
        val error = PurchasesError(PurchasesErrorCode.ConfigurationError, "Step misconfigured")

        lastOptions!!.dismissRequestWithExitOffering!!(null, PaywallResult.Error(error), PaywallDismissReason.CLOSE)
        finishPresentation()

        assertThat(ShadowDialog.getLatestDialog().isShowing).isFalse
        assertThat((paywallOutcome() as CheckpointFlowOutcome.Error).error).isEqualTo(error)
        assertThat(backedOut()).isFalse
    }

    @Test
    fun `a dismissal with a navigated-back reason completes the call as Dismissed and backed out`() {
        launchCheckpoint()

        lastOptions!!.dismissRequestWithExitOffering!!(null, null, PaywallDismissReason.NAVIGATED_BACK)
        finishPresentation()

        assertThat(ShadowDialog.getLatestDialog().isShowing).isFalse
        assertThat(paywallOutcome()).isEqualTo(CheckpointFlowOutcome.Dismissed)
        assertThat(backedOut()).isTrue
    }

    @Test
    fun `the window stays up until the run's presentation is finished`() {
        launchCheckpoint()

        lastOptions!!.dismissRequest()

        assertThat(result).isNotNull
        assertThat(ShadowDialog.getLatestDialog().isShowing).isTrue
        finishPresentation()
        assertThat(ShadowDialog.getLatestDialog().isShowing).isFalse
    }

    @Test
    fun `a purchase recorded before backing out is the delivered outcome`() {
        val customerInfo = mockk<CustomerInfo>()
        val storeTransaction = mockk<StoreTransaction>()
        launchCheckpoint()
        manager.recordOutcome(currentCallId(), CheckpointFlowOutcome.Purchased(customerInfo, storeTransaction))

        lastOptions!!.dismissRequestWithExitOffering!!(null, null, PaywallDismissReason.NAVIGATED_BACK)

        assertThat(paywallOutcome()).isEqualTo(CheckpointFlowOutcome.Purchased(customerInfo, storeTransaction))
        assertThat(backedOut()).isFalse
    }

    @Test
    fun `a configuration change re-presents over the recreated activity`() {
        launchCheckpoint()
        val firstDialog = ShadowDialog.getLatestDialog()

        controller.recreate()

        val secondDialog = ShadowDialog.getLatestDialog()
        assertThat(firstDialog.isShowing).isFalse
        assertThat(secondDialog).isNotSameAs(firstDialog)
        assertThat(secondDialog.isShowing).isTrue
        assertThat(result).isNull()
    }

    @Test
    fun `an outcome recorded before a configuration change is the one delivered after it`() {
        val customerInfo = mockk<CustomerInfo>()
        val storeTransaction = mockk<StoreTransaction>()
        launchCheckpoint()
        manager.recordOutcome(currentCallId(), CheckpointFlowOutcome.Purchased(customerInfo, storeTransaction))

        controller.recreate()
        lastOptions!!.dismissRequest()

        assertThat(paywallOutcome()).isEqualTo(CheckpointFlowOutcome.Purchased(customerInfo, storeTransaction))
    }

    @Test
    fun `a not-passed gate survives recreation despite a recorded non-qualifying purchase`() {
        val customerInfo = mockk<CustomerInfo>()
        val storeTransaction = mockk<StoreTransaction>()
        launchCheckpoint()
        lastOptions!!.checkpointGateContext!!.onOutcomeChanged(CheckpointGateOutcome.NOT_PASSED)
        manager.recordOutcome(currentCallId(), CheckpointFlowOutcome.Purchased(customerInfo, storeTransaction))

        controller.recreate()
        lastOptions!!.dismissRequestWithExitOffering!!(null, null, PaywallDismissReason.NAVIGATED_BACK)

        assertThat(paywallOutcome()).isEqualTo(CheckpointFlowOutcome.Purchased(customerInfo, storeTransaction))
        assertThat(backedOut()).isTrue
        finishPresentation()
        assertThat(ShadowDialog.getLatestDialog().isShowing).isFalse
    }

    @Test
    fun `the host activity finishing completes the call with the recorded outcome`() {
        val customerInfo = mockk<CustomerInfo>()
        val storeTransaction = mockk<StoreTransaction>()
        launchCheckpoint()
        manager.recordOutcome(currentCallId(), CheckpointFlowOutcome.Purchased(customerInfo, storeTransaction))
        val dialog = ShadowDialog.getLatestDialog()

        controller.get().finish()
        controller.pause().stop().destroy()

        assertThat(dialog.isShowing).isFalse
        assertThat(paywallOutcome()).isEqualTo(CheckpointFlowOutcome.Purchased(customerInfo, storeTransaction))
    }

    @Test
    fun `no re-present happens on activities started after the host finished`() {
        launchCheckpoint()
        controller.get().finish()
        controller.pause().stop().destroy()
        val dialogsShown = ShadowDialog.getShownDialogs().size

        Robolectric.buildActivity(Activity::class.java).setup()

        assertThat(ShadowDialog.getShownDialogs()).hasSize(dialogsShown)
    }

    @Test
    fun `cancelling the caller dismisses the window and stops observing the host`() {
        val call = launchCheckpoint()

        call.cancel()

        assertThat(ShadowDialog.getLatestDialog().isShowing).isFalse
        val dialogsShown = ShadowDialog.getShownDialogs().size
        controller.recreate()
        assertThat(ShadowDialog.getShownDialogs()).hasSize(dialogsShown)
    }

    @Test
    fun `an external dismissal completes the call with the recorded outcome`() {
        launchCheckpoint()

        ShadowDialog.getLatestDialog().dismiss()
        shadowOf(Looper.getMainLooper()).idle()

        assertThat(paywallOutcome()).isEqualTo(CheckpointFlowOutcome.Dismissed)
    }

    @Test
    fun `a stale dismiss callback from before a configuration change does not take down the re-presented window`() {
        launchCheckpoint()

        // Dialog delivers the dismiss callback through a posted message: dismissing without idling leaves
        // that message in flight across the recreation, exactly like an external dismissal racing a rotation.
        ShadowDialog.getLatestDialog().dismiss()
        controller.recreate()
        shadowOf(Looper.getMainLooper()).idle()

        assertThat(ShadowDialog.getLatestDialog().isShowing).isTrue
        assertThat(result).isNull()
    }

    @Test
    fun `view state is restored in the re-presented window after a configuration change`() {
        contentFactory = { activity -> EditText(activity).apply { id = CONTENT_VIEW_ID } }
        launchCheckpoint()
        (contentViews.last() as EditText).setText("mid-workflow input")

        controller.recreate()

        assertThat((contentViews.last() as EditText).text.toString()).isEqualTo("mid-workflow input")
    }

    @Test
    fun `a failed re-present completes the call instead of hanging`() {
        val customerInfo = mockk<CustomerInfo>()
        val storeTransaction = mockk<StoreTransaction>()
        launchCheckpoint()
        manager.recordOutcome(currentCallId(), CheckpointFlowOutcome.Purchased(customerInfo, storeTransaction))
        contentFactory = { throw IllegalStateException("content failed") }

        controller.recreate()

        assertThat(paywallOutcome()).isEqualTo(CheckpointFlowOutcome.Purchased(customerInfo, storeTransaction))
    }

    @Test
    fun `a failed re-present with no recorded outcome presents the error and completes with it once acknowledged`() {
        launchCheckpoint()
        contentFactory = { throw IllegalStateException("content failed") }

        controller.recreate()

        assertThat(result).isNull()
        // The SDK's error dialog is a Compose dialog (a ComponentDialog subclass) inside a plain ComponentDialog
        // window of its own; cancelling that window acknowledges the error, as the dialog's OK does.
        val errorWindow = ShadowDialog.getShownDialogs()
            .last { it.isShowing && it::class.java == ComponentDialog::class.java }
        errorWindow.cancel()
        shadowOf(Looper.getMainLooper()).idle()

        val outcome = paywallOutcome()
        assertThat(outcome).isInstanceOf(CheckpointFlowOutcome.Error::class.java)
        assertThat((outcome as CheckpointFlowOutcome.Error).error.code)
            .isEqualTo(PurchasesErrorCode.ConfigurationError)
    }

    @Test
    fun `cancelling after a configuration change does not resurrect the workflow on a later recreation`() {
        val call = launchCheckpoint()
        controller.recreate()

        call.cancel()

        assertThat(ShadowDialog.getLatestDialog().isShowing).isFalse
        val dialogsShown = ShadowDialog.getShownDialogs().size
        controller.recreate()
        assertThat(ShadowDialog.getShownDialogs()).hasSize(dialogsShown)
    }

    // The window configuration itself is covered by EdgeToEdgeWindowTest; hardware acceleration is asserted
    // here because only applyEdgeToEdge sets that flag, proving the presenter's window went through it.
    @Test
    fun `the workflow window is configured edge to edge`() {
        launchCheckpoint()

        val window = ShadowDialog.getLatestDialog().window!!
        assertThat(window.attributes.flags and WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED)
            .isNotEqualTo(0)
    }

    @Test
    fun `a first present fades the workflow window in and out`() {
        launchFullScreenCheckpoint()

        val window = ShadowDialog.getLatestDialog().window!!
        assertThat(window.attributes.windowAnimations).isEqualTo(R.style.RcCheckpointWindowAnimation)
    }

    @Test
    fun `a full-screen presentation renders the paywall without a sheet`() {
        launchFullScreenCheckpoint()

        assertThat(lastSheet).isNull()
    }

    @Test
    fun `a sheet presentation renders the paywall in a sheet and leaves the window animations to it`() {
        launchSheetCheckpoint()

        assertThat(lastSheet).isNotNull
        val window = ShadowDialog.getLatestDialog().window!!
        assertThat(window.attributes.windowAnimations).isEqualTo(R.style.RcCheckpointWindowAnimation_Sheet)
    }

    @Test
    fun `a sheet dismissal completes the call only once the sheet is off screen`() {
        launchSheetCheckpoint()
        // Stands in for the composition, which is what animates the sheet away.
        lastSheet!!.attach()

        lastOptions!!.dismissRequestWithExitOffering!!(null, null, PaywallDismissReason.CLOSE)

        assertThat(result).isNull()
        assertThat(lastSheet!!.visible).isFalse
        assertThat(ShadowDialog.getLatestDialog().isShowing).isTrue

        lastSheet!!.notifyHidden()

        assertThat(paywallOutcome()).isEqualTo(CheckpointFlowOutcome.Dismissed)
        assertThat(backedOut()).isFalse
        assertThat(ShadowDialog.getLatestDialog().isShowing).isTrue
        finishPresentation()
        assertThat(ShadowDialog.getLatestDialog().isShowing).isFalse
    }

    @Test
    fun `a sheet dismissal with nothing composed completes the call right away`() {
        launchSheetCheckpoint()

        lastOptions!!.dismissRequest()

        assertThat(paywallOutcome()).isEqualTo(CheckpointFlowOutcome.Dismissed)
    }

    @Test
    fun `a configuration change re-presents the same sheet`() {
        launchSheetCheckpoint()
        val sheet = lastSheet

        controller.recreate()

        assertThat(lastSheet).isSameAs(sheet)
        assertThat(ShadowDialog.getLatestDialog().window!!.attributes.windowAnimations)
            .isEqualTo(R.style.RcCheckpointWindowAnimation_Sheet)
    }

    @Test
    fun `a re-present after a configuration change only fades out`() {
        launchFullScreenCheckpoint()

        controller.recreate()

        val window = ShadowDialog.getLatestDialog().window!!
        assertThat(window.attributes.windowAnimations).isEqualTo(R.style.RcCheckpointWindowAnimation_Represent)
    }

    private fun launchCheckpoint(params: CheckpointParams? = null): Job = CoroutineScope(dispatcher).launch {
        result = manager.runCheckpoint(mockPurchases, "test_checkpoint", params)
    }

    private fun mockPurchasesForRendering() {
        mockkObject(Purchases)
        every { Purchases.sharedInstance } returns mockPurchases
        every { mockPurchases.internalCpManagerSlot } returns null
        every { mockPurchases.purchasesAreCompletedBy } returns PurchasesAreCompletedBy.REVENUECAT
        every { mockPurchases.storefrontCountryCode } returns "US"
        every { mockPurchases.track(any()) } just Runs
        every { mockPurchases.currentConfiguration } returns mockk {
            every { dangerousSettings } returns DangerousSettings()
        }
    }

    private fun launchSheetCheckpoint(): Job =
        launchCheckpoint(CheckpointParams { presentationMode(FlowPresentationMode.MODAL_SHEET) })

    private fun launchFullScreenCheckpoint(): Job =
        launchCheckpoint(CheckpointParams { presentationMode(FlowPresentationMode.MODAL_FULL_SCREEN) })

    private fun currentCallId(): String = presentedCallIds.last()

    // What checkpoint() does once the callback has returned.
    private fun finishPresentation() = result!!.finishPresentation()

    private fun paywallOutcome(): CheckpointFlowOutcome? =
        result?.flowOutcome

    private fun backedOut(): Boolean? = result?.backedOut

    private companion object {
        const val CONTENT_VIEW_ID = 4242
    }
}
