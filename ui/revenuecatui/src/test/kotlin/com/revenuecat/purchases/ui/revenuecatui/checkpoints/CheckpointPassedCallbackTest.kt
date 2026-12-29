@file:OptIn(ExperimentalCoroutinesApi::class, InternalRevenueCatAPI::class)

package com.revenuecat.purchases.ui.revenuecatui.checkpoints

import android.app.Activity
import android.view.View
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.revenuecat.purchases.CacheFetchPolicy
import com.revenuecat.purchases.CustomerInfo
import com.revenuecat.purchases.EntitlementInfo
import com.revenuecat.purchases.EntitlementInfos
import com.revenuecat.purchases.InternalRevenueCatAPI
import com.revenuecat.purchases.VerificationResult
import com.revenuecat.purchases.Offering
import com.revenuecat.purchases.Offerings
import com.revenuecat.purchases.Package
import com.revenuecat.purchases.PresentedOfferingContext
import com.revenuecat.purchases.Purchases
import com.revenuecat.purchases.PurchasesError
import com.revenuecat.purchases.PurchasesErrorCode
import com.revenuecat.purchases.PurchasesException
import com.revenuecat.purchases.checkpoints.CheckpointResolution
import com.revenuecat.purchases.checkpoints.StandardCheckpointIdentifier
import com.revenuecat.purchases.checkpoints.CheckpointResolution.NoAction
import com.revenuecat.purchases.common.offlineentitlements.ProductEntitlementMapping
import com.revenuecat.purchases.common.workflows.PublishedWorkflow
import com.revenuecat.purchases.common.workflows.WorkflowStep
import com.revenuecat.purchases.interfaces.ReceiveCustomerInfoCallback
import com.revenuecat.purchases.models.Price
import com.revenuecat.purchases.models.StoreProduct
import com.revenuecat.purchases.models.StoreTransaction
import com.revenuecat.purchases.models.TestStoreProduct
import com.revenuecat.purchases.ui.revenuecatui.PaywallDismissReason
import com.revenuecat.purchases.ui.revenuecatui.FlowEvent
import com.revenuecat.purchases.ui.revenuecatui.R
import com.revenuecat.purchases.ui.revenuecatui.activity.PaywallResult
import com.revenuecat.purchases.ui.revenuecatui.helpers.Logger
import com.revenuecat.purchases.ui.revenuecatui.data.PurchasesImpl
import io.mockk.Called
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.just
import io.mockk.mockk
import io.mockk.mockkObject
import io.mockk.runs
import io.mockk.unmockkObject
import io.mockk.verify
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlinx.serialization.json.JsonPrimitive
import org.assertj.core.api.Assertions.assertThat
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.json.JSONObject
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowDialog
import java.util.Date

@RunWith(AndroidJUnit4::class)
@Config(manifest = Config.NONE)
class CheckpointPassedCallbackTest {

    private val checkpointId = "test_checkpoint"
    private val dispatcher = UnconfinedTestDispatcher()

    private lateinit var mockPurchases: Purchases
    private lateinit var customerInfoBefore: CustomerInfo
    private lateinit var cachedCustomerInfo: CustomerInfo
    private lateinit var mockActivity: Activity
    private lateinit var mockPresenter: CheckpointWorkflowPresenter
    private var defaultPresenter: DefaultPaywallPresenter? = null
    private val presentedCallIds = mutableListOf<String>()
    private val results = mutableListOf<CheckpointResult>()
    private val errorPresenter = RecordingErrorPresenter()
    private var defaultErrorPresenterFactory: (Purchases) -> DefaultErrorPresenter = { _ ->
        // The SDK's own dialog needs a real activity; by default it acknowledges every error right away.
        mockk<DefaultErrorPresenter> {
            every { present(any(), any()) } answers { secondArg<ErrorPresenter.Completion>().complete() }
        }
    }

    private lateinit var manager: CheckpointsManager

    @Before
    fun setup() {
        Dispatchers.setMain(dispatcher)
        mockkObject(Logger)
        every { Logger.e(any()) } just runs
        presentedCallIds.clear()
        results.clear()
        mockActivity = mockk(relaxed = true)
        mockPresenter = mockk(relaxed = true)
        defaultPresenter = null
        mockPurchases = mockk {
            every { currentActivity } returns mockActivity
            every { appUserID } returns "user-a"
        }
        customerInfoBeforeHasActive()
        cachedCustomerInfoHasActive()
        noMapping()
        manager = CheckpointsManager(
            presenterFactory = { callId, _, _ ->
                presentedCallIds += callId
                mockPresenter
            },
            defaultPresenterFactory = { purchases, errorPresenter ->
                DefaultPaywallPresenter(purchases, errorPresenter) { _, _, _ -> mockPresenter }
                    .also { defaultPresenter = it }
            },
            defaultErrorPresenterFactory = { defaultErrorPresenterFactory(it) },
        )
    }

    @After
    fun tearDown() {
        unmockkObject(Logger)
        Dispatchers.resetMain()
    }

    @Test
    fun `default offering presenter forwards scoped paywall events until invocation ends`() = runTest(dispatcher) {
        resolvesTo(CheckpointResolution.MatchedOffering(offering(), checkpointRuleId = null, traceId = "trace"))
        every { mockPurchases.getCustomerInfo(CacheFetchPolicy.FETCH_CURRENT, any()) } answers {
            secondArg<ReceiveCustomerInfoCallback>().onReceived(customerInfoBefore)
        }
        val events = mutableListOf<String>()
        val contexts = mutableListOf<CheckpointContext>()
        val listener = object : CheckpointListener {
            override fun onCheckpointHit(context: CheckpointListenerEvent.CheckpointHit) {
                contexts += context.checkpoint
            }
            override fun onFlowEvent(context: CheckpointListenerEvent.FlowEvent) {
                contexts += context.checkpoint
                events += context.type.value + ":" + context.scope?.value
                assertThat(context.flowIdentifier).isNull()
                assertThat(context.stepIdentifier).isNull()
                assertThat(context.getProperty(FlowEvent.Keys.PAYWALL_ID)).isEqualTo("paywall")
            }
            override fun onCheckpointCompleted(context: CheckpointListenerEvent.CheckpointCompleted) {
                contexts += context.checkpoint
                events += "completed"
            }
        }
        manager.checkpoint(mockPurchases, checkpointId, null, listener, { events += "passed" }) { events += "end" }
        val source = defaultPresenter!!.paywallOptions("") {}!!.listener!!
        fun event(type: String) = FlowEvent(mapOf(
            "event_type" to type, "timestamp" to 1234L, "paywall_id" to "paywall",
        ))
        source.onFlowEvent(event("paywall_impression"))
        source.onFlowEvent(event("flow_component_interacted"))
        source.onFlowEvent(event("paywall_close"))
        defaultPresenter!!.onPresentationFinished("")
        source.onFlowEvent(event("paywall_close"))
        assertThat(events).containsExactly(
            "flow_component_interacted:paywall", "flow_close:paywall", "completed", "passed", "end",
        )
        assertThat(contexts).allSatisfy { assertThat(it).isSameAs(contexts.first()) }
    }

    @Test
    fun `presenter exception reports original to listener and legacy error to presenter`() = runTest(dispatcher) {
        val original = PurchasesException(PurchasesError(PurchasesErrorCode.NetworkError, "network failure"))
        resolvesTo(CheckpointResolution.MatchedOffering(offering(), checkpointRuleId = null, traceId = "trace"))
        manager.paywallPresenter = PaywallPresenter { _, _ -> throw original }
        manager.errorPresenter = errorPresenter
        val events = mutableListOf<String>()
        val reportedErrors = mutableListOf<Throwable>()
        val listener = object : CheckpointListener {
            override fun onCheckpointError(context: CheckpointListenerEvent.CheckpointError) {
                events += "error"
                reportedErrors += context.error
            }
            override fun onCheckpointCompleted(context: CheckpointListenerEvent.CheckpointCompleted) {
                events += "completed"
            }
        }

        manager.checkpoint(mockPurchases, checkpointId, null, listener, { events += "passed" }) { events += "end" }

        assertThat(events).containsExactly("error")
        assertThat(errorPresenter.errors).hasSize(1)
        assertThat(errorPresenter.errors.single().code).isEqualTo(PurchasesErrorCode.ConfigurationError)
        assertThat(errorPresenter.errors.single().underlyingErrorMessage)
            .isEqualTo("Paywall presenter failed: ${original.error}")
        errorPresenter.complete()
        assertThat(events).containsExactly("error", "end")
        assertThat(reportedErrors.single()).isSameAs(original)
    }

    @Test
    fun `sync failure reports error before completion and passed`() = runTest(dispatcher) {
        syncFails()
        val completion = presentThroughRegisteredPresenter()
        val order = mutableListOf<String>()
        val reportedKinds = mutableListOf<CheckpointFailureKind>()
        val listener = object : CheckpointListener {
            override fun onCheckpointError(context: CheckpointListenerEvent.CheckpointError) {
                order += "error"
                reportedKinds += context.failureKind
            }
            override fun onCheckpointCompleted(context: CheckpointListenerEvent.CheckpointCompleted) {
                order += "completed"
            }
        }
        manager.checkpoint(mockPurchases, checkpointId, null, listener, { order += "passed" }) { order += "end" }
        completion()!!.complete(PaywallPresenter.Completion.Result.Closed)
        assertThat(order).containsExactly("error", "completed", "passed", "end")
        assertThat(reportedKinds).containsExactly(CheckpointFailureKind.FLOW_RESULT_SYNC_FAILED)
    }

