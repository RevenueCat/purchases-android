package com.revenuecat.purchases

import android.Manifest
import android.app.Application
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.revenuecat.purchases.backup.RevenueCatBackupAgent
import com.revenuecat.purchases.common.BillingAbstract
import com.revenuecat.purchases.common.PlatformInfo
import com.revenuecat.purchases.common.caching.DeviceCache
import com.revenuecat.purchases.common.diagnostics.DiagnosticsFileHelper
import com.revenuecat.purchases.common.sdksettings.DiagnosticsSettings
import com.revenuecat.purchases.common.sdksettings.SdkSettings
import io.mockk.clearAllMocks
import io.mockk.every
import io.mockk.mockk
import io.mockk.slot
import io.mockk.spyk
import io.mockk.verify
import kotlinx.coroutines.runBlocking
import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.api.Assertions.assertThatExceptionOfType
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

@RunWith(AndroidJUnit4::class)
class PurchasesFactoryTest {

    private val applicationMock = mockk<Context>()
    private val contextMock = mockk<Context>().apply {
        every { applicationContext } returns applicationMock
        every { isDeviceProtectedStorage } returns false
        every { checkCallingOrSelfPermission(Manifest.permission.INTERNET) } returns PackageManager.PERMISSION_GRANTED
    }
    private val apiKeyValidatorMock = mockk<APIKeyValidator>()

    private lateinit var purchasesFactory: PurchasesFactory

    private companion object {
        const val FILE_DELETION_TIMEOUT_MS = 1_000L
        const val FILE_DELETION_POLL_MS = 20L
        const val BACKGROUND_WRITE_TIMEOUT_MS = 5_000L
    }

    @Before
    fun setup() {
        purchasesFactory = PurchasesFactory(isDebugBuild = { true }, apiKeyValidatorMock)

        every {
            apiKeyValidatorMock.validateAndLog("fakeApiKey", Store.PLAY_STORE)
        } returns APIKeyValidator.ValidationResult.VALID
    }

    @After
    fun tearDown() {
        clearAllMocks()
    }

    @Test
    fun `creating purchase checks context has INTERNET permission`() {
        val configuration = createConfiguration()
        every {
            applicationMock.checkCallingOrSelfPermission(Manifest.permission.INTERNET)
        } returns PackageManager.PERMISSION_DENIED
        assertThatExceptionOfType(IllegalArgumentException::class.java).isThrownBy {
            purchasesFactory.validateConfiguration(configuration)
        }.withMessage("Purchases requires INTERNET permission.")
    }

    @Test
    fun `each new Purchases instance starts with its configured ad recording setting`() {
        val first = createPurchases { adTrackingEnabled(false) }
        try {
            val tracker = first.purchasesOrchestrator.adTracker
            assertThat(tracker.isEnabled).isFalse()

            tracker.isEnabled = true
            assertThat(first.purchasesOrchestrator.currentConfiguration.adTrackingEnabled).isFalse()
        } finally {
            first.close()
        }

        val second = createPurchases { adTrackingEnabled(false) }
        try {
            assertThat(second.purchasesOrchestrator.adTracker.isEnabled).isFalse()
        } finally {
            second.close()
        }
    }

    @Test
    fun `creating purchase checks api key is not empty`() {
        val configuration = createConfiguration(testApiKey = "")
        every {
            applicationMock.checkCallingOrSelfPermission(Manifest.permission.INTERNET)
        } returns PackageManager.PERMISSION_GRANTED
        assertThatExceptionOfType(IllegalArgumentException::class.java).isThrownBy {
            purchasesFactory.validateConfiguration(configuration)
        }.withMessage("API key must be set. Get this from the RevenueCat web app")
    }

