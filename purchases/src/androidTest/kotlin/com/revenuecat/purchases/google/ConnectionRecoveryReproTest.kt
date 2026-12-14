package com.revenuecat.purchases.google

import android.util.Log
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.revenuecat.purchases.ProductType
import com.revenuecat.purchases.common.BillingAbstract
import io.mockk.mockk
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean

/** Explicitly retries the billing connection after stopping Play Store churn, before the SDK timeout. */
@RunWith(AndroidJUnit4::class)
class ConnectionRecoveryReproTest {
    @Test
    @Suppress("LongMethod", "CyclomaticComplexMethod")
    fun pendingRequestsCompleteAfterReconnection() {
        assumeTrue(InstrumentationRegistry.getArguments().getString("billingRepro") == "true")
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val automation = instrumentation.uiAutomation
        val wrapper = reproWrapper(instrumentation.targetContext)
        wrapper.purchasesUpdatedListener = mockk<BillingAbstract.PurchasesUpdatedListener>(relaxed = true)
        val stopChurn = AtomicBoolean(false)
        val churn = Thread {
            while (!stopChurn.get()) {
                automation.shellOutput("am force-stop com.android.vending")
                Thread.sleep(30)
            }
        }
        val pending = CountDownLatch(2)
        val results = ConcurrentHashMap<Int, String>()
        try {
            churn.start()
            Thread.sleep(100)
            wrapper.startConnection()
            repeat(2) { index ->
                wrapper.queryProductDetailsAsync(
                    ProductType.SUBS,
                    setOf("incident.repro.product"),
                    {
                        results[index] = "success"
                        pending.countDown()
                    },
                    { error ->
                        results[index] = error.reproOutcome()
                        pending.countDown()
                    },
                )
            }
            val serviceDied = automation.awaitBillingServiceDeathWithBothRequestsPending(pending)
            stopChurn.set(true)
            churn.join()
            check(serviceDied && pending.count == 2L) { "Reconnection race may not have reproduced: $results" }
            Log.i("RC_RECOVERY", "Service died with two requests pending; starting a new connection")
            wrapper.startConnection()
            check(pending.await(15, TimeUnit.SECONDS)) { "Requests did not complete after reconnecting" }
            Log.i("RC_RECOVERY", "Results after reconnecting: $results")
            check(results.size == 2 && results.values.all { it == "success" || it == "billing unavailable" }) {
                "Requests did not receive a successful or BILLING_UNAVAILABLE response after reconnecting: $results"
            }
        } finally {
            stopChurn.set(true)
            if (churn.isAlive) churn.join()
            wrapper.close()
        }
    }
}