    @Test
    fun `recoverable error does not end invocation before the flow passes`() = runTest(dispatcher) {
        resolvesToWorkflow()
        val order = mutableListOf<String>()
        val listener = object : CheckpointListener {
            override fun onCheckpointError(context: CheckpointListenerEvent.CheckpointError) { order += "error" }
            override fun onCheckpointCompleted(context: CheckpointListenerEvent.CheckpointCompleted) { order += "completed" }
        }
        manager.checkpoint(mockPurchases, checkpointId, null, listener, { order += "passed" }) { order += "end" }
        val error = PurchasesError(PurchasesErrorCode.StoreProblemError, "failed")
        manager.paywallOptions(presentedCallIds.last()) {}!!.errorPresenter!!.present(
            error, CheckpointFailureKind.FLOW_ACTION_FAILED, {},
        )
        assertThat(order).containsExactly("error")
        finishPaywall(outcome = null)
        assertThat(order).containsExactly("error", "completed", "passed", "end")
    }

    @Test
    fun `cancellation during presentation ends invocation and ignores late result`() = runTest(dispatcher) {
        val job = SupervisorJob()
        val scopedManager = CheckpointsManager(scope = CoroutineScope(job + dispatcher))
        var completion: PaywallPresenter.Completion? = null
        scopedManager.paywallPresenter = PaywallPresenter { _, value -> completion = value }
        resolvesTo(CheckpointResolution.MatchedOffering(offering(), checkpointRuleId = null, traceId = "trace"))
        val events = mutableListOf<String>()
        val listener = object : CheckpointListener {
            override fun onCheckpointHit(context: CheckpointListenerEvent.CheckpointHit) { events += "hit" }
            override fun onCheckpointResolved(context: CheckpointListenerEvent.CheckpointResolved) { events += "resolved" }
            override fun onCheckpointCompleted(context: CheckpointListenerEvent.CheckpointCompleted) { events += "completed" }
        }
        scopedManager.checkpoint(mockPurchases, checkpointId, null, listener, { events += "passed" }) { events += "end" }
        assertThat(completion).isNotNull
        job.cancel()
        completion!!.complete(PaywallPresenter.Completion.Result.Closed)
        assertThat(events).containsExactly("hit", "resolved", "end")
    }

    @Test
    fun `cancellation during evaluation ends invocation without passing`() = runTest(dispatcher) {
        val job = SupervisorJob()
        val scopedManager = CheckpointsManager(scope = CoroutineScope(job + dispatcher))
        val waiting = CompletableDeferred<CheckpointResolution>()
        coEvery { mockPurchases.internalResolveCheckpoint(any(), any(), any()) } coAnswers { waiting.await() }
        val order = mutableListOf<String>()
        val listener = object : CheckpointListener {
            override fun onCheckpointHit(context: CheckpointListenerEvent.CheckpointHit) { order += "hit" }
            override fun onCheckpointError(context: CheckpointListenerEvent.CheckpointError) { order += "error" }
            override fun onCheckpointCompleted(context: CheckpointListenerEvent.CheckpointCompleted) { order += "completed" }
        }
        scopedManager.checkpoint(mockPurchases, checkpointId, null, listener, { order += "passed" }) { order += "end" }
        job.cancel()
        assertThat(order).containsExactly("hit", "end")
    }

    @Test
    fun `invalid identifier reports wrapped error and ends without resolution`() = runTest(dispatcher) {
        val order = mutableListOf<String>()
        val reportedErrors = mutableListOf<Throwable>()
        val listener = object : CheckpointListener {
            override fun onCheckpointHit(context: CheckpointListenerEvent.CheckpointHit) { order += "hit" }
            override fun onCheckpointResolved(context: CheckpointListenerEvent.CheckpointResolved) { order += "resolved" }
            override fun onCheckpointError(context: CheckpointListenerEvent.CheckpointError) {
                order += "error"
                reportedErrors += context.error
            }
        }
        manager.checkpoint(mockPurchases, "", null, listener, { order += "passed" }) { order += "end" }
        assertThat(order).containsExactly("hit", "error", "end")
        assertThat((reportedErrors.single() as PurchasesException).error.code)
            .isEqualTo(PurchasesErrorCode.ConfigurationError)
    }

    @Test
    fun `assertion error in completion listener does not interrupt remaining callbacks`() = runTest(dispatcher) {
        resolvesTo(NoAction(NoAction.Reason.NO_MATCH, traceId = "trace-id"))
        val order = mutableListOf<String>()
        manager.addCheckpointListener(object : CheckpointListener {
            override fun onCheckpointCompleted(context: CheckpointListenerEvent.CheckpointCompleted) {
                order += "first"
                throw AssertionError("listener failure")
            }
        })
        manager.addCheckpointListener(object : CheckpointListener {
            override fun onCheckpointCompleted(context: CheckpointListenerEvent.CheckpointCompleted) {
                order += "second"
            }
        })
        manager.checkpoint(mockPurchases, checkpointId, null, null, { order += "passed" }) { order += "end" }
        assertThat(order).containsExactly("first", "second", "passed", "end")
    }

    @Test
    fun `completion listeners cannot change obtained products or entitlements`() = runTest(dispatcher) {
        val monthly = product("monthly")
        val annual = product("annual")
        resolvesTo(CheckpointResolution.MatchedOffering(offering(monthly, annual), null, "trace"))
        every { mockPurchases.getCustomerInfo(CacheFetchPolicy.FETCH_CURRENT, any()) } answers {
            secondArg<ReceiveCustomerInfoCallback>().onReceived(
                customerInfoWithActive("pro", "extra").purchased("monthly", "annual"),
            )
        }
        val order = mutableListOf<String>()
        var firstResult: CheckpointResult? = null
        fun verifyResult(result: CheckpointResult) {
            assertThat(result).isSameAs(firstResult)
            assertThat(result.flow!!.obtainedProducts.map { it.product.purchasingData.productId })
                .containsExactlyInAnyOrder("monthly", "annual")
            assertThat(result.flow!!.obtainedEntitlements.map { it.entitlementInfo.identifier })
                .containsExactlyInAnyOrder("pro", "extra")
        }
        manager.addCheckpointListener(object : CheckpointListener {
            override fun onCheckpointCompleted(context: CheckpointListenerEvent.CheckpointCompleted) {
                order += "first"
                firstResult = context.result
                runCatching { (context.result.flow!!.obtainedProducts as MutableSet<ObtainedProduct>).clear() }
                runCatching { (context.result.flow!!.obtainedEntitlements as MutableSet<ObtainedEntitlement>).clear() }
            }
        })
        manager.addCheckpointListener(object : CheckpointListener {
            override fun onCheckpointCompleted(context: CheckpointListenerEvent.CheckpointCompleted) {
                order += "second"
                verifyResult(context.result)
            }
        })
        manager.checkpoint(mockPurchases, checkpointId, null, null, { result ->
            order += "passed"
            verifyResult(result)
        }) { order += "end" }
        defaultPresenter!!.onPresentationFinished("")
        assertThat(order).containsExactly("first", "second", "passed", "end")
    }

    @Test
    fun `completion listeners cannot mutate the customer entitlement maps`() = runTest(dispatcher) {
        val entitlement = mockk<EntitlementInfo> {
            every { identifier } returns "pro"
            every { isActive } returns true
        }
        val customer = CustomerInfo(
            EntitlementInfos(mutableMapOf("pro" to entitlement), VerificationResult.VERIFIED),
            emptyMap(), emptyMap(), Date(0), 1, Date(0), "user", null, null,
            JSONObject("{\"subscriber\":{}}"),
        )
        every { mockPurchases.getCustomerInfo(CacheFetchPolicy.CACHED_OR_FETCHED, any()) } answers {
            secondArg<ReceiveCustomerInfoCallback>().onReceived(customer)
        }
        every { mockPurchases.getCustomerInfo(CacheFetchPolicy.CACHE_ONLY, any()) } answers {
            secondArg<ReceiveCustomerInfoCallback>().onReceived(customer)
        }
        resolvesTo(NoAction(NoAction.Reason.NO_MATCH, traceId = "trace-id"))
        val order = mutableListOf<String>()
        var firstResult: CheckpointResult? = null
        var secondResult: CheckpointResult? = null
        manager.addCheckpointListener(object : CheckpointListener {
            override fun onCheckpointCompleted(context: CheckpointListenerEvent.CheckpointCompleted) {
                firstResult = context.result
                order += "first"
                runCatching { (context.result.customer.entitlements.active as MutableMap<String, EntitlementInfo>).clear() }
                runCatching { (context.result.customer.entitlements.all as MutableMap<String, EntitlementInfo>).clear() }
            }
        })
        manager.addCheckpointListener(object : CheckpointListener {
            override fun onCheckpointCompleted(context: CheckpointListenerEvent.CheckpointCompleted) {
                order += "second"
                secondResult = context.result
            }
        })
        manager.checkpoint(mockPurchases, checkpointId, null, null, { result ->
            order += "passed"
            assertThat(result).isSameAs(firstResult)
            assertThat(result.hasEntitlement("pro")).isTrue
            assertThat(result.customer.entitlements.all).containsKey("pro")
            assertThat(result.customer.entitlements.verification).isEqualTo(VerificationResult.VERIFIED)
        }) { order += "end" }
        assertThat(order).containsExactly("first", "second", "passed", "end")
        assertThat(secondResult).isSameAs(firstResult)
        assertThat(secondResult!!.hasEntitlement("pro")).isTrue
        assertThat(secondResult!!.customer.entitlements.all).containsKey("pro")
        assertThat(secondResult!!.customer.entitlements.verification).isEqualTo(VerificationResult.VERIFIED)
        assertThat(firstResult!!.customer).isNotSameAs(customer)
        assertThat(customer.entitlements.active).containsKey("pro")
        assertThat(customer.entitlements.all).containsKey("pro")
    }

