package com.revenuecat.purchases.google.usecase

import android.os.Handler
import com.android.billingclient.api.BillingClient
import com.android.billingclient.api.BillingClientStateListener
import com.android.billingclient.api.BillingResult
import com.android.billingclient.api.PurchasesUpdatedListener
import com.revenuecat.purchases.PurchasesState
import com.revenuecat.purchases.PurchasesStateCache
import com.revenuecat.purchases.common.BillingAbstract
import com.revenuecat.purchases.common.DateProvider
import com.revenuecat.purchases.common.caching.DeviceCache
import com.revenuecat.purchases.common.diagnostics.DiagnosticsTracker
import com.revenuecat.purchases.google.BillingWrapper
import com.revenuecat.purchases.google.PENDING_REQUEST_TIMEOUT_MILLISECONDS
import com.revenuecat.purchases.utils.MockHandlerFactory
import io.mockk.Runs
import io.mockk.clearAllMocks
import io.mockk.every
import io.mockk.just
import io.mockk.mockk
import io.mockk.runs
import io.mockk.slot
import org.junit.After
import org.junit.Before
import java.util.Date
import kotlin.time.Duration

internal open class BaseBillingUseCaseTest {

    protected companion object {
        const val timestamp0 = 1676379370000 // Tuesday, February 14, 2023 12:56:10.000 PM GMT
        const val timestamp123 = 1676379370123 // Tuesday, February 14, 2023 12:56:10.123 PM GMT
        const val timestamp500 = 1676379370500 // Tuesday, February 14, 2023 12:56:10.500 PM GMT
        const val timestamp900 = 1676379370900 // Tuesday, February 14, 2023 12:56:10.900 PM GMT
    }

    protected lateinit var handler: Handler

    protected lateinit var wrapper: BillingWrapper

    protected var mockClient: BillingClient = mockk()
    protected var mockDeviceCache: DeviceCache = mockk()
    protected var mockDiagnosticsTracker: DiagnosticsTracker = mockk()
    protected var mockDateProvider: DateProvider = mockk()

    protected val billingClientOKResult = BillingClient.BillingResponseCode.OK.buildResult()
    protected val billingClientErrorResult = BillingClient.BillingResponseCode.ERROR.buildResult()
    protected val billingClientDisconnectedResult = BillingClient.BillingResponseCode.SERVICE_DISCONNECTED.buildResult()

    private var onConnectedCalled: Boolean = false
    private var mockPurchasesListener: BillingAbstract.PurchasesUpdatedListener = mockk()
    private val purchasesStateProvider = PurchasesStateCache(PurchasesState())

    @Before
    open fun setup() {
        handler = MockHandlerFactory.createMockHandler()
        // Timeouts must not fire inline, or requests would fail before the connection has a chance to complete.
        every { handler.postDelayed(any(), PENDING_REQUEST_TIMEOUT_MILLISECONDS) } returns true

        mockDiagnosticsTracker()
        // A known storefront keeps the initial storefront load event out of unrelated tests.
        every { mockDeviceCache.getStorefront() } returns "US"
        every { mockDateProvider.now } returns Date(1676379370000) // Tuesday, February 14, 2023 12:56:10 PM GMT

        val mockClientFactory: BillingWrapper.ClientFactory = mockk()

        val listenerSlot = slot<PurchasesUpdatedListener>()
        every {
            mockClientFactory.buildClient(capture(listenerSlot))
        } answers {
            mockClient
        }

        val billingClientStateListenerSlot = slot<BillingClientStateListener>()
        every {
            mockClient.startConnection(capture(billingClientStateListenerSlot))
        } just Runs

        every {
            mockClient.endConnection()
        } just Runs

        // Auto-reconnection clients report ready even when the service is disconnected.
        every { mockClient.isReady } returns true
        every {
            mockClient.connectionState
        } returns BillingClient.ConnectionState.DISCONNECTED andThen BillingClient.ConnectionState.CONNECTED

        wrapper = BillingWrapper(
            mockClientFactory,
            handler,
            handler,
            mockDeviceCache,
            mockDiagnosticsTracker,
            purchasesStateProvider,
            dateProvider = mockDateProvider,
        )
        wrapper.purchasesUpdatedListener = mockPurchasesListener
        wrapper.startConnection()
        onConnectedCalled = false
        wrapper.stateListener = object : BillingAbstract.StateListener {
            override fun onConnected() {
                onConnectedCalled = true
            }
        }
    }

    @After
    fun tearDown() {
        clearAllMocks()
    }

    protected fun Int.buildResult(): BillingResult {
        return BillingResult.newBuilder().setResponseCode(this).build()
    }

    private fun mockDiagnosticsTracker() {
        every {
            mockDiagnosticsTracker.trackGoogleQueryProductDetailsRequest(any(), any(), any(), any(), any<Duration>())
        } just Runs
        every {
            mockDiagnosticsTracker.trackGoogleQueryPurchasesRequest(any(), any(), any(), any<Duration>(), any())
        } just Runs
        every {
            mockDiagnosticsTracker.trackGoogleQueryPurchaseHistoryRequest(any(), any(), any(), any<Duration>())
        } just Runs
        every {
            mockDiagnosticsTracker.trackProductDetailsNotSupported(any(), any())
        } just Runs
        every { mockDiagnosticsTracker.trackGoogleBillingStartConnection() } just runs
        every { mockDiagnosticsTracker.trackGoogleBillingSetupFinished(any(), any(), any(), any()) } just runs
        every { mockDiagnosticsTracker.trackGoogleBillingServiceDisconnected() } just runs
        every { mockDiagnosticsTracker.trackGoogleInitialStorefrontLoad(any(), any()) } just runs
        every { mockDiagnosticsTracker.isCollectionDisabled } returns false
        every {
            mockDiagnosticsTracker.trackGoogleConsumePurchaseRequest(any(), any(), any())
        } just Runs
    }

}
