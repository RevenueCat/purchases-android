package com.revenuecat.purchases.ui.revenuecatui.checkpoints

import com.revenuecat.purchases.InternalRevenueCatAPI
import com.revenuecat.purchases.Purchases
import com.revenuecat.purchases.PurchasesService
import com.revenuecat.purchases.checkpoints.StandardCheckpointIdentifier
import com.revenuecat.purchases.checkpoints.StandardCheckpointIdentifier.Companion.APP_FOREGROUNDED
import com.revenuecat.purchases.checkpoints.StandardCheckpointIdentifier.Companion.APP_SESSION_STARTED
import com.revenuecat.purchases.checkpoints.StandardCheckpointIdentifier.Companion.CHECKOUT_CANCELLED
import com.revenuecat.purchases.checkpoints.StandardCheckpointIdentifier.Companion.FLOW_CLOSED
import com.revenuecat.purchases.ui.revenuecatui.helpers.Logger
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import java.lang.ref.WeakReference

internal class CheckoutAttempt(
    val appUserID: String,
    val taskID: Int,
    val isPaywallVisible: () -> Boolean,
)

@OptIn(InternalRevenueCatAPI::class)
internal class StandardCheckpointCoordinator : PurchasesService {

    @Volatile
    private var scope: CoroutineScope? = null

    override fun initialize(purchases: Purchases) {
        val coordinatorScope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
        scope = coordinatorScope
        purchases.checkpointsManager.standardCheckpointCoordinator = this
        coordinatorScope.launch {
            purchases.internalCheckpointForegrounds.collect { foreground ->
                // Keep observing app lifecycle while this checkpoint's UI is on screen.
                launch { runForegroundCheckpoint(purchases, foreground) }
            }
        }
    }

    override fun close(purchases: Purchases) {
        scope?.cancel()
        scope = null
        purchases.checkpointsManager.standardCheckpointCoordinator = null
    }

    fun checkoutCancelled(purchases: Purchases, checkout: CheckoutAttempt) {
        // Decide before resuming the purchase caller, which may dismiss the originating paywall.
        runDismissalCheckpoint(
            purchases,
            CHECKOUT_CANCELLED,
            checkout.appUserID,
            checkout.taskID,
        ) { !checkout.isPaywallVisible() }
    }

    fun flowDismissed(
        purchases: Purchases,
        appUserID: String,
        taskID: Int?,
        allowCheckpointPresentation: Boolean,
    ) =
        runDismissalCheckpoint(purchases, FLOW_CLOSED, appUserID, taskID) { allowCheckpointPresentation }

    private fun runDismissalCheckpoint(
        purchases: Purchases,
        identifier: StandardCheckpointIdentifier,
        appUserID: String,
        taskID: Int?,
        allowsPresentation: () -> Boolean,
    ) {
        val coordinatorScope = scope ?: return
        if (purchases !== Purchases.sharedInstanceOrNull) return
        val host = purchases.currentActivity
            ?.takeIf { it.taskId == taskID && allowsPresentation() }
            ?.let(::WeakReference)
        val invocation = StandardCheckpointInvocation(null, appUserID, host) { host != null }
        coordinatorScope.launch { runCheckpoint(purchases, identifier, invocation) }
    }

    private suspend fun runForegroundCheckpoint(purchases: Purchases, foreground: Long) = coroutineScope {
        val appUserID = purchases.appUserID
        if (!purchases.internalIsCheckpointSessionStart(foreground)) {
            runCheckpoint(purchases, APP_FOREGROUNDED, StandardCheckpointInvocation(foreground, appUserID) { true })
            return@coroutineScope
        }

        val foregroundMatched = CompletableDeferred<Boolean>()
        val foregroundInvocation = StandardCheckpointInvocation(foreground, appUserID) {
            foregroundMatched.complete(true)
            true
        }
        launch {
            try {
                runCheckpoint(purchases, APP_FOREGROUNDED, foregroundInvocation)
            } finally {
                foregroundMatched.complete(false)
            }
        }
        // Both lookups run independently. Only the session's presentation waits for the foreground result.
        val sessionInvocation = StandardCheckpointInvocation(foreground, appUserID) { !foregroundMatched.await() }
        launch { runCheckpoint(purchases, APP_SESSION_STARTED, sessionInvocation) }
    }

    private suspend fun runCheckpoint(
        purchases: Purchases,
        identifier: StandardCheckpointIdentifier,
        invocation: StandardCheckpointInvocation,
    ) {
        try {
            val run = purchases.checkpointsManager.runCheckpoint(
                purchases,
                identifier = identifier,
                standard = invocation,
            )
            run.finishPresentation()
        } catch (e: CancellationException) {
            throw e
        } catch (@Suppress("TooGenericExceptionCaught") e: Exception) {
            Logger.e("Standard checkpoint '${identifier.value}' failed", e)
        }
    }
}