    @Test
    fun `creating purchase checks context application context is an application`() {
        val configuration = createConfiguration()
        val nonApplicationContextMock = mockk<Context>()
        every {
            applicationMock.checkCallingOrSelfPermission(Manifest.permission.INTERNET)
        } returns PackageManager.PERMISSION_GRANTED
        every {
            applicationMock.applicationContext
        } returns nonApplicationContextMock
        assertThatExceptionOfType(IllegalArgumentException::class.java).isThrownBy {
            purchasesFactory.validateConfiguration(configuration)
        }.withMessage("Needs an application context.")
    }

    @Test
    fun `creating purchase validates api key is valid`() {
        val configuration = createConfiguration()
        val applicationContextMock = mockk<Application>()
        every {
            applicationMock.checkCallingOrSelfPermission(Manifest.permission.INTERNET)
        } returns PackageManager.PERMISSION_GRANTED
        every {
            applicationMock.applicationContext
        } returns applicationContextMock
        purchasesFactory.validateConfiguration(configuration)
        verify(exactly = 1) { apiKeyValidatorMock.validateAndLog("fakeApiKey", Store.PLAY_STORE) }
    }

    @Test
    fun `configuring SDK with simulated store api key in release mode shows error activity`() {
        // Arrange
        purchasesFactory = PurchasesFactory(
            isDebugBuild = { false },
            apiKeyValidator = apiKeyValidatorMock,
        )
        val applicationContextMock = mockk<Application>()
        val intentSlot = slot<Intent>()
        every {
            applicationMock.checkCallingOrSelfPermission(Manifest.permission.INTERNET)
        } returns PackageManager.PERMISSION_GRANTED
        every {
            applicationMock.packageName
        } returns "package-name"
        every {
            applicationMock.applicationContext
        } returns applicationContextMock
        every {
            applicationMock.startActivity(capture(intentSlot))
        } returns Unit
        every {
            apiKeyValidatorMock.validateAndLog("fakeApiKey", Store.PLAY_STORE)
        } returns APIKeyValidator.ValidationResult.SIMULATED_STORE
        every {
            apiKeyValidatorMock.redactApiKey(any())
        } returns "a_redacted_api_key"

        // Act
        purchasesFactory.validateConfiguration(createConfiguration())

        // Assert
        verify(exactly = 1) { applicationMock.startActivity(any()) }
        val capturedIntent = intentSlot.captured
        assertThat(capturedIntent.component?.className).isEqualTo(SimulatedStoreErrorDialogActivity::class.java.name)
        assertThat(capturedIntent.flags and Intent.FLAG_ACTIVITY_NEW_TASK).isEqualTo(Intent.FLAG_ACTIVITY_NEW_TASK)
        assertThat(capturedIntent.getStringExtra("redactedApiKey")).isEqualTo("a_redacted_api_key")
    }

    @OptIn(InternalRevenueCatAPI::class)
    @Test
    fun `configuring SDK with simulated store api key in release mode and uiPreviewMode does not show error activity`() {
        // Arrange
        purchasesFactory = PurchasesFactory(
            isDebugBuild = { false },
            apiKeyValidator = apiKeyValidatorMock,
        )
        val applicationContextMock = mockk<Application>()
        every {
            applicationMock.checkCallingOrSelfPermission(Manifest.permission.INTERNET)
        } returns PackageManager.PERMISSION_GRANTED
        every {
            applicationMock.applicationContext
        } returns applicationContextMock
        every {
            apiKeyValidatorMock.validateAndLog("fakeApiKey", Store.PLAY_STORE)
        } returns APIKeyValidator.ValidationResult.SIMULATED_STORE

        // Act
        purchasesFactory.validateConfiguration(
            createConfiguration(
                dangerousSettings = DangerousSettings.forPreviewMode(),
            ),
        )

        // Assert
        verify(exactly = 0) { applicationMock.startActivity(any()) }
    }

