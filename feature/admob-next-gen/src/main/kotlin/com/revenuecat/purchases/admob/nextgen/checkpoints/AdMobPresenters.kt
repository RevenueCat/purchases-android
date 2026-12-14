@file:OptIn(ExperimentalPreviewRevenueCatUIPurchasesAPI::class)

package com.revenuecat.purchases.admob.nextgen.checkpoints

import com.revenuecat.purchases.PurchasesErrorCode
import com.revenuecat.purchases.admob.nextgen.Logger
import com.revenuecat.purchases.ads.events.types.AdFormat
import com.revenuecat.purchases.ui.revenuecatui.ExperimentalPreviewRevenueCatUIPurchasesAPI
import com.revenuecat.purchases.ui.revenuecatui.checkpoints.AdPresenter

/**
 * Creates a presenter of AdMob ads for checkpoint ad steps, which delegates each step to the presenter for its ad
 * format.
 *
 * Register one instance on `Purchases.sharedInstance.adPresenter` to handle every AdMob format the adapter
 * supports; register [AdMobInterstitialPresenter], [AdMobRewardedPresenter] or
 * [AdMobRewardedInterstitialPresenter] instead if the app only ever configures one format.
 *
 * AdMob ad units are format-locked, so an ad step whose format has no presenter here fails immediately rather than
 * being loaded through a presenter that would only report a no-fill.
 *
 * The checkpoint presenters need the RevenueCat UI library (`purchases-ui`) in the app, which this adapter does not
 * bring in by itself.
 */
@JvmSynthetic
@ExperimentalPreviewRevenueCatUIPurchasesAPI
@Suppress("FunctionName")
public fun AdMobPresenter(): AdPresenter = FormatDispatchingPresenter(
    interstitialPresenter = AdMobInterstitialPresenter(),
    rewardedPresenter = AdMobRewardedPresenter(),
    rewardedInterstitialPresenter = AdMobRewardedInterstitialPresenter(),
)

/**
 * Creates a presenter of AdMob interstitial ads for checkpoint ad steps.
 *
 * Register it on `Purchases.sharedInstance.adPresenter` so a resolved ad step loads the configured ad unit
 * through the adapter's load-and-track path (so the usual RevenueCat ad events are tracked) and shows it from the
 * current activity. The checkpoint passes once the ad is dismissed. The checkpoint identifier is used as the
 * tracking placement.
 */
@JvmSynthetic
@ExperimentalPreviewRevenueCatUIPurchasesAPI
@Suppress("FunctionName")
public fun AdMobInterstitialPresenter(): AdPresenter = InterstitialPresenter { InterstitialPresentation() }

/**
 * Creates a presenter of AdMob rewarded ads for checkpoint ad steps, which completes the checkpoint once any
 * reward has been verified.
 *
 * Register it on `Purchases.sharedInstance.adPresenter` so a resolved ad step loads the configured ad unit
 * through the adapter's load-and-track path, enables RevenueCat reward verification, and shows it from the
 * current activity. Once the customer earns the reward, RevenueCat verifies it server-side and grants the
 * configured virtual currency or entitlement before the checkpoint completes, so its result reflects what was
 * granted. The checkpoint passes only on a verified reward: an ad closed early, or a reward that fails
 * verification, gates like a dismissed paywall.
 *
 * When the ad step does not verify rewards ([AdPresenter.Params.rewardVerificationEnabled] is false), the ad is
 * shown without reward verification and RevenueCat grants nothing. The checkpoint passes only once AdMob reports
 * the reward on the device. The checkpoint identifier is used as the tracking placement.
 */
@JvmSynthetic
@ExperimentalPreviewRevenueCatUIPurchasesAPI
@Suppress("FunctionName")
public fun AdMobRewardedPresenter(): AdPresenter =
    RewardedPresenter { RewardedPresentation(AdFormat.REWARDED, ::loadAndTrackRewarded) }

/**
 * Creates a presenter of AdMob rewarded interstitial ads for checkpoint ad steps. It behaves like
 * [AdMobRewardedPresenter] for the rewarded interstitial format.
 */
@JvmSynthetic
@ExperimentalPreviewRevenueCatUIPurchasesAPI
@Suppress("FunctionName")
public fun AdMobRewardedInterstitialPresenter(): AdPresenter =
    RewardedPresenter { RewardedPresentation(AdFormat.REWARDED_INTERSTITIAL, ::loadAndTrackRewardedInterstitial) }

internal class FormatDispatchingPresenter(
    private val interstitialPresenter: AdPresenter,
    private val rewardedPresenter: AdPresenter,
    private val rewardedInterstitialPresenter: AdPresenter,
) : AdPresenter {

    override fun present(params: AdPresenter.Params, completion: AdPresenter.Completion) {
        when (params.adFormat) {
            AdFormat.INTERSTITIAL -> interstitialPresenter.present(params, completion)
            AdFormat.REWARDED -> rewardedPresenter.present(params, completion)
            AdFormat.REWARDED_INTERSTITIAL -> rewardedInterstitialPresenter.present(params, completion)
            else -> {
                val message = CheckpointPresenterStrings.unsupportedFormat(params.adFormat)
                Logger.w(message)
                completion.complete(adFailed(PurchasesErrorCode.ConfigurationError, message))
            }
        }
    }
}

internal class InterstitialPresenter(
    private val newPresentation: () -> InterstitialPresentation,
) : AdPresenter {

    // A presentation in flight is referenced from here until it reports, whatever the ad SDK holds on to.
    private val activePresentations = mutableSetOf<InterstitialPresentation>()

    override fun present(params: AdPresenter.Params, completion: AdPresenter.Completion) {
        val presentation = newPresentation()
        activePresentations += presentation
        presentation.start(
            adUnitId = params.adIdentifier,
            mediator = params.mediator,
            placement = params.checkpointIdentifier,
        ) { result ->
            activePresentations -= presentation
            completion.complete(result)
        }
    }
}

internal class RewardedPresenter(
    private val newPresentation: () -> RewardedPresentation,
) : AdPresenter {

    // A presentation in flight is referenced from here until it reports, whatever the ad SDK holds on to.
    private val activePresentations = mutableSetOf<RewardedPresentation>()

    override fun present(params: AdPresenter.Params, completion: AdPresenter.Completion) {
        val presentation = newPresentation()
        activePresentations += presentation
        presentation.start(
            adUnitId = params.adIdentifier,
            mediator = params.mediator,
            placement = params.checkpointIdentifier,
            rewardVerificationEnabled = params.rewardVerificationEnabled,
        ) { result ->
            activePresentations -= presentation
            completion.complete(result)
        }
    }
}
