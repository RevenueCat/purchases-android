@file:OptIn(InternalRevenueCatAPI::class, ExperimentalPreviewRevenueCatUIPurchasesAPI::class)

package com.revenuecat.purchases.admob.nextgen.checkpoints

import android.app.Activity
import com.google.android.libraries.ads.mobile.sdk.common.AdLoadCallback
import com.google.android.libraries.ads.mobile.sdk.common.AdRequest
import com.google.android.libraries.ads.mobile.sdk.common.FullScreenContentError
import com.google.android.libraries.ads.mobile.sdk.common.LoadAdError
import com.google.android.libraries.ads.mobile.sdk.interstitial.InterstitialAd
import com.google.android.libraries.ads.mobile.sdk.interstitial.InterstitialAdEventCallback
import com.revenuecat.purchases.InternalRevenueCatAPI
import com.revenuecat.purchases.Purchases
import com.revenuecat.purchases.PurchasesErrorCode
import com.revenuecat.purchases.admob.nextgen.Logger
import com.revenuecat.purchases.admob.nextgen.loadAndTrackInterstitialAd
import com.revenuecat.purchases.ads.events.types.AdFormat
import com.revenuecat.purchases.ads.events.types.AdMediatorName
import com.revenuecat.purchases.ui.revenuecatui.ExperimentalPreviewRevenueCatUIPurchasesAPI
import com.revenuecat.purchases.ui.revenuecatui.checkpoints.AdPresenter

/** The part of an interstitial ad the presentation needs, so tests can substitute a fake. */
internal fun interface PresentableInterstitial {
    fun show(activity: Activity)
}

/**
 * One checkpoint ad step: loads an interstitial, shows it, and reports a single terminal result once it is
 * dismissed or fails. All state is touched on the main thread only.
 */
internal class InterstitialPresentation(
    private val loadAd: LoadAd<PresentableInterstitial> = ::loadAndTrackInterstitial,
    private val activityProvider: () -> Activity? = ::currentActivity,
    private val runOnMain: RunOnMain = runOnMainThread(),
) {

    private var completion: ((AdPresenter.Completion.Result) -> Unit)? = null

    fun start(
        adUnitId: String,
        mediator: AdMediatorName,
        placement: String,
        completion: (AdPresenter.Completion.Result) -> Unit,
    ) {
        this.completion = completion

        if (mediator != AdMediatorName.AD_MOB) {
            fail(PurchasesErrorCode.ConfigurationError, CheckpointPresenterStrings.unsupportedMediator(mediator))
            return
        }

        val events = FullScreenEvents(
            onDismissed = { runOnMain { finish(AdPresenter.Completion.Result.Shown) } },
            onFailedToShow = { message ->
                runOnMain {
                    fail(
                        PurchasesErrorCode.UnknownError,
                        CheckpointPresenterStrings.showFailed(AdFormat.INTERSTITIAL, message),
                    )
                }
            },
        )
        loadAd(
            adUnitId,
            placement,
            events,
            { ad -> runOnMain { show(ad) } },
            { message ->
                runOnMain {
                    fail(
                        PurchasesErrorCode.UnknownError,
                        CheckpointPresenterStrings.loadFailed(AdFormat.INTERSTITIAL, adUnitId, message),
                    )
                }
            },
        )
    }

    private fun show(ad: PresentableInterstitial) {
        val activity = activityProvider() ?: run {
            fail(PurchasesErrorCode.ConfigurationError, CheckpointPresenterStrings.noActivity(AdFormat.INTERSTITIAL))
            return
        }
        try {
            ad.show(activity)
        } catch (@Suppress("TooGenericExceptionCaught") e: Exception) {
            fail(
                PurchasesErrorCode.UnknownError,
                CheckpointPresenterStrings.showFailed(AdFormat.INTERSTITIAL, e.toString()),
            )
        }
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

private fun loadAndTrackInterstitial(
    adUnitId: String,
    placement: String,
    events: FullScreenEvents,
    onLoaded: (PresentableInterstitial) -> Unit,
    onFailedToLoad: (String) -> Unit,
) {
    Purchases.sharedInstance.adTracker.loadAndTrackInterstitialAd(
        adRequest = AdRequest.Builder(adUnitId).build(),
        placement = placement,
        loadCallback = object : AdLoadCallback<InterstitialAd> {
            override fun onAdLoaded(ad: InterstitialAd) = onLoaded(PresentableInterstitial { ad.show(it) })

            override fun onAdFailedToLoad(adError: LoadAdError) = onFailedToLoad(adError.toString())
        },
        adEventCallback = object : InterstitialAdEventCallback {
            override fun onAdDismissedFullScreenContent() = events.onDismissed()

            override fun onAdFailedToShowFullScreenContent(fullScreenContentError: FullScreenContentError) =
                events.onFailedToShow(fullScreenContentError.toString())
        },
    )
}
