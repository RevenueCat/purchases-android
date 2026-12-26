package com.revenuecat.purchases.google.usecase

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.android.billingclient.api.BillingClient
import com.android.billingclient.api.BillingResult
import com.android.billingclient.api.ProductDetailsResponseListener
import com.android.billingclient.api.QueryProductDetailsParams
import com.android.billingclient.api.QueryProductDetailsResult
import com.android.billingclient.api.UnfetchedProduct
import com.revenuecat.purchases.LogHandler
import com.revenuecat.purchases.LogLevel
import com.revenuecat.purchases.ProductType
import com.revenuecat.purchases.PurchasesError
import com.revenuecat.purchases.PurchasesErrorCode
import com.revenuecat.purchases.google.BillingWrapperTest
import com.revenuecat.purchases.google.productId
import com.revenuecat.purchases.google.productList
import com.revenuecat.purchases.google.productType
import com.revenuecat.purchases.models.StoreProduct
import com.revenuecat.purchases.common.Config as PurchasesConfig
import com.revenuecat.purchases.common.currentLogHandler
import com.revenuecat.purchases.utils.mockProductDetails
import io.mockk.Runs
import io.mockk.every
import io.mockk.just
import io.mockk.mockk
import io.mockk.mockkStatic
import io.mockk.slot
import io.mockk.unmockkStatic
import io.mockk.verify
import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.api.Assertions.fail
import org.assertj.core.api.AssertionsForClassTypes
import org.assertj.core.data.Offset
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import java.util.Date
import java.util.concurrent.CountDownLatch
import java.util.concurrent.atomic.AtomicInteger
import kotlin.time.Duration.Companion.milliseconds

@Suppress("MagicNumber", "FunctionNaming", "TooManyFunctions", "MaximumLineLength", "MaxLineLength")
@RunWith(AndroidJUnit4::class)
@Config(manifest = Config.NONE)
internal class QueryProductDetailsUseCaseTest : BaseBillingUseCaseTest() {

    private val emptyResponseResult = QueryProductDetailsResult.create(emptyList(), emptyList())

    private lateinit var mockProductDetailsResult: QueryProductDetailsResult

    private var storeProducts: List<StoreProduct>? = null

    @Before
    override fun setup() {
        super.setup()
        mockProductDetailsResult = QueryProductDetailsResult.create(listOf(mockProductDetails()), emptyList())
    }

    @Test
    fun whenProductDetailsIsEmptyPassAnEmptyListToTheListener() {
        mockEmptyProductDetailsResponse()

        val productIDs = setOf("product_a")

        var receivedList: List<StoreProduct>? = null
        wrapper.queryProductDetailsAsync(
            productType = ProductType.SUBS,
            productIds = productIDs,
            onReceive = {
                receivedList = it
            },
            onError = {
                AssertionsForClassTypes.fail("shouldn't be an error")
            },
        )

        assertThat(receivedList).isNotNull
        assertThat(receivedList!!.size).isZero
    }

