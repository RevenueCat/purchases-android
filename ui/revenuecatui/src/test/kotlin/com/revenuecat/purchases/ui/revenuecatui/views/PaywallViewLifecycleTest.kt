package com.revenuecat.purchases.ui.revenuecatui.views

import android.content.res.Configuration
import android.os.Bundle
import android.os.Looper
import android.view.View
import android.widget.FrameLayout
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import com.revenuecat.purchases.DangerousSettings
import com.revenuecat.purchases.InternalRevenueCatAPI
import com.revenuecat.purchases.Offerings
import com.revenuecat.purchases.Purchases
import com.revenuecat.purchases.PurchasesAreCompletedBy
import com.revenuecat.purchases.common.workflows.PublishedWorkflow
import com.revenuecat.purchases.common.workflows.WorkflowResolution
import com.revenuecat.purchases.common.workflows.WorkflowScreen
import com.revenuecat.purchases.common.workflows.WorkflowStep
import com.revenuecat.purchases.common.workflows.WorkflowTrigger
import com.revenuecat.purchases.common.workflows.WorkflowTriggerAction
import com.revenuecat.purchases.common.workflows.WorkflowTriggerType
import com.revenuecat.purchases.interfaces.ReceiveOfferingsCallback
import com.revenuecat.purchases.paywalls.components.StackComponent
import com.revenuecat.purchases.paywalls.components.common.Background
import com.revenuecat.purchases.paywalls.components.common.ComponentsConfig
import com.revenuecat.purchases.paywalls.components.common.LocaleId
import com.revenuecat.purchases.paywalls.components.common.PaywallComponentsConfig
import com.revenuecat.purchases.paywalls.components.properties.ColorInfo
import com.revenuecat.purchases.paywalls.components.properties.ColorScheme
import com.revenuecat.purchases.ui.revenuecatui.InternalPaywall
import com.revenuecat.purchases.ui.revenuecatui.PaywallOptions
import com.revenuecat.purchases.ui.revenuecatui.data.PaywallState
import com.revenuecat.purchases.ui.revenuecatui.data.PaywallViewModel
import com.revenuecat.purchases.ui.revenuecatui.data.PaywallViewModelImpl
import com.revenuecat.purchases.ui.revenuecatui.data.testdata.TestData
import com.revenuecat.purchases.ui.revenuecatui.getPaywallViewModel
import com.revenuecat.purchases.ui.revenuecatui.helpers.UiConfig
import com.revenuecat.purchases.withPresentedCheckpointIdentifier
import io.mockk.Runs
import io.mockk.coEvery
import io.mockk.every
import io.mockk.just
import io.mockk.mockk
import io.mockk.mockkObject
import io.mockk.unmockkAll
import java.net.URL
import org.assertj.core.api.Assertions.assertThat
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf

@RunWith(RobolectricTestRunner::class)
class PaywallViewLifecycleTest {

    @get:Rule
    val composeTestRule = createEmptyComposeRule()

    private val mockPurchases = mockk<Purchases>()

    @Before
    @OptIn(InternalRevenueCatAPI::class)
    fun setUp() {
        val offering = TestData.template1Offering
        val offerings = Offerings(current = offering, all = mapOf(offering.identifier to offering))
        mockkObject(Purchases)
        every { Purchases.sharedInstance } returns mockPurchases
        every { mockPurchases.purchasesAreCompletedBy } returns PurchasesAreCompletedBy.REVENUECAT
        every { mockPurchases.storefrontCountryCode } returns "US"
        every { mockPurchases.preferredUILocaleOverride } returns null
        every { mockPurchases.internalCpManagerSlot } returns null
        every { mockPurchases.track(any()) } just Runs
        every { mockPurchases.currentConfiguration } returns mockk {
            every { dangerousSettings } returns DangerousSettings()
        }
        every { mockPurchases.getOfferings(any()) } answers {
            firstArg<ReceiveOfferingsCallback>().onReceived(offerings)
        }
        coEvery { mockPurchases.resolveWorkflowForPresentation(any()) } returns WorkflowResolution.NoWorkflow
    }

    @After
    fun tearDown() {
        unmockkAll()
    }

