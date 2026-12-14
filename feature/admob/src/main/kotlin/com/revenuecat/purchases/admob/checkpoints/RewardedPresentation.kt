@file:OptIn(InternalRevenueCatAPI::class, ExperimentalPreviewRevenueCatUIPurchasesAPI::class)

package com.revenuecat.purchases.admob.checkpoints

import android.app.Activity
import android.content.Context
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.LoadAdError
import com.google.android.gms.ads.OnUserEarnedRewardListener
import com.google.android.gms.ads.rewarded.RewardedAd
import com.google.android.gms.ads.rewarded.RewardedAdLoadCallback
import com.google.android.gms.ads.rewardedinterstitial.RewardedInterstitialAd
import com.google.android.gms.ads.rewardedinterstitial.RewardedInterstitialAdLoadCallback
import com.revenuecat.purchases.InternalRevenueCatAPI
import com.revenuecat.purchases.Purchases
import com.revenuecat.purchases.PurchasesErrorCode
import com.revenuecat.purchases.admob.Logger
import com.revenuecat.purchases.admob.enableRewardVerification
import com.revenuecat.purchases.admob.loadAndTrackRewardedAd
import com.revenuecat.purchases.admob.loadAndTrackRewardedInterstitialAd
import com.revenuecat.purchases.admob.show
import com.revenuecat.purchases.admob.tracking.TrackingFullScreenContentCallback
import com.revenuecat.purchases.admob.tracking.trackFromAdapter
import com.revenuecat.purchases.admob.tracking.trackIfConfigured
import com.revenuecat.purchases.ads.events.types.AdFormat
import com.revenuecat.purchases.ads.events.types.AdMediatorName
import com.revenuecat.purchases.ads.events.types.AdRewardEarnedUnverifiedData
import com.revenuecat.purchases.ads.rewardverification.RewardVerificationResult
import com.revenuecat.purchases.ui.revenuecatui.ExperimentalPreviewRevenueCatUIPurchasesAPI
import com.revenuecat.purchases.ui.revenuecatui.checkpoints.AdPresenter

/** The part of a rewarded or rewarded interstitial ad the presentation needs, so tests can substitute a fake. */
internal interface PresentableRewarded {

    /** Shows the ad with RevenueCat reward verification, enabling it first. */
    fun showWithRewardVerification(
        activity: Activity,
        rewardVerificationStarted: () -> Unit,
        rewardVerificationCompleted: (RewardVerificationResult) -> Unit,
    )

    /** Shows the ad without RevenueCat reward verification, reporting when AdMob gives the reward on the device. */
    fun showWithoutRewardVerification(activity: Activity, onUserEarnedReward: () -> Unit)
}

/**
 * One checkpoint ad step: loads a rewarded or rewarded interstitial ad, shows it with or without reward
 * verification, and reports a single terminal result.
 *
 * AdMob reports the earned reward while the ad is still on screen, and verification polling usually outlives the
 * dismissal. The result is therefore reported only once the ad is dismissed and, if verification started, its
 * result has arrived, so the checkpoint never resolves underneath a visible ad nor while a reward is still being
 * verified.
 *
 * The checkpoint passes only on an earned reward: one RevenueCat verified or, without reward verification, one
 * AdMob reported on the device, for which RevenueCat grants nothing. Closing the ad early, or a reward that fails
 * verification, keeps the customer in front of the checkpoint like a dismissed paywall would.
 *
 * All state is touched on the main thread only.
 */
internal class RewardedPresentation(
    private val adFormat: AdFormat,
    private val loadAd: LoadAd<PresentableRewarded>,
    private val activityProvider: () -> Activity? = ::currentActivity,
    private val runOnMain: RunOnMain = runOnMainThread(),
) {

    private var completion: ((AdPresenter.Completion.Result) -> Unit)? = null

    private var isDismissed = false
    private var isAwaitingVerification = false
    private var isVerificationSettled = false
    private var isRewardEarned = false

    fun start(
        adUnitId: String,
        mediator: AdMediatorName,
        placement: String,
        rewardVerificationEnabled: Boolean,
        completion: (AdPresenter.Completion.Result) -> Unit,
    ) {
        this.completion = completion

        if (mediator != AdMediatorName.AD_MOB) {
            fail(PurchasesErrorCode.ConfigurationError, CheckpointPresenterStrings.unsupportedMediator(mediator))
            return
        }

        val events = FullScreenEvents(
            onDismissed = {
                runOnMain {
                    isDismissed = true
                    finishIfSettled()
                }
            },
            onFailedToShow = { message ->
                runOnMain {
                    fail(PurchasesErrorCode.UnknownError, CheckpointPresenterStrings.showFailed(adFormat, message))
                }
            },
        )
        val context = activityProvider() ?: run {
            fail(PurchasesErrorCode.ConfigurationError, CheckpointPresenterStrings.noActivity(adFormat))
            return
        }
        loadAd(
            context,
            adUnitId,
            placement,
            events,
            { ad -> runOnMain { show(ad, adUnitId, rewardVerificationEnabled) } },
            { message ->
                runOnMain {
                    fail(
                        PurchasesErrorCode.UnknownError,
                        CheckpointPresenterStrings.loadFailed(adFormat, adUnitId, message),
                    )
                }
            },
        )
    }

    private fun show(ad: PresentableRewarded, adUnitId: String, rewardVerificationEnabled: Boolean) {
        val activity = activityProvider() ?: run {
            fail(PurchasesErrorCode.ConfigurationError, CheckpointPresenterStrings.noActivity(adFormat))
            return
        }
        try {
            if (rewardVerificationEnabled) {
                ad.showWithRewardVerification(
                    activity,
                    rewardVerificationStarted = { runOnMain { isAwaitingVerification = true } },
                    rewardVerificationCompleted = { result ->
                        runOnMain {
                            if (result.verifiedReward == null) {
                                Logger.w(CheckpointPresenterStrings.verificationFailed(adFormat, adUnitId))
                            }
                            // Non-null means verification succeeded; a verified result with nothing granted still
                            // passes, like when reward verification is off.
                            isRewardEarned = result.verifiedReward != null
                            isVerificationSettled = true
                            finishIfSettled()
                        }
                    },
                )
            } else {
                ad.showWithoutRewardVerification(activity) { runOnMain { isRewardEarned = true } }
            }
        } catch (@Suppress("TooGenericExceptionCaught") e: Exception) {
            fail(PurchasesErrorCode.UnknownError, CheckpointPresenterStrings.showFailed(adFormat, e.toString()))
        }
    }

    private fun finishIfSettled() {
        if (!isDismissed) return
        if (isAwaitingVerification && !isVerificationSettled) return
        finish(
            if (isRewardEarned) {
                AdPresenter.Completion.Result.Shown
            } else {
                AdPresenter.Completion.Result.RewardNotEarned
            },
        )
    }

    private fun fail(code: PurchasesErrorCode, message: String) {
        Logger.w(message)
        finish(adFailed(code, message))
    }

    private fun finish(result: AdPresenter.Completion.Result) {
        val completion = completion ?: return
        this.completion = null
        completion(result)
    }
}

