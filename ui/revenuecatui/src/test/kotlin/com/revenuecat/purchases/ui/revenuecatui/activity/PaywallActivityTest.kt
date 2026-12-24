package com.revenuecat.purchases.ui.revenuecatui.activity

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.graphics.Color
import androidx.core.content.IntentCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.ViewModelProvider
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.core.app.launchActivity
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.revenuecat.purchases.CacheFetchPolicy
import com.revenuecat.purchases.DangerousSettings
import com.revenuecat.purchases.InternalRevenueCatAPI
import com.revenuecat.purchases.Offering
import com.revenuecat.purchases.Offerings
import com.revenuecat.purchases.Purchases
import com.revenuecat.purchases.PurchasesAreCompletedBy
import com.revenuecat.purchases.common.workflows.WorkflowResolution
import com.revenuecat.purchases.interfaces.ReceiveOfferingsCallback
import com.revenuecat.purchases.paywalls.components.StackComponent
import com.revenuecat.purchases.paywalls.components.common.Background
import com.revenuecat.purchases.paywalls.components.common.ComponentsConfig
import com.revenuecat.purchases.paywalls.components.common.ExitOffer
import com.revenuecat.purchases.paywalls.components.common.ExitOffers
import com.revenuecat.purchases.paywalls.components.common.LocaleId
import com.revenuecat.purchases.paywalls.components.common.LocalizationData
import com.revenuecat.purchases.paywalls.components.common.LocalizationKey
import com.revenuecat.purchases.paywalls.components.common.PaywallComponentsConfig
import com.revenuecat.purchases.paywalls.components.common.PaywallComponentsData
import com.revenuecat.purchases.paywalls.components.properties.ColorInfo
import com.revenuecat.purchases.paywalls.components.properties.ColorScheme
import com.revenuecat.purchases.paywalls.events.PaywallEvent
import com.revenuecat.purchases.paywalls.events.PaywallEventType
import com.revenuecat.purchases.ui.revenuecatui.OfferingSelection
import com.revenuecat.purchases.ui.revenuecatui.PaywallListener
import com.revenuecat.purchases.ui.revenuecatui.PaywallOptions
import com.revenuecat.purchases.ui.revenuecatui.checkpoints.CheckpointsManager
import com.revenuecat.purchases.ui.revenuecatui.checkpoints.FlowDismissalSource
import com.revenuecat.purchases.ui.revenuecatui.checkpoints.ExitOfferDismissalHandoff
import com.revenuecat.purchases.ui.revenuecatui.checkpoints.StandardCheckpointCoordinator
import com.revenuecat.purchases.ui.revenuecatui.data.PaywallState
import com.revenuecat.purchases.ui.revenuecatui.data.PaywallViewModelImpl
import com.revenuecat.purchases.ui.revenuecatui.data.testdata.TestData
import com.revenuecat.purchases.ui.revenuecatui.helpers.UiConfig
import com.revenuecat.purchases.ui.revenuecatui.paywallViewModelKey
import io.mockk.Runs
import io.mockk.coEvery
import io.mockk.every
import io.mockk.just
import io.mockk.mockk
import io.mockk.mockkObject
import io.mockk.unmockkAll
import io.mockk.verify
import org.assertj.core.api.Assertions.assertThat
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowActivity.IntentForResult
import java.net.URL

@RunWith(AndroidJUnit4::class)
class PaywallActivityTest {

    private val mockPurchases = mockk<Purchases>()

    @Before
    @OptIn(InternalRevenueCatAPI::class)
    fun setUp() {
        val offering = TestData.template1Offering
        val offerings = Offerings(current = offering, all = mapOf(offering.identifier to offering))
        mockkObject(Purchases)
        every { Purchases.sharedInstance } returns mockPurchases
        every { mockPurchases.getCustomerInfo(CacheFetchPolicy.CACHE_ONLY, any()) } just Runs
        every { mockPurchases.internalCpManagerSlot } returns null
        every { mockPurchases.purchasesAreCompletedBy } returns PurchasesAreCompletedBy.REVENUECAT
        every { mockPurchases.storefrontCountryCode } returns "US"
        every { mockPurchases.preferredUILocaleOverride } returns null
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
        PaywallActivityNonSerializableArgsStore.clear()
    }

