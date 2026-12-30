@file:OptIn(InternalRevenueCatAPI::class)

package com.revenuecat.purchases.ui.revenuecatui.data

import android.app.Activity
import android.content.Context
import androidx.arch.core.executor.testing.InstantTaskExecutorRule
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.revenuecat.purchases.CacheFetchPolicy
import com.revenuecat.purchases.CustomerInfo
import com.revenuecat.purchases.InternalRevenueCatAPI
import com.revenuecat.purchases.Offering
import com.revenuecat.purchases.Offerings
import com.revenuecat.purchases.Package
import com.revenuecat.purchases.PresentedOfferingContext
import com.revenuecat.purchases.PurchaseResult
import com.revenuecat.purchases.Purchases
import com.revenuecat.purchases.PurchasesAreCompletedBy
import com.revenuecat.purchases.PurchasesError
import com.revenuecat.purchases.PurchasesErrorCode
import com.revenuecat.purchases.PurchasesException
import com.revenuecat.purchases.Store
import com.revenuecat.purchases.checkpoints.CheckpointResolution
import com.revenuecat.purchases.checkpoints.StandardCheckpointIdentifier
import com.revenuecat.purchases.interfaces.PurchaseCallback
import com.revenuecat.purchases.interfaces.ReceiveCustomerInfoCallback
import com.revenuecat.purchases.models.StoreReplacementMode
import com.revenuecat.purchases.models.StoreTransaction
import com.revenuecat.purchases.paywalls.PaywallData
import com.revenuecat.purchases.paywalls.components.common.ProductChangeConfig
import com.revenuecat.purchases.paywalls.components.ButtonComponent
import com.revenuecat.purchases.paywalls.components.StackComponent
import com.revenuecat.purchases.paywalls.components.common.Background
import com.revenuecat.purchases.paywalls.components.common.ComponentsConfig
import com.revenuecat.purchases.paywalls.components.common.LocaleId
import com.revenuecat.purchases.paywalls.components.common.ExitOffer
import com.revenuecat.purchases.paywalls.components.common.ExitOffers
import com.revenuecat.purchases.paywalls.components.common.LocalizationData
import com.revenuecat.purchases.paywalls.components.common.LocalizationKey
import com.revenuecat.purchases.paywalls.components.common.PaywallComponentsConfig
import com.revenuecat.purchases.paywalls.components.common.PaywallComponentsData
import com.revenuecat.purchases.paywalls.components.common.StateDeclaration
import com.revenuecat.purchases.paywalls.components.common.StateUpdate
import com.revenuecat.purchases.paywalls.components.common.StateUpdateValue
import com.revenuecat.purchases.paywalls.components.properties.ColorInfo
import com.revenuecat.purchases.paywalls.components.properties.ColorScheme
import com.revenuecat.purchases.common.events.FeatureEvent
import com.revenuecat.purchases.common.workflows.PublishedWorkflow
import com.revenuecat.purchases.common.workflows.WorkflowResolution
import com.revenuecat.purchases.common.workflows.WorkflowScreen
import com.revenuecat.purchases.common.workflows.WorkflowStep
import com.revenuecat.purchases.common.workflows.WorkflowTrigger
import com.revenuecat.purchases.common.workflows.WorkflowTriggerAction
import com.revenuecat.purchases.common.workflows.WorkflowTriggerType
import com.revenuecat.purchases.paywalls.events.PaywallComponentType
import com.revenuecat.purchases.paywalls.events.PaywallEvent
import com.revenuecat.purchases.paywalls.events.PaywallEventType
import com.revenuecat.purchases.ui.revenuecatui.OfferingSelection
import com.revenuecat.purchases.ui.revenuecatui.FlowEvent
import com.revenuecat.purchases.ui.revenuecatui.PaywallInteractionEvent
import com.revenuecat.purchases.ui.revenuecatui.PaywallListener
import com.revenuecat.purchases.ui.revenuecatui.PaywallMode
import com.revenuecat.purchases.ui.revenuecatui.PaywallDismissReason
import com.revenuecat.purchases.ui.revenuecatui.PaywallErrorPresenter
import com.revenuecat.purchases.ui.revenuecatui.PaywallOptions
import com.revenuecat.purchases.ui.revenuecatui.PaywallPurchaseLogicParams
import com.revenuecat.purchases.ui.revenuecatui.PaywallPurchaseLogic
import com.revenuecat.purchases.ui.revenuecatui.PaywallPurchaseLogicWithCallback
import com.revenuecat.purchases.ui.revenuecatui.PurchaseLogic
import com.revenuecat.purchases.ui.revenuecatui.PurchaseLogicResult
import com.revenuecat.purchases.ui.revenuecatui.PurchaseLogicWithCallback
import com.revenuecat.purchases.ui.revenuecatui.activity.PaywallResult
import com.revenuecat.purchases.ui.revenuecatui.checkpoints.ExitOfferOutcomeObserver
import com.revenuecat.purchases.ui.revenuecatui.checkpoints.FlowDismissalSource
import com.revenuecat.purchases.ui.revenuecatui.checkpoints.CheckpointFailureKind
import com.revenuecat.purchases.ui.revenuecatui.checkpoints.ErrorPresenter
import com.revenuecat.purchases.ui.revenuecatui.components.PaywallAction
import com.revenuecat.purchases.ui.revenuecatui.data.testdata.MockResourceProvider
import com.revenuecat.purchases.ui.revenuecatui.data.testdata.TestData
import com.revenuecat.purchases.ui.revenuecatui.data.testdata.TestData.copy
import com.revenuecat.purchases.ui.revenuecatui.extensions.copy
import com.revenuecat.purchases.ui.revenuecatui.helpers.PaywallLegacyComponentInteraction
import com.revenuecat.purchases.ui.revenuecatui.helpers.PaywallWarning
import com.revenuecat.purchases.ui.revenuecatui.helpers.paywallPurchaseButtonAction
import com.revenuecat.purchases.ui.revenuecatui.helpers.toFlowEvent
import com.revenuecat.purchases.ui.revenuecatui.helpers.toInteractionEvent
import com.revenuecat.purchases.ui.revenuecatui.helpers.resolvedWebCheckoutInteractionUrl
import com.revenuecat.purchases.ui.revenuecatui.helpers.ResolvedOffer
import com.revenuecat.purchases.ui.revenuecatui.helpers.UiConfig
import com.revenuecat.purchases.ui.revenuecatui.helpers.nonEmptyMapOf
import com.revenuecat.purchases.ui.revenuecatui.utils.Resumable
import com.revenuecat.purchases.ui.revenuecatui.checkpoints.CheckpointsManager
import com.revenuecat.purchases.ui.revenuecatui.checkpoints.PaywallPresenter
import com.revenuecat.purchases.ui.revenuecatui.checkpoints.StandardCheckpointCoordinator
import io.mockk.Runs
import io.mockk.clearAllMocks
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.slot
import io.mockk.every
import io.mockk.just
import io.mockk.mockk
import io.mockk.mockkObject
import io.mockk.runs
import io.mockk.unmockkObject
import io.mockk.verify
import io.mockk.verifyOrder
import junit.framework.TestCase.fail
import kotlinx.coroutines.delay
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.setMain
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import org.assertj.core.api.Assertions.assertThat
import org.junit.After
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.shadows.ShadowLooper
import java.net.URL

private const val TEST_WAIT_MS = 5_000L

@Suppress("LargeClass")
@RunWith(AndroidJUnit4::class)
class PaywallViewModelTest {
    private val defaultOffering = TestData.template2Offering
    private val defaultOfferingParams =
        mapOf("offering" to JsonObject(mapOf("identifier" to JsonPrimitive(defaultOffering.identifier))))
    private val defaultLocaleIdentifier = LocaleId("en_US")
    private val spanishLocaleIdentifier = LocaleId("es_ES")
    private val localizedUrlKey = LocalizationKey("url")
    private val localizations = nonEmptyMapOf(
        defaultLocaleIdentifier to nonEmptyMapOf(
            LocalizationKey("dummy_text") to LocalizationData.Text("dummy text"),
        ),
    )
    private val emptyPaywallComponentsData = PaywallComponentsData(
        id = "paywall_id",
        templateName = "template",
        assetBaseURL = URL("https://assets.pawwalls.com"),
        componentsConfig = ComponentsConfig(
            base = PaywallComponentsConfig(
                // Need to have at least one PackageComponent for the PaywallState to be valid.
                stack = StackComponent(components = listOf(TestData.Components.monthlyPackageComponent)),
                background = Background.Color(ColorScheme(light = ColorInfo.Hex(Color.White.toArgb()))),
                stickyFooter = null,
            ),
        ),
        componentsLocalizations = localizations,
        defaultLocaleIdentifier = defaultLocaleIdentifier,
    )
    private val localizedUrlComponentsConfig = ComponentsConfig(
        base = PaywallComponentsConfig(
            stack = StackComponent(
                components = listOf(
                    ButtonComponent(
                        action = ButtonComponent.Action.NavigateTo(
                            destination = ButtonComponent.Destination.Url(
                                urlLid = localizedUrlKey,
                                method = ButtonComponent.UrlMethod.EXTERNAL_BROWSER,
                            ),
                        ),
                        stack = StackComponent(components = emptyList()),
                    ),
                    TestData.Components.monthlyPackageComponent,
                ),
            ),
            background = Background.Color(ColorScheme(light = ColorInfo.Hex(Color.White.toArgb()))),
        ),
    )
    private val localizedUrlLocalizations = mapOf(
        defaultLocaleIdentifier to mapOf(
            localizedUrlKey to LocalizationData.Text("https://revenuecat.com"),
        ),
        spanishLocaleIdentifier to emptyMap(),
    )

    private lateinit var purchases: PurchasesType
    private lateinit var customerInfo: CustomerInfo

    private lateinit var context: Context
    private lateinit var activity: Activity
    private lateinit var listener: PaywallListener

    private var dismissInvoked = false

    private val offerings = Offerings(
        defaultOffering,
        mapOf(
            TestData.template1Offering.identifier to TestData.template1Offering,
            TestData.template2Offering.identifier to TestData.template2Offering,
        ),
    )

    private val offeringWithWPL = Offering(
        identifier = "offering-id",
        serverDescription = "description",
        metadata = emptyMap(),
        availablePackages = listOf(TestData.Packages.monthly, TestData.Packages.annual),
        paywallComponents = Offering.PaywallComponents(UiConfig(), emptyPaywallComponentsData),
        webCheckoutURL = URL("https://test-web-billing.revenuecat.com"),
    )

    private val launchWebCheckoutWithCustomUrlAndPackage = PaywallAction.External.LaunchWebCheckout(
        customUrl = "https://revenuecat.com",
        autoDismiss = true,
        openMethod = ButtonComponent.UrlMethod.EXTERNAL_BROWSER,
        paramBehavior = PaywallAction.External.LaunchWebCheckout.ParamBehavior.Append(
            rcPackage = TestData.Packages.monthly,
            packageParam = "rc_package",
        ),
    )
    private val launchWebCheckoutWithCustomUrlNoPackage = PaywallAction.External.LaunchWebCheckout(
        customUrl = "https://revenuecat.com",
        autoDismiss = true,
        openMethod = ButtonComponent.UrlMethod.EXTERNAL_BROWSER,
        paramBehavior = PaywallAction.External.LaunchWebCheckout.ParamBehavior.Append(
            rcPackage = null,
            packageParam = "rc_package",
        ),
    )
    private val launchWebCheckoutWithCustomUrlNoPackageParam = PaywallAction.External.LaunchWebCheckout(
        customUrl = "https://revenuecat.com",
        autoDismiss = true,
        openMethod = ButtonComponent.UrlMethod.EXTERNAL_BROWSER,
        paramBehavior = PaywallAction.External.LaunchWebCheckout.ParamBehavior.Append(
            rcPackage = null,
            packageParam = null,
        ),
    )
    private val launchWebCheckoutWithPackage = PaywallAction.External.LaunchWebCheckout(
        customUrl = null,
        autoDismiss = true,
        openMethod = ButtonComponent.UrlMethod.EXTERNAL_BROWSER,
        paramBehavior = PaywallAction.External.LaunchWebCheckout.ParamBehavior.Append(
            rcPackage = TestData.Packages.monthly,
            packageParam = null,
        ),
    )
    private val launchWebCheckoutWithNoPackage = PaywallAction.External.LaunchWebCheckout(
        customUrl = null,
        autoDismiss = true,
        openMethod = ButtonComponent.UrlMethod.EXTERNAL_BROWSER,
        paramBehavior = PaywallAction.External.LaunchWebCheckout.ParamBehavior.Append(
            rcPackage = null,
            packageParam = null,
        ),
    )
    private val launchWebCheckoutWithoutAppendingPackage = PaywallAction.External.LaunchWebCheckout(
        customUrl = null,
        autoDismiss = true,
        openMethod = ButtonComponent.UrlMethod.EXTERNAL_BROWSER,
        paramBehavior = PaywallAction.External.LaunchWebCheckout.ParamBehavior.DoNotAppend,
    )

    @get:Rule
    var instantExecutorRule = InstantTaskExecutorRule()

    @Before
    fun setUp() {
        purchases = mockk()
        every { purchases.flowDismissalWork(any(), any()) } returns null
        coEvery { purchases.awaitPaywallPurchase(any(), any()) } coAnswers {
            purchases.awaitPurchase(firstArg())
        }
        customerInfo = mockk()

        activity = mockk()
        context = mockk()

        listener = mockk {
            every { onPurchasePackageInitiated(any(), any()) } answers {
                val resume = secondArg<Resumable>()
                resume(true)
            }
            every { onRestoreInitiated(any()) } answers {
                val resume = invocation.args[0] as Resumable
                resume(true)
            }
        }

        dismissInvoked = false

        coEvery { purchases.awaitOfferings() } returns offerings
        coEvery { purchases.awaitWorkflowBlobRef(any()) } returns null
        coEvery { purchases.awaitCustomerInfo(any()) } returns customerInfo
        every { purchases.purchasesAreCompletedBy } returns PurchasesAreCompletedBy.REVENUECAT

        every { customerInfo.activeSubscriptions } returns setOf()
        every { customerInfo.nonSubscriptionTransactions } returns listOf()

        every { purchases.storefrontCountryCode } returns "US"
        every { purchases.track(any()) } just Runs
        coEvery { purchases.awaitSyncPurchases() } returns customerInfo
        every { purchases.preferredUILocaleOverride } returns null
        coEvery { purchases.resolveWorkflowForPresentation(any()) } returns WorkflowResolution.NoWorkflow
        coEvery { purchases.awaitGetUiConfig() } returns UiConfig()

        every { listener.onPurchaseStarted(any()) } just runs
        every { listener.onPurchaseCompleted(any(), any()) } just runs
        every { listener.onPurchaseError(any()) } just runs
        every { listener.onRestoreStarted() } just runs
        every { listener.onRestoreCompleted(any()) } just runs
        every { listener.onRestoreError(any()) } just runs
        every { listener.onPurchaseCancelled() } just runs
        every { listener.onInteraction(any()) } just runs
        every { listener.onFlowEvent(any()) } just runs
    }

    @After
    internal fun tearDown() {
        clearAllMocks()
    }

    @Test
    fun `displayed offering is the resolved standalone offering and clears after dismissal`() {
        val model = create(offering = defaultOffering)

        assertThat(model.displayedOffering).isSameAs(defaultOffering)
        model.closePaywall()
        model.onPaywallDismissed()
        assertThat(model.displayedOffering).isNull()
    }

    // Completion Handler Callback Tests

    @Test
    fun `Custom completion handler restore purchases logic success triggers awaitSyncPurchases`() = runTest {
        every { purchases.purchasesAreCompletedBy } returns PurchasesAreCompletedBy.MY_APP

        val customRestoreCalled = MutableStateFlow(false)

        val myAppPurchaseLogic = TestAppPurchaseLogicWithCallbacks(
            null,
            customRestoreCalled,
            null,
            PurchaseLogicResult.Success,
        )

        val model = create(
            customPurchaseLogic = myAppPurchaseLogic,
        )

        model.restorePurchases()

        customRestoreCalled.first { it }

        coVerify(exactly = 1) { purchases.awaitSyncPurchases() }
        coVerify(exactly = 0) { listener.onRestoreStarted() }
        coVerify(exactly = 0) { listener.onRestoreCompleted(customerInfo) }
    }

    @Test
    fun `Custom completion handler restore purchases logic error does not trigger awaitSyncPurchases`() = runTest {
        every { purchases.purchasesAreCompletedBy } returns PurchasesAreCompletedBy.MY_APP

        val customRestoreCalled = MutableStateFlow(false)

        val myAppPurchaseLogic = TestAppPurchaseLogicWithCallbacks(
            null,
            customRestoreCalled,
            null,
            PurchaseLogicResult.Error(),
        )

        val model = create(
            customPurchaseLogic = myAppPurchaseLogic,
        )

        model.restorePurchases()

        customRestoreCalled.first { it }

        coVerify(exactly = 0) { purchases.awaitSyncPurchases() }
        coVerify(exactly = 0) { listener.onRestoreStarted() }
        coVerify(exactly = 0) { listener.onRestoreCompleted(customerInfo) }
    }

    @Test
    fun `Custom completion handler purchase logic success triggers awaitSyncPurchases`() = runTest {
        every { purchases.purchasesAreCompletedBy } returns PurchasesAreCompletedBy.MY_APP

        val customPurchaseCalled = MutableStateFlow(false)

        val myAppPurchaseLogic = TestAppPurchaseLogicWithCallbacks(
            customPurchaseCalled,
            null,
            PurchaseLogicResult.Success,
            null,
        )

        val model = create(
            customPurchaseLogic = myAppPurchaseLogic,
        )

        model.purchaseSelectedPackage(activity)

        customPurchaseCalled.first { it }

        coVerify(exactly = 1) { purchases.awaitSyncPurchases() }
        coVerify(exactly = 0) { listener.onPurchaseStarted(any()) }
        coVerify(exactly = 0) { listener.onPurchaseCompleted(customerInfo, any()) }

        assertThat(model.actionInProgress.value).isFalse
        assertThat(dismissInvoked).isTrue
    }

    @Test
    fun `Custom completion handler purchase logic cancelled doesn't trigger awaitSyncPurchases`() = runTest {
        every { purchases.purchasesAreCompletedBy } returns PurchasesAreCompletedBy.MY_APP

        val customPurchaseCalled = MutableStateFlow(false)

        val myAppPurchaseLogic = TestAppPurchaseLogicWithCallbacks(
            customPurchaseCalled,
            null,
            PurchaseLogicResult.Cancellation,
            null,
        )

        val model = create(
            customPurchaseLogic = myAppPurchaseLogic,
        )

        model.purchaseSelectedPackage(activity)

        customPurchaseCalled.first { it }

        coVerify(exactly = 0) { purchases.awaitSyncPurchases() }
        coVerify(exactly = 0) { listener.onPurchaseStarted(any()) }
        coVerify(exactly = 0) { listener.onPurchaseCancelled() }
    }

    @Test
    fun `Custom completion handler purchase logic error doesn't trigger awaitSyncPurchases`() = runTest {
        every { purchases.purchasesAreCompletedBy } returns PurchasesAreCompletedBy.MY_APP

        val customPurchaseCalled = MutableStateFlow(false)

        val myAppPurchaseLogic = TestAppPurchaseLogicWithCallbacks(
            customPurchaseCalled,
            null,
            PurchaseLogicResult.Error(),
            null,
        )

        val model = create(
            customPurchaseLogic = myAppPurchaseLogic,
        )

        model.purchaseSelectedPackage(activity)

        customPurchaseCalled.first { it }

        coVerify(exactly = 0) { purchases.awaitSyncPurchases() }
        coVerify(exactly = 0) { listener.onPurchaseStarted(any()) }
        coVerify(exactly = 0) { listener.onPurchaseError(any()) }
    }

    // Suspend (co-routine) Tests

    @Test
    fun `Custom suspend restore purchases logic success triggers awaitSyncPurchases`() = runTest {
        every { purchases.purchasesAreCompletedBy } returns PurchasesAreCompletedBy.MY_APP

        val customRestoreCalled = MutableStateFlow(false)

        val myAppPurchaseLogic = TestAppPurchaseLogicWithSuspend(
            null,
            customRestoreCalled,
            null,
            PurchaseLogicResult.Success,
        )

        val model = create(
            customPurchaseLogic = myAppPurchaseLogic,
        )

        model.restorePurchases()

        customRestoreCalled.first { it }

        coVerify(exactly = 1) { purchases.awaitSyncPurchases() }
        coVerify(exactly = 0) { listener.onRestoreStarted() }
        coVerify(exactly = 0) { listener.onRestoreCompleted(customerInfo) }
    }

    @Test
    fun `Custom suspend restore purchases logic error does not trigger awaitSyncPurchases`() = runTest {
        every { purchases.purchasesAreCompletedBy } returns PurchasesAreCompletedBy.MY_APP
        val customRestoreCalled = MutableStateFlow(false)

        val myAppPurchaseLogic = TestAppPurchaseLogicWithSuspend(
            null,
            customRestoreCalled,
            null,
            PurchaseLogicResult.Error(),
        )

        val model = create(
            customPurchaseLogic = myAppPurchaseLogic,
        )

        model.restorePurchases()

        customRestoreCalled.first { it }

        coVerify(exactly = 0) { purchases.awaitSyncPurchases() }
        coVerify(exactly = 0) { listener.onRestoreStarted() }
        coVerify(exactly = 0) { listener.onRestoreError(any()) }

        assertThat(model.actionInProgress.value).isFalse
    }

    @Test
    fun `Custom suspend purchase logic success triggers awaitSyncPurchases`() = runTest {
        every { purchases.purchasesAreCompletedBy } returns PurchasesAreCompletedBy.MY_APP

        val customPurchaseCalled = MutableStateFlow(false)

        val myAppPurchaseLogic = TestAppPurchaseLogicWithSuspend(
            customPurchaseCalled,
            null,
            PurchaseLogicResult.Success,
            null,
        )

        val model = create(
            customPurchaseLogic = myAppPurchaseLogic,
        )

        model.purchaseSelectedPackage(activity)

        customPurchaseCalled.first { it }

        coVerify(exactly = 1) { purchases.awaitSyncPurchases() }
        coVerify(exactly = 0) { listener.onPurchaseStarted(any()) }
        coVerify(exactly = 0) { listener.onPurchaseCompleted(customerInfo, any()) }

        assertThat(model.actionInProgress.value).isFalse
        assertThat(dismissInvoked).isTrue
    }