    @Test
    fun `listener completion precedes passed and invocation end with the same result`() = runTest(dispatcher) {
        resolvesTo(NoAction(NoAction.Reason.NO_MATCH, traceId = "trace-id"))
        val order = mutableListOf<String>()
        var listenerResult: CheckpointResult? = null
        val contexts = mutableListOf<CheckpointContext>()
        val listener = object : CheckpointListener {
            override fun onCheckpointHit(context: CheckpointListenerEvent.CheckpointHit) {
                order += "hit"
                contexts += context.checkpoint
            }
            override fun onCheckpointResolved(context: CheckpointListenerEvent.CheckpointResolved) {
                order += "resolved"
                contexts += context.checkpoint
            }
            override fun onCheckpointCompleted(context: CheckpointListenerEvent.CheckpointCompleted) {
                order += "completed"
                contexts += context.checkpoint
                listenerResult = context.result
            }
        }
        manager.checkpoint(mockPurchases, checkpointId, null, listener, { result ->
            order += "passed"
            assertThat(result).isSameAs(listenerResult)
        }) { order += "end" }
        assertThat(order).containsExactly("hit", "resolved", "completed", "passed", "end")
        assertThat(contexts).hasSize(3)
        assertThat(contexts[1]).isSameAs(contexts[0])
        assertThat(contexts[2]).isSameAs(contexts[0])
    }

    @Test
    fun `resolution exception is delivered once and invocation ends`() = runTest(dispatcher) {
        val exception = PurchasesException(PurchasesError(PurchasesErrorCode.ConfigurationError, "failure"))
        coEvery { mockPurchases.internalResolveCheckpoint(any(), any(), any()) } throws exception
        val order = mutableListOf<String>()
        val reportedErrors = mutableListOf<Throwable>()
        val listener = object : CheckpointListener {
            override fun onCheckpointHit(context: CheckpointListenerEvent.CheckpointHit) { order += "hit" }
            override fun onCheckpointError(context: CheckpointListenerEvent.CheckpointError) {
                order += "error"
                reportedErrors += context.error
            }
        }
        manager.checkpoint(mockPurchases, checkpointId, null, listener, { order += "passed" }) { order += "end" }
        assertThat(order).containsExactly("hit", "error", "end")
        assertThat(reportedErrors.single()).isSameAs(exception)
    }

    @Test
    fun `a no-action checkpoint invokes the callback exactly once without a flow`() = runTest(dispatcher) {
        resolvesTo(NoAction(NoAction.Reason.UNKNOWN_CHECKPOINT, traceId = "trace-id"))

        checkpoint()

        assertThat(results).containsExactly(CheckpointResult(flow = null, customer = cachedCustomerInfo))
    }

    @Test
    fun `an unknown checkpoint invokes the callback without a flow and no error`() = runTest(dispatcher) {
        resolvesTo(NoAction(NoAction.Reason.NO_MATCH, traceId = "trace-id"))
        manager.errorPresenter = errorPresenter

        checkpoint()

        assertThat(results).containsExactly(CheckpointResult(flow = null, customer = cachedCustomerInfo))
        assertThat(errorPresenter.kinds).isEmpty()
    }

    @Test
    fun `unavailable configuration is presented and the callback is not invoked`() = runTest(dispatcher) {
        resolvesTo(NoAction(NoAction.Reason.CONFIGURATION_UNAVAILABLE, traceId = "trace-id"))
        manager.errorPresenter = errorPresenter

        checkpoint()
        errorPresenter.complete()

        assertThat(results).isEmpty()
        assertThat(errorPresenter.kinds).containsExactly(CheckpointFailureKind.FLOW_COULD_NOT_BE_SHOWN)
    }

    @Test
    fun `a standard checkpoint waits to present a matching workflow and discards it if the foreground expires`() =
        runTest(dispatcher) {
            val identifier = StandardCheckpointIdentifier.APP_FOREGROUNDED
            val listener = mockk<CheckpointListener>(relaxed = true)
            manager.addCheckpointListener(listener)
            val resolution = CheckpointResolution.MatchedWorkflow(
                workflow("default"),
                mockk(),
                offerings(),
                checkpointRuleId = null,
                traceId = "trace-id",
                workflowBlobRef = null,
            )
            every { mockPresenter.displayedOffering } returns null
            coEvery { mockPurchases.internalResolveStandardCheckpoint(identifier, any(), any(), "user-a") } returns resolution
            val expiredForeground = CompletableDeferred<Boolean>()
            val currentForeground = CompletableDeferred<Boolean>()
            coEvery { mockPurchases.internalAwaitStandardCheckpointActivity(1) } coAnswers { expiredForeground.await() }
            coEvery { mockPurchases.internalAwaitStandardCheckpointActivity(2) } coAnswers { currentForeground.await() }

            val expiredRun = async {
                manager.runCheckpoint(
                    mockPurchases, identifier,
                    standard = StandardCheckpointInvocation(1, "user-a") { true },
                )
            }
            runCurrent()
            assertThat(expiredRun.isCompleted).isFalse()
            expiredForeground.complete(false)
            assertThat(expiredRun.await().failed).isTrue()
            assertThat(presentedCallIds).isEmpty()

            val run = async {
                manager.runCheckpoint(
                    mockPurchases, identifier,
                    standard = StandardCheckpointInvocation(2, "user-a") { true },
                )
            }
            runCurrent()
            assertThat(presentedCallIds).isEmpty()
            assertThat(run.isCompleted).isFalse()
            currentForeground.complete(true)
            runCurrent()
            assertThat(presentedCallIds).hasSize(1)
            assertThat(manager.presentation(presentedCallIds.single())?.checkpointIdentifier)
                .isEqualTo("\$app_foregrounded")
            workflowListener().onFlowEvent(FlowEvent(mapOf("event_type" to "flow_close", "timestamp" to 1234L)))
            finishPaywall(outcome = null)
            run.await().finishPresentation()
            coVerify(exactly = 1) { mockPurchases.internalResolveStandardCheckpoint(identifier, 1, any(), "user-a") }
            coVerify(exactly = 1) { mockPurchases.internalResolveStandardCheckpoint(identifier, 2, any(), "user-a") }
            verify { listener wasNot Called }
        }

    @Test
    fun `both eligible checkpoints resolve while only the foreground match presents`() = runTest(dispatcher) {
        assertAppOpenPresentation(foregroundMatches = true)
    }

    @Test
    fun `the session match presents when the foreground checkpoint has no rule`() = runTest(dispatcher) {
        assertAppOpenPresentation(foregroundMatches = false)
    }

    private suspend fun TestScope.assertAppOpenPresentation(foregroundMatches: Boolean) {
        val foregroundResolution = if (foregroundMatches) {
            standardWorkflow("foreground")
        } else {
            CheckpointResolution.NoAction(CheckpointResolution.NoAction.Reason.UNKNOWN_CHECKPOINT, "foreground")
        }
        coEvery { mockPurchases.internalResolveStandardCheckpoint(StandardCheckpointIdentifier.APP_FOREGROUNDED, 1, any(), "user-a") } returns
            foregroundResolution
        coEvery { mockPurchases.internalResolveStandardCheckpoint(StandardCheckpointIdentifier.APP_SESSION_STARTED, 1, any(), "user-a") } returns
            standardWorkflow("session")
        withQualifyingForeground {
            coVerify(exactly = 1) { mockPurchases.internalResolveStandardCheckpoint(StandardCheckpointIdentifier.APP_FOREGROUNDED, 1, any(), "user-a") }
            coVerify(exactly = 1) { mockPurchases.internalResolveStandardCheckpoint(StandardCheckpointIdentifier.APP_SESSION_STARTED, 1, any(), "user-a") }
            val callId = presentedCallIds.single()
            val expectedCheckpoint = if (foregroundMatches) "\$app_foregrounded" else "\$app_session_started"
            assertThat(manager.presentation(callId)?.checkpointIdentifier).isEqualTo(expectedCheckpoint)

            finishPaywall(outcome = null)
            runCurrent()
            assertThat(presentedCallIds).containsExactly(callId)
        }
    }

    @Test
    fun `session resolves while the foreground lookup is still pending`() = runTest(dispatcher) {
        val traces = mutableListOf<String>()
        val foregroundResolution = CompletableDeferred<CheckpointResolution>()
        coEvery { mockPurchases.internalResolveStandardCheckpoint(StandardCheckpointIdentifier.APP_FOREGROUNDED, 1, capture(traces), "user-a") } coAnswers {
            foregroundResolution.await()
        }
        coEvery { mockPurchases.internalResolveStandardCheckpoint(StandardCheckpointIdentifier.APP_SESSION_STARTED, 1, capture(traces), "user-a") } returns
            standardWorkflow("session")
        withQualifyingForeground {
            coVerify(exactly = 1) {
                mockPurchases.internalResolveStandardCheckpoint(StandardCheckpointIdentifier.APP_SESSION_STARTED, 1, any(), "user-a")
            }
            assertThat(traces).hasSize(2).doesNotHaveDuplicates()
            assertThat(presentedCallIds).isEmpty()

            foregroundResolution.complete(standardWorkflow("foreground"))
            runCurrent()
            val callId = presentedCallIds.single()
            assertThat(manager.presentation(callId)?.checkpointIdentifier).isEqualTo("\$app_foregrounded")
            finishPaywall(outcome = null)
            runCurrent()
            assertThat(presentedCallIds).containsExactly(callId)
        }
    }

    @Test
    fun `a pending session match is discarded when the app backgrounds before presentation`() = runTest(dispatcher) {
        val foregroundResolution = CompletableDeferred<CheckpointResolution>()
        coEvery { mockPurchases.internalResolveStandardCheckpoint(StandardCheckpointIdentifier.APP_FOREGROUNDED, 1, any(), "user-a") } coAnswers {
            foregroundResolution.await()
        }
        coEvery { mockPurchases.internalResolveStandardCheckpoint(StandardCheckpointIdentifier.APP_SESSION_STARTED, 1, any(), "user-a") } returns
            standardWorkflow("session")
        withQualifyingForeground {
            coVerify(exactly = 1) {
                mockPurchases.internalResolveStandardCheckpoint(StandardCheckpointIdentifier.APP_SESSION_STARTED, 1, any(), "user-a")
            }
            coEvery { mockPurchases.internalAwaitStandardCheckpointActivity(1) } returns false
            foregroundResolution.complete(
                CheckpointResolution.NoAction(CheckpointResolution.NoAction.Reason.NO_MATCH, "foreground"),
            )
            runCurrent()

            coVerify(exactly = 1) { mockPurchases.internalAwaitStandardCheckpointActivity(1) }
            assertThat(presentedCallIds).isEmpty()
        }
    }

