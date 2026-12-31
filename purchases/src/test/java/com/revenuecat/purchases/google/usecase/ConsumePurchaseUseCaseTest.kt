package com.revenuecat.purchases.google.usecase

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.android.billingclient.api.BillingClient
import com.android.billingclient.api.BillingResult
import com.android.billingclient.api.ConsumeParams
import com.android.billingclient.api.ConsumeResponseListener
import com.android.billingclient.api.Purchase
import com.revenuecat.purchases.PostReceiptInitiationSource
import com.revenuecat.purchases.PresentedOfferingContext
import com.revenuecat.purchases.ProductType
import com.revenuecat.purchases.PurchasesError
import com.revenuecat.purchases.PurchasesErrorCode
import com.revenuecat.purchases.google.toStoreTransaction
import com.revenuecat.purchases.models.StoreTransaction
import com.revenuecat.purchases.strings.PurchaseStrings
import com.revenuecat.purchases.utils.stubGooglePurchase
import io.mockk.Runs
import io.mockk.every
import io.mockk.just
import io.mockk.slot
import io.mockk.verify
import io.mockk.verifyOrder
import org.assertj.core.api.Assertions
import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.data.Offset
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import java.util.Date
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds

@RunWith(AndroidJUnit4::class)
@Config(manifest = Config.NONE)
internal class ConsumePurchaseUseCaseTest : BaseBillingUseCaseTest() {

    private var capturedConsumeResponseListener = slot<ConsumeResponseListener>()
    private var capturedConsumeParams = slot<ConsumeParams>()

    @Before
    override fun setup() {
        super.setup()
        mockConsumeAsync(billingClientOKResult)
    }

    @Test
    fun canConsumeAToken() {
        val token = "mockToken"

        wrapper.consumePurchase(
            token,
            initiationSource = PostReceiptInitiationSource.UNSYNCED_ACTIVE_PURCHASES,
        ) {  }

        assertThat(capturedConsumeResponseListener.isCaptured).isTrue
        assertThat(capturedConsumeParams.captured.purchaseToken).isEqualTo(token)
    }

    @Test
    fun `tokens are saved in cache when consuming`() {
        val sku = "consumable"
        val token = "token_consumable"
        val googlePurchaseWrapper = getMockedPurchaseWrapper(
            sku,
            token,
            ProductType.INAPP,
            PresentedOfferingContext("offering_a"),
        )

        every {
            mockDeviceCache.addSuccessfullyPostedToken(token, any())
        } just Runs

        wrapper.consumeAndSave(
            finishTransactions = true,
            purchase = googlePurchaseWrapper,
            shouldConsume = true,
            initiationSource = PostReceiptInitiationSource.UNSYNCED_ACTIVE_PURCHASES,
        )

        assertThat(capturedConsumeResponseListener.isCaptured).isTrue

        verify(exactly = 1) {
            mockDeviceCache.addSuccessfullyPostedToken(token, any())
        }
    }

    @Test
    fun `restored tokens are saved in cache when consuming`() {
        val sku = "consumable"
        val token = "token_consumable"
        val googleRecordWrapper = getMockedPurchaseRecordWrapper(
            sku,
            token,
            ProductType.INAPP
        )

        every {
            mockDeviceCache.addSuccessfullyPostedToken(token, any())
        } just Runs

        wrapper.consumeAndSave(
            finishTransactions = true,
            purchase = googleRecordWrapper,
            shouldConsume = true,
            initiationSource = PostReceiptInitiationSource.RESTORE,
        )

        assertThat(capturedConsumeResponseListener.isCaptured).isTrue

        verify(exactly = 1) {
            mockDeviceCache.addSuccessfullyPostedToken(token, any())
        }
    }

    @Test
    fun `tokens are not save in cache if consuming fails`() {
        val sku = "consumable"
        val token = "token_consumable"
        val googlePurchaseWrapper = getMockedPurchaseWrapper(
            sku,
            token,
            ProductType.INAPP,
            PresentedOfferingContext("offering_a"),
        )

        mockConsumeAsync(BillingClient.BillingResponseCode.SERVICE_UNAVAILABLE.buildResult())

        wrapper.consumeAndSave(
            finishTransactions = true,
            purchase = googlePurchaseWrapper,
            shouldConsume = true,
            initiationSource = PostReceiptInitiationSource.UNSYNCED_ACTIVE_PURCHASES
        )

        assertThat(capturedConsumeResponseListener.isCaptured).isTrue

        verify(exactly = 0) {
            mockDeviceCache.addSuccessfullyPostedToken(token, any())
        }
    }

