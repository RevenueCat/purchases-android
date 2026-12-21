package com.revenuecat.purchases

import android.content.Context
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.revenuecat.purchases.PurchasesAreCompletedBy.MY_APP
import com.revenuecat.purchases.PurchasesAreCompletedBy.REVENUECAT
import com.revenuecat.purchases.common.CurrentThreadExecutorService
import com.revenuecat.purchases.common.isDeviceProtectedStorageCompat
import com.revenuecat.purchases.galaxy.GalaxyBillingMode
import com.revenuecat.purchases.identity.AuthenticationConfiguration
import com.revenuecat.purchases.identity.AuthenticationDelegate
import io.mockk.every
import io.mockk.mockk
import org.assertj.core.api.Assertions.assertThat
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.util.concurrent.ExecutorService

@RunWith(AndroidJUnit4::class)
class PurchasesConfigurationTest {

    private val apiKey = "test-api-key"

    private lateinit var context: Context
    private lateinit var applicationContext: Context

    private lateinit var builder: PurchasesConfiguration.Builder

    @Before
    fun setup() {
        context = mockk()
        applicationContext = mockk()
        every { context.applicationContext } returns applicationContext
        every { context.isDeviceProtectedStorage } returns false
        every { applicationContext.applicationContext } returns applicationContext
        every { applicationContext.isDeviceProtectedStorage } returns false

        builder = PurchasesConfiguration.Builder(context, apiKey)
    }

    @Test
    fun `PurchasesConfiguration has expected default parameters`() {
        val purchasesConfiguration = builder.build()
        assertThat(purchasesConfiguration.apiKey).isEqualTo(apiKey)
        assertThat(purchasesConfiguration.context).isEqualTo(applicationContext)
        assertThat(purchasesConfiguration.appUserID).isNull()
        assertThat(purchasesConfiguration.observerMode).isFalse
        assertThat(purchasesConfiguration.purchasesAreCompletedBy).isEqualTo(REVENUECAT)
        assertThat(purchasesConfiguration.service).isNull()
        assertThat(purchasesConfiguration.store).isEqualTo(Store.PLAY_STORE)
        assertThat(purchasesConfiguration.diagnosticsEnabled).isFalse
        assertThat(purchasesConfiguration.verificationMode).isEqualTo(EntitlementVerificationMode.INFORMATIONAL)
        assertThat(purchasesConfiguration.dangerousSettings).isEqualTo(DangerousSettings(autoSyncPurchases = true))
        assertThat(purchasesConfiguration.showInAppMessagesAutomatically).isTrue
        assertThat(purchasesConfiguration.pendingTransactionsForPrepaidPlansEnabled).isFalse
        assertThat(purchasesConfiguration.deviceIdentifierCollectionMode)
            .isEqualTo(DeviceIdentifierCollectionMode.AUTOMATIC)
        assertThat(purchasesConfiguration.preferredUILocaleOverride).isNull()
        assertThat(purchasesConfiguration.iamEnabled).isFalse
        assertThat(purchasesConfiguration.authenticationConfiguration).isNull()
        assertThat(purchasesConfiguration.adTrackingEnabled).isTrue()
    }

    @Test
    fun `copy preserves the initial ad recording setting`() {
        val disabled = builder.adTrackingEnabled(false).build()
        val copy = disabled.copy(appUserID = "another-user")

        assertThat(copy.adTrackingEnabled).isFalse()
    }

    @Test
    fun `configuration equality depends on the initial ad recording setting`() {
        val enabled = builder.build()
        val disabled = builder.adTrackingEnabled(false).build()

        assertThat(disabled).isNotEqualTo(enabled)
        assertThat(disabled).isEqualTo(builder.build())
    }

    @Test
    fun `PurchasesConfiguration sets appUserId correctly`() {
        val testUserId = "test-user-id"
        val purchasesConfiguration = builder.appUserID(testUserId).build()
        assertThat(purchasesConfiguration.appUserID).isEqualTo(testUserId)
    }

    @Test
    fun `PurchasesConfiguration sets observerMode correctly`() {
        val purchasesConfiguration = builder.observerMode(true).build()
        assertThat(purchasesConfiguration.observerMode).isTrue
        assertThat(purchasesConfiguration.purchasesAreCompletedBy).isEqualTo(MY_APP)
    }

