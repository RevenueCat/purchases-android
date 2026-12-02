package com.revenuecat.purchases.ui.revenuecatui.data

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.intl.LocaleList
import androidx.compose.ui.unit.LayoutDirection
import com.android.billingclient.api.ProductDetails
import com.revenuecat.purchases.Offering
import com.revenuecat.purchases.Package
import com.revenuecat.purchases.PackageType
import com.revenuecat.purchases.PresentedOfferingContext
import com.revenuecat.purchases.UiConfig
import com.revenuecat.purchases.models.Period
import com.revenuecat.purchases.models.Price
import com.revenuecat.purchases.models.PricingPhase
import com.revenuecat.purchases.models.RecurrenceMode
import com.revenuecat.purchases.models.TestStoreProduct
import com.revenuecat.purchases.paywalls.components.common.LocaleId
import com.revenuecat.purchases.ui.revenuecatui.components.ktx.toJavaLocale
import com.revenuecat.purchases.ui.revenuecatui.components.previewStackComponentStyle
import com.revenuecat.purchases.ui.revenuecatui.components.properties.BackgroundStyles
import com.revenuecat.purchases.ui.revenuecatui.components.properties.ColorStyle
import com.revenuecat.purchases.ui.revenuecatui.components.properties.ColorStyles
import com.revenuecat.purchases.ui.revenuecatui.data.processed.StorefrontCurrency
import com.revenuecat.purchases.ui.revenuecatui.data.processed.VariableDataProvider
import com.revenuecat.purchases.ui.revenuecatui.data.processed.VariableProcessorV2
import com.revenuecat.purchases.ui.revenuecatui.data.processed.getFormatted
import com.revenuecat.purchases.ui.revenuecatui.data.processed.getTruncatedFormatted
import com.revenuecat.purchases.ui.revenuecatui.data.testdata.MockResourceProvider
import com.revenuecat.purchases.ui.revenuecatui.helpers.createGoogleStoreProduct
import com.revenuecat.purchases.ui.revenuecatui.helpers.nonEmptySetOf
import com.revenuecat.purchases.ui.revenuecatui.helpers.stubGoogleSubscriptionOption
import io.mockk.mockk
import org.assertj.core.api.Assertions.assertThat
import org.junit.Test
import java.text.NumberFormat
import java.util.Currency
import java.util.Date
import java.util.Locale

class CurrencyLocaleForStorefrontTests {

    @Test
    fun `excludes POSIX locale with different currency spacing`() {
        val availableLocales = arrayOf(
            Locale.US,
            Locale.forLanguageTag("en-Latn-US"),
            Locale.forLanguageTag("en-US-POSIX"),
        )

        val result = requireNotNull(
            getAvailableStorefrontCountryLocalesByLanguage(
                storefrontCountryCode = "US",
                availableLocales = availableLocales,
            )["en"],
        )

        assertThat(result).isEqualTo(Locale.forLanguageTag("en-Latn-US"))
        val formattedPrice = NumberFormat.getCurrencyInstance(result).apply {
            currency = Currency.getInstance("USD")
        }.format(1.99)
        assertThat(formattedPrice).isEqualTo("$1.99")
    }

    @Test
    fun `preserves existing selection behavior for non-POSIX variants`() {
        val valencian = Locale.forLanguageTag("ca-ES-VALENCIA")

        val result = getAvailableStorefrontCountryLocalesByLanguage(
            storefrontCountryCode = "ES",
            availableLocales = arrayOf(Locale.forLanguageTag("ca-ES"), valencian),
        )["ca"]

        assertThat(result).isEqualTo(valencian)
    }

    @Test
    fun `keeps paywall language when storefront has no matching locale`() {
        assertThat(getAvailableStorefrontCountryLocalesByLanguage("IL")).doesNotContainKey("es")

        val state = paywallState("es_ES", "IL", "es-ES")

        assertThat(state.currencyLocale.toLanguageTag()).isEqualTo("es-IL")
        val formattedPrice = Price("", 149_900_000, "ILS").getFormatted(state.currencyLocale.toJavaLocale())
        assertThat(formattedPrice).contains("149")
        assertThat(formattedPrice).doesNotContain("١", "٤", "٩")
    }

    @Test
    fun `preserves storefront currency symbol when number formats match`() {
        val state = paywallState("en_US", "JP", "en-US")

        val formattedPrice = Price("", 149_000_000, "JPY").getFormatted(state.currencyLocale.toJavaLocale())
        assertThat(formattedPrice).isEqualTo("￥149")
    }

    @Test
    fun `german paywall uses the Swedish storefront symbol for prices without changing number grouping`() {
        assertThat(swedishPrices("kr", "kr")).isEqualTo(
            "2.469,12 kr | 1.234,56 kr | 102,88 kr | kr | SEK | 205,76 kr | 1.234,56 kr",
        )
    }