    @Test
    fun `switching accounts between evaluations drops the old match and skips the new account`() = runTest(dispatcher) {
        coEvery { mockPurchases.internalResolveStandardCheckpoint(StandardCheckpointIdentifier.APP_FOREGROUNDED, 1, any(), "user-a") } coAnswers {
            every { mockPurchases.appUserID } returns "user-b"
            standardWorkflow("foreground")
        }
        withQualifyingForeground {
            coVerify(exactly = 1) {
                mockPurchases.internalResolveStandardCheckpoint(StandardCheckpointIdentifier.APP_FOREGROUNDED, 1, any(), "user-a")
            }
            coVerify(exactly = 0) {
                mockPurchases.internalResolveStandardCheckpoint(StandardCheckpointIdentifier.APP_SESSION_STARTED, 1, any(), any())
            }
            assertThat(presentedCallIds).isEmpty()
        }
    }

    private suspend fun TestScope.withQualifyingForeground(assertions: () -> Unit) {
        val foregrounds = MutableSharedFlow<Long>(replay = 1)
        every { mockPurchases.internalCheckpointForegrounds } returns foregrounds
        every { mockPurchases.internalIsCheckpointSessionStart(1) } returns true
        every { mockPurchases.internalCpManagerSlot } returns manager
        every { mockPresenter.displayedOffering } returns null
        coEvery { mockPurchases.internalAwaitStandardCheckpointActivity(1) } returns true
        val coordinator = StandardCheckpointCoordinator()
        try {
            coordinator.initialize(mockPurchases)
            foregrounds.emit(1)
            runCurrent()
            assertions()
        } finally {
            coordinator.close(mockPurchases)
        }
    }

    @OptIn(InternalRevenueCatAPI::class)
    @Test
    fun `checkout cancellation resolves once but does not present over the originating paywall`() = runTest(dispatcher) {
        var clock = 100L
        withCheckoutCoordinator(nowMillis = { clock }) { coordinator ->
            val resolution = CompletableDeferred<CheckpointResolution>()
            coEvery {
                mockPurchases.internalResolveStandardCheckpointAtTime(StandardCheckpointIdentifier.CHECKOUT_CANCELLED, any<String>(), "user-a", 100L)
            } coAnswers { resolution.await() }
            var paywallVisible = true
            coordinator.checkoutCancelled(mockPurchases, CheckoutAttempt("user-a", 7) { paywallVisible })
            clock = 200L
            runCurrent()
            paywallVisible = false
            resolution.complete(standardWorkflow("checkout"))
            runCurrent()
            coVerify(exactly = 1) {
                mockPurchases.internalResolveStandardCheckpointAtTime(StandardCheckpointIdentifier.CHECKOUT_CANCELLED, any<String>(), "user-a", 100L)
            }
            assertThat(presentedCallIds).isEmpty()
        }
    }

    @OptIn(InternalRevenueCatAPI::class)
    @Test
    fun `checkout cancellation resolves without an eligible Activity and suppresses presentation`() = runTest(dispatcher) {
        withCheckoutCoordinator { coordinator ->
            every { mockPurchases.currentActivity } returns null
            coordinator.checkoutCancelled(mockPurchases, CheckoutAttempt("user-a", 7) { false })
            runCurrent()
            coVerify(exactly = 1) {
                mockPurchases.internalResolveStandardCheckpointAtTime(StandardCheckpointIdentifier.CHECKOUT_CANCELLED, any<String>(), "user-a", any())
            }
            assertThat(presentedCallIds).isEmpty()
        }
    }

    @OptIn(InternalRevenueCatAPI::class)
    @Test
    fun `checkout cancellation presents a match after the source paywall has gone`() = runTest(dispatcher) {
        withCheckoutCoordinator { coordinator ->
            coordinator.checkoutCancelled(mockPurchases, CheckoutAttempt("user-a", 7) { false })
            runCurrent()
            val callId = presentedCallIds.single()
            assertThat(manager.presentation(callId)?.checkpointIdentifier).isEqualTo("\$checkout_cancelled")
            finishPaywall(outcome = null)
            runCurrent()
            coVerify(exactly = 1) {
                mockPurchases.internalResolveStandardCheckpointAtTime(StandardCheckpointIdentifier.CHECKOUT_CANCELLED, any<String>(), "user-a", any())
            }
        }
    }

    @OptIn(InternalRevenueCatAPI::class)
    @Test
    fun `checkout cancellation suppresses presentation after SDK replacement or an account switch`() =
        runTest(dispatcher) {
            withCheckoutCoordinator { coordinator ->
                val resolution = CompletableDeferred<CheckpointResolution>()
                coEvery {
                    mockPurchases.internalResolveStandardCheckpointAtTime(StandardCheckpointIdentifier.CHECKOUT_CANCELLED, any<String>(), "user-a", any())
                } coAnswers { resolution.await() }

                coordinator.checkoutCancelled(mockPurchases, CheckoutAttempt("user-a", 7) { false })
                runCurrent()
                every { Purchases.sharedInstanceOrNull } returns mockk()
                resolution.complete(standardWorkflow("checkout"))
                runCurrent()
                assertThat(presentedCallIds).isEmpty()

                every { Purchases.sharedInstanceOrNull } returns mockPurchases
                every { mockPurchases.appUserID } returns "user-b"
                coordinator.checkoutCancelled(mockPurchases, CheckoutAttempt("user-a", 7) { false })
                runCurrent()
                coVerify(exactly = 1) {
                    mockPurchases.internalResolveStandardCheckpointAtTime(StandardCheckpointIdentifier.CHECKOUT_CANCELLED, any<String>(), "user-a", any())
                }
                assertThat(presentedCallIds).isEmpty()
            }
        }

    @Test
    fun `flow and paywall close both resolve after dismissal and flow wins when both match`() =
        runTest(dispatcher) {
            withCheckoutCoordinator { coordinator ->
                var originDismissed = false
                val traces = mutableListOf<String>()
                resolvesTo(standardWorkflow("origin"))
                coEvery {
                    mockPurchases.internalResolveStandardCheckpointAtTime(StandardCheckpointIdentifier.FLOW_CLOSED, capture(traces), "user-a", any())
                } coAnswers {
                    assertThat(originDismissed).isTrue()
                    standardWorkflow("follow-up")
                }

                coEvery {
                    mockPurchases.internalResolveStandardCheckpointAtTime(
                        StandardCheckpointIdentifier.PAYWALL_CLOSED,
                        capture(traces),
                        "user-a",
                        any(),
                    )
                } coAnswers {
                    assertThat(originDismissed).isTrue()
                    standardWorkflow("paywall-follow-up")
                }

                checkpoint()
                runCurrent()
                val originalCall = presentedCallIds.single()
                val stage = requireNotNull(manager.paywallOptions(originalCall) {}?.afterFlowDismissal)
                stage {
                    coordinator.flowDismissed(
                        mockPurchases, DismissalTrigger("user-a", 7, 123L), FlowDismissalSource.FLOW_PAYWALL_STEP,
                        allowCheckpointPresentation = true,
                    )
                }
                runCurrent()
                assertThat(traces).isEmpty()

                manager.onPresentationFinished(originalCall, navigatedBack = true) { originDismissed = true }
                manager.onPresentationFinished(originalCall, navigatedBack = true)
                runCurrent()

                assertThat(presentedCallIds).hasSize(2)
                assertThat(manager.presentation(presentedCallIds.last())?.checkpointIdentifier).isEqualTo("\$flow_closed")
                coVerify(exactly = 1) {
                    mockPurchases.internalResolveStandardCheckpointAtTime(StandardCheckpointIdentifier.FLOW_CLOSED, any<String>(), "user-a", any())
                }
                coVerify(exactly = 1) {
                    mockPurchases.internalResolveStandardCheckpointAtTime(
                        StandardCheckpointIdentifier.PAYWALL_CLOSED,
                        any<String>(),
                        "user-a",
                        any(),
                    )
                }
                assertThat(traces).hasSize(2).doesNotHaveDuplicates()
                finishPaywall(outcome = null)
            }
        }

    @Test
    fun `exit offer preserves the staged close time when paywall resolves before Flow`() = runTest(dispatcher) {
        withCheckoutCoordinator {
            var clock = 100L
            val dismissal = requireNotNull(PurchasesImpl(mockPurchases) { clock }.flowDismissalWork(
                7, FlowDismissalSource.FLOW_PAYWALL_STEP,
            ))
            val handoff = ExitOfferDismissalHandoff()
            handoff.stage(dismissal)
            val flowResolution = CompletableDeferred<CheckpointResolution>()
            val traces = mutableListOf<String>()
            val timestamps = mutableListOf<Long>()
            coEvery {
                mockPurchases.internalResolveStandardCheckpointAtTime(
                    StandardCheckpointIdentifier.FLOW_CLOSED, capture(traces), "user-a", capture(timestamps),
                )
            } coAnswers { flowResolution.await() }
            coEvery {
                mockPurchases.internalResolveStandardCheckpointAtTime(
                    StandardCheckpointIdentifier.PAYWALL_CLOSED, capture(traces), "user-a", capture(timestamps),
                )
            } returns standardWorkflow("paywall")

            clock = 200L
            handoff.complete()
            runCurrent()
            assertThat(timestamps).containsExactly(100L, 100L)
            assertThat(traces).hasSize(2).doesNotHaveDuplicates()
            assertThat(presentedCallIds).isEmpty()
            flowResolution.complete(standardWorkflow("flow"))
            runCurrent()
            assertThat(manager.presentation(presentedCallIds.single())?.checkpointIdentifier)
                .isEqualTo(StandardCheckpointIdentifier.FLOW_CLOSED.value)
            finishPaywall(outcome = null)
        }
    }

