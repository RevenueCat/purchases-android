package com.revenuecat.purchases.google

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.os.Handler
import android.os.IBinder
import android.view.View
import android.view.Window
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.android.billingclient.api.BillingClient
import com.android.billingclient.api.BillingClientStateListener
import com.android.billingclient.api.BillingConfigResponseListener
import com.android.billingclient.api.BillingFlowParams
import com.android.billingclient.api.BillingFlowParams.ProductDetailsParams
import com.android.billingclient.api.BillingResult
import com.android.billingclient.api.ConsumeParams
import com.android.billingclient.api.ConsumeResponseListener
import com.android.billingclient.api.InAppMessageResponseListener
import com.android.billingclient.api.InAppMessageResult
import com.android.billingclient.api.InAppMessageResult.InAppMessageResponseCode
import com.android.billingclient.api.PendingPurchasesParams
import com.android.billingclient.api.ProductDetails
import com.android.billingclient.api.PurchasesResponseListener
import com.android.billingclient.api.PurchasesUpdatedListener
import com.android.billingclient.api.QueryPurchasesParams
import com.revenuecat.purchases.ExperimentalPreviewRevenueCatPurchasesAPI
import com.revenuecat.purchases.PostReceiptInitiationSource
import com.revenuecat.purchases.PresentedOfferingContext
import com.revenuecat.purchases.ProductType
import com.revenuecat.purchases.PurchasesError
import com.revenuecat.purchases.PurchasesErrorCode
import com.revenuecat.purchases.PurchasesState
import com.revenuecat.purchases.PurchasesStateCache
import com.revenuecat.purchases.assertDebugLog
import com.revenuecat.purchases.assertErrorLog
import com.revenuecat.purchases.assertVerboseLog
import com.revenuecat.purchases.common.BillingAbstract
import com.revenuecat.purchases.common.DateProvider
import com.revenuecat.purchases.common.ReplaceProductInfo
import com.revenuecat.purchases.common.caching.DeviceCache
import com.revenuecat.purchases.common.diagnostics.DiagnosticsTracker
import com.revenuecat.purchases.common.firstProductId
import com.revenuecat.purchases.common.sha256
import com.revenuecat.purchases.models.GooglePurchasingData
import com.revenuecat.purchases.models.GoogleReplacementMode
import com.revenuecat.purchases.models.InAppMessageType
import com.revenuecat.purchases.models.InstallmentsInfo
import com.revenuecat.purchases.models.Period
import com.revenuecat.purchases.models.Price
import com.revenuecat.purchases.models.PricingPhase
import com.revenuecat.purchases.models.PurchasingData
import com.revenuecat.purchases.models.RecurrenceMode
import com.revenuecat.purchases.models.StoreProduct
import com.revenuecat.purchases.models.StoreReplacementMode
import com.revenuecat.purchases.models.StoreTransaction
import com.revenuecat.purchases.models.SubscriptionOption
import com.revenuecat.purchases.models.SubscriptionOptions
import com.revenuecat.purchases.models.toPlayBillingClientMode
import com.revenuecat.purchases.strings.BillingStrings
import com.revenuecat.purchases.strings.PurchaseStrings
import com.revenuecat.purchases.utils.createMockProductDetailsNoOffers
import com.revenuecat.purchases.utils.mockInstallmentPlandetails
import com.revenuecat.purchases.utils.mockOneTimePurchaseOfferDetails
import com.revenuecat.purchases.utils.mockProductDetails
import com.revenuecat.purchases.utils.mockQueryPurchases
import com.revenuecat.purchases.utils.mockQueryPurchasesAsync
import com.revenuecat.purchases.utils.mockSubscriptionOfferDetails
import com.revenuecat.purchases.utils.stubGooglePurchase
import com.revenuecat.purchases.utils.verifyQueryPurchasesCalledWithType
import io.mockk.Runs
import io.mockk.clearAllMocks
import io.mockk.clearStaticMockk
import io.mockk.confirmVerified
import io.mockk.every
import io.mockk.excludeRecords
import io.mockk.just
import io.mockk.mockk
import io.mockk.mockkStatic
import io.mockk.runs
import io.mockk.slot
import io.mockk.verify
import kotlin.time.Duration
import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.api.Assertions.fail
import org.junit.After
import org.junit.Assert.assertThrows
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import java.util.Date
import java.util.Locale
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import kotlin.concurrent.thread

@RunWith(AndroidJUnit4::class)
@Config(manifest = Config.NONE)
class BillingWrapperTest {

    internal companion object {
        const val timestamp0 = 1676379370000 // Tuesday, February 14, 2023 12:56:10.000 PM GMT
        const val timestamp123 = 1676379370123 // Tuesday, February 14, 2023 12:56:10.123 PM GMT
        private const val THREAD_JOIN_TIMEOUT_MS = 5_000L
    }

    private var onConnectedCount: Int = 0
    private var mockClientFactory: BillingWrapper.ClientFactory = mockk()
    private var mockClient: BillingClient = mockk()
    private var purchasesUpdatedListener: PurchasesUpdatedListener? = null
    private var billingClientStateListener: BillingClientStateListener? = null
    private var handler: Handler = mockk()
    private val pendingRequestTimeouts = mutableListOf<Runnable>()
    private var mockDeviceCache: DeviceCache = mockk()
    private var mockDiagnosticsTracker: DiagnosticsTracker = mockk(relaxUnitFun = true)
    private var mockDateProvider: DateProvider = mockk()
    private var connectionClockMillis = 0L

    private var mockPurchasesListener: BillingAbstract.PurchasesUpdatedListener = mockk()

    private lateinit var wrapper: BillingWrapper

    private lateinit var mockDetailsList: List<ProductDetails>

    private var storeProducts: List<StoreProduct>? = null

    private val billingClientOKResult = BillingClient.BillingResponseCode.OK.buildResult()
    private val appUserId = "jerry"
    private var mockActivity = mockk<Activity>()

    private val subsGoogleProductType = ProductType.SUBS.toGoogleProductType()!!
    private val inAppGoogleProductType = ProductType.INAPP.toGoogleProductType()!!
    private val purchasesStateProvider = PurchasesStateCache(PurchasesState())

    @Before
    fun setup() {
        connectionClockMillis = 0L
        storeProducts = null
        purchasesUpdatedListener = null
        billingClientStateListener = null

        mockRunnables()
        mockDiagnosticsTracker()
        every { mockDateProvider.now } returns Date(1676379370000) // Tuesday, February 14, 2023 12:56:10 PM GMT

        val listenerSlot = slot<PurchasesUpdatedListener>()
        every {
            mockClientFactory.buildClient(capture(listenerSlot))
        } answers {
            purchasesUpdatedListener = listenerSlot.captured
            mockClient
        }

        val billingClientStateListenerSlot = slot<BillingClientStateListener>()
        every {
            mockClient.startConnection(capture(billingClientStateListenerSlot))
        } answers {
            billingClientStateListener = billingClientStateListenerSlot.captured
        }

        every {
            mockClient.endConnection()
        } just runs

        mockConsumeAsync(billingClientOKResult)

        every {
            mockClient.queryPurchasesAsync(any<QueryPurchasesParams>(), any())
        } answers {
            secondArg<PurchasesResponseListener>().onQueryPurchasesResponse(billingClientOKResult, emptyList())
        }

        // Auto-reconnection clients report ready even when the service is disconnected.
        every { mockClient.isReady } returns true
        every {
            mockClient.connectionState
        } returns BillingClient.ConnectionState.DISCONNECTED andThen BillingClient.ConnectionState.CONNECTED

        val featureSlot = slot<String>()
        every {
            mockClient.isFeatureSupported(capture(featureSlot))
        } returns billingClientOKResult

        mockDetailsList = listOf(mockProductDetails())

        wrapper = BillingWrapper(
            clientFactory = mockClientFactory,
            mainHandler = handler,
            backgroundHandler = handler,
            deviceCache = mockDeviceCache,
            diagnosticsTrackerIfEnabled = mockDiagnosticsTracker,
            purchasesStateProvider = purchasesStateProvider,
            dateProvider = mockDateProvider,
            elapsedRealtime = { connectionClockMillis },
        )
        wrapper.purchasesUpdatedListener = mockPurchasesListener
        wrapper.startConnection()
        onConnectedCount = 0
        wrapper.stateListener = object : BillingAbstract.StateListener {
            override fun onConnected() {
                onConnectedCount++
            }
        }

        every {
            mockActivity.intent
        } returns Intent()
    }

    @After
    fun tearDown() {
        try {
            confirmVerified(mockDiagnosticsTracker)
        } finally {
            clearAllMocks()
        }
    }

    private fun mockAttachedActivity(): Activity {
        val activity = mockk<Activity>()
        val window = mockk<Window>()
        val decorView = mockk<View>()
        every { activity.isFinishing } returns false
        every { activity.isDestroyed } returns false
        every { activity.window } returns window
        every { window.peekDecorView() } returns decorView
        every { decorView.windowToken } returns mockk<IBinder>()
        return activity
    }

    @Test
    fun canBeCreated() {
        assertThat(wrapper).`as`("Wrapper is not null").isNotNull
        verifyStartConnectionTracked()
    }

    @Test
    fun callsBuildOnTheFactory() {
        verify {
            mockClientFactory.buildClient(purchasesUpdatedListener!!)
        }
        verifyStartConnectionTracked()
    }

    @Test
    fun connectsToPlayBilling() {
        verify {
            mockClient.startConnection(billingClientStateListener!!)
        }
        verifyStartConnectionTracked()
    }

    @Test
    fun `startConnection schedules the connection on the background handler, not the main handler`() {
        val mockMainHandler = mockk<Handler>()
        val mockBackgroundHandler = mockk<Handler>()
        every { mockMainHandler.postDelayed(any(), any()) } returns true
        every { mockMainHandler.post(any()) } returns true
        every { mockBackgroundHandler.postDelayed(any(), any()) } returns true
        every { mockBackgroundHandler.post(any()) } returns true

        val routedWrapper = BillingWrapper(
            mockClientFactory,
            mockMainHandler,
            mockBackgroundHandler,
            mockDeviceCache,
            mockDiagnosticsTracker,
            purchasesStateProvider,
            dateProvider = mockDateProvider,
        )
        routedWrapper.purchasesUpdatedListener = mockPurchasesListener

        routedWrapper.startConnection()

        verify(exactly = 1) { mockBackgroundHandler.postDelayed(any(), 0L) }
        verify(exactly = 0) { mockMainHandler.postDelayed(any(), any<Long>()) }
        verify(exactly = 0) { mockMainHandler.post(any()) }
        verifyStartConnectionTracked()
    }

    @Test
    fun `endConnection posts cleanup on the background handler, not the main handler`() {
        val mockMainHandler = mockk<Handler>()
        val mockBackgroundHandler = mockk<Handler>()
        every { mockMainHandler.postDelayed(any(), any()) } returns true
        every { mockMainHandler.post(any()) } returns true
        every { mockBackgroundHandler.postDelayed(any(), any()) } returns true
        every { mockBackgroundHandler.post(any()) } returns true

        val routedWrapper = BillingWrapper(
            mockClientFactory,
            mockMainHandler,
            mockBackgroundHandler,
            mockDeviceCache,
            mockDiagnosticsTracker,
            purchasesStateProvider,
            dateProvider = mockDateProvider,
        )
        routedWrapper.purchasesUpdatedListener = mockPurchasesListener

        routedWrapper.close()

        verify(exactly = 1) { mockBackgroundHandler.post(any()) }
        verify(exactly = 0) { mockMainHandler.post(any()) }
        verifyStartConnectionTracked()
    }

    @Test
    fun `close quits the background HandlerThread owned by BillingWrapper`() {
        val selfOwnedWrapper = BillingWrapper(
            clientFactory = mockClientFactory,
            mainHandler = handler,
            // backgroundHandler omitted -> BillingWrapper creates and owns a HandlerThread
            deviceCache = mockDeviceCache,
            diagnosticsTrackerIfEnabled = mockDiagnosticsTracker,
            purchasesStateProvider = purchasesStateProvider,
            dateProvider = mockDateProvider
        )
        selfOwnedWrapper.purchasesUpdatedListener = mockPurchasesListener

        val ownedThread = selfOwnedWrapper.ownedBackgroundThread
        assertThat(ownedThread).`as`("BillingWrapper should own a HandlerThread when none is injected").isNotNull
        assertThat(ownedThread!!.name).isEqualTo("revenuecat-billing")
        assertThat(ownedThread.isAlive).isTrue

        selfOwnedWrapper.close()
        ownedThread.join(THREAD_JOIN_TIMEOUT_MS)

        assertThat(ownedThread.isAlive).isFalse
        verifyStartConnectionTracked()
    }

    @Test
    fun `performStartConnection releases the wrapper monitor before calling BillingClient startConnection`() {
        var heldLockDuringStartConnection = true
        every { mockClient.startConnection(any()) } answers {
            heldLockDuringStartConnection = Thread.holdsLock(wrapper)
        }
        every { mockClient.connectionState } returns BillingClient.ConnectionState.DISCONNECTED

        wrapper.startConnection()

        assertThat(heldLockDuringStartConnection)
            .`as`("BillingClient#startConnection must not run while we hold the wrapper monitor")
            .isFalse
        verifyStartConnectionTracked(times = 2)
    }

    @Test
    fun `if building the BillingClient throws, the exception is rethrown on the main thread`() {
        val throwingFactory = mockk<BillingWrapper.ClientFactory>()
        val buildError = RuntimeException("build failed")
        every { throwingFactory.buildClient(any()) } throws buildError

        val crashingWrapper = BillingWrapper(
            throwingFactory,
            handler,
            handler,
            mockDeviceCache,
            mockDiagnosticsTracker,
            purchasesStateProvider,
            dateProvider = mockDateProvider,
        )
        crashingWrapper.purchasesUpdatedListener = mockPurchasesListener

        val thrown = assertThrows(RuntimeException::class.java) {
            crashingWrapper.startConnection()
        }
        assertThat(thrown).isSameAs(buildError)
        verifyStartConnectionTracked()
    }

    @Test
    fun `if starting connection throws an unexpected exception, the exception is rethrown on the main thread`() {
        val connectError = IllegalArgumentException("unexpected")
        every { mockClient.connectionState } returns BillingClient.ConnectionState.DISCONNECTED
        every { mockClient.startConnection(any()) } throws connectError

        val thrown = assertThrows(IllegalArgumentException::class.java) {
            wrapper.startConnection()
        }
        assertThat(thrown).isSameAs(connectError)
        verifyStartConnectionTracked(times = 2)
    }

    @Test
    fun defersCallUntilConnected() {
        every { mockClient.connectionState } returns BillingClient.ConnectionState.DISCONNECTED

        val token = "token"
        var consumePurchaseCompleted = false
        wrapper.consumePurchase(
            token = token,
            initiationSource = PostReceiptInitiationSource.UNSYNCED_ACTIVE_PURCHASES,
        ) {
            consumePurchaseCompleted = true
        }

        assertThat(consumePurchaseCompleted).isFalse

        every { mockClient.connectionState } returns BillingClient.ConnectionState.CONNECTED

        billingClientStateListener!!.onBillingSetupFinished(billingClientOKResult)

        assertThat(consumePurchaseCompleted).isTrue
        verifyStartConnectionTracked(times = 2)
        verify(exactly = 1) { mockDiagnosticsTracker.trackGoogleBillingSetupFinished(0, "", 1, 0L) }
        verify(exactly = 1) {
            mockDiagnosticsTracker.trackGoogleConsumePurchaseRequest(
                BillingClient.BillingResponseCode.OK, "", Duration.ZERO,
            )
        }
    }

    @Test
    fun canDeferMultipleCallsUntilConnected() {
        every { mockClient.connectionState } returns BillingClient.ConnectionState.DISCONNECTED

        val token = "token"

        var consumePurchaseResponse1Called = false
        wrapper.consumePurchase(
            token = token,
            initiationSource = PostReceiptInitiationSource.UNSYNCED_ACTIVE_PURCHASES,
        ) {
            consumePurchaseResponse1Called = true
        }

        var consumePurchaseResponse2Called = false
        wrapper.consumePurchase(
            token = token,
            initiationSource = PostReceiptInitiationSource.UNSYNCED_ACTIVE_PURCHASES,
        ) {
            consumePurchaseResponse2Called = true
        }
        assertThat(consumePurchaseResponse1Called).isFalse
        assertThat(consumePurchaseResponse2Called).isFalse

        every { mockClient.connectionState } returns BillingClient.ConnectionState.CONNECTED

        billingClientStateListener!!.onBillingSetupFinished(billingClientOKResult)

        assertThat(consumePurchaseResponse1Called).isTrue
        assertThat(consumePurchaseResponse2Called).isTrue
        verifyStartConnectionTracked(times = 3)
        verify(exactly = 1) { mockDiagnosticsTracker.trackGoogleBillingSetupFinished(0, "", 2, 0L) }
        verify(exactly = 2) {
            mockDiagnosticsTracker.trackGoogleConsumePurchaseRequest(
                BillingClient.BillingResponseCode.OK, "", Duration.ZERO,
            )
        }
    }

    @Test
    fun makingARequestTriggersAConnectionAttempt() {
        every { mockClient.connectionState } returns BillingClient.ConnectionState.DISCONNECTED

        val token = "token"
        wrapper.consumePurchase(
            token = token,
            initiationSource = PostReceiptInitiationSource.UNSYNCED_ACTIVE_PURCHASES,
        ) {  }

        verify(exactly = 2) {
            mockClient.startConnection(any())
        }
        verifyStartConnectionTracked(times = 2)
    }

    @Test
    fun `product details returns an error if billing disconnects after scheduling`() {
        val requests = captureScheduledBillingRequests()
        val errors = mutableListOf<PurchasesError>()
        wrapper.queryProductDetailsAsync(
            ProductType.SUBS,
            setOf("product_a"),
            { fail("shouldn't receive products") },
            { errors.add(it) },
        )

        every { mockClient.connectionState } returns BillingClient.ConnectionState.DISCONNECTED
        requests.single().run()

        assertThat(errors.map { it.code }).containsExactly(PurchasesErrorCode.StoreProblemError)
        verify(exactly = 0) { mockClient.queryProductDetailsAsync(any(), any()) }
        verifyStartConnectionTracked()
    }