    @Test
    fun `restored tokens are not save in cache if consuming fails`() {
        val sku = "consumable"
        val token = "token_consumable"

        val googleRecordWrapper = getMockedPurchaseRecordWrapper(
            sku,
            token,
            ProductType.INAPP
        )

        mockConsumeAsync(BillingClient.BillingResponseCode.SERVICE_UNAVAILABLE.buildResult())

        wrapper.consumeAndSave(
            finishTransactions = true,
            purchase = googleRecordWrapper,
            shouldConsume = true,
            initiationSource = PostReceiptInitiationSource.RESTORE
        )

        assertThat(capturedConsumeResponseListener.isCaptured).isTrue

        verify(exactly = 0) {
            mockDeviceCache.addSuccessfullyPostedToken(token, any())
        }
    }

    @Test
    fun `consumables are consumed`() {
        val sku = "consumable"
        val token = "token_consumable"
        val googlePurchaseWrapper = getMockedPurchaseWrapper(
            sku,
            token,
            ProductType.INAPP,
            PresentedOfferingContext("offering_a"),
        )

        every {
            mockDeviceCache.addSuccessfullyPostedToken(token, any())
        } just Runs

        wrapper.consumeAndSave(
            finishTransactions = true,
            purchase = googlePurchaseWrapper,
            shouldConsume = true,
            initiationSource = PostReceiptInitiationSource.UNSYNCED_ACTIVE_PURCHASES
        )

        assertThat(capturedConsumeResponseListener.isCaptured).isTrue
        capturedConsumeResponseListener.captured.onConsumeResponse(
            billingClientOKResult,
            token
        )

        assertThat(capturedConsumeParams.isCaptured).isTrue
        val capturedConsumeParams = capturedConsumeParams.captured
        assertThat(capturedConsumeParams.purchaseToken).isEqualTo(token)
    }

    @Test
    fun `restored consumables are consumed`() {
        val sku = "consumable"
        val token = "token_consumable"
        val googleRecordWrapper = getMockedPurchaseRecordWrapper(
            sku,
            token,
            ProductType.INAPP
        )

        every {
            mockDeviceCache.addSuccessfullyPostedToken(token, any())
        } just Runs

        wrapper.consumeAndSave(
            finishTransactions = true,
            purchase = googleRecordWrapper,
            shouldConsume = true,
            initiationSource = PostReceiptInitiationSource.RESTORE
        )

        assertThat(capturedConsumeResponseListener.isCaptured).isTrue
        capturedConsumeResponseListener.captured.onConsumeResponse(
            billingClientOKResult,
            token
        )

        assertThat(capturedConsumeParams.isCaptured).isTrue
        val capturedConsumeParams = capturedConsumeParams.captured
        assertThat(capturedConsumeParams.purchaseToken).isEqualTo(token)
    }

    @Test
    fun `if it shouldn't consume transactions, don't consume and save it in cache`() {
        val sku = "consumable"
        val token = "token_consumable"
        val googlePurchaseWrapper = getMockedPurchaseWrapper(
            sku,
            token,
            ProductType.INAPP,
            PresentedOfferingContext("offering_a"),
        )

        every {
            mockDeviceCache.addSuccessfullyPostedToken(token, any())
        } just Runs

        wrapper.consumeAndSave(
            finishTransactions = false,
            purchase = googlePurchaseWrapper,
            shouldConsume = false,
            initiationSource = PostReceiptInitiationSource.UNSYNCED_ACTIVE_PURCHASES
        )

        verify(exactly = 0) {
            mockClient.consumeAsync(any(), any())
        }

        verify(exactly = 1) {
            mockDeviceCache.addSuccessfullyPostedToken(token, any())
        }
    }

    @Test
    fun `if it shouldn't consume restored transactions, don't consume and save it in cache`() {
        val sku = "consumable"
        val token = "token_consumable"
        val googleRecordWrapper = getMockedPurchaseRecordWrapper(
            sku,
            token,
            ProductType.INAPP
        )

        every {
            mockDeviceCache.addSuccessfullyPostedToken(token, any())
        } just Runs

        wrapper.consumeAndSave(
            finishTransactions = false,
            purchase = googleRecordWrapper,
            shouldConsume = false,
            initiationSource = PostReceiptInitiationSource.RESTORE
        )

        verify(exactly = 0) {
            mockClient.consumeAsync(any(), any())
        }

        verify(exactly = 1) {
            mockDeviceCache.addSuccessfullyPostedToken(token, any())
        }
    }

