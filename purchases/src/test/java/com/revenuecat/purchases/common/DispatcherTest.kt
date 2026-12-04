//  Purchases
//
//  Copyright © 2019 RevenueCat, Inc. All rights reserved.
//

package com.revenuecat.purchases.common

import android.os.Handler
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.revenuecat.purchases.PurchasesError
import com.revenuecat.purchases.PurchasesErrorCode
import com.revenuecat.purchases.common.networking.HTTPResult
import com.revenuecat.purchases.common.networking.NullPointerReadingErrorStreamException
import com.revenuecat.purchases.common.networking.SourceHealthChecker
import com.revenuecat.purchases.common.verification.SignatureVerificationException
import com.revenuecat.purchases.utils.TestUrlConnection
import com.revenuecat.purchases.utils.TestUrlConnectionFactory
import io.mockk.every
import io.mockk.mockk
import io.mockk.spyk
import io.mockk.verify
import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.api.Assertions.fail
import org.json.JSONException
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import java.io.ByteArrayInputStream
import java.util.concurrent.CountDownLatch
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import java.util.concurrent.ScheduledExecutorService
import java.util.concurrent.SynchronousQueue
import java.util.concurrent.ThreadPoolExecutor
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicReference

@RunWith(AndroidJUnit4::class)
@Config(manifest = Config.NONE)
class DispatcherTest {

    private val mockExecutorService: ExecutorService = mockk()
    private val dispatcherWithMockExecutor = Dispatcher(mockExecutorService)

    private lateinit var currentThreadExecutorService: CurrentThreadExecutorService

    private lateinit var dispatcher: Dispatcher

    private var errorCalled: Boolean? = false

    private var result: HTTPResult? = null


    @Before
    fun setup() {
        currentThreadExecutorService = CurrentThreadExecutorService()
        dispatcher = Dispatcher(currentThreadExecutorService)
    }

    @Test
    fun canBeCreated() {
        assertThat(dispatcher).isNotNull
    }

    @Test
    fun executesInExecutor() {
        val result = HTTPResult.createResult()

        every {
            mockExecutorService.isShutdown
        } returns false

        every {
            mockExecutorService.submit(any())
        } returns mockk()

        dispatcherWithMockExecutor.enqueue(object : Dispatcher.AsyncCall() {
            override fun call(): HTTPResult {
                return result
            }
        })

        verify {
            mockExecutorService.submit(any())
        }
    }

    @Test
    fun asyncCallHandlesFailures() {
        val call = object : Dispatcher.AsyncCall() {
            override fun call(): HTTPResult {
                throw JSONException("an exception")
            }

            override fun onError(error: PurchasesError) {
                this@DispatcherTest.errorCalled = true
            }
        }

        call.run()

        assertThat(this.errorCalled!!).isTrue
    }

    @Test
    fun asyncCallHandlesSuccess() {
        val result = HTTPResult.createResult()
        val call = object : Dispatcher.AsyncCall() {
            override fun call(): HTTPResult {
                return result
            }

            override fun onCompletion(result: HTTPResult) {
                this@DispatcherTest.result = result
            }
        }

        call.run()

        assertThat(this.result).isNotNull
    }

    @Test
    fun closeStopsThreads() {
        every {
            mockExecutorService.shutdownNow()
        } returns null

        dispatcherWithMockExecutor.close()

        verify {
            mockExecutorService.shutdownNow()
        }
    }

    @Test
    fun securityExceptionsAreCorrectlyConvertedToPurchaseErrors() {
        val errorHolder = AtomicReference<PurchasesError>()

        val call = object : Dispatcher.AsyncCall() {
            override fun call(): HTTPResult {
                throw SecurityException("missing permissoins")
            }

            override fun onError(error: PurchasesError) {
                errorHolder.set(error)
            }
        }

        call.run()

        assertThat(errorHolder.get().code).isEqualTo(PurchasesErrorCode.InsufficientPermissionsError)
    }

    @Test
    fun `signatureVerificationExceptions are correctly converted to purchase errors`() {
        val errorHolder = AtomicReference<PurchasesError>()

        val call = object : Dispatcher.AsyncCall() {
            override fun call(): HTTPResult {
                throw SignatureVerificationException("/test-api-path")
            }

            override fun onError(error: PurchasesError) {
                errorHolder.set(error)
            }
        }

        call.run()

        assertThat(errorHolder.get().code).isEqualTo(PurchasesErrorCode.SignatureVerificationError)
    }

    @Test
    fun `nullPointerReadingErrorStreamExceptions are correctly converted to purchase errors`() {
        val errorHolder = AtomicReference<PurchasesError>()
        val originalErrorMessage = "error reading stream"

        val call = object : Dispatcher.AsyncCall() {
            override fun call(): HTTPResult {
                throw NullPointerReadingErrorStreamException(
                    "Failed to read error stream",
                    NullPointerException(originalErrorMessage)
                )
            }

            override fun onError(error: PurchasesError) {
                errorHolder.set(error)
            }
        }

        call.run()

        assertThat(errorHolder.get().code).isEqualTo(PurchasesErrorCode.UnknownError)
        assertThat(errorHolder.get().underlyingErrorMessage).contains("In some devices, there seems to be an error when trying to parse the error response")
        assertThat(errorHolder.get().underlyingErrorMessage).contains(originalErrorMessage)
    }

