package com.revenuecat.purchases.ui.revenuecatui.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.AbsoluteAlignment
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.revenuecat.purchases.InternalRevenueCatAPI
import com.revenuecat.purchases.paywalls.components.PackageComponent
import com.revenuecat.purchases.paywalls.components.PartialStickyFooterComponent
import com.revenuecat.purchases.paywalls.components.common.Background
import com.revenuecat.purchases.paywalls.components.properties.ColorInfo
import com.revenuecat.purchases.paywalls.components.properties.Dimension
import com.revenuecat.purchases.paywalls.components.properties.FlexDistribution
import com.revenuecat.purchases.paywalls.components.properties.HorizontalAlignment
import com.revenuecat.purchases.paywalls.components.properties.Size
import com.revenuecat.purchases.paywalls.components.properties.SizeConstraint.Fill
import com.revenuecat.purchases.paywalls.components.properties.SizeConstraint.Fixed
import com.revenuecat.purchases.paywalls.components.properties.ColorScheme
import com.revenuecat.purchases.paywalls.components.StackComponent
import com.revenuecat.purchases.paywalls.components.StickyFooterComponent
import com.revenuecat.purchases.paywalls.components.common.ComponentOverride
import com.revenuecat.purchases.ui.revenuecatui.data.PaywallState
import com.revenuecat.purchases.ui.revenuecatui.data.testdata.TestData
import com.revenuecat.purchases.ui.revenuecatui.helpers.captureToImageCompat
import com.revenuecat.purchases.ui.revenuecatui.helpers.FakePaywallState
import org.assertj.core.api.Assertions.assertThat
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowPixelCopy

@OptIn(InternalRevenueCatAPI::class)
@RunWith(AndroidJUnit4::class)
internal class OverlayLayoutFooterTests {
    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun `split columns follow layout direction and pad only their outer edges`() {
        val leading = StickyFooterComponent.Layout.SPLIT_LEADING
        val trailing = StickyFooterComponent.Layout.SPLIT_TRAILING
        val cases = listOf(
            Triple(leading, LayoutDirection.Ltr, "footer"),
            Triple(trailing, LayoutDirection.Ltr, "body"),
            Triple(leading, LayoutDirection.Rtl, "body"),
            Triple(trailing, LayoutDirection.Rtl, "footer"),
        )
        val states = cases.map { (layout) ->
            FakePaywallState(stickyFooter = StickyFooterComponent(StackComponent(emptyList()), layout = layout))
        }
        val insets = WindowInsets(left = 24, top = 0, right = 36, bottom = 0)
        var index by mutableIntStateOf(0)
        composeTestRule.setContent {
            val (layout, direction) = cases[index]
            CompositionLocalProvider(LocalLayoutDirection provides direction) {
                OverlayLayout(states[index], Modifier.fillMaxSize(), hasFooter = true) {
                    SplitInsetColumn(layout, insets, isFooter = false, tag = "body")
                    SplitInsetColumn(layout, insets, isFooter = true, tag = "footer")
                }
            }
        }
        for ((case, expected) in cases.withIndex()) {
            composeTestRule.runOnIdle { index = case }
            val leftTag = expected.third
            val rightTag = if (leftTag == "body") "footer" else "body"
            val left = bounds(leftTag)
            val right = bounds(rightTag)
            assertThat(left.width).isEqualTo(right.width)
            assertThat(left.height).isEqualTo(right.height)
            assertThat(left.right).isEqualTo(right.left)
            assertThat(bounds("${leftTag}Left").left).isEqualTo(left.left + 24f)
            assertThat(bounds("${leftTag}Right").right).isEqualTo(left.right)
            assertThat(bounds("${rightTag}Left").left).isEqualTo(right.left)
            assertThat(bounds("${rightTag}Right").right).isEqualTo(right.right - 36f)
            composeTestRule.runOnIdle { assertThat(states[case].footerHeightPx).isZero() }
        }
    }

    @Test
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    @Config(shadows = [ShadowPixelCopy::class], sdk = [26])
    fun `split footer background fills the column even when its stack fits content`() {
        val state = FakePaywallState(stickyFooter = StickyFooterComponent(
            stack = StackComponent(
                components = listOf(StackComponent(
                    components = emptyList(),
                    size = Size(width = Fill(), height = Fixed(40u)),
                    background = Background.Color(ColorScheme(light = ColorInfo.Hex(Color.Green.toArgb()))),
                )),
                dimension = Dimension.Vertical(HorizontalAlignment.CENTER, FlexDistribution.CENTER),
                background = Background.Color(ColorScheme(light = ColorInfo.Hex(Color.Red.toArgb()))),
            ),
            layout = StickyFooterComponent.Layout.SPLIT_TRAILING,
        ))
        composeTestRule.setContent { FooterColumns(state) }
        val footer = composeTestRule.onNodeWithTag("footer")
        assertThat(bounds("footer").height).isEqualTo(bounds("body").height)
        val bitmap = footer.captureToImageCompat().asAndroidBitmap()
        assertThat(bitmap.getPixel(bitmap.width / 2, 1)).isEqualTo(Color.Red.toArgb())
        assertThat(bitmap.getPixel(bitmap.width / 2, bitmap.height - 2)).isEqualTo(Color.Red.toArgb())
        assertThat(bitmap.getPixel(bitmap.width / 2, bitmap.height / 2)).isEqualTo(Color.Green.toArgb())
    }

