@file:OptIn(InternalRevenueCatAPI::class)

package com.revenuecat.purchases.ui.revenuecatui.data

import android.app.Activity
import androidx.compose.material3.ColorScheme
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.Stable
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableStateOf
import androidx.core.os.LocaleListCompat
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.revenuecat.purchases.CacheFetchPolicy
import com.revenuecat.purchases.CustomerInfo
import com.revenuecat.purchases.InternalRevenueCatAPI
import com.revenuecat.purchases.Offering
import com.revenuecat.purchases.Offerings
import com.revenuecat.purchases.Package
import com.revenuecat.purchases.PresentedOfferingContext
import com.revenuecat.purchases.PurchaseParams
import com.revenuecat.purchases.Purchases
import com.revenuecat.purchases.PurchasesAreCompletedBy
import com.revenuecat.purchases.PurchasesError
import com.revenuecat.purchases.PurchasesErrorCode
import com.revenuecat.purchases.PurchasesException
import com.revenuecat.purchases.UiConfig
import com.revenuecat.purchases.common.workflows.PublishedWorkflow
import com.revenuecat.purchases.common.workflows.WorkflowResolution
import com.revenuecat.purchases.common.workflows.WorkflowScreen
import com.revenuecat.purchases.common.workflows.WorkflowScreenType
import com.revenuecat.purchases.common.workflows.WorkflowStep
import com.revenuecat.purchases.common.workflows.WorkflowTriggerAction
import com.revenuecat.purchases.common.workflows.WorkflowTriggerType
import com.revenuecat.purchases.common.workflows.events.WorkflowEvent
import com.revenuecat.purchases.common.workflows.events.WorkflowStepEntryReason
import com.revenuecat.purchases.models.SubscriptionOption
import com.revenuecat.purchases.paywalls.PaywallData
import com.revenuecat.purchases.paywalls.components.common.LocaleId
import com.revenuecat.purchases.paywalls.components.common.ProductChangeConfig
import com.revenuecat.purchases.paywalls.components.common.StateDeclaration
import com.revenuecat.purchases.paywalls.events.ExitOfferType
import com.revenuecat.purchases.paywalls.events.PaywallComponentInteractionData
import com.revenuecat.purchases.paywalls.events.PaywallComponentType
import com.revenuecat.purchases.paywalls.events.PaywallEvent
import com.revenuecat.purchases.paywalls.events.PaywallEventType
import com.revenuecat.purchases.ui.revenuecatui.CustomVariableValue
import com.revenuecat.purchases.ui.revenuecatui.FlowEvent
import com.revenuecat.purchases.ui.revenuecatui.OfferingSelection
import com.revenuecat.purchases.ui.revenuecatui.PaywallDismissReason
import com.revenuecat.purchases.ui.revenuecatui.PaywallListener
import com.revenuecat.purchases.ui.revenuecatui.PaywallMode
import com.revenuecat.purchases.ui.revenuecatui.PaywallOptions
import com.revenuecat.purchases.ui.revenuecatui.PaywallPurchaseLogic
import com.revenuecat.purchases.ui.revenuecatui.PaywallPurchaseLogicParams
import com.revenuecat.purchases.ui.revenuecatui.ProductChange
import com.revenuecat.purchases.ui.revenuecatui.PurchaseLogicResult
import com.revenuecat.purchases.ui.revenuecatui.activity.PaywallResult
import com.revenuecat.purchases.ui.revenuecatui.checkpoints.CheckoutAttempt
import com.revenuecat.purchases.ui.revenuecatui.checkpoints.DismissalCompletion
import com.revenuecat.purchases.ui.revenuecatui.checkpoints.FlowDismissalSource
import com.revenuecat.purchases.ui.revenuecatui.checkpoints.asRulesDimensionValue
import com.revenuecat.purchases.ui.revenuecatui.checkpoints.checkpointsManager
import com.revenuecat.purchases.ui.revenuecatui.components.PaywallAction
import com.revenuecat.purchases.ui.revenuecatui.components.button.ButtonComponentInteraction
import com.revenuecat.purchases.ui.revenuecatui.components.ktx.toLocaleId
import com.revenuecat.purchases.ui.revenuecatui.data.processed.TemplateConfiguration
import com.revenuecat.purchases.ui.revenuecatui.data.processed.VariableDataProvider
import com.revenuecat.purchases.ui.revenuecatui.emptyUiConfig
import com.revenuecat.purchases.ui.revenuecatui.errors.PaywallValidationError
import com.revenuecat.purchases.ui.revenuecatui.extensions.calculateOfferEligibility
import com.revenuecat.purchases.ui.revenuecatui.extensions.revisionID
import com.revenuecat.purchases.ui.revenuecatui.helpers.Logger
import com.revenuecat.purchases.ui.revenuecatui.helpers.PaywallValidationResult
import com.revenuecat.purchases.ui.revenuecatui.helpers.PaywallWarning
import com.revenuecat.purchases.ui.revenuecatui.helpers.ResolvedOffer
import com.revenuecat.purchases.ui.revenuecatui.helpers.ResourceProvider
import com.revenuecat.purchases.ui.revenuecatui.helpers.createLocaleFromString
import com.revenuecat.purchases.ui.revenuecatui.helpers.fallbackPaywall
import com.revenuecat.purchases.ui.revenuecatui.helpers.paywallProductIdentifier
import com.revenuecat.purchases.ui.revenuecatui.helpers.resolveWebCheckoutUrlForInteraction
import com.revenuecat.purchases.ui.revenuecatui.helpers.safeResume
import com.revenuecat.purchases.ui.revenuecatui.helpers.toComponentsPaywallState
import com.revenuecat.purchases.ui.revenuecatui.helpers.toFlowEvent
import com.revenuecat.purchases.ui.revenuecatui.helpers.toInteractionEvent
import com.revenuecat.purchases.ui.revenuecatui.helpers.toLegacyPaywallState
import com.revenuecat.purchases.ui.revenuecatui.helpers.validatedPaywall
import com.revenuecat.purchases.ui.revenuecatui.isFullScreen
import com.revenuecat.purchases.ui.revenuecatui.strings.PaywallValidationErrorStrings
import com.revenuecat.purchases.ui.revenuecatui.workflow.CheckpointWorkflowGateController
import com.revenuecat.purchases.ui.revenuecatui.workflow.NavigationDirection
import com.revenuecat.purchases.ui.revenuecatui.workflow.WorkflowGateDecision
import com.revenuecat.purchases.ui.revenuecatui.workflow.WorkflowNavigator
import com.revenuecat.purchases.ui.revenuecatui.workflow.WorkflowScreenMapper
import com.revenuecat.purchases.withPresentedCheckpointIdentifier
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.lang.ref.WeakReference
import java.util.Date
import java.util.Locale
import java.util.UUID

@Suppress("TooManyFunctions")
@Stable
internal interface PaywallViewModel {
    val state: StateFlow<PaywallState>
    val resourceProvider: ResourceProvider
    val actionInProgress: State<Boolean>
    val actionError: State<PurchasesError?>
    val preferredUILocaleOverride: String?
    val purchaseCompleted: State<Boolean>

    fun refreshStateIfLocaleChanged()
    fun refreshStateIfColorsChanged(colorScheme: ColorScheme, isDark: Boolean)
    fun selectPackage(packageToSelect: TemplateConfiguration.PackageInfo)
    fun trackPaywallImpressionIfNeeded()
    fun trackExitOffer(exitOfferType: ExitOfferType, exitOfferingIdentifier: String)
    fun trackComponentInteraction(data: PaywallComponentInteractionData)

    fun trackComponentInteraction(
        componentType: PaywallComponentType,
        componentName: String?,
        componentValue: String,
        componentUrl: String? = null,
    ) {
        trackComponentInteraction(
            PaywallComponentInteractionData(
                componentType = componentType,
                componentName = componentName,
                componentValue = componentValue,
                componentUrl = componentUrl,
            ),
        )
    }
    fun onPaywallPresented(activity: Activity? = null)
    fun onPaywallDismissed(isChangingConfigurations: Boolean = false)
    fun captureConfirmedHostDismissal(): (() -> Unit)? = null
    fun closePaywall(result: PaywallResult? = null, reason: PaywallDismissReason = PaywallDismissReason.CLOSE)

    /**
     * Workflow-related UI state. Non-null when the loaded paywall is a multi-step workflow.
     */
    val workflowState: State<WorkflowPaywallUiState?>

    /** The offering on the current screen; null while loading or on a screen without an offering. */
    val displayedOffering: Offering?
        get() {
            val loaded = state.value as? PaywallState.Loaded
            val workflow = workflowState.value.takeIf { loaded is PaywallState.Loaded.Components }
            val displayed = when {
                loaded == null || workflow?.isSkeleton == true -> null
                workflow != null -> workflow.stepStates[workflow.currentStepId]
                else -> loaded
            }
            return displayed?.takeUnless {
                (it as? PaywallState.Loaded.Components)?.workflowScreen?.hasOffering == false
            }?.offering
        }

    fun handleWorkflowAction(componentId: String, triggerType: WorkflowTriggerType)

    /**
     * Handles back navigation within a workflow. Returns true if consumed by the workflow
     * (previous step rendered), false to fall through to dismiss.
     */
    fun handleBackNavigation(): Boolean

    /**
     * Called by the UI when a slide animation completes. Clears the [WorkflowPendingTransition]
     * for the given [transitionId] so the outgoing step can be removed from the slot table.
     * A guard on [transitionId] prevents stale callbacks from clobbering a newer transition.
     */
    fun onTransitionComplete(transitionId: Int)

    fun getWebCheckoutUrl(launchWebCheckout: PaywallAction.External.LaunchWebCheckout): String?
    fun notifyWebCheckoutOpened()
    fun notifyUrlOpened(url: String)
    fun invalidateCustomerInfoCache()

    /**
     * Purchase the selected package
     * Note: This method requires the context to be an activity or to allow reaching an activity
     */
    fun purchaseSelectedPackage(activity: Activity?)
    suspend fun handlePackagePurchase(activity: Activity, pkg: Package?, resolvedOffer: ResolvedOffer? = null)

    fun restorePurchases()
    suspend fun handleRestorePurchases()

    fun clearActionError()
    fun preloadExitOffering()
}

