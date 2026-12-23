package com.revenuecat.purchases.google

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.android.billingclient.api.BillingClient
import com.android.billingclient.api.ProductDetails
import com.android.billingclient.api.ProductDetails.OneTimePurchaseOfferDetails
import com.revenuecat.purchases.PresentedOfferingContext
import com.revenuecat.purchases.models.DiscountInfo
import com.revenuecat.purchases.models.GoogleOneTimePurchaseOption
import com.revenuecat.purchases.models.Price
import com.revenuecat.purchases.utils.mockDiscountAmount
import com.revenuecat.purchases.utils.mockDiscountDisplayInfo
import com.revenuecat.purchases.utils.mockLimitedQuantityInfo
import com.revenuecat.purchases.utils.mockOneTimePurchaseOfferDetails
import com.revenuecat.purchases.utils.mockProductDetails
import com.revenuecat.purchases.utils.mockValidTimeWindow
import io.mockk.mockk
import org.assertj.core.api.Assertions.assertThat
import org.junit.Test
import org.junit.runner.RunWith
import java.util.Date

@RunWith(AndroidJUnit4::class)
class OneTimePurchaseOptionConversionsTest {

    private val productId = "lifetime"

    // region Helpers

    private fun base(
        price: Double = 9.99,
        token: String? = "base-token",
        purchaseOptionId: String? = "buy",
        currency: String = "USD",
        formatted: String = "$$price",
    ): OneTimePurchaseOfferDetails = mockOneTimePurchaseOfferDetails(
        price = price,
        priceCurrencyCodeValue = currency,
        offerTokenProvided = token,
        purchaseOptionIdProvided = purchaseOptionId,
        formattedPriceProvided = formatted,
    )

    @Suppress("LongParameterList")
    private fun discount(
        offerId: String?,
        price: Double,
        token: String? = "token-$offerId",
        purchaseOptionId: String? = "buy",
        tags: List<String>? = null,
        hasDiscountDisplayInfo: Boolean = true,
        percentage: Int? = null,
        amount: Price? = null,
        fullPriceMicros: Long? = 9_990_000L,
        currency: String = "USD",
        formatted: String = "$$price",
        rental: Boolean = false,
        preorder: Boolean = false,
    ): OneTimePurchaseOfferDetails = mockOneTimePurchaseOfferDetails(
        price = price,
        priceCurrencyCodeValue = currency,
        offerTokenProvided = token,
        purchaseOptionIdProvided = purchaseOptionId,
        offerIdProvided = offerId,
        offerTagsProvided = tags,
        fullPriceMicrosProvided = fullPriceMicros,
        discountDisplayInfoProvided = if (hasDiscountDisplayInfo) {
            mockDiscountDisplayInfo(
                percentageDiscountProvided = percentage,
                discountAmountProvided = amount?.let { mockDiscountAmount(it.amountMicros, it.formatted, it.currencyCode) },
            )
        } else {
            null
        },
        rentalDetailsProvided = if (rental) mockk() else null,
        preorderDetailsProvided = if (preorder) mockk() else null,
        formattedPriceProvided = formatted,
    )

    private fun inAppProductDetails(
        baseOfferDetails: OneTimePurchaseOfferDetails?,
        list: List<OneTimePurchaseOfferDetails>?,
    ): ProductDetails = mockProductDetails(
        productId = productId,
        type = BillingClient.ProductType.INAPP,
        oneTimePurchaseOfferDetails = baseOfferDetails,
        oneTimePurchaseOfferDetailsList = list,
        subscriptionOfferDetails = null,
    )

    private fun optionsOf(baseOfferDetails: OneTimePurchaseOfferDetails?, vararg list: OneTimePurchaseOfferDetails) =
        inAppProductDetails(baseOfferDetails, listOf(*list)).toOneTimePurchaseOptions(null)

    // endregion

    @Test
    fun `base entry is built from oneTimePurchaseOfferDetails`() {
        val baseOfferDetails = base()
        val productDetails = inAppProductDetails(baseOfferDetails, listOf(baseOfferDetails))
        val context = PresentedOfferingContext("offering")

        val options = productDetails.toOneTimePurchaseOptions(context)!!

        assertThat(options).hasSize(1)
        val baseOption = options.base as GoogleOneTimePurchaseOption
        assertThat(baseOption.id).isEqualTo("buy")
        assertThat(baseOption.isBase).isTrue
        assertThat(baseOption.price).isEqualTo(Price("$9.99", 9_990_000L, "USD"))
        assertThat(baseOption.fullPrice).isEqualTo(baseOption.price)
        assertThat(baseOption.discount).isNull()
        assertThat(baseOption.tags).isEmpty()
        assertThat(baseOption.presentedOfferingContext).isEqualTo(context)
        assertThat(baseOption.productId).isEqualTo(productId)
        assertThat(baseOption.purchaseOptionId).isEqualTo("buy")
        assertThat(baseOption.offerId).isNull()
        assertThat(baseOption.offerToken).isEqualTo("base-token")
        assertThat(baseOption.productDetails).isSameAs(productDetails)
    }

