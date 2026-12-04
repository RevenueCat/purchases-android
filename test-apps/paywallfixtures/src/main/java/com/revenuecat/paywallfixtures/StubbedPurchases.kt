package com.revenuecat.paywallfixtures

import android.app.Activity
import android.util.Log
import com.revenuecat.purchases.CustomerInfo
import com.revenuecat.purchases.ui.revenuecatui.PaywallPurchaseLogic
import com.revenuecat.purchases.ui.revenuecatui.PaywallPurchaseLogicParams
import com.revenuecat.purchases.ui.revenuecatui.PurchaseLogicResult

/**
 * The app completes purchases itself (see [PaywallFixturesApplication]), so a tap on a purchase or restore button
 * ends here as a cancellation and never reaches Google Play billing. The log line lets a driver check the tap.
 */
internal object StubbedPurchases : PaywallPurchaseLogic {

    override suspend fun performPurchase(activity: Activity, params: PaywallPurchaseLogicParams): PurchaseLogicResult {
        Log.i(LOG_TAG, "purchase of ${params.rcPackage.identifier} stubbed")
        return PurchaseLogicResult.Cancellation
    }

    override suspend fun performRestore(customerInfo: CustomerInfo): PurchaseLogicResult {
        Log.i(LOG_TAG, "restore stubbed")
        return PurchaseLogicResult.Cancellation
    }
}
