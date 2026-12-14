package com.revenuecat.purchases.common.backend

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.revenuecat.purchases.CustomerInfo
import com.revenuecat.purchases.InternalRevenueCatAPI
import com.revenuecat.purchases.PurchasesError
import com.revenuecat.purchases.Store
import com.revenuecat.purchases.common.AppConfig
import com.revenuecat.purchases.common.Backend
import com.revenuecat.purchases.common.BackendHelper
import com.revenuecat.purchases.common.CustomerInfoFactory
import com.revenuecat.purchases.common.Delay
import com.revenuecat.purchases.common.Dispatcher
import com.revenuecat.purchases.common.HTTPClient
import com.revenuecat.purchases.common.createResult
import com.revenuecat.purchases.common.networking.Endpoint
import com.revenuecat.purchases.common.networking.HTTPResult
import io.mockk.every
import io.mockk.mockk
import io.mockk.mockkObject
import io.mockk.unmockkObject
import org.assertj.core.api.Assertions.assertThat
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import java.io.IOException
import java.net.URL
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.ScheduledThreadPoolExecutor
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import kotlin.concurrent.thread
import kotlin.random.Random

@RunWith(AndroidJUnit4::class)
@Config(manifest = Config.NONE)
@OptIn(InternalRevenueCatAPI::class)
class BackendJitteredRequestDeduplicationTest {

    private val appUserID = "jerry"
    private val timeoutSeconds = 5L
    private val mockBaseURL = URL("http://mock-api-test.revenuecat.com/")
    private val appConfig: AppConfig = mockk<AppConfig>().apply {
        every { baseURL } returns mockBaseURL
        every { customEntitlementComputation } returns false
        every { fallbackBaseURLs } returns emptyList()
        every { store } returns Store.PLAY_STORE
    }
    private val httpClient: HTTPClient = mockk(relaxed = true)
    private val dispatcher = ManualDispatcher()
    private val backend = createBackend(dispatcher)

    private val requestCount = AtomicInteger()
    private val requestStarted = CountDownLatch(1)
    private val releaseRequest = CountDownLatch(1)

    @Before
    fun setup() {
        mockkObject(CustomerInfoFactory)
        every { CustomerInfoFactory.buildCustomerInfo(any()) } returns mockk()
    }

    @After
    fun tearDown() {
        unmockkObject(CustomerInfoFactory)
    }

    // region not started

    @Test
    fun `foreground offerings call supersedes a jittered one that has not started`() {
        mockOfferingsRequest()
        val background = OfferingsCall()
        val foreground = OfferingsCall()

        background.start(appInBackground = true)
        foreground.start(appInBackground = false)

        assertThat(dispatcher.delays).containsExactly(Delay.DEFAULT, Delay.NONE)

        dispatcher.run(1)
        assertThat(requestCount.get()).isEqualTo(1)
        assertThat(background.successes.get()).isEqualTo(1)
        assertThat(foreground.successes.get()).isEqualTo(1)

        dispatcher.run(0)
        assertThat(requestCount.get()).isEqualTo(1)
        assertThat(background.successes.get()).isEqualTo(1)
        assertThat(foreground.successes.get()).isEqualTo(1)
    }

    @Test
    fun `superseded jittered task serves a later background call and the newer task does nothing`() {
        mockOfferingsRequest()
        val first = OfferingsCall()
        val foreground = OfferingsCall()
        val later = OfferingsCall()

        first.start(appInBackground = true)
        foreground.start(appInBackground = false)
        dispatcher.run(1)
        later.start(appInBackground = true)
        assertThat(dispatcher.size).isEqualTo(3)

        dispatcher.run(0)
        assertThat(requestCount.get()).isEqualTo(2)
        assertThat(later.successes.get()).isEqualTo(1)

        dispatcher.run(2)
        assertThat(requestCount.get()).isEqualTo(2)
        assertThat(first.successes.get()).isEqualTo(1)
        assertThat(foreground.successes.get()).isEqualTo(1)
        assertThat(later.successes.get()).isEqualTo(1)
    }

    @Test
    fun `background offerings call joins a queued foreground one`() {
        mockOfferingsRequest()
        val foreground = OfferingsCall()
        val background = OfferingsCall()

        foreground.start(appInBackground = false)
        background.start(appInBackground = true)

        assertThat(dispatcher.delays).containsExactly(Delay.NONE)
        dispatcher.run(0)
        assertThat(requestCount.get()).isEqualTo(1)
        assertThat(foreground.successes.get()).isEqualTo(1)
        assertThat(background.successes.get()).isEqualTo(1)
    }