    @Test
    fun `discount entry is built from its offer details`() {
        val context = PresentedOfferingContext("offering")
        val productDetails = inAppProductDetails(base(), listOf(discount("half", 4.99, tags = listOf("promo"))))

        val options = productDetails.toOneTimePurchaseOptions(context)!!

        val discount = options.discounts.single() as GoogleOneTimePurchaseOption
        assertThat(discount.id).isEqualTo("buy:half")
        assertThat(discount.isBase).isFalse
        assertThat(discount.price).isEqualTo(Price("$4.99", 4_990_000L, "USD"))
        assertThat(discount.tags).containsExactly("promo")
        assertThat(discount.presentedOfferingContext).isEqualTo(context)
        assertThat(discount.productId).isEqualTo(productId)
        assertThat(discount.purchaseOptionId).isEqualTo("buy")
        assertThat(discount.offerId).isEqualTo("half")
        assertThat(discount.offerToken).isEqualTo("token-half")
        assertThat(discount.productDetails).isSameAs(productDetails)
    }

    @Test
    fun `percentage discount is a Percentage`() {
        val options = optionsOf(base(), discount("half", 4.99, percentage = 50))!!

        val discount = options.discounts.single().discount
        assertThat(discount).isEqualTo(DiscountInfo.Percentage(50))
    }

    @Test
    fun `fixed amount discount is a FixedAmount with Google's amount`() {
        val amount = Price("$3.00", 3_000_000L, "USD")
        val options = optionsOf(base(), discount("three-off", 6.99, amount = amount))!!

        val discount = options.discounts.single().discount
        assertThat(discount).isEqualTo(DiscountInfo.FixedAmount(amount))
    }

    @Test
    fun `discount with both a percentage and an amount is a Percentage`() {
        val amount = Price("$3.00", 3_000_000L, "USD")
        val options = optionsOf(base(), discount("both", 6.99, percentage = 30, amount = amount))!!

        assertThat(options.discounts.single().discount).isEqualTo(DiscountInfo.Percentage(30))
    }

    @Test
    fun `discount with neither a percentage nor an amount has a null discount`() {
        val options = optionsOf(base(), discount("empty", 6.99))!!

        assertThat(options.discounts.single().discount).isNull()
    }

    @Test
    fun `Google's formatted prices are kept`() {
        val options = optionsOf(
            base(price = 9.49, currency = "GBP", formatted = "£9.49"),
            discount(
                "ten",
                price = 8.54,
                percentage = 10,
                fullPriceMicros = 9_490_000L,
                currency = "GBP",
                formatted = "£8.54",
            ),
        )!!

        val discount = options.discounts.single()
        assertThat(discount.price).isEqualTo(Price("£8.54", 8_540_000L, "GBP"))
        assertThat(discount.fullPrice).isEqualTo(Price("£9.49", 9_490_000L, "GBP"))
    }

    @Test
    fun `full price is always the base entry price`() {
        val options = optionsOf(
            base(),
            discount("same", 4.99, percentage = 50, fullPriceMicros = 9_990_000L),
            discount("different", 10.0, percentage = 50, fullPriceMicros = 20_000_000L),
            discount("missing", 4.99, percentage = 50, fullPriceMicros = null),
        )!!

        assertThat(options.map { it.fullPrice }).hasSize(4).containsOnly(options.base!!.price)
    }

    @Test
    fun `valid time window and limited quantity are mapped`() {
        val baseOfferDetails = mockOneTimePurchaseOfferDetails(
            price = 9.99,
            validTimeWindowProvided = mockValidTimeWindow(start = null, end = 3_000L),
            limitedQuantityInfoProvided = mockLimitedQuantityInfo(maximum = 1, remaining = 1),
        )
        val discountOfferDetails = mockOneTimePurchaseOfferDetails(
            price = 4.99,
            offerIdProvided = "x",
            discountDisplayInfoProvided = mockDiscountDisplayInfo(percentageDiscountProvided = 50),
            validTimeWindowProvided = mockValidTimeWindow(start = 1_000L, end = 2_000L),
            limitedQuantityInfoProvided = mockLimitedQuantityInfo(maximum = 3, remaining = 2),
        )
        val options = optionsOf(baseOfferDetails, discountOfferDetails, discount("unlimited", 4.99))!!

        val (base, discount, unlimited) = options
        assertThat(base.validTimeWindow!!.startDate).isNull()
        assertThat(base.validTimeWindow!!.endDate).isEqualTo(Date(3_000L))
        assertThat(base.limitedQuantity!!.maximumQuantity).isEqualTo(1)
        assertThat(base.limitedQuantity!!.remainingQuantity).isEqualTo(1)
        assertThat(discount.validTimeWindow!!.startDate).isEqualTo(Date(1_000L))
        assertThat(discount.validTimeWindow!!.endDate).isEqualTo(Date(2_000L))
        assertThat(discount.limitedQuantity!!.maximumQuantity).isEqualTo(3)
        assertThat(discount.limitedQuantity!!.remainingQuantity).isEqualTo(2)
        assertThat(unlimited.validTimeWindow).isNull()
        assertThat(unlimited.limitedQuantity).isNull()
    }

