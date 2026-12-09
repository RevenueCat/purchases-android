@file:OptIn(InternalRevenueCatAPI::class)

package com.revenuecat.purchases.common.checkpoints

import android.content.Context
import android.database.SQLException
import com.revenuecat.purchases.InternalRevenueCatAPI
import com.revenuecat.purchases.common.DateProvider
import com.revenuecat.purchases.common.errorLog
import com.revenuecat.purchases.common.events.EventsManager
import com.revenuecat.purchases.common.warnLog
import com.revenuecat.purchases.models.Checksum
import com.revenuecat.purchases.rules.EventCountMode
import com.revenuecat.purchases.rules.EventCountSource
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import java.util.Date
import java.util.concurrent.TimeUnit

/**
 * Holds the delivery history of the current App User ID, in a database file named after a hash of that ID.
 * Opening one user's file deletes every other user's, so switching users starts from zero.
 */
internal class CheckpointDeliveryHistory(
    private val context: Context,
    // Read under the lock identity switches hold, so it never sees the ID missing while one clears and rewrites it.
    private val currentAppUserID: () -> String?,
    private val clock: DateProvider,
    private val appSessionId: String = EventsManager.appSessionID.toString(),
    private val createStore: (Context, String) -> CheckpointRuleDeliveryStore = ::CheckpointRuleDeliveryStore,
) : CheckpointDeliveries {

    private var active: Pair<String, CheckpointRuleDeliveryStore>? = null

    // Rejects new calls right away.
    @Volatile
    private var closed = false

    // Set from the queue, so writes accepted before close still run, like iOS.
    @Volatile
    private var storeClosed = false

    // Orders record() against close() without the monitor that SQLite work holds: record() runs on the main thread.
    private val enqueueLock = Any()

    override fun close() {
        synchronized(enqueueLock) {
            closed = true
            CoroutineScope(CheckpointDeliveries.io).launch {
                storeClosed = true
                closeActive()
            }
        }
    }

    override fun sourceAt(reference: Date): EventCountSource {
        val appUserID = checkNotNull(currentAppUserID()) { "Checkpoint delivery history has no App User ID" }
        return EventCountSource { rule, mode ->
            check(!closed) { "Checkpoint delivery history is closed" }
            val count = forUser(appUserID) {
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
            checkNotNull(count) { "Checkpoint delivery App User ID changed" }
        }
    }

    // Only queues the write, like iOS: the user check runs on the queue, in forUser.
    override fun record(appUserID: String, rule: String) {
        val timestamp = clock.now.time
        synchronized(enqueueLock) {
            if (closed) return
            CoroutineScope(CheckpointDeliveries.io).launch {
                try {
                    forUser(appUserID) { recordDelivery(rule, timestamp, appSessionId) }
                } catch (e: SQLException) {
                    errorLog(e) { "Could not record checkpoint rule delivery." }
                }
            }
        }
    }

    // A late write for the previous user lands in a file the next user's first access deletes.
    @Synchronized
    private fun <T : Any> forUser(appUserID: String, operation: CheckpointRuleDeliveryStore.() -> T): T? {
        if (storeClosed || appUserID != currentAppUserID()) return null
        return storeFor(appUserID).operation().takeIf { appUserID == currentAppUserID() }
    }

    private fun storeFor(appUserID: String): CheckpointRuleDeliveryStore {
        active?.let { (user, store) -> if (user == appUserID) return store }
        closeActive()
        // The file name is a hash, so the raw App User ID is never stored.
        val name = Checksum.generate(appUserID.toByteArray(), Checksum.Algorithm.SHA256).value
        val directory = CheckpointRuleDeliveryStore.directory(context)
        // Includes SQLite's journal files: a leftover journal would be applied to that user's next database.
        directory.listFiles()?.filterNot { it.name.startsWith(name) }?.forEach { other ->
            if (!other.deleteRecursively()) warnLog { "Could not remove another user's checkpoint delivery history." }
        }
        return createStore(context, "$name.db").also { active = appUserID to it }
    }

    @Synchronized
    private fun closeActive() {
        active?.second?.close()
        active = null
    }
}
