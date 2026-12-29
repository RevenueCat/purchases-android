package com.revenuecat.purchases.ui.revenuecatui

import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.revenuecat.purchases.PurchasesError
import com.revenuecat.purchases.PurchasesErrorCode
import com.revenuecat.purchases.ui.revenuecatui.data.testdata.MockViewModel
import com.revenuecat.purchases.ui.revenuecatui.data.testdata.TestData
import com.revenuecat.purchases.ui.revenuecatui.helpers.TestTag
import io.mockk.every
import io.mockk.spyk
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
class PaywallActionErrorDialogTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun `pending purchase explains that access follows approval`() {
        showPaywall(PurchasesErrorCode.PaymentPendingError)

        composeTestRule
            .onNodeWithText("Your payment is pending. You'll get access once it's approved.")
            .assertIsDisplayed()
        composeTestRule.onNodeWithText(PurchasesErrorCode.PaymentPendingError.description).assertDoesNotExist()
        composeTestRule.onNodeWithTag(TestTag.ERROR_DIALOG_ICON).assertDoesNotExist()
    }

    @Test
    @Config(qualifiers = "de")
    fun `pending purchase message is localized`() {
        showPaywall(PurchasesErrorCode.PaymentPendingError)

        composeTestRule
            .onNodeWithText("Deine Zahlung ist ausstehend. Du erhältst Zugriff, sobald sie genehmigt wurde.")
            .assertIsDisplayed()
    }

    @Test
    @Config(qualifiers = "en-rUS")
    fun `pending purchase message and button follow the preferred UI locale override`() {
        showPaywall(PurchasesErrorCode.PaymentPendingError, localeOverride = "ar")

        composeTestRule
            .onNodeWithText("دفعتك قيد الانتظار. ستحصل على الوصول بمجرد الموافقة عليها.")
            .assertIsDisplayed()
        composeTestRule.onNodeWithText("نعم").assertIsDisplayed()
    }

    @Test
    @Config(qualifiers = "en-rUS")
    fun `pending purchase message is Traditional Chinese for a zh-Hant override`() {
        showPaywall(PurchasesErrorCode.PaymentPendingError, localeOverride = "zh-Hant")

        composeTestRule.onNodeWithText("您的付款正在處理中。核准後即可使用。").assertIsDisplayed()
    }

    @Test
    @Config(qualifiers = "en-rUS")
    fun `pending purchase message is Traditional Chinese for a zh-Hant-TW override`() {
        showPaywall(PurchasesErrorCode.PaymentPendingError, localeOverride = "zh-Hant-TW")

        composeTestRule.onNodeWithText("您的付款正在處理中。核准後即可使用。").assertIsDisplayed()
    }

    @Test
    fun `other purchase errors keep their description`() {
        showPaywall(PurchasesErrorCode.StoreProblemError)

        composeTestRule.onNodeWithText(PurchasesErrorCode.StoreProblemError.description).assertIsDisplayed()
        composeTestRule.onNodeWithTag(TestTag.ERROR_DIALOG_ICON).assertIsDisplayed()
    }

    private fun showPaywall(errorCode: PurchasesErrorCode, localeOverride: String? = null) {
        // Loaded paywalls can contain animations that are unrelated to the dialog.
        composeTestRule.mainClock.autoAdvance = false
        val viewModel = spyk(MockViewModel(offering = TestData.template1Offering)) {
            every { actionError } returns mutableStateOf(PurchasesError(errorCode))
            every { preferredUILocaleOverride } returns localeOverride
        }
        composeTestRule.setContent {
            InternalPaywall(PaywallOptions.Builder(dismissRequest = {}).build(), viewModel)
        }
        composeTestRule.mainClock.advanceTimeBy(1_000)
    }
}