    @Test
    fun `preserves the ISO code when the Swedish store displays it`() {
        assertThat(swedishPrices("SEK", "SEK")).isEqualTo(
            "2.469,12 SEK | 1.234,56 SEK | 102,88 SEK | SEK | SEK | 205,76 SEK | 1.234,56 SEK",
        )
    }

    @Test
    fun `separates storefront currency letters from adjacent price digits`() {
        val examples = listOf(
            Triple("ja-SE", "kr", "399.00"),
            Triple("id-SE", "kr", "399,00"),
            Triple("ja-SE", "SEK", "399.00"),
        )
        for ((localeTag, symbol, amount) in examples) {
            val locale = Locale.forLanguageTag(localeTag)
            val price = Price("399,00 $symbol", 399_000_000, "SEK")
            val storefrontCurrency = StorefrontCurrency.fromPrice(price)

            assertThat(price.getFormatted(locale, storefrontCurrency)).isEqualTo("$symbol\u00a0$amount")
            assertThat(price.getTruncatedFormatted(locale, storefrontCurrency)).isEqualTo("$symbol\u00a0399")
        }
    }

    @Test
    fun `keeps existing spaces and compact currency signs`() {
        val kronor = Price("399,00 kr", 399_000_000, "SEK")
        assertThat(kronor.getFormatted(Locale.forLanguageTag("de-SE"), StorefrontCurrency.fromPrice(kronor)))
            .isEqualTo("399,00\u00a0kr")

        val dollars = Price("$399.00", 399_000_000, "USD")
        assertThat(dollars.getFormatted(Locale.US, StorefrontCurrency.fromPrice(dollars))).isEqualTo("$399.00")
    }

    @Test
    fun `explicit ISO prefix overrides a local symbol even with directional marks`() {
        val currency = Currency.getInstance("SEK")
        val price = Price("\u200eSEK\u00a0١٢٣", 123_000_000, "SEK")
        val storefront = requireNotNull(StorefrontCurrency.fromPrice(price))

        assertThat(storefront.symbolFor(currency, "kr")).isEqualTo("SEK")
        assertThat(storefront.symbolFor(Currency.getInstance("NOK"), "NOK")).isEqualTo("NOK")
    }

    @Test
    fun `recognizes currency affixes with punctuation marks or internal spaces`() {
        for ((code, token) in listOf("PEN" to "S/", "EGP" to "ج.م.", "CAD" to "$\u00a0CA", "PLN" to "zł")) {
            val price = Price("$token 123", 123_000_000, code)
            val storefront = requireNotNull(StorefrontCurrency.fromPrice(price))

            assertThat(storefront.symbolFor(Currency.getInstance(code), code)).isEqualTo(token)
        }
    }

    @Test
    fun `absent price token or conflicting ISO code falls back to locale formatting`() {
        for (formatted in listOf("", "Free", "123", "123 USD", "123 .", "123 kr!")) {
            assertThat(StorefrontCurrency.fromPrice(Price(formatted, 123_000_000, "SEK"))).isNull()
        }
    }

    @Test
    fun `derived offer price uses the offer's currency token`() {
        assertThat(swedishPrices("SEK", "kr")).isEqualTo(
            "2.469,12 SEK | 1.234,56 kr | 102,88 kr | SEK | SEK | 205,76 SEK | 1.234,56 SEK",
        )
    }

    @Test
    fun `english paywall keeps locale formatting for arabic storefront prices and offers`() {
        val state = paywallState("en_US", "SA", "ar-SA")
        val year = Period(1, Period.Unit.YEAR, "P1Y")
        val basePrice = Price("\u200f٢٩٩٫٩٩\u00a0ر.س.\u200f", 299_990_000, "SAR")
        val offerPrice = Price("\u200f١٤٩٫٩٩\u00a0ر.س.\u200f", 149_990_000, "SAR")
        val offer = PricingPhase(year, RecurrenceMode.FINITE_RECURRING, 1, offerPrice)
        val productDetails = mockk<ProductDetails>()
        val option = stubGoogleSubscriptionOption(
            productId = "annual",
            basePlanId = "yearly",
            productDetails = productDetails,
            offerId = "intro",
            pricingPhases = listOf(offer, PricingPhase(year, RecurrenceMode.INFINITE_RECURRING, 0, basePrice)),
        )
        val product = createGoogleStoreProduct(
            productId = "annual",
            basePlanId = "yearly",
            productDetails = productDetails,
            subscriptionOptions = listOf(option),
        )
        val currencyLocale = state.currencyLocale.toJavaLocale()

        fun render(paywallLayoutDirection: LayoutDirection): String =
            VariableProcessorV2.processVariables(
                template = "{{ product.price }} | {{ product.offer_price }} | {{ product.offer_price_per_month }}",
                variableConfig = state.variableConfig,
                variableDataProvider = state.variableDataProvider,
                rcPackage = Package("annual", PackageType.ANNUAL, product, PresentedOfferingContext("id")),
                currencyLocale = currencyLocale,
                dateLocale = state.locale.toJavaLocale(),
                paywallLayoutDirection = paywallLayoutDirection,
            )

        assertThat(render(LayoutDirection.Ltr)).isEqualTo(
            listOf(basePrice, offerPrice, offer.pricePerMonth(currencyLocale))
                .joinToString(" | ") { it.getFormatted(currencyLocale) },
        )
        assertThat(render(LayoutDirection.Rtl)).contains("ر.س.", "149.99")
    }

