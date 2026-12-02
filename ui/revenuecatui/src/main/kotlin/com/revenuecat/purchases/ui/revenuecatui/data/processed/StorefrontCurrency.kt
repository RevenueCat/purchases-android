package com.revenuecat.purchases.ui.revenuecatui.data.processed

import androidx.compose.ui.unit.LayoutDirection
import com.revenuecat.purchases.models.Price
import java.util.Currency

internal class StorefrontCurrency private constructor(
    private val currencyCode: String,
    private val symbol: String,
) {
    fun forLayoutDirection(layoutDirection: LayoutDirection): StorefrontCurrency? =
        takeUnless {
            layoutDirection == LayoutDirection.Ltr && symbol.codePoints().anyMatch { codePoint ->
                val direction = Character.getDirectionality(codePoint)
                direction == Character.DIRECTIONALITY_RIGHT_TO_LEFT ||
                    direction == Character.DIRECTIONALITY_RIGHT_TO_LEFT_ARABIC
            }
        }

    fun symbolFor(currency: Currency, currentSymbol: String): String =
        if (currency.currencyCode == currencyCode && (currentSymbol == currencyCode || symbol == currencyCode)) {
            symbol
        } else {
            currentSymbol
        }

    companion object {
        private const val ISO_CODE_LENGTH = 3

        /** Read the affix from the original store price before calculating any per-period or discount amounts. */
        fun fromPrice(price: Price): StorefrontCurrency? {
            val formatted = price.formatted.trimPricePadding()
            val firstDigit = formatted.indexOfFirst(Char::isDigit)

            val symbol = when {
                firstDigit == 0 -> formatted.substring(formatted.indexOfLast(Char::isDigit) + 1)
                firstDigit > 0 && formatted.last().isDigit() -> formatted.substring(0, firstDigit)
                else -> return null
            }.trimPricePadding()

            val isIsoCode = symbol.length == ISO_CODE_LENGTH && symbol.all { it in 'A'..'Z' }
            return symbol.takeIf { it.isCurrencyToken() && (!isIsoCode || it == price.currencyCode) }
                ?.let { StorefrontCurrency(price.currencyCode, it) }
        }

        private fun String.isCurrencyToken(): Boolean {
            if (isEmpty() || !isLetterOrCurrencySign(codePointAt(0))) return false

            return codePoints().allMatch { codePoint ->
                when (Character.getType(codePoint)) {
                    Character.NON_SPACING_MARK.toInt(),
                    Character.COMBINING_SPACING_MARK.toInt(),
                    Character.ENCLOSING_MARK.toInt(),
                    Character.SPACE_SEPARATOR.toInt(),
                    -> true
                    else -> isLetterOrCurrencySign(codePoint) || codePoint == '.'.code || codePoint == '/'.code
                }
            }
        }

        private fun isLetterOrCurrencySign(codePoint: Int): Boolean =
            Character.isLetter(codePoint) || Character.getType(codePoint) == Character.CURRENCY_SYMBOL.toInt()

        // Locale formatters may put directional marks alongside the space between the amount and its currency.
        private fun String.trimPricePadding(): String = trim { it.isWhitespace() || it.category == CharCategory.FORMAT }
    }
}

internal class StorefrontCurrencyLabels(
    basePrice: Price?,
    private val layoutDirection: LayoutDirection,
) {
    val base = basePrice?.let(StorefrontCurrency::fromPrice)?.forLayoutDirection(layoutDirection)

    fun forOffer(price: Price): StorefrontCurrency? =
        (StorefrontCurrency.fromPrice(price) ?: base)?.forLayoutDirection(layoutDirection)
}
