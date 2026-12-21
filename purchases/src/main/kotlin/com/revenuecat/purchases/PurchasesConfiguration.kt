@file:OptIn(InternalRevenueCatAPI::class)

package com.revenuecat.purchases

import android.content.Context
import com.revenuecat.purchases.ads.events.AdTracker
import com.revenuecat.purchases.common.isDeviceProtectedStorageCompat
import com.revenuecat.purchases.galaxy.GalaxyBillingMode
import com.revenuecat.purchases.identity.AuthenticationConfiguration
import java.util.concurrent.ExecutorService

/**
 * Holds parameters to initialize the SDK. Create an instance of this class using the [Builder] and pass it to
 * [Purchases.configure].
 */
public open class PurchasesConfiguration(builder: Builder) {

    public val context: Context
    public val apiKey: String
    public val appUserID: String?

    @Deprecated(
        "observerMode is being deprecated in favor of purchasesAreCompletedBy.",
        ReplaceWith(
            "purchasesAreCompletedBy == MY_APP",
            "com.revenuecat.purchases.PurchasesAreCompletedBy.MY_APP",
        ),
    )
    public val observerMode: Boolean
        get() = when (purchasesAreCompletedBy) {
            PurchasesAreCompletedBy.REVENUECAT -> false
            PurchasesAreCompletedBy.MY_APP -> true
        }
    public val purchasesAreCompletedBy: PurchasesAreCompletedBy
    public val showInAppMessagesAutomatically: Boolean
    public val service: ExecutorService?
    public val store: Store
    public val diagnosticsEnabled: Boolean
    public val dangerousSettings: DangerousSettings
    public val verificationMode: EntitlementVerificationMode
    public val pendingTransactionsForPrepaidPlansEnabled: Boolean

    @Deprecated(
        "Use deviceIdentifierCollectionMode instead.",
        ReplaceWith(
            "deviceIdentifierCollectionMode == AUTOMATIC",
            "com.revenuecat.purchases.DeviceIdentifierCollectionMode.Companion.AUTOMATIC",
        ),
    )
    public val automaticDeviceIdentifierCollectionEnabled: Boolean
        get() = deviceIdentifierCollectionMode == DeviceIdentifierCollectionMode.AUTOMATIC
    public val deviceIdentifierCollectionMode: DeviceIdentifierCollectionMode
    public val preferredUILocaleOverride: String?

    public val galaxyBillingMode: GalaxyBillingMode

    @get:JvmSynthetic
    internal val authenticationConfiguration: AuthenticationConfiguration?

    @get:JvmSynthetic
    internal val iamEnabled: Boolean
        get() = authenticationConfiguration != null

    @get:JvmSynthetic
    internal val adTrackingEnabled: Boolean

    /** The startup ad recording setting used when restoring this configuration. */
    @InternalRevenueCatAPI
    @get:JvmSynthetic
    public val initialAdTrackingEnabled: Boolean
        get() = adTrackingEnabled

    init {
        this.context =
            if (builder.context.isDeviceProtectedStorageCompat) {
                builder.context
            } else {
                builder.context.applicationContext
            }
        this.apiKey = builder.apiKey.trim()
        this.appUserID = builder.appUserID
        this.purchasesAreCompletedBy = builder.purchasesAreCompletedBy
        this.service = builder.service
        this.store = builder.store
        this.diagnosticsEnabled = builder.diagnosticsEnabled
        this.verificationMode = builder.verificationMode
        this.dangerousSettings = builder.dangerousSettings
        this.showInAppMessagesAutomatically = builder.showInAppMessagesAutomatically
        this.pendingTransactionsForPrepaidPlansEnabled = builder.pendingTransactionsForPrepaidPlansEnabled
        this.deviceIdentifierCollectionMode = builder.deviceIdentifierCollectionMode
        this.preferredUILocaleOverride = builder.preferredUILocaleOverride

        this.galaxyBillingMode = builder.galaxyBillingMode
        this.authenticationConfiguration = builder.authenticationConfiguration
        this.adTrackingEnabled = builder.adTrackingEnabled
    }

    internal fun copy(
        appUserID: String? = this.appUserID,
        service: ExecutorService? = this.service,
    ): PurchasesConfiguration {
        var builder = Builder(context, apiKey)
            .appUserID(appUserID)
            .purchasesAreCompletedBy(purchasesAreCompletedBy)
            .store(store)
            .diagnosticsEnabled(diagnosticsEnabled)
            .entitlementVerificationMode(verificationMode)
            .dangerousSettings(dangerousSettings)
            .showInAppMessagesAutomatically(showInAppMessagesAutomatically)
            .pendingTransactionsForPrepaidPlansEnabled(pendingTransactionsForPrepaidPlansEnabled)
            .deviceIdentifierCollectionMode(deviceIdentifierCollectionMode)
            .preferredUILocaleOverride(preferredUILocaleOverride)
            .galaxyBillingMode(galaxyBillingMode)
            .adTrackingEnabled(adTrackingEnabled)
        builder.authenticationConfiguration = authenticationConfiguration
        if (service != null) {
            builder = builder.service(service)
        }
        return builder.build()
    }

