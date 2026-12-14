package com.revenuecat.purchases.ui.revenuecatui.checkpoints

import com.revenuecat.purchases.Offering
import com.revenuecat.purchases.PurchasesError
import com.revenuecat.purchases.ui.revenuecatui.CustomVariableValue
import com.revenuecat.purchases.ui.revenuecatui.ExperimentalPreviewRevenueCatUIPurchasesAPI
import dev.drewhamilton.poko.Poko

/**
 * Presents the offering a checkpoint resolves to with app-owned UI. Set per call through
 * [CheckpointParams.paywallPresenter], which takes precedence, or for every call through
 * [com.revenuecat.purchases.ui.revenuecatui.checkpoints.paywallPresenter]. When none is set, the SDK presents the
 * offering's configured paywall, falling back to the default paywall, through a presenter of its own.
 */
@ExperimentalPreviewRevenueCatUIPurchasesAPI
public fun interface PaywallPresenter {

    /**
     * Called on the main thread when a checkpoint resolves to an offering. Present [params]'s offering the way
     * [Params.presentationMode] asks and report through [completion] how the presentation ended; the checkpoint
     * stays unresolved until then. The SDK works out what the user obtained by itself, so the app only reports how
     * the user left its UI. For frequency caps, the rule counts as delivered when the SDK calls [present],
     * even if the app completes immediately without showing UI.
     */
    public fun present(params: Params, completion: Completion)

    /** What a [PaywallPresenter] is asked to present. */
    @ExperimentalPreviewRevenueCatUIPurchasesAPI
    @Poko
    public class Params internal constructor(
        /** The offering the checkpoint resolved to. */
        public val offering: Offering,
        /** The identifier of the checkpoint being served. */
        public val checkpointIdentifier: String,
        /** The custom variables supplied to the checkpoint call. */
        public val customVariables: Map<String, CustomVariableValue>,
        /**
         * How the call asked for the flow to be presented, already resolved by the SDK: either
         * [FlowPresentationMode.MODAL_FULL_SCREEN] or [FlowPresentationMode.MODAL_SHEET], never
         * [FlowPresentationMode.DEFAULT]. The app's UI should follow it.
         */
        public val presentationMode: FlowPresentationMode,
    )

    /**
     * How a [PaywallPresenter] reports the way its presentation ended. Only the first report counts; later
     * reports, including reports for a checkpoint call that no longer exists, are ignored.
     *
     * After [Result.Continued] and [Result.Closed] the SDK syncs any store purchase not yet sent to RevenueCat,
     * refreshes the customer's information, and resolves the checkpoint with what the user obtained. Purchases made
     * through the SDK or through the app's own billing client are both picked up; an app that disabled automatic
     * purchase syncing must call [com.revenuecat.purchases.Purchases.syncPurchases] before reporting.
     */
    @ExperimentalPreviewRevenueCatUIPurchasesAPI
    public fun interface Completion {

        /** Reports how the app's UI ended. */
        public fun complete(result: Result)

        /** The way the user left the app's UI. */
        @ExperimentalPreviewRevenueCatUIPurchasesAPI
        public abstract class Result internal constructor() {

            /**
             * The user went through the app's UI and the flow continues: they purchased, restored, or chose to
             * continue without buying. The SDK syncs any store purchase not yet sent to RevenueCat and reads what
             * the user obtained from the refreshed customer information, so the app need not say which it was.
             */
            public object Continued : Result() {
                override fun toString(): String = "Continued"
            }

            /**
             * The user left the app's UI through a close action without purchasing. The user passes the
             * checkpoint, so its callback is invoked once the checkpoint resolves.
             */
            public object Closed : Result() {
                override fun toString(): String = "Closed"
            }

            /**
             * The user backed out of the app's UI (e.g. system back) without purchasing. Nothing is synced: the
             * checkpoint resolves as dismissed, its callback is not invoked, and the app keeps the user where
             * they were.
             */
            public object NavigatedBack : Result() {
                override fun toString(): String = "NavigatedBack"
            }

            /**
             * The SDK's own paywall could not be shown or kept on screen, and the user obtained nothing. Reported
             * only by [DefaultPaywallPresenter]: the checkpoint is not passed. An app presenter owns its UI's
             * errors and reports how the user left instead.
             */
            internal class Failed(val error: PurchasesError) : Result() {
                override fun toString(): String = "Failed($error)"
            }
        }
    }
}
