package com.revenuecat.purchases.ui.revenuecatui.checkpoints

import android.app.Activity
import com.revenuecat.purchases.CacheFetchPolicy
import com.revenuecat.purchases.CustomerInfo
import com.revenuecat.purchases.InternalRevenueCatAPI
import com.revenuecat.purchases.Offering
import com.revenuecat.purchases.Purchases
import com.revenuecat.purchases.PurchasesError
import com.revenuecat.purchases.PurchasesErrorCode
import com.revenuecat.purchases.PurchasesException
import com.revenuecat.purchases.checkpoints.CheckpointIdentifierValidator
import com.revenuecat.purchases.checkpoints.CheckpointResolution
import com.revenuecat.purchases.checkpoints.StandardCheckpointIdentifier
import com.revenuecat.purchases.interfaces.ReceiveCustomerInfoCallback
import com.revenuecat.purchases.models.StoreTransaction
import com.revenuecat.purchases.ui.revenuecatui.CustomVariableValue
import com.revenuecat.purchases.ui.revenuecatui.FlowEvent
import com.revenuecat.purchases.ui.revenuecatui.PaywallDismissReason
import com.revenuecat.purchases.ui.revenuecatui.PaywallErrorPresenter
import com.revenuecat.purchases.ui.revenuecatui.PaywallListener
import com.revenuecat.purchases.ui.revenuecatui.PaywallOptions
import com.revenuecat.purchases.ui.revenuecatui.activity.PaywallResult
import com.revenuecat.purchases.ui.revenuecatui.checkpoints.PresentationSlot.PendingCall
import com.revenuecat.purchases.ui.revenuecatui.helpers.Logger
import com.revenuecat.purchases.ui.revenuecatui.helpers.getOrElse
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.lang.ref.WeakReference
import java.util.Collections
import java.util.UUID

private class PaywallPresenterException(val original: PurchasesException) : PurchasesException(
    PurchasesError(PurchasesErrorCode.ConfigurationError, "Paywall presenter failed: ${original.error}"),
)

/**
 * Everything the manager's [CheckpointWorkflowPresenter] needs to build a workflow paywall, read in a single pass
 * so it can't observe a call that was taken between two accessors.
 */
internal class CheckpointPresentation(
    val workflow: CheckpointResolution.MatchedWorkflow,
    val checkpointIdentifier: String,
    val customVariables: Map<String, CustomVariableValue>,
    val errorPresenter: PaywallErrorPresenter?,
    val invocation: CheckpointsManager.Invocation?,
)

/**
 * The result of a checkpoint run.
 *
 * [traceId] is the trace allocated before evaluating the checkpoint, even if the run fails early.
 *
 * [flowOutcome] is the terminal outcome of the presented flow, or null if no flow appeared.
 * [backedOut] is true when:
 * - The workflow did not pass its gate.
 * - An ungated flow closed through back navigation without a purchase or restore.
 *   Back navigation includes system back and a navigate-back action on the first step.
 *
 * [failed] is true when the checkpoint could not be served before anything was on screen: the failure went to
 * the error presenter and the run is not reported as passed. [blockedByPresentedFlow] is true when the checkpoint
 * resolved to a flow that was not presented because another checkpoint flow was already on screen. That earlier
 * call is the one the app is waiting on, so a blocked run is not reported as passed either.
 *
 * [presentedOfferings] are the offerings the resolved flow could present, whether or not it was; what the user
 * obtained is read among their products.
 */
@Suppress("LongParameterList")
internal class CheckpointRun(
    val flowOutcome: CheckpointFlowOutcome?,
    val backedOut: Boolean,
    val traceId: String,
    val blockedByPresentedFlow: Boolean = false,
    val failed: Boolean = false,
    // Releases whatever the SDK still has on screen for this run; invoked once the app has been told.
    val finishPresentation: () -> Unit = {},
    // The customer's information read before anything was presented. Null only for a failed or blocked run,
    // which ends before that read or without one and is never delivered.
    val customerInfoBefore: CustomerInfo? = null,
    val presentedOfferings: List<Offering> = emptyList(),
) {

    fun withPresentedOfferings(offerings: List<Offering>): CheckpointRun = CheckpointRun(
        flowOutcome = flowOutcome,
        backedOut = backedOut,
        traceId = traceId,
        blockedByPresentedFlow = blockedByPresentedFlow,
        failed = failed,
        finishPresentation = finishPresentation,
        customerInfoBefore = customerInfoBefore,
        presentedOfferings = offerings,
    )
}

internal sealed interface StandardCheckpointTrigger {
    class Foreground(val token: Long) : StandardCheckpointTrigger
    class Dismissal(val timestampMillis: Long, val host: WeakReference<Activity>?) : StandardCheckpointTrigger
}

internal class StandardCheckpointInvocation private constructor(
    val trigger: StandardCheckpointTrigger,
    val appUserID: String,
    val selectPresentation: suspend () -> Boolean,
) {
    constructor(foregroundToken: Long, appUserID: String, select: suspend () -> Boolean) :
        this(StandardCheckpointTrigger.Foreground(foregroundToken), appUserID, select)

    constructor(trigger: DismissalTrigger, host: WeakReference<Activity>?, select: suspend () -> Boolean) :
        this(StandardCheckpointTrigger.Dismissal(trigger.timestampMillis, host), trigger.appUserID, select)

    fun withPresentationSelection(select: suspend () -> Boolean): StandardCheckpointInvocation =
        StandardCheckpointInvocation(trigger, appUserID, select)
}