    // endregion

    // region in flight

    @Test
    fun `foreground offerings call joins a jittered one that is in flight`() {
        mockOfferingsRequest(blocking = true)
        val background = OfferingsCall()
        val foreground = OfferingsCall()

        background.start(appInBackground = true)
        val inFlight = dispatcher.runAsync(0)
        awaitOrFail(requestStarted)

        foreground.start(appInBackground = false)
        assertThat(dispatcher.size).isEqualTo(1)

        releaseRequest.countDown()
        joinOrFail(inFlight)
        assertThat(requestCount.get()).isEqualTo(1)
        assertThat(background.successes.get()).isEqualTo(1)
        assertThat(foreground.successes.get()).isEqualTo(1)
    }

    @Test
    fun `several foreground offerings calls join the same in flight jittered one`() {
        mockOfferingsRequest(blocking = true)
        val background = OfferingsCall()
        val foregrounds = List(3) { OfferingsCall() }

        background.start(appInBackground = true)
        val inFlight = dispatcher.runAsync(0)
        awaitOrFail(requestStarted)

        val callers = foregrounds.map { call -> thread { call.start(appInBackground = false) } }
        callers.forEach { joinOrFail(it) }
        assertThat(dispatcher.size).isEqualTo(1)

        releaseRequest.countDown()
        joinOrFail(inFlight)
        assertThat(requestCount.get()).isEqualTo(1)
        assertThat(foregrounds.map { it.successes.get() }).containsOnly(1)
    }

    @Test
    fun `foreground offerings call joining an in flight jittered one receives its error`() {
        mockOfferingsRequest(blocking = true, exception = IOException("no network"))
        val background = OfferingsCall()
        val foreground = OfferingsCall()

        background.start(appInBackground = true)
        val inFlight = dispatcher.runAsync(0)
        awaitOrFail(requestStarted)
        foreground.start(appInBackground = false)

        releaseRequest.countDown()
        joinOrFail(inFlight)
        assertThat(dispatcher.size).isEqualTo(1)
        assertThat(background.errors.get()).isEqualTo(1)
        assertThat(foreground.errors.get()).isEqualTo(1)
        assertThat(background.successes.get() + foreground.successes.get()).isEqualTo(0)
    }

    @Test
    fun `foreground customer info call joins a jittered one that is in flight`() {
        mockCustomerInfoRequest(blocking = true)
        val background = CustomerInfoCall()
        val foreground = CustomerInfoCall()

        background.start(appInBackground = true)
        val inFlight = dispatcher.runAsync(0)
        awaitOrFail(requestStarted)

        foreground.start(appInBackground = false)
        assertThat(dispatcher.size).isEqualTo(1)

        releaseRequest.countDown()
        joinOrFail(inFlight)
        assertThat(requestCount.get()).isEqualTo(1)
        assertThat(background.successes.get()).isEqualTo(1)
        assertThat(foreground.successes.get()).isEqualTo(1)
    }

    @Test
    fun `foreground customer info call does not join an in flight jittered one while a receipt post is pending`() {
        mockCustomerInfoRequest(blocking = true)
        val background = CustomerInfoCall()
        val foreground = CustomerInfoCall()

        background.start(appInBackground = true)
        val inFlight = dispatcher.runAsync(0)
        awaitOrFail(requestStarted)

        backend.postReceiptCallbacks = mutableMapOf(listOf("pending") to mutableListOf())
        foreground.start(appInBackground = false)
        assertThat(dispatcher.delays).containsExactly(Delay.DEFAULT, Delay.NONE)

        releaseRequest.countDown()
        joinOrFail(inFlight)
        assertThat(background.successes.get()).isEqualTo(1)
        assertThat(foreground.successes.get()).isEqualTo(0)

        dispatcher.run(1)
        assertThat(requestCount.get()).isEqualTo(2)
        assertThat(foreground.successes.get()).isEqualTo(1)
    }