    @Test
    fun `paywall close may present when flow close has no match`() = runTest(dispatcher) {
        withCheckoutCoordinator { coordinator ->
            coEvery {
                mockPurchases.internalResolveStandardCheckpointAtTime(
                    StandardCheckpointIdentifier.FLOW_CLOSED,
                    any<String>(),
                    "user-a",
                    any(),
                )
            } returns NoAction(NoAction.Reason.NO_MATCH, "flow")
            coEvery {
                mockPurchases.internalResolveStandardCheckpointAtTime(
                    StandardCheckpointIdentifier.PAYWALL_CLOSED,
                    any<String>(),
                    "user-a",
                    any(),
                )
            } returns standardWorkflow("paywall")

            coordinator.flowDismissed(
                mockPurchases, DismissalTrigger("user-a", 7, 123L), FlowDismissalSource.FLOW_PAYWALL_STEP,
                allowCheckpointPresentation = true,
            )
            runCurrent()

            assertThat(manager.presentation(presentedCallIds.single())?.checkpointIdentifier).isEqualTo("\$paywall_closed")
            finishPaywall(outcome = null)
        }
    }

    @Test
    fun `standalone paywall resolves only its paywall close checkpoint`() = runTest(dispatcher) {
        withCheckoutCoordinator { coordinator ->
            coEvery {
                mockPurchases.internalResolveStandardCheckpointAtTime(
                    StandardCheckpointIdentifier.PAYWALL_CLOSED,
                    any<String>(),
                    "user-a",
                    any(),
                )
            } returns standardWorkflow("paywall")

            coordinator.flowDismissed(
                mockPurchases, DismissalTrigger("user-a", 7, 123L), FlowDismissalSource.STANDALONE_PAYWALL,
                allowCheckpointPresentation = true,
            )
            runCurrent()

            coVerify(exactly = 1) {
                mockPurchases.internalResolveStandardCheckpointAtTime(
                    StandardCheckpointIdentifier.PAYWALL_CLOSED,
                    any<String>(),
                    "user-a",
                    any(),
                )
            }
            coVerify(exactly = 0) {
                mockPurchases.internalResolveStandardCheckpointAtTime(StandardCheckpointIdentifier.FLOW_CLOSED, any<String>(), "user-a", any())
            }
            assertThat(manager.presentation(presentedCallIds.single())?.checkpointIdentifier).isEqualTo("\$paywall_closed")
            finishPaywall(outcome = null)
        }
    }

    @Test
    fun `suppressing an exit offer follow-up preserves both close hits when both rules match`() = runTest(dispatcher) {
        withCheckoutCoordinator { coordinator ->
            val identifiers = listOf(StandardCheckpointIdentifier.FLOW_CLOSED, StandardCheckpointIdentifier.PAYWALL_CLOSED)
            for (identifier in identifiers) {
                coEvery { mockPurchases.internalResolveStandardCheckpointAtTime(identifier, any<String>(), "user-a", any()) } returns
                    standardWorkflow(identifier.value)
            }

            coordinator.flowDismissed(
                mockPurchases, DismissalTrigger("user-a", 7, 123L), FlowDismissalSource.FLOW_PAYWALL_STEP,
                allowCheckpointPresentation = false,
            )
            runCurrent()

            for (identifier in identifiers) {
                coVerify(exactly = 1) { mockPurchases.internalResolveStandardCheckpointAtTime(identifier, any<String>(), "user-a", any()) }
            }
            assertThat(presentedCallIds).isEmpty()
        }
    }

    @Test
    fun `flow close records a hit when another task is foregrounded and suppresses its match`() = runTest(dispatcher) {
        withCheckoutCoordinator { coordinator ->
            coEvery {
                mockPurchases.internalResolveStandardCheckpointAtTime(
                    StandardCheckpointIdentifier.FLOW_CLOSED,
                    any<String>(),
                    "user-a",
                    any(),
                )
            } returns standardWorkflow("follow-up")

            coordinator.flowDismissed(
                mockPurchases, DismissalTrigger("user-a", 12, 123L), FlowDismissalSource.FLOW_NON_PAYWALL_STEP,
                allowCheckpointPresentation = true,
            )
            runCurrent()

            coVerify(exactly = 1) {
                mockPurchases.internalResolveStandardCheckpointAtTime(
                    StandardCheckpointIdentifier.FLOW_CLOSED,
                    any<String>(),
                    "user-a",
                    any(),
                )
            }
            assertThat(presentedCallIds).isEmpty()
        }
    }

    @OptIn(InternalRevenueCatAPI::class)
    private suspend fun withCheckoutCoordinator(
        nowMillis: () -> Long = System::currentTimeMillis,
        block: suspend (StandardCheckpointCoordinator) -> Unit,
    ) {
        every { mockActivity.taskId } returns 7
        every { mockPurchases.internalCheckpointForegrounds } returns MutableSharedFlow()
        every { mockPurchases.internalCpManagerSlot } returns manager
        every { mockPresenter.displayedOffering } returns null
        coEvery {
            mockPurchases.internalResolveStandardCheckpointAtTime(StandardCheckpointIdentifier.CHECKOUT_CANCELLED, any<String>(), "user-a", any())
        } returns standardWorkflow("checkout")
        mockkObject(Purchases.Companion)
        every { Purchases.sharedInstanceOrNull } returns mockPurchases
        val coordinator = StandardCheckpointCoordinator(nowMillis)
        try {
            coordinator.initialize(mockPurchases)
            block(coordinator)
        } finally {
            coordinator.close(mockPurchases)
            unmockkObject(Purchases.Companion)
        }
    }

    private fun standardWorkflow(traceId: String): CheckpointResolution.MatchedWorkflow =
        CheckpointResolution.MatchedWorkflow(
            workflow("default"),
            mockk(),
            offerings(),
            checkpointRuleId = null,
            traceId = traceId,
            workflowBlobRef = null,
        )

    @Test
    fun `a standard checkpoint drops a matched paywall after switching users in the same activity`() =
        runTest(dispatcher) {
            val identifier = StandardCheckpointIdentifier.APP_FOREGROUNDED
            val foreground = 1L
            val customerCallback = CompletableDeferred<ReceiveCustomerInfoCallback>()
            val paywallPresenter = mockk<PaywallPresenter>(relaxed = true)
            manager.paywallPresenter = paywallPresenter
            coEvery { mockPurchases.internalResolveStandardCheckpoint(identifier, foreground, any(), "user-a") } returns
                CheckpointResolution.MatchedOffering(offering(), checkpointRuleId = null, traceId = "trace-id")
            every { mockPurchases.getCustomerInfo(CacheFetchPolicy.CACHED_OR_FETCHED, any()) } answers {
                customerCallback.complete(secondArg())
                Unit
            }
            coEvery { mockPurchases.internalAwaitStandardCheckpointActivity(foreground) } returns true

            val run = async {
                manager.runCheckpoint(
                    mockPurchases, identifier,
                    standard = StandardCheckpointInvocation(foreground, "user-a") { true },
                )
            }
            val callback = customerCallback.await()
            every { mockPurchases.appUserID } returns "user-b"
            callback.onReceived(customerInfoBefore)
            runCurrent()

            verify(exactly = 0) { paywallPresenter.present(any(), any()) }
            assertThat(run.await().failed).isTrue()
        }

    @Test
    fun `a standard checkpoint rechecks the user after waiting for a usable activity`() = runTest(dispatcher) {
        val identifier = StandardCheckpointIdentifier.APP_FOREGROUNDED
        val foreground = 1L
        val activityReady = CompletableDeferred<Boolean>()
        val paywallPresenter = mockk<PaywallPresenter>(relaxed = true)
        manager.paywallPresenter = paywallPresenter
        coEvery { mockPurchases.internalResolveStandardCheckpoint(identifier, foreground, any(), "user-a") } returns
            CheckpointResolution.MatchedOffering(offering(), checkpointRuleId = null, traceId = "trace-id")
        coEvery { mockPurchases.internalAwaitStandardCheckpointActivity(foreground) } coAnswers { activityReady.await() }

        val run = async {
            manager.runCheckpoint(
                mockPurchases, identifier,
                standard = StandardCheckpointInvocation(foreground, "user-a") { true },
            )
        }
        runCurrent()
        coVerify(exactly = 1) { mockPurchases.internalAwaitStandardCheckpointActivity(foreground) }
        every { mockPurchases.appUserID } returns "user-b"
        activityReady.complete(true)
        runCurrent()

        verify(exactly = 0) { paywallPresenter.present(any(), any()) }
        assertThat(run.await().failed).isTrue()
    }

    @Test
    fun `a resolution that throws is presented and the callback is not invoked`() = runTest(dispatcher) {
        val error = PurchasesError(PurchasesErrorCode.ConfigurationError, "Simulated.")
        coEvery { mockPurchases.internalResolveCheckpoint(any(), any(), any()) } throws PurchasesException(error)
        manager.errorPresenter = errorPresenter

        checkpoint()
        errorPresenter.complete()

        assertThat(results).isEmpty()
        assertThat(errorPresenter.errors).containsExactly(error)
        assertThat(errorPresenter.kinds).containsExactly(CheckpointFailureKind.FLOW_COULD_NOT_BE_SHOWN)
    }

