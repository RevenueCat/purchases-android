package com.revenuecat.purchases.google.usecase

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.android.billingclient.api.AcknowledgePurchaseParams
import com.android.billingclient.api.AcknowledgePurchaseResponseListener
import com.android.billingclient.api.BillingClient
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
import org.assertj.core.api.Assertions
import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.data.Offset
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(manifest = Config.NONE)
internal class AcknowledgePurchaseUseCaseTest : BaseBillingUseCaseTest() {

    private var capturedAcknowledgeResponseListener = slot<AcknowledgePurchaseResponseListener>()
    private var capturedAcknowledgePurchaseParams = slot<AcknowledgePurchaseParams>()

    @Before
    override fun setup() {
        super.setup()
        every {
            mockClient.acknowledgePurchase(
                capture(capturedAcknowledgePurchaseParams),
                capture(capturedAcknowledgeResponseListener)
            )
        } just Runs
    }

    @Test
    fun `Acknowledge works`() {
        val token = "token"

        wrapper.acknowledge(
            token,
            initiationSource = PostReceiptInitiationSource.UNSYNCED_ACTIVE_PURCHASES,
        ) { }

        assertThat(capturedAcknowledgePurchaseParams.isCaptured).isTrue
        assertThat(capturedAcknowledgePurchaseParams.captured.purchaseToken).isEqualTo(token)
    }

    @Test
    fun `tokens from UNSYNCED_ACTIVE_PURCHASES are saved in cache when acknowledging`() {
        val googlePurchaseWrapper = getMockedPurchaseWrapper()
        val token = googlePurchaseWrapper.purchaseToken

        every {
            mockDeviceCache.addSuccessfullyPostedToken(token, any())
        } just Runs

        wrapper.consumeAndSave(
            finishTransactions = true,
            purchase = googlePurchaseWrapper,
            shouldConsume = true,
            initiationSource = PostReceiptInitiationSource.UNSYNCED_ACTIVE_PURCHASES,
        )

        assertThat(capturedAcknowledgeResponseListener.isCaptured).isTrue
        capturedAcknowledgeResponseListener.captured.onAcknowledgePurchaseResponse(
            billingClientOKResult
        )

        verify(exactly = 1) {
            mockDeviceCache.addSuccessfullyPostedToken(token, any())
        }
    }

    @Test
    fun `tokens from PURCHASES are saved in cache when acknowledging`() {
        val googlePurchaseWrapper = getMockedPurchaseWrapper()
        val token = googlePurchaseWrapper.purchaseToken

        every {
            mockDeviceCache.addSuccessfullyPostedToken(token, any())
        } just Runs

        wrapper.consumeAndSave(
            finishTransactions = true,
            purchase = googlePurchaseWrapper,
            shouldConsume = true,
            initiationSource = PostReceiptInitiationSource.PURCHASE,
        )

        assertThat(capturedAcknowledgeResponseListener.isCaptured).isTrue
        capturedAcknowledgeResponseListener.captured.onAcknowledgePurchaseResponse(
            billingClientOKResult
        )

        verify(exactly = 1) {
            mockDeviceCache.addSuccessfullyPostedToken(token, any())
        }
    }

    @Test
    fun `restored tokens are saved in cache when acknowledging`() {
        val googleRecordWrapper = getMockedPurchaseWrapper()
        val token = googleRecordWrapper.purchaseToken

        every {
            mockDeviceCache.addSuccessfullyPostedToken(token, any())
        } just Runs

        wrapper.consumeAndSave(
            finishTransactions = true,
            purchase = googleRecordWrapper,
            shouldConsume = true,
            initiationSource = PostReceiptInitiationSource.RESTORE,
        )

        assertThat(capturedAcknowledgeResponseListener.isCaptured).isTrue
        capturedAcknowledgeResponseListener.captured.onAcknowledgePurchaseResponse(
            billingClientOKResult
        )

        verify(exactly = 1) {
            mockDeviceCache.addSuccessfullyPostedToken(token, any())
        }
    }

