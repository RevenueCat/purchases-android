@file:JvmSynthetic

package com.revenuecat.purchases.ui.revenuecatui.components.header

import androidx.compose.foundation.gestures.Orientation
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.revenuecat.purchases.ui.revenuecatui.components.PaywallAction
import com.revenuecat.purchases.ui.revenuecatui.components.stack.StackComponentView
import com.revenuecat.purchases.ui.revenuecatui.components.style.HeaderComponentStyle
import com.revenuecat.purchases.ui.revenuecatui.data.PaywallState
import com.revenuecat.purchases.ui.revenuecatui.helpers.PaywallComponentInteractionTracker

@Suppress("LongParameterList")
@Composable
internal fun HeaderComponentView(
    style: HeaderComponentStyle,
    state: PaywallState.Loaded.Components,
    clickHandler: suspend (PaywallAction) -> Unit,
    componentInteractionTracker: PaywallComponentInteractionTracker,
    modifier: Modifier = Modifier,
    ancestorScrollOrientations: Set<Orientation> = emptySet(),
) {
    StackComponentView(
        style = style.stackComponentStyle,
        state = state,
        clickHandler = clickHandler,
        componentInteractionTracker = componentInteractionTracker,
        modifier = modifier,
        ancestorScrollOrientations = ancestorScrollOrientations,
    )
}