    @Test
    fun `an invalid identifier is presented, the callback is not invoked, and nothing is resolved`() =
        runTest(dispatcher) {
            manager.errorPresenter = errorPresenter

            checkpoint(identifier = " bad😀")
            errorPresenter.complete()

            assertThat(results).isEmpty()
            assertThat(errorPresenter.kinds).containsExactly(CheckpointFailureKind.FLOW_COULD_NOT_BE_SHOWN)
            coVerify(exactly = 0) { mockPurchases.internalResolveCheckpoint(any(), any(), any()) }
        }

    @Test
    fun `a missing activity is presented and the callback is not invoked`() = runTest(dispatcher) {
        every { mockPurchases.currentActivity } returns null
        resolvesToWorkflow()
        manager.errorPresenter = errorPresenter

        checkpoint()
        errorPresenter.complete()

        assertThat(results).isEmpty()
        assertThat(errorPresenter.kinds).containsExactly(CheckpointFailureKind.FLOW_COULD_NOT_BE_SHOWN)
    }

    @Test
    fun `a workflow that fails to show is presented and the callback is not invoked`() = runTest(dispatcher) {
        every { mockPresenter.show(any()) } throws IllegalStateException("show failed")
        resolvesToWorkflow()
        manager.errorPresenter = errorPresenter

        checkpoint()
        errorPresenter.complete()

        assertThat(results).isEmpty()
        assertThat(errorPresenter.kinds).containsExactly(CheckpointFailureKind.FLOW_COULD_NOT_BE_SHOWN)
    }

    @Test
    fun `the SDK's own dialog shows customer-facing copy and the callback is not invoked once acknowledged`() =
        runTest(dispatcher) {
            val controller = Robolectric.buildActivity(Activity::class.java).setup()
            every { mockPurchases.currentActivity } returns controller.get()
            every { mockPurchases.preferredUILocaleOverride } returns null
            val messages = mutableListOf<String>()
            var acknowledge: (() -> Unit)? = null
            defaultErrorPresenterFactory = { purchases ->
                DefaultErrorPresenter(purchases) { activity, _, content, _, onAcknowledged ->
                    messages += content.message
                    acknowledge = onAcknowledged
                    View(activity)
                }
            }
            coEvery { mockPurchases.internalResolveCheckpoint(any(), any(), any()) } throws
                PurchasesException(PurchasesError(PurchasesErrorCode.ConfigurationError, "Simulated."))

            checkpoint()

            assertThat(messages)
                .containsExactly(controller.get().getString(R.string.revenuecatui_checkpoint_error_load))
            assertThat(ShadowDialog.getLatestDialog().isShowing).isTrue
            acknowledge!!()
            assertThat(ShadowDialog.getLatestDialog().isShowing).isFalse
            assertThat(results).isEmpty()
        }

    @Test
    fun `a purchase error followed by a close delivers an empty result`() = runTest(dispatcher) {
        resolvesToWorkflow()

        checkpoint()
        workflowListener().onPurchaseError(PurchasesError(PurchasesErrorCode.StoreProblemError, "boom"))
        finishPaywall(outcome = null)

        assertThat(results.obtained).containsExactly(emptySet<String>())
    }

    @Test
    fun `a workflow that fails to come back after a configuration change is presented and does not pass`() =
        runTest(dispatcher) {
            resolvesToWorkflow()
            manager.errorPresenter = errorPresenter

            checkpoint()
            manager.onPresentationFailed(
                presentedCallIds.last(),
                PurchasesError(PurchasesErrorCode.ConfigurationError, "Re-present failed."),
            )
            errorPresenter.complete()

            assertThat(results).isEmpty()
            assertThat(errorPresenter.kinds).containsExactly(CheckpointFailureKind.FLOW_ACTION_FAILED)
        }

    @Test
    fun `the SDK's own paywall that cannot load does not pass`() = runTest(dispatcher) {
        resolvesTo(CheckpointResolution.MatchedOffering(offering(), checkpointRuleId = null, traceId = "trace_id"))

        checkpoint()
        defaultPresenter!!.paywallOptions("") {}!!.dismissRequestWithExitOffering!!(
            null,
            PaywallResult.Error(PurchasesError(PurchasesErrorCode.ConfigurationError, "No packages available")),
            PaywallDismissReason.CLOSE,
        )
        defaultPresenter!!.onPresentationFinished("")

        assertThat(results).isEmpty()
        verify(exactly = 0) { mockPurchases.getCustomerInfo(CacheFetchPolicy.FETCH_CURRENT, any()) }
    }

    @Test
    fun `the SDK's own paywall that fails to come back after a configuration change is presented and does not pass`() =
        runTest(dispatcher) {
            resolvesTo(CheckpointResolution.MatchedOffering(offering(), checkpointRuleId = null, traceId = "trace_id"))
            manager.errorPresenter = errorPresenter

            checkpoint()
            defaultPresenter!!.onPresentationFailed(
                "",
                PurchasesError(PurchasesErrorCode.ConfigurationError, "Re-present failed."),
            )
            errorPresenter.complete()

            assertThat(results).isEmpty()
            assertThat(errorPresenter.kinds).containsExactly(CheckpointFailureKind.FLOW_ACTION_FAILED)
        }

    @Test
    fun `a presented workflow delivers the grants obtained during it`() = runTest(dispatcher) {
        customerInfoBeforeHasActive("plus")
        resolvesToWorkflow()

        checkpoint()
        assertThat(results).isEmpty()

        finishPaywall(CheckpointFlowOutcome.Purchased(customerInfoWithActive("plus", "pro"), mockk()))

        assertThat(results.obtained).containsExactly(setOf("pro"))
    }

    @Test
    fun `an offering checkpoint presents the fallback paywall and delivers what the user obtained`() =
        runTest(dispatcher) {
            resolvesTo(CheckpointResolution.MatchedOffering(offering(), checkpointRuleId = null, traceId = "trace_id"))
            every { mockPurchases.getCustomerInfo(CacheFetchPolicy.FETCH_CURRENT, any()) } answers {
                secondArg<ReceiveCustomerInfoCallback>().onReceived(customerInfoWithActive("pro"))
            }

            checkpoint()
            assertThat(results).isEmpty()

            defaultPresenter!!.onPresentationFinished("")

            assertThat(results.obtained).containsExactly(setOf("pro"))
        }

    @Test
    fun `a workflow restore that unlocks nothing does not pass the checkpoint on back`() = runTest(dispatcher) {
        customerInfoBeforeHasActive("plus")
        resolvesToWorkflow()

        checkpoint()
        workflowListener().onRestoreCompleted(customerInfoWithActive("plus"))
        finishPaywall(outcome = null, navigatedBack = true)

        assertThat(results).isEmpty()
    }

    @Test
    fun `a workflow restore that unlocks a presented entitlement passes the checkpoint on back`() =
        runTest(dispatcher) {
            customerInfoBeforeHasActive("plus")
            resolvesToWorkflow(product("monthly"))
            mappingGrants("monthly" to listOf("pro"))

            checkpoint()
            workflowListener().onRestoreCompleted(customerInfoWithActive("plus", "pro"))
            finishPaywall(outcome = null, navigatedBack = true)

            assertThat(results.obtained).containsExactly(setOf("pro"))
        }

    @Test
    fun `a workflow restore that unlocks an entitlement no presented product grants does not pass on back`() =
        runTest(dispatcher) {
            resolvesToWorkflow(product("monthly"))
            mappingGrants("monthly" to listOf("pro"))

            checkpoint()
            workflowListener().onRestoreCompleted(customerInfoWithActive("plus"))
            finishPaywall(outcome = null, navigatedBack = true)

            assertThat(results).isEmpty()
        }

    @Test
    fun `a dismissed paywall delivers an empty result`() = runTest(dispatcher) {
        resolvesToWorkflow()

        checkpoint()
        finishPaywall(CheckpointFlowOutcome.Dismissed)

        assertThat(results.obtained).containsExactly(emptySet<String>())
    }

    @Test
    fun `a paywall the user backed out of never invokes the callback and releases the slot`() = runTest(dispatcher) {
        resolvesToWorkflow()

        checkpoint()
        finishPaywall(outcome = null, navigatedBack = true)

        assertThat(results).isEmpty()

        checkpoint()

        assertThat(presentedCallIds).hasSize(2)
    }

    @Test
    fun `a purchase followed by backing out still invokes the callback with the grants`() = runTest(dispatcher) {
        resolvesToWorkflow()

        checkpoint()
        finishPaywall(CheckpointFlowOutcome.Purchased(customerInfoWithActive("pro"), mockk()), navigatedBack = true)

        assertThat(results.obtained).containsExactly(setOf("pro"))
    }

    @Test
    fun `a not-passed gate suppresses the callback despite a recorded purchase`() = runTest(dispatcher) {
        resolvesToWorkflow()
        checkpoint()
        val callId = presentedCallIds.last()
        manager.recordOutcome(callId, CheckpointFlowOutcome.Purchased(customerInfoWithActive("unrelated"), mockk()))

        manager.paywallOptions(callId) {}!!.checkpointGateContext!!
            .onOutcomeChanged(CheckpointGateOutcome.NOT_PASSED)
        finishPaywall(outcome = null, navigatedBack = true)

        assertThat(results).isEmpty()
    }

    @Test
    fun `a not-passed gate suppresses the callback on close despite a granting restore`() = runTest(dispatcher) {
        resolvesToWorkflow()
        checkpoint()
        workflowListener().onRestoreCompleted(customerInfoWithActive("unrelated"))

        manager.paywallOptions(presentedCallIds.last()) {}!!.checkpointGateContext!!
            .onOutcomeChanged(CheckpointGateOutcome.NOT_PASSED)
        finishPaywall(outcome = null)

        assertThat(results).isEmpty()
    }

