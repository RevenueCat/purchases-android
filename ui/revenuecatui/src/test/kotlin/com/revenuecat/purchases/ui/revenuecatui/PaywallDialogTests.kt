package com.revenuecat.purchases.ui.revenuecatui

import android.widget.LinearLayout
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.isToggleable
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.revenuecat.purchases.CacheFetchPolicy
import com.revenuecat.purchases.CustomerInfo
import com.revenuecat.purchases.InternalRevenueCatAPI
import com.revenuecat.purchases.common.offlineentitlements.ProductEntitlementMapping
import com.revenuecat.purchases.interfaces.ReceiveCustomerInfoCallback
import com.revenuecat.purchases.Offering
import com.revenuecat.purchases.Package
import com.revenuecat.purchases.DangerousSettings
import com.revenuecat.purchases.Purchases
import com.revenuecat.purchases.PurchasesAreCompletedBy
import com.revenuecat.purchases.paywalls.components.ButtonComponent
import com.revenuecat.purchases.paywalls.components.PackageComponent
import com.revenuecat.purchases.paywalls.components.PartialTextComponent
import com.revenuecat.purchases.paywalls.components.StackComponent
import com.revenuecat.purchases.paywalls.components.StickyFooterComponent
import com.revenuecat.purchases.paywalls.components.TabControlComponent
import com.revenuecat.purchases.paywalls.components.TabControlToggleComponent
import com.revenuecat.purchases.paywalls.components.TabsComponent
import com.revenuecat.purchases.paywalls.components.TextComponent
import com.revenuecat.purchases.paywalls.components.common.Background
import com.revenuecat.purchases.paywalls.components.common.ComponentOverride
import com.revenuecat.purchases.paywalls.components.common.ComponentsConfig
import com.revenuecat.purchases.paywalls.components.common.LocaleId
import com.revenuecat.purchases.paywalls.components.common.LocalizationData
import com.revenuecat.purchases.paywalls.components.common.LocalizationKey
import com.revenuecat.purchases.paywalls.components.common.PaywallComponentsConfig
import com.revenuecat.purchases.paywalls.components.common.PaywallComponentsData
import com.revenuecat.purchases.paywalls.components.properties.ColorInfo
import com.revenuecat.purchases.paywalls.components.properties.ColorScheme
import com.revenuecat.purchases.common.workflows.WorkflowResolution
import com.revenuecat.purchases.ui.revenuecatui.data.testdata.TestData
import com.revenuecat.purchases.ui.revenuecatui.helpers.UiConfig
import com.revenuecat.purchases.ui.revenuecatui.helpers.nonEmptyMapOf
import com.revenuecat.purchases.ui.revenuecatui.data.PaywallState
import com.revenuecat.purchases.ui.revenuecatui.data.PaywallViewModel
import com.revenuecat.purchases.withPresentedCheckpointIdentifier
import io.mockk.Runs
import io.mockk.coEvery
import io.mockk.every
import io.mockk.just
import io.mockk.mockk
import io.mockk.mockkObject
import io.mockk.unmockkAll
import org.assertj.core.api.Assertions.assertThat
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.net.URL

@RunWith(AndroidJUnit4::class)
class PaywallDialogTests {

    @get:Rule
    val composeTestRule = createComposeRule()

    private val defaultLocale = LocaleId("en_US")
    private val mockPurchases = mockk<Purchases>()

    @Before
    @OptIn(InternalRevenueCatAPI::class)
    fun setUp() {
        mockkObject(Purchases)
        every { mockPurchases.getCustomerInfo(CacheFetchPolicy.CACHE_ONLY, any()) } just Runs
        every { Purchases.sharedInstance } returns mockPurchases
        every { mockPurchases.internalCpManagerSlot } returns null
        every { mockPurchases.purchasesAreCompletedBy } returns PurchasesAreCompletedBy.REVENUECAT
        every { mockPurchases.storefrontCountryCode } returns "US"
        every { mockPurchases.preferredUILocaleOverride } returns null
        every { mockPurchases.track(any()) } just Runs
        every { mockPurchases.currentConfiguration } returns mockk {
            every { dangerousSettings } returns DangerousSettings()
        }
        coEvery { mockPurchases.resolveWorkflowForPresentation(any()) } returns WorkflowResolution.NoWorkflow
    }

    @After
    fun tearDown() {
        unmockkAll()
    }