@Suppress("LongParameterList")
internal fun loadAndTrackRewarded(
    context: Context,
    adUnitId: String,
    placement: String,
    events: FullScreenEvents,
    onLoaded: (PresentableRewarded) -> Unit,
    onFailedToLoad: (String) -> Unit,
) {
    Purchases.sharedInstance.adTracker.loadAndTrackRewardedAd(
        context = context,
        adUnitId = adUnitId,
        adRequest = AdRequest.Builder().build(),
        placement = placement,
        loadCallback = object : RewardedAdLoadCallback() {
            override fun onAdLoaded(ad: RewardedAd) = onLoaded(
                object : PresentableRewarded {
                    override fun showWithRewardVerification(
                        activity: Activity,
                        rewardVerificationStarted: () -> Unit,
                        rewardVerificationCompleted: (RewardVerificationResult) -> Unit,
                    ) {
                        ad.enableRewardVerification()
                        ad.show(activity, rewardVerificationStarted, rewardVerificationCompleted)
                    }

                    override fun showWithoutRewardVerification(activity: Activity, onUserEarnedReward: () -> Unit) {
                        ad.show(
                            activity,
                            OnUserEarnedRewardListener {
                                trackRewardEarnedWithoutVerification(ad.fullScreenContentCallback)
                                onUserEarnedReward()
                            },
                        )
                    }
                },
            )

            override fun onAdFailedToLoad(error: LoadAdError) = onFailedToLoad(error.toString())
        },
        fullScreenContentCallback = events.asFullScreenContentCallback(),
    )
}

@Suppress("LongParameterList")
internal fun loadAndTrackRewardedInterstitial(
    context: Context,
    adUnitId: String,
    placement: String,
    events: FullScreenEvents,
    onLoaded: (PresentableRewarded) -> Unit,
    onFailedToLoad: (String) -> Unit,
) {
    Purchases.sharedInstance.adTracker.loadAndTrackRewardedInterstitialAd(
        context = context,
        adUnitId = adUnitId,
        adRequest = AdRequest.Builder().build(),
        placement = placement,
        loadCallback = object : RewardedInterstitialAdLoadCallback() {
            override fun onAdLoaded(ad: RewardedInterstitialAd) = onLoaded(
                object : PresentableRewarded {
                    override fun showWithRewardVerification(
                        activity: Activity,
                        rewardVerificationStarted: () -> Unit,
                        rewardVerificationCompleted: (RewardVerificationResult) -> Unit,
                    ) {
                        ad.enableRewardVerification()
                        ad.show(activity, rewardVerificationStarted, rewardVerificationCompleted)
                    }

                    override fun showWithoutRewardVerification(activity: Activity, onUserEarnedReward: () -> Unit) {
                        ad.show(
                            activity,
                            OnUserEarnedRewardListener {
                                trackRewardEarnedWithoutVerification(ad.fullScreenContentCallback)
                                onUserEarnedReward()
                            },
                        )
                    }
                },
            )

            override fun onAdFailedToLoad(error: LoadAdError) = onFailedToLoad(error.toString())
        },
        fullScreenContentCallback = events.asFullScreenContentCallback(),
    )
}

/**
 * Tracks a reward AdMob reported on the device for an ad shown without RevenueCat reward verification. With
 * verification, the reward-verification poll tracks the earn itself.
 */
private fun trackRewardEarnedWithoutVerification(trackingCallback: Any?) {
    val metadata = (trackingCallback as? TrackingFullScreenContentCallback)?.rewardTrackingMetadata() ?: return
    trackIfConfigured {
        adTracker.trackFromAdapter(
            AdRewardEarnedUnverifiedData(
                networkName = metadata.networkName,
                mediatorName = metadata.mediatorName,
                adFormat = metadata.adFormat,
                placement = metadata.placement,
                adUnitId = metadata.adUnitId,
                impressionId = metadata.impressionId,
                rewardVerificationEnabled = false,
            ),
        )
    }
}