    @Test
    fun `execute on background when service is shutdown`() {
        every {
            mockExecutorService.isShutdown
        } returns true

        dispatcherWithMockExecutor.enqueue({
            fail("should never execute")
        })

        verify(exactly = 0) {
            mockExecutorService.execute(any())
        }
    }

    @Test
    fun `execute on background when service is not shutdown`() {
        dispatcher.enqueue({ })

        assertThat(currentThreadExecutorService.executeCalled).isTrue
    }

    @Test
    fun `executes with correct delay when not in integration tests`() {
        val executorService = mockk<ScheduledExecutorService>(relaxed = true)
        val dispatcher = Dispatcher(executorService, runningIntegrationTests = false)
        dispatcher.enqueue({ }, delay = Delay.LONG)
        verify(exactly = 1) {
            executorService.schedule(
                any(),
                withArg { delay ->
                    assertThat(delay).isGreaterThanOrEqualTo(5000L)
                    assertThat(delay).isLessThan(10000L)
                },
                TimeUnit.MILLISECONDS,
            )
        }
    }

    @Test
    fun `executes with correct delay when in integration tests`() {
        val executorService = mockk<ScheduledExecutorService>(relaxed = true)
        val dispatcher = Dispatcher(executorService, runningIntegrationTests = true)
        dispatcher.enqueue({ }, delay = Delay.LONG)
        verify(exactly = 1) {
            executorService.schedule(
                any(),
                withArg { delay ->
                    assertThat(delay).isGreaterThanOrEqualTo(50L)
                    assertThat(delay).isLessThan(100L)
                },
                TimeUnit.MILLISECONDS,
            )
        }
    }

    @Test
    fun `interruptedExceptions are converted to purchase errors and keep the thread interrupted`() {
        var interruptedAfterCall = false
        dispatcher.enqueue(object : Dispatcher.AsyncCall() {
            override fun call(): HTTPResult {
                throw InterruptedException()
            }

            override fun onError(error: PurchasesError) {
                errorCalled = true
                interruptedAfterCall = Thread.interrupted()
            }
        })

        assertThat(errorCalled).isTrue()
        assertThat(interruptedAfterCall).isTrue()
    }

    @Test
    fun `closing while a call waits on another health check errors the call without throwing on the main thread`() {
        val sourceBaseUrl = "https://api.revenuecat.com/"
        val checkStarted = CountDownLatch(1)
        val releaseCheck = CountDownLatch(1)
        val healthChecker = SourceHealthChecker(
            TestUrlConnectionFactory(
                connectionProvider = {
                    checkStarted.countDown()
                    releaseCheck.await(5, TimeUnit.SECONDS)
                    TestUrlConnection(200, ByteArrayInputStream(ByteArray(0)))
                },
            ),
        )
        val mainHandler = mockk<Handler>()
        every { mainHandler.post(any()) } returns true
        val checkOwnerDispatcher = Dispatcher(Executors.newSingleThreadScheduledExecutor(), mainHandler)
        val waitingDispatcher = Dispatcher(Executors.newSingleThreadScheduledExecutor(), mainHandler)

        val ownedCheckFinished = CountDownLatch(1)
        checkOwnerDispatcher.enqueue({
            healthChecker.isHealthy(sourceBaseUrl)
            ownedCheckFinished.countDown()
        })
        assertThat(checkStarted.await(5, TimeUnit.SECONDS)).isTrue()

        val waitingThread = AtomicReference<Thread>()
        val receivedError = AtomicReference<PurchasesError>()
        waitingDispatcher.enqueue(object : Dispatcher.AsyncCall() {
            override fun call(): HTTPResult {
                waitingThread.set(Thread.currentThread())
                healthChecker.isHealthy(sourceBaseUrl)
                return HTTPResult.createResult()
            }

            override fun onError(error: PurchasesError) {
                receivedError.set(error)
            }
        })
        val deadline = System.currentTimeMillis() + 5_000
        while (waitingThread.get()?.state != Thread.State.WAITING && System.currentTimeMillis() < deadline) {
            Thread.sleep(10)
        }
        assertThat(waitingThread.get()?.state).isEqualTo(Thread.State.WAITING)

        waitingDispatcher.close()
        waitingThread.get().join(5_000)
        releaseCheck.countDown()
        assertThat(ownedCheckFinished.await(5, TimeUnit.SECONDS)).isTrue()
        checkOwnerDispatcher.close()

        verify(exactly = 0) { mainHandler.post(any()) }
        assertThat(receivedError.get()?.code).isEqualTo(PurchasesErrorCode.NetworkError)
    }

    class CurrentThreadExecutorService(
        private val callerRunsPolicy: CallerRunsPolicy = CallerRunsPolicy()
    ): ThreadPoolExecutor(
        0,
        1,
        0L,
        TimeUnit.SECONDS,
        SynchronousQueue(),
        callerRunsPolicy
    ) {

        var executeCalled = false

        override fun execute(command: Runnable?) {
            executeCalled = true
            callerRunsPolicy.rejectedExecution(command, this)
        }
    }
}