    @Test
    fun `if it does not finish transactions, don't consume and save it in cache`() {
        val sku = "consumable"
        val token = "token_consumable"
        val googleRecordWrapper = getMockedPurchaseRecordWrapper(
            sku,
            token,
            ProductType.INAPP
        )

        every {
            mockDeviceCache.addSuccessfullyPostedToken(token, any())
        } just Runs

        wrapper.consumeAndSave(
            finishTransactions = false,
            purchase = googleRecordWrapper,
            shouldConsume = true,
            initiationSource = PostReceiptInitiationSource.RESTORE
        )

        verify(exactly = 0) {
            mockClient.consumeAsync(any(), any())
        }

        verify(exactly = 1) {
            mockDeviceCache.addSuccessfullyPostedToken(token, any())
        }
    }

    @Test
    fun `Do not consume nor acknowledge pending purchases`() {
        val sku = "sub"
        val token = "token_sub"
        val googlePurchaseWrapper = getMockedPurchaseWrapper(
            sku,
            token,
            ProductType.SUBS,
            PresentedOfferingContext("offering_a"),
            purchaseState = Purchase.PurchaseState.PENDING
        )

        every {
            mockDeviceCache.addSuccessfullyPostedToken(token, any())
        } just Runs

        wrapper.consumeAndSave(
            finishTransactions = true,
            purchase = googlePurchaseWrapper,
            shouldConsume = true,
            initiationSource = PostReceiptInitiationSource.UNSYNCED_ACTIVE_PURCHASES,
        )

        verify(exactly = 0) {
            mockClient.acknowledgePurchase(any(), any())
        }

        verify(exactly = 0) {
            mockClient.consumeAsync(any(), any())
        }

        verify(exactly = 0) {
            mockDeviceCache.addSuccessfullyPostedToken(token, any())
        }
    }

    @Test
    fun `ITEM_NOT_OWNED when restoring  has special error message`() {
        val (receivedError, timesRetried) = runExpectingError(
            PostReceiptInitiationSource.RESTORE,
            BillingClient.BillingResponseCode.ITEM_NOT_OWNED,
        )

        assertThat(timesRetried).isEqualTo(1)
        assertThat(receivedError).isNotNull
        assertThat(receivedError!!.code).isEqualTo(PurchasesErrorCode.PurchaseNotAllowedError)
        assertThat(receivedError!!.underlyingErrorMessage).isEqualTo(PurchaseStrings.CONSUMING_PURCHASE_ERROR_RESTORE)
    }

    // region retries

    @Test
    fun `If service is disconnected, re-executeRequestOnUIThread for purchases`() {
        val (receivedToken, timesExecutedInMainThread) =
            runDisconnectedThenOk(PostReceiptInitiationSource.PURCHASE)

        assertThat(timesExecutedInMainThread).isEqualTo(2)
        assertThat(receivedToken).isNotNull
        assertThat(receivedToken).isEqualTo("purchaseToken")
    }

    @Test
    fun `If service is disconnected, re-executeRequestOnUIThread for restores`() {
        val (receivedToken, timesExecutedInMainThread) =
            runDisconnectedThenOk(PostReceiptInitiationSource.RESTORE)

        assertThat(timesExecutedInMainThread).isEqualTo(2)
        assertThat(receivedToken).isNotNull
        assertThat(receivedToken).isEqualTo("purchaseToken")
    }

    @Test
    fun `If service is disconnected, re-executeRequestOnUIThread for unsynced active purchases`() {
        val (receivedToken, timesExecutedInMainThread) =
            runDisconnectedThenOk(PostReceiptInitiationSource.UNSYNCED_ACTIVE_PURCHASES)

        assertThat(timesExecutedInMainThread).isEqualTo(2)
        assertThat(receivedToken).isNotNull
        assertThat(receivedToken).isEqualTo("purchaseToken")
    }

