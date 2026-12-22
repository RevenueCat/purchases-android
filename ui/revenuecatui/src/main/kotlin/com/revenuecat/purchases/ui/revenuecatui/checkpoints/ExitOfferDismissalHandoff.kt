package com.revenuecat.purchases.ui.revenuecatui.checkpoints

import androidx.lifecycle.ViewModel

internal typealias DismissalCompletion = (allowCheckpointPresentation: Boolean) -> Unit

/**
 * Holds the originating dismissal until the exit-offer host can complete it.
 * PaywallActivity stores this as a [ViewModel] so the pending dismissal survives configuration changes.
 */
internal class ExitOfferDismissalHandoff : ViewModel() {
    private var pendingDismissal: DismissalCompletion? = null

    fun stage(dismissal: DismissalCompletion) {
        if (pendingDismissal == null) pendingDismissal = dismissal
    }

    fun takeCompletion(): DismissalCompletion {
        var dismissal = pendingDismissal
        pendingDismissal = null
        return { allowCheckpointPresentation ->
            val work = dismissal
            dismissal = null
            work?.invoke(allowCheckpointPresentation)
        }
    }

    fun complete() = takeCompletion().invoke(true)
}
