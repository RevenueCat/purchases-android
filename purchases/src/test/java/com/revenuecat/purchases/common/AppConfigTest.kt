package com.revenuecat.purchases.common

import android.content.Context
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.revenuecat.purchases.APIKeyValidator
import com.revenuecat.purchases.DangerousSettings
import com.revenuecat.purchases.InternalRevenueCatAPI
import com.revenuecat.purchases.LogLevel
import com.revenuecat.purchases.LogMessage
import com.revenuecat.purchases.PurchasesAreCompletedBy.MY_APP
import com.revenuecat.purchases.PurchasesAreCompletedBy.REVENUECAT
import com.revenuecat.purchases.Store
import com.revenuecat.purchases.assertLogs
import com.revenuecat.purchases.strings.ConfigureStrings
import io.mockk.every
import io.mockk.mockk
import io.mockk.mockkStatic
import io.mockk.unmockkStatic
import org.assertj.core.api.Assertions.assertThat
import org.junit.After
import org.junit.Test
import org.junit.runner.RunWith
import java.net.URL

@RunWith(AndroidJUnit4::class)
class AppConfigTest {

    @After
    fun tearDown() {
        unmockkStatic("com.revenuecat.purchases.common.UtilsKt")
    }

    @Test
    fun `languageTag is created successfully`() {
        val expected = "en-US"
        val mockContext = mockk<Context>(relaxed = true)
        every {
            mockContext.getLocale()?.toLanguageTag()
        } returns expected
        val appConfig = AppConfig(
            context = mockContext,
            purchasesAreCompletedBy = REVENUECAT,
            showInAppMessagesAutomatically = false,
            platformInfo = PlatformInfo(flavor = "native", version = "3.2.0"),
            proxyURL = null,
            store = Store.PLAY_STORE,
            isDebugBuild = false,
            apiKeyValidationResult = APIKeyValidator.ValidationResult.VALID,
        )
        assertThat(appConfig.languageTag).isEqualTo(expected)
    }

    @Test
    fun `languageTag defaults to empty string`() {
        val expected = ""
        val mockContext = mockk<Context>(relaxed = true)
        every {
            mockContext.getLocale()?.toLanguageTag()
        } returns null
        val appConfig = AppConfig(
            context = mockContext,
            purchasesAreCompletedBy = REVENUECAT,
            showInAppMessagesAutomatically = false,
            platformInfo = PlatformInfo(flavor = "native", version = "3.2.0"),
            proxyURL = null,
            store = Store.PLAY_STORE,
            isDebugBuild = false,
            apiKeyValidationResult = APIKeyValidator.ValidationResult.VALID,
        )
        assertThat(appConfig.languageTag).isEqualTo(expected)
    }

    @Test
    fun `versionName is created successfully`() {
        val expected = "1.0.0"
        mockkStatic("com.revenuecat.purchases.common.UtilsKt")
        val mockContext = mockk<Context>(relaxed = true) {
            every {
                versionName
            } returns expected
        }

        val appConfig = AppConfig(
            context = mockContext,
            purchasesAreCompletedBy = REVENUECAT,
            showInAppMessagesAutomatically = false,
            platformInfo = PlatformInfo(flavor = "native", version = "3.2.0"),
            proxyURL = null,
            store = Store.PLAY_STORE,
            isDebugBuild = false,
            apiKeyValidationResult = APIKeyValidator.ValidationResult.VALID,
        )
        assertThat(appConfig.versionName).isEqualTo(expected)
    }

    @Test
    fun `versionName defaults to empty string`() {
        val expected = ""
        mockkStatic("com.revenuecat.purchases.common.UtilsKt")
        val mockContext = mockk<Context>(relaxed = true) {
            every {
                versionName
            } returns null
        }
        val appConfig = AppConfig(
            context = mockContext,
            purchasesAreCompletedBy = REVENUECAT,
            showInAppMessagesAutomatically = false,
            platformInfo = PlatformInfo(flavor = "native", version = "3.2.0"),
            proxyURL = null,
            store = Store.PLAY_STORE,
            isDebugBuild = false,
            apiKeyValidationResult = APIKeyValidator.ValidationResult.VALID,
        )
        assertThat(appConfig.versionName).isEqualTo(expected)
    }