    @Test
    fun `Custom suspend purchase logic cancelled doesn't trigger awaitSyncPurchases`() = runTest {
        every { purchases.purchasesAreCompletedBy } returns PurchasesAreCompletedBy.MY_APP

        val customPurchaseCalled = MutableStateFlow(false)

        val myAppPurchaseLogic = TestAppPurchaseLogicWithSuspend(
            customPurchaseCalled,
            null,
            PurchaseLogicResult.Cancellation,
            null,
        )

        val model = create(
            customPurchaseLogic = myAppPurchaseLogic,
        )

        model.purchaseSelectedPackage(activity)

        customPurchaseCalled.first { it }

        coVerify(exactly = 0) { purchases.awaitSyncPurchases() }
        coVerify(exactly = 0) { listener.onPurchaseStarted(any()) }
        coVerify(exactly = 0) { listener.onPurchaseCancelled() }

        assertThat(model.actionInProgress.value).isFalse
    }

    @Test
    fun `Custom suspend purchase logic error doesn't trigger awaitSyncPurchases`() = runTest {
        every { purchases.purchasesAreCompletedBy } returns PurchasesAreCompletedBy.MY_APP

        val customPurchaseCalled = MutableStateFlow(false)

        val myAppPurchaseLogic = TestAppPurchaseLogicWithSuspend(
            customPurchaseCalled,
            null,
            PurchaseLogicResult.Error(),
            null,
        )

        val model = create(
            customPurchaseLogic = myAppPurchaseLogic,
        )

        model.purchaseSelectedPackage(activity)

        customPurchaseCalled.first { it }

        coVerify(exactly = 0) { purchases.awaitSyncPurchases() }
        coVerify(exactly = 0) { listener.onPurchaseStarted(any()) }
        coVerify(exactly = 0) { listener.onPurchaseError(any()) }

        assertThat(model.actionInProgress.value).isFalse
    }

    // Deprecated PurchaseLogic backward compatibility tests

    @Suppress("DEPRECATION")
    @Test
    fun `Deprecated callback PurchaseLogic still works via backward compatibility`() = runTest {
        every { purchases.purchasesAreCompletedBy } returns PurchasesAreCompletedBy.MY_APP

        val customPurchaseCalled = MutableStateFlow(false)

        val myAppPurchaseLogic = TestAppPurchaseLogicWithCallbacksDeprecated(
            customPurchaseCalled,
            null,
            PurchaseLogicResult.Success,
            null,
        )

        val model = create(
            customPurchaseLogic = myAppPurchaseLogic,
        )

        model.purchaseSelectedPackage(activity)

        customPurchaseCalled.first { it }

        coVerify(exactly = 1) { purchases.awaitSyncPurchases() }
        assertThat(dismissInvoked).isTrue
    }

    @Suppress("DEPRECATION")
    @Test
    fun `Deprecated suspend PurchaseLogic still works via backward compatibility`() = runTest {
        every { purchases.purchasesAreCompletedBy } returns PurchasesAreCompletedBy.MY_APP

        val customPurchaseCalled = MutableStateFlow(false)

        val myAppPurchaseLogic = TestAppPurchaseLogicWithSuspendDeprecated(
            customPurchaseCalled,
            null,
            PurchaseLogicResult.Success,
            null,
        )

        val model = create(
            customPurchaseLogic = myAppPurchaseLogic,
        )

        model.purchaseSelectedPackage(activity)

        customPurchaseCalled.first { it }

        coVerify(exactly = 1) { purchases.awaitSyncPurchases() }
        assertThat(dismissInvoked).isTrue
    }

    @Test
    fun `Initial state is correct`() {
        delayFetchingOfferings()

        val model = create()

        when (model.state.value) {
            is PaywallState.Loading -> {}
            is PaywallState.Error,
            is PaywallState.Loaded,
                -> fail("Invalid state")
        }

        assertThat(model.actionInProgress.value).isFalse
        assertThat(dismissInvoked).isFalse
    }

    @Test
    fun `updateState does not update if same state`() {
        val options = PaywallOptions.Builder(dismissRequest = { dismissInvoked = true })
            .setListener(listener)
            .build()
        val model = PaywallViewModelImpl(
            MockResourceProvider(),
            purchases,
            options,
            TestData.Constants.currentColorScheme,
            isDarkMode = false,
            shouldDisplayBlock = null,
        )
        coVerify(exactly = 1) { purchases.awaitOfferings() }
        model.updateOptions(options)
        coVerify(exactly = 1) { purchases.awaitOfferings() }
    }

    @Test
    fun `updateState does update if paywallsOptions identity changes`() {
        val options1 = PaywallOptions.Builder(dismissRequest = { dismissInvoked = true })
            .setListener(listener)
            .setMode(PaywallMode.FULL_SCREEN)
            .build()
        val options2 = PaywallOptions.Builder(dismissRequest = { dismissInvoked = true })
            .setListener(listener)
            .setMode(PaywallMode.FOOTER)
            .build()
        val model = PaywallViewModelImpl(
            MockResourceProvider(),
            purchases,
            options1,
            TestData.Constants.currentColorScheme,
            isDarkMode = false,
            shouldDisplayBlock = null,
        )
        coVerify(exactly = 1) { purchases.awaitOfferings() }
        model.updateOptions(options1)
        coVerify(exactly = 1) { purchases.awaitOfferings() }
        model.updateOptions(options2)
        coVerify(exactly = 2) { purchases.awaitOfferings() }
    }

    @Test
    fun `updateState does not update if paywallsOptions identity does not change`() {
        val options1 = PaywallOptions.Builder(dismissRequest = { dismissInvoked = true })
            .setListener(listener)
            .build()
        val options2 = PaywallOptions.Builder(dismissRequest = { dismissInvoked = true })
            .setListener(object : PaywallListener {})
            .build()
        val model = PaywallViewModelImpl(
            MockResourceProvider(),
            purchases,
            options1,
            TestData.Constants.currentColorScheme,
            isDarkMode = false,
            shouldDisplayBlock = null,
        )
        coVerify(exactly = 1) { purchases.awaitOfferings() }
        model.updateOptions(options1)
        coVerify(exactly = 1) { purchases.awaitOfferings() }
        model.updateOptions(options2)
        coVerify(exactly = 1) { purchases.awaitOfferings() }
    }

    @Test
    fun `Should load default offering`() {
        val model = create()

        coVerify { purchases.awaitOfferings() }

        val state = model.state.value
        if (state !is PaywallState.Loaded.Legacy) {
            fail("Invalid state")
            return
        }

        val expectedPaywall = defaultOffering.paywall!!

        verifyPaywall(state, expectedPaywall)
        assertThat(state.templateConfiguration.packages.all.firstOrNull {
            it.rcPackage == TestData.Packages.monthly.copy(defaultOffering.identifier)
        }).isNotNull
        assertThat(state.templateConfiguration.packages.all.firstOrNull {
            it.rcPackage == TestData.Packages.annual.copy(defaultOffering.identifier)
        }).isNotNull
        assertThat(state.templateConfiguration.packages.all.firstOrNull {
            it.rcPackage == TestData.Packages.lifetime.copy(defaultOffering.identifier)
        }).isNotNull
        assertThat(state.templateConfiguration.packages.all.size).isEqualTo(3)
    }

    @Test
    fun `Error loading offerings`() {
        coEvery { purchases.awaitOfferings() } throws PurchasesException(
            PurchasesError(
                PurchasesErrorCode.NetworkError,
            ),
        )

        val model = create()

        coVerify { purchases.awaitOfferings() }

        val state = model.state.value
        if (state !is PaywallState.Error) {
            fail("Invalid state")
            return
        }

        assertThat(state.errorMessage).isEqualTo("Error 10: Error performing request.")
    }

    @Test
    fun `Error loading empty offerings`() {
        coEvery { purchases.awaitOfferings() } returns Offerings(
            null,
            mapOf(),
        )

        val model = create()

        coVerify { purchases.awaitOfferings() }

        val state = model.state.value
        if (state !is PaywallState.Error) {
            fail("Invalid state")
            return
        }

        assertThat(state.errorMessage).isNotEmpty
    }

    @Test
    fun `OfferingType with exit offer - awaitOfferings failure does not fail paywall`() {
        val offeringWithExitOffer = Offering(
            identifier = "offering-with-exit-offer",
            serverDescription = "description",
            metadata = emptyMap(),
            availablePackages = listOf(TestData.Packages.monthly),
            paywallComponents = Offering.PaywallComponents(
                UiConfig(),
                PaywallComponentsData(
                    templateName = emptyPaywallComponentsData.templateName,
                    assetBaseURL = emptyPaywallComponentsData.assetBaseURL,
                    componentsConfig = emptyPaywallComponentsData.componentsConfig,
                    componentsLocalizations = emptyPaywallComponentsData.componentsLocalizations,
                    defaultLocaleIdentifier = emptyPaywallComponentsData.defaultLocaleIdentifier,
                    exitOffers = ExitOffers(dismiss = ExitOffer(offeringId = "exit-offering-id")),
                ),
            ),
        )

        coEvery { purchases.awaitOfferings() } throws PurchasesException(
            PurchasesError(PurchasesErrorCode.NetworkError),
        )

        val model = create(offering = offeringWithExitOffer)

        val state = model.state.value
        assertThat(state).isInstanceOf(PaywallState.Loaded::class.java)
        assertThat(model.preloadedExitOffering).isNull()
    }

    @Test
    fun `Should load selected offering`() {
        val offering = TestData.template1Offering
        val model = create(offering = offering)

        coVerify(exactly = 0) { purchases.awaitOfferings() }

        val state = model.state.value
        if (state !is PaywallState.Loaded.Legacy) {
            fail("Invalid state")
            return
        }

        val expectedPaywall = offering.paywall!!

        verifyPaywall(state, expectedPaywall)
    }

    @Test
    fun `Should load selected offering with presented offering context`() {
        val offering = TestData.template1Offering
        val expectedPresentedOfferingContext = PresentedOfferingContext(
            offeringIdentifier = offering.identifier,
            placementIdentifier = "test-placement-id",
            targetingContext = PresentedOfferingContext.TargetingContext(
                revision = 1,
                ruleId = "test-rule-id",
            ),
        )
        val model = PaywallViewModelImpl(
            MockResourceProvider(),
            purchases,
            PaywallOptions.Builder(dismissRequest = { dismissInvoked = true })
                .setListener(listener)
                .setOfferingIdAndPresentedOfferingContext(
                    OfferingSelection.IdAndPresentedOfferingContext(
                        offeringId = offering.identifier,
                        presentedOfferingContext = expectedPresentedOfferingContext,
                    ),
                )
                .setPurchaseLogic(null)
                .setMode(PaywallMode.default)
                .build(),
            TestData.Constants.currentColorScheme,
            isDarkMode = false,
            shouldDisplayBlock = null,
        )

        coVerify(exactly = 1) { purchases.awaitOfferings() }

        val state = model.state.value
        if (state !is PaywallState.Loaded.Legacy) {
            fail("Invalid state")
            return
        }

        assertThat(state.offering.availablePackages).allMatch {
            it.presentedOfferingContext == expectedPresentedOfferingContext &&
                it.product.presentedOfferingContext == expectedPresentedOfferingContext
        }

        val expectedPaywall = offering.paywall!!

        verifyPaywall(state, expectedPaywall)
    }

    @Test
    fun `Should load paywall components if using components paywall in full screen mode`(): Unit = runBlocking {
        // Arrange
        val offering = Offering(
            identifier = "offering-id",
            serverDescription = "description",
            metadata = emptyMap(),
            availablePackages = listOf(TestData.Packages.monthly, TestData.Packages.annual),
            paywallComponents = Offering.PaywallComponents(UiConfig(), emptyPaywallComponentsData),
        )

        // Act
        val model = create(offering = offering, mode = PaywallMode.FULL_SCREEN)

        // Assert
        assertThat(model.state.value).isInstanceOf(PaywallState.Loaded.Components::class.java)
    }

    @Test
    fun `locale changes revalidate the selected components localization`(): Unit = runBlocking {
        val data = PaywallComponentsData(
            id = "paywall_id",
            templateName = "template",
            assetBaseURL = URL("https://assets.pawwalls.com"),
            componentsConfig = localizedUrlComponentsConfig,
            componentsLocalizations = localizedUrlLocalizations,
            defaultLocaleIdentifier = defaultLocaleIdentifier,
        )
        val offering = Offering(
            identifier = "offering-id",
            serverDescription = "description",
            metadata = emptyMap(),
            availablePackages = listOf(TestData.Packages.monthly),
            paywallComponents = Offering.PaywallComponents(UiConfig(), data),
        )
        var preferredLocale = "en_US"
        every { purchases.preferredUILocaleOverride } answers { preferredLocale }
        val model = create(offering = offering, mode = PaywallMode.FULL_SCREEN)
        assertThat(model.state.value).isInstanceOf(PaywallState.Loaded.Components::class.java)

        preferredLocale = "es_ES"
        model.refreshStateIfLocaleChanged()

        assertThat(model.state.value).isInstanceOf(PaywallState.Loaded.Legacy::class.java)

        preferredLocale = "en_US"
        model.refreshStateIfLocaleChanged()

        assertThat(model.state.value).isInstanceOf(PaywallState.Loaded.Components::class.java)
    }

    @Test
    fun `Should load fallback paywall if using components paywall in footer mode`(): Unit = runBlocking {
        // Arrange
        val offering = Offering(
            identifier = "offering-id",
            serverDescription = "description",
            metadata = emptyMap(),
            availablePackages = listOf(TestData.Packages.monthly, TestData.Packages.annual),
            paywallComponents = Offering.PaywallComponents(UiConfig(), emptyPaywallComponentsData),
        )

        // Act
        val model = create(offering = offering, mode = PaywallMode.FOOTER)

        // Assert
        assertThat(model.state.value).isInstanceOf(PaywallState.Loaded.Legacy::class.java)
        assertThat(
            (model.state.value as PaywallState.Loaded.Legacy).templateConfiguration.packages.all.size,
        ).isEqualTo(2)
    }

    @Test
    fun `Should load fallback paywall if using components paywall in footer condensed mode`(): Unit = runBlocking {
        // Arrange
        val offering = Offering(
            identifier = "offering-id",
            serverDescription = "description",
            metadata = emptyMap(),
            availablePackages = listOf(TestData.Packages.monthly, TestData.Packages.annual),
            paywallComponents = Offering.PaywallComponents(UiConfig(), emptyPaywallComponentsData),
        )

        // Act
        val model = create(offering = offering, mode = PaywallMode.FOOTER_CONDENSED)

        // Assert
        assertThat(model.state.value).isInstanceOf(PaywallState.Loaded.Legacy::class.java)
        assertThat(
            (model.state.value as PaywallState.Loaded.Legacy).templateConfiguration.packages.all.size,
        ).isEqualTo(2)
    }

    @Test
    fun `selectPackage`() {
        val model = create()

        val state = model.state.value
        if (state !is PaywallState.Loaded.Legacy) {
            fail("Invalid state")
            return
        }

        val packageToSelect = state.templateConfiguration.packages.all[0]
        assertThat(packageToSelect).isNotEqualTo(state.selectedPackage.value)

        model.selectPackage(packageToSelect)
        assertThat(state.selectedPackage.value).isSameAs(packageToSelect)
    }

    @Test
    fun `purchasePackage`() {
        val model = create()

        val state = model.state.value
        if (state !is PaywallState.Loaded.Legacy) {
            fail("Invalid state")
            return
        }

        val transaction = mockk<StoreTransaction>()
        val selectedPackage = state.selectedPackage.value

        coEvery {
            purchases.awaitPurchase(any())
        } returns PurchaseResult(transaction, customerInfo)

        assertThat(dismissInvoked).isFalse

        model.purchaseSelectedPackage(activity)

        coVerify {
            purchases.awaitPurchase(any())
        }

        verifyOrder {
            listener.onPurchaseStarted(selectedPackage.rcPackage)
            listener.onPurchaseCompleted(customerInfo, transaction)
        }

        assertThat(model.actionInProgress.value).isFalse
        assertThat(dismissInvoked).isTrue
    }

    @Test
    fun `handlePackagePurchase purchases selected package`(): Unit = runBlocking {
        // Arrange
        val offering = Offering(
            identifier = "offering-id",
            serverDescription = "description",
            metadata = emptyMap(),
            availablePackages = listOf(TestData.Packages.monthly, TestData.Packages.annual),
            paywallComponents = Offering.PaywallComponents(UiConfig(), emptyPaywallComponentsData),
        )
        val model = create(offering = offering)
        val state = model.state.value as PaywallState.Loaded.Components
        state.update(TestData.Packages.monthly.identifier)
        val selectedPackage = state.selectedPackageInfo?.rcPackage ?: error("selectedPackage is null")
        val transaction = mockk<StoreTransaction>()
        coEvery {
            purchases.awaitPurchase(any())
        } returns PurchaseResult(transaction, customerInfo)
        assertThat(dismissInvoked).isFalse

        // Act
        model.handlePackagePurchase(activity, pkg = null)

        // Assert
        coVerify { purchases.awaitPurchase(any()) }
        verifyOrder {
            listener.onPurchaseStarted(selectedPackage)
            listener.onPurchaseCompleted(customerInfo, transaction)
        }
        assertThat(model.actionInProgress.value).isFalse
        assertThat(dismissInvoked).isTrue
    }

    @Test
    fun `handlePackagePurchase success hides an open sheet every time`(): Unit = runBlocking {
        val offering = Offering(
            identifier = "offering-id",
            serverDescription = "description",
            metadata = emptyMap(),
            availablePackages = listOf(TestData.Packages.monthly, TestData.Packages.annual),
            paywallComponents = Offering.PaywallComponents(UiConfig(), emptyPaywallComponentsData),
        )
        val model = create(offering = offering)
        val state = model.state.value as PaywallState.Loaded.Components
        state.update(TestData.Packages.monthly.identifier)
        coEvery {
            purchases.awaitPurchase(any())
        } returns PurchaseResult(mockk<StoreTransaction>(), customerInfo)

        // A purchase made from inside a sheet doesn't close it on its own, and an embedded paywall can purchase
        // more than once, so the sheet has to be closed after every purchase, not just the first.
        repeat(2) {
            state.sheet.show(backgroundBlur = false, content = {})
            assertThat(state.sheet.visible).isTrue

            model.handlePackagePurchase(activity, pkg = null)

            assertThat(state.sheet.visible).isFalse
        }
    }

    @Test
    fun `handlePackagePurchase success does not track CLOSE event`(): Unit = runBlocking {
        // A successful purchase dismisses the paywall but must not be counted as a
        // user-initiated close. Regression test: the dismiss path must not emit CLOSE.
        val offering = Offering(
            identifier = "offering-id",
            serverDescription = "description",
            metadata = emptyMap(),
            availablePackages = listOf(TestData.Packages.monthly, TestData.Packages.annual),
            paywallComponents = Offering.PaywallComponents(UiConfig(), emptyPaywallComponentsData),
        )
        val model = create(offering = offering)
        val state = model.state.value as PaywallState.Loaded.Components
        state.update(TestData.Packages.monthly.identifier)
        model.trackPaywallImpressionIfNeeded()
        coEvery {
            purchases.awaitPurchase(any())
        } returns PurchaseResult(mockk<StoreTransaction>(), customerInfo)

        model.handlePackagePurchase(activity, pkg = null)

        assertThat(dismissInvoked).isTrue
        verifyNoEventsOfTypeTracked(PaywallEventType.CLOSE)
    }

    @Test
    fun `handlePackagePurchase purchases provided package`(): Unit = runBlocking {
        // Arrange
        val offering = Offering(
            identifier = "offering-id",
            serverDescription = "description",
            metadata = emptyMap(),
            availablePackages = listOf(TestData.Packages.monthly, TestData.Packages.annual),
            paywallComponents = Offering.PaywallComponents(UiConfig(), emptyPaywallComponentsData),
        )
        val model = create(offering = offering)
        val state = model.state.value as PaywallState.Loaded.Components
        state.update(TestData.Packages.monthly.identifier)
        val selectedPackage = state.selectedPackageInfo?.rcPackage ?: error("selectedPackage is null")
        val expectedPackage = TestData.Packages.quarterly
        assertThat(selectedPackage).isNotEqualTo(expectedPackage)
        val transaction = mockk<StoreTransaction>()
        coEvery {
            purchases.awaitPurchase(any())
        } returns PurchaseResult(transaction, customerInfo)
        assertThat(dismissInvoked).isFalse

        // Act
        model.handlePackagePurchase(activity, pkg = expectedPackage)

        // Assert
        coVerify { purchases.awaitPurchase(any()) }
        verifyOrder {
            listener.onPurchaseStarted(expectedPackage)
            listener.onPurchaseCompleted(customerInfo, transaction)
        }
        assertThat(model.actionInProgress.value).isFalse
        assertThat(dismissInvoked).isTrue
    }

    @Test
    fun `purchasePackage fails`() {
        val model = create()

        val state = model.state.value
        if (state !is PaywallState.Loaded.Legacy) {
            fail("Invalid state")
            return
        }

        val selectedPackage = state.selectedPackage.value
        val expectedError = PurchasesError(PurchasesErrorCode.ProductNotAvailableForPurchaseError)

        coEvery {
            purchases.awaitPurchase(any())
        } throws PurchasesException(expectedError)

        model.purchaseSelectedPackage(activity)

        coVerify {
            purchases.awaitPurchase(any())
        }

        verifyOrder {
            listener.onPurchaseStarted(selectedPackage.rcPackage)
            listener.onPurchaseError(expectedError)
        }

        assertThat(model.actionInProgress.value).isFalse
        assertThat(model.actionError.value).isEqualTo(expectedError)
    }

