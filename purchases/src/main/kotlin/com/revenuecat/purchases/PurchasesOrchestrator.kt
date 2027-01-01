@file:OptIn(InternalRevenueCatAPI::class)

package com.revenuecat.purchases

import android.app.Activity
import android.app.Application
import android.app.backup.BackupManager
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.util.Pair
import androidx.annotation.VisibleForTesting
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.ProcessLifecycleOwner
import com.android.billingclient.api.BillingClient
import com.android.billingclient.api.BillingClientStateListener
import com.android.billingclient.api.BillingResult
import com.android.billingclient.api.PendingPurchasesParams
import com.revenuecat.purchases.ads.ConfiguredAdRewardsProvider
import com.revenuecat.purchases.ads.events.AdTracker
import com.revenuecat.purchases.blockstore.BlockstoreHelper
import com.revenuecat.purchases.checkpoints.CheckpointIdentifierValidator
import com.revenuecat.purchases.checkpoints.CheckpointResolution
import com.revenuecat.purchases.checkpoints.CheckpointType
import com.revenuecat.purchases.checkpoints.CheckpointWorkflowResolver
import com.revenuecat.purchases.checkpoints.CheckpointWorkflowResolverImpl
import com.revenuecat.purchases.checkpoints.StandardCheckpointIdentifier
import com.revenuecat.purchases.checkpoints.toCheckpointEvent
import com.revenuecat.purchases.common.AppConfig
import com.revenuecat.purchases.common.Backend
import com.revenuecat.purchases.common.BackendErrorCode
import com.revenuecat.purchases.common.BillingAbstract
import com.revenuecat.purchases.common.Config
import com.revenuecat.purchases.common.Constants
import com.revenuecat.purchases.common.DateProvider
import com.revenuecat.purchases.common.DefaultDateProvider
import com.revenuecat.purchases.common.DefaultLocaleProvider
import com.revenuecat.purchases.common.Delay
import com.revenuecat.purchases.common.Dispatcher
import com.revenuecat.purchases.common.LogIntent
import com.revenuecat.purchases.common.PlatformInfo
import com.revenuecat.purchases.common.ReceiptInfo
import com.revenuecat.purchases.common.ReplaceProductInfo
import com.revenuecat.purchases.common.SubscriberAttributeError
import com.revenuecat.purchases.common.audiences.AudiencesConfigProvider
import com.revenuecat.purchases.common.between
import com.revenuecat.purchases.common.caching.DeviceCache
import com.revenuecat.purchases.common.checkpoints.CheckpointDeliveries
import com.revenuecat.purchases.common.checkpoints.CheckpointsConfigProvider
import com.revenuecat.purchases.common.checkpoints.createCheckpointDeliveries
import com.revenuecat.purchases.common.currentLogHandler
import com.revenuecat.purchases.common.debugLog
import com.revenuecat.purchases.common.debugLogsEnabled
import com.revenuecat.purchases.common.diagnostics.DiagnosticsSynchronizer
import com.revenuecat.purchases.common.diagnostics.DiagnosticsTracker
import com.revenuecat.purchases.common.errorLog
import com.revenuecat.purchases.common.events.EventsManager
import com.revenuecat.purchases.common.events.FeatureEvent
import com.revenuecat.purchases.common.localrules.LocalRulesEvaluator
import com.revenuecat.purchases.common.localrules.RulesDimensionValue
import com.revenuecat.purchases.common.log
import com.revenuecat.purchases.common.networking.TokenManager
import com.revenuecat.purchases.common.offerings.OfferingsManager
import com.revenuecat.purchases.common.offlineentitlements.OfflineEntitlementsManager
import com.revenuecat.purchases.common.offlineentitlements.ProductEntitlementMapping
import com.revenuecat.purchases.common.remoteconfig.RemoteConfigFetchContext
import com.revenuecat.purchases.common.remoteconfig.RemoteConfigManager
import com.revenuecat.purchases.common.sdksettings.SdkSettings
import com.revenuecat.purchases.common.sdksettings.SdkSettingsConfigProvider
import com.revenuecat.purchases.common.sdksettings.SdkSettingsListener
import com.revenuecat.purchases.common.sha1
import com.revenuecat.purchases.common.subscriberattributes.SubscriberAttributeKey
import com.revenuecat.purchases.common.subscriberdimensions.SubscriberDimensionsConfigProvider
import com.revenuecat.purchases.common.uiconfig.UiConfigProvider
import com.revenuecat.purchases.common.verboseLog
import com.revenuecat.purchases.common.warnLog
import com.revenuecat.purchases.common.workflows.BranchResolver
import com.revenuecat.purchases.common.workflows.BranchResolverImpl
import com.revenuecat.purchases.common.workflows.PublishedWorkflow
import com.revenuecat.purchases.common.workflows.WorkflowActionID
import com.revenuecat.purchases.common.workflows.WorkflowManager
import com.revenuecat.purchases.common.workflows.WorkflowResolution
import com.revenuecat.purchases.common.workflows.WorkflowStep
import com.revenuecat.purchases.common.workflows.WorkflowStepID
import com.revenuecat.purchases.common.workflows.WorkflowTriggerAction
import com.revenuecat.purchases.common.workflows.WorkflowsConfigProvider
import com.revenuecat.purchases.customercenter.CustomerCenterListener
import com.revenuecat.purchases.deeplinks.WebPurchaseRedemptionHelper
import com.revenuecat.purchases.google.isSuccessful
import com.revenuecat.purchases.google.originalGooglePurchase
import com.revenuecat.purchases.identity.Authentication
import com.revenuecat.purchases.identity.AuthenticationReporter
import com.revenuecat.purchases.identity.Identity
import com.revenuecat.purchases.identity.IdentityLinking
import com.revenuecat.purchases.identity.IdentityManager
import com.revenuecat.purchases.interfaces.Callback
import com.revenuecat.purchases.interfaces.GetAdRewardsCallback
import com.revenuecat.purchases.interfaces.GetAmazonLWAConsentStatusCallback
import com.revenuecat.purchases.interfaces.GetCustomerCenterConfigCallback
import com.revenuecat.purchases.interfaces.GetPackagesForPurchaseCallback
import com.revenuecat.purchases.interfaces.GetRewardVerificationResultCallback
import com.revenuecat.purchases.interfaces.GetStoreProductsCallback
import com.revenuecat.purchases.interfaces.GetStorefrontCallback
import com.revenuecat.purchases.interfaces.GetStorefrontLocaleCallback
import com.revenuecat.purchases.interfaces.GetVirtualCurrenciesCallback
import com.revenuecat.purchases.interfaces.LogInCallback
import com.revenuecat.purchases.interfaces.ManageSubscriptionsCallback
import com.revenuecat.purchases.interfaces.ProductChangeCallback
import com.revenuecat.purchases.interfaces.PurchaseCallback
import com.revenuecat.purchases.interfaces.PurchaseErrorCallback
import com.revenuecat.purchases.interfaces.ReceiveCustomerInfoCallback
import com.revenuecat.purchases.interfaces.ReceiveOfferingsCallback
import com.revenuecat.purchases.interfaces.RedeemWebPurchaseListener
import com.revenuecat.purchases.interfaces.SyncAttributesAndOfferingsCallback
import com.revenuecat.purchases.interfaces.SyncPurchasesCallback
import com.revenuecat.purchases.interfaces.UpdatedCustomerInfoListener
import com.revenuecat.purchases.models.BillingFeature
import com.revenuecat.purchases.models.GooglePurchasingData
import com.revenuecat.purchases.models.GoogleStoreProduct
import com.revenuecat.purchases.models.InAppMessageType
import com.revenuecat.purchases.models.PurchasingData
import com.revenuecat.purchases.models.StoreProduct
import com.revenuecat.purchases.models.StoreReplacementMode
import com.revenuecat.purchases.models.StoreTransaction
import com.revenuecat.purchases.models.toStoreReplacementModeOrNull
import com.revenuecat.purchases.paywalls.DownloadedFontFamily
import com.revenuecat.purchases.paywalls.FontLoader
import com.revenuecat.purchases.paywalls.PaywallPresentedCache
import com.revenuecat.purchases.paywalls.events.PaywallEvent
import com.revenuecat.purchases.storage.DefaultFileRepository
import com.revenuecat.purchases.storage.FileRepository
import com.revenuecat.purchases.strings.AttributionStrings
import com.revenuecat.purchases.strings.BillingStrings
import com.revenuecat.purchases.strings.ConfigureStrings
import com.revenuecat.purchases.strings.CustomerInfoStrings
import com.revenuecat.purchases.strings.IdentityStrings
import com.revenuecat.purchases.strings.PurchaseStrings
import com.revenuecat.purchases.strings.RestoreStrings
import com.revenuecat.purchases.strings.SyncAttributesAndOfferingsStrings
import com.revenuecat.purchases.strings.VirtualCurrencyStrings
import com.revenuecat.purchases.subscriberattributes.SubscriberAttributesManager
import com.revenuecat.purchases.subscriberattributes.toCustomerAttributes
import com.revenuecat.purchases.utils.CurrentActivityTracker
import com.revenuecat.purchases.utils.CustomActivityLifecycleHandler
import com.revenuecat.purchases.utils.PurchaseParamsValidator
import com.revenuecat.purchases.utils.RateLimiter
import com.revenuecat.purchases.utils.Result
import com.revenuecat.purchases.utils.isAndroidNOrNewer
import com.revenuecat.purchases.virtualcurrencies.VirtualCurrencies
import com.revenuecat.purchases.virtualcurrencies.VirtualCurrencyManager
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.suspendCancellableCoroutine
import java.net.URL
import java.util.Collections
import java.util.Date
import java.util.Locale
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicReference
import kotlin.coroutines.resume
import kotlin.time.Duration
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds

