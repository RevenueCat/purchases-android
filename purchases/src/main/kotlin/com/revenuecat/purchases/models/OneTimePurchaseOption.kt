package com.revenuecat.purchases.models

import com.revenuecat.purchases.ExperimentalPreviewRevenueCatPurchasesAPI
import com.revenuecat.purchases.InternalRevenueCatAPI
import com.revenuecat.purchases.PresentedOfferingContext
import com.revenuecat.purchases.common.SharedConstants

/**
 * A purchasable entry of a one-time product: either its full-price entry or one of its discount offers.
 *
 * Currently only available for Google Play products. Amazon, Galaxy and Test Store products don't return
 * one-time purchase options.
 */
@ExperimentalPreviewRevenueCatPurchasesAPI
public abstract class OneTimePurchaseOption internal constructor() {
    /**
     * For Google one-time products:
     * If this option represents the full-price entry, this will be the purchaseOptionId, e.g. "buy".
     * If it represents a discount offer, it will be {purchaseOptionId}:{offerId}, e.g. "buy:black-friday".
     */
    public abstract val id: String

    /**
     * True if this is the full-price entry of the purchase option, i.e. no offer is applied.
     */
    public abstract val isBase: Boolean

    /**
     * The price the customer pays for this option.
     */
    public abstract val price: Price

    /**
     * The price of the base entry, before any discount. Equal to [price] for the base entry.
     */
    public abstract val fullPrice: Price

    /**
     * The discount this option applies to [fullPrice]. Null for the base entry.
     */
    public abstract val discount: DiscountInfo?

    /**
     * The time window in which this option is available. Null if the store does not limit it.
     */
    public abstract val validTimeWindow: ValidTimeWindow?

    /**
     * Quantity limits of this option. Null if the store does not limit it.
     */
    public abstract val limitedQuantity: LimitedQuantityInfo?

    /**
     * Tags defined on the option. Empty if there are none.
     */
    public abstract val tags: List<String>

    /**
     * The context from which this option was obtained.
     *
     * Null if not using RevenueCat offerings system, if fetched directly via `Purchases.getProducts`,
     * or on restores/syncs.
     */
    public abstract val presentedOfferingContext: PresentedOfferingContext?
}

/**
 * The [OneTimePurchaseOption]s of a one-time product: its full-price entry followed by its discount offers,
 * in the order returned by the store.
 *
 * Currently only available for Google Play products. Amazon, Galaxy and Test Store products don't return
 * one-time purchase options.
 */
@ExperimentalPreviewRevenueCatPurchasesAPI
public class OneTimePurchaseOptions internal constructor(
    private val options: List<OneTimePurchaseOption>,
) : List<OneTimePurchaseOption> by options {

    private companion object {
        const val RC_IGNORE_OFFER_TAG = "rc-ignore-offer"
    }

    /**
     * The full-price [OneTimePurchaseOption].
     */
    public val base: OneTimePurchaseOption?
        get() = firstOrNull { it.isBase }

    /**
     * Only the discount [OneTimePurchaseOption]s.
     */
    public val discounts: List<OneTimePurchaseOption>
        get() = filter { !it.isBase }

    /**
     * The cheapest discount [OneTimePurchaseOption], or the [base] entry if there are no eligible discounts.
     *   - Filters out offers with "rc-ignore-offer" and "rc-customer-center" tag
     *   - When several discounts share the lowest price, the first one in store order is returned
     */
    @OptIn(InternalRevenueCatAPI::class)
    public val lowestPrice: OneTimePurchaseOption?
        get() = discounts
            .filter { !it.tags.contains(RC_IGNORE_OFFER_TAG) }
            .filter { !it.tags.contains(SharedConstants.RC_CUSTOMER_CENTER_TAG) }
            .minByOrNull { it.price.amountMicros }
            ?: base

    /**
     * Finds all [OneTimePurchaseOption]s with a specific tag.
     */
    public fun withTag(tag: String): List<OneTimePurchaseOption> = filter { it.tags.contains(tag) }

    // Delegates to the backing list so equality follows the List contract in both directions.
    override fun equals(other: Any?): Boolean = options == other

    override fun hashCode(): Int = options.hashCode()
}
