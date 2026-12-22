package com.revenuecat.purchases.ui.revenuecatui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.findViewTreeLifecycleOwner
import androidx.lifecycle.viewmodel.compose.viewModel
import com.revenuecat.purchases.ui.revenuecatui.checkpoints.ExitOfferDismissalHandoff
import com.revenuecat.purchases.ui.revenuecatui.checkpoints.ExitOfferOutcomeObserver
import com.revenuecat.purchases.ui.revenuecatui.composables.RevenueCatDialogScaffold
import com.revenuecat.purchases.ui.revenuecatui.helpers.getActivity
import com.revenuecat.purchases.ui.revenuecatui.helpers.shouldDisplayPaywall
import kotlinx.coroutines.launch
import java.util.UUID

/**
 * Composable offering a dialog screen Paywall UI configured from the RevenueCat dashboard.
 * This dialog will be shown as a full screen dialog in compact devices and a normal dialog otherwise.
 * @param paywallDialogOptions The options to configure the PaywallDialog and what to do on dismissal.
 */
@Composable
public fun PaywallDialog(
    paywallDialogOptions: PaywallDialogOptions,
) {
    val dismissalKey = rememberSaveable { UUID.randomUUID().toString() }
    PaywallDialog(paywallDialogOptions, dismissalKey)
}

@Composable
private fun PaywallDialog(
    paywallDialogOptions: PaywallDialogOptions,
    dismissalKey: String,
    presentations: PaywallDialogPresentations = viewModel(),
) {
    val presentation = remember(presentations, dismissalKey) { presentations.get(dismissalKey) }
    val activity = LocalContext.current.getActivity()
    TrackPaywallDialogHost(presentation) { presentations.remove(dismissalKey) }

    val shouldDisplayBlock = paywallDialogOptions.shouldDisplayBlock
    var shouldDisplayDialog by rememberSaveable { mutableStateOf(shouldDisplayBlock == null) }
    if (shouldDisplayBlock != null) {
        LaunchedEffect(paywallDialogOptions) {
            launch {
                shouldDisplayDialog = shouldDisplayPaywall(shouldDisplayBlock)
            }
        }
    }

    LaunchedEffect(shouldDisplayDialog) {
        if (shouldDisplayDialog) presentation.open(paywallDialogOptions.offeringSelection)
    }

    val dismissDialog: () -> Unit = {
        presentation.dismiss()
        shouldDisplayDialog = false
        paywallDialogOptions.dismissRequest?.invoke()
    }

    val pendingExitOffering = presentation.pendingExitOffering
    LaunchedEffect(pendingExitOffering) {
        if (pendingExitOffering != null) {
            if (shouldDisplayBlock == null || shouldDisplayPaywall(shouldDisplayBlock)) {
                presentation.showExitOffer(pendingExitOffering)
            } else {
                presentation.skipExitOffer()
                dismissDialog()
            }
        }
    }

    presentation.currentOffering?.let { offeringSelection ->
        DisposableEffect(offeringSelection, activity) {
            onDispose {
                if (activity?.isChangingConfigurations != true) presentation.dialogRemoved()
            }
        }
        PaywallDialogContent(
            paywallDialogOptions = paywallDialogOptions,
            offeringSelection = offeringSelection,
            presentation = presentation,
            onDismissRequest = { exitOffering ->
                if (exitOffering != null) {
                    presentation.queueExitOffer(exitOffering)
                } else {
                    dismissDialog()
                }
            },
        )
    }
}

@Composable
private fun TrackPaywallDialogHost(presentation: PaywallDialogPresentation, onRemove: () -> Unit) {
    val remove by rememberUpdatedState(onRemove)
    val activity = LocalContext.current.getActivity()
    val lifecycleOwner = LocalLifecycleOwner.current
    val isNavigationDestination = LocalView.current.findViewTreeLifecycleOwner()?.let { it != lifecycleOwner } == true
    DisposableEffect(presentation, activity, lifecycleOwner) {
        presentation.attach()
        onDispose {
            val state = lifecycleOwner.lifecycle.currentState
            val covered = isNavigationDestination && state != Lifecycle.State.DESTROYED &&
                state != Lifecycle.State.RESUMED
            presentation.detach()
            if (activity?.isChangingConfigurations != true && !covered) {
                remove()
            }
        }
    }
}

internal class PaywallDialogPresentations : ViewModel() {
    private val presentations = mutableMapOf<String, PaywallDialogPresentation>()

