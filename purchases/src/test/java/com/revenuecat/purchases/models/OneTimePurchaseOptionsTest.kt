package com.revenuecat.purchases.models

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.revenuecat.purchases.utils.mockProductDetails
import org.assertj.core.api.Assertions.assertThat
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class OneTimePurchaseOptionsTest {

    private val productDetails = mockProductDetails()

    private fun option(
        offerId: String?,
        priceMicros: Long,
        tags: List<String> = emptyList(),
    ) = GoogleOneTimePurchaseOption(
        price = Price("$priceMicros", priceMicros, "USD"),
        fullPrice = Price("9990000", 9_990_000L, "USD"),
        discount = null,
        validTimeWindow = null,
        limitedQuantity = null,
        tags = tags,
        presentedOfferingContext = null,
        productId = "lifetime",
        purchaseOptionId = "buy",
        offerId = offerId,
        offerToken = "token-${offerId ?: "base"}",
        productDetails = productDetails,
    )

    private val base = option(offerId = null, priceMicros = 9_990_000L)

    @Test
    fun `base returns the full-price entry`() {
        val options = OneTimePurchaseOptions(listOf(base, option("a", 4_990_000L)))

        assertThat(options.base).isSameAs(base)
    }

    @Test
    fun `base is null when there is no full-price entry`() {
        val options = OneTimePurchaseOptions(listOf(option("a", 4_990_000L)))

        assertThat(options.base).isNull()
    }

    @Test
    fun `discounts returns only the discount entries in order`() {
        val first = option("first", 7_990_000L)
        val second = option("second", 4_990_000L)
        val options = OneTimePurchaseOptions(listOf(base, first, second))

        assertThat(options.discounts).containsExactly(first, second)
        assertThat(options).containsExactly(base, first, second)
    }

    @Test
    fun `lowestPrice returns the cheapest discount`() {
        val cheapest = option("b", 4_990_000L)
        val options = OneTimePurchaseOptions(listOf(base, option("a", 7_990_000L), cheapest, option("c", 8_990_000L)))

        assertThat(options.lowestPrice).isSameAs(cheapest)
    }

    @Test
    fun `lowestPrice keeps the first discount on ties`() {
        val first = option("first", 4_990_000L)
        val options = OneTimePurchaseOptions(listOf(base, first, option("second", 4_990_000L)))

        assertThat(options.lowestPrice).isSameAs(first)
    }

    @Test
    fun `lowestPrice returns the base entry when there are no discounts`() {
        val options = OneTimePurchaseOptions(listOf(base))

        assertThat(options.lowestPrice).isSameAs(base)
    }

    @Test
    fun `lowestPrice is null when there are no options`() {
        val options = OneTimePurchaseOptions(emptyList())

        assertThat(options.lowestPrice).isNull()
    }

    @Test
    fun `withTag returns the options with the tag`() {
        val a = option("a", 7_990_000L, tags = listOf("promo"))
        val c = option("c", 8_990_000L, tags = listOf("promo", "other"))
        val options = OneTimePurchaseOptions(listOf(base, a, option("b", 4_990_000L, tags = listOf("other")), c))

        assertThat(options.withTag("promo")).containsExactly(a, c)
        assertThat(options.withTag("missing")).isEmpty()
    }

    @Test
    fun `lowestPrice ignores options tagged rc-ignore-offer`() {
        val eligible = option("eligible", 7_990_000L)
        val options = OneTimePurchaseOptions(
            listOf(
                base,
                option("ignored", 1_990_000L, tags = listOf("rc-ignore-offer")),
                eligible,
            ),
        )

        assertThat(options.lowestPrice).isSameAs(eligible)
        assertThat(options.discounts).hasSize(2)
    }

    @Test
    fun `lowestPrice ignores options tagged rc-customer-center`() {
        val eligible = option("eligible", 7_990_000L)
        val options = OneTimePurchaseOptions(
            listOf(
                base,
                option("customerCenter", 1_990_000L, tags = listOf("rc-customer-center")),
                eligible,
            ),
        )

        assertThat(options.lowestPrice).isSameAs(eligible)
        assertThat(options.discounts).hasSize(2)
    }

    @Test
    fun `lowestPrice returns the base entry when every discount is ignored`() {
        val options = OneTimePurchaseOptions(
            listOf(
                base,
                option("ignored", 1_990_000L, tags = listOf("rc-ignore-offer")),
            ),
        )

        assertThat(options.lowestPrice).isSameAs(base)
    }

    @Test
    fun `OneTimePurchaseOptions with the same options are equal`() {
        val first = OneTimePurchaseOptions(listOf(option(null, 9_990_000L), option("a", 4_990_000L)))
        val second = OneTimePurchaseOptions(listOf(option(null, 9_990_000L), option("a", 4_990_000L)))

        assertThat(first).isEqualTo(second)
        assertThat(first.hashCode()).isEqualTo(second.hashCode())
        val plainList = listOf(option(null, 9_990_000L), option("a", 4_990_000L))
        assertThat(first == plainList).isTrue
        assertThat(plainList == first).isTrue
        assertThat(first.hashCode()).isEqualTo(plainList.hashCode())
        assertThat(first).isNotEqualTo(OneTimePurchaseOptions(listOf(option(null, 9_990_000L))))
        assertThat(first).isNotEqualTo(
            OneTimePurchaseOptions(listOf(option("a", 4_990_000L), option(null, 9_990_000L))),
        )
    }

    @Test
    fun `id is the purchaseOptionId for the full-price entry`() {
        assertThat(option(offerId = null, priceMicros = 9_990_000L).id).isEqualTo("buy")
    }

    @Test
    fun `id is purchaseOptionId and offerId for a discount offer`() {
        assertThat(option(offerId = "black-friday", priceMicros = 4_990_000L).id).isEqualTo("buy:black-friday")
    }

    @Test
    fun `a blank offerId is treated as the full-price entry`() {
        val blank = option(offerId = "", priceMicros = 9_990_000L)

        assertThat(blank.id).isEqualTo("buy")
        assertThat(blank.isBase).isTrue
    }

    @Test
    fun `isBase is true only without an offerId`() {
        assertThat(option(offerId = null, priceMicros = 9_990_000L).isBase).isTrue
        assertThat(option(offerId = "a", priceMicros = 4_990_000L).isBase).isFalse
    }

    @Test
    fun `GoogleOneTimePurchaseOption equality uses its values`() {
        assertThat(option("a", 4_990_000L)).isEqualTo(option("a", 4_990_000L))
        assertThat(option("a", 4_990_000L).hashCode()).isEqualTo(option("a", 4_990_000L).hashCode())
        assertThat(option("a", 4_990_000L)).isNotEqualTo(option("b", 4_990_000L))
    }
}