    @Test
    fun `product details returns an error if billing client is cleared after scheduling`() {
        val requests = captureScheduledBillingRequests()
        val errors = mutableListOf<PurchasesError>()
        wrapper.queryProductDetailsAsync(
            ProductType.SUBS,
            setOf("product_a"),
            { fail("shouldn't receive products") },
            { errors.add(it) },
        )

        wrapper.billingClient = null
        requests.single().run()

        assertThat(errors.map { it.code }).containsExactly(PurchasesErrorCode.StoreProblemError)
        verifyStartConnectionTracked()
    }

    @Test
    fun `query purchases returns an error if billing disconnects before the initial request executes`() {
        assertQueryPurchasesDisconnectedAfterScheduling(requestIndex = 0)
        verifyConnectionTracked()
    }

    @Test
    fun `query purchases returns an error if billing disconnects before subscriptions are queried`() {
        assertQueryPurchasesDisconnectedAfterScheduling(requestIndex = 1)
        verifyConnectionTracked()
    }

    @Test
    fun `query purchases returns an error if billing disconnects before inapps are queried`() {
        assertQueryPurchasesDisconnectedAfterScheduling(requestIndex = 2)
        verifyConnectionTracked()
        verify(exactly = 1) {
            mockDiagnosticsTracker.trackGoogleQueryPurchasesRequest("subs", 0, "", Duration.ZERO, listOf())
        }
    }

    @Test
    fun `purchase history returns an error if billing disconnects after scheduling`() {
        val requests = captureScheduledBillingRequests()
        val errors = mutableListOf<PurchasesError>()
        wrapper.queryPurchaseHistoryAsync(
            BillingClient.ProductType.SUBS,
            { fail("shouldn't receive purchases") },
            { errors.add(it) },
        )

        every { mockClient.connectionState } returns BillingClient.ConnectionState.DISCONNECTED
        requests.single().run()

        assertThat(errors.map { it.code }).containsExactly(PurchasesErrorCode.StoreProblemError)
        verifyStartConnectionTracked()
    }

    @Test
    fun `storefront returns an error if billing disconnects after scheduling`() {
        every { mockDeviceCache.getStorefront() } returns null
        every { mockDeviceCache.markInitialStorefrontLoadTracked() } returns true
        val requests = captureScheduledBillingRequests()
        val errors = mutableListOf<PurchasesError>()
        // Not ready when the storefront request starts, so it goes through the queue instead of running directly.
        every { mockClient.connectionState } returns BillingClient.ConnectionState.DISCONNECTED andThen
            BillingClient.ConnectionState.CONNECTED
        wrapper.getStorefront(
            { fail("shouldn't receive storefront") },
            { errors.add(it) },
        )

        every { mockClient.connectionState } returns BillingClient.ConnectionState.DISCONNECTED
        requests.single().run()

        assertThat(errors.map { it.code }).containsExactly(PurchasesErrorCode.StoreProblemError)
        verify(exactly = 1) { mockDiagnosticsTracker.trackGoogleInitialStorefrontLoad(successful = false, any()) }
        verifyStartConnectionTracked()
    }

    @Test
    fun `storefront does not read the storefront cache when diagnostics are disabled`() {
        val wrapperWithoutDiagnostics = BillingWrapper(
            mockClientFactory,
            handler,
            handler,
            mockDeviceCache,
            diagnosticsTrackerIfEnabled = null,
            purchasesStateProvider,
            dateProvider = mockDateProvider,
        )

        // The cache read happens synchronously, before the billing request is queued.
        wrapperWithoutDiagnostics.getStorefront(onSuccess = { }, onError = { })

        verify(exactly = 0) { mockDeviceCache.getStorefront() }
        verify(exactly = 0) { mockDeviceCache.markInitialStorefrontLoadTracked() }
        verifyStartConnectionTracked()
    }

    @Test
    fun `terminal billing setup failures track an unsuccessful initial storefront load`() {
        every { mockDeviceCache.getStorefront() } returns null
        every { mockDeviceCache.markInitialStorefrontLoadTracked() } returns true

        billingClientStateListener!!.onBillingSetupFinished(
            BillingClient.BillingResponseCode.BILLING_UNAVAILABLE.buildResult(),
        )

        verify(exactly = 1) { mockDiagnosticsTracker.trackGoogleInitialStorefrontLoad(successful = false, any()) }
        verifyStartConnectionTracked()
        verify(exactly = 1) { mockDiagnosticsTracker.trackGoogleBillingSetupFinished(3, "", 0, 0L) }
    }

    @Test
    fun `successful billing setup notifies connection ready without waiting for the main thread`() {
        val events = mutableListOf<String>()
        wrapper.stateListener = object : BillingAbstract.StateListener {
            override fun onConnectionReady() {
                events.add("ready")
            }

            override fun onConnected() {
                events.add("connected")
            }
        }
        every { handler.post(any()) } returns true

        billingClientStateListener!!.onBillingSetupFinished(billingClientOKResult)

        assertThat(events).containsExactly("ready")
        verifyConnectionTracked()
    }

    @Test
    fun `failed billing setup does not notify connection ready`() {
        var connectionReadyCalled = false
        wrapper.stateListener = object : BillingAbstract.StateListener {
            override fun onConnectionReady() {
                connectionReadyCalled = true
            }

            override fun onConnected() = Unit
        }

        billingClientStateListener!!.onBillingSetupFinished(
            BillingClient.BillingResponseCode.BILLING_UNAVAILABLE.buildResult(),
        )

        assertThat(connectionReadyCalled).isFalse
        verifyStartConnectionTracked()
        verify(exactly = 1) { mockDiagnosticsTracker.trackGoogleBillingSetupFinished(3, "", 0, 0L) }
    }

    @Test
    fun `retryable billing setup failures do not track the initial storefront load`() {
        every { mockDeviceCache.getStorefront() } returns null
        every { handler.postDelayed(any(), any()) } returns true

        billingClientStateListener!!.onBillingSetupFinished(
            BillingClient.BillingResponseCode.SERVICE_UNAVAILABLE.buildResult(),
        )

        verify(exactly = 0) { mockDiagnosticsTracker.trackGoogleInitialStorefrontLoad(any(), any()) }
        verifyStartConnectionTracked()
        verify(exactly = 1) { mockDiagnosticsTracker.trackGoogleBillingSetupFinished(2, "", 0, 0L) }
    }

    private fun captureScheduledBillingRequests(): MutableList<Runnable> {
        every { mockClient.connectionState } returns BillingClient.ConnectionState.CONNECTED
        val requests = mutableListOf<Runnable>()
        every { handler.post(capture(requests)) } returns true
        every { handler.postDelayed(capture(requests), any()) } returns true
        return requests
    }

    private fun assertQueryPurchasesDisconnectedAfterScheduling(requestIndex: Int) {
        val requests = captureScheduledBillingRequests()
        val errors = mutableListOf<PurchasesError>()
        wrapper.queryPurchases(
            appUserId,
            { fail("shouldn't receive purchases") },
            { errors.add(it) },
        )
        repeat(requestIndex) { requests[it].run() }

        every { mockClient.connectionState } returns BillingClient.ConnectionState.DISCONNECTED
        requests[requestIndex].run()

        assertThat(errors.map { it.code }).containsExactly(PurchasesErrorCode.StoreProblemError)
        mockRunnables()
        every { mockClient.connectionState } returns BillingClient.ConnectionState.CONNECTED
        wrapper.onBillingSetupFinished(billingClientOKResult)
        assertThat(errors).hasSize(1)
    }

    @Test
    fun `purchase returns an error if billing disconnects after scheduling`() {
        val requests = captureScheduledBillingRequests()
        val errors = mutableListOf<PurchasesError>()
        every { mockPurchasesListener.onPurchasesFailedToUpdate(any()) } answers {
            errors.add(firstArg())
            Unit
        }
        val purchasingData = createStoreProductWithoutOffers().subscriptionOptions!!.first().purchasingData
        wrapper.makePurchaseAsync(
            mockActivity,
            appUserId,
            purchasingData,
            mockReplaceSkuInfo(),
            PresentedOfferingContext("offering_a"),
        )

        every { mockClient.connectionState } returns BillingClient.ConnectionState.DISCONNECTED
        requests.single().run()

        assertThat(errors.map { it.code }).containsExactly(PurchasesErrorCode.StoreProblemError)
        verify(exactly = 0) { mockClient.launchBillingFlow(any(), any()) }
        verifyStartConnectionTracked()
        verify(exactly = 1) {
            mockDiagnosticsTracker.trackGooglePurchaseStarted("sample_product_id", "product_b", false, false)
        }
    }

    @Test
    fun `If starting connection throws an IllegalStateException, error is forwarded`() {
        every { mockClient.connectionState } returns BillingClient.ConnectionState.DISCONNECTED
        every {
            mockClient.startConnection(any())
        } throws IllegalStateException("Too many bind requests(999+) for service intent.")

        var error: PurchasesError? = null
        wrapper.queryPurchases(
            appUserID = "appUserID",
            onSuccess = {
                fail("should be an error")
            },
            onError = {
                error = it
            }
        )

        verify {
            mockClient.startConnection(billingClientStateListener!!)
        }
        assertThat(error).isNotNull
        assertThat(error?.code).isEqualTo(PurchasesErrorCode.StoreProblemError)
        verifyStartConnectionTracked(times = 2)
    }

    @Test
    fun `If starting connection throws a SecurityException, error is forwarded`() {
        every { mockClient.connectionState } returns BillingClient.ConnectionState.DISCONNECTED
        every {
            mockClient.startConnection(any())
        } throws SecurityException("get package info: UID XXXXXXX requires android.permission.INTERACT_ACROSS_USERS_FULL or android.permission.INTERACT_ACROSS_USERS to access user 0.")

        var error: PurchasesError? = null
        wrapper.queryPurchases(
            appUserID = "appUserID",
            onSuccess = {
                fail("should be an error")
            },
            onError = {
                error = it
            }
        )

        verify {
            mockClient.startConnection(billingClientStateListener!!)
        }
        assertThat(error).isNotNull
        assertThat(error?.code).isEqualTo(PurchasesErrorCode.StoreProblemError)
        verifyStartConnectionTracked(times = 2)
    }

    @Test
    fun `does not start another connection while billing is connecting`() {
        every { mockClient.connectionState } returns BillingClient.ConnectionState.DISCONNECTED
        every { mockClient.connectionState } returns BillingClient.ConnectionState.CONNECTING

        val errors = mutableListOf<PurchasesError>()
        wrapper.queryProductDetailsAsync(ProductType.SUBS, setOf("product_a"), {}, { errors.add(it) })
        wrapper.queryProductDetailsAsync(ProductType.SUBS, setOf("product_b"), {}, { errors.add(it) })

        // Only the initial connection from setup should have been started.
        verify(exactly = 1) { mockClient.startConnection(any()) }
        pendingRequestTimeouts.toList().forEach { it.run() }
        assertThat(errors.map { it.code }).containsExactly(
            PurchasesErrorCode.StoreProblemError,
            PurchasesErrorCode.StoreProblemError,
        )
        verifyStartConnectionTracked()
        verify(exactly = 1) {
            mockDiagnosticsTracker.trackGoogleBillingPendingRequestTimedOut(
                1, "product_details", "connecting", 0L, false, null,
            )
            mockDiagnosticsTracker.trackGoogleBillingPendingRequestTimedOut(
                0, "product_details", "connecting", 0L, false, null,
            )
        }
    }

    @Test
    fun `timed out connecting client is retired once and a later request creates a new client`() {
        every { mockClient.connectionState } returns BillingClient.ConnectionState.DISCONNECTED
        every { mockClient.connectionState } returns BillingClient.ConnectionState.CONNECTING
        val errors = mutableListOf<PurchasesError>()
        val oldListener = billingClientStateListener!!
        wrapper.queryProductDetailsAsync(ProductType.SUBS, setOf("a"), {}, { errors.add(it) })
        wrapper.queryProductDetailsAsync(ProductType.SUBS, setOf("b"), {}, { errors.add(it) })

        every { mockDateProvider.now } returns Date(1676379380000)
        connectionClockMillis = 10_000
        pendingRequestTimeouts.toList().forEach { it.run() }

        assertThat(errors).hasSize(2)
        verify(exactly = 1) { mockClient.endConnection() }
        verify(exactly = 1) { mockDiagnosticsTracker.trackGoogleBillingClientRetired(true) }
        verify(exactly = 1) { mockClientFactory.buildClient(any()) }
        assertThat(wrapper.billingClient).isNull()

        val replacement = mockk<BillingClient>(relaxed = true)
        val replacementListener = slot<BillingClientStateListener>()
        every { replacement.startConnection(capture(replacementListener)) } just Runs
        every { replacement.connectionState } returns BillingClient.ConnectionState.DISCONNECTED
        every { mockClientFactory.buildClient(any()) } returns replacement
        wrapper.queryProductDetailsAsync(ProductType.SUBS, setOf("c"), {}, { errors.add(it) })
        verify(exactly = 1) { replacement.startConnection(any()) }
        assertThat(wrapper.billingClient).isSameAs(replacement)

        oldListener.onBillingSetupFinished(BillingClient.BillingResponseCode.BILLING_UNAVAILABLE.buildResult())
        assertThat(errors).hasSize(2)
        replacementListener.captured.onBillingSetupFinished(
            BillingClient.BillingResponseCode.BILLING_UNAVAILABLE.buildResult(),
        )
        assertThat(errors).hasSize(3)
        assertThat(errors.last().code).isEqualTo(PurchasesErrorCode.PurchaseNotAllowedError)
        verifyStartConnectionTracked(times = 2)
        verify(exactly = 1) {
            mockDiagnosticsTracker.trackGoogleBillingPendingRequestTimedOut(
                1, "product_details", "connecting", 10000L, false, null,
            )
            mockDiagnosticsTracker.trackGoogleBillingPendingRequestTimedOut(
                0, "product_details", "no_client", 10000L, false, null,
            )
            mockDiagnosticsTracker.trackGoogleBillingSetupFinished(3, "", 1, 0L)
        }
    }

    @Test
    fun `setup callback posted before retirement cannot fail later requests`() {
        every { mockClient.connectionState } returns BillingClient.ConnectionState.DISCONNECTED
        every { mockClient.connectionState } returns BillingClient.ConnectionState.CONNECTING
        val errors = mutableListOf<PurchasesError>()
        wrapper.queryProductDetailsAsync(ProductType.SUBS, setOf("a"), {}, { errors.add(it) })
        val posted = slot<Runnable>()
        every { handler.post(capture(posted)) } returns true
        billingClientStateListener!!.onBillingSetupFinished(
            BillingClient.BillingResponseCode.BILLING_UNAVAILABLE.buildResult(),
        )
        val oldCallback = posted.captured
        every { handler.post(any()) } answers { firstArg<Runnable>().run(); true }
        every { mockDateProvider.now } returns Date(1676379380000)
        connectionClockMillis = 10_000
        pendingRequestTimeouts.toList().forEach { it.run() }
        oldCallback.run()
        assertThat(errors.map { it.underlyingErrorMessage })
            .containsExactly(BillingStrings.BILLING_PENDING_REQUEST_TIMED_OUT)
        verifyStartConnectionTracked()
        verify(exactly = 1) {
            mockDiagnosticsTracker.trackGoogleBillingSetupFinished(3, "", 1, 0L)
            mockDiagnosticsTracker.trackGoogleBillingPendingRequestTimedOut(
                0, "product_details", "connecting", 10000L, true, null,
            )
            mockDiagnosticsTracker.trackGoogleBillingClientRetired(true)
        }
    }

    @Test
    fun `retiring a client reports whether closing it failed`() {
        every { mockClient.connectionState } returns BillingClient.ConnectionState.DISCONNECTED
        every { mockClient.connectionState } returns BillingClient.ConnectionState.CONNECTING
        every { mockClient.endConnection() } throws IllegalStateException("close failed")
        val errors = mutableListOf<PurchasesError>()
        wrapper.queryProductDetailsAsync(ProductType.SUBS, setOf("a"), {}, { errors.add(it) })
        every { mockDateProvider.now } returns Date(1676379380000)
        connectionClockMillis = 10_000
        pendingRequestTimeouts.toList().forEach { it.run() }
        assertThat(errors).hasSize(1)
        verify(exactly = 1) { mockDiagnosticsTracker.trackGoogleBillingClientRetired(false) }
        assertThat(wrapper.billingClient).isSameAs(mockClient)
        wrapper.queryProductDetailsAsync(ProductType.SUBS, setOf("b"), {}, { errors.add(it) })
        pendingRequestTimeouts.toList().forEach { it.run() }
        verify(exactly = 1) { mockClient.endConnection() }
        verifyStartConnectionTracked()
        verify(exactly = 2) {
            mockDiagnosticsTracker.trackGoogleBillingPendingRequestTimedOut(
                0, "product_details", "connecting", 10000L, false, null,
            )
        }
    }

    @Test
    fun `timeout waits for a newer connection attempt to reach its own deadline`() {
        every { mockClient.connectionState } returns BillingClient.ConnectionState.DISCONNECTED
        every { mockClient.connectionState } returns BillingClient.ConnectionState.CONNECTING
        wrapper.queryProductDetailsAsync(ProductType.SUBS, setOf("a"), {}, {})
        every { mockDateProvider.now } returns Date(1676379379000)
        connectionClockMillis = 9_000
        every { mockClient.connectionState } returns BillingClient.ConnectionState.DISCONNECTED
        wrapper.startConnection()
        every { mockClient.connectionState } returns BillingClient.ConnectionState.CONNECTING
        every { mockDateProvider.now } returns Date(1676379380000)
        connectionClockMillis = 10_000
        val deferred = slot<Runnable>()
        every { handler.postDelayed(capture(deferred), 9000L) } returns true

        pendingRequestTimeouts.toList().forEach { it.run() }
        verify(exactly = 0) { mockClient.endConnection() }
        every { mockDateProvider.now } returns Date(1676379389000)
        connectionClockMillis = 19_000
        deferred.captured.run()
        verify(exactly = 1) { mockClient.endConnection() }
        verifyStartConnectionTracked(times = 2)
        verify(exactly = 1) {
            mockDiagnosticsTracker.trackGoogleBillingPendingRequestTimedOut(
                0, "product_details", "connecting", 1000L, false, null,
            )
            mockDiagnosticsTracker.trackGoogleBillingClientRetired(true)
        }
    }