    @Test
    fun `packageName is created successfully`() {
        val expected = "com.revenuecat.test-package-name"
        mockkStatic("com.revenuecat.purchases.common.UtilsKt")
        val mockContext = mockk<Context>(relaxed = true) {
            every {
                packageName
            } returns expected
        }

        val appConfig = AppConfig(
            context = mockContext,
            purchasesAreCompletedBy = REVENUECAT,
            showInAppMessagesAutomatically = false,
            platformInfo = PlatformInfo(flavor = "native", version = "3.2.0"),
            proxyURL = null,
            store = Store.PLAY_STORE,
            isDebugBuild = false,
            apiKeyValidationResult = APIKeyValidator.ValidationResult.VALID,
        )
        assertThat(appConfig.packageName).isEqualTo(expected)
    }

    @Test
    fun `showInAppMessagesAutomatically is set correctly`() {
        val appConfig = AppConfig(
            context = mockk(relaxed = true),
            purchasesAreCompletedBy = REVENUECAT,
            showInAppMessagesAutomatically = false,
            platformInfo = PlatformInfo(flavor = "native", version = "3.2.0"),
            proxyURL = null,
            store = Store.PLAY_STORE,
            isDebugBuild = false,
            apiKeyValidationResult = APIKeyValidator.ValidationResult.VALID,
        )
        assertThat(appConfig.showInAppMessagesAutomatically).isFalse
        val appConfig2 = AppConfig(
            context = mockk(relaxed = true),
            purchasesAreCompletedBy = REVENUECAT,
            showInAppMessagesAutomatically = true,
            platformInfo = PlatformInfo(flavor = "native", version = "3.2.0"),
            proxyURL = null,
            store = Store.PLAY_STORE,
            isDebugBuild = false,
            apiKeyValidationResult = APIKeyValidator.ValidationResult.VALID,
        )
        assertThat(appConfig2.showInAppMessagesAutomatically).isTrue
    }

    @Test
    fun `finishTransactions is set correctly when observer mode is false`() {
        val appConfig = AppConfig(
            context = mockk(relaxed = true),
            purchasesAreCompletedBy = REVENUECAT,
            showInAppMessagesAutomatically = false,
            platformInfo = PlatformInfo(flavor = "native", version = "3.2.0"),
            proxyURL = null,
            store = Store.PLAY_STORE,
            isDebugBuild = false,
            apiKeyValidationResult = APIKeyValidator.ValidationResult.VALID,
        )
        assertThat(appConfig.finishTransactions).isTrue()
    }

    @Test
    fun `finishTransactions is set correctly when observer mode is true`() {
        val appConfig = AppConfig(
            context = mockk(relaxed = true),
            purchasesAreCompletedBy = MY_APP,
            showInAppMessagesAutomatically = false,
            platformInfo = PlatformInfo(flavor = "native", version = "3.2.0"),
            proxyURL = null,
            store = Store.PLAY_STORE,
            isDebugBuild = false,
            apiKeyValidationResult = APIKeyValidator.ValidationResult.VALID,
        )
        assertThat(appConfig.finishTransactions).isFalse()
    }

    @Test
    fun `proxyURL is set as a baseURL`() {
        val expected = URL("https://a-proxy")
        val appConfig = AppConfig(
            context = mockk(relaxed = true),
            purchasesAreCompletedBy = REVENUECAT,
            showInAppMessagesAutomatically = false,
            platformInfo = PlatformInfo(flavor = "native", version = "3.2.0"),
            proxyURL = expected,
            store = Store.PLAY_STORE,
            isDebugBuild = false,
            apiKeyValidationResult = APIKeyValidator.ValidationResult.VALID,
        )
        assertThat(appConfig.baseURL).isEqualTo(expected)
    }