    @Test
    fun `If service returns NETWORK_ERROR, re-execute with backoff if source is unsynced active purchases`() {
        val (receivedError, _, capturedDelays) = runExpectingError(
            PostReceiptInitiationSource.UNSYNCED_ACTIVE_PURCHASES,
            BillingClient.BillingResponseCode.NETWORK_ERROR,
        )

        assertThat(capturedDelays.size).isEqualTo(12)
        assertThat(capturedDelays.last()).isCloseTo(RETRY_TIMER_MAX_TIME.inWholeMilliseconds, Offset.offset(1000L))
        assertThat(receivedError).isNotNull
        assertThat(receivedError!!.code).isEqualTo(PurchasesErrorCode.NetworkError)
    }

    @Test
    fun `If service returns NETWORK_ERROR, re-execute a max of 3 times if source is a purchase`() {
        val (receivedError, timesRetried) = runExpectingError(
            PostReceiptInitiationSource.PURCHASE,
            BillingClient.BillingResponseCode.NETWORK_ERROR,
        )

        assertThat(timesRetried).isEqualTo(4) // First attempt plus 3 retries
        assertThat(receivedError).isNotNull
        assertThat(receivedError!!.code).isEqualTo(PurchasesErrorCode.NetworkError)
    }

    @Test
    fun `If service returns NETWORK_ERROR, re-execute a max of 3 times if source is a restore`() {
        val (receivedError, timesRetried) = runExpectingError(
            PostReceiptInitiationSource.RESTORE,
            BillingClient.BillingResponseCode.NETWORK_ERROR,
        )

        assertThat(timesRetried).isEqualTo(4) // First attempt plus 3 retries
        assertThat(receivedError).isNotNull
        assertThat(receivedError!!.code).isEqualTo(PurchasesErrorCode.NetworkError)
    }

    @Test
    fun `If service returns ERROR, re-execute with backoff if source is unsynced active purchases`() {
        val (receivedError, _, capturedDelays) = runExpectingError(
            PostReceiptInitiationSource.UNSYNCED_ACTIVE_PURCHASES,
            BillingClient.BillingResponseCode.ERROR,
        )

        assertThat(capturedDelays.size).isEqualTo(12)
        assertThat(capturedDelays.last()).isCloseTo(RETRY_TIMER_MAX_TIME.inWholeMilliseconds, Offset.offset(1000L))
        assertThat(receivedError).isNotNull
        assertThat(receivedError!!.code).isEqualTo(PurchasesErrorCode.StoreProblemError)
    }

    @Test
    fun `If service returns ERROR, re-execute a max of 3 times if source is a purchase`() {
        val (receivedError, timesRetried) = runExpectingError(
            PostReceiptInitiationSource.PURCHASE,
            BillingClient.BillingResponseCode.ERROR,
        )

        assertThat(timesRetried).isEqualTo(4) // First attempt plus 3 retries
        assertThat(receivedError).isNotNull
        assertThat(receivedError!!.code).isEqualTo(PurchasesErrorCode.StoreProblemError)
    }

    @Test
    fun `If service returns ERROR, re-execute a max of 3 times if source is a restore`() {
        val (receivedError, timesRetried) = runExpectingError(
            PostReceiptInitiationSource.RESTORE,
            BillingClient.BillingResponseCode.ERROR,
        )

        assertThat(timesRetried).isEqualTo(4) // First attempt plus 3 retries
        assertThat(receivedError).isNotNull
        assertThat(receivedError!!.code).isEqualTo(PurchasesErrorCode.StoreProblemError)
    }

    @Test
    fun `If service returns SERVICE_UNAVAILABLE, re-execute with backoff for restores`() {
        val (receivedError, _, capturedDelays) = runExpectingError(
            PostReceiptInitiationSource.RESTORE,
            BillingClient.BillingResponseCode.SERVICE_UNAVAILABLE,
            appInBackground = true,
        )

        assertThat(capturedDelays.size).isEqualTo(12)
        assertThat(capturedDelays.last()).isCloseTo(RETRY_TIMER_MAX_TIME.inWholeMilliseconds, Offset.offset(1000L))
        assertThat(receivedError).isNotNull
        assertThat(receivedError!!.code).isEqualTo(PurchasesErrorCode.StoreProblemError)
    }

