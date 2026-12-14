@file:OptIn(ExperimentalPreviewRevenueCatUIPurchasesAPI::class, InternalRevenueCatAPI::class)

package com.revenuecat.purchases.admob.checkpoints

import com.revenuecat.purchases.InternalRevenueCatAPI
import com.revenuecat.purchases.PurchasesErrorCode
import com.revenuecat.purchases.ads.events.types.AdFormat
import com.revenuecat.purchases.ads.events.types.AdMediatorName
import com.revenuecat.purchases.ui.revenuecatui.ExperimentalPreviewRevenueCatUIPurchasesAPI
import com.revenuecat.purchases.ui.revenuecatui.checkpoints.AdPresenter
import io.mockk.mockk
import org.assertj.core.api.Assertions.assertThat
import org.junit.Test

class AdMobPresenterTest {

    private val presentedBy = mutableListOf<String>()
    private val results = mutableListOf<AdPresenter.Completion.Result>()

    private val presenter = FormatDispatchingPresenter(
        interstitialPresenter = recording("interstitial"),
        rewardedPresenter = recording("rewarded"),
        rewardedInterstitialPresenter = recording("rewarded_interstitial"),
    )

    @Test
    fun `each supported format goes to its own presenter`() {
        listOf(AdFormat.INTERSTITIAL, AdFormat.REWARDED, AdFormat.REWARDED_INTERSTITIAL).forEach { present(it) }

        assertThat(presentedBy).containsExactly("interstitial", "rewarded", "rewarded_interstitial")
        assertThat(results).containsOnly(AdPresenter.Completion.Result.Shown)
    }

    @Test
    fun `an unsupported format fails right away without reaching a presenter`() {
        listOf(AdFormat.BANNER, AdFormat.NATIVE, AdFormat.APP_OPEN, AdFormat.fromString("holographic")).forEach {
            present(it)
        }

        assertThat(presentedBy).isEmpty()
        assertThat(results).hasSize(4).allSatisfy { result ->
            val error = (result as AdPresenter.Completion.Result.Failed).error
            assertThat(error.code).isEqualTo(PurchasesErrorCode.ConfigurationError)
        }
    }

    @Test
    fun `a format presenter passes the step parameters on and reports the presentation result`() {
        val adLoad = FakeAdLoad<PresentableRewarded>()
        val rewardedPresenter = RewardedPresenter {
            RewardedPresentation(AdFormat.REWARDED, adLoad.load, activityProvider = { mockk() }, runOnMain = { it() })
        }

        rewardedPresenter.present(params(AdFormat.REWARDED)) { results += it }

        assertThat(adLoad.adUnitId).isEqualTo("ad-unit")
        assertThat(adLoad.placement).isEqualTo("checkpoint")
        assertThat(results).isEmpty()
        adLoad.fail("No fill.")
        assertThat(results.single()).isInstanceOf(AdPresenter.Completion.Result.Failed::class.java)
    }

    private fun present(adFormat: AdFormat) = presenter.present(params(adFormat)) { results += it }

    private fun params(adFormat: AdFormat) = AdPresenter.Params(
        checkpointIdentifier = "checkpoint",
        adIdentifier = "ad-unit",
        mediator = AdMediatorName.AD_MOB,
        adFormat = adFormat,
        rewardVerificationEnabled = true,
    )

    private fun recording(name: String) = AdPresenter { _, completion ->
        presentedBy += name
        completion.complete(AdPresenter.Completion.Result.Shown)
    }
}
