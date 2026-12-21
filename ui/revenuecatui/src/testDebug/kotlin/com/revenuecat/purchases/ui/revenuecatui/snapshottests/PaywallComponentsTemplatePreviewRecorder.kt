package com.revenuecat.purchases.ui.revenuecatui.snapshottests

import androidx.compose.runtime.Composable
import app.cash.paparazzi.DeviceConfig
import coil.EventListener
import coil.request.ErrorResult
import coil.request.ImageRequest
import com.android.resources.Density
import com.android.resources.ScreenOrientation
import com.android.resources.ScreenRatio
import com.android.resources.ScreenSize
import com.revenuecat.purchases.LogHandler
import com.revenuecat.purchases.Purchases
import com.revenuecat.purchases.ui.revenuecatui.components.PaywallComponentsTemplate
import com.revenuecat.purchases.ui.revenuecatui.components.PaywallResources
import com.revenuecat.purchases.ui.revenuecatui.components.PaywallResourcesProvider
import kotlinx.coroutines.DelicateCoroutinesApi
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.newSingleThreadContext
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.AfterClass
import org.junit.BeforeClass
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.Parameterized
import org.junit.runners.Parameterized.Parameters
import java.util.concurrent.atomic.AtomicReference

/**
 * This is used to record screenshots of our [PaywallComponentsTemplate] with a fixed resolution and density.
 * They're then uploaded to our paywall-rendering-validation repository to be able to validate rendering of all
 * platforms.
 */
@OptIn(ExperimentalCoroutinesApi::class, DelicateCoroutinesApi::class)
@RunWith(Parameterized::class)
class PaywallComponentsTemplatePreviewRecorder internal constructor(
    @Suppress("UNUSED_PARAMETER") name: String,
    private val paywall: PaywallResources,
) : BasePaparazziTest(
    testConfig = TestConfig(
        name = "validation",
        deviceConfig = DeviceConfig(
            screenWidth = 1350,
            screenHeight = 3000,
            xdpi = 480,
            ydpi = 480,
            orientation = ScreenOrientation.PORTRAIT,
            density = Density.create(SCALE * DENSITY_BASE),
            ratio = ScreenRatio.LONG,
            size = ScreenSize.NORMAL,
        ),
    ),
) {

    companion object {
        // px = dp * (dpi / 160)
        const val DENSITY_BASE = 160

        // same scale as iOS uses
        const val SCALE = 3

        @JvmStatic
        // Placing the offering ID between triple underscores and percent-encoding it so we can easily parse it later.
        @Parameters(name = "___{0}___")
        fun data(): List<Array<Any>> {
            // The PaywallResourcesProvider uses an OfferingParser under the hood, which logs.
            // We have to replace the log handler, as the default one uses android.util.Log, which gives an
            // UnsatisfiedLinkError on Paparazzi.
            Purchases.logHandler = PrintLnLogHandler
            val parameters = PaywallResourcesProvider()
                .values
                .map { paywall -> arrayOf<Any>(paywall.offeringId.percentEncoded(), paywall) }
                .toList()
            check(parameters.isNotEmpty()) { "No paywalls loaded from paywall-preview-resources" }
            return parameters
        }

        // Percent-encodes this String, keeping only ASCII letters, digits, '.' and '-' literal (all of which Paparazzi
        // preserves in snapshot file names).
        private fun String.percentEncoded(): String {
            val unreserved = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789.-"
            return toByteArray(Charsets.UTF_8).joinToString(separator = "") { byte ->
                val code = byte.toUByte().toInt()
                val char = code.toChar()
                if (char in unreserved) char.toString() else "%%%02X".format(code)
            }
        }

        @JvmStatic
        @BeforeClass
        fun setup() {
            Dispatchers.setMain(newSingleThreadContext("PaywallComponentsTemplatePreviewRecorder-main-dispatcher"))
        }

        @JvmStatic
        @AfterClass
        fun teardown() {
            Dispatchers.resetMain()
        }
    }

    @Suppress("TestFunctionName", "FunctionNaming")
    @Test
    fun PaywallComponentsTemplate_Test() {
        recordPaywall(paywall)
    }

    internal object PrintLnLogHandler : LogHandler {
        override fun v(tag: String, msg: String) {
            println("V [$tag]: $msg")
        }

        override fun d(tag: String, msg: String) {
            println("D [$tag]: $msg")
        }

        override fun i(tag: String, msg: String) {
            println("I [$tag]: $msg")
        }

        override fun w(tag: String, msg: String) {
            println("W [$tag]: $msg")
        }

        override fun e(tag: String, msg: String, throwable: Throwable?) {
            println("E [$tag]: $msg")
            throwable?.printStackTrace()
        }
    }
}

internal fun BasePaparazziTest.recordPaywall(
    paywall: PaywallResources,
    wrap: @Composable (@Composable () -> Unit) -> Unit = { it() },
) {
    // Coil converts loader exceptions into error results, so a PNG alone doesn't prove images loaded.
    val imageError = AtomicReference<Throwable>()
    val listener = object : EventListener {
        override fun onError(request: ImageRequest, result: ErrorResult) {
            imageError.compareAndSet(null, result.throwable)
        }
    }
    screenshotTest {
        wrap {
            PaywallComponentsTemplate(paywall = paywall, failOnValidationError = true, imageListener = listener)
        }
    }
    imageError.get()?.let { throw AssertionError("Image failed for '${paywall.offeringId}'", it) }
}
