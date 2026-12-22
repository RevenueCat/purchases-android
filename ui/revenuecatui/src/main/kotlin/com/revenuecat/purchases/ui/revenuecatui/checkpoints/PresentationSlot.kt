package com.revenuecat.purchases.ui.revenuecatui.checkpoints

import com.revenuecat.purchases.CustomerInfo
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Job

/**
 * The one-presentation-at-a-time slot: holds the single pending checkpoint call and is itself the gate that
 * enforces that rule, so there is no second piece of state to fall out of sync with. Every accessor matches on
 * the call id, which is what makes a late report from an abandoned or process-restored presentation a no-op
 * instead of something that disturbs the call that replaced it.
 */
internal class PresentationSlot {

    @Suppress("LongParameterList")
    class PendingCall(
        val callId: String,
        val traceId: String,
        // The coroutine waiting on this call; a presentation it no longer waits for cannot count toward a cap.
        val caller: Job,
        // Null for a call whose flow a PaywallPresenter shows: that UI, and what happens in it, is the
        // presenter's, and the manager only learns how it ended.
        val presentation: CheckpointPresentation?,
        val activeEntitlementsBefore: Set<String>?,
        val presentedEntitlements: () -> Set<ProductEntitlements>,
        // Read before the flow was presented; delivered with the run when the flow produced nothing newer.
        val customerInfoBefore: CustomerInfo,
        val flowFinished: CompletableDeferred<CheckpointRun>,
    ) {
        // Null until the paywall reports something; kept on the call rather than the presented window so
        // losing the window (configuration change) doesn't reset it.
        var outcome: CheckpointFlowOutcome? = null

        // Retained with the call across window recreation, independently of purchase/restore bookkeeping.
        var gateOutcome: CheckpointGateOutcome = CheckpointGateOutcome.NOT_APPLICABLE

        // Set once the presentation counted toward the rule's frequency cap.
        var deliveryConfirmed = false

        // Staged on user close and delivered after the slot and the window have both been released.
        var afterDismissal: (() -> Unit)? = null

        fun finishWithDismissal(dismissWindow: () -> Unit): () -> Unit {
            if (afterDismissal == null) return dismissWindow
            return {
                val dismissal = afterDismissal
                afterDismissal = null
                dismissWindow()
                dismissal?.invoke()
            }
        }

        // Only used to take an orphaned workflow window down when its call is abandoned.
        var presenter: CheckpointWorkflowPresenter? = null
    }

    private var pendingCall: PendingCall? = null

    /** Claims the slot for [call]; false while any presentation, SDK- or app-owned, is live. */
    fun claim(call: PendingCall): Boolean =
        synchronized(this) { (pendingCall == null).also { if (it) pendingCall = call } }

    /** Releases the slot and returns its call, but only if [callId] still identifies it. */
    fun take(callId: String): PendingCall? = with(callId) {
        pendingCall = null
        it
    }

    /** Runs [block] under the lock on the pending call, but only if [callId] still identifies it. */
    fun <T> with(callId: String, block: (PendingCall) -> T): T? =
        synchronized(this) { pendingCall?.takeIf { it.callId == callId }?.let(block) }
}