    @Test
    fun `activity finishes gracefully when not launched through SDK`() {
        // Arrange - launch without SDK extras (simulating Google automated testing)
        val intent = Intent(
            ApplicationProvider.getApplicationContext<Context>(),
            PaywallActivity::class.java,
        )

        // Act - launch the activity (it should finish immediately in onCreate)
        val scenario = launchActivity<PaywallActivity>(intent)

        // Assert - activity should be destroyed (finished gracefully without crashing)
        assertThat(scenario.state).isEqualTo(Lifecycle.State.DESTROYED)
    }

    @Test
    @Config(sdk = [24, 33, 34])
    fun `activity finishes gracefully when args extra is another Parcelable type`() {
        val intent = Intent(
            ApplicationProvider.getApplicationContext<Context>(),
            PaywallActivity::class.java,
        ).putExtra(PaywallActivity.ARGS_EXTRA, PaywallResult.Cancelled)

        val scenario = launchActivity<PaywallActivity>(intent)

        assertThat(scenario.state).isEqualTo(Lifecycle.State.DESTROYED)
    }

    @Test
    @Config(sdk = [24, 33, 34])
    fun `activity reads args on every API level`() {
        val offeringSelection = OfferingSelection.IdAndPresentedOfferingContext(
            offeringId = TestData.template1Offering.identifier,
            presentedOfferingContext = null,
        )
        val args = PaywallActivityArgs(offeringIdAndPresentedOfferingContext = offeringSelection)
        val intent = Intent(
            ApplicationProvider.getApplicationContext<Context>(),
            PaywallActivity::class.java,
        ).putExtra(PaywallActivity.ARGS_EXTRA, args)
        val viewModelKey = PaywallOptions.Builder(dismissRequest = {})
            .setOfferingSelection(offeringSelection)
            .setShouldDisplayDismissButton(DEFAULT_DISPLAY_DISMISS_BUTTON)
            .build()
            .let(::paywallViewModelKey)

        val scenario = launchActivity<PaywallActivity>(intent)
        InstrumentationRegistry.getInstrumentation().waitForIdleSync()

        scenario.onActivity { activity ->
            assertThat(activity.isFinishing).isFalse()
            val viewModel = ViewModelProvider(activity).get(viewModelKey, PaywallViewModelImpl::class.java)
            assertThat(viewModel.state.value).isInstanceOf(PaywallState.Loaded::class.java)
        }
    }

    @Test
    fun `activity paywall resets to Loading only after activity is destroyed`() {
        val offeringSelection = OfferingSelection.IdAndPresentedOfferingContext(
            offeringId = TestData.template1Offering.identifier,
            presentedOfferingContext = null,
        )
        val args = PaywallActivityArgs(offeringIdAndPresentedOfferingContext = offeringSelection)
        val intent = Intent(
            ApplicationProvider.getApplicationContext<Context>(),
            PaywallActivity::class.java,
        ).putExtra(PaywallActivity.ARGS_EXTRA, args)
        val viewModelKey = PaywallOptions.Builder(dismissRequest = {})
            .setOfferingSelection(offeringSelection)
            .setShouldDisplayDismissButton(DEFAULT_DISPLAY_DISMISS_BUTTON)
            .build()
            .let(::paywallViewModelKey)
        lateinit var viewModel: PaywallViewModelImpl

        val scenario = launchActivity<PaywallActivity>(intent)
        InstrumentationRegistry.getInstrumentation().waitForIdleSync()
        scenario.onActivity { activity ->
            viewModel = ViewModelProvider(activity).get(viewModelKey, PaywallViewModelImpl::class.java)
            assertThat(viewModel.state.value).isInstanceOf(PaywallState.Loaded::class.java)

            viewModel.closePaywall()

            assertThat(activity.isFinishing).isTrue()
            assertThat(viewModel.state.value).isInstanceOf(PaywallState.Loaded::class.java)
        }

        scenario.moveToState(Lifecycle.State.DESTROYED)
        assertThat(scenario.state).isEqualTo(Lifecycle.State.DESTROYED)
        assertThat(viewModel.state.value).isEqualTo(PaywallState.Loading)
    }