    @Test
    fun `exit offer handoff completes once after the last dialog is removed`() {
        val dismissals = mutableListOf<Boolean>()
        val origin = OfferingSelection.IdAndPresentedOfferingContext("origin", null)
        val exit = OfferingSelection.IdAndPresentedOfferingContext("exit", null)
        val finalExit = OfferingSelection.IdAndPresentedOfferingContext("final-exit", null)
        val presentation = PaywallDialogPresentation()
        presentation.open(origin)
        presentation.exitOfferDismissalHandoff.stage { dismissals += it }

        presentation.queueExitOffer(exit)
        presentation.dialogRemoved()
        presentation.showExitOffer(exit)
        presentation.dialogRemoved()
        presentation.queueExitOffer(finalExit)
        presentation.dialogRemoved()
        presentation.showExitOffer(finalExit)
        assertThat(presentation.isExitOffer).isTrue()
        assertThat(dismissals).isEmpty()

        presentation.dismiss()
        presentation.dialogRemoved()
        presentation.dialogRemoved()
        assertThat(presentation.isExitOffer).isFalse()
        assertThat(dismissals).containsExactly(true)
    }

    @Test
    @OptIn(InternalRevenueCatAPI::class)
    fun `only a restore granting new exit offer access suppresses the follow-up`() {
        val offering = TestData.template1Offering
        val product = offering.availablePackages.first().product.id
        every { mockPurchases.internalProductEntitlementMapping() } returns ProductEntitlementMapping(
            mapOf(product to ProductEntitlementMapping.Mapping(product, null, listOf("pro"))),
        )
        val after = mockk<CustomerInfo> { every { entitlements.active } returns mapOf("pro" to mockk()) }
        for (alreadyActive in listOf(false, true)) {
            val before = mockk<CustomerInfo> {
                every { entitlements.active } returns if (alreadyActive) mapOf("pro" to mockk()) else emptyMap()
            }
            every { mockPurchases.getCustomerInfo(CacheFetchPolicy.CACHE_ONLY, any()) } answers {
                secondArg<ReceiveCustomerInfoCallback>().onReceived(before)
            }
            val presentation = PaywallDialogPresentation()
            val followUps = mutableListOf<Boolean>()
            presentation.exitOfferDismissalHandoff.stage { followUps += it }
            val exit = OfferingSelection.OfferingType(offering)
            presentation.queueExitOffer(exit)
            presentation.showExitOffer(exit)
            presentation.exitOfferOutcomeObserver!!.invoke(after, false, offering)
            presentation.dismiss()
            assertThat(followUps).isEmpty()
            presentation.dialogRemoved()
            presentation.dialogRemoved()
            assertThat(followUps).containsExactly(alreadyActive)
        }
    }

    @Test
    fun `skipping an exit offer completes the handoff once after the original dialog is removed`() {
        var dismissals = 0
        val presentation = PaywallDialogPresentation()
        presentation.open(OfferingSelection.IdAndPresentedOfferingContext("origin", null))
        presentation.exitOfferDismissalHandoff.stage { dismissals++ }
        presentation.queueExitOffer(OfferingSelection.IdAndPresentedOfferingContext("exit", null))
        presentation.dialogRemoved()
        assertThat(dismissals).isZero()

        presentation.skipExitOffer()
        presentation.skipExitOffer()
        assertThat(dismissals).isEqualTo(1)
    }

    @Test
    fun `PaywallDialog dismisses after toggling sticky footer control on first presentation`() {
        var dismissCount = 0

        composeTestRule.setContent {
            PaywallDialog(
                PaywallDialogOptions.Builder()
                    .setOffering(fakeOffering())
                    .setDismissRequest { dismissCount++ }
                    .build(),
            )
        }

        with(composeTestRule) {
            onNode(isToggleable())
                .assertIsOn()
                .performClick()
                .assertIsOff()

            onNodeWithText("Close")
                .performClick()
        }

        composeTestRule.waitForIdle()

        assertThat(dismissCount).isEqualTo(1)
    }

    @OptIn(InternalRevenueCatAPI::class)
    @Test
    fun `two paywalls under the same owner keep their entry checkpoints`() {
        val offering = fakeOffering()
        fun options(checkpoint: String) = PaywallOptions.Builder(dismissRequest = {})
            .setOffering(offering.withPresentedCheckpointIdentifier(checkpoint, traceId = null))
            .build()
        val settings = options("settings")
        val profile = options("profile")
        val secondOptions = mutableStateOf(settings)
        lateinit var first: PaywallViewModel
        lateinit var second: PaywallViewModel

        composeTestRule.setContent {
            AndroidView(factory = { context ->
                LinearLayout(context).apply {
                    fun mount(options: () -> PaywallOptions, observe: (PaywallViewModel) -> Unit) {
                        addView(ComposeView(context).apply {
                            setContent { observe(getPaywallViewModel(options())) }
                        })
                    }
                    mount({ settings }) { first = it }
                    mount({ secondOptions.value }) { second = it }
                }
            })
        }
        fun checkpoint(model: PaywallViewModel) =
            (model.state.value as? PaywallState.Loaded)?.offering?.presentedOfferingContext?.checkpointIdentifier
        composeTestRule.waitForIdle()
        composeTestRule.waitUntil { checkpoint(first) == "settings" && checkpoint(second) == "settings" }

        assertThat(settings).isNotEqualTo(profile)
        composeTestRule.runOnIdle { secondOptions.value = profile }
        composeTestRule.waitForIdle()
        composeTestRule.waitUntil { checkpoint(second) == "profile" }
        assertThat(first).isNotSameAs(second)
        assertThat(checkpoint(first)).isEqualTo("settings")
    }