    @Test
    fun `default baseURL is correct`() {
        val expected = URL("https://api.revenuecat.com/")
        val appConfig = AppConfig(
            context = mockk(relaxed = true),
            purchasesAreCompletedBy = REVENUECAT,
            showInAppMessagesAutomatically = false,
            platformInfo = PlatformInfo(flavor = "native", version = "3.2.0"),
            proxyURL = null,
            store = Store.PLAY_STORE,
            isDebugBuild = false,
            apiKeyValidationResult = APIKeyValidator.ValidationResult.VALID,
        )
        assertThat(appConfig.baseURL).isEqualTo(expected)
    }

    @Test
    fun `default forceSigningErrors is correct`() {
        val appConfig = AppConfig(
            context = mockk(relaxed = true),
            purchasesAreCompletedBy = REVENUECAT,
            showInAppMessagesAutomatically = false,
            platformInfo = PlatformInfo(flavor = "native", version = "3.2.0"),
            proxyURL = null,
            store = Store.PLAY_STORE,
            isDebugBuild = false,
            apiKeyValidationResult = APIKeyValidator.ValidationResult.VALID,
        )
        assertThat(appConfig.forceSigningErrors).isFalse
    }

    @Test
    fun `default isAppBackgrounded is correct`() {
        val appConfig = AppConfig(
            context = mockk(relaxed = true),
            purchasesAreCompletedBy = REVENUECAT,
            showInAppMessagesAutomatically = false,
            platformInfo = PlatformInfo(flavor = "native", version = "3.2.0"),
            proxyURL = null,
            store = Store.PLAY_STORE,
            isDebugBuild = false,
            apiKeyValidationResult = APIKeyValidator.ValidationResult.VALID,
        )
        assertThat(appConfig.isAppBackgrounded).isTrue
    }

    @Test
    fun `isAppBackgrounded can be modified correctly`() {
        val appConfig = AppConfig(
            context = mockk(relaxed = true),
            purchasesAreCompletedBy = REVENUECAT,
            showInAppMessagesAutomatically = false,
            platformInfo = PlatformInfo(flavor = "native", version = "3.2.0"),
            proxyURL = null,
            store = Store.PLAY_STORE,
            isDebugBuild = false,
            apiKeyValidationResult = APIKeyValidator.ValidationResult.VALID,
        )
        assertThat(appConfig.isAppBackgrounded).isTrue
        appConfig.isAppBackgrounded = false
        assertThat(appConfig.isAppBackgrounded).isFalse
    }

    @Test
    fun `customEntitlementComputation matches version from dangerous settings`() {
        val appConfig = AppConfig(
            context = mockk(relaxed = true),
            purchasesAreCompletedBy = REVENUECAT,
            showInAppMessagesAutomatically = false,
            platformInfo = PlatformInfo(flavor = "native", version = "3.2.0"),
            proxyURL = null,
            store = Store.PLAY_STORE,
            isDebugBuild = false,
            apiKeyValidationResult = APIKeyValidator.ValidationResult.VALID,
            dangerousSettings = DangerousSettings(customEntitlementComputation = true)
        )
        assertThat(appConfig.customEntitlementComputation).isTrue
        val appConfig2 = AppConfig(
            context = mockk(relaxed = true),
            purchasesAreCompletedBy = REVENUECAT,
            showInAppMessagesAutomatically = false,
            platformInfo = PlatformInfo(flavor = "native", version = "3.2.0"),
            proxyURL = null,
            store = Store.PLAY_STORE,
            isDebugBuild = false,
            apiKeyValidationResult = APIKeyValidator.ValidationResult.VALID,
            dangerousSettings = DangerousSettings(customEntitlementComputation = false)
        )
        assertThat(appConfig2.customEntitlementComputation).isFalse
    }

