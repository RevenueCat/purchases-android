package com.revenuecat.purchases.ui.revenuecatui.components.webview

import com.revenuecat.purchases.paywalls.components.ButtonComponent
import com.revenuecat.purchases.ui.revenuecatui.components.PaywallAction
import com.revenuecat.purchases.ui.revenuecatui.utils.URLOpeningMethod
import org.assertj.core.api.Assertions.assertThat
import org.junit.Test

class WebViewOpenUrlActionTest {

    @Test
    fun `maps each open method to the URL button action with the same method`() {
        listOf(
            URLOpeningMethod.EXTERNAL_BROWSER to ButtonComponent.UrlMethod.EXTERNAL_BROWSER,
            URLOpeningMethod.IN_APP_BROWSER to ButtonComponent.UrlMethod.IN_APP_BROWSER,
            URLOpeningMethod.DEEP_LINK to ButtonComponent.UrlMethod.DEEP_LINK,
        ).forEach { (openingMethod, buttonMethod) ->
            val destination = webViewOpenUrlAction("https://example.org/terms", openingMethod).destination

            assertThat(destination)
                .describedAs("$openingMethod")
                .isEqualTo(PaywallAction.External.NavigateTo.Destination.Url("https://example.org/terms", buttonMethod))
        }
    }
}
