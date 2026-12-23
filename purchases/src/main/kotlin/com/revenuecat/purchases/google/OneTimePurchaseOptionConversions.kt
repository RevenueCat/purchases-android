package com.revenuecat.purchases.google

import com.android.billingclient.api.ProductDetails
import com.android.billingclient.api.ProductDetails.OneTimePurchaseOfferDetails
import com.revenuecat.purchases.ExperimentalPreviewRevenueCatPurchasesAPI
import com.revenuecat.purchases.PresentedOfferingContext
import com.revenuecat.purchases.models.DiscountInfo
import com.revenuecat.purchases.models.GoogleOneTimePurchaseOption
import com.revenuecat.purchases.models.LimitedQuantityInfo
import com.revenuecat.purchases.models.OneTimePurchaseOptions
import com.revenuecat.purchases.models.Price
import com.revenuecat.purchases.models.ValidTimeWindow
import java.util.Date
import com.android.billingclient.api.ProductDetails.OneTimePurchaseOfferDetails.DiscountDisplayInfo as GoogleDiscountDisplayInfo
import com.android.billingclient.api.ProductDetails.OneTimePurchaseOfferDetails.LimitedQuantityInfo as GoogleLimitedQuantityInfo
import com.android.billingclient.api.ProductDetails.OneTimePurchaseOfferDetails.ValidTimeWindow as GoogleValidTimeWindow

@OptIn(ExperimentalPreviewRevenueCatPurchasesAPI::class)
internal fun ProductDetails.toOneTimePurchaseOptions(
    presentedOfferingContext: PresentedOfferingContext?,
): OneTimePurchaseOptions? {
    // Pre-orders can't be purchased through the SDK yet, so they're left out, including as the base entry.
    val base = oneTimePurchaseOfferDetails
        ?.takeIf { !it.isPreorder() }
        ?.let { it.toOneTimePurchaseOption(this, it.toPrice(), presentedOfferingContext) }
        ?: return null

    val discounts = oneTimePurchaseOfferDetailsList.orEmpty()
        .filter { !it.isPreorder() }
        .filter { it.purchaseOptionId == base.purchaseOptionId && it.isDiscount() }
        .mapNotNull { it.toOneTimePurchaseOption(this, base.fullPrice, presentedOfferingContext) }

    return OneTimePurchaseOptions(listOf(base) + discounts)
}

private fun OneTimePurchaseOfferDetails.isDiscount(): Boolean =
    !isBaseOffer() &&
        offerToken != null &&
        discountDisplayInfo != null

private fun OneTimePurchaseOfferDetails.isPreorder(): Boolean = preorderDetails != null

private fun OneTimePurchaseOfferDetails.isBaseOffer(): Boolean =
    offerId.isNullOrBlank()

@OptIn(ExperimentalPreviewRevenueCatPurchasesAPI::class)
private fun OneTimePurchaseOfferDetails.toOneTimePurchaseOption(
    productDetails: ProductDetails,
    basePrice: Price,
    presentedOfferingContext: PresentedOfferingContext?,
): GoogleOneTimePurchaseOption? {
    val purchaseOptionId = purchaseOptionId ?: return null
    return GoogleOneTimePurchaseOption(
        price = toPrice(),
        fullPrice = basePrice,
        discount = if (isBaseOffer()) null else discountDisplayInfo?.toDiscountInfo(),
        validTimeWindow = validTimeWindow?.toValidTimeWindow(),
        limitedQuantity = limitedQuantityInfo?.toLimitedQuantityInfo(),
        tags = offerTags.orEmpty(),
        presentedOfferingContext = presentedOfferingContext,
        productId = productDetails.productId,
        purchaseOptionId = purchaseOptionId,
        offerId = offerId,
        offerToken = offerToken,
        productDetails = productDetails,
    )
}

private fun OneTimePurchaseOfferDetails.toPrice(): Price =
    Price(formattedPrice, priceAmountMicros, priceCurrencyCode)

@OptIn(ExperimentalPreviewRevenueCatPurchasesAPI::class)
private fun GoogleDiscountDisplayInfo.toDiscountInfo(): DiscountInfo? {
    // Google sets only one of these. Prefer the percentage if it ever sets both.
    percentageDiscount?.let { return DiscountInfo.Percentage(it) }
    return discountAmount?.let {
        DiscountInfo.FixedAmount(
            Price(it.formattedDiscountAmount, it.discountAmountMicros, it.discountAmountCurrencyCode),
        )
    }
}

@OptIn(ExperimentalPreviewRevenueCatPurchasesAPI::class)
private fun GoogleValidTimeWindow.toValidTimeWindow(): ValidTimeWindow =
    ValidTimeWindow(startDate = startTimeMillis?.let { Date(it) }, endDate = endTimeMillis?.let { Date(it) })

@OptIn(ExperimentalPreviewRevenueCatPurchasesAPI::class)
private fun GoogleLimitedQuantityInfo.toLimitedQuantityInfo(): LimitedQuantityInfo =
    LimitedQuantityInfo(maximumQuantity = maximumQuantity, remainingQuantity = remainingQuantity)