    @Test
    fun `applyObfuscatedAccountIdToSubscriptionChanges matches value from dangerous settings`() {
        val appConfig = AppConfig(
            context = mockk(relaxed = true),
            purchasesAreCompletedBy = REVENUECAT,
            showInAppMessagesAutomatically = false,
            platformInfo = PlatformInfo(flavor = "native", version = "3.2.0"),
            proxyURL = null,
            store = Store.PLAY_STORE,
            isDebugBuild = false,
            apiKeyValidationResult = APIKeyValidator.ValidationResult.VALID,
            dangerousSettings = DangerousSettings(applyObfuscatedAccountIdToSubscriptionChanges = true),
        )
        assertThat(appConfig.applyObfuscatedAccountIdToSubscriptionChanges).isTrue
        val appConfig2 = AppConfig(
            context = mockk(relaxed = true),
            purchasesAreCompletedBy = REVENUECAT,
            showInAppMessagesAutomatically = false,
            platformInfo = PlatformInfo(flavor = "native", version = "3.2.0"),
            proxyURL = null,
            store = Store.PLAY_STORE,
            isDebugBuild = false,
            apiKeyValidationResult = APIKeyValidator.ValidationResult.VALID,
            dangerousSettings = DangerousSettings(applyObfuscatedAccountIdToSubscriptionChanges = false),
        )
        assertThat(appConfig2.applyObfuscatedAccountIdToSubscriptionChanges).isFalse
    }

    @Test
    fun `uiPreviewMode matches value from dangerous settings`() {
        val appConfig = AppConfig(
            context = mockk(relaxed = true),
            purchasesAreCompletedBy = REVENUECAT,
            showInAppMessagesAutomatically = false,
            platformInfo = PlatformInfo(flavor = "native", version = "3.2.0"),
            proxyURL = null,
            store = Store.PLAY_STORE,
            isDebugBuild = false,
            apiKeyValidationResult = APIKeyValidator.ValidationResult.VALID,
            dangerousSettings = DangerousSettings(
                autoSyncPurchases = true,
                customEntitlementComputation = false,
                uiPreviewMode = true,
            ),
        )
        assertThat(appConfig.uiPreviewMode).isTrue
        val appConfig2 = AppConfig(
            context = mockk(relaxed = true),
            purchasesAreCompletedBy = REVENUECAT,
            showInAppMessagesAutomatically = false,
            platformInfo = PlatformInfo(flavor = "native", version = "3.2.0"),
            proxyURL = null,
            store = Store.PLAY_STORE,
            isDebugBuild = false,
            apiKeyValidationResult = APIKeyValidator.ValidationResult.VALID,
        )
        assertThat(appConfig2.uiPreviewMode).isFalse
    }

    @Test
    fun `Given two app configs with same data, both are equal`() {
        val x = AppConfig(
            context = mockk(relaxed = true),
            purchasesAreCompletedBy = REVENUECAT,
            showInAppMessagesAutomatically = false,
            platformInfo = PlatformInfo(flavor = "native", version = "3.2.0"),
            proxyURL = null,
            store = Store.PLAY_STORE,
            isDebugBuild = false,
            apiKeyValidationResult = APIKeyValidator.ValidationResult.VALID,
        )
        val y = AppConfig(
            context = mockk(relaxed = true),
            purchasesAreCompletedBy = REVENUECAT,
            showInAppMessagesAutomatically = false,
            platformInfo = PlatformInfo(flavor = "native", version = "3.2.0"),
            proxyURL = null,
            store = Store.PLAY_STORE,
            isDebugBuild = false,
            apiKeyValidationResult = APIKeyValidator.ValidationResult.VALID,
        )

        assertThat(x).isEqualTo(y)
    }