    @Test
    fun `retirement timer does not retire a newer connection attempt`() {
        every { mockClient.connectionState } returns BillingClient.ConnectionState.DISCONNECTED
        every { mockClient.connectionState } returns BillingClient.ConnectionState.CONNECTING
        wrapper.queryProductDetailsAsync(ProductType.SUBS, setOf("a"), {}, {})
        connectionClockMillis = 9_000
        every { mockClient.connectionState } returns BillingClient.ConnectionState.DISCONNECTED
        wrapper.startConnection()
        every { mockClient.connectionState } returns BillingClient.ConnectionState.CONNECTING
        connectionClockMillis = 10_000
        val deferred = slot<Runnable>()
        every { handler.postDelayed(capture(deferred), 9000L) } returns true
        pendingRequestTimeouts.toList().forEach { it.run() }

        connectionClockMillis = 15_000
        every { mockClient.connectionState } returns BillingClient.ConnectionState.DISCONNECTED
        wrapper.startConnection()
        every { mockClient.connectionState } returns BillingClient.ConnectionState.CONNECTING
        connectionClockMillis = 19_000
        deferred.captured.run()
        verify(exactly = 0) { mockClient.endConnection() }
        assertThat(wrapper.billingClient).isSameAs(mockClient)
        verifyStartConnectionTracked(times = 3)
        verify(exactly = 1) {
            mockDiagnosticsTracker.trackGoogleBillingPendingRequestTimedOut(
                0, "product_details", "connecting", 1000L, false, null,
            )
        }
    }

    @Test
    fun `timeout does not retire a client that is no longer connecting`() {
        every { mockClient.connectionState } returns BillingClient.ConnectionState.DISCONNECTED
        wrapper.queryProductDetailsAsync(ProductType.SUBS, setOf("a"), {}, {})
        pendingRequestTimeouts.toList().forEach { it.run() }
        verify(exactly = 0) { mockClient.endConnection() }
        assertThat(wrapper.billingClient).isSameAs(mockClient)
        verifyStartConnectionTracked(times = 2)
        verify(exactly = 1) {
            mockDiagnosticsTracker.trackGoogleBillingPendingRequestTimedOut(
                0, "product_details", "disconnected", 0L, false, null,
            )
        }
    }

    @Test
    fun `starts a new connection when billing is disconnected`() {
        every { mockClient.connectionState } returns BillingClient.ConnectionState.DISCONNECTED

        wrapper.queryProductDetailsAsync(ProductType.SUBS, setOf("product_a"), {}, {})

        verify(exactly = 2) { mockClient.startConnection(any()) }
        verifyStartConnectionTracked(times = 2)
    }

    @Test
    fun `disconnect alone and explicit start do not manually reconnect an initialized client`() {
        disconnectInitializedClient()
        wrapper.startConnection()
        verify(exactly = 1) { mockClient.startConnection(any()) }
        verify(exactly = 0) { mockClient.getBillingConfigAsync(any(), any()) }
        verifyDisconnectTracked()
    }

    @Test
    fun `automatic recovery reports connected once when Play forwards the reconnection result`() {
        disconnectInitializedClient()
        onConnectedCount = 0
        val recovery = slot<BillingConfigResponseListener>()
        every { mockClient.getBillingConfigAsync(any(), capture(recovery)) } just Runs
        var successes = 0
        wrapper.queryPurchases(appUserId, { successes++ }, { fail("Unexpected error: $it") })
        every { mockClient.connectionState } returns BillingClient.ConnectionState.CONNECTED
        billingClientStateListener!!.onBillingSetupFinished(billingClientOKResult)
        recovery.captured.onBillingConfigResponse(billingClientOKResult, null)
        assertThat(onConnectedCount).isEqualTo(1)
        assertThat(successes).isEqualTo(1)
        verifyDisconnectTracked()
        verify(exactly = 1) { mockDiagnosticsTracker.trackGoogleBillingSetupFinished(0, "", 1, 0L) }
        verify(exactly = 1) {
            mockDiagnosticsTracker.trackGoogleQueryPurchasesRequest("subs", 0, "", Duration.ZERO, listOf())
            mockDiagnosticsTracker.trackGoogleQueryPurchasesRequest("inapp", 0, "", Duration.ZERO, listOf())
        }
    }

    @Test
    fun `forwarded reconnection error does not start a manual reconnection`() {
        disconnectInitializedClient()
        billingClientStateListener!!.onBillingSetupFinished(
            BillingClient.BillingResponseCode.SERVICE_UNAVAILABLE.buildResult(),
        )
        verify(exactly = 1) { mockClient.startConnection(any()) }
        verifyDisconnectTracked()
        verify(exactly = 1) { mockDiagnosticsTracker.trackGoogleBillingSetupFinished(2, "", 0, 0L) }
    }

    @Test
    fun `concurrent operations share automatic recovery and complete once`() {
        disconnectInitializedClient()
        val recovery = slot<BillingConfigResponseListener>()
        every { mockClient.getBillingConfigAsync(any(), capture(recovery)) } just Runs
        var successes = 0
        repeat(2) {
            wrapper.queryPurchases(appUserId, { successes++ }, { fail("Unexpected error: $it") })
        }
        verify(exactly = 1) { mockClient.getBillingConfigAsync(any(), any()) }
        verify(exactly = 0) { mockClient.queryPurchasesAsync(any<QueryPurchasesParams>(), any()) }
        verify(exactly = 1) { mockClient.startConnection(any()) }
        every { mockClient.connectionState } returns BillingClient.ConnectionState.CONNECTED
        recovery.captured.onBillingConfigResponse(billingClientOKResult, null)
        recovery.captured.onBillingConfigResponse(billingClientOKResult, null)
        pendingRequestTimeouts.toList().forEach { it.run() }
        assertThat(successes).isEqualTo(2)
        verify(exactly = 0) { mockClient.endConnection() }
        verifyDisconnectTracked()
        verify(exactly = 2) {
            mockDiagnosticsTracker.trackGoogleQueryPurchasesRequest("subs", 0, "", Duration.ZERO, listOf())
            mockDiagnosticsTracker.trackGoogleQueryPurchasesRequest("inapp", 0, "", Duration.ZERO, listOf())
        }
    }

    @Test
    fun `late config response after setup cannot fail the next recovery`() {
        disconnectInitializedClient()
        val recoveries = mutableListOf<BillingConfigResponseListener>()
        every { mockClient.getBillingConfigAsync(any(), capture(recoveries)) } just Runs
        var successes = 0
        wrapper.queryPurchases(appUserId, { successes++ }, { fail("Unexpected error: $it") })
        every { mockClient.connectionState } returns BillingClient.ConnectionState.CONNECTED
        billingClientStateListener!!.onBillingSetupFinished(billingClientOKResult)

        every { mockClient.connectionState } returns BillingClient.ConnectionState.DISCONNECTED
        wrapper.queryPurchases(appUserId, { successes++ }, { fail("Unexpected error: $it") })
        billingClientStateListener!!.onBillingSetupFinished(BillingClient.BillingResponseCode.BILLING_UNAVAILABLE.buildResult())
        recoveries.first().onBillingConfigResponse(
            BillingClient.BillingResponseCode.SERVICE_DISCONNECTED.buildResult(), null,
        )
        assertThat(successes).isEqualTo(1)
        assertThat(recoveries).hasSize(2)
        every { mockClient.connectionState } returns BillingClient.ConnectionState.CONNECTED
        recoveries.last().onBillingConfigResponse(billingClientOKResult, null)
        assertThat(successes).isEqualTo(2)
        verifyDisconnectTracked()
        verify(exactly = 1) { mockDiagnosticsTracker.trackGoogleBillingSetupFinished(0, "", 1, 0L) }
        verify(exactly = 1) { mockDiagnosticsTracker.trackGoogleBillingSetupFinished(3, "", 1, 0L) }
        verify(exactly = 2) {
            mockDiagnosticsTracker.trackGoogleQueryPurchasesRequest("subs", 0, "", Duration.ZERO, listOf())
            mockDiagnosticsTracker.trackGoogleQueryPurchasesRequest("inapp", 0, "", Duration.ZERO, listOf())
        }
    }

    @Test
    fun `unsupported billing config still releases requests when recovery connected`() {
        disconnectInitializedClient()
        val recovery = slot<BillingConfigResponseListener>()
        every { mockClient.getBillingConfigAsync(any(), capture(recovery)) } just Runs
        var successes = 0
        wrapper.queryPurchases(appUserId, { successes++ }, { fail("Unexpected error: $it") })
        every { mockClient.connectionState } returns BillingClient.ConnectionState.CONNECTED
        recovery.captured.onBillingConfigResponse(
            BillingClient.BillingResponseCode.FEATURE_NOT_SUPPORTED.buildResult(), null,
        )
        assertThat(successes).isEqualTo(1)
        verifyDisconnectTracked()
        verify(exactly = 1) {
            mockDiagnosticsTracker.trackGoogleQueryPurchasesRequest("subs", 0, "", Duration.ZERO, listOf())
            mockDiagnosticsTracker.trackGoogleQueryPurchasesRequest("inapp", 0, "", Duration.ZERO, listOf())
        }
    }

    @Test
    fun `failed automatic recovery fails all queued operations without retrying or recreating`() {
        disconnectInitializedClient()
        val recovery = slot<BillingConfigResponseListener>()
        every { mockClient.getBillingConfigAsync(any(), capture(recovery)) } just Runs
        val errors = mutableListOf<PurchasesError>()
        repeat(2) { wrapper.queryPurchases(appUserId, { fail("Unexpected success") }, { errors.add(it) }) }
        recovery.captured.onBillingConfigResponse(
            BillingClient.BillingResponseCode.SERVICE_DISCONNECTED.buildResult(), null,
        )
        pendingRequestTimeouts.toList().forEach { it.run() }
        assertThat(errors).hasSize(2)
        verify(exactly = 1) { mockClient.getBillingConfigAsync(any(), any()) }
        verify(exactly = 1) { mockClient.startConnection(any()) }
        verify(exactly = 0) { mockClient.endConnection() }
        verifyDisconnectTracked()
    }

    @Test
    fun `failed recovery during subscription history fails purchase without another recovery attempt`() {
        disconnectInitializedClient()
        val recovery = slot<BillingConfigResponseListener>()
        every { mockClient.getBillingConfigAsync(any(), capture(recovery)) } just Runs
        val errors = mutableListOf<PurchasesError>()
        every { mockPurchasesListener.onPurchasesFailedToUpdate(any()) } answers { errors.add(firstArg()) }
        val purchasingData = createStoreProductWithoutOffers().subscriptionOptions!!.first().purchasingData
        wrapper.makePurchaseAsync(mockActivity, appUserId, purchasingData, null, null)
        recovery.captured.onBillingConfigResponse(
            BillingClient.BillingResponseCode.BILLING_UNAVAILABLE.buildResult(), null,
        )
        pendingRequestTimeouts.toList().forEach { it.run() }
        assertThat(errors).hasSize(1)
        verify(exactly = 1) { mockClient.getBillingConfigAsync(any(), any()) }
        verify(exactly = 0) { mockClient.launchBillingFlow(any(), any()) }
        verifyDisconnectTracked()
    }

    @Test
    fun `stuck automatic recovery times out and retires client without replaying a purchase`() {
        disconnectInitializedClient()
        val recovery = slot<BillingConfigResponseListener>()
        every { mockClient.getBillingConfigAsync(any(), capture(recovery)) } answers {
            every { mockClient.connectionState } returns BillingClient.ConnectionState.CONNECTING
        }
        val errors = mutableListOf<PurchasesError>()
        every { mockPurchasesListener.onPurchasesFailedToUpdate(any()) } answers { errors.add(firstArg()) }
        val purchasingData = createStoreProductWithoutOffers().subscriptionOptions!!.first().purchasingData
        wrapper.makePurchaseAsync(
            mockActivity, appUserId, purchasingData, mockReplaceSkuInfo(), PresentedOfferingContext("offering"),
        )
        wrapper.queryPurchases(appUserId, { fail("Unexpected success") }, { errors.add(it) })
        connectionClockMillis = PENDING_REQUEST_TIMEOUT_MILLISECONDS
        pendingRequestTimeouts.toList().forEach { it.run() }
        every { mockClient.connectionState } returns BillingClient.ConnectionState.CONNECTED
        recovery.captured.onBillingConfigResponse(billingClientOKResult, null)
        assertThat(errors.map { it.underlyingErrorMessage }).containsExactly(
            BillingStrings.BILLING_PENDING_REQUEST_TIMED_OUT,
            BillingStrings.BILLING_PENDING_REQUEST_TIMED_OUT,
        )
        verify(exactly = 1) { mockClient.endConnection() }
        verify(exactly = 0) { mockClient.launchBillingFlow(any(), any()) }
        assertThat(wrapper.billingClient).isNull()
        verifyDisconnectTracked()
        verify(exactly = 1) {
            mockDiagnosticsTracker.trackGoogleBillingPendingRequestTimedOut(
                1, "purchase_launch", "connecting", 10_000L, false, null,
            )
            mockDiagnosticsTracker.trackGoogleBillingClientRetired(true)
            mockDiagnosticsTracker.trackGoogleBillingPendingRequestTimedOut(
                0, "query_purchases", "no_client", 10_000L, false, null,
            )
        }
    }

    @Test
    fun `late recovery callback cannot drain requests from a later recovery on the same client`() {
        disconnectInitializedClient()
        val recoveries = mutableListOf<BillingConfigResponseListener>()
        every { mockClient.getBillingConfigAsync(any(), capture(recoveries)) } just Runs
        val errors = mutableListOf<PurchasesError>()
        var successes = 0
        wrapper.queryPurchases(appUserId, { successes++ }, { errors.add(it) })
        pendingRequestTimeouts.toList().forEach { it.run() }
        wrapper.queryPurchases(appUserId, { successes++ }, { errors.add(it) })
        every { mockClient.connectionState } returns BillingClient.ConnectionState.CONNECTED
        recoveries[0].onBillingConfigResponse(billingClientOKResult, null)
        assertThat(successes).isZero()
        recoveries[1].onBillingConfigResponse(billingClientOKResult, null)
        assertThat(successes).isEqualTo(1)
        assertThat(errors).hasSize(1)
        verify(exactly = 0) { mockClient.endConnection() }
        verifyDisconnectTracked()
        verify(exactly = 1) {
            mockDiagnosticsTracker.trackGoogleBillingPendingRequestTimedOut(
                0, "query_purchases", "disconnected", 0L, false, null,
            )
        }
        verify(exactly = 1) {
            mockDiagnosticsTracker.trackGoogleQueryPurchasesRequest("subs", 0, "", Duration.ZERO, listOf())
            mockDiagnosticsTracker.trackGoogleQueryPurchasesRequest("inapp", 0, "", Duration.ZERO, listOf())
        }
    }

    @Test
    fun `purchase launches exactly once only after automatic recovery is ready`() {
        disconnectInitializedClient()
        val recovery = slot<BillingConfigResponseListener>()
        every { mockClient.getBillingConfigAsync(any(), capture(recovery)) } just Runs
        every { mockClient.launchBillingFlow(any(), any()) } returns billingClientOKResult
        val purchasingData = createStoreProductWithoutOffers().subscriptionOptions!!.first().purchasingData
        wrapper.makePurchaseAsync(
            mockActivity, appUserId, purchasingData, mockReplaceSkuInfo(), PresentedOfferingContext("offering"),
        )
        verify(exactly = 0) { mockClient.launchBillingFlow(any(), any()) }
        every { mockClient.connectionState } returns BillingClient.ConnectionState.CONNECTED
        recovery.captured.onBillingConfigResponse(billingClientOKResult, null)
        recovery.captured.onBillingConfigResponse(billingClientOKResult, null)
        pendingRequestTimeouts.toList().forEach { it.run() }
        verify(exactly = 1) { mockClient.launchBillingFlow(any(), any()) }
        verify(exactly = 1) { mockClient.startConnection(any()) }
        verifyDisconnectTracked()
        verify(exactly = 1) { mockDiagnosticsTracker.trackGooglePurchaseStarted("sample_product_id", "product_b", false, false) }
    }

    @Test
    fun `closing during automatic recovery fails queued queries and ignores late callback`() {
        disconnectInitializedClient()
        val recovery = slot<BillingConfigResponseListener>()
        every { mockClient.getBillingConfigAsync(any(), capture(recovery)) } just Runs
        val errors = mutableListOf<PurchasesError>()
        wrapper.queryPurchases(appUserId, { fail("Unexpected success") }, { errors.add(it) })
        wrapper.close()
        every { mockClient.connectionState } returns BillingClient.ConnectionState.CONNECTED
        recovery.captured.onBillingConfigResponse(billingClientOKResult, null)
        pendingRequestTimeouts.toList().forEach { it.run() }
        assertThat(errors).hasSize(1)
        verify(exactly = 0) { mockClient.queryPurchasesAsync(any<QueryPurchasesParams>(), any()) }
        verifyDisconnectTracked()
    }

    private fun disconnectInitializedClient() {
        every { mockClient.connectionState } returns BillingClient.ConnectionState.CONNECTED
        billingClientStateListener!!.onBillingSetupFinished(billingClientOKResult)
        every { mockClient.connectionState } returns BillingClient.ConnectionState.DISCONNECTED
        billingClientStateListener!!.onBillingServiceDisconnected()
    }

    @Test
    fun `purchase timeout reports the error without launching after billing reconnects`() {
        every { mockClient.connectionState } returns BillingClient.ConnectionState.DISCONNECTED
        val errors = mutableListOf<PurchasesError>()
        every { mockPurchasesListener.onPurchasesFailedToUpdate(any()) } answers { errors.add(firstArg()) }
        val purchasingData = createStoreProductWithoutOffers().subscriptionOptions!!.first().purchasingData
        wrapper.makePurchaseAsync(
            mockActivity, appUserId, purchasingData, mockReplaceSkuInfo(), PresentedOfferingContext("offering_a"),
        )
        every { mockClient.connectionState } returns BillingClient.ConnectionState.CONNECTED
        every { mockClient.launchBillingFlow(any(), any()) } returns billingClientOKResult

        pendingRequestTimeouts.forEach { it.run() }
        wrapper.onBillingSetupFinished(billingClientOKResult)

        assertThat(errors.map { it.underlyingErrorMessage })
            .containsExactly(BillingStrings.BILLING_PENDING_REQUEST_TIMED_OUT)
        verify(exactly = 0) { mockClient.launchBillingFlow(any(), any()) }
        verifyStartConnectionTracked(times = 2)
        verify(exactly = 1) {
            mockDiagnosticsTracker.trackGoogleBillingPendingRequestTimedOut(
                0, "purchase_launch", "connected", 0L, false, null,
            )
            mockDiagnosticsTracker.trackGoogleBillingSetupFinished(0, "", 0, 0L)
        }
    }