    @Test
    fun `forcing Test Store in release builds skips the check`() {
        // Arrange
        var isDebugBuildCalled = false
        purchasesFactory = PurchasesFactory(
            isDebugBuild = {
                isDebugBuildCalled = true
                false
            },
            apiKeyValidator = apiKeyValidatorMock,
        )
        val applicationContextMock = mockk<Application>()
        every {
            applicationMock.checkCallingOrSelfPermission(Manifest.permission.INTERNET)
        } returns PackageManager.PERMISSION_GRANTED
        every {
            applicationMock.applicationContext
        } returns applicationContextMock
        every {
            apiKeyValidatorMock.validateAndLog("fakeApiKey", Store.PLAY_STORE)
        } returns APIKeyValidator.ValidationResult.SIMULATED_STORE

        // Act
        val dangerousSettings = DangerousSettings().apply {
            forceAllowTestStoreInReleaseBuilds()
        }
        purchasesFactory.validateConfiguration(
            createConfiguration(
                dangerousSettings = dangerousSettings,
            ),
        )

        // Assert
        verify(exactly = 0) { applicationMock.startActivity(any()) }
        assertThat(isDebugBuildCalled).isFalse
    }

    @Test
    fun `creating purchases with remote config enabled provides audiences config to the orchestrator`() {
        val application = spyk(ApplicationProvider.getApplicationContext<Application>())
        every { application.applicationContext } returns application
        every { application.checkCallingOrSelfPermission(Manifest.permission.INTERNET) } returns
            PackageManager.PERMISSION_GRANTED
        val configuration = PurchasesConfiguration.Builder(application, "fakeApiKey")
            .appUserID("appUserID")
            .store(Store.PLAY_STORE)
            .build()

        val purchases = purchasesFactory.createPurchases(
            configuration = configuration,
            platformInfo = PlatformInfo(flavor = "test", version = null),
            proxyURL = null,
            overrideBillingAbstract = mockk<BillingAbstract>(relaxed = true),
        )

        assertThat(purchases.purchasesOrchestrator.audiencesConfigProvider).isNotNull()
        assertThat(purchases.purchasesOrchestrator.sdkSettingsConfigProvider).isNotNull()
        assertThat(purchases.purchasesOrchestrator.subscriberDimensionsConfigProvider).isNotNull()
        purchases.close()
    }

    @Test
    fun `creating purchases with iamEnabled threads it into the constructed TokenManager`() {
        val application = spyk(ApplicationProvider.getApplicationContext<Application>())
        every { application.applicationContext } returns application
        every { application.checkCallingOrSelfPermission(Manifest.permission.INTERNET) } returns
            PackageManager.PERMISSION_GRANTED
        val configuration = PurchasesConfiguration.Builder(application, "fakeApiKey")
            .appUserID("appUserID")
            .store(Store.PLAY_STORE)
            .iamEnabled(true)
            .build()

        val purchases = purchasesFactory.createPurchases(
            configuration = configuration,
            platformInfo = PlatformInfo(flavor = "test", version = null),
            proxyURL = null,
            overrideBillingAbstract = mockk<BillingAbstract>(relaxed = true),
        )

        assertThat(purchases.purchasesOrchestrator.tokenManager.enabled).isTrue()
        purchases.close()
    }

    @Test
    fun `creating purchases without iamEnabled constructs a disabled TokenManager`() {
        val application = spyk(ApplicationProvider.getApplicationContext<Application>())
        every { application.applicationContext } returns application
        every { application.checkCallingOrSelfPermission(Manifest.permission.INTERNET) } returns
            PackageManager.PERMISSION_GRANTED
        val configuration = PurchasesConfiguration.Builder(application, "fakeApiKey")
            .appUserID("appUserID")
            .store(Store.PLAY_STORE)
            .build()

        val purchases = purchasesFactory.createPurchases(
            configuration = configuration,
            platformInfo = PlatformInfo(flavor = "test", version = null),
            proxyURL = null,
            overrideBillingAbstract = mockk<BillingAbstract>(relaxed = true),
        )

        assertThat(purchases.purchasesOrchestrator.tokenManager.enabled).isFalse()
        purchases.close()
    }

