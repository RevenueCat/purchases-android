package com.revenuecat.purchases.ui.revenuecatui.data.processed

import com.revenuecat.purchases.Package
import com.revenuecat.purchases.PackageType
import com.revenuecat.purchases.models.Period
import com.revenuecat.purchases.models.Price
import com.revenuecat.purchases.models.PricingPhase
import com.revenuecat.purchases.ui.revenuecatui.R
import com.revenuecat.purchases.ui.revenuecatui.extensions.isMonthly
import com.revenuecat.purchases.ui.revenuecatui.extensions.isSubscription
import com.revenuecat.purchases.ui.revenuecatui.extensions.localized
import com.revenuecat.purchases.ui.revenuecatui.extensions.localizedAbbreviatedPeriod
import com.revenuecat.purchases.ui.revenuecatui.extensions.localizedPerPeriod
import com.revenuecat.purchases.ui.revenuecatui.extensions.localizedPeriod
import com.revenuecat.purchases.ui.revenuecatui.extensions.localizedUnitPeriod
import com.revenuecat.purchases.ui.revenuecatui.helpers.ResourceProvider
import java.math.BigDecimal
import java.math.RoundingMode
import java.text.DecimalFormat
import java.text.NumberFormat
import java.util.Currency
import java.util.Locale
import kotlin.math.roundToInt

private const val MICRO_MULTIPLIER = 1_000_000.0