    @Test
    fun `foreground customer info call does not join an in flight jittered one sharing its key while a receipt post is pending`() {
        mockCustomerInfoRequest(blocking = false)
        val earlier = CustomerInfoCall()
        val background = CustomerInfoCall()
        val foreground = CustomerInfoCall()

        backend.postReceiptCallbacks = mutableMapOf(listOf("pending") to mutableListOf())
        earlier.start(appInBackground = false)
        background.start(appInBackground = true)
        dispatcher.run(0)
        assertThat(earlier.successes.get()).isEqualTo(1)

        mockCustomerInfoRequest(blocking = true)
        val inFlight = dispatcher.runAsync(1)
        awaitOrFail(requestStarted)

        // Same suffix as the in flight background call: one customer info callback is registered again.
        foreground.start(appInBackground = false)
        assertThat(dispatcher.delays).containsExactly(Delay.NONE, Delay.DEFAULT, Delay.NONE)

        releaseRequest.countDown()
        joinOrFail(inFlight)
        assertThat(foreground.successes.get()).isEqualTo(0)

        dispatcher.run(2)
        assertThat(requestCount.get()).isEqualTo(3)
        assertThat(background.successes.get()).isEqualTo(1)
        assertThat(foreground.successes.get()).isEqualTo(1)
    }

    // endregion

    // region delivered

    @Test
    fun `foreground offerings call after a jittered one completed sends a new request`() {
        mockOfferingsRequest()
        val background = OfferingsCall()
        val foreground = OfferingsCall()

        background.start(appInBackground = true)
        dispatcher.run(0)
        foreground.start(appInBackground = false)

        assertThat(dispatcher.delays).containsExactly(Delay.DEFAULT, Delay.NONE)
        dispatcher.run(1)
        assertThat(requestCount.get()).isEqualTo(2)
        assertThat(background.successes.get()).isEqualTo(1)
        assertThat(foreground.successes.get()).isEqualTo(1)
    }

    @Test
    fun `foreground offerings call while a jittered one is delivering its callbacks sends a new request`() {
        mockOfferingsRequest()
        val delivering = CountDownLatch(1)
        val finishDelivery = CountDownLatch(1)
        val background = OfferingsCall(onDelivered = {
            delivering.countDown()
            awaitOrFail(finishDelivery)
        })
        val foreground = OfferingsCall()

        background.start(appInBackground = true)
        val inFlight = dispatcher.runAsync(0)
        awaitOrFail(delivering)

        foreground.start(appInBackground = false)
        assertThat(dispatcher.delays).containsExactly(Delay.DEFAULT, Delay.NONE)

        finishDelivery.countDown()
        joinOrFail(inFlight)
        assertThat(foreground.successes.get()).isEqualTo(0)

        dispatcher.run(1)
        assertThat(requestCount.get()).isEqualTo(2)
        assertThat(background.successes.get()).isEqualTo(1)
        assertThat(foreground.successes.get()).isEqualTo(1)
    }

    @Test
    fun `foreground offerings call made from a delivered callback sends a new request`() {
        mockOfferingsRequest()
        val reentrant = OfferingsCall()
        val background = OfferingsCall(onDelivered = { reentrant.start(appInBackground = false) })

        background.start(appInBackground = true)
        dispatcher.run(0)

        assertThat(dispatcher.delays).containsExactly(Delay.DEFAULT, Delay.NONE)
        assertThat(reentrant.successes.get()).isEqualTo(0)
        dispatcher.run(1)
        assertThat(requestCount.get()).isEqualTo(2)
        assertThat(background.successes.get()).isEqualTo(1)
        assertThat(reentrant.successes.get()).isEqualTo(1)
    }

    // endregion

    @Test
    fun `every callback is delivered exactly once under concurrent calls on a single thread executor`() {
        assertExactlyOnceDeliveryUnderConcurrentCalls(executorThreads = 1)
    }

    @Test
    fun `every callback is delivered exactly once under concurrent calls on a multi thread executor`() {
        assertExactlyOnceDeliveryUnderConcurrentCalls(executorThreads = 3)
    }

