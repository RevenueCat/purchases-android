@file:OptIn(InternalRevenueCatAPI::class)

package com.revenuecat.paywallfixtures

import com.revenuecat.purchases.InternalRevenueCatAPI
import com.revenuecat.purchases.Offering
import com.revenuecat.purchases.Offerings
import com.revenuecat.purchases.Package
import com.revenuecat.purchases.PackageType
import com.revenuecat.purchases.PresentedOfferingContext
import com.revenuecat.purchases.UiConfig
import com.revenuecat.purchases.common.workflows.PublishedWorkflow
import com.revenuecat.purchases.models.Period
import com.revenuecat.purchases.models.Price
import com.revenuecat.purchases.models.PricingPhase
import com.revenuecat.purchases.models.RecurrenceMode
import com.revenuecat.purchases.models.TestStoreProduct
import com.revenuecat.purchases.ui.revenuecatui.CustomVariableValue
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.text.NumberFormat
import java.util.Currency
import java.util.Locale
import kotlin.math.roundToLong

private const val SUPPORTED_VERSION = 1
private const val MICROS_PER_UNIT = 1_000_000
private const val FREE_TRIAL = "free_trial"
private const val FONT_NAME_KEY = "font_name"

private val json = Json {
    ignoreUnknownKeys = true
    explicitNulls = false
}

/** One paywall to render, decoded from the request file the driver hands the app. */
internal class PaywallRequest(
    val workflow: PublishedWorkflow,
    val uiConfig: UiConfig,
    val offerings: Offerings,
    val options: Options,
    /** The `ui_config` font keys the workflow's components name; `ui_config` lists every font of the project. */
    val referencedFonts: Set<String>,
) {
    /** How the device shows the paywall: the request file's `options`. */
    class Options(
        val locale: Locale,
        val darkMode: Boolean,
        val customVariables: Map<String, CustomVariableValue>,
        /** ISO 3166 alpha-3 storefront country, or null to keep the one the device has. */
        val storefront: String?,
    )
}

internal fun decodePaywallRequest(text: String): PaywallRequest {
    val root = json.parseToJsonElement(text).jsonObject
    val version = root["version"]?.jsonPrimitive?.intOrNull
    require(version == SUPPORTED_VERSION) { "Unsupported request version $version" }
    val file = json.decodeFromJsonElement(RequestFile.serializer(), root)
    val workflow = json.decodeFromJsonElement(PublishedWorkflow.serializer(), file.workflow)
    val locale = Locale.forLanguageTag(file.options.locale.replace('_', '-'))
    val offerings = file.offerings.map { it.toOffering(locale, file.options.introEligible) }
    val current = initialOffering(workflow, offerings)
    return PaywallRequest(
        workflow = workflow,
        uiConfig = json.decodeFromJsonElement(UiConfig.serializer(), file.uiConfig),
        offerings = Offerings(current, offerings.associateBy { it.identifier }),
        options = PaywallRequest.Options(
            locale = locale,
            darkMode = file.options.darkMode,
            customVariables = file.options.customVariables.mapValues { (_, value) -> value.toCustomVariableValue() },
            storefront = file.options.storefront,
        ),
        referencedFonts = stringsNamed(FONT_NAME_KEY, file.workflow),
    )
}

private fun stringsNamed(key: String, element: JsonElement): Set<String> = when (element) {
    is JsonObject -> element.flatMap { (name, value) ->
        val own = (value as? JsonPrimitive)?.takeIf { name == key && it.isString }?.content
        listOfNotNull(own) + stringsNamed(key, value)
    }.toSet()
    is JsonArray -> element.flatMap { stringsNamed(key, it) }.toSet()
    else -> emptySet()
}

/** The offering the first screen uses, so it is also the current one, as it would be in a real app. */
private fun initialOffering(workflow: PublishedWorkflow, offerings: List<Offering>): Offering {
    val screenId = workflow.steps[workflow.initialStepId]?.screenId
    val offeringId = workflow.screens[screenId]?.offeringIdentifier
    return offerings.firstOrNull { it.identifier == offeringId }
        ?: offerings.firstOrNull()
        ?: throw IllegalArgumentException("The request has no offerings")
}

private fun OfferingSpec.toOffering(locale: Locale, introEligible: Boolean): Offering {
    val context = PresentedOfferingContext(identifier)
    val packages = packages.map { spec ->
        Package(
            identifier = spec.identifier,
            packageType = PackageType.values().firstOrNull { it.name.equals(spec.packageType, ignoreCase = true) }
                ?: PackageType.CUSTOM,
            product = spec.product.toStoreProduct(locale, spec.product.intro.takeIf { introEligible }, context),
            presentedOfferingContext = context,
        )
    }
    return Offering(identifier, serverDescription = identifier, metadata = emptyMap(), availablePackages = packages)
}

private fun ProductSpec.toStoreProduct(
    locale: Locale,
    intro: IntroSpec?,
    context: PresentedOfferingContext,
): TestStoreProduct {
    val introPhase = intro?.let {
        PricingPhase(
            billingPeriod = Period.create(it.period),
            recurrenceMode = RecurrenceMode.FINITE_RECURRING,
            billingCycleCount = it.cycles,
            price = price(it.price, currency, locale),
        )
    }
    return TestStoreProduct(
        id = id,
        name = title,
        title = title,
        description = title,
        price = price(price, currency, locale),
        period = period?.let(Period::create),
        freeTrialPricingPhase = introPhase?.takeIf { intro.type == FREE_TRIAL },
        introPricePricingPhase = introPhase?.takeIf { intro.type != FREE_TRIAL },
        presentedOfferingContext = context,
    )
}

private fun price(amount: Double, currencyCode: String, locale: Locale): Price {
    val format = NumberFormat.getCurrencyInstance(locale).apply { currency = Currency.getInstance(currencyCode) }
    return Price(format.format(amount), (amount * MICROS_PER_UNIT).roundToLong(), currencyCode)
}

private fun JsonPrimitive.toCustomVariableValue(): CustomVariableValue = when {
    isString -> CustomVariableValue.String(content)
    booleanOrNull != null -> CustomVariableValue.Boolean(booleanOrNull == true)
    doubleOrNull != null -> CustomVariableValue.Number(doubleOrNull ?: 0.0)
    else -> CustomVariableValue.String(content)
}

@Serializable
private class RequestFile(
    val workflow: JsonObject,
    @SerialName("ui_config") val uiConfig: JsonObject,
    val offerings: List<OfferingSpec>,
    val options: OptionsSpec = OptionsSpec(),
)

@Serializable
private class OfferingSpec(val identifier: String, val packages: List<PackageSpec>)

@Serializable
private class PackageSpec(
    val identifier: String,
    @SerialName("package_type") val packageType: String,
    val product: ProductSpec,
)

@Serializable
private class ProductSpec(
    val id: String,
    val title: String,
    val price: Double,
    val currency: String,
    val period: String? = null,
    val intro: IntroSpec? = null,
)

@Serializable
private class IntroSpec(val type: String, val period: String, val price: Double, val cycles: Int = 1)

@Serializable
private class OptionsSpec(
    val locale: String = "en_US",
    @SerialName("dark_mode") val darkMode: Boolean = false,
    @SerialName("intro_eligible") val introEligible: Boolean = true,
    @SerialName("custom_variables") val customVariables: Map<String, JsonPrimitive> = emptyMap(),
    val storefront: String? = null,
)
