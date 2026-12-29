@file:JvmSynthetic
@file:OptIn(InternalRevenueCatAPI::class)
@file:Suppress("MatchingDeclarationName")

package com.revenuecat.purchases.ui.revenuecatui.components

import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import com.revenuecat.purchases.InternalRevenueCatAPI
import com.revenuecat.purchases.paywalls.components.StickyFooterComponent
import com.revenuecat.purchases.ui.revenuecatui.R
import com.revenuecat.purchases.ui.revenuecatui.components.modifier.background
import com.revenuecat.purchases.ui.revenuecatui.components.properties.rememberBackgroundStyle
import com.revenuecat.purchases.ui.revenuecatui.data.PaywallState
import com.revenuecat.purchases.ui.revenuecatui.data.WorkflowPaywallUiState
import com.revenuecat.purchases.ui.revenuecatui.data.WorkflowPendingTransition
import com.revenuecat.purchases.ui.revenuecatui.extensions.conditional
import com.revenuecat.purchases.ui.revenuecatui.helpers.Logger
import com.revenuecat.purchases.ui.revenuecatui.helpers.PaywallComponentInteractionTracker
import com.revenuecat.purchases.ui.revenuecatui.helpers.WithPaywallLayoutDirection
import com.revenuecat.purchases.ui.revenuecatui.workflow.NavigationDirection

internal data class WorkflowHeaderStepInfo(
    val hasHeroImage: Boolean,
    val hasHeader: Boolean,
)

internal enum class WorkflowHeaderTransitionRole { ENTERING, LEAVING, STABLE }

internal data class WorkflowHeaderPresentation(
    val headerStepId: String,
    val role: WorkflowHeaderTransitionRole,
)

/**
 * Fades a header, reading the animation in the layout phase so frames cost no recomposition.
 *
 * Compose does not hit-test unplaced nodes, whereas an alpha 0 node stays interactive while being
 * excluded from rendering and from the accessibility tree.
 */
internal fun Modifier.workflowHeaderFade(
    role: WorkflowHeaderTransitionRole,
    transitionState: WorkflowTransitionState,
): Modifier = layout { measurable, constraints ->
    val headerAlpha = headerAlpha(role, transitionState.animatable.value)
    val placeable = measurable.measure(constraints)
    layout(placeable.width, placeable.height) {
        if (headerAlpha > 0f) {
            placeable.placeWithLayer(x = 0, y = 0) { alpha = headerAlpha }
        }
    }
}

internal fun headerAlpha(role: WorkflowHeaderTransitionRole, progress: Float): Float = when (role) {
    WorkflowHeaderTransitionRole.ENTERING -> progress
    WorkflowHeaderTransitionRole.LEAVING -> 1f - progress
    WorkflowHeaderTransitionRole.STABLE -> 1f
}

/** The workflow scaffold owns the header separately from the step's split body and footer. */
private fun Modifier.workflowHeaderBodyColumn(footerLayout: StickyFooterComponent.Layout): Modifier =
    layout { measurable, constraints ->
        val split = constraints.hasBoundedWidth && footerLayout.isSplit
        val footerWidth = if (split) constraints.maxWidth / 2 else 0
        val headerWidth = constraints.maxWidth - footerWidth
        val headerConstraints = if (split) {
            constraints.copy(minWidth = headerWidth, maxWidth = headerWidth)
        } else {
            constraints
        }
        val placeable = measurable.measure(headerConstraints)
        layout(if (split) constraints.maxWidth else placeable.width, placeable.height) {
            val headerX = if (split && footerLayout == StickyFooterComponent.Layout.SPLIT_LEADING) footerWidth else 0
            placeable.placeRelative(headerX, 0)
        }
    }