    fun get(key: String): PaywallDialogPresentation = presentations.getOrPut(key, ::PaywallDialogPresentation)

    fun remove(key: String) {
        presentations.remove(key)?.exitOfferDismissalHandoff?.complete()
    }

    override fun onCleared() {
        // An attached dialog still needs to release its window before the handoff completes.
        presentations.values.filterNot { it.isAttached }.forEach { it.exitOfferDismissalHandoff.complete() }
    }
}

internal class PaywallDialogPresentation {
    val exitOfferDismissalHandoff = ExitOfferDismissalHandoff()
    var currentOffering by mutableStateOf<OfferingSelection?>(null)
        private set
    var pendingExitOffering by mutableStateOf<OfferingSelection?>(null)
        private set
    var isAttached: Boolean = false
        private set

    fun attach() {
        isAttached = true
    }

    fun detach() {
        isAttached = false
    }

    fun open(offering: OfferingSelection) {
        if (currentOffering == null && pendingExitOffering == null) currentOffering = offering
    }

    fun queueExitOffer(offering: OfferingSelection) {
        pendingExitOffering = offering
        currentOffering = null
    }

    var isExitOffer by mutableStateOf(false)
        private set

    var exitOfferOutcomeObserver by mutableStateOf<ExitOfferOutcomeObserver?>(null)
        private set

    fun showExitOffer(offering: OfferingSelection) {
        isExitOffer = true
        exitOfferOutcomeObserver = exitOfferDismissalHandoff.observeExitOffer(parent = null)
        currentOffering = offering
        pendingExitOffering = null
    }

    fun skipExitOffer() {
        pendingExitOffering = null
        exitOfferDismissalHandoff.complete()
    }

    fun dismiss() {
        currentOffering = null
        isExitOffer = false
        exitOfferOutcomeObserver = null
    }

    fun dialogRemoved() {
        if (pendingExitOffering == null && currentOffering == null) {
            exitOfferDismissalHandoff.complete()
        }
    }
}

@Composable
private fun PaywallDialogContent(
    paywallDialogOptions: PaywallDialogOptions,
    offeringSelection: OfferingSelection,
    presentation: PaywallDialogPresentation,
    onDismissRequest: (OfferingSelection?) -> Unit,
) {
    val observer = presentation.exitOfferOutcomeObserver
    val paywallOptions = remember(
        paywallDialogOptions,
        offeringSelection,
        presentation,
        presentation.isExitOffer,
        observer,
    ) {
        buildPaywallOptions(
            paywallDialogOptions = paywallDialogOptions,
            offeringSelection = offeringSelection,
            presentation = presentation,
            observer = observer,
            onDismissRequest = onDismissRequest,
        )
    }

    val viewModel = getPaywallViewModel(
        options = paywallOptions,
        shouldDisplayBlock = paywallDialogOptions.shouldDisplayBlock,
    )

    LaunchedEffect(Unit) {
        viewModel.preloadExitOffering()
    }

    RevenueCatDialogScaffold(
        handleCloseRequest = viewModel::closePaywall,
    ) {
        InternalPaywall(paywallOptions, viewModel)
    }
}

private fun buildPaywallOptions(
    paywallDialogOptions: PaywallDialogOptions,
    offeringSelection: OfferingSelection,
    presentation: PaywallDialogPresentation,
    observer: ExitOfferOutcomeObserver?,
    onDismissRequest: (OfferingSelection?) -> Unit,
): PaywallOptions {
    return PaywallOptions.Builder { onDismissRequest(null) }
        .setOfferingSelection(offeringSelection)
        .setShouldDisplayDismissButton(paywallDialogOptions.shouldDisplayDismissButton)
        .setFontProvider(paywallDialogOptions.fontProvider)
        .setListener(paywallDialogOptions.listener)
        .apply {
            isExitOffer = presentation.isExitOffer
            exitOfferOutcomeObserver = observer
        }
        .setPurchaseLogic(paywallDialogOptions.purchaseLogic)
        .setDismissRequestWithExitOffering { exitOffering, _, _ ->
            onDismissRequest(exitOffering?.let { OfferingSelection.OfferingType(it) })
        }
        .setOnExitOfferDismissalHandoff(presentation.exitOfferDismissalHandoff::stage)
        .setCustomVariables(paywallDialogOptions.customVariables)
        .build()
}