    @Test
    fun `logUnfetchedProducts works`() {
        val unfetchedProduct = UnfetchedProduct.fromJson(
            """{"productId":"missing_product","type":"subs","statusCode":3,"serializedDocid":""}""",
        )
        val result = QueryProductDetailsResult.create(emptyList(), listOf(unfetchedProduct))
        val listener = slot<ProductDetailsResponseListener>()
        every { mockClient.queryProductDetailsAsync(any(), capture(listener)) } answers {
            listener.captured.onProductDetailsResponse(billingClientOKResult, result)
        }

        val previousLogHandler = currentLogHandler
        val previousLogLevel = PurchasesConfig.logLevel
        val loggedMessages = mutableListOf<String>()
        currentLogHandler = object : LogHandler {
            override fun v(tag: String, msg: String) = Unit
            override fun d(tag: String, msg: String) = Unit
            override fun i(tag: String, msg: String) { loggedMessages.add(msg) }
            override fun w(tag: String, msg: String) = Unit
            override fun e(tag: String, msg: String, throwable: Throwable?) = Unit
        }
        PurchasesConfig.logLevel = LogLevel.VERBOSE

        try {
            val expectedMissingProductDetailsLog =
                "ℹ️ Missing productDetails: UnfetchedProduct{productId='missing_product', productType='subs', statusCode=3}"
            val expectedUnfetchedProductLog =
                "ℹ️ Product not found: missing_product - Product Type: subs, Reason: PRODUCT_NOT_FOUND, Serialized doc ID: "

            listOf(false, true).forEach { logUnfetchedProducts ->
                val loggedMessagesBeforeQuery = loggedMessages.size
                wrapper.queryProductDetailsAsync(
                    productType = ProductType.SUBS,
                    productIds = setOf("missing_product"),
                    logUnfetchedProducts = logUnfetchedProducts,
                    onReceive = {},
                    onError = { fail("shouldn't be an error") },
                )

                val queryLogs = loggedMessages.drop(loggedMessagesBeforeQuery)
                if (logUnfetchedProducts) {
                    assertThat(queryLogs).contains(
                        expectedMissingProductDetailsLog,
                        expectedUnfetchedProductLog,
                    )
                } else {
                    assertThat(queryLogs).doesNotContain(
                        expectedMissingProductDetailsLog,
                        expectedUnfetchedProductLog,
                    )
                }
            }
        } finally {
            currentLogHandler = previousLogHandler
            PurchasesConfig.logLevel = previousLogLevel
        }
    }

    @Test
    fun `product type defaults to INAPP when querying product details`() {
        val slot = slot<QueryProductDetailsParams>()
        every {
            mockClient.queryProductDetailsAsync(
                capture(slot),
                any(),
            )
        } just Runs

        val productIDs = setOf("product_a")

        wrapper.queryProductDetailsAsync(
            productType = ProductType.UNKNOWN,
            productIds = productIDs,
            onReceive = {
                this@QueryProductDetailsUseCaseTest.storeProducts = it
            },
            onError = {
                AssertionsForClassTypes.fail("shouldn't be an error")
            },
        )

        assertThat(slot.isCaptured).isTrue
        assertThat(slot.captured.productList[0].productType).isEqualTo(BillingClient.ProductType.INAPP)
    }

    @Test
    fun `queryProductDetails filters empty productIds before querying BillingClient`() {
        val productIdsSet = setOf("abcd", "", "1", "")

        val slot = slot<QueryProductDetailsParams>()
        every {
            mockClient.queryProductDetailsAsync(capture(slot), any())
        } just Runs

        wrapper.queryProductDetailsAsync(
            productType = ProductType.SUBS,
            productIds = productIdsSet,
            onReceive = {},
            onError = {
                AssertionsForClassTypes.fail("shouldn't be an error")
            },
        )

        assertThat(slot.captured).isNotNull
        val queryProductDetailsParamsProductList = slot.captured.productList
        val queriedProductIds = queryProductDetailsParamsProductList.map { it.productId }
        assertThat(queriedProductIds).isEqualTo(productIdsSet.filter { it.isNotEmpty() })
    }

    @Test
    fun `queryProductDetails with empty list returns empty list and does not query BillingClient`() {
        wrapper.queryProductDetailsAsync(
            productType = ProductType.SUBS,
            productIds = emptySet(),
            onReceive = {
                assertThat(it).isEmpty()
            },
            onError = {
                AssertionsForClassTypes.fail("shouldn't be an error")
            },
        )

        verify(exactly = 0) {
            mockClient.queryProductDetailsAsync(any(), any())
        }
    }

    @Test
    fun `queryProductDetails with only empty productIds returns empty list and does not query BillingClient`() {
        wrapper.queryProductDetailsAsync(
            productType = ProductType.SUBS,
            productIds = setOf("", ""),
            onReceive = {
                assertThat(it).isEmpty()
            },
            onError = {
                AssertionsForClassTypes.fail("shouldn't be an error")
            },
        )

        verify(exactly = 0) {
            mockClient.queryProductDetailsAsync(any(), any())
        }
    }

