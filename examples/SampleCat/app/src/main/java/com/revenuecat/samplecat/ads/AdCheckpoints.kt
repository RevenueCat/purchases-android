package com.revenuecat.samplecat.ads

import android.app.Application
import com.google.android.libraries.ads.mobile.sdk.MobileAds
import com.google.android.libraries.ads.mobile.sdk.initialization.InitializationConfig
import com.revenuecat.purchases.Purchases
import com.revenuecat.purchases.admob.nextgen.checkpoints.AdMobPresenter
import com.revenuecat.purchases.ui.revenuecatui.ExperimentalPreviewRevenueCatUIPurchasesAPI
import com.revenuecat.purchases.ui.revenuecatui.checkpoints.adPresenter
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/**
 * The AdMob side of the ad checkpoint sample.
 */
internal object AdCheckpoints {

    // Google's sample app id. Replace it with your own AdMob app id.
    private const val ADMOB_APP_ID = "ca-app-pub-3940256099942544~3347511713"

    @OptIn(ExperimentalPreviewRevenueCatUIPurchasesAPI::class)
    fun configure(application: Application) {
        // Google Mobile Ads asks to be initialized off the main thread.
        CoroutineScope(Dispatchers.IO).launch {
            MobileAds.initialize(application, InitializationConfig.Builder(ADMOB_APP_ID).build()) {}
        }
        Purchases.sharedInstance.adPresenter = AdMobPresenter()
    }
}
