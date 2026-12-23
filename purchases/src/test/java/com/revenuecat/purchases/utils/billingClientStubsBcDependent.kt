@file:Suppress("Filename")

package com.revenuecat.purchases.utils

import com.android.billingclient.api.ProductDetails.OneTimePurchaseOfferDetails
import com.android.billingclient.api.ProductDetails.OneTimePurchaseOfferDetails.DiscountDisplayInfo
import com.android.billingclient.api.ProductDetails.OneTimePurchaseOfferDetails.DiscountDisplayInfo.DiscountAmount
import com.android.billingclient.api.ProductDetails.OneTimePurchaseOfferDetails.LimitedQuantityInfo
import com.android.billingclient.api.ProductDetails.OneTimePurchaseOfferDetails.PreorderDetails
import com.android.billingclient.api.ProductDetails.OneTimePurchaseOfferDetails.RentalDetails
import com.android.billingclient.api.ProductDetails.OneTimePurchaseOfferDetails.ValidTimeWindow
import io.mockk.every
import io.mockk.mockk

@SuppressWarnings("MagicNumber", "LongParameterList")
fun mockOneTimePurchaseOfferDetails(
    price: Double = 4.99,
    priceCurrencyCodeValue: String = "USD",
    offerTokenProvided: String? = "mockOfferToken",
    purchaseOptionIdProvided: String? = "buy",
    offerIdProvided: String? = null,
    offerTagsProvided: List<String>? = null,
    fullPriceMicrosProvided: Long? = null,
    discountDisplayInfoProvided: DiscountDisplayInfo? = null,
    validTimeWindowProvided: ValidTimeWindow? = null,
    limitedQuantityInfoProvided: LimitedQuantityInfo? = null,
    rentalDetailsProvided: RentalDetails? = null,
    preorderDetailsProvided: PreorderDetails? = null,
    formattedPriceProvided: String = "${'$'}$price",
): OneTimePurchaseOfferDetails = mockk<OneTimePurchaseOfferDetails>().apply {
    every { formattedPrice } returns formattedPriceProvided
    every { priceAmountMicros } returns price.times(1_000_000).toLong()
    every { priceCurrencyCode } returns priceCurrencyCodeValue
    every { offerToken } returns offerTokenProvided
    every { purchaseOptionId } returns purchaseOptionIdProvided
    every { offerId } returns offerIdProvided
    every { offerTags } returns offerTagsProvided
    every { fullPriceMicros } returns fullPriceMicrosProvided
    every { discountDisplayInfo } returns discountDisplayInfoProvided
    every { validTimeWindow } returns validTimeWindowProvided
    every { limitedQuantityInfo } returns limitedQuantityInfoProvided
    every { rentalDetails } returns rentalDetailsProvided
    every { preorderDetails } returns preorderDetailsProvided
}

fun mockDiscountDisplayInfo(
    percentageDiscountProvided: Int? = null,
    discountAmountProvided: DiscountAmount? = null,
): DiscountDisplayInfo = mockk<DiscountDisplayInfo>().apply {
    every { percentageDiscount } returns percentageDiscountProvided
    every { discountAmount } returns discountAmountProvided
}

fun mockDiscountAmount(
    micros: Long,
    formatted: String,
    currencyCode: String = "USD",
): DiscountAmount = mockk<DiscountAmount>().apply {
    every { discountAmountMicros } returns micros
    every { formattedDiscountAmount } returns formatted
    every { discountAmountCurrencyCode } returns currencyCode
}

fun mockValidTimeWindow(start: Long?, end: Long?): ValidTimeWindow = mockk<ValidTimeWindow>().apply {
    every { startTimeMillis } returns start
    every { endTimeMillis } returns end
}

fun mockLimitedQuantityInfo(maximum: Int, remaining: Int): LimitedQuantityInfo =
    mockk<LimitedQuantityInfo>().apply {
        every { maximumQuantity } returns maximum
        every { remainingQuantity } returns remaining
    }
