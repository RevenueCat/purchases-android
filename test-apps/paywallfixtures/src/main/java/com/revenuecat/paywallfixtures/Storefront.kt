package com.revenuecat.paywallfixtures

import android.util.Log
import com.revenuecat.purchases.Purchases
import java.util.Locale

/**
 * Paywalls format prices for the Play storefront country, which comes from the Google account on the device, or is
 * missing without one. The request names it instead, as an App Store style ISO 3166 alpha-3 code ("USA"), so both
 * platforms read the same file. The SDK has no setter, so this writes its field the way Paywall Patrol's harness does.
 */
internal fun overrideStorefront(alpha3: String) {
    val alpha2 = Locale.getISOCountries().firstOrNull { Locale("", it).isO3Country.equals(alpha3, ignoreCase = true) }
    if (alpha2 == null) {
        Log.w(LOG_TAG, "Unknown storefront $alpha3")
        return
    }
    try {
        val orchestrator = Purchases.sharedInstance.javaClass.getDeclaredField("purchasesOrchestrator")
            .apply { isAccessible = true }
            .get(Purchases.sharedInstance)
        orchestrator.javaClass.getDeclaredField("storefrontCountryCode")
            .apply { isAccessible = true }
            .set(orchestrator, alpha2)
    } catch (@Suppress("TooGenericExceptionCaught") error: Exception) {
        Log.w(LOG_TAG, "Could not set the storefront to $alpha2", error)
    }
}
