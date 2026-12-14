@file:OptIn(InternalRevenueCatAPI::class, ExperimentalPreviewRevenueCatUIPurchasesAPI::class)

package com.revenuecat.purchases.admob.checkpoints

import android.app.Activity
import android.content.Context
import android.os.Handler
import android.os.Looper
import com.google.android.gms.ads.AdError
import com.google.android.gms.ads.FullScreenContentCallback
import com.revenuecat.purchases.InternalRevenueCatAPI
import com.revenuecat.purchases.Purchases
import com.revenuecat.purchases.PurchasesError
import com.revenuecat.purchases.PurchasesErrorCode
import com.revenuecat.purchases.admob.threading.runOnMainIfPresent
import com.revenuecat.purchases.ui.revenuecatui.ExperimentalPreviewRevenueCatUIPurchasesAPI
import com.revenuecat.purchases.ui.revenuecatui.checkpoints.AdPresenter

/**
 * The full-screen events a checkpoint presentation reacts to, whatever the ad format. A presentation moves them to
 * the main thread itself, whichever thread they arrive on.
 */
internal class FullScreenEvents(
    val onDismissed: () -> Unit,
    val onFailedToShow: (message: String) -> Unit,
)

/**
 * Loads the ad for [adUnitId] through the adapter's load-and-track path, so the usual RevenueCat ad events are
 * tracked, and wires [events] to it. A parameter of each presentation so tests can substitute a fake ad.
 */
internal typealias LoadAd<AdT> = (
    context: Context,
    adUnitId: String,
    placement: String,
    events: FullScreenEvents,
    onLoaded: (AdT) -> Unit,
    onFailedToLoad: (message: String) -> Unit,
) -> Unit

internal typealias RunOnMain = (() -> Unit) -> Unit

internal fun runOnMainThread(): RunOnMain {
    val mainHandler = Handler(Looper.getMainLooper())
    return { block -> runOnMainIfPresent(mainHandler, block) }
}

internal fun currentActivity(): Activity? =
    if (Purchases.isConfigured) Purchases.sharedInstance.currentActivity else null

internal fun adFailed(code: PurchasesErrorCode, message: String): AdPresenter.Completion.Result =
    AdPresenter.Completion.Result.failed(PurchasesError(code, message))

internal fun FullScreenEvents.asFullScreenContentCallback(): FullScreenContentCallback =
    object : FullScreenContentCallback() {
        override fun onAdDismissedFullScreenContent() = onDismissed()

        override fun onAdFailedToShowFullScreenContent(error: AdError) = onFailedToShow(error.toString())
    }
