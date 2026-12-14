package com.revenuecat.purchases.ui.revenuecatui.snapshottests

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.unit.dp
import app.cash.paparazzi.DeviceConfig
import app.cash.paparazzi.Paparazzi
import app.cash.paparazzi.TestName
import com.android.ide.common.rendering.api.SessionParams
import com.android.resources.Density
import com.android.resources.NightMode
import com.android.resources.ScreenOrientation
import com.android.resources.ScreenRatio
import com.android.resources.ScreenRound
import com.android.resources.ScreenSize
import com.revenuecat.purchases.LogHandler
import com.revenuecat.purchases.Purchases
import com.revenuecat.snapshots.SentrySnapshotHandler
import com.revenuecat.snapshots.SentrySnapshotMetadata
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonObject
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.Parameterized
import sergio.sastre.composable.preview.scanner.android.AndroidComposablePreviewScanner
import sergio.sastre.composable.preview.scanner.android.AndroidPreviewInfo
import sergio.sastre.composable.preview.scanner.android.device.DevicePreviewInfoParser
import sergio.sastre.composable.preview.scanner.android.screenshotid.AndroidPreviewScreenshotIdBuilder
import sergio.sastre.composable.preview.scanner.core.preview.ComposablePreview
import java.security.MessageDigest
import java.util.Locale
import kotlin.math.ceil

@RunWith(Parameterized::class)
@OptIn(ExperimentalCoroutinesApi::class)
internal class ComposePreviewSnapshotTest(
    private val preview: ComposablePreview<AndroidPreviewInfo>,
) {

    @Before
    fun setUpMainDispatcher() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
    }

    @After
    fun resetMainDispatcher() {
        Dispatchers.resetMain()
    }

    @get:Rule
    val paparazzi = preview.paparazzi()

    @Test
    fun snapshot() {
        paparazzi.snapshot(name = preview.screenshotId().sha256()) {
            CompositionLocalProvider(LocalInspectionMode provides true) {
                val previewInfo = preview.previewInfo
                if (previewInfo.showSystemUi) {
                    val dimensions = DeviceConfigBuilder.dimensionsInDp(previewInfo)
                    SystemUiSize(
                        widthInDp = dimensions.width,
                        heightInDp = dimensions.height,
                    ) {
                        PreviewBackground(
                            showBackground = true,
                            backgroundColor = previewInfo.backgroundColor,
                            content = { preview() },
                        )
                    }
                } else {
                    PreviewBackground(
                        showBackground = previewInfo.showBackground,
                        backgroundColor = previewInfo.backgroundColor,
                        content = { preview() },
                    )
                }
            }
        }
    }

    private fun ComposablePreview<AndroidPreviewInfo>.paparazzi(): Paparazzi {
        val previewInfo = previewInfo
        val metadata = toSentryMetadata()
        return Paparazzi(
            deviceConfig = DeviceConfigBuilder.build(previewInfo),
            theme = TRANSPARENT_THEME,
            supportsRtl = true,
            // Preserve the existing baseline: showSystemUi controls canvas size, not captured system chrome.
            showSystemUi = false,
            snapshotHandler = SentrySnapshotHandler(
                metadataProvider = { metadata },
                testNameOverride = PREVIEW_TEST_NAME,
            ),
            renderingMode = when {
                previewInfo.showSystemUi ||
                    previewInfo.device.isNotBlank() ||
                    (previewInfo.widthDp > 0 && previewInfo.heightDp > 0) -> SessionParams.RenderingMode.NORMAL
                else -> SessionParams.RenderingMode.SHRINK
            },
        )
    }

    companion object {
        @JvmStatic
        @Parameterized.Parameters(name = "{index}: {0}")
        fun previews(): List<ComposablePreview<AndroidPreviewInfo>> =
            allPreviews().filterNot { it.snapshotConfiguration().ignore }
    }
}

internal fun allPreviews(): List<ComposablePreview<AndroidPreviewInfo>> {
    // PreviewParameterProviders are instantiated during scanning. Avoid android.util.Log calls on the JVM.
    Purchases.logHandler = PrintLnLogHandler
    val previews = AndroidComposablePreviewScanner()
        .scanPackageTrees("com.revenuecat.purchases.ui.revenuecatui")
        .includePrivatePreviews()
        .getPreviews()

    val duplicateScreenshotIds = previews
        .groupingBy { it.screenshotId() }
        .eachCount()
        .filterValues { it > 1 }
        .keys
    check(duplicateScreenshotIds.isEmpty()) {
        "Found duplicate Compose preview screenshot IDs: ${duplicateScreenshotIds.joinToString()}"
    }

    return previews
}

