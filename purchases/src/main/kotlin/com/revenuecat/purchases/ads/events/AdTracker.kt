package com.revenuecat.purchases.ads.events

import com.revenuecat.purchases.InternalRevenueCatAPI
import com.revenuecat.purchases.PurchasesConfiguration
import com.revenuecat.purchases.ads.events.types.AdDisplayedData
import com.revenuecat.purchases.ads.events.types.AdFailedToLoadData
import com.revenuecat.purchases.ads.events.types.AdFormat
import com.revenuecat.purchases.ads.events.types.AdLoadedData
import com.revenuecat.purchases.ads.events.types.AdOpenedData
import com.revenuecat.purchases.ads.events.types.AdRevenueData
import com.revenuecat.purchases.ads.events.types.AdRewardEarnedUnverifiedData
import com.revenuecat.purchases.ads.events.types.AdRewardFailedToVerifyData
import com.revenuecat.purchases.ads.events.types.AdRewardGrantedData
import com.revenuecat.purchases.ads.events.types.AdRewardPromptAcceptedData
import com.revenuecat.purchases.ads.events.types.AdRewardPromptShownData
import com.revenuecat.purchases.ads.events.types.AdRewardVerifiedData
import com.revenuecat.purchases.common.events.EventsManager

/**
 * Tracks ad-related events such as ad displays, opens, and revenue.
 *
 * Events tracked through the public `trackAd*` API are stamped with
 * [AdCaptureMethod.MANUAL]. RevenueCat ad-network adapters use the
 * [InternalRevenueCatAPI] overloads to stamp their adapter-specific capture method instead.
 */