    @Test
    fun `activity configuration change retains loaded paywall without reloading`() {
        val offeringSelection = OfferingSelection.IdAndPresentedOfferingContext(
            offeringId = TestData.template1Offering.identifier,
            presentedOfferingContext = null,
        )
        val args = PaywallActivityArgs(offeringIdAndPresentedOfferingContext = offeringSelection)
        val intent = Intent(
            ApplicationProvider.getApplicationContext<Context>(),
            PaywallActivity::class.java,
        ).putExtra(PaywallActivity.ARGS_EXTRA, args)
        val viewModelKey = PaywallOptions.Builder(dismissRequest = {})
            .setOfferingSelection(offeringSelection)
            .setShouldDisplayDismissButton(DEFAULT_DISPLAY_DISMISS_BUTTON)
            .build()
            .let(::paywallViewModelKey)
        lateinit var retainedViewModel: PaywallViewModelImpl
        lateinit var renderedState: PaywallState

        val scenario = launchActivity<PaywallActivity>(intent)
        InstrumentationRegistry.getInstrumentation().waitForIdleSync()
        scenario.onActivity { activity ->
            retainedViewModel = ViewModelProvider(activity).get(viewModelKey, PaywallViewModelImpl::class.java)
            renderedState = retainedViewModel.state.value
            assertThat(renderedState).isInstanceOf(PaywallState.Loaded::class.java)
        }

        verify(exactly = 1) {
            mockPurchases.track(match { it is PaywallEvent && it.type == PaywallEventType.IMPRESSION })
        }

        scenario.recreate()
        InstrumentationRegistry.getInstrumentation().waitForIdleSync()

        scenario.onActivity { activity ->
            val recreatedViewModel = ViewModelProvider(activity).get(viewModelKey, PaywallViewModelImpl::class.java)
            assertThat(recreatedViewModel).isSameAs(retainedViewModel)
            assertThat(recreatedViewModel.state.value).isSameAs(renderedState)
        }
        verify(exactly = 1) {
            mockPurchases.track(match { it is PaywallEvent && it.type == PaywallEventType.IMPRESSION })
        }
    }

    @Test
    fun `activity dismissed by back press returns cancelled result referencing non serializable args`() {
        val key = PaywallActivityNonSerializableArgsStore.store(
            PaywallActivityNonSerializableArgs(listener = mockk<PaywallListener>(relaxed = true)),
        )

        val scenario = launchActivity<PaywallActivity>(intentWithNonSerializableArgsKey(key))
        InstrumentationRegistry.getInstrumentation().waitForIdleSync()

        scenario.onActivity { activity ->
            activity.onBackPressedDispatcher.onBackPressed()

            assertThat(activity.isFinishing).isTrue()
            val shadowActivity = shadowOf(activity)
            assertThat(shadowActivity.resultCode).isEqualTo(Activity.RESULT_OK)
            val resultIntent = shadowActivity.resultIntent
            assertThat(
                IntentCompat.getParcelableExtra(resultIntent, PaywallActivity.RESULT_EXTRA, PaywallResult::class.java),
            ).isEqualTo(PaywallResult.Cancelled)
            assertThat(resultIntent.getIntExtra(PaywallActivity.NON_SERIALIZABLE_ARGS_KEY_EXTRA, 0)).isEqualTo(key)
        }
    }

