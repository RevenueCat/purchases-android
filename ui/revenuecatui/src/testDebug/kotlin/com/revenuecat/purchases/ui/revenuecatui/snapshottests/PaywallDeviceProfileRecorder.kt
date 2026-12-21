package com.revenuecat.purchases.ui.revenuecatui.snapshottests

import android.view.View
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalView
import androidx.core.graphics.Insets
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import app.cash.paparazzi.DeviceConfig
import com.android.resources.Density
import com.android.resources.ScreenOrientation
import com.revenuecat.purchases.Purchases
import com.revenuecat.purchases.ui.revenuecatui.components.PaywallResources
import com.revenuecat.purchases.ui.revenuecatui.components.PaywallResourcesProvider
import org.json.JSONObject
import org.junit.AfterClass
import org.junit.BeforeClass
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.Parameterized

/** Opt-in device variants. Leave the standard template recorder and its output names alone. */
@RunWith(Parameterized::class)
class PaywallDeviceProfileRecorder internal constructor(
    @Suppress("UNUSED_PARAMETER") name: String,
    private val paywall: PaywallResources,
    config: TestConfig,
    private val safeArea: Insets,
) : BasePaparazziTest(config) {
    companion object {
        private const val SCALE = PaywallComponentsTemplatePreviewRecorder.SCALE
        private const val DPI = SCALE * PaywallComponentsTemplatePreviewRecorder.DENSITY_BASE

        @JvmStatic
        @BeforeClass
        fun setup() = PaywallComponentsTemplatePreviewRecorder.setup()

        @JvmStatic
        @AfterClass
        fun teardown() = PaywallComponentsTemplatePreviewRecorder.teardown()

        private fun readProfiles(fileName: String): JSONObject {
            val stream = checkNotNull(PaywallDeviceProfileRecorder::class.java.getResourceAsStream("/$fileName")) {
                "Missing $fileName in paywall preview resources"
            }
            val document = JSONObject(stream.bufferedReader().use { it.readText() })
            require(document.getInt("version") == 1) { "Unsupported version in $fileName" }
            return document
        }

        @JvmStatic
        @Parameterized.Parameters(name = "{0}")
        fun data(): List<Array<Any>> {
            Purchases.logHandler = PaywallComponentsTemplatePreviewRecorder.PrintLnLogHandler
            val profiles = readProfiles("device-profiles.json").getJSONObject("profiles")
            val requests = readProfiles("render-profiles.json").getJSONObject("platforms").getJSONObject("android")
            val offerings = PaywallResourcesProvider().values.associateBy { it.offeringId }
            return requests.keys().asSequence().flatMap { id ->
                val paywall = offerings.getValue(id)
                val variants = requests.getJSONArray(id)
                (0 until variants.length()).map { index ->
                    val key = variants.getString(index)
                    val profile = profiles.getJSONObject(key)
                    val bounds = profile.getJSONObject("viewport")
                    val bars = profile.getJSONObject("safeArea")
                    val config = TestConfig(key, device(bounds.getInt("width"), bounds.getInt("height")))
                    val insets = Insets.of(
                        bars.getInt("left") * SCALE,
                        bars.getInt("top") * SCALE,
                        bars.getInt("right") * SCALE,
                        bars.getInt("bottom") * SCALE,
                    )
                    arrayOf<Any>("$id--$key", paywall, config, insets)
                }
            }.toList().also { check(it.isNotEmpty()) }
        }

        private fun device(width: Int, height: Int) = DeviceConfig.PIXEL_6.copy(
            screenWidth = width * SCALE,
            screenHeight = height * SCALE,
            xdpi = DPI,
            ydpi = DPI,
            density = Density.create(DPI),
            orientation = if (width > height) ScreenOrientation.LANDSCAPE else ScreenOrientation.PORTRAIT,
        )
    }

    @Test
    fun renderProfile() {
        recordPaywall(paywall) { content ->
            val view = LocalView.current
            val direction = LocalLayoutDirection.current
            val density = LocalDensity.current
            check(density.density == SCALE.toFloat())
            // Subscribe before dispatch so Compose receives the same system bars as the paywall.
            val applied = WindowInsets.safeDrawing
            DisposableEffect(view, safeArea) {
                val previous = ViewCompat.getRootWindowInsets(view) ?: WindowInsetsCompat.Builder().build()
                val bars = WindowInsetsCompat.Builder(previous)
                    .setInsets(
                        WindowInsetsCompat.Type.statusBars(),
                        Insets.of(safeArea.left, safeArea.top, safeArea.right, 0),
                    )
                    .setInsets(WindowInsetsCompat.Type.navigationBars(), Insets.of(0, 0, 0, safeArea.bottom))
                    .setVisible(WindowInsetsCompat.Type.systemBars(), true)
                    .build()
                // Layoutlib redispatches empty bars on traversal. Supply the profile at the Compose host.
                val host = view.parent as View
                ViewCompat.setOnApplyWindowInsetsListener(host) { _, _ -> bars }
                ViewCompat.dispatchApplyWindowInsets(view, bars)
                onDispose {
                    ViewCompat.setOnApplyWindowInsetsListener(host, null)
                    ViewCompat.dispatchApplyWindowInsets(view, previous)
                }
            }
            Box(
                Modifier.onGloballyPositioned {
                    val actual = Insets.of(
                        applied.getLeft(density, direction),
                        applied.getTop(density),
                        applied.getRight(density, direction),
                        applied.getBottom(density),
                    )
                    check(actual == safeArea) { "Expected $safeArea, received $actual" }
                },
            ) {
                content()
            }
        }
    }
}