/**
 * Runs a checkpoint hit end to end: asks the core module what the checkpoint resolves to, and presents the
 * resolved flow: a workflow through a [CheckpointWorkflowPresenter] this manager hosts, an offering through a
 * [PaywallPresenter], the app's or the SDK's own [DefaultPaywallPresenter], an ad through the registered
 * [AdPresenter]. The errors of a flow the SDK presents
 * go to an [ErrorPresenter], the app's or the SDK's own [DefaultErrorPresenter]. Owns the checkpoint policy: how
 * outcomes supersede each other and how a finished or failed presentation resolves the suspended [runCheckpoint]
 * call. The pending call itself, and the one-presentation-at-a-time rule, live in [PresentationSlot]; runs that
 * present nothing never claim that slot.
 *
 * There is one instance per [Purchases] instance, held in its `internalCpManagerSlot` and reached through
 * [checkpointsManager], so a reconfigured SDK starts with a free presentation slot. A workflow that is already
 * on screen keeps reporting to the manager that presented it, exactly once, even if the SDK is reconfigured
 * underneath it.
 */
@Suppress("TooManyFunctions", "LargeClass")
internal class CheckpointsManager(
    // Owns the coroutines behind the callback-based gate API, so an un-awaited checkpoint lives and dies with
    // the Purchases instance holding this manager rather than with any caller scope. The plain main dispatcher,
    // not the immediate one: the error presentation queue relies on launch posting, so a presenter is never asked
    // to present again from inside its own completion.
    private val scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Main),
    private val presenterFactory: (
        callId: String,
        manager: CheckpointsManager,
        presentationMode: FlowPresentationMode,
    ) -> CheckpointWorkflowPresenter = { callId, manager, mode -> CheckpointWorkflowPresenter(callId, manager, mode) },
    private val defaultPresenterFactory: (Purchases, ErrorPresenter) -> DefaultPaywallPresenter =
        { purchases, errorPresenter -> DefaultPaywallPresenter(purchases, errorPresenter) },
    private val defaultErrorPresenterFactory: (Purchases) -> DefaultErrorPresenter = { DefaultErrorPresenter(it) },
) : CheckpointPresentationHost {

    @get:Synchronized
    @set:Synchronized
    var paywallPresenter: PaywallPresenter? = null

    @get:Synchronized
    @set:Synchronized
    var errorPresenter: ErrorPresenter? = null

    @get:Synchronized
    @set:Synchronized
    var adPresenter: AdPresenter? = null

    @Volatile internal var standardCheckpointCoordinator: StandardCheckpointCoordinator? = null

    private val slot = PresentationSlot()

    // Main-thread only. A hit can suspend while another flow displays and releases its slot.
    private var presentationGeneration = 0L
    private val checkpointListeners = mutableListOf<CheckpointListener>()

    fun addCheckpointListener(listener: CheckpointListener) = synchronized(checkpointListeners) {
        if (checkpointListeners.none { it === listener }) checkpointListeners.add(listener)
        Unit
    }

    fun removeCheckpointListener(listener: CheckpointListener) = synchronized(checkpointListeners) {
        checkpointListeners.removeAll { it === listener }
        Unit
    }

    private fun listenersFor(local: CheckpointListener?): List<CheckpointListener> {
        val listeners = synchronized(checkpointListeners) { checkpointListeners.toList() }.toMutableList()
        if (local != null && listeners.none { it === local }) listeners.add(local)
        return listeners
    }

    private fun dispatch(local: CheckpointListener?, callback: (CheckpointListener) -> Unit) =
        dispatch(listenersFor(local), callback)

    private fun dispatch(listeners: List<CheckpointListener>, callback: (CheckpointListener) -> Unit) {
        listeners.forEach { listener ->
            runCatching { callback(listener) }
                .onFailure { Logger.e("CheckpointListener threw: $it") }
        }
    }

    internal inner class Invocation(var listener: CheckpointListener?) {
        lateinit var context: CheckpointContext
        var lastError: PurchasesError? = null
        var active = true

        fun error(error: PurchasesError, kind: CheckpointFailureKind, exception: PurchasesException? = null) {
            if (!active) return
            lastError = error
            dispatch(listener) {
                it.onCheckpointError(
                    CheckpointListenerEvent.CheckpointError(context, exception ?: PurchasesException(error), kind),
                )
            }
        }

        fun terminalError(error: PurchasesError, kind: CheckpointFailureKind) {
            if (lastError !== error) error(error, kind)
        }
    }
    private val errorPresentationQueue = ErrorPresentationQueue(scope)

    private fun blockedByPresentedFlow(traceId: String) =
        CheckpointRun(flowOutcome = null, backedOut = false, traceId = traceId, blockedByPresentedFlow = true)

    /**
     * The app's error presenter for a call, or null when the SDK's own should be used. Checked in order, first
     * non-null wins: per-call errorPresenter, a presenter built from the per-call errorDialogFactory, then the
     * registered errorPresenter. Matches iOS.
     */
    @OptIn(InternalRevenueCatAPI::class)
    private fun appErrorPresenter(
        purchases: Purchases,
        params: CheckpointParams?,
        sdkErrorPresenter: () -> ErrorPresenter,
    ): ErrorPresenter? {
        val factoryPresenter = params?.errorDialogFactory?.asErrorPresenter(scope) { dialog ->
            if (dialog != null) {
                DefaultErrorPresenter(purchases) { activity, resources, _, onAcknowledged ->
                    DefaultErrorPresenter.errorDialogContent(
                        activity,
                        resources,
                        dialog.message,
                        onAcknowledged,
                        dialog.buttonTitle,
                    )
                }
            } else {
                sdkErrorPresenter()
            }
        }
        return params?.errorPresenter ?: factoryPresenter ?: errorPresenter
    }

    suspend fun runCheckpoint(
        purchases: Purchases,
        identifier: String,
        params: CheckpointParams?,
        invocation: Invocation = Invocation(null),
    ): CheckpointRun = runCheckpoint(purchases, identifier, params, invocation, null, null)

    suspend fun runCheckpoint(
        purchases: Purchases,
        identifier: StandardCheckpointIdentifier,
        standard: StandardCheckpointInvocation,
    ): CheckpointRun = runCheckpoint(
        purchases,
        identifier.value,
        null,
        invocation = null,
        standard,
        identifier,
    )

    /**
     * Runs a checkpoint hit: resolves the checkpoint and presents whatever it resolved to, suspending until the
     * presented flow finishes. Never throws: a failure to resolve or present is logged, handed to the error
     * presenter, and comes back as a failed run once the app's error UI is done. Completion is reported by
     * [checkpoint].
     *
     * The customer's information is read once resolved and before anything is presented: cached when warm,
     * fetched otherwise, so a run that goes on always has one to deliver. A read that fails is served like a
     * resolution that fails. It comes after resolving so the checkpoint hit is tracked either way, and so the
     * resolver's own read has already warmed the cache for a configured checkpoint.
     */
    @Suppress("LongMethod", "CyclomaticComplexMethod", "LongParameterList")
    private suspend fun runCheckpoint(
        purchases: Purchases,
        identifier: String,
        params: CheckpointParams?,
        invocation: Invocation?,
        standard: StandardCheckpointInvocation?,
        standardIdentifier: StandardCheckpointIdentifier?,
    ): CheckpointRun = withContext(Dispatchers.Main) {
        val traceId = UUID.randomUUID().toString()
        if (standard != null && standard.appUserID != purchases.appUserID) {
            return@withContext CheckpointRun(null, backedOut = false, traceId = traceId, failed = true)
        }
        val customVariables = (params ?: CheckpointParams {}).customVariables
        if (invocation != null) {
            val context = CheckpointContext(identifier, traceId, Collections.unmodifiableMap(HashMap(customVariables)))
            invocation.context = context
            dispatch(invocation.listener) { it.onCheckpointHit(CheckpointListenerEvent.CheckpointHit(context)) }
        }
        val presenter = params?.paywallPresenter ?: paywallPresenter
        // Resolved lazily: an app paywall presenter owns its own errors and may never need one. Whichever presenter
        // it is, the queue hands it one error at a time, and the SDK's own stands in for an app presenter that throws.
        val sdkErrorPresenter = { defaultErrorPresenterFactory(purchases) }
        val appErrorPresenter = appErrorPresenter(purchases, params, sdkErrorPresenter)
        val queuedErrorPresenter = {
            errorPresentationQueue.serialized(appErrorPresenter?.withFallback(sdkErrorPresenter) ?: sdkErrorPresenter())
        }
        val errorPresenter = {
            val delegate = queuedErrorPresenter()
            ErrorPresenter { errorParams, completion ->
                invocation?.error(errorParams.error, errorParams.kind)
                delegate.present(errorParams, completion)
            }
        }
        val presentationMode = resolvePresentationMode(params?.presentationMode)
        val checkpointId = standardIdentifier?.value ?: CheckpointIdentifierValidator.normalize(identifier)
        if (standardIdentifier == null && !CheckpointIdentifierValidator.isValid(checkpointId)) {
            val message = CheckpointIdentifierValidator.invalidIdentifierLogMessage(identifier)
            Logger.e(message)
            return@withContext presentFailure(
                errorPresenter(),
                identifier,
                customVariables,
                PurchasesError(PurchasesErrorCode.ConfigurationError, message),
                traceId,
            )
        }
        suspend fun presentFailure(error: PurchasesError, presenter: ErrorPresenter = errorPresenter()): CheckpointRun =
            if (standard == null) {
                presentFailure(presenter, checkpointId, customVariables, error, traceId)
            } else {
                CheckpointRun(null, backedOut = false, traceId = traceId, failed = true)
            }
        val generationBeforeResolution = presentationGeneration
        val appUserID = purchases.appUserID
        // The run ends without a callback, an error, a listener event or a presentation: a login or logout is not
        // a failure.
        val droppedForUserChange = {
            Logger.d("Checkpoint '$checkpointId' was dropped because the App User ID changed while it was resolving.")
            CheckpointRun(flowOutcome = null, backedOut = false, traceId = traceId, failed = true)
        }
        val resolution = try {
            purchases.resolveCheckpointForInvocation(
                checkpointId,
                customVariables,
                traceId,
                standard,
                standardIdentifier,
            )
        } catch (e: PurchasesException) {
            Logger.e("Checkpoint '$checkpointId' could not be resolved: ${e.error}")
            invocation?.error(e.error, CheckpointFailureKind.FLOW_COULD_NOT_BE_SHOWN, e)
            return@withContext presentFailure(e.error, queuedErrorPresenter())
        }
        if (appUserID != purchases.appUserID) return@withContext droppedForUserChange()
        if (resolution == null) return@withContext CheckpointRun(null, backedOut = false, traceId = traceId)
        val outcome = when (resolution) {
            is CheckpointResolution.MatchedOffering ->
                CheckpointListenerEvent.CheckpointResolved.Outcome.MATCHED_OFFERING
            is CheckpointResolution.MatchedWorkflow -> CheckpointListenerEvent.CheckpointResolved.Outcome.MATCHED_FLOW
            is CheckpointResolution.MatchedAd -> CheckpointListenerEvent.CheckpointResolved.Outcome.MATCHED_AD
            is CheckpointResolution.NoAction -> when (resolution.reason) {
                CheckpointResolution.NoAction.Reason.NO_MATCH ->
                    CheckpointListenerEvent.CheckpointResolved.Outcome.NO_MATCH
                CheckpointResolution.NoAction.Reason.UNKNOWN_CHECKPOINT ->
                    CheckpointListenerEvent.CheckpointResolved.Outcome.UNKNOWN_CHECKPOINT
                CheckpointResolution.NoAction.Reason.CONFIGURATION_UNAVAILABLE -> null
            }
        }
        if (invocation != null && outcome != null) {
            dispatch(invocation.listener) {
                it.onCheckpointResolved(CheckpointListenerEvent.CheckpointResolved(invocation.context, outcome))
            }
        }
        if (standard != null &&
            (resolution is CheckpointResolution.NoAction || !standard.selectPresentation())
        ) {
            return@withContext CheckpointRun(null, backedOut = false, traceId = traceId)
        }
        val customerInfoBefore = purchases.customerInfo(CacheFetchPolicy.CACHED_OR_FETCHED).getOrElse { error ->
            Logger.e("Checkpoint '$checkpointId': the customer's information could not be read: $error")
            return@withContext presentFailure(error)
        }
        if (!purchases.awaitCheckpointPresentation(standard)) {
            return@withContext CheckpointRun(null, backedOut = false, traceId = traceId, failed = true)
        }
        if (appUserID != purchases.appUserID) return@withContext droppedForUserChange()
        if (resolution !is CheckpointResolution.NoAction && generationBeforeResolution != presentationGeneration) {
            return@withContext blockedByPresentedFlow(traceId).withPresentedOfferings(resolution.presentedOfferings)
        }
        val run = try {
            when (resolution) {
                is CheckpointResolution.MatchedOffering -> presentOffering(
                    purchases,
                    resolution,
                    PaywallPresenter.Params(resolution.offering, checkpointId, customVariables, presentationMode),
                    presenter ?: defaultPresenterFactory(purchases, errorPresenter()),
                    errorPresenter,
                    customerInfoBefore,
                    resolution.traceId,
                    invocation,
                )
                is CheckpointResolution.MatchedWorkflow -> present(
                    purchases,
                    checkpointId,
                    resolution,
                    customVariables,
                    errorPresenter(),
                    presentationMode,
                    customerInfoBefore,
                    invocation,
                )
                is CheckpointResolution.MatchedAd -> presentAd(
                    AdPresenter.Params(
                        checkpointIdentifier = checkpointId,
                        adIdentifier = resolution.adIdentifier,
                        mediator = resolution.mediator,
                        adFormat = resolution.adFormat,
                        rewardVerificationEnabled = resolution.rewardVerificationEnabled,
                    ),
                    customVariables,
                    errorPresenter,
                    customerInfoBefore,
                    resolution.traceId,
                )
                is CheckpointResolution.NoAction -> when (resolution.reason) {
                    CheckpointResolution.NoAction.Reason.CONFIGURATION_UNAVAILABLE -> {
                        val message = "The configuration needed to serve checkpoint '$checkpointId' could not be read."
                        Logger.e(message)
                        presentFailure(PurchasesError(PurchasesErrorCode.ConfigurationError, message))
                    }
                    else -> CheckpointRun(
                        flowOutcome = null,
                        backedOut = false,
                        traceId = resolution.traceId,
                        customerInfoBefore = customerInfoBefore,
                    )
                }
            }
        } catch (e: PurchasesException) {
            // Already logged by presentationError.
            val listenerException = (e as? PaywallPresenterException)?.original ?: e
            invocation?.error(listenerException.error, CheckpointFailureKind.FLOW_COULD_NOT_BE_SHOWN, listenerException)
            presentFailure(e.error, queuedErrorPresenter())
        }
        run.withPresentedOfferings(resolution.presentedOfferings)
    }

    // The user is where they were before the checkpoint and stays there whatever the app's error UI does, so
    // the run only waits for that UI to be done.
    private suspend fun presentFailure(
        errorPresenter: ErrorPresenter,
        identifier: String,
        customVariables: Map<String, CustomVariableValue>,
        error: PurchasesError,
        traceId: String,
    ): CheckpointRun {
        val done = CompletableDeferred<Unit>()
        errorPresenter.presentOnce(
            ErrorPresenter.Params(
                error,
                identifier,
                customVariables,
                CheckpointFailureKind.FLOW_COULD_NOT_BE_SHOWN,
            ),
        ) { done.complete(Unit) }
        done.await()
        return CheckpointRun(flowOutcome = null, backedOut = false, traceId = traceId, failed = true)
    }

    /**
     * The checkpoint API: runs the checkpoint and invokes [callback] with what the user obtained and the customer's
     * information after the flow, at most once and on the main thread. The callback is skipped when the checkpoint
     * could not be served or its flow ended in an error, when the user backed out of the presented flow, and when
     * the checkpoint resolved to a flow while another checkpoint flow was already on screen. Never throws.
     */
    fun checkpoint(
        purchases: Purchases,
        identifier: String,
        params: CheckpointParams?,
        callback: CheckpointPassedCallback,
    ) = checkpoint(purchases, identifier, params, null, callback)

    fun checkpoint(
        purchases: Purchases,
        identifier: String,
        params: CheckpointParams?,
        listener: CheckpointListener?,
        callback: CheckpointPassedCallback,
    ) = checkpoint(purchases, identifier, params, listener, callback) { }

    @OptIn(InternalRevenueCatAPI::class)
    @Suppress("LongParameterList")
    internal fun checkpoint(
        purchases: Purchases,
        identifier: String,
        params: CheckpointParams?,
        listener: CheckpointListener?,
        callback: CheckpointPassedCallback,
        onInvocationEnd: () -> Unit,
    ) {
        val invocation = Invocation(listener)
        val job = scope.launch {
            val run = runCheckpoint(purchases, identifier, params, invocation)
            try {
                val customerInfoBefore = run.customerInfoBefore
                when {
                    run.blockedByPresentedFlow -> Logger.w(
                        "Checkpoint '$identifier': another checkpoint flow is already being presented, so this " +
                            "call is ignored and its callback is not invoked.",
                    )
                    run.failed || run.flowOutcome is CheckpointFlowOutcome.Error -> {
                        (run.flowOutcome as? CheckpointFlowOutcome.Error)?.let {
                            invocation.terminalError(it.error, CheckpointFailureKind.FLOW_ACTION_FAILED)
                        }
                        Logger.d("Checkpoint '$identifier': it could not be served, so the callback is not invoked.")
                    }
                    run.backedOut ->
                        Logger.d("Checkpoint '$identifier': the user backed out, so the callback is not invoked.")
                    // Unreachable: every run that gets here was built with one. Logged rather than thrown so a
                    // slip never takes the main thread down.
                    customerInfoBefore == null -> Logger.e(
                        "Checkpoint '$identifier': passed without the customer's information, so the callback is " +
                            "not invoked.",
                    )
                    else -> {
                        val customer = run.customerInfoAfter(purchases, customerInfoBefore)
                        val listeners = listenersFor(invocation.listener)
                        val result = CheckpointResult(
                            flow = run.toResult(customerInfoBefore, customer),
                            customer = if (listeners.isEmpty()) customer else customer.snapshotForCheckpointResult(),
                        )
                        dispatch(listeners) {
                            it.onCheckpointCompleted(
                                CheckpointListenerEvent.CheckpointCompleted(invocation.context, result),
                            )
                        }
                        callback.onCheckpointPassed(result)
                    }
                }
            } finally {
                run.finishPresentation()
            }
        }
        job.invokeOnCompletion {
            invocation.active = false
            invocation.listener = null
            onInvocationEnd()
        }
    }

    // Null for a call whose flow a PaywallPresenter shows: that UI is not the manager's.
    fun presentation(callId: String): CheckpointPresentation? =
        slot.with(callId) { it.presentation }

    // Direct dismissals (a completed purchase, or a restore that leaves a complete entitlement set for a product on
    // the currently displayed paywall active, including an entitlement not held when the flow opened) carry no reason
    // and count as a close; everything else reports one, and a paywall that could not load carries the error as its
    // result when its error UI is done. The exit offering, if any, is not presented for checkpoints.
    override fun paywallOptions(callId: String, dismiss: (navigatedBack: Boolean) -> Unit): PaywallOptions? =
        presentation(callId)?.let { presentation ->
            PaywallOptions.Builder(dismissRequest = { dismiss(false) })
                .setDismissRequestWithExitOffering { _, result, reason ->
                    (result as? PaywallResult.Error)?.let {
                        recordOutcome(callId, CheckpointFlowOutcome.Error(it.error))
                    }
                    dismiss(reason == PaywallDismissReason.NAVIGATED_BACK)
                }
                // Use the listener's decision so a mapping refresh cannot disagree with the recorded outcome.
                .setShouldDisplayBlock {
                    slot.with(callId) { it.outcome.isObtained } != true
                }
                .setErrorPresenter(presentation.errorPresenter)
                .setCustomVariables(presentation.customVariables)
                .setCheckpointGateContext(
                    CheckpointGateContext { outcome ->
                        slot.with(callId) { it.gateOutcome = outcome }
                    },
                )
                .setAfterFlowDismissal { work -> slot.with(callId) { it.afterDismissal = work } }
                .setListener(OutcomeListener(callId))
                .injectedWorkflow(
                    presentation.workflow.workflow,
                    presentation.workflow.offerings,
                    presentation.workflow.uiConfig,
                    presentation.workflow.traceId,
                    presentation.workflow.workflowBlobRef,
                    presentation.checkpointIdentifier,
                )
                .build()
        }

    @Suppress("ReturnCount")
    private fun forwardFlowEvent(invocation: Invocation, event: FlowEvent) {
        if (!invocation.active) return
        val sourceType = event.getProperty(FlowEvent.Keys.EVENT_TYPE) ?: return
        if (sourceType == FlowEvent.EventTypes.PAYWALL_IMPRESSION) return
        val timestamp = event.getProperty(FlowEvent.Keys.TIMESTAMP) ?: return
        val type = if (sourceType == FlowEvent.EventTypes.PAYWALL_CLOSE) {
            CheckpointListenerEvent.FlowEvent.EventType.FLOW_CLOSED
        } else {
            CheckpointListenerEvent.FlowEvent.EventType(sourceType)
        }
        val scope = when (sourceType) {
            FlowEvent.EventTypes.PAYWALL_CLOSE -> CheckpointListenerEvent.FlowEvent.Scope.PAYWALL
            FlowEvent.EventTypes.FLOW_STEP_STARTED,
            FlowEvent.EventTypes.FLOW_STEP_COMPLETED,
            FlowEvent.EventTypes.FLOW_CLOSE,
            -> CheckpointListenerEvent.FlowEvent.Scope.FLOW
            FlowEvent.EventTypes.FLOW_COMPONENT_INTERACTED ->
                if (event.getProperty(FlowEvent.Keys.FLOW_ID) != null) {
                    CheckpointListenerEvent.FlowEvent.Scope.FLOW
                } else {
                    CheckpointListenerEvent.FlowEvent.Scope.PAYWALL
                }
            else -> null
        }
        val payload = CheckpointListenerEvent.FlowEvent(
            checkpoint = invocation.context,
            type = type,
            timestampMillis = timestamp,
            flowIdentifier = event.getProperty(FlowEvent.Keys.FLOW_ID),
            stepIdentifier = event.getProperty(FlowEvent.Keys.STEP_ID),
            stepType = event.getProperty(FlowEvent.Keys.STEP_TYPE),
            source = event,
            scope = scope,
        )
        dispatch(invocation.listener) { it.onFlowEvent(payload) }
    }

    private inner class OutcomeListener(private val callId: String) : PaywallListener {
        @Suppress("ReturnCount")
        override fun onFlowEvent(event: FlowEvent) {
            val presentation = presentation(callId) ?: return
            if (event.countsAsCheckpointPresentation()) confirmPresentation(callId, presentation.workflow)
            val invocation = presentation.invocation ?: return
            forwardFlowEvent(invocation, event)
        }

        override fun onPurchaseCompleted(customerInfo: CustomerInfo, storeTransaction: StoreTransaction) {
            recordOutcome(callId, CheckpointFlowOutcome.Purchased(customerInfo, storeTransaction))
        }

        // A restore is an outcome only when a complete entitlement set for one product on the currently displayed
        // paywall is active and at least one entitlement in that set is newly active since the flow opened. Otherwise,
        // how the user then leaves decides. A gone call has no outcome, and recording into it would be a no-op anyway.
        override fun onRestoreCompleted(customerInfo: CustomerInfo) {
            val granted = slot.with(callId) {
                customerInfo.grantsPresentedEntitlement(it.activeEntitlementsBefore, it.presentedEntitlements())
            } == true
            if (granted) {
                recordOutcome(callId, CheckpointFlowOutcome.Restored(customerInfo))
            }
        }

        // A failed purchase or restore is not observed: the paywall stays up and how the user leaves decides.
        override fun onWebCheckoutOpened() {
            recordOutcome(callId, CheckpointFlowOutcome.WebCheckoutOpened)
        }
    }

    // A purchase or granting restore is what the user went through for, so a later error, web checkout or
    // dismissal must not erase it. A later purchase or restore still replaces it with newer CustomerInfo.
    fun recordOutcome(callId: String, outcome: CheckpointFlowOutcome) {
        slot.with(callId) {
            if (!it.outcome.isObtained || outcome.isObtained) {
                it.outcome = outcome
            }
        }
    }

    override fun onPresentationFinished(
        callId: String,
        navigatedBack: Boolean,
        finishPresentation: () -> Unit,
    ) {
        val finished = slot.take(callId) ?: run {
            finishPresentation()
            return
        }
        val recorded = finished.outcome
        finished.flowFinished.complete(
            CheckpointRun(
                recorded ?: CheckpointFlowOutcome.Dismissed,
                backedOut = when (finished.gateOutcome) {
                    CheckpointGateOutcome.NOT_PASSED -> true
                    CheckpointGateOutcome.PASSED -> false
                    CheckpointGateOutcome.NOT_APPLICABLE -> navigatedBack && !recorded.isObtained
                },
                traceId = finished.traceId,
                finishPresentation = finished.finishWithDismissal(finishPresentation),
                customerInfoBefore = finished.customerInfoBefore,
            ),
        )
    }

    // Keep the recorded purchase or restore outcome if the presentation fails after activity recreation.
    // Do not invoke the checkpoint callback if the gate did not pass.
    override fun onPresentationFailed(callId: String, error: PurchasesError) {
        val failed = slot.take(callId) ?: return
        val gateNotPassed = failed.gateOutcome == CheckpointGateOutcome.NOT_PASSED
        val obtained = failed.outcome.takeIf { it.isObtained }
        if (obtained != null) {
            failed.flowFinished.complete(
                CheckpointRun(
                    obtained,
                    backedOut = gateNotPassed,
                    traceId = failed.traceId,
                    customerInfoBefore = failed.customerInfoBefore,
                ),
            )
            return
        }
        val complete = {
            failed.flowFinished.complete(
                CheckpointRun(
                    CheckpointFlowOutcome.Error(error),
                    backedOut = gateNotPassed,
                    traceId = failed.traceId,
                    customerInfoBefore = failed.customerInfoBefore,
                ),
            )
            Unit
        }
        failed.presentation?.errorPresenter
            ?.presentOnce(error, CheckpointFailureKind.FLOW_ACTION_FAILED, complete)
            ?: complete()
    }

    /**
     * Presents a matched offering, described by [params] (resolved presentation mode included), through
     * [presenter]: the call's own, else the registered [paywallPresenter], else the SDK's own
     * [DefaultPaywallPresenter]. Either way the presentation claims the same one-presentation-at-a-time slot as
     * workflows and resolves through its completion's first report, after the SDK has synced the store purchases
     * made during it. A sync that fails is handed to [errorPresenter]: that step is the SDK's, whoever presented.
     */
    @Suppress("LongParameterList")
    private suspend fun presentOffering(
        purchases: Purchases,
        resolution: CheckpointResolution.MatchedOffering,
        params: PaywallPresenter.Params,
        presenter: PaywallPresenter,
        errorPresenter: () -> ErrorPresenter,
        customerInfoBefore: CustomerInfo,
        traceId: String,
        invocation: Invocation?,
    ): CheckpointRun {
        val call = PendingCall(
            callId = UUID.randomUUID().toString(),
            traceId = traceId,
            caller = currentCoroutineContext().job,
            presentation = null,
            activeEntitlementsBefore = customerInfoBefore.activeEntitlementIds,
            presentedEntitlements = { emptySet() },
            customerInfoBefore = customerInfoBefore,
            flowFinished = CompletableDeferred(),
        )
        if (!slot.claim(call)) return blockedByPresentedFlow(call.traceId)
        // The SDK's paywall counts on its impression. An app presenter counts on handoff: its UI is not observable.
        if (presenter is DefaultPaywallPresenter) {
            presenter.onFlowEvent = { event ->
                if (event.countsAsCheckpointPresentation()) confirmPresentation(call.callId, resolution)
                if (invocation != null && slot.with(call.callId) { true } == true) forwardFlowEvent(invocation, event)
            }
        } else {
            confirmPresentation(call.callId, resolution)
        }
        try {
            presenter.present(
                params,
                PresenterCompletion(call.callId, purchases, params, errorPresenter),
            )
            return call.flowFinished.await()
        } catch (e: CancellationException) {
            abandon(call.callId)
            throw e
        } catch (e: PurchasesException) {
            abandon(call.callId)
            val failure = PaywallPresenterException(e)
            Logger.e(failure.error.toString())
            throw failure
        } catch (@Suppress("TooGenericExceptionCaught") e: Exception) {
            abandon(call.callId)
            presentationError(PurchasesErrorCode.ConfigurationError, "Paywall presenter failed: $e")
        }
    }

    // Routes an app-owned presentation's report back to its pending call. slot.take() removes the call, so only the
    // first report wins and the one-presentation slot is released with it, before the sync that follows a
    // continued or closed report: the app's UI is already gone, so a new checkpoint may present meanwhile.
    private inner class PresenterCompletion(
        private val callId: String,
        private val purchases: Purchases,
        private val params: PaywallPresenter.Params,
        private val errorPresenter: () -> ErrorPresenter,
    ) : PaywallPresenter.Completion {

        override fun complete(result: PaywallPresenter.Completion.Result) {
            when (result) {
                PaywallPresenter.Completion.Result.Continued,
                PaywallPresenter.Completion.Result.Closed,
                -> finished()
                PaywallPresenter.Completion.Result.NavigatedBack -> navigatedBack()
                is PaywallPresenter.Completion.Result.Failed -> failed(result.error)
                // The hierarchy is closed but not sealed; a result this code doesn't know is the safest thing it
                // can be: the user left without purchasing and passes the checkpoint.
                else -> {
                    Logger.e("Unknown paywall presenter result '$result'; treating it as closed.")
                    finished()
                }
            }
        }

        private fun navigatedBack() {
            slot.take(callId)?.let { call ->
                call.flowFinished.complete(
                    CheckpointRun(
                        CheckpointFlowOutcome.Dismissed,
                        backedOut = true,
                        traceId = call.traceId,
                        customerInfoBefore = call.customerInfoBefore,
                    ),
                )
            }
        }

        // The SDK's own paywall already presented the error; nothing to sync, the checkpoint is not passed.
        private fun failed(error: PurchasesError) {
            slot.take(callId)?.let { call ->
                call.flowFinished.complete(
                    CheckpointRun(
                        CheckpointFlowOutcome.Error(error),
                        backedOut = false,
                        traceId = call.traceId,
                        customerInfoBefore = call.customerInfoBefore,
                    ),
                )
            }
        }

        // FETCH_CURRENT posts the store purchases the SDK hasn't seen yet (e.g. made through the app's own
        // billing client) before fetching, so the outcome reflects whatever the app's paywall sold.
        private fun finished() {
            val call = slot.take(callId) ?: return
            purchases.getCustomerInfo(
                CacheFetchPolicy.FETCH_CURRENT,
                object : ReceiveCustomerInfoCallback {
                    override fun onReceived(customerInfo: CustomerInfo) {
                        call.flowFinished.complete(
                            CheckpointRun(
                                CheckpointFlowOutcome.Finished(customerInfo),
                                backedOut = false,
                                traceId = call.traceId,
                                customerInfoBefore = call.customerInfoBefore,
                            ),
                        )
                    }

                    override fun onError(error: PurchasesError) {
                        Logger.e(
                            "Checkpoint '${params.checkpointIdentifier}': the purchases made during the flow " +
                                "could not be synced: $error",
                        )
                        presentSyncFailure(error) {
                            call.flowFinished.complete(
                                CheckpointRun(
                                    CheckpointFlowOutcome.SyncFailed,
                                    backedOut = false,
                                    traceId = call.traceId,
                                    customerInfoBefore = call.customerInfoBefore,
                                ),
                            )
                        }
                    }
                },
            )
        }

        // The user has left the flow and goes on either way, once the app's error UI is done.
        private fun presentSyncFailure(error: PurchasesError, onComplete: () -> Unit) =
            errorPresenter().presentOnce(
                ErrorPresenter.Params(
                    error,
                    params.checkpointIdentifier,
                    params.customVariables,
                    CheckpointFailureKind.FLOW_RESULT_SYNC_FAILED,
                ),
                onComplete,
            )
    }

    /**
     * Presents a matched ad through the registered [adPresenter], claiming the same one-presentation-at-a-time
     * slot as workflows and offerings and resolving through the completion's first report. The slot is held until
     * the error UI of a failed ad, or of a presenter that threw, is done, so another checkpoint cannot present
     * over it. Without a registered presenter nothing can show the ad and the checkpoint is not passed.
     */
    @Suppress("ReturnCount")
    private suspend fun presentAd(
        params: AdPresenter.Params,
        customVariables: Map<String, CustomVariableValue>,
        errorPresenter: () -> ErrorPresenter,
        customerInfoBefore: CustomerInfo,
        traceId: String,
    ): CheckpointRun {
        val presenter = adPresenter ?: run {
            Logger.w(
                "Checkpoint '${params.checkpointIdentifier}' resolved to an ad step, but no ad presenter is " +
                    "registered. Set Purchases.adPresenter to present it.",
            )
            return CheckpointRun(flowOutcome = null, backedOut = false, traceId = traceId, failed = true)
        }
        val call = PendingCall(
            callId = UUID.randomUUID().toString(),
            traceId = traceId,
            caller = currentCoroutineContext().job,
            presentation = null,
            activeEntitlementsBefore = customerInfoBefore.activeEntitlementIds,
            presentedEntitlements = { emptySet() },
            customerInfoBefore = customerInfoBefore,
            flowFinished = CompletableDeferred(),
        )
        if (!slot.claim(call)) return blockedByPresentedFlow(call.traceId)
        suspend fun presentAdFailure(error: PurchasesError): CheckpointRun =
            presentFailure(errorPresenter(), params.checkpointIdentifier, customVariables, error, traceId)
        val reported = CompletableDeferred<AdPresenter.Completion.Result>()
        try {
            try {
                presenter.present(params) { reported.complete(it) }
            } catch (@Suppress("TooGenericExceptionCaught") e: Exception) {
                val error = PurchasesError(PurchasesErrorCode.ConfigurationError, "Ad presenter failed: $e")
                Logger.e(error.toString())
                return presentAdFailure(error)
            }
            return when (val result = reported.await()) {
                AdPresenter.Completion.Result.Shown -> CheckpointRun(
                    CheckpointFlowOutcome.AdShown,
                    backedOut = false,
                    traceId = traceId,
                    customerInfoBefore = customerInfoBefore,
                )
                is AdPresenter.Completion.Result.Failed -> {
                    Logger.e("Checkpoint '${params.checkpointIdentifier}': the ad could not be shown: ${result.error}")
                    presentAdFailure(result.error)
                }
                // The hierarchy is closed but not sealed; a result this code doesn't know must not let the user
                // through, so it is treated like a reward that was not earned.
                else -> {
                    if (result != AdPresenter.Completion.Result.RewardNotEarned) {
                        Logger.e("Unknown ad presenter result '$result'; treating it as reward not earned.")
                    }
                    CheckpointRun(
                        CheckpointFlowOutcome.Dismissed,
                        backedOut = true,
                        traceId = traceId,
                        customerInfoBefore = customerInfoBefore,
                    )
                }
            }
        } finally {
            slot.take(call.callId)
        }
    }

    @Suppress("LongParameterList")
    private suspend fun present(
        purchases: Purchases,
        identifier: String,
        resolution: CheckpointResolution.MatchedWorkflow,
        customVariables: Map<String, CustomVariableValue>,
        errorPresenter: ErrorPresenter,
        presentationMode: FlowPresentationMode,
        customerInfoBefore: CustomerInfo,
        invocation: Invocation?,
    ): CheckpointRun {
        val activity = purchases.currentActivity ?: presentationError(
            PurchasesErrorCode.ConfigurationError,
            "Cannot present checkpoint workflow: no started Activity found.",
        )
        val callId = UUID.randomUUID().toString()
        val call = PendingCall(
            callId = callId,
            traceId = resolution.traceId,
            caller = currentCoroutineContext().job,
            presentation = CheckpointPresentation(
                workflow = resolution,
                checkpointIdentifier = identifier,
                customVariables = customVariables,
                errorPresenter = errorPresenter.forCheckpoint(identifier, customVariables),
                invocation = invocation,
            ),
            activeEntitlementsBefore = customerInfoBefore.activeEntitlementIds,
            presentedEntitlements = {
                listOfNotNull(slot.with(callId) { it.presenter?.displayedOffering })
                    .entitlementsGrantedBy(purchases.internalProductEntitlementMapping())
            },
            customerInfoBefore = customerInfoBefore,
            flowFinished = CompletableDeferred(),
        )
        if (!slot.claim(call)) return blockedByPresentedFlow(call.traceId)
        try {
            val presenter = presenterFactory(call.callId, this, presentationMode)
            slot.with(call.callId) { it.presenter = presenter }
            presenter.show(activity)
            return call.flowFinished.await()
        } catch (e: CancellationException) {
            abandon(call.callId)
            throw e
        } catch (@Suppress("TooGenericExceptionCaught") e: Exception) {
            abandon(call.callId)
            presentationError(
                PurchasesErrorCode.ConfigurationError,
                "Failed to present checkpoint workflow: $e",
            )
        }
    }

    private fun confirmPresentation(callId: String, resolution: CheckpointResolution) {
        slot.with(callId) { call ->
            if (call.caller.isActive && !call.deliveryConfirmed) {
                call.deliveryConfirmed = true
                presentationGeneration++
                resolution.confirmPresentation()
            }
        }
    }

    // Counterpart of onPresentationFinished for calls that fail or get cancelled before the presented flow
    // reports: releases the slot and takes an orphaned workflow window down with the caller that asked for it. A
    // paywall presenter's UI, the SDK's own included, is left to the user: its report will find no call and be
    // ignored. Always runs on the main thread, inside the checkpoint() dispatch.
    private fun abandon(callId: String) {
        slot.take(callId)?.presenter?.abandon()
    }

    private val CheckpointFlowOutcome?.isObtained: Boolean
        get() = this is CheckpointFlowOutcome.Purchased || this is CheckpointFlowOutcome.Restored

    private fun presentationError(code: PurchasesErrorCode, message: String): Nothing {
        val error = PurchasesError(code, message)
        Logger.e(error.toString())
        throw PurchasesException(error)
    }
}