    @Test
    fun `If service returns SERVICE_UNAVAILABLE, retry with backoff a few times then error if user in session for restores`() {
        val (receivedError, timesRetried, capturedDelays) = runExpectingError(
            PostReceiptInitiationSource.RESTORE,
            BillingClient.BillingResponseCode.SERVICE_UNAVAILABLE,
        )

        assertThat(timesRetried).isEqualTo(4)
        assertThat(capturedDelays.last())
            .isCloseTo(RETRY_TIMER_SERVICE_UNAVAILABLE_MAX_TIME_FOREGROUND.inWholeMilliseconds, Offset.offset(1000L))
        assertThat(receivedError).isNotNull
        assertThat(receivedError!!.code).isEqualTo(PurchasesErrorCode.StoreProblemError)
    }

    @Test
    fun `If service returns SERVICE_UNAVAILABLE, re-execute with backoff for purchases`() {
        val (receivedError, _, capturedDelays) = runExpectingError(
            PostReceiptInitiationSource.PURCHASE,
            BillingClient.BillingResponseCode.SERVICE_UNAVAILABLE,
            appInBackground = true,
        )

        assertThat(capturedDelays.size).isEqualTo(12)
        assertThat(capturedDelays.last()).isCloseTo(RETRY_TIMER_MAX_TIME.inWholeMilliseconds, Offset.offset(1000L))
        assertThat(receivedError).isNotNull
        assertThat(receivedError!!.code).isEqualTo(PurchasesErrorCode.StoreProblemError)
    }

    @Test
    fun `If service returns SERVICE_UNAVAILABLE, retry with backoff a few times then error if user in session for purchases`() {
        val (receivedError, timesRetried, capturedDelays) = runExpectingError(
            PostReceiptInitiationSource.PURCHASE,
            BillingClient.BillingResponseCode.SERVICE_UNAVAILABLE,
        )

        assertThat(timesRetried).isEqualTo(4)
        assertThat(capturedDelays.last())
            .isCloseTo(RETRY_TIMER_SERVICE_UNAVAILABLE_MAX_TIME_FOREGROUND.inWholeMilliseconds, Offset.offset(1000L))
        assertThat(receivedError).isNotNull
        assertThat(receivedError!!.code).isEqualTo(PurchasesErrorCode.StoreProblemError)
    }

    @Test
    fun `If service returns SERVICE_UNAVAILABLE, re-execute with backoff for unsynced active purchases`() {
        val (receivedError, _, capturedDelays) = runExpectingError(
            PostReceiptInitiationSource.UNSYNCED_ACTIVE_PURCHASES,
            BillingClient.BillingResponseCode.SERVICE_UNAVAILABLE,
            appInBackground = true,
        )

        assertThat(capturedDelays.size).isEqualTo(12)
        assertThat(capturedDelays.last()).isCloseTo(RETRY_TIMER_MAX_TIME.inWholeMilliseconds, Offset.offset(1000L))
        assertThat(receivedError).isNotNull
        assertThat(receivedError!!.code).isEqualTo(PurchasesErrorCode.StoreProblemError)
    }

    @Test
    fun `If service returns SERVICE_UNAVAILABLE, retry with backoff a few times then error if user in session for unsynced active purchases`() {
        val (receivedError, timesRetried, capturedDelays) = runExpectingError(
            PostReceiptInitiationSource.UNSYNCED_ACTIVE_PURCHASES,
            BillingClient.BillingResponseCode.SERVICE_UNAVAILABLE,
        )

        assertThat(timesRetried).isEqualTo(4)
        assertThat(capturedDelays.last())
            .isCloseTo(RETRY_TIMER_SERVICE_UNAVAILABLE_MAX_TIME_FOREGROUND.inWholeMilliseconds, Offset.offset(1000L))
        assertThat(receivedError).isNotNull
        assertThat(receivedError!!.code).isEqualTo(PurchasesErrorCode.StoreProblemError)
    }

    @Test
    fun `If service returns ITEM_UNAVAILABLE, doesn't retry for restores`() {
        val (receivedError, timesRetried) = runExpectingError(
            PostReceiptInitiationSource.RESTORE,
            BillingClient.BillingResponseCode.ITEM_UNAVAILABLE,
        )

        assertThat(timesRetried).isEqualTo(1)
        assertThat(receivedError).isNotNull
        assertThat(receivedError!!.code).isEqualTo(PurchasesErrorCode.ProductNotAvailableForPurchaseError)
    }