    @Test
    fun `PaywallView resets to Loading only after detaching from the window`() {
        val offering = TestData.template1Offering
        val activity = Robolectric.buildActivity(PaywallViewHostActivity::class.java).setup().get()
        val container = FrameLayout(activity)
        activity.setContentView(container)
        val paywall = PaywallView(
            context = activity, offering = offering, listener = null, fontProvider = null,
            shouldDisplayDismissButton = true, dismissHandler = {},
        )
        container.addView(paywall)
        shadowOf(Looper.getMainLooper()).idle()
        val viewModel = modelFor(paywall)
        assertThat(viewModel.state.value).isInstanceOf(PaywallState.Loaded::class.java)

        viewModel.closePaywall()
        assertThat(viewModel.state.value).isInstanceOf(PaywallState.Loaded::class.java)

        container.removeAllViews()
        shadowOf(Looper.getMainLooper()).idle()

        assertThat(viewModel.state.value).isEqualTo(PaywallState.Loading)
    }

    @Test
    @OptIn(InternalRevenueCatAPI::class)
    fun `views of the same offering from different checkpoints keep separate models`() {
        val offering = TestData.template1Offering
        val activity = Robolectric.buildActivity(PaywallViewHostActivity::class.java).setup().get()
        val container = FrameLayout(activity)
        activity.setContentView(container)
        fun contextFor(checkpoint: String) =
            offering.withPresentedCheckpointIdentifier(checkpoint, traceId = null).presentedOfferingContext
        fun mount(checkpoint: String) = PaywallView(activity).also {
            it.setOfferingId(offering.identifier, contextFor(checkpoint))
            container.addView(it)
        }
        val first = mount("settings")
        val second = mount("profile")
        composeTestRule.waitForIdle()
        fun checkpoint(view: PaywallView) =
            (modelFor(view).state.value as PaywallState.Loaded).offering.presentedOfferingContext?.checkpointIdentifier
        assertThat(modelFor(first)).isNotSameAs(modelFor(second))
        assertThat(checkpoint(first)).isEqualTo("settings")
        assertThat(checkpoint(second)).isEqualTo("profile")

        second.setOfferingId(offering.identifier, contextFor("account"))
        composeTestRule.waitForIdle()
        assertThat(checkpoint(second)).isEqualTo("account")
        assertThat(checkpoint(first)).isEqualTo("settings")
    }

    @Test
    fun `reattaching the same view keeps the second workflow step`() {
        stubTwoStepWorkflow()
        val activity = Robolectric.buildActivity(PaywallViewHostActivity::class.java).setup().get()
        val container = FrameLayout(activity)
        activity.setContentView(container)
        val view = PaywallView(activity)
        container.addView(view)
        idle()
        advanceToSecondStep(modelFor(view))

        container.removeView(view)
        idle()
        container.addView(view)
        idle()
        assertThat(modelFor(view).workflowState.value?.currentStepId).isEqualTo("second")
    }

    @Test
    fun `reopening the same embedded paywall starts a fresh workflow without accumulating models`() {
        stubTwoStepWorkflow()
        val activity = Robolectric.buildActivity(PaywallViewHostActivity::class.java).setup().get()
        val container = FrameLayout(activity)
        activity.setContentView(container)
        val models = mutableSetOf<PaywallViewModel>()

        repeat(8) {
            val view = PaywallView(activity)
            view.setDismissHandler { container.removeView(view) }
            container.addView(view)
            composeTestRule.waitForIdle()
            val model = modelFor(view)
            models.add(model)
            advanceToSecondStep(model)
            model.closePaywall()
            composeTestRule.waitForIdle()
            assertThat(container.childCount).isZero()
        }
        assertThat(models).hasSize(1)
    }

    @Test
    fun `rotating an embedded paywall keeps the second workflow step`() {
        stubTwoStepWorkflow()
        val controller = Robolectric.buildActivity(EmbeddedPaywallHostActivity::class.java).setup()
        val original = controller.get()
        idle()
        advanceToSecondStep(modelFor(original.paywall))

        controller.configurationChange(Configuration(original.resources.configuration).apply {
            orientation = Configuration.ORIENTATION_LANDSCAPE
        })
        assertThat(controller.get()).isNotSameAs(original)
        controller.visible()
        idle()
        val recreated = controller.get()
        val model = modelFor(recreated.paywall)
        assertThat(model.workflowState.value?.currentStepId).isEqualTo("second")
        model.closePaywall()
        assertThat(recreated.dismissed).isTrue()
        assertThat(original.dismissed).isFalse()
    }

