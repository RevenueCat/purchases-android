package com.revenuecat.purchases.google

import com.android.billingclient.api.BillingFlowParams
import com.android.billingclient.api.QueryProductDetailsParams

// Play Billing obfuscates these accessors. Keep the version-specific names here.
val BillingFlowParams.ProductDetailsParams.productDetails
    get() = this.b()

val QueryProductDetailsParams.Product.productId
    get() = this.a()
val QueryProductDetailsParams.Product.productType
    get() = this.b()

@Suppress("UNCHECKED_CAST")
val QueryProductDetailsParams.productList: List<QueryProductDetailsParams.Product>
    get() = this.b() as List<QueryProductDetailsParams.Product>
val QueryProductDetailsParams.productType
    get() = this.a()