    @Test
    fun `handlePackagePurchase fails`(): Unit = runBlocking {
        // Arrange
        val offering = Offering(
            identifier = "offering-id",
            serverDescription = "description",
            metadata = emptyMap(),
            availablePackages = listOf(TestData.Packages.monthly, TestData.Packages.annual),
            paywallComponents = Offering.PaywallComponents(UiConfig(), emptyPaywallComponentsData),
        )
        val model = create(offering = offering)
        val state = model.state.value as PaywallState.Loaded.Components
        state.update(TestData.Packages.monthly.identifier)
        val selectedPackage = state.selectedPackageInfo?.rcPackage ?: error("selectedPackage is null")
        val expectedError = PurchasesError(PurchasesErrorCode.ProductNotAvailableForPurchaseError)

        coEvery {
            purchases.awaitPurchase(any())
        } throws PurchasesException(expectedError)

        // Act
        model.handlePackagePurchase(activity, pkg = null)

        // Assert
        coVerify { purchases.awaitPurchase(any()) }
        verifyOrder {
            listener.onPurchaseStarted(selectedPackage)
            listener.onPurchaseError(expectedError)
        }
        assertThat(model.actionInProgress.value).isFalse
        assertThat(model.actionError.value).isEqualTo(expectedError)
    }

    @Test
    fun `restorePurchases`() {
        val model = create()

        val state = model.state.value
        if (state !is PaywallState.Loaded.Legacy) {
            fail("Invalid state")
            return
        }

        coEvery {
            purchases.awaitRestore()
        } returns customerInfo

        model.restorePurchases()

        coVerify {
            purchases.awaitRestore()
        }

        verifyOrder {
            listener.onRestoreStarted()
            listener.onRestoreCompleted(customerInfo)
        }

        assertThat(model.actionInProgress.value).isFalse
        assertThat(dismissInvoked).isFalse
    }

    @Test
    fun `restorePurchases cancelled when onRestoreInitiated returns false`() {
        val model = create()
        every { listener.onRestoreInitiated(any()) } answers {
            val resume = invocation.args[0] as Resumable
            resume(false)
        }

        model.restorePurchases()

        coVerify(exactly = 0) { purchases.awaitRestore() }
        verify(exactly = 0) { listener.onRestoreStarted() }
        verify(exactly = 0) { listener.onRestoreCompleted(any()) }
        verify(exactly = 0) { listener.onRestoreError(any()) }
        assertThat(model.actionInProgress.value).isFalse
        assertThat(dismissInvoked).isFalse
    }

    @Test
    fun handleRestorePurchases(): Unit = runBlocking {
        // Arrange
        val offering = Offering(
            identifier = "offering-id",
            serverDescription = "description",
            metadata = emptyMap(),
            availablePackages = listOf(TestData.Packages.monthly, TestData.Packages.annual),
            paywallComponents = Offering.PaywallComponents(UiConfig(), emptyPaywallComponentsData),
        )
        val model = create(offering = offering)
        assertThat(model.state.value).isInstanceOf(PaywallState.Loaded.Components::class.java)
        coEvery {
            purchases.awaitRestore()
        } returns customerInfo

        // Act
        model.handleRestorePurchases()

        // Assert
        coVerify { purchases.awaitRestore() }
        verifyOrder {
            listener.onRestoreStarted()
            listener.onRestoreCompleted(customerInfo)
        }
        assertThat(model.actionInProgress.value).isFalse
        assertThat(dismissInvoked).isFalse
    }

    @Test
    fun `restorePurchases calls onDismiss if shouldDisplayBlock condition false`() {
        val model = create {
            false
        }

        coEvery {
            purchases.awaitRestore()
        } returns customerInfo

        model.restorePurchases()

        assertThat(dismissInvoked).isTrue()
    }

    @Test
    fun `handleRestorePurchases calls onDismiss if shouldDisplayBlock condition false`(): Unit = runBlocking {
        // Arrange
        val offering = Offering(
            identifier = "offering-id",
            serverDescription = "description",
            metadata = emptyMap(),
            availablePackages = listOf(TestData.Packages.monthly, TestData.Packages.annual),
            paywallComponents = Offering.PaywallComponents(UiConfig(), emptyPaywallComponentsData),
        )
        val model = create(
            offering = offering,
            shouldDisplayBlock = { false },
        )
        coEvery {
            purchases.awaitRestore()
        } returns customerInfo

        // Act
        model.handleRestorePurchases()

        // Assert
        assertThat(dismissInvoked).isTrue()
    }

    @Test
    fun `handleRestorePurchases dismiss does not change paywall_close behavior`(): Unit = runBlocking {
        // The workflow wiring must not alter paywall_close. On the REVENUECAT path, a restore that
        // dismisses the paywall did not emit a close event before workflows, and must not now.
        val offering = Offering(
            identifier = "offering-id",
            serverDescription = "description",
            metadata = emptyMap(),
            availablePackages = listOf(TestData.Packages.monthly, TestData.Packages.annual),
            paywallComponents = Offering.PaywallComponents(UiConfig(), emptyPaywallComponentsData),
        )
        val model = create(
            offering = offering,
            shouldDisplayBlock = { false },
        )
        model.trackPaywallImpressionIfNeeded()
        coEvery {
            purchases.awaitRestore()
        } returns customerInfo

        model.handleRestorePurchases()

        assertThat(dismissInvoked).isTrue
        verifyNoEventsOfTypeTracked(PaywallEventType.CLOSE)
    }

    @Test
    fun `restorePurchases does not call onDismiss if shouldDisplayBlock condition true`() {
        val model = create {
            true
        }

        coEvery {
            purchases.awaitRestore()
        } returns customerInfo

        model.restorePurchases()

        assertThat(dismissInvoked).isFalse()
    }

    @Test
    fun `handleRestorePurchases does not call onDismiss if shouldDisplayBlock condition true`(): Unit = runBlocking {
        // Arrange
        val offering = Offering(
            identifier = "offering-id",
            serverDescription = "description",
            metadata = emptyMap(),
            availablePackages = listOf(TestData.Packages.monthly, TestData.Packages.annual),
            paywallComponents = Offering.PaywallComponents(UiConfig(), emptyPaywallComponentsData),
        )
        val model = create(
            offering = offering,
            shouldDisplayBlock = { true },
        )
        coEvery {
            purchases.awaitRestore()
        } returns customerInfo

        // Act
        model.handleRestorePurchases()

        // Assert
        assertThat(dismissInvoked).isFalse()
    }

    @Test
    fun `restorePurchases fails`() {
        val model = create()

        val state = model.state.value
        if (state !is PaywallState.Loaded.Legacy) {
            fail("Invalid state")
            return
        }

        val expectedError = PurchasesError(PurchasesErrorCode.NetworkError)

        coEvery {
            purchases.awaitRestore()
        } throws PurchasesException(expectedError)

        model.restorePurchases()

        coVerify {
            purchases.awaitRestore()
        }

        verifyOrder {
            listener.onRestoreStarted()
            listener.onRestoreError(expectedError)
        }

        assertThat(model.actionInProgress.value).isFalse
        assertThat(model.actionError.value).isEqualTo(expectedError)
    }

    @Test
    fun `handleRestorePurchases fails`(): Unit = runBlocking {
        // Arrange
        val offering = Offering(
            identifier = "offering-id",
            serverDescription = "description",
            metadata = emptyMap(),
            availablePackages = listOf(TestData.Packages.monthly, TestData.Packages.annual),
            paywallComponents = Offering.PaywallComponents(UiConfig(), emptyPaywallComponentsData),
        )
        val model = create(offering = offering)
        assertThat(model.state.value).isInstanceOf(PaywallState.Loaded.Components::class.java)
        val expectedError = PurchasesError(PurchasesErrorCode.NetworkError)
        coEvery {
            purchases.awaitRestore()
        } throws PurchasesException(expectedError)

        // Act
        model.handleRestorePurchases()

        // Assert
        coVerify { purchases.awaitRestore() }
        verifyOrder {
            listener.onRestoreStarted()
            listener.onRestoreError(expectedError)
        }
        assertThat(model.actionInProgress.value).isFalse
        assertThat(model.actionError.value).isEqualTo(expectedError)
    }

    @Test
    fun `clearActionError`() {
        val model = create()

        val state = model.state.value
        if (state !is PaywallState.Loaded.Legacy) {
            fail("Invalid state")
            return
        }

        coEvery {
            purchases.awaitRestore()
        } throws PurchasesException(PurchasesError(PurchasesErrorCode.NetworkError))

        model.restorePurchases()

        assertThat(model.actionError.value).isNotNull
        model.clearActionError()
        assertThat(model.actionError.value).isNull()
    }

    @Test
    fun `close button pressed`() {
        val model = create()

        assertThat(dismissInvoked).isFalse
        model.closePaywall()
        assertThat(dismissInvoked).isTrue
    }

    @Test
    fun `handleBackNavigation returns false for regular paywall`() {
        val model = create()

        assertThat(model.handleBackNavigation()).isFalse()
    }

    @Test
    fun `handleWorkflowAction does nothing when no workflow is loaded`() {
        val model = create()
        val stateBefore = model.state.value

        model.handleWorkflowAction("btn-next", WorkflowTriggerType.ON_PRESS)

        assertThat(model.state.value).isEqualTo(stateBefore)
        assertThat(dismissInvoked).isFalse()
    }

    @Test
    fun `refreshStateIfColorsChanged on workflow preserves current navigation step`() {
        val workflowScreen = WorkflowScreen(
            templateName = "template",
            revision = 0,
            assetBaseURL = URL("https://assets.pawwalls.com"),
            componentsConfig = ComponentsConfig(
                base = PaywallComponentsConfig(
                    stack = StackComponent(components = listOf(TestData.Components.monthlyPackageComponent)),
                    background = Background.Color(ColorScheme(light = ColorInfo.Hex(Color.White.toArgb()))),
                    stickyFooter = null,
                ),
            ),
            componentsLocalizations = localizations,
            defaultLocaleIdentifier = defaultLocaleIdentifier,
            offeringIdentifier = defaultOffering.identifier,
        )
        val stepOne = WorkflowStep(
            id = "step-1",
            type = "screen",
            screenId = "screen-1",
            triggers = listOf(
                WorkflowTrigger(
                    name = "Next",
                    type = WorkflowTriggerType.ON_PRESS,
                    actionId = "action-next",
                    componentId = "btn-next",
                ),
            ),
            triggerActions = mapOf("action-next" to WorkflowTriggerAction.Step(stepId = "step-2")),
            paramValues = defaultOfferingParams,
        )
        val stepTwo =
            WorkflowStep(id = "step-2", type = "screen", screenId = "screen-1", paramValues = defaultOfferingParams)
        val workflow = PublishedWorkflow(
            id = "wfl-test",
            displayName = "Test Workflow",
            initialStepId = "step-1",
            steps = mapOf("step-1" to stepOne, "step-2" to stepTwo),
            screens = mapOf("screen-1" to workflowScreen),
        )
        coEvery {
            purchases.resolveWorkflowForPresentation(offeringWithWPL)
        } returns WorkflowResolution.Found("wfl-test")
        coEvery { purchases.awaitGetWorkflow("wfl-test") } returns workflow

        val model = PaywallViewModelImpl(
            MockResourceProvider(),
            purchases,
            PaywallOptions.Builder(dismissRequest = { dismissInvoked = true })
                .setListener(listener)
                .setOffering(offeringWithWPL)
                .build(),
            TestData.Constants.currentColorScheme,
            isDarkMode = false,
            shouldDisplayBlock = null,
        )

        assertThat(model.workflowState.value?.currentStepId).isEqualTo("step-1")
        assertThat(model.state.value).isInstanceOf(PaywallState.Loaded.Components::class.java)

        model.handleWorkflowAction("btn-next", WorkflowTriggerType.ON_PRESS)
        assertThat(model.workflowState.value?.currentStepId).isEqualTo("step-2")

        model.refreshStateIfColorsChanged(
            colorScheme = TestData.Constants.currentColorScheme.copy(primary = Color.Black),
            isDark = true,
        )

        assertThat(model.workflowState.value?.currentStepId).isEqualTo("step-2")
        assertThat(model.state.value).isInstanceOf(PaywallState.Loaded.Components::class.java)
    }

    // region Passed offering instance in workflows

    private val modifiedTemplate2Offering = Offering(
        identifier = TestData.template2Offering.identifier,
        serverDescription = "modified",
        metadata = mapOf("custom_key" to "custom_value"),
        availablePackages = listOf(TestData.Packages.monthly),
    )

    private fun workflowForOffering(stepOfferingId: String, twoSteps: Boolean = false): PublishedWorkflow {
        val workflowScreen = WorkflowScreen(
            templateName = "template",
            revision = 0,
            assetBaseURL = URL("https://assets.pawwalls.com"),
            componentsConfig = ComponentsConfig(
                base = PaywallComponentsConfig(
                    stack = StackComponent(components = listOf(TestData.Components.monthlyPackageComponent)),
                    background = Background.Color(ColorScheme(light = ColorInfo.Hex(Color.White.toArgb()))),
                    stickyFooter = null,
                ),
            ),
            componentsLocalizations = localizations,
            defaultLocaleIdentifier = defaultLocaleIdentifier,
            offeringIdentifier = stepOfferingId,
        )
        val params = mapOf("offering" to JsonObject(mapOf("identifier" to JsonPrimitive(stepOfferingId))))
        val stepOne = WorkflowStep(
            id = "step-1",
            type = "screen",
            screenId = "screen-1",
            triggers = listOf(
                WorkflowTrigger(
                    name = "Next",
                    type = WorkflowTriggerType.ON_PRESS,
                    actionId = "action-next",
                    componentId = "btn-next",
                ),
            ),
            triggerActions = mapOf("action-next" to WorkflowTriggerAction.Step(stepId = "step-2")),
            paramValues = params,
        )
        val stepTwo = WorkflowStep(id = "step-2", type = "screen", screenId = "screen-1", paramValues = params)
        return PublishedWorkflow(
            id = "wfl-test",
            displayName = "Test Workflow",
            initialStepId = "step-1",
            steps = if (twoSteps) mapOf("step-1" to stepOne, "step-2" to stepTwo) else mapOf("step-1" to stepOne),
            screens = mapOf("screen-1" to workflowScreen),
        )
    }

    private fun createWorkflowModel(passedOffering: Offering, workflow: PublishedWorkflow): PaywallViewModelImpl {
        coEvery {
            purchases.resolveWorkflowForPresentation(passedOffering)
        } returns WorkflowResolution.Found(workflow.id)
        coEvery { purchases.awaitGetWorkflow(workflow.id) } returns workflow
        return PaywallViewModelImpl(
            MockResourceProvider(),
            purchases,
            PaywallOptions.Builder(dismissRequest = { dismissInvoked = true })
                .setListener(listener)
                .setOffering(passedOffering)
                .build(),
            TestData.Constants.currentColorScheme,
            isDarkMode = false,
            shouldDisplayBlock = null,
        )
    }

    private fun loadedOffering(model: PaywallViewModelImpl): Offering {
        val state = model.state.value
        assertThat(state).isInstanceOf(PaywallState.Loaded.Components::class.java)
        return (state as PaywallState.Loaded.Components).offering
    }

    @Test
    fun `workflow step matching passed offering id renders the passed offering instance`() {
        val model = createWorkflowModel(
            passedOffering = modifiedTemplate2Offering,
            workflow = workflowForOffering(modifiedTemplate2Offering.identifier),
        )

        val offering = loadedOffering(model)
        assertThat(offering.identifier).isEqualTo(modifiedTemplate2Offering.identifier)
        assertThat(offering.availablePackages.map { it.identifier })
            .containsExactly(TestData.Packages.monthly.identifier)
        assertThat(offering.metadata["custom_key"]).isEqualTo("custom_value")
        assertThat(offering.paywallComponents).isNotNull
    }

    @Test
    fun `workflow step referencing another offering id renders the fetched offering`() {
        val model = createWorkflowModel(
            passedOffering = modifiedTemplate2Offering,
            workflow = workflowForOffering(TestData.template1Offering.identifier),
        )

        val offering = loadedOffering(model)
        assertThat(offering.identifier).isEqualTo(TestData.template1Offering.identifier)
        assertThat(offering.availablePackages).hasSize(TestData.template1Offering.availablePackages.size)
        assertThat(offering.metadata).doesNotContainKey("custom_key")
    }

    @OptIn(InternalRevenueCatAPI::class)
    @Test
    fun `workflow preserves presented offering context when rendering the passed offering instance`() {
        val presentedOfferingContext = PresentedOfferingContext(
            offeringIdentifier = modifiedTemplate2Offering.identifier,
            placementIdentifier = "placement",
            targetingContext = PresentedOfferingContext.TargetingContext(revision = 7, ruleId = "rule"),
        )
        val passedOffering = modifiedTemplate2Offering.copy(presentedOfferingContext)
        val model = createWorkflowModel(
            passedOffering = passedOffering,
            workflow = workflowForOffering(modifiedTemplate2Offering.identifier),
        )

        val offering = loadedOffering(model)
        assertThat(offering.availablePackages.map { it.identifier })
            .containsExactly(TestData.Packages.monthly.identifier)
        assertThat(offering.availablePackages.first().presentedOfferingContext.placementIdentifier)
            .isEqualTo("placement")
        assertThat(offering.availablePackages.first().presentedOfferingContext.targetingContext?.ruleId)
            .isEqualTo("rule")
    }

    @Test
    fun `later workflow step with the passed offering id also renders the passed instance`() {
        val model = createWorkflowModel(
            passedOffering = modifiedTemplate2Offering,
            workflow = workflowForOffering(modifiedTemplate2Offering.identifier, twoSteps = true),
        )
        assertThat(model.workflowState.value?.currentStepId).isEqualTo("step-1")

        model.handleWorkflowAction("btn-next", WorkflowTriggerType.ON_PRESS)
        assertThat(model.workflowState.value?.currentStepId).isEqualTo("step-2")
        assertThat(loadedOffering(model).availablePackages.map { it.identifier })
            .containsExactly(TestData.Packages.monthly.identifier)

        model.refreshStateIfColorsChanged(
            colorScheme = TestData.Constants.currentColorScheme.copy(primary = Color.Black),
            isDark = true,
        )
        assertThat(model.workflowState.value?.currentStepId).isEqualTo("step-2")
        assertThat(loadedOffering(model).availablePackages.map { it.identifier })
            .containsExactly(TestData.Packages.monthly.identifier)
    }

    @Test
    fun `starting a new workflow presentation without a developer provided offering drops the previous one`() {
        val workflow = workflowForOffering(modifiedTemplate2Offering.identifier)
        val model = createWorkflowModel(passedOffering = modifiedTemplate2Offering, workflow = workflow)
        assertThat(loadedOffering(model).availablePackages).hasSize(1)

        model.startWorkflowPresentationFromResult(workflow, offerings, presentedOfferingContext = null, UiConfig())

        assertThat(loadedOffering(model).availablePackages)
            .hasSize(TestData.template2Offering.availablePackages.size)
    }

    @Test
    fun `exit offer matching the passed offering id resolves to the passed instance`() {
        val baseWorkflow = workflowForOffering(modifiedTemplate2Offering.identifier)
        val workflow = baseWorkflow.copy(
            singleStepFallbackId = "step-1",
            screens = baseWorkflow.screens.mapValues { (_, screen) ->
                screen.copy(
                    exitOffers = ExitOffers(dismiss = ExitOffer(offeringId = modifiedTemplate2Offering.identifier)),
                )
            },
        )
        val model = createWorkflowModel(passedOffering = modifiedTemplate2Offering, workflow = workflow)

        model.preloadExitOffering()

        val exitOffering = model.preloadedExitOffering
        assertThat(exitOffering?.availablePackages?.map { it.identifier })
            .containsExactly(TestData.Packages.monthly.identifier)
        assertThat(exitOffering?.metadata?.get("custom_key")).isEqualTo("custom_value")
    }

    // endregion

    @Test
    fun `refreshStateIfColorsChanged on workflow does not trigger updateState`() {
        // updateState would re-fetch the workflow and reset the navigator; this test verifies
        // that rebuildWorkflowStepStates is taken instead, leaving awaitGetWorkflow call count at 1.
        val workflowScreen = WorkflowScreen(
            templateName = "template",
            revision = 0,
            assetBaseURL = URL("https://assets.pawwalls.com"),
            componentsConfig = ComponentsConfig(
                base = PaywallComponentsConfig(
                    stack = StackComponent(components = listOf(TestData.Components.monthlyPackageComponent)),
                    background = Background.Color(ColorScheme(light = ColorInfo.Hex(Color.White.toArgb()))),
                    stickyFooter = null,
                ),
            ),
            componentsLocalizations = localizations,
            defaultLocaleIdentifier = defaultLocaleIdentifier,
            offeringIdentifier = defaultOffering.identifier,
        )
        val stepOne =
            WorkflowStep(id = "step-1", type = "screen", screenId = "screen-1", paramValues = defaultOfferingParams)
        val workflow = PublishedWorkflow(
            id = "wfl-test",
            displayName = "Test Workflow",
            initialStepId = "step-1",
            steps = mapOf("step-1" to stepOne),
            screens = mapOf("screen-1" to workflowScreen),
        )
        coEvery {
            purchases.resolveWorkflowForPresentation(offeringWithWPL)
        } returns WorkflowResolution.Found("wfl-test")
        coEvery { purchases.awaitGetWorkflow("wfl-test") } returns workflow

        val model = PaywallViewModelImpl(
            MockResourceProvider(),
            purchases,
            PaywallOptions.Builder(dismissRequest = { dismissInvoked = true })
                .setListener(listener)
                .setOffering(offeringWithWPL)
                .build(),
            TestData.Constants.currentColorScheme,
            isDarkMode = false,
            shouldDisplayBlock = null,
        )

        coVerify(exactly = 1) { purchases.awaitGetWorkflow(any()) }

        model.refreshStateIfColorsChanged(
            colorScheme = TestData.Constants.currentColorScheme.copy(primary = Color.Black),
            isDark = true,
        )

        coVerify(exactly = 1) { purchases.awaitGetWorkflow(any()) }
        assertThat(model.state.value).isInstanceOf(PaywallState.Loaded.Components::class.java)
    }