    @Test
    fun `PurchasesConfiguration sets purchasesAreCompletedBy correctly`() {
        val purchasesConfiguration = builder.purchasesAreCompletedBy(MY_APP).build()
        assertThat(purchasesConfiguration.purchasesAreCompletedBy).isEqualTo(MY_APP)
        assertThat(purchasesConfiguration.observerMode).isTrue
    }

    @Test
    fun `PurchasesConfiguration sets showInAppMessagesAutomatically correctly`() {
        val purchasesConfiguration = builder.showInAppMessagesAutomatically(false).build()
        assertThat(purchasesConfiguration.showInAppMessagesAutomatically).isFalse
    }

    @Test
    fun `PurchasesConfiguration sets service correctly`() {
        val serviceMock: ExecutorService = CurrentThreadExecutorService()
        val purchasesConfiguration = builder.service(serviceMock).build()
        assertThat(purchasesConfiguration.service).isEqualTo(serviceMock)
    }

    @Test
    fun `PurchasesConfiguration sets store correctly`() {
        val purchasesConfiguration = builder.store(Store.AMAZON).build()
        assertThat(purchasesConfiguration.store).isEqualTo(Store.AMAZON)
    }

    @Test
    fun `PurchasesConfiguration sets diagnosticsEnabled correctly`() {
        val purchasesConfiguration = builder.diagnosticsEnabled(true).build()
        assertThat(purchasesConfiguration.diagnosticsEnabled).isTrue
    }

    @Test
    fun `PurchasesConfiguration sets informational mode correctly`() {
        val purchasesConfiguration = builder.entitlementVerificationMode(
            EntitlementVerificationMode.INFORMATIONAL
        ).build()
        assertThat(purchasesConfiguration.verificationMode).isEqualTo(EntitlementVerificationMode.INFORMATIONAL)
    }

    @Test
    fun `PurchasesConfiguration sets pending prepaid support enabled correctly`() {
        val purchasesConfiguration = builder.pendingTransactionsForPrepaidPlansEnabled(true).build()
        assertThat(purchasesConfiguration.pendingTransactionsForPrepaidPlansEnabled).isTrue
    }

    @Test
    fun `PurchasesConfiguration sets dangerous settings correctly`() {
        val dangerousSettings = DangerousSettings(autoSyncPurchases = false)
        val purchasesConfiguration = builder.dangerousSettings(dangerousSettings).build()
        assertThat(purchasesConfiguration.dangerousSettings).isEqualTo(dangerousSettings)
    }

    @Test
    fun `PurchasesConfiguration sets deviceIdentifierCollectionMode correctly`() {
        val purchasesConfiguration = builder
            .deviceIdentifierCollectionMode(DeviceIdentifierCollectionMode.MANUAL_ONLY)
            .build()
        assertThat(purchasesConfiguration.deviceIdentifierCollectionMode)
            .isEqualTo(DeviceIdentifierCollectionMode.MANUAL_ONLY)
    }

    @Suppress("DEPRECATION")
    @Test
    fun `deprecated automaticDeviceIdentifierCollectionEnabled maps to deviceIdentifierCollectionMode`() {
        val disabled = builder.automaticDeviceIdentifierCollectionEnabled(false).build()
        assertThat(disabled.deviceIdentifierCollectionMode).isEqualTo(DeviceIdentifierCollectionMode.MANUAL_ONLY)
        assertThat(disabled.automaticDeviceIdentifierCollectionEnabled).isFalse

        val enabled = builder.automaticDeviceIdentifierCollectionEnabled(true).build()
        assertThat(enabled.deviceIdentifierCollectionMode).isEqualTo(DeviceIdentifierCollectionMode.AUTOMATIC)
        assertThat(enabled.automaticDeviceIdentifierCollectionEnabled).isTrue
    }