    @Test
    fun `queryProductDetailsAsync only calls one response when BillingClient responds twice`() {
        var numCallbacks = 0

        val slot = slot<ProductDetailsResponseListener>()
        every {
            mockClient.queryProductDetailsAsync(
                any(),
                capture(slot),
            )
        } answers {
            slot.captured.onProductDetailsResponse(billingClientOKResult, emptyResponseResult)
            slot.captured.onProductDetailsResponse(billingClientOKResult, emptyResponseResult)
        }

        wrapper.queryProductDetailsAsync(
            productType = ProductType.SUBS,
            productIds = setOf("asdf", "asdf"),
            onReceive = {
                Thread.sleep(200)
                numCallbacks++
            },
            onError = {
                numCallbacks++
            },
        )

        assertThat(numCallbacks).isEqualTo(1)
    }

    @Test
    fun `queryProductDetailsAsync only calls one response when BillingClient responds twice in separate threads`() {
        val numCallbacks = AtomicInteger(0)

        val slot = slot<ProductDetailsResponseListener>()
        val lock = CountDownLatch(3)
        every {
            mockClient.queryProductDetailsAsync(
                any(),
                capture(slot),
            )
        } answers {
            Thread {
                slot.captured.onProductDetailsResponse(billingClientOKResult, emptyResponseResult)
                lock.countDown()
            }.start()

            Thread {
                slot.captured.onProductDetailsResponse(billingClientOKResult, emptyResponseResult)
                lock.countDown()
            }.start()
        }

        wrapper.queryProductDetailsAsync(
            productType = ProductType.SUBS,
            productIds = setOf("asdf"),
            onReceive = {
                // ensuring we don't hit an edge case where numCallbacks doesn't increment before the final assert
                numCallbacks.incrementAndGet()
                lock.countDown()
            },
            onError = {
                AssertionsForClassTypes.fail("shouldn't be an error")
            },
        )

        lock.await()
        assertThat(lock.count).isEqualTo(0)

        assertThat(numCallbacks.get()).isEqualTo(1)
    }

    // region retries

    @Test
    fun `If service is disconnected, re-executeRequestOnUIThread`() {
        val slot = slot<ProductDetailsResponseListener>()
        val queryProductDetailsStubbing = every {
            mockClient.queryProductDetailsAsync(
                any(),
                capture(slot),
            )
        }
        val productIDs = setOf("product_a")
        var receivedList: List<StoreProduct>? = null
        var timesExecutedInMainThread = 0
        val useCase = QueryProductDetailsUseCase(
            QueryProductDetailsUseCaseParams(
                mockDateProvider,
                mockDiagnosticsTracker,
                productIDs,
                ProductType.SUBS,
                appInBackground = false,
            ),
            { received ->
                receivedList = received
            },
            { _ ->
                fail("shouldn't be an error")
            },
            withConnectedClient = {
                it.invoke(mockClient)
            },
            executeRequestOnUIThread = { _, request ->
                timesExecutedInMainThread++

                queryProductDetailsStubbing answers {
                    if (timesExecutedInMainThread == 1) {
                        slot.captured.onProductDetailsResponse(
                            billingClientDisconnectedResult,
                            emptyResponseResult,
                        )
                    } else {
                        slot.captured.onProductDetailsResponse(
                            billingClientOKResult,
                            mockProductDetailsResult,
                        )
                    }
                }

                request(null)
            },
        )

        useCase.run()

        assertThat(timesExecutedInMainThread).isEqualTo(2)
        assertThat(receivedList).isNotNull
        assertThat(receivedList!!.size).isOne
    }

    @Test
    fun `If service returns NETWORK_ERROR, re-execute a max of 3 times`() {
        val slot = slot<ProductDetailsResponseListener>()
        val queryProductDetailsStubbing = every {
            mockClient.queryProductDetailsAsync(
                any(),
                capture(slot),
            )
        }
        val productIDs = setOf("product_a")
        var receivedError: PurchasesError? = null
        var timesRetried = 0
        val useCase = QueryProductDetailsUseCase(
            QueryProductDetailsUseCaseParams(
                mockDateProvider,
                mockDiagnosticsTracker,
                productIDs,
                ProductType.SUBS,
                appInBackground = false,
            ),
            { _ ->
                fail("shouldn't be success")
            },
            { error ->
                receivedError = error
            },
            withConnectedClient = {
                timesRetried++
                it.invoke(mockClient)
            },
            executeRequestOnUIThread = { _, request ->
                queryProductDetailsStubbing answers {
                    slot.captured.onProductDetailsResponse(
                        BillingClient.BillingResponseCode.NETWORK_ERROR.buildResult(),
                        emptyResponseResult,
                    )
                }

                request(null)
            },
        )

        useCase.run()

        assertThat(timesRetried).isEqualTo(4) // First attempt plus 3 retries
        assertThat(receivedError).isNotNull
        assertThat(receivedError!!.code).isEqualTo(PurchasesErrorCode.NetworkError)
    }