    @Test
    fun `locale changes revalidate workflow localizations without refetching`() {
        val workflowScreen = WorkflowScreen(
            templateName = "template",
            revision = 0,
            assetBaseURL = URL("https://assets.pawwalls.com"),
            componentsConfig = localizedUrlComponentsConfig,
            componentsLocalizations = localizedUrlLocalizations,
            defaultLocaleIdentifier = defaultLocaleIdentifier,
            offeringIdentifier = defaultOffering.identifier,
        )
        val workflow = PublishedWorkflow(
            id = "wfl-test",
            displayName = "Test Workflow",
            initialStepId = "step-1",
            steps = mapOf(
                "step-1" to WorkflowStep(
                    id = "step-1",
                    type = "screen",
                    screenId = "screen-1",
                    paramValues = defaultOfferingParams,
                ),
            ),
            screens = mapOf("screen-1" to workflowScreen),
        )
        var preferredLocale = "en_US"
        every { purchases.preferredUILocaleOverride } answers { preferredLocale }
        coEvery {
            purchases.resolveWorkflowForPresentation(offeringWithWPL)
        } returns WorkflowResolution.Found("wfl-test")
        coEvery { purchases.awaitGetWorkflow("wfl-test") } returns workflow
        val model = create(offering = offeringWithWPL)
        assertThat(model.state.value).isInstanceOf(PaywallState.Loaded.Components::class.java)

        preferredLocale = "es_ES"
        model.refreshStateIfLocaleChanged()

        assertThat(model.state.value).isInstanceOf(PaywallState.Loaded.Legacy::class.java)
        coVerify(exactly = 1) { purchases.awaitGetWorkflow(any()) }

        preferredLocale = "en_US"
        model.refreshStateIfLocaleChanged()

        assertThat(model.state.value).isInstanceOf(PaywallState.Loaded.Components::class.java)
        coVerify(exactly = 1) { purchases.awaitGetWorkflow(any()) }
    }

    @Test
    fun `standalone state store is reused across a color-scheme refresh`() {
        val model = create(offering = offeringWithWPL)
        val initialState = model.state.value as PaywallState.Loaded.Components
        initialState.stateStore.registerDeclarations(
            mapOf("flag" to StateDeclaration(type = StateDeclaration.ValueType.BOOLEAN, defaultValue = JsonPrimitive(false))),
        )
        initialState.stateStore.applyUpdates(
            listOf(StateUpdate.Set("flag", StateUpdateValue.Literal(JsonPrimitive(true)))),
        )

        model.refreshStateIfColorsChanged(
            colorScheme = TestData.Constants.currentColorScheme.copy(primary = Color.Black),
            isDark = true,
        )

        val refreshedState = model.state.value as PaywallState.Loaded.Components
        assertThat(refreshedState.stateStore).isSameAs(initialState.stateStore)
        assertThat(refreshedState.stateStore.currentValueOrDefault("flag")).isEqualTo(JsonPrimitive(true))
    }

    // region events

    @Test
    fun `trackPaywallImpression tracks event with correct data`() {
        val model = create()
        model.trackPaywallImpressionIfNeeded()
        verifyEventTracked(PaywallEventType.IMPRESSION, 1)
    }

    @Test
    fun `trackComponentInteraction restore matches legacy footer spec`() {
        val model = create()
        model.trackPaywallImpressionIfNeeded()
        model.trackComponentInteraction(
            componentType = PaywallComponentType.BUTTON,
            componentName = PaywallLegacyComponentInteraction.RESTORE_BUTTON_NAME,
            componentValue = PaywallLegacyComponentInteraction.Value.RESTORE_PURCHASES,
        )
        verify(exactly = 1) {
            purchases.track(
                withArg { event ->
                    val paywallEvent = event as PaywallEvent
                    assertThat(paywallEvent.type).isEqualTo(PaywallEventType.COMPONENT_INTERACTION)
                    val ci = requireNotNull(paywallEvent.componentInteraction)
                    assertThat(ci.componentType).isEqualTo(PaywallComponentType.BUTTON)
                    assertThat(ci.componentName).isEqualTo("restore_button")
                    assertThat(ci.componentValue).isEqualTo("restore_purchases")
                    assertThat(ci.componentUrl).isNull()
                },
            )
        }
    }

    @Test
    fun `trackComponentInteraction notifies listener with snake case map`() {
        val model = create()
        model.trackPaywallImpressionIfNeeded()
        val events = mutableListOf<PaywallInteractionEvent>()
        every { listener.onInteraction(capture(events)) } just runs

        model.trackComponentInteraction(
            componentType = PaywallComponentType.BUTTON,
            componentName = PaywallLegacyComponentInteraction.RESTORE_BUTTON_NAME,
            componentValue = PaywallLegacyComponentInteraction.Value.RESTORE_PURCHASES,
        )

        val trackedEvents = mutableListOf<FeatureEvent>()
        verify { purchases.track(capture(trackedEvents)) }
        val trackedInteraction = trackedEvents.filterIsInstance<PaywallEvent>()
            .single { it.type == PaywallEventType.COMPONENT_INTERACTION }
        assertThat(events).containsExactly(trackedInteraction.toInteractionEvent())
    }

    @Test
    fun `trackComponentInteraction still tracks when listener throws`() {
        val model = create()
        model.trackPaywallImpressionIfNeeded()
        every { listener.onInteraction(any()) } throws IllegalStateException("developer bug")

        model.trackComponentInteraction(
            componentType = PaywallComponentType.BUTTON,
            componentName = PaywallLegacyComponentInteraction.RESTORE_BUTTON_NAME,
            componentValue = PaywallLegacyComponentInteraction.Value.RESTORE_PURCHASES,
        )

        verify(exactly = 1) { listener.onInteraction(any()) }
        verifyEventTracked(PaywallEventType.COMPONENT_INTERACTION, 1)
    }

    @Test
    fun `trackComponentInteraction outside a flow notifies onFlowEvent without flow keys`() {
        val model = create()
        model.trackPaywallImpressionIfNeeded()
        val interactionEvents = mutableListOf<PaywallInteractionEvent>()
        val flowEvents = mutableListOf<FlowEvent>()
        every { listener.onInteraction(capture(interactionEvents)) } just runs
        every { listener.onFlowEvent(capture(flowEvents)) } just runs

        model.trackComponentInteraction(
            componentType = PaywallComponentType.BUTTON,
            componentName = PaywallLegacyComponentInteraction.RESTORE_BUTTON_NAME,
            componentValue = PaywallLegacyComponentInteraction.Value.RESTORE_PURCHASES,
        )

        assertThat(flowEvents.single().rawProperties)
            .containsEntry("event_type", "flow_component_interacted")
            .containsAllEntriesOf(interactionEvents.single().rawProperties)
            .doesNotContainKeys("flow_id", "step_id")
    }

    @Test
    fun `trackComponentInteraction does not notify listener before impression`() {
        val model = create()

        model.trackComponentInteraction(
            componentType = PaywallComponentType.BUTTON,
            componentName = PaywallLegacyComponentInteraction.RESTORE_BUTTON_NAME,
            componentValue = PaywallLegacyComponentInteraction.Value.RESTORE_PURCHASES,
        )

        verify(exactly = 0) { listener.onInteraction(any()) }
        verify(exactly = 0) { listener.onFlowEvent(any()) }
        verify(exactly = 0) { purchases.track(any()) }
    }

    @Test
    fun `trackComponentInteraction does not notify listener after close`() {
        val model = create()
        model.trackPaywallImpressionIfNeeded()
        model.closePaywall()
        val flowEvents = mutableListOf<FlowEvent>()
        every { listener.onFlowEvent(capture(flowEvents)) } just runs

        model.trackComponentInteraction(
            componentType = PaywallComponentType.BUTTON,
            componentName = PaywallLegacyComponentInteraction.RESTORE_BUTTON_NAME,
            componentValue = PaywallLegacyComponentInteraction.Value.RESTORE_PURCHASES,
        )

        verify(exactly = 0) { listener.onInteraction(any()) }
        assertThat(flowEvents).isEmpty()
    }

    @Test
    fun `trackComponentInteraction legacy purchase button matches purchase button spec`() {
        val model = create()
        model.trackPaywallImpressionIfNeeded()
        val pkg = TestData.Packages.monthly
        model.trackComponentInteraction(
            paywallPurchaseButtonAction(
                componentName = PaywallLegacyComponentInteraction.PURCHASE_BUTTON_NAME,
                componentValue = PaywallLegacyComponentInteraction.Value.IN_APP_CHECKOUT,
                componentUrl = null,
                currentPackageIdentifier = pkg.identifier,
                currentProductIdentifier = pkg.product.id,
            ),
        )
        verify(exactly = 1) {
            purchases.track(
                withArg { event ->
                    val paywallEvent = event as PaywallEvent
                    assertThat(paywallEvent.type).isEqualTo(PaywallEventType.COMPONENT_INTERACTION)
                    val ci = requireNotNull(paywallEvent.componentInteraction)
                    assertThat(ci.componentType).isEqualTo(PaywallComponentType.PURCHASE_BUTTON)
                    assertThat(ci.componentName).isEqualTo("purchase_button")
                    assertThat(ci.componentValue).isEqualTo("in_app_checkout")
                    assertThat(ci.componentUrl).isNull()
                    assertThat(ci.currentPackageIdentifier).isEqualTo(pkg.identifier)
                    assertThat(ci.currentProductIdentifier).isEqualTo(pkg.product.id)
                },
            )
        }
    }

    @Test
    fun `trackComponentInteraction all plans matches legacy footer spec`() {
        val model = create()
        model.trackPaywallImpressionIfNeeded()
        model.trackComponentInteraction(
            componentType = PaywallComponentType.BUTTON,
            componentName = PaywallLegacyComponentInteraction.ALL_PLANS_BUTTON_NAME,
            componentValue = PaywallLegacyComponentInteraction.Value.TOGGLE_ALL_PLANS,
        )
        verify(exactly = 1) {
            purchases.track(
                withArg { event ->
                    val paywallEvent = event as PaywallEvent
                    assertThat(paywallEvent.type).isEqualTo(PaywallEventType.COMPONENT_INTERACTION)
                    val ci = requireNotNull(paywallEvent.componentInteraction)
                    assertThat(ci.componentName).isEqualTo("all_plans_button")
                    assertThat(ci.componentValue).isEqualTo("toggle_all_plans")
                    assertThat(ci.componentUrl).isNull()
                },
            )
        }
    }

    @Test
    fun `trackComponentInteraction terms link matches legacy footer spec`() {
        val model = create()
        model.trackPaywallImpressionIfNeeded()
        val url = "https://example.com/terms"
        model.trackComponentInteraction(
            componentType = PaywallComponentType.BUTTON,
            componentName = PaywallLegacyComponentInteraction.TERMS_LINK_NAME,
            componentValue = PaywallLegacyComponentInteraction.Value.NAVIGATE_TO_TERMS,
            componentUrl = url,
        )
        verify(exactly = 1) {
            purchases.track(
                withArg { event ->
                    val paywallEvent = event as PaywallEvent
                    assertThat(paywallEvent.type).isEqualTo(PaywallEventType.COMPONENT_INTERACTION)
                    val ci = requireNotNull(paywallEvent.componentInteraction)
                    assertThat(ci.componentName).isEqualTo("terms_link")
                    assertThat(ci.componentValue).isEqualTo("navigate_to_terms")
                    assertThat(ci.componentUrl).isEqualTo(url)
                },
            )
        }
    }

    @Test
    fun `trackComponentInteraction privacy link matches legacy footer spec`() {
        val model = create()
        model.trackPaywallImpressionIfNeeded()
        val url = "https://example.com/privacy"
        model.trackComponentInteraction(
            componentType = PaywallComponentType.BUTTON,
            componentName = PaywallLegacyComponentInteraction.PRIVACY_LINK_NAME,
            componentValue = PaywallLegacyComponentInteraction.Value.NAVIGATE_TO_PRIVACY_POLICY,
            componentUrl = url,
        )
        verify(exactly = 1) {
            purchases.track(
                withArg { event ->
                    val paywallEvent = event as PaywallEvent
                    assertThat(paywallEvent.type).isEqualTo(PaywallEventType.COMPONENT_INTERACTION)
                    val ci = requireNotNull(paywallEvent.componentInteraction)
                    assertThat(ci.componentName).isEqualTo("privacy_link")
                    assertThat(ci.componentValue).isEqualTo("navigate_to_privacy_policy")
                    assertThat(ci.componentUrl).isEqualTo(url)
                },
            )
        }
    }

    @Test
    fun `trackComponentInteraction tier selector matches legacy spec`() {
        val model = create()
        model.trackPaywallImpressionIfNeeded()
        model.trackComponentInteraction(
            componentType = PaywallComponentType.TAB,
            componentName = PaywallLegacyComponentInteraction.TIER_SELECTOR_NAME,
            componentValue = "Premium",
        )
        verify(exactly = 1) {
            purchases.track(
                withArg { event ->
                    val paywallEvent = event as PaywallEvent
                    assertThat(paywallEvent.type).isEqualTo(PaywallEventType.COMPONENT_INTERACTION)
                    val ci = requireNotNull(paywallEvent.componentInteraction)
                    assertThat(ci.componentType).isEqualTo(PaywallComponentType.TAB)
                    assertThat(ci.componentName).isEqualTo("tier_selector")
                    assertThat(ci.componentValue).isEqualTo("Premium")
                    assertThat(ci.componentUrl).isNull()
                },
            )
        }
    }

    @Test
    fun `trackPaywallImpression multiple times in a row only tracks once`() {
        val model = create()
        model.trackPaywallImpressionIfNeeded()
        model.trackPaywallImpressionIfNeeded()
        model.trackPaywallImpressionIfNeeded()
        verify(exactly = 1) {
            purchases.track(any())
        }
    }

    @Test
    fun `trackPaywallImpression when presentation surface changes emits close then new impression`() {
        val eventTypes = mutableListOf<PaywallEventType>()
        every { purchases.track(any()) } answers {
            eventTypes += (firstArg() as PaywallEvent).type
        }

        val model = create()
        model.trackPaywallImpressionIfNeeded()

        // PaywallOptions.hashCode does not include paywall revision, so swapping paywall data alone may not
        // rebuild state. Dark mode is part of the impression fingerprint and can change without a full reload.
        model.refreshStateIfColorsChanged(
            colorScheme = TestData.Constants.currentColorScheme,
            isDark = true,
        )
        model.trackPaywallImpressionIfNeeded()

        assertThat(eventTypes).containsExactly(
            PaywallEventType.IMPRESSION,
            PaywallEventType.CLOSE,
            PaywallEventType.IMPRESSION,
        )
    }

    @Test
    fun `trackPaywallImpression after re-presentation tracks again`() {
        val model = create()
        model.trackPaywallImpressionIfNeeded()
        model.closePaywall()
        model.onPaywallPresented()
        model.trackPaywallImpressionIfNeeded()
        verifyEventTracked(PaywallEventType.IMPRESSION, 2)
    }

    @Test
    fun `close tracks close event`() {
        val model = create()
        model.trackPaywallImpressionIfNeeded()
        model.closePaywall()
        verifyEventTracked(PaywallEventType.CLOSE, 1)
    }

    @Test
    fun `paywall without a flow notifies onFlowEvent of its impression and close`() {
        val events = mutableListOf<FlowEvent>()
        every { listener.onFlowEvent(capture(events)) } just runs
        val model = create()

        model.trackPaywallImpressionIfNeeded()
        model.closePaywall()

        val trackedEvents = mutableListOf<FeatureEvent>()
        verify { purchases.track(capture(trackedEvents)) }
        assertThat(events.map { it.getProperty(FlowEvent.Keys.EVENT_TYPE) }).containsExactly(
            FlowEvent.EventTypes.PAYWALL_IMPRESSION,
            FlowEvent.EventTypes.PAYWALL_CLOSE,
        )
        val expectedEvents = trackedEvents.filterIsInstance<PaywallEvent>().mapNotNull {
            it.toFlowEvent(workflow = null)
        }
        assertThat(events).isEqualTo(expectedEvents)
    }

    @Test
    fun `close tracks close event only once before another impression`() {
        val model = create()
        model.trackPaywallImpressionIfNeeded()
        model.closePaywall()
        model.closePaywall()
        model.closePaywall()
        verify(exactly = 1) {
            purchases.track(
                withArg { event ->
                    val paywallEvent = event as? PaywallEvent
                        ?: error("Expected PaywallEvent but got ${event::class.simpleName}")

                    assertThat(paywallEvent.data.presentedOfferingContext).isEqualTo(
                        PresentedOfferingContext(defaultOffering.identifier)
                    )
                    assertThat(paywallEvent.data.paywallRevision).isEqualTo(defaultOffering.paywall!!.revision)
                    assertThat(paywallEvent.data.displayMode).isEqualTo("full_screen")
                    assertThat(paywallEvent.data.darkMode).isFalse
                    assertThat(paywallEvent.type).isEqualTo(PaywallEventType.CLOSE)
                },
            )
        }
        model.onPaywallPresented()
        model.trackPaywallImpressionIfNeeded()
        model.closePaywall()
        verifyEventTracked(PaywallEventType.CLOSE, 2)
    }

    @Test
    @OptIn(ExperimentalCoroutinesApi::class)
    fun `checkout cancellation records one hit while the closing paywall is still composed`() = runTest {
        assertCheckoutCancellation(foundOriginatingPaywall = true) { model, _ ->
            model.closePaywall()
            assertThat(dismissInvoked).isTrue()
        }
    }

    @Test
    fun `standalone paywall stages one dismissal and runs it when the paywall leaves composition`() {
        val onDismissed = mockk<(Boolean) -> Unit>(relaxed = true)
        every { purchases.flowDismissalWork(any(), FlowDismissalSource.STANDALONE_PAYWALL) } returns onDismissed
        val model = create()
        assertThat(model.state.value).isInstanceOf(PaywallState.Loaded::class.java)
        model.onPaywallPresented()

        model.closePaywall()
        model.closePaywall()
        verify(exactly = 0) { onDismissed(any()) }

        model.onPaywallDismissed()
        model.onPaywallDismissed()
        verify(exactly = 1) { onDismissed(true) }
    }

    @Test
    fun `removing an embedded paywall footer records no standard dismissal`() {
        listOf(PaywallMode.FOOTER, PaywallMode.FOOTER_CONDENSED).forEach { mode ->
            val model = create(mode = mode)
            assertThat(model.state.value).isInstanceOf(PaywallState.Loaded::class.java)
            model.onPaywallPresented()

            model.onPaywallDismissed()

            assertNull(model.captureConfirmedHostDismissal())
        }
        verify(exactly = 0) { purchases.flowDismissalWork(any(), any()) }
    }

    @Test
    fun `host dismissal after natural paywall completion records no standard dismissal`() {
        val model = create()
        assertThat(model.state.value).isInstanceOf(PaywallState.Loaded::class.java)
        model.onPaywallPresented()

        model.closePaywall(PaywallResult.Purchased(customerInfo))
        model.onPaywallDismissed()

        assertNull(model.captureConfirmedHostDismissal())
        verify(exactly = 0) { purchases.flowDismissalWork(any(), any()) }
    }

    @Test
    @OptIn(ExperimentalCoroutinesApi::class)
    fun `checkout cancellation does not present over the paywall after Activity recreation`() = runTest {
        val controller = Robolectric.buildActivity(PaywallRotationActivity::class.java).setup()
        val originatingActivity = controller.get()
        try {
            assertCheckoutCancellation(originatingActivity, foundOriginatingPaywall = true) { model, sdk ->
                originatingActivity.onDestroying = { changingConfigurations ->
                    assertThat(changingConfigurations).isTrue()
                    model.onPaywallDismissed(changingConfigurations)
                }
                controller.recreate()
                val replacementActivity = controller.get()
                assertThat(replacementActivity).isNotSameAs(originatingActivity)
                assertThat(replacementActivity.taskId).isEqualTo(originatingActivity.taskId)
                every { sdk.currentActivity } returns replacementActivity
                model.onPaywallPresented()
            }
        } finally {
            controller.pause().stop().destroy()
        }
    }

    @Test
    @OptIn(ExperimentalCoroutinesApi::class)
    fun `a newly presented paywall does not inherit the previous checkout token`() = runTest {
        assertCheckoutCancellation(foundOriginatingPaywall = false) { model, _ ->
            model.onPaywallDismissed()
            model.onPaywallPresented()
        }
    }

    class PaywallRotationActivity : Activity() {
        var onDestroying: (Boolean) -> Unit = {}

        override fun onDestroy() {
            onDestroying(isChangingConfigurations)
            super.onDestroy()
        }
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    private fun TestScope.assertCheckoutCancellation(
        originatingActivity: Activity = activity,
        foundOriginatingPaywall: Boolean,
        beforeCancellation: (PaywallViewModelImpl, Purchases) -> Unit,
    ) {
        Dispatchers.setMain(UnconfinedTestDispatcher(testScheduler))
        mockkObject(Purchases.Companion)
        val presenter = mockk<PaywallPresenter>(relaxed = true)
        val manager = CheckpointsManager().apply { paywallPresenter = presenter }
        val storeCallback = slot<PurchaseCallback>()
        val sdk = mockk<Purchases> {
            every { store } returns Store.PLAY_STORE
            every { appUserID } returns "checkout-user"
            every { currentActivity } returns originatingActivity
            every { internalCheckpointForegrounds } returns emptyFlow()
            every { internalCpManagerSlot } returns manager
            every { purchase(any(), capture(storeCallback)) } just runs
            every { getCustomerInfo(CacheFetchPolicy.CACHED_OR_FETCHED, any()) } answers {
                secondArg<ReceiveCustomerInfoCallback>().onReceived(customerInfo)
            }
            coEvery {
                internalResolveStandardCheckpointAtTime(StandardCheckpointIdentifier.CHECKOUT_CANCELLED, any<String>(), "checkout-user", any())
            } returns CheckpointResolution.MatchedOffering(defaultOffering, null, "checkout-trace")
        }
        every { Purchases.sharedInstanceOrNull } returns sdk
        every { activity.taskId } returns 1
        every { customerInfo.entitlements.active } returns emptyMap()
        val adapter = PurchasesImpl(sdk)
        coEvery { purchases.awaitPaywallPurchase(any(), any()) } coAnswers {
            adapter.awaitPaywallPurchase(firstArg(), secondArg())
        }
        val coordinator = StandardCheckpointCoordinator()
        try {
            coordinator.initialize(sdk)
            val model = create(checkpointPurchases = sdk)
            model.onPaywallPresented()
            model.purchaseSelectedPackage(originatingActivity)
            runCurrent()

            beforeCancellation(model, sdk)
            storeCallback.captured.onError(
                PurchasesError(PurchasesErrorCode.PurchaseCancelledError),
                userCancelled = true,
            )
            model.onPaywallDismissed()
            runCurrent()

            coVerify(exactly = 1) {
                sdk.internalResolveStandardCheckpointAtTime(StandardCheckpointIdentifier.CHECKOUT_CANCELLED, any<String>(), "checkout-user", any())
            }
            verify(exactly = if (foundOriginatingPaywall) 0 else 1) { presenter.present(any(), any()) }
        } finally {
            coordinator.close(sdk)
            unmockkObject(Purchases.Companion)
            Dispatchers.resetMain()
        }
    }

