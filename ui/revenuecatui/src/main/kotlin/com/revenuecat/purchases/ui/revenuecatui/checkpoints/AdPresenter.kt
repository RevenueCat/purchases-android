package com.revenuecat.purchases.ui.revenuecatui.checkpoints

import com.revenuecat.purchases.InternalRevenueCatAPI
import com.revenuecat.purchases.PurchasesError
import com.revenuecat.purchases.ads.events.types.AdFormat
import com.revenuecat.purchases.ads.events.types.AdMediatorName
import com.revenuecat.purchases.ui.revenuecatui.ExperimentalPreviewRevenueCatUIPurchasesAPI
import dev.drewhamilton.poko.Poko

/**
 * Presents the ad an ad step selected by a checkpoint asks for. Set for every call through
 * [com.revenuecat.purchases.ui.revenuecatui.checkpoints.adPresenter], typically by an ad mediator adapter, so a
 * checkpoint that resolves to an ad step shows the ad with no per-checkpoint app code. When none is set, a
 * checkpoint that resolves to an ad step is not passed.
 */
@ExperimentalPreviewRevenueCatUIPurchasesAPI
public fun interface AdPresenter {

    /**
     * Called on the main thread when a checkpoint resolves to an ad step. Present the ad [params] describes and
     * report through [completion] how the presentation ended.
     *
     * [completion] must be called on every path, including when the ad fails to load or show. Until it is, the
     * checkpoint stays unresolved and no other checkpoint can present.
     */
    public fun present(params: Params, completion: Completion)

    /** What an [AdPresenter] is asked to present. */
    @ExperimentalPreviewRevenueCatUIPurchasesAPI
    @Poko
    public class Params @InternalRevenueCatAPI constructor(
        /** The identifier of the checkpoint that selected the ad step. */
        public val checkpointIdentifier: String,
        /**
         * Identifies the ad to load, in whatever form [mediator] expects (an AdMob ad unit id, for example).
         */
        public val adIdentifier: String,
        /** The mediation network configured to serve [adIdentifier]. */
        public val mediator: AdMediatorName,
        /** The ad format [adIdentifier] was created for, which decides how the presenter loads and shows it. */
        public val adFormat: AdFormat,
        /**
         * Whether RevenueCat verifies the reward of a rewarded ad. Interstitial ads ignore it.
         *
         * When false, the presenter must not enable RevenueCat reward verification, and RevenueCat grants nothing
         * for the ad. The presenter reports [Completion.Result.Shown] only if the ad network reported the reward on
         * the device, and [Completion.Result.RewardNotEarned] otherwise.
         */
        public val rewardVerificationEnabled: Boolean,
    )

    /**
     * How an [AdPresenter] reports the way its presentation ended. Only the first report counts; later reports,
     * including reports for a checkpoint call that no longer exists, are ignored.
     *
     * Whatever a shown ad granted, such as a verified reward, reaches the app through the checkpoint's
     * [CheckpointResult] like the outcome of any other flow.
     */
    @ExperimentalPreviewRevenueCatUIPurchasesAPI
    public fun interface Completion {

        /** Reports how the ad presentation ended. */
        public fun complete(result: Result)

        /** The way an ad presentation ended. */
        @ExperimentalPreviewRevenueCatUIPurchasesAPI
        public abstract class Result internal constructor() {

            /**
             * The ad was shown and dismissed. For a rewarded ad, the customer watched it through and the server
             * confirmed it, or, when [Params.rewardVerificationEnabled] is false, the ad network reported the
             * reward on the device. The checkpoint passes.
             */
            public object Shown : Result() {
                override fun toString(): String = "Shown"
            }

            /**
             * A rewarded ad was dismissed before the customer earned its reward, or the reward could not be
             * verified. The checkpoint does not pass, as when the customer backs out of a paywall.
             */
            public object RewardNotEarned : Result() {
                override fun toString(): String = "RewardNotEarned"
            }

            /**
             * The ad could not be shown, for example because it failed to load or the mediator had no fill. The
             * SDK presents [error] through the [ErrorPresenter] and the checkpoint does not pass. Created through
             * [failed].
             */
            @Poko
            public class Failed internal constructor(public val error: PurchasesError) : Result()

            public companion object {
                /** The ad could not be shown because of [error]. See [Failed]. */
                @JvmStatic
                public fun failed(error: PurchasesError): Result = Failed(error)
            }
        }
    }
}
