package com.revenuecat.purchases.ui.revenuecatui.components.timeline

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.window.core.layout.WindowWidthSizeClass
import com.revenuecat.purchases.paywalls.components.PartialTimelineComponentItem
import com.revenuecat.purchases.paywalls.components.TimelineComponent
import com.revenuecat.purchases.paywalls.components.common.ComponentOverride
import com.revenuecat.purchases.paywalls.components.properties.Size
import com.revenuecat.purchases.paywalls.components.properties.SizeConstraint
import com.revenuecat.purchases.ui.revenuecatui.components.PresentedOverride
import com.revenuecat.purchases.ui.revenuecatui.components.PresentedTimelineItemPartial
import com.revenuecat.purchases.ui.revenuecatui.components.previewTextComponentStyle
import com.revenuecat.purchases.ui.revenuecatui.components.style.TimelineComponentStyle
import com.revenuecat.purchases.ui.revenuecatui.composables.OfferEligibility
import com.revenuecat.purchases.ui.revenuecatui.data.PaywallState
import com.revenuecat.purchases.ui.revenuecatui.data.testdata.TestData
import io.mockk.mockk
import org.assertj.core.api.Assertions.assertThat
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class TimelineComponentStateTest {

    private val rcPackage = TestData.Packages.monthly
    private val size = Size(width = SizeConstraint.Fit(), height = SizeConstraint.Fit())
    private val overriddenConnector = mockk<TimelineComponentStyle.ConnectorStyle>()
    private var selectedPackageInfo by mutableStateOf<PaywallState.Loaded.Components.SelectedPackageInfo?>(null)

    private fun stateWithItemOverriddenWhen(condition: ComponentOverride.Condition) = TimelineComponentState(
        initialWindowSize = WindowWidthSizeClass.COMPACT,
        initialWindowDpSize = DpSize(400.dp, 800.dp),
        style = TimelineComponentStyle(
            itemSpacing = 0,
            textSpacing = 0,
            columnGutter = 0,
            iconAlignment = TimelineComponent.IconAlignment.Title,
            visible = true,
            size = size,
            padding = PaddingValues(0.dp),
            margin = PaddingValues(0.dp),
            items = listOf(
                TimelineComponentStyle.ItemStyle(
                    title = previewTextComponentStyle("title"),
                    visible = true,
                    description = null,
                    icon = mockk(),
                    connector = null,
                    rcPackage = rcPackage,
                    tabIndex = null,
                    overrides = listOf(
                        PresentedOverride(
                            conditions = listOf(condition),
                            properties = PresentedTimelineItemPartial(
                                partial = PartialTimelineComponentItem(visible = false),
                                connectorStyle = overriddenConnector,
                            ),
                        ),
                    ),
                ),
            ),
            // The timeline itself is outside the package, so only the item can be selected.
            rcPackage = null,
            tabIndex = null,
            overrides = emptyList(),
        ),
        selectedPackageInfoProvider = { selectedPackageInfo },
        selectedTabIndexProvider = { 0 },
        selectedOfferEligibilityProvider = { OfferEligibility.Ineligible },
    )

    @Test
    fun `item applies its selected override when its package gets selected`() {
        val state = stateWithItemOverriddenWhen(ComponentOverride.Condition.Selected)
        assertThat(state.items.single().visible).isTrue()
        assertThat(state.items.single().connector).isNull()

        // Writing outside a snapshot leaves a pending notification that breaks Compose tests in the same process.
        Snapshot.withMutableSnapshot {
            selectedPackageInfo = PaywallState.Loaded.Components.SelectedPackageInfo(
                rcPackage = rcPackage,
                uniqueId = rcPackage.identifier,
                offerEligibility = OfferEligibility.Ineligible,
            )
        }

        assertThat(state.items.single().visible).isFalse()
        assertThat(state.items.single().connector).isSameAs(overriddenConnector)
    }

    @Test
    fun `item applies its window size override when the window changes`() {
        val state = stateWithItemOverriddenWhen(ComponentOverride.Condition.Expanded)
        assertThat(state.items.single().visible).isTrue()
        assertThat(state.items.single().connector).isNull()

        Snapshot.withMutableSnapshot { state.update(windowSize = WindowWidthSizeClass.EXPANDED) }

        assertThat(state.items.single().visible).isFalse()
        assertThat(state.items.single().connector).isSameAs(overriddenConnector)
    }
}
