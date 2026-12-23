package com.revenuecat.purchases.models

import com.revenuecat.purchases.ExperimentalPreviewRevenueCatPurchasesAPI
import dev.drewhamilton.poko.Poko
import java.util.Date

/**
 * The time window in which a [OneTimePurchaseOption] is available.
 */
@ExperimentalPreviewRevenueCatPurchasesAPI
@Poko
public class ValidTimeWindow internal constructor(
    /**
     * When the window starts. Null if not provided by the store.
     */
    public val startDate: Date?,

    /**
     * When the window ends. Null if the option does not end.
     */
    public val endDate: Date?,
)