    @Test
    fun `Amazon purchase cancellation reaches the paywall without starting a standard checkpoint`() {
        val error = PurchasesError(PurchasesErrorCode.PurchaseCancelledError)
        val sdk = mockk<Purchases> {
            every { store } returns Store.AMAZON
            every { appUserID } returns "amazon-user"
            every { purchase(any(), any()) } answers {
                secondArg<PurchaseCallback>().onError(error, userCancelled = true)
            }
        }
        val adapter = PurchasesImpl(sdk)
        every { activity.taskId } returns 1
        coEvery { purchases.awaitPaywallPurchase(any(), any()) } coAnswers {
            adapter.awaitPaywallPurchase(firstArg(), secondArg())
        }
        val model = create(checkpointPurchases = sdk)
        model.trackPaywallImpressionIfNeeded()

        model.purchaseSelectedPackage(activity)

        verify(exactly = 1) { sdk.purchase(any(), any()) }
        verify(exactly = 1) { listener.onPurchaseCancelled() }
        verify(exactly = 0) { listener.onPurchaseError(any()) }
        verify(exactly = 0) { sdk.internalCpManagerSlot }
        verifyEventTracked(PaywallEventType.CANCEL, 1)
        assertThat(model.actionError.value).isNull()
    }

    @Test
    fun `purchase cancellation tracks cancel event`() {
        val model = create()
        model.trackPaywallImpressionIfNeeded()
        val expectedError = PurchasesError(PurchasesErrorCode.PurchaseCancelledError)
        coEvery {
            purchases.awaitPurchase(any())
        } throws PurchasesException(expectedError)

        model.purchaseSelectedPackage(activity)

        verifyEventTracked(PaywallEventType.CANCEL, 1)

        assertThat(model.actionError.value).isNull()
        verify(exactly = 0) {
            listener.onPurchaseError(any())
        }
        verify(exactly = 1) {
            listener.onPurchaseCancelled()
        }
    }

    @Test
    fun `handlePackagePurchase cancellation tracks cancel event`(): Unit = runBlocking {
        // Arrange
        val offeringId = "offering-id"
        val offering = Offering(
            identifier = offeringId,
            serverDescription = "description",
            metadata = emptyMap(),
            availablePackages = listOf(
                TestData.Packages.monthly.copy(offeringId),
                TestData.Packages.annual.copy(offeringId),
            ),
            paywallComponents = Offering.PaywallComponents(UiConfig(), emptyPaywallComponentsData),
        )
        val model = create(offering = offering).apply {
            val state = state.value as PaywallState.Loaded.Components
            state.update(TestData.Packages.monthly.identifier)
            trackPaywallImpressionIfNeeded()
        }
        val expectedError = PurchasesError(PurchasesErrorCode.PurchaseCancelledError)
        coEvery {
            purchases.awaitPurchase(any())
        } throws PurchasesException(expectedError)

        // Act
        model.handlePackagePurchase(activity, pkg = null)

        // Assert
        verifyEventTracked(
            eventType = PaywallEventType.CANCEL,
            times = 1,
            offeringIdentifier = offering.identifier,
            paywallRevision = offering.paywallComponents!!.data.getOrThrow().revision,
        )
        assertThat(model.actionError.value).isNull()
        verify(exactly = 0) { listener.onPurchaseError(any()) }
        verify(exactly = 1) { listener.onPurchaseCancelled() }
    }

    @Test
    fun `handlePackagePurchase cancelled mid-flight does not block later purchases`(): Unit = runBlocking {
        // Arrange
        val model = createComponentsModel()
        // The store resolves as cancelled only after the caller is already gone.
        val purchaseStarted = CompletableDeferred<Unit>()
        val storeResolved = CompletableDeferred<Unit>()
        coEvery { purchases.awaitPurchase(any()) } coAnswers {
            purchaseStarted.complete(Unit)
            storeResolved.await()
            throw PurchasesException(PurchasesError(PurchasesErrorCode.PurchaseCancelledError))
        }

        // Act: the button's composition scope dies while the billing flow is in front.
        val buttonScope = CoroutineScope(coroutineContext + Job())
        val click = buttonScope.launch { model.handlePackagePurchase(activity, pkg = null) }
        withTimeout(TEST_WAIT_MS) { purchaseStarted.await() }
        click.cancelAndJoin()

        // The abandoned flow resolves, so the action is genuinely over.
        storeResolved.complete(Unit)
        ShadowLooper.runUiThreadTasksIncludingDelayedTasks()

        // The user is back on the paywall and taps subscribe again.
        coEvery {
            purchases.awaitPurchase(any())
        } throws PurchasesException(PurchasesError(PurchasesErrorCode.PurchaseCancelledError))
        model.handlePackagePurchase(activity, pkg = null)

        // Assert: the second tap must reach the billing flow.
        assertThat(model.actionInProgress.value).isFalse
        coVerify(exactly = 2) { purchases.awaitPurchase(any()) }
    }

    @Test
    fun `purchase outliving a cancelled caller still completes and blocks a second attempt`(): Unit = runBlocking {
        // Arrange
        val model = createComponentsModel()
        val purchaseStarted = CompletableDeferred<Unit>()
        val storeResolved = CompletableDeferred<Unit>()
        val purchaseResult = PurchaseResult(mockk<StoreTransaction>(relaxed = true), customerInfo)
        coEvery { purchases.awaitPurchase(any()) } coAnswers {
            purchaseStarted.complete(Unit)
            storeResolved.await()
            purchaseResult
        }

        // Act: the caller's composition scope dies while the store flow is still live.
        val buttonScope = CoroutineScope(coroutineContext + Job())
        val click = buttonScope.launch { model.handlePackagePurchase(activity, pkg = null) }
        withTimeout(TEST_WAIT_MS) { purchaseStarted.await() }
        click.cancelAndJoin()

        // Must not start an overlapping purchase. Launched rather than called, so a regression fails
        // this assertion instead of deadlocking on the unresolved flow.
        val secondTap = launch { model.handlePackagePurchase(activity, pkg = null) }
        ShadowLooper.runUiThreadTasksIncludingDelayedTasks()
        coVerify(exactly = 1) { purchases.awaitPurchase(any()) }
        assertThat(model.actionInProgress.value).isTrue

        // The abandoned flow succeeds: its completion must still be handled, not dropped.
        storeResolved.complete(Unit)
        ShadowLooper.runUiThreadTasksIncludingDelayedTasks()

        // Assert
        verify(exactly = 1) { listener.onPurchaseCompleted(customerInfo, purchaseResult.storeTransaction) }
        assertThat(model.actionInProgress.value).isFalse
        secondTap.cancelAndJoin()
    }

    @Test
    fun `the components state flag follows the action, not the caller`(): Unit = runBlocking {
        // Arrange
        val model = createComponentsModel()
        val componentsState = model.state.value as PaywallState.Loaded.Components
        val purchaseStarted = CompletableDeferred<Unit>()
        val storeResolved = CompletableDeferred<Unit>()
        coEvery { purchases.awaitPurchase(any()) } coAnswers {
            purchaseStarted.complete(Unit)
            storeResolved.await()
            throw PurchasesException(PurchasesError(PurchasesErrorCode.PurchaseCancelledError))
        }

        // Act: the button's composition scope dies while the billing flow is in front.
        val buttonScope = CoroutineScope(coroutineContext + Job())
        val click = buttonScope.launch { model.handlePackagePurchase(activity, pkg = null) }
        withTimeout(TEST_WAIT_MS) { purchaseStarted.await() }
        click.cancelAndJoin()
        ShadowLooper.runUiThreadTasksIncludingDelayedTasks()

        // Assert: the flag the button tree reads must still be up, otherwise the recreated paywall
        // shows enabled buttons whose taps the gate silently refuses.
        assertThat(componentsState.actionInProgress).isTrue

        storeResolved.complete(Unit)
        ShadowLooper.runUiThreadTasksIncludingDelayedTasks()

        assertThat(componentsState.actionInProgress).isFalse
        assertThat(model.actionInProgress.value).isFalse
    }

    @Test
    fun `purchase vetoed by the listener releases the action`(): Unit = runBlocking {
        // Arrange
        val model = create()
        every { listener.onPurchasePackageInitiated(any(), any()) } answers {
            secondArg<Resumable>()(false)
        }

        // Act
        model.handlePackagePurchase(activity, pkg = null)

        // Assert: the veto path must not strand the action either.
        assertThat(model.actionInProgress.value).isFalse
        coVerify(exactly = 0) { purchases.awaitPurchase(any()) }
    }

    @Test
    fun `handleRestorePurchases cancelled mid-flight does not block later restores`(): Unit = runBlocking {
        // Arrange
        val model = create()
        val restoreStarted = CompletableDeferred<Unit>()
        val storeResolved = CompletableDeferred<Unit>()
        coEvery { purchases.awaitRestore() } coAnswers {
            restoreStarted.complete(Unit)
            storeResolved.await()
            customerInfo
        }

        // Act
        val buttonScope = CoroutineScope(coroutineContext + Job())
        val click = buttonScope.launch { model.handleRestorePurchases() }
        withTimeout(TEST_WAIT_MS) { restoreStarted.await() }
        click.cancelAndJoin()

        storeResolved.complete(Unit)
        ShadowLooper.runUiThreadTasksIncludingDelayedTasks()

        coEvery { purchases.awaitRestore() } returns customerInfo
        model.handleRestorePurchases()

        // Assert
        assertThat(model.actionInProgress.value).isFalse
        coVerify(exactly = 2) { purchases.awaitRestore() }
    }

    @Test
    fun `purchase errors other than cancellation do not track cancel event`() {
        val model = create()
        model.trackPaywallImpressionIfNeeded()
        val expectedError = PurchasesError(PurchasesErrorCode.StoreProblemError)
        coEvery {
            purchases.awaitPurchase(any())
        } throws PurchasesException(expectedError)

        model.purchaseSelectedPackage(activity)

        verifyNoEventsOfTypeTracked(PaywallEventType.CANCEL)
    }

    @Test
    fun `handlePackagePurchase errors other than cancellation do not track cancel event`(): Unit = runBlocking {
        // Arrange
        val offering = Offering(
            identifier = "offering-id",
            serverDescription = "description",
            metadata = emptyMap(),
            availablePackages = listOf(TestData.Packages.monthly, TestData.Packages.annual),
            paywallComponents = Offering.PaywallComponents(UiConfig(), emptyPaywallComponentsData),
        )
        val model = create(offering = offering)
        model.trackPaywallImpressionIfNeeded()
        val expectedError = PurchasesError(PurchasesErrorCode.StoreProblemError)
        coEvery {
            purchases.awaitPurchase(any())
        } throws PurchasesException(expectedError)

        // Act
        model.handlePackagePurchase(activity, pkg = null)

        // Assert
        verifyNoEventsOfTypeTracked(PaywallEventType.CANCEL)
    }

    @Test
    fun `event data uses presentedOfferingContext from offering packages`() {
        // Create an offering with a specific offeringId and packages that have presentedOfferingContext
        val offeringId = "test-offering-id"
        val offering = Offering(
            identifier = offeringId,
            serverDescription = "description",
            metadata = emptyMap(),
            availablePackages = listOf(
                TestData.Packages.monthly.copy(offeringId),
                TestData.Packages.annual.copy(offeringId),
            ),
            paywallComponents = Offering.PaywallComponents(UiConfig(), emptyPaywallComponentsData),
        )

        val model = create(offering = offering)
        model.trackPaywallImpressionIfNeeded()

        // Verify that the event uses PresentedOfferingContext from the first package
        verify(exactly = 1) {
            purchases.track(
                withArg { event ->
                    val paywallEvent = event as? PaywallEvent
                        ?: error("Expected PaywallEvent but got ${event::class.simpleName}")

                    assertThat(paywallEvent.data.presentedOfferingContext).isEqualTo(
                        PresentedOfferingContext(offeringId)
                    )
                    assertThat(paywallEvent.type).isEqualTo(PaywallEventType.IMPRESSION)
                },
            )
        }
    }

    @Test
    fun `trackPaywallImpression does nothing if state is loading`() {
        delayFetchingOfferings()
        val model = create()
        model.trackPaywallImpressionIfNeeded()
        assertThat(model.state.value).isInstanceOf(PaywallState.Loading::class.java)
        verify(exactly = 0) { purchases.track(any()) }
    }

    @Test
    fun `trackPaywallImpression reports the default paywall revision if offering does not have a paywall`() {
        val model = create(offering = defaultOffering.copy(paywall = null))
        model.trackPaywallImpressionIfNeeded()
        verifyEventTracked(PaywallEventType.IMPRESSION, 1, paywallRevision = -1)
    }

    @Test
    fun `trackPaywallImpression reports the default paywall revision if the paywall fails validation`() {
        val invalidPaywall = defaultOffering.paywall!!.copy(templateName = "unknown_template")
        val model = create(offering = defaultOffering.copy(paywall = invalidPaywall))
        assertThat((model.state.value as PaywallState.Loaded.Legacy).validationWarning).isNotNull
        model.trackPaywallImpressionIfNeeded()
        verifyEventTracked(PaywallEventType.IMPRESSION, 1, paywallRevision = -1)
    }

    // region PURCHASE_INITIATED event tests

    @Test
    fun `handlePackagePurchase tracks PURCHASE_INITIATED event before purchase attempt`(): Unit = runBlocking {
        // Arrange
        val offering = Offering(
            identifier = "offering-id",
            serverDescription = "description",
            metadata = emptyMap(),
            availablePackages = listOf(TestData.Packages.monthly, TestData.Packages.annual),
            paywallComponents = Offering.PaywallComponents(UiConfig(), emptyPaywallComponentsData),
        )
        val model = create(offering = offering)
        val state = model.state.value as PaywallState.Loaded.Components
        state.update(TestData.Packages.monthly.identifier)
        model.trackPaywallImpressionIfNeeded()
        val selectedPackage = state.selectedPackageInfo?.rcPackage ?: error("selectedPackage is null")
        val transaction = mockk<StoreTransaction>()
        coEvery {
            purchases.awaitPurchase(any())
        } returns PurchaseResult(transaction, customerInfo)

        // Act
        model.handlePackagePurchase(activity, pkg = null)

        // Assert
        verify {
            purchases.track(
                withArg { event ->
                    val paywallEvent = event as? PaywallEvent
                        ?: error("Expected PaywallEvent but got ${event::class.simpleName}")

                    assertThat(paywallEvent.type).isEqualTo(PaywallEventType.PURCHASE_INITIATED)
                    assertThat(paywallEvent.data.packageIdentifier).isEqualTo(selectedPackage.identifier)
                    assertThat(paywallEvent.data.productIdentifier).isEqualTo(selectedPackage.product.id)
                },
            )
        }
    }

    @Test
    fun `purchase tracks PURCHASE_INITIATED even when purchase fails`() {
        val model = create()
        model.trackPaywallImpressionIfNeeded()

        val state = model.state.value
        if (state !is PaywallState.Loaded.Legacy) {
            fail("Invalid state")
            return
        }

        val expectedError = PurchasesError(PurchasesErrorCode.StoreProblemError, "Store error")
        coEvery {
            purchases.awaitPurchase(any())
        } throws PurchasesException(expectedError)

        model.purchaseSelectedPackage(activity)

        // Verify both PURCHASE_INITIATED and PURCHASE_ERROR are tracked
        verifyOrder {
            purchases.track(
                withArg { event ->
                    val paywallEvent = event as? PaywallEvent
                        ?: error("Expected PaywallEvent but got ${event::class.simpleName}")
                    assertThat(paywallEvent.type).isEqualTo(PaywallEventType.PURCHASE_INITIATED)
                },
            )
            purchases.track(
                withArg { event ->
                    val paywallEvent = event as? PaywallEvent
                        ?: error("Expected PaywallEvent but got ${event::class.simpleName}")
                    assertThat(paywallEvent.type).isEqualTo(PaywallEventType.PURCHASE_ERROR)
                },
            )
        }
    }

    // endregion PURCHASE_INITIATED event tests

    // region PURCHASE_ERROR event tests

    @Test
    fun `handlePackagePurchase error tracks PURCHASE_ERROR event with error details`(): Unit = runBlocking {
        // Arrange
        val offering = Offering(
            identifier = "offering-id",
            serverDescription = "description",
            metadata = emptyMap(),
            availablePackages = listOf(TestData.Packages.monthly, TestData.Packages.annual),
            paywallComponents = Offering.PaywallComponents(UiConfig(), emptyPaywallComponentsData),
        )
        val model = create(offering = offering)
        val state = model.state.value as PaywallState.Loaded.Components
        state.update(TestData.Packages.monthly.identifier)
        model.trackPaywallImpressionIfNeeded()
        val selectedPackage = state.selectedPackageInfo?.rcPackage ?: error("selectedPackage is null")
        val expectedError = PurchasesError(PurchasesErrorCode.StoreProblemError, "Store error")
        coEvery {
            purchases.awaitPurchase(any())
        } throws PurchasesException(expectedError)

        // Act
        model.handlePackagePurchase(activity, pkg = null)

        // Assert
        verify {
            purchases.track(
                withArg { event ->
                    val paywallEvent = event as? PaywallEvent
                        ?: error("Expected PaywallEvent but got ${event::class.simpleName}")

                    if (paywallEvent.type == PaywallEventType.PURCHASE_ERROR) {
                        assertThat(paywallEvent.data.packageIdentifier).isEqualTo(selectedPackage.identifier)
                        assertThat(paywallEvent.data.productIdentifier).isEqualTo(selectedPackage.product.id)
                        assertThat(paywallEvent.data.errorCode).isEqualTo(expectedError.code.code)
                        assertThat(paywallEvent.data.errorMessage).isEqualTo(expectedError.message)
                    }
                },
            )
        }
    }

    @Test
    fun `handlePackagePurchase cancellation does not track PURCHASE_ERROR event`(): Unit = runBlocking {
        // Arrange
        val offering = Offering(
            identifier = "offering-id",
            serverDescription = "description",
            metadata = emptyMap(),
            availablePackages = listOf(TestData.Packages.monthly, TestData.Packages.annual),
            paywallComponents = Offering.PaywallComponents(UiConfig(), emptyPaywallComponentsData),
        )
        val model = create(offering = offering)
        val state = model.state.value as PaywallState.Loaded.Components
        state.update(TestData.Packages.monthly.identifier)
        model.trackPaywallImpressionIfNeeded()
        val expectedError = PurchasesError(PurchasesErrorCode.PurchaseCancelledError)
        coEvery {
            purchases.awaitPurchase(any())
        } throws PurchasesException(expectedError)

        // Act
        model.handlePackagePurchase(activity, pkg = null)

        // Assert
        // Verify PURCHASE_INITIATED was tracked
        verify {
            purchases.track(
                withArg { event ->
                    val paywallEvent = event as? PaywallEvent
                        ?: error("Expected PaywallEvent but got ${event::class.simpleName}")
                    assertThat(paywallEvent.type).isEqualTo(PaywallEventType.PURCHASE_INITIATED)
                },
            )
        }

        // Verify CANCEL event is tracked (not PURCHASE_ERROR)
        verify {
            purchases.track(
                withArg { event ->
                    val paywallEvent = event as? PaywallEvent
                        ?: error("Expected PaywallEvent but got ${event::class.simpleName}")
                    assertThat(paywallEvent.type).isEqualTo(PaywallEventType.CANCEL)
                },
            )
        }

        // Verify PURCHASE_ERROR is NOT tracked
        verifyNoEventsOfTypeTracked(PaywallEventType.PURCHASE_ERROR)
    }

    // endregion PURCHASE_ERROR event tests

    // region custom purchase logic tests

    @Test
    fun `custom purchase logic error tracks PURCHASE_ERROR event`() = runTest {
        every { purchases.purchasesAreCompletedBy } returns PurchasesAreCompletedBy.MY_APP

        val customPurchaseCalled = MutableStateFlow(false)
        val expectedError = PurchasesError(PurchasesErrorCode.StoreProblemError, "Custom error")

        val myAppPurchaseLogic = TestAppPurchaseLogicWithCallbacks(
            customPurchaseCalled,
            null,
            PurchaseLogicResult.Error(expectedError),
            null,
        )

        val model = create(customPurchaseLogic = myAppPurchaseLogic)
        model.trackPaywallImpressionIfNeeded()

        val state = model.state.value
        if (state !is PaywallState.Loaded.Legacy) {
            fail("Invalid state")
            return@runTest
        }

        model.purchaseSelectedPackage(activity)

        customPurchaseCalled.first { it }

        // Verify PURCHASE_INITIATED tracked first
        verifyOrder {
            purchases.track(
                withArg { event ->
                    val paywallEvent = event as? PaywallEvent
                        ?: error("Expected PaywallEvent but got ${event::class.simpleName}")
                    assertThat(paywallEvent.type).isEqualTo(PaywallEventType.PURCHASE_INITIATED)
                },
            )
            purchases.track(
                withArg { event ->
                    val paywallEvent = event as? PaywallEvent
                        ?: error("Expected PaywallEvent but got ${event::class.simpleName}")

                    assertThat(paywallEvent.type).isEqualTo(PaywallEventType.PURCHASE_ERROR)
                    assertThat(paywallEvent.data.packageIdentifier).isEqualTo(state.selectedPackage.value.rcPackage.identifier)
                    assertThat(paywallEvent.data.productIdentifier).isEqualTo(state.selectedPackage.value.rcPackage.product.id)
                    assertThat(paywallEvent.data.errorCode).isEqualTo(expectedError.code.code)
                    assertThat(paywallEvent.data.errorMessage).isEqualTo(expectedError.message)
                },
            )
        }
    }