    @Test
    fun `If service returns SERVICE_UNAVAILABLE, re-execute with backoff`() {
        val slot = slot<ProductDetailsResponseListener>()
        val queryProductDetailsStubbing = every {
            mockClient.queryProductDetailsAsync(
                any(),
                capture(slot),
            )
        }
        val productIDs = setOf("product_a")
        var receivedError: PurchasesError? = null
        val capturedDelays = mutableListOf<Long>()
        val useCase = QueryProductDetailsUseCase(
            QueryProductDetailsUseCaseParams(
                mockDateProvider,
                mockDiagnosticsTracker,
                productIDs,
                ProductType.SUBS,
                appInBackground = true,
            ),
            { _ ->
                fail("shouldn't be success")
            },
            { error ->
                receivedError = error
            },
            withConnectedClient = {
                it.invoke(mockClient)
            },
            executeRequestOnUIThread = { delay, request ->
                capturedDelays.add(delay)
                queryProductDetailsStubbing answers {
                    slot.captured.onProductDetailsResponse(
                        BillingClient.BillingResponseCode.SERVICE_UNAVAILABLE.buildResult(),
                        emptyResponseResult,
                    )
                }

                request(null)
            },
        )

        useCase.run()

        assertThat(capturedDelays.size).isEqualTo(12)
        assertThat(
            capturedDelays.last(),
        ).isCloseTo(RETRY_TIMER_MAX_TIME.inWholeMilliseconds, Offset.offset(1000L))
        assertThat(receivedError).isNotNull
        assertThat(receivedError!!.code).isEqualTo(PurchasesErrorCode.StoreProblemError)
    }

    @Test
    fun `If service returns SERVICE_UNAVAILABLE, retry with backoff a few times then error if user in session`() {
        val slot = slot<ProductDetailsResponseListener>()
        val queryProductDetailsStubbing = every {
            mockClient.queryProductDetailsAsync(
                any(),
                capture(slot),
            )
        }
        val productIDs = setOf("product_a")
        var receivedError: PurchasesError? = null
        var timesRetried = 0
        val capturedDelays = mutableListOf<Long>()
        val useCase = QueryProductDetailsUseCase(
            QueryProductDetailsUseCaseParams(
                mockDateProvider,
                mockDiagnosticsTracker,
                productIDs,
                ProductType.SUBS,
                appInBackground = false,
            ),
            { _ ->
                fail("shouldn't be success")
            },
            { error ->
                receivedError = error
            },
            withConnectedClient = {
                timesRetried++
                it.invoke(mockClient)
            },
            executeRequestOnUIThread = { delay, request ->
                capturedDelays.add(delay)
                queryProductDetailsStubbing answers {
                    slot.captured.onProductDetailsResponse(
                        BillingClient.BillingResponseCode.SERVICE_UNAVAILABLE.buildResult(),
                        emptyResponseResult,
                    )
                }

                request(null)
            },
        )

        useCase.run()

        assertThat(timesRetried).isEqualTo(4)
        assertThat(capturedDelays.last())
            .isCloseTo(RETRY_TIMER_SERVICE_UNAVAILABLE_MAX_TIME_FOREGROUND.inWholeMilliseconds, Offset.offset(1000L))
        assertThat(receivedError).isNotNull
        assertThat(receivedError!!.code).isEqualTo(PurchasesErrorCode.StoreProblemError)
    }

