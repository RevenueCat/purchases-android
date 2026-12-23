package com.revenuecat.purchases.models

import com.revenuecat.purchases.ExperimentalPreviewRevenueCatPurchasesAPI
import dev.drewhamilton.poko.Poko

/**
 * The discount a [OneTimePurchaseOption] applies to its full price, as returned by the store.
 *
 * This is either a [Percentage] or a [FixedAmount]. More types may be added in future versions,
 * so handle unknown types when checking which one this is.
 */
@ExperimentalPreviewRevenueCatPurchasesAPI
public abstract class DiscountInfo private constructor() {

    /**
     * A discount of a percentage off the full price.
     */
    @Poko
    public class Percentage internal constructor(
        /**
         * The percentage off the full price, e.g. 20 for 20% off.
         */
        public val percentage: Int,
    ) : DiscountInfo()

    /**
     * A discount of a fixed amount off the full price.
     */
    @Poko
    public class FixedAmount internal constructor(
        /**
         * The amount off the full price.
         */
        public val amount: Price,
    ) : DiscountInfo()
}
