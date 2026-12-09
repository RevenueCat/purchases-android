@file:OptIn(InternalRevenueCatAPI::class)

package com.revenuecat.purchases.common.checkpoints

import android.content.Context
import com.revenuecat.purchases.InternalRevenueCatAPI
import com.revenuecat.purchases.common.DateProvider

// Custom entitlement computation ships no checkpoint database, so frequency caps have no delivery history.
@Suppress("UnusedParameter", "FunctionOnlyReturningConstant")
internal fun createCheckpointDeliveries(
    context: Context,
    currentAppUserID: () -> String?,
    clock: DateProvider,
): CheckpointDeliveries? = null
