package com.revenuecat.purchases.google

import com.android.billingclient.api.BillingClient
import com.android.billingclient.api.QueryProductDetailsParams
import com.android.billingclient.api.QueryPurchasesParams
import com.revenuecat.purchases.common.errorLog

internal fun @receiver:BillingClient.ProductType String.buildQueryPurchasesParams(): QueryPurchasesParams? {
    return when (this) {
        BillingClient.ProductType.INAPP,
        BillingClient.ProductType.SUBS,
        -> QueryPurchasesParams.newBuilder().setProductType(this).build()
        else -> null
    }
}

internal fun @receiver:BillingClient.ProductType String.buildQueryProductDetailsParams(
    productIds: Set<String>,
): QueryProductDetailsParams {
    val productList = productIds.map { productId ->
        QueryProductDetailsParams.Product.newBuilder()
            .setProductId(productId)
            .setProductType(this)
            .build()
    }

    return try {
        QueryProductDetailsParams.newBuilder()
            .setProductList(productList).build()
    } catch (@Suppress("SwallowedException") e: LinkageError) {
        // We've received reports that setProductList may throw in some Chromebook devices because a Billing
        // client class fails its static initialization. That throws ExceptionInInitializerError on first use
        // and NoClassDefFoundError on every later use in the same process, so we catch their common supertype.
        // This is a workaround to avoid the crash and return a proper error to the developer.
        val errorMessage = "Error while building QueryProductDetailsParams in Billing client"
        val rootCause = generateSequence<Throwable>(e) { it.cause }.last()
        errorLog(e) { "$errorMessage: ${e.message}. Caused by: ${rootCause.message}" }
        throw QueryProductDetailsParamsBuilderException(
            errorMessage,
            rootCause,
        )
    }
}