    @Test
    fun `If service returns ERROR, re-execute a max of 3 times`() {
        val slot = slot<ProductDetailsResponseListener>()
        val queryProductDetailsStubbing = every {
            mockClient.queryProductDetailsAsync(
                any(),
                capture(slot),
            )
        }
        val productIDs = setOf("product_a")
        var receivedError: PurchasesError? = null
        var timesRetried = 0
        val useCase = QueryProductDetailsUseCase(
            QueryProductDetailsUseCaseParams(
                mockDateProvider,
                mockDiagnosticsTracker,
                productIDs,
                ProductType.SUBS,
                appInBackground = false,
            ),
            { _ ->
                fail("shouldn't be success")
            },
            { error ->
                receivedError = error
            },
            withConnectedClient = {
                timesRetried++
                it.invoke(mockClient)
            },
            executeRequestOnUIThread = { _, request ->
                queryProductDetailsStubbing answers {
                    slot.captured.onProductDetailsResponse(
                        BillingClient.BillingResponseCode.ERROR.buildResult(),
                        emptyResponseResult,
                    )
                }

                request(null)
            },
        )

        useCase.run()

        assertThat(timesRetried).isEqualTo(4) // First attempt plus 3 retries
        assertThat(receivedError).isNotNull
        assertThat(receivedError!!.code).isEqualTo(PurchasesErrorCode.StoreProblemError)
    }

    @Test
    fun `If service returns ITEM_UNAVAILABLE, doesn't retry`() {
        val slot = slot<ProductDetailsResponseListener>()
        val queryProductDetailsStubbing = every {
            mockClient.queryProductDetailsAsync(
                any(),
                capture(slot),
            )
        }
        val productIDs = setOf("product_a")
        var receivedError: PurchasesError? = null
        var timesRetried = 0
        val useCase = QueryProductDetailsUseCase(
            QueryProductDetailsUseCaseParams(
                mockDateProvider,
                mockDiagnosticsTracker,
                productIDs,
                ProductType.SUBS,
                appInBackground = false,
            ),
            { _ ->
                fail("shouldn't be success")
            },
            { error ->
                receivedError = error
            },
            withConnectedClient = {
                timesRetried++
                it.invoke(mockClient)
            },
            executeRequestOnUIThread = { _, request ->
                queryProductDetailsStubbing answers {
                    slot.captured.onProductDetailsResponse(
                        BillingClient.BillingResponseCode.ITEM_UNAVAILABLE.buildResult(),
                        emptyResponseResult,
                    )
                }

                request(null)
            },
        )

        useCase.run()

        assertThat(timesRetried).isEqualTo(1)
        assertThat(receivedError).isNotNull
        assertThat(receivedError!!.code).isEqualTo(PurchasesErrorCode.ProductNotAvailableForPurchaseError)
    }

    // endregion retries

    @Test
    fun `If ExceptionInInitializerError is thrown when building QueryProductDetailsParams, returns StoreProblemError`() {
        val receivedError = queryProductDetailsWithSetProductListThrowing(
            ExceptionInInitializerError(RuntimeException("Simulated ExceptionInInitializerError")),
        )

        assertThat(receivedError).isNotNull
        assertThat(receivedError!!.code).isEqualTo(PurchasesErrorCode.StoreProblemError)
        assertThat(
            receivedError.underlyingErrorMessage,
        ).isEqualTo(
            "Error while building QueryProductDetailsParams in Billing client: Simulated ExceptionInInitializerError",
        )
    }

    @Test
    fun `If NoClassDefFoundError is thrown when building QueryProductDetailsParams, returns StoreProblemError`() {
        // A class whose static initializer failed throws ExceptionInInitializerError only on first use.
        // Later uses in the same process throw NoClassDefFoundError caused by the original error.
        val receivedError = queryProductDetailsWithSetProductListThrowing(
            NoClassDefFoundError("Simulated NoClassDefFoundError").apply {
                initCause(ExceptionInInitializerError(RuntimeException("Simulated root cause")))
            },
        )

        assertThat(receivedError).isNotNull
        assertThat(receivedError!!.code).isEqualTo(PurchasesErrorCode.StoreProblemError)
        assertThat(
            receivedError.underlyingErrorMessage,
        ).isEqualTo(
            "Error while building QueryProductDetailsParams in Billing client: Simulated root cause",
        )
    }