    @Test
    fun `activity removes stored non serializable args when it finishes`() {
        val key = PaywallActivityNonSerializableArgsStore.store(
            PaywallActivityNonSerializableArgs(listener = mockk<PaywallListener>(relaxed = true)),
        )
        val scenario = launchActivity<PaywallActivity>(intentWithNonSerializableArgsKey(key))
        InstrumentationRegistry.getInstrumentation().waitForIdleSync()

        scenario.onActivity { activity -> activity.onBackPressedDispatcher.onBackPressed() }
        scenario.moveToState(Lifecycle.State.DESTROYED)

        assertThat(PaywallActivityNonSerializableArgsStore.get(key)).isNull()
    }

    @Test
    fun `activity keeps stored non serializable args across recreation`() {
        val args = PaywallActivityNonSerializableArgs(listener = mockk<PaywallListener>(relaxed = true))
        val key = PaywallActivityNonSerializableArgsStore.store(args)
        val scenario = launchActivity<PaywallActivity>(intentWithNonSerializableArgsKey(key))
        InstrumentationRegistry.getInstrumentation().waitForIdleSync()

        scenario.recreate()
        InstrumentationRegistry.getInstrumentation().waitForIdleSync()

        assertThat(PaywallActivityNonSerializableArgsStore.get(key)).isSameAs(args)
        scenario.onActivity { activity -> assertThat(activity.isFinishing).isFalse() }
    }

    @Test
    fun `pending dismissal survives recreation and completes once when the exit offer returns`() {
        val exitOffering = TestData.template2Offering
        val offering = offeringWithExitOffer(exitOffering)
        val offerings = Offerings(
            current = offering,
            all = listOf(offering, exitOffering).associateBy { it.identifier },
        )
        every { mockPurchases.getOfferings(any()) } answers {
            firstArg<ReceiveOfferingsCallback>().onReceived(offerings)
        }
        val selection = OfferingSelection.IdAndPresentedOfferingContext(offering.identifier, null)
        val intent = PaywallContract().createIntent(
            ApplicationProvider.getApplicationContext(),
            PaywallActivityArgs(offeringIdAndPresentedOfferingContext = selection),
        )
        val viewModelKey = PaywallOptions.Builder(dismissRequest = {})
            .setOfferingSelection(selection)
            .setShouldDisplayDismissButton(DEFAULT_DISPLAY_DISMISS_BUTTON)
            .build()
            .let(::paywallViewModelKey)
        val completions = mutableListOf<Boolean>()
        launchActivity<PaywallActivity>(intent).use { scenario ->
            InstrumentationRegistry.getInstrumentation().waitForIdleSync()
            var exitOfferRequestCode = Activity.RESULT_CANCELED
            scenario.onActivity { activity ->
                val viewModels = ViewModelProvider(activity)
                viewModels[ExitOfferDismissalHandoff::class.java].stage { completions += it }
                val paywall = viewModels[viewModelKey, PaywallViewModelImpl::class.java]
                assertThat(paywall.preloadedExitOffering).isEqualTo(exitOffering)
                paywall.closePaywall()
                exitOfferRequestCode = requireNotNull(shadowOf(activity).nextStartedActivityForResult).requestCode
                assertThat(activity.isFinishing).isFalse()
                assertThat(completions).isEmpty()
            }

            scenario.recreate()
            assertThat(completions).isEmpty()

            scenario.onActivity { activity ->
                val dispatched = activity.activityResultRegistry.dispatchResult(
                    exitOfferRequestCode,
                    Activity.RESULT_OK,
                    PaywallActivity.createResultIntent(PaywallResult.Cancelled, nonSerializableArgsKey = null),
                )
                assertThat(dispatched).isTrue()
                assertThat(activity.isFinishing).isTrue()
                assertThat(completions).isEmpty()
            }
            scenario.moveToState(Lifecycle.State.DESTROYED)
            assertThat(completions).containsExactly(true)
        }
    }

