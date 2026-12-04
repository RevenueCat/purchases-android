package com.revenuecat.purchases.ui.revenuecatui

import android.app.Activity
import android.content.Intent
import androidx.annotation.MainThread
import com.revenuecat.purchases.Purchases
import com.revenuecat.purchases.awaitOfferings

/**
 * Attempts to present a paywall from a Preview Paywall deep link intent.
 *
 * This method parses the provided [Intent] and attempts to extract information that correlates
 * to a known offering and published paywall. If successful, this method returns `true` and
 * attempts to present that paywall for previewing.
 *
 * A workflow preview link supplies `workflow_id` and `preview_token` with the selected workflow variants.
 *
 * Paywall link format:
 * `{yourScheme}://rc-paywall-preview?offering_id={ID}&paywall_id={ID}`
 *
 * Example:
 * ```kotlin
 * override fun onNewIntent(intent: Intent) {
 *     super.onNewIntent(intent)
 *     Purchases.sharedInstance.presentPaywall(intent, activity = this)
 * }
 * ```
 *
 * @param intent The [Intent] received by your Activity.
 * @param activity The [Activity] to present the paywall from.
 * @return `true` if the intent was a valid Preview Paywall link and handling has begun;
 * `false` if the intent is not a valid paywall preview link.
 */
@MainThread
public fun Purchases.presentPaywall(intent: Intent, activity: Activity): Boolean {
    val presenter = PaywallPreviewPresenter(loadWorkflow = { id, token, selection ->
        WorkflowPreviewContent(
            workflow = awaitWorkflowPreview(id, token, selection),
            offerings = awaitOfferings(),
            uiConfig = awaitGetUiConfig(),
        )
    })
    return presenter.handle(
        locateOffering = { offeringId -> awaitOfferings().getOffering(offeringId) },
        intent = intent,
        activity = activity,
    )
}
