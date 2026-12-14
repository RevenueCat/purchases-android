package com.revenuecat.purchases.google

import android.app.UiAutomation
import android.content.Context
import android.os.Handler
import android.os.Looper
import android.os.ParcelFileDescriptor
import android.os.Process
import com.revenuecat.purchases.PurchasesError
import com.revenuecat.purchases.PurchasesErrorCode
import com.revenuecat.purchases.PurchasesState
import com.revenuecat.purchases.PurchasesStateCache
import com.revenuecat.purchases.common.caching.DeviceCache
import com.revenuecat.purchases.strings.BillingStrings
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

internal fun reproWrapper(context: Context): BillingWrapper = BillingWrapper(
    clientFactory = BillingWrapper.ClientFactory(context, false),
    mainHandler = Handler(Looper.getMainLooper()),
    deviceCache = DeviceCache(context.getSharedPreferences("billing-connection-repro", Context.MODE_PRIVATE), "repro"),
    diagnosticsTrackerIfEnabled = null,
    purchasesStateProvider = PurchasesStateCache(PurchasesState(appInBackground = false)),
)

internal fun UiAutomation.shellOutput(command: String): String =
    ParcelFileDescriptor.AutoCloseInputStream(executeShellCommand(command)).bufferedReader().use { it.readText() }

internal fun UiAutomation.awaitBillingServiceDeathWithBothRequestsPending(pending: CountDownLatch): Boolean {
    val deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(2)
    while (pending.count == 2L && System.nanoTime() < deadline) {
        val logs = shellOutput("logcat -d --pid=${Process.myPid()} -s BillingClient:W *:S")
        if (logs.contains("Billing service died.")) return pending.count == 2L
        Thread.sleep(100)
    }
    return false
}

internal fun PurchasesError.reproOutcome(): String = when {
    code == PurchasesErrorCode.StoreProblemError &&
        underlyingErrorMessage == BillingStrings.BILLING_PENDING_REQUEST_TIMED_OUT -> "timeout"
    underlyingErrorMessage?.contains("ErrorCode: BILLING_UNAVAILABLE.") == true -> "billing unavailable"
    else -> "unexpected error: $this"
}