    @Test
    @OptIn(InternalRevenueCatAPI::class)
    fun `nested exit offers survive recreation and only the origin records a close`() {
        val finalOffer = TestData.template2Offering
        val intermediate = offeringWithExitOffer(finalOffer, "intermediate")
        val origin = offeringWithExitOffer(intermediate, "origin")
        val offerings = Offerings(origin, listOf(origin, intermediate, finalOffer).associateBy { it.identifier })
        every { mockPurchases.getOfferings(any()) } answers { firstArg<ReceiveOfferingsCallback>().onReceived(offerings) }
        val presentationsAllowed = mutableListOf<Boolean>()
        val coordinator = mockk<StandardCheckpointCoordinator>()
        every {
            coordinator.flowDismissed(mockPurchases, match { it.appUserID == "user" }, FlowDismissalSource.STANDALONE_PAYWALL, any())
        } answers { presentationsAllowed += lastArg<Boolean>() }
        every { mockPurchases.internalCpManagerSlot } returns CheckpointsManager().apply {
            standardCheckpointCoordinator = coordinator
        }
        every { mockPurchases.appUserID } returns "user"

        val originIntent = PaywallContract().createIntent(
            ApplicationProvider.getApplicationContext(),
            PaywallActivityArgs(
                offeringIdAndPresentedOfferingContext = OfferingSelection.IdAndPresentedOfferingContext(origin.identifier, null),
            ),
        )
        launchActivity<PaywallActivity>(originIntent).use { first ->
            val toIntermediate = first.closeIntoExitOffer(origin, intermediate)
            launchActivity<PaywallActivity>(toIntermediate.intent).use { middle ->
                val toFinal = middle.closeIntoExitOffer(intermediate, finalOffer)
                launchActivity<PaywallActivity>(toFinal.intent).use { last ->
                    middle.moveToState(Lifecycle.State.CREATED)
                    middle.recreate()
                    assertThat(presentationsAllowed).isEmpty()
                    last.onActivity { it.onBackPressedDispatcher.onBackPressed() }
                    last.moveToState(Lifecycle.State.DESTROYED)
                    assertThat(presentationsAllowed).isEmpty()
                }
                middle.finishAfterExitOffer(toFinal.requestCode)
                assertThat(presentationsAllowed).isEmpty()
            }
            first.finishAfterExitOffer(toIntermediate.requestCode)
            assertThat(presentationsAllowed).containsExactly(true)
        }
    }

    private fun ActivityScenario<PaywallActivity>.closeIntoExitOffer(
        offering: Offering,
        expectedExit: Offering,
    ): IntentForResult {
        lateinit var launched: IntentForResult
        onActivity { activity ->
            val selection = OfferingSelection.IdAndPresentedOfferingContext(offering.identifier, null)
            val key = PaywallOptions.Builder(dismissRequest = {})
                .setOfferingSelection(selection)
                .setShouldDisplayDismissButton(DEFAULT_DISPLAY_DISMISS_BUTTON)
                .build()
                .let(::paywallViewModelKey)
            val model = ViewModelProvider(activity)[key, PaywallViewModelImpl::class.java]
            assertThat(model.preloadedExitOffering).isEqualTo(expectedExit)
            model.closePaywall()
            launched = requireNotNull(shadowOf(activity).nextStartedActivityForResult)
        }
        return launched
    }

    private fun ActivityScenario<PaywallActivity>.finishAfterExitOffer(requestCode: Int) {
        moveToState(Lifecycle.State.RESUMED)
        onActivity { activity ->
            val result = PaywallActivity.createResultIntent(PaywallResult.Cancelled, nonSerializableArgsKey = null)
            assertThat(activity.activityResultRegistry.dispatchResult(requestCode, Activity.RESULT_OK, result)).isTrue()
            assertThat(activity.isFinishing).isTrue()
        }
        moveToState(Lifecycle.State.DESTROYED)
    }