    @Test
    fun `purchase history timeout fails the purchase without queuing a second request`() {
        every { mockClient.connectionState } returns BillingClient.ConnectionState.DISCONNECTED
        val errors = mutableListOf<PurchasesError>()
        every { mockPurchasesListener.onPurchasesFailedToUpdate(any()) } answers { errors.add(firstArg()) }
        val purchasingData = createStoreProductWithoutOffers().subscriptionOptions!!.first().purchasingData
        wrapper.makePurchaseAsync(mockActivity, appUserId, purchasingData, null, PresentedOfferingContext("offering_a"))

        every { mockClient.connectionState } returns BillingClient.ConnectionState.CONNECTED
        pendingRequestTimeouts.toList().forEach { it.run() }

        assertThat(errors.map { it.underlyingErrorMessage })
            .containsExactly(BillingStrings.BILLING_PENDING_REQUEST_TIMED_OUT)
        assertThat(pendingRequestTimeouts).hasSize(1)
        verify(exactly = 0) { mockClient.launchBillingFlow(any(), any()) }
        verifyStartConnectionTracked(times = 2)
        verify(exactly = 1) {
            mockDiagnosticsTracker.trackGoogleBillingPendingRequestTimedOut(
                0, "purchase_history_for_purchase", "connected", 0L, false, null,
            )
        }
    }

    @Test
    fun `request times out if billing disconnects between readiness checks`() {
        every { mockClient.connectionState } returnsMany listOf(
            BillingClient.ConnectionState.CONNECTED,
            BillingClient.ConnectionState.DISCONNECTED,
        )
        val errors = mutableListOf<PurchasesError>()
        wrapper.queryProductDetailsAsync(ProductType.SUBS, setOf("product_a"), {}, { errors.add(it) })

        pendingRequestTimeouts.toList().forEach { it.run() }

        assertThat(errors.map { it.code }).containsExactly(PurchasesErrorCode.StoreProblemError)
        every { mockClient.connectionState } returns BillingClient.ConnectionState.CONNECTED
        wrapper.onBillingSetupFinished(billingClientOKResult)
        assertThat(errors).hasSize(1)
        verify(exactly = 0) { mockClient.queryProductDetailsAsync(any(), any()) }
        verifyConnectionTracked()
        verify(exactly = 1) {
            mockDiagnosticsTracker.trackGoogleBillingPendingRequestTimedOut(
                0, "product_details", "disconnected", 0L, false, null,
            )
        }
    }

    @Test
    fun `pending request fails if billing does not connect before the timeout`() {
        every { mockClient.connectionState } returns BillingClient.ConnectionState.DISCONNECTED
        val errors = mutableListOf<PurchasesError>()
        wrapper.queryPurchases(
            appUserID = "appUserID",
            onSuccess = { fail("should be an error") },
            onError = { errors.add(it) },
        )
        assertThat(errors).isEmpty()

        connectionClockMillis = 10_000
        pendingRequestTimeouts.forEach { it.run() }

        assertThat(errors.map { it.code }).containsExactly(PurchasesErrorCode.StoreProblemError)
        verify(exactly = 1) {
            mockDiagnosticsTracker.trackGoogleBillingPendingRequestTimedOut(
                0, "query_purchases", "disconnected", 10000L, false, null,
            )
        }

        // The timed out request must not also run once billing connects.
        every { mockClient.connectionState } returns BillingClient.ConnectionState.CONNECTED
        wrapper.onBillingSetupFinished(billingClientOKResult)
        assertThat(errors).hasSize(1)
        verifyStartConnectionTracked(times = 2)
        verify(exactly = 1) { mockDiagnosticsTracker.trackGoogleBillingSetupFinished(0, "", 0, 10000L) }
    }

    @Test
    fun `timeout diagnostics use monotonic connection and retry timing`() {
        every { handler.postDelayed(any(), 1000L) } returns true
        every { mockClient.isReady } returns false
        every { mockClient.connectionState } returns BillingClient.ConnectionState.CONNECTING
        wrapper.onBillingSetupFinished(BillingClient.BillingResponseCode.SERVICE_UNAVAILABLE.buildResult())

        wrapper.queryProductDetailsAsync(ProductType.SUBS, setOf("product_a"), {}, {})
        connectionClockMillis = 250
        every { mockDateProvider.now } returns Date(0)
        pendingRequestTimeouts.toList().forEach { it.run() }

        verify(exactly = 1) {
            mockDiagnosticsTracker.trackGoogleBillingPendingRequestTimedOut(
                0, "product_details", "connecting", 250L, true, 750L,
            )
        }
        verifyStartConnectionTracked()
        verify(exactly = 1) {
            mockDiagnosticsTracker.trackGoogleBillingSetupFinished(2, "", 0, 0L)
            mockDiagnosticsTracker.trackGoogleBillingClientRetired(true)
        }
    }

    @Test
    fun `timeout diagnostics use one connection snapshot when the client is replaced`() {
        val timedOutClient = mockk<BillingClient>(relaxed = true)
        val replacementClient = mockk<BillingClient>(relaxed = true)
        val clientFactory = mockk<BillingWrapper.ClientFactory>()
        every { clientFactory.buildClient(any()) } returns timedOutClient
        every { timedOutClient.isReady } returns false
        every { timedOutClient.connectionState } returns BillingClient.ConnectionState.DISCONNECTED
        every { replacementClient.connectionState } returns BillingClient.ConnectionState.CONNECTED
        var clockReadCount = 0
        lateinit var wrapperUnderTest: BillingWrapper
        wrapperUnderTest = BillingWrapper(
            clientFactory = clientFactory,
            mainHandler = handler,
            backgroundHandler = handler,
            deviceCache = mockDeviceCache,
            diagnosticsTrackerIfEnabled = mockDiagnosticsTracker,
            purchasesStateProvider = purchasesStateProvider,
            dateProvider = mockDateProvider,
            elapsedRealtime = {
                clockReadCount++
                if (clockReadCount == 3) {
                    wrapperUnderTest.billingClient = replacementClient
                    wrapperUnderTest.startConnection()
                    10_000L
                } else if (clockReadCount == 4) {
                    9_000L
                } else {
                    0L
                }
            },
        )
        wrapperUnderTest.purchasesUpdatedListener = mockPurchasesListener
        wrapperUnderTest.startConnection()
        every { timedOutClient.connectionState } returns BillingClient.ConnectionState.CONNECTING

        wrapperUnderTest.queryProductDetailsAsync(ProductType.SUBS, setOf("product_a"), {}, {})
        wrapperUnderTest.onBillingSetupFinished(billingClientOKResult)
        every { timedOutClient.connectionState } returns BillingClient.ConnectionState.DISCONNECTED
        pendingRequestTimeouts.toList().forEach { it.run() }

        verify(exactly = 1) {
            mockDiagnosticsTracker.trackGoogleBillingPendingRequestTimedOut(
                0, "product_details", "disconnected", 10_000L, true, null,
            )
        }
        assertThat(wrapperUnderTest.billingClient).isSameAs(replacementClient)
        verifyStartConnectionTracked(times = 2)
        verify(exactly = 1) { mockDiagnosticsTracker.trackGoogleBillingSetupFinished(0, "", 1, 0L) }
    }

    @Test
    fun `timeout diagnostics use replacement attempt state while connection starts`() {
        val oldClient = mockk<BillingClient>(relaxed = true)
        val replacementClient = mockk<BillingClient>(relaxed = true)
        val clientFactory = mockk<BillingWrapper.ClientFactory>()
        every { clientFactory.buildClient(any()) } returnsMany listOf(oldClient, replacementClient)
        every { oldClient.isReady } returns false
        every { oldClient.connectionState } returns BillingClient.ConnectionState.DISCONNECTED
        every { replacementClient.isReady } returns false
        every { replacementClient.connectionState } returns BillingClient.ConnectionState.DISCONNECTED
        var clockMillis = 0L
        val wrapperUnderTest = BillingWrapper(
            clientFactory = clientFactory,
            mainHandler = handler,
            backgroundHandler = handler,
            deviceCache = mockDeviceCache,
            diagnosticsTrackerIfEnabled = mockDiagnosticsTracker,
            purchasesStateProvider = purchasesStateProvider,
            dateProvider = mockDateProvider,
            elapsedRealtime = { clockMillis },
        )
        wrapperUnderTest.purchasesUpdatedListener = mockPurchasesListener
        wrapperUnderTest.startConnection()
        wrapperUnderTest.onBillingSetupFinished(billingClientOKResult)
        every { oldClient.connectionState } returns BillingClient.ConnectionState.CONNECTING
        wrapperUnderTest.queryProductDetailsAsync(ProductType.SUBS, setOf("product_a"), {}, {})
        wrapperUnderTest.billingClient = null

        val connectionSelected = CountDownLatch(1)
        val continueStartingConnection = CountDownLatch(1)
        every { replacementClient.startConnection(any()) } answers {
            connectionSelected.countDown()
            continueStartingConnection.await(5, TimeUnit.SECONDS)
            Unit
        }

        clockMillis = 9_000L
        val connectionThread = thread { wrapperUnderTest.startConnection() }
        try {
            assertThat(connectionSelected.await(5, TimeUnit.SECONDS)).isTrue
            clockMillis = 10_000L
            pendingRequestTimeouts.toList().forEach { it.run() }

            verify(exactly = 1) {
                mockDiagnosticsTracker.trackGoogleBillingPendingRequestTimedOut(
                    0, "product_details", "disconnected", 1_000L, false, null,
                )
            }
        } finally {
            continueStartingConnection.countDown()
            connectionThread.join(5_000L)
        }
        verifyStartConnectionTracked(times = 3)
        verify(exactly = 1) { mockDiagnosticsTracker.trackGoogleBillingSetupFinished(0, "", 0, 0L) }
    }

    @Test
    fun `pending request timeout does nothing if billing connected in time`() {
        every { mockClient.connectionState } returns BillingClient.ConnectionState.DISCONNECTED
        var successCount = 0
        wrapper.queryPurchases(
            appUserID = "appUserID",
            onSuccess = { successCount++ },
            onError = { fail("shouldn't be an error") },
        )
        every { mockClient.connectionState } returns BillingClient.ConnectionState.CONNECTED
        wrapper.onBillingSetupFinished(billingClientOKResult)
        assertThat(successCount).isEqualTo(1)

        assertThat(pendingRequestTimeouts).isNotEmpty
        pendingRequestTimeouts.forEach { it.run() }

        assertThat(successCount).isEqualTo(1)
        verify(exactly = 0) {
            mockDiagnosticsTracker.trackGoogleBillingPendingRequestTimedOut(any(), any(), any(), any(), any(), any())
        }
        verifyStartConnectionTracked(times = 2)
        verify(exactly = 1) {
            mockDiagnosticsTracker.trackGoogleBillingSetupFinished(0, "", 1, 0L)
            mockDiagnosticsTracker.trackGoogleQueryPurchasesRequest("subs", 0, "", Duration.ZERO, listOf())
            mockDiagnosticsTracker.trackGoogleQueryPurchasesRequest("inapp", 0, "", Duration.ZERO, listOf())
        }
    }

    @Test
    fun `can make a purchase`() {
        every {
            mockClient.launchBillingFlow(any(), any())
        } returns billingClientOKResult

        val storeProduct = createStoreProductWithoutOffers()
        val purchasingData = storeProduct.subscriptionOptions!!.first().purchasingData

        billingClientStateListener!!.onBillingSetupFinished(billingClientOKResult)
        wrapper.makePurchaseAsync(
            mockActivity,
            appUserId,
            purchasingData,
            mockReplaceSkuInfo(),
            PresentedOfferingContext("offering_a"),
        )

        verify {
            mockClient.launchBillingFlow(
                eq(mockActivity),
                any()
            )
        }

        assertThat(wrapper.purchaseContext.size).isEqualTo(1)
        val purchaseContext = wrapper.purchaseContext[purchasingData.productId]
        assertThat(purchaseContext).isNotNull
        assertThat(purchaseContext?.productType).isEqualTo(ProductType.SUBS)
        assertThat(purchaseContext?.presentedOfferingContext).isEqualTo(PresentedOfferingContext("offering_a"))
        assertThat(purchaseContext?.selectedSubscriptionOptionId).isEqualTo(storeProduct.subscriptionOptions!!.first().id)
        assertThat(purchaseContext?.replacementMode).isEqualTo(StoreReplacementMode.CHARGE_FULL_PRICE)
        verifyConnectionTracked()
        verify(exactly = 1) {
            mockDiagnosticsTracker.trackGooglePurchaseStarted("sample_product_id", "product_b", false, false)
        }
    }

    @Test
    fun `making a deferred purchase uses previous product id cached context`() {
        every {
            mockClient.launchBillingFlow(any(), any())
        } returns billingClientOKResult

        val storeProduct = createStoreProductWithoutOffers()
        val purchasingData = storeProduct.subscriptionOptions!!.first().purchasingData
        val oldPurchase = mockPurchaseRecordWrapper()
        val replaceInfo = ReplaceProductInfo(oldPurchase, StoreReplacementMode.DEFERRED)

        billingClientStateListener!!.onBillingSetupFinished(billingClientOKResult)
        wrapper.makePurchaseAsync(
            mockActivity,
            appUserId,
            purchasingData,
            replaceInfo,
            PresentedOfferingContext("offering_a"),
        )

        verify {
            mockClient.launchBillingFlow(
                eq(mockActivity),
                any()
            )
        }

        assertThat(wrapper.purchaseContext.size).isEqualTo(1)
        val purchaseContext = wrapper.purchaseContext[oldPurchase.productIds.first()]
        assertThat(purchaseContext).isNotNull
        assertThat(purchaseContext?.productType).isEqualTo(ProductType.SUBS)
        assertThat(purchaseContext?.presentedOfferingContext).isEqualTo(PresentedOfferingContext("offering_a"))
        assertThat(purchaseContext?.selectedSubscriptionOptionId).isEqualTo(storeProduct.subscriptionOptions!!.first().id)
        assertThat(purchaseContext?.replacementMode).isEqualTo(StoreReplacementMode.DEFERRED)
        verifyConnectionTracked()
        verify(exactly = 1) {
            mockDiagnosticsTracker.trackGooglePurchaseStarted("sample_product_id", "product_b", false, false)
        }
    }

    @Test
    fun `properly sets billingFlowParams for subscription purchase`() {
        mockkStatic(BillingFlowParams::class)
        mockkStatic(BillingFlowParams.SubscriptionUpdateParams::class)

        val mockBuilder = mockk<BillingFlowParams.Builder>(relaxed = true)
        every {
            BillingFlowParams.newBuilder()
        } returns mockBuilder

        val productDetailsParamsSlot = slot<List<ProductDetailsParams>>()
        every {
            mockBuilder.setProductDetailsParamsList(capture(productDetailsParamsSlot))
        } returns mockBuilder

        every {
            mockBuilder.setIsOfferPersonalized(any())
        } returns mockBuilder

        val mockSubscriptionUpdateParamsBuilder =
            mockk<BillingFlowParams.SubscriptionUpdateParams.Builder>(relaxed = true)
        every {
            BillingFlowParams.SubscriptionUpdateParams.newBuilder()
        } returns mockSubscriptionUpdateParamsBuilder

        val oldPurchaseTokenSlot = slot<String>()
        every {
            mockSubscriptionUpdateParamsBuilder.setOldPurchaseToken(capture(oldPurchaseTokenSlot))
        } returns mockSubscriptionUpdateParamsBuilder

        val replacementModeSlot = slot<Int>()
        every {
            mockSubscriptionUpdateParamsBuilder.setSubscriptionReplacementMode(capture(replacementModeSlot))
        } returns mockSubscriptionUpdateParamsBuilder

        val isPersonalizedPriceSlot = slot<Boolean>()
        every {
            mockBuilder.setIsOfferPersonalized(capture(isPersonalizedPriceSlot))
        } returns mockBuilder

        val productId = "product_a"

        val upgradeInfo = mockReplaceSkuInfo()
        val productDetails = mockProductDetails(productId = productId, type = subsGoogleProductType)
        val storeProduct = productDetails.toStoreProduct(
            productDetails.subscriptionOfferDetails!!
        )!!
        val isPersonalizedPrice = true

        val slot = slot<BillingFlowParams>()
        every {
            mockClient.launchBillingFlow(eq(mockActivity), capture(slot))
        } answers {
            val capturedProductDetailsParams = productDetailsParamsSlot.captured

            assertThat(1).isEqualTo(capturedProductDetailsParams.size)
            assertThat(productId).isEqualTo(capturedProductDetailsParams[0].productDetails.productId)
            assertThat(subsGoogleProductType).isEqualTo(capturedProductDetailsParams[0].productDetails.productType)

            assertThat(upgradeInfo.oldPurchase.purchaseToken).isEqualTo(oldPurchaseTokenSlot.captured)
            assertThat((upgradeInfo.replacementMode as StoreReplacementMode?)?.toPlayBillingClientMode())
                .isEqualTo(replacementModeSlot.captured)

            assertThat(isPersonalizedPrice).isEqualTo(isPersonalizedPriceSlot.captured)
            billingClientOKResult
        }

        billingClientStateListener!!.onBillingSetupFinished(billingClientOKResult)
        wrapper.makePurchaseAsync(
            mockActivity,
            appUserId,
            storeProduct.subscriptionOptions!!.first().purchasingData,
            upgradeInfo,
            null,
            isPersonalizedPrice
        )
        verifyConnectionTracked()
        verify(exactly = 1) {
            mockDiagnosticsTracker.trackGooglePurchaseStarted("product_a", "product_b", false, false)
        }
    }

