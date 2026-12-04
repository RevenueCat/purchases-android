package com.revenuecat.paywallfixtures

import android.app.Application
import com.revenuecat.purchases.DangerousSettings
import com.revenuecat.purchases.InternalRevenueCatAPI
import com.revenuecat.purchases.LogLevel
import com.revenuecat.purchases.Purchases
import com.revenuecat.purchases.PurchasesAreCompletedBy
import com.revenuecat.purchases.PurchasesConfiguration

/**
 * The SDK refuses to render a paywall until it is configured. The key is a placeholder and deliberately not a
 * real one: the paywall, its offering and its prices come from the request, and preview mode keeps the SDK from
 * fetching offerings, customer info or config, so no request needs to succeed and no secret belongs in this app.
 * The app completes purchases itself, so the paywall hands every purchase and restore to [StubbedPurchases].
 */
class PaywallFixturesApplication : Application() {

    @OptIn(InternalRevenueCatAPI::class)
    override fun onCreate() {
        super.onCreate()
        Purchases.logLevel = LogLevel.DEBUG
        Purchases.configure(
            PurchasesConfiguration.Builder(this, PLACEHOLDER_API_KEY)
                .dangerousSettings(DangerousSettings.forPreviewMode())
                .purchasesAreCompletedBy(PurchasesAreCompletedBy.MY_APP)
                .build(),
        )
    }

    private companion object {
        const val PLACEHOLDER_API_KEY = "goog_paywallFixtures"
    }
}
