@file:OptIn(InternalRevenueCatAPI::class)

package com.revenuecat.purchases.common.checkpoints

import android.content.Context
import android.database.SQLException
import com.revenuecat.purchases.InternalRevenueCatAPI
import com.revenuecat.purchases.common.DateProvider
import com.revenuecat.purchases.common.caching.DeviceCache
import com.revenuecat.purchases.common.errorLog
import com.revenuecat.purchases.common.events.EventsManager
import com.revenuecat.purchases.models.Checksum
import com.revenuecat.purchases.rules.EventCountMode
import com.revenuecat.purchases.rules.EventCountSource
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.util.Date
import java.util.concurrent.TimeUnit

internal class CheckpointDeliveryHistory(
    private val context: Context,
    private val cache: DeviceCache,
    private val clock: DateProvider,
    projectKey: String,
    private val appSessionId: String = EventsManager.appSessionID.toString(),
    private val createStore: (Context, String) -> CheckpointRuleDeliveryStore = ::CheckpointRuleDeliveryStore,
) {
    // Shared across SDK instances so a read after reconfigure also follows confirmed writes.
    internal companion object {
        val io = Dispatchers.IO.limitedParallelism(1)
    }

    private val store = lazy {
        val projectHash = Checksum.generate(projectKey.toByteArray(), Checksum.Algorithm.SHA256).value
        createStore(context, "revenuecat_checkpoint_$projectHash.db")
    }

    @Volatile
    private var closed = false

    @Synchronized
    fun close() {
        closed = true
        CoroutineScope(io).launch {
            if (store.isInitialized()) store.value.close()
        }
    }

    fun sourceAt(reference: Date): EventCountSource {
        val identity = checkNotNull(cache.checkpointIdentity) { "Checkpoint delivery history has no identity" }
        return EventCountSource { rule, mode ->
            check(!closed) { "Checkpoint delivery history is closed" }
            val count = store.value.forGeneration(identity, { !closed && identity == cache.checkpointIdentity }) {
                when (mode) {
                    is EventCountMode.Period -> {
                        val window = TimeUnit.SECONDS.toMillis(mode.windowSeconds)
                        val cutoff = reference.time.coerceAtLeast(Long.MIN_VALUE + window) - window
                        countDeliveriesInWindow(rule, cutoff, reference.time)
                    }
                    EventCountMode.Session -> countDeliveriesInSession(rule, appSessionId, reference.time)
                    EventCountMode.Ever -> countDeliveriesEver(rule, reference.time)
                }
            }
            checkNotNull(count) { "Checkpoint delivery identity changed" }
        }
    }

    @Synchronized
    fun record(identity: String, rule: String) {
        if (closed || identity != cache.checkpointIdentity) return
        val timestamp = clock.now.time
        CoroutineScope(io).launch {
            try {
                store.value.forGeneration(identity, { identity == cache.checkpointIdentity }) {
                    recordDelivery(rule, timestamp, appSessionId)
                }
            } catch (e: SQLException) {
                errorLog(e) { "Could not record checkpoint rule delivery." }
            }
        }
    }
}
