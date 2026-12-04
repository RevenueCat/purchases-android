@file:OptIn(InternalRevenueCatAPI::class)

package com.revenuecat.paywallfixtures

import com.revenuecat.purchases.InternalRevenueCatAPI
import com.revenuecat.purchases.ui.revenuecatui.PaywallOptions

internal fun PaywallOptions.Builder.injectWorkflow(request: PaywallRequest): PaywallOptions.Builder =
    injectedWorkflow(request.workflow, request.offerings, request.uiConfig)
