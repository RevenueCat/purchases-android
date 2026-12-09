@file:OptIn(InternalRevenueCatAPI::class)

package com.revenuecat.purchases.common.checkpoints

import com.revenuecat.purchases.InternalRevenueCatAPI
import com.revenuecat.purchases.common.caching.DeviceCache
import com.revenuecat.purchases.identity.IdentityManager
import com.revenuecat.purchases.rules.EventCountSource
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import java.util.Date

/**
 * Checkpoint delivery counts for frequency caps. Only the defaults flavor ships an implementation:
 * custom entitlement computation builds have no checkpoint database.
 */
internal interface CheckpointDeliveries {
    // Shared across SDK instances so a read after reconfigure also follows confirmed writes.
    companion object {
        val io: CoroutineDispatcher = Dispatchers.IO.limitedParallelism(1)

        /**
         * Reads the cached App User ID under [identityManager]'s lock. Identity switches clear the cached ID and
         * write the next one while holding that lock, so this never sees the ID missing in between.
         */
        fun currentAppUserID(identityManager: IdentityManager, cache: DeviceCache): () -> String? =
            { synchronized(identityManager) { cache.getCachedAppUserID() } }
    }

    /** Counts for the current App User ID. Reads fail once that user is no longer current. */
    fun sourceAt(reference: Date): EventCountSource

    /** Records a delivery of [rule] unless [appUserID] is no longer the current one. */
    fun record(appUserID: String, rule: String)

    fun close()
}
