package com.revenuecat.purchases.models

import com.android.billingclient.api.ProductDetails
import com.revenuecat.purchases.ExperimentalPreviewRevenueCatPurchasesAPI
import com.revenuecat.purchases.PresentedOfferingContext
import dev.drewhamilton.poko.Poko

/**
 * A [OneTimePurchaseOption] of a Google Play one-time product, with Google-specific fields.
 */
@ExperimentalPreviewRevenueCatPurchasesAPI
@Poko
public class GoogleOneTimePurchaseOption internal constructor(
    override val price: Price,
    override val fullPrice: Price,
    override val discount: DiscountInfo?,
    override val validTimeWindow: ValidTimeWindow?,
    override val limitedQuantity: LimitedQuantityInfo?,
    override val tags: List<String>,
    override val presentedOfferingContext: PresentedOfferingContext?,

    /**
     * The product ID of the one-time product.
     */
    public val productId: String,

    /**
     * The ID of the Google Play purchase option this belongs to, e.g. "buy".
     */
    public val purchaseOptionId: String,

    /**
     * If this represents a discount offer, the offerId set in the Play Console. Null for the full-price entry.
     */
    public val offerId: String?,

    /**
     * The token used to purchase this option. Null for the full-price entry if Google returned none.
     */
    public val offerToken: String?,

    /**
     * The [ProductDetails] object returned from BillingClient that this option was built from.
     */
    public val productDetails: ProductDetails,
) : OneTimePurchaseOption() {

    internal constructor(
        oneTimePurchaseOption: GoogleOneTimePurchaseOption,
        presentedOfferingContext: PresentedOfferingContext?,
    ) :
        this(
            price = oneTimePurchaseOption.price,
            fullPrice = oneTimePurchaseOption.fullPrice,
            discount = oneTimePurchaseOption.discount,
            validTimeWindow = oneTimePurchaseOption.validTimeWindow,
            limitedQuantity = oneTimePurchaseOption.limitedQuantity,
            tags = oneTimePurchaseOption.tags,
            presentedOfferingContext = presentedOfferingContext,
            productId = oneTimePurchaseOption.productId,
            purchaseOptionId = oneTimePurchaseOption.purchaseOptionId,
            offerId = oneTimePurchaseOption.offerId,
            offerToken = oneTimePurchaseOption.offerToken,
            productDetails = oneTimePurchaseOption.productDetails,
        )

    override val id: String
        get() = purchaseOptionId + if (offerId.isNullOrBlank()) "" else ":$offerId"

    override val isBase: Boolean
        get() = offerId.isNullOrBlank()
}