@Suppress("TooManyFunctions", "LongParameterList", "LargeClass")
internal class PaywallViewModelImpl(
    override val resourceProvider: ResourceProvider,
    private val purchases: PurchasesType = PurchasesImpl(),
    private var options: PaywallOptions,
    colorScheme: ColorScheme,
    private var isDarkMode: Boolean,
    private val shouldDisplayBlock: ((CustomerInfo) -> Boolean)?,
    preview: Boolean = false,
    private val productChangeCalculator: ProductChangeCalculator = ProductChangeCalculator(purchases),
    private val backgroundDispatcher: CoroutineDispatcher = Dispatchers.Default,
    private val checkpointPurchases: Purchases? = (purchases as? PurchasesImpl)?.purchases,
) : ViewModel(), PaywallViewModel {
    private val variableDataProvider = VariableDataProvider(resourceProvider, preview)

    override val state: StateFlow<PaywallState>
        get() = _state.asStateFlow()
    override val actionInProgress: State<Boolean>
        get() = _actionInProgress
    override val actionError: State<PurchasesError?>
        get() = _actionError
    override val preferredUILocaleOverride: String?
        get() = purchases.preferredUILocaleOverride
    override val purchaseCompleted: State<Boolean>
        get() = _purchaseCompleted
    override val workflowState: State<WorkflowPaywallUiState?>
        get() = _workflowState

    internal val preloadedExitOffering: Offering?
        get() = (exitOfferData as? ExitOfferData.Configured)?.preloadedOffering

    private val _state: MutableStateFlow<PaywallState> = MutableStateFlow(PaywallState.Loading)
    private val _actionInProgress: MutableState<Boolean> = mutableStateOf(false)
    private val _actionError: MutableState<PurchasesError?> = mutableStateOf(null)
    private val _purchaseCompleted: MutableState<Boolean> = mutableStateOf(false)
    private val _workflowState: MutableState<WorkflowPaywallUiState?> = mutableStateOf(null)
    private var workflowTraceId: String = UUID.randomUUID().toString()
    private val _lastLocaleList = MutableStateFlow(getCurrentLocaleList())
    private val _colorScheme = MutableStateFlow(colorScheme)

    private val listener: PaywallListener?
        get() = options.listener

    private val mode: PaywallMode
        get() = options.mode

    private val purchaseLogic: PaywallPurchaseLogic?
        get() = options.purchaseLogic

    private var paywallPresentationData: PaywallEvent.Data? = null
    private var impressedWorkflowVisitId: Int? = null

    private var workflowNavigator: WorkflowNavigator? = null
    private var branchResolveJob: Job? = null
    private var initialStepJob: Job? = null
    private var workflowLoadError: PaywallValidationError.WorkflowFailedToLoad? = null
    private var resolvedInitialStepId: String? = null
    private var currentWorkflow: PublishedWorkflow? = null
    private var currentWorkflowBlobRef: String? = null
    private var currentWorkflowUiConfig: UiConfig = emptyUiConfig()
    private var currentWorkflowOfferings: WorkflowOfferings? = null
    private var currentWorkflowPresentedOfferingContext: PresentedOfferingContext? = null
    private var workflowEntryCheckpointIdentifier: String? = null
    private var currentWorkflowStepTracksPaywallEvents = true
    private var workflowVisitId = 0
    private val workflowStepStateCache = mutableMapOf<String, PaywallState.Loaded.Components>()

    // Package each step had selected before a custom variables refresh, restored when the step is rebuilt.
    private val packageSelectionsToRestore = mutableMapOf<String, String>()

    // The trace id to stamp on paywall events. [workflowTraceId] is always populated, but only identifies
    // something when a workflow is being presented, so standalone paywalls must report null: sending an
    // unrelated id would also force presented_offering_context to serialize where it is currently absent.
    private val paywallEventTraceId: String?
        get() = workflowTraceId.takeIf { currentWorkflow != null }

    // Shared across all screens of a workflow presentation so state-driven values survive screen navigation.
    private var currentWorkflowStateStore: PaywallStateStore? = null
    private var checkpointGateController = CheckpointWorkflowGateController()

    // Reads the customer's entitlements for a gated step being navigated to; the navigation waits on it.
    private var gateEntryJob: Job? = null

    // Reused across full state refreshes (e.g. color changes) of a standalone paywall so its state-driven values
    // are not lost. Tied to this ViewModel's lifetime, so it resets when the paywall is presented again.
    private var standaloneStateStore: PaywallStateStore? = null
    private var preWarmJob: Job? = null
    private var transitionIdCounter: Int = 0

    // Per-session flag: a purchase, qualifying restore, or passed hard gate is a natural workflow exit,
    // so it suppresses workflow_close. Ungated restores qualify without shouldDisplayBlock or when it dismisses.
    // Starting a Flow from a standalone paywall begins a new session. Completion within an open Flow
    // survives option/locale/color refreshes until dismissal clears the workflow state. Tracked
    // separately from the sticky _purchaseCompleted state (exposed as purchaseCompleted), which also gates exit
    // offers and which a restore only sets when shouldDisplayBlock auto-dismisses.
    private var workflowCompletedInSession: Boolean = false
    private var isDeliveringPurchaseOrRestoreCompletion = false

    private sealed interface ExitOfferData {
        val preloadRequested: Boolean

        data class Loading(override val preloadRequested: Boolean = false) : ExitOfferData
        data class Unavailable(override val preloadRequested: Boolean = false) : ExitOfferData

        data class Configured(
            val offeringId: String,
            val offerings: WorkflowOfferings,
            val triggeringWorkflowStepId: String? = null,
            override val preloadRequested: Boolean = false,
            val preloadedOffering: Offering? = null,
        ) : ExitOfferData

        fun withPreloadRequested(): ExitOfferData = when (this) {
            is Loading -> copy(preloadRequested = true)
            is Unavailable -> copy(preloadRequested = true)
            is Configured -> copy(preloadRequested = true)
        }
    }

    private var exitOfferData: ExitOfferData = ExitOfferData.Loading()
    private var updateStateJob: Job? = null
    private var shouldReloadStateOnNextPresentation = false
    private var presentationGeneration = 0

    // Close may reset the workflow before its exit animation removes the paywall from composition.
    private var checkoutPresentationToken: Any? = null
    private var pendingFlowDismissal: (() -> Unit)? = null
    private var flowHostTaskID: Int? = null

    private data class PaywallPresentationFingerprint(
        val paywallIdentifier: String?,
        val presentedOfferingContext: PresentedOfferingContext,
        val paywallRevision: Int,
        val displayMode: String,
        val localeIdentifier: String,
        val darkMode: Boolean,
    )

    private data class ResolvedOfferingSelection(
        val selectedOffering: Offering?,
        val offeringsForExitOfferLookup: Offerings?,
    )

    // Declared last: its collector reads the state above as soon as it is created.
    private val errorReporter = PaywallErrorReporter(
        presenter = { options.errorPresenter },
        scope = viewModelScope,
        state = _state,
        host = object : PaywallErrorReporter.Host {
            override fun showErrorDialog(error: PurchasesError) {
                _actionError.value = error
            }

            override fun closePaywall(result: PaywallResult?, reason: PaywallDismissReason) =
                this@PaywallViewModelImpl.closePaywall(result, reason)

            override val flowEnded: Boolean
                get() = shouldReloadStateOnNextPresentation

            override val presentationGeneration: Int
                get() = this@PaywallViewModelImpl.presentationGeneration
        },
    )

    init {
        updateState()
        validateState()
    }

    fun updateOptions(options: PaywallOptions) {
        val previousOptions = this.options
        val previousEntryCheckpoint = previousOptions.offeringSelection.entryCheckpointIdentifier
        val sameEntryCheckpoint = previousEntryCheckpoint == options.offeringSelection.entryCheckpointIdentifier
        val needsUpdateState = previousOptions.hashCode() != options.hashCode() || !sameEntryCheckpoint
        // hashCode leaves out fields a reload applies, so compare those too.
        val onlyCustomVariablesChanged = sameEntryCheckpoint &&
            previousOptions.offeringSelection == options.offeringSelection &&
            previousOptions.checkpointGateContext == options.checkpointGateContext &&
            previousOptions.copy(customVariables = options.customVariables).hashCode() == options.hashCode()
        // Only a workflow that is on screen, with no load in flight, can be refreshed in place.
        val workflowShown = currentWorkflow != null && !shouldReloadStateOnNextPresentation &&
            _state.value !is PaywallState.Error && updateStateJob?.isActive != true
        // Some properties not considered for equality (hashCode) may have changed
        // (e.g. the listener may change in some re-renderers)
        this.options = options
        when {
            !needsUpdateState -> Unit
            onlyCustomVariablesChanged && workflowShown -> refreshWorkflowCustomVariables()
            else -> updateState()
        }
    }

    /**
     * New custom variables on an open workflow keep the current step, as on iOS: its screens show the new values
     * and its branches route on them. The entry branch keeps the values it launched with.
     */
    private fun refreshWorkflowCustomVariables() {
        workflowStepStateCache.forEach { (stepId, state) ->
            state.selectedPackageInfo?.uniqueId?.let { packageSelectionsToRestore[stepId] = it }
        }
        rebuildWorkflowStepStates()
        // A first step still being picked resolves its branches with the new values once it is known.
        if (initialStepJob?.isActive == true) return
        workflowNavigator?.currentStep?.let(::resolveBranchesFor)
    }

    override fun refreshStateIfLocaleChanged() {
        val currentLocaleList = getCurrentLocaleList()
        if (_lastLocaleList.value != currentLocaleList) {
            _lastLocaleList.value = currentLocaleList

            val currentState = _state.value
            when {
                currentWorkflow != null -> rebuildWorkflowStepStates()
                currentState is PaywallState.Loaded -> updatePaywallState(currentState.offering)
                else -> updateState()
            }
        }
    }

    override fun refreshStateIfColorsChanged(colorScheme: ColorScheme, isDark: Boolean) {
        if (isDarkMode != isDark) {
            // This is only used for events so no need to update the state here currently.
            isDarkMode = isDark
        }
        if (_colorScheme.value != colorScheme) {
            _colorScheme.value = colorScheme
            if (workflowNavigator != null) {
                // Rebuild step states in-place to avoid resetting the user's navigation position.
                rebuildWorkflowStepStates()
            } else {
                updateState()
            }
        }
    }

    override fun selectPackage(packageToSelect: TemplateConfiguration.PackageInfo) {
        when (val currentState = _state.value) {
            is PaywallState.Loaded.Legacy -> {
                currentState.selectPackage(packageToSelect)
            }

            else -> {
                Logger.e("Unexpected state trying to select package: $currentState")
            }
        }
    }

    override fun closePaywall(result: PaywallResult?, reason: PaywallDismissReason) {
        Logger.d("Paywalls: Close paywall initiated")
        val gateUnresolved = checkpointGateController.hasUnresolvedGate
        if (gateUnresolved && handleBackNavigation()) return
        val dismissal = if (result == null || result == PaywallResult.Cancelled) flowDismissalWork() else null
        trackCurrentWorkflowLeft()
        trackPaywallClose()
        val exitOffering = if (!gateUnresolved && !_purchaseCompleted.value && shouldTriggerExitOfferForCurrentStep) {
            preloadedExitOffering
        } else {
            null
        }
        stageDismissal(dismissal, exitOffering != null && options.dismissRequestWithExitOffering != null)
        if (exitOffering != null) {
            trackExitOffer(ExitOfferType.DISMISS, exitOffering.identifier)
        }
        endPresentationSession()
        val dismissWithExitOffering = options.dismissRequestWithExitOffering
        if (dismissWithExitOffering != null) {
            dismissWithExitOffering(exitOffering, result, reason)
        } else {
            options.dismissRequest()
        }
    }

    override fun onPaywallPresented(activity: Activity?) {
        flowHostTaskID = activity?.taskId?.takeIf { it >= 0 }
        if (checkoutPresentationToken == null) checkoutPresentationToken = Any()
        if (!shouldReloadStateOnNextPresentation) return

        shouldReloadStateOnNextPresentation = false
        updateState()
    }

    override fun onPaywallDismissed(isChangingConfigurations: Boolean) {
        if (!isChangingConfigurations || shouldReloadStateOnNextPresentation) {
            checkoutPresentationToken = null
        }
        // Disposal also happens during host navigation and view recycling. It can only deliver a staged dismissal.
        val dismissal = pendingFlowDismissal
        pendingFlowDismissal = null
        if (!isChangingConfigurations) dismissal?.invoke()
        if (shouldReloadStateOnNextPresentation) {
            cancelStateUpdate()
            _state.value = PaywallState.Loading
        }
    }

    override fun captureConfirmedHostDismissal(): (() -> Unit)? =
        flowDismissalWork()?.let { work -> { work(true) } }

    private fun flowDismissalWork(): DismissalCompletion? {
        // A close or natural completion can clear workflow state before the visible content is disposed.
        if (options.isExitOffer || shouldReloadStateOnNextPresentation) return null
        val content = when {
            _workflowState.value != null && !isAbandoningWorkflow -> null
            _workflowState.value != null && currentWorkflowStepTracksPaywallEvents ->
                FlowDismissalSource.FLOW_PAYWALL_STEP
            _workflowState.value != null -> FlowDismissalSource.FLOW_NON_PAYWALL_STEP
            isDeliveringPurchaseOrRestoreCompletion -> null
            mode.isFullScreen && currentWorkflow == null && _state.value is PaywallState.Loaded ->
                FlowDismissalSource.STANDALONE_PAYWALL
            else -> null
        }
        return content?.let { purchases.flowDismissalWork(flowHostTaskID, it) }
    }

    private fun stageDismissal(work: DismissalCompletion?, handsOffToExitOffer: Boolean) {
        if (work == null) return
        val afterDismissal = options.afterFlowDismissal
        val exitOfferHandoff = options.onExitOfferDismissalHandoff
        when {
            afterDismissal != null -> afterDismissal { work(true) }
            handsOffToExitOffer && exitOfferHandoff != null -> exitOfferHandoff(work)
            else -> pendingFlowDismissal = { work(true) }
        }
    }

    override fun preloadExitOffering() {
        exitOfferData = exitOfferData.withPreloadRequested().resolveIfNeeded()
    }

    private fun cancelStateUpdate() {
        updateStateJob?.cancel()
        // Exit offer data is intentionally preserved here: locale/color/options refreshes should
        // not discard resolution that already ran. The async update sets new data via updateExitOfferData.
    }

    private fun clearWorkflowState() {
        preWarmJob?.cancel()
        preWarmJob = null
        branchResolveJob?.cancel()
        branchResolveJob = null
        initialStepJob?.cancel()
        initialStepJob = null
        gateEntryJob?.cancel()
        gateEntryJob = null
        resolvedInitialStepId = null
        workflowNavigator = null
        currentWorkflow = null
        currentWorkflowBlobRef = null
        currentWorkflowOfferings = null
        currentWorkflowPresentedOfferingContext = null
        workflowEntryCheckpointIdentifier = null
        currentWorkflowStepTracksPaywallEvents = true
        workflowStepStateCache.clear()
        currentWorkflowStateStore = null
        checkpointGateController = CheckpointWorkflowGateController()
        _workflowState.value = null
        // The dismiss is the session boundary: the next presentation on this ViewModel is a new session,
        // so completion from this one must not suppress its abandonment. Runs after closePaywall has
        // already made its workflow_close decision. A refresh/re-render of an open session does not
        // pass through here, so an in-session completion (e.g. a restore that leaves the paywall up)
        // is preserved across refreshes.
        workflowCompletedInSession = false
    }

    /**
     * A purchase made from inside a sheet only requests a paywall-level dismiss, which doesn't close the sheet. When
     * the paywall is embedded the host may keep it on screen, so close the sheet once a purchase completes. This runs
     * before the presentation session ends so the sheet's close is still tracked.
     */
    private fun hideOpenSheet() {
        val sheet = (_state.value as? PaywallState.Loaded.Components)?.sheet ?: return
        if (sheet.visible) sheet.hide()
    }

    private fun endPresentationSession() {
        cancelStateUpdate()
        paywallPresentationData = null
        impressedWorkflowVisitId = null
        workflowVisitId = 0
        standaloneStateStore = null
        clearWorkflowState()
        // This ViewModel can outlive an embedded or dialog presentation, so reload from the initial step when
        // the paywall enters composition again. Keep the last generic state rendered until then: activity and
        // navigation dismissals can leave InternalPaywall composed while their exit animation finishes.
        shouldReloadStateOnNextPresentation = true
        presentationGeneration++
    }

    private fun updateExitOfferData(data: ExitOfferData) {
        val propagated = if (exitOfferData.preloadRequested) data.withPreloadRequested() else data
        exitOfferData = propagated.resolveIfNeeded()
    }

    private fun ExitOfferData.resolveIfNeeded(): ExitOfferData {
        if (this !is ExitOfferData.Configured || !preloadRequested || preloadedOffering != null) return this
        val resolved = offerings[offeringId]
        if (resolved == null) {
            Logger.w("Paywalls: Exit offering '$offeringId' not found in available offerings.")
        }
        return copy(preloadedOffering = resolved)
    }

    private val shouldTriggerExitOfferForCurrentStep: Boolean
        get() = when (val loadedExitOfferData = exitOfferData) {
            is ExitOfferData.Configured -> {
                val triggeringWorkflowStepId = loadedExitOfferData.triggeringWorkflowStepId
                // The skeleton is not a visit, so its step triggers no exit offer.
                val state = _workflowState.value?.takeUnless { it.isSkeleton }
                triggeringWorkflowStepId == null || state?.currentStepId == triggeringWorkflowStepId
            }
            is ExitOfferData.Loading,
            is ExitOfferData.Unavailable,
            -> false
        }

    override fun getWebCheckoutUrl(launchWebCheckout: PaywallAction.External.LaunchWebCheckout): String? {
        val state = state.value as? PaywallState.Loaded.Components
        if (state == null) {
            Logger.e("Web checkout URL can only be constructed for loaded Components paywalls")
            return null
        }
        return state.resolveWebCheckoutUrlForInteraction(launchWebCheckout)
    }

    override fun notifyWebCheckoutOpened() {
        listener?.onWebCheckoutOpened()
    }

    override fun notifyUrlOpened(url: String) {
        listener?.onUrlOpened(url)
    }

    override fun invalidateCustomerInfoCache() {
        purchases.invalidateVirtualCurrenciesCache()
    }

    override fun purchaseSelectedPackage(activity: Activity?) {
        if (activity == null) {
            Logger.e("Activity is null, not initiating package purchase")
            return
        }
        viewModelScope.launch {
            handlePackagePurchase(activity, pkg = null)
        }
    }

    override fun restorePurchases() {
        viewModelScope.launch {
            handleRestorePurchases()
        }
    }

    override fun clearActionError() {
        _actionError.value = null
    }

    @Suppress("ReturnCount")
    override fun trackPaywallImpressionIfNeeded() {
        if (shouldReloadStateOnNextPresentation) return

        val isWorkflowPresentation = currentWorkflow != null
        if (isWorkflowPresentation && !currentWorkflowStepTracksPaywallEvents) {
            paywallPresentationData = null
            return
        }

        val targetFingerprint = computePresentationFingerprint() ?: return
        val existing = paywallPresentationData

        val visitId = _workflowState.value?.visitId
        val alreadyImpressed = if (visitId != null) {
            existing != null && impressedWorkflowVisitId == visitId
        } else {
            // A workflow step showing the default paywall has no visit: a theme or locale change is the same view.
            val existingFingerprint = existing?.presentationFingerprint()?.let {
                if (isWorkflowPresentation) {
                    it.copy(
                        localeIdentifier = targetFingerprint.localeIdentifier,
                        darkMode = targetFingerprint.darkMode,
                    )
                } else {
                    it
                }
            }
            impressedWorkflowVisitId == null && existingFingerprint == targetFingerprint
        }
        if (alreadyImpressed) {
            return
        }

        if (existing != null) {
            if (!isWorkflowPresentation) {
                track(PaywallEventType.CLOSE)
            }
            paywallPresentationData = null
        }

        val newData = createEventData() ?: return
        paywallPresentationData = newData
        impressedWorkflowVisitId = visitId
        track(PaywallEventType.IMPRESSION)
    }

    override fun trackExitOffer(exitOfferType: ExitOfferType, exitOfferingIdentifier: String) {
        val eventData = paywallPresentationData
        if (eventData == null) {
            Logger.e("Paywall event data is null, not tracking exit offer event")
            return
        }
        val exitOfferEventData = eventData.copy(
            exitOfferType = exitOfferType,
            exitOfferingIdentifier = exitOfferingIdentifier,
        )
        val event = PaywallEvent(
            creationData = PaywallEvent.CreationData(UUID.randomUUID(), Date()),
            data = exitOfferEventData,
            type = PaywallEventType.EXIT_OFFER,
        )
        purchases.track(event)
    }

    override fun trackComponentInteraction(data: PaywallComponentInteractionData) {
        val listener = listener
        val creationData = PaywallEvent.CreationData(UUID.randomUUID(), Date())
        val belongsToCurrentVisit = impressedWorkflowVisitId == _workflowState.value?.visitId
        val event = paywallPresentationData?.takeIf { belongsToCurrentVisit }?.let { eventData ->
            PaywallEvent(
                creationData = creationData,
                data = eventData,
                type = PaywallEventType.COMPONENT_INTERACTION,
                componentInteraction = data,
            )
        }
        val workflow = currentWorkflow
        val isNonPaywallStep = workflow != null && !currentWorkflowStepTracksPaywallEvents
        val flowEvent = runCatching {
            if (workflow != null && isNonPaywallStep) {
                data.toFlowEvent(creationData, workflow)
            } else {
                event?.toFlowEvent(workflow)
            }
        }.onFailure { Logger.e("Failed to create the flow event for a component interaction", it) }.getOrNull()
        if (event != null) {
            if (!data.isWorkflowButton) {
                purchases.track(event)
                listener?.notifyInteraction(event)
            }
        } else if (!isNonPaywallStep) {
            Logger.e("Paywall event data is null, not tracking paywall component interaction")
        }
        flowEvent?.let { listener?.notifyFlowEvent(it) }
    }

    private val PaywallComponentInteractionData.isWorkflowButton: Boolean
        get() = componentType == PaywallComponentType.BUTTON &&
            componentValue == ButtonComponentInteraction.WORKFLOW_VALUE

    private fun PaywallListener.notifyInteraction(event: PaywallEvent) {
        runCatching { onInteraction(event.toInteractionEvent()) }
            .onFailure { Logger.e("PaywallListener.onInteraction threw", it) }
    }

    private fun PaywallComponentInteractionData.toFlowEvent(
        creationData: PaywallEvent.CreationData,
        workflow: PublishedWorkflow,
    ): FlowEvent? {
        val step = currentWorkflowStep ?: return null
        return toFlowEvent(creationData, workflow, step.id, workflowTraceId, localeIdentifierForStep(step.id))
    }

    override suspend fun handleRestorePurchases() = runExclusiveAction { performRestore() }

    @Suppress("NestedBlockDepth", "CyclomaticComplexMethod", "LongMethod")
    private suspend fun performRestore() {
        val controller = checkpointGateController
        val generation = presentationGeneration
        val appUserId = options.checkpointGateContext?.let { purchases.appUserID }
        val shouldResume = suspendCancellableCoroutine { continuation ->
            Logger.d("Restore Purchases Initiated… waiting for listener.onRestoreInitiated to proceed.")
            listener?.onRestoreInitiated { shouldResume ->
                continuation.safeResume(shouldResume)
            } ?: continuation.safeResume(true)
        }

        val detail = if (shouldResume) "will" else "will not"
        Logger.d("Restore Purchases gate complete. The SDK **$detail** attempt to restore purchases.")

        if (!shouldResume) {
            return
        }
        try {
            val customRestoreHandler: (suspend (CustomerInfo) -> PurchaseLogicResult)? =
                purchaseLogic?.let { it::performRestore }

            when (purchases.purchasesAreCompletedBy) {
                PurchasesAreCompletedBy.MY_APP -> {
                    checkNotNull(customRestoreHandler) {
                        "myAppPurchaseLogic must not be null when purchases.purchasesAreCompletedBy " +
                            "is PurchasesAreCompletedBy.MY_APP"
                    }
                    val customerInfo = purchases.awaitCustomerInfo()
                    when (val result = customRestoreHandler(customerInfo)) {
                        is PurchaseLogicResult.Success -> {
                            val updatedCustomerInfo = purchases.awaitSyncPurchases()
                            completePurchaseOrRestore(
                                updatedCustomerInfo,
                                isPurchase = false,
                                controller,
                                generation,
                                appUserId,
                            )
                        }
                        is PurchaseLogicResult.Cancellation -> {
                            // silently ignore
                        }
                        is PurchaseLogicResult.Error -> {
                            result.errorDetails?.let { errorReporter.onActionError(it) }
                        }
                    }
                }

                PurchasesAreCompletedBy.REVENUECAT -> {
                    listener?.onRestoreStarted()
                    if (customRestoreHandler != null) {
                        Logger.w(
                            "myAppPurchaseLogic expected be null when " +
                                "purchases.purchasesAreCompletedBy is .REVENUECAT.\n" +
                                "myAppPurchaseLogic.performRestore will not be executed.",
                        )
                    }
                    val customerInfo = purchases.awaitRestore()
                    Logger.i("Restore purchases successful: $customerInfo")
                    completePurchaseOrRestore(customerInfo, isPurchase = false, controller, generation, appUserId) {
                        listener?.onRestoreCompleted(customerInfo)
                    }
                }

                else -> {
                    Logger.e("Unsupported purchase completion type: ${purchases.purchasesAreCompletedBy}")
                }
            }
        } catch (e: PurchasesException) {
            Logger.e("Error restoring purchases: $e")
            listener?.onRestoreError(e.error)
            errorReporter.onActionError(e.error)
        }
    }

    override suspend fun handlePackagePurchase(activity: Activity, pkg: Package?, resolvedOffer: ResolvedOffer?) =
        runExclusiveAction { performPackagePurchase(activity, pkg, resolvedOffer) }

    private suspend fun performPackagePurchase(activity: Activity, pkg: Package?, resolvedOffer: ResolvedOffer?) {
        when (val currentState = _state.value) {
            is PaywallState.Loaded.Legacy -> {
                val selectedPackage = currentState.selectedPackage.value
                performPurchase(
                    activity = activity,
                    packageToPurchase = selectedPackage.rcPackage,
                    subscriptionOption = null,
                )
            }
            is PaywallState.Loaded.Components -> {
                val selectedPackageInfo = pkg?.let {
                    PaywallState.Loaded.Components.SelectedPackageInfo(
                        rcPackage = it,
                        resolvedOffer = resolvedOffer,
                        uniqueId = it.identifier,
                        offerEligibility = calculateOfferEligibility(resolvedOffer, it),
                    )
                } ?: currentState.selectedPackageInfo
                val productChangeConfig = currentState.offering.paywallComponents?.dataOrNull?.productChangeConfig
                performPurchaseIfNecessary(activity, selectedPackageInfo, productChangeConfig)
            }
            is PaywallState.Error,
            is PaywallState.Loading,
            -> Logger.e("Unexpected state trying to purchase package: $currentState")
        }
    }

    private suspend fun performPurchaseIfNecessary(
        activity: Activity,
        packageInfo: PaywallState.Loaded.Components.SelectedPackageInfo?,
        productChangeConfig: ProductChangeConfig?,
    ) {
        if (packageInfo == null) {
            Logger.w("Ignoring purchase request as no package is selected")
        } else {
            performPurchase(
                activity = activity,
                packageToPurchase = packageInfo.rcPackage,
                productChangeConfig = productChangeConfig,
                subscriptionOption = packageInfo.resolvedOffer?.subscriptionOption,
            )
        }
    }

    @Suppress("LongMethod", "NestedBlockDepth", "CyclomaticComplexMethod")
    private suspend fun performPurchase(
        activity: Activity,
        packageToPurchase: Package,
        productChangeConfig: ProductChangeConfig? = null,
        subscriptionOption: SubscriptionOption?,
    ) {
        val controller = checkpointGateController
        val generation = presentationGeneration
        val appUserId = options.checkpointGateContext?.let { purchases.appUserID }
        // Call onPurchasePackageInitiated and wait for resume() to be called

        val shouldResume = suspendCancellableCoroutine { continuation ->
            listener?.onPurchasePackageInitiated(packageToPurchase) { shouldResume ->
                continuation.safeResume(shouldResume)
            } ?: continuation.safeResume(true)
        }

        if (!shouldResume) {
            Logger.d("Purchase cancelled listener.onPurchasePackageInitiated returned false")
            return
        }

        try {
            trackPaywallPurchaseInitiated(packageToPurchase)

            val productChangeInfo = productChangeConfig?.let {
                productChangeCalculator.calculateProductChangeInfo(packageToPurchase, it)
            }

            when (purchases.purchasesAreCompletedBy) {
                PurchasesAreCompletedBy.MY_APP -> {
                    val myAppPurchaseLogic = checkNotNull(purchaseLogic) {
                        "myAppPurchaseLogic must not be null when purchases.purchasesAreCompletedBy " +
                            "is PurchasesAreCompletedBy.MY_APP"
                    }
                    val purchaseParams = PaywallPurchaseLogicParams(
                        rcPackage = packageToPurchase,
                        productChange = productChangeInfo?.let {
                            ProductChange(
                                oldProductId = it.oldProductId,
                                replacementMode = it.replacementMode,
                            )
                        },
                        subscriptionOption = subscriptionOption,
                    )
                    val result = myAppPurchaseLogic.performPurchase(activity, purchaseParams)
                    when (result) {
                        is PurchaseLogicResult.Success -> {
                            val customerInfo = purchases.awaitSyncPurchases()
                            completePurchaseOrRestore(
                                customerInfo,
                                isPurchase = true,
                                controller,
                                generation,
                                appUserId,
                            )
                        }
                        is PurchaseLogicResult.Cancellation -> {
                            trackPaywallCancel()
                        }
                        is PurchaseLogicResult.Error -> {
                            result.errorDetails?.let {
                                trackPaywallPurchaseError(packageToPurchase, it)
                                errorReporter.onActionError(it)
                            }
                        }
                    }
                }
                PurchasesAreCompletedBy.REVENUECAT -> {
                    listener?.onPurchaseStarted(packageToPurchase)
                    if (purchaseLogic != null) {
                        Logger.e(
                            "myAppPurchaseLogic expected to be null " +
                                "when purchases.purchasesAreCompletedBy is .REVENUECAT. \n" +
                                "myAppPurchaseLogic.performPurchase will not be executed.",
                        )
                    }

                    // Use subscription option from resolved offer if available, otherwise use package
                    val purchaseParamsBuilder = if (subscriptionOption != null) {
                        PurchaseParams.Builder(activity, subscriptionOption)
                            .presentedOfferingContext(packageToPurchase.presentedOfferingContext)
                    } else {
                        PurchaseParams.Builder(activity, packageToPurchase)
                    }

                    if (productChangeInfo != null) {
                        Logger.d(
                            "Performing product change from ${productChangeInfo.oldProductId} " +
                                "with mode ${productChangeInfo.replacementMode}",
                        )
                        purchaseParamsBuilder
                            .oldProductId(productChangeInfo.oldProductId)
                            .replacementMode(productChangeInfo.replacementMode)
                    }

                    val purchaseResult = purchases.awaitPaywallPurchase(
                        purchaseParamsBuilder,
                        checkoutCancellationCallback(activity),
                    )
                    completePurchaseOrRestore(
                        purchaseResult.customerInfo,
                        isPurchase = true,
                        controller,
                        generation,
                        appUserId,
                    ) {
                        listener?.onPurchaseCompleted(purchaseResult.customerInfo, purchaseResult.storeTransaction)
                    }
                }
                else -> {
                    Logger.e("Unsupported purchase completion type: ${purchases.purchasesAreCompletedBy}")
                }
            }
        } catch (e: PurchasesException) {
            if (e.code == PurchasesErrorCode.PurchaseCancelledError) {
                trackPaywallCancel()
                listener?.onPurchaseCancelled()
            } else {
                trackPaywallPurchaseError(packageToPurchase, e.error)
                listener?.onPurchaseError(e.error)
                errorReporter.onActionError(e.error)
            }
        }
    }

    private fun checkoutCancellationCallback(activity: Activity): () -> Unit {
        val sdk = checkpointPurchases ?: return {}
        val checkout = CheckoutAttempt(sdk.appUserID, activity.taskId, originatingPaywallVisibility())
        return { sdk.checkpointsManager.standardCheckpointCoordinator?.checkoutCancelled(sdk, checkout) }
    }

    private fun originatingPaywallVisibility(): () -> Boolean {
        val token = checkoutPresentationToken ?: return { false }
        val paywall = WeakReference(this)
        return { paywall.get()?.checkoutPresentationToken === token }
    }

    private fun validateState() {
        if (purchases.purchasesAreCompletedBy == PurchasesAreCompletedBy.MY_APP && options.purchaseLogic == null) {
            _state.value = PaywallState.Error(
                "myAppPurchaseLogic is null, but is required when purchases.purchasesAreCompletedBy is " +
                    ".MY_APP. App purchases will not be successful.",
            )
        }
    }
    private fun updateState() {
        if (shouldReloadStateOnNextPresentation) return

        cancelStateUpdate()
        updateStateJob = viewModelScope.launch {
            try {
                updateStateFromOffering(options.offeringSelection)
            } catch (e: PurchasesException) {
                updateExitOfferData(ExitOfferData.Unavailable())
                _state.value = PaywallState.Error(
                    "Error ${e.code.code}: ${e.code.description}",
                    e.error,
                )
            }
        }
    }

    private suspend fun updateStateFromOffering(offeringSelection: OfferingSelection) {
        workflowLoadError = null

        // Injected workflow (e.g. mobile app preview): render locally, no /workflows fetch.
        if (presentInjectedWorkflowIfNeeded(offeringSelection)) {
            return
        }

        val resolvedOfferingSelection = resolveOfferingSelection(offeringSelection)
        var selectedOffering = resolvedOfferingSelection.selectedOffering
        var offeringsForExitOfferLookup = resolvedOfferingSelection.offeringsForExitOfferLookup

        // Every non-legacy paywall is served through the workflows path. `offering.paywall == null` is the
        // durable marker of a non-legacy (workflow) paywall: a legacy v1 paywall always carries
        // `offering.paywall`, and that field stays even after `paywallComponents` is removed and all V2
        // paywalls move to workflows. We deliberately do NOT gate on `paywallComponents`, which is going away.
        val workflowOffering = selectedOffering
        if (workflowOffering != null && workflowOffering.paywall == null) {
            val developerProvidedOffering = (offeringSelection as? OfferingSelection.OfferingType)?.offeringType
            val outcome = presentWorkflowOrResolveFallback(
                workflowOffering,
                offeringsForExitOfferLookup,
                developerProvidedOffering,
            )
            when (outcome) {
                WorkflowOutcome.Presented -> return
                is WorkflowOutcome.Fallback -> {
                    selectedOffering = outcome.offering
                    offeringsForExitOfferLookup = outcome.offerings
                }
            }
        }

        val exitOfferingId = selectedOffering?.paywallComponents?.dataOrNull?.exitOffers?.dismiss?.offeringId

        val offerings = offeringsForExitOfferLookup
        updateExitOfferData(
            if (exitOfferingId != null && offerings != null) {
                ExitOfferData.Configured(
                    offeringId = exitOfferingId,
                    offerings = WorkflowOfferings(offerings, developerProvidedOffering = null),
                )
            } else {
                ExitOfferData.Unavailable()
            },
        )
        updatePaywallState(selectedOffering)
    }

    private fun presentInjectedWorkflowIfNeeded(offeringSelection: OfferingSelection): Boolean {
        val injectedWorkflow = options.injectedWorkflow ?: return false
        val offerings = options.injectedWorkflowOfferings ?: Offerings(current = null, all = emptyMap())
        startWorkflowPresentation(
            injectedWorkflow,
            options.injectedWorkflowUiConfig,
            offerings,
            offeringSelection.offering?.presentedOfferingContext,
            options.injectedWorkflowBlobRef,
        )
        return true
    }

    private sealed interface WorkflowOutcome {
        /** The workflow was presented; the caller should stop and not render an offerings paywall. */
        object Presented : WorkflowOutcome

        /** Render the offering's own paywall using [offering] and [offerings] instead of a workflow. */
        data class Fallback(val offering: Offering, val offerings: Offerings?) : WorkflowOutcome
    }

    /**
     * Resolves [workflowOffering] to its workflow and either presents it or decides how to fall back: a
     * workflowless offering renders its own paywall, an unreadable workflows topic or a workflow that can't be
     * loaded renders the default paywall, and a workflow that is only an offering step (a checkpoint's terminal
     * offering) has no UI of its own, so the offering renders its own paywall as well.
     */
    @Suppress("ReturnCount")
    private suspend fun presentWorkflowOrResolveFallback(
        workflowOffering: Offering,
        preloadedOfferings: Offerings?,
        developerProvidedOffering: Offering?,
    ): WorkflowOutcome {
        when (val resolution = purchases.resolveWorkflowForPresentation(workflowOffering)) {
            is WorkflowResolution.Found -> {
                try {
                    return presentWorkflow(
                        resolution.workflowId,
                        workflowOffering,
                        preloadedOfferings,
                        developerProvidedOffering,
                    )
                } catch (e: PurchasesException) {
                    Logger.e(
                        "Paywalls: Workflow '${resolution.workflowId}' for offering '${workflowOffering.identifier}' " +
                            "could not be loaded. Falling back to the default paywall.",
                        e,
                    )
                    workflowLoadError = PaywallValidationError.WorkflowFailedToLoad(
                        offeringId = workflowOffering.identifier,
                        reason = e.underlyingErrorMessage ?: e.message,
                    )
                    clearWorkflowState()
                    return WorkflowOutcome.Fallback(workflowOffering, preloadedOfferings)
                }
            }
            WorkflowResolution.NoWorkflow -> {
                // The workflows topic was readable and this offering genuinely has no workflow, so render its
                // regular or default paywall. A prior render on this ViewModel may have been a successful
                // workflow, leaving _workflowState non-null; InternalPaywall renders the workflow UI whenever
                // workflowState is non-null, so clear it or the stale workflow would mask the offerings fallback.
                clearWorkflowState()
                return WorkflowOutcome.Fallback(workflowOffering, preloadedOfferings)
            }
            WorkflowResolution.Unavailable -> {
                // The workflows topic could not be read for a transient reason (e.g. a network failure) with
                // nothing cached, so whether this offering has a workflow is unknown. Rather than surfacing an
                // error, degrade to the offering's default paywall. The offering's components were skipped
                // during the workflows-enabled parse, so validatedPaywall renders the default template.
                Logger.w(
                    "Paywalls: Workflows topic unavailable for offering '${workflowOffering.identifier}' " +
                        "(transient failure). Falling back to the default paywall.",
                )
                clearWorkflowState()
                return WorkflowOutcome.Fallback(workflowOffering, preloadedOfferings)
            }
        }
    }

    private suspend fun presentWorkflow(
        workflowId: String,
        offering: Offering,
        preloadedOfferings: Offerings?,
        developerProvidedOffering: Offering?,
    ): WorkflowOutcome = coroutineScope {
        val workflowDeferred = async { purchases.awaitGetWorkflow(workflowId) }
        val uiConfigDeferred = async { purchases.awaitGetUiConfig() }
        val offeringsDeferred = async { preloadedOfferings ?: purchases.awaitOfferings() }
        val workflowBlobRefDeferred = async { purchases.awaitWorkflowBlobRef(workflowId) }
        val workflow = workflowDeferred.await()
        if (workflow.steps[workflow.initialStepId]?.isOfferingStep == true) {
            Logger.d(
                "Paywalls: Workflow '$workflowId' for offering '${offering.identifier}' is an offering workflow. " +
                    "Presenting the offering's own paywall.",
            )
            uiConfigDeferred.cancel()
            offeringsDeferred.cancel()
            workflowBlobRefDeferred.cancel()
            clearWorkflowState()
            return@coroutineScope WorkflowOutcome.Fallback(offering, preloadedOfferings)
        }
        workflow.initialStepError()?.let { reason ->
            throw PurchasesException(PurchasesError(PurchasesErrorCode.ConfigurationError, reason))
        }
        startWorkflowPresentation(
            workflow,
            uiConfigDeferred.await(),
            offeringsDeferred.await(),
            offering.presentedOfferingContext,
            workflowBlobRefDeferred.await(),
            developerProvidedOffering,
        )
        WorkflowOutcome.Presented
    }

    @Suppress("ReturnCount")
    private fun PublishedWorkflow.initialStepError(): String? {
        val step = steps[initialStepId] ?: return "Initial step '$initialStepId' not found in workflow '$id'"
        if (initialBranch != null) return null
        val screenId = step.screenId ?: return "Step '${step.id}' has no screen_id in workflow '$id'"
        return if (screenId in screens) null else "Screen '$screenId' not found in workflow '$id'"
    }

    private suspend fun resolveOfferingSelection(offeringSelection: OfferingSelection): ResolvedOfferingSelection =
        when (offeringSelection) {
            is OfferingSelection.OfferingType -> {
                val hasExitOffer = offeringSelection.offeringType.paywallComponents
                    ?.dataOrNull?.exitOffers?.dismiss?.offeringId != null
                val offerings = if (hasExitOffer) {
                    try {
                        purchases.awaitOfferings()
                    } catch (e: PurchasesException) {
                        Logger.w("Paywalls: Failed to fetch offerings for exit offer preloading: ${e.message}")
                        null
                    }
                } else {
                    null
                }
                ResolvedOfferingSelection(
                    selectedOffering = offeringSelection.offeringType,
                    offeringsForExitOfferLookup = offerings,
                )
            }
            is OfferingSelection.IdAndPresentedOfferingContext -> {
                val offerings = purchases.awaitOfferings()
                val presentedOfferingContext = offeringSelection.presentedOfferingContext
                val offering = offerings[offeringSelection.offeringId] ?: offerings.current
                val offeringWithContext = presentedOfferingContext?.let {
                    offering?.copy(presentedOfferingContext)
                } ?: offering
                ResolvedOfferingSelection(
                    selectedOffering = offeringWithContext,
                    offeringsForExitOfferLookup = offerings,
                )
            }

            is OfferingSelection.None -> {
                val offerings = purchases.awaitOfferings()
                ResolvedOfferingSelection(
                    selectedOffering = offerings.current,
                    offeringsForExitOfferLookup = offerings,
                )
            }
        }

    private fun updatePaywallState(currentOffering: Offering?) {
        if (currentOffering == null) {
            _state.value = PaywallState.Error(
                "You do not have a current offering configured in the RevenueCat dashboard.",
            )
        } else {
            val stateStore = standaloneStateStore
                ?: PaywallStateStore(emptyMap()).also { standaloneStateStore = it }
            _state.value = calculateState(
                currentOffering,
                _colorScheme.value,
                purchases.storefrontCountryCode,
                options.mode,
                stateStore = stateStore,
            )
        }
    }

    internal fun startWorkflowPresentationFromResult(
        workflow: PublishedWorkflow,
        offerings: Offerings,
        presentedOfferingContext: PresentedOfferingContext?,
        uiConfig: UiConfig = emptyUiConfig(),
        workflowBlobRef: String? = null,
    ) {
        cancelStateUpdate()
        startWorkflowPresentation(workflow, uiConfig, offerings, presentedOfferingContext, workflowBlobRef)
    }

    @Suppress("ReturnCount", "LongParameterList")
    private fun startWorkflowPresentation(
        workflow: PublishedWorkflow,
        uiConfig: UiConfig,
        offerings: Offerings,
        presentedOfferingContext: PresentedOfferingContext?,
        workflowBlobRef: String?,
        developerProvidedOffering: Offering? = null,
    ) {
        val initialStep = workflow.steps[workflow.initialStepId]
        if (initialStep == null) {
            updateExitOfferData(ExitOfferData.Unavailable())
            _state.value = PaywallState.Error(
                "Initial step '${workflow.initialStepId}' not found in workflow '${workflow.id}'",
            )
            return
        }

        // Close the lifecycle of any step the user was already on before starting a new presentation.
        // Uses the old currentWorkflow and _workflowState before either is mutated below.
        trackCurrentWorkflowStepCompleted()

        // Built fresh per presentation so a developer instance from a previous one never leaks into a new one.
        val workflowOfferings = WorkflowOfferings(offerings, developerProvidedOffering)
        if (currentWorkflow == null) workflowCompletedInSession = false
        currentWorkflow = workflow
        currentWorkflowBlobRef = workflowBlobRef
        currentWorkflowUiConfig = uiConfig
        currentWorkflowOfferings = workflowOfferings
        currentWorkflowPresentedOfferingContext = presentedOfferingContext
        workflowEntryCheckpointIdentifier = options.injectedWorkflowCheckpointIdentifier
            .takeIf { workflow == options.injectedWorkflow }
            ?: presentedOfferingContext?.checkpointIdentifier
        workflowNavigator = WorkflowNavigator(workflow)
        resolvedInitialStepId = null
        val dismissExitOffer = workflow.dismissExitOffer
        updateExitOfferData(
            dismissExitOffer?.let {
                ExitOfferData.Configured(
                    offeringId = it.offeringId,
                    offerings = workflowOfferings,
                    triggeringWorkflowStepId = it.stepId,
                )
            } ?: ExitOfferData.Unavailable(),
        )

        val stepWithPackagesId = workflow.singleStepFallbackId
        if (stepWithPackagesId != null && workflow.steps[stepWithPackagesId] == null) {
            Logger.w("Workflow singleStepFallbackId '$stepWithPackagesId' not found in steps")
        }
        buildWorkflowStates(
            workflow = workflow,
            uiConfig = uiConfig,
            offerings = workflowOfferings,
            presentedOfferingContext = presentedOfferingContext,
            currentStep = initialStep,
            isNewWorkflowImpression = true,
        )
    }

    /**
     * Rebuilds workflow step states with the current presentation settings without resetting the navigator position.
     * Used when colors or locales change while a workflow paywall is active.
     */
    @Suppress("ReturnCount")
    private fun rebuildWorkflowStepStates() {
        val workflow = currentWorkflow ?: return
        val offerings = currentWorkflowOfferings ?: return
        val currentStep = workflowNavigator?.currentStep ?: return
        buildWorkflowStates(
            workflow = workflow,
            uiConfig = currentWorkflowUiConfig,
            offerings = offerings,
            presentedOfferingContext = currentWorkflowPresentedOfferingContext,
            currentStep = currentStep,
            isNewWorkflowImpression = false,
        )
    }

    private fun initialWorkflowTraceId(
        workflow: PublishedWorkflow,
        presentedOfferingContext: PresentedOfferingContext?,
    ): String = options.injectedWorkflowTraceId.takeIf { workflow == options.injectedWorkflow }
        ?: presentedOfferingContext?.traceId
        ?: UUID.randomUUID().toString()

    /**
     * Clears any cached workflow step states and builds the state for [currentStep] (plus the
     * package-bearing step, if different) so the UI can render the paywall. Also kicks off
     * pre-warming of the remaining steps' caches.
     */
    private fun buildWorkflowStates(
        workflow: PublishedWorkflow,
        uiConfig: UiConfig,
        offerings: WorkflowOfferings,
        presentedOfferingContext: PresentedOfferingContext?,
        currentStep: WorkflowStep,
        isNewWorkflowImpression: Boolean,
    ) {
        preWarmJob?.cancel()
        workflowStepStateCache.clear()
        _workflowState.value = null
        prepareWorkflowImpression(workflow, presentedOfferingContext, isNewWorkflowImpression)

        // A rebuild during the wait is still the wait: keep the skeleton, but do not resolve again.
        val awaitingInitialStep = isNewWorkflowImpression || initialStepJob?.isActive == true
        val unresolvedInitialBranch = workflow.initialBranch?.takeIf { awaitingInitialStep }
        // A gated first step waits on the customer's entitlements, so a customer who already passes never sees it.
        val showsSkeleton = unresolvedInitialBranch != null || awaitsInitialGate(currentStep, awaitingInitialStep)

        // Pre-compute the package step so its default package is available in cache
        // for early packageless steps to use as context. The skeleton caches nothing, so the step it
        // replaces still needs this even when it is the current step.
        val stepWithPackages = workflow.singleStepFallbackId?.let { workflow.steps[it] }
        if (stepWithPackages != null && (showsSkeleton || stepWithPackages.id != currentStep.id)) {
            buildStateFromStep(
                stepWithPackages,
                workflow,
                uiConfig,
                offerings,
                presentedOfferingContext,
                shouldApplyState = false,
            )
        }
        // A rebuild is the same visit, so re-resolving there could route the step somewhere else. The
        // skeleton resolves nothing: its answers belong to a step the branch may route away from.
        if (isNewWorkflowImpression && !showsSkeleton) resolveBranchesFor(currentStep)
        if (showsSkeleton) {
            // The step to show is not known yet, so the fallback renders as a skeleton.
            buildStateFromStep(
                currentStep,
                workflow,
                uiConfig,
                offerings,
                presentedOfferingContext,
                skeleton = true,
            )
            if (isNewWorkflowImpression) {
                resolveInitialStep(unresolvedInitialBranch, workflow, uiConfig, offerings, presentedOfferingContext)
            }
            return
        }
        buildStateFromStep(currentStep, workflow, uiConfig, offerings, presentedOfferingContext)
        if (isNewWorkflowImpression && _workflowState.value != null) {
            trackWorkflowStepStarted(
                step = currentStep,
                fromStepId = null,
                entryReason = WorkflowStepEntryReason.START,
            )
        }
        preWarmWorkflowStepCache(workflow, uiConfig, offerings, presentedOfferingContext)
    }

    private fun prepareWorkflowImpression(
        workflow: PublishedWorkflow,
        presentedOfferingContext: PresentedOfferingContext?,
        isNewWorkflowImpression: Boolean,
    ) {
        if (!isNewWorkflowImpression) return

        packageSelectionsToRestore.clear()
        workflowVisitId++
        workflowTraceId = initialWorkflowTraceId(workflow, presentedOfferingContext)
        // Fresh presentation: seed the shared store from every screen, sorted by id, so the build order
        // never decides which declaration of a key wins.
        // Rebuilds (navigation, color change) reuse the existing store so values persist across screens.
        currentWorkflowStateStore = PaywallStateStore(workflow.mergedStateDeclarations())
        checkpointGateController = CheckpointWorkflowGateController()
        checkpointGateController.reset(options.checkpointGateContext)
    }

    private fun awaitsInitialGate(step: WorkflowStep, awaitingInitialStep: Boolean): Boolean =
        awaitingInitialStep && checkpointGateController.isGated(step)

    /**
     * The one resolve the UI waits on. Nothing renders until the first step is known: its [branch], if any, is
     * resolved, and then its gate, if any, is evaluated.
     */
    private fun resolveInitialStep(
        branch: WorkflowTriggerAction.Branch?,
        workflow: PublishedWorkflow,
        uiConfig: UiConfig,
        offerings: WorkflowOfferings,
        presentedOfferingContext: PresentedOfferingContext?,
    ) {
        val navigator = workflowNavigator ?: return
        initialStepJob?.cancel()
        if (!markInitialGate(branch, navigator.currentStep)) return
        initialStepJob = viewModelScope.launch {
            if (navigator !== workflowNavigator) return@launch
            if (branch != null) {
                val stepId = purchases.resolveBranch(
                    branch,
                    options.customVariables.mapValues { (_, value) -> value.asRulesDimensionValue },
                    workflowEntryCheckpointIdentifier,
                )
                ensureActive()
                if (navigator !== workflowNavigator) return@launch
                navigator.enterInitialStep(stepId)
            }
            val step = navigator.currentStep ?: return@launch
            resolvedInitialStepId = step.id
            if (branch != null && !markGateReached(step)) return@launch
            if (!enterGatedStep(step)) return@launch
            resolveBranchesFor(step)
            buildStateFromStep(step, workflow, uiConfig, offerings, presentedOfferingContext)
            if (_workflowState.value != null) {
                trackWorkflowStepStarted(
                    step = step,
                    fromStepId = null,
                    entryReason = WorkflowStepEntryReason.START,
                )
            }
            preWarmWorkflowStepCache(workflow, uiConfig, offerings, presentedOfferingContext)
        }
    }

    private fun markInitialGate(branch: WorkflowTriggerAction.Branch?, step: WorkflowStep?): Boolean {
        if (branch == null) return step?.let(::markGateReached) ?: true
        val controller = checkpointGateController
        val generation = presentationGeneration
        // The destination may enforce a gate, so block passage before branch resolution starts.
        controller.markInitialBranchPending()
        return ownsPresentation(controller, generation)
    }

    private fun markGateReached(step: WorkflowStep): Boolean {
        val controller = checkpointGateController
        val generation = presentationGeneration
        // Until its customer's entitlements are known, a reached gate fails closed.
        controller.evaluate(step, emptySet())
        // Reporting the unresolved outcome can replace the presentation through host code.
        return ownsPresentation(controller, generation)
    }

    /** Nothing waits on this: until it lands, a branch takes its fallback. */
    private fun resolveBranchesFor(step: WorkflowStep) {
        val navigator = workflowNavigator ?: return
        // Abandons the previous step's resolve, so every visit routes on its own answer.
        branchResolveJob?.cancel()
        if (step.triggerActions.values.none { it is WorkflowTriggerAction.Branch }) return
        branchResolveJob = viewModelScope.launch {
            val resolved = purchases.resolveBranches(
                step,
                options.customVariables.mapValues { (_, value) -> value.asRulesDimensionValue },
                workflowEntryCheckpointIdentifier,
            )
            // Cancellation is cooperative, so a cancelled job still reaches this line.
            ensureActive()
            navigator.recordResolvedBranches(resolved, step.id)
        }
    }

    /**
     * A step without an offering cannot attribute a paywall event. The skeleton is not a screen the
     * user reached. Neither records an impression. A step showing the default paywall does.
     */
    private fun tracksPaywallEvents(
        state: PaywallState,
        step: WorkflowStep,
        workflow: PublishedWorkflow,
        skeleton: Boolean,
    ): Boolean {
        val hasOffering = when (state) {
            is PaywallState.Loaded.Components -> state.workflowScreen?.hasOffering != false
            // The default paywall carries no workflow screen: a step without an offering has the placeholder's
            // empty identifier.
            is PaywallState.Loaded.Legacy -> state.offering.identifier.isNotEmpty()
            else -> false
        }
        return !skeleton && hasOffering && step.tracksPaywallEvents(workflow)
    }

    /**
     * Enters [step] through its gate. A step without an enforced gate is entered right away. A gated step waits
     * for the customer's entitlements, read now (normally from the cache): [enter] runs if the gate blocks, and
     * the checkpoint completes without showing the step if it passes. Further workflow actions are ignored until
     * then, and back navigation abandons the entry.
     */
    private fun enterThroughGate(step: WorkflowStep, enter: () -> Unit) {
        gateEntryJob?.cancel()
        if (!checkpointGateController.isGated(step)) {
            enter()
            return
        }
        if (!markGateReached(step)) return
        gateEntryJob = viewModelScope.launch {
            if (enterGatedStep(step)) enter()
        }
    }

    /**
     * Reads the customer's entitlements and evaluates [step]'s gate. Returns true when the step should be shown:
     * it is not gated, or its gate blocks. A customer read that fails blocks, so the gate fails closed.
     */
    @Suppress("ReturnCount")
    private suspend fun enterGatedStep(step: WorkflowStep): Boolean {
        val controller = checkpointGateController
        if (!controller.isGated(step)) return true
        val generation = presentationGeneration
        val appUserId = purchases.appUserID
        val activeEntitlementIds = try {
            purchases.awaitCustomerInfo(CacheFetchPolicy.CACHED_OR_FETCHED).entitlements.active.keys
        } catch (e: PurchasesException) {
            Logger.e("Workflow gate on step '${step.id}' could not read the customer's entitlements: ${e.error}")
            emptySet()
        }
        currentCoroutineContext().ensureActive()
        if (!ownsPresentation(controller, generation)) return false
        // A response still belongs to the user who started the read, even if logIn/logOut finished meanwhile.
        val currentEntitlementIds = activeEntitlementIds.takeIf { purchases.appUserID == appUserId } ?: emptySet()
        val decision = controller.evaluate(step, currentEntitlementIds)
        // The gate outcome callback is host-facing and can replace the presentation.
        if (!ownsPresentation(controller, generation)) return false
        if (decision == WorkflowGateDecision.PASSED) {
            completeCheckpointWorkflowGate(controller, generation)
            return false
        }
        return true
    }

    private fun completePurchaseOrRestore(
        customerInfo: CustomerInfo,
        isPurchase: Boolean,
        controller: CheckpointWorkflowGateController,
        generation: Int,
        appUserId: String?,
        onCompleted: () -> Unit = {},
    ) {
        val identityChanged = appUserId != null && purchases.appUserID != appUserId
        if (!ownsPresentation(controller, generation) || identityChanged) {
            onCompleted()
            return
        }
        if (isPurchase) {
            _purchaseCompleted.value = true
            hideOpenSheet()
        }
        options.exitOfferOutcomeObserver?.invoke(customerInfo, isPurchase, displayedOffering)
        val decision = controller.update(customerInfo)
        if (completesWorkflow(decision, isPurchase) && ownsPresentation(controller, generation)) {
            workflowCompletedInSession = true
        }
        // Preserve completion accounting before a success listener can close the paywall.
        isDeliveringPurchaseOrRestoreCompletion = true
        try {
            onCompleted()
        } finally {
            isDeliveringPurchaseOrRestoreCompletion = false
        }
        // Either the gate outcome callback or the listener can replace this presentation.
        if (!ownsPresentation(controller, generation)) return
        when (decision) {
            WorkflowGateDecision.BLOCKED -> Unit
            WorkflowGateDecision.PASSED -> completeCheckpointWorkflowGate(controller, generation)
            WorkflowGateDecision.NOT_GATED -> {
                val shouldDismiss = isPurchase || shouldDisplayBlock?.invoke(customerInfo) == false
                // The display predicate is host code and can replace the presentation too.
                if (shouldDismiss && ownsPresentation(controller, generation)) {
                    workflowCompletedInSession = true
                    _purchaseCompleted.value = true
                    dismissAfterPurchaseOrRestore(customerInfo, isPurchase)
                }
            }
        }
    }

    private fun completesWorkflow(decision: WorkflowGateDecision, isPurchase: Boolean): Boolean = when (decision) {
        WorkflowGateDecision.BLOCKED -> false
        WorkflowGateDecision.PASSED -> true
        WorkflowGateDecision.NOT_GATED -> isPurchase || shouldDisplayBlock == null
    }

    private fun ownsPresentation(controller: CheckpointWorkflowGateController, generation: Int): Boolean =
        controller === checkpointGateController && generation == presentationGeneration

    private fun dismissAfterPurchaseOrRestore(customerInfo: CustomerInfo, isPurchase: Boolean) {
        if (purchases.purchasesAreCompletedBy == PurchasesAreCompletedBy.MY_APP) {
            val result = if (isPurchase) {
                PaywallResult.Purchased(customerInfo)
            } else {
                PaywallResult.Restored(customerInfo)
            }
            closePaywall(result)
        } else {
            trackCurrentWorkflowStepCompleted()
            endPresentationSession()
            options.dismissRequest()
        }
    }

    private fun completeCheckpointWorkflowGate(controller: CheckpointWorkflowGateController, generation: Int) {
        if (!ownsPresentation(controller, generation)) return
        trackCurrentWorkflowStepCompleted()
        endPresentationSession()
        val dismiss = options.dismissRequestWithExitOffering
        if (dismiss != null) {
            dismiss(null, null, PaywallDismissReason.CLOSE)
        } else {
            options.dismissRequest()
        }
    }

    private fun buildStateFromStep(
        step: WorkflowStep,
        workflow: PublishedWorkflow,
        uiConfig: UiConfig,
        offerings: WorkflowOfferings,
        presentedOfferingContext: PresentedOfferingContext?,
        fromStepId: String? = null,
        navigationDirection: NavigationDirection? = null,
        shouldApplyState: Boolean = true,
        skeleton: Boolean = false,
    ) {
        // Never cache the skeleton. The real step reuses this id once the branch resolves.
        val cached = workflowStepStateCache[step.id].takeUnless { skeleton }
        val newState = cached
            ?: computeStateForStep(
                step,
                workflow,
                uiConfig,
                offerings,
                presentedOfferingContext,
                // The skeleton shares no store: its declarations would shadow the routed screen's.
                currentWorkflowStateStore.takeUnless { skeleton },
                skeleton = skeleton,
            )
        if (cached == null && !skeleton && newState is PaywallState.Loaded.Components) {
            cacheStepState(step.id, newState)
        }
        // Apply the workflow's default package to all steps. setDefaultPackage is idempotent
        // so it is safe to call on every visit — it will only take effect the first time.
        // On steps with their own packages, ownSelection takes precedence over defaultPackageInfo.
        if (newState is PaywallState.Loaded.Components) {
            val defaultPackage = workflow.singleStepFallbackId
                ?.let { workflowStepStateCache[it]?.selectedPackageInfo }
            if (defaultPackage != null) {
                newState.setDefaultPackage(defaultPackage)
            }
        }
        if (!shouldApplyState) return
        currentWorkflowStepTracksPaywallEvents = tracksPaywallEvents(newState, step, workflow, skeleton)
        val pendingTransition = if (fromStepId != null && navigationDirection != null) {
            WorkflowPendingTransition(
                fromStepId = fromStepId,
                direction = navigationDirection,
                id = ++transitionIdCounter,
            )
        } else {
            null
        }
        if (newState !is PaywallState.Loaded.Components) {
            // The routed step decides. A broken fallback must not end a flow the audience routes past.
            if (!skeleton) failWorkflowPresentation(newState)
            return
        }
        // Set workflowState before _state so a recomposition that lands between the two writes
        // sees the workflow branch and the correct step, not the single-page branch.
        if (pendingTransition != null) workflowVisitId++
        _workflowState.value = WorkflowPaywallUiState(
            currentStepId = step.id,
            stepStates = workflowStepStateCache.toMap() + (step.id to newState),
            isSkeleton = skeleton,
            pendingTransition = pendingTransition,
            visitId = workflowVisitId,
        )
        _state.value = newState
    }

    // Clearing workflowState makes the UI fall through to the normal error path instead of entering workflow
    // mode with a currentStepId absent from stepStates; dismissing that error closes the paywall.
    private fun failWorkflowPresentation(errorState: PaywallState) {
        trackCurrentWorkflowLeft()
        updateExitOfferData(ExitOfferData.Unavailable())
        _workflowState.value = null
        _state.value = errorState
    }

    override fun onTransitionComplete(transitionId: Int) {
        val current = _workflowState.value ?: return
        if (current.pendingTransition?.id == transitionId) {
            _workflowState.value = current.copy(pendingTransition = null)
        }
    }

    /** Declarations of every screen, so a key two screens declare differently resolves the same way. */
    private fun PublishedWorkflow.mergedStateDeclarations(): Map<String, StateDeclaration> =
        screens.toSortedMap().values.fold(mutableMapOf()) { merged, screen ->
            screen.stateDeclarations?.forEach { (key, declaration) -> merged.putIfAbsent(key, declaration) }
            merged
        }

    private fun computeStateForStep(
        step: WorkflowStep,
        workflow: PublishedWorkflow,
        uiConfig: UiConfig,
        offerings: WorkflowOfferings,
        presentedOfferingContext: PresentedOfferingContext?,
        stateStore: PaywallStateStore?,
        skeleton: Boolean = false,
    ): PaywallState {
        val resolved = when (val resolution = resolveStep(step, workflow, offerings)) {
            is StepResolution.Invalid -> return resolution.toErrorState()
            is StepResolution.Ready -> resolution
        }
        val baseOffering = resolved.offering

        val paywallComponents =
            WorkflowScreenMapper.toPaywallComponents(resolved.screen, resolved.screenId, uiConfig, skeleton)
        // A step without an offering renders its screen against a package-less placeholder: the screen can still
        // use the workflow's default package as context, but has no packages of its own.
        val offering = Offering(
            identifier = baseOffering?.identifier ?: "",
            serverDescription = baseOffering?.serverDescription ?: "",
            metadata = baseOffering?.metadata ?: emptyMap(),
            availablePackages = baseOffering?.availablePackages ?: emptyList(),
            paywallComponents = paywallComponents,
            webCheckoutURL = baseOffering?.webCheckoutURL,
        )
        val offeringWithContext = presentedOfferingContext?.let { offering.copy(it) } ?: offering
        val presentedOffering = options.injectedWorkflowCheckpointIdentifier?.let {
            offeringWithContext.withPresentedCheckpointIdentifier(it, traceId = null)
        } ?: offeringWithContext

        return calculateState(
            offering = presentedOffering,
            colorScheme = _colorScheme.value,
            storefrontCountryCode = purchases.storefrontCountryCode,
            mode = options.mode,
            stateStore = stateStore,
            workflowScreen = WorkflowScreenContext(
                workflowId = workflow.id,
                stepId = step.id,
                stepType = step.type,
                screenType = step.stepScreenType,
                hasOffering = baseOffering != null,
            ),
        )
    }

    /**
     * Eagerly computes and caches states for the remaining workflow steps off the main thread,
     * so that navigating to them doesn't block on the heavy [calculateState] work.
     */
    private fun preWarmWorkflowStepCache(
        workflow: PublishedWorkflow,
        uiConfig: UiConfig,
        offerings: WorkflowOfferings,
        presentedOfferingContext: PresentedOfferingContext?,
    ) {
        // Capture on the main thread: cancellation is cooperative and can't stop an in-flight
        // computeStateForStep, so a late prewarm must not write into a store swapped in by a newer session.
        val stateStore = currentWorkflowStateStore
        // Dispatched to a later main-looper message: this can start inside composition (warm-cache init), and a
        // withContext that returns without suspending would otherwise write step state inside its snapshot.
        preWarmJob = viewModelScope.launch(Dispatchers.Main) {
            for ((stepId, step) in workflow.steps) {
                if (stepId in workflowStepStateCache) continue
                val computed = withContext(backgroundDispatcher) {
                    computeStateForStep(step, workflow, uiConfig, offerings, presentedOfferingContext, stateStore)
                }
                // A newer presentation may have swapped in a different session store while we computed.
                // Abandon this stale prewarm so we never cache a step bound to the old store.
                if (stateStore !== currentWorkflowStateStore) return@launch
                if (computed is PaywallState.Loaded.Components && stepId !in workflowStepStateCache) {
                    cacheStepState(stepId, computed)
                    computed.update(localeList = _lastLocaleList.value.toFrameworkLocaleList())
                    workflow.singleStepFallbackId
                        ?.let { workflowStepStateCache[it]?.selectedPackageInfo }
                        ?.let { computed.setDefaultPackage(it) }
                }
            }
            _workflowState.value = _workflowState.value?.copy(stepStates = workflowStepStateCache.toMap())
        }
    }

    @Suppress("ReturnCount")
    override fun handleWorkflowAction(componentId: String, triggerType: WorkflowTriggerType) {
        if (gateEntryJob?.isActive == true) return
        val navigator = workflowNavigator ?: return
        if (navigator.currentStep?.let(checkpointGateController::blocksForwardNavigation) == true) return
        val candidate = navigator.peekTriggerStep(componentId, triggerType) ?: return
        enterThroughGate(candidate) { navigateForward(navigator, candidate) }
    }

    @Suppress("ReturnCount")
    private fun navigateForward(
        navigator: WorkflowNavigator,
        candidate: WorkflowStep,
    ) {
        if (navigator !== workflowNavigator) return
        val workflow = currentWorkflow ?: return
        val offerings = currentWorkflowOfferings ?: return
        prepareStateForStep(candidate, workflow, offerings) ?: return
        val fromStep = navigator.currentStep
        val fromStepId = fromStep?.id
        // Branch resolution can finish during the gate read. Enter the checked destination from the tap.
        val newStep = navigator.navigateForward(candidate.id) ?: run {
            Logger.e("navigateForward returned null for a checked workflow step — this is a bug")
            return
        }
        resolveBranchesFor(newStep)
        buildStateFromStep(
            newStep,
            workflow,
            currentWorkflowUiConfig,
            offerings,
            currentWorkflowPresentedOfferingContext,
            fromStepId = fromStepId,
            navigationDirection = NavigationDirection.FORWARD,
        )
        trackWorkflowStepNavigation(
            fromStep = fromStep,
            toStep = newStep,
            entryReason = WorkflowStepEntryReason.FORWARD,
        )
    }

    @Suppress("ReturnCount")
    override fun handleBackNavigation(): Boolean {
        // Back is the user's latest intent: a gated step still waiting on its customer read is not entered.
        gateEntryJob?.cancel()
        val navigator = workflowNavigator ?: return false
        if (!navigator.canNavigateBack) return false
        if (currentWorkflow == null || currentWorkflowOfferings == null) return false
        val candidate = navigator.peekBackStep ?: return false
        enterThroughGate(candidate) { navigateBack(navigator, candidate) }
        return true
    }

    @Suppress("ReturnCount")
    private fun navigateBack(navigator: WorkflowNavigator, candidate: WorkflowStep) {
        if (navigator !== workflowNavigator) return
        val workflow = currentWorkflow ?: return
        val offerings = currentWorkflowOfferings ?: return
        prepareStateForStep(candidate, workflow, offerings) ?: return
        val fromStep = navigator.currentStep
        val fromStepId = fromStep?.id
        // navigateBack should not return null given canNavigateBack is true, but guard to be safe.
        val newStep = navigator.navigateBack() ?: run {
            Logger.e("navigateBack returned null after canNavigateBack was true — this is a bug")
            return
        }
        resolveBranchesFor(newStep)
        buildStateFromStep(
            newStep,
            workflow,
            currentWorkflowUiConfig,
            offerings,
            currentWorkflowPresentedOfferingContext,
            fromStepId = fromStepId,
            navigationDirection = NavigationDirection.BACKWARD,
        )
        trackWorkflowStepNavigation(
            fromStep = fromStep,
            toStep = newStep,
            entryReason = WorkflowStepEntryReason.BACK,
        )
    }

    private fun trackWorkflowStepNavigation(
        fromStep: WorkflowStep?,
        toStep: WorkflowStep,
        entryReason: WorkflowStepEntryReason,
    ) {
        // If _workflowState is null after buildStateFromStep, an error occurred and
        // StepCompleted was already fired inside buildStateFromStep.
        if (_workflowState.value == null) return

        fromStep?.let { from ->
            trackWorkflowStepCompleted(step = from, toStepId = toStep.id)
        }
        trackWorkflowStepStarted(
            step = toStep,
            fromStepId = fromStep?.id,
            entryReason = entryReason,
        )
    }

    private fun trackWorkflowStepStarted(
        step: WorkflowStep,
        fromStepId: String?,
        entryReason: WorkflowStepEntryReason,
    ) {
        val workflow = currentWorkflow ?: return
        trackWorkflowEvent(
            workflow,
            WorkflowEvent.StepStarted(
                creationData = WorkflowEvent.CreationData(UUID.randomUUID(), Date()),
                workflowId = workflow.id,
                stepId = step.id,
                traceId = workflowTraceId,
                fromStepId = fromStepId,
                entryReason = entryReason.value,
                isFirstStep = step.id == (resolvedInitialStepId ?: workflow.initialStepId),
                isLastStep = isTerminalStep(workflow, step.id),
                workflowBlobRef = currentWorkflowBlobRef,
                fallbackOriginalStepId = step.fallbackOriginalStepId,
                experiment = experimentData(step),
            ),
        )
    }

    private fun trackWorkflowStepCompleted(step: WorkflowStep, toStepId: String?) {
        val workflow = currentWorkflow ?: return
        trackWorkflowEvent(
            workflow,
            WorkflowEvent.StepCompleted(
                creationData = WorkflowEvent.CreationData(UUID.randomUUID(), Date()),
                workflowId = workflow.id,
                stepId = step.id,
                traceId = workflowTraceId,
                toStepId = toStepId,
                isFirstStep = step.id == (resolvedInitialStepId ?: workflow.initialStepId),
                isLastStep = isTerminalStep(workflow, step.id),
                workflowBlobRef = currentWorkflowBlobRef,
                fallbackOriginalStepId = step.fallbackOriginalStepId,
                experiment = experimentData(step),
            ),
        )
    }

    private fun experimentData(step: WorkflowStep): WorkflowEvent.ExperimentData? =
        step.experimentData(currentWorkflowBlobRef)

    // A branch navigates too, so it counts here the same way the navigator treats it.
    private fun isTerminalStep(workflow: PublishedWorkflow, stepId: String): Boolean {
        val step = workflow.steps[stepId] ?: return false
        return step.triggerActions.values.none {
            it is WorkflowTriggerAction.Step || it is WorkflowTriggerAction.Branch
        }
    }

    private val currentWorkflowStep: WorkflowStep?
        get() {
            // The skeleton is not a visit, so no event attributes to the step it shows.
            val state = _workflowState.value?.takeUnless { it.isSkeleton } ?: return null
            return currentWorkflow?.steps?.get(state.currentStepId)
        }

    /**
     * Fires [WorkflowEvent.StepCompleted] for the step the user is currently on, if any. No-op for
     * non-workflow paywalls. Used when the current step is left without navigating to another one.
     * Called directly on dismiss paths that intentionally do not emit a paywall close event (a
     * successful purchase, and the REVENUECAT restore-dismiss), and from [closePaywall] (which
     * additionally emits the close event). This keeps paywall_close behavior identical to non-workflow.
     */
    private fun trackCurrentWorkflowStepCompleted() {
        currentWorkflowStep?.let { step ->
            trackWorkflowStepCompleted(step = step, toStepId = null)
        }
    }

    private val isAbandoningWorkflow: Boolean
        get() = checkpointGateController.hasUnresolvedGate || !workflowCompletedInSession

    private fun trackCurrentWorkflowLeft() {
        trackCurrentWorkflowStepCompleted()
        if (isAbandoningWorkflow) {
            trackCurrentWorkflowAbandoned()
        }
    }

    /**
     * Fires [WorkflowEvent.Close] for the step the user is currently on, if any. No-op for
     * non-workflow paywalls. This is the workflow-level abandonment signal: unlike paywall_close it is
     * not gated by [WorkflowStep.tracksPaywallEvents], so abandonment that happens on a non-paywall step
     * (e.g. before the offer is shown) is still captured. Only fired from [closePaywall] when the
     * workflow was not completed (no purchase).
     */
    private fun trackCurrentWorkflowAbandoned() {
        val workflow = currentWorkflow ?: return
        val step = currentWorkflowStep ?: return
        trackWorkflowEvent(
            workflow,
            WorkflowEvent.Close(
                creationData = WorkflowEvent.CreationData(UUID.randomUUID(), Date()),
                workflowId = workflow.id,
                stepId = step.id,
                traceId = workflowTraceId,
                isFirstStep = step.id == (resolvedInitialStepId ?: workflow.initialStepId),
                isLastStep = isTerminalStep(workflow, step.id),
                workflowBlobRef = currentWorkflowBlobRef,
                fallbackOriginalStepId = step.fallbackOriginalStepId,
                experiment = experimentData(step),
            ),
        )
    }

    /**
     * The state the user is about to navigate to, from the cache or computed and cached now, so a step that cannot
     * be served is found out before the navigator moves. Such a step is reported like a failed action and the user
     * stays on the current step: null is returned and nothing else changes.
     */
    private fun prepareStateForStep(
        step: WorkflowStep,
        workflow: PublishedWorkflow,
        offerings: WorkflowOfferings,
    ): PaywallState.Loaded.Components? {
        val state = workflowStepStateCache[step.id] ?: computeStateForStep(
            step,
            workflow,
            currentWorkflowUiConfig,
            offerings,
            currentWorkflowPresentedOfferingContext,
            currentWorkflowStateStore,
        )
        if (state !is PaywallState.Loaded.Components) {
            val error = (state as? PaywallState.Error)?.toPaywallResult()?.error
                ?: PurchasesError(PurchasesErrorCode.ConfigurationError, "Step '${step.id}' cannot be shown.")
            Logger.e(
                "Step '${step.id}' of workflow '${workflow.id}' cannot be shown; staying on the current step: $error",
            )
            errorReporter.onActionError(error)
            return null
        }
        cacheStepState(step.id, state)
        return state
    }

    private fun cacheStepState(stepId: String, state: PaywallState.Loaded.Components) {
        workflowStepStateCache[stepId] = state
        // Restoring an id the step lacks would clear its selection, so it keeps its rebuilt default instead.
        packageSelectionsToRestore.remove(stepId)
            ?.takeIf(state::hasPackage)
            ?.let { state.update(selectedPackageUniqueId = it) }
    }

    @Suppress("ReturnCount")
    private fun resolveStep(
        step: WorkflowStep,
        workflow: PublishedWorkflow,
        offerings: WorkflowOfferings,
    ): StepResolution {
        val screenId = step.screenId
            ?: return StepResolution.Invalid("Step '${step.id}' has no screen_id in workflow '${workflow.id}'")
        val screen = workflow.screens[screenId]
            ?: return StepResolution.Invalid("Screen '$screenId' not found in workflow '${workflow.id}'")
        val offeringId = step.offeringIdentifier ?: screen.offeringIdentifier
            ?: return StepResolution.Ready(screenId, screen, offering = null)
        val offering = offerings[offeringId]
            ?: return StepResolution.Invalid(
                "Offering '$offeringId' not found for step '${step.id}' of workflow '${workflow.id}'. " +
                    "The offering is either missing from the offerings response, or was dropped because none of " +
                    "its packages resolved to a product fetched from the store. Check the logs for a " +
                    "\"No packages could be found for offering\" warning.",
            )
        return StepResolution.Ready(screenId, screen, offering)
    }

    private sealed interface StepResolution {
        /** [offering] is null when the step declares none. */
        class Ready(val screenId: String, val screen: WorkflowScreen, val offering: Offering?) : StepResolution
        class Invalid(val reason: String) : StepResolution
    }

    private fun StepResolution.Invalid.toErrorState(): PaywallState.Error =
        PaywallState.Error(reason, PurchasesError(PurchasesErrorCode.ConfigurationError, reason))

    /**
     * Whether this workflow step reports paywall events (`paywall_impression` / `paywall_close`),
     * driven by the backend `screen_type` tag (khepri #21429):
     * - tagged with `paywall` → reports;
     * - tagged without `paywall` (including an empty list) → suppressed;
     * - untagged (null `screen_type`, e.g. a pre-rollout/legacy payload) → falls back to the prior
     *   structural inference `id == singleStepFallbackId`, so untagged workflows behave exactly as
     *   before the `screen_type` rollout (only the fallback step reports) rather than over-reporting
     *   on every step.
     *
     * Once the backend republishes a workflow it tags exactly the fallback step as `["paywall"]`, so
     * tagged behavior is equivalent to the fallback while the explicit signal lets the backend classify
     * steps independently of `single_step_fallback_id`.
     */
    private fun WorkflowStep.tracksPaywallEvents(workflow: PublishedWorkflow): Boolean {
        val screenType = stepScreenType ?: return id == workflow.singleStepFallbackId
        return screenType.contains(WorkflowScreenType.PAYWALL)
    }

    private fun getCurrentLocaleList(): LocaleListCompat {
        val preferredLocale = preferredUILocaleOverride ?: return LocaleListCompat.getDefault()

        return try {
            val locale = createLocaleFromString(preferredLocale)
            val localeList = LocaleListCompat.create(locale)
            localeList
        } catch (e: IllegalArgumentException) {
            Logger.e("Invalid preferred locale format: $preferredLocale. Using system default.", e)
            LocaleListCompat.getDefault()
        }
    }

    @Suppress("SpreadOperator")
    private fun LocaleListCompat.toFrameworkLocaleList(): android.os.LocaleList {
        val locales = Array(size()) { i -> get(i)!! }
        return android.os.LocaleList(*locales)
    }

    private fun LocaleListCompat.toLocaleIds(): List<LocaleId> =
        List(size()) { index -> get(index)!!.toLocaleId() }

    private fun calculateState(
        offering: Offering,
        colorScheme: ColorScheme,
        storefrontCountryCode: String?,
        mode: PaywallMode,
        stateStore: PaywallStateStore? = null,
        workflowScreen: WorkflowScreenContext? = null,
    ): PaywallState {
        if (offering.availablePackages.isEmpty() && workflowScreen?.hasOffering != false) {
            return PaywallState.Error("No packages available")
        }

        var validationResult = workflowLoadError
            ?.takeIf { offering.paywallComponents == null }
            ?.let { offering.fallbackPaywall(colorScheme, resourceProvider, it) }
            ?: offering.validatedPaywall(
                currentColorScheme = colorScheme,
                resourceProvider = resourceProvider,
                preferredLocales = _lastLocaleList.value.toLocaleIds(),
            )
        if (validationResult is PaywallValidationResult.Components && !mode.isFullScreen) {
            validationResult = offering.fallbackPaywall(
                colorScheme,
                resourceProvider,
                PaywallValidationError.InvalidModeForComponentsPaywall,
            )
        }

        validationResult.errors?.let { validationErrors ->
            validationErrors.forEach { error ->
                Logger.e(error.associatedErrorString(offering))
            }
            Logger.e(PaywallValidationErrorStrings.DISPLAYING_DEFAULT)
        }

        return when (validationResult) {
            is PaywallValidationResult.Legacy -> offering.toLegacyPaywallState(
                variableDataProvider = variableDataProvider,
                mode = mode,
                validatedPaywallData = validationResult.displayablePaywall,
                template = validationResult.template,
                shouldDisplayDismissButton = options.shouldDisplayDismissButton ||
                    (validationResult.warning is PaywallWarning.WorkflowFailedToLoad && mode.isFullScreen),
                storefrontCountryCode = storefrontCountryCode,
                validationWarning = validationResult.warning,
            )
            is PaywallValidationResult.Components -> offering.toComponentsPaywallState(
                validationResult = validationResult,
                storefrontCountryCode = storefrontCountryCode,
                dateProvider = { Date() },
                purchases = purchases,
                customVariables = options.customVariables,
                defaultCustomVariables = extractDefaultCustomVariables(offering),
                stateStore = stateStore,
                viewModelActionInProgress = _actionInProgress,
                workflowScreen = workflowScreen,
            )
        }
    }

    /**
     * Runs [block] as the paywall's single in-flight action, releasing the gate when it finishes.
     *
     * Runs on [viewModelScope] and is only joined by the caller: callers are composition-scoped, and
     * awaitPurchase does not forward their cancellation to the store, so running it on the caller's
     * scope would abandon a live purchase and strand the gate.
     */
    private suspend fun runExclusiveAction(block: suspend () -> Unit) {
        if (verifyNoActionInProgressOrStartAction()) {
            return
        }
        viewModelScope.launch {
            try {
                block()
            } finally {
                finishAction()
            }
        }.join()
    }

    /**
     * @return true if there already was an action in progress
     */
    private fun verifyNoActionInProgressOrStartAction(): Boolean {
        if (_actionInProgress.value) {
            Logger.d("Ignoring purchase or restore because there already is an action in progress")
            return true
        }

        _actionInProgress.value = true
        return false
    }

    private fun finishAction() {
        _actionInProgress.value = false
    }

    private fun trackPaywallClose() {
        if (paywallPresentationData != null) {
            track(PaywallEventType.CLOSE)
        }
    }

    private fun trackPaywallPurchaseInitiated(rcPackage: Package) {
        val eventData = paywallPresentationData
        if (eventData == null) {
            Logger.e("Paywall event data is null, not tracking purchase initiated event")
            return
        }
        val productId = rcPackage.product.paywallProductIdentifier()
        val purchaseInitiatedEventData = eventData.copy(
            packageIdentifier = rcPackage.identifier,
            productIdentifier = productId,
        )
        val event = PaywallEvent(
            creationData = PaywallEvent.CreationData(UUID.randomUUID(), Date()),
            data = purchaseInitiatedEventData,
            type = PaywallEventType.PURCHASE_INITIATED,
        )
        purchases.track(event)
    }

    private fun trackPaywallPurchaseError(rcPackage: Package, error: PurchasesError) {
        val eventData = paywallPresentationData
        if (eventData == null) {
            Logger.e("Paywall event data is null, not tracking purchase error event")
            return
        }
        val productId = rcPackage.product.paywallProductIdentifier()
        val purchaseErrorEventData = eventData.copy(
            packageIdentifier = rcPackage.identifier,
            productIdentifier = productId,
            errorCode = error.code.code,
            errorMessage = error.message,
        )
        val event = PaywallEvent(
            creationData = PaywallEvent.CreationData(UUID.randomUUID(), Date()),
            data = purchaseErrorEventData,
            type = PaywallEventType.PURCHASE_ERROR,
        )
        purchases.track(event)
    }

    private fun trackPaywallCancel() {
        track(PaywallEventType.CANCEL)
    }

    private fun track(eventType: PaywallEventType) {
        val eventData = paywallPresentationData
        if (eventData == null) {
            Logger.e("Paywall event data is null, not tracking event $eventType")
            return
        }
        val event = PaywallEvent(
            creationData = PaywallEvent.CreationData(UUID.randomUUID(), Date()),
            data = eventData,
            type = eventType,
        )

        purchases.track(event)
        notifyFlowEvent { event.toFlowEvent(currentWorkflow) }
    }

    private fun trackWorkflowEvent(workflow: PublishedWorkflow, event: WorkflowEvent) {
        purchases.track(event)
        notifyFlowEvent { event.toFlowEvent(workflow, localeIdentifierForStep(event.stepId)) }
    }

    private fun localeIdentifierForStep(stepId: String): String =
        workflowStepStateCache[stepId]?.locale?.toString() ?: currentLocaleIdentifier()

    private fun currentLocaleIdentifier(): String =
        (state.value as? PaywallState.Loaded.Components)?.locale?.toString()
            ?: (_lastLocaleList.value.get(0) ?: Locale.getDefault()).toString()

    private fun notifyFlowEvent(createEvent: () -> FlowEvent?) {
        val listener = listener ?: return
        val event = createEvent() ?: return
        listener.notifyFlowEvent(event)
    }

    private fun PaywallListener.notifyFlowEvent(event: FlowEvent) {
        runCatching { onFlowEvent(event) }
            .onFailure { Logger.e("PaywallListener.onFlowEvent threw", it) }
    }

    @Suppress("ReturnCount")
    private fun createEventData(): PaywallEvent.Data? {
        val workflowId = currentWorkflow?.id
        // A step showing the default paywall has no workflow state: the navigator still knows the step.
        val stepId = _workflowState.value?.currentStepId ?: workflowNavigator?.currentStep?.id
        val traceId = paywallEventTraceId
        return when (val currentState = state.value) {
            is PaywallState.Loaded.Legacy -> currentState.createEventData(workflowId, stepId, traceId)

            is PaywallState.Loaded.Components -> currentState.createEventData(workflowId, stepId, traceId)

            is PaywallState.Error,
            is PaywallState.Loading,
            -> {
                Logger.e("Unexpected state trying to create event data: $currentState")
                null
            }
        }
    }

    /**
     * The revision to report in events. The default paywall reports its own revision, not the offering's:
     * the offering may have none, or have that of a paywall that failed validation and is not on screen.
     */
    private val PaywallState.Loaded.Legacy.eventRevision: Int?
        get() = if (validationWarning != null) {
            PaywallData.revisionID
        } else {
            offering.paywall?.revision ?: offering.paywallComponents?.dataOrNull?.revision
        }

    private fun PaywallState.Loaded.Legacy.createEventData(
        workflowId: String?,
        stepId: String?,
        traceId: String?,
    ): PaywallEvent.Data? {
        val offering = offering
        val revision = eventRevision ?: run {
            Logger.e("Null paywall revision trying to create event data")
            return null
        }
        val paywallId = this.offering.paywall?.id ?: this.offering.paywallComponents?.dataOrNull?.id
        val locale = _lastLocaleList.value.get(0) ?: Locale.getDefault()
        return PaywallEvent.Data(
            paywallIdentifier = paywallId,
            presentedOfferingContext = offering.presentedOfferingContextOrDefault,
            paywallRevision = revision,
            sessionIdentifier = UUID.randomUUID(),
            displayMode = mode.name.lowercase(),
            localeIdentifier = locale.toString(),
            darkMode = isDarkMode,
            workflowId = workflowId,
            stepId = stepId,
            traceId = traceId,
        )
    }

    private fun PaywallState.Loaded.Components.createEventData(
        workflowId: String?,
        stepId: String?,
        traceId: String?,
    ): PaywallEvent.Data? {
        val offering = offering
        val paywallData = this.offering.paywallComponents?.dataOrNull ?: run {
            Logger.e("Null paywall revision trying to create event data")
            return null
        }
        return PaywallEvent.Data(
            paywallIdentifier = paywallData.id,
            presentedOfferingContext = offering.presentedOfferingContextOrDefault,
            paywallRevision = paywallData.revision,
            sessionIdentifier = UUID.randomUUID(),
            displayMode = mode.name.lowercase(),
            localeIdentifier = locale.toString(),
            darkMode = isDarkMode,
            workflowId = workflowId,
            stepId = stepId,
            traceId = traceId,
        )
    }

    private fun computePresentationFingerprint(): PaywallPresentationFingerprint? =
        when (val currentState = _state.value) {
            is PaywallState.Loaded.Legacy -> currentState.presentationFingerprintLegacy(
                mode = mode,
                localeList = _lastLocaleList.value,
                darkMode = isDarkMode,
            )
            is PaywallState.Loaded.Components -> currentState.presentationFingerprintComponents(
                mode = mode,
                darkMode = isDarkMode,
            )
            is PaywallState.Error,
            is PaywallState.Loading,
            -> null
        }

    private fun PaywallState.Loaded.Legacy.presentationFingerprintLegacy(
        mode: PaywallMode,
        localeList: LocaleListCompat,
        darkMode: Boolean,
    ): PaywallPresentationFingerprint? {
        val revision = eventRevision ?: return null
        val paywallId = offering.paywall?.id ?: offering.paywallComponents?.dataOrNull?.id
        val locale = localeList.get(0) ?: Locale.getDefault()
        return PaywallPresentationFingerprint(
            paywallIdentifier = paywallId,
            presentedOfferingContext = offering.presentedOfferingContextOrDefault,
            paywallRevision = revision,
            displayMode = mode.name.lowercase(),
            localeIdentifier = locale.toString(),
            darkMode = darkMode,
        )
    }

    private fun PaywallState.Loaded.Components.presentationFingerprintComponents(
        mode: PaywallMode,
        darkMode: Boolean,
    ): PaywallPresentationFingerprint? {
        val paywallData = offering.paywallComponents?.dataOrNull ?: return null
        return PaywallPresentationFingerprint(
            paywallIdentifier = paywallData.id,
            presentedOfferingContext = offering.presentedOfferingContextOrDefault,
            paywallRevision = paywallData.revision,
            displayMode = mode.name.lowercase(),
            localeIdentifier = locale.toString(),
            darkMode = darkMode,
        )
    }

    private fun PaywallEvent.Data.presentationFingerprint(): PaywallPresentationFingerprint =
        PaywallPresentationFingerprint(
            paywallIdentifier = paywallIdentifier,
            presentedOfferingContext = presentedOfferingContext,
            paywallRevision = paywallRevision,
            displayMode = displayMode,
            localeIdentifier = localeIdentifier,
            darkMode = darkMode,
        )

    /**
     * Extracts default custom variable values from the offering's UiConfig.
     */
    private fun extractDefaultCustomVariables(offering: Offering): Map<String, CustomVariableValue> =
        offering.paywallComponents?.uiConfig?.customVariables
            ?.mapValues { (_, definition) -> CustomVariableValue.from(definition.defaultValue) }
            ?: emptyMap()

    private val Offering.presentedOfferingContextOrDefault: PresentedOfferingContext
        get() = presentedOfferingContext ?: PresentedOfferingContext(identifier)
}