private fun ComposablePreview<AndroidPreviewInfo>.screenshotId(): String =
    AndroidPreviewScreenshotIdBuilder(this)
        .doNotIgnoreMethodParametersType()
        .encodeUnsafeCharacters()
        .build()

private fun ComposablePreview<AndroidPreviewInfo>.toSentryMetadata(): SentrySnapshotMetadata {
    val previewInfo = previewInfo
    val theme = if (DeviceConfigBuilder.isDark(previewInfo)) "dark" else "light"
    val baseDisplayName = previewInfo.name.ifBlank { methodName }
    val displayName = previewIndexDisplayName
        ?.takeIf(String::isNotBlank)
        ?.let { "$baseDisplayName ($it)" }
        ?: baseDisplayName
    val group = previewInfo.group.ifBlank {
        declaringClass.substringAfterLast('.').removeSuffix("Kt")
    }
    val snapshotConfiguration = snapshotConfiguration()

    return SentrySnapshotMetadata(
        displayName = displayName,
        group = group,
        diffThreshold = snapshotConfiguration.diffThreshold,
        tags = mapOf(
            "module" to "ui:revenuecatui",
            "theme" to theme,
            "orientation" to DeviceConfigBuilder.orientation(previewInfo).name.lowercase(Locale.US),
        ),
        canvasTheme = if (DeviceConfigBuilder.isDark(previewInfo)) {
            SentrySnapshotMetadata.CanvasTheme.DARK
        } else {
            SentrySnapshotMetadata.CanvasTheme.LIGHT
        },
        context = buildJsonObject {
            putJsonObject("preview") {
                put("declaring_class", declaringClass)
                put("method_name", methodName)
                previewIndex?.let { put("index", it) }
                previewIndexDisplayName?.let { put("index_display_name", it) }
                put("name", previewInfo.name)
                put("group", previewInfo.group)
                put("device", previewInfo.device)
                put("locale", previewInfo.locale.ifBlank { "en" })
                put("width_dp", previewInfo.widthDp)
                put("height_dp", previewInfo.heightDp)
                put("font_scale", previewInfo.fontScale)
                put("show_background", previewInfo.showBackground)
                put("show_system_ui", previewInfo.showSystemUi)
            }
        },
    )
}

private val PREVIEW_TEST_NAME = TestName(
    packageName = "Paparazzi",
    className = "Preview",
    methodName = "Test",
)

private const val TRANSPARENT_THEME = "android:Theme.Translucent.NoTitleBar.Fullscreen"

private fun String.sha256(): String =
    MessageDigest.getInstance("SHA-256")
        .digest(toByteArray())
        .joinToString(separator = "") { "%02x".format(it) }

private object PrintLnLogHandler : LogHandler {
    override fun v(tag: String, msg: String) = println("V [$tag]: $msg")

    override fun d(tag: String, msg: String) = println("D [$tag]: $msg")

    override fun i(tag: String, msg: String) = println("I [$tag]: $msg")

    override fun w(tag: String, msg: String) = println("W [$tag]: $msg")

    override fun e(tag: String, msg: String, throwable: Throwable?) {
        println("E [$tag]: $msg")
        throwable?.printStackTrace()
    }
}

private object DeviceConfigBuilder {
    fun build(preview: AndroidPreviewInfo): DeviceConfig {
        val device = preview.device
            .takeIf(String::isNotBlank)
            ?.let(DevicePreviewInfoParser::parse)
            ?.inPx()
            ?: return defaultDeviceConfig(preview)
        val dimensions = dimensions(
            defaultWidth = device.dimensions.width.toInt(),
            defaultHeight = device.dimensions.height.toInt(),
            densityDpi = device.densityDpi,
            widthDp = preview.widthDp,
            heightDp = preview.heightDp,
        )

        return DeviceConfig(
            screenHeight = dimensions.height,
            screenWidth = dimensions.width,
            density = Density(device.densityDpi),
            xdpi = device.densityDpi,
            ydpi = device.densityDpi,
            size = ScreenSize.valueOf(device.screenSize.name),
            ratio = ScreenRatio.valueOf(device.screenRatio.name),
            screenRound = ScreenRound.valueOf(device.shape.name),
            orientation = orientation(preview),
            locale = preview.locale.ifBlank { "en" },
            fontScale = preview.fontScale,
            nightMode = if (preview.uiMode and UI_MODE_NIGHT_MASK == UI_MODE_NIGHT_YES) {
                NightMode.NIGHT
            } else {
                NightMode.NOTNIGHT
            },
        )
    }

