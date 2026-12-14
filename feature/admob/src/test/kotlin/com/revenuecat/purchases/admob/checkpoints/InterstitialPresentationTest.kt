@file:OptIn(ExperimentalPreviewRevenueCatUIPurchasesAPI::class)

package com.revenuecat.purchases.admob.checkpoints

import android.app.Activity
import com.revenuecat.purchases.PurchasesErrorCode
import com.revenuecat.purchases.ads.events.types.AdMediatorName
import com.revenuecat.purchases.ui.revenuecatui.ExperimentalPreviewRevenueCatUIPurchasesAPI
import com.revenuecat.purchases.ui.revenuecatui.checkpoints.AdPresenter
import io.mockk.mockk
import org.assertj.core.api.Assertions.assertThat
import org.junit.Test

class InterstitialPresentationTest {

    private val activity = mockk<Activity>()
    private val adLoad = FakeAdLoad<PresentableInterstitial>()
    private val results = mutableListOf<AdPresenter.Completion.Result>()
    private var currentActivity: Activity? = activity
    private val shownFrom = mutableListOf<Activity>()
    private val ad = PresentableInterstitial { shownFrom += it }

    private val presentation = InterstitialPresentation(
        loadAd = adLoad.load,
        activityProvider = { currentActivity },
        runOnMain = { it() },
    )

    @Test
    fun `loads the ad unit with the checkpoint identifier as placement`() {
        start()

        assertThat(adLoad.adUnitId).isEqualTo("ad-unit")
        assertThat(adLoad.placement).isEqualTo("checkpoint")
    }

    @Test
    fun `shows the loaded ad from the current activity and stays pending while it is on screen`() {
        start()
        adLoad.succeed(ad)

        assertThat(shownFrom).containsExactly(activity)
        assertThat(results).isEmpty()
    }

    @Test
    fun `reports shown once the ad is dismissed`() {
        start()
        adLoad.succeed(ad)
        adLoad.events.onDismissed()

        assertThat(results).containsExactly(AdPresenter.Completion.Result.Shown)
    }

    @Test
    fun `a load failure fails without showing anything`() {
        start()
        adLoad.fail("No fill.")

        assertThat(failure().error.code).isEqualTo(PurchasesErrorCode.UnknownError)
        assertThat(failure().error.underlyingErrorMessage).contains("ad-unit").contains("No fill.")
        assertThat(shownFrom).isEmpty()
    }

    @Test
    fun `fails without loading when no activity is available to load the ad with`() {
        currentActivity = null
        start()

        assertThat(failure().error.code).isEqualTo(PurchasesErrorCode.ConfigurationError)
        assertThat(adLoad.requested).isFalse()
    }

    @Test
    fun `a loaded ad fails when no activity is available to show it from`() {
        start()
        currentActivity = null
        adLoad.succeed(ad)

        assertThat(failure().error.code).isEqualTo(PurchasesErrorCode.ConfigurationError)
        assertThat(shownFrom).isEmpty()
    }

    @Test
    fun `a failure to show fails`() {
        start()
        adLoad.succeed(ad)
        adLoad.events.onFailedToShow("Already shown.")

        assertThat(failure().error.underlyingErrorMessage).contains("Already shown.")
    }

    @Test
    fun `an ad that throws when shown fails`() {
        start()
        adLoad.succeed(PresentableInterstitial { error("Simulated.") })

        assertThat(failure().error.code).isEqualTo(PurchasesErrorCode.UnknownError)
        assertThat(failure().error.underlyingErrorMessage).contains("Simulated.")
    }

    @Test
    fun `a mediator other than AdMob fails without loading`() {
        start(mediator = AdMediatorName.APP_LOVIN)

        assertThat(failure().error.code).isEqualTo(PurchasesErrorCode.ConfigurationError)
        assertThat(failure().error.underlyingErrorMessage).contains("'AppLovin'")
        assertThat(adLoad.requested).isFalse()
    }

    @Test
    fun `only the first terminal event is reported`() {
        start()
        adLoad.succeed(ad)
        adLoad.events.onDismissed()
        adLoad.events.onFailedToShow("Late.")
        adLoad.events.onDismissed()

        assertThat(results).containsExactly(AdPresenter.Completion.Result.Shown)
    }

    private fun start(mediator: AdMediatorName = AdMediatorName.AD_MOB) =
        presentation.start(adUnitId = "ad-unit", mediator = mediator, placement = "checkpoint") { results += it }

    private fun failure() = results.single() as AdPresenter.Completion.Result.Failed
}