    @Test
    fun `rotating a compose paywall keeps the second workflow step`() {
        stubTwoStepWorkflow()
        val controller = Robolectric.buildActivity(PaywallViewHostActivity::class.java).setup()
        lateinit var model: PaywallViewModel
        fun mount(activity: ComponentActivity) {
            activity.setContent {
                val options = PaywallOptions.Builder(dismissRequest = {}).build()
                val current = getPaywallViewModel(options)
                SideEffect { model = current }
                InternalPaywall(options, current)
            }
            idle()
        }
        val original = controller.get()
        mount(original)
        advanceToSecondStep(model)
        val landscape = Configuration(original.resources.configuration).apply {
            orientation = Configuration.ORIENTATION_LANDSCAPE
        }
        controller.configurationChange(landscape)
        assertThat(controller.get()).isNotSameAs(original)
        mount(controller.get())
        assertThat(model.workflowState.value?.currentStepId).isEqualTo("second")
    }

    private fun idle() = shadowOf(Looper.getMainLooper()).idle()

    private fun advanceToSecondStep(model: PaywallViewModel) {
        assertThat(model.workflowState.value?.currentStepId).isEqualTo("first")
        model.handleWorkflowAction("next", WorkflowTriggerType.ON_PRESS)
        idle()
        assertThat(model.workflowState.value?.currentStepId).isEqualTo("second")
    }

    private fun stubTwoStepWorkflow() {
        val offering = TestData.offeringWithNoPaywall
        val offerings = Offerings(offering, mapOf(offering.identifier to offering))
        every { mockPurchases.getOfferings(any()) } answers {
            firstArg<ReceiveOfferingsCallback>().onReceived(offerings)
        }
        val first = WorkflowStep(
            id = "first", type = "screen", screenId = "screen",
            triggers = listOf(WorkflowTrigger("Next", WorkflowTriggerType.ON_PRESS, "forward", "next")),
            triggerActions = mapOf("forward" to WorkflowTriggerAction.Step("second")),
        )
        val second = WorkflowStep(id = "second", type = "screen", screenId = "screen")
        val screen = WorkflowScreen(
            templateName = "template_v2", assetBaseURL = URL("https://example.com"),
            componentsConfig = ComponentsConfig(base = PaywallComponentsConfig(
                stack = StackComponent(components = listOf(TestData.Components.monthlyPackageComponent)),
                background = Background.Color(ColorScheme(light = ColorInfo.Hex(0))),
                stickyFooter = null,
            )),
            componentsLocalizations = mapOf(LocaleId("en_US") to emptyMap()),
            offeringIdentifier = offering.identifier,
        )
        val workflow = PublishedWorkflow(
            id = "workflow", displayName = "Test", initialStepId = first.id,
            steps = mapOf(first.id to first, second.id to second), screens = mapOf("screen" to screen),
        )
        coEvery { mockPurchases.resolveWorkflowForPresentation(any()) } returns WorkflowResolution.Found(workflow.id)
        every { mockPurchases.appUserID } returns "user"
        coEvery { mockPurchases.awaitWorkflowBlobRef(workflow.id) } returns null
        coEvery { mockPurchases.awaitGetWorkflow(workflow.id) } returns workflow
        coEvery { mockPurchases.awaitGetUiConfig() } returns UiConfig()
    }

    private fun modelFor(view: PaywallView): PaywallViewModelImpl =
        view.currentViewModel as PaywallViewModelImpl

}

class PaywallViewHostActivity : ComponentActivity()

class EmbeddedPaywallHostActivity : ComponentActivity() {
    lateinit var paywall: PaywallView
    var dismissed = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        paywall = PaywallView(this).apply {
            id = android.R.id.custom
            setDismissHandler { dismissed = true }
        }
        setContentView(paywall)
    }
}
