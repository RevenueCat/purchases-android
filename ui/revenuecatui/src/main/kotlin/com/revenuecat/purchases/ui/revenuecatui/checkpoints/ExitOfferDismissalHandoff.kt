package com.revenuecat.purchases.ui.revenuecatui.checkpoints

import androidx.lifecycle.ViewModel
import com.revenuecat.purchases.CustomerInfo
import com.revenuecat.purchases.InternalRevenueCatAPI
import com.revenuecat.purchases.Offering
import com.revenuecat.purchases.Purchases

internal typealias ExitOfferOutcomeObserver =
    (customerInfo: CustomerInfo, isPurchase: Boolean, offering: Offering?) -> Unit

internal typealias DismissalCompletion = (allowCheckpointPresentation: Boolean) -> Unit

/**
 * Holds the originating dismissal until the exit-offer host can complete it.
 * PaywallActivity stores this as a [ViewModel] so the pending dismissal survives configuration changes.
 */
internal class ExitOfferDismissalHandoff : ViewModel() {
    private var pendingDismissal: PendingDismissal? = null

    fun stage(dismissal: DismissalCompletion) {
        if (pendingDismissal == null) pendingDismissal = PendingDismissal(dismissal)
    }

    @OptIn(InternalRevenueCatAPI::class)
    fun observeExitOffer(parent: ExitOfferOutcomeObserver?): ExitOfferOutcomeObserver? {
        val dismissal = pendingDismissal ?: return parent
        val purchases = Purchases.sharedInstance
        var activeBefore: Set<String>? = null
        purchases.cachedActiveEntitlementIds { activeBefore = it }
        return { customerInfo, isPurchase, offering ->
            if (isPurchase || customerInfo.grantsPresentedEntitlement(
                    activeBefore,
                    listOfNotNull(offering).entitlementsGrantedBy(purchases.internalProductEntitlementMapping()),
                )
            ) {
                dismissal.allowPresentation = false
            }
            parent?.invoke(customerInfo, isPurchase, offering)
        }
    }

    private class PendingDismissal(val work: DismissalCompletion, var allowPresentation: Boolean = true)

    fun takeCompletion(): DismissalCompletion {
        var dismissal = pendingDismissal
        pendingDismissal = null
        return { allowCheckpointPresentation ->
            val pending = dismissal
            dismissal = null
            pending?.let { it.work(allowCheckpointPresentation && it.allowPresentation) }
        }
    }

    fun complete() = takeCompletion().invoke(true)
}