    @Test
    fun `arabic paywall on a matching storefront keeps arabic digits without a numbering override`() {
        val state = paywallState("ar_SA", "SA", "en-US")

        val formattedPrice = Price("", 2_580_000, "USD").getFormatted(state.currencyLocale.toJavaLocale())
        assertThat(formattedPrice).contains("٢")
        assertThat(state.locale.language).isEqualTo("ar")
    }

    @Test
    fun `numbering override switches arabic paywall prices to latin digits`() {
        val state = paywallState(
            paywallLocale = "ar_SA",
            storefrontCountryCode = "SA",
            deviceLocale = "en-US",
            preferredUILocaleOverride = "ar-SA-u-nu-latn",
        )

        val formattedPrice = Price("", 2_580_000, "USD").getFormatted(state.currencyLocale.toJavaLocale())
        assertThat(formattedPrice).contains("2.58")
        assertThat(formattedPrice).doesNotContain("٢")
        assertThat(state.currencyLocale.toLanguageTag()).contains("nu-latn")
        assertThat(state.locale.language).isEqualTo("ar")
    }

    @Test
    fun `locale override without a numbering keyword leaves arabic digits unchanged`() {
        val state = paywallState(
            paywallLocale = "ar_SA",
            storefrontCountryCode = "SA",
            deviceLocale = "en-US",
            preferredUILocaleOverride = "es-ES",
        )

        val formattedPrice = Price("", 2_580_000, "USD").getFormatted(state.currencyLocale.toJavaLocale())
        assertThat(formattedPrice).contains("٢")
        assertThat(state.currencyLocale.toLanguageTag()).doesNotContain("nu-")
    }

    private fun swedishPrices(baseSymbol: String, offerSymbol: String): String {
        val state = paywallState("de_DE", "SE", "de-DE")
        val year = Period(1, Period.Unit.YEAR, "P1Y")
        val product = TestStoreProduct(
            id = "annual",
            name = "Annual",
            title = "Annual",
            description = "Annual",
            price = Price("2 469,12 $baseSymbol", 2_469_120_000, "SEK"),
            period = year,
            introPricePricingPhase = PricingPhase(
                billingPeriod = year,
                recurrenceMode = RecurrenceMode.FINITE_RECURRING,
                billingCycleCount = 1,
                price = Price("1 234,56 $offerSymbol", 1_234_560_000, "SEK"),
            ),
        )

        val text = VariableProcessorV2.processVariables(
            template = "{{ product.price }} | {{ product.offer_price }} | " +
                "{{ product.offer_price_per_month }} | {{ product.currency_symbol }} | {{ product.currency_code }} | " +
                "{{ product.price_per_month }} | {{ product.offer_absolute_discount }}",
            variableConfig = state.variableConfig,
            variableDataProvider = state.variableDataProvider,
            rcPackage = Package("annual", PackageType.ANNUAL, product, PresentedOfferingContext("id")),
            currencyLocale = state.currencyLocale.toJavaLocale(),
            dateLocale = state.locale.toJavaLocale(),
        )

        return text.replace('\u00a0', ' ')
    }

    private fun paywallState(
        paywallLocale: String,
        storefrontCountryCode: String,
        deviceLocale: String,
        preferredUILocaleOverride: String? = null,
    ): PaywallState.Loaded.Components =
        PaywallState.Loaded.Components(
            stack = previewStackComponentStyle(children = emptyList()),
            header = null,
            stickyFooter = null,
            background = BackgroundStyles.Color(color = ColorStyles(light = ColorStyle.Solid(Color.White))),
            showPricesWithDecimals = true,
            variableConfig = UiConfig.VariableConfig(
                variableCompatibilityMap = emptyMap(),
                functionCompatibilityMap = emptyMap(),
            ),
            variableDataProvider = VariableDataProvider(MockResourceProvider()),
            offering = Offering(
                identifier = "id",
                serverDescription = "description",
                metadata = emptyMap(),
                availablePackages = emptyList(),
                paywall = null,
                paywallComponents = null,
            ),
            locales = nonEmptySetOf(LocaleId(paywallLocale)),
            storefrontCountryCode = storefrontCountryCode,
            dateProvider = { Date() },
            packages = PaywallState.Loaded.Components.AvailablePackages(
                packagesOutsideTabs = emptyList(),
                packagesByTab = emptyMap(),
            ),
            initialLocaleList = LocaleList(deviceLocale),
            purchases = MockPurchasesType(preferredUILocaleOverride = preferredUILocaleOverride),
        )
}
