@file:OptIn(InternalRevenueCatAPI::class)

package com.revenuecat.purchases.common.checkpoints

import android.content.Context
import com.revenuecat.purchases.InternalRevenueCatAPI
import com.revenuecat.purchases.common.DateProvider

internal fun createCheckpointDeliveries(
    context: Context,
    currentAppUserID: () -> String?,
    clock: DateProvider,
): CheckpointDeliveries? = CheckpointDeliveryHistory(context, currentAppUserID, clock)
