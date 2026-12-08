package com.revenuecat.purchases.ui.revenuecatui.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.ScrollAxisRange
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.SemanticsPropertyKey
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.revenuecat.purchases.paywalls.components.PartialStackComponent
import com.revenuecat.purchases.paywalls.components.StackComponent
import com.revenuecat.purchases.paywalls.components.StickyFooterComponent
import com.revenuecat.purchases.paywalls.components.common.ComponentOverride
import com.revenuecat.purchases.paywalls.components.properties.Dimension
import com.revenuecat.purchases.paywalls.components.properties.FlexDistribution
import com.revenuecat.purchases.paywalls.components.properties.HorizontalAlignment
import com.revenuecat.purchases.paywalls.components.properties.Size
import com.revenuecat.purchases.paywalls.components.properties.SizeConstraint.Fill
import com.revenuecat.purchases.paywalls.components.properties.SizeConstraint.Fixed
import com.revenuecat.purchases.paywalls.components.properties.TwoDimensionalAlignment
import com.revenuecat.purchases.paywalls.components.properties.VerticalAlignment
import com.revenuecat.purchases.ui.revenuecatui.data.PaywallState
import com.revenuecat.purchases.ui.revenuecatui.helpers.FakePaywallState
import org.assertj.core.api.Assertions.assertThat
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
internal class SplitFooterScrollTests {
    @get:Rule
    val composeTestRule = createComposeRule()

    private val horizontalAxis = SemanticsProperties.HorizontalScrollAxisRange
    private val verticalAxis = SemanticsProperties.VerticalScrollAxisRange

    @Test
    fun `Z-layer split footer scrolls vertically by default`() {
        setFooterContent()
        assertScroll(verticalAxis)
    }

    @Test
    fun `width rule enables Z-layer footer scrolling from explicit no-scroll`() {
        val state = setFooterContent(
            overflow = StackComponent.Overflow.NONE,
            wideOverride = PartialStackComponent(overflow = StackComponent.Overflow.SCROLL),
        )
        assertNoVerticalScroll()
        resize(state, width = 800)
        assertScroll(verticalAxis)
        resize(state, width = 390)
        assertNoVerticalScroll()
    }

    @Test
    fun `width rule disables Z-layer footer scrolling and restores it when unmatched`() {
        val state = setFooterContent(
            overflow = StackComponent.Overflow.SCROLL,
            wideOverride = PartialStackComponent(overflow = StackComponent.Overflow.NONE),
        )
        assertScroll(verticalAxis)
        resize(state, width = 800)
        assertNoVerticalScroll()
        resize(state, width = 390)
        assertScroll(verticalAxis)
    }

    @Test
    fun `authored scrolling follows the dimension override without an overflow override`() {
        val state = setFooterContent(
            overflow = StackComponent.Overflow.SCROLL,
            dimension = Dimension.Horizontal(VerticalAlignment.CENTER, FlexDistribution.START),
            wideOverride = PartialStackComponent(
                dimension = Dimension.Vertical(HorizontalAlignment.CENTER, FlexDistribution.START),
            ),
        )

        val horizontalScroll = scrollNode(horizontalAxis)
        horizontalScroll.performSemanticsAction(SemanticsActions.ScrollBy) { scrollBy -> scrollBy(150f, 0f) }
        assertThat(horizontalScroll.fetchSemanticsNode().config[horizontalAxis].value()).isEqualTo(150f)

        resize(state, width = 500)
        assertThat(horizontalScroll.fetchSemanticsNode().config[horizontalAxis].value()).isEqualTo(150f)

        resize(state, width = 800)
        assertScroll(verticalAxis)
        assertThat(scrollNode(verticalAxis).fetchSemanticsNode().config[verticalAxis].value()).isZero()

        resize(state, width = 390)
        assertScroll(horizontalAxis)
        assertThat(horizontalScroll.fetchSemanticsNode().config[horizontalAxis].value()).isZero()
    }

    @Test
    fun `explicit horizontal scrolling from a rule stays horizontal`() {
        val state = setFooterContent(
            dimension = Dimension.Horizontal(VerticalAlignment.CENTER, FlexDistribution.START),
            wideOverride = PartialStackComponent(overflow = StackComponent.Overflow.SCROLL),
        )
        resize(state, width = 800)
        assertNoVerticalScroll()
        assertScroll(horizontalAxis)
    }

    private fun scrollNode(axis: SemanticsPropertyKey<ScrollAxisRange>) =
        composeTestRule.onNode(SemanticsMatcher.keyIsDefined(axis))

    private fun assertScroll(axis: SemanticsPropertyKey<ScrollAxisRange>) {
        assertThat(scrollNode(axis).fetchSemanticsNode().config[axis].maxValue()).isGreaterThan(0f)
    }

    private fun assertNoVerticalScroll() {
        scrollNode(verticalAxis).assertDoesNotExist()
    }

    private fun resize(state: PaywallState.Loaded.Components, width: Int) {
        composeTestRule.runOnIdle { state.paywallBoundsDp = DpSize(width.dp, 400.dp) }
    }

    private fun setFooterContent(
        overflow: StackComponent.Overflow? = null,
        dimension: Dimension = Dimension.ZLayer(TwoDimensionalAlignment.CENTER),
        wideOverride: PartialStackComponent? = null,
    ): PaywallState.Loaded.Components {
        val state = FakePaywallState(stickyFooter = StickyFooterComponent(
            stack = StackComponent(
                components = listOf(StackComponent(
                    components = emptyList(),
                    size = when {
                        wideOverride?.dimension != null -> Size(width = Fixed(1600u), height = Fixed(1600u))
                        dimension is Dimension.Horizontal -> Size(width = Fixed(1600u), height = Fixed(80u))
                        else -> Size(width = Fill(), height = Fixed(1600u))
                    },
                )),
                dimension = dimension,
                overflow = overflow,
                overrides = wideOverride?.let {
                    listOf(ComponentOverride(
                        conditions = listOf(ComponentOverride.Condition.WindowWidthRule(
                            operator = ComponentOverride.ComparisonOperator.GREATER_THAN_OR_EQUAL,
                            value = 600.0,
                        )),
                        properties = it,
                    ))
                }.orEmpty(),
            ),
            layout = StickyFooterComponent.Layout.SPLIT_TRAILING,
        ))
        state.paywallBoundsDp = DpSize(390.dp, 400.dp)
        composeTestRule.setContent {
            Box(Modifier.size(390.dp, 400.dp)) {
                ComponentView(style = checkNotNull(state.stickyFooter), state = state, onClick = {})
            }
        }
        return state
    }
}
