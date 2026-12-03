package com.revenuecat.purchases.admob.nextgen.checkpoints

import com.revenuecat.purchases.ads.events.types.AdFormat
import com.revenuecat.purchases.ads.events.types.AdMediatorName

internal object CheckpointPresenterStrings {

    fun unsupportedMediator(mediator: AdMediatorName): String =
        "AdMob checkpoint presenters only present AdMob ad units, but the checkpoint ad step is configured for " +
            "mediator '${mediator.name}'."

    fun unsupportedFormat(adFormat: AdFormat): String =
        "AdMobPresenter cannot present checkpoint ad steps with ad format '${adFormat.name}'. Supported formats: " +
            "interstitial, rewarded, rewarded_interstitial."

    fun loadFailed(adFormat: AdFormat, adUnitId: String, message: String): String =
        "Failed to load the ${adFormat.name} ad '$adUnitId' for a checkpoint: $message"

    fun noActivity(adFormat: AdFormat): String =
        "No started Activity is available to present the ${adFormat.name} ad from."

    fun showFailed(adFormat: AdFormat, message: String): String =
        "Failed to show the ${adFormat.name} ad for a checkpoint: $message"

    fun verificationFailed(adFormat: AdFormat, adUnitId: String): String =
        "The reward of the ${adFormat.name} ad '$adUnitId' could not be verified, so the checkpoint is not passed."

    // The types' own toString() is the value class wrapper, which is not something to show a customer.
    private val AdMediatorName.name: String
        get() = when (this) {
            AdMediatorName.AD_MOB -> "AdMob"
            AdMediatorName.APP_LOVIN -> "AppLovin"
            AdMediatorName.LEVEL_PLAY -> "LevelPlay"
            else -> toString()
        }

    private val AdFormat.name: String
        get() = when (this) {
            AdFormat.INTERSTITIAL -> "interstitial"
            AdFormat.REWARDED -> "rewarded"
            AdFormat.REWARDED_INTERSTITIAL -> "rewarded interstitial"
            else -> toString()
        }
}
