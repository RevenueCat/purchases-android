package com.revenuecat.purchases.ui.revenuecatui.data.processed

import androidx.compose.ui.unit.LayoutDirection
import com.revenuecat.purchases.Package
import com.revenuecat.purchases.UiConfig
import com.revenuecat.purchases.models.SubscriptionOption
import com.revenuecat.purchases.paywalls.components.CountdownComponent
import com.revenuecat.purchases.paywalls.components.common.VariableLocalizationKey
import com.revenuecat.purchases.ui.revenuecatui.CustomVariableValue
import com.revenuecat.purchases.ui.revenuecatui.components.countdown.CountdownTime
import com.revenuecat.purchases.ui.revenuecatui.data.processed.VariableProcessor.PackageContext
import com.revenuecat.purchases.ui.revenuecatui.helpers.Logger
import java.util.Currency
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

@Suppress("TooManyFunctions", "LargeClass")
internal object VariableProcessorV2 {

    internal enum class Variable(@get:JvmSynthetic val identifier: String) {

        PRODUCT_CURRENCY_CODE("product.currency_code"),
        PRODUCT_CURRENCY_SYMBOL("product.currency_symbol"),
        PRODUCT_PERIODLY("product.periodly"),
        PRODUCT_PRICE("product.price"),
        PRODUCT_PRICE_PER_PERIOD("product.price_per_period"),
        PRODUCT_PRICE_PER_PERIOD_ABBREVIATED("product.price_per_period_abbreviated"),
        PRODUCT_PRICE_PER_DAY("product.price_per_day"),
        PRODUCT_PRICE_PER_WEEK("product.price_per_week"),
        PRODUCT_PRICE_PER_MONTH("product.price_per_month"),
        PRODUCT_PRICE_PER_YEAR("product.price_per_year"),
        PRODUCT_PERIOD("product.period"),
        PRODUCT_PERIOD_ABBREVIATED("product.period_abbreviated"),
        PRODUCT_PERIOD_IN_DAYS("product.period_in_days"),
        PRODUCT_PERIOD_IN_WEEKS("product.period_in_weeks"),
        PRODUCT_PERIOD_IN_MONTHS("product.period_in_months"),
        PRODUCT_PERIOD_IN_YEARS("product.period_in_years"),
        PRODUCT_PERIOD_WITH_UNIT("product.period_with_unit"),
        PRODUCT_OFFER_PRICE("product.offer_price"),
        PRODUCT_OFFER_PRICE_PER_DAY("product.offer_price_per_day"),
        PRODUCT_OFFER_PRICE_PER_WEEK("product.offer_price_per_week"),
        PRODUCT_OFFER_PRICE_PER_MONTH("product.offer_price_per_month"),
        PRODUCT_OFFER_PRICE_PER_YEAR("product.offer_price_per_year"),
        PRODUCT_OFFER_PRICE_WITH_ZERO("product.offer_price_with_zero"),
        PRODUCT_OFFER_PRICE_WITH_ZERO_PER_DAY("product.offer_price_with_zero_per_day"),
        PRODUCT_OFFER_PRICE_WITH_ZERO_PER_WEEK("product.offer_price_with_zero_per_week"),
        PRODUCT_OFFER_PRICE_WITH_ZERO_PER_MONTH("product.offer_price_with_zero_per_month"),
        PRODUCT_OFFER_PRICE_WITH_ZERO_PER_YEAR("product.offer_price_with_zero_per_year"),
        PRODUCT_OFFER_PERIOD("product.offer_period"),
        PRODUCT_OFFER_PERIOD_ABBREVIATED("product.offer_period_abbreviated"),
        PRODUCT_OFFER_PERIOD_IN_DAYS("product.offer_period_in_days"),
        PRODUCT_OFFER_PERIOD_IN_WEEKS("product.offer_period_in_weeks"),
        PRODUCT_OFFER_PERIOD_IN_MONTHS("product.offer_period_in_months"),
        PRODUCT_OFFER_PERIOD_IN_YEARS("product.offer_period_in_years"),
        PRODUCT_OFFER_PERIOD_WITH_UNIT("product.offer_period_with_unit"),
        PRODUCT_OFFER_END_DATE("product.offer_end_date"),
        PRODUCT_SECONDARY_OFFER_PRICE("product.secondary_offer_price"),
        PRODUCT_SECONDARY_OFFER_PERIOD("product.secondary_offer_period"),
        PRODUCT_SECONDARY_OFFER_PERIOD_ABBREVIATED("product.secondary_offer_period_abbreviated"),
        PRODUCT_RELATIVE_DISCOUNT("product.relative_discount"),
        PRODUCT_ABSOLUTE_DISCOUNT("product.absolute_discount"),
        PRODUCT_OFFER_RELATIVE_DISCOUNT("product.offer_relative_discount"),
        PRODUCT_OFFER_ABSOLUTE_DISCOUNT("product.offer_absolute_discount"),
        PRODUCT_RELATIVE_DISCOUNT_WITH_OFFER("product.relative_discount_with_offer"),
        PRODUCT_ABSOLUTE_DISCOUNT_WITH_OFFER("product.absolute_discount_with_offer"),
        PRODUCT_RELATIVE_DISCOUNT_WITH_OFFER_FULL_PERIOD("product.relative_discount_with_offer_full_period"),
        PRODUCT_ABSOLUTE_DISCOUNT_WITH_OFFER_FULL_PERIOD("product.absolute_discount_with_offer_full_period"),
        PRODUCT_STORE_PRODUCT_NAME("product.store_product_name"),