/** The events analytics counts as presented: the frequency cap counts the same ones. */
internal fun FlowEvent.countsAsCheckpointPresentation(): Boolean =
    when (getProperty(FlowEvent.Keys.EVENT_TYPE)) {
        FlowEvent.EventTypes.PAYWALL_IMPRESSION, FlowEvent.EventTypes.FLOW_STEP_STARTED -> true
        else -> false
    }

// DEFAULT stands for whatever the SDK presents by default, which today is the sheet; presenters, the SDK's own
// included, only ever see a concrete mode.
private fun resolvePresentationMode(requested: FlowPresentationMode?): FlowPresentationMode =
    when (requested) {
        null, FlowPresentationMode.DEFAULT -> FlowPresentationMode.MODAL_SHEET
        else -> requested
    }

@OptIn(InternalRevenueCatAPI::class)
private suspend fun Purchases.awaitCheckpointPresentation(
    standard: StandardCheckpointInvocation?,
): Boolean = standard == null || (
    standard.appUserID == appUserID &&
        awaitStandardCheckpointHost(standard) &&
        standard.appUserID == appUserID
    )

@OptIn(InternalRevenueCatAPI::class)
private suspend fun Purchases.resolveCheckpointForInvocation(
    identifier: String,
    customVariables: Map<String, CustomVariableValue>,
    traceId: String,
    standard: StandardCheckpointInvocation?,
    standardIdentifier: StandardCheckpointIdentifier?,
): CheckpointResolution? = if (standard == null || standardIdentifier == null) {
    internalResolveCheckpoint(
        identifier,
        customVariables.mapValues { (_, value) -> value.asRulesDimensionValue },
        traceId,
    )
} else {
    when (val trigger = standard.trigger) {
        is StandardCheckpointTrigger.Foreground ->
            internalResolveStandardCheckpoint(standardIdentifier, trigger.token, traceId, standard.appUserID)
        is StandardCheckpointTrigger.Dismissal ->
            internalResolveStandardCheckpointAtTime(
                standardIdentifier,
                traceId,
                standard.appUserID,
                trigger.timestampMillis,
            )
    }
}

@OptIn(InternalRevenueCatAPI::class)
private suspend fun Purchases.awaitStandardCheckpointHost(standard: StandardCheckpointInvocation): Boolean {
    return when (val trigger = standard.trigger) {
        is StandardCheckpointTrigger.Foreground -> internalAwaitStandardCheckpointActivity(trigger.token)
        is StandardCheckpointTrigger.Dismissal -> {
            val host = trigger.host?.get()
            host != null && host === currentActivity && this === Purchases.sharedInstanceOrNull
        }
    }
}
