package com.revenuecat.purchases.ui.revenuecatui.activity

import android.app.Activity
import android.content.Context
import android.content.Intent
import androidx.activity.result.contract.ActivityResultContract
import androidx.core.content.IntentCompat
import com.revenuecat.purchases.PurchasesError
import com.revenuecat.purchases.PurchasesErrorCode

/**
 * Contract that specifies how to launch the paywall activity and how to parse its result, abstracting
 * that logic from the caller.
 */
internal class PaywallContract : ActivityResultContract<PaywallActivityArgs, PaywallResult>() {
    override fun createIntent(context: Context, args: PaywallActivityArgs): Intent {
        return Intent(context, PaywallActivity::class.java).apply {
            putExtra(PaywallActivity.ARGS_EXTRA, args)
        }
    }

    override fun parseResult(resultCode: Int, intent: Intent?): PaywallResult {
        // Must run before any extras access: after process death extras lack the app ClassLoader.
        intent?.setExtrasClassLoader(PaywallResult::class.java.classLoader)
        if (intent?.hasExtra(PaywallActivity.NON_SERIALIZABLE_ARGS_KEY_EXTRA) == true) {
            PaywallActivityNonSerializableArgsStore.remove(
                intent.getIntExtra(PaywallActivity.NON_SERIALIZABLE_ARGS_KEY_EXTRA, 0),
            )
        }
        if (resultCode != Activity.RESULT_OK || intent == null) {
            return PaywallResult.Cancelled
        }
        val result = IntentCompat.getParcelableExtra(
            intent,
            PaywallActivity.RESULT_EXTRA,
            PaywallResult::class.java,
        )
        return result ?: PaywallResult.Error(
            PurchasesError(PurchasesErrorCode.UnknownError, "PaywallActivity returned null result"),
        )
    }
}