        COUNT_DAYS_WITH_ZERO("count_days_with_zero"),
        COUNT_DAYS_WITHOUT_ZERO("count_days_without_zero"),
        COUNT_HOURS_WITH_ZERO("count_hours_with_zero"),
        COUNT_HOURS_WITHOUT_ZERO("count_hours_without_zero"),
        COUNT_MINUTES_WITH_ZERO("count_minutes_with_zero"),
        COUNT_MINUTES_WITHOUT_ZERO("count_minutes_without_zero"),
        COUNT_SECONDS_WITH_ZERO("count_seconds_with_zero"),
        COUNT_SECONDS_WITHOUT_ZERO("count_seconds_without_zero"),
        ;

        companion object {
            private val valuesByIdentifier by lazy {
                Variable.values().associateBy { it.identifier }
            }

            fun valueOfIdentifier(identifier: String): Variable? {
                return valuesByIdentifier[identifier]
            }
        }
    }

    internal enum class Function(@get:JvmSynthetic val identifier: String) {
        LOWERCASE("lowercase"),
        UPPERCASE("uppercase"),
        CAPITALIZE("capitalize"),
        ;

        companion object {
            private val valuesByIdentifier by lazy {
                Function.values().associateBy { it.identifier }
            }

            fun valueOfIdentifier(identifier: String): Function? {
                return valuesByIdentifier[identifier]
            }
        }
    }

    private const val PERCENT_SCALE = 100f

    private val regex = "\\{\\{\\s*(.*?)\\s*\\}\\}".toRegex()

    /**
     * Prefixes that identify custom variables in paywall text.
     * Supports both `{{ custom.key }}` and `{{ $custom.key }}` syntax.
     */
    private val customVariablePrefixes = listOf("custom.", "\$custom.")

    @Suppress("LongParameterList")
    fun processVariables(
        template: String,
        localizedVariableKeys: Map<VariableLocalizationKey, String> = emptyMap(),
        variableConfig: UiConfig.VariableConfig,
        variableDataProvider: VariableDataProvider? = null,
        packageContext: PackageContext? = null,
        rcPackage: Package? = null,
        subscriptionOption: SubscriptionOption? = null,
        currencyLocale: Locale = Locale.getDefault(),
        dateLocale: Locale,
        date: Date = Date(),
        countdownTime: CountdownTime? = null,
        countFrom: CountdownComponent.CountFrom = CountdownComponent.CountFrom.DAYS,
        customVariables: Map<String, CustomVariableValue> = emptyMap(),
        defaultCustomVariables: Map<String, CustomVariableValue> = emptyMap(),
        spoken: Boolean = false,
        paywallLayoutDirection: LayoutDirection = LayoutDirection.Ltr,
    ): String {
        val currencyLabels = StorefrontCurrencyLabels(rcPackage?.product?.price, paywallLayoutDirection)
        val rendered = template.replaceVariablesWithValues { variable, functions ->
            getVariableValue(
                variableIdentifier = variable,
                functionIdentifiers = functions,
                localizedVariableKeys = localizedVariableKeys,
                variableConfig = variableConfig,
                variableDataProvider = variableDataProvider,
                packageContext = packageContext,
                rcPackage = rcPackage,
                subscriptionOption = subscriptionOption,
                currencyLocale = currencyLocale,
                currencyLabels = currencyLabels,
                dateLocale = dateLocale,
                date = date,
                countdownTime = countdownTime,
                countFrom = countFrom,
                customVariables = customVariables,
                defaultCustomVariables = defaultCustomVariables,
                spoken = spoken,
            )
        }
        return if (spoken) expandPeriodAbbreviations(rendered, localizedVariableKeys) else rendered
    }

    /**
     * Both sides come from the paywall's localizations, so expansion stays in its language. Long forms are
     * included because `product.period_abbreviated` is spoken as the long form, and copy often types "/month".
     */
    private val spokenPeriodKeys = listOf(
        VariableLocalizationKey.DAY_SHORT to VariableLocalizationKey.DAILY,
        VariableLocalizationKey.WEEK_SHORT to VariableLocalizationKey.WEEKLY,
        VariableLocalizationKey.MONTH_SHORT to VariableLocalizationKey.MONTHLY,
        VariableLocalizationKey.YEAR_SHORT to VariableLocalizationKey.YEARLY,
        VariableLocalizationKey.ANNUAL_SHORT to VariableLocalizationKey.ANNUALLY,
        VariableLocalizationKey.DAY to VariableLocalizationKey.DAILY,
        VariableLocalizationKey.WEEK to VariableLocalizationKey.WEEKLY,
        VariableLocalizationKey.MONTH to VariableLocalizationKey.MONTHLY,
        VariableLocalizationKey.YEAR to VariableLocalizationKey.YEARLY,
        VariableLocalizationKey.ANNUAL to VariableLocalizationKey.ANNUALLY,
    )

    private val urlRegex = "[A-Za-z][A-Za-z0-9+.-]*://[^\\s)]+".toRegex()

    /**
     * Rewrites "$5.83/mo" as "$5.83 monthly". Paywall copy types the separator literally
     * ("{{ product.price_per_month }}/mo"), which no variable substitution reaches.
     */
    fun expandPeriodAbbreviations(
        text: String,
        localizedVariableKeys: Map<VariableLocalizationKey, String>,
    ): String {
        val replacements = spokenReplacements(localizedVariableKeys)

        // A URL path segment can read exactly like an abbreviation ("day" is `day_short` in English),
        // and rewriting one breaks the link.
        return text.transformOutsideUrls { segment ->
            replacements.fold(segment) { partial, (regex, spokenWord) -> partial.replace(regex) { spokenWord } }
        }
    }