    private fun queryProductDetailsWithSetProductListThrowing(error: Throwable): PurchasesError? {
        var receivedError: PurchasesError? = null

        val mockBuilder = mockk<QueryProductDetailsParams.Builder>()
        every { mockBuilder.setProductList(any()) } throws error

        mockkStatic(QueryProductDetailsParams::class)
        try {
            every { QueryProductDetailsParams.newBuilder() } returns mockBuilder

            val useCase = QueryProductDetailsUseCase(
                QueryProductDetailsUseCaseParams(
                    mockDateProvider,
                    mockDiagnosticsTracker,
                    setOf("product_a"),
                    ProductType.SUBS,
                    appInBackground = false,
                ),
                { _ ->
                    fail("shouldn't be success")
                },
                { error ->
                    receivedError = error
                },
                withConnectedClient = {
                    it.invoke(mockClient)
                },
                executeRequestOnUIThread = { _, request ->
                    request(null)
                },
            )

            useCase.run()
        } finally {
            unmockkStatic(QueryProductDetailsParams::class)
        }

        return receivedError
    }

    // region diagnostics

    @Test
    fun `querySkuDetailsAsync tracks diagnostics call with correct parameters`() {
        every { mockDateProvider.now } returnsMany listOf(
            Date(BillingWrapperTest.Companion.timestamp0),
            Date(
                BillingWrapperTest.Companion.timestamp123,
            ),
        )

        val result = BillingResult.newBuilder()
            .setResponseCode(BillingClient.BillingResponseCode.OK)
            .setDebugMessage("test-debug-message")
            .build()
        val slot = slot<ProductDetailsResponseListener>()
        every {
            mockClient.queryProductDetailsAsync(
                any(),
                capture(slot),
            )
        } answers {
            slot.captured.onProductDetailsResponse(
                result,
                QueryProductDetailsResult.create(emptyList(), emptyList()),
            )
        }

        wrapper.queryProductDetailsAsync(
            productType = ProductType.SUBS,
            productIds = setOf("test-sku"),
            onReceive = {},
            onError = { fail("shouldn't be an error") },
        )

        verify(exactly = 1) {
            mockDiagnosticsTracker.trackGoogleQueryProductDetailsRequest(
                setOf("test-sku"),
                BillingClient.ProductType.SUBS,
                BillingClient.BillingResponseCode.OK,
                billingDebugMessage = "test-debug-message",
                responseTime = 123.milliseconds,
            )
        }
    }

    @Test
    fun `querySkuDetailsAsync tracks diagnostics call with correct parameters on error`() {
        every { mockDateProvider.now } returnsMany listOf(
            Date(BillingWrapperTest.Companion.timestamp0),
            Date(
                BillingWrapperTest.Companion.timestamp123,
            ),
        )

        val result = BillingResult.newBuilder()
            .setResponseCode(BillingClient.BillingResponseCode.DEVELOPER_ERROR)
            .setDebugMessage("test-debug-message")
            .build()
        val slot = slot<ProductDetailsResponseListener>()
        every {
            mockClient.queryProductDetailsAsync(
                any(),
                capture(slot),
            )
        } answers {
            slot.captured.onProductDetailsResponse(
                result,
                QueryProductDetailsResult.create(emptyList(), emptyList()),
            )
        }

        wrapper.queryProductDetailsAsync(
            productType = ProductType.SUBS,
            productIds = setOf("test-sku"),
            onReceive = { fail("should be an error") },
            onError = {},
        )

        verify(exactly = 1) {
            mockDiagnosticsTracker.trackGoogleQueryProductDetailsRequest(
                setOf("test-sku"),
                BillingClient.ProductType.SUBS,
                BillingClient.BillingResponseCode.DEVELOPER_ERROR,
                billingDebugMessage = "test-debug-message",
                responseTime = 123.milliseconds,
            )
        }
    }

    // endregion diagnostics

    private fun mockEmptyProductDetailsResponse() {
        val slot = slot<ProductDetailsResponseListener>()
        every {
            mockClient.queryProductDetailsAsync(
                any(),
                capture(slot),
            )
        } answers {
            slot.captured.onProductDetailsResponse(billingClientOKResult, emptyResponseResult)
        }
    }
}