    @SuppressWarnings("TooManyFunctions")
    public open class Builder(
        @get:JvmSynthetic internal val context: Context,
        @get:JvmSynthetic internal val apiKey: String,
    ) {

        @set:JvmSynthetic @get:JvmSynthetic
        internal var appUserID: String? = null

        @set:JvmSynthetic @get:JvmSynthetic
        internal var purchasesAreCompletedBy: PurchasesAreCompletedBy = PurchasesAreCompletedBy.REVENUECAT

        @set:JvmSynthetic @get:JvmSynthetic
        internal var showInAppMessagesAutomatically: Boolean = true

        @set:JvmSynthetic @get:JvmSynthetic
        internal var service: ExecutorService? = null

        @set:JvmSynthetic @get:JvmSynthetic
        internal var store: Store = Store.PLAY_STORE

        @set:JvmSynthetic @get:JvmSynthetic
        internal var diagnosticsEnabled: Boolean = false

        @set:JvmSynthetic @get:JvmSynthetic
        internal var verificationMode: EntitlementVerificationMode = EntitlementVerificationMode.default

        @set:JvmSynthetic @get:JvmSynthetic
        internal var dangerousSettings: DangerousSettings = DangerousSettings()

        @set:JvmSynthetic @get:JvmSynthetic
        internal var pendingTransactionsForPrepaidPlansEnabled: Boolean = false

        @set:JvmSynthetic @get:JvmSynthetic
        internal var deviceIdentifierCollectionMode: DeviceIdentifierCollectionMode =
            DeviceIdentifierCollectionMode.AUTOMATIC

        @set:JvmSynthetic @get:JvmSynthetic
        internal var preferredUILocaleOverride: String? = null

        @set:JvmSynthetic
        @get:JvmSynthetic
        internal var galaxyBillingMode: GalaxyBillingMode = GalaxyBillingMode.PRODUCTION

        @set:JvmSynthetic @get:JvmSynthetic
        internal var authenticationConfiguration: AuthenticationConfiguration? = null

        @set:JvmSynthetic @get:JvmSynthetic
        internal var adTrackingEnabled: Boolean = true

        /**
         * A unique id for identifying the user
         */
        public fun appUserID(appUserID: String?): Builder = apply {
            this.appUserID = appUserID
        }

        /**
         * Enable this setting to show in-app messages from Google Play automatically. Default is enabled.
         * For more info: https://rev.cat/googleplayinappmessaging
         *
         * If this setting is disabled, you can show the snackbar by calling
         * [Purchases.showInAppMessagesIfNeeded]
         */
        public fun showInAppMessagesAutomatically(showInAppMessagesAutomatically: Boolean): Builder = apply {
            this.showInAppMessagesAutomatically = showInAppMessagesAutomatically
        }

        /**
         * Sets whether the SDK starts recording new ad events. Defaults to `true`.
         *
         * Previously accepted events can still be stored, retried, and uploaded while recording is disabled.
         * Use [AdTracker.isEnabled] to change recording for the current SDK instance.
         */
        public fun adTrackingEnabled(adTrackingEnabled: Boolean): Builder = apply {
            this.adTrackingEnabled = adTrackingEnabled
        }

        /**
         * An optional boolean. Set this to TRUE if you have your own IAP implementation and
         * want to use only RevenueCat's backend. Default is FALSE. If you are on Android and setting this to TRUE,
         * you will have to acknowledge the purchases yourself.
         */
        @Deprecated(
            "observerMode() is being deprecated in favor of purchasesAreCompletedBy().",
            ReplaceWith(
                "purchasesAreCompletedBy(if (observerMode) MY_APP else REVENUECAT)",
                "com.revenuecat.purchases.PurchasesAreCompletedBy.REVENUECAT",
                "com.revenuecat.purchases.PurchasesAreCompletedBy.MY_APP",
            ),
        )
        public fun observerMode(observerMode: Boolean): Builder = apply {
            purchasesAreCompletedBy(
                if (observerMode) {
                    PurchasesAreCompletedBy.MY_APP
                } else {
                    PurchasesAreCompletedBy.REVENUECAT
                },
            )
        }

        /**
         * An optional setting. Set this to [MY_APP][PurchasesAreCompletedBy.MY_APP] if you have your own IAP
         * implementation and want to use only RevenueCat's backend. Default is
         * [REVENUECAT][PurchasesAreCompletedBy.REVENUECAT]. If you are on Android and setting this to
         * [MY_APP][PurchasesAreCompletedBy.MY_APP], you will have to acknowledge the purchases yourself.
         *
         * **Note:** failing to acknowledge a purchase within 3 days will lead to Google Play automatically issuing a
         * refund to the user.
         *
         * For more info, see
         * [revenuecat.com](https://www.revenuecat.com/docs/migrating-to-revenuecat/sdk-or-not/finishing-transactions)
         * and [developer.android.com](https://developer.android.com/google/play/billing/integrate#process).
         */
        public fun purchasesAreCompletedBy(purchasesAreCompletedBy: PurchasesAreCompletedBy): Builder = apply {
            this.purchasesAreCompletedBy = purchasesAreCompletedBy
        }

        /**
         * Executor service for performing backend operations. This can be used if you want to share an executor between
         * Purchases and your own code. If not passed in, one will be created.
         */
        public fun service(service: ExecutorService): Builder = apply {
            this.service = service
        }

        /**
         * The store in which to make purchases. See [Store] for supported stores.
         * @see Store
         */
        public fun store(store: Store): Builder = apply {
            this.store = store
        }

        /**
         * Enabling diagnostics sends performance and debugging information from the SDK to RevenueCat,
         * including response times, cache hits, and error codes.
         * No personal identifiable information will be collected.
         *
         * Diagnostics are not sent to RevenueCat by default. They can be enabled locally by calling this method
         * with `true`, or remotely only at the developer's request or with their explicit approval. A remote
         * setting takes precedence over the value configured here.
         *
         * Defaults to `false`.
         */
        public fun diagnosticsEnabled(diagnosticsEnabled: Boolean): Builder = apply {
            this.diagnosticsEnabled = diagnosticsEnabled
        }

        /**
         * Deprecated. Use [entitlementVerificationMode] instead.
         *
         * Enables signature verification of requests to the RevenueCat backend
         * and enables diagnostics reports to RevenueCat to help us analyze this feature.
         *
         * When changing from disabled to enabled, the SDK will clear the CustomerInfo cache.
         * This means users will need to connect to the internet to get their entitlements back.
         *
         * The result of the verification can be obtained from [EntitlementInfos.verification] or
         * [EntitlementInfo.verification].
         *
         * Default mode is disabled.
         *
         * @warning This function is marked as [ExperimentalPreviewRevenueCatPurchasesAPI] and may change in the future.
         */
        @Deprecated(
            "Use the new entitlementVerificationMode setter instead.",
            ReplaceWith("entitlementVerificationMode(EntitlementVerificationMode.INFORMATIONAL)"),
        )
        @JvmSynthetic
        @ExperimentalPreviewRevenueCatPurchasesAPI
        public fun informationalVerificationModeAndDiagnosticsEnabled(enabled: Boolean): Builder = apply {
            if (enabled) {
                this.verificationMode = EntitlementVerificationMode.INFORMATIONAL
                this.diagnosticsEnabled = true
            } else {
                this.verificationMode = EntitlementVerificationMode.DISABLED
                this.diagnosticsEnabled = false
            }
        }

        /**
         * Sets the [EntitlementVerificationMode] to perform signature verification of requests to the
         * RevenueCat backend.
         *
         * When changing from [EntitlementVerificationMode.DISABLED] to other modes, the SDK will clear the
         * CustomerInfo cache.
         * This means users will need to connect to the internet to get their entitlements back.
         *
         * The result of the verification can be obtained from [EntitlementInfos.verification] or
         * [EntitlementInfo.verification].
         *
         * Default mode is disabled. Please see https://rev.cat/trusted-entitlements for more info.
         */
        public fun entitlementVerificationMode(verificationMode: EntitlementVerificationMode): Builder = apply {
            this.verificationMode = verificationMode
        }

        /**
         * Only use a Dangerous Setting if suggested by RevenueCat support team.
         */
        public fun dangerousSettings(dangerousSettings: DangerousSettings): Builder = apply {
            this.dangerousSettings = dangerousSettings
        }

        /**
         * Enable this setting if you want to allow pending purchases for prepaid subscriptions (only supported
         * in Google Play). Note that entitlements are not granted until payment is done.
         * Default is disabled.
         */
        public fun pendingTransactionsForPrepaidPlansEnabled(
            pendingTransactionsForPrepaidPlansEnabled: Boolean,
        ): Builder = apply {
            this.pendingTransactionsForPrepaidPlansEnabled = pendingTransactionsForPrepaidPlansEnabled
        }

        /**
         * Default is [DeviceIdentifierCollectionMode.AUTOMATIC].
         */
        public fun deviceIdentifierCollectionMode(
            deviceIdentifierCollectionMode: DeviceIdentifierCollectionMode,
        ): Builder = apply {
            this.deviceIdentifierCollectionMode = deviceIdentifierCollectionMode
        }

        @Deprecated("Use deviceIdentifierCollectionMode")
        public fun automaticDeviceIdentifierCollectionEnabled(
            automaticDeviceIdentifierCollectionEnabled: Boolean,
        ): Builder = apply {
            this.deviceIdentifierCollectionMode = if (automaticDeviceIdentifierCollectionEnabled) {
                DeviceIdentifierCollectionMode.AUTOMATIC
            } else {
                DeviceIdentifierCollectionMode.MANUAL_ONLY
            }
        }

        /**
         * Sets the preferred UI locale for RevenueCat UI components like Paywalls and Customer Center.
         * This allows you to override the system locale and display the UI in a specific language.
         *
         * @param localeString The locale string in the format "language_COUNTRY" (e.g., "en_US", "es_ES", "de_DE").
         *                     Pass null to use the system default locale.
         *
         * **Note:** This only affects UI components from the RevenueCatUI module and requires
         * importing RevenueCatUI in your project.
         */
        public fun preferredUILocaleOverride(localeString: String?): Builder = apply {
            this.preferredUILocaleOverride = localeString
        }

        /**
         * The billing mode used by the Galaxy Store. Only applicable if using the Galaxy Store.
         * @see GalaxyBillingMode
         */
        public fun galaxyBillingMode(galaxyBillingMode: GalaxyBillingMode): Builder = apply {
            this.galaxyBillingMode = galaxyBillingMode
        }

        /**
         * Enables IAM: the SDK prefers token-based user sessions for communicating with the server. Default is
         * disabled.
         */
        @InternalRevenueCatAPI
        public fun authenticationConfiguration(authenticationConfiguration: AuthenticationConfiguration): Builder =
            apply {
                this.authenticationConfiguration = authenticationConfiguration
            }

        /**
         * Enabling this instructs the SDK to prefer using token-based user sessions
         * for communicating with the server. Default is disabled. `false` clears any [authenticationConfiguration].
         */
        @Deprecated("Use authenticationConfiguration instead.")
        @InternalRevenueCatAPI
        public fun iamEnabled(iamEnabled: Boolean): Builder = apply {
            this.authenticationConfiguration = if (iamEnabled) AuthenticationConfiguration.Builder().build() else null
        }

        /**
         * Creates a [PurchasesConfiguration] instance with the specified properties.
         */
        public open fun build(): PurchasesConfiguration {
            return PurchasesConfiguration(this)
        }
    }

