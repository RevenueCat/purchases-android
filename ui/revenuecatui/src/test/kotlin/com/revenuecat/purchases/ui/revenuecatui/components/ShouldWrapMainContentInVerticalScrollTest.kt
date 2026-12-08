package com.revenuecat.purchases.ui.revenuecatui.components

import com.revenuecat.purchases.paywalls.components.StackComponent
import com.revenuecat.purchases.paywalls.components.properties.Dimension
import com.revenuecat.purchases.paywalls.components.properties.FlexDistribution
import com.revenuecat.purchases.paywalls.components.properties.VerticalAlignment
import org.assertj.core.api.Assertions.assertThat
import org.junit.Test

internal class ShouldWrapMainContentInVerticalScrollTest {

    @Test
    fun `vertically scrolling root stack is not wrapped`() {
        val stack = previewStackComponentStyle(
            children = emptyList(),
            overflow = StackComponent.Overflow.SCROLL,
        )

        assertThat(shouldWrapMainContentInVerticalScroll(stack)).isFalse()
    }

    @Test
    fun `horizontally scrolling root stack is wrapped`() {
        val stack = previewStackComponentStyle(
            children = emptyList(),
            dimension = Dimension.Horizontal(VerticalAlignment.CENTER, FlexDistribution.START),
            overflow = StackComponent.Overflow.SCROLL,
        )

        assertThat(shouldWrapMainContentInVerticalScroll(stack)).isTrue()
    }

    @Test
    fun `non-scrolling root stack is wrapped`() {
        val stack = previewStackComponentStyle(
            children = emptyList(),
        )

        assertThat(shouldWrapMainContentInVerticalScroll(stack)).isTrue()
    }

    @Test
    fun `root stack with scrolling explicitly disabled is not wrapped`() {
        val stack = previewStackComponentStyle(
            children = emptyList(),
            overflow = StackComponent.Overflow.NONE,
        )

        assertThat(shouldWrapMainContentInVerticalScroll(stack)).isFalse()
    }

    @Test
    fun `non-stack root component is wrapped`() {
        val text = previewTextComponentStyle(text = "non-stack root")

        assertThat(shouldWrapMainContentInVerticalScroll(text)).isTrue()
    }
}