    @Test
    fun `Given two app configs with different data, both are not equal`() {
        val x = AppConfig(
            context = mockk(relaxed = true),
            purchasesAreCompletedBy = REVENUECAT,
            showInAppMessagesAutomatically = false,
            platformInfo = PlatformInfo(flavor = "native", version = "3.2.0"),
            proxyURL = null,
            store = Store.PLAY_STORE,
            isDebugBuild = false,
            apiKeyValidationResult = APIKeyValidator.ValidationResult.VALID,
        )
        var y = AppConfig(
            context = mockk(relaxed = true),
            purchasesAreCompletedBy = MY_APP,
            showInAppMessagesAutomatically = false,
            platformInfo = PlatformInfo(flavor = "native", version = "3.2.0"),
            proxyURL = null,
            store = Store.PLAY_STORE,
            isDebugBuild = false,
            apiKeyValidationResult = APIKeyValidator.ValidationResult.VALID,
        )

        assertThat(x).isNotEqualTo(y)

        y = AppConfig(
            context = mockk(relaxed = true),
            purchasesAreCompletedBy = REVENUECAT,
            showInAppMessagesAutomatically = false,
            platformInfo = PlatformInfo(flavor = "native", version = "3.1.0"),
            proxyURL = null,
            store = Store.PLAY_STORE,
            isDebugBuild = false,
            apiKeyValidationResult = APIKeyValidator.ValidationResult.VALID,
        )

        assertThat(x).isNotEqualTo(y)

        y = AppConfig(
            context = mockk(relaxed = true),
            purchasesAreCompletedBy = REVENUECAT,
            showInAppMessagesAutomatically = false,
            platformInfo = PlatformInfo(flavor = "native", version = "3.2.0"),
            proxyURL = URL("https://a.com"),
            store = Store.PLAY_STORE,
            isDebugBuild = false,
            apiKeyValidationResult = APIKeyValidator.ValidationResult.VALID,
        )

        assertThat(x).isNotEqualTo(y)

        y = AppConfig(
            context = mockk(relaxed = true),
            purchasesAreCompletedBy = REVENUECAT,
            showInAppMessagesAutomatically = false,
            platformInfo = PlatformInfo(flavor = "native", version = "3.2.0"),
            proxyURL = null,
            store = Store.PLAY_STORE,
            isDebugBuild = false,
            apiKeyValidationResult = APIKeyValidator.ValidationResult.VALID,
            dangerousSettings = DangerousSettings(autoSyncPurchases = false)
        )

        assertThat(x).isNotEqualTo(y)

        y = AppConfig(
            context = mockk(relaxed = true),
            purchasesAreCompletedBy = REVENUECAT,
            showInAppMessagesAutomatically = false,
            platformInfo = PlatformInfo(flavor = "native", version = "3.2.0"),
            proxyURL = null,
            store = Store.PLAY_STORE,
            isDebugBuild = true,
            apiKeyValidationResult = APIKeyValidator.ValidationResult.VALID,
        )

        assertThat(x).isNotEqualTo(y)

        y = AppConfig(
            context = mockk(relaxed = true),
            purchasesAreCompletedBy = REVENUECAT,
            showInAppMessagesAutomatically = false,
            platformInfo = PlatformInfo(flavor = "native", version = "3.2.0"),
            proxyURL = null,
            store = Store.PLAY_STORE,
            isDebugBuild = false,
            apiKeyValidationResult = APIKeyValidator.ValidationResult.VALID,
            iamEnabled = true,
        )

        assertThat(x).isNotEqualTo(y)
    }

    @Test
    fun `Given two same app configs, their hashcodes are the same`() {
        val x = AppConfig(
            context = mockk(relaxed = true),
            purchasesAreCompletedBy = REVENUECAT,
            showInAppMessagesAutomatically = false,
            platformInfo = PlatformInfo(flavor = "native", version = "3.2.0"),
            proxyURL = null,
            store = Store.PLAY_STORE,
            isDebugBuild = false,
            apiKeyValidationResult = APIKeyValidator.ValidationResult.VALID,
        )
        val y = AppConfig(
            context = mockk(relaxed = true),
            purchasesAreCompletedBy = REVENUECAT,
            showInAppMessagesAutomatically = false,
            platformInfo = PlatformInfo(flavor = "native", version = "3.2.0"),
            proxyURL = null,
            store = Store.PLAY_STORE,
            isDebugBuild = false,
            apiKeyValidationResult = APIKeyValidator.ValidationResult.VALID,
        )
        assertThat(x.hashCode()).isEqualTo(y.hashCode())
    }