    @Test
    fun `creating purchases with custom entitlement computation constructs the config graph disabled`() {
        val application = spyk(ApplicationProvider.getApplicationContext<Application>())
        every { application.applicationContext } returns application
        every { application.checkCallingOrSelfPermission(Manifest.permission.INTERNET) } returns
            PackageManager.PERMISSION_GRANTED
        val configuration = PurchasesConfiguration.Builder(application, "fakeApiKey")
            .appUserID("appUserID")
            .store(Store.PLAY_STORE)
            .dangerousSettings(DangerousSettings(customEntitlementComputation = true))
            .build()

        val purchases = purchasesFactory.createPurchases(
            configuration = configuration,
            platformInfo = PlatformInfo(flavor = "test", version = null),
            proxyURL = null,
            overrideBillingAbstract = mockk<BillingAbstract>(relaxed = true),
        )

        // The graph is constructed (non-null) but disabled: workflow reads refuse with ConfigurationError
        // before touching the network.
        assertThat(purchases.purchasesOrchestrator.audiencesConfigProvider).isNotNull()
        assertThat(purchases.purchasesOrchestrator.sdkSettingsConfigProvider).isNotNull()
        assertThat(purchases.purchasesOrchestrator.subscriberDimensionsConfigProvider).isNotNull()
        assertThatExceptionOfType(PurchasesException::class.java)
            .isThrownBy { runBlocking { purchases.purchasesOrchestrator.getWorkflow("some-workflow") } }
            .matches { it.code == PurchasesErrorCode.ConfigurationError }
        purchases.close()
    }

    // region diagnostics

    // Diagnostics are always collected on disk; the only observable effect of the remote decision at this level
    // is whether the diagnostics file survives it, so these seed an (empty) file and watch what happens to it.

    @Test
    fun `remote settings without a diagnostics value delete the file when the SDK flag is off`() {
        val purchases = createPurchases { diagnosticsEnabled(false) }
        val diagnosticsFile = createEmptyDiagnosticsFile()

        purchases.purchasesOrchestrator.onSdkSettingsChanged(SdkSettings.DEFAULT)

        assertThat(awaitDiagnosticsFileDeletion(diagnosticsFile)).isTrue()
        purchases.close()
    }

    @Test
    fun `remote settings without a diagnostics value keep the file when the SDK flag is on`() {
        val purchases = createPurchases { diagnosticsEnabled(true) }
        val diagnosticsFile = createEmptyDiagnosticsFile()

        purchases.purchasesOrchestrator.onSdkSettingsChanged(SdkSettings.DEFAULT)

        assertThat(awaitDiagnosticsFileDeletion(diagnosticsFile)).isFalse()
        purchases.close()
    }

    @Test
    fun `a remote disabled diagnostics setting deletes the file even when the SDK flag is on`() {
        val purchases = createPurchases { diagnosticsEnabled(true) }
        val diagnosticsFile = createEmptyDiagnosticsFile()

        purchases.purchasesOrchestrator.onSdkSettingsChanged(
            SdkSettings(diagnostics = DiagnosticsSettings(enabled = false)),
        )

        assertThat(awaitDiagnosticsFileDeletion(diagnosticsFile)).isTrue()
        purchases.close()
    }

    @Test
    fun `the diagnostics file survives configure until the remote decision when remote config is enabled`() {
        val diagnosticsFile = createEmptyDiagnosticsFile()
        val purchases = createPurchases { diagnosticsEnabled(false) }

        assertThat(awaitDiagnosticsFileDeletion(diagnosticsFile)).isFalse()
        purchases.close()
    }

    @Test
    fun `custom entitlement computation deletes the diagnostics file at configure without a remote decision`() {
        val diagnosticsFile = createEmptyDiagnosticsFile()
        val purchases = createPurchases {
            dangerousSettings(DangerousSettings(customEntitlementComputation = true))
        }

        assertThat(awaitDiagnosticsFileDeletion(diagnosticsFile)).isTrue()
        purchases.close()
    }