    @Test
    fun `tokens are not saved in cache if acknowledge fails`() {
        val googlePurchaseWrapper = getMockedPurchaseWrapper()
        val token = googlePurchaseWrapper.purchaseToken

        wrapper.consumeAndSave(
            finishTransactions = true,
            purchase = googlePurchaseWrapper,
            shouldConsume = true,
            initiationSource = PostReceiptInitiationSource.UNSYNCED_ACTIVE_PURCHASES,
        )

        assertThat(capturedAcknowledgeResponseListener.isCaptured).isTrue
        capturedAcknowledgeResponseListener.captured.onAcknowledgePurchaseResponse(
            BillingClient.BillingResponseCode.SERVICE_UNAVAILABLE.buildResult()
        )

        verify(exactly = 0) {
            mockDeviceCache.addSuccessfullyPostedToken(token, any())
        }
    }

    @Test
    fun `restored tokens are not save in cache if acknowledge fails`() {
        val googleRecordWrapper = getMockedPurchaseWrapper()
        val token = googleRecordWrapper.purchaseToken

        wrapper.consumeAndSave(
            finishTransactions = true,
            purchase = googleRecordWrapper,
            shouldConsume = true,
            initiationSource = PostReceiptInitiationSource.RESTORE
        )

        assertThat(capturedAcknowledgeResponseListener.isCaptured).isTrue
        capturedAcknowledgeResponseListener.captured.onAcknowledgePurchaseResponse(
            BillingClient.BillingResponseCode.SERVICE_UNAVAILABLE.buildResult()
        )

        verify(exactly = 0) {
            mockDeviceCache.addSuccessfullyPostedToken(token, any())
        }
    }

    @Test
    fun `subscriptions are acknowledged`() {
        val googlePurchaseWrapper = getMockedPurchaseWrapper()
        val token = googlePurchaseWrapper.purchaseToken

        every {
            mockDeviceCache.addSuccessfullyPostedToken(token, any())
        } just Runs

        wrapper.consumeAndSave(
            finishTransactions = true,
            purchase = googlePurchaseWrapper,
            shouldConsume = true,
            initiationSource = PostReceiptInitiationSource.UNSYNCED_ACTIVE_PURCHASES
        )

        assertThat(capturedAcknowledgeResponseListener.isCaptured).isTrue
        capturedAcknowledgeResponseListener.captured.onAcknowledgePurchaseResponse(
            billingClientOKResult
        )

        assertThat(capturedAcknowledgePurchaseParams.isCaptured).isTrue
        val capturedAcknowledgeParams = capturedAcknowledgePurchaseParams.captured
        assertThat(capturedAcknowledgeParams.purchaseToken).isEqualTo(token)
    }

    @Test
    fun `subscriptions are acknowledged even if shouldConsume is false`() {
        val googlePurchaseWrapper = getMockedPurchaseWrapper()
        val token = googlePurchaseWrapper.purchaseToken

        every {
            mockDeviceCache.addSuccessfullyPostedToken(token, any())
        } just Runs

        wrapper.consumeAndSave(
            finishTransactions = true,
            purchase = googlePurchaseWrapper,
            shouldConsume = false,
            initiationSource = PostReceiptInitiationSource.UNSYNCED_ACTIVE_PURCHASES
        )

        assertThat(capturedAcknowledgeResponseListener.isCaptured).isTrue
        capturedAcknowledgeResponseListener.captured.onAcknowledgePurchaseResponse(
            billingClientOKResult
        )

        assertThat(capturedAcknowledgePurchaseParams.isCaptured).isTrue
        val capturedAcknowledgeParams = capturedAcknowledgePurchaseParams.captured
        assertThat(capturedAcknowledgeParams.purchaseToken).isEqualTo(token)
    }

