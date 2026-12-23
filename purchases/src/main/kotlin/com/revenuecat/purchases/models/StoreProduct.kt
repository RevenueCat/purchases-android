package com.revenuecat.purchases.models

import com.revenuecat.purchases.ExperimentalPreviewRevenueCatPurchasesAPI
import com.revenuecat.purchases.PresentedOfferingContext
import com.revenuecat.purchases.ProductType
import com.revenuecat.purchases.utils.pricePerDay
import com.revenuecat.purchases.utils.pricePerMonth
import com.revenuecat.purchases.utils.pricePerWeek
import com.revenuecat.purchases.utils.pricePerYear
import java.util.Locale

/**
 * Represents an in-app product's or subscription's listing details.
 */
public interface StoreProduct {
    /**
     * The product ID.
     * Google INAPP: "<productId>"
     * Google Sub: "<productId:basePlanID>"
     * Amazon INAPP: "<sku>"
     * Amazon Sub: "<termSku>"
     */
    public val id: String

    /**
     * Type of product. One of [ProductType].
     */
    public val type: ProductType

    /**
     * Price information for a non-subscription product.
     * Base plan price for a Google subscription.
     * Term price for an Amazon subscription.
     * For Google subscriptions, use SubscriptionOption's pricing phases for offer pricing.
     */
    public val price: Price

    /**
     * Name of the product.
     *
     * For google subscriptions, this corresponds with the name of the subscription.
     * For amazon subscriptions, this will match the title.
     *
     * If you are using Google subscriptions with multiple base plans, this title
     * will be the same for every subscription duration (monthly, yearly, etc) as
     * base plans don't have their own titles. Google suggests using the duration
     * as a way to title base plans.
     */
    public val name: String

    /**
     * Title of the product.
     *
     * For google subscriptions, this corresponds with the name of the subscription
     * and the name of the app. E.g: My subscription name (My app name).
     * For amazon subscriptions, this will match the name.
     *
     * If you are using Google subscriptions with multiple base plans, this title
     * will be the same for every subscription duration (monthly, yearly, etc) as
     * base plans don't have their own titles. Google suggests using the duration
     * as a way to title base plans.
     */
    public val title: String

    /**
     * The description of the product.
     */
    public val description: String

    /**
     * Subscription period.
     *
     * Note: Returned only for Google subscriptions. Null for Amazon or for INAPP products.
     */
    public val period: Period?

    /**
     * Contains all [SubscriptionOption]s. Null for Amazon or for INAPP products.
     */
    public val subscriptionOptions: SubscriptionOptions?

    /**
     * The default [SubscriptionOption] that will be used when purchasing and not specifying a different option.
     * Null for INAPP products.
     */
    public val defaultOption: SubscriptionOption?

    /**
     * The [OneTimePurchaseOption]s of the product's default purchase option: its full-price entry and any
     * discount offers.
     * Null for subscriptions, for Amazon, Galaxy and Test Store products, if the default entry is a pre-order,
     * or if the store returned no option data.
     *
     * For Google, these come from the first purchase option Google returns, which can be Buy or Rent.
     * Discount offers are included for both Buy and Rent. Pre-order offers are excluded.
     */
    // Marked with @get:JvmSynthetic because the synthesized getter doesn't get the experimental annotation.
    // Remove it when the experimental annotation is removed.
    @ExperimentalPreviewRevenueCatPurchasesAPI
    @get:JvmSynthetic
    public val oneTimePurchaseOptions: OneTimePurchaseOptions?
        get() = null

    /**
     * The full-price entry of the product's default purchase option, which is what purchasing this product buys.
     * Null for subscriptions, for Amazon, Galaxy and Test Store products, if the default entry is a pre-order,
     * or if the store returned no option data.
     */
    // Marked with @get:JvmSynthetic because the synthesized getter doesn't get the experimental annotation.
    // Remove it when the experimental annotation is removed.
    @ExperimentalPreviewRevenueCatPurchasesAPI
    @get:JvmSynthetic
    public val defaultOneTimePurchaseOption: OneTimePurchaseOption?
        get() = null

    /**
     * Contains only data that is required to make the purchase.
     */
    public val purchasingData: PurchasingData

