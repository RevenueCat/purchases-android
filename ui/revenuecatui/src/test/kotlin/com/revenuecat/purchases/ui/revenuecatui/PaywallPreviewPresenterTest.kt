package com.revenuecat.purchases.ui.revenuecatui

import android.app.Activity
import android.content.Intent
import android.net.Uri
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.revenuecat.purchases.Offering
import com.revenuecat.purchases.common.workflows.PublishedWorkflow
import com.revenuecat.purchases.common.workflows.WorkflowStep
import com.revenuecat.purchases.common.workflows.WorkflowTriggerAction
import com.revenuecat.purchases.paywalls.PaywallData
import com.revenuecat.purchases.ui.revenuecatui.data.testdata.TestData
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.assertj.core.api.Assertions.assertThat
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(AndroidJUnit4::class)
class PaywallPreviewPresenterTest {

    private val paywallData = PaywallData(
        id = "abcd",
        templateName = "template1",
        config = TestData.template1Offering.paywall!!.config,
        localization = TestData.template1Offering.paywall!!.localizedConfiguration
            .let { (locale, config) -> mapOf(locale.toString() to config) },
        assetBaseURL = TestData.template1Offering.paywall!!.assetBaseURL,
    )

    private val offering = Offering(
        identifier = "1234",
        serverDescription = "Main offering",
        metadata = emptyMap(),
        availablePackages = TestData.template1Offering.availablePackages,
        paywall = paywallData,
    )

    private val mockActivity = mockk<Activity>(relaxed = true)

    @Before
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun intentFor(url: String): Intent =
        Intent().apply { data = Uri.parse(url) }

    private fun presenterFor(
        launched: (offeringId: String) -> Unit = {},
    ) = PaywallPreviewPresenter(
        loadWorkflow = { _, _, _ -> error("Unexpected workflow request") },
        launchPaywall = { _, offeringId -> launched(offeringId) },
    )

    @Test
    fun `workflow preview without fallback paywall is handled`() {
        var request: Triple<String, String, Map<String, String>>? = null
        val presenter = PaywallPreviewPresenter(loadWorkflow = { id, token, selection ->
            request = Triple(id, token, selection)
            WorkflowPreviewContent(mockk(), mockk(), mockk())
        })
        val result = presenter.handle(
            locateOffering = { error("A workflow preview must not resolve the fallback paywall") },
            intent = intentFor("rc://rc-paywall-preview?workflow_id=wf&variants=exp%3Db&preview_token=t"),
            activity = mockActivity,
        )
        assertThat(result).isTrue()
        verify { mockActivity.startActivity(any()) }
        assertThat(request).isEqualTo(Triple("wf", "t", mapOf("version" to "published", "variants" to "exp=b")))
    }

    @Test
    fun `workflow preview starts at the selected screen when it exists in the returned flow`() {
        val steps = listOf("first", "second", "missing_screen").associateWith { WorkflowStep(it, "screen", screenId = it) }
        val workflow = PublishedWorkflow(
            id = "wf",
            displayName = "Preview",
            initialStepId = "first",
            initialTrigger = WorkflowTriggerAction.Step("first"),
            steps = steps,
            screens = mapOf("first" to mockk(), "second" to mockk()),
        )
        val preview = WorkflowPreviewContent(workflow, mockk(), mockk())

        val selected = preview.startingAt("second").workflow
        assertThat(selected.initialStepId).isEqualTo("second")
        assertThat(selected.initialTrigger).isNull()
        for (start in listOf("missing_screen", "absent", null)) {
            assertThat(preview.startingAt(start).workflow).isEqualTo(workflow)
        }
    }

    // region Synchronous guard checks

    @Test
    fun `no intent data returns false`() {
        val result = presenterFor().handle(
            locateOffering = { null },
            intent = Intent(),
            activity = mockActivity,
        )
        assertThat(result).isFalse()
    }

    @Test
    fun `unrecognised host returns false`() {
        val result = presenterFor().handle(
            locateOffering = { null },
            intent = intentFor("rc://NOT_THE_RIGHT_HOST?offering_id=1234&paywall_id=abcd"),
            activity = mockActivity,
        )
        assertThat(result).isFalse()
    }