    private fun assertExactlyOnceDeliveryUnderConcurrentCalls(executorThreads: Int) {
        mockOfferingsRequest(maxLatencyMillis = 3)
        val executor = ScheduledThreadPoolExecutor(executorThreads)
        val realDispatcher = Dispatcher(executor, mainHandler = null, runningIntegrationTests = true)
        val stressBackend = createBackend(realDispatcher)
        val callers = 4
        val callsPerCaller = 150
        val allDelivered = CountDownLatch(callers * callsPerCaller)
        val calls = List(callers * callsPerCaller) {
            OfferingsCall(backend = stressBackend, onDelivered = { allDelivered.countDown() })
        }

        val pool = Executors.newFixedThreadPool(callers)
        calls.chunked(callsPerCaller).forEachIndexed { index, chunk ->
            pool.execute {
                val random = Random(index)
                chunk.forEach { call ->
                    call.start(appInBackground = random.nextBoolean())
                    if (random.nextInt(4) == 0) Thread.sleep(random.nextLong(3))
                }
            }
        }

        val delivered = allDelivered.await(60, TimeUnit.SECONDS)
        pool.shutdown()
        assertThat(pool.awaitTermination(timeoutSeconds, TimeUnit.SECONDS)).isTrue()
        // Lets superseded jittered tasks still pending fire, so a late double delivery would be seen.
        executor.shutdown()
        assertThat(executor.awaitTermination(timeoutSeconds, TimeUnit.SECONDS)).isTrue()

        assertThat(delivered).isTrue()
        assertThat(calls.map { it.successes.get() }).containsOnly(1)
        assertThat(calls.sumOf { it.errors.get() }).isEqualTo(0)
        assertThat(requestCount.get()).isLessThan(calls.size)
        assertThat(stressBackend.offeringsCallbacks).isEmpty()
    }

    // region helpers

    private fun createBackend(dispatcher: Dispatcher) = Backend(
        appConfig,
        dispatcher,
        dispatcher,
        httpClient,
        BackendHelper("TEST_API_KEY", dispatcher, appConfig, httpClient),
    )

    private fun joinOrFail(thread: Thread) {
        thread.join(TimeUnit.SECONDS.toMillis(timeoutSeconds))
        assertThat(thread.isAlive).isFalse()
    }

    private fun awaitOrFail(latch: CountDownLatch) {
        assertThat(latch.await(timeoutSeconds, TimeUnit.SECONDS)).isTrue()
    }

    private fun mockOfferingsRequest(
        blocking: Boolean = false,
        exception: IOException? = null,
        maxLatencyMillis: Long = 0,
    ) = mockRequest(Endpoint.GetOfferings(appUserID), blocking, exception, maxLatencyMillis)

    private fun mockCustomerInfoRequest(blocking: Boolean) =
        mockRequest(Endpoint.GetCustomerInfo(appUserID), blocking, exception = null, maxLatencyMillis = 0)

    private fun mockRequest(endpoint: Endpoint, blocking: Boolean, exception: IOException?, maxLatencyMillis: Long) {
        every {
            httpClient.performRequest(eq(mockBaseURL), eq(endpoint), any(), any(), any(), iamAppUserID = any())
        } answers {
            requestCount.incrementAndGet()
            if (blocking) {
                requestStarted.countDown()
                awaitOrFail(releaseRequest)
            }
            if (maxLatencyMillis > 0) Thread.sleep(Random.nextLong(maxLatencyMillis + 1))
            exception?.let { throw it }
            HTTPResult.createResult(200, "{}")
        }
    }

    private inner class OfferingsCall(
        private val backend: Backend = this@BackendJitteredRequestDeduplicationTest.backend,
        private val onDelivered: () -> Unit = {},
    ) {
        val successes = AtomicInteger()
        val errors = AtomicInteger()

        fun start(appInBackground: Boolean) {
            backend.getOfferings(
                appUserID,
                appInBackground,
                onSuccess = { _, _, _ ->
                    successes.incrementAndGet()
                    onDelivered()
                },
                onError = { _, _ -> errors.incrementAndGet() },
            )
        }
    }

    private inner class CustomerInfoCall {
        val successes = AtomicInteger()

        fun start(appInBackground: Boolean) {
            backend.getCustomerInfo(
                appUserID,
                appInBackground,
                onSuccess = { _: CustomerInfo -> successes.incrementAndGet() },
                onError = { error: PurchasesError, _ -> throw AssertionError("Unexpected error: $error") },
            )
        }
    }

    private class ManualDispatcher : Dispatcher(mockk()) {
        private val tasks = mutableListOf<Pair<Runnable, Delay>>()

        val size: Int get() = synchronized(tasks) { tasks.size }
        val delays: List<Delay> get() = synchronized(tasks) { tasks.map { it.second } }

        override fun enqueue(command: Runnable, delay: Delay) {
            synchronized(tasks) { tasks.add(command to delay) }
        }

        override fun isClosed() = false

        fun run(index: Int) {
            synchronized(tasks) { tasks[index].first }.run()
        }

        fun runAsync(index: Int): Thread = thread { run(index) }
    }

    // endregion
}