    @Test
    fun `a failed presentation with a not-passed gate suppresses the callback despite a purchase`() =
        runTest(dispatcher) {
            resolvesToWorkflow()
            checkpoint()
            val callId = presentedCallIds.last()
            manager.recordOutcome(callId, CheckpointFlowOutcome.Purchased(customerInfoWithActive("unrelated"), mockk()))
            manager.paywallOptions(callId) {}!!.checkpointGateContext!!
                .onOutcomeChanged(CheckpointGateOutcome.NOT_PASSED)

            manager.onPresentationFailed(
                callId,
                PurchasesError(PurchasesErrorCode.ConfigurationError, "Re-present failed"),
            )

            assertThat(results).isEmpty()
        }

    @Test
    fun `a passed gate invokes the callback on back without a recorded outcome`() = runTest(dispatcher) {
        resolvesToWorkflow()
        checkpoint()

        manager.paywallOptions(presentedCallIds.last()) {}!!.checkpointGateContext!!
            .onOutcomeChanged(CheckpointGateOutcome.PASSED)
        finishPaywall(outcome = null, navigatedBack = true)

        assertThat(results.obtained).containsExactly(emptySet<String>())
    }

    @Test
    fun `a not-applicable gate invokes the callback with purchase grants on back`() = runTest(dispatcher) {
        resolvesToWorkflow()
        checkpoint()

        manager.paywallOptions(presentedCallIds.last()) {}!!.checkpointGateContext!!
            .onOutcomeChanged(CheckpointGateOutcome.NOT_APPLICABLE)
        finishPaywall(CheckpointFlowOutcome.Purchased(customerInfoWithActive("pro"), mockk()), navigatedBack = true)

        assertThat(results.obtained).containsExactly(setOf("pro"))
    }

    @Test
    fun `an app-owned presentation delivers the grants the SDK finds after syncing`() = runTest(dispatcher) {
        customerInfoBeforeHasActive("plus")
        every { mockPurchases.getCustomerInfo(CacheFetchPolicy.FETCH_CURRENT, any()) } answers {
            secondArg<ReceiveCustomerInfoCallback>().onReceived(customerInfoWithActive("plus", "pro"))
        }
        val completion = presentThroughRegisteredPresenter()

        checkpoint()
        assertThat(results).isEmpty()

        completion()!!.complete(PaywallPresenter.Completion.Result.Closed)

        assertThat(results.obtained).containsExactly(setOf("pro"))
    }

    @Test
    fun `an app-owned presentation the user backed out of never invokes the callback`() = runTest(dispatcher) {
        val completion = presentThroughRegisteredPresenter()

        checkpoint()
        completion()!!.complete(PaywallPresenter.Completion.Result.NavigatedBack)

        assertThat(results).isEmpty()
        verify(exactly = 0) { mockPurchases.getCustomerInfo(CacheFetchPolicy.FETCH_CURRENT, any()) }
    }

    @Test
    fun `customer information that cannot be read is presented and the callback is not invoked`() =
        runTest(dispatcher) {
            val error = PurchasesError(PurchasesErrorCode.NetworkError, "Simulated.")
            customerInfoReadFailsWith(error)
            resolvesToWorkflow()
            manager.errorPresenter = errorPresenter

            checkpoint()
            errorPresenter.complete()

            assertThat(results).isEmpty()
            assertThat(errorPresenter.errors).containsExactly(error)
            assertThat(errorPresenter.kinds).containsExactly(CheckpointFailureKind.FLOW_COULD_NOT_BE_SHOWN)
            verify(exactly = 0) { mockPresenter.show(any()) }
        }

    @Test
    fun `a purchase delivers the customer information it produced`() = runTest(dispatcher) {
        resolvesToWorkflow()
        val purchased = customerInfoWithActive("pro")

        checkpoint()
        finishPaywall(CheckpointFlowOutcome.Purchased(purchased, mockk()))

        assertThat(results.single().customer).isSameAs(purchased)
        verify(exactly = 0) { mockPurchases.getCustomerInfo(CacheFetchPolicy.CACHE_ONLY, any()) }
    }

    @Test
    fun `a granting restore delivers the customer information it produced`() = runTest(dispatcher) {
        resolvesToWorkflow(product("monthly"))
        mappingGrants("monthly" to listOf("pro"))
        val restored = customerInfoWithActive("pro")

        checkpoint()
        workflowListener().onRestoreCompleted(restored)
        finishPaywall(outcome = null)

        assertThat(results.single().customer).isSameAs(restored)
    }

    @Test
    fun `an app-owned presentation delivers the synced customer information`() = runTest(dispatcher) {
        val synced = customerInfoWithActive("pro")
        every { mockPurchases.getCustomerInfo(CacheFetchPolicy.FETCH_CURRENT, any()) } answers {
            secondArg<ReceiveCustomerInfoCallback>().onReceived(synced)
        }
        val completion = presentThroughRegisteredPresenter()

        checkpoint()
        completion()!!.complete(PaywallPresenter.Completion.Result.Closed)

        assertThat(results.single().customer).isSameAs(synced)
        verify(exactly = 0) { mockPurchases.getCustomerInfo(CacheFetchPolicy.CACHE_ONLY, any()) }
    }

    @Test
    fun `a dismissed paywall delivers the latest cached customer information`() = runTest(dispatcher) {
        resolvesToWorkflow()

        checkpoint()
        finishPaywall(CheckpointFlowOutcome.Dismissed)

        assertThat(results.single().customer).isSameAs(cachedCustomerInfo)
        verify(exactly = 1) { mockPurchases.getCustomerInfo(CacheFetchPolicy.CACHE_ONLY, any()) }
    }

    @Test
    fun `a web checkout delivers the latest cached customer information`() = runTest(dispatcher) {
        resolvesToWorkflow()

        checkpoint()
        workflowListener().onWebCheckoutOpened()
        finishPaywall(outcome = null)

        assertThat(results.single().customer).isSameAs(cachedCustomerInfo)
    }

    @Test
    fun `a sync failure delivers the latest cached customer information`() = runTest(dispatcher) {
        syncFails()
        val completion = presentThroughRegisteredPresenter()

        checkpoint()
        completion()!!.complete(PaywallPresenter.Completion.Result.Closed)

        assertThat(results.single().customer).isSameAs(cachedCustomerInfo)
    }

    @Test
    fun `the customer information read before the flow is delivered when the cache is gone afterwards`() =
        runTest(dispatcher) {
            noCachedCustomerInfo()
            resolvesToWorkflow()

            checkpoint()
            finishPaywall(CheckpointFlowOutcome.Dismissed)

            assertThat(results.single().customer).isSameAs(customerInfoBefore)
        }

    @Test
    fun `an offering checkpoint reports the product the paywall sold`() = runTest(dispatcher) {
        val monthly = product("monthly")
        resolvesTo(
            CheckpointResolution.MatchedOffering(offering(monthly), checkpointRuleId = null, traceId = "trace_id"),
        )
        every { mockPurchases.getCustomerInfo(CacheFetchPolicy.FETCH_CURRENT, any()) } answers {
            secondArg<ReceiveCustomerInfoCallback>().onReceived(customerInfoWithActive("pro").purchased("monthly"))
        }

        checkpoint()
        defaultPresenter!!.onPresentationFinished("")

        val result = results.single()
        assertThat(result.flow!!.obtainedProducts).containsExactly(ObtainedProduct(monthly))
        assertThat(result.obtainedProduct("monthly")!!.product).isSameAs(monthly)
        assertThat(result.didObtainProduct("monthly")).isTrue
        assertThat(result.didObtainEntitlement("pro")).isTrue
    }

    @Test
    fun `a presented workflow reports a product from any of its offerings and none from outside them`() =
        runTest(dispatcher) {
            val annual = product("annual")
            val boughtFrom = PresentedOfferingContext("workflow_offering")
            resolvesToWorkflow(annual)

            checkpoint()
            finishPaywall(
                CheckpointFlowOutcome.Purchased(
                    customerInfoWithActive().purchased("annual", "other"),
                    transaction("annual", presentedOfferingContext = boughtFrom),
                ),
            )

            val result = results.single()
            assertThat(result.flow!!.obtainedProducts).containsExactly(ObtainedProduct(annual))
            assertThat(result.obtainedProduct("annual")!!.product.presentedOfferingContext).isEqualTo(boughtFrom)
            assertThat(result.didObtainProduct("other")).isFalse
        }

    @Test
    fun `a restore that only brought back a presented product reports it on close`() = runTest(dispatcher) {
        val monthly = product("monthly")
        resolvesToWorkflow(monthly)
        cachedCustomerInfoHasActive().purchased("monthly")

        checkpoint()
        workflowListener().onRestoreCompleted(customerInfoWithActive().purchased("monthly"))
        finishPaywall(outcome = null)

        val result = results.single()
        assertThat(result.didObtainProduct("monthly")).isTrue
        assertThat(result.flow!!.obtainedEntitlements).isEmpty()
        assertThat(result.customer).isSameAs(cachedCustomerInfo)
    }

    @Test
    fun `a restore that only brought back a presented product is not enough to pass on back`() =
        runTest(dispatcher) {
            val monthly = product("monthly")
            resolvesToWorkflow(monthly)
            cachedCustomerInfoHasActive().purchased("monthly")

            checkpoint()
            workflowListener().onRestoreCompleted(customerInfoWithActive().purchased("monthly"))
            finishPaywall(outcome = null, navigatedBack = true)

            assertThat(results).isEmpty()
        }

    @Test
    fun `a result without a flow obtains no entitlement or product`() = runTest(dispatcher) {
        resolvesTo(NoAction(NoAction.Reason.NO_MATCH, traceId = "trace-id"))

        checkpoint()

        val result = results.single()
        assertThat(result.flow).isNull()
        assertThat(result.obtainedEntitlement("pro")).isNull()
        assertThat(result.didObtainEntitlement("pro")).isFalse
        assertThat(result.obtainedProduct("monthly")).isNull()
        assertThat(result.didObtainProduct("monthly")).isFalse
    }