    @Test
    fun `offerings cache executor runs one task at a time and lets its idle thread exit`() {
        val executor = purchasesFactory.createOfferingsCacheExecutor()

        assertThat(executor.maximumPoolSize).isEqualTo(1)
        assertThat(executor.allowsCoreThreadTimeOut()).isTrue
        executor.shutdown()
    }

    @OptIn(InternalRevenueCatAPI::class)
    @Test
    fun `ui preview mode has no diagnostics to act on a remote disabled setting`() {
        val purchases = createPurchases {
            diagnosticsEnabled(true)
            dangerousSettings(DangerousSettings.forPreviewMode())
        }
        val diagnosticsFile = createEmptyDiagnosticsFile()

        purchases.purchasesOrchestrator.onSdkSettingsChanged(
            SdkSettings(diagnostics = DiagnosticsSettings(enabled = false)),
        )

        assertThat(awaitDiagnosticsFileDeletion(diagnosticsFile)).isFalse()
        purchases.close()
    }

    // endregion

    @Test
    fun `creating purchases migrates the offerings response older versions stored in shared preferences`() {
        val legacyKey = "com.revenuecat.purchases.fakeApiKey.offeringsResponse"
        val preferences = ApplicationProvider.getApplicationContext<Application>()
            .getSharedPreferences(RevenueCatBackupAgent.REVENUECAT_PREFS_FILE_NAME, Context.MODE_PRIVATE)
        preferences.edit().putString(legacyKey, "{}").commit()
        val deviceCache = DeviceCache(preferences, "fakeApiKey")

        val purchases = createPurchases { }

        assertThat(preferences.contains(legacyKey)).isFalse
        val deadline = System.currentTimeMillis() + BACKGROUND_WRITE_TIMEOUT_MS
        while (deviceCache.getOfferingsResponseChecksum() == null && System.currentTimeMillis() < deadline) {
            Thread.sleep(FILE_DELETION_POLL_MS)
        }
        assertThat(deviceCache.getOfferingsResponseChecksum()).isNotNull
        purchases.close()
    }

    private fun createEmptyDiagnosticsFile(): File {
        val filesDir = ApplicationProvider.getApplicationContext<Application>().filesDir
        return File(filesDir, DiagnosticsFileHelper.DIAGNOSTICS_FILE_PATH).apply {
            parentFile?.mkdirs()
            assertThat(createNewFile()).isTrue()
        }
    }

    /** Waits for the delete, which runs on the SDK's events thread; false if the file is still there afterwards. */
    private fun awaitDiagnosticsFileDeletion(file: File): Boolean {
        val deadline = System.currentTimeMillis() + FILE_DELETION_TIMEOUT_MS
        while (file.exists() && System.currentTimeMillis() < deadline) {
            Thread.sleep(FILE_DELETION_POLL_MS)
        }
        return !file.exists()
    }

    private fun createPurchases(configure: PurchasesConfiguration.Builder.() -> Unit): Purchases {
        val application = spyk(ApplicationProvider.getApplicationContext<Application>())
        every { application.applicationContext } returns application
        every { application.checkCallingOrSelfPermission(Manifest.permission.INTERNET) } returns
            PackageManager.PERMISSION_GRANTED
        val configuration = PurchasesConfiguration.Builder(application, "fakeApiKey")
            .appUserID("appUserID")
            .store(Store.PLAY_STORE)
            .apply(configure)
            .build()
        return purchasesFactory.createPurchases(
            configuration = configuration,
            platformInfo = PlatformInfo(flavor = "test", version = null),
            proxyURL = null,
            overrideBillingAbstract = mockk<BillingAbstract>(relaxed = true),
        )
    }

    private fun createConfiguration(
        testApiKey: String = "fakeApiKey",
        dangerousSettings: DangerousSettings = DangerousSettings(),
    ): PurchasesConfiguration {
        return PurchasesConfiguration.Builder(contextMock, testApiKey)
            .appUserID("appUserID")
            .store(Store.PLAY_STORE)
            .dangerousSettings(dangerousSettings)
            .build()
    }
}