    @Test
    fun `ids use the purchase option id and offer id`() {
        val options = optionsOf(
            base(purchaseOptionId = "lifetime-buy"),
            discount("bf", 4.99, purchaseOptionId = "lifetime-buy"),
        )!!

        assertThat(options.map { it.id }).containsExactly("lifetime-buy", "lifetime-buy:bf")
    }

    @Test
    fun `Google's order is preserved with the base entry first`() {
        val options = optionsOf(
            base(),
            discount("c", 7.99),
            base(),
            discount("a", 4.99),
            discount("b", 8.99),
        )!!

        assertThat(options.map { it.id }).containsExactly("buy", "buy:c", "buy:a", "buy:b")
    }

    @Test
    fun `entries of a second Buy purchase option are ignored`() {
        val options = optionsOf(
            base(),
            mockOneTimePurchaseOfferDetails(
                price = 19.99,
                offerTokenProvided = "other",
                purchaseOptionIdProvided = "buy-2",
            ),
            discount("other-discount", 9.99, purchaseOptionId = "buy-2"),
        )!!

        assertThat(options.map { it.id }).containsExactly("buy")
    }

    @Test
    fun `discounts of a Rent default entry are included`() {
        val rentBase = mockOneTimePurchaseOfferDetails(
            price = 2.99,
            offerTokenProvided = "rent-token",
            purchaseOptionIdProvided = "rent",
            rentalDetailsProvided = mockk(),
        )
        val options = optionsOf(
            rentBase,
            discount("rent-discount", 1.99, purchaseOptionId = "rent", rental = true),
            discount("buy-discount", 4.99),
        )!!

        assertThat(options.map { it.id }).containsExactly("rent", "rent:rent-discount")
        assertThat(options.base?.price?.amountMicros).isEqualTo(2_990_000L)
    }

    @Test
    fun `rent entries are ignored when the default entry is Buy`() {
        val options = optionsOf(
            base(),
            discount("rent-discount", 1.99, purchaseOptionId = "rent", rental = true),
        )!!

        assertThat(options.map { it.id }).containsExactly("buy")
    }

    @Test
    fun `pre-order offers are ignored`() {
        val options = optionsOf(
            base(),
            discount("preorder", 4.99, preorder = true),
            discount("preorder-discount", 3.99, preorder = true),
        )!!

        assertThat(options.map { it.id }).containsExactly("buy")
    }

    @Test
    fun `pre-order default entry gives null`() {
        val preorderBase = discount("preorder", 4.99, preorder = true)

        assertThat(optionsOf(preorderBase, discount("black-friday", 6.99))).isNull()
    }

    @Test
    fun `entries with an offerId but no discountDisplayInfo are ignored`() {
        val options = optionsOf(base(), discount("no-discount-info", 4.99, hasDiscountDisplayInfo = false))!!

        assertThat(options.map { it.id }).containsExactly("buy")
    }

    @Test
    fun `entries without offerId or offerToken are ignored`() {
        val options = optionsOf(
            base(),
            discount(null, 4.99, token = "a"),
            discount(" ", 4.99, token = "b"),
            discount("no-token", 4.99, token = null),
        )!!

        assertThat(options.map { it.id }).containsExactly("buy")
    }

    @Test
    fun `missing base entry gives null`() {
        assertThat(optionsOf(null, discount("x", 4.99))).isNull()
    }

    @Test
    fun `null purchaseOptionId on the base entry gives null`() {
        assertThat(optionsOf(base(purchaseOptionId = null))).isNull()
    }

    @Test
    fun `null offerToken on the base entry still gives the base entry`() {
        val options = optionsOf(base(token = null))!!

        assertThat((options.base as GoogleOneTimePurchaseOption).offerToken).isNull()
    }

    @Test
    fun `null offer details list gives only the base entry`() {
        val options = inAppProductDetails(base(), null).toOneTimePurchaseOptions(null)!!

        assertThat(options.map { it.id }).containsExactly("buy")
    }
}
