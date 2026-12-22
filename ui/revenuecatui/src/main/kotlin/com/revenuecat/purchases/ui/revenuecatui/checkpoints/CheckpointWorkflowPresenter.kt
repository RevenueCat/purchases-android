package com.revenuecat.purchases.ui.revenuecatui.checkpoints

import android.app.Activity
import android.app.Application
import android.content.DialogInterface
import android.os.Bundle
import android.view.View
import android.view.ViewGroup
import android.view.Window
import androidx.activity.ComponentDialog
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.platform.ComposeView
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.setViewTreeViewModelStoreOwner
import com.revenuecat.purchases.Offering
import com.revenuecat.purchases.PurchasesError
import com.revenuecat.purchases.PurchasesErrorCode
import com.revenuecat.purchases.ui.revenuecatui.InternalPaywall
import com.revenuecat.purchases.ui.revenuecatui.PaywallOptions
import com.revenuecat.purchases.ui.revenuecatui.R
import com.revenuecat.purchases.ui.revenuecatui.composables.ModalSheetState
import com.revenuecat.purchases.ui.revenuecatui.data.PaywallViewModel
import com.revenuecat.purchases.ui.revenuecatui.getPaywallViewModel
import com.revenuecat.purchases.ui.revenuecatui.helpers.EDGE_TO_EDGE_WINDOW_THEME
import com.revenuecat.purchases.ui.revenuecatui.helpers.Logger
import com.revenuecat.purchases.ui.revenuecatui.helpers.applyEdgeToEdge

/**
 * What a [CheckpointWorkflowPresenter] shows and reports to, keyed by the call it was shown for: the
 * [CheckpointsManager] for workflows, the [DefaultPaywallPresenter] for offerings. The host builds the paywall's
 * options, so it alone observes what happens inside the paywall; the window only reports when it went away.
 */
internal interface CheckpointPresentationHost {
    /** What the window renders, its dismissal wired to [dismiss]; null once the presentation no longer exists. */
    fun paywallOptions(callId: String, dismiss: (navigatedBack: Boolean) -> Unit): PaywallOptions?

    /** The host removed the window without a paywall close request. The ViewModel is still available. */
    fun onHostDismissed(viewModel: PaywallViewModel) = Unit

    fun onPresentationFinished(callId: String, navigatedBack: Boolean = false, finishPresentation: () -> Unit = {})
    fun onPresentationFailed(callId: String, error: PurchasesError)
}

/**
 * Presents the paywall its [CheckpointPresentationHost] builds, a workflow or an offering's paywall, in a
 * dialog-owned [Window] over the current activity, so the host activity stays started underneath, and tells the
 * host exactly once when the window went away for good.
 *
 * The window dies with its host activity, so this presenter outlives any single window: on a configuration
 * change it dismisses the window (before the host tears its own down) and re-presents over the next started
 * activity, while a host that is finishing for real ends the presentation. A [ViewModelStore] owned by the
 * presenter, not the window, keeps the paywall's ViewModel alive across those re-presents.
 *
 * Main-thread only, like the [CheckpointsManager.checkpoint] dispatch that drives it.
 */