@OptIn(InternalRevenueCatAPI::class)
@Suppress("TooManyFunctions")
public class AdTracker internal constructor(
    private val eventsManager: EventsManager,
    initialAdTrackingEnabled: Boolean,
) {

    internal constructor(eventsManager: EventsManager) : this(eventsManager, initialAdTrackingEnabled = true)

    /**
     * Whether new ad events are recorded. Defaults to `true`.
     *
     * Events accepted before disabling may still be stored, retried, and uploaded.
     * Changes apply to this SDK instance and are kept in memory across login and logout.
     * Set the initial value with [PurchasesConfiguration.Builder.adTrackingEnabled].
     */
    @Volatile
    public var isEnabled: Boolean = initialAdTrackingEnabled

    /**
     * Tracks an ad displayed event.
     *
     * @param data The ad display event data.
     */
    public fun trackAdDisplayed(data: AdDisplayedData): Unit =
        trackAdDisplayed(data, AdCaptureMethod.MANUAL)

    /**
     * Tracks an ad displayed event, stamping the capture method that emitted it.
     */
    @InternalRevenueCatAPI
    public fun trackAdDisplayed(data: AdDisplayedData, captureMethod: AdCaptureMethod) {
        track(
            event = AdEvent.Displayed(
                networkName = data.networkName,
                mediatorName = data.mediatorName,
                adFormat = data.adFormat,
                placement = data.placement,
                adUnitId = data.adUnitId,
                impressionId = data.impressionId,
                captureMethod = captureMethod,
            ),
        )
    }

    /**
     * Tracks an ad opened event.
     *
     * @param data The ad open event data.
     */
    public fun trackAdOpened(data: AdOpenedData): Unit =
        trackAdOpened(data, AdCaptureMethod.MANUAL)

    /**
     * Tracks an ad opened event, stamping the capture method that emitted it.
     */
    @InternalRevenueCatAPI
    public fun trackAdOpened(data: AdOpenedData, captureMethod: AdCaptureMethod) {
        track(
            event = AdEvent.Open(
                networkName = data.networkName,
                mediatorName = data.mediatorName,
                adFormat = data.adFormat,
                placement = data.placement,
                adUnitId = data.adUnitId,
                impressionId = data.impressionId,
                captureMethod = captureMethod,
            ),
        )
    }

    /**
     * Tracks an ad revenue event.
     *
     * @param data The ad revenue event data.
     */
    public fun trackAdRevenue(data: AdRevenueData): Unit =
        trackAdRevenue(data, AdCaptureMethod.MANUAL)

    /**
     * Tracks an ad revenue event, stamping the capture method that emitted it.
     */
    @InternalRevenueCatAPI
    public fun trackAdRevenue(data: AdRevenueData, captureMethod: AdCaptureMethod) {
        track(
            event = AdEvent.Revenue(
                networkName = data.networkName,
                mediatorName = data.mediatorName,
                adFormat = data.adFormat,
                placement = data.placement,
                adUnitId = data.adUnitId,
                impressionId = data.impressionId,
                captureMethod = captureMethod,
                revenueMicros = data.revenueMicros,
                currency = data.currency,
                precision = data.precision,
            ),
        )
    }

    /**
     * Tracks an ad loaded event.
     *
     * @param data The ad loaded event data.
     */
    public fun trackAdLoaded(data: AdLoadedData): Unit =
        trackAdLoaded(data, AdCaptureMethod.MANUAL)

    /**
     * Tracks an ad loaded event, stamping the capture method that emitted it.
     */
    @InternalRevenueCatAPI
    public fun trackAdLoaded(data: AdLoadedData, captureMethod: AdCaptureMethod) {
        track(
            event = AdEvent.Loaded(
                networkName = data.networkName,
                mediatorName = data.mediatorName,
                adFormat = data.adFormat,
                placement = data.placement,
                adUnitId = data.adUnitId,
                impressionId = data.impressionId,
                captureMethod = captureMethod,
            ),
        )
    }

    /**
     * Tracks an ad failed to load event.
     *
     * @param data The ad failed to load event data.
     */
    public fun trackAdFailedToLoad(data: AdFailedToLoadData): Unit =
        trackAdFailedToLoad(data, AdCaptureMethod.MANUAL)

    /**
     * Tracks an ad failed to load event, stamping the capture method that emitted it.
     */
    @InternalRevenueCatAPI
    public fun trackAdFailedToLoad(data: AdFailedToLoadData, captureMethod: AdCaptureMethod) {
        track(
            event = AdEvent.FailedToLoad(
                mediatorName = data.mediatorName,
                adFormat = data.adFormat,
                placement = data.placement,
                adUnitId = data.adUnitId,
                impressionId = null,
                captureMethod = captureMethod,
                mediatorErrorCode = data.mediatorErrorCode,
            ),
        )
    }

    /**
     * Tracks when an ad SDK reports that the user earned a reward.
     *
     * Use this method for manual rewarded ad integrations that don't use RevenueCat reward verification.
     * If you use RevenueCat reward verification, the SDK tracks this event automatically when
     * `Purchases.pollRewardVerification` starts.
     *
     * @param data The earned reward event data.
     */
    public fun trackAdRewardEarnedUnverified(data: AdRewardEarnedUnverifiedData): Unit =
        trackAdRewardEarnedUnverified(data, AdCaptureMethod.MANUAL)

    /**
     * Tracks the start of a reward-verification poll, stamping the capture method that emitted it.
     */
    @InternalRevenueCatAPI
    public fun trackAdRewardEarnedUnverified(data: AdRewardEarnedUnverifiedData, captureMethod: AdCaptureMethod) {
        track(
            event = AdEvent.RewardEarnedUnverified(
                networkName = data.networkName,
                mediatorName = data.mediatorName,
                adFormat = data.adFormat,
                placement = data.placement,
                adUnitId = data.adUnitId,
                impressionId = data.impressionId,
                captureMethod = captureMethod,
                rewardVerificationEnabled = data.rewardVerificationEnabled,
            ),
        )
    }

    /**
     * Tracks a reward-verification poll completing successfully, stamping the capture method that emitted it.
     *
     * Unlike this class's other tracking methods, reward events have no manual-integration entry point:
     * they're only ever emitted by the SDK's own reward-verification poll.
     */
    @InternalRevenueCatAPI
    public fun trackAdRewardVerified(data: AdRewardVerifiedData, captureMethod: AdCaptureMethod) {
        track(
            event = AdEvent.RewardVerified(
                networkName = data.networkName,
                mediatorName = data.mediatorName,
                adFormat = data.adFormat,
                placement = data.placement,
                adUnitId = data.adUnitId,
                impressionId = data.impressionId,
                captureMethod = captureMethod,
            ),
        )
    }

    /**
     * Tracks a single reward grant, stamping the capture method that emitted it.
     *
     * Unlike this class's other tracking methods, reward events have no manual-integration entry point:
     * they're only ever emitted by the SDK's own reward-verification poll.
     */
    @InternalRevenueCatAPI
    public fun trackAdRewardGranted(data: AdRewardGrantedData, captureMethod: AdCaptureMethod) {
        track(
            event = AdEvent.RewardGranted(
                networkName = data.networkName,
                mediatorName = data.mediatorName,
                adFormat = data.adFormat,
                placement = data.placement,
                adUnitId = data.adUnitId,
                impressionId = data.impressionId,
                captureMethod = captureMethod,
                reward = data.reward,
            ),
        )
    }

    /**
     * Tracks a reward-verification poll failing, stamping the capture method that emitted it.
     *
     * Unlike this class's other tracking methods, reward events have no manual-integration entry point:
     * they're only ever emitted by the SDK's own reward-verification poll.
     */
    @InternalRevenueCatAPI
    public fun trackAdRewardFailedToVerify(data: AdRewardFailedToVerifyData, captureMethod: AdCaptureMethod) {
        track(
            event = AdEvent.RewardFailedToVerify(
                networkName = data.networkName,
                mediatorName = data.mediatorName,
                adFormat = data.adFormat,
                placement = data.placement,
                adUnitId = data.adUnitId,
                impressionId = data.impressionId,
                captureMethod = captureMethod,
                failureReason = data.failureReason,
            ),
        )
    }

    /**
     * Tracks when the app prompts the user to watch a rewarded ad. Always manual capture.
     *
     * @param data The rewarded ad prompt shown event data.
     */
    public fun trackRewardedAdPromptShown(data: AdRewardPromptShownData) {
        track(
            event = AdEvent.RewardedAdPromptShown(
                mediatorName = data.mediatorName,
                adFormat = AdFormat.REWARDED,
                placement = data.placement,
                adUnitId = data.adUnitId,
                captureMethod = AdCaptureMethod.MANUAL,
            ),
        )
    }

    /**
     * Tracks when the user accepts a prompt to watch a rewarded ad. Always manual capture.
     *
     * @param data The rewarded ad prompt accepted event data.
     */
    public fun trackRewardedAdPromptAccepted(data: AdRewardPromptAcceptedData) {
        track(
            event = AdEvent.RewardedAdPromptAccepted(
                mediatorName = data.mediatorName,
                adFormat = AdFormat.REWARDED,
                placement = data.placement,
                adUnitId = data.adUnitId,
                captureMethod = AdCaptureMethod.MANUAL,
            ),
        )
    }

    private fun track(event: AdEvent) {
        if (isEnabled) {
            eventsManager.track(event)
        }
    }
}