    @OptIn(InternalRevenueCatAPI::class)
    private fun offeringWithExitOffer(exitOffering: Offering, identifier: String = "offering-with-exit-offer"): Offering {
        val locale = LocaleId("en_US")
        return Offering(
            identifier = identifier,
            serverDescription = "",
            metadata = emptyMap(),
            availablePackages = listOf(TestData.Packages.monthly),
            paywallComponents = Offering.PaywallComponents(
                UiConfig(),
                PaywallComponentsData(
                    templateName = "template",
                    assetBaseURL = URL("https://assets.paywalls.com"),
                    componentsConfig = ComponentsConfig(
                        base = PaywallComponentsConfig(
                            stack = StackComponent(components = listOf(TestData.Components.monthlyPackageComponent)),
                            background = Background.Color(ColorScheme(light = ColorInfo.Hex(Color.WHITE))),
                            stickyFooter = null,
                        ),
                    ),
                    componentsLocalizations = mapOf(
                        locale to mapOf(LocalizationKey("title") to LocalizationData.Text("Title")),
                    ),
                    defaultLocaleIdentifier = locale,
                    exitOffers = ExitOffers(dismiss = ExitOffer(offeringId = exitOffering.identifier)),
                ),
            ),
        )
    }

    @Test
    fun `exit offer purchase keeps the originating hit and suppresses presentation on host removal`() {
        val handoff = ExitOfferDismissalHandoff()
        val presentations = mutableListOf<Boolean>()
        handoff.stage { presentations += it }
        val args = PaywallActivity.createExitOfferArgs(PaywallActivityArgs(), TestData.template2Offering, handoff)
        val stored = PaywallActivityNonSerializableArgsStore.get(requireNotNull(args.nonSerializableArgsKey))!!

        requireNotNull(stored.exitOfferOutcomeObserver).invoke(mockk(), true, TestData.template2Offering)
        assertThat(presentations).isEmpty()
        handoff.complete()
        handoff.complete()

        assertThat(presentations).containsExactly(false)
    }

    @Test
    fun `exit offer args get their own stored non serializable args entry`() {
        val args = PaywallActivityNonSerializableArgs(
            listener = mockk<PaywallListener>(relaxed = true),
            workflowPreview = mockk(),
        )
        val key = PaywallActivityNonSerializableArgsStore.store(args)
        val currentArgs = PaywallActivityArgs(requiredEntitlementIdentifier = "pro", nonSerializableArgsKey = key)

        val exitOfferArgs = PaywallActivity.createExitOfferArgs(currentArgs, TestData.template2Offering, ExitOfferDismissalHandoff())

        assertThat(currentArgs.isExitOffer).isFalse()
        assertThat(exitOfferArgs.isExitOffer).isTrue()
        val exitOfferKey = requireNotNull(exitOfferArgs.nonSerializableArgsKey)
        assertThat(exitOfferKey).isNotEqualTo(key)
        assertThat(exitOfferArgs.requiredEntitlementIdentifier).isEqualTo("pro")
        assertThat(exitOfferArgs.offeringIdAndPresentedOfferingContext?.offeringId)
            .isEqualTo(TestData.template2Offering.identifier)
        assertThat(PaywallActivityNonSerializableArgsStore.get(exitOfferKey)).isEqualTo(args.copy(workflowPreview = null))
        assertThat(PaywallActivityNonSerializableArgsStore.get(key)).isSameAs(args)
    }

    @Test
    fun `exit offer args carry no stored entry when the launching paywall has none`() {
        val currentArgs = PaywallActivityArgs(requiredEntitlementIdentifier = "pro")

        val exitOfferArgs = PaywallActivity.createExitOfferArgs(currentArgs, TestData.template2Offering, ExitOfferDismissalHandoff())

        assertThat(exitOfferArgs.nonSerializableArgsKey).isNull()
    }

    private fun intentWithNonSerializableArgsKey(key: Int): Intent {
        val args = PaywallActivityArgs(
            offeringIdAndPresentedOfferingContext = OfferingSelection.IdAndPresentedOfferingContext(
                offeringId = TestData.template1Offering.identifier,
                presentedOfferingContext = null,
            ),
            nonSerializableArgsKey = key,
        )
        return Intent(
            ApplicationProvider.getApplicationContext<Context>(),
            PaywallActivity::class.java,
        ).putExtra(PaywallActivity.ARGS_EXTRA, args)
    }
}