@Suppress("LongParameterList", "LongMethod")
@Composable
internal fun LoadedWorkflowPaywall(
    workflowState: WorkflowPaywallUiState,
    onTransitionComplete: (transitionId: Int) -> Unit,
    clickHandler: suspend (PaywallAction.External) -> Unit,
    componentInteractionTracker: PaywallComponentInteractionTracker,
    modifier: Modifier = Modifier,
    transition: WorkflowTransitionAnimation = WorkflowTransitionAnimation.SlideInOut(),
) {
    val currentStepId = workflowState.currentStepId
    val stepStates = workflowState.stepStates
    val isSkeleton = workflowState.isSkeleton
    val currentState = stepStates[currentStepId] ?: run {
        Logger.e("Workflow step '$currentStepId' not found in stepStates — rendering nothing")
        return
    }

    val configuration = LocalConfiguration.current
    currentState.update(localeList = configuration.locales)

    val transitionState = rememberWorkflowTransitionState(
        workflowState = workflowState,
        onTransitionComplete = onTransitionComplete,
        transition = transition,
    )

    WithPaywallLayoutDirection(currentState.locale) {
        // Resolve hero ownership after measuring bounds, before selecting and composing the header.
        MeasurePaywallBounds(states = stepStates.values.toList(), modifier = modifier) {
            stepStates.forEach { (stepId, state) ->
                key(stepId) { resolveHeroInsets(state.stack, state) }
            }
            val headerPresentation = workflowHeaderState(
                currentStepId = currentStepId,
                stepStates = stepStates,
                transitionState = transitionState,
            )
            val headerState = stepStates[headerPresentation.headerStepId] ?: currentState
            val headerTracker = if (headerPresentation.headerStepId == currentStepId) {
                componentInteractionTracker
            } else {
                PaywallComponentInteractionTracker { _ -> }
            }
            val headerOnClick: suspend (PaywallAction) -> Unit = { action ->
                handleClick(action, headerState, clickHandler, headerTracker)
            }

            // When the header is LEAVING (fading out over an incoming step that has no header), routing it
            // through OverlayLayout would write its measured height into currentState.headerHeightPx.
            // The incoming step would then use that height as its hero ZLayer top inset instead of the
            // status-bar fallback. To avoid this, LEAVING headers are rendered as a Box overlay inside the
            // mainContent lambda — outside OverlayLayout — so currentState.headerHeightPx stays 0.
            val isLeavingHeader = headerPresentation.role == WorkflowHeaderTransitionRole.LEAVING
            val headerFooterLayout = headerState.footerLayout
            val insets = WindowInsets.safeDrawing
            val headerComposable: (@Composable () -> Unit)? = headerState.header?.let { headerStyle ->
                {
                    WithPaywallLayoutDirection(headerState.locale) {
                        ComponentView(
                            style = headerStyle,
                            state = headerState,
                            onClick = headerOnClick,
                            componentInteractionTracker = headerTracker,
                            modifier = Modifier
                                .workflowHeaderBodyColumn(headerFooterLayout)
                                .fillMaxWidth()
                                .consumeSplitInnerHorizontalInset(headerFooterLayout, isFooter = false, insets)
                                .workflowHeaderFade(headerPresentation.role, transitionState)
                                // The scaffold composes the header outside the body's guard, so it needs its own.
                                // It stays silent: the body already announces the screen as loading.
                                .conditional(isSkeleton) { blockInput().clearAndSetSemantics {} },
                        )
                    }
                }
            }

            PaywallComponentsScaffold(
                state = currentState,
                background = null,
                headerContent = if (!isLeavingHeader) headerComposable else null,
            ) {
                if (isLeavingHeader && headerComposable != null) {
                    // Box required to overlay the LEAVING header above WorkflowStepsContent.
                    // Only present during a header→no-header transition; not added in the common case.
                    Box(Modifier.fillMaxSize()) {
                        WorkflowStepsContent(
                            currentStepId = currentStepId,
                            stepStates = stepStates,
                            isSkeleton = isSkeleton,
                            transitionState = transitionState,
                            clickHandler = clickHandler,
                            componentInteractionTracker = componentInteractionTracker,
                        )
                        headerComposable()
                    }
                } else {
                    WorkflowStepsContent(
                        currentStepId = currentStepId,
                        stepStates = stepStates,
                        isSkeleton = isSkeleton,
                        transitionState = transitionState,
                        clickHandler = clickHandler,
                        componentInteractionTracker = componentInteractionTracker,
                    )
                }
            }
        }
    }
}