    private fun fakeOffering(): Offering {
        val closeKey = LocalizationKey("close")

        val monthly = TestData.Packages.monthly
        val annual = TestData.Packages.annual

        val rootStack = StackComponent(
            components = listOf(
                ButtonComponent(
                    action = ButtonComponent.Action.NavigateBack,
                    stack = StackComponent(
                        components = listOf(
                            textComponent(closeKey),
                        ),
                    ),
                ),
            ),
        )

        val tabs = TabsComponent(
            tabs = listOf(
                tab(id = "monthly", pkg = monthly),
                tab(id = "annual", pkg = annual),
            ),
            control = TabsComponent.TabControl.Toggle(
                stack = StackComponent(
                    components = listOf(
                        TabControlToggleComponent(
                            defaultValue = true,
                            thumbColorOn = solidColorScheme(Color.White),
                            thumbColorOff = solidColorScheme(Color.White),
                            trackColorOn = solidColorScheme(Color(0xFF48BF21)),
                            trackColorOff = solidColorScheme(Color(0xFF9294AB)),
                        ),
                    ),
                ),
            ),
            defaultTabId = "annual",
        )

        val data = PaywallComponentsData(
            id = "paywall_id",
            templateName = "template",
            assetBaseURL = URL("https://assets.pawwalls.com"),
            componentsConfig = ComponentsConfig(
                base = PaywallComponentsConfig(
                    stack = rootStack,
                    background = Background.Color(solidColorScheme(Color.White)),
                    stickyFooter = StickyFooterComponent(stack = StackComponent(components = listOf(tabs))),
                ),
            ),
            componentsLocalizations = nonEmptyMapOf(
                defaultLocale to nonEmptyMapOf(
                    closeKey to LocalizationData.Text("Close"),
                    monthly.unselectedLocalizationKey to monthly.unselectedLocalizedText,
                    monthly.selectedLocalizationKey to monthly.selectedLocalizedText,
                    annual.unselectedLocalizationKey to annual.unselectedLocalizedText,
                    annual.selectedLocalizationKey to annual.selectedLocalizedText,
                ),
            ),
            defaultLocaleIdentifier = defaultLocale,
        )

        return Offering(
            identifier = "offering-id",
            serverDescription = "description",
            metadata = emptyMap(),
            availablePackages = listOf(monthly, annual),
            paywallComponents = Offering.PaywallComponents(UiConfig(), data),
        )
    }

    private fun tab(id: String, pkg: Package): TabsComponent.Tab =
        TabsComponent.Tab(
            id = id,
            stack = StackComponent(
                components = listOf(
                    TabControlComponent,
                    packageComponent(pkg = pkg),
                ),
            ),
        )

    private fun packageComponent(pkg: Package): PackageComponent =
        PackageComponent(
            packageId = pkg.identifier,
            isSelectedByDefault = true,
            stack = StackComponent(
                components = listOf(
                    textComponent(
                        text = pkg.unselectedLocalizationKey,
                        selectedText = pkg.selectedLocalizationKey,
                    ),
                ),
            ),
        )

    private fun textComponent(
        text: LocalizationKey,
        selectedText: LocalizationKey? = null,
    ): TextComponent =
        TextComponent(
            text = text,
            color = solidColorScheme(Color.Black),
            overrides = listOfNotNull(
                selectedText?.let { selected ->
                    ComponentOverride(
                        conditions = listOf(ComponentOverride.Condition.Selected),
                        properties = PartialTextComponent(text = selected),
                    )
                },
            ),
        )

    private fun solidColorScheme(color: Color): ColorScheme =
        ColorScheme(ColorInfo.Hex(color.toArgb()))

    private val Package.selectedLocalizedText: LocalizationData.Text
        get() = LocalizationData.Text("${identifier}_selected")

    private val Package.selectedLocalizationKey: LocalizationKey
        get() = LocalizationKey("${identifier}_selected")

    private val Package.unselectedLocalizedText: LocalizationData.Text
        get() = LocalizationData.Text(identifier)

    private val Package.unselectedLocalizationKey: LocalizationKey
        get() = LocalizationKey(identifier)
}