internal class CheckpointWorkflowPresenter(
    private val callId: String,
    private val presentationHost: CheckpointPresentationHost,
    presentationMode: FlowPresentationMode = FlowPresentationMode.MODAL_FULL_SCREEN,
    private val createContent: ((Activity, PaywallOptions, ModalSheetState?) -> View)? = null,
) {

    val displayedOffering: Offering?
        get() = paywallViewModel?.displayedOffering

    // Retained across recreated windows for in-flight restores and host-confirmed dismissal.
    private var paywallViewModel: PaywallViewModel? = null

    // One sheet per presentation, not per window: a re-presented sheet composes where the previous one was, at
    // rest or mid-hide, and a hide that lost its window completes in the next one.
    private val sheetState: ModalSheetState? =
        if (presentationMode == FlowPresentationMode.MODAL_SHEET) ModalSheetState() else null

    // Holds the workflow window and view hierarchy (and, through them, the host activity), so nulling it on
    // every dismissal is the no-leak guarantee at host destroy. host below is only kept for identity checks
    // in the lifecycle callbacks and is likewise nulled when the activity goes away.
    private var dialog: ComponentDialog? = null
    private var host: Activity? = null
    private var application: Application? = null
    private var awaitingRepresent = false

    // Saved on a configuration-change dismissal and restored into the re-presented window, so view hierarchy
    // and rememberSaveable state survive rotation.
    private var pendingSavedState: Bundle? = null

    private val viewModelStore = ViewModelStore()
    private val viewModelStoreOwner = object : ViewModelStoreOwner {
        override val viewModelStore: ViewModelStore
            get() = this@CheckpointWorkflowPresenter.viewModelStore
    }

    /**
     * Throws on failure (e.g. the activity's window token dying underneath us); the first show surfaces that
     * through [CheckpointsManager.present]'s error handling, a re-present catches it in [lifecycleCallbacks].
     */
    fun show(activity: Activity) {
        dismissWindowOnly()
        val options = presentationHost.paywallOptions(callId) { navigatedBack -> requestDismiss(navigatedBack) }
        if (options == null) {
            Logger.w("Checkpoint call '$callId' no longer exists. Closing the checkpoint workflow.")
            teardown()
            return
        }
        if (application == null) {
            application = activity.application.also { it.registerActivityLifecycleCallbacks(lifecycleCallbacks) }
        }
        host = activity
        val dialog = ComponentDialog(activity, EDGE_TO_EDGE_WINDOW_THEME)
        dialog.window?.applyEdgeToEdge()
        // A re-present after a configuration change replaces a window that was already there, so it only fades out.
        val animations = when {
            sheetState != null -> R.style.RcCheckpointWindowAnimation_Sheet
            pendingSavedState == null -> R.style.RcCheckpointWindowAnimation
            else -> R.style.RcCheckpointWindowAnimation_Represent
        }
        dialog.window?.setWindowAnimations(animations)
        // Back must never fall through to the dispatcher's cancel fallback; the paywall's own BackHandler
        // decides what back does.
        dialog.setCancelable(false)
        dialog.setContentView(
            createContent?.invoke(activity, options, sheetState) ?: createPaywallContent(activity, options),
            ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT),
        )
        dialog.window?.decorView?.setViewTreeViewModelStoreOwner(viewModelStoreOwner)
        dialog.setOnDismissListener { dismissed -> onWindowDismissed(dismissed) }
        this.dialog = dialog
        val savedState = pendingSavedState
        pendingSavedState = null
        // onRestoreInstanceState drives onCreate with the saved state and shows the dialog itself when the
        // state was captured from a showing window.
        savedState?.let(dialog::onRestoreInstanceState)
        if (!dialog.isShowing) {
            dialog.show()
        }
    }

    private fun createPaywallContent(activity: Activity, options: PaywallOptions): View =
        ComposeView(activity).apply {
            setContent {
                val viewModel = getPaywallViewModel(options)
                SideEffect {
                    paywallViewModel = viewModel
                }
                val sheet = sheetState
                if (sheet == null) {
                    InternalPaywall(options, viewModel)
                } else {
                    SheetWorkflowContent(sheet, options, viewModel)
                }
            }
        }

    // The manager already took the call, so this only takes the window down and stops observing: completing
    // here would double-report.
    fun abandon() {
        dismissWindowOnly()
        teardown()
    }

    private val lifecycleCallbacks = object : Application.ActivityLifecycleCallbacks {
        override fun onActivityDestroyed(activity: Activity) {
            if (activity !== host) return
            host = null
            val isConfigurationChange = activity.isChangingConfigurations
            if (isConfigurationChange) {
                pendingSavedState = dialog?.onSaveInstanceState()
                dialog?.window?.setWindowAnimations(0)
            }
            // Always before the host's own window teardown, or the framework reports the dialog as leaked.
            dismissWindowOnly()
            if (isConfigurationChange) {
                awaitingRepresent = true
            } else {
                finish()
            }
        }

        override fun onActivityStarted(activity: Activity) {
            if (!awaitingRepresent || activity.isFinishing) return
            awaitingRepresent = false
            try {
                show(activity)
            } catch (@Suppress("TooGenericExceptionCaught") e: Exception) {
                // The suspended checkpoint() call must never hang on a failed re-present.
                val message = "Failed to re-present checkpoint workflow after a configuration change: $e"
                Logger.e(message)
                teardown()
                presentationHost.onPresentationFailed(
                    callId,
                    PurchasesError(PurchasesErrorCode.ConfigurationError, message),
                )
            }
        }

        override fun onActivityCreated(activity: Activity, savedInstanceState: Bundle?) = Unit
        override fun onActivityResumed(activity: Activity) = Unit
        override fun onActivityPaused(activity: Activity) = Unit
        override fun onActivityStopped(activity: Activity) = Unit
        override fun onActivitySaveInstanceState(activity: Activity, outState: Bundle) = Unit
    }

    // The window stays up until the app has been told, so whatever the callback puts on screen is already there
    // when the flow goes away. A sheet slides off first: its window is transparent, so what is left up meanwhile
    // is the scrim fading with it.
    private fun requestDismiss(navigatedBack: Boolean) {
        val sheet = sheetState
        if (sheet == null) {
            finishPresentation(navigatedBack)
        } else {
            sheet.hide { finishPresentation(navigatedBack) }
        }
    }

    private fun finishPresentation(navigatedBack: Boolean) {
        presentationHost.onPresentationFinished(callId, navigatedBack) {
            dismissWindowOnly()
            teardown()
        }
    }

    // Safety net for dismissals this presenter didn't initiate (e.g. the system tearing the window down):
    // without it the suspended checkpoint() call and the one-at-a-time slot would stay stuck. The identity
    // check matters because an external dismissal posts this callback before the listener can be detached:
    // by the time it runs, a configuration change may already have re-presented a new window, which a stale
    // report must not take down.
    private fun onWindowDismissed(dismissed: DialogInterface) {
        if (dismissed !== dialog || host?.isChangingConfigurations == true) return
        dialog = null
        finish()
    }

    private fun dismissWindowOnly() {
        val dialog = this.dialog ?: return
        this.dialog = null
        // Dialog delivers the dismiss callback through a posted message, so the safety net must be detached
        // before dismissing rather than suppressed around the call.
        dialog.setOnDismissListener(null)
        try {
            dialog.dismiss()
        } catch (@Suppress("TooGenericExceptionCaught") e: Exception) {
            Logger.w("Error dismissing checkpoint workflow window: $e")
        }
    }

    private fun finish() {
        paywallViewModel?.let(presentationHost::onHostDismissed)
        teardown()
        presentationHost.onPresentationFinished(callId, navigatedBack = false)
    }

    private fun teardown() {
        dismissWindowOnly()
        paywallViewModel = null
        application?.unregisterActivityLifecycleCallbacks(lifecycleCallbacks)
        application = null
        host = null
        awaitingRepresent = false
        pendingSavedState = null
        viewModelStore.clear()
    }
}