private fun workflowHeaderState(
    currentStepId: String,
    stepStates: Map<String, PaywallState.Loaded.Components>,
    transitionState: WorkflowTransitionState,
): WorkflowHeaderPresentation {
    val headerStepInfo = stepStates.mapValues { (_, stepState) ->
        WorkflowHeaderStepInfo(
            hasHeroImage = stepState.mainStackHasHeroImage,
            hasHeader = stepState.header != null,
        )
    }
    val pendingTransition = when (transitionState) {
        is WorkflowTransitionState.SlideInOut -> transitionState.animatingFromStepId?.let { fromStepId ->
            transitionState.animatingDirection?.let { direction ->
                WorkflowPendingTransition(
                    fromStepId = fromStepId,
                    direction = direction,
                    id = 0, // id not needed for header selection
                )
            }
        }
    }
    return selectWorkflowHeaderPresentation(
        currentStepId = currentStepId,
        stepInfoByStepId = headerStepInfo,
        pendingTransition = pendingTransition,
    )
}

/**
 * Consumes every pointer change on the Initial pass, which runs before descendants see it.
 */
internal fun Modifier.blockInput(): Modifier = pointerInput(Unit) {
    awaitPointerEventScope {
        while (true) {
            awaitPointerEvent(PointerEventPass.Initial).changes.forEach { it.consume() }
        }
    }
}

@Suppress("LongParameterList")
@Composable
private fun WorkflowStepsContent(
    currentStepId: String,
    stepStates: Map<String, PaywallState.Loaded.Components>,
    isSkeleton: Boolean,
    transitionState: WorkflowTransitionState,
    clickHandler: suspend (PaywallAction.External) -> Unit,
    componentInteractionTracker: PaywallComponentInteractionTracker,
) {
    val loadingDescription = stringResource(R.string.loading)
    // Multi-step container: the current and outgoing steps are stacked and translated by workflowTransition.
    // No clipToBounds here — horizontal overflow is bounded by the window/dialog, and adding
    // a top clip causes the hero image (which renders behind the status bar) to get cropped
    // during the slide transition.
    Box(
        modifier = Modifier
            .fillMaxSize()
            // The skeleton takes no touches, and it announces itself instead of the labels below it.
            .conditional(isSkeleton) {
                blockInput().clearAndSetSemantics {
                    contentDescription = loadingDescription
                    liveRegion = LiveRegionMode.Polite
                }
            },
    ) {
        listOfNotNull(transitionState.animatingFromStepId, transitionState.animatingToStepId)
            .forEach { stepId ->
                val stepState = stepStates[stepId] ?: return@forEach
                key(stepId) {
                    WorkflowStepContent(
                        stepId = stepId,
                        stepState = stepState,
                        currentStepId = currentStepId,
                        transitionState = transitionState,
                        clickHandler = clickHandler,
                        componentInteractionTracker = componentInteractionTracker,
                    )
                }
            }
    }
}

/**
 * Renders one workflow step's body and footer as a self-contained sliding surface.
 * The header is rendered outside this surface (either via the scaffold's OverlayLayout or,
 * when LEAVING, as a Box overlay in the main content — see [LoadedWorkflowPaywall]).
 * Off-screen (parked) steps still receive a click handler, but it short-circuits because they are
 * translated off-screen and can't receive touches.
 */
