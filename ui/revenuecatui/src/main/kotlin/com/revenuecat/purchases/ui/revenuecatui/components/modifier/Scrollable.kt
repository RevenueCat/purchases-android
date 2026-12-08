@file:JvmSynthetic

package com.revenuecat.purchases.ui.revenuecatui.components.modifier

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.Modifier
import com.revenuecat.purchases.ui.revenuecatui.extensions.conditional

@JvmSynthetic
internal fun Modifier.scrollable(
    scrollState: ScrollState,
    scrollOrientation: Orientation,
    fillViewport: Boolean = false,
): Modifier = when (scrollOrientation) {
    // Compose scroll modifiers remove the maximum along their axis and keep the minimum.
    Orientation.Vertical -> conditional(fillViewport) { fillMaxHeight() }.verticalScroll(scrollState)
    Orientation.Horizontal -> conditional(fillViewport) { fillMaxWidth() }.horizontalScroll(scrollState)
}
