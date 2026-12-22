package com.revenuecat.purchases.ui.revenuecatui.checkpoints

import com.revenuecat.purchases.InternalRevenueCatAPI
import com.revenuecat.purchases.Purchases
import com.revenuecat.purchases.PurchasesService
import com.revenuecat.purchases.checkpoints.StandardCheckpointIdentifier
import com.revenuecat.purchases.checkpoints.StandardCheckpointIdentifier.Companion.APP_FOREGROUNDED
import com.revenuecat.purchases.checkpoints.StandardCheckpointIdentifier.Companion.APP_SESSION_STARTED
import com.revenuecat.purchases.checkpoints.StandardCheckpointIdentifier.Companion.CHECKOUT_CANCELLED
import com.revenuecat.purchases.checkpoints.StandardCheckpointIdentifier.Companion.FLOW_CLOSED
import com.revenuecat.purchases.checkpoints.StandardCheckpointIdentifier.Companion.PAYWALL_CLOSED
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

internal data class DismissalTrigger(
    val appUserID: String,
    val taskID: Int?,
    val timestampMillis: Long,
)

internal enum class FlowDismissalSource {
    STANDALONE_PAYWALL,
    FLOW_PAYWALL_STEP,
    FLOW_NON_PAYWALL_STEP,
}

@OptIn(InternalRevenueCatAPI::class)
internal class StandardCheckpointCoordinator(
    private val nowMillis: () -> Long = System::currentTimeMillis,
) : PurchasesService {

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
        runDismissalCheckpoints(
            purchases,
            listOf(CHECKOUT_CANCELLED),
            DismissalTrigger(checkout.appUserID, checkout.taskID, nowMillis()),
        ) { !checkout.isPaywallVisible() }
    }

    fun flowDismissed(
        purchases: Purchases,
        trigger: DismissalTrigger,
        content: FlowDismissalSource,
        allowCheckpointPresentation: Boolean,
    ) = runDismissalCheckpoints(
        purchases,
        when (content) {
            FlowDismissalSource.STANDALONE_PAYWALL -> listOf(PAYWALL_CLOSED)
            FlowDismissalSource.FLOW_PAYWALL_STEP -> listOf(FLOW_CLOSED, PAYWALL_CLOSED)
            FlowDismissalSource.FLOW_NON_PAYWALL_STEP -> listOf(FLOW_CLOSED)
        },
        trigger,
    ) { allowCheckpointPresentation }

    private fun runDismissalCheckpoints(
        purchases: Purchases,
        identifiers: List<StandardCheckpointIdentifier>,
        trigger: DismissalTrigger,
        allowsPresentation: () -> Boolean,
    ) {
        val coordinatorScope = scope ?: return
        if (purchases !== Purchases.sharedInstanceOrNull) return
        val host = purchases.currentActivity
            ?.takeIf { it.taskId == trigger.taskID && allowsPresentation() }
            ?.let(::WeakReference)
        val invocation = StandardCheckpointInvocation(trigger, host) { host != null }
        coordinatorScope.launch {
            val identifier = identifiers.first()
            val secondary = identifiers.getOrNull(1)
            if (secondary == null) {
                runCheckpoint(purchases, identifier, invocation)
            } else {
                runPrioritizedCheckpoints(purchases, identifier, secondary, invocation)
            }
        }
    }

    private suspend fun runForegroundCheckpoint(purchases: Purchases, foreground: Long) {
        val invocation = StandardCheckpointInvocation(foreground, purchases.appUserID) { true }
        if (purchases.internalIsCheckpointSessionStart(foreground)) {
            runPrioritizedCheckpoints(purchases, APP_FOREGROUNDED, APP_SESSION_STARTED, invocation)
        } else {
            runCheckpoint(purchases, APP_FOREGROUNDED, invocation)
        }
    }

    private suspend fun runPrioritizedCheckpoints(
        purchases: Purchases,
        primary: StandardCheckpointIdentifier,
        secondary: StandardCheckpointIdentifier,
        invocation: StandardCheckpointInvocation,
    ) = coroutineScope {
        val primaryMatched = CompletableDeferred<Boolean>()
        val primaryInvocation = invocation.withPresentationSelection {
            primaryMatched.complete(true)
            invocation.selectPresentation()
        }
        launch {
            try {
                runCheckpoint(purchases, primary, primaryInvocation)
            } finally {
                primaryMatched.complete(false)
            }
        }
        // Both lookups run independently. Only the secondary presentation waits for the primary match decision.
        val secondaryInvocation = invocation.withPresentationSelection {
            !primaryMatched.await() && invocation.selectPresentation()
        }
        launch { runCheckpoint(purchases, secondary, secondaryInvocation) }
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
