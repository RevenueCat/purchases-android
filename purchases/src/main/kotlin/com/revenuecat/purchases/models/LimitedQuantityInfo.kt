package com.revenuecat.purchases.models

import com.revenuecat.purchases.ExperimentalPreviewRevenueCatPurchasesAPI
import dev.drewhamilton.poko.Poko

/**
 * Quantity limits of a [OneTimePurchaseOption].
 */
@ExperimentalPreviewRevenueCatPurchasesAPI
@Poko
public class LimitedQuantityInfo internal constructor(
    /**
     * The maximum number of times the option can be purchased.
     */
    public val maximumQuantity: Int,

    /**
     * The remaining number of times the option can be purchased by this user.
     */
    public val remainingQuantity: Int,
)