    @Test
    fun `toString works`() {
        val x = AppConfig(
            context = mockk(relaxed = true),
            purchasesAreCompletedBy = REVENUECAT,
            showInAppMessagesAutomatically = false,
            platformInfo = PlatformInfo(flavor = "native", version = "3.2.0"),
            proxyURL = null,
            store = Store.PLAY_STORE,
            isDebugBuild = false,
            apiKeyValidationResult = APIKeyValidator.ValidationResult.VALID,
        )
        assertThat(x.toString()).isEqualTo(
            "AppConfig(" +
                "platformInfo=PlatformInfo(flavor=native, version=3.2.0, additionalHeaders={}), " +
                "store=PLAY_STORE, " +
                "isDebugBuild=false, " +
                "dangerousSettings=DangerousSettings(" +
                "autoSyncPurchases=true, " +
                "customEntitlementComputation=false, " +
                "uiPreviewMode=false, " +
                "applyObfuscatedAccountIdToSubscriptionChanges=false, " +
                "allowTestStoreInReleaseBuild=false), " +
                "languageTag='', " +
                "versionName='', " +
                "packageName='', " +
                "finishTransactions=true, " +
                "showInAppMessagesAutomatically=false, " +
                "apiKeyValidationResult=VALID, " +
                "iamEnabled=false, " +
                "baseURL=https://api.revenuecat.com/)")
    }

    // region IAM login

    @Test
    fun `iamEnabled defaults to false`() {
        val appConfig = AppConfig(
            context = mockk(relaxed = true),
            purchasesAreCompletedBy = REVENUECAT,
            showInAppMessagesAutomatically = false,
            platformInfo = PlatformInfo(flavor = "native", version = "3.2.0"),
            proxyURL = null,
            store = Store.PLAY_STORE,
            isDebugBuild = false,
            apiKeyValidationResult = APIKeyValidator.ValidationResult.VALID,
        )
        assertThat(appConfig.iamEnabled).isFalse
    }

    @Test
    fun `iamEnabled is set from constructor`() {
        val appConfig = AppConfig(
            context = mockk(relaxed = true),
            purchasesAreCompletedBy = REVENUECAT,
            showInAppMessagesAutomatically = false,
            platformInfo = PlatformInfo(flavor = "native", version = "3.2.0"),
            proxyURL = null,
            store = Store.PLAY_STORE,
            isDebugBuild = false,
            apiKeyValidationResult = APIKeyValidator.ValidationResult.VALID,
            iamEnabled = true,
        )
        assertThat(appConfig.iamEnabled).isTrue
    }

    // endregion IAM login

    // region Fallback API host

    @Test
    fun `appConfig returns expected fallback URLs list when no proxy URL is set`() {
        val appConfig = AppConfig(
            context = mockk(relaxed = true),
            purchasesAreCompletedBy = REVENUECAT,
            showInAppMessagesAutomatically = false,
            platformInfo = PlatformInfo(flavor = "native", version = "3.2.0"),
            proxyURL = null,
            store = Store.PLAY_STORE,
            isDebugBuild = false,
            apiKeyValidationResult = APIKeyValidator.ValidationResult.VALID,
        )
        assertThat(appConfig.fallbackBaseURLs).isEqualTo(listOf(URL("https://api-production.8-lives-cat.io/")))
    }