    @Test
    fun `If service returns ITEM_UNAVAILABLE, doesn't retry for purchases`() {
        val (receivedError, timesRetried) = runExpectingError(
            PostReceiptInitiationSource.PURCHASE,
            BillingClient.BillingResponseCode.ITEM_UNAVAILABLE,
        )

        assertThat(timesRetried).isEqualTo(1)
        assertThat(receivedError).isNotNull
        assertThat(receivedError!!.code).isEqualTo(PurchasesErrorCode.ProductNotAvailableForPurchaseError)
    }

    @Test
    fun `If service returns ITEM_UNAVAILABLE, doesn't retry for unsynced active purchases`() {
        val (receivedError, timesRetried) = runExpectingError(
            PostReceiptInitiationSource.UNSYNCED_ACTIVE_PURCHASES,
            BillingClient.BillingResponseCode.ITEM_UNAVAILABLE,
        )

        assertThat(timesRetried).isEqualTo(1)
        assertThat(receivedError).isNotNull
        assertThat(receivedError!!.code).isEqualTo(PurchasesErrorCode.ProductNotAvailableForPurchaseError)
    }

    // endregion retries

    // region diagnostics tracking

    @Test
    fun `consume through BillingWrapper tracks diagnostics for a Play error`() {
        every { mockDateProvider.now } returnsMany listOf(Date(timestamp0), Date(timestamp123))

        val result = BillingResult.newBuilder()
            .setResponseCode(BillingClient.BillingResponseCode.ITEM_NOT_OWNED)
            .setDebugMessage("test-debug-message")
            .build()
        mockConsumeAsync(result)

        wrapper.consumePurchase("purchaseToken", PostReceiptInitiationSource.RESTORE) {
            Assertions.fail("Expected consume to fail")
        }

        verify(exactly = 1) {
            mockDiagnosticsTracker.trackGoogleConsumePurchaseRequest(
                billingResponseCode = BillingClient.BillingResponseCode.ITEM_NOT_OWNED,
                billingDebugMessage = "test-debug-message",
                responseTime = 123.milliseconds,
            )
        }
    }

    @Test
    fun `successful consume tracks diagnostics`() {
        every { mockDateProvider.now } returnsMany listOf(Date(timestamp0), Date(timestamp500))

        val token = "purchaseToken"
        val useCase = ConsumePurchaseUseCase(
            ConsumePurchaseUseCaseParams(
                dateProvider = mockDateProvider,
                diagnosticsTrackerIfEnabled = mockDiagnosticsTracker,
                purchaseToken = token,
                initiationSource = PostReceiptInitiationSource.PURCHASE,
                appInBackground = false,
            ),
            onReceive = { },
            onError = { Assertions.fail("Expected consume to succeed") },
            withConnectedClient = { it.invoke(mockClient) },
            executeRequestOnUIThread = { _, request -> request(null) },
        )

        useCase.run()

        verify(exactly = 1) {
            mockDiagnosticsTracker.trackGoogleConsumePurchaseRequest(
                billingResponseCode = BillingClient.BillingResponseCode.OK,
                billingDebugMessage = "",
                responseTime = 500.milliseconds,
            )
        }
    }

    @Test
    fun `successful consume after a retry tracks diagnostics for both attempts`() {
        val token = "purchaseToken"
        val responses = listOf(billingClientErrorResult, billingClientOKResult).iterator()
        every { mockDateProvider.now } returnsMany listOf(
            Date(timestamp0), Date(timestamp123),
            Date(timestamp500), Date(timestamp900),
        )
        every {
            mockClient.consumeAsync(any(), capture(capturedConsumeResponseListener))
        } answers {
            capturedConsumeResponseListener.captured.onConsumeResponse(responses.next(), token)
        }
        val useCase = ConsumePurchaseUseCase(
            ConsumePurchaseUseCaseParams(
                dateProvider = mockDateProvider,
                diagnosticsTrackerIfEnabled = mockDiagnosticsTracker,
                purchaseToken = token,
                initiationSource = PostReceiptInitiationSource.PURCHASE,
                appInBackground = false,
            ),
            onReceive = { },
            onError = { Assertions.fail("Expected consume to succeed after a retry") },
            withConnectedClient = { it.invoke(mockClient) },
            executeRequestOnUIThread = { _, request -> request(null) },
        )

        useCase.run()

        verifyOrder {
            mockDiagnosticsTracker.trackGoogleConsumePurchaseRequest(
                BillingClient.BillingResponseCode.ERROR,
                "",
                123.milliseconds,
            )
            mockDiagnosticsTracker.trackGoogleConsumePurchaseRequest(
                BillingClient.BillingResponseCode.OK,
                "",
                400.milliseconds,
            )
        }
        verify(exactly = 2) { mockDiagnosticsTracker.trackGoogleConsumePurchaseRequest(any(), any(), any<Duration>()) }
    }