@Suppress("FunctionOnlyReturningConstant", "TooManyFunctions")
internal class VariableDataProvider(
    private val resourceProvider: ResourceProvider,
    private val preview: Boolean = false,
) {
    val applicationName: String
        get() = if (!preview) {
            resourceProvider.getApplicationName()
        } else {
            "Application Name"
        }

    fun localizedPrice(
        rcPackage: Package,
        locale: Locale,
        showZeroDecimalPlacePrices: Boolean,
        storefrontCurrency: StorefrontCurrency? = null,
    ): String {
        return rcPackage.product.price.localized(locale, showZeroDecimalPlacePrices, storefrontCurrency)
    }

    fun localizedPricePerDay(
        rcPackage: Package,
        locale: Locale,
        showZeroDecimalPlacePrices: Boolean,
        storefrontCurrency: StorefrontCurrency? = null,
    ): String? =
        rcPackage.product.pricePerDay(locale)?.localized(locale, showZeroDecimalPlacePrices, storefrontCurrency)

    fun localizedPricePerWeek(
        rcPackage: Package,
        locale: Locale,
        showZeroDecimalPlacePrices: Boolean,
        storefrontCurrency: StorefrontCurrency? = null,
    ): String? =
        rcPackage.product.pricePerWeek(locale)?.localized(locale, showZeroDecimalPlacePrices, storefrontCurrency)

    fun localizedPricePerMonth(
        rcPackage: Package,
        locale: Locale,
        showZeroDecimalPlacePrices: Boolean,
        storefrontCurrency: StorefrontCurrency? = null,
    ): String? =
        rcPackage.product.pricePerMonth(locale)?.localized(locale, showZeroDecimalPlacePrices, storefrontCurrency)

    fun localizedPricePerYear(
        rcPackage: Package,
        locale: Locale,
        showZeroDecimalPlacePrices: Boolean,
        storefrontCurrency: StorefrontCurrency? = null,
    ): String? =
        rcPackage.product.pricePerYear(locale)?.localized(locale, showZeroDecimalPlacePrices, storefrontCurrency)

    fun localizedFirstIntroductoryOfferPrice(
        rcPackage: Package,
        locale: Locale,
        showZeroDecimalPlacePrices: Boolean,
    ): String? {
        val firstIntroPrice = getFirstIntroOfferToApply(rcPackage)?.price ?: return null

        return if (firstIntroPrice.amountMicros == 0L) {
            firstIntroPrice.formatted
        } else if (showZeroDecimalPlacePrices && firstIntroPrice.endsIn00Cents()) {
            firstIntroPrice.getTruncatedFormatted(locale)
        } else {
            firstIntroPrice.getFormatted(locale)
        }
    }

    fun localizedSecondIntroductoryOfferPrice(
        rcPackage: Package,
        locale: Locale,
        showZeroDecimalPlacePrices: Boolean,
    ): String? {
        val secondIntroPrice = getSecondIntroOfferToApply(rcPackage)?.price ?: return null

        return if (secondIntroPrice.amountMicros == 0L) {
            secondIntroPrice.formatted
        } else if (showZeroDecimalPlacePrices && secondIntroPrice.endsIn00Cents()) {
            secondIntroPrice.getTruncatedFormatted(locale)
        } else {
            secondIntroPrice.getFormatted(locale)
        }
    }

    fun productName(rcPackage: Package): String {
        return rcPackage.product.name
    }

    fun periodName(rcPackage: Package): String? {
        if (rcPackage.packageType == PackageType.CUSTOM ||
            rcPackage.packageType == PackageType.UNKNOWN
        ) {
            return rcPackage.identifier
        }
        val stringId = when (rcPackage.packageType) {
            PackageType.LIFETIME -> R.string.lifetime
            PackageType.ANNUAL -> R.string.annual
            PackageType.SIX_MONTH -> R.string.semester
            PackageType.THREE_MONTH -> R.string.quarter
            PackageType.TWO_MONTH -> R.string.bimonthly
            PackageType.MONTHLY -> R.string.monthly
            PackageType.WEEKLY -> R.string.weekly
            PackageType.UNKNOWN, PackageType.CUSTOM -> null
        }
        return stringId?.let { resourceProvider.getString(it) }
    }

    fun periodLength(rcPackage: Package, locale: Locale): String? {
        return rcPackage.product.period?.localizedUnitPeriod(locale)
    }

    fun periodNameAbbreviation(rcPackage: Package, locale: Locale): String? {
        return rcPackage.product.period?.localizedAbbreviatedPeriod(locale)
    }

    fun subscriptionDuration(rcPackage: Package, locale: Locale): String? {
        return rcPackage.product.period?.localizedPeriod(locale)
            ?: periodName(rcPackage)
    }

    fun subscriptionDurationInMonths(rcPackage: Package, locale: Locale): String? {
        return rcPackage.product.period?.normalizedMonths()?.localizedPeriod(locale)
            ?: periodName(rcPackage)
    }

    fun firstIntroductoryOfferDuration(rcPackage: Package, locale: Locale): String? {
        return getFirstIntroOfferToApply(rcPackage)?.billingPeriod?.localizedPeriod(locale)
    }

    fun secondIntroductoryOfferDuration(rcPackage: Package, locale: Locale): String? {
        return getSecondIntroOfferToApply(rcPackage)?.billingPeriod?.localizedPeriod(locale)
    }

    fun localizedPricePerPeriod(
        rcPackage: Package,
        locale: Locale,
        showZeroDecimalPlacePrices: Boolean,
    ): String {
        val product = rcPackage.product
        return product.period?.let {
            product.price.localizedPerPeriod(it, locale, showZeroDecimalPlacePrices)
        } ?: product.price.localized(locale, showZeroDecimalPlacePrices)
    }

    fun localizedPricePerPeriodFull(
        rcPackage: Package,
        locale: Locale,
        showZeroDecimalPlacePrices: Boolean,
    ): String {
        val product = rcPackage.product
        val localizedPrice = product.price.localized(locale, showZeroDecimalPlacePrices)
        return product.period?.let {
            val formattedPeriod = it.localizedUnitPeriod(locale)
            "$localizedPrice/$formattedPeriod"
        } ?: localizedPrice
    }

    fun localizedPriceAndPerMonth(
        rcPackage: Package,
        locale: Locale,
        showZeroDecimalPlacePrices: Boolean,
    ): String {
        if (!rcPackage.isSubscription || rcPackage.isMonthly) {
            return localizedPricePerPeriod(rcPackage, locale, showZeroDecimalPlacePrices)
        }
        val unit = Period(1, Period.Unit.MONTH, "P1M").localizedAbbreviatedPeriod(locale)
        val pricePerPeriod = localizedPricePerPeriod(rcPackage, locale, showZeroDecimalPlacePrices)
        val pricePerMonth = localizedPricePerMonth(rcPackage, locale, showZeroDecimalPlacePrices)
        return "$pricePerPeriod ($pricePerMonth/$unit)"
    }

    fun localizedPriceAndPerMonthFull(
        rcPackage: Package,
        locale: Locale,
        showZeroDecimalPlacePrices: Boolean,
    ): String {
        if (!rcPackage.isSubscription || rcPackage.isMonthly) {
            return localizedPricePerPeriodFull(rcPackage, locale, showZeroDecimalPlacePrices)
        }
        val unit = Period(1, Period.Unit.MONTH, "P1M").localizedUnitPeriod(locale)
        val pricePerPeriod = localizedPricePerPeriodFull(rcPackage, locale, showZeroDecimalPlacePrices)
        val pricePerMonth = localizedPricePerMonth(rcPackage, locale, showZeroDecimalPlacePrices)
        return "$pricePerPeriod ($pricePerMonth/$unit)"
    }

    @SuppressWarnings("MagicNumber")
    fun localizedRelativeDiscount(discountRelativeToMostExpensivePerMonth: Double?): String? {
        return resourceProvider.localizedDiscount(discountRelativeToMostExpensivePerMonth)
    }

    private fun getFirstIntroOfferToApply(rcPackage: Package): PricingPhase? {
        val option = rcPackage.product.defaultOption
        return option?.freePhase ?: option?.introPhase
    }

    private fun getSecondIntroOfferToApply(rcPackage: Package): PricingPhase? {
        val option = rcPackage.product.defaultOption
        if (option?.freePhase != null) {
            return option.introPhase
        }
        return null
    }
}

