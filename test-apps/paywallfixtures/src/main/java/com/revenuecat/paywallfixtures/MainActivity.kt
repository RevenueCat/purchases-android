@file:OptIn(InternalRevenueCatAPI::class)

package com.revenuecat.paywallfixtures

import android.content.Context
import android.content.res.Configuration
import android.os.Bundle
import android.util.Log
import android.view.ContextThemeWrapper
import android.view.View
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.SemanticsPropertyReceiver
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTag
import androidx.compose.ui.semantics.testTagsAsResourceId
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.revenuecat.purchases.InternalRevenueCatAPI
import com.revenuecat.purchases.Purchases
import com.revenuecat.purchases.ui.revenuecatui.Paywall
import com.revenuecat.purchases.ui.revenuecatui.PaywallOptions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private const val REQUEST_EXTRA = "PAYWALL_REQUEST"
private const val READY_TAG = "snapshot-ready"
private const val FAILED_TAG = "snapshot-failed"
internal const val LOG_TAG = "PaywallFixtures"

/** Frames to wait after the paywall enters composition, so its loading state has been replaced on screen. */
private const val SETTLE_FRAMES = 3

/**
 * Renders the one paywall named by the `PAYWALL_REQUEST` intent extra and nothing else. A driver outside the app
 * takes the screenshots and taps; the app only reports, through the `snapshot-ready` or `snapshot-failed` node,
 * that the paywall is on screen or why it is not.
 */
class MainActivity : ComponentActivity() {

    @OptIn(ExperimentalComposeUiApi::class)
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val source = intent.getStringExtra(REQUEST_EXTRA)
        setContent {
            val result by produceState<Result<PaywallRequest>?>(initialValue = null, source) {
                value = withContext(Dispatchers.IO) { runCatching { loadRequest(applicationContext, source) } }
                    .onSuccess { request ->
                        Purchases.sharedInstance.overridePreferredUILocale(request.options.locale.toLanguageTag())
                        request.options.storefront?.let(::overrideStorefront)
                    }
            }
            Box(Modifier.fillMaxSize().semantics { testTagsAsResourceId = true }) {
                result?.fold(
                    onSuccess = { FixturePaywall(it) },
                    onFailure = { FailedMarker(it.toString()) },
                )
            }
        }
    }
}

private suspend fun loadRequest(context: Context, source: String?): PaywallRequest =
    decodePaywallRequest(readRequestText(context, source)).also { downloadFonts(it.uiConfig, it.referencedFonts) }

@Composable
private fun FixturePaywall(request: PaywallRequest) {
    val configuration = overriddenConfiguration(LocalConfiguration.current, request)
    val activityContext = LocalContext.current
    // Wraps the activity rather than replacing it, so the SDK still finds it to launch purchases and web views.
    val context = remember(configuration) {
        ContextThemeWrapper(activityContext, activityContext.applicationInfo.theme).apply {
            applyOverrideConfiguration(configuration)
        }
    }
    var ready by remember(request) { mutableStateOf(false) }
    LaunchedEffect(request) {
        repeat(SETTLE_FRAMES) { withFrameNanos { } }
        ready = true
        // Cheaper for a driver to wait on than repeated uiautomator dumps.
        Log.i(LOG_TAG, READY_TAG)
    }

    // A device set to an RTL language lays out the whole screen from right to left, not only the paywall.
    val layoutDirection =
        if (configuration.layoutDirection == View.LAYOUT_DIRECTION_RTL) LayoutDirection.Rtl else LayoutDirection.Ltr
    CompositionLocalProvider(
        LocalConfiguration provides configuration,
        LocalContext provides context,
        LocalLayoutDirection provides layoutDirection,
    ) {
        Box(Modifier.fillMaxSize()) {
            Paywall(
                PaywallOptions.Builder(dismissRequest = {})
                    .injectWorkflow(request)
                    .setCustomVariables(request.options.customVariables)
                    .setPurchaseLogic(StubbedPurchases)
                    .build(),
            )
            if (ready) {
                // Centered: in a corner it can sit under the status bar or a rounded screen corner, where some
                // drivers, such as Maestro on a Pixel 9a, treat it as not visible.
                Box(Modifier.align(Alignment.Center).size(1.dp).semantics { marker(READY_TAG) })
            }
        }
    }
}

private fun overriddenConfiguration(base: Configuration, request: PaywallRequest) = Configuration(base).apply {
    setLocale(request.options.locale)
    val night = if (request.options.darkMode) Configuration.UI_MODE_NIGHT_YES else Configuration.UI_MODE_NIGHT_NO
    uiMode = (uiMode and Configuration.UI_MODE_NIGHT_MASK.inv()) or night
}

@Composable
private fun FailedMarker(reason: String) {
    LaunchedEffect(reason) { Log.e(LOG_TAG, "$FAILED_TAG: $reason") }
    Box(Modifier.fillMaxSize().padding(24.dp).semantics { marker(FAILED_TAG) }) {
        Text(reason)
    }
}

private fun SemanticsPropertyReceiver.marker(tag: String) {
    contentDescription = tag
    testTag = tag
}
