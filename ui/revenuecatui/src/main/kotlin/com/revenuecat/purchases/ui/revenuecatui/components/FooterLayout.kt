package com.revenuecat.purchases.ui.revenuecatui.components

import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.only
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.DpSize
import com.revenuecat.purchases.paywalls.components.StickyFooterComponent
import com.revenuecat.purchases.paywalls.components.common.ComponentOverride.Condition
import com.revenuecat.purchases.ui.revenuecatui.components.style.StickyFooterComponentStyle
import com.revenuecat.purchases.ui.revenuecatui.composables.OfferEligibility

internal val StickyFooterComponent.Layout.isSplit: Boolean
    get() = this == StickyFooterComponent.Layout.SPLIT_LEADING || this == StickyFooterComponent.Layout.SPLIT_TRAILING

internal fun Condition.isFooterViewportCondition(): Boolean = when (this) {
    Condition.Compact,
    Condition.Medium,
    Condition.Expanded,
    is Condition.WindowWidthRule,
    is Condition.WindowHeightRule,
    is Condition.WindowAspectRatioRule,
    -> true
    else -> false
}

internal fun StickyFooterComponentStyle.resolveLayout(
    screenCondition: ScreenCondition,
    windowDpSize: DpSize?,
): StickyFooterComponent.Layout = overrides.buildPresentedPartial(
    windowSize = screenCondition,
    offerEligibility = { OfferEligibility.Ineligible },
    state = { ComponentViewState.DEFAULT },
    conditionContext = ConditionContext(
        selectedPackageId = { null },
        customVariables = emptyMap(),
        windowDpSize = windowDpSize,
    ),
)?.layout ?: layout

/** Keeps a split column's content clear of the window edge without padding its shared edge. */
internal fun Modifier.consumeSplitInnerHorizontalInset(
    layout: StickyFooterComponent.Layout,
    isFooter: Boolean,
    windowInsets: WindowInsets,
): Modifier {
    val innerSide = when (layout) {
        StickyFooterComponent.Layout.SPLIT_LEADING -> if (isFooter) WindowInsetsSides.End else WindowInsetsSides.Start
        StickyFooterComponent.Layout.SPLIT_TRAILING -> if (isFooter) WindowInsetsSides.Start else WindowInsetsSides.End
        else -> return this
    }
    return consumeWindowInsets(windowInsets.only(innerSide))
}