    @Suppress("DEPRECATION")
    @Test
    fun `last device identifier collection setting wins`() {
        val modeLast = PurchasesConfiguration.Builder(context, apiKey)
            .automaticDeviceIdentifierCollectionEnabled(true)
            .deviceIdentifierCollectionMode(DeviceIdentifierCollectionMode.MANUAL_ONLY)
            .build()
        assertThat(modeLast.deviceIdentifierCollectionMode).isEqualTo(DeviceIdentifierCollectionMode.MANUAL_ONLY)

        val booleanLast = PurchasesConfiguration.Builder(context, apiKey)
            .deviceIdentifierCollectionMode(DeviceIdentifierCollectionMode.MANUAL_ONLY)
            .automaticDeviceIdentifierCollectionEnabled(true)
            .build()
        assertThat(booleanLast.deviceIdentifierCollectionMode).isEqualTo(DeviceIdentifierCollectionMode.AUTOMATIC)
    }

    @Test
    fun `PurchasesConfiguration equality depends on deviceIdentifierCollectionMode`() {
        val automatic = PurchasesConfiguration.Builder(context, apiKey).build()
        val manualOnly = PurchasesConfiguration.Builder(context, apiKey)
            .deviceIdentifierCollectionMode(DeviceIdentifierCollectionMode.MANUAL_ONLY)
            .build()
        assertThat(automatic).isNotEqualTo(manualOnly)
        assertThat(automatic).isEqualTo(PurchasesConfiguration.Builder(context, apiKey).build())
    }

    @Test
    fun `PurchasesConfiguration trims api key`() {
        val purchasesConfiguration = PurchasesConfiguration.Builder(context, "  test-api-key  ").build()
        assertThat(purchasesConfiguration.apiKey).isEqualTo("test-api-key")
    }

    @Test
    fun `PurchasesConfiguration sets preferredUILocaleOverride correctly`() {
        val localeOverride = "de_DE"
        val purchasesConfiguration = builder.preferredUILocaleOverride(localeOverride).build()
        assertThat(purchasesConfiguration.preferredUILocaleOverride).isEqualTo(localeOverride)
    }

    @Test
    fun `PurchasesConfiguration handles null preferredUILocaleOverride`() {
        val purchasesConfiguration = builder.preferredUILocaleOverride(null).build()
        assertThat(purchasesConfiguration.preferredUILocaleOverride).isNull()
    }

    @Test
    fun `PurchasesConfiguration does not use application context if provided with device-protected storage context`() {
        // Arrange
        every { context.applicationContext } returns applicationContext
        every { context.isDeviceProtectedStorage } returns true
        builder = PurchasesConfiguration.Builder(context, apiKey)

        // Act
        val purchasesConfiguration = builder.build()

        // Assert
        assertThat(purchasesConfiguration.context.isDeviceProtectedStorageCompat).isTrue()
        assertThat(purchasesConfiguration.context).isEqualTo(context)
        assertThat(purchasesConfiguration.context).isNotEqualTo(applicationContext)
    }

    @Test
    fun `PurchasesConfiguration galaxyBillingMode defaults to production`() {
        val purchasesConfiguration = builder.build()
        assertThat(purchasesConfiguration.galaxyBillingMode).isEqualTo(GalaxyBillingMode.PRODUCTION)
    }

    @Test
    fun `PurchasesConfiguration sets galaxyBillingMode correctly`() {
        val purchasesConfiguration = builder.galaxyBillingMode(GalaxyBillingMode.TEST).build()
        assertThat(purchasesConfiguration.galaxyBillingMode).isEqualTo(GalaxyBillingMode.TEST)
    }

    @OptIn(InternalRevenueCatAPI::class)
    @Test
    fun `authenticationConfiguration enables IAM and keeps the delegate`() {
        val delegate = TestDelegate()
        val authConfiguration = AuthenticationConfiguration.Builder().delegate(delegate).build()

        val purchasesConfiguration = builder.authenticationConfiguration(authConfiguration).build()

        assertThat(purchasesConfiguration.iamEnabled).isTrue
        assertThat(purchasesConfiguration.authenticationConfiguration).isEqualTo(authConfiguration)
        assertThat(purchasesConfiguration.authenticationConfiguration?.delegate).isSameAs(delegate)
    }

    @OptIn(InternalRevenueCatAPI::class)
    @Test
    fun `authenticationConfiguration does not retain the delegate`() {
        val purchasesConfiguration = builder
            .authenticationConfiguration(AuthenticationConfiguration.Builder().delegate(TestDelegate()).build())
            .build()

        // GC is not guaranteed on the first request; a strong reference would keep the delegate forever.
        repeat(MAX_GC_ATTEMPTS) {
            if (purchasesConfiguration.authenticationConfiguration?.delegate == null) return@repeat
            System.gc()
        }

        assertThat(purchasesConfiguration.authenticationConfiguration?.delegate).isNull()
    }

