package com.revenuecat.apitester.kotlin

import com.android.billingclient.api.ProductDetails
import com.revenuecat.purchases.ExperimentalPreviewRevenueCatPurchasesAPI
import com.revenuecat.purchases.PresentedOfferingContext
import com.revenuecat.purchases.models.DiscountInfo
import com.revenuecat.purchases.models.GoogleOneTimePurchaseOption
import com.revenuecat.purchases.models.LimitedQuantityInfo
import com.revenuecat.purchases.models.OneTimePurchaseOption
import com.revenuecat.purchases.models.OneTimePurchaseOptions
import com.revenuecat.purchases.models.Price
import com.revenuecat.purchases.models.ValidTimeWindow
import java.util.Date

@OptIn(ExperimentalPreviewRevenueCatPurchasesAPI::class)
@Suppress("unused", "UNUSED_VARIABLE")
private class OneTimePurchaseOptionAPI {
    fun check(option: OneTimePurchaseOption) {
        with(option) {
            val id: String = id
            val isBase: Boolean = isBase
            val price: Price = price
            val fullPrice: Price = fullPrice
            val discount: DiscountInfo? = discount
            val validTimeWindow: ValidTimeWindow? = validTimeWindow
            val limitedQuantity: LimitedQuantityInfo? = limitedQuantity
            val tags: List<String> = tags
            val presentedOfferingContext: PresentedOfferingContext? = presentedOfferingContext
        }
    }

    fun checkGoogle(option: GoogleOneTimePurchaseOption) {
        check(option)
        with(option) {
            val productId: String = productId
            val purchaseOptionId: String = purchaseOptionId
            val offerId: String? = offerId
            val offerToken: String? = offerToken
            val productDetails: ProductDetails = productDetails
        }
    }

    fun checkOptions(options: OneTimePurchaseOptions) {
        val list: List<OneTimePurchaseOption> = options
        val base: OneTimePurchaseOption? = options.base
        val discounts: List<OneTimePurchaseOption> = options.discounts
        val lowestPrice: OneTimePurchaseOption? = options.lowestPrice
        val tagged: List<OneTimePurchaseOption> = options.withTag("tag")
        options.forEach { check(it) }
    }

    fun checkDiscountInfo(discountInfo: DiscountInfo) {
        when (discountInfo) {
            is DiscountInfo.Percentage -> {
                val percentage: Int = discountInfo.percentage
            }
            is DiscountInfo.FixedAmount -> {
                val amount: Price = discountInfo.amount
            }
            else -> {}
        }
    }

    fun checkValidTimeWindow(validTimeWindow: ValidTimeWindow) {
        val startDate: Date? = validTimeWindow.startDate
        val endDate: Date? = validTimeWindow.endDate
    }

    fun checkLimitedQuantityInfo(limitedQuantityInfo: LimitedQuantityInfo) {
        val maximumQuantity: Int = limitedQuantityInfo.maximumQuantity
        val remainingQuantity: Int = limitedQuantityInfo.remainingQuantity
    }
}
