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

/**
 * Repro for https://github.com/RevenueCat/purchases-android/issues/3922.
 * Runs in the CircleCI release workflow, or locally with `bundle exec fastlane android run_billing_connection_repro`.
 *
 * Install the defaults debug Android test APK on a dedicated Play Store emulator. In one terminal, run:
 * `while true; do adb -s "$SERIAL" shell am force-stop com.android.vending; sleep 0.15; done`
 * In another terminal, run:
 * `adb -s "$SERIAL" shell am instrument -w -e billingRepro true -e class \
 * com.revenuecat.purchases.google.ConnectionReproTest \
 * com.revenuecat.purchases.integrationTest/androidx.test.runner.AndroidJUnitRunner`
 * Stop the force-stop loop after the test. Check logcat for `Billing service died` and `RC_REPRO`.
 * The test fails if both requests do not time out or logcat does not show the service death.
 * Retry if the race was not triggered.
 */
@RunWith(AndroidJUnit4::class)
class ConnectionReproTest {
    @Test
    fun pendingRequestsCompleteWhenBillingServiceDies() {
        assumeTrue(InstrumentationRegistry.getArguments().getString("billingRepro") == "true")
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val wrapper = reproWrapper(context)
        wrapper.purchasesUpdatedListener = mockk<BillingAbstract.PurchasesUpdatedListener>(relaxed = true)
        val latch = CountDownLatch(2)
        val results = ConcurrentHashMap<Int, String>()
        try {
            wrapper.startConnection()
            repeat(2) { index ->
                wrapper.queryProductDetailsAsync(
                    ProductType.SUBS,
                    setOf("incident.repro.product"),
                    {
                        Log.i("RC_REPRO", "request=$index success")
                        results[index] = "success"
                        latch.countDown()
                    },
                    {
                        Log.i("RC_REPRO", "request=$index error=${it.code} detail=${it.underlyingErrorMessage}")
                        results[index] = it.reproOutcome()
                        latch.countDown()
                    },
                )
            }
            val automation = InstrumentationRegistry.getInstrumentation().uiAutomation
            check(automation.awaitBillingServiceDeathWithBothRequestsPending(latch)) {
                "Service death with both requests pending was not observed"
            }
            val completed = latch.await(25, TimeUnit.SECONDS)
            Log.i("RC_REPRO", "completed=$completed remaining=${latch.count}")
            check(completed) { "Billing requests did not complete within 25 seconds" }
            check(results == mapOf(0 to "timeout", 1 to "timeout")) {
                "Expected both pending requests to time out after service death: $results"
            }
        } finally {
            wrapper.close()
        }
    }
}
