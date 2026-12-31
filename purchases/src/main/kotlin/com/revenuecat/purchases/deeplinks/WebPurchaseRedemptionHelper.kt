package com.revenuecat.purchases.deeplinks

import android.os.Handler
import android.os.Looper
import com.revenuecat.purchases.CustomerInfoUpdateHandler
import com.revenuecat.purchases.WebPurchaseRedemption
import com.revenuecat.purchases.common.Backend
import com.revenuecat.purchases.common.debugLog
import com.revenuecat.purchases.common.errorLog
import com.revenuecat.purchases.common.offlineentitlements.OfflineEntitlementsManager
import com.revenuecat.purchases.identity.IdentityManager
import com.revenuecat.purchases.interfaces.RedeemWebPurchaseListener

internal class WebPurchaseRedemptionHelper(
    private val backend: Backend,
    private val identityManager: IdentityManager,
    private val offlineEntitlementsManager: OfflineEntitlementsManager,
    private val customerInfoUpdateHandler: CustomerInfoUpdateHandler,
    private val mainHandler: Handler? = Handler(Looper.getMainLooper()),
) {
    fun handleRedeemWebPurchase(
        webPurchaseRedemption: WebPurchaseRedemption,
        listener: RedeemWebPurchaseListener,
    ) {
        debugLog { "Starting web purchase redemption." }
        val appUserID = identityManager.currentAppUserID
        backend.postRedeemWebPurchase(
            appUserID,
            webPurchaseRedemption.redemptionToken,
            onResultHandler = { result ->
                when (result) {
                    is RedeemWebPurchaseListener.Result.Success -> {
                        debugLog { "Successfully redeemed web purchase. Updating customer info." }
                        offlineEntitlementsManager.resetOfflineCustomerInfoCache(appUserID)
                        customerInfoUpdateHandler.cacheAndNotifyListeners(result.customerInfo, appUserID)
                        dispatchResult(listener, result)
                    }
                    else -> {
                        errorLog { "Error redeeming web purchase: $result" }
                        dispatchResult(listener, result)
                    }
                }
            },
        )
    }

    private fun dispatchResult(
        resultListener: RedeemWebPurchaseListener,
        result: RedeemWebPurchaseListener.Result,
    ) {
        dispatch { resultListener.handleResult(result) }
    }

    private fun dispatch(action: () -> Unit) {
        if (Thread.currentThread() != Looper.getMainLooper().thread) {
            val handler = mainHandler ?: Handler(Looper.getMainLooper())
            handler.post(action)
        } else {
            action()
        }
    }
}