    fun orientation(preview: AndroidPreviewInfo): ScreenOrientation {
        if (preview.widthDp > 0 && preview.heightDp > 0) {
            return if (preview.widthDp > preview.heightDp) {
                ScreenOrientation.LANDSCAPE
            } else {
                ScreenOrientation.PORTRAIT
            }
        }
        val device = DevicePreviewInfoParser.parse(preview.device)?.inPx()
        return device?.let { ScreenOrientation.valueOf(it.orientation.name) } ?: DeviceConfig().orientation
    }

    fun isDark(preview: AndroidPreviewInfo): Boolean =
        preview.uiMode and UI_MODE_NIGHT_MASK == UI_MODE_NIGHT_YES

    fun dimensionsInDp(preview: AndroidPreviewInfo): DpDimensions {
        val deviceDimensions = preview.device
            .takeIf(String::isNotBlank)
            ?.let(DevicePreviewInfoParser::parse)
            ?.inDp()
            ?.dimensions
        val defaultDensity = DEFAULT_DENSITY_DPI / DENSITY_BASE
        return DpDimensions(
            width = preview.widthDp.takeIf { it > 0 }?.toFloat()
                ?: deviceDimensions?.width?.toFloat()
                ?: DEFAULT_SCREEN_WIDTH / defaultDensity,
            height = preview.heightDp.takeIf { it > 0 }?.toFloat()
                ?: deviceDimensions?.height?.toFloat()
                ?: DEFAULT_SCREEN_HEIGHT / defaultDensity,
        )
    }

    private fun defaultDeviceConfig(preview: AndroidPreviewInfo): DeviceConfig {
        val dimensions = dimensions(
            defaultWidth = DEFAULT_SCREEN_WIDTH,
            defaultHeight = DEFAULT_SCREEN_HEIGHT,
            densityDpi = DEFAULT_DENSITY_DPI,
            widthDp = preview.widthDp,
            heightDp = preview.heightDp,
        )
        return DeviceConfig(
            screenHeight = dimensions.height,
            screenWidth = dimensions.width,
            density = Density(DEFAULT_DENSITY_DPI),
            xdpi = DEFAULT_DENSITY_DPI,
            ydpi = DEFAULT_DENSITY_DPI,
            ratio = ScreenRatio.LONG,
            size = ScreenSize.NORMAL,
            orientation = orientation(preview),
            locale = preview.locale.ifBlank { "en" },
            fontScale = preview.fontScale,
            nightMode = if (isDark(preview)) NightMode.NIGHT else NightMode.NOTNIGHT,
        )
    }

    private fun dimensions(
        defaultWidth: Int,
        defaultHeight: Int,
        densityDpi: Int,
        widthDp: Int,
        heightDp: Int,
    ): Dimensions {
        val conversionFactor = densityDpi / DENSITY_BASE
        return Dimensions(
            width = if (widthDp > 0) ceil(widthDp * conversionFactor).toInt() else defaultWidth,
            height = if (heightDp > 0) ceil(heightDp * conversionFactor).toInt() else defaultHeight,
        )
    }

    class Dimensions(val width: Int, val height: Int)

    class DpDimensions(val width: Float, val height: Float)

    private const val DENSITY_BASE = 160f

    private const val DEFAULT_SCREEN_WIDTH = 1080
    private const val DEFAULT_SCREEN_HEIGHT = 1794
    private const val DEFAULT_DENSITY_DPI = 420
    private const val UI_MODE_NIGHT_MASK = 0x30
    private const val UI_MODE_NIGHT_YES = 0x20
}

@Composable
private fun PreviewBackground(
    showBackground: Boolean,
    backgroundColor: Long,
    content: @Composable () -> Unit,
) {
    if (showBackground) {
        val color = if (backgroundColor != 0L) Color(backgroundColor) else Color.White
        Box(Modifier.background(color)) { content() }
    } else {
        content()
    }
}

@Composable
private fun SystemUiSize(
    widthInDp: Float,
    heightInDp: Float,
    content: @Composable () -> Unit,
) {
    Box(
        Modifier
            .size(width = widthInDp.dp, height = heightInDp.dp)
            .background(Color.White),
    ) {
        content()
    }
}
