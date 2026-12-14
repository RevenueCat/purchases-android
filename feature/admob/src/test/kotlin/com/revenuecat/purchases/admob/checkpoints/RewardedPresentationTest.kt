@file:OptIn(ExperimentalPreviewRevenueCatUIPurchasesAPI::class)

package com.revenuecat.purchases.admob.checkpoints

import android.app.Activity
import com.revenuecat.purchases.PurchasesErrorCode
import com.revenuecat.purchases.ads.events.types.AdFormat
import com.revenuecat.purchases.ads.events.types.AdMediatorName
import com.revenuecat.purchases.ads.rewardverification.RewardVerificationResult
import com.revenuecat.purchases.ads.rewardverification.VerifiedReward
import com.revenuecat.purchases.ui.revenuecatui.ExperimentalPreviewRevenueCatUIPurchasesAPI
import com.revenuecat.purchases.ui.revenuecatui.checkpoints.AdPresenter
import io.mockk.every
import io.mockk.mockk
import org.assertj.core.api.Assertions.assertThat
import org.junit.Test

class RewardedPresentationTest {

    private val activity = mockk<Activity>()
    private val adLoad = FakeAdLoad<PresentableRewarded>()
    private val results = mutableListOf<AdPresenter.Completion.Result>()
    private var currentActivity: Activity? = activity
    private val ad = FakeRewarded()

    private val presentation = RewardedPresentation(
        adFormat = AdFormat.REWARDED,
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
    fun `with reward verification the ad is shown through the verifying path only`() {
        start(rewardVerificationEnabled = true)
        adLoad.succeed(ad)

        assertThat(ad.shownWithVerificationFrom).containsExactly(activity)
        assertThat(ad.shownWithoutVerificationFrom).isEmpty()
    }

    @Test
    fun `without reward verification the ad is shown through the plain path only`() {
        start(rewardVerificationEnabled = false)
        adLoad.succeed(ad)

        assertThat(ad.shownWithoutVerificationFrom).containsExactly(activity)
        assertThat(ad.shownWithVerificationFrom).isEmpty()
    }

    @Test
    fun `a verified reward that settles before dismissal waits for the dismissal`() {
        start()
        adLoad.succeed(ad)
        ad.rewardVerificationStarted()
        ad.rewardVerificationCompleted(verified())

        assertThat(results).isEmpty()
        adLoad.events.onDismissed()

        assertThat(results).containsExactly(AdPresenter.Completion.Result.Shown)
    }

    @Test
    fun `a dismissal while the reward is being verified waits for the verification`() {
        start()
        adLoad.succeed(ad)
        ad.rewardVerificationStarted()
        adLoad.events.onDismissed()

        assertThat(results).isEmpty()
        ad.rewardVerificationCompleted(verified())

        assertThat(results).containsExactly(AdPresenter.Completion.Result.Shown)
    }

    @Test
    fun `a reward that fails verification is not earned`() {
        start()
        adLoad.succeed(ad)
        ad.rewardVerificationStarted()
        adLoad.events.onDismissed()
        ad.rewardVerificationCompleted(RewardVerificationResult.failed)

        assertThat(results).containsExactly(AdPresenter.Completion.Result.RewardNotEarned)
    }

    @Test
    fun `closing the ad before earning the reward is not earned`() {
        start()
        adLoad.succeed(ad)
        adLoad.events.onDismissed()

        assertThat(results).containsExactly(AdPresenter.Completion.Result.RewardNotEarned)
    }

    @Test
    fun `without reward verification a reward reported on the device passes once dismissed`() {
        start(rewardVerificationEnabled = false)
        adLoad.succeed(ad)
        ad.onUserEarnedReward()

        assertThat(results).isEmpty()
        adLoad.events.onDismissed()

        assertThat(results).containsExactly(AdPresenter.Completion.Result.Shown)
    }

    @Test
    fun `without reward verification closing the ad before earning the reward is not earned`() {
        start(rewardVerificationEnabled = false)
        adLoad.succeed(ad)
        adLoad.events.onDismissed()

        assertThat(results).containsExactly(AdPresenter.Completion.Result.RewardNotEarned)
    }

    @Test
    fun `a load failure fails without showing anything`() {
        start()
        adLoad.fail("No fill.")

        assertThat(failure().error.code).isEqualTo(PurchasesErrorCode.UnknownError)
        assertThat(failure().error.underlyingErrorMessage).contains("ad-unit").contains("No fill.")
        assertThat(ad.shownWithVerificationFrom).isEmpty()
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
        assertThat(ad.shownWithVerificationFrom).isEmpty()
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
        ad.throwOnShow = true
        start()
        adLoad.succeed(ad)

        assertThat(failure().error.code).isEqualTo(PurchasesErrorCode.UnknownError)
        assertThat(failure().error.underlyingErrorMessage).contains("rewarded").contains("Simulated.")
    }

    @Test
    fun `a mediator other than AdMob fails without loading`() {
        start(mediator = AdMediatorName.APP_LOVIN)

        assertThat(failure().error.code).isEqualTo(PurchasesErrorCode.ConfigurationError)
        assertThat(adLoad.requested).isFalse()
    }

    @Test
    fun `only the first terminal event is reported`() {
        start()
        adLoad.succeed(ad)
        adLoad.events.onDismissed()
        ad.rewardVerificationStarted()
        ad.rewardVerificationCompleted(verified())
        adLoad.events.onDismissed()

        assertThat(results).containsExactly(AdPresenter.Completion.Result.RewardNotEarned)
    }

    private fun start(
        mediator: AdMediatorName = AdMediatorName.AD_MOB,
        rewardVerificationEnabled: Boolean = true,
    ) = presentation.start(
        adUnitId = "ad-unit",
        mediator = mediator,
        placement = "checkpoint",
        rewardVerificationEnabled = rewardVerificationEnabled,
    ) { results += it }

    private fun failure() = results.single() as AdPresenter.Completion.Result.Failed

    private fun verified() = mockk<RewardVerificationResult> {
        every { verifiedReward } returns mockk<VerifiedReward>()
    }

    private class FakeRewarded : PresentableRewarded {
        val shownWithVerificationFrom = mutableListOf<Activity>()
        val shownWithoutVerificationFrom = mutableListOf<Activity>()
        lateinit var rewardVerificationStarted: () -> Unit
        lateinit var rewardVerificationCompleted: (RewardVerificationResult) -> Unit
        lateinit var onUserEarnedReward: () -> Unit
        var throwOnShow = false

        override fun showWithRewardVerification(
            activity: Activity,
            rewardVerificationStarted: () -> Unit,
            rewardVerificationCompleted: (RewardVerificationResult) -> Unit,
        ) {
            if (throwOnShow) error("Simulated.")
            shownWithVerificationFrom += activity
            this.rewardVerificationStarted = rewardVerificationStarted
            this.rewardVerificationCompleted = rewardVerificationCompleted
        }

        override fun showWithoutRewardVerification(activity: Activity, onUserEarnedReward: () -> Unit) {
            shownWithoutVerificationFrom += activity
            this.onUserEarnedReward = onUserEarnedReward
        }
    }
}