    @Test
    fun `non-consumables are acknowledged even if shouldConsume is false`() {
        val googlePurchaseWrapper = getMockedPurchaseWrapper(
            productId = "non-consumable",
            productType = ProductType.INAPP,
            acknowledged = false
        )
        val token = googlePurchaseWrapper.purchaseToken

        every {
            mockDeviceCache.addSuccessfullyPostedToken(token, any())
        } just Runs

        wrapper.consumeAndSave(
            finishTransactions = true,
            purchase = googlePurchaseWrapper,
            shouldConsume = false,
            initiationSource = PostReceiptInitiationSource.UNSYNCED_ACTIVE_PURCHASES
        )

        assertThat(capturedAcknowledgeResponseListener.isCaptured).isTrue
        capturedAcknowledgeResponseListener.captured.onAcknowledgePurchaseResponse(
            billingClientOKResult
        )

        assertThat(capturedAcknowledgePurchaseParams.isCaptured).isTrue
        val capturedAcknowledgeParams = capturedAcknowledgePurchaseParams.captured
        assertThat(capturedAcknowledgeParams.purchaseToken).isEqualTo(token)
    }

    @Test
    fun `non-consumables are not acknowledged if shouldConsume is false and they are already acknowledged`() {
        val googlePurchaseWrapper = getMockedPurchaseWrapper(
            productId = "non-consumable",
            productType = ProductType.INAPP,
            acknowledged = true
        )
        val token = googlePurchaseWrapper.purchaseToken

        every {
            mockDeviceCache.addSuccessfullyPostedToken(token, any())
        } just Runs

        wrapper.consumeAndSave(
            finishTransactions = true,
            purchase = googlePurchaseWrapper,
            shouldConsume = false,
            initiationSource = PostReceiptInitiationSource.UNSYNCED_ACTIVE_PURCHASES
        )

        assertThat(capturedAcknowledgeResponseListener.isCaptured).isFalse
        assertThat(capturedAcknowledgePurchaseParams.isCaptured).isFalse
    }

    @Test
    fun `restored subscriptions are acknowledged`() {
        val googleRecordWrapper = getMockedPurchaseWrapper()
        val token = googleRecordWrapper.purchaseToken

        every {
            mockDeviceCache.addSuccessfullyPostedToken(token, any())
        } just Runs

        wrapper.consumeAndSave(
            finishTransactions = true,
            purchase = googleRecordWrapper,
            shouldConsume = true,
            initiationSource = PostReceiptInitiationSource.RESTORE,
        )

        assertThat(capturedAcknowledgeResponseListener.isCaptured).isTrue
        capturedAcknowledgeResponseListener.captured.onAcknowledgePurchaseResponse(
            billingClientOKResult
        )

        assertThat(capturedAcknowledgePurchaseParams.isCaptured).isTrue
        val capturedAcknowledgeParams = capturedAcknowledgePurchaseParams.captured
        assertThat(capturedAcknowledgeParams.purchaseToken).isEqualTo(token)
    }

    @Test
    fun `if it shouldn't finish transactions, don't acknowledge and save it in cache`() {
        val googlePurchaseWrapper = getMockedPurchaseWrapper()
        val token = googlePurchaseWrapper.purchaseToken

        every {
            mockDeviceCache.addSuccessfullyPostedToken(token, any())
        } just Runs

        wrapper.consumeAndSave(
            finishTransactions = false,
            purchase = googlePurchaseWrapper,
            shouldConsume = true,
            initiationSource = PostReceiptInitiationSource.UNSYNCED_ACTIVE_PURCHASES,
        )

        verify(exactly = 0) {
            mockClient.acknowledgePurchase(any(), any())
        }

        verify(exactly = 1) {
            mockDeviceCache.addSuccessfullyPostedToken(token, any())
        }
    }

    @Test
    fun `if it shouldn't finish restored transactions, don't acknowledge and save it in cache`() {
        val googleRecordWrapper = getMockedPurchaseWrapper()
        val token = googleRecordWrapper.purchaseToken

        every {
            mockDeviceCache.addSuccessfullyPostedToken(token, any())
        } just Runs

        wrapper.consumeAndSave(
            finishTransactions = false,
            purchase = googleRecordWrapper,
            shouldConsume = true,
            initiationSource = PostReceiptInitiationSource.RESTORE,
        )

        verify(exactly = 0) {
            mockClient.acknowledgePurchase(any(), any())
        }

        verify(exactly = 1) {
            mockDeviceCache.addSuccessfullyPostedToken(token, any())
        }
    }