    @Test
    fun `custom purchase logic cancellation tracks CANCEL not PURCHASE_ERROR`() = runTest {
        every { purchases.purchasesAreCompletedBy } returns PurchasesAreCompletedBy.MY_APP

        val customPurchaseCalled = MutableStateFlow(false)

        val myAppPurchaseLogic = TestAppPurchaseLogicWithCallbacks(
            customPurchaseCalled,
            null,
            PurchaseLogicResult.Cancellation,
            null,
        )

        val model = create(customPurchaseLogic = myAppPurchaseLogic)
        model.trackPaywallImpressionIfNeeded()

        model.purchaseSelectedPackage(activity)

        customPurchaseCalled.first { it }

        // Verify PURCHASE_INITIATED tracked
        verify {
            purchases.track(
                withArg { event ->
                    val paywallEvent = event as? PaywallEvent
                        ?: error("Expected PaywallEvent but got ${event::class.simpleName}")
                    assertThat(paywallEvent.type).isEqualTo(PaywallEventType.PURCHASE_INITIATED)
                },
            )
        }

        // Verify CANCEL tracked
        verify {
            purchases.track(
                withArg { event ->
                    val paywallEvent = event as? PaywallEvent
                        ?: error("Expected PaywallEvent but got ${event::class.simpleName}")
                    assertThat(paywallEvent.type).isEqualTo(PaywallEventType.CANCEL)
                },
            )
        }

        // Verify PURCHASE_ERROR is NOT tracked
        verifyNoEventsOfTypeTracked(PaywallEventType.PURCHASE_ERROR)
    }

    @Test
    fun `custom purchase logic success tracks only PURCHASE_INITIATED`() = runTest {
        every { purchases.purchasesAreCompletedBy } returns PurchasesAreCompletedBy.MY_APP

        val customPurchaseCalled = MutableStateFlow(false)

        val myAppPurchaseLogic = TestAppPurchaseLogicWithCallbacks(
            customPurchaseCalled,
            null,
            PurchaseLogicResult.Success,
            null,
        )

        val model = create(customPurchaseLogic = myAppPurchaseLogic)
        model.trackPaywallImpressionIfNeeded()

        model.purchaseSelectedPackage(activity)

        customPurchaseCalled.first { it }

        // Verify only PURCHASE_INITIATED tracked
        verify {
            purchases.track(
                withArg { event ->
                    val paywallEvent = event as? PaywallEvent
                        ?: error("Expected PaywallEvent but got ${event::class.simpleName}")
                    assertThat(paywallEvent.type).isEqualTo(PaywallEventType.PURCHASE_INITIATED)
                },
            )
        }

        // Verify PURCHASE_ERROR is NOT tracked
        verifyNoEventsOfTypeTracked(PaywallEventType.PURCHASE_ERROR)

        // Verify CANCEL is NOT tracked
        verifyNoEventsOfTypeTracked(PaywallEventType.CANCEL)
    }

    // endregion custom purchase logic tests

    // endregion events

    // region getWebCheckoutUrl

    @Test
    fun `getWebCheckoutUrl uses the initial fallback when no package is specified`(): Unit = runBlocking {
        val model = create(offering = offeringWithWPL)
        assertThat(
            model.getWebCheckoutUrl(launchWebCheckoutWithCustomUrlAndPackage),
        ).isEqualTo("https://revenuecat.com?rc_source=app&rc_package=%24rc_monthly")

        assertThat(
            model.getWebCheckoutUrl(launchWebCheckoutWithCustomUrlNoPackage),
        ).isEqualTo("https://revenuecat.com?rc_source=app&rc_package=%24rc_monthly")

        assertThat(
            model.getWebCheckoutUrl(launchWebCheckoutWithCustomUrlNoPackageParam),
        ).isEqualTo("https://revenuecat.com?rc_source=app")

        assertThat(
            model.getWebCheckoutUrl(launchWebCheckoutWithPackage),
        ).isEqualTo("https://test-web-billing.revenuecat.com?rc_package=\$rc_monthly")

        assertThat(
            model.getWebCheckoutUrl(launchWebCheckoutWithNoPackage),
        ).isEqualTo("https://test-web-billing.revenuecat.com?rc_package=\$rc_monthly")

        assertThat(
            model.getWebCheckoutUrl(launchWebCheckoutWithoutAppendingPackage),
        ).isEqualTo("https://test-web-billing.revenuecat.com")
    }

    @Test
    fun `getWebCheckoutUrl returns expected state when selected package`(): Unit = runBlocking {
        val model = create(offering = offeringWithWPL)

        val state = model.state.value as? PaywallState.Loaded.Components
            ?: error("Expected to have loaded components state")
        state.update(TestData.Packages.monthly.identifier)

        // Uses given package
        assertThat(
            model.getWebCheckoutUrl(launchWebCheckoutWithCustomUrlAndPackage),
        ).isEqualTo("https://revenuecat.com?rc_source=app&rc_package=%24rc_monthly")

        // Uses selected package when no package specified in action
        assertThat(
            model.getWebCheckoutUrl(launchWebCheckoutWithCustomUrlNoPackage),
        ).isEqualTo("https://revenuecat.com?rc_source=app&rc_package=%24rc_monthly")

        assertThat(
            model.getWebCheckoutUrl(launchWebCheckoutWithCustomUrlNoPackageParam),
        ).isEqualTo("https://revenuecat.com?rc_source=app")

        assertThat(
            model.getWebCheckoutUrl(launchWebCheckoutWithPackage),
        ).isEqualTo("https://test-web-billing.revenuecat.com?rc_package=\$rc_monthly")

        assertThat(
            model.getWebCheckoutUrl(launchWebCheckoutWithNoPackage),
        ).isEqualTo("https://test-web-billing.revenuecat.com?rc_package=\$rc_monthly")

        assertThat(
            model.getWebCheckoutUrl(launchWebCheckoutWithoutAppendingPackage),
        ).isEqualTo("https://test-web-billing.revenuecat.com")
    }

    @Test
    fun `getWebCheckoutUrl encodes package parameter when package identifier has whitespace`(): Unit = runBlocking {
        val packageWithWhitespace = Package(
            identifier = "Annual Trial",
            packageType = TestData.Packages.annual.packageType,
            product = TestData.Packages.annual.product,
            presentedOfferingContext = PresentedOfferingContext(offeringIdentifier = "offering"),
        )
        val action = PaywallAction.External.LaunchWebCheckout(
            customUrl = "https://revenuecat.com",
            autoDismiss = true,
            openMethod = ButtonComponent.UrlMethod.EXTERNAL_BROWSER,
            paramBehavior = PaywallAction.External.LaunchWebCheckout.ParamBehavior.Append(
                rcPackage = packageWithWhitespace,
                packageParam = "rc_package",
            ),
        )
        val model = create(offering = offeringWithWPL)

        assertThat(
            model.getWebCheckoutUrl(action),
        ).isEqualTo("https://revenuecat.com?rc_source=app&rc_package=Annual%20Trial")
    }

    @Test
    fun `purchaseButtonInteractionComponentUrl matches resolved launch url for in app browser`(): Unit = runBlocking {
        val model = create(offering = offeringWithWPL)

        val state = model.state.value as? PaywallState.Loaded.Components
            ?: error("Expected to have loaded components state")
        state.update(TestData.Packages.monthly.identifier)

        val action = launchWebCheckoutWithCustomUrlNoPackage.copy(
            openMethod = ButtonComponent.UrlMethod.IN_APP_BROWSER,
        )

        assertThat(
            resolvedWebCheckoutInteractionUrl(
                paywallAction = action,
                state = state,
            ),
        ).isEqualTo(model.getWebCheckoutUrl(action))
    }

    @Test
    fun `purchaseButtonInteractionComponentUrl matches resolved launch url for deep link`(): Unit = runBlocking {
        val model = create(offering = offeringWithWPL)

        val state = model.state.value as? PaywallState.Loaded.Components
            ?: error("Expected to have loaded components state")

        val action = launchWebCheckoutWithCustomUrlAndPackage.copy(
            openMethod = ButtonComponent.UrlMethod.DEEP_LINK,
        )

        assertThat(
            resolvedWebCheckoutInteractionUrl(
                paywallAction = action,
                state = state,
            ),
        ).isEqualTo(model.getWebCheckoutUrl(action))
    }

    // endregion getWebCheckoutUrl

    // region invalidateCustomerInfoCache

    @Test
    fun `invalidateCustomerInfoCache invalidates previously obtained customer info`() {
        val model = create(offering = offeringWithWPL)
        every { purchases.invalidateVirtualCurrenciesCache() } just Runs
        model.invalidateCustomerInfoCache()
        verify(exactly = 1) {
            purchases.invalidateVirtualCurrenciesCache()
        }
    }

    // endregion invalidateCustomerInfoCache

    // region product change

    @Test
    fun `purchase uses replacement mode from calculator when product change is detected`(): Unit = runBlocking {
        val productChangeConfig = ProductChangeConfig()
        val paywallComponentsDataWithProductChange = PaywallComponentsData(
            id = "paywall_id",
            templateName = "template",
            assetBaseURL = URL("https://assets.pawwalls.com"),
            componentsConfig = ComponentsConfig(
                base = PaywallComponentsConfig(
                    stack = StackComponent(components = listOf(TestData.Components.monthlyPackageComponent)),
                    background = Background.Color(ColorScheme(light = ColorInfo.Hex(Color.White.toArgb()))),
                    stickyFooter = null,
                ),
            ),
            componentsLocalizations = localizations,
            defaultLocaleIdentifier = defaultLocaleIdentifier,
            productChangeConfig = productChangeConfig,
        )
        val offeringWithProductChange = Offering(
            identifier = "offering-id",
            serverDescription = "description",
            metadata = emptyMap(),
            availablePackages = listOf(TestData.Packages.monthly, TestData.Packages.annual),
            paywallComponents = Offering.PaywallComponents(
                UiConfig(),
                paywallComponentsDataWithProductChange,
            ),
        )

        val productChangeCalculator = mockk<ProductChangeCalculator>()
        coEvery {
            productChangeCalculator.calculateProductChangeInfo(any(), any())
        } returns ProductChangeInfo(
            oldProductId = "old_product",
            replacementMode = StoreReplacementMode.CHARGE_PRORATED_PRICE,
        )

        val transaction = mockk<StoreTransaction>()
        coEvery {
            purchases.awaitPurchase(any())
        } returns PurchaseResult(transaction, customerInfo)

        val model = PaywallViewModelImpl(
            MockResourceProvider(),
            purchases,
            PaywallOptions.Builder(dismissRequest = { dismissInvoked = true })
                .setListener(listener)
                .setOffering(offeringWithProductChange)
                .build(),
            TestData.Constants.currentColorScheme,
            isDarkMode = false,
            shouldDisplayBlock = null,
            productChangeCalculator = productChangeCalculator,
        )

        val state = model.state.value as PaywallState.Loaded.Components
        state.update(TestData.Packages.monthly.identifier)

        model.handlePackagePurchase(activity, pkg = null)

        coVerify {
            productChangeCalculator.calculateProductChangeInfo(
                withArg { pkg ->
                    assertThat(pkg.identifier).isEqualTo(TestData.Packages.monthly.identifier)
                },
                any(),
            )
        }

        coVerify {
            purchases.awaitPurchase(
                withArg { builder ->
                    val params = builder.build()
                    assertThat(params.oldProductId).isEqualTo("old_product")
                    assertThat(params.replacementMode).isEqualTo(StoreReplacementMode.CHARGE_PRORATED_PRICE)
                },
            )
        }
    }

    @Test
    fun `purchase skips product change calculation when paywall has no product change config`(): Unit = runBlocking {
        val offeringWithoutProductChange = Offering(
            identifier = "offering-id",
            serverDescription = "description",
            metadata = emptyMap(),
            availablePackages = listOf(TestData.Packages.monthly, TestData.Packages.annual),
            paywallComponents = Offering.PaywallComponents(UiConfig(), emptyPaywallComponentsData),
        )

        val productChangeCalculator = mockk<ProductChangeCalculator>()

        val transaction = mockk<StoreTransaction>()
        coEvery {
            purchases.awaitPurchase(any())
        } returns PurchaseResult(transaction, customerInfo)

        val model = PaywallViewModelImpl(
            MockResourceProvider(),
            purchases,
            PaywallOptions.Builder(dismissRequest = { dismissInvoked = true })
                .setListener(listener)
                .setOffering(offeringWithoutProductChange)
                .build(),
            TestData.Constants.currentColorScheme,
            isDarkMode = false,
            shouldDisplayBlock = null,
            productChangeCalculator = productChangeCalculator,
        )

        val state = model.state.value as PaywallState.Loaded.Components
        state.update(TestData.Packages.monthly.identifier)

        model.handlePackagePurchase(activity, pkg = null)

        coVerify(exactly = 0) {
            productChangeCalculator.calculateProductChangeInfo(any(), any())
        }

        coVerify {
            purchases.awaitPurchase(
                withArg { builder ->
                    val params = builder.build()
                    assertThat(params.oldProductId).isNull()
                },
            )
        }
    }

    @Test
    fun `purchase proceeds without replacement mode when no product change is needed`(): Unit = runBlocking {
        val productChangeConfig = ProductChangeConfig()
        val paywallComponentsDataWithProductChange = PaywallComponentsData(
            id = "paywall_id",
            templateName = "template",
            assetBaseURL = URL("https://assets.pawwalls.com"),
            componentsConfig = ComponentsConfig(
                base = PaywallComponentsConfig(
                    stack = StackComponent(components = listOf(TestData.Components.monthlyPackageComponent)),
                    background = Background.Color(ColorScheme(light = ColorInfo.Hex(Color.White.toArgb()))),
                    stickyFooter = null,
                ),
            ),
            componentsLocalizations = localizations,
            defaultLocaleIdentifier = defaultLocaleIdentifier,
            productChangeConfig = productChangeConfig,
        )
        val offeringWithProductChange = Offering(
            identifier = "offering-id",
            serverDescription = "description",
            metadata = emptyMap(),
            availablePackages = listOf(TestData.Packages.monthly, TestData.Packages.annual),
            paywallComponents = Offering.PaywallComponents(
                UiConfig(),
                paywallComponentsDataWithProductChange,
            ),
        )

        val productChangeCalculator = mockk<ProductChangeCalculator>()
        coEvery {
            productChangeCalculator.calculateProductChangeInfo(any(), any())
        } returns null

        val transaction = mockk<StoreTransaction>()
        coEvery {
            purchases.awaitPurchase(any())
        } returns PurchaseResult(transaction, customerInfo)

        val model = PaywallViewModelImpl(
            MockResourceProvider(),
            purchases,
            PaywallOptions.Builder(dismissRequest = { dismissInvoked = true })
                .setListener(listener)
                .setOffering(offeringWithProductChange)
                .build(),
            TestData.Constants.currentColorScheme,
            isDarkMode = false,
            shouldDisplayBlock = null,
            productChangeCalculator = productChangeCalculator,
        )

        val state = model.state.value as PaywallState.Loaded.Components
        state.update(TestData.Packages.monthly.identifier)

        model.handlePackagePurchase(activity, pkg = null)

        coVerify {
            purchases.awaitPurchase(
                withArg { builder ->
                    val params = builder.build()
                    assertThat(params.oldProductId).isNull()
                },
            )
        }

        assertThat(dismissInvoked).isTrue
    }

    @Test
    fun `purchase from package button uses configured promotional offer`(): Unit = runBlocking {
        val promoSubscriptionOption = TestData.Packages.monthly.product.defaultOption!!
        val resolvedOffer = ResolvedOffer.ConfiguredOffer(
            option = promoSubscriptionOption,
        )

        val transaction = mockk<StoreTransaction>()
        coEvery {
            purchases.awaitPurchase(any())
        } returns PurchaseResult(transaction, customerInfo)

        val model = create()

        model.handlePackagePurchase(
            activity,
            pkg = TestData.Packages.monthly,
            resolvedOffer = resolvedOffer,
        )

        coVerify(exactly = 1) {
            purchases.awaitPurchase(any())
        }
        assertThat(dismissInvoked).isTrue
    }

    @Test
    fun `purchase from package button without promotional offer uses default option`(): Unit = runBlocking {
        val transaction = mockk<StoreTransaction>()
        coEvery {
            purchases.awaitPurchase(any())
        } returns PurchaseResult(transaction, customerInfo)

        val model = create()

        model.handlePackagePurchase(
            activity,
            pkg = TestData.Packages.monthly,
            resolvedOffer = null,
        )

        coVerify(exactly = 1) {
            purchases.awaitPurchase(any())
        }
        assertThat(dismissInvoked).isTrue
    }

    @Test
    fun `MY_APP suspend purchase receives product change info when detected`(): Unit = runBlocking {
        every { purchases.purchasesAreCompletedBy } returns PurchasesAreCompletedBy.MY_APP

        val customPurchaseCalled = MutableStateFlow(false)

        val myAppPurchaseLogic = TestAppPurchaseLogicWithSuspend(
            customPurchaseCalled,
            null,
            PurchaseLogicResult.Success,
            null,
        )

        val productChangeConfig = ProductChangeConfig()
        val paywallComponentsDataWithProductChange = PaywallComponentsData(
            id = "paywall_id",
            templateName = "template",
            assetBaseURL = URL("https://assets.pawwalls.com"),
            componentsConfig = ComponentsConfig(
                base = PaywallComponentsConfig(
                    stack = StackComponent(components = listOf(TestData.Components.monthlyPackageComponent)),
                    background = Background.Color(ColorScheme(light = ColorInfo.Hex(Color.White.toArgb()))),
                    stickyFooter = null,
                ),
            ),
            componentsLocalizations = localizations,
            defaultLocaleIdentifier = defaultLocaleIdentifier,
            productChangeConfig = productChangeConfig,
        )
        val offeringWithProductChange = Offering(
            identifier = "offering-id",
            serverDescription = "description",
            metadata = emptyMap(),
            availablePackages = listOf(TestData.Packages.monthly, TestData.Packages.annual),
            paywallComponents = Offering.PaywallComponents(
                UiConfig(),
                paywallComponentsDataWithProductChange,
            ),
        )

        val productChangeCalculator = mockk<ProductChangeCalculator>()
        coEvery {
            productChangeCalculator.calculateProductChangeInfo(any(), any())
        } returns ProductChangeInfo(
            oldProductId = "old_product",
            replacementMode = StoreReplacementMode.CHARGE_PRORATED_PRICE,
        )

        val model = PaywallViewModelImpl(
            MockResourceProvider(),
            purchases,
            PaywallOptions.Builder(dismissRequest = { dismissInvoked = true })
                .setListener(listener)
                .setOffering(offeringWithProductChange)
                .setPurchaseLogic(myAppPurchaseLogic)
                .build(),
            TestData.Constants.currentColorScheme,
            isDarkMode = false,
            shouldDisplayBlock = null,
            productChangeCalculator = productChangeCalculator,
        )

        val state = model.state.value as PaywallState.Loaded.Components
        state.update(TestData.Packages.monthly.identifier)

        model.handlePackagePurchase(activity, pkg = null)

        customPurchaseCalled.first { it }

        val receivedContext = myAppPurchaseLogic.receivedContext
        assertThat(receivedContext).isNotNull
        assertThat(receivedContext!!.oldProductId).isEqualTo("old_product")
        assertThat(receivedContext.replacementMode)
            .isEqualTo(StoreReplacementMode.CHARGE_PRORATED_PRICE)
        coVerify(exactly = 1) { purchases.awaitSyncPurchases() }
        assertThat(dismissInvoked).isTrue
    }

    @Test
    fun `MY_APP callback purchase receives product change info when detected`(): Unit = runBlocking {
        every { purchases.purchasesAreCompletedBy } returns PurchasesAreCompletedBy.MY_APP

        val customPurchaseCalled = MutableStateFlow(false)

        val myAppPurchaseLogic = TestAppPurchaseLogicWithCallbacks(
            customPurchaseCalled,
            null,
            PurchaseLogicResult.Success,
            null,
        )

        val productChangeConfig = ProductChangeConfig()
        val paywallComponentsDataWithProductChange = PaywallComponentsData(
            id = "paywall_id",
            templateName = "template",
            assetBaseURL = URL("https://assets.pawwalls.com"),
            componentsConfig = ComponentsConfig(
                base = PaywallComponentsConfig(
                    stack = StackComponent(components = listOf(TestData.Components.monthlyPackageComponent)),
                    background = Background.Color(ColorScheme(light = ColorInfo.Hex(Color.White.toArgb()))),
                    stickyFooter = null,
                ),
            ),
            componentsLocalizations = localizations,
            defaultLocaleIdentifier = defaultLocaleIdentifier,
            productChangeConfig = productChangeConfig,
        )
        val offeringWithProductChange = Offering(
            identifier = "offering-id",
            serverDescription = "description",
            metadata = emptyMap(),
            availablePackages = listOf(TestData.Packages.monthly, TestData.Packages.annual),
            paywallComponents = Offering.PaywallComponents(
                UiConfig(),
                paywallComponentsDataWithProductChange,
            ),
        )

        val productChangeCalculator = mockk<ProductChangeCalculator>()
        coEvery {
            productChangeCalculator.calculateProductChangeInfo(any(), any())
        } returns ProductChangeInfo(
            oldProductId = "old_product",
            replacementMode = StoreReplacementMode.DEFERRED,
        )

        val model = PaywallViewModelImpl(
            MockResourceProvider(),
            purchases,
            PaywallOptions.Builder(dismissRequest = { dismissInvoked = true })
                .setListener(listener)
                .setOffering(offeringWithProductChange)
                .setPurchaseLogic(myAppPurchaseLogic)
                .build(),
            TestData.Constants.currentColorScheme,
            isDarkMode = false,
            shouldDisplayBlock = null,
            productChangeCalculator = productChangeCalculator,
        )

        val state = model.state.value as PaywallState.Loaded.Components
        state.update(TestData.Packages.monthly.identifier)

        model.handlePackagePurchase(activity, pkg = null)

        customPurchaseCalled.first { it }

        val receivedContext = myAppPurchaseLogic.receivedContext
        assertThat(receivedContext).isNotNull
        assertThat(receivedContext!!.oldProductId).isEqualTo("old_product")
        assertThat(receivedContext.replacementMode)
            .isEqualTo(StoreReplacementMode.DEFERRED)
        coVerify(exactly = 1) { purchases.awaitSyncPurchases() }
        assertThat(dismissInvoked).isTrue
    }