    @Test
    fun `a no-action checkpoint delivers the customer information read before when the cache is gone`() =
        runTest(dispatcher) {
            noCachedCustomerInfo()
            resolvesTo(NoAction(NoAction.Reason.NO_MATCH, traceId = "trace-id"))

            checkpoint()

            assertThat(results).containsExactly(CheckpointResult(flow = null, customer = customerInfoBefore))
        }

    @Test
    fun `a paywall that ended in an error does not invoke the callback`() = runTest(dispatcher) {
        resolvesToWorkflow()

        checkpoint()
        finishPaywall(CheckpointFlowOutcome.Error(PurchasesError(PurchasesErrorCode.ConfigurationError, "boom")))

        assertThat(results).isEmpty()
    }

    @Test
    fun `a sync failure after an app-owned presentation presents the error and then passes with an empty result`() =
        runTest(dispatcher) {
            syncFails()
            val kinds = mutableListOf<CheckpointFailureKind>()
            var errorCompletion: ErrorPresenter.Completion? = null
            manager.errorPresenter = ErrorPresenter { params, completion ->
                kinds += params.kind
                errorCompletion = completion
            }
            val completion = presentThroughRegisteredPresenter()

            checkpoint()
            completion()!!.complete(PaywallPresenter.Completion.Result.Closed)

            assertThat(kinds).containsExactly(CheckpointFailureKind.FLOW_RESULT_SYNC_FAILED)
            assertThat(results).isEmpty()
            errorCompletion!!.complete()
            assertThat(results.obtained).containsExactly(emptySet<String>())
        }

    @Test
    fun `a sync failure the SDK's own dialog cannot show still passes with an empty result`() = runTest(dispatcher) {
        syncFails()
        every { mockPurchases.currentActivity } returns null
        val completion = presentThroughRegisteredPresenter()

        checkpoint()
        completion()!!.complete(PaywallPresenter.Completion.Result.Closed)

        assertThat(results.obtained).containsExactly(emptySet<String>())
    }

    private class RecordingErrorPresenter : ErrorPresenter {
        val errors = mutableListOf<PurchasesError>()
        val kinds = mutableListOf<CheckpointFailureKind>()
        private val completions = mutableListOf<ErrorPresenter.Completion>()

        override fun present(params: ErrorPresenter.Params, completion: ErrorPresenter.Completion) {
            errors += params.error
            kinds += params.kind
            completions += completion
        }

        fun complete() = completions.last().complete()
    }

    @Test
    fun `a presenter holding a single pending request sees overlapping failures one at a time`() =
        runTest(dispatcher) {
            syncFails()
            val presenter = SingleRequestErrorPresenter()
            manager.errorPresenter = presenter
            val completion = presentThroughRegisteredPresenter()

            checkpoint()
            completion()!!.complete(PaywallPresenter.Completion.Result.Closed)
            checkpoint()
            completion()!!.complete(PaywallPresenter.Completion.Result.Closed)

            assertThat(presenter.calls).isEqualTo(1)
            assertThat(results).isEmpty()

            presenter.finish()

            assertThat(results.obtained).containsExactly(emptySet<String>())
            assertThat(presenter.calls).isEqualTo(2)

            presenter.finish()

            assertThat(results.obtained).containsExactly(emptySet<String>(), emptySet<String>())
        }

    // The shape of the sample apps' presenters: a new request overwrites the pending one without completing it.
    private class SingleRequestErrorPresenter : ErrorPresenter {
        var calls = 0
        private var request: ErrorPresenter.Completion? = null

        override fun present(params: ErrorPresenter.Params, completion: ErrorPresenter.Completion) {
            calls++
            request = completion
        }

        fun finish() {
            val pending = request
            request = null
            pending?.complete()
        }
    }

    private fun syncFails() {
        every { mockPurchases.getCustomerInfo(CacheFetchPolicy.FETCH_CURRENT, any()) } answers {
            secondArg<ReceiveCustomerInfoCallback>()
                .onError(PurchasesError(PurchasesErrorCode.NetworkError, "Simulated."))
        }
    }

    private fun checkpoint(identifier: String = checkpointId) {
        manager.checkpoint(mockPurchases, identifier, null) { results += it }
    }

    private val List<CheckpointResult>.obtained: List<Set<String>?>
        get() = map { result -> result.flow?.obtainedEntitlements?.map { it.entitlementInfo.identifier }?.toSet() }

    // Registers a presenter for a matched offering and returns an accessor for the completion it was handed.
    private fun presentThroughRegisteredPresenter(offering: Offering = offering()): () -> PaywallPresenter.Completion? {
        var completion: PaywallPresenter.Completion? = null
        manager.paywallPresenter = PaywallPresenter { _, presentation ->
            completion = presentation
        }
        resolvesTo(CheckpointResolution.MatchedOffering(offering, checkpointRuleId = null, traceId = "trace_id"))
        return { completion }
    }

    // The paywall listener the workflow window would install, as the SDK's paywall reports through it.
    private fun workflowListener() = manager.paywallOptions(presentedCallIds.last()) {}!!.listener!!

    private fun resolvesTo(resolution: CheckpointResolution) {
        every { mockPresenter.displayedOffering } returns resolution.presentedOfferings.firstOrNull()
        coEvery { mockPurchases.internalResolveCheckpoint(any(), any(), any()) } returns resolution
    }

    private fun resolvesToWorkflow(vararg products: StoreProduct) {
        resolvesTo(CheckpointResolution.MatchedWorkflow(
            workflow("default"),
            mockk(),
            offerings(*products),
            checkpointRuleId = null,
            traceId = "trace-id",
            workflowBlobRef = null,
        ))
    }

    private fun customerInfoBeforeHasActive(vararg identifiers: String) {
        customerInfoBefore = customerInfoWithActive(*identifiers)
        every { mockPurchases.getCustomerInfo(CacheFetchPolicy.CACHED_OR_FETCHED, any()) } answers {
            secondArg<ReceiveCustomerInfoCallback>().onReceived(customerInfoBefore)
        }
    }

    private fun customerInfoReadFailsWith(error: PurchasesError) {
        every { mockPurchases.getCustomerInfo(CacheFetchPolicy.CACHED_OR_FETCHED, any()) } answers {
            secondArg<ReceiveCustomerInfoCallback>().onError(error)
        }
    }

    private fun cachedCustomerInfoHasActive(vararg identifiers: String): CustomerInfo {
        cachedCustomerInfo = customerInfoWithActive(*identifiers)
        every { mockPurchases.getCustomerInfo(CacheFetchPolicy.CACHE_ONLY, any()) } answers {
            secondArg<ReceiveCustomerInfoCallback>().onReceived(cachedCustomerInfo)
        }
        return cachedCustomerInfo
    }

    private fun noCachedCustomerInfo() {
        every { mockPurchases.getCustomerInfo(CacheFetchPolicy.CACHE_ONLY, any()) } answers {
            secondArg<ReceiveCustomerInfoCallback>()
                .onError(PurchasesError(PurchasesErrorCode.CustomerInfoError, "No cache."))
        }
    }

    private fun customerInfoWithActive(vararg identifiers: String): CustomerInfo {
        val active = identifiers.associateWith { id -> mockk<EntitlementInfo> { every { identifier } returns id } }
        return mockk {
            every { snapshotForCheckpointResult() } returns this
            every { entitlements.active } returns active
            every { getPurchaseDateForProductId(any()) } returns null
        }
    }

    private fun product(identifier: String): StoreProduct =
        TestStoreProduct(identifier, "name", "title", "description", Price("$1.99", 1_990_000, "USD"))

    private fun transaction(vararg productIds: String, presentedOfferingContext: PresentedOfferingContext?) =
        mockk<StoreTransaction> {
            every { this@mockk.productIds } returns productIds.toList()
            every { this@mockk.presentedOfferingContext } returns presentedOfferingContext
        }

    private fun offering(vararg products: StoreProduct): Offering = mockk {
        every { availablePackages } returns products.map { p -> mockk<Package> { every { product } returns p } }
    }

    private fun workflow(vararg offeringIds: String): PublishedWorkflow = PublishedWorkflow(
        id = "workflow",
        displayName = "Workflow",
        initialStepId = "step-0",
        steps = offeringIds.withIndex().associate { (index, offeringId) ->
            "step-$index" to WorkflowStep(
                id = "step-$index",
                type = "screen",
                screenId = "screen-$index",
                paramValues = mapOf("offering_identifier" to JsonPrimitive(offeringId)),
            )
        },
        screens = emptyMap(),
    )

    private fun offerings(vararg products: StoreProduct): Offerings = offeringsById("default" to offering(*products))

    private fun offeringsById(vararg entries: Pair<String, Offering>): Offerings {
        val byId = mapOf(*entries)
        return mockk {
            every { all } returns byId
            every { this@mockk[any()] } answers { byId[firstArg()] }
        }
    }

    private fun mappingGrants(vararg entries: Pair<String, List<String>>) {
        every { mockPurchases.internalProductEntitlementMapping() } returns ProductEntitlementMapping(
            entries.associate { (productId, entitlements) ->
                productId to ProductEntitlementMapping.Mapping(productId, null, entitlements)
            },
        )
    }

    private fun noMapping() {
        every { mockPurchases.internalProductEntitlementMapping() } returns null
    }

    private fun CustomerInfo.purchased(vararg identifiers: String, date: Date = Date(1_000)): CustomerInfo = apply {
        identifiers.forEach { identifier -> every { getPurchaseDateForProductId(identifier) } returns date }
    }

    // Mirrors what CheckpointWorkflowPresenter does for a workflow: record the outcome for the presented call, then
    // report the paywall as finished.
    private fun finishPaywall(outcome: CheckpointFlowOutcome?, navigatedBack: Boolean = false) {
        val callId = presentedCallIds.last()
        outcome?.let { manager.recordOutcome(callId, it) }
        manager.onPresentationFinished(callId, navigatedBack)
    }
}