@Suppress("LongParameterList", "LongMethod")
@Composable
private fun WorkflowStepContent(
    stepId: String,
    stepState: PaywallState.Loaded.Components,
    currentStepId: String,
    transitionState: WorkflowTransitionState,
    clickHandler: suspend (PaywallAction.External) -> Unit,
    componentInteractionTracker: PaywallComponentInteractionTracker,
) {
    val isCurrent = stepId == currentStepId
    val onClick: suspend (PaywallAction) -> Unit = { action ->
        if (isCurrent) {
            handleClick(action, stepState, clickHandler, componentInteractionTracker)
        }
    }
    val tracker = if (isCurrent) componentInteractionTracker else PaywallComponentInteractionTracker { _ -> }
    val background = rememberBackgroundStyle(stepState.background)
    val shouldWrapMainContentInVerticalScroll = shouldWrapMainContentInVerticalScroll(stepState.stack, stepState)
    val mainScrollState = rememberScrollState()
    val transitionLayoutDirection = LocalLayoutDirection.current
    val footerLayout = stepState.footerLayout
    val insets = WindowInsets.safeDrawing

    WithPaywallLayoutDirection(stepState.locale) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .workflowTransition(transitionState, stepId, transitionLayoutDirection)
                .background(background),
        ) {
            WithOptionalBackgroundOverlay(
                state = stepState,
                background = background,
                modifier = Modifier.fillMaxSize(),
            ) {
                // The header for a workflow step is rendered by the scaffold, so hasHeader is false here.
                OverlayLayout(
                    state = stepState,
                    modifier = Modifier.fillMaxSize(),
                    hasFooter = stepState.stickyFooter != null,
                ) {
                    ComponentView(
                        style = stepState.stack,
                        state = stepState,
                        onClick = onClick,
                        componentInteractionTracker = tracker,
                        ancestorScrollOrientations = if (shouldWrapMainContentInVerticalScroll) {
                            setOf(Orientation.Vertical)
                        } else {
                            emptySet()
                        },
                        modifier = Modifier
                            .fillMaxSize()
                            .consumeSplitInnerHorizontalInset(footerLayout, isFooter = false, insets)
                            .conditional(shouldWrapMainContentInVerticalScroll) {
                                verticalScroll(mainScrollState)
                            }
                            .conditional(stepState.header != null && !stepState.mainStackHasHeroImage) {
                                headerTopPadding(stepState)
                            }
                            .conditional(stepState.stickyFooter != null) {
                                footerBottomPadding(stepState)
                            },
                    )
                    stepState.stickyFooter?.let { footerStyle ->
                        ComponentView(
                            style = footerStyle,
                            state = stepState,
                            onClick = onClick,
                            componentInteractionTracker = tracker,
                            modifier = Modifier
                                .fillMaxWidth()
                                .consumeSplitInnerHorizontalInset(footerLayout, isFooter = true, insets),
                        )
                    }
                }
            }
        }
    }
}

internal fun selectWorkflowHeaderPresentation(
    currentStepId: String,
    stepInfoByStepId: Map<String, WorkflowHeaderStepInfo>,
    pendingTransition: WorkflowPendingTransition?,
): WorkflowHeaderPresentation {
    val fromStepId = pendingTransition?.fromStepId
        ?: return WorkflowHeaderPresentation(currentStepId, WorkflowHeaderTransitionRole.STABLE)
    val fromInfo = stepInfoByStepId[fromStepId]
    val toInfo = stepInfoByStepId[currentStepId]
    val fromHasHeader = fromInfo?.hasHeader == true
    val toHasHeader = toInfo?.hasHeader == true

    return when {
        fromHasHeader && !toHasHeader ->
            WorkflowHeaderPresentation(fromStepId, WorkflowHeaderTransitionRole.LEAVING)
        !fromHasHeader && toHasHeader ->
            WorkflowHeaderPresentation(currentStepId, WorkflowHeaderTransitionRole.ENTERING)
        fromHasHeader && toHasHeader -> {
            // Both steps have a header, no fade
            // !! safe: fromHasHeader/toHasHeader imply their info is non-null
            val stepId = if (shouldUseOutgoingHeader(pendingTransition.direction, fromInfo!!, toInfo!!)) {
                fromStepId
            } else {
                currentStepId
            }
            WorkflowHeaderPresentation(stepId, WorkflowHeaderTransitionRole.STABLE)
        }
        else -> WorkflowHeaderPresentation(currentStepId, WorkflowHeaderTransitionRole.STABLE)
    }
}

private fun shouldUseOutgoingHeader(
    direction: NavigationDirection?,
    fromStepInfo: WorkflowHeaderStepInfo,
    toStepInfo: WorkflowHeaderStepInfo,
): Boolean = !toStepInfo.hasHeroImage &&
    (direction == NavigationDirection.BACKWARD || fromStepInfo.hasHeroImage)