    // Every text in a paywall shares the same localizations, so the compiled regexes are reused across texts
    // and across re-processing on package selection instead of being rebuilt on each call.
    @Volatile
    private var cachedSpokenReplacements: Pair<List<Pair<String, String>>, List<Pair<Regex, String>>>? = null

    private fun spokenReplacements(
        localizedVariableKeys: Map<VariableLocalizationKey, String>,
    ): List<Pair<Regex, String>> {
        val pairs = spokenPeriodKeys
            .mapNotNull { (writtenKey, spokenKey) ->
                val written = localizedVariableKeys[writtenKey]?.takeIf { it.isNotEmpty() }
                val spokenWord = localizedVariableKeys[spokenKey]?.takeIf { it.isNotEmpty() }
                if (written != null && spokenWord != null) written to spokenWord else null
            }
            // Longest first, so "/month" is taken by the long form and not left to "mo".
            .sortedByDescending { (written, _) -> written.length }

        cachedSpokenReplacements?.let { (cachedPairs, replacements) ->
            if (cachedPairs == pairs) return replacements
        }

        val replacements = pairs.map { (written, spokenWord) ->
            // Trailing guard so "/mo" does not match inside a spelled-out "/month".
            Regex("/\\s*${Regex.escape(written)}(?!\\p{L})", RegexOption.IGNORE_CASE) to " $spokenWord"
        }
        cachedSpokenReplacements = pairs to replacements
        return replacements
    }

    private fun String.transformOutsideUrls(transform: (String) -> String): String = buildString {
        var consumed = 0
        urlRegex.findAll(this@transformOutsideUrls).forEach { match ->
            append(transform(this@transformOutsideUrls.substring(consumed, match.range.first)))
            append(match.value)
            consumed = match.range.last + 1
        }
        append(transform(this@transformOutsideUrls.substring(consumed)))
    }

    private fun String.replaceVariablesWithValues(
        getValue: (variable: String, functions: List<String>) -> String,
    ): String = buildString {
        val template = this@replaceVariablesWithValues
        var lastIndex = 0

        regex.findAll(template).forEach { match ->
            // Append everything between the previous match and this match.
            append(template, lastIndex, match.range.first)

            val (variableString) = match.destructured
            val parts = variableString.split("|").map { it.trim() }

            val variable = parts[0]
            val functions = if (parts.size > 1) parts.drop(1) else emptyList()

            // Append the value of this variable.
            append(getValue(variable, functions))

            lastIndex = match.range.last + 1
        }

        // Append the remainder of the template.
        append(template, lastIndex, template.length)
    }

    @Suppress("LongParameterList")
    private fun getVariableValue(
        variableIdentifier: String,
        functionIdentifiers: List<String>,
        localizedVariableKeys: Map<VariableLocalizationKey, String>,
        variableConfig: UiConfig.VariableConfig,
        variableDataProvider: VariableDataProvider?,
        packageContext: PackageContext?,
        rcPackage: Package?,
        subscriptionOption: SubscriptionOption?,
        currencyLocale: Locale,
        currencyLabels: StorefrontCurrencyLabels,
        dateLocale: Locale,
        date: Date,
        countdownTime: CountdownTime?,
        countFrom: CountdownComponent.CountFrom,
        customVariables: Map<String, CustomVariableValue>,
        defaultCustomVariables: Map<String, CustomVariableValue>,
        spoken: Boolean,
    ): String {
        val functions = functionIdentifiers.mapNotNull { findFunction(it, variableConfig.functionCompatibilityMap) }

        // Check if this is a custom variable
        val customVariableKey = extractCustomVariableKey(variableIdentifier)
        if (customVariableKey != null) {
            return resolveCustomVariable(
                key = customVariableKey,
                customVariables = customVariables,
                defaultCustomVariables = defaultCustomVariables,
                functions = functions,
                currencyLocale = currencyLocale,
            )
        }

        val variable = findVariable(variableIdentifier, variableConfig.variableCompatibilityMap)
        return if (variable == null) {
            ""
        } else {
            val valueOf: (Variable) -> String? = {
                it.getValue(
                    localizedVariableKeys = localizedVariableKeys,
                    variableDataProvider = variableDataProvider,
                    packageContext = packageContext,
                    rcPackage = rcPackage,
                    subscriptionOption = subscriptionOption,
                    currencyLocale = currencyLocale,
                    currencyLabels = currencyLabels,
                    dateLocale = dateLocale,
                    date = date,
                    countdownTime = countdownTime,
                    countFrom = countFrom,
                )
            }
            val value = if (spoken) variable.getSpokenValue(rcPackage, valueOf) else valueOf(variable)
            val result = value?.let { processedVariable ->
                functions.fold(processedVariable) { accumulator, function ->
                    accumulator.processFunction(function, currencyLocale)
                }
            }

            if (result != null) {
                result
            } else {
                if (rcPackage != null) {
                    Logger.failedToGetValue(variableIdentifier, rcPackage)
                }
                ""
            }
        }
    }