    @Suppress("CyclomaticComplexMethod")
    public override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (javaClass != other?.javaClass) return false

        other as PurchasesConfiguration

        if (apiKey != other.apiKey) return false
        if (appUserID != other.appUserID) return false
        if (purchasesAreCompletedBy != other.purchasesAreCompletedBy) return false
        if (showInAppMessagesAutomatically != other.showInAppMessagesAutomatically) return false
        if (store != other.store) return false
        if (diagnosticsEnabled != other.diagnosticsEnabled) return false
        if (dangerousSettings != other.dangerousSettings) return false
        if (verificationMode != other.verificationMode) return false
        if (pendingTransactionsForPrepaidPlansEnabled != other.pendingTransactionsForPrepaidPlansEnabled) return false
        if (deviceIdentifierCollectionMode != other.deviceIdentifierCollectionMode) return false
        if (preferredUILocaleOverride != other.preferredUILocaleOverride) return false
        if (galaxyBillingMode != other.galaxyBillingMode) return false
        if (authenticationConfiguration != other.authenticationConfiguration) return false
        if (adTrackingEnabled != other.adTrackingEnabled) return false

        return true
    }

    public override fun hashCode(): Int {
        var result = apiKey.hashCode()
        result = 31 * result + (appUserID?.hashCode() ?: 0)
        result = 31 * result + purchasesAreCompletedBy.hashCode()
        result = 31 * result + showInAppMessagesAutomatically.hashCode()
        result = 31 * result + store.hashCode()
        result = 31 * result + diagnosticsEnabled.hashCode()
        result = 31 * result + dangerousSettings.hashCode()
        result = 31 * result + verificationMode.hashCode()
        result = 31 * result + pendingTransactionsForPrepaidPlansEnabled.hashCode()
        result = 31 * result + deviceIdentifierCollectionMode.hashCode()
        result = 31 * result + (preferredUILocaleOverride?.hashCode() ?: 0)
        result = 31 * result + (galaxyBillingMode.hashCode())
        result = 31 * result + (authenticationConfiguration?.hashCode() ?: 0)
        result = 31 * result + adTrackingEnabled.hashCode()
        return result
    }
}
