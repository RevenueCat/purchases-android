package com.revenuecat.purchases.checkpoints

import com.revenuecat.purchases.InternalRevenueCatAPI
import com.revenuecat.purchases.Offering
import com.revenuecat.purchases.Offerings
import com.revenuecat.purchases.UiConfig
import com.revenuecat.purchases.ads.events.types.AdFormat
import com.revenuecat.purchases.ads.events.types.AdMediatorName
import com.revenuecat.purchases.common.workflows.PublishedWorkflow
import java.util.concurrent.atomic.AtomicReference

/**
 * What a checkpoint resolves to. Exposed to the RevenueCat UI module, which owns the checkpoints API and
 * presents the resolved workflow; never part of the SDK's public surface.
 */
@InternalRevenueCatAPI
public sealed class CheckpointResolution {
    internal val onPresented: AtomicReference<(() -> Unit)?> = AtomicReference()

    /** Called by RevenueCatUI when SDK content is drawn or an offering is handed to an app presenter. */
    public fun confirmPresentation() {
        onPresented.getAndSet(null)?.invoke()
    }

    /**
     * The checkpoint selected [offering] without requiring RevenueCat-managed UI.
     *
     * [checkpointRuleId] identifies the rule that was served, for the hit event to attribute. It is null when
     * the rules topic did not carry an id for that rule.
     *
     * [traceId] is shared by the hit event and the purchase contexts of [offering], so they can be joined.
     */
    public data class MatchedOffering(
        val offering: Offering,
        val checkpointRuleId: String?,
        val traceId: String,
    ) : CheckpointResolution()

    /**
     * The checkpoint selected an ad, with no RevenueCat-managed UI to present. The app's registered ad presenter
     * decides how to show it.
     *
     * [adIdentifier] identifies the ad in whatever form [mediator] expects (an AdMob ad unit id, for example).
     * Ads are format-locked, so a presenter must load it through the loader of [adFormat].
     *
     * [rewardVerificationEnabled] says whether RevenueCat verifies the reward of a rewarded ad. When false,
     * RevenueCat grants nothing and the checkpoint passes once the ad network reports the reward on the device.
     * Interstitial ads ignore it.
     *
     * [checkpointRuleId] identifies the rule that was served, for the hit event to attribute. It is null when
     * the rules topic did not carry an id for that rule.
     *
     * [traceId] is shared by the hit event and the step events of the ad step, so they can be joined.
     */
    public data class MatchedAd(
        val adIdentifier: String,
        val mediator: AdMediatorName,
        val adFormat: AdFormat,
        val rewardVerificationEnabled: Boolean,
        val checkpointRuleId: String?,
        val traceId: String,
    ) : CheckpointResolution()

    /**
     * The checkpoint matched [workflow]. Each step resolves the offering it presents from [offerings] when it is
     * reached; a step whose offering is missing fails at presentation time, not here.
     *
     * [checkpointRuleId] identifies the rule that was served, for the hit event to attribute. It is null when
     * the rules topic did not carry an id for that rule.
     *
     * [traceId] is shared by the hit event and every event of the workflow run, so they can be joined.
     *
     * [workflowBlobRef] identifies the exact workflow blob that was served, for the workflow run's events to
     * attribute fallback steps and experiments against. It is null when it could not be read.
     */
    public data class MatchedWorkflow(
        val workflow: PublishedWorkflow,
        val uiConfig: UiConfig,
        val offerings: Offerings,
        val checkpointRuleId: String?,
        val traceId: String,
        val workflowBlobRef: String?,
    ) : CheckpointResolution()

    /**
     * Nothing should be served for this checkpoint; the user continues uninterrupted.
     *
     * [traceId] is the invocation trace, shared with the hit event and any events tracked during resolution.
     */
    public data class NoAction(val reason: Reason, val traceId: String) : CheckpointResolution() {

        public enum class Reason {
            /** The checkpoint is configured, but no rule matched. */
            NO_MATCH,

            /** The configuration needed to serve the checkpoint could not be read. */
            CONFIGURATION_UNAVAILABLE,

            /** The identifier is not configured in the RevenueCat dashboard. */
            UNKNOWN_CHECKPOINT,
        }
    }
}