    @Test
    fun `properly sets billingFlowParams for subscription purchase with deprecated GoogleReplacementMode`() {
        mockkStatic(BillingFlowParams::class)
        mockkStatic(BillingFlowParams.SubscriptionUpdateParams::class)

        val mockBuilder = mockk<BillingFlowParams.Builder>(relaxed = true)
        every {
            BillingFlowParams.newBuilder()
        } returns mockBuilder

        val productDetailsParamsSlot = slot<List<ProductDetailsParams>>()
        every {
            mockBuilder.setProductDetailsParamsList(capture(productDetailsParamsSlot))
        } returns mockBuilder

        every {
            mockBuilder.setIsOfferPersonalized(any())
        } returns mockBuilder

        val mockSubscriptionUpdateParamsBuilder =
            mockk<BillingFlowParams.SubscriptionUpdateParams.Builder>(relaxed = true)
        every {
            BillingFlowParams.SubscriptionUpdateParams.newBuilder()
        } returns mockSubscriptionUpdateParamsBuilder

        val oldPurchaseTokenSlot = slot<String>()
        every {
            mockSubscriptionUpdateParamsBuilder.setOldPurchaseToken(capture(oldPurchaseTokenSlot))
        } returns mockSubscriptionUpdateParamsBuilder

        val replacementModeSlot = slot<Int>()
        every {
            mockSubscriptionUpdateParamsBuilder.setSubscriptionReplacementMode(capture(replacementModeSlot))
        } returns mockSubscriptionUpdateParamsBuilder

        val productId = "product_a"
        val oldPurchase = mockPurchaseRecordWrapper()
        val upgradeInfo = ReplaceProductInfo(oldPurchase, GoogleReplacementMode.DEFERRED)
        val productDetails = mockProductDetails(productId = productId, type = subsGoogleProductType)
        val storeProduct = productDetails.toStoreProduct(
            productDetails.subscriptionOfferDetails!!
        )!!

        every {
            mockClient.launchBillingFlow(eq(mockActivity), any())
        } answers {
            val capturedProductDetailsParams = productDetailsParamsSlot.captured

            assertThat(1).isEqualTo(capturedProductDetailsParams.size)
            assertThat(productId).isEqualTo(capturedProductDetailsParams[0].productDetails.productId)
            assertThat(subsGoogleProductType).isEqualTo(capturedProductDetailsParams[0].productDetails.productType)

            assertThat(oldPurchase.purchaseToken).isEqualTo(oldPurchaseTokenSlot.captured)
            assertThat(GoogleReplacementMode.DEFERRED.playBillingClientMode).isEqualTo(replacementModeSlot.captured)
            billingClientOKResult
        }

        billingClientStateListener!!.onBillingSetupFinished(billingClientOKResult)
        wrapper.makePurchaseAsync(
            mockActivity,
            appUserId,
            storeProduct.subscriptionOptions!!.first().purchasingData,
            upgradeInfo,
            null,
            null,
        )

        val purchaseContext = wrapper.purchaseContext[oldPurchase.productIds.first()]
        assertThat(purchaseContext?.replacementMode).isEqualTo(StoreReplacementMode.DEFERRED)
        verifyConnectionTracked()
        verify(exactly = 1) {
            mockDiagnosticsTracker.trackGooglePurchaseStarted("product_a", "product_b", false, false)
        }
    }

    @Test
    fun `skips setting on BillingFlowPrams when replacementmode or personalized price null for subscription purchase`() {
        mockkStatic(BillingFlowParams::class)
        mockkStatic(BillingFlowParams.SubscriptionUpdateParams::class)

        val mockBuilder = mockk<BillingFlowParams.Builder>(relaxed = true)
        every {
            BillingFlowParams.newBuilder()
        } returns mockBuilder

        val productDetailsParamsSlot = slot<List<ProductDetailsParams>>()
        every {
            mockBuilder.setProductDetailsParamsList(capture(productDetailsParamsSlot))
        } returns mockBuilder

        every {
            mockBuilder.setIsOfferPersonalized(any())
        } returns mockBuilder

        val mockSubscriptionUpdateParamsBuilder =
            mockk<BillingFlowParams.SubscriptionUpdateParams.Builder>(relaxed = true)
        every {
            BillingFlowParams.SubscriptionUpdateParams.newBuilder()
        } returns mockSubscriptionUpdateParamsBuilder

        val oldPurchaseTokenSlot = slot<String>()
        every {
            mockSubscriptionUpdateParamsBuilder.setOldPurchaseToken(capture(oldPurchaseTokenSlot))
        } returns mockSubscriptionUpdateParamsBuilder

        val replacementModeSlot = slot<Int>()
        every {
            mockSubscriptionUpdateParamsBuilder.setSubscriptionReplacementMode(capture(replacementModeSlot))
        } returns mockSubscriptionUpdateParamsBuilder

        val isPersonalizedPriceSlot = slot<Boolean>()
        every {
            mockBuilder.setIsOfferPersonalized(capture(isPersonalizedPriceSlot))
        } returns mockBuilder

        val productId = "product_a"

        val replaceProductInfo = ReplaceProductInfo(mockPurchaseRecordWrapper())
        val productDetails = mockProductDetails(productId = productId, type = subsGoogleProductType)
        val storeProduct = productDetails.toStoreProduct(
            productDetails.subscriptionOfferDetails!!
        )!!
        val isPersonalizedPrice = null

        val slot = slot<BillingFlowParams>()
        every {
            mockClient.launchBillingFlow(eq(mockActivity), capture(slot))
        } answers {
            val capturedProductDetailsParams = productDetailsParamsSlot.captured

            assertThat(1).isEqualTo(capturedProductDetailsParams.size)
            assertThat(productId).isEqualTo(capturedProductDetailsParams[0].productDetails.productId)
            assertThat(subsGoogleProductType).isEqualTo(capturedProductDetailsParams[0].productDetails.productType)

            assertThat(replaceProductInfo.oldPurchase.purchaseToken).isEqualTo(oldPurchaseTokenSlot.captured)

            verify(exactly = 0) {
                mockBuilder.setIsOfferPersonalized(any())
                !isPersonalizedPriceSlot.isCaptured
            }

            verify(exactly = 0) {
                mockSubscriptionUpdateParamsBuilder.setSubscriptionReplacementMode(any())
                !replacementModeSlot.isCaptured
            }
            billingClientOKResult
        }

        billingClientStateListener!!.onBillingSetupFinished(billingClientOKResult)
        wrapper.makePurchaseAsync(
            mockActivity,
            appUserId,
            storeProduct.subscriptionOptions!!.first().purchasingData,
            replaceProductInfo,
            null,
            isPersonalizedPrice
        )
        verifyConnectionTracked()
        verify(exactly = 1) {
            mockDiagnosticsTracker.trackGooglePurchaseStarted("product_a", "product_b", false, false)
        }
    }

    @Test
    fun `properly sets billingFlowParams for inapp purchase`() {
        mockkStatic(BillingFlowParams::class)
        mockkStatic(ProductDetailsParams::class)

        val mockBuilder = mockk<BillingFlowParams.Builder>(relaxed = true)
        every {
            BillingFlowParams.newBuilder()
        } returns mockBuilder

        val productDetailsParamsSlot = slot<List<ProductDetailsParams>>()
        every {
            mockBuilder.setProductDetailsParamsList(capture(productDetailsParamsSlot))
        } returns mockBuilder

        every {
            mockBuilder.setObfuscatedAccountId(any())
        } returns mockBuilder

        val isPersonalizedPriceSlot = slot<Boolean>()
        every {
            mockBuilder.setIsOfferPersonalized(capture(isPersonalizedPriceSlot))
        } returns mockBuilder

        val productId = "product_a"

        val oneTimePurchaseOfferDetails = mockOneTimePurchaseOfferDetails()
        val productDetails = mockProductDetails(
            productId = productId,
            type = inAppGoogleProductType,
            oneTimePurchaseOfferDetails = oneTimePurchaseOfferDetails,
            subscriptionOfferDetails = null
        )
        
        val storeProduct = productDetails.toInAppStoreProduct()!!
        val isPersonalizedPrice = true

        val slot = slot<BillingFlowParams>()
        every {
            mockClient.launchBillingFlow(eq(mockActivity), capture(slot))
        } answers {
            assertThat(isPersonalizedPrice).isEqualTo(isPersonalizedPriceSlot.captured)
            billingClientOKResult
        }

        billingClientStateListener!!.onBillingSetupFinished(billingClientOKResult)
        wrapper.makePurchaseAsync(
            mockActivity,
            appUserId,
            storeProduct.purchasingData,
            null,
            null,
            isPersonalizedPrice
        )
        verifyConnectionTracked()
        verify(exactly = 1) { mockDiagnosticsTracker.trackGooglePurchaseStarted("product_a", null, null, null) }
    }

    @Test
    fun `properly sets ProductDetailsParams for subscription product`() {
        mockkStatic(BillingFlowParams::class)
        mockkStatic(ProductDetailsParams::class)
        mockkStatic(BillingFlowParams.SubscriptionUpdateParams::class)

        val mockProductDetailsBuilder = mockk<ProductDetailsParams.Builder>(relaxed = true)
        every {
            ProductDetailsParams.newBuilder()
        } returns mockProductDetailsBuilder

        val tokenSlot = slot<String>()
        every {
            mockProductDetailsBuilder.setOfferToken(capture(tokenSlot))
        } returns mockProductDetailsBuilder

        val productDetailsSlot = slot<ProductDetails>()
        every {
            mockProductDetailsBuilder.setProductDetails(capture(productDetailsSlot))
        } returns mockProductDetailsBuilder

        val productId = "product_a"

        val upgradeInfo = mockReplaceSkuInfo()
        val productDetails = mockProductDetails(productId = productId, type = subsGoogleProductType)
        val storeProduct = productDetails.toStoreProduct(
            productDetails.subscriptionOfferDetails!!,
        )!!

        every {
            mockClient.launchBillingFlow(eq(mockActivity), any())
        } answers {
            billingClientOKResult
        }

        billingClientStateListener!!.onBillingSetupFinished(billingClientOKResult)
        wrapper.makePurchaseAsync(
            mockActivity,
            appUserId,
            storeProduct.subscriptionOptions!!.first().purchasingData,
            upgradeInfo,
            null
        )

        assertThat(tokenSlot.isCaptured).isTrue
        assertThat(tokenSlot.captured).isEqualTo("mock-subscription-offer-token")
        assertThat(productDetailsSlot.isCaptured).isTrue
        assertThat(productDetailsSlot.captured).isEqualTo(productDetails)
        verifyConnectionTracked()
        verify(exactly = 1) {
            mockDiagnosticsTracker.trackGooglePurchaseStarted("product_a", "product_b", false, false)
        }
    }

    @Test
    fun `properly sets ProductDetailsParams for inapp product`() {
        mockkStatic(BillingFlowParams::class)
        mockkStatic(ProductDetailsParams::class)

        val mockProductDetailsBuilder = mockk<ProductDetailsParams.Builder>(relaxed = true)
        every {
            ProductDetailsParams.newBuilder()
        } returns mockProductDetailsBuilder

        val productDetailsSlot = slot<ProductDetails>()
        every {
            mockProductDetailsBuilder.setProductDetails(capture(productDetailsSlot))
        } returns mockProductDetailsBuilder

        val productId = "product_a"

        val productDetails = mockProductDetails(
            productId = productId,
            type = inAppGoogleProductType,
            oneTimePurchaseOfferDetails = mockOneTimePurchaseOfferDetails(),
            subscriptionOfferDetails = null
        )
        val storeProduct = productDetails.toInAppStoreProduct()!!

        every {
            mockClient.launchBillingFlow(eq(mockActivity), any())
        } answers {
            billingClientOKResult
        }

        billingClientStateListener!!.onBillingSetupFinished(billingClientOKResult)
        wrapper.makePurchaseAsync(
            mockActivity,
            appUserId,
            storeProduct.purchasingData,
            null,
            null,
        )

        verify(exactly = 0) {
            mockProductDetailsBuilder.setOfferToken(any())
        }

        assertThat(productDetailsSlot.isCaptured).isTrue
        assertThat(productDetailsSlot.captured).isEqualTo(productDetails)
        verifyConnectionTracked()
        verify(exactly = 1) { mockDiagnosticsTracker.trackGooglePurchaseStarted("product_a", null, null, null) }
    }

    @Test
    fun `obfuscatedAccountId is set for non-transfer purchases`() {
        val mockBuilder = setUpForObfuscatedAccountIDTests()

        val storeProduct = createStoreProductWithoutOffers()
        wrapper.makePurchaseAsync(
            mockActivity,
            appUserId,
            storeProduct.subscriptionOptions!!.first().purchasingData,
            null,
            null,
        )

        val expectedUserId = appUserId.sha256()
        verify {
            mockBuilder.setObfuscatedAccountId(expectedUserId)
        }

        clearStaticMockk(BillingFlowParams::class)
        verifyConnectionTracked()
        verify(exactly = 1) {
            mockDiagnosticsTracker.trackGoogleQueryPurchaseHistoryRequest("subs", 0, "", Duration.ZERO)
            mockDiagnosticsTracker.trackGooglePurchaseStarted("sample_product_id", null, false, false)
        }
    }

    @Test
    fun `obfuscatedAccountId is not set for transfer purchases`() {
        val mockBuilder = setUpForObfuscatedAccountIDTests()

        val storeProduct = createStoreProductWithoutOffers()

        wrapper.makePurchaseAsync(
            mockActivity,
            appUserId,
            storeProduct.subscriptionOptions!!.first().purchasingData,
            mockReplaceSkuInfo(),
            null,
        )

        verify(exactly = 0) {
            mockBuilder.setObfuscatedAccountId(any())
        }

        clearStaticMockk(BillingFlowParams::class)
        verifyConnectionTracked()
        verify(exactly = 1) {
            mockDiagnosticsTracker.trackGooglePurchaseStarted("sample_product_id", "product_b", false, false)
        }
    }

    @Test
    fun `obfuscatedAccountId is set for transfer purchases when enabled`() {
        every { mockClient.connectionState } returns BillingClient.ConnectionState.DISCONNECTED andThen
            BillingClient.ConnectionState.CONNECTED

        val enabledWrapper = BillingWrapper(
            clientFactory = mockClientFactory,
            mainHandler = handler,
            backgroundHandler = handler,
            deviceCache = mockDeviceCache,
            diagnosticsTrackerIfEnabled = mockDiagnosticsTracker,
            purchasesStateProvider = purchasesStateProvider,
            applyObfuscatedAccountIdToSubscriptionChanges = true,
            dateProvider = mockDateProvider,
        )
        enabledWrapper.purchasesUpdatedListener = mockPurchasesListener
        enabledWrapper.startConnection()

        val mockBuilder = setUpForObfuscatedAccountIDTests()
        val storeProduct = createStoreProductWithoutOffers()

        enabledWrapper.makePurchaseAsync(
            mockActivity,
            appUserId,
            storeProduct.subscriptionOptions!!.first().purchasingData,
            mockReplaceSkuInfo(),
            null,
        )

        val expectedUserId = appUserId.sha256()
        verify {
            mockBuilder.setObfuscatedAccountId(expectedUserId)
        }

        clearStaticMockk(BillingFlowParams::class)
        verifyStartConnectionTracked(times = 2)
        verify(exactly = 1) {
            mockDiagnosticsTracker.trackGooglePurchaseStarted("sample_product_id", "product_b", false, false)
            mockDiagnosticsTracker.trackGoogleBillingSetupFinished(0, "", 0, 0L)
        }
    }

    @Test
    fun `obfuscatedAccountId is not set when the subscription is already owned`() {
        val mockBuilder = setUpForObfuscatedAccountIDTests()
        val storeProduct = createStoreProductWithoutOffers()
        mockClient.mockQueryPurchasesAsync(
            billingClientOKResult,
            billingClientOKResult,
            subPurchases = listOf(stubGooglePurchase(productIds = listOf(storeProduct.purchasingData.productId))),
        )

        wrapper.makePurchaseAsync(
            mockActivity,
            appUserId,
            storeProduct.subscriptionOptions!!.first().purchasingData,
            null,
            null,
        )

        verify(exactly = 0) {
            mockBuilder.setObfuscatedAccountId(any())
        }
        verify(exactly = 1) {
            mockClient.launchBillingFlow(any(), any())
        }

        clearStaticMockk(BillingFlowParams::class)
        verifyConnectionTracked()
        verify(exactly = 1) {
            mockDiagnosticsTracker.trackGoogleQueryPurchaseHistoryRequest("subs", 0, "", Duration.ZERO)
            mockDiagnosticsTracker.trackGooglePurchaseStarted("sample_product_id", null, false, false)
        }
    }

    @Test
    fun `obfuscatedAccountId is set when a different subscription is owned`() {
        val mockBuilder = setUpForObfuscatedAccountIDTests()
        val storeProduct = createStoreProductWithoutOffers()
        mockClient.mockQueryPurchasesAsync(
            billingClientOKResult,
            billingClientOKResult,
            subPurchases = listOf(stubGooglePurchase(productIds = listOf("other_product"))),
        )

        wrapper.makePurchaseAsync(
            mockActivity,
            appUserId,
            storeProduct.subscriptionOptions!!.first().purchasingData,
            null,
            null,
        )

        verify {
            mockBuilder.setObfuscatedAccountId(appUserId.sha256())
        }

        clearStaticMockk(BillingFlowParams::class)
        verifyConnectionTracked()
        verify(exactly = 1) {
            mockDiagnosticsTracker.trackGoogleQueryPurchaseHistoryRequest("subs", 0, "", Duration.ZERO)
            mockDiagnosticsTracker.trackGooglePurchaseStarted("sample_product_id", null, false, false)
        }
    }

    @Test
    fun `obfuscatedAccountId is set when querying owned purchases fails`() {
        val mockBuilder = setUpForObfuscatedAccountIDTests()
        val storeProduct = createStoreProductWithoutOffers()
        mockClient.mockQueryPurchasesAsync(
            BillingClient.BillingResponseCode.DEVELOPER_ERROR.buildResult(),
            billingClientOKResult,
            subPurchases = emptyList(),
        )

        wrapper.makePurchaseAsync(
            mockActivity,
            appUserId,
            storeProduct.subscriptionOptions!!.first().purchasingData,
            null,
            null,
        )

        verify {
            mockBuilder.setObfuscatedAccountId(appUserId.sha256())
        }
        verify(exactly = 1) {
            mockClient.launchBillingFlow(any(), any())
        }

        clearStaticMockk(BillingFlowParams::class)
        verifyConnectionTracked()
        verify(exactly = 1) {
            mockDiagnosticsTracker.trackGoogleQueryPurchaseHistoryRequest("subs", 5, "", Duration.ZERO)
            mockDiagnosticsTracker.trackGooglePurchaseStarted("sample_product_id", null, false, false)
        }
    }

    @Test
    fun `purchase still launches when querying owned purchases fails with BILLING_UNAVAILABLE`() {
        val mockBuilder = setUpForObfuscatedAccountIDTests()
        val storeProduct = createStoreProductWithoutOffers()
        mockClient.mockQueryPurchasesAsync(
            BillingClient.BillingResponseCode.BILLING_UNAVAILABLE.buildResult(),
            billingClientOKResult,
            subPurchases = emptyList(),
        )

        wrapper.makePurchaseAsync(
            mockActivity,
            appUserId,
            storeProduct.subscriptionOptions!!.first().purchasingData,
            null,
            null,
        )

        verify {
            mockBuilder.setObfuscatedAccountId(appUserId.sha256())
        }
        verify(exactly = 1) {
            mockClient.launchBillingFlow(any(), any())
        }
        verify(exactly = 0) {
            mockPurchasesListener.onPurchasesFailedToUpdate(any())
        }

        clearStaticMockk(BillingFlowParams::class)
        verifyConnectionTracked()
        verify(exactly = 1) { mockDiagnosticsTracker.trackGoogleQueryPurchaseHistoryRequest("subs", 3, "", Duration.ZERO) }
        verify(exactly = 1) { mockDiagnosticsTracker.trackGooglePurchaseStarted("sample_product_id", null, false, false) }
    }

