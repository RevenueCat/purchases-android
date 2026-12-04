@file:OptIn(InternalRevenueCatAPI::class)

package com.revenuecat.paywallfixtures

import com.revenuecat.purchases.InternalRevenueCatAPI
import com.revenuecat.purchases.ui.revenuecatui.PaywallOptions

/** Releases before 10.27.0 take one offering, so steps that use another offering cannot be shown. */
internal fun PaywallOptions.Builder.injectWorkflow(request: PaywallRequest): PaywallOptions.Builder =
    injectedWorkflow(request.workflow, request.offerings.current, request.uiConfig)
