package com.revenuecat.purchasetester

import com.revenuecat.purchases.ExperimentalPreviewRevenueCatPurchasesAPI
import com.revenuecat.purchases.models.DiscountInfo
import com.revenuecat.purchases.models.OneTimePurchaseOption

@OptIn(ExperimentalPreviewRevenueCatPurchasesAPI::class)
fun OneTimePurchaseOption.toButtonString(isDefault: Boolean): String {
    val details = buildList {
        add("Id = $id")
        add("Price = ${price.formatted}")
        if (!isBase) add("FullPrice = ${fullPrice.formatted}")
        when (val discount = discount) {
            is DiscountInfo.Percentage -> add("Discount = ${discount.percentage}%")
            is DiscountInfo.FixedAmount -> add("Discount = ${discount.amount.formatted} off")
            else -> {}
        }
        validTimeWindow?.let { add("ValidTimeWindow = [${it.startDate}, ${it.endDate}]") }
        limitedQuantity?.let { add("LimitedQuantity = [${it.remainingQuantity} of ${it.maximumQuantity} left]") }
        add("Tags = $tags")
    }
    return "${if (isDefault) "DEFAULT\n" else ""} " + details.joinToString(",\n")
}