    @Test
    fun `purchase still launches when querying owned purchases fails with ITEM_ALREADY_OWNED`() {
        val mockBuilder = setUpForObfuscatedAccountIDTests()
        val storeProduct = createStoreProductWithoutOffers()
        mockClient.mockQueryPurchasesAsync(
            BillingClient.BillingResponseCode.ITEM_ALREADY_OWNED.buildResult(),
            billingClientOKResult,
            subPurchases = emptyList(),
        )

        wrapper.makePurchaseAsync(
            mockActivity,
            appUserId,
            storeProduct.subscriptionOptions!!.first().purchasingData,
            null,
            null,
        )

        verify {
            mockBuilder.setObfuscatedAccountId(appUserId.sha256())
        }
        verify(exactly = 1) {
            mockClient.launchBillingFlow(any(), any())
        }
        verify(exactly = 0) {
            mockPurchasesListener.onPurchasesFailedToUpdate(any())
        }

        clearStaticMockk(BillingFlowParams::class)
        verifyConnectionTracked()
        verify(exactly = 1) { mockDiagnosticsTracker.trackGoogleQueryPurchaseHistoryRequest("subs", 7, "", Duration.ZERO) }
        verify(exactly = 1) { mockDiagnosticsTracker.trackGooglePurchaseStarted("sample_product_id", null, false, false) }
    }

    @Test
    fun `obfuscatedAccountId is set for owned subscription when applying to subscription changes is enabled`() {
        every { mockClient.connectionState } returns BillingClient.ConnectionState.DISCONNECTED andThen
            BillingClient.ConnectionState.CONNECTED

        val enabledWrapper = BillingWrapper(
            clientFactory = mockClientFactory,
            mainHandler = handler,
            backgroundHandler = handler,
            deviceCache = mockDeviceCache,
            diagnosticsTrackerIfEnabled = mockDiagnosticsTracker,
            purchasesStateProvider = purchasesStateProvider,
            applyObfuscatedAccountIdToSubscriptionChanges = true,
            dateProvider = mockDateProvider,
        )
        enabledWrapper.purchasesUpdatedListener = mockPurchasesListener
        enabledWrapper.startConnection()

        val mockBuilder = setUpForObfuscatedAccountIDTests()
        val storeProduct = createStoreProductWithoutOffers()

        enabledWrapper.makePurchaseAsync(
            mockActivity,
            appUserId,
            storeProduct.subscriptionOptions!!.first().purchasingData,
            null,
            null,
        )

        verify {
            mockBuilder.setObfuscatedAccountId(appUserId.sha256())
        }
        verify(exactly = 0) {
            mockClient.queryPurchasesAsync(any<QueryPurchasesParams>(), any())
        }

        clearStaticMockk(BillingFlowParams::class)
        verifyStartConnectionTracked(times = 2)
        verify(exactly = 1) {
            mockDiagnosticsTracker.trackGooglePurchaseStarted("sample_product_id", null, false, false)
            mockDiagnosticsTracker.trackGoogleBillingSetupFinished(0, "", 0, 0L)
        }
    }

    @Test
    fun `one time purchases do not query owned purchases`() {
        val mockBuilder = setUpForObfuscatedAccountIDTests()
        every { mockBuilder.setObfuscatedAccountId(any()) } returns mockBuilder
        val productDetails = mockProductDetails(
            productId = "product_a",
            type = inAppGoogleProductType,
            oneTimePurchaseOfferDetails = mockOneTimePurchaseOfferDetails(),
            subscriptionOfferDetails = null,
        )
        val storeProduct = productDetails.toInAppStoreProduct()!!

        wrapper.makePurchaseAsync(
            mockActivity,
            appUserId,
            storeProduct.purchasingData,
            null,
            null,
        )

        verify {
            mockBuilder.setObfuscatedAccountId(appUserId.sha256())
        }
        verify(exactly = 0) {
            mockClient.queryPurchasesAsync(any<QueryPurchasesParams>(), any())
        }

        clearStaticMockk(BillingFlowParams::class)
        verifyConnectionTracked()
        verify(exactly = 1) { mockDiagnosticsTracker.trackGooglePurchaseStarted("product_a", null, null, null) }
    }

    @Test
    fun defersBillingFlowIfNotConnected() {
        every {
            mockClient.launchBillingFlow(any(), any())
        } returns billingClientOKResult

        every { mockClient.connectionState } returns BillingClient.ConnectionState.DISCONNECTED

        val storeProduct = createStoreProductWithoutOffers()

        wrapper.makePurchaseAsync(
            mockActivity,
            appUserId,
            storeProduct.subscriptionOptions!!.first().purchasingData,
            mockReplaceSkuInfo(),
            null,
        )

        verify(exactly = 0) {
            mockClient.launchBillingFlow(eq(mockActivity), any())
        }

        every { mockClient.connectionState } returns BillingClient.ConnectionState.CONNECTED

        billingClientStateListener!!.onBillingSetupFinished(billingClientOKResult)

        verify(exactly = 1) {
            mockClient.launchBillingFlow(eq(mockActivity), any())
        }
        verifyStartConnectionTracked(times = 2)
        verify(exactly = 1) {
            mockDiagnosticsTracker.trackGoogleBillingSetupFinished(0, "", 1, 0L)
            mockDiagnosticsTracker.trackGooglePurchaseStarted("sample_product_id", "product_b", false, false)
        }
    }

    @Test
    fun callsLaunchFlowFromMainThread() {
        every {
            mockClient.launchBillingFlow(any(), any())
        } returns billingClientOKResult

        every { mockClient.connectionState } returns BillingClient.ConnectionState.DISCONNECTED

        val storeProduct = createStoreProductWithoutOffers()

        wrapper.makePurchaseAsync(
            mockActivity,
            appUserId,
            storeProduct.subscriptionOptions!!.first().purchasingData,
            mockReplaceSkuInfo(),
            null,
        )

        // ensure calls to startConnection - 1 happens in setup, 1 more here
        verify(exactly = 2) {
            handler.postDelayed(any(), 0L)
        }

        every { mockClient.connectionState } returns BillingClient.ConnectionState.CONNECTED

        billingClientStateListener!!.onBillingSetupFinished(billingClientOKResult)

        // ensure calls to launchBillingFlow - 1 in setup, 1 here
        verify(exactly = 2) {
            handler.post(any())
        }
        verifyStartConnectionTracked(times = 2)
        verify(exactly = 1) {
            mockDiagnosticsTracker.trackGoogleBillingSetupFinished(0, "", 1, 0L)
            mockDiagnosticsTracker.trackGooglePurchaseStarted("sample_product_id", "product_b", false, false)
        }
    }

    @Test
    fun `subscription purchase fails if subscription option is not GoogleSubscriptionOption`() {
        val slot = slot<PurchasesError>()

        every {
            mockPurchasesListener.onPurchasesFailedToUpdate(capture(slot))
        } just Runs

        val nonGoogleSubscriptionOption = object : SubscriptionOption {
            override val id: String
                get() = "subscriptionOption"
            override val pricingPhases: List<PricingPhase>
                get() = listOf(PricingPhase(
                    billingPeriod = Period.create("P1M"),
                    recurrenceMode = RecurrenceMode.INFINITE_RECURRING,
                    billingCycleCount = 0,
                    price = Price(
                        formatted = "",
                        amountMicros = 0L,
                        currencyCode = "",
                    )
                ))
            override val tags: List<String>
                get() = emptyList()
            override val presentedOfferingIdentifier: String?
                get() = presentedOfferingContext?.offeringIdentifier
            override val presentedOfferingContext: PresentedOfferingContext?
                get() = null

            override val purchasingData: PurchasingData
                get() = object: PurchasingData {
                    override val productId: String
                        get() = ""
                    override val productType: ProductType
                        get() = ProductType.SUBS
                }

            override val installmentsInfo: InstallmentsInfo?
                get() = null
        }

        wrapper.makePurchaseAsync(
            mockActivity,
            appUserId,
            nonGoogleSubscriptionOption.purchasingData,
            mockReplaceSkuInfo(),
            null,
        )

        verify(exactly = 0) {
            mockClient.launchBillingFlow(any(), any())
        }

        assertThat(slot.isCaptured).isTrue
        assertThat(slot.captured.code).isEqualTo(PurchasesErrorCode.UnknownError)
        verifyStartConnectionTracked()
    }

    @Test
    fun `purchase fails if store product is not GoogleStoreProduct`() {
        val purchasingData = object: PurchasingData {
            override val productId: String
                get() = ""
            override val productType: ProductType
                get() = ProductType.SUBS
        }

        val storeProduct = object : StoreProduct {
            override val id: String
                get() = "mock-sku"
            override val type: ProductType
                get() = ProductType.SUBS
            override val price: Price
                get() = Price("$0.00", 0, "USD")
            override val name: String
                get() = ""
            override val title: String
                get() = ""
            override val description: String
                get() = ""
            override val period: Period?
                get() = null
            override val subscriptionOptions: SubscriptionOptions
                get() = SubscriptionOptions(listOf(defaultOption))
            override val defaultOption: SubscriptionOption
                get() = object : SubscriptionOption {
                    override val id: String
                        get() = ""
                    override val pricingPhases: List<PricingPhase>
                        get() = emptyList()
                    override val tags: List<String>
                        get() = emptyList()
                    override val presentedOfferingIdentifier: String?
                        get() = presentedOfferingContext?.offeringIdentifier
                    override val presentedOfferingContext: PresentedOfferingContext?
                        get() = null
                    override val purchasingData: PurchasingData
                        get() = purchasingData
                    override val installmentsInfo: InstallmentsInfo?
                        get() = null
                }
            override val purchasingData: PurchasingData
                get() = purchasingData
            override val presentedOfferingIdentifier: String?
                get() = presentedOfferingContext?.offeringIdentifier
            override val presentedOfferingContext: PresentedOfferingContext?
                get() = null

            @Deprecated("Replaced with id", replaceWith = ReplaceWith("id"))
            override val sku: String
                get() = id

            override fun copyWithOfferingId(offeringId: String): StoreProduct {
                return this // this is wrong, just doing for test
            }

            override fun copyWithPresentedOfferingContext(presentedOfferingContext: PresentedOfferingContext?): StoreProduct {
                return this // this is wrong, just doing for test
            }

            override fun formattedPricePerMonth(locale: Locale): String? {
                error("not implemented")
            }
        }

        val slot = slot<PurchasesError>()

        every {
            mockPurchasesListener.onPurchasesFailedToUpdate(capture(slot))
        } just Runs

        wrapper.makePurchaseAsync(
            mockActivity,
            appUserId,
            storeProduct.subscriptionOptions.first().purchasingData,
            mockReplaceSkuInfo(),
            null,
        )

        verify(exactly = 0) {
            mockClient.launchBillingFlow(any(), any())
        }

        assertThat(slot.isCaptured).isTrue
        assertThat(slot.captured.code).isEqualTo(PurchasesErrorCode.UnknownError)
        verifyStartConnectionTracked()
    }

    @Test
    fun purchasesUpdatedCallsAreForwarded() {
        val purchases = listOf(stubGooglePurchase())
        val slot = slot<List<StoreTransaction>>()
        every {
            mockPurchasesListener.onPurchasesUpdated(capture(slot))
        } just Runs

        mockClient.mockQueryPurchasesAsync(
            billingClientOKResult,
            billingClientOKResult,
            purchases,
            emptyList()
        )

        purchasesUpdatedListener!!.onPurchasesUpdated(billingClientOKResult, purchases)

        assertThat(slot.captured.size).isOne
        verifyStartConnectionTracked()
        verify(exactly = 1) {
            mockDiagnosticsTracker.trackGooglePurchaseUpdateReceived(
                listOf("com.revenuecat.lifetime"), listOf("PURCHASED"), 0, "",
            )
            mockDiagnosticsTracker.trackGoogleQueryPurchasesRequest(
                "subs", 0, "", Duration.ZERO, listOf("com.revenuecat.lifetime"),
            )
        }
    }

    @Test
    fun `purchasesUpdatedCalls call the error callback if result is ok but with a null purchase`() {
        every {
            mockPurchasesListener.onPurchasesFailedToUpdate(any())
        } just Runs
        purchasesUpdatedListener!!.onPurchasesUpdated(
            BillingClient.BillingResponseCode.OK.buildResult(),
            null
        )
        verify(exactly = 0) {
            mockPurchasesListener.onPurchasesUpdated(any())
        }
        verify {
            mockPurchasesListener.onPurchasesFailedToUpdate(any())
        }
        verifyStartConnectionTracked()
        verify(exactly = 1) { mockDiagnosticsTracker.trackGooglePurchaseUpdateReceived(null, null, 0, "") }
    }

    @Test
    fun purchaseUpdateFailedCalledIfNotOK() {
        every {
            mockPurchasesListener.onPurchasesFailedToUpdate(any())
        } just Runs
        purchasesUpdatedListener!!.onPurchasesUpdated(
            BillingClient.BillingResponseCode.FEATURE_NOT_SUPPORTED.buildResult(),
            null
        )
        verify(exactly = 0) {
            mockPurchasesListener.onPurchasesUpdated(any())
        }
        verify {
            mockPurchasesListener.onPurchasesFailedToUpdate(any())
        }
        verifyStartConnectionTracked()
        verify(exactly = 1) { mockDiagnosticsTracker.trackGooglePurchaseUpdateReceived(null, null, -2, "") }
    }

    @Test
    fun `calling billing close() sets purchasesUpdatedListener to null and disconnects from BillingClient`() {
        every {
            mockClient.endConnection()
        } just Runs
        every {
            mockClient.connectionState
        } returns BillingClient.ConnectionState.CONNECTED

        wrapper.close()
        verify {
            mockClient.endConnection()
        }
        assert(wrapper.purchasesUpdatedListener == null)
        verifyStartConnectionTracked()
    }

    @Test
    fun whenSettingListenerStartConnection() {
        verify {
            mockClient.startConnection(any())
        }

        assertThat(wrapper.purchasesUpdatedListener).isNotNull
        verifyStartConnectionTracked()
    }

    @Test
    fun whenExecutingRequestAndThereIsNoListenerDoNotTryToStartConnection() {
        every {
            mockClient.endConnection()
        } just Runs
        wrapper.purchasesUpdatedListener = null
        wrapper.consumePurchase(
            token = "token",
            initiationSource = PostReceiptInitiationSource.UNSYNCED_ACTIVE_PURCHASES,
        ) { }

        verify(exactly = 1) { // Just the original connection
            mockClient.startConnection(any())
        }
        verifyStartConnectionTracked()
    }

    @Test
    fun closingBillingClientAfterEndingConnection() {
        every {
            mockClient.endConnection()
        } just Runs
        every {
            mockClient.connectionState
        } returns BillingClient.ConnectionState.CONNECTED

        wrapper.close()

        assertThat<BillingClient>(wrapper.billingClient).isNull()
        verifyStartConnectionTracked()
    }

    @Test
    fun newBillingClientIsCreatedWhenSettingListener() {
        wrapper.purchasesUpdatedListener = mockPurchasesListener

        assertThat<BillingClient>(wrapper.billingClient).isNotNull
        verifyStartConnectionTracked()
    }

    @Test
    fun `calling close before setup finishes doesn't crash`() {
        every {
            mockClient.connectionState
        } returns BillingClient.ConnectionState.DISCONNECTED

        wrapper.queryProductDetailsAsync(
            ProductType.SUBS,
            setOf("product_a"),
            {},
            {
                fail("shouldn't be an error")
            })

        wrapper.purchasesUpdatedListener = null
        wrapper.onBillingSetupFinished(billingClientOKResult)
        verifyStartConnectionTracked(times = 2)
        verify(exactly = 1) { mockDiagnosticsTracker.trackGoogleBillingSetupFinished(0, "", 1, 0L) }
    }

    @Test
    fun `calling close before purchase completes doesn't crash`() {
        every {
            mockClient.connectionState
        } returns BillingClient.ConnectionState.DISCONNECTED

        wrapper.purchasesUpdatedListener = null
        wrapper.onPurchasesUpdated(BillingClient.BillingResponseCode.DEVELOPER_ERROR.buildResult(), emptyList())
        verifyStartConnectionTracked()
        verify(exactly = 1) { mockDiagnosticsTracker.trackGooglePurchaseUpdateReceived(listOf(), listOf(), 5, "") }
    }

    @Test
    fun `calling end connection before client is ready ends connection`() {
        every {
            mockClient.connectionState
        } returns BillingClient.ConnectionState.DISCONNECTED

        wrapper.close()
        verify {
            mockClient.endConnection()
        }
        verifyStartConnectionTracked()
    }

    @Test
    fun `on successfully connected billing client, listener is called`() {
        billingClientStateListener!!.onBillingSetupFinished(billingClientOKResult)
        assertThat(onConnectedCount).isEqualTo(1)
        verifyConnectionTracked()
    }

    @Test
    fun `Presented offering is properly forwarded`() {
        every {
            mockClient.launchBillingFlow(any(), any())
        } returns billingClientOKResult

        val productDetails = mockProductDetails(productId = "product_a")
        val storeProduct = productDetails.toStoreProduct(
            productDetails.subscriptionOfferDetails!!
        )!!

        billingClientStateListener!!.onBillingSetupFinished(billingClientOKResult)
        val expectedOfferingId = "offering_a"
        wrapper.makePurchaseAsync(
            mockActivity,
            appUserId,
            storeProduct.subscriptionOptions!!.first().purchasingData,
            null,
            PresentedOfferingContext(expectedOfferingId)
        )

        val purchases = listOf(stubGooglePurchase(productIds = listOf("product_a")))

        val slot = slot<List<StoreTransaction>>()
        every {
            mockPurchasesListener.onPurchasesUpdated(capture(slot))
        } just Runs

        purchasesUpdatedListener!!.onPurchasesUpdated(billingClientOKResult, purchases)

        assertThat(slot.captured.size).isOne
        assertThat(slot.captured[0].presentedOfferingIdentifier).isEqualTo(expectedOfferingId)
        assertThat(slot.captured[0].presentedOfferingContext?.offeringIdentifier).isEqualTo(expectedOfferingId)
        verifyConnectionTracked()
        verify(exactly = 1) {
            mockDiagnosticsTracker.trackGoogleQueryPurchaseHistoryRequest("subs", 0, "", Duration.ZERO)
            mockDiagnosticsTracker.trackGooglePurchaseStarted("product_a", null, false, false)
            mockDiagnosticsTracker.trackGooglePurchaseUpdateReceived(listOf("product_a"), listOf("PURCHASED"), 0, "")
        }
    }