    /**
     * The offering ID this `StoreProduct` was returned from.
     *
     * Null if not using RevenueCat offerings system, or if fetched directly via `Purchases.getProducts`
     */
    @Deprecated(
        "Replaced with presentedOfferingContext",
        ReplaceWith("presentedOfferingContext.offeringIdentifier"),
    )
    public val presentedOfferingIdentifier: String?

    /**
     * The context from which this product was obtained.
     *
     * Null if not using RevenueCat offerings system, if fetched directly via `Purchases.getProducts`,
     * or on restores/syncs.
     */
    public val presentedOfferingContext: PresentedOfferingContext?

    /**
     * The sku of the StoreProduct
     */
    @Deprecated(
        "Replaced with id",
        ReplaceWith("id"),
    )
    public val sku: String

    /**
     * For internal RevenueCat use.
     *
     * Creates a copy of this `StoreProduct` with the specified `offeringId` set.
     */
    @Deprecated(
        "Replaced with copyWithPresentedOfferingContext",
        ReplaceWith("copyWithPresentedOfferingContext(presentedOfferingContext)"),
    )
    public fun copyWithOfferingId(offeringId: String): StoreProduct

    /**
     * For internal RevenueCat use.
     *
     * Creates a copy of this `StoreProduct` with the specified `presentedOfferingContext` set.
     */
    public fun copyWithPresentedOfferingContext(presentedOfferingContext: PresentedOfferingContext?): StoreProduct

    /**
     * Null for INAPP products. The price of the [StoreProduct] in the given locale in a daily recurrence.
     * This means that, for example, if the period is weekly, the price will be divided by 7.
     * It uses a currency formatter to format the price in the given locale.
     * Note that this value may be an approximation.
     * For Google subscriptions, this value will use the basePlan to calculate the value.
     * @param locale Locale to use for formatting the price. Default is the system default locale.
     */
    public fun pricePerDay(locale: Locale = Locale.getDefault()): Price? {
        return period?.let { price.pricePerDay(it, locale) }
    }

    /**
     * Null for INAPP products. The price of the [StoreProduct] in the given locale in a weekly recurrence.
     * This means that, for example, if the period is monthly, the price will be divided by 4.
     * It uses a currency formatter to format the price in the given locale.
     * Note that this value may be an approximation.
     * For Google subscriptions, this value will use the basePlan to calculate the value.
     * @param locale Locale to use for formatting the price. Default is the system default locale.
     */
    public fun pricePerWeek(locale: Locale = Locale.getDefault()): Price? {
        return period?.let { price.pricePerWeek(it, locale) }
    }

    /**
     * Null for INAPP products. The price of the [StoreProduct] in the given locale in a monthly recurrence.
     * This means that, for example, if the period is annual, the price will be divided by 12.
     * It uses a currency formatter to format the price in the given locale.
     * Note that this value may be an approximation.
     * For Google subscriptions, this value will use the basePlan to calculate the value.
     * @param locale Locale to use for formatting the price. Default is the system default locale.
     */
    public fun pricePerMonth(locale: Locale = Locale.getDefault()): Price? {
        return period?.let { price.pricePerMonth(it, locale) }
    }

    /**
     * Null for INAPP products. The price of the [StoreProduct] in the given locale in a yearly recurrence.
     * This means that, for example, if the period is monthly, the price will be multiplied by 12.
     * It uses a currency formatter to format the price in the given locale.
     * Note that this value may be an approximation.
     * For Google subscriptions, this value will use the basePlan to calculate the value.
     * @param locale Locale to use for formatting the price. Default is the system default locale.
     */
    public fun pricePerYear(locale: Locale = Locale.getDefault()): Price? {
        return period?.let { price.pricePerYear(it, locale) }
    }

    /**
     * Null for INAPP products. The price of the [StoreProduct] in the given locale in a monthly recurrence.
     * This means that, for example, if the period is annual, the price will be divided by 12.
     * It uses a currency formatter to format the price in the given locale.
     * Note that this value may be an approximation.
     * For Google subscriptions, this value will use the basePlan to calculate the value.
     * @param locale Locale to use for formatting the price. Default is the system default locale.
     */
    public fun formattedPricePerMonth(locale: Locale = Locale.getDefault()): String? {
        return pricePerMonth(locale)?.formatted
    }
}
