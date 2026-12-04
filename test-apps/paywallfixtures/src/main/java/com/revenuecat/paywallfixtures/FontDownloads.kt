@file:OptIn(InternalRevenueCatAPI::class)

package com.revenuecat.paywallfixtures

import android.util.Log
import com.revenuecat.purchases.InternalRevenueCatAPI
import com.revenuecat.purchases.Purchases
import com.revenuecat.purchases.UiConfig
import com.revenuecat.purchases.UiConfig.AppConfig.FontsConfig.FontInfo
import kotlinx.coroutines.delay
import kotlinx.coroutines.withTimeoutOrNull

private const val FONT_TIMEOUT_MS = 10_000L
private const val FONT_POLL_MS = 100L

/**
 * A real app downloads the `ui_config` fonts when it fetches the paywall, so the paywall opens with them. This app
 * never fetches, so it downloads the ones the workflow uses before rendering: the SDK does not redraw a paywall when
 * a font arrives late.
 */
internal suspend fun downloadFonts(uiConfig: UiConfig, referencedFonts: Set<String>) {
    val fonts = uiConfig.app.fonts.filterKeys { it.value in referencedFonts }.values
        .mapNotNull { it.android as? FontInfo.Name }
        .filter { it.url != null }
    val done = withTimeoutOrNull(FONT_TIMEOUT_MS) {
        // Asks for every font on each pass, so all downloads start at once instead of one after the other.
        while (fonts.map { Purchases.sharedInstance.getCachedFontFamilyOrStartDownload(it) }.contains(null)) {
            delay(FONT_POLL_MS)
        }
    }
    if (done == null) Log.w(LOG_TAG, "Rendering before every font downloaded")
}