    @Test
    fun `too few query parameters returns false`() {
        val result = presenterFor().handle(
            locateOffering = { null },
            intent = intentFor("rc://rc-paywall-preview?offering_id=1234"),
            activity = mockActivity,
        )
        assertThat(result).isFalse()
    }

    @Test
    fun `empty offering_id returns false`() {
        val result = presenterFor().handle(
            locateOffering = { null },
            intent = intentFor("rc://rc-paywall-preview?offering_id=&paywall_id=abcd"),
            activity = mockActivity,
        )
        assertThat(result).isFalse()
    }

    @Test
    fun `empty paywall_id returns false`() {
        val result = presenterFor().handle(
            locateOffering = { null },
            intent = intentFor("rc://rc-paywall-preview?offering_id=1234&paywall_id="),
            activity = mockActivity,
        )
        assertThat(result).isFalse()
    }

    // endregion

    // region Async behaviour

    @Test
    fun `valid url returns true and calls locateOffering with correct id`() {
        var locatedOfferingId: String? = null

        val result = presenterFor().handle(
            locateOffering = { offeringId ->
                locatedOfferingId = offeringId
                null
            },
            intent = intentFor("rc://rc-paywall-preview?offering_id=1234&paywall_id=abcd"),
            activity = mockActivity,
        )

        assertThat(result).isTrue()
        assertThat(locatedOfferingId).isEqualTo("1234")
    }

    @Test
    fun `failing to locate offering does not launch paywall`() {
        var launched = false

        presenterFor(launched = { launched = true }).handle(
            locateOffering = { throw RuntimeException("network error") },
            intent = intentFor("rc://rc-paywall-preview?offering_id=1234&paywall_id=abcd"),
            activity = mockActivity,
        )

        assertThat(launched).isFalse()
    }

    @Test
    fun `null offering does not launch paywall`() {
        var launched = false

        presenterFor(launched = { launched = true }).handle(
            locateOffering = { null },
            intent = intentFor("rc://rc-paywall-preview?offering_id=1234&paywall_id=abcd"),
            activity = mockActivity,
        )

        assertThat(launched).isFalse()
    }

    @Test
    fun `wrong paywall id does not launch paywall`() {
        var launched = false

        presenterFor(launched = { launched = true }).handle(
            locateOffering = { offering }, // offering has paywall id "abcd"
            intent = intentFor("rc://rc-paywall-preview?offering_id=1234&paywall_id=wxyz"),
            activity = mockActivity,
        )

        assertThat(launched).isFalse()
    }

    @Test
    fun `finishing activity does not launch paywall`() {
        var launched = false
        val finishingActivity = mockk<Activity>(relaxed = true) {
            every { isFinishing } returns true
        }

        presenterFor(launched = { launched = true }).handle(
            locateOffering = { offering },
            intent = intentFor("rc://rc-paywall-preview?offering_id=1234&paywall_id=abcd"),
            activity = finishingActivity,
        )

        assertThat(launched).isFalse()
    }

    @Test
    fun `destroyed activity does not launch paywall`() {
        var launched = false
        val destroyedActivity = mockk<Activity>(relaxed = true) {
            every { isDestroyed } returns true
        }

        presenterFor(launched = { launched = true }).handle(
            locateOffering = { offering },
            intent = intentFor("rc://rc-paywall-preview?offering_id=1234&paywall_id=abcd"),
            activity = destroyedActivity,
        )

        assertThat(launched).isFalse()
    }

    @Test
    fun `happy path launches paywall with correct offering id`() {
        var launchedOfferingId: String? = null

        val result = presenterFor(launched = { launchedOfferingId = it }).handle(
            locateOffering = { offering },
            intent = intentFor("rc://rc-paywall-preview?offering_id=1234&paywall_id=abcd"),
            activity = mockActivity,
        )

        assertThat(result).isTrue()
        assertThat(launchedOfferingId).isEqualTo("1234")
    }

    @Test
    fun `paywall link with workflow id and no token launches published paywall`() {
        var launchedOfferingId: String? = null

        val result = presenterFor(launched = { launchedOfferingId = it }).handle(
            locateOffering = { offering },
            intent = intentFor("rc://rc-paywall-preview?offering_id=1234&paywall_id=abcd&workflow_id=wf"),
            activity = mockActivity,
        )

        assertThat(result).isTrue()
        assertThat(launchedOfferingId).isEqualTo("1234")
    }

    // endregion
}
