//  Purchases
//
//  Copyright © 2019 RevenueCat, Inc. All rights reserved.
//

package com.revenuecat.purchases.common

import android.os.Handler
import android.os.Looper
import com.revenuecat.purchases.InternalRevenueCatAPI
import com.revenuecat.purchases.PurchasesError
import com.revenuecat.purchases.common.networking.HTTPResult
import com.revenuecat.purchases.common.networking.NullPointerReadingErrorStreamException
import com.revenuecat.purchases.common.security.DPoPException
import com.revenuecat.purchases.common.verification.SignatureVerificationException
import org.json.JSONException
import java.io.IOException
import java.util.concurrent.ExecutorService
import java.util.concurrent.ScheduledExecutorService
import java.util.concurrent.TimeUnit
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds

internal enum class Delay(val minDelay: Duration, val maxDelay: Duration) {
    NONE(0.milliseconds, 0.milliseconds),
    DEFAULT(0.milliseconds, DispatcherConstants.jitterDelay),
    LONG(DispatcherConstants.jitterDelay, DispatcherConstants.jitterLongDelay),
    ;

    companion object {
        // Backgrounded apps tend to wake up together, so we spread their requests out. A foregrounded app is
        // reacting to something the user or the developer just did, so it should not be held back.
        fun jitterOnlyIfInBackground(appInBackground: Boolean): Delay = if (appInBackground) DEFAULT else NONE
    }
}

internal open class Dispatcher(
    private val executorService: ExecutorService,
    private val mainHandler: Handler? = Handler(Looper.getMainLooper()),
    private val runningIntegrationTests: Boolean = false,
) {
    private companion object {
        const val INTEGRATION_TEST_DELAY_PERCENTAGE: Double = .01
    }

    @OptIn(InternalRevenueCatAPI::class)
    abstract class AsyncCall : Runnable {
        @Throws(JSONException::class, IOException::class)
        abstract fun call(): HTTPResult

        open fun onError(error: PurchasesError) {}
        open fun onCompletion(result: HTTPResult) {}

        // one flat catch per failure type; Kotlin has no multi-catch
        @Suppress("CyclomaticComplexMethod")
        override fun run() {
            try {
                onCompletion(call())
            } catch (e: JSONException) {
                onError(e.toPurchasesError().also { errorLog(it) })
            } catch (e: IOException) {
                onError(e.toPurchasesError().also { errorLog(it) })
            } catch (e: SecurityException) {
                // This can happen if a user disables the INTERNET permission.
                onError(e.toPurchasesError().also { errorLog(it) })
            } catch (e: SignatureVerificationException) {
                onError(e.toPurchasesError().also { errorLog(it) })
            } catch (e: NullPointerReadingErrorStreamException) {
                onError(e.toPurchasesError().also { errorLog(it) })
            } catch (e: InterruptedException) {
                // The executor was shut down while the call was blocked: fail the call instead of crashing.
                Thread.currentThread().interrupt()
                onError(e.toPurchasesError().also { errorLog(it) })
            } catch (e: DPoPException) {
                // the request needed a DPoP proof and couldn't be sent without one
                onError(e.toPurchasesError().also { errorLog(it) })
            }
        }
    }

    open fun enqueue(
        command: Runnable,
        delay: Delay = Delay.NONE,
    ) {
        synchronized(this.executorService) {
            if (!executorService.isShutdown) {
                val commandHandlingExceptions = Runnable {
                    try {
                        command.run()
                    } catch (@Suppress("TooGenericExceptionCaught") e: Throwable) {
                        errorLog { "Exception running command: $e" }
                        // We propagate the exception to the main thread to be sure it's not swallowed.
                        mainHandler?.post {
                            throw e
                        }
                    }
                }
                if (delay != Delay.NONE && executorService is ScheduledExecutorService) {
                    var delayToApply = (delay.minDelay.inWholeMilliseconds..delay.maxDelay.inWholeMilliseconds).random()
                    if (runningIntegrationTests) {
                        delayToApply = (delayToApply * INTEGRATION_TEST_DELAY_PERCENTAGE).toLong()
                    }
                    executorService.schedule(commandHandlingExceptions, delayToApply, TimeUnit.MILLISECONDS)
                } else {
                    executorService.submit(commandHandlingExceptions)
                }
            }
        }
    }

    open fun close() {
        synchronized(this.executorService) {
            this.executorService.shutdownNow()
        }
    }

    open fun isClosed() = synchronized(this.executorService) { this.executorService.isShutdown }
}