    @Test
    fun `Do not acknowledge purchases that are already acknowledged`() {
        val googlePurchaseWrapper = getMockedPurchaseWrapper(acknowledged = true)
        val token = googlePurchaseWrapper.purchaseToken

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

        verify(exactly = 1) {
            mockDeviceCache.addSuccessfullyPostedToken(token, any())
        }
    }

    @Test
    fun `ITEM_NOT_OWNED when restoring has special error message`() {
        val (receivedError, timesRetried) = runExpectingError(
            PostReceiptInitiationSource.RESTORE,
            BillingClient.BillingResponseCode.ITEM_NOT_OWNED,
        )

        assertThat(timesRetried).isEqualTo(1)
        assertThat(receivedError).isNotNull
        assertThat(receivedError!!.code).isEqualTo(PurchasesErrorCode.PurchaseNotAllowedError)
        assertThat(receivedError!!.underlyingErrorMessage).isEqualTo(PurchaseStrings.ACKNOWLEDGING_PURCHASE_ERROR_RESTORE)
    }

    // region retries

    @Test
    fun `foreground acknowledgement stops after three disconnected retries`() {
        every { mockClient.acknowledgePurchase(any(), any()) } answers {
            secondArg<AcknowledgePurchaseResponseListener>().onAcknowledgePurchaseResponse(billingClientDisconnectedResult)
        }
        val delays = mutableListOf<Long>()
        val errors = mutableListOf<PurchasesErrorCode>()
        AcknowledgePurchaseUseCase(
            AcknowledgePurchaseUseCaseParams("purchaseToken", PostReceiptInitiationSource.PURCHASE, appInBackground = false),
            { Assertions.fail("Unexpected acknowledgement") },
            { errors.add(it.code) },
            withConnectedClient = { it.invoke(mockClient) },
            executeRequestOnUIThread = { delay, request ->
                delays.add(delay)
                request(null)
            },
        ).run()

        assertThat(delays).containsExactly(0L, 878L, 1756L, 3512L)
        assertThat(errors).containsExactly(PurchasesErrorCode.StoreProblemError)
    }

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
    fun `If service returns SERVICE_UNAVAILABLE, retries with backoff a few times then error if user in session for purchases`() {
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
    fun `If SERVICE_UNAVAILABLE, retries with backoff a few times then error if user in session acking unsynced active purchases`() {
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

    /**
     * Runs the use case with a client that always answers [responseCode].
     * Returns the error, how many times the client was used and the delay of each attempt.
     */
    private fun runExpectingError(
        initiationSource: PostReceiptInitiationSource,
        @BillingClient.BillingResponseCode responseCode: Int,
        appInBackground: Boolean = false,
    ): Triple<PurchasesError?, Int, List<Long>> {
        every { mockClient.acknowledgePurchase(any(), any()) } answers {
            secondArg<AcknowledgePurchaseResponseListener>().onAcknowledgePurchaseResponse(responseCode.buildResult())
        }
        var receivedError: PurchasesError? = null
        var timesRetried = 0
        val capturedDelays = mutableListOf<Long>()
        AcknowledgePurchaseUseCase(
            AcknowledgePurchaseUseCaseParams("purchaseToken", initiationSource, appInBackground = appInBackground),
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
        every { mockClient.acknowledgePurchase(any(), any()) } answers {
            secondArg<AcknowledgePurchaseResponseListener>().onAcknowledgePurchaseResponse(
                if (timesExecutedInMainThread == 1) billingClientDisconnectedResult else billingClientOKResult,
            )
        }
        AcknowledgePurchaseUseCase(
            AcknowledgePurchaseUseCaseParams("purchaseToken", initiationSource, appInBackground = false),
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
        productId: String = "sub",
        productType: ProductType = ProductType.SUBS,
        acknowledged: Boolean = false
    ): StoreTransaction {
        val p = stubGooglePurchase(
            productIds = listOf(productId),
            purchaseToken = "token",
            purchaseState = Purchase.PurchaseState.PURCHASED,
            acknowledged = acknowledged
        )

        return p.toStoreTransaction(productType, PresentedOfferingContext("offering_a"))
    }

}