    @OptIn(InternalRevenueCatAPI::class)
    @Test
    fun `authenticationConfiguration hashCode ignores the delegate`() {
        val first = AuthenticationConfiguration.Builder().delegate(TestDelegate()).build()
        val second = AuthenticationConfiguration.Builder().delegate(TestDelegate()).build()

        assertThat(first.hashCode()).isEqualTo(second.hashCode())
    }

    @OptIn(InternalRevenueCatAPI::class)
    @Test
    fun `later builder changes don't affect a built configuration`() {
        val purchasesConfiguration = builder
            .authenticationConfiguration(AuthenticationConfiguration.Builder().build())
            .build()

        @Suppress("DEPRECATION")
        builder.iamEnabled(false)

        assertThat(purchasesConfiguration.iamEnabled).isTrue
    }

    @OptIn(InternalRevenueCatAPI::class)
    @Test
    fun `copy preserves authenticationConfiguration`() {
        val authConfiguration = AuthenticationConfiguration.Builder().delegate(TestDelegate()).build()
        val purchasesConfiguration = builder.authenticationConfiguration(authConfiguration).build()

        val copy = purchasesConfiguration.copy(appUserID = "another-user")

        assertThat(copy.authenticationConfiguration).isEqualTo(authConfiguration)
    }

    @OptIn(InternalRevenueCatAPI::class)
    @Test
    fun `PurchasesConfiguration equality compares authenticationConfiguration by value`() {
        val delegate = TestDelegate()
        val first = PurchasesConfiguration.Builder(context, apiKey)
            .authenticationConfiguration(AuthenticationConfiguration.Builder().delegate(delegate).build())
            .build()
        val second = PurchasesConfiguration.Builder(context, apiKey)
            .authenticationConfiguration(AuthenticationConfiguration.Builder().delegate(delegate).build())
            .build()
        val otherDelegate = PurchasesConfiguration.Builder(context, apiKey)
            .authenticationConfiguration(AuthenticationConfiguration.Builder().delegate(TestDelegate()).build())
            .build()
        val disabled = PurchasesConfiguration.Builder(context, apiKey).build()

        assertThat(first).isEqualTo(second)
        assertThat(first.hashCode()).isEqualTo(second.hashCode())
        assertThat(first).isNotEqualTo(otherDelegate)
        assertThat(first).isNotEqualTo(disabled)
    }

    @Suppress("DEPRECATION")
    @OptIn(InternalRevenueCatAPI::class)
    @Test
    fun `deprecated iamEnabled true sets an empty authenticationConfiguration`() {
        val purchasesConfiguration = builder.iamEnabled(true).build()

        assertThat(purchasesConfiguration.iamEnabled).isTrue
        assertThat(purchasesConfiguration.authenticationConfiguration)
            .isEqualTo(AuthenticationConfiguration.Builder().build())
    }

    @Suppress("DEPRECATION")
    @OptIn(InternalRevenueCatAPI::class)
    @Test
    fun `deprecated iamEnabled false clears authenticationConfiguration`() {
        val purchasesConfiguration = builder
            .authenticationConfiguration(AuthenticationConfiguration.Builder().delegate(TestDelegate()).build())
            .iamEnabled(false)
            .build()

        assertThat(purchasesConfiguration.iamEnabled).isFalse
        assertThat(purchasesConfiguration.authenticationConfiguration).isNull()
    }

    @Suppress("DEPRECATION")
    @OptIn(InternalRevenueCatAPI::class)
    @Test
    fun `deprecated iamEnabled false after true disables IAM`() {
        val purchasesConfiguration = builder.iamEnabled(true).iamEnabled(false).build()

        assertThat(purchasesConfiguration.authenticationConfiguration).isNull()
    }

    private companion object {
        const val MAX_GC_ATTEMPTS = 50
    }

    @OptIn(InternalRevenueCatAPI::class)
    private class TestDelegate : AuthenticationDelegate {
        override fun authenticatorDidEncounterError(error: PurchasesError) = Unit
    }
}