    private fun bounds(tag: String) = composeTestRule.onNodeWithTag(tag).fetchSemanticsNode().boundsInRoot

    @Composable
    private fun SplitInsetColumn(
        layout: StickyFooterComponent.Layout,
        insets: WindowInsets,
        isFooter: Boolean,
        tag: String,
    ) {
        val size = if (isFooter) Modifier.fillMaxWidth().height(60.dp) else Modifier.fillMaxSize()
        Box(
            size.testTag(tag)
                .consumeSplitInnerHorizontalInset(layout = layout, isFooter = isFooter, windowInsets = insets),
        ) {
            Box(Modifier.fillMaxSize().windowInsetsPadding(insets)) {
                Box(Modifier.align(AbsoluteAlignment.CenterLeft).size(1.dp).testTag("${tag}Left"))
                Box(Modifier.align(AbsoluteAlignment.CenterRight).size(1.dp).testTag("${tag}Right"))
            }
        }
    }

    @Test
    fun `footer layout ignores an override mixing viewport and selected package conditions`() {
        val annual = TestData.Packages.annual
        val state = FakePaywallState(
            packages = listOf(annual),
            stickyFooter = StickyFooterComponent(
                stack = StackComponent(emptyList()),
                overrides = listOf(splitFooterAtWideViewport(
                    ComponentOverride.Condition.SelectedPackage(
                        operator = ComponentOverride.ArrayOperator.IN,
                        packages = listOf(annual.identifier),
                    ),
                )),
            ),
        )
        state.paywallBoundsDp = DpSize(800.dp, 600.dp)

        assertThat(state.selectedPackageInfo?.rcPackage).isEqualTo(annual)
        assertThat(state.footerLayout).isEqualTo(StickyFooterComponent.Layout.NORMAL)
    }

    @Test
    @Config(qualifiers = "w800dp-h600dp")
    fun `viewport changes move the footer between bottom and split without changing the selected plan`() {
        val monthly = TestData.Packages.monthly
        val annual = TestData.Packages.annual
        val state = FakePaywallState(
            components = listOf(PackageComponent(
                packageId = monthly.identifier,
                isSelectedByDefault = false,
                stack = StackComponent(emptyList()),
            )),
            packages = listOf(monthly, annual),
            addPackageComponents = false,
            stickyFooter = StickyFooterComponent(
                stack = StackComponent(listOf(PackageComponent(
                    packageId = annual.identifier,
                    isSelectedByDefault = true,
                    stack = StackComponent(emptyList(), size = Size(width = Fill(), height = Fixed(60u))),
                ))),
                overrides = listOf(splitFooterAtWideViewport()),
            ),
        )
        var width by mutableStateOf(400.dp)
        composeTestRule.setContent {
            MeasurePaywallBounds(state, Modifier.requiredSize(width, 400.dp)) {
                FooterColumns(state)
            }
        }
        for ((viewportWidth, split) in listOf(400.dp to false, 800.dp to true, 400.dp to false)) {
            composeTestRule.runOnIdle { width = viewportWidth }
            val footer = bounds("footer")
            val body = bounds("body")
            val footerHeightPx = composeTestRule.runOnIdle {
                assertThat(state.selectedPackageInfo?.rcPackage).isEqualTo(annual)
                state.footerHeightPx
            }
            if (split) {
                assertThat(footer.left).isEqualTo(body.right)
                assertThat(footer.height).isEqualTo(body.height)
                assertThat(footerHeightPx).isZero()
            } else {
                assertThat(footer.width).isEqualTo(body.width)
                assertThat(footer.bottom).isEqualTo(body.bottom)
                assertThat(footerHeightPx).isGreaterThan(0)
            }
        }
    }

    @Composable
    private fun FooterColumns(state: PaywallState.Loaded.Components) {
        OverlayLayout(state, Modifier.fillMaxSize(), hasFooter = true) {
            Box(Modifier.fillMaxSize().testTag("body"))
            ComponentView(
                style = checkNotNull(state.stickyFooter), state = state, onClick = {},
                modifier = Modifier.testTag("footer"),
            )
        }
    }

    private fun splitFooterAtWideViewport(vararg otherConditions: ComponentOverride.Condition) = ComponentOverride(
        conditions = listOf(
            ComponentOverride.Condition.WindowWidthRule(
                operator = ComponentOverride.ComparisonOperator.GREATER_THAN_OR_EQUAL,
                value = 700.0,
            ),
            *otherConditions,
        ),
        properties = PartialStickyFooterComponent(layout = StickyFooterComponent.Layout.SPLIT_TRAILING),
    )
}