@Suppress("LongParameterList", "LargeClass", "TooManyFunctions")
internal class PurchasesOrchestrator(
    private val application: Application,
    backingFieldAppUserID: String?,
    private val backend: Backend,
    private val billing: BillingAbstract,
    private val deviceCache: DeviceCache,
    private val identityManager: IdentityManager,
    private val subscriberAttributesManager: SubscriberAttributesManager,
    var appConfig: AppConfig,
    private val customerInfoHelper: CustomerInfoHelper,
    private val customerInfoUpdateHandler: CustomerInfoUpdateHandler,
    private val diagnosticsSynchronizer: DiagnosticsSynchronizer?,
    private val diagnosticsTrackerIfEnabled: DiagnosticsTracker?,
    private val dateProvider: DateProvider = DefaultDateProvider(),
    @get:VisibleForTesting(otherwise = VisibleForTesting.PRIVATE)
    val offlineEntitlementsManager: OfflineEntitlementsManager,
    private val postReceiptHelper: PostReceiptHelper,
    private val postTransactionWithProductDetailsHelper: PostTransactionWithProductDetailsHelper,
    private val postPendingTransactionsHelper: PostPendingTransactionsHelper,
    private val syncPurchasesHelper: SyncPurchasesHelper,
    private val offeringsManager: OfferingsManager,
    private val eventsManager: EventsManager,
    private val adEventsManager: EventsManager,
    private val paywallPresentedCache: PaywallPresentedCache,
    private val purchasesStateCache: PurchasesStateCache,
    // This is nullable due to: https://github.com/RevenueCat/purchases-flutter/issues/408
    private val mainHandler: Handler? = Handler(Looper.getMainLooper()),
    private val dispatcher: Dispatcher,
    private val initialConfiguration: PurchasesConfiguration,
    private val fontLoader: FontLoader,
    private val localeProvider: DefaultLocaleProvider,
    private val webPurchaseRedemptionHelper: WebPurchaseRedemptionHelper =
        WebPurchaseRedemptionHelper(
            backend,
            identityManager,
            offlineEntitlementsManager,
            customerInfoUpdateHandler,
        ),
    private val virtualCurrencyManager: VirtualCurrencyManager,
    private val purchaseParamsValidator: PurchaseParamsValidator,

    private val workflowManager: WorkflowManager,
    val processLifecycleOwnerProvider: () -> LifecycleOwner = { ProcessLifecycleOwner.get() },
    private val blockstoreHelper: BlockstoreHelper = BlockstoreHelper(application, identityManager),
    private val backupManager: BackupManager = BackupManager(application),
    // PurchasesFactory passes the repository with the configured CDN resolver; this default has none.
    val fileRepository: FileRepository = DefaultFileRepository(application, assetURLResolver = { listOf(it) }),
    private val remoteConfigManager: RemoteConfigManager,
    private val configuredAdRewardsProvider: ConfiguredAdRewardsProvider,
    private val uiConfigProvider: UiConfigProvider,
    private val workflowsConfigProvider: WorkflowsConfigProvider,
    private val checkpointsConfigProvider: CheckpointsConfigProvider,
    @get:VisibleForTesting(otherwise = VisibleForTesting.PRIVATE)
    internal val audiencesConfigProvider: AudiencesConfigProvider,
    @get:VisibleForTesting(otherwise = VisibleForTesting.PRIVATE)
    internal val sdkSettingsConfigProvider: SdkSettingsConfigProvider,
    @get:VisibleForTesting(otherwise = VisibleForTesting.PRIVATE)
    internal val subscriberDimensionsConfigProvider: SubscriberDimensionsConfigProvider,
    @get:VisibleForTesting(otherwise = VisibleForTesting.PRIVATE)
    internal val tokenManager: TokenManager,
    val adTracker: AdTracker = AdTracker(
        eventsManager = adEventsManager,
        initialAdTrackingEnabled = initialConfiguration.adTrackingEnabled,
    ),
    private val currentActivityTracker: CurrentActivityTracker = CurrentActivityTracker,
    private val localRulesEvaluator: LocalRulesEvaluator = LocalRulesEvaluator(
        providers = emptyList(),
        currentAppUserId = { identityManager.currentAppUserID },
        dateProvider = dateProvider,
    ),
    private val deliveryHistory: CheckpointDeliveries? = createCheckpointDeliveries(
        application,
        CheckpointDeliveries.currentAppUserID(identityManager, deviceCache),
        dateProvider,
    ),
    @OptIn(InternalRevenueCatAPI::class)
    private val checkpointWorkflowResolver: CheckpointWorkflowResolver = CheckpointWorkflowResolverImpl(
        workflowManager = workflowManager,
        uiConfigProvider = uiConfigProvider,
        checkpointsConfigProvider = checkpointsConfigProvider,
        audiencesConfigProvider = audiencesConfigProvider,
        localRulesEvaluator = localRulesEvaluator,
        getOfferings = { Purchases.sharedInstance.awaitOfferings() },
        eventCountSourceAt = { date ->
            checkNotNull(deliveryHistory) { "Checkpoint delivery history is unavailable" }.sourceAt(date)
        },
        track = { Purchases.sharedInstance.purchasesOrchestrator.track(it) },
        dateProvider = dateProvider,
    ),
    @OptIn(InternalRevenueCatAPI::class)
    // With remote config off there is no audiences topic to read, so every branch takes its
    // fallback through the provider. No separate resolver is needed for that.
    private val branchResolver: BranchResolver = BranchResolverImpl(
        audiencesConfigProvider = audiencesConfigProvider,
        localRulesEvaluator = localRulesEvaluator,
    ),
) : LifecycleDelegate, CustomActivityLifecycleHandler, SdkSettingsListener {

    internal var state: PurchasesState
        get() = purchasesStateCache.purchasesState
        set(value) {
            purchasesStateCache.purchasesState = value
        }

    val cachedCurrentOfferingIdentifier: String?
        get() = offeringsManager.cachedCurrentOfferingIdentifier

    val cachedOfferings: Offerings?
        get() = offeringsManager.cachedOfferings

    val currentConfiguration: PurchasesConfiguration
        get() = if (initialConfiguration.appUserID == null) {
            initialConfiguration
        } else {
            initialConfiguration.copy(appUserID = this.appUserID)
        }

    var finishTransactions: Boolean
        @Synchronized get() = appConfig.finishTransactions

        @Synchronized set(value) {
            appConfig.finishTransactions = value
        }

    val appUserID: String
        @Synchronized get() = identityManager.currentAppUserID

    var updatedCustomerInfoListener: UpdatedCustomerInfoListener?
        @Synchronized get() = customerInfoUpdateHandler.updatedCustomerInfoListener

        @Synchronized set(value) {
            customerInfoUpdateHandler.updatedCustomerInfoListener = value
        }

    @get:Synchronized
    @set:Synchronized
    var customerCenterListener: CustomerCenterListener? = null

    @get:Synchronized
    @set:Synchronized
    var trackedEventListener: TrackedEventListener? = null

    @get:Synchronized
    @set:Synchronized
    var debugEventListener: DebugEventListener? by eventsManager::debugEventListener

    /**
     * Storage for the RevenueCat UI module's checkpoints manager, which owns the checkpoint listener and any
     * in-flight checkpoint presentation. Untyped because that type lives in the UI module, which this module
     * must not depend on; only the UI module reads and writes it. Living here rather than in a UI-module
     * singleton ties that state to the lifetime of this instance.
     */
    @get:Synchronized
    @set:Synchronized
    var checkpointManagerSlot: Any? = null

    val currentActivity: Activity?
        get() = currentActivityTracker.currentActivity

    private var foregroundNumber = 0L
    private val checkpointForeground = MutableStateFlow<CheckpointForeground?>(null)

    private data class CheckpointForeground(val token: Long, val startsSession: Boolean, val timestampMillis: Long)

    val checkpointForegrounds: Flow<Long>
        get() = channelFlow {
            checkpointForeground.collectLatest { foreground ->
                if (foreground == null) return@collectLatest
                suspendCancellableCoroutine<Unit> { continuation ->
                    whenIdentitySettled { continuation.resume(Unit) }
                }
                currentActivityTracker.activityChanges.first { currentActivity != null }
                send(foreground.token)
            }
        }

    fun isCurrentCheckpointForeground(foreground: Long): Boolean = checkpointForeground.value?.token == foreground

    fun isCheckpointSessionStart(foreground: Long): Boolean =
        checkpointForeground.value?.let { it.token == foreground && it.startsSession } == true

    suspend fun awaitStandardCheckpointActivity(foreground: Long): Boolean {
        while (isCurrentCheckpointForeground(foreground)) {
            if (currentActivity != null) return true
            combine(checkpointForeground, currentActivityTracker.activityChanges) { _, _ ->
                !isCurrentCheckpointForeground(foreground) || currentActivity != null
            }.first { it }
        }
        return false
    }

    /** The cached product-entitlement mapping, read and parsed on each call; null when none has been fetched yet. */
    fun productEntitlementMapping(): ProductEntitlementMapping? = deviceCache.getProductEntitlementMapping()

    val isAnonymous: Boolean
        get() = identityManager.currentUserIsAnonymous()

    val store: Store
        get() = appConfig.store

    private val lifecycleHandler: AppLifecycleHandler by lazy {
        AppLifecycleHandler(this)
    }

    var allowSharingPlayStoreAccount: Boolean
        get() {
            val currentValue = synchronized(this) { state.allowSharingPlayStoreAccount }
            return currentValue ?: identityManager.currentUserIsAnonymous()
        }

        @Synchronized set(value) {
            state = state.copy(allowSharingPlayStoreAccount = value)
        }

    @SuppressWarnings("MagicNumber")
    private val lastSyncAttributesAndOfferingsRateLimiter = RateLimiter(5, 60.seconds)

    @SuppressWarnings("MagicNumber")
    private val preferredLocaleOverrideRateLimiter = RateLimiter(2, 60.seconds)

    // Guarded by this. Base plans launched in this session, per subscription. Never cleared: a late purchase arrives
    // after its own launch has ended, e.g. a checkout cancelled and approved later. Bounded by the app's base plans.
    private val launchedBasePlanIdsByProductId = mutableMapOf<String, MutableSet<String>>()

    var storefrontCountryCode: String? = null
        private set

    val storefrontLocale: Locale?
        get() = storefrontCountryCode?.let { Locale.Builder().setRegion(it).build() }

    @Volatile
    private var _preferredUILocaleOverride: String? = initialConfiguration.preferredUILocaleOverride

    val preferredUILocaleOverride: String?
        get() = _preferredUILocaleOverride

    // Identity-operation state, guarded by identityLock: whether a bootstrap or an explicit IAM identity change is
    // in flight, and what waits for it, in arrival order.
    private val identityLock = Any()
    private var identityOperationInFlight = false
    private val awaitingIdentity = mutableListOf<AwaitingIdentity>()

    private sealed interface AwaitingIdentity {
        class Write(val action: (bootstrapped: Boolean) -> Unit) : AwaitingIdentity
        class Operation(val run: () -> Unit) : AwaitingIdentity
    }

    // Set while a foreground pass waits for the bootstrap, so later foregrounds don't queue another one.
    private val foregroundPassAwaitingIdentity = AtomicBoolean(false)

    private val authenticationReporter = AuthenticationReporter(
        ::dispatch,
        currentAppUserID = { identityManager.currentAppUserID },
        currentAccessToken = tokenManager::currentAccessToken,
    ).apply { delegate = initialConfiguration.authenticationConfiguration?.delegate }

    /** IAM login and logout for other RevenueCat SDKs; see [Authentication]. */
    val authentication: Authentication by lazy {
        Authentication(
            authenticationReporter,
            tokenManager,
            currentAppUserID = { identityManager.currentAppUserID },
            flows = object : Authentication.IdentityFlows {
                override fun logIn(
                    identity: Identity,
                    linking: IdentityLinking,
                    callback: ReceiveCustomerInfoCallback,
                ) = this@PurchasesOrchestrator.logIn(identity, linking, callback)

                override fun logOut(callback: ReceiveCustomerInfoCallback) =
                    this@PurchasesOrchestrator.logOut(callback)
            },
            customEntitlementComputation = appConfig.customEntitlementComputation,
            mainDispatch = ::dispatch,
        )
    }

    private val checkpointAppUserID = CheckpointDeliveries.currentAppUserID(identityManager, deviceCache)

    init {
        // Initialize locale provider with the initial preferred locale override
        localeProvider.setPreferredLocaleOverride(_preferredUILocaleOverride)

        identityManager.configure(backingFieldAppUserID)
        tokenManager.setTokenUpdateListener(authenticationReporter::report)
        // At the switch itself, not after the login's follow-up: a failed CustomerInfo fetch still switched users.
        identityManager.setIdentityChangeListener {
            if (tokenManager.enabled) authenticationReporter.currentUserChanged()
        }
        sdkSettingsConfigProvider.listener = this

        billing.stateListener = object : BillingAbstract.StateListener {
            override fun onConnectionReady() {
                billing.getStorefront(
                    onSuccess = { countryCode ->
                        storefrontCountryCode = countryCode
                        debugLog { BillingStrings.BILLING_COUNTRY_CODE.format(countryCode) }
                    },
                    onError = { error ->
                        errorLog(error)
                    },
                )
            }

            override fun onConnected() {
                // A user about to be replaced by the IAM bootstrap mustn't get these purchases; the foreground
                // pass after the bootstrap syncs them for the new user.
                identityManager.checkIAMLoginNeeded { needed ->
                    if (!needed) postPendingTransactionsHelper.syncPendingPurchaseQueue(allowSharingPlayStoreAccount)
                }
            }
        }
        billing.purchasesUpdatedListener = getPurchasesUpdatedListener()
        billing.startConnection()

        dispatch {
            // This needs to happen after the billing client listeners have been set. This is because
            // we perform operations with the billing client in the lifecycle observer methods.
            processLifecycleOwnerProvider().lifecycle.addObserver(lifecycleHandler)
            application.registerActivityLifecycleCallbacks(this)
        }

        if (!appConfig.dangerousSettings.autoSyncPurchases) {
            log(LogIntent.WARNING) { ConfigureStrings.AUTO_SYNC_PURCHASES_DISABLED }
        }
    }

    override fun onSdkSettingsChanged(settings: SdkSettings) {
        diagnosticsTrackerIfEnabled?.applyRemoteCollectionSetting(settings.diagnostics?.enabled)
    }

    /** @suppress */
    override fun onAppBackgrounded() {
        synchronized(this) {
            if (!state.appInBackground && !appConfig.uiPreviewMode && !remoteConfigManager.isDisabled) {
                deviceCache.cacheLastCheckpointBackgroundTime(dateProvider.now.time)
            }
            state = state.copy(appInBackground = true)
            checkpointForeground.value = null
        }
        log(LogIntent.DEBUG) { ConfigureStrings.APP_BACKGROUNDED }
        debugEventListener?.onDebugEventReceived(
            DebugEvent(name = DebugEventName.APP_BACKGROUNDED),
        )
        appConfig.isAppBackgrounded = true
        if (!appConfig.uiPreviewMode) {
            synchronizeSubscriberAttributesIfNeeded(Delay.NONE)
            flushEvents(Delay.NONE)
        }
    }

    /** @suppress */
    override fun onAppForegrounded() {
        val firstTimeInForeground: Boolean
        synchronized(this) {
            firstTimeInForeground = state.firstTimeInForeground
            if (state.appInBackground && !appConfig.uiPreviewMode && !remoteConfigManager.isDisabled) {
                val foregroundTime = dateProvider.now.time
                val lastBackgroundTime = deviceCache.getLastCheckpointBackgroundTime()
                val startsSession = lastBackgroundTime == null ||
                    foregroundTime - lastBackgroundTime >= 30.minutes.inWholeMilliseconds
                checkpointForeground.value = CheckpointForeground(++foregroundNumber, startsSession, foregroundTime)
            }
            state = state.copy(appInBackground = false, firstTimeInForeground = false)
        }
        log(LogIntent.DEBUG) { ConfigureStrings.APP_FOREGROUNDED }
        appConfig.isAppBackgrounded = false

        enqueue {
            if (appConfig.uiPreviewMode) return@enqueue

            if (!foregroundPassAwaitingIdentity.compareAndSet(false, true)) return@enqueue
            whenIdentitySettled { bootstrapped ->
                foregroundPassAwaitingIdentity.set(false)
                // A successful bootstrap already fetched the new user's CustomerInfo.
                enqueue { runForegroundWork(firstTimeInForeground, refreshCustomerInfo = !bootstrapped) }
            }
        }
    }

    private fun runForegroundWork(firstTimeInForeground: Boolean, refreshCustomerInfo: Boolean) {
        remoteConfigManager.refreshRemoteConfigIfStale(
            appInBackground = false,
            appUserID = identityManager.currentAppUserID,
            fetchContext = if (firstTimeInForeground) {
                RemoteConfigFetchContext.AppStart
            } else {
                RemoteConfigFetchContext.Foreground
            },
        )
        if (firstTimeInForeground) {
            // After the refresh above so the resolution joins that request instead of priming its own.
            sdkSettingsConfigProvider.ensureSettingsDelivered()
        }
        offlineEntitlementsManager.updateProductEntitlementMappingCache()

        if (refreshCustomerInfo && shouldRefreshCustomerInfo(firstTimeInForeground)) {
            log(LogIntent.DEBUG) { CustomerInfoStrings.CUSTOMERINFO_STALE_UPDATING_FOREGROUND }
            customerInfoHelper.retrieveCustomerInfo(
                identityManager.currentAppUserID,
                fetchPolicy = CacheFetchPolicy.FETCH_CURRENT,
                appInBackground = false,
                allowSharingPlayStoreAccount = allowSharingPlayStoreAccount,
                callback = object : ReceiveCustomerInfoCallback {
                    override fun onReceived(customerInfo: CustomerInfo) {
                        blockstoreHelper.storeUserIdIfNeeded(customerInfo)
                    }

                    override fun onError(error: PurchasesError) {
                        // no-op
                    }
                },
            )
        }
        customerInfoUpdateHandler.checkPromotionalEntitlementExpirations()
        offeringsManager.onAppForeground(identityManager.currentAppUserID)
        postPendingTransactionsHelper.syncPendingPurchaseQueue(allowSharingPlayStoreAccount)
        synchronizeSubscriberAttributesIfNeeded(Delay.DEFAULT)
        flushEvents(Delay.DEFAULT)
        if (firstTimeInForeground && isAndroidNOrNewer()) {
            diagnosticsSynchronizer?.syncDiagnosticsFileIfNeeded()
        }
    }

    override fun onActivityStarted(activity: Activity) {
        currentActivityTracker.onActivityStarted(activity)
        if (appConfig.showInAppMessagesAutomatically) {
            showInAppMessagesIfNeeded(activity, InAppMessageType.values().toList())
        }
    }

    override fun onActivityStopped(activity: Activity) {
        currentActivityTracker.onActivityStopped(activity)
    }

    override fun onActivityPaused(activity: Activity) {
        flushEvents(Delay.NONE)
    }

    fun redeemWebPurchase(
        webPurchaseRedemption: WebPurchaseRedemption,
        listener: RedeemWebPurchaseListener,
    ) {
        whenIdentitySettled { webPurchaseRedemptionHelper.handleRedeemWebPurchase(webPurchaseRedemption, listener) }
    }

    // region Public Methods

    @OptIn(InternalRevenueCatAPI::class)
    suspend fun resolveCheckpoint(
        checkpointIdentifier: String,
        customVariables: Map<String, RulesDimensionValue>,
        traceId: String,
    ): CheckpointResolution = resolveCheckpoint(checkpointIdentifier, customVariables, traceId, CheckpointType.CUSTOM)

    suspend fun resolveCheckpoint(
        checkpointIdentifier: String,
        customVariables: Map<String, RulesDimensionValue>,
        traceId: String,
        checkpointType: CheckpointType,
    ): CheckpointResolution {
        val identifier = when (checkpointType) {
            CheckpointType.CUSTOM -> CheckpointIdentifierValidator.normalize(checkpointIdentifier)
            CheckpointType.STANDARD -> checkpointIdentifier.lowercase()
        }
        val validIdentifier = when (checkpointType) {
            CheckpointType.CUSTOM -> CheckpointIdentifierValidator.isValid(identifier)
            CheckpointType.STANDARD -> StandardCheckpointIdentifier.isKnown(identifier)
        }
        if (!validIdentifier) {
            throw PurchasesException(
                PurchasesError(
                    PurchasesErrorCode.ConfigurationError,
                    "Invalid checkpoint identifier: '$checkpointIdentifier'",
                ),
            )
        }
        val appUserID = checkpointAppUserID()
        val resolved = checkpointWorkflowResolver.resolve(identifier, customVariables, traceId)
        // Never attach a delivery record to a user other than the one the hit was resolved for.
        val resolution = if (appUserID == checkpointAppUserID()) {
            recordCheckpointDeliveryOnPresentation(resolved, appUserID)
            resolved
        } else {
            CheckpointResolution.NoAction(CheckpointResolution.NoAction.Reason.CONFIGURATION_UNAVAILABLE, traceId)
        }
        track(resolution.toCheckpointEvent(identifier, dateProvider.now, checkpointType))
        return resolution
    }

    suspend fun resolveStandardCheckpoint(
        checkpointIdentifier: StandardCheckpointIdentifier,
        foreground: Long?,
        traceId: String,
        expectedAppUserID: String,
    ): CheckpointResolution? {
        val triggerTimeMillis = if (foreground == null) {
            dateProvider.now.time
        } else {
            checkpointForeground.value?.takeIf { it.token == foreground }?.timestampMillis ?: return null
        }
        return resolveStandardCheckpointAtTime(checkpointIdentifier, traceId, expectedAppUserID, triggerTimeMillis)
    }

    @Suppress("ReturnCount")
    suspend fun resolveStandardCheckpointAtTime(
        checkpointIdentifier: StandardCheckpointIdentifier,
        traceId: String,
        expectedAppUserID: String,
        triggerTimeMillis: Long,
    ): CheckpointResolution? {
        if (appConfig.uiPreviewMode || remoteConfigManager.isDisabled || appUserID != expectedAppUserID) return null
        val identifier = checkpointIdentifier.value
        val deliveryAppUserID = checkpointAppUserID()
        val resolverEvents = mutableListOf<FeatureEvent>()
        val resolution = checkpointWorkflowResolver.resolve(identifier, emptyMap(), traceId) { resolverEvents += it }
        if (appUserID != expectedAppUserID || deliveryAppUserID != checkpointAppUserID()) return null
        resolverEvents.forEach { track(it, expectedAppUserID) }
        recordCheckpointDeliveryOnPresentation(resolution, deliveryAppUserID)
        val event = resolution.toCheckpointEvent(identifier, Date(triggerTimeMillis), CheckpointType.STANDARD)
        track(event.copy(appUserID = expectedAppUserID))
        return resolution
    }

    private fun recordCheckpointDeliveryOnPresentation(resolution: CheckpointResolution, appUserID: String?) {
        val ruleId = when (resolution) {
            is CheckpointResolution.MatchedWorkflow -> resolution.checkpointRuleId
            is CheckpointResolution.MatchedOffering -> resolution.checkpointRuleId
            is CheckpointResolution.MatchedAd, is CheckpointResolution.NoAction -> null
        }
        if (deliveryHistory != null && appUserID != null && ruleId != null) {
            resolution.onPresented.set { deliveryHistory.record(appUserID, ruleId) }
        }
    }

    fun getStorefrontCountryCode(callback: GetStorefrontCallback) {
        storefrontCountryCode?.let {
            callback.onReceived(it)
        } ?: run {
            billing.getStorefront(
                onSuccess = { countryCode ->
                    storefrontCountryCode = countryCode
                    callback.onReceived(countryCode)
                },
                onError = { error ->
                    errorLog(error)
                    callback.onError(error)
                },
            )
        }
    }

    @ExperimentalPreviewRevenueCatPurchasesAPI
    fun getStorefrontLocale(callback: GetStorefrontLocaleCallback) {
        getStorefrontCountryCode(
            object : GetStorefrontCallback {
                override fun onReceived(storefrontCountryCode: String) {
                    callback.onReceived(
                        storefrontLocale = Locale.Builder().setRegion(storefrontCountryCode).build(),
                    )
                }

                override fun onError(error: PurchasesError) {
                    callback.onError(error)
                }
            },
        )
    }

    fun syncAttributesAndOfferingsIfNeeded(
        callback: SyncAttributesAndOfferingsCallback,
    ) {
        val receiveOfferingsCallback = object : ReceiveOfferingsCallback {
            override fun onReceived(offerings: Offerings) {
                callback.onSuccess(offerings)
            }

            override fun onError(error: PurchasesError) {
                callback.onError(error)
            }
        }

        if (!lastSyncAttributesAndOfferingsRateLimiter.shouldProceed()) {
            log(LogIntent.WARNING) {
                SyncAttributesAndOfferingsStrings.RATE_LIMIT_REACHED.format(
                    lastSyncAttributesAndOfferingsRateLimiter.maxCallsInPeriod,
                    lastSyncAttributesAndOfferingsRateLimiter.periodSeconds.inWholeSeconds,
                )
            }

            getOfferings(receiveOfferingsCallback)
            return
        }

        val firstBlockingError = AtomicReference<PurchasesError?>()

        /**
         * Whether an attribute sync error should prevent offerings from being fetched.
         */
        val shouldBlockOfferingsFetch = { error: PurchasesError, attributeErrors: List<SubscriberAttributeError> ->
            error.code != PurchasesErrorCode.InvalidSubscriberAttributesError ||
                attributeErrors.isEmpty() ||
                attributeErrors.any {
                    it.backendErrorCode != BackendErrorCode.BackendInvalidSubscriberAttributes.value ||
                        !it.keyName.startsWith("$")
                }
        }

        subscriberAttributesManager.synchronizeSubscriberAttributesForAllUsers(
            appUserID,
            Delay.jitterOnlyIfInBackground(state.appInBackground),
            syncedAttribute = { error, attributeErrors ->
                // Reserved-only 7263 errors are non-blocking because those attributes cannot always be updated.
                if (error != null && shouldBlockOfferingsFetch(error, attributeErrors)) {
                    firstBlockingError.compareAndSet(null, error)
                }
            },
            completion = {
                firstBlockingError.get()?.let(callback::onError) ?: run {
                    remoteConfigManager.refreshRemoteConfig(
                        state.appInBackground,
                        appUserID,
                        RemoteConfigFetchContext.Read,
                    )
                    getOfferings(receiveOfferingsCallback, fetchCurrent = true)
                }
            },
        )
    }

    fun syncPurchases(
        listener: SyncPurchasesCallback? = null,
    ) {
        if (appConfig.apiKeyValidationResult == APIKeyValidator.ValidationResult.SIMULATED_STORE) {
            log(LogIntent.DEBUG) { RestoreStrings.SYNC_PURCHASES_SIMULATED_STORE }
            getCustomerInfo(object : ReceiveCustomerInfoCallback {
                override fun onReceived(customerInfo: CustomerInfo) {
                    listener?.onSuccess(customerInfo)
                }

                override fun onError(error: PurchasesError) {
                    listener?.onError(error)
                }
            })
            return
        }
        whenIdentitySettled {
            syncPurchasesHelper.syncPurchases(
                isRestore = this.allowSharingPlayStoreAccount,
                appInBackground = this.state.appInBackground,
                onSuccess = { listener?.onSuccess(it) },
                onError = { listener?.onError(it) },
            )
        }
    }

    fun syncAmazonPurchase(
        productID: String,
        receiptID: String,
        amazonUserID: String,
        isoCurrencyCode: String?,
        price: Double?,
        purchaseTime: Long?,
    ) {
        log(LogIntent.DEBUG) { PurchaseStrings.SYNCING_PURCHASE_STORE_USER_ID.format(receiptID, amazonUserID) }

        deviceCache.getPreviouslySentHashedTokens().takeIf { it.contains(receiptID.sha1()) }?.apply {
            log(LogIntent.DEBUG) { PurchaseStrings.SYNCING_PURCHASE_SKIPPING.format(receiptID, amazonUserID) }
            return
        }

        whenIdentitySettled {
            postAmazonPurchase(productID, receiptID, amazonUserID, isoCurrencyCode, price, purchaseTime)
        }
    }

    @Suppress("LongParameterList")
    private fun postAmazonPurchase(
        productID: String,
        receiptID: String,
        amazonUserID: String,
        isoCurrencyCode: String?,
        price: Double?,
        purchaseTime: Long?,
    ) {
        val appUserID = identityManager.currentAppUserID
        billing.normalizePurchaseData(
            productID,
            receiptID,
            amazonUserID,
            { normalizedProductID ->

                val receiptInfo = ReceiptInfo(
                    productIDs = listOf(normalizedProductID),
                    purchaseTime = purchaseTime,
                    price = price?.takeUnless { it == 0.0 },
                    currency = isoCurrencyCode?.takeUnless { it.isBlank() },
                    marketplace = null,
                    storeUserID = amazonUserID,
                )
                postReceiptHelper.postTokenWithoutConsuming(
                    receiptID,
                    receiptInfo,
                    this.allowSharingPlayStoreAccount,
                    appUserID,
                    PostReceiptInitiationSource.RESTORE,
                    {
                        log(LogIntent.PURCHASE) {
                            PurchaseStrings.PURCHASE_SYNCED_USER_ID.format(receiptID, amazonUserID)
                        }
                    },
                    { error ->
                        log(LogIntent.RC_ERROR) {
                            PurchaseStrings.SYNCING_PURCHASE_ERROR_DETAILS_USER_ID.format(
                                receiptID,
                                amazonUserID,
                                error,
                            )
                        }
                    },
                )
            },
            { error ->
                log(LogIntent.RC_ERROR) {
                    PurchaseStrings.SYNCING_PURCHASE_ERROR_DETAILS_USER_ID.format(receiptID, amazonUserID, error)
                }
            },
        )
    }

    fun getAmazonLWAConsentStatus(callback: GetAmazonLWAConsentStatusCallback) {
        billing.getAmazonLWAConsentStatus(
            onSuccess = { callback.onSuccess(it) },
            onError = { callback.onError(it) },
        )
    }

    /**
     * Override the preferred UI locale for RevenueCat UI components like Paywalls and Customer Center.
     * This allows you to display the UI in a specific language, different from the system locale.
     *
     * @param localeString The locale string in the format "language_COUNTRY" (e.g., "en_US", "es_ES", "de_DE").
     *                     Pass null to revert to using the system default locale.
     *
     * **Note:** This only affects UI components from the RevenueCatUI module and requires
     * importing RevenueCatUI in your project. The locale override will take effect the next time
     * a paywall or customer center is displayed.
     */
    fun overridePreferredUILocale(localeString: String?): Boolean {
        val previousLocale = _preferredUILocaleOverride

        if (previousLocale == localeString) {
            debugLog { "Locale unchanged, no fresh fetch needed" }
            return false
        }

        synchronized(this) {
            _preferredUILocaleOverride = localeString
            localeProvider.setPreferredLocaleOverride(localeString)
        }

        debugLog { "Locale changed, attempting to fetch fresh offerings" }
        return clearInMemoryCacheAndFetchOfferingsWithRateLimit { offerings, error ->
            if (offerings != null) {
                debugLog { "Fresh offerings fetch completed successfully" }
            } else {
                debugLog { "Fresh offerings fetch failed: ${error?.message}" }
            }
        }
    }

    fun getOfferings(
        listener: ReceiveOfferingsCallback,
        fetchCurrent: Boolean = false,
    ) {
        offeringsManager.getOfferings(
            identityManager.currentAppUserID,
            state.appInBackground,
            { listener.onError(it) },
            { listener.onReceived(it) },
            fetchCurrent,
        )
    }

    fun getPackagesForPurchase(
        packageReference: PackagePurchaseReference,
        addOnPackageReferences: List<PackagePurchaseReference>,
        callback: GetPackagesForPurchaseCallback,
    ) {
        offeringsManager.getPackagesForPurchase(
            identityManager.currentAppUserID,
            state.appInBackground,
            packageReference,
            addOnPackageReferences,
            { callback.onError(it) },
            { main, addOns -> callback.onReceived(main, addOns) },
        )
    }

    /**
     * Resolves a workflow by workflow or offering id, or throws [PurchasesException] when it can't be served.
     * Memory-first via [WorkflowManager.getWorkflow]: a warm cache resumes synchronously on the caller's thread
     * with no dispatch, so a paywall render on a `Dispatchers.Main.immediate` coroutine never suspends.
     */
    suspend fun getWorkflow(workflowId: String): PublishedWorkflow {
        if (appConfig.uiPreviewMode) {
            throw PurchasesException(
                PurchasesError(
                    PurchasesErrorCode.ConfigurationError,
                    "Workflows cannot be fetched in UI preview mode.",
                ),
            )
        }
        if (remoteConfigManager.isDisabled) {
            throw PurchasesException(
                PurchasesError(PurchasesErrorCode.ConfigurationError, "Workflows are not enabled."),
            )
        }
        return workflowManager.getWorkflow(workflowId)
    }

    suspend fun getWorkflowPreview(workflowId: String, token: String, selection: Map<String, String>) =
        backend.getWorkflowPreview(appUserID, workflowId, token, selection)

    suspend fun resolveWorkflow(offeringId: String): WorkflowResolution =
        workflowManager.resolveWorkflow(offeringId)

    suspend fun resolveWorkflowForPresentation(offering: Offering): WorkflowResolution {
        // A workflow can exist without a paywall marker. Only an inline paywall can render immediately on a miss.
        return workflowManager.resolveWorkflowForPresentation(
            offering.identifier,
            waitForRefreshOnMiss = offering.paywall == null && offering.paywallComponents == null,
        )
    }

    suspend fun workflowIds(): List<String> = workflowManager.workflowIds()

    suspend fun checkpointIds(): List<String> = checkpointsConfigProvider.checkpointIds()

    @OptIn(InternalRevenueCatAPI::class)
    suspend fun resolveBranches(
        step: WorkflowStep,
        customVariables: Map<String, RulesDimensionValue>,
        entryCheckpointIdentifier: String?,
    ): Map<WorkflowActionID, WorkflowStepID> =
        branchResolver.resolveBranches(step, customVariables, entryCheckpointIdentifier)

    @OptIn(InternalRevenueCatAPI::class)
    suspend fun resolveBranch(
        branch: WorkflowTriggerAction.Branch,
        customVariables: Map<String, RulesDimensionValue>,
        entryCheckpointIdentifier: String?,
    ): WorkflowStepID = branchResolver.resolve(branch, customVariables, entryCheckpointIdentifier)

    suspend fun workflowBlobRef(workflowId: String): String? =
        workflowManager.workflowBlobRef(workflowId)

    suspend fun getUiConfig(): UiConfig {
        if (appConfig.uiPreviewMode || remoteConfigManager.isDisabled) {
            val message = if (appConfig.uiPreviewMode) {
                "UI config cannot be fetched in UI preview mode."
            } else {
                "UI config is not enabled."
            }
            throw PurchasesException(PurchasesError(PurchasesErrorCode.ConfigurationError, message))
        }
        return uiConfigProvider.getUiConfig() ?: throw PurchasesException(
            PurchasesError(
                PurchasesErrorCode.UnknownError,
                "UI config is unavailable.",
            ),
        )
    }

    fun getProducts(
        productIds: List<String>,
        type: ProductType? = null,
        callback: GetStoreProductsCallback,
    ) {
        val types = type?.let { setOf(type) } ?: setOf(ProductType.SUBS, ProductType.INAPP)

        val productIdsQueriedWithoutBasePlan = productIds
            .filter { !it.contains(Constants.SUBS_ID_BASE_PLAN_ID_SEPARATOR) }
            .toSet()

        val requestedBasePlansByProductId = mutableMapOf<String, MutableSet<String>>()
        val normalizedProductIds = productIds.map { productId ->
            if (productId.contains(Constants.SUBS_ID_BASE_PLAN_ID_SEPARATOR)) {
                val normalizedId = productId.substringBefore(Constants.SUBS_ID_BASE_PLAN_ID_SEPARATOR)
                val basePlanId = productId.substringAfter(Constants.SUBS_ID_BASE_PLAN_ID_SEPARATOR)
                if (normalizedId !in productIdsQueriedWithoutBasePlan) {
                    requestedBasePlansByProductId.getOrPut(normalizedId) { mutableSetOf() }.add(basePlanId)
                }
                normalizedId
            } else {
                productId
            }
        }.toSet()

        getProductsOfTypes(
            normalizedProductIds,
            types,
            object : GetStoreProductsCallback {
                override fun onReceived(storeProducts: List<StoreProduct>) {
                    val filteredProducts = if (requestedBasePlansByProductId.isEmpty()) {
                        storeProducts
                    } else {
                        storeProducts.filter { storeProduct ->
                            val productId = storeProduct.purchasingData.productId
                            val requestedBasePlans = requestedBasePlansByProductId[productId]
                            if (requestedBasePlans != null) {
                                (storeProduct as? GoogleStoreProduct)?.basePlanId in requestedBasePlans
                            } else {
                                true
                            }
                        }
                    }
                    callback.onReceived(filteredProducts)
                }

                override fun onError(error: PurchasesError) {
                    callback.onError(error)
                }
            },
        )
    }

    @OptIn(ExperimentalPreviewRevenueCatPurchasesAPI::class)
    fun purchase(
        purchaseParams: PurchaseParams,
        callback: PurchaseCallback,
    ) {
        val purchaseParamsValidationResult = purchaseParamsValidator.validate(purchaseParams = purchaseParams)
        if (purchaseParamsValidationResult is Result.Error) {
            dispatch { callback.onError(purchaseParamsValidationResult.value, userCancelled = false) }
            return
        }

        with(purchaseParams) {
            oldProductId?.let { productId ->
                startProductChange(
                    activity,
                    purchasingData,
                    presentedOfferingContext,
                    productId,
                    replacementMode,
                    isPersonalizedPrice,
                    callback,
                )
            } ?: run {
                startPurchase(
                    activity,
                    purchasingData,
                    presentedOfferingContext,
                    isPersonalizedPrice,
                    callback,
                )
            }
        }
    }

    @Suppress("LongMethod")
    fun restorePurchases(
        callback: ReceiveCustomerInfoCallback,
    ) {
        log(LogIntent.DEBUG) { RestoreStrings.RESTORING_PURCHASE }
        if (!allowSharingPlayStoreAccount) {
            log(LogIntent.WARNING) { RestoreStrings.SHARING_ACC_RESTORE_FALSE }
        }
        if (appConfig.apiKeyValidationResult == APIKeyValidator.ValidationResult.SIMULATED_STORE) {
            log(LogIntent.DEBUG) { RestoreStrings.RESTORE_PURCHASES_SIMULATED_STORE }
            getCustomerInfo(callback)
            return
        }

        val startTime = dateProvider.now
        diagnosticsTrackerIfEnabled?.trackRestorePurchasesStarted()

        val callbackWithTracking = if (diagnosticsTrackerIfEnabled == null) {
            callback
        } else {
            object : ReceiveCustomerInfoCallback {
                override fun onReceived(customerInfo: CustomerInfo) {
                    diagnosticsTrackerIfEnabled.trackRestorePurchasesResult(
                        null,
                        null,
                        Duration.between(startTime, dateProvider.now),
                    )
                    callback.onReceived(customerInfo)
                }

                override fun onError(error: PurchasesError) {
                    diagnosticsTrackerIfEnabled.trackRestorePurchasesResult(
                        error.code.code,
                        error.message,
                        Duration.between(startTime, dateProvider.now),
                    )
                    callback.onError(error)
                }
            }
        }

        whenIdentitySettled { restorePurchasesForCurrentUser(callbackWithTracking) }
    }

    private fun restorePurchasesForCurrentUser(callbackWithTracking: ReceiveCustomerInfoCallback) {
        val appUserID = identityManager.currentAppUserID
        blockstoreHelper.aliasCurrentAndStoredUserIdsIfNeeded {
            billing.queryAllPurchases(
                appUserID,
                onReceivePurchaseHistory = { allPurchases ->
                    if (allPurchases.isEmpty()) {
                        log(LogIntent.DEBUG) { RestoreStrings.RESTORE_PURCHASES_NO_PURCHASES_FOUND }
                        getCustomerInfo(callbackWithTracking)
                    } else {
                        allPurchases.sortedBy { it.purchaseTime }.let { sortedByTime ->
                            sortedByTime.forEach { purchase ->
                                postReceiptHelper.postTransactionAndConsumeIfNeeded(
                                    purchase = purchase,
                                    storeProduct = null,
                                    subscriptionOptionForProductIDs = null,
                                    isRestore = true,
                                    appUserID = appUserID,
                                    initiationSource = PostReceiptInitiationSource.RESTORE,
                                    sdkOriginated = false,
                                    onSuccess = { _, info ->
                                        log(LogIntent.DEBUG) { RestoreStrings.PURCHASE_RESTORED.format(purchase) }
                                        if (sortedByTime.last() == purchase) {
                                            dispatch { callbackWithTracking.onReceived(info) }
                                        }
                                    },
                                    onError = { _, error ->
                                        log(LogIntent.RC_ERROR) {
                                            RestoreStrings.RESTORING_PURCHASE_ERROR.format(purchase, error)
                                        }
                                        if (sortedByTime.last() == purchase) {
                                            dispatch { callbackWithTracking.onError(error) }
                                        }
                                    },
                                )
                            }
                        }
                    }
                },
                onReceivePurchaseHistoryError = { error ->
                    dispatch { callbackWithTracking.onError(error) }
                },
            )
        }
    }

    fun logIn(
        newAppUserID: String,
        callback: LogInCallback? = null,
    ) {
        identityManager.currentAppUserID.takeUnless { it == newAppUserID }?.let {
            runIdentityOperation { finish ->
                blockstoreHelper.clearUserIdBackupIfNeeded {
                    identityManager.logIn(
                        newAppUserID,
                        onSuccess = { customerInfo, created ->
                            dispatch { callback?.onReceived(customerInfo, created) }
                            handleIdentityChange(customerInfo, newAppUserID)
                            finish()
                        },
                        onError = { error ->
                            dispatch { callback?.onError(error) }
                            finish()
                        },
                    )
                }
            }
        }
            ?: customerInfoHelper.retrieveCustomerInfo(
                identityManager.currentAppUserID,
                CacheFetchPolicy.default(),
                state.appInBackground,
                allowSharingPlayStoreAccount,
                callback = receiveCustomerInfoCallback(
                    onSuccess = { customerInfo ->
                        dispatch { callback?.onReceived(customerInfo, false) }
                    },
                    onError = { error ->
                        dispatch { callback?.onError(error) }
                    },
                ),
            )
    }

    /** IAM login with [identity]. Success runs the same follow-up as a login by app user ID. */
    fun logIn(
        identity: Identity,
        linking: IdentityLinking,
        callback: ReceiveCustomerInfoCallback,
    ) = runIdentityOperation { finish ->
        identityManager.logIn(
            identity,
            linking,
            onSuccess = { customerInfo, appUserID ->
                dispatch { callback.onReceived(customerInfo) }
                handleIdentityChange(customerInfo, appUserID)
                finish()
            },
            onError = { error ->
                dispatch { callback.onError(error) }
                finish()
            },
        )
    }

    fun logOut(callback: ReceiveCustomerInfoCallback? = null) = runIdentityOperation { finish ->
        identityManager.logOut { error ->
            if (error != null) {
                // IAM revoke and anonymous-login failures arrive on a background thread.
                dispatch { callback?.onError(error) }
                finish()
            } else {
                synchronized(this@PurchasesOrchestrator) {
                    state = state.copy(purchaseCallbacksByProductId = Collections.emptyMap())
                }
                updateAllCaches(
                    identityManager.currentAppUserID,
                    RemoteConfigFetchContext.IdentityChange,
                    callback,
                )
                backupManager.dataChanged()
                finish()
            }
        }
    }

    fun close() {
        synchronized(this@PurchasesOrchestrator) {
            state = state.copy(purchaseCallbacksByProductId = Collections.emptyMap())
        }
        this.offlineEntitlementsManager.close()
        this.backend.close()
        this.configuredAdRewardsProvider.close()
        this.remoteConfigManager.close()
        this.workflowManager.close()
        this.uiConfigProvider.close()
        this.workflowsConfigProvider.close()
        deliveryHistory?.close()
        this.checkpointsConfigProvider.close()
        this.audiencesConfigProvider.close()
        this.sdkSettingsConfigProvider.close()
        this.subscriberDimensionsConfigProvider.close()
        this.tokenManager.close()

        billing.close()
        updatedCustomerInfoListener = null // Do not call on state since the setter does more stuff
        customerInfoUpdateHandler.close()

        dispatch {
            processLifecycleOwnerProvider().lifecycle.removeObserver(lifecycleHandler)
        }
    }

    private fun getCustomerInfo(
        callback: ReceiveCustomerInfoCallback,
    ) {
        getCustomerInfo(CacheFetchPolicy.default(), trackDiagnostics = false, callback)
    }

    fun getCustomerInfo(
        fetchPolicy: CacheFetchPolicy,
        trackDiagnostics: Boolean,
        callback: ReceiveCustomerInfoCallback,
    ) {
        getCustomerInfo(identityManager.currentAppUserID, fetchPolicy, trackDiagnostics, callback)
    }

    /**
     * For a caller that has already read the app user ID: the cache lookup and the backend request both use the
     * given ID instead of re-reading the current one.
     *
     * Not a guarantee that the answer describes that customer. On a cold cache the pending-purchase sync runs
     * first and reads the current app user for itself, so a caller that needs the guarantee checks the ID again
     * once the answer is in.
     */
    fun getCustomerInfo(
        appUserID: String,
        fetchPolicy: CacheFetchPolicy,
        trackDiagnostics: Boolean,
        callback: ReceiveCustomerInfoCallback,
    ) {
        customerInfoHelper.retrieveCustomerInfo(
            appUserID,
            fetchPolicy,
            state.appInBackground,
            allowSharingPlayStoreAccount,
            trackDiagnostics,
            callback,
        )
    }

    fun removeUpdatedCustomerInfoListener() {
        // Don't set on state directly since setter does more things
        this.updatedCustomerInfoListener = null
    }

    fun showInAppMessagesIfNeeded(activity: Activity, inAppMessageTypes: List<InAppMessageType>) {
        billing.showInAppMessagesIfNeeded(activity, inAppMessageTypes) {
            syncPurchases()
        }
    }

    fun showManageSubscriptions(context: Context, callback: ManageSubscriptionsCallback?) {
        getCustomerInfo(
            CacheFetchPolicy.CACHED_OR_FETCHED,
            trackDiagnostics = false,
            object : ReceiveCustomerInfoCallback {
                override fun onReceived(customerInfo: CustomerInfo) {
                    val managementURL = customerInfo.managementURL
                        ?: appConfig.store.managementUrl?.let { Uri.parse(it) }
                    if (managementURL == null) {
                        val error = PurchasesError(
                            PurchasesErrorCode.UnsupportedError,
                            "No management URL found for current subscription",
                        )
                        errorLog(error)
                        callback?.onError(error)
                        return
                    }
                    try {
                        context.startActivity(
                            Intent(Intent.ACTION_VIEW, managementURL)
                                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                        )
                        callback?.onSuccess()
                    } catch (e: ActivityNotFoundException) {
                        val error = PurchasesError(
                            PurchasesErrorCode.UnknownError,
                            "Cannot open subscription management URL: ${e.message}",
                        )
                        errorLog(error)
                        callback?.onError(error)
                    }
                }

                override fun onError(error: PurchasesError) {
                    callback?.onError(error)
                }
            },
        )
    }

    fun invalidateCustomerInfoCache() {
        log(LogIntent.DEBUG) { CustomerInfoStrings.INVALIDATING_CUSTOMERINFO_CACHE }
        deviceCache.clearCustomerInfoCache(appUserID)
    }

    fun getProductsOfTypes(
        productIds: Set<String>,
        types: Set<ProductType>,
        callback: GetStoreProductsCallback,
    ) {
        val validTypes = types.filter { it != ProductType.UNKNOWN }.toSet()
        getProductsOfTypes(
            productIds = productIds,
            types = validTypes,
            collectedStoreProducts = emptyList(),
            callback = callback,
        )
    }

    @OptIn(InternalRevenueCatAPI::class)
    fun track(event: FeatureEvent) = track(event, appUserID = null)

    private fun track(event: FeatureEvent, appUserID: String?) {
        when (event) {
            is PaywallEvent ->
                paywallPresentedCache.receiveEvent(event)
        }

        if (appUserID == null) {
            eventsManager.track(event)
        } else {
            eventsManager.track(event, appUserID)
        }

        trackedEventListener?.onEventTracked(event)
    }

    @OptIn(InternalRevenueCatAPI::class)
    fun getCustomerCenterConfig(callback: GetCustomerCenterConfigCallback) {
        backend.getCustomerCenterConfig(
            identityManager.currentAppUserID,
            onSuccessHandler = { config ->
                callback.onSuccess(config)
            },
            onErrorHandler = { error ->
                callback.onError(error)
            },
        )
    }

    fun createSupportTicket(
        email: String,
        description: String,
        onSuccess: (Boolean) -> Unit,
        onError: (PurchasesError) -> Unit,
    ) {
        backend.postCreateSupportTicket(
            identityManager.currentAppUserID,
            email,
            description,
            onSuccessHandler = onSuccess,
            onErrorHandler = onError,
        )
    }

    @OptIn(InternalRevenueCatAPI::class)
    fun getRewardVerificationResult(
        appUserID: String,
        clientTransactionId: String,
        adUnitId: String?,
        callback: GetRewardVerificationResultCallback,
    ) {
        backend.getRewardVerificationResult(
            appUserID = appUserID,
            clientTransactionId = clientTransactionId,
            adUnitId = adUnitId,
            onSuccess = { callback.onReceived(it) },
            onError = { callback.onError(it) },
        )
    }

    fun cacheCustomerInfo(customerInfo: CustomerInfo, appUserID: String) {
        offlineEntitlementsManager.resetOfflineCustomerInfoCache(appUserID)
        customerInfoUpdateHandler.cacheAndNotifyListeners(customerInfo, appUserID)
    }

    // region Subscriber Attributes

    val attributesForCurrentUser: List<CustomerAttribute>
        get() = subscriberAttributesManager.getStoredAttributes(appUserID).toCustomerAttributes()

    // region Special Attributes

    fun setAttributes(attributes: Map<String, String?>) {
        log(LogIntent.DEBUG) { AttributionStrings.METHOD_CALLED.format("setAttributes") }
        for (key in attributes.keys) {
            if (key.startsWith('$')) {
                log(LogIntent.WARNING) { AttributionStrings.RESERVED_ATTRIBUTE.format(key) }
            }
        }
        subscriberAttributesManager.setAttributes(attributes, appUserID)
    }

    fun setEmail(email: String?) {
        log(LogIntent.DEBUG) { AttributionStrings.METHOD_CALLED.format("setEmail") }
        subscriberAttributesManager.setAttribute(SubscriberAttributeKey.Email, email, appUserID)
    }

    fun setPhoneNumber(phoneNumber: String?) {
        log(LogIntent.DEBUG) { AttributionStrings.METHOD_CALLED.format("setPhoneNumber") }
        subscriberAttributesManager.setAttribute(
            SubscriberAttributeKey.PhoneNumber,
            phoneNumber,
            appUserID,
        )
    }

    fun setDisplayName(displayName: String?) {
        log(LogIntent.DEBUG) { AttributionStrings.METHOD_CALLED.format("setDisplayName") }
        subscriberAttributesManager.setAttribute(
            SubscriberAttributeKey.DisplayName,
            displayName,
            appUserID,
        )
    }

    fun setPushToken(fcmToken: String?) {
        log(LogIntent.DEBUG) { AttributionStrings.METHOD_CALLED.format("setPushToken") }
        subscriberAttributesManager.setAttribute(
            SubscriberAttributeKey.FCMTokens,
            fcmToken,
            appUserID,
        )
    }

    // endregion
    // region Integration IDs

    fun setMixpanelDistinctID(mixpanelDistinctID: String?) {
        log(LogIntent.DEBUG) { AttributionStrings.METHOD_CALLED.format("setMixpanelDistinctID") }
        subscriberAttributesManager.setAttribute(
            SubscriberAttributeKey.IntegrationIds.MixpanelDistinctId,
            mixpanelDistinctID,
            appUserID,
        )
    }

    fun setOnesignalID(onesignalID: String?) {
        log(LogIntent.DEBUG) { AttributionStrings.METHOD_CALLED.format("setOnesignalID") }
        subscriberAttributesManager.setAttribute(
            SubscriberAttributeKey.IntegrationIds.OneSignal,
            onesignalID,
            appUserID,
        )
    }

    fun setOnesignalUserID(onesignalUserID: String?) {
        log(LogIntent.DEBUG) { AttributionStrings.METHOD_CALLED.format("setOnesignalUserID") }
        subscriberAttributesManager.setAttribute(
            SubscriberAttributeKey.IntegrationIds.OneSignalUserId,
            onesignalUserID,
            appUserID,
        )
    }

    fun setAirshipChannelID(airshipChannelID: String?) {
        log(LogIntent.DEBUG) { AttributionStrings.METHOD_CALLED.format("setAirshipChannelID") }
        subscriberAttributesManager.setAttribute(
            SubscriberAttributeKey.IntegrationIds.Airship,
            airshipChannelID,
            appUserID,
        )
    }

    fun setFirebaseAppInstanceID(firebaseAppInstanceID: String?) {
        log(LogIntent.DEBUG) { AttributionStrings.METHOD_CALLED.format("setFirebaseAppInstanceID") }
        subscriberAttributesManager.setAttribute(
            SubscriberAttributeKey.IntegrationIds.FirebaseAppInstanceId,
            firebaseAppInstanceID,
            appUserID,
        )
    }

    fun setTenjinAnalyticsInstallationID(tenjinAnalyticsInstallationID: String?) {
        log(LogIntent.DEBUG) { AttributionStrings.METHOD_CALLED.format("setTenjinAnalyticsInstallationID") }
        subscriberAttributesManager.setAttribute(
            SubscriberAttributeKey.IntegrationIds.TenjinAnalyticsInstallationId,
            tenjinAnalyticsInstallationID,
            appUserID,
        )
    }

    fun setPostHogUserId(postHogUserId: String?) {
        log(LogIntent.DEBUG) { AttributionStrings.METHOD_CALLED.format("setPostHogUserId") }
        subscriberAttributesManager.setAttribute(
            SubscriberAttributeKey.IntegrationIds.PostHogUserId,
            postHogUserId,
            appUserID,
        )
    }

    // endregion
    // region Attribution IDs

    fun collectDeviceIdentifiers() {
        log(LogIntent.DEBUG) { AttributionStrings.METHOD_CALLED.format("collectDeviceIdentifiers") }
        subscriberAttributesManager.collectDeviceIdentifiers(appUserID, application)
    }

    fun setAdjustID(adjustID: String?) {
        log(LogIntent.DEBUG) { AttributionStrings.METHOD_CALLED.format("setAdjustID") }
        subscriberAttributesManager.setAttributionID(
            SubscriberAttributeKey.AttributionIds.Adjust,
            adjustID,
            appUserID,
            application,
        )
    }

    fun setAppsflyerID(appsflyerID: String?) {
        log(LogIntent.DEBUG) { AttributionStrings.METHOD_CALLED.format("setAppsflyerID") }
        subscriberAttributesManager.setAttributionID(
            SubscriberAttributeKey.AttributionIds.AppsFlyer,
            appsflyerID,
            appUserID,
            application,
        )
    }

    fun setFBAnonymousID(fbAnonymousID: String?) {
        log(LogIntent.DEBUG) { AttributionStrings.METHOD_CALLED.format("setFBAnonymousID") }
        subscriberAttributesManager.setAttributionID(
            SubscriberAttributeKey.AttributionIds.Facebook,
            fbAnonymousID,
            appUserID,
            application,
        )
    }

    fun setMparticleID(mparticleID: String?) {
        log(LogIntent.DEBUG) { AttributionStrings.METHOD_CALLED.format("setMparticleID") }
        subscriberAttributesManager.setAttributionID(
            SubscriberAttributeKey.AttributionIds.Mparticle,
            mparticleID,
            appUserID,
            application,
        )
    }

    fun setCleverTapID(cleverTapID: String?) {
        log(LogIntent.DEBUG) { AttributionStrings.METHOD_CALLED.format("setCleverTapID") }
        subscriberAttributesManager.setAttributionID(
            SubscriberAttributeKey.AttributionIds.CleverTap,
            cleverTapID,
            appUserID,
            application,
        )
    }

    fun setKochavaDeviceID(kochavaDeviceID: String?) {
        log(LogIntent.DEBUG) { AttributionStrings.METHOD_CALLED.format("setKochavaDeviceID") }
        subscriberAttributesManager.setAttributionID(
            SubscriberAttributeKey.AttributionIds.Kochava,
            kochavaDeviceID,
            appUserID,
            application,
        )
    }

    fun setAirbridgeDeviceID(airbridgeDeviceID: String?) {
        log(LogIntent.DEBUG) { AttributionStrings.METHOD_CALLED.format("setAirbridgeDeviceID") }
        subscriberAttributesManager.setAttributionID(
            SubscriberAttributeKey.AttributionIds.Airbridge,
            airbridgeDeviceID,
            appUserID,
            application,
        )
    }

    fun setSolarEngineDistinctId(solarEngineDistinctId: String?) {
        log(LogIntent.DEBUG) { AttributionStrings.METHOD_CALLED.format("setSolarEngineDistinctId") }
        subscriberAttributesManager.setAttributionID(
            SubscriberAttributeKey.AttributionIds.SolarEngineDistinctId,
            solarEngineDistinctId,
            appUserID,
            application,
        )
    }

    fun setSolarEngineAccountId(solarEngineAccountId: String?) {
        log(LogIntent.DEBUG) { AttributionStrings.METHOD_CALLED.format("setSolarEngineAccountId") }
        subscriberAttributesManager.setAttributionID(
            SubscriberAttributeKey.AttributionIds.SolarEngineAccountId,
            solarEngineAccountId,
            appUserID,
            application,
        )
    }

    fun setSolarEngineVisitorId(solarEngineVisitorId: String?) {
        log(LogIntent.DEBUG) { AttributionStrings.METHOD_CALLED.format("setSolarEngineVisitorId") }
        subscriberAttributesManager.setAttributionID(
            SubscriberAttributeKey.AttributionIds.SolarEngineVisitorId,
            solarEngineVisitorId,
            appUserID,
            application,
        )
    }

    fun setSingularDeviceID(singularDeviceID: String?) {
        log(LogIntent.DEBUG) { AttributionStrings.METHOD_CALLED.format("setSingularDeviceID") }
        subscriberAttributesManager.setAttributionID(
            SubscriberAttributeKey.AttributionIds.Singular,
            singularDeviceID,
            appUserID,
            application,
        )
    }

    fun setAppsFlyerConversionData(data: Map<*, *>?) {
        log(LogIntent.DEBUG) { AttributionStrings.METHOD_CALLED.format("setAppsFlyerConversionData") }
        subscriberAttributesManager.setAppsFlyerConversionData(appUserID, data)
    }

    fun setAppstackAttributionParams(
        data: Map<String, String>,
        callback: SyncAttributesAndOfferingsCallback,
    ) {
        log(LogIntent.DEBUG) { AttributionStrings.METHOD_CALLED.format("setAppstackAttributionParams") }
        subscriberAttributesManager.setAppstackAttributionParams(appUserID, data, application)
        syncAttributesAndOfferingsIfNeeded(callback)
    }

    // endregion

    /**
     * Clears the in-memory offerings cache and fetches fresh offerings, subject to rate
     * limiting. Both the cache clear and the fetch are skipped when the rate limit is reached.
     *
     * @param callback Callback to handle the result
     * @return true if fresh fetch was triggered, false if rate limited
     */
    private fun clearInMemoryCacheAndFetchOfferingsWithRateLimit(
        callback: (Offerings?, PurchasesError?) -> Unit,
    ): Boolean {
        return if (preferredLocaleOverrideRateLimiter.shouldProceed()) {
            offeringsManager.clearInMemoryOfferingsCache()
            verboseLog { "Fetching fresh offerings" }
            getOfferings(
                object : ReceiveOfferingsCallback {
                    override fun onReceived(offerings: Offerings) {
                        callback(offerings, null)
                    }

                    override fun onError(error: PurchasesError) {
                        callback(null, error)
                    }
                },
            )
            true
        } else {
            debugLog {
                "Fresh offerings fetch rate limit reached: ${preferredLocaleOverrideRateLimiter.maxCallsInPeriod} " +
                    "per ${preferredLocaleOverrideRateLimiter.periodSeconds.inWholeSeconds} seconds. " +
                    "Fetch not triggered."
            }
            false
        }
    }

    // region Campaign parameters

    fun setMediaSource(mediaSource: String?) {
        log(LogIntent.DEBUG) { AttributionStrings.METHOD_CALLED.format("setMediaSource") }
        subscriberAttributesManager.setAttribute(
            SubscriberAttributeKey.CampaignParameters.MediaSource,
            mediaSource,
            appUserID,
        )
    }

    fun setCampaign(campaign: String?) {
        log(LogIntent.DEBUG) { AttributionStrings.METHOD_CALLED.format("setCampaign") }
        subscriberAttributesManager.setAttribute(
            SubscriberAttributeKey.CampaignParameters.Campaign,
            campaign,
            appUserID,
        )
    }

    fun setAdGroup(adGroup: String?) {
        log(LogIntent.DEBUG) { AttributionStrings.METHOD_CALLED.format("setAdGroup") }
        subscriberAttributesManager.setAttribute(
            SubscriberAttributeKey.CampaignParameters.AdGroup,
            adGroup,
            appUserID,
        )
    }

    fun setAd(ad: String?) {
        log(LogIntent.DEBUG) { AttributionStrings.METHOD_CALLED.format("setAd") }
        subscriberAttributesManager.setAttribute(
            SubscriberAttributeKey.CampaignParameters.Ad,
            ad,
            appUserID,
        )
    }

    fun setKeyword(keyword: String?) {
        log(LogIntent.DEBUG) { AttributionStrings.METHOD_CALLED.format("seKeyword") }
        subscriberAttributesManager.setAttribute(
            SubscriberAttributeKey.CampaignParameters.Keyword,
            keyword,
            appUserID,
        )
    }

    fun setCreative(creative: String?) {
        log(LogIntent.DEBUG) { AttributionStrings.METHOD_CALLED.format("setCreative") }
        subscriberAttributesManager.setAttribute(
            SubscriberAttributeKey.CampaignParameters.Creative,
            creative,
            appUserID,
        )
    }

    //endregion

    // region Configured Ad Rewards
    fun getAdRewards(adUnitId: String, callback: GetAdRewardsCallback) {
        configuredAdRewardsProvider.getRewards(adUnitId) { rewards -> dispatch { callback.onReceived(rewards) } }
    }

    // endregion

    // region Virtual Currencies
    fun getVirtualCurrencies(
        callback: GetVirtualCurrenciesCallback,
    ) {
        virtualCurrencyManager.virtualCurrencies(callback = callback)
    }

    // IAM-only. A user-scoped write, so it waits for the identity to settle like purchases do.
    fun spendVirtualCurrencies(
        amounts: Map<String, Int>,
        reference: String?,
        callback: GetVirtualCurrenciesCallback,
    ) {
        if (!tokenManager.enabled) {
            val error = PurchasesError(PurchasesErrorCode.UnsupportedError, VirtualCurrencyStrings.SPEND_REQUIRES_IAM)
                .also { errorLog(it) }
            dispatch { callback.onError(error) }
            return
        }
        whenIdentitySettled { virtualCurrencyManager.spendVirtualCurrencies(amounts, reference, callback) }
    }

    fun invalidateVirtualCurrenciesCache() {
        virtualCurrencyManager.invalidateVirtualCurrenciesCache()
    }

    val cachedVirtualCurrencies: VirtualCurrencies?
        get() = virtualCurrencyManager.cachedVirtualCurrencies()

    //endregion

    // region Custom entitlements computation
    fun switchUser(newAppUserID: String) {
        if (identityManager.currentAppUserID == newAppUserID) {
            warnLog { IdentityStrings.SWITCHING_USER_SAME_APP_USER_ID.format(newAppUserID) }
            return
        }

        identityManager.switchUser(newAppUserID)

        offeringsManager.fetchAndCacheOfferings(newAppUserID, state.appInBackground)
        remoteConfigManager.refreshRemoteConfig(
            state.appInBackground,
            newAppUserID,
            RemoteConfigFetchContext.IdentityChange,
        )
    }
    //endregion

    //endregion

    // region Paywall fonts

    @InternalRevenueCatAPI
    fun getCachedFontFamilyOrStartDownload(
        fontInfo: UiConfig.AppConfig.FontsConfig.FontInfo.Name,
    ): DownloadedFontFamily? {
        return fontLoader.getCachedFontFamilyOrStartDownload(fontInfo)
    }

    // endregion Paywall fonts

    // region Private Methods
    private fun enqueue(command: () -> Unit) {
        dispatcher.enqueue({ command() }, Delay.NONE)
    }

    private fun shouldRefreshCustomerInfo(firstTimeInForeground: Boolean): Boolean {
        return !appConfig.customEntitlementComputation &&
            (firstTimeInForeground || deviceCache.isCustomerInfoCacheStale(appUserID, appInBackground = false))
    }

    private fun getProductsOfTypes(
        productIds: Set<String>,
        types: Set<ProductType>,
        collectedStoreProducts: List<StoreProduct>,
        startTime: Date? = null,
        callback: GetStoreProductsCallback,
    ) {
        val collectedProductIds = collectedStoreProducts.map { it.purchasingData.productId }
        val requestedProductIds = productIds + collectedProductIds
        val nonNullStartTime = startTime ?: run {
            trackGetProductsStarted(requestedProductIds)
            dateProvider.now
        }

        val typesRemaining = types.toMutableSet()
        val type = typesRemaining.firstOrNull()?.also { typesRemaining.remove(it) }

        type?.takeIf { productIds.isNotEmpty() }?.let { productType ->
            val isFinalQuery = typesRemaining.isEmpty()
            billing.queryProductDetailsAsync(
                productType = productType,
                productIds = productIds,
                logUnfetchedProducts = isFinalQuery,
                onReceive = { storeProducts ->
                    dispatch {
                        getProductsOfTypes(
                            productIds - storeProducts.map { it.purchasingData.productId }.toSet(),
                            typesRemaining,
                            collectedStoreProducts + storeProducts,
                            nonNullStartTime,
                            callback,
                        )
                    }
                },
                onError = {
                    dispatch {
                        trackGetProductsResult(nonNullStartTime, requestedProductIds, productIds, it)
                        callback.onError(it)
                    }
                },
            )
        } ?: run {
            trackGetProductsResult(nonNullStartTime, requestedProductIds, productIds, null)
            callback.onReceived(collectedStoreProducts)
        }
    }

    /**
     * Runs [action] once the current user is final, for user-scoped work that must not land on a user about to be
     * replaced: right away when no bootstrap is needed and no identity operation is in flight, otherwise after
     * it finishes, starting the bootstrap if needed. [action] gets whether a bootstrap just succeeded.
     *
     * Only for foreground or user-initiated work: it can start the bootstrap, which configure must never do.
     */
    private fun whenIdentitySettled(action: (bootstrapped: Boolean) -> Unit) {
        identityManager.checkIAMLoginNeeded { neededWhenChecked ->
            val runNow: Boolean
            val startBootstrap: Boolean
            synchronized(identityLock) {
                // A bootstrap may have finished since the check; a stale "needed" would start a second one.
                val needed = neededWhenChecked && (identityOperationInFlight || identityManager.needsIAMLogin())
                runNow = !needed && !identityOperationInFlight
                startBootstrap = needed && !identityOperationInFlight
                if (!runNow) awaitingIdentity.add(AwaitingIdentity.Write(action))
                if (startBootstrap) identityOperationInFlight = true
            }
            when {
                runNow -> action(false)
                startBootstrap -> logInThroughIAM()
            }
        }
    }

    // Silent bootstrap: an anonymous user without tokens gets them. Started only through whenIdentitySettled.
    private fun logInThroughIAM() {
        identityManager.logIn(
            Identity.anonymous,
            IdentityLinking.REPLACE,
            onSuccess = { customerInfo, appUserID ->
                handleIdentityChange(customerInfo, appUserID)
                finishIdentityOperation(bootstrapped = true)
            },
            onError = { error ->
                errorLog(error)
                // Nobody asked for this login, so the delegate is the only one who can hear it failed. A result
                // dropped because the identity changed meanwhile isn't an authentication failure.
                if (!IdentityManager.isIdentityChangedError(error)) {
                    authenticationReporter.reportError(error)
                }
                finishIdentityOperation(bootstrapped = false)
            },
        )
    }

    /**
     * Runs an explicit IAM identity change in turn with the bootstrap and other identity changes, so user-scoped
     * writes never land on the user it replaces: [operation] starts once nothing else is in flight, and calls
     * `finish` when its switch is done. With IAM disabled it just runs, as identity changes always have.
     */
    private fun runIdentityOperation(operation: (finish: () -> Unit) -> Unit) {
        if (!tokenManager.enabled) {
            operation {}
            return
        }
        val start = { operation { finishIdentityOperation(bootstrapped = false) } }
        val runNow = synchronized(identityLock) {
            if (identityOperationInFlight) awaitingIdentity.add(AwaitingIdentity.Operation(start))
            (!identityOperationInFlight).also { if (it) identityOperationInFlight = true }
        }
        if (runNow) start()
    }

    // Releases waiting work in arrival order, up to the next identity operation, which then starts. A failed
    // bootstrap still releases it; that work then runs for the local anonymous user.
    private fun finishIdentityOperation(bootstrapped: Boolean) {
        val writes = mutableListOf<AwaitingIdentity.Write>()
        val next = synchronized(identityLock) {
            identityOperationInFlight = false
            var operation: AwaitingIdentity.Operation? = null
            while (operation == null && awaitingIdentity.isNotEmpty()) {
                when (val waiting = awaitingIdentity.removeAt(0)) {
                    is AwaitingIdentity.Write -> writes.add(waiting)
                    is AwaitingIdentity.Operation -> operation = waiting
                }
            }
            operation?.also { identityOperationInFlight = true }
        }
        writes.forEach { it.action(bootstrapped) }
        next?.run?.invoke()
    }

    // Everything a login does after IdentityManager has switched users and fetched their CustomerInfo.
    private fun handleIdentityChange(customerInfo: CustomerInfo, appUserID: String) {
        dispatch { customerInfoUpdateHandler.notifyListeners(customerInfo, appUserID) }
        remoteConfigManager.refreshRemoteConfig(
            state.appInBackground,
            appUserID,
            RemoteConfigFetchContext.IdentityChange,
        )
        offeringsManager.fetchAndCacheOfferings(appUserID, state.appInBackground)
        backupManager.dataChanged()
    }

    private fun updateAllCaches(
        appUserID: String,
        fetchContext: RemoteConfigFetchContext,
        completion: ReceiveCustomerInfoCallback? = null,
    ) {
        state.appInBackground.let { appInBackground ->
            remoteConfigManager.refreshRemoteConfig(appInBackground, appUserID, fetchContext)
            customerInfoHelper.retrieveCustomerInfo(
                appUserID,
                CacheFetchPolicy.FETCH_CURRENT,
                appInBackground,
                allowSharingPlayStoreAccount,
                callback = completion,
            )
            offeringsManager.fetchAndCacheOfferings(appUserID, appInBackground)
        }
    }

    private fun dispatch(action: () -> Unit) {
        if (Thread.currentThread() != Looper.getMainLooper().thread) {
            val handler = mainHandler ?: Handler(Looper.getMainLooper())
            handler.post(action)
        } else {
            action()
        }
    }

    // A distinct instance identifies each launch even when the app reuses its listener.
    private class PurchaseAttemptCallback(callback: PurchaseCallback) : PurchaseCallback by callback

    private fun getPurchaseCallback(productId: String, expectedCallback: PurchaseCallback?): PurchaseCallback? {
        return synchronized(this) {
            state.purchaseCallbacksByProductId[productId]?.takeIf { it === expectedCallback }?.also {
                state = state.copy(
                    purchaseCallbacksByProductId = state.purchaseCallbacksByProductId.filterNot { it.key == productId },
                )
            }
        }
    }

    private fun getAndClearProductChangeCallback(): ProductChangeCallback? {
        return state.deprecatedProductChangeCallback.also {
            state = state.copy(deprecatedProductChangeCallback = null)
        }
    }

    private fun getPurchasesUpdatedListener(): BillingAbstract.PurchasesUpdatedListener {
        return object : BillingAbstract.PurchasesUpdatedListener {
            override fun onPurchasesUpdated(purchases: List<StoreTransaction>) {
                val isDeprecatedProductChangeInProgress: Boolean
                val callbackPair: Pair<SuccessfulPurchaseCallback, ErrorPurchaseCallback>
                val deprecatedProductChangeListener: ProductChangeCallback?
                val sdkOriginated: Boolean

                synchronized(this@PurchasesOrchestrator) {
                    sdkOriginated = purchases.all { purchase ->
                        purchase.productIds.any {
                            state.purchaseCallbacksByProductId.containsKey(it)
                        }
                    }
                    isDeprecatedProductChangeInProgress = state.deprecatedProductChangeCallback != null
                    if (isDeprecatedProductChangeInProgress) {
                        deprecatedProductChangeListener = getAndClearProductChangeCallback()
                        callbackPair = getProductChangeCompletedCallbacks(deprecatedProductChangeListener)
                    } else {
                        deprecatedProductChangeListener = null
                        callbackPair = getPurchaseCompletedCallbacks(state.purchaseCallbacksByProductId)
                    }
                }

                // appUserID is read once the identity has settled, not before.
                whenIdentitySettled {
                    postTransactionWithProductDetailsHelper.postTransactions(
                        purchases,
                        allowSharingPlayStoreAccount,
                        appUserID,
                        PostReceiptInitiationSource.PURCHASE,
                        sdkOriginated = sdkOriginated,
                        transactionPostSuccess = callbackPair.first,
                        transactionPostError = callbackPair.second,
                    )
                }

                // Synchronize paywall events after a new purchase
                flushEvents(Delay.NONE)
            }

            override fun onPurchasesFailedToUpdate(purchasesError: PurchasesError) {
                synchronized(this@PurchasesOrchestrator) {
                    getAndClearProductChangeCallback()?.dispatch(purchasesError)
                        ?: getAndClearAllPurchaseCallbacks().forEach { it.dispatch(purchasesError) }
                }
            }
        }
    }

    private fun getAndClearAllPurchaseCallbacks(): List<PurchaseCallback> {
        synchronized(this@PurchasesOrchestrator) {
            state.purchaseCallbacksByProductId.let { purchaseCallbacks ->
                state = state.copy(purchaseCallbacksByProductId = Collections.emptyMap())
                return@getAndClearAllPurchaseCallbacks purchaseCallbacks.values.toList()
            }
        }
    }

    private fun getPurchaseCompletedCallbacks(
        purchaseCallbacksByProductId: Map<String, PurchaseCallback>,
    ): Pair<SuccessfulPurchaseCallback, ErrorPurchaseCallback> {
        // Capture attempts before posting receipts. Responses must not resolve a launch registered later.
        val onSuccess: SuccessfulPurchaseCallback = { storeTransaction, info ->
            // This lets the backup manager know a change in data happened that would be good to backup.
            // In this case, we want to make sure that if there is a purchase, we schedule a backup.
            backupManager.dataChanged()
            blockstoreHelper.aliasCurrentAndStoredUserIdsIfNeeded {
                blockstoreHelper.storeUserIdIfNeeded(info)
                val productId = storeTransaction.productIds[0]
                getPurchaseCallback(productId, purchaseCallbacksByProductId[productId])?.let { purchaseCallback ->
                    val billedBasePlanId = billedBasePlanIdOfEarlierLaunch(storeTransaction, info)
                    if (billedBasePlanId == null) {
                        dispatch {
                            purchaseCallback.onCompleted(storeTransaction, info)
                        }
                    } else {
                        // Fail rather than wait: if Play returned this purchase as the launch's own result, no other
                        // result will come.
                        purchaseCallback.dispatch(
                            PurchasesError(
                                PurchasesErrorCode.ProductAlreadyPurchasedError,
                                PurchaseStrings.PURCHASE_COMPLETED_FOR_ANOTHER_BASE_PLAN.format(
                                    storeTransaction.orderId,
                                    billedBasePlanId,
                                    storeTransaction.productIds[0],
                                    storeTransaction.subscriptionOptionId,
                                ),
                            ).also { errorLog(it) },
                        )
                    }
                }
            }
        }
        val onError: ErrorPurchaseCallback = { purchase, error ->
            val productId = purchase.productIds[0]
            getPurchaseCallback(productId, purchaseCallbacksByProductId[productId])?.dispatch(error)
        }

        return Pair(onSuccess, onError)
    }

    // Play purchases don't carry the base plan, so a late purchase of another base plan of the same subscription
    // arrives stamped with the pending launch's option. It only counts when the backend, which knows the billed plan,
    // reports for this exact order another plan launched earlier in this session. Skipped when Play may have handed
    // back the existing purchase (a DEFERRED change, or an acknowledged purchase for Play's default one), and for apps
    // that acknowledge purchases themselves, since they need the purchase.
    private fun billedBasePlanIdOfEarlierLaunch(transaction: StoreTransaction, customerInfo: CustomerInfo): String? {
        val isNewPlayPurchase = store == Store.PLAY_STORE &&
            appConfig.finishTransactions &&
            transaction.replacementMode.toStoreReplacementModeOrNull() != StoreReplacementMode.DEFERRED &&
            transaction.originalGooglePurchase?.isAcknowledged == false
        val launchedBasePlanId = transaction.subscriptionOptionId
            ?.takeIf { isNewPlayPurchase }
            ?.let { basePlanIdOf(it) }
            ?: return null
        val productId = transaction.productIds[0]
        return customerInfo.subscriptionsByProductIdentifier[productId]
            ?.takeIf { it.storeTransactionId != null && it.storeTransactionId == transaction.orderId }
            ?.productPlanIdentifier
            ?.takeIf { it != launchedBasePlanId && wasLaunchedInThisSession(productId, it) }
    }

    private fun wasLaunchedInThisSession(productId: String, basePlanId: String): Boolean = synchronized(this) {
        launchedBasePlanIdsByProductId[productId]?.contains(basePlanId) == true
    }

    private fun recordLaunchedBasePlan(purchasingData: PurchasingData) {
        val subscription = purchasingData as? GooglePurchasingData.Subscription ?: return
        synchronized(this) {
            launchedBasePlanIdsByProductId
                .getOrPut(subscription.productId) { mutableSetOf() }
                .add(basePlanIdOf(subscription.optionId))
        }
    }

    // Option ids are basePlanId or basePlanId:offerId.
    private fun basePlanIdOf(subscriptionOptionId: String): String = subscriptionOptionId.substringBefore(':')

    private fun getProductChangeCompletedCallbacks(
        productChangeListener: ProductChangeCallback?,
    ): Pair<SuccessfulPurchaseCallback, ErrorPurchaseCallback> {
        val onSuccess: SuccessfulPurchaseCallback = { storeTransaction, info ->
            productChangeListener?.let { productChangeCallback ->
                dispatch {
                    productChangeCallback.onCompleted(storeTransaction, info)
                }
            }
        }
        val onError: ErrorPurchaseCallback = { _, error ->
            productChangeListener?.dispatch(error)
        }
        return Pair(onSuccess, onError)
    }

    private fun PurchaseErrorCallback.dispatch(error: PurchasesError) {
        dispatch {
            onError(
                error,
                error.code == PurchasesErrorCode.PurchaseCancelledError,
            )
        }
    }

    @OptIn(ExperimentalPreviewRevenueCatPurchasesAPI::class)
    private fun startPurchase(
        activity: Activity,
        purchasingData: PurchasingData,
        presentedOfferingContext: PresentedOfferingContext?,
        isPersonalizedPrice: Boolean?,
        listener: PurchaseCallback,
    ) {
        log(LogIntent.PURCHASE) {
            PurchaseStrings.PURCHASE_STARTED.format(
                " $purchasingData ${
                    presentedOfferingContext?.offeringIdentifier?.let {
                        PurchaseStrings.OFFERING + "$it"
                    }
                }",
            )
        }

        if (
            purchasingData is GooglePurchasingData.Subscription &&
            (purchasingData.addOnProducts?.isNotEmpty() == true) &&
            this.store != Store.PLAY_STORE
        ) {
            val error = PurchasesError(
                code = PurchasesErrorCode.PurchaseInvalidError,
                underlyingErrorMessage = PurchaseStrings.PURCHASING_ADD_ONS_ONLY_SUPPORTED_ON_PLAY_STORE,
            ).also { errorLog(it) }
            listener.dispatch(error)
            return
        }

        trackPurchaseStarted(purchasingData.productId, purchasingData.productType)
        val startTime = dateProvider.now

        val listenerWithDiagnostics = createCallbackWithDiagnosticsIfNeeded(listener, purchasingData, startTime)

        var userPurchasing: String? = null // Avoids race condition for userid being modified before purchase is made
        synchronized(this@PurchasesOrchestrator) {
            if (!appConfig.finishTransactions) {
                log(LogIntent.WARNING) { PurchaseStrings.PURCHASE_FINISH_TRANSACTION_FALSE }
            }
            if (!state.purchaseCallbacksByProductId.containsKey(purchasingData.productId)) {
                val mapOfProductIdToListener = mapOf(
                    purchasingData.productId to PurchaseAttemptCallback(listenerWithDiagnostics),
                )
                state = state.copy(
                    purchaseCallbacksByProductId = state.purchaseCallbacksByProductId + mapOfProductIdToListener,
                )
                recordLaunchedBasePlan(purchasingData)
                userPurchasing = identityManager.currentAppUserID
            }
        }

        userPurchasing?.let { appUserID ->
            billing.makePurchaseAsync(
                activity,
                appUserID,
                purchasingData,
                null,
                presentedOfferingContext,
                isPersonalizedPrice,
            )
        } ?: listenerWithDiagnostics.dispatch(
            PurchasesError(PurchasesErrorCode.OperationAlreadyInProgressError).also {
                errorLog(it)
            },
        )
    }

    @OptIn(ExperimentalPreviewRevenueCatPurchasesAPI::class)
    @Suppress("LongMethod", "CyclomaticComplexMethod")
    private fun startProductChange(
        activity: Activity,
        purchasingData: PurchasingData,
        presentedOfferingContext: PresentedOfferingContext?,
        oldProductId: String,
        replacementMode: StoreReplacementMode,
        isPersonalizedPrice: Boolean?,
        purchaseCallback: PurchaseCallback,
    ) {
        trackPurchaseStarted(purchasingData.productId, purchasingData.productType)
        val startTime = dateProvider.now

        val callbackWithDiagnostics = createCallbackWithDiagnosticsIfNeeded(purchaseCallback, purchasingData, startTime)

        if (purchasingData.productType != ProductType.SUBS) {
            PurchasesError(
                PurchasesErrorCode.PurchaseNotAllowedError,
                PurchaseStrings.UPGRADING_INVALID_TYPE,
            ).also { errorLog(it) }.also { callbackWithDiagnostics.dispatch(it) }
            return
        }

        if (
            purchasingData is GooglePurchasingData.Subscription &&
            (purchasingData.addOnProducts?.isNotEmpty() == true) &&
            this.store != Store.PLAY_STORE
        ) {
            PurchasesError(
                code = PurchasesErrorCode.PurchaseInvalidError,
                underlyingErrorMessage = PurchaseStrings.PURCHASING_ADD_ONS_ONLY_SUPPORTED_ON_PLAY_STORE,
            ).also { errorLog(it) }.also { callbackWithDiagnostics.dispatch(it) }
            return
        }

        log(LogIntent.PURCHASE) {
            PurchaseStrings.PRODUCT_CHANGE_STARTED.format(
                " $purchasingData ${
                    presentedOfferingContext?.offeringIdentifier?.let {
                        PurchaseStrings.OFFERING + "$it"
                    }
                } oldProductId: $oldProductId replacementMode $replacementMode",
            )
        }
        var userPurchasing: String? = null // Avoids race condition for userid being modified before purchase is made
        synchronized(this@PurchasesOrchestrator) {
            if (!appConfig.finishTransactions) {
                log(LogIntent.WARNING) { PurchaseStrings.PURCHASE_FINISH_TRANSACTION_FALSE }
            }

            if (!state.purchaseCallbacksByProductId.containsKey(purchasingData.productId)) {
                // When using DEFERRED proration mode, callback needs to be associated with the *old* product we are
                // switching from, because the transaction we receive on successful purchase is for the old product.
                // We also need to normalize oldProductId by stripping any basePlanId suffix
                // (e.g., "productId:basePlanId" becomes "productId") to ensure the callback key matches the productId
                // in the transaction returned by Google Play, which only contains the product ID without the base plan.
                val productId = if (replacementMode == StoreReplacementMode.DEFERRED && store == Store.PLAY_STORE) {
                    if (oldProductId.contains(Constants.SUBS_ID_BASE_PLAN_ID_SEPARATOR)) {
                        warnLog {
                            PurchaseStrings.DEFERRED_PRODUCT_CHANGE_WITH_BASE_PLAN_ID.format(oldProductId)
                        }
                    }
                    oldProductId.substringBefore(Constants.SUBS_ID_BASE_PLAN_ID_SEPARATOR)
                } else {
                    purchasingData.productId
                }
                val mapOfProductIdToListener = mapOf(productId to PurchaseAttemptCallback(callbackWithDiagnostics))
                state = state.copy(
                    purchaseCallbacksByProductId = state.purchaseCallbacksByProductId + mapOfProductIdToListener,
                )
                recordLaunchedBasePlan(purchasingData)
                userPurchasing = identityManager.currentAppUserID
            }
        }
        userPurchasing?.let { appUserID ->
            replaceOldPurchaseWithNewProduct(
                purchasingData,
                oldProductId,
                replacementMode,
                activity,
                appUserID,
                presentedOfferingContext,
                isPersonalizedPrice,
                callbackWithDiagnostics,
            )
        } ?: run {
            val operationInProgressError = PurchasesError(PurchasesErrorCode.OperationAlreadyInProgressError).also {
                errorLog(it)
            }
            getAndClearAllPurchaseCallbacks().forEach { it.dispatch(operationInProgressError) }
        }
    }

    private fun replaceOldPurchaseWithNewProduct(
        purchasingData: PurchasingData,
        oldProductId: String,
        replacementMode: StoreReplacementMode?,
        activity: Activity,
        appUserID: String,
        presentedOfferingContext: PresentedOfferingContext?,
        isPersonalizedPrice: Boolean?,
        listener: PurchaseErrorCallback,
    ) {
        if (purchasingData.productType != ProductType.SUBS) {
            val invalidProductChangeTypeError = PurchasesError(
                PurchasesErrorCode.PurchaseNotAllowedError,
                PurchaseStrings.UPGRADING_INVALID_TYPE,
            ).also { errorLog(it) }
            getAndClearProductChangeCallback()?.dispatch(invalidProductChangeTypeError)
            getAndClearAllPurchaseCallbacks().forEach { it.dispatch(invalidProductChangeTypeError) }
            return
        }

        var previousProductId = oldProductId

        if (oldProductId.contains(Constants.SUBS_ID_BASE_PLAN_ID_SEPARATOR)) {
            previousProductId = oldProductId.substringBefore(Constants.SUBS_ID_BASE_PLAN_ID_SEPARATOR)
            warnLog {
                "Using incorrect oldProductId: $oldProductId. The productId should not contain the basePlanId. " +
                    "Using productId: $previousProductId."
            }
        }

        billing.findPurchaseInPurchaseHistory(
            appUserID,
            ProductType.SUBS,
            previousProductId,
            onCompletion = { purchaseRecord ->
                log(LogIntent.PURCHASE) { PurchaseStrings.FOUND_EXISTING_PURCHASE.format(previousProductId) }

                billing.makePurchaseAsync(
                    activity,
                    appUserID,
                    purchasingData,
                    ReplaceProductInfo(purchaseRecord, replacementMode),
                    presentedOfferingContext,
                    isPersonalizedPrice,
                )
            },
            onError = { error ->
                log(LogIntent.GOOGLE_ERROR) { error.toString() }
                getAndClearProductChangeCallback()
                getAndClearAllPurchaseCallbacks()
                listener.dispatch(error)
            },
        )
    }

    private fun synchronizeSubscriberAttributesIfNeeded(delay: Delay) {
        if (appConfig.uiPreviewMode) return
        subscriberAttributesManager.synchronizeSubscriberAttributesForAllUsers(appUserID, delay)
    }

    private fun flushEvents(delay: Delay) {
        if (appConfig.uiPreviewMode) return
        eventsManager.flushEvents(delay)
        adEventsManager.flushEvents(delay)
    }

    private fun createCallbackWithDiagnosticsIfNeeded(
        originalCallback: PurchaseCallback,
        purchasingData: PurchasingData,
        startTime: Date,
    ): PurchaseCallback {
        return if (diagnosticsTrackerIfEnabled == null) {
            originalCallback
        } else {
            object : PurchaseCallback {
                override fun onCompleted(storeTransaction: StoreTransaction, customerInfo: CustomerInfo) {
                    trackPurchaseResultIfNeeded(
                        purchasingData,
                        error = null,
                        startTime,
                        customerInfo.entitlements.verification,
                    )
                    originalCallback.onCompleted(storeTransaction, customerInfo)
                }

                override fun onError(error: PurchasesError, userCancelled: Boolean) {
                    trackPurchaseResultIfNeeded(
                        purchasingData,
                        error,
                        startTime,
                        verificationResult = null,
                    )
                    originalCallback.onError(error, userCancelled)
                }
            }
        }
    }

    // region Diagnostics

    private fun trackGetProductsStarted(requestedProductIds: Set<String>) {
        diagnosticsTrackerIfEnabled?.trackGetProductsStarted(requestedProductIds)
    }

    private fun trackGetProductsResult(
        startTime: Date,
        requestedProductIds: Set<String>,
        notFoundProductIds: Set<String>,
        error: PurchasesError?,
    ) {
        if (diagnosticsTrackerIfEnabled == null) return
        val responseTime = Duration.between(startTime, dateProvider.now)
        diagnosticsTrackerIfEnabled.trackGetProductsResult(
            requestedProductIds = requestedProductIds,
            notFoundProductIds = notFoundProductIds,
            errorMessage = error?.message,
            errorCode = error?.code?.code,
            responseTime = responseTime,
        )
    }

    private fun trackPurchaseStarted(productId: String, productType: ProductType) {
        diagnosticsTrackerIfEnabled?.trackPurchaseStarted(productId, productType)
    }

    @Suppress("LongParameterList")
    private fun trackPurchaseResultIfNeeded(
        purchasingData: PurchasingData,
        error: PurchasesError?,
        startTime: Date,
        verificationResult: VerificationResult?,
    ) {
        if (diagnosticsTrackerIfEnabled == null) return
        val responseTime = Duration.between(startTime, dateProvider.now)
        diagnosticsTrackerIfEnabled.trackPurchaseResult(
            purchasingData.productId,
            purchasingData.productType,
            error?.code?.code,
            error?.message,
            responseTime,
            verificationResult,
        )
    }

    // endregion Diagnostics

    // endregion Private Methods

    // region Static

    internal companion object {

        var platformInfo: PlatformInfo = PlatformInfo(
            flavor = "native",
            version = null,
        )

        var debugLogsEnabled
            get() = logLevel.debugLogsEnabled
            set(value) {
                logLevel = LogLevel.debugLogsEnabled(value)
            }

        var logLevel: LogLevel
            get() = Config.logLevel
            set(value) {
                Config.logLevel = value
            }

        var logHandler: LogHandler
            @Synchronized get() = currentLogHandler

            @Synchronized set(value) {
                currentLogHandler = value
            }

        const val frameworkVersion = Config.frameworkVersion

        var proxyURL: URL? = null

        @Volatile
        var internalSimulatedHostFailures: SimulatedHostFailures? = null

        /**
         * Note: This method only works for the Google Play Store. There is no Amazon equivalent at this time.
         * Calling from an Amazon-configured app will return true.
         *
         * Check if billing is supported for the current Play user (meaning IN-APP purchases are supported)
         * and optionally, whether all features in the list of specified feature types are supported. This method is
         * asynchronous since it requires a connected BillingClient.
         * @param context A context object that will be used to connect to the billing client
         * @param features A list of feature types to check for support. Feature types must be one of [BillingFeature]
         *                 By default, is an empty list and no specific feature support will be checked.
         * @param callback Callback that will be notified when the check is complete.
         */
        fun canMakePayments(
            context: Context,
            features: List<BillingFeature> = listOf(),
            callback: Callback<Boolean>,
        ) {
            BillingClient.newBuilder(context)
                .enablePendingPurchases(PendingPurchasesParams.newBuilder().enableOneTimeProducts().build())
                .setListener { _, _ -> }
                .build()
                .let { billingClient ->
                    // BillingClient 4 calls the listener functions in a thread instead of in main
                    // https://github.com/RevenueCat/purchases-android/issues/348
                    val mainHandler = Handler(context.mainLooper)
                    val hasResponded = AtomicBoolean(false)
                    billingClient.startConnection(
                        object : BillingClientStateListener {
                            override fun onBillingSetupFinished(billingResult: BillingResult) {
                                mainHandler.post {
                                    if (hasResponded.getAndSet(true)) {
                                        log(LogIntent.GOOGLE_ERROR) {
                                            PurchaseStrings.EXTRA_CONNECTION_CANMAKEPAYMENTS.format(
                                                billingResult.responseCode,
                                            )
                                        }
                                        return@post
                                    }
                                    try {
                                        if (!billingResult.isSuccessful()) {
                                            callback.onReceived(false)
                                            billingClient.endConnection()
                                            return@post
                                        }
                                        // If billing is supported, IN-APP purchases are supported.
                                        val featureSupportedResultOk = features.all {
                                            billingClient.isFeatureSupported(it.playBillingClientName).isSuccessful()
                                        }

                                        billingClient.endConnection()

                                        callback.onReceived(featureSupportedResultOk)
                                    } catch (e: IllegalArgumentException) {
                                        log(LogIntent.GOOGLE_ERROR) {
                                            PurchaseStrings.EXCEPTION_CANMAKEPAYMENTS.format(e.localizedMessage)
                                        }

                                        // Play Services not available
                                        callback.onReceived(false)
                                    }
                                }
                            }

                            override fun onBillingServiceDisconnected() {
                                mainHandler.post {
                                    try {
                                        billingClient.endConnection()
                                    } catch (e: IllegalArgumentException) {
                                        log(LogIntent.GOOGLE_ERROR) {
                                            PurchaseStrings.EXCEPTION_CANMAKEPAYMENTS.format(e.localizedMessage)
                                        }
                                    } finally {
                                        if (hasResponded.getAndSet(true)) {
                                            log(LogIntent.GOOGLE_ERROR) {
                                                PurchaseStrings.EXTRA_CALLBACK_CANMAKEPAYMENTS
                                            }
                                        } else {
                                            callback.onReceived(false)
                                        }
                                    }
                                }
                            }
                        },
                    )
                }
        }
    }

    // endregion
}