    @Test
    fun `MY_APP suspend purchase receives null product change when no active subscription`(): Unit = runBlocking {
        every { purchases.purchasesAreCompletedBy } returns PurchasesAreCompletedBy.MY_APP

        val customPurchaseCalled = MutableStateFlow(false)

        val myAppPurchaseLogic = TestAppPurchaseLogicWithSuspend(
            customPurchaseCalled,
            null,
            PurchaseLogicResult.Success,
            null,
        )

        val productChangeConfig = ProductChangeConfig()
        val paywallComponentsDataWithProductChange = PaywallComponentsData(
            id = "paywall_id",
            templateName = "template",
            assetBaseURL = URL("https://assets.pawwalls.com"),
            componentsConfig = ComponentsConfig(
                base = PaywallComponentsConfig(
                    stack = StackComponent(components = listOf(TestData.Components.monthlyPackageComponent)),
                    background = Background.Color(ColorScheme(light = ColorInfo.Hex(Color.White.toArgb()))),
                    stickyFooter = null,
                ),
            ),
            componentsLocalizations = localizations,
            defaultLocaleIdentifier = defaultLocaleIdentifier,
            productChangeConfig = productChangeConfig,
        )
        val offeringWithProductChange = Offering(
            identifier = "offering-id",
            serverDescription = "description",
            metadata = emptyMap(),
            availablePackages = listOf(TestData.Packages.monthly, TestData.Packages.annual),
            paywallComponents = Offering.PaywallComponents(
                UiConfig(),
                paywallComponentsDataWithProductChange,
            ),
        )

        val productChangeCalculator = mockk<ProductChangeCalculator>()
        coEvery {
            productChangeCalculator.calculateProductChangeInfo(any(), any())
        } returns null

        val model = PaywallViewModelImpl(
            MockResourceProvider(),
            purchases,
            PaywallOptions.Builder(dismissRequest = { dismissInvoked = true })
                .setListener(listener)
                .setOffering(offeringWithProductChange)
                .setPurchaseLogic(myAppPurchaseLogic)
                .build(),
            TestData.Constants.currentColorScheme,
            isDarkMode = false,
            shouldDisplayBlock = null,
            productChangeCalculator = productChangeCalculator,
        )

        val state = model.state.value as PaywallState.Loaded.Components
        state.update(TestData.Packages.monthly.identifier)

        model.handlePackagePurchase(activity, pkg = null)

        customPurchaseCalled.first { it }

        assertThat(myAppPurchaseLogic.receivedContext).isNotNull
        assertThat(myAppPurchaseLogic.receivedContext!!.oldProductId).isNull()
        coVerify(exactly = 1) { purchases.awaitSyncPurchases() }
        assertThat(dismissInvoked).isTrue
    }

    @Test
    fun `MY_APP suspend purchase receives subscription option from resolved offer`(): Unit = runBlocking {
        every { purchases.purchasesAreCompletedBy } returns PurchasesAreCompletedBy.MY_APP

        val customPurchaseCalled = MutableStateFlow(false)

        val myAppPurchaseLogic = TestAppPurchaseLogicWithSuspend(
            customPurchaseCalled,
            null,
            PurchaseLogicResult.Success,
            null,
        )

        val promoSubscriptionOption = TestData.Packages.monthly.product.defaultOption!!
        val resolvedOffer = ResolvedOffer.ConfiguredOffer(
            option = promoSubscriptionOption,
        )

        val model = PaywallViewModelImpl(
            MockResourceProvider(),
            purchases,
            PaywallOptions.Builder(dismissRequest = { dismissInvoked = true })
                .setListener(listener)
                .setOffering(offeringWithWPL)
                .setPurchaseLogic(myAppPurchaseLogic)
                .build(),
            TestData.Constants.currentColorScheme,
            isDarkMode = false,
            shouldDisplayBlock = null,
        )

        model.handlePackagePurchase(
            activity,
            pkg = TestData.Packages.monthly,
            resolvedOffer = resolvedOffer,
        )

        customPurchaseCalled.first { it }

        assertThat(myAppPurchaseLogic.receivedContext).isNotNull
        assertThat(myAppPurchaseLogic.receivedContext!!.subscriptionOption).isEqualTo(promoSubscriptionOption)
        coVerify(exactly = 1) { purchases.awaitSyncPurchases() }
        assertThat(dismissInvoked).isTrue
    }

    // endregion product change

    // region dismissRequestWithExitOffering

    @Test
    fun `closePaywall calls dismissRequestWithExitOffering when set`() {
        var dismissWithExitOfferingInvoked = false
        var receivedExitOffering: Offering? = mockk()
        var receivedResult: PaywallResult? = PaywallResult.Cancelled
        var receivedReason: PaywallDismissReason? = null

        val model = create(
            dismissRequestWithExitOffering = { exitOffering, result, reason ->
                dismissWithExitOfferingInvoked = true
                receivedExitOffering = exitOffering
                receivedResult = result
                receivedReason = reason
            },
        )

        assertThat(dismissWithExitOfferingInvoked).isFalse()
        model.closePaywall()
        assertThat(dismissWithExitOfferingInvoked).isTrue()
        assertThat(receivedExitOffering).isNull()
        assertThat(receivedResult).isNull()
        assertThat(receivedReason).isEqualTo(PaywallDismissReason.CLOSE)
        assertThat(dismissInvoked).isFalse()
    }

    @Test
    fun `closePaywall forwards a navigated-back reason to dismissRequestWithExitOffering`() {
        var receivedReason: PaywallDismissReason? = null

        val model = create(
            dismissRequestWithExitOffering = { _, _, reason -> receivedReason = reason },
        )

        model.closePaywall(reason = PaywallDismissReason.NAVIGATED_BACK)

        assertThat(receivedReason).isEqualTo(PaywallDismissReason.NAVIGATED_BACK)
        assertThat(dismissInvoked).isFalse()
    }

    @Test
    fun `closePaywall forwards an error result through dismissRequestWithExitOffering`() {
        var receivedResult: PaywallResult? = null
        val model = create(dismissRequestWithExitOffering = { _, result, _ -> receivedResult = result })
        val error = PurchasesError(PurchasesErrorCode.ConfigurationError, "Step misconfigured")

        model.closePaywall(result = PaywallResult.Error(error))

        assertThat((receivedResult as PaywallResult.Error).error).isEqualTo(error)
    }

    @Test
    fun `an error state without a purchases error dismisses as an unknown error`() {
        val result = PaywallState.Error("Something broke").toPaywallResult()

        assertThat(result.error.code).isEqualTo(PurchasesErrorCode.UnknownError)
        assertThat(result.error.underlyingErrorMessage).isEqualTo("Something broke")
    }

    @Test
    fun `Custom callback purchase logic success calls dismissRequestWithExitOffering when set`() = runTest {
        every { purchases.purchasesAreCompletedBy } returns PurchasesAreCompletedBy.MY_APP

        val customPurchaseCalled = MutableStateFlow(false)
        var dismissWithExitOfferingInvoked = false
        var receivedResult: PaywallResult? = null

        val myAppPurchaseLogic = TestAppPurchaseLogicWithCallbacks(
            customPurchaseCalled,
            null,
            PurchaseLogicResult.Success,
            null,
        )

        val outcome = mockk<ExitOfferOutcomeObserver>(relaxed = true)
        val model = create(
            outcomeObserver = outcome,
            customPurchaseLogic = myAppPurchaseLogic,
            dismissRequestWithExitOffering = { exitOffering, result, _ ->
                verify(exactly = 1) { outcome.invoke(customerInfo, true, any()) }
                dismissWithExitOfferingInvoked = true
                receivedResult = result
                assertThat(exitOffering).isNull()
            },
        )

        model.purchaseSelectedPackage(activity)
        customPurchaseCalled.first { it }

        coVerify(exactly = 1) { purchases.awaitSyncPurchases() }
        assertThat(dismissWithExitOfferingInvoked).isTrue()
        assertThat(receivedResult).isInstanceOf(PaywallResult.Purchased::class.java)
        assertThat(dismissInvoked).isFalse()
    }

    @Test
    fun `Custom suspend purchase logic success calls dismissRequestWithExitOffering when set`() = runTest {
        every { purchases.purchasesAreCompletedBy } returns PurchasesAreCompletedBy.MY_APP

        val customPurchaseCalled = MutableStateFlow(false)
        var dismissWithExitOfferingInvoked = false
        var receivedResult: PaywallResult? = null

        val myAppPurchaseLogic = TestAppPurchaseLogicWithSuspend(
            customPurchaseCalled,
            null,
            PurchaseLogicResult.Success,
            null,
        )

        val model = create(
            customPurchaseLogic = myAppPurchaseLogic,
            dismissRequestWithExitOffering = { exitOffering, result, _ ->
                dismissWithExitOfferingInvoked = true
                receivedResult = result
                assertThat(exitOffering).isNull()
            },
        )

        model.purchaseSelectedPackage(activity)
        customPurchaseCalled.first { it }

        coVerify(exactly = 1) { purchases.awaitSyncPurchases() }
        assertThat(dismissWithExitOfferingInvoked).isTrue()
        assertThat(receivedResult).isInstanceOf(PaywallResult.Purchased::class.java)
        assertThat(dismissInvoked).isFalse()
    }

    @Test
    fun `Custom callback restore logic success calls dismissRequestWithExitOffering when shouldDisplayBlock false`() =
        runTest {
            every { purchases.purchasesAreCompletedBy } returns PurchasesAreCompletedBy.MY_APP

            val customRestoreCalled = MutableStateFlow(false)
            var dismissWithExitOfferingInvoked = false
            var receivedResult: PaywallResult? = null

            val myAppPurchaseLogic = TestAppPurchaseLogicWithCallbacks(
                null,
                customRestoreCalled,
                null,
                PurchaseLogicResult.Success,
            )

            val model = create(
                customPurchaseLogic = myAppPurchaseLogic,
                dismissRequestWithExitOffering = { exitOffering, result, _ ->
                    dismissWithExitOfferingInvoked = true
                    receivedResult = result
                    assertThat(exitOffering).isNull()
                },
                shouldDisplayBlock = { false },
            )

            model.restorePurchases()
            customRestoreCalled.first { it }

            coVerify(exactly = 1) { purchases.awaitSyncPurchases() }
            assertThat(dismissWithExitOfferingInvoked).isTrue()
            assertThat(receivedResult).isInstanceOf(PaywallResult.Restored::class.java)
            assertThat(dismissInvoked).isFalse()
        }

    @Test
    fun `Custom suspend restore logic success calls dismissRequestWithExitOffering when shouldDisplayBlock false`() =
        runTest {
            every { purchases.purchasesAreCompletedBy } returns PurchasesAreCompletedBy.MY_APP

            val customRestoreCalled = MutableStateFlow(false)
            var dismissWithExitOfferingInvoked = false
            var receivedResult: PaywallResult? = null

            val myAppPurchaseLogic = TestAppPurchaseLogicWithSuspend(
                null,
                customRestoreCalled,
                null,
                PurchaseLogicResult.Success,
            )

            val model = create(
                customPurchaseLogic = myAppPurchaseLogic,
                dismissRequestWithExitOffering = { exitOffering, result, _ ->
                    dismissWithExitOfferingInvoked = true
                    receivedResult = result
                    assertThat(exitOffering).isNull()
                },
                shouldDisplayBlock = { false },
            )

            model.restorePurchases()
            customRestoreCalled.first { it }

            coVerify(exactly = 1) { purchases.awaitSyncPurchases() }
            assertThat(dismissWithExitOfferingInvoked).isTrue()
            assertThat(receivedResult).isInstanceOf(PaywallResult.Restored::class.java)
            assertThat(dismissInvoked).isFalse()
        }

    // endregion dismissRequestWithExitOffering

    @Test
    fun `injected workflow renders locally without fetching`() {
        val workflowScreen = WorkflowScreen(
            templateName = "template",
            revision = 0,
            assetBaseURL = URL("https://assets.pawwalls.com"),
            componentsConfig = ComponentsConfig(
                base = PaywallComponentsConfig(
                    stack = StackComponent(components = listOf(TestData.Components.monthlyPackageComponent)),
                    background = Background.Color(ColorScheme(light = ColorInfo.Hex(Color.White.toArgb()))),
                    stickyFooter = null,
                ),
            ),
            componentsLocalizations = localizations,
            defaultLocaleIdentifier = defaultLocaleIdentifier,
            offeringIdentifier = defaultOffering.identifier,
        )
        val stepOne =
            WorkflowStep(id = "step-1", type = "screen", screenId = "screen-1", paramValues = defaultOfferingParams)
        val workflow = PublishedWorkflow(
            id = "wfl-test",
            displayName = "Test Workflow",
            initialStepId = "step-1",
            steps = mapOf("step-1" to stepOne),
            screens = mapOf("screen-1" to workflowScreen),
        )

        val model = PaywallViewModelImpl(
            MockResourceProvider(),
            purchases,
            PaywallOptions.Builder(dismissRequest = { dismissInvoked = true })
                .setListener(listener)
                .injectedWorkflow(workflow, defaultOffering, UiConfig())
                .build(),
            TestData.Constants.currentColorScheme,
            isDarkMode = false,
            shouldDisplayBlock = null,
        )

        assertThat(model.workflowState.value?.currentStepId).isEqualTo("step-1")
        assertThat(model.state.value).isInstanceOf(PaywallState.Loaded.Components::class.java)
        coVerify(exactly = 0) { purchases.awaitGetWorkflow(any()) }
    }

    @Test
    fun `when offering has a legacy paywall, does not fetch workflow`() {
        // defaultOffering has a legacy paywall (offering.paywall != null), so it renders through
        // the legacy path and never hits the workflows endpoint, even with workflows enabled.
        PaywallViewModelImpl(
            MockResourceProvider(),
            purchases,
            PaywallOptions.Builder(dismissRequest = { dismissInvoked = true })
                .setListener(listener)
                .setOffering(defaultOffering)
                .build(),
            TestData.Constants.currentColorScheme,
            isDarkMode = false,
            shouldDisplayBlock = null,
        )

        coVerify(exactly = 0) { purchases.awaitGetWorkflow(any()) }
    }

    @Test
    fun `when offering has a legacy paywall, renders legacy paywall`() {
        val model = PaywallViewModelImpl(
            MockResourceProvider(),
            purchases,
            PaywallOptions.Builder(dismissRequest = { dismissInvoked = true })
                .setListener(listener)
                .setOffering(defaultOffering)
                .build(),
            TestData.Constants.currentColorScheme,
            isDarkMode = false,
            shouldDisplayBlock = null,
        )

        assertThat(model.state.value).isInstanceOf(PaywallState.Loaded.Legacy::class.java)
    }

    @Test
    fun `when offering has no legacy paywall, fetches by workflow id from map`() {
        // offeringWithWPL has no legacy paywall (offering.paywall == null), so it is served through
        // the workflows endpoint. With a mapped workflow id, that id (not the offering id) is used.
        val workflowId = "wfl-real-id"
        coEvery {
            purchases.resolveWorkflowForPresentation(offeringWithWPL)
        } returns WorkflowResolution.Found(workflowId)
        val workflowScreen = WorkflowScreen(
            templateName = "template",
            revision = 0,
            assetBaseURL = URL("https://assets.pawwalls.com"),
            componentsConfig = ComponentsConfig(
                base = PaywallComponentsConfig(
                    stack = StackComponent(components = listOf(TestData.Components.monthlyPackageComponent)),
                    background = Background.Color(ColorScheme(light = ColorInfo.Hex(Color.White.toArgb()))),
                    stickyFooter = null,
                ),
            ),
            componentsLocalizations = localizations,
            defaultLocaleIdentifier = defaultLocaleIdentifier,
            offeringIdentifier = defaultOffering.identifier,
        )
        val stepOne =
            WorkflowStep(id = "step-1", type = "screen", screenId = "screen-1", paramValues = defaultOfferingParams)
        val workflow = PublishedWorkflow(
            id = workflowId,
            displayName = "Real Workflow",
            initialStepId = "step-1",
            steps = mapOf("step-1" to stepOne),
            screens = mapOf("screen-1" to workflowScreen),
        )
        coEvery { purchases.awaitGetWorkflow(workflowId) } returns workflow

        val model = PaywallViewModelImpl(
            MockResourceProvider(),
            purchases,
            PaywallOptions.Builder(dismissRequest = { dismissInvoked = true })
                .setListener(listener)
                .setOffering(offeringWithWPL)
                .build(),
            TestData.Constants.currentColorScheme,
            isDarkMode = false,
            shouldDisplayBlock = null,
        )

        assertThat(model.state.value).isInstanceOf(PaywallState.Loaded.Components::class.java)
        coVerify(exactly = 1) { purchases.awaitGetWorkflow(workflowId) }
        coVerify(exactly = 0) { purchases.awaitGetWorkflow(offeringWithWPL.identifier) }
    }

    @Test
    fun `when offering has no mapped workflow, skips fetch and falls back`() {
        // The config endpoint cannot lazily convert an offering id into a workflow. A workflowless offering
        // should therefore fall back immediately to the components paywall already delivered by offerings.
        coEvery { purchases.resolveWorkflowForPresentation(offeringWithWPL) } returns WorkflowResolution.NoWorkflow

        val model = PaywallViewModelImpl(
            MockResourceProvider(),
            purchases,
            PaywallOptions.Builder(dismissRequest = { dismissInvoked = true })
                .setListener(listener)
                .setOffering(offeringWithWPL)
                .build(),
            TestData.Constants.currentColorScheme,
            isDarkMode = false,
            shouldDisplayBlock = null,
        )

        assertThat(model.state.value).isInstanceOf(PaywallState.Loaded.Components::class.java)
        coVerify(exactly = 0) { purchases.awaitGetWorkflow(any()) }
    }

    @Test
    fun `cancelling a pending workflow lookup does not surface a paywall error`() {
        val pending = CompletableDeferred<WorkflowResolution>()
        coEvery { purchases.resolveWorkflowForPresentation(offeringWithWPL) } coAnswers { pending.await() }
        val model = create(offering = offeringWithWPL)
        coVerify(exactly = 1) { purchases.resolveWorkflowForPresentation(offeringWithWPL) }
        pending.cancel(CancellationException("Paywall dismissed"))
        assertThat(model.state.value).isNotInstanceOf(PaywallState.Error::class.java)
        coVerify(exactly = 0) { purchases.awaitGetWorkflow(any()) }
    }

    @Test
    fun `when the workflow fetch fails, renders the default paywall`() {
        val workflowId = "wfl-unavailable"
        val offeringWithoutComponents = offeringWithWPL.copy(paywallComponents = null)
        coEvery {
            purchases.resolveWorkflowForPresentation(offeringWithoutComponents)
        } returns WorkflowResolution.Found(workflowId)
        coEvery { purchases.awaitGetWorkflow(workflowId) } throws PurchasesException(
            PurchasesError(PurchasesErrorCode.UnknownError, "Workflow is unavailable from remote config."),
        )

        val model = PaywallViewModelImpl(
            MockResourceProvider(),
            purchases,
            PaywallOptions.Builder(dismissRequest = { dismissInvoked = true })
                .setListener(listener)
                .setOffering(offeringWithoutComponents)
                .build(),
            TestData.Constants.currentColorScheme,
            isDarkMode = false,
            shouldDisplayBlock = null,
        )

        val state = model.state.value as PaywallState.Loaded.Legacy
        assertThat(state.validationWarning).isEqualTo(
            PaywallWarning.WorkflowFailedToLoad(
                offeringId = offeringWithoutComponents.identifier,
                reason = "Workflow is unavailable from remote config.",
            ),
        )
        assertThat(state.shouldDisplayDismissButton).isTrue
        coVerify(exactly = 0) { purchases.awaitOfferings() }
    }

    @Test
    fun `when no workflow is mapped with no paywall data, renders the default paywall`() {
        val offeringWithoutPaywallData = Offering(
            identifier = "offering-no-paywall-data",
            serverDescription = "description",
            metadata = emptyMap(),
            availablePackages = listOf(TestData.Packages.monthly),
            paywallComponents = null,
            webCheckoutURL = null,
        )
        coEvery {
            purchases.resolveWorkflowForPresentation(offeringWithoutPaywallData)
        } returns WorkflowResolution.NoWorkflow

        val model = PaywallViewModelImpl(
            MockResourceProvider(),
            purchases,
            PaywallOptions.Builder(dismissRequest = { dismissInvoked = true })
                .setListener(listener)
                .setOffering(offeringWithoutPaywallData)
                .build(),
            TestData.Constants.currentColorScheme,
            isDarkMode = false,
            shouldDisplayBlock = null,
        )

        assertThat(model.state.value).isInstanceOf(PaywallState.Loaded.Legacy::class.java)
        coVerify(exactly = 0) { purchases.awaitGetWorkflow(any()) }
    }