    @Test
    fun `appConfig returns empty fallback URLs list when a proxy URL is set`() {
        val appConfig = AppConfig(
            context = mockk(relaxed = true),
            purchasesAreCompletedBy = REVENUECAT,
            showInAppMessagesAutomatically = false,
            platformInfo = PlatformInfo(flavor = "native", version = "3.2.0"),
            proxyURL = URL("https://proxy.com"),
            store = Store.PLAY_STORE,
            isDebugBuild = false,
            apiKeyValidationResult = APIKeyValidator.ValidationResult.VALID,
        )
        assertThat(appConfig.fallbackBaseURLs).isEmpty()
    }

    // endregion Fallback API host

    // region Platform additional headers

    @Test
    fun `platformAdditionalHeaders are empty when the platform info has none`() {
        val appConfig = createAppConfig(PlatformInfo(flavor = "native", version = "3.2.0"))

        assertThat(appConfig.platformAdditionalHeaders).isEmpty()
    }

    @Test
    fun `platformAdditionalHeaders contain the platform info additional headers`() {
        val headers = mapOf("X-Dart-Version" to "3.11.0 (stable)", "X-Flutter-Version" to "3.41.0")

        val appConfig = createAppConfig(PlatformInfo("flutter", "9.0.0", headers))

        assertThat(appConfig.platformAdditionalHeaders).isEqualTo(headers)
    }

    @Test
    fun `platformAdditionalHeaders ignore invalid headers`() {
        val invalidHeaders = mapOf(
            "" to "empty-name",
            "X Space" to "1",
            "X-Colon:" to "1",
            "X-Ñ" to "1",
            "X-New-Line" to "1\r\nX-Injected: 1",
            "X-Non-ASCII" to "ñ",
            "X-Delete" to "\u007F",
        )
        val validHeaders = mapOf("X-Valid!#\$%&'*+-.^_`|~" to "Tab\tand visible ASCII !\"#~")
        val expectedLogs = invalidHeaders.keys.map {
            LogMessage(LogLevel.WARN, ConfigureStrings.IGNORING_INVALID_ADDITIONAL_HEADER.format(it))
        }

        assertLogs(expectedLogs) {
            val appConfig = createAppConfig(PlatformInfo("flutter", "9.0.0", invalidHeaders + validHeaders))

            assertThat(appConfig.platformAdditionalHeaders).isEqualTo(validHeaders)
        }
    }

    @Test
    fun `platformAdditionalHeaders ignore names repeated with different case`() {
        val headers = mapOf(
            "X-Flutter-Version" to "3.41.0",
            "x-flutter-version" to "3.42.0",
            "x-dart-version" to "invalid\nvalue",
            "X-Dart-Version" to "3.11.0 (stable)",
        )
        val expectedLogs = listOf("X-Flutter-Version", "x-flutter-version").map {
            LogMessage(LogLevel.WARN, ConfigureStrings.IGNORING_DUPLICATE_ADDITIONAL_HEADER.format(it))
        }

        assertLogs(expectedLogs) {
            val appConfig = createAppConfig(PlatformInfo("flutter", "9.0.0", headers))

            assertThat(appConfig.platformAdditionalHeaders).isEqualTo(mapOf("X-Dart-Version" to "3.11.0 (stable)"))
        }
    }

    @Test
    fun `platformAdditionalHeaders do not change when the caller mutates its map`() {
        val headers = mutableMapOf("X-A" to "1")
        val appConfig = createAppConfig(PlatformInfo("flutter", "9.0.0", headers))

        headers["X-A"] = "2"
        headers["X-B"] = "3"

        assertThat(appConfig.platformAdditionalHeaders).isEqualTo(mapOf("X-A" to "1"))
    }

    private fun createAppConfig(platformInfo: PlatformInfo) = AppConfig(
        context = mockk(relaxed = true),
        purchasesAreCompletedBy = REVENUECAT,
        showInAppMessagesAutomatically = false,
        platformInfo = platformInfo,
        proxyURL = null,
        store = Store.PLAY_STORE,
        isDebugBuild = false,
        apiKeyValidationResult = APIKeyValidator.ValidationResult.VALID,
    )

    // endregion Platform additional headers
}