    /**
     * Extracts the custom variable key from a variable identifier.
     * Returns null if the identifier is not a custom variable.
     *
     * Examples:
     * - "custom.name" -> "name"
     * - "$custom.name" -> "name"
     * - "product.price" -> null
     */
    @Suppress("ReturnCount")
    private fun extractCustomVariableKey(variableIdentifier: String): String? {
        for (prefix in customVariablePrefixes) {
            if (variableIdentifier.startsWith(prefix)) {
                val key = variableIdentifier.removePrefix(prefix)
                if (key.isEmpty()) {
                    Logger.w(
                        "Custom variable '$variableIdentifier' appears to be malformed. " +
                            "Expected format: 'custom.<variable_name>' or '\$custom.<variable_name>'.",
                    )
                    return null
                }
                return key
            }
        }

        // Check for potential malformed custom variables
        checkForMalformedCustomVariable(variableIdentifier)

        return null
    }

    /**
     * Logs a warning if a variable identifier looks like it might be intended as a custom variable
     * but is malformed.
     */
    private fun checkForMalformedCustomVariable(variableIdentifier: String) {
        val malformedPrefixes = listOf("custom", "\$custom")
        for (prefix in malformedPrefixes) {
            if (variableIdentifier == prefix || variableIdentifier.startsWith("$prefix ")) {
                Logger.w(
                    "Variable '$variableIdentifier' looks like it might be intended as a custom variable. " +
                        "Use 'custom.<variable_name>' or '\$custom.<variable_name>' syntax instead.",
                )
                return
            }
        }
    }

    /**
     * Resolves a custom variable value using the following priority:
     * 1. SDK-provided value (from customVariables)
     * 2. Dashboard default value (from defaultCustomVariables)
     * 3. Empty string with a warning log
     *
     * Values are converted to their String representation during processing.
     */
    private fun resolveCustomVariable(
        key: String,
        customVariables: Map<String, CustomVariableValue>,
        defaultCustomVariables: Map<String, CustomVariableValue>,
        functions: List<Function>,
        currencyLocale: Locale,
    ): String {
        val value = customVariables[key]
            ?: defaultCustomVariables[key]
            ?: run {
                Logger.w(
                    "Custom variable '$key' was not provided and has no default value. Defaulting to empty string.",
                )
                return ""
            }

        return functions.fold(value.stringValue) { accumulator, function ->
            accumulator.processFunction(function, currencyLocale)
        }
    }

    private fun findVariable(
        variableIdentifier: String,
        variableCompatibilityMap: Map<String, String>,
    ): Variable? {
        val original = Variable.valueOfIdentifier(variableIdentifier)
        return if (original != null) {
            original
        } else {
            val compatVariableIdentifier = variableCompatibilityMap[variableIdentifier]
            if (compatVariableIdentifier != null) {
                findVariable(compatVariableIdentifier, variableCompatibilityMap)
                    ?.also {
                        Logger.usingFallbackVariable(original = variableIdentifier, fallback = compatVariableIdentifier)
                    }
            } else {
                Logger.unsupportedVariableWithoutFallback(variableIdentifier)
                null
            }
        }
    }

    private fun findFunction(functionIdentifier: String, functionCompatibilityMap: Map<String, String>): Function? {
        val original = Function.valueOfIdentifier(functionIdentifier)
        return if (original != null) {
            original
        } else {
            val compatFunctionIdentifier = functionCompatibilityMap[functionIdentifier]
            if (compatFunctionIdentifier != null) {
                findFunction(compatFunctionIdentifier, functionCompatibilityMap)
                    ?.also {
                        Logger.usingFallbackFunction(original = functionIdentifier, fallback = compatFunctionIdentifier)
                    }
            } else {
                Logger.unsupportedFunctionWithoutFallback(functionIdentifier)
                null
            }
        }
    }

    private fun Logger.failedToGetValue(variableIdentifier: String, rcPackage: Package): Unit = w(
        "Could not process value for variable '$variableIdentifier' for " +
            "package '${rcPackage.identifier}'. Please check that the product for that package " +
            "matches the requirements for that variable. Defaulting to empty string.",
    )

    private fun Logger.usingFallbackVariable(original: String, fallback: String): Unit = w(
        "Paywall variable '$original' is not supported. Using backwards compatible " +
            "'$fallback' instead.",
    )

    private fun Logger.unsupportedVariableWithoutFallback(variableIdentifier: String): Unit = e(
        "Paywall variable '$variableIdentifier' is not supported and no backwards compatible " +
            "replacement found.",
    )

    private fun Logger.usingFallbackFunction(original: String, fallback: String): Unit = w(
        "Paywall function '$original' is not supported. Using backward compatible " +
            "'$fallback' instead.",
    )

    private fun Logger.unsupportedFunctionWithoutFallback(functionIdentifier: String): Unit =
        e(
            "Paywall function '$functionIdentifier' is not supported and no backwards compatible " +
                "replacement found.",
        )

    /**
     * Spoken counterparts of the abbreviated variables: "$1.24 monthly" rather than "$1.24/mo", and "month" rather
     * than "mo".
     */
    private fun Variable.getSpokenValue(rcPackage: Package?, valueOf: (Variable) -> String?): String? = when (this) {
        Variable.PRODUCT_PRICE_PER_PERIOD,
        Variable.PRODUCT_PRICE_PER_PERIOD_ABBREVIATED,
        -> valueOf(Variable.PRODUCT_PRICE)?.let { price ->
            val periodly = valueOf(Variable.PRODUCT_PERIODLY)
            if (rcPackage?.hasNoBillingPeriod != false || periodly.isNullOrEmpty()) price else "$price $periodly"
        }
        Variable.PRODUCT_PERIOD_ABBREVIATED -> valueOf(Variable.PRODUCT_PERIOD)
        Variable.PRODUCT_OFFER_PERIOD_ABBREVIATED -> valueOf(Variable.PRODUCT_OFFER_PERIOD)
        Variable.PRODUCT_SECONDARY_OFFER_PERIOD_ABBREVIATED -> valueOf(Variable.PRODUCT_SECONDARY_OFFER_PERIOD)
        else -> valueOf(this)
    }