    @Test
    fun `when a prior workflow succeeded, a later fallback clears the stale workflow state`() {
        // A prior successful workflow leaves _workflowState non-null. When a later presentation on the
        // same ViewModel falls back to the offerings paywall, that stale workflow state must be cleared —
        // InternalPaywall renders the workflow UI whenever workflowState != null, so otherwise the old
        // workflow would keep showing instead of the fallback components.
        val workflowScreen = WorkflowScreen(
            templateName = "template",
            revision = 0,
            assetBaseURL = URL("https://assets.pawwalls.com"),
            componentsConfig = ComponentsConfig(
                base = PaywallComponentsConfig(
                    stack = StackComponent(components = listOf(TestData.Components.monthlyPackageComponent)),
                    background = Background.Color(ColorScheme(light = ColorInfo.Hex(Color.White.toArgb()))),
                    stickyFooter = null,
                ),
            ),
            componentsLocalizations = localizations,
            defaultLocaleIdentifier = defaultLocaleIdentifier,
            offeringIdentifier = defaultOffering.identifier,
        )
        val workflow = PublishedWorkflow(
            id = "wfl-test",
            displayName = "Test Workflow",
            initialStepId = "step-1",
            steps = mapOf(
                "step-1" to WorkflowStep(
                    id = "step-1",
                    type = "screen",
                    screenId = "screen-1",
                    paramValues = defaultOfferingParams,
                ),
            ),
            screens = mapOf("screen-1" to workflowScreen),
        )
        coEvery {
            purchases.resolveWorkflowForPresentation(offeringWithWPL)
        } returns WorkflowResolution.Found("wfl-test")
        coEvery { purchases.awaitGetWorkflow("wfl-test") } returns workflow

        val model = PaywallViewModelImpl(
            MockResourceProvider(),
            purchases,
            PaywallOptions.Builder(dismissRequest = { dismissInvoked = true })
                .setListener(listener)
                .setOffering(offeringWithWPL)
                .build(),
            TestData.Constants.currentColorScheme,
            isDarkMode = false,
            shouldDisplayBlock = null,
        )

        // The workflow loaded — this is the state InternalPaywall would render.
        assertThat(model.workflowState.value).isNotNull()

        // Re-present a different offering whose workflow can't be served but that carries a fallback paywall.
        val fallbackOffering = Offering(
            identifier = "offering-fallback",
            serverDescription = "description",
            metadata = emptyMap(),
            availablePackages = listOf(TestData.Packages.monthly),
            paywallComponents = Offering.PaywallComponents(UiConfig(), emptyPaywallComponentsData),
            webCheckoutURL = null,
        )
        coEvery { purchases.resolveWorkflowForPresentation(fallbackOffering) } returns WorkflowResolution.NoWorkflow

        model.updateOptions(
            PaywallOptions.Builder(dismissRequest = { dismissInvoked = true })
                .setListener(listener)
                .setOffering(fallbackOffering)
                .build(),
        )

        // Fallback rendered as components AND the stale workflow state was cleared.
        assertThat(model.state.value).isInstanceOf(PaywallState.Loaded.Components::class.java)
        assertThat(model.workflowState.value).isNull()
    }

    // Error presenter

    @Test
    fun `a purchase error is handed to the error presenter instead of the dialog`() {
        val presenter = RecordingErrorPresenter()
        val model = create(errorPresenter = presenter)
        val expectedError = PurchasesError(PurchasesErrorCode.ProductNotAvailableForPurchaseError)

        failPurchase(model, expectedError)

        assertThat(presenter.errors).containsExactly(expectedError)
        assertThat(presenter.kinds).containsExactly(CheckpointFailureKind.FLOW_ACTION_FAILED)
        assertThat(model.actionError.value).isNull()
        assertThat(dismissInvoked).isFalse
        verify(exactly = 1) { listener.onPurchaseError(expectedError) }
    }

    @Test
    fun `a cancellation reported as an error by the app's purchase logic never reaches the error presenter`() =
        runTest {
            every { purchases.purchasesAreCompletedBy } returns PurchasesAreCompletedBy.MY_APP
            val customPurchaseCalled = MutableStateFlow(false)
            val presenter = RecordingErrorPresenter()
            val model = create(
                customPurchaseLogic = TestAppPurchaseLogicWithCallbacks(
                    customPurchaseCalled,
                    null,
                    PurchaseLogicResult.Error(PurchasesError(PurchasesErrorCode.PurchaseCancelledError)),
                    null,
                ),
                errorPresenter = presenter,
            )

            model.purchaseSelectedPackage(activity)
            customPurchaseCalled.first { it }

            assertThat(presenter.errors).isEmpty()
            assertThat(model.actionError.value).isNull()
            assertThat(dismissInvoked).isFalse
        }

    @Test
    fun `a restore error is handed to the error presenter as a restore`() {
        val presenter = RecordingErrorPresenter()
        val model = create(errorPresenter = presenter)
        val expectedError = PurchasesError(PurchasesErrorCode.NetworkError)
        coEvery { purchases.awaitRestore() } throws PurchasesException(expectedError)

        model.restorePurchases()

        assertThat(presenter.errors).containsExactly(expectedError)
        assertThat(presenter.kinds).containsExactly(CheckpointFailureKind.FLOW_ACTION_FAILED)
        assertThat(model.actionError.value).isNull()
    }

    @Test
    fun `completing after a purchase error keeps the paywall where it was`() {
        val presenter = RecordingErrorPresenter()
        val model = create(errorPresenter = presenter)
        failPurchase(model)

        presenter.complete()

        assertThat(dismissInvoked).isFalse
        assertThat(model.actionError.value).isNull()
        assertThat(model.state.value).isInstanceOf(PaywallState.Loaded.Legacy::class.java)
    }

    @Test
    fun `a throwing error presenter falls back to the dialog`() {
        val model = create(errorPresenter = { _, _, _ -> error("Simulated.") })
        val expectedError = PurchasesError(PurchasesErrorCode.ProductNotAvailableForPurchaseError)

        failPurchase(model, expectedError)

        assertThat(model.actionError.value).isEqualTo(expectedError)
        assertThat(dismissInvoked).isFalse
    }

    @Test
    fun `a loading error is handed to the error presenter as an error before the flow`() {
        coEvery { purchases.awaitOfferings() } throws PurchasesException(PurchasesError(PurchasesErrorCode.NetworkError))
        val presenter = RecordingErrorPresenter()

        val model = create(errorPresenter = presenter)

        assertThat(model.state.value).isInstanceOf(PaywallState.Error::class.java)
        assertThat(presenter.errors.single().code).isEqualTo(PurchasesErrorCode.NetworkError)
        assertThat(presenter.kinds).containsExactly(CheckpointFailureKind.FLOW_COULD_NOT_BE_SHOWN)
        assertThat(dismissInvoked).isFalse
    }

    @Test
    fun `completing after a loading error closes the paywall with the error`() {
        coEvery { purchases.awaitOfferings() } throws PurchasesException(PurchasesError(PurchasesErrorCode.NetworkError))
        val presenter = RecordingErrorPresenter()
        val dismissals = mutableListOf<Pair<PaywallResult?, PaywallDismissReason>>()
        create(
            errorPresenter = presenter,
            dismissRequestWithExitOffering = { _, result, reason -> dismissals += result to reason },
        )

        presenter.complete()

        val (result, reason) = dismissals.single()
        assertThat((result as PaywallResult.Error).error.code).isEqualTo(PurchasesErrorCode.NetworkError)
        assertThat(reason).isEqualTo(PaywallDismissReason.CLOSE)
    }

    @Test
    fun `only the error presenter's first completion counts`() {
        coEvery { purchases.awaitOfferings() } throws PurchasesException(PurchasesError(PurchasesErrorCode.NetworkError))
        val presenter = RecordingErrorPresenter()
        var dismissals = 0
        create(errorPresenter = presenter, dismissRequest = { dismissals++ })

        presenter.complete()
        presenter.complete()

        assertThat(dismissals).isEqualTo(1)
    }

    @Test
    fun `an error presenter completion after the paywall closed some other way is ignored`() {
        coEvery { purchases.awaitOfferings() } throws PurchasesException(PurchasesError(PurchasesErrorCode.NetworkError))
        val presenter = RecordingErrorPresenter()
        var dismissals = 0
        val model = create(errorPresenter = presenter, dismissRequest = { dismissals++ })
        model.closePaywall()
        assertThat(dismissals).isEqualTo(1)

        presenter.complete()

        assertThat(dismissals).isEqualTo(1)
    }

    @Test
    fun `an error presenter completion is ignored once the paywall recovered from the error`() {
        coEvery { purchases.awaitOfferings() } throws PurchasesException(PurchasesError(PurchasesErrorCode.NetworkError))
        val presenter = RecordingErrorPresenter()
        val model = create(errorPresenter = presenter)
        assertThat(model.state.value).isInstanceOf(PaywallState.Error::class.java)
        coEvery { purchases.awaitOfferings() } returns offerings
        model.updateOptions(
            PaywallOptions.Builder(dismissRequest = { dismissInvoked = true })
                .setListener(listener)
                .setMode(PaywallMode.FOOTER)
                .setErrorPresenter(presenter)
                .build(),
        )
        assertThat(model.state.value).isInstanceOf(PaywallState.Loaded::class.java)

        presenter.complete()

        assertThat(dismissInvoked).isFalse
        assertThat(model.state.value).isInstanceOf(PaywallState.Loaded::class.java)
    }

    @Test
    fun `a throwing error presenter closes a paywall that failed to load`() {
        coEvery { purchases.awaitOfferings() } throws PurchasesException(PurchasesError(PurchasesErrorCode.NetworkError))
        val dismissals = mutableListOf<Pair<PaywallResult?, PaywallDismissReason>>()

        create(
            errorPresenter = { _, _, _ -> error("Simulated.") },
            dismissRequestWithExitOffering = { _, result, reason -> dismissals += result to reason },
        )

        val (result, reason) = dismissals.single()
        assertThat(result).isInstanceOf(PaywallResult.Error::class.java)
        assertThat(reason).isEqualTo(PaywallDismissReason.CLOSE)
    }

    @Test
    fun `a completion made before the error presenter throws is dropped and the dialog takes over`() {
        var dismissals = 0
        val model = create(
            errorPresenter = { _, _, completion ->
                completion.complete()
                error("Simulated.")
            },
            dismissRequest = { dismissals++ },
        )
        val expectedError = PurchasesError(PurchasesErrorCode.ProductNotAvailableForPurchaseError)

        failPurchase(model, expectedError)

        assertThat(dismissals).isEqualTo(0)
        assertThat(model.actionError.value).isEqualTo(expectedError)
    }

    @Test
    fun `an error presenter completion from a previous presentation is ignored`() {
        coEvery { purchases.awaitOfferings() } throws PurchasesException(PurchasesError(PurchasesErrorCode.NetworkError))
        val presenter = RecordingErrorPresenter()
        var dismissals = 0
        val model = create(errorPresenter = presenter, dismissRequest = { dismissals++ })
        model.closePaywall()
        coEvery { purchases.awaitOfferings() } returns offerings
        model.onPaywallPresented()
        assertThat(dismissals).isEqualTo(1)
        assertThat(model.state.value).isInstanceOf(PaywallState.Loaded::class.java)

        presenter.complete()

        assertThat(dismissals).isEqualTo(1)
        assertThat(model.state.value).isInstanceOf(PaywallState.Loaded::class.java)
    }

    @Test
    fun `an error presenter completion for an error that a newer error replaced is ignored`() {
        coEvery { purchases.awaitOfferings() } throws PurchasesException(PurchasesError(PurchasesErrorCode.NetworkError))
        val presenter = RecordingErrorPresenter()
        var dismissals = 0
        val model = create(errorPresenter = presenter, dismissRequest = { dismissals++ })
        coEvery { purchases.awaitOfferings() } throws PurchasesException(PurchasesError(PurchasesErrorCode.StoreProblemError))
        model.updateOptions(
            PaywallOptions.Builder(dismissRequest = { dismissals++ })
                .setListener(listener)
                .setMode(PaywallMode.FOOTER)
                .setErrorPresenter(presenter)
                .build(),
        )
        assertThat(presenter.errors.map { it.code })
            .containsExactly(PurchasesErrorCode.NetworkError, PurchasesErrorCode.StoreProblemError)

        presenter.complete(index = 0)
        assertThat(dismissals).isEqualTo(0)

        presenter.complete(index = 1)
        assertThat(dismissals).isEqualTo(1)
    }

    @Test
    fun `a cancellation reported as an error by the app's purchase logic is tracked but not shown`() = runTest {
        every { purchases.purchasesAreCompletedBy } returns PurchasesAreCompletedBy.MY_APP
        val customPurchaseCalled = MutableStateFlow(false)
        val model = create(
            customPurchaseLogic = TestAppPurchaseLogicWithCallbacks(
                customPurchaseCalled,
                null,
                PurchaseLogicResult.Error(PurchasesError(PurchasesErrorCode.PurchaseCancelledError)),
                null,
            ),
        )
        model.trackPaywallImpressionIfNeeded()

        model.purchaseSelectedPackage(activity)
        customPurchaseCalled.first { it }

        assertThat(model.actionError.value).isNull()
        assertThat(dismissInvoked).isFalse
        verifyEventTracked(PaywallEventType.PURCHASE_ERROR, 1)
    }

    private class RecordingErrorPresenter : PaywallErrorPresenter {
        val errors = mutableListOf<PurchasesError>()
        val kinds = mutableListOf<CheckpointFailureKind>()
        private val completions = mutableListOf<ErrorPresenter.Completion>()

        override fun present(
            error: PurchasesError,
            kind: CheckpointFailureKind,
            completion: ErrorPresenter.Completion,
        ) {
            errors += error
            kinds += kind
            completions += completion
        }

        fun complete(index: Int = completions.lastIndex) = completions[index].complete()
    }

    private fun failPurchase(
        model: PaywallViewModelImpl,
        error: PurchasesError = PurchasesError(PurchasesErrorCode.ProductNotAvailableForPurchaseError),
    ) {
        coEvery { purchases.awaitPurchase(any()) } throws PurchasesException(error)
        model.purchaseSelectedPackage(activity)
    }

    /** A loaded components paywall with the monthly package selected. */
    private fun createComponentsModel(): PaywallViewModelImpl {
        val offeringId = "offering-id"
        val offering = Offering(
            identifier = offeringId,
            serverDescription = "description",
            metadata = emptyMap(),
            availablePackages = listOf(
                TestData.Packages.monthly.copy(offeringId),
                TestData.Packages.annual.copy(offeringId),
            ),
            paywallComponents = Offering.PaywallComponents(UiConfig(), emptyPaywallComponentsData),
        )
        return create(offering = offering).apply {
            (state.value as PaywallState.Loaded.Components).update(TestData.Packages.monthly.identifier)
            trackPaywallImpressionIfNeeded()
        }
    }

    private fun create(
        offering: Offering? = null,
        customPurchaseLogic: PaywallPurchaseLogic? = null,
        mode: PaywallMode = PaywallMode.default,
        dismissRequestWithExitOffering: ((Offering?, PaywallResult?, PaywallDismissReason) -> Unit)? = null,
        dismissRequest: () -> Unit = { dismissInvoked = true },
        errorPresenter: PaywallErrorPresenter? = null,
        checkpointPurchases: Purchases? = null,
        outcomeObserver: ExitOfferOutcomeObserver? = null,
        shouldDisplayBlock: ((CustomerInfo) -> Boolean)? = null,
    ): PaywallViewModelImpl {
        val builder = PaywallOptions.Builder(dismissRequest = dismissRequest)
            .apply { exitOfferOutcomeObserver = outcomeObserver }
            .setListener(listener)
            .setOffering(offering)
            .setPurchaseLogic(customPurchaseLogic)
            .setMode(mode)
            .setErrorPresenter(errorPresenter)
        dismissRequestWithExitOffering?.let {
            builder.setDismissRequestWithExitOffering(it)
        }
        return PaywallViewModelImpl(
            MockResourceProvider(),
            purchases,
            builder.build(),
            TestData.Constants.currentColorScheme,
            isDarkMode = false,
            shouldDisplayBlock = shouldDisplayBlock,
            checkpointPurchases = checkpointPurchases,
        )
    }

    private fun verifyPaywall(
        state: PaywallState.Loaded.Legacy,
        expectedPaywall: PaywallData,
    ) {
        assertThat(state.selectedPackage.value.rcPackage.identifier)
            .isEqualTo(expectedPaywall.config.defaultPackage)
        assertThat(state.templateConfiguration.template.id).isEqualTo(expectedPaywall.templateName)
        assertThat(state.templateConfiguration.mode).isEqualTo(PaywallMode.FULL_SCREEN)
        assertThat(state.templateConfiguration.packages.all).hasSameSizeAs(expectedPaywall.config.packageIds)
    }

    private fun verifyEventTracked(
        eventType: PaywallEventType,
        times: Int,
        offeringIdentifier: String = defaultOffering.identifier,
        paywallRevision: Int = defaultOffering.paywall!!.revision,
    ) {
        verify(exactly = times) {
            purchases.track(
                withArg { event ->
                    val paywallEvent = event as? PaywallEvent
                        ?: error("Expected PaywallEvent but got ${event::class.simpleName}")

                    assertThat(paywallEvent.data.presentedOfferingContext).isEqualTo(
                        PresentedOfferingContext(offeringIdentifier)
                    )
                    assertThat(paywallEvent.data.paywallRevision).isEqualTo(paywallRevision)
                    assertThat(paywallEvent.data.displayMode).isEqualTo("full_screen")
                    assertThat(paywallEvent.data.darkMode).isFalse
                    assertThat(paywallEvent.type).isEqualTo(eventType)
                },
            )
        }
    }

    private fun verifyNoEventsOfTypeTracked(eventType: PaywallEventType) {
        verify(exactly = 0) {
            purchases.track(
                withArg { event ->
                    val paywallEvent = event as? PaywallEvent
                        ?: error("Expected PaywallEvent but got ${event::class.simpleName}")
                    assertThat(paywallEvent.type).isEqualTo(eventType)
                },
            )
        }
    }

    private fun delayFetchingOfferings() {
        coEvery { purchases.awaitOfferings() } coAnswers {
            // Delay response to verify initial state
            delay(100)
            offerings
        }
    }

    @Suppress("DEPRECATION")
    private class TestAppPurchaseLogicWithCallbacksDeprecated(
        private val customPurchaseCalled: MutableStateFlow<Boolean>? = null,
        private val customRestoreCalled: MutableStateFlow<Boolean>? = null,
        private val purchaseResult: PurchaseLogicResult? = null,
        private val restoreResult: PurchaseLogicResult? = null,
    ) : PurchaseLogicWithCallback() {

        override fun performPurchaseWithCompletion(
            activity: Activity,
            rcPackage: Package,
            completion: (PurchaseLogicResult) -> Unit,
        ) {
            val purchaseFlow = customPurchaseCalled
                ?: throw IllegalArgumentException("customPurchaseCalled cannot be null")
            val result = purchaseResult
                ?: throw IllegalArgumentException("purchaseResult cannot be null")

            purchaseFlow.value = true
            completion(result)
        }

        override fun performRestoreWithCompletion(
            customerInfo: CustomerInfo,
            completion: (PurchaseLogicResult) -> Unit,
        ) {
            val restoreFlow = customRestoreCalled
                ?: throw IllegalArgumentException("customRestoreCalled cannot be null")
            val result = restoreResult
                ?: throw IllegalArgumentException("restoreResult cannot be null")

            restoreFlow.value = true

            completion(result)
        }
    }

    @Suppress("DEPRECATION")
    private class TestAppPurchaseLogicWithSuspendDeprecated(
        private val customPurchaseCalled: MutableStateFlow<Boolean>? = null,
        private val customRestoreCalled: MutableStateFlow<Boolean>? = null,
        private val purchaseResult: PurchaseLogicResult? = null,
        private val restoreResult: PurchaseLogicResult? = null,
    ) : PurchaseLogic {

        override suspend fun performPurchase(activity: Activity, rcPackage: Package): PurchaseLogicResult {
            val purchaseFlow = customPurchaseCalled
                ?: throw IllegalArgumentException("customPurchaseCalled cannot be null")
            val result = purchaseResult
                ?: throw IllegalArgumentException("purchaseResult cannot be null")

            purchaseFlow.value = true
            return result
        }

        override suspend fun performRestore(customerInfo: CustomerInfo): PurchaseLogicResult {
            val restoreFlow = customRestoreCalled
                ?: throw IllegalArgumentException("customRestoreCalled cannot be null")
            val result = restoreResult
                ?: throw IllegalArgumentException("restoreResult cannot be null")

            restoreFlow.value = true
            return result
        }
    }

    private class TestAppPurchaseLogicWithCallbacks(
        private val customPurchaseCalled: MutableStateFlow<Boolean>? = null,
        private val customRestoreCalled: MutableStateFlow<Boolean>? = null,
        private val purchaseResult: PurchaseLogicResult? = null,
        private val restoreResult: PurchaseLogicResult? = null,
    ) : PaywallPurchaseLogicWithCallback() {
        var receivedContext: PaywallPurchaseLogicParams? = null
            private set

        override fun performPurchaseWithCompletion(
            activity: Activity,
            params: PaywallPurchaseLogicParams,
            completion: (PurchaseLogicResult) -> Unit,
        ) {
            val purchaseFlow = customPurchaseCalled
                ?: throw IllegalArgumentException("customPurchaseCalled cannot be null")
            val result = purchaseResult
                ?: throw IllegalArgumentException("purchaseResult cannot be null")

            receivedContext = params
            purchaseFlow.value = true
            completion(result)
        }

        override fun performRestoreWithCompletion(
            customerInfo: CustomerInfo,
            completion: (PurchaseLogicResult) -> Unit,
        ) {
            val restoreFlow = customRestoreCalled
                ?: throw IllegalArgumentException("customRestoreCalled cannot be null")
            val result = restoreResult
                ?: throw IllegalArgumentException("restoreResult cannot be null")

            restoreFlow.value = true
            completion(result)
        }
    }

    private class TestAppPurchaseLogicWithSuspend(
        private val customPurchaseCalled: MutableStateFlow<Boolean>? = null,
        private val customRestoreCalled: MutableStateFlow<Boolean>? = null,
        private val purchaseResult: PurchaseLogicResult? = null,
        private val restoreResult: PurchaseLogicResult? = null,
    ) : PaywallPurchaseLogic {
        var receivedContext: PaywallPurchaseLogicParams? = null
            private set

        override suspend fun performPurchase(
            activity: Activity,
            params: PaywallPurchaseLogicParams,
        ): PurchaseLogicResult {
            val purchaseFlow = customPurchaseCalled
                ?: throw IllegalArgumentException("customPurchaseCalled cannot be null")
            val result = purchaseResult
                ?: throw IllegalArgumentException("purchaseResult cannot be null")

            receivedContext = params
            purchaseFlow.value = true
            return result
        }

        override suspend fun performRestore(customerInfo: CustomerInfo): PurchaseLogicResult {
            val restoreFlow = customRestoreCalled
                ?: throw IllegalArgumentException("customRestoreCalled cannot be null")
            val result = restoreResult
                ?: throw IllegalArgumentException("restoreResult cannot be null")

            restoreFlow.value = true
            return result
        }
    }
}
