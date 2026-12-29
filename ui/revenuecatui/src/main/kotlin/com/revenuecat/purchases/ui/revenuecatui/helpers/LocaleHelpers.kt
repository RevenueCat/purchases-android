package com.revenuecat.purchases.ui.revenuecatui.helpers

import android.content.Context
import android.content.res.Configuration
import android.view.View
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import com.revenuecat.purchases.ui.revenuecatui.components.ktx.toJavaLocale
import java.util.Locale
import androidx.compose.ui.text.intl.Locale as ComposeLocale

/**
 * Creates a [Locale] from a string representation, supporting both "es-ES" and "es_ES" formats.
 *
 * @param localeString The locale string to parse (e.g., "en", "es-ES", "es_ES")
 * @return A [Locale] instance parsed from the string
 */
internal fun createLocaleFromString(localeString: String): Locale {
    return if (localeString.contains('-') || localeString.contains('_')) {
        val parts = if (localeString.contains('-')) {
            localeString.split('-', limit = 2)
        } else {
            localeString.split('_', limit = 2)
        }
        if (parts.size >= 2) {
            Locale(parts[0], parts[1])
        } else {
            Locale(parts[0])
        }
    } else {
        Locale(localeString)
    }
}

/**
 * Returns the Compose [LayoutDirection] matching this locale's character direction.
 */
internal fun Locale.toLayoutDirection(): LayoutDirection =
    Configuration().apply { setLocale(this@toLayoutDirection) }.toLayoutDirection()

/** Returns the Compose [LayoutDirection] this configuration lays out in. */
internal fun Configuration.toLayoutDirection(): LayoutDirection =
    if (layoutDirection == View.LAYOUT_DIRECTION_RTL) LayoutDirection.Rtl else LayoutDirection.Ltr

@Composable
internal fun WithPaywallLayoutDirection(locale: ComposeLocale, content: @Composable () -> Unit) {
    val layoutDirection = remember(locale) { locale.toJavaLocale().toLayoutDirection() }
    CompositionLocalProvider(LocalLayoutDirection provides layoutDirection, content = content)
}

@Composable
internal fun WithLocalizedResources(resources: Context, content: @Composable () -> Unit) {
    val configuration = resources.resources.configuration
    CompositionLocalProvider(
        LocalContext provides resources,
        LocalConfiguration provides configuration,
        LocalLayoutDirection provides configuration.toLayoutDirection(),
        content = content,
    )
}

/**
 * This context with its resources localized to [localeOverride] (the SDK's preferred UI locale override), or this
 * context itself when there is no override or it cannot be parsed.
 */
internal fun Context.localizedTo(localeOverride: String?): Context {
    val locale = localeOverride
        ?.let { Locale.forLanguageTag(it.replace('_', '-')) }
        ?.takeIf { it.language.isNotEmpty() }
        ?: return this
    val configuration = Configuration(resources.configuration).apply { setLocale(locale) }
    // Context.createConfigurationContext returns `null` with Paparazzi
    return createConfigurationContext(configuration) ?: this
}
