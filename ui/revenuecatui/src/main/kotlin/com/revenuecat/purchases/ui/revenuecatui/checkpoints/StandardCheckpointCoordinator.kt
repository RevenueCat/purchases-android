package com.revenuecat.purchases.ui.revenuecatui.checkpoints

import com.revenuecat.purchases.InternalRevenueCatAPI
import com.revenuecat.purchases.Purchases
import com.revenuecat.purchases.PurchasesService
import com.revenuecat.purchases.checkpoints.StandardCheckpointIdentifier
import com.revenuecat.purchases.ui.revenuecatui.helpers.Logger
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

@OptIn(InternalRevenueCatAPI::class)
internal class StandardCheckpointCoordinator : PurchasesService {

    private var scope: CoroutineScope? = null

    override fun initialize(purchases: Purchases) {
        val coordinatorScope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
        scope = coordinatorScope
        coordinatorScope.launch {
            purchases.internalCheckpointForegrounds.collect { foreground ->
                // Keep observing app lifecycle while this checkpoint's UI is on screen.
                launch {
                    runForegroundCheckpoint(purchases, foreground, StandardCheckpointIdentifier.APP_FOREGROUNDED)
                }
            }
        }
    }

    override fun close(purchases: Purchases) {
        scope?.cancel()
        scope = null
    }

    private suspend fun runForegroundCheckpoint(
        purchases: Purchases,
        foreground: Long,
        identifier: StandardCheckpointIdentifier,
    ) {
        try {
            val run = purchases.checkpointsManager.runCheckpoint(
                purchases,
                identifier = identifier,
                standardForegroundToken = foreground,
            )
            run.finishPresentation()
        } catch (e: CancellationException) {
            throw e
        } catch (@Suppress("TooGenericExceptionCaught") e: Exception) {
            Logger.e("Standard checkpoint '${identifier.value}' failed", e)
        }
    }
}