internal fun TemplateConfiguration.PackageInfo.localizedDiscount(
    resourceProvider: ResourceProvider,
): String? {
    return resourceProvider.localizedDiscount(discountRelativeToMostExpensivePerMonth)
}

@SuppressWarnings("MagicNumber")
private fun ResourceProvider.localizedDiscount(
    discountRelativeToMostExpensivePerMonth: Double?,
): String? {
    return (discountRelativeToMostExpensivePerMonth?.times(100.0))?.roundToInt()?.let {
        getString(R.string.package_discount, it)
    }
}

/**
 * @return an equivalent [Period] using [Period.Unit.MONTH] whenever possible.
 */
@SuppressWarnings("MagicNumber")
private fun Period.normalizedMonths(): Period {
    return if (unit == Period.Unit.YEAR) {
        val months = value * 12
        return Period(months, Period.Unit.MONTH, "P${months}M")
    } else {
        this
    }
}

// Price extensions

@SuppressWarnings("MagicNumber")
internal fun Price.endsIn00Cents(): Boolean {
    // Truncate to cents like getFormatted does, so a price shown as 6.99 is never rounded up to 7.
    val cents = amountMicros / 10_000
    return cents % 100 == 0L
}

/**
 * Returns price formatted for the given locale using the price's currency code.
 * Uses BigDecimal arithmetic to avoid floating-point precision issues.
 */
internal fun Price.getFormatted(
    locale: Locale = Locale.getDefault(),
    storefrontCurrency: StorefrontCurrency? = null,
): String {
    val currency = Currency.getInstance(currencyCode)
    val fractionDigits = currency.defaultFractionDigits.coerceAtLeast(0)
    val numberFormat = currencyFormat(locale, currency, storefrontCurrency).apply {
        maximumFractionDigits = fractionDigits
        minimumFractionDigits = fractionDigits
    }
    val amount = BigDecimal.valueOf(amountMicros)
        .divide(BigDecimal.valueOf(MICRO_MULTIPLIER.toLong()), fractionDigits, RoundingMode.DOWN)
    return numberFormat.formatPrice(amount, storefrontCurrency)
}

/**
 * Returns price, rounded with the cents component truncated, formatted for the given locale.
 * For example $3.
 */
internal fun Price.getTruncatedFormatted(
    locale: Locale = Locale.getDefault(),
    storefrontCurrency: StorefrontCurrency? = null,
): String {
    val numberFormat = currencyFormat(locale, Currency.getInstance(currencyCode), storefrontCurrency).apply {
        maximumFractionDigits = 0
    }
    val amount = amountMicros / MICRO_MULTIPLIER
    return numberFormat.formatPrice(amount, storefrontCurrency)
}

private fun NumberFormat.formatPrice(amount: Number, storefrontCurrency: StorefrontCurrency?): String {
    if (storefrontCurrency == null) return format(amount)

    // Older Android versions don't report the currency's FieldPosition when formatting a BigDecimal.
    val iterator = formatToCharacterIterator(amount)
    val beginIndex = iterator.beginIndex
    val formatted = StringBuilder(iterator.endIndex - beginIndex)
    val currencyField = NumberFormat.Field.CURRENCY
    var currencyStart = -1
    var currencyEnd = -1
    for (index in beginIndex until iterator.endIndex) {
        formatted.append(iterator.setIndex(index))
        if (currencyStart < 0 && iterator.getAttribute(currencyField) != null) {
            currencyStart = index - beginIndex
            currencyEnd = iterator.getRunLimit(currencyField) - beginIndex
        }
    }

    when {
        currencyStart > 0 &&
            Character.isDigit(formatted.codePointBefore(currencyStart)) &&
            Character.isLetter(formatted.codePointAt(currencyStart)) -> formatted.insert(currencyStart, '\u00a0')
        currencyEnd in 1 until formatted.length &&
            Character.isLetter(formatted.codePointBefore(currencyEnd)) &&
            Character.isDigit(formatted.codePointAt(currencyEnd)) -> formatted.insert(currencyEnd, '\u00a0')
    }
    return formatted.toString()
}

private fun currencyFormat(
    locale: Locale,
    currency: Currency,
    storefrontCurrency: StorefrontCurrency?,
): NumberFormat = NumberFormat.getCurrencyInstance(locale).apply {
    this.currency = currency
    if (this is DecimalFormat && storefrontCurrency != null) {
        val symbols = decimalFormatSymbols
        val symbol = storefrontCurrency.symbolFor(currency, symbols.currencySymbol)
        if (symbol != symbols.currencySymbol) {
            symbols.currencySymbol = symbol
            decimalFormatSymbols = symbols
        }
    }
}