    // endregion diagnostics tracking

    /**
     * Runs the use case with a client that always answers [responseCode].
     * Returns the error, how many times the client was used and the delay of each attempt.
     */
    private fun runExpectingError(
        initiationSource: PostReceiptInitiationSource,
        @BillingClient.BillingResponseCode responseCode: Int,
        appInBackground: Boolean = false,
    ): Triple<PurchasesError?, Int, List<Long>> {
        every { mockClient.consumeAsync(any(), any()) } answers {
            secondArg<ConsumeResponseListener>().onConsumeResponse(responseCode.buildResult(), "purchaseToken")
        }
        var receivedError: PurchasesError? = null
        var timesRetried = 0
        val capturedDelays = mutableListOf<Long>()
        ConsumePurchaseUseCase(
            ConsumePurchaseUseCaseParams(
                dateProvider = mockDateProvider,
                diagnosticsTrackerIfEnabled = mockDiagnosticsTracker,
                purchaseToken = "purchaseToken",
                initiationSource = initiationSource,
                appInBackground = appInBackground,
            ),
            { _ -> Assertions.fail("shouldn't be success") },
            { error -> receivedError = error },
            withConnectedClient = {
                timesRetried++
                it.invoke(mockClient)
            },
            executeRequestOnUIThread = { delay, request ->
                capturedDelays.add(delay)
                request(null)
            },
        ).run()
        return Triple(receivedError, timesRetried, capturedDelays)
    }

    /**
     * Runs the use case with a client that is disconnected on the first attempt and works on the next one.
     * Returns the received token and how many times the request was executed.
     */
    private fun runDisconnectedThenOk(initiationSource: PostReceiptInitiationSource): Pair<String?, Int> {
        var receivedToken: String? = null
        var timesExecutedInMainThread = 0
        every { mockClient.consumeAsync(any(), any()) } answers {
            secondArg<ConsumeResponseListener>().onConsumeResponse(
                if (timesExecutedInMainThread == 1) billingClientDisconnectedResult else billingClientOKResult,
                "purchaseToken",
            )
        }
        ConsumePurchaseUseCase(
            ConsumePurchaseUseCaseParams(
                dateProvider = mockDateProvider,
                diagnosticsTrackerIfEnabled = mockDiagnosticsTracker,
                purchaseToken = "purchaseToken",
                initiationSource = initiationSource,
                appInBackground = false,
            ),
            { received -> receivedToken = received },
            { _ -> Assertions.fail("shouldn't be an error") },
            withConnectedClient = { it.invoke(mockClient) },
            executeRequestOnUIThread = { _, request ->
                timesExecutedInMainThread++
                request(null)
            },
        ).run()
        return Pair(receivedToken, timesExecutedInMainThread)
    }

    private fun getMockedPurchaseWrapper(
        productId: String,
        purchaseToken: String,
        productType: ProductType,
        presentedOfferingContext: PresentedOfferingContext? = null,
        purchaseState: Int = Purchase.PurchaseState.PURCHASED,
        acknowledged: Boolean = false
    ): StoreTransaction {
        val p = stubGooglePurchase(
            productIds = listOf(productId),
            purchaseToken = purchaseToken,
            purchaseState = purchaseState,
            acknowledged = acknowledged
        )

        return p.toStoreTransaction(productType, presentedOfferingContext)
    }

    private fun getMockedPurchaseRecordWrapper(
        productId: String,
        purchaseToken: String,
        productType: ProductType
    ): StoreTransaction {
        val p: Purchase = stubGooglePurchase(
            productIds = listOf(productId),
            purchaseToken = purchaseToken
        )

        return p.toStoreTransaction(
            productType = productType
        )
    }

    private fun mockConsumeAsync(billingResult: BillingResult) {
        every {
            mockClient.consumeAsync(capture(capturedConsumeParams), capture(capturedConsumeResponseListener))
        } answers {
            capturedConsumeResponseListener.captured.onConsumeResponse(
                billingResult,
                capturedConsumeParams.captured.purchaseToken
            )
        }
    }

}