    @Test
    fun `subscriptionOptionId is properly forwarded`() {
        every {
            mockClient.launchBillingFlow(any(), any())
        } returns billingClientOKResult

        val productDetails = mockProductDetails(productId = "product_a")
        val storeProduct = productDetails.toStoreProduct(
            productDetails.subscriptionOfferDetails!!
        )!!

        billingClientStateListener!!.onBillingSetupFinished(billingClientOKResult)
        val subscriptionOption = storeProduct.subscriptionOptions!!.first()
        wrapper.makePurchaseAsync(
            mockActivity,
            appUserId,
            subscriptionOption.purchasingData,
            null,
            PresentedOfferingContext("offering_a"),
        )

        val purchases = listOf(stubGooglePurchase(productIds = listOf("product_a")))

        val slot = slot<List<StoreTransaction>>()
        every {
            mockPurchasesListener.onPurchasesUpdated(capture(slot))
        } just Runs

        purchasesUpdatedListener!!.onPurchasesUpdated(billingClientOKResult, purchases)

        assertThat(slot.captured.size).isOne
        assertThat(slot.captured[0].subscriptionOptionId).isEqualTo(subscriptionOption.id)
        verifyConnectionTracked()
        verify(exactly = 1) {
            mockDiagnosticsTracker.trackGoogleQueryPurchaseHistoryRequest("subs", 0, "", Duration.ZERO)
            mockDiagnosticsTracker.trackGooglePurchaseStarted("product_a", null, false, false)
            mockDiagnosticsTracker.trackGooglePurchaseUpdateReceived(listOf("product_a"), listOf("PURCHASED"), 0, "")
        }
    }

    @Test
    fun `installment plan details are properly forwarded`() {
        val productDetails = mockProductDetails(subscriptionOfferDetails = listOf(
            mockSubscriptionOfferDetails(installmentDetails = mockInstallmentPlandetails())
        ))
        val storeProduct = productDetails.toStoreProduct(
            productDetails.subscriptionOfferDetails!!
        )!!
        assertThat(storeProduct.subscriptionOptions?.size).isOne
        val subscriptionOption = storeProduct.subscriptionOptions!!.first()
        assertThat(subscriptionOption.installmentsInfo).isNotNull
        assertThat(subscriptionOption.installmentsInfo?.commitmentPaymentsCount).isEqualTo(3)
        assertThat(subscriptionOption.installmentsInfo?.renewalCommitmentPaymentsCount).isEqualTo(1)
        verifyStartConnectionTracked()
    }

    @Test
    fun `When building the BillingClient enabledPendingPurchases for OTP and prepaid are called`() {
        val context = mockk<Context>()
        mockkStatic(BillingClient::class)
        mockkStatic(PendingPurchasesParams::class)
        val mockBuilder = mockk<BillingClient.Builder>(relaxed = true)
        every { mockBuilder.enablePendingPurchases(any()) } returns mockBuilder
        every { mockBuilder.setListener(any()) } returns mockBuilder
        every { mockBuilder.enableAutoServiceReconnection() } returns mockBuilder
        every {
            BillingClient.newBuilder(context)
        } returns mockBuilder
        val mockPendingParamsBuilder = mockk<PendingPurchasesParams.Builder>(relaxed = true)
        val mockPendingParams = mockk<PendingPurchasesParams>()
        every {
            PendingPurchasesParams.newBuilder()
        } returns mockPendingParamsBuilder
        every {
            mockPendingParamsBuilder.enableOneTimeProducts()
        } returns mockPendingParamsBuilder
        every {
            mockPendingParamsBuilder.enablePrepaidPlans()
        } returns mockPendingParamsBuilder
        every {
            mockPendingParamsBuilder.build()
        } returns mockPendingParams
        BillingWrapper.ClientFactory(context, pendingTransactionsForPrepaidPlansEnabled = true).buildClient(mockk())

        verify(exactly = 1) {
            mockPendingParamsBuilder.enableOneTimeProducts()
        }
        verify(exactly = 1) {
            mockPendingParamsBuilder.enablePrepaidPlans()
        }
        verify(exactly = 1) {
            mockBuilder.enablePendingPurchases(mockPendingParams)
            mockBuilder.enableAutoServiceReconnection()
        }
        verifyStartConnectionTracked()
    }

    @Test
    fun `Can disable pending prepaid subs`() {
        val context = mockk<Context>()
        mockkStatic(BillingClient::class)
        mockkStatic(PendingPurchasesParams::class)
        val mockBuilder = mockk<BillingClient.Builder>(relaxed = true)
        every { mockBuilder.enablePendingPurchases(any()) } returns mockBuilder
        every { mockBuilder.setListener(any()) } returns mockBuilder
        every { mockBuilder.enableAutoServiceReconnection() } returns mockBuilder
        every {
            BillingClient.newBuilder(context)
        } returns mockBuilder
        val mockPendingParamsBuilder = mockk<PendingPurchasesParams.Builder>(relaxed = true)
        val mockPendingParams = mockk<PendingPurchasesParams>()
        every {
            PendingPurchasesParams.newBuilder()
        } returns mockPendingParamsBuilder
        every {
            mockPendingParamsBuilder.enableOneTimeProducts()
        } returns mockPendingParamsBuilder
        every {
            mockPendingParamsBuilder.enablePrepaidPlans()
        } returns mockPendingParamsBuilder
        every {
            mockPendingParamsBuilder.build()
        } returns mockPendingParams
        BillingWrapper.ClientFactory(context, pendingTransactionsForPrepaidPlansEnabled = false).buildClient(mockk())

        verify(exactly = 1) {
            mockPendingParamsBuilder.enableOneTimeProducts()
        }
        verify(exactly = 0) {
            mockPendingParamsBuilder.enablePrepaidPlans()
        }
        verify(exactly = 1) {
            mockBuilder.enablePendingPurchases(mockPendingParams)
            mockBuilder.enableAutoServiceReconnection()
        }
        verifyStartConnectionTracked()
    }

    @Test
    fun `if billing setup returns recoverable error code, will try to reconnect with exponential backoff`() {
        val reconnectRunnables = mutableListOf<Runnable>()
        val reconnectDelays = mutableListOf<Long>()
        every {
            handler.postDelayed(capture(reconnectRunnables), capture(reconnectDelays))
        } returns true

        val recoverableErrorCodes = listOf(
            BillingClient.BillingResponseCode.ERROR,
            BillingClient.BillingResponseCode.SERVICE_UNAVAILABLE,
            BillingClient.BillingResponseCode.USER_CANCELED,
            BillingClient.BillingResponseCode.SERVICE_DISCONNECTED,
            BillingClient.BillingResponseCode.NETWORK_ERROR,
        ) + List(7) { BillingClient.BillingResponseCode.ERROR }
        val expectedDelays = listOf(
            1_000L,
            2_000L,
            4_000L,
            8_000L,
            16_000L,
            32_000L,
            64_000L,
            128_000L,
            256_000L,
            512_000L,
            900_000L,
            900_000L,
        )

        for (errorCode in recoverableErrorCodes) {
            wrapper.onBillingSetupFinished(errorCode.buildResult())
            reconnectRunnables.last().run()
        }

        assertThat(reconnectDelays).containsExactlyElementsOf(expectedDelays)
        verifyStartConnectionTracked()
        verify(exactly = 1) {
            mockDiagnosticsTracker.trackGoogleBillingSetupFinished(2, "", 0, 0L)
            mockDiagnosticsTracker.trackGoogleBillingSetupFinished(1, "", 0, 0L)
            mockDiagnosticsTracker.trackGoogleBillingSetupFinished(-1, "", 0, 0L)
            mockDiagnosticsTracker.trackGoogleBillingSetupFinished(12, "", 0, 0L)
        }
        verify(exactly = 8) { mockDiagnosticsTracker.trackGoogleBillingSetupFinished(6, "", 0, 0L) }
    }

    @Test
    fun `if billing setup returns code that doesnt merit retry, will not try to reconnect`() {
        every {
            handler.postDelayed(any(), any())
        } returns true

        val errorCodes = listOf(
            BillingClient.BillingResponseCode.OK,
            BillingClient.BillingResponseCode.FEATURE_NOT_SUPPORTED,
            BillingClient.BillingResponseCode.BILLING_UNAVAILABLE,
            BillingClient.BillingResponseCode.ITEM_UNAVAILABLE,
            BillingClient.BillingResponseCode.ITEM_ALREADY_OWNED,
            BillingClient.BillingResponseCode.ITEM_NOT_OWNED,
            BillingClient.BillingResponseCode.DEVELOPER_ERROR
        )
        for (errorCode in errorCodes) {
            wrapper.onBillingSetupFinished(errorCode.buildResult())
        }
        verify(exactly = 1) { handler.postDelayed(any(), any()) }
        verifyConnectionTracked()
        verify(exactly = 1) {
            mockDiagnosticsTracker.trackGoogleBillingSetupFinished(-2, "", 0, 0L)
            mockDiagnosticsTracker.trackGoogleBillingSetupFinished(3, "", 0, 0L)
            mockDiagnosticsTracker.trackGoogleBillingSetupFinished(4, "", 0, 0L)
            mockDiagnosticsTracker.trackGoogleBillingSetupFinished(7, "", 0, 0L)
            mockDiagnosticsTracker.trackGoogleBillingSetupFinished(8, "", 0, 0L)
            mockDiagnosticsTracker.trackGoogleBillingSetupFinished(5, "", 0, 0L)
        }
    }

    @Test
    fun `normalizing Google purchase returns correct product ID and null store user ID`() {
        val expectedProductID = "expectedProductID"

        var receivedProductID: String? = null

        wrapper.normalizePurchaseData(
            expectedProductID,
            "purchaseToken",
            "nothingshouldbepassedherebutjustincase",
            { normalizedProductID ->
                receivedProductID = normalizedProductID
            },
            {
                fail("shouldn't be an error")
            }
        )

        assertThat(receivedProductID).isEqualTo(expectedProductID)
        verifyStartConnectionTracked()
    }

    // region diagnostics tracking

    @Test
    fun `trackProductDetailsNotSupported is called when receiving a FEATURE_NOT_SUPPORTED error from isFeatureSupported after setup`() {
        val featureSlot = slot<String>()
        every {
            mockClient.isFeatureSupported(capture(featureSlot))
        } returns BillingClient.BillingResponseCode.FEATURE_NOT_SUPPORTED.buildResult()
        billingClientStateListener!!.onBillingSetupFinished(billingClientOKResult)
        verify(exactly = 1) {
            mockDiagnosticsTracker.trackProductDetailsNotSupported(
                billingResponseCode = -2,
                billingDebugMessage = ""
            )
        }
        verifyConnectionTracked()
    }

    @Test
    fun `startConnection tracks diagnostics call with correct parameters`() {
        // Arrange, Act, Assert
        // Our test setup() method calls startConnection().
        verify(exactly = 1) { mockDiagnosticsTracker.trackGoogleBillingStartConnection() }
    }

    @Test
    fun `onBillingSetupFinished tracks diagnostics using monotonic connection duration`() {
        // Arrange
        every { mockClient.queryProductDetailsAsync(any(), any()) } just runs
        // BillingClient is not connected, to check pendingRequestCount.
        every { mockClient.connectionState } returns BillingClient.ConnectionState.DISCONNECTED
        val billingResult = BillingResult.newBuilder()
            .setResponseCode(BillingClient.BillingResponseCode.OK)
            .setDebugMessage("test-debug-message")
            .build()
        val expectedResponseCode = billingResult.responseCode
        val expectedDebugMessage = billingResult.debugMessage
        // We expect this to be capped at 100, even though we have 200 pending requests.
        val expectedPendingRequestCount = 100

        // Act
        repeat(200) {
            wrapper.queryProductDetailsAsync(
                productType = ProductType.SUBS,
                productIds = setOf("product_a"),
                onReceive = { },
                onError = { fail("shouldn't be an error") }
            )
        }
        connectionClockMillis = 2500
        every { mockDateProvider.now } returns Date(0)
        wrapper.onBillingSetupFinished(billingResult)

        // Assert
        verify(exactly = 1) {
            mockDiagnosticsTracker.trackGoogleBillingSetupFinished(
                responseCode = expectedResponseCode,
                debugMessage = expectedDebugMessage,
                pendingRequestCount = expectedPendingRequestCount,
                connectionDurationMillis = 2500L,
            )
        }
        verifyStartConnectionTracked(times = 201)
    }

    @Test
    fun `onBillingServiceDisconnected tracks diagnostics call with correct parameters`() {
        // Arrange, Act
        wrapper.onBillingServiceDisconnected()

        // Assert
        verify(exactly = 1) { mockDiagnosticsTracker.trackGoogleBillingServiceDisconnected() }
        verifyStartConnectionTracked()
    }

    @Test
    fun `make a purchase tracks start purchase event`() {
        every {
            mockClient.launchBillingFlow(any(), any())
        } returns billingClientOKResult

        val storeProduct = createStoreProductWithoutOffers()
        val purchasingData = storeProduct.subscriptionOptions!!.first().purchasingData
        val replaceSkuInfo = mockReplaceSkuInfo()

        billingClientStateListener!!.onBillingSetupFinished(billingClientOKResult)
        wrapper.makePurchaseAsync(
            mockActivity,
            appUserId,
            purchasingData,
            replaceSkuInfo,
            PresentedOfferingContext("offering_a"),
        )

        verify(exactly = 1) {
            mockDiagnosticsTracker.trackGooglePurchaseStarted(
                productId = purchasingData.productId,
                oldProductId = replaceSkuInfo.oldPurchase.productIds.first(),
                hasIntroTrial = false,
                hasIntroPrice = false,
            )
        }
        verifyConnectionTracked()
    }

    @Test
    fun `tracks purchase update received event`() {
        val purchases = listOf(stubGooglePurchase())
        every {
            mockPurchasesListener.onPurchasesUpdated(any())
        } just Runs

        mockClient.mockQueryPurchasesAsync(
            billingClientOKResult,
            billingClientOKResult,
            purchases,
            emptyList()
        )

        purchasesUpdatedListener!!.onPurchasesUpdated(billingClientOKResult, purchases)

        verify(exactly = 1) {
            mockDiagnosticsTracker.trackGooglePurchaseUpdateReceived(
                productIds = listOf(purchases.first().firstProductId),
                purchaseStatuses = listOf("PURCHASED"),
                billingResponseCode = BillingClient.BillingResponseCode.OK,
                billingDebugMessage = "",
            )
        }

        verifyStartConnectionTracked()
        verify(exactly = 1) {
            mockDiagnosticsTracker.trackGoogleQueryPurchasesRequest(
                "subs", 0, "", Duration.ZERO, listOf("com.revenuecat.lifetime"),
            )
        }
    }

    // endregion diagnostics tracking

    // region queryPurchases purchase context attachment

    @Test
    fun `queryPurchases attaches cached presented offering context when purchase time is at or after initiation date`() {
        val productId = "com.revenuecat.lifetime"
        val presentedOfferingContext = PresentedOfferingContext("offering_a")
        val initiationDate = Date(timestamp0)
        val purchaseTime = timestamp123

        wrapper.purchaseContext[productId] = PurchaseContext(
            ProductType.SUBS,
            presentedOfferingContext,
            null,
            null,
            null,
            initiationDate,
        )

        val purchase = stubGooglePurchase(productIds = listOf(productId), purchaseTime = purchaseTime)
        mockClient.mockQueryPurchasesAsync(
            billingClientOKResult,
            billingClientOKResult,
            listOf(purchase),
            emptyList(),
        )

        var purchasesByHashedToken: Map<String, StoreTransaction>? = null
        wrapper.queryPurchases(
            appUserID = appUserId,
            onSuccess = { purchasesByHashedToken = it },
            onError = { fail("should be a success") },
        )

        assertThat(purchasesByHashedToken).isNotNull
        val transaction = purchasesByHashedToken!!.values.first()
        assertThat(transaction.presentedOfferingContext).isEqualTo(presentedOfferingContext)
    }

    @Test
    fun `queryPurchases does not attach cached presented offering context when purchase time is before initiation date`() {
        val productId = "com.revenuecat.lifetime"
        val initiationDate = Date(timestamp123)
        val purchaseTime = timestamp0

        wrapper.purchaseContext[productId] = PurchaseContext(
            ProductType.SUBS,
            PresentedOfferingContext("offering_a"),
            null,
            null,
            null,
            initiationDate,
        )

        val purchase = stubGooglePurchase(productIds = listOf(productId), purchaseTime = purchaseTime)
        mockClient.mockQueryPurchasesAsync(
            billingClientOKResult,
            billingClientOKResult,
            listOf(purchase),
            emptyList(),
        )

        var purchasesByHashedToken: Map<String, StoreTransaction>? = null
        wrapper.queryPurchases(
            appUserID = appUserId,
            onSuccess = { purchasesByHashedToken = it },
            onError = { fail("should be a success") },
        )

        assertThat(purchasesByHashedToken).isNotNull
        val transaction = purchasesByHashedToken!!.values.first()
        assertThat(transaction.presentedOfferingContext).isNull()
    }

    @Test
    fun `queryPurchases returns transaction unchanged when no cached purchase context exists`() {
        val productId = "com.revenuecat.lifetime"
        val purchase = stubGooglePurchase(productIds = listOf(productId), purchaseTime = timestamp123)
        mockClient.mockQueryPurchasesAsync(
            billingClientOKResult,
            billingClientOKResult,
            listOf(purchase),
            emptyList(),
        )

        var purchasesByHashedToken: Map<String, StoreTransaction>? = null
        wrapper.queryPurchases(
            appUserID = appUserId,
            onSuccess = { purchasesByHashedToken = it },
            onError = { fail("should be a success") },
        )

        assertThat(purchasesByHashedToken).isNotNull
        val transaction = purchasesByHashedToken!!.values.first()
        assertThat(transaction.presentedOfferingContext).isNull()
    }

    // endregion queryPurchases purchase context attachment

    // region inapp messages