    @Suppress("LongMethod", "CyclomaticComplexMethod", "LongParameterList", "NestedBlockDepth")
    private fun Variable.getValue(
        localizedVariableKeys: Map<VariableLocalizationKey, String>,
        variableDataProvider: VariableDataProvider?,
        packageContext: PackageContext?,
        rcPackage: Package?,
        subscriptionOption: SubscriptionOption?,
        currencyLocale: Locale,
        currencyLabels: StorefrontCurrencyLabels,
        dateLocale: Locale,
        date: Date,
        countdownTime: CountdownTime?,
        countFrom: CountdownComponent.CountFrom,
    ): String? = when (this) {
        Variable.PRODUCT_CURRENCY_CODE -> rcPackage?.product?.price?.currencyCode
        Variable.PRODUCT_CURRENCY_SYMBOL -> rcPackage?.let {
            val currency = Currency.getInstance(it.product.price.currencyCode)
            val symbol = currency.getSymbol(currencyLocale)
            currencyLabels.base?.symbolFor(currency, symbol) ?: symbol
        }

        Variable.PRODUCT_PERIODLY -> rcPackage?.productPeriodly(localizedVariableKeys, currencyLocale)

        Variable.PRODUCT_PRICE -> rcPackage?.let { pkg ->
            variableDataProvider?.localizedPrice(
                rcPackage = pkg,
                locale = currencyLocale,
                showZeroDecimalPlacePrices = packageContext?.showZeroDecimalPlacePrices ?: false,
                storefrontCurrency = currencyLabels.base,
            )
        }

        Variable.PRODUCT_PRICE_PER_PERIOD -> rcPackage?.let { pkg ->
            variableDataProvider?.localizedPrice(
                rcPackage = pkg,
                locale = currencyLocale,
                showZeroDecimalPlacePrices = packageContext?.showZeroDecimalPlacePrices ?: false,
                storefrontCurrency = currencyLabels.base,
            )?.let { price ->
                val period = pkg.productPeriod(localizedVariableKeys, currencyLocale)
                when {
                    pkg.hasNoBillingPeriod -> price
                    period != null -> "$price/$period"
                    else -> null
                }
            }
        }

        Variable.PRODUCT_PRICE_PER_PERIOD_ABBREVIATED -> rcPackage?.let { pkg ->
            variableDataProvider?.localizedPrice(
                rcPackage = pkg,
                locale = currencyLocale,
                showZeroDecimalPlacePrices = packageContext?.showZeroDecimalPlacePrices ?: false,
                storefrontCurrency = currencyLabels.base,
            )?.let { price ->
                val period = pkg.productPeriodAbbreviated(localizedVariableKeys, currencyLocale)
                when {
                    pkg.hasNoBillingPeriod -> price
                    period != null -> "$price/$period"
                    else -> null
                }
            }
        }

        Variable.PRODUCT_PRICE_PER_DAY -> rcPackage?.let { pkg ->
            val showZero = packageContext?.showZeroDecimalPlacePrices ?: false
            when {
                pkg.hasNoBillingPeriod ->
                    variableDataProvider?.localizedPrice(pkg, currencyLocale, showZero, currencyLabels.base)
                else -> variableDataProvider?.localizedPricePerDay(
                    pkg,
                    currencyLocale,
                    showZero,
                    currencyLabels.base,
                )
            }
        }

        Variable.PRODUCT_PRICE_PER_WEEK -> rcPackage?.let { pkg ->
            val showZero = packageContext?.showZeroDecimalPlacePrices ?: false
            when {
                pkg.hasNoBillingPeriod ->
                    variableDataProvider?.localizedPrice(pkg, currencyLocale, showZero, currencyLabels.base)
                else -> variableDataProvider?.localizedPricePerWeek(
                    pkg,
                    currencyLocale,
                    showZero,
                    currencyLabels.base,
                )
            }
        }

        Variable.PRODUCT_PRICE_PER_MONTH -> rcPackage?.let { pkg ->
            val showZero = packageContext?.showZeroDecimalPlacePrices ?: false
            when {
                pkg.hasNoBillingPeriod ->
                    variableDataProvider?.localizedPrice(pkg, currencyLocale, showZero, currencyLabels.base)
                else -> variableDataProvider?.localizedPricePerMonth(
                    pkg,
                    currencyLocale,
                    showZero,
                    currencyLabels.base,
                )
            }
        }

        Variable.PRODUCT_PRICE_PER_YEAR -> rcPackage?.let { pkg ->
            val showZero = packageContext?.showZeroDecimalPlacePrices ?: false
            when {
                pkg.hasNoBillingPeriod ->
                    variableDataProvider?.localizedPrice(pkg, currencyLocale, showZero, currencyLabels.base)
                else -> variableDataProvider?.localizedPricePerYear(
                    pkg,
                    currencyLocale,
                    showZero,
                    currencyLabels.base,
                )
            }
        }

        Variable.PRODUCT_PERIOD -> rcPackage?.productPeriod(localizedVariableKeys, currencyLocale)
        Variable.PRODUCT_PERIOD_ABBREVIATED -> rcPackage?.productPeriodAbbreviated(
            localizedVariableKeys,
            currencyLocale,
        )
        Variable.PRODUCT_PERIOD_IN_DAYS -> rcPackage?.product?.period?.roundedValueInDays(currencyLocale)
        Variable.PRODUCT_PERIOD_IN_WEEKS -> rcPackage?.product?.period?.roundedValueInWeeks(currencyLocale)
        Variable.PRODUCT_PERIOD_IN_MONTHS -> rcPackage?.product?.period?.roundedValueInMonths(currencyLocale)
        Variable.PRODUCT_PERIOD_IN_YEARS -> rcPackage?.product?.period?.roundedValueInYears(currencyLocale)
        Variable.PRODUCT_PERIOD_WITH_UNIT -> rcPackage?.productPeriodWithUnit(localizedVariableKeys, currencyLocale)
        Variable.PRODUCT_OFFER_PRICE ->
            resolveOfferPrice(
                discountPhase = primaryDiscountPhase(subscriptionOption, rcPackage),
                locale = currencyLocale,
                localizedVariableKeys = localizedVariableKeys,
                freeTrialRendering = FreeTrialRendering.WORD,
                currencyLabels = currencyLabels,
            ) {
                rcPackage?.let { pkg ->
                    val showZero = packageContext?.showZeroDecimalPlacePrices ?: false
                    variableDataProvider?.localizedPrice(pkg, currencyLocale, showZero, currencyLabels.base)
                }
            }

        Variable.PRODUCT_OFFER_PRICE_PER_DAY ->
            primaryDiscountPhase(subscriptionOption, rcPackage)
                ?.productOfferPricePerDay(
                    currencyLocale,
                    localizedVariableKeys,
                    FreeTrialRendering.WORD,
                    currencyLabels,
                )
                ?: rcPackage?.let { pkg ->
                    val showZero = packageContext?.showZeroDecimalPlacePrices ?: false
                    variableDataProvider?.localizedPricePerDay(pkg, currencyLocale, showZero, currencyLabels.base)
                }

        Variable.PRODUCT_OFFER_PRICE_PER_WEEK ->
            primaryDiscountPhase(subscriptionOption, rcPackage)
                ?.productOfferPricePerWeek(
                    currencyLocale,
                    localizedVariableKeys,
                    FreeTrialRendering.WORD,
                    currencyLabels,
                )
                ?: rcPackage?.let { pkg ->
                    val showZero = packageContext?.showZeroDecimalPlacePrices ?: false
                    variableDataProvider?.localizedPricePerWeek(pkg, currencyLocale, showZero, currencyLabels.base)
                }

        Variable.PRODUCT_OFFER_PRICE_PER_MONTH ->
            primaryDiscountPhase(subscriptionOption, rcPackage)
                ?.productOfferPricePerMonth(
                    currencyLocale,
                    localizedVariableKeys,
                    FreeTrialRendering.WORD,
                    currencyLabels,
                )
                ?: rcPackage?.let { pkg ->
                    val showZero = packageContext?.showZeroDecimalPlacePrices ?: false
                    variableDataProvider?.localizedPricePerMonth(pkg, currencyLocale, showZero, currencyLabels.base)
                }

        Variable.PRODUCT_OFFER_PRICE_PER_YEAR ->
            primaryDiscountPhase(subscriptionOption, rcPackage)
                ?.productOfferPricePerYear(
                    currencyLocale,
                    localizedVariableKeys,
                    FreeTrialRendering.WORD,
                    currencyLabels,
                )
                ?: rcPackage?.let { pkg ->
                    val showZero = packageContext?.showZeroDecimalPlacePrices ?: false
                    variableDataProvider?.localizedPricePerYear(pkg, currencyLocale, showZero, currencyLabels.base)
                }

        Variable.PRODUCT_OFFER_PRICE_WITH_ZERO ->
            resolveOfferPrice(
                discountPhase = primaryDiscountPhase(subscriptionOption, rcPackage),
                locale = currencyLocale,
                localizedVariableKeys = localizedVariableKeys,
                freeTrialRendering = FreeTrialRendering.AMOUNT,
                currencyLabels = currencyLabels,
            ) {
                rcPackage?.let { pkg ->
                    val showZero = packageContext?.showZeroDecimalPlacePrices ?: false
                    variableDataProvider?.localizedPrice(pkg, currencyLocale, showZero, currencyLabels.base)
                }
            }

        Variable.PRODUCT_OFFER_PRICE_WITH_ZERO_PER_DAY ->
            primaryDiscountPhase(subscriptionOption, rcPackage)
                ?.productOfferPricePerDay(
                    currencyLocale,
                    localizedVariableKeys,
                    FreeTrialRendering.AMOUNT,
                    currencyLabels,
                )
                ?: rcPackage?.let { pkg ->
                    val showZero = packageContext?.showZeroDecimalPlacePrices ?: false
                    variableDataProvider?.localizedPricePerDay(pkg, currencyLocale, showZero, currencyLabels.base)
                }

        Variable.PRODUCT_OFFER_PRICE_WITH_ZERO_PER_WEEK ->
            primaryDiscountPhase(subscriptionOption, rcPackage)
                ?.productOfferPricePerWeek(
                    currencyLocale,
                    localizedVariableKeys,
                    FreeTrialRendering.AMOUNT,
                    currencyLabels,
                )
                ?: rcPackage?.let { pkg ->
                    val showZero = packageContext?.showZeroDecimalPlacePrices ?: false
                    variableDataProvider?.localizedPricePerWeek(pkg, currencyLocale, showZero, currencyLabels.base)
                }

        Variable.PRODUCT_OFFER_PRICE_WITH_ZERO_PER_MONTH ->
            primaryDiscountPhase(subscriptionOption, rcPackage)
                ?.productOfferPricePerMonth(
                    currencyLocale,
                    localizedVariableKeys,
                    FreeTrialRendering.AMOUNT,
                    currencyLabels,
                )
                ?: rcPackage?.let { pkg ->
                    val showZero = packageContext?.showZeroDecimalPlacePrices ?: false
                    variableDataProvider?.localizedPricePerMonth(pkg, currencyLocale, showZero, currencyLabels.base)
                }

        Variable.PRODUCT_OFFER_PRICE_WITH_ZERO_PER_YEAR ->
            primaryDiscountPhase(subscriptionOption, rcPackage)
                ?.productOfferPricePerYear(
                    currencyLocale,
                    localizedVariableKeys,
                    FreeTrialRendering.AMOUNT,
                    currencyLabels,
                )
                ?: rcPackage?.let { pkg ->
                    val showZero = packageContext?.showZeroDecimalPlacePrices ?: false
                    variableDataProvider?.localizedPricePerYear(pkg, currencyLocale, showZero, currencyLabels.base)
                }

        Variable.PRODUCT_OFFER_PERIOD ->
            resolveOfferPeriod(
                discountPhase = primaryDiscountPhase(subscriptionOption, rcPackage),
                discountValue = { it.productOfferPeriod(localizedVariableKeys) },
            ) { rcPackage?.productPeriod(localizedVariableKeys, currencyLocale) }

        Variable.PRODUCT_OFFER_PERIOD_ABBREVIATED ->
            resolveOfferPeriod(
                discountPhase = primaryDiscountPhase(subscriptionOption, rcPackage),
                discountValue = { it.productOfferPeriodAbbreviated(localizedVariableKeys) },
            ) { rcPackage?.productPeriodAbbreviated(localizedVariableKeys, currencyLocale) }

        Variable.PRODUCT_OFFER_PERIOD_IN_DAYS ->
            primaryDiscountPhase(subscriptionOption, rcPackage)?.productOfferPeriodInDays(currencyLocale)
                ?: rcPackage?.product?.period?.roundedValueInDays(currencyLocale)

        Variable.PRODUCT_OFFER_PERIOD_IN_WEEKS ->
            primaryDiscountPhase(subscriptionOption, rcPackage)?.productOfferPeriodInWeeks(currencyLocale)
                ?: rcPackage?.product?.period?.roundedValueInWeeks(currencyLocale)

        Variable.PRODUCT_OFFER_PERIOD_IN_MONTHS ->
            primaryDiscountPhase(subscriptionOption, rcPackage)?.productOfferPeriodInMonths(currencyLocale)
                ?: rcPackage?.product?.period?.roundedValueInMonths(currencyLocale)

        Variable.PRODUCT_OFFER_PERIOD_IN_YEARS ->
            primaryDiscountPhase(subscriptionOption, rcPackage)?.productOfferPeriodInYears(currencyLocale)
                ?: rcPackage?.product?.period?.roundedValueInYears(currencyLocale)

        Variable.PRODUCT_OFFER_PERIOD_WITH_UNIT ->
            primaryDiscountPhase(subscriptionOption, rcPackage)
                ?.productOfferPeriodWithUnit(localizedVariableKeys, currencyLocale)
                ?: rcPackage?.productPeriodWithUnit(localizedVariableKeys, currencyLocale)

        Variable.PRODUCT_OFFER_END_DATE ->
            primaryDiscountPhase(subscriptionOption, rcPackage)?.productOfferEndDate(dateLocale, date)
        Variable.PRODUCT_SECONDARY_OFFER_PRICE ->
            resolveOfferPrice(
                discountPhase = secondaryDiscountPhase(subscriptionOption, rcPackage),
                locale = currencyLocale,
                localizedVariableKeys = localizedVariableKeys,
                freeTrialRendering = FreeTrialRendering.WORD,
                currencyLabels = currencyLabels,
            ) {
                rcPackage?.let { pkg ->
                    val showZero = packageContext?.showZeroDecimalPlacePrices ?: false
                    variableDataProvider?.localizedPrice(pkg, currencyLocale, showZero, currencyLabels.base)
                }
            }

        Variable.PRODUCT_SECONDARY_OFFER_PERIOD ->
            resolveOfferPeriod(
                discountPhase = secondaryDiscountPhase(subscriptionOption, rcPackage),
                discountValue = { it.productOfferPeriod(localizedVariableKeys) },
            ) { rcPackage?.productPeriod(localizedVariableKeys, currencyLocale) }

        Variable.PRODUCT_SECONDARY_OFFER_PERIOD_ABBREVIATED ->
            resolveOfferPeriod(
                discountPhase = secondaryDiscountPhase(subscriptionOption, rcPackage),
                discountValue = { it.productOfferPeriodAbbreviated(localizedVariableKeys) },
            ) { rcPackage?.productPeriodAbbreviated(localizedVariableKeys, currencyLocale) }

        Variable.PRODUCT_RELATIVE_DISCOUNT -> packageContext?.relativeDiscount(localizedVariableKeys, currencyLocale)

        Variable.PRODUCT_ABSOLUTE_DISCOUNT ->
            rcPackage?.standardSavings(packageContext?.mostExpensivePricePerMonthMicros)
                ?.localizedAmount(currencyLocale, packageContext, currencyLabels.base)

        Variable.PRODUCT_OFFER_RELATIVE_DISCOUNT ->
            rcPackage?.offerSavings(subscriptionOption)
                ?.let { localizedVariableKeys.percent(it.relative, currencyLocale) }

        Variable.PRODUCT_OFFER_ABSOLUTE_DISCOUNT ->
            rcPackage?.offerSavings(subscriptionOption)
                ?.localizedAmount(currencyLocale, packageContext, currencyLabels.base)

        Variable.PRODUCT_RELATIVE_DISCOUNT_WITH_OFFER ->
            rcPackage?.offerTermSavings(subscriptionOption, packageContext?.mostExpensivePricePerMonthMicros)
                ?.let { localizedVariableKeys.percent(it.relative, currencyLocale) }

        Variable.PRODUCT_ABSOLUTE_DISCOUNT_WITH_OFFER ->
            rcPackage?.offerTermSavings(subscriptionOption, packageContext?.mostExpensivePricePerMonthMicros)
                ?.localizedAmount(currencyLocale, packageContext, currencyLabels.base)

        Variable.PRODUCT_RELATIVE_DISCOUNT_WITH_OFFER_FULL_PERIOD ->
            rcPackage?.fullPeriodSavings(subscriptionOption, packageContext?.mostExpensivePricePerMonthMicros)
                ?.let { localizedVariableKeys.percent(it.relative, currencyLocale) }

        Variable.PRODUCT_ABSOLUTE_DISCOUNT_WITH_OFFER_FULL_PERIOD ->
            rcPackage?.fullPeriodSavings(subscriptionOption, packageContext?.mostExpensivePricePerMonthMicros)
                ?.localizedAmount(currencyLocale, packageContext, currencyLabels.base)

        Variable.PRODUCT_STORE_PRODUCT_NAME -> rcPackage?.product?.name

        Variable.COUNT_DAYS_WITH_ZERO -> countdownTime?.let {
            val days = when (countFrom) {
                CountdownComponent.CountFrom.DAYS -> it.days
                CountdownComponent.CountFrom.HOURS,
                CountdownComponent.CountFrom.MINUTES,
                -> 0
            }
            String.format(currencyLocale, "%02d", days)
        } ?: ""

        Variable.COUNT_DAYS_WITHOUT_ZERO -> countdownTime?.let {
            val days = when (countFrom) {
                CountdownComponent.CountFrom.DAYS -> it.days
                CountdownComponent.CountFrom.HOURS,
                CountdownComponent.CountFrom.MINUTES,
                -> 0
            }
            String.format(currencyLocale, "%d", days)
        } ?: ""

        Variable.COUNT_HOURS_WITH_ZERO -> countdownTime?.let {
            val hours = when (countFrom) {
                CountdownComponent.CountFrom.DAYS -> it.hours
                CountdownComponent.CountFrom.HOURS -> it.totalHours
                CountdownComponent.CountFrom.MINUTES -> 0
            }
            String.format(currencyLocale, "%02d", hours)
        } ?: ""

        Variable.COUNT_HOURS_WITHOUT_ZERO -> countdownTime?.let {
            val hours = when (countFrom) {
                CountdownComponent.CountFrom.DAYS -> it.hours
                CountdownComponent.CountFrom.HOURS -> it.totalHours
                CountdownComponent.CountFrom.MINUTES -> 0
            }
            String.format(currencyLocale, "%d", hours)
        } ?: ""

        Variable.COUNT_MINUTES_WITH_ZERO -> countdownTime?.let {
            val minutes = when (countFrom) {
                CountdownComponent.CountFrom.DAYS,
                CountdownComponent.CountFrom.HOURS,
                -> it.minutes

                CountdownComponent.CountFrom.MINUTES -> it.totalMinutes
            }
            String.format(currencyLocale, "%02d", minutes)
        } ?: ""

        Variable.COUNT_MINUTES_WITHOUT_ZERO -> countdownTime?.let {
            val minutes = when (countFrom) {
                CountdownComponent.CountFrom.DAYS,
                CountdownComponent.CountFrom.HOURS,
                -> it.minutes

                CountdownComponent.CountFrom.MINUTES -> it.totalMinutes
            }
            String.format(currencyLocale, "%d", minutes)
        } ?: ""

        Variable.COUNT_SECONDS_WITH_ZERO -> countdownTime?.seconds?.let {
            String.format(currencyLocale, "%02d", it)
        } ?: ""
        Variable.COUNT_SECONDS_WITHOUT_ZERO -> countdownTime?.seconds?.let {
            String.format(currencyLocale, "%d", it)
        } ?: ""
    }

    private fun String.processFunction(function: Function, locale: Locale): String = when (function) {
        Function.LOWERCASE -> lowercase()
        Function.UPPERCASE -> uppercase()
        // This is the recommended replacement for capitalize().
        Function.CAPITALIZE -> replaceFirstChar { if (it.isLowerCase()) it.titlecase(locale) else it.toString() }
    }

    private fun PackageContext.relativeDiscount(
        localizedVariableKeys: Map<VariableLocalizationKey, String>,
        locale: Locale,
    ): String? = discountRelativeToMostExpensivePerMonth?.let { localizedVariableKeys.percent(it, locale) }

    private fun Map<VariableLocalizationKey, String>.percent(fraction: Double, locale: Locale): String? =
        getStringOrLogError(VariableLocalizationKey.PERCENT)?.format(locale, (fraction * PERCENT_SCALE).roundToInt())

    private fun DiscountSavings.localizedAmount(
        locale: Locale,
        packageContext: PackageContext?,
        storefrontCurrency: StorefrontCurrency?,
    ): String = localizedAmount(
        locale = locale,
        showZeroDecimalPlacePrices = packageContext?.showZeroDecimalPlacePrices ?: false,
        storefrontCurrency = storefrontCurrency,
    )
}