    @Test
    fun `showing inapp messages does nothing and logs if no types passed`() {
        assertErrorLog(BillingStrings.BILLING_UNSPECIFIED_INAPP_MESSAGE_TYPES) {
            wrapper.showInAppMessagesIfNeeded(mockk(), emptyList()) {
                error("Unexpected subscription status change")
            }
        }
        wrapper.showInAppMessagesIfNeeded(mockk(), emptyList()) {
            error("Unexpected subscription status change")
        }

        // This is the initial start connection
        verify(exactly = 1) { mockClient.startConnection(any()) }
        verifyStartConnectionTracked()
    }

    @Test
    fun `showing inapp messages triggers connection if not connected`() {
        every { mockClient.connectionState } returns BillingClient.ConnectionState.DISCONNECTED

        wrapper.showInAppMessagesIfNeeded(mockk(), InAppMessageType.values().toList()) {
            error("Unexpected subscription status change")
        }

        // One for the initial, another for this test since isReady is false
        verify(exactly = 2) { mockClient.startConnection(any()) }
        verifyStartConnectionTracked(times = 2)
    }

    @Test
    fun `showing inapp messages calls show inapp messages correctly`() {
        val activity = mockAttachedActivity()
        every { mockClient.showInAppMessages(activity, any(), any()) } returns billingClientOKResult

        wrapper.showInAppMessagesIfNeeded(activity, InAppMessageType.values().toList()) {
            error("Unexpected subscription status change")
        }

        verify(exactly = 1) { mockClient.showInAppMessages(activity, any(), any()) }
        verifyStartConnectionTracked()
    }

    @Test
    fun `showing inapp messages does not crash when billing client throws runtime exception`() {
        val activity = mockAttachedActivity()
        val exception = NullPointerException("Attempt to invoke virtual method on a null object reference")
        every { mockClient.showInAppMessages(activity, any(), any()) } throws exception

        assertErrorLog(BillingStrings.BILLING_INAPP_MESSAGE_SHOW_EXCEPTION.format(exception), exception) {
            wrapper.showInAppMessagesIfNeeded(activity, InAppMessageType.values().toList()) {
                error("Unexpected subscription status change")
            }
        }

        verify(exactly = 1) { mockClient.showInAppMessages(activity, any(), any()) }
        verifyStartConnectionTracked()
    }

    @Test
    fun `showing inapp messages handles inapp messages listener response correctly when no messages`() {
        val activity = mockAttachedActivity()
        val listenerSlot = slot<InAppMessageResponseListener>()
        every { mockClient.showInAppMessages(activity, any(), capture(listenerSlot)) } returns billingClientOKResult

        wrapper.showInAppMessagesIfNeeded(activity, InAppMessageType.values().toList()) {
            error("Unexpected subscription status change")
        }

        assertThat(listenerSlot.captured).isNotNull
        assertVerboseLog(BillingStrings.BILLING_INAPP_MESSAGE_NONE) {
            listenerSlot.captured.onInAppMessageResponse(
                mockInAppMessageResult(InAppMessageResponseCode.NO_ACTION_NEEDED)
            )
        }
        verifyStartConnectionTracked()
    }

    @Test
    fun `showing inapp messages handles inapp messages listener response correctly when subscription updated`() {
        val activity = mockAttachedActivity()
        val listenerSlot = slot<InAppMessageResponseListener>()
        every { mockClient.showInAppMessages(activity, any(), capture(listenerSlot)) } returns billingClientOKResult

        var subscriptionStatusChanged = false
        wrapper.showInAppMessagesIfNeeded(activity, InAppMessageType.values().toList()) {
            subscriptionStatusChanged = true
        }

        assertThat(listenerSlot.captured).isNotNull
        assertDebugLog(BillingStrings.BILLING_INAPP_MESSAGE_UPDATE) {
            listenerSlot.captured.onInAppMessageResponse(
                mockInAppMessageResult(InAppMessageResponseCode.SUBSCRIPTION_STATUS_UPDATED)
            )
        }
        assertThat(subscriptionStatusChanged).isTrue
        verifyStartConnectionTracked()
    }

    @Test
    fun `showing inapp messages does not show inapp messages when the Activity is finishing`() {
        val activity = mockk<Activity>()
        every { activity.isFinishing } returns true
        every { activity.isDestroyed } returns false
        every { mockClient.showInAppMessages(activity, any(), any()) } returns billingClientOKResult

        wrapper.showInAppMessagesIfNeeded(activity, InAppMessageType.values().toList()) {
            error("Unexpected subscription status change")
        }

        verify(exactly = 0) { mockClient.showInAppMessages(activity, any(), any()) }
        verifyStartConnectionTracked()
    }

    @Test
    fun `showing inapp messages does not show inapp messages when the Activity is destroyed`() {
        val activity = mockk<Activity>()
        every { activity.isFinishing } returns false
        every { activity.isDestroyed } returns true
        every { mockClient.showInAppMessages(activity, any(), any()) } returns billingClientOKResult

        wrapper.showInAppMessagesIfNeeded(activity, InAppMessageType.values().toList()) {
            error("Unexpected subscription status change")
        }

        verify(exactly = 0) { mockClient.showInAppMessages(activity, any(), any()) }
        verifyStartConnectionTracked()
    }

    @Test
    fun `showing inapp messages does not show inapp messages when activity is not attached to window because window is null`() {
        val activity = mockk<Activity>()
        every { activity.isFinishing } returns false
        every { activity.isDestroyed } returns false
        every { activity.window } returns null
        every { mockClient.showInAppMessages(activity, any(), any()) } returns billingClientOKResult

        wrapper.showInAppMessagesIfNeeded(activity, InAppMessageType.values().toList()) {
            error("Unexpected subscription status change")
        }

        verify(exactly = 0) { mockClient.showInAppMessages(activity, any(), any()) }
        verifyStartConnectionTracked()
    }

    @Test
    fun `showing inapp messages does not show inapp messages when activity is not attached to window because decor view is null`() {
        val activity = mockk<Activity>()
        val window = mockk<Window>()
        every { activity.isFinishing } returns false
        every { activity.isDestroyed } returns false
        every { activity.window } returns window
        every { window.peekDecorView() } returns null
        every { mockClient.showInAppMessages(activity, any(), any()) } returns billingClientOKResult

        wrapper.showInAppMessagesIfNeeded(activity, InAppMessageType.values().toList()) {
            error("Unexpected subscription status change")
        }

        verify(exactly = 0) { mockClient.showInAppMessages(activity, any(), any()) }
        verifyStartConnectionTracked()
    }

    @Test
    fun `showing inapp messages does not show inapp messages when activity is not attached to window because window token is null`() {
        val activity = mockk<Activity>()
        val window = mockk<Window>()
        val decorView = mockk<View>()
        every { activity.isFinishing } returns false
        every { activity.isDestroyed } returns false
        every { activity.window } returns window
        every { window.peekDecorView() } returns decorView
        every { decorView.windowToken } returns null
        every { mockClient.showInAppMessages(activity, any(), any()) } returns billingClientOKResult

        wrapper.showInAppMessagesIfNeeded(activity, InAppMessageType.values().toList()) {
            error("Unexpected subscription status change")
        }

        verify(exactly = 0) { mockClient.showInAppMessages(activity, any(), any()) }
        verifyStartConnectionTracked()
    }

    // endregion inapp messages

    // region BILLING_UNAVAILABLE

    @Test
    fun `BILLING_UNAVAILABLE errors are forwarded to billing client calls`() {
        every { mockClient.connectionState } returns BillingClient.ConnectionState.DISCONNECTED

        var receivedError: PurchasesError? = null
        wrapper.queryPurchases(
            appUserID = "abc",
            onSuccess = {
                error("Unexpected success")
            },
            onError = { error ->
                receivedError = error
            }
        )
        val billingResult = BillingResult.newBuilder()
            .setResponseCode(BillingClient.BillingResponseCode.BILLING_UNAVAILABLE)
            .setDebugMessage(IN_APP_BILLING_LESS_THAN_3_ERROR_MESSAGE)
            .build()

        billingClientStateListener!!.onBillingSetupFinished(billingResult)

        assertThat(receivedError).isNotNull
        assertThat(receivedError!!.code).isEqualTo(PurchasesErrorCode.StoreProblemError)
        verifyStartConnectionTracked(times = 2)
        verify(exactly = 1) {
            mockDiagnosticsTracker.trackGoogleBillingSetupFinished(
                3, "Google Play In-app Billing API version is less than 3", 1, 0L,
            )
        }
    }

    // region Multi-line subscriptions
    @OptIn(ExperimentalPreviewRevenueCatPurchasesAPI::class)
    @Test
    fun `can make a multi-line subscription purchase`() {
        every {
            mockClient.launchBillingFlow(any(), any())
        } returns billingClientOKResult

        val productId2 = "productId2"
        val storeProduct2 = createStoreProductWithoutOffers(productId = productId2)
        val optionId = "base_plan_1"
        val productDetails = createMockProductDetailsNoOffers()
        val purchasingData = GooglePurchasingData.Subscription(
            productId = productDetails.productId,
            optionId = optionId,
            productDetails = productDetails,
            token = "mock-subscription-offer-token",
            billingPeriod = mockk(),
            addOnProducts = listOf(storeProduct2.purchasingData as GooglePurchasingData),
        )

        billingClientStateListener!!.onBillingSetupFinished(billingClientOKResult)
        wrapper.makePurchaseAsync(
            mockActivity,
            appUserId,
            purchasingData,
            mockReplaceSkuInfo(),
            PresentedOfferingContext("offering_a"),
        )

        verify {
            mockClient.launchBillingFlow(
                eq(mockActivity),
                any()
            )
        }

        assertThat(wrapper.purchaseContext.size).isEqualTo(1)
        val purchaseContext = wrapper.purchaseContext[purchasingData.productId]
        assertThat(purchaseContext).isNotNull
        assertThat(purchaseContext?.productType).isEqualTo(ProductType.SUBS)
        assertThat(purchaseContext?.presentedOfferingContext).isEqualTo(PresentedOfferingContext("offering_a"))
        assertThat(purchaseContext?.selectedSubscriptionOptionId).isEqualTo(optionId)
        assertThat(purchaseContext?.replacementMode).isEqualTo(StoreReplacementMode.CHARGE_FULL_PRICE)

        val subscriptionOptionIdForProductIDs = purchaseContext?.subscriptionOptionIdForProductIDs
        assertThat(subscriptionOptionIdForProductIDs).isNotNull
        assertThat(subscriptionOptionIdForProductIDs!!.size).isEqualTo(2)
        assertThat(subscriptionOptionIdForProductIDs[productDetails.productId]).isEqualTo(optionId)
        assertThat(subscriptionOptionIdForProductIDs[productId2]).isEqualTo("mock-base-plan-id:mock-offer-id")
        verifyConnectionTracked()
        verify(exactly = 1) {
            mockDiagnosticsTracker.trackGooglePurchaseStarted("sample_product_id", "product_b", false, false)
        }
    }

    @OptIn(ExperimentalPreviewRevenueCatPurchasesAPI::class)
    @Test
    fun `properly sets billingFlowParams for subscription purchase with add-ons`() {
        mockkStatic(BillingFlowParams::class)
        mockkStatic(BillingFlowParams.SubscriptionUpdateParams::class)

        val mockBuilder = mockk<BillingFlowParams.Builder>(relaxed = true)
        every {
            BillingFlowParams.newBuilder()
        } returns mockBuilder

        val productDetailsParamsSlot = slot<List<ProductDetailsParams>>()
        every {
            mockBuilder.setProductDetailsParamsList(capture(productDetailsParamsSlot))
        } returns mockBuilder

        every {
            mockBuilder.setIsOfferPersonalized(any())
        } returns mockBuilder

        val mockSubscriptionUpdateParamsBuilder =
            mockk<BillingFlowParams.SubscriptionUpdateParams.Builder>(relaxed = true)
        every {
            BillingFlowParams.SubscriptionUpdateParams.newBuilder()
        } returns mockSubscriptionUpdateParamsBuilder

        val oldPurchaseTokenSlot = slot<String>()
        every {
            mockSubscriptionUpdateParamsBuilder.setOldPurchaseToken(capture(oldPurchaseTokenSlot))
        } returns mockSubscriptionUpdateParamsBuilder

        val replacementModeSlot = slot<Int>()
        every {
            mockSubscriptionUpdateParamsBuilder.setSubscriptionReplacementMode(capture(replacementModeSlot))
        } returns mockSubscriptionUpdateParamsBuilder

        val isPersonalizedPriceSlot = slot<Boolean>()
        every {
            mockBuilder.setIsOfferPersonalized(capture(isPersonalizedPriceSlot))
        } returns mockBuilder

        val productId = "productId1"
        val productId2 = "productId2"

        val upgradeInfo = mockReplaceSkuInfo()
        val productDetails = mockProductDetails(productId = productId, type = subsGoogleProductType)
        val purchasingData = GooglePurchasingData.Subscription(
            productId = productDetails.productId,
            optionId = "base_plan",
            productDetails = productDetails,
            token = "mock-subscription-offer-token",
            billingPeriod = mockk(),
            addOnProducts = listOf(
                createStoreProductWithoutOffers(productId = productId2).purchasingData as GooglePurchasingData
            ),
        )
        val isPersonalizedPrice = true

        val slot = slot<BillingFlowParams>()
        every {
            mockClient.launchBillingFlow(eq(mockActivity), capture(slot))
        } answers {
            val capturedProductDetailsParams = productDetailsParamsSlot.captured

            assertThat(capturedProductDetailsParams.size).isEqualTo(2)
            assertThat(capturedProductDetailsParams[0].productDetails.productId).isEqualTo(productId)
            assertThat(capturedProductDetailsParams[0].productDetails.productType).isEqualTo(subsGoogleProductType)
            assertThat(capturedProductDetailsParams[1].productDetails.productId).isEqualTo(productId2)
            assertThat(capturedProductDetailsParams[1].productDetails.productType).isEqualTo(subsGoogleProductType)
            assertThat(upgradeInfo.oldPurchase.purchaseToken).isEqualTo(oldPurchaseTokenSlot.captured)
            assertThat((upgradeInfo.replacementMode as StoreReplacementMode?)?.toPlayBillingClientMode())
                .isEqualTo(replacementModeSlot.captured)

            assertThat(isPersonalizedPrice).isEqualTo(isPersonalizedPriceSlot.captured)
            billingClientOKResult
        }

        billingClientStateListener!!.onBillingSetupFinished(billingClientOKResult)

        wrapper.makePurchaseAsync(
            mockActivity,
            appUserId,
            purchasingData,
            upgradeInfo,
            null,
            isPersonalizedPrice
        )
        verifyConnectionTracked()
        verify(exactly = 1) {
            mockDiagnosticsTracker.trackGooglePurchaseStarted("productId1", "product_b", false, false)
        }
    }
    // endregion

    // endregion

    private fun mockPurchaseRecordWrapper(): StoreTransaction {
        val oldPurchase = stubGooglePurchase(
            productIds = listOf("product_b"),
            purchaseToken = "atoken"
        )

        return oldPurchase.toStoreTransaction(productType = ProductType.SUBS)
    }

    private fun mockReplaceSkuInfo(): ReplaceProductInfo {
        val oldPurchase = mockPurchaseRecordWrapper()
        return ReplaceProductInfo(oldPurchase, StoreReplacementMode.CHARGE_FULL_PRICE)
    }

    private fun setUpForObfuscatedAccountIDTests(): BillingFlowParams.Builder {
        mockkStatic(BillingFlowParams::class)
        val mockBuilder = mockk<BillingFlowParams.Builder>(relaxed = true)
        every {
            BillingFlowParams.newBuilder()
        } returns mockBuilder

        every {
            mockBuilder.setProductDetailsParamsList(any())
        } returns mockBuilder

        val params = mockk<BillingFlowParams>(relaxed = true)
        every {
            mockBuilder.build()
        } returns params

        every {
            mockClient.launchBillingFlow(any(), params)
        } returns billingClientOKResult

        billingClientStateListener!!.onBillingSetupFinished(billingClientOKResult)

        return mockBuilder
    }

    private fun mockInAppMessageResult(
        @InAppMessageResponseCode responseCode: Int,
    ): InAppMessageResult = mockk {
        every { this@mockk.responseCode } returns responseCode
        every { purchaseToken } returns null
    }

    private fun Int.buildResult(): BillingResult {
        return BillingResult.newBuilder().setResponseCode(this).build()
    }

    private fun mockConsumeAsync(billingResult: BillingResult) {
        val capturedConsumeResponseListener = slot<ConsumeResponseListener>()
        val capturedConsumeParams = slot<ConsumeParams>()

        every {
            mockClient.consumeAsync(capture(capturedConsumeParams), capture(capturedConsumeResponseListener))
        } answers {
            capturedConsumeResponseListener.captured.onConsumeResponse(
                billingResult,
                capturedConsumeParams.captured.purchaseToken
            )
        }
    }

    private fun createStoreProductWithoutOffers(
        productId: String? = null
    ): StoreProduct {
        val productDetails = if (productId != null) {
            mockProductDetails(productId = productId)
        } else {
            createMockProductDetailsNoOffers()
        }
        return productDetails.toStoreProduct(
            productDetails.subscriptionOfferDetails!!
        )!!
    }

    private fun mockRunnables() {
        val slot = slot<Runnable>()
        every {
            handler.post(capture(slot))
        } answers {
            slot.captured.run()
            true
        }

        val delayedSlot = slot<Runnable>()
        every {
            handler.postDelayed(capture(delayedSlot), any())
        } answers {
            delayedSlot.captured.run()
            true
        }

        // Timeouts must not fire inline, or requests would fail before the connection has a chance to complete.
        every {
            handler.postDelayed(capture(pendingRequestTimeouts), PENDING_REQUEST_TIMEOUT_MILLISECONDS)
        } returns true
    }

    private fun mockDiagnosticsTracker() {
        every { mockDiagnosticsTracker.isCollectionDisabled } returns false
        excludeRecords { mockDiagnosticsTracker.isCollectionDisabled }
        // A known storefront keeps the initial storefront load event out of unrelated tests.
        every { mockDeviceCache.getStorefront() } returns "US"
    }

    private fun verifyStartConnectionTracked(times: Int = 1) {
        verify(exactly = times) { mockDiagnosticsTracker.trackGoogleBillingStartConnection() }
    }

    private fun verifyConnectionTracked() {
        verifyStartConnectionTracked()
        verify(exactly = 1) { mockDiagnosticsTracker.trackGoogleBillingSetupFinished(0, "", 0, 0L) }
    }

    private fun verifyDisconnectTracked() {
        verifyConnectionTracked()
        verify(exactly = 1) { mockDiagnosticsTracker.trackGoogleBillingServiceDisconnected() }
    }
}
