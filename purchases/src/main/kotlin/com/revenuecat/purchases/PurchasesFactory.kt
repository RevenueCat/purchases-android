package com.revenuecat.purchases

import android.Manifest
import android.app.Application
import android.content.Context
import android.content.pm.PackageManager
import androidx.annotation.VisibleForTesting
import androidx.core.os.UserManagerCompat
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.ProcessLifecycleOwner
import com.revenuecat.purchases.ads.ConfiguredAdRewardsProvider
import com.revenuecat.purchases.common.AppConfig
import com.revenuecat.purchases.common.Backend
import com.revenuecat.purchases.common.BackendHelper
import com.revenuecat.purchases.common.BillingAbstract
import com.revenuecat.purchases.common.DefaultLocaleProvider
import com.revenuecat.purchases.common.Dispatcher
import com.revenuecat.purchases.common.FileHelper
import com.revenuecat.purchases.common.HTTPClient
import com.revenuecat.purchases.common.LogIntent
import com.revenuecat.purchases.common.PlatformInfo
import com.revenuecat.purchases.common.SharedPreferencesManager
import com.revenuecat.purchases.common.audiences.AudiencesConfigProvider
import com.revenuecat.purchases.common.caching.DeviceCache
import com.revenuecat.purchases.common.caching.LocalTransactionMetadataStore
import com.revenuecat.purchases.common.caching.PayloadFileStore
import com.revenuecat.purchases.common.checkpoints.CheckpointsConfigProvider
import com.revenuecat.purchases.common.debugLog
import com.revenuecat.purchases.common.diagnostics.DiagnosticsFileHelper
import com.revenuecat.purchases.common.diagnostics.DiagnosticsHelper
import com.revenuecat.purchases.common.diagnostics.DiagnosticsSynchronizer
import com.revenuecat.purchases.common.diagnostics.DiagnosticsTracker
import com.revenuecat.purchases.common.errorLog
import com.revenuecat.purchases.common.events.BackendStoredEvent
import com.revenuecat.purchases.common.events.EventsManager
import com.revenuecat.purchases.common.isDeviceProtectedStorageCompat
import com.revenuecat.purchases.common.localrules.LocalRulesEvaluator
import com.revenuecat.purchases.common.localrules.RulesEngineLoggerBridge
import com.revenuecat.purchases.common.localrules.localRulesDimensionProviders
import com.revenuecat.purchases.common.log
import com.revenuecat.purchases.common.networking.APISourceFailover
import com.revenuecat.purchases.common.networking.DeviceConnectivityChecker
import com.revenuecat.purchases.common.networking.ETagManager
import com.revenuecat.purchases.common.networking.HTTPTimeoutManager
import com.revenuecat.purchases.common.networking.SourceHealthChecker
import com.revenuecat.purchases.common.networking.TokenAPI
import com.revenuecat.purchases.common.networking.TokenAuthenticator
import com.revenuecat.purchases.common.networking.TokenManager
import com.revenuecat.purchases.common.offerings.OfferingsCache
import com.revenuecat.purchases.common.offerings.OfferingsFactory
import com.revenuecat.purchases.common.offerings.OfferingsManager
import com.revenuecat.purchases.common.offlineentitlements.OfflineCustomerInfoCalculator
import com.revenuecat.purchases.common.offlineentitlements.OfflineEntitlementsManager
import com.revenuecat.purchases.common.offlineentitlements.ProductEntitlementMappingTopicProvider
import com.revenuecat.purchases.common.offlineentitlements.PurchasedProductsFetcher
import com.revenuecat.purchases.common.remoteconfig.DefaultRemoteConfigSourceProvider
import com.revenuecat.purchases.common.remoteconfig.RemoteConfigBlobFetcher
import com.revenuecat.purchases.common.remoteconfig.RemoteConfigBlobStore
import com.revenuecat.purchases.common.remoteconfig.RemoteConfigDiskCache
import com.revenuecat.purchases.common.remoteconfig.RemoteConfigManager
import com.revenuecat.purchases.common.remoteconfig.RemoteConfigTopic
import com.revenuecat.purchases.common.remoteconfig.RemoteConfigTopicStore
import com.revenuecat.purchases.common.safeResume
import com.revenuecat.purchases.common.safeResumeWithException
import com.revenuecat.purchases.common.sdksettings.SdkSettingsConfigProvider
import com.revenuecat.purchases.common.subscriberdimensions.SubscriberDimensionsConfigProvider
import com.revenuecat.purchases.common.subscriberdimensions.SubscriberDimensionsReceiptStore
import com.revenuecat.purchases.common.uiconfig.UiConfigProvider
import com.revenuecat.purchases.common.verification.SignatureVerificationMode
import com.revenuecat.purchases.common.verification.SigningManager
import com.revenuecat.purchases.common.warnLog
import com.revenuecat.purchases.common.workflows.WorkflowAssetPrewarmer
import com.revenuecat.purchases.common.workflows.WorkflowManager
import com.revenuecat.purchases.common.workflows.WorkflowsConfigProvider
import com.revenuecat.purchases.identity.IdentityManager
import com.revenuecat.purchases.paywalls.FontLoader
import com.revenuecat.purchases.paywalls.OfferingFontPreDownloader
import com.revenuecat.purchases.paywalls.PaywallAssetURLResolver
import com.revenuecat.purchases.paywalls.PaywallAssetWarming
import com.revenuecat.purchases.paywalls.PaywallPresentedCache
import com.revenuecat.purchases.paywalls.events.PaywallStoredEvent
import com.revenuecat.purchases.rules.RulesEngine
import com.revenuecat.purchases.storage.DefaultFileRepository
import com.revenuecat.purchases.strings.ConfigureStrings
import com.revenuecat.purchases.strings.Emojis
import com.revenuecat.purchases.subscriberattributes.SubscriberAttributesManager
import com.revenuecat.purchases.subscriberattributes.SubscriberAttributesPoster
import com.revenuecat.purchases.subscriberattributes.caching.SubscriberAttributesCache
import com.revenuecat.purchases.utils.DefaultUrlConnectionFactory
import com.revenuecat.purchases.utils.EventsFileHelper
import com.revenuecat.purchases.utils.IsDebugBuildProvider
import com.revenuecat.purchases.utils.OfferingImagePreDownloader
import com.revenuecat.purchases.utils.OfferingWebViewPrewarmer
import com.revenuecat.purchases.utils.PurchaseParamsValidator
import com.revenuecat.purchases.utils.UrlConnectionFactory
import com.revenuecat.purchases.utils.isAndroidNOrNewer
import com.revenuecat.purchases.utils.prewarmTargetOfferingIds
import com.revenuecat.purchases.virtualcurrencies.VirtualCurrencyManager
import kotlinx.coroutines.suspendCancellableCoroutine
import java.net.URL
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.ThreadFactory
import java.util.concurrent.ThreadPoolExecutor
import java.util.concurrent.TimeUnit

private const val OFFERINGS_CACHE_THREAD_KEEP_ALIVE_SECONDS = 30L
private const val OFFERINGS_RESPONSE_DIRECTORY_NAME = "offerings_response"

internal class PurchasesFactory(
    private val isDebugBuild: IsDebugBuildProvider,
    private val apiKeyValidator: APIKeyValidator = APIKeyValidator(),
) {

    @OptIn(
        ExperimentalPreviewRevenueCatPurchasesAPI::class,
        InternalRevenueCatAPI::class,
    )
    @Suppress("LongMethod", "LongParameterList", "CyclomaticComplexMethod")
    fun createPurchases(
        configuration: PurchasesConfiguration,
        platformInfo: PlatformInfo,
        proxyURL: URL?,
        overrideBillingAbstract: BillingAbstract? = null,
        forceServerErrorStrategy: ForceServerErrorStrategy? = null,
        forceSigningError: Boolean = false,
        runningIntegrationTests: Boolean = false,
        baseUrlString: String = AppConfig.baseUrlString,
        // Tests drive their own lifecycle; the process-wide one is shared by every instance in the JVM.
        processLifecycleOwnerProvider: () -> LifecycleOwner = { ProcessLifecycleOwner.get() },
    ): Purchases {
        val apiKeyValidationResult = validateConfiguration(configuration)

        with(configuration) {
            val finalStore = if (
                apiKeyValidationResult == APIKeyValidator.ValidationResult.SIMULATED_STORE
            ) {
                Store.TEST_STORE
            } else {
                store
            }

            val application = context.getApplication()
            val appConfig = AppConfig(
                context,
                purchasesAreCompletedBy,
                showInAppMessagesAutomatically,
                platformInfo,
                proxyURL,
                finalStore,
                isDebugBuild(),
                apiKeyValidationResult,
                iamEnabled = iamEnabled,
                dangerousSettings = dangerousSettings,
                runningTests = runningIntegrationTests,
                forceSigningErrors = forceSigningError,
                baseUrlString = baseUrlString,
            )

            val contextForStorage = if (context.isDeviceProtectedStorageCompat) {
                @Suppress("MaxLineLength")
                debugLog {
                    "${Emojis.DOUBLE_EXCLAMATION} Using device-protected storage. Make sure to *always* configure " +
                        "Purchases with a Context object created using `createDeviceProtectedStorageContext()` to " +
                        "avoid undefined behavior.\nSee " +
                        "https://developer.android.com/reference/android/content/Context#createDeviceProtectedStorageContext() " +
                        "for more info."
                }
                context
            } else {
                application
            }

            val prefs = try {
                SharedPreferencesManager(contextForStorage).getSharedPreferences()
            } catch (e: IllegalStateException) {
                if (!UserManagerCompat.isUserUnlocked(context)) {
                    throw IllegalStateException(
                        "Purchases cannot access credential-encrypted storage until the user unlocks the " +
                            "device for the first time after a reboot. Wait until " +
                            "`UserManagerCompat.isUserUnlocked(context)` returns true before calling " +
                            "`Purchases.configure()`.\nIf your app needs RevenueCat during Direct Boot, always " +
                            "configure Purchases with a Context created using " +
                            "`createDeviceProtectedStorageContext()`, even after unlock.\n" +
                            "See https://developer.android.com/privacy-and-security/direct-boot for more info.",
                        e,
                    )
                } else {
                    throw e
                }
            }

            val eTagManager = ETagManager(contextForStorage)

            val dispatcher = Dispatcher(createDefaultExecutor(), runningIntegrationTests = runningIntegrationTests)
            val backendDispatcher = Dispatcher(
                service ?: createDefaultExecutor(),
                runningIntegrationTests = runningIntegrationTests,
            )
            val eventsDispatcher = Dispatcher(
                createEventsExecutor(),
                runningIntegrationTests = runningIntegrationTests,
            )
            // `/v1/config` gets its own thread so it overlaps `getOfferings` instead of serializing behind it
            // on the backend dispatcher. Kept separate even when the app supplied its own `service`, since
            // sharing that executor would re-serialize the two requests.
            val remoteConfigDispatcher = Dispatcher(
                createRemoteConfigExecutor(),
                runningIntegrationTests = runningIntegrationTests,
            )

            // The config layer is on everywhere except the customEntitlementComputation flavor, which doesn't
            // serve paywalls this way. The manager is always constructed; when disabled it never touches the
            // network or disk, so the whole graph below stays non-null in both flavors.
            val remoteConfigEnabled = !appConfig.customEntitlementComputation

            var diagnosticsFileHelper: DiagnosticsFileHelper? = null
            var diagnosticsHelper: DiagnosticsHelper? = null
            var diagnosticsTracker: DiagnosticsTracker? = null
            // Collected regardless of `diagnosticsEnabled`: the remote `sdk_settings` decides at runtime whether
            // collection stays on (and syncs) or stops and deletes what was written; the flag is only its fallback.
            // Without the config layer that setting can never arrive, so the flag decides right away.
            if (!appConfig.uiPreviewMode && isAndroidNOrNewer()) {
                diagnosticsFileHelper = DiagnosticsFileHelper(FileHelper(contextForStorage))
                diagnosticsHelper = DiagnosticsHelper(contextForStorage, diagnosticsFileHelper)
                diagnosticsTracker = DiagnosticsTracker(
                    appConfig,
                    diagnosticsFileHelper,
                    diagnosticsHelper,
                    eventsDispatcher,
                    enabledBySdkConfiguration = diagnosticsEnabled,
                )
                if (!remoteConfigEnabled) {
                    diagnosticsTracker.applyRemoteCollectionSetting(remoteEnabled = null)
                }
            } else if (diagnosticsEnabled && !appConfig.uiPreviewMode) {
                warnLog { "Diagnostics are only supported on Android N or newer." }
            }

            val signatureVerificationMode = SignatureVerificationMode.fromEntitlementVerificationMode(
                verificationMode,
            )
            val signingManager = SigningManager(signatureVerificationMode, appConfig, apiKey)

            val cache = DeviceCache(prefs, apiKey)
            val subscriberDimensionsReceiptStore = SubscriberDimensionsReceiptStore(cache)

            // TokenManager owns constructing IAM's secure token storage end-to-end (context, API key,
            // iamEnabled in; a ready-or-not SecureItemStorage never leaves this class) since it's the only
            // thing that ever touches it, and PurchasesOrchestrator holds a reference to it regardless of
            // whether anything has called into it yet (see IAM phase 3, step 7).
            val tokenManager = TokenManager(
                context = contextForStorage,
                apiKey = apiKey,
                enabled = appConfig.iamEnabled,
            )

            val localeProvider = DefaultLocaleProvider()

            val remoteConfigDiskCache = RemoteConfigDiskCache(contextForStorage)
            // Gated here, not just in the manager: the API source provider reads this store directly (bypassing
            // the manager's isDisabled gates), and a disk cache left behind by a pre-CEC install of the app must
            // not feed API-source failover.
            val remoteConfigTopicStore = RemoteConfigTopicStore { topic ->
                if (remoteConfigEnabled) remoteConfigDiskCache.read()?.topics?.get(topic.wireName) else null
            }
            val apiSourceProvider = DefaultRemoteConfigSourceProvider(remoteConfigTopicStore)
            val apiSourceFailover = APISourceFailover(
                apiSourceProvider,
                SourceHealthChecker(urlConnectionFactory = sourceUrlConnectionFactory(forceServerErrorStrategy)),
                DeviceConnectivityChecker(application),
            )

            val timeoutManager = HTTPTimeoutManager(appConfig)
            // IdentityManager depends on Backend, which depends on HTTPClient, so HTTPClient's current-user lookup
            // is bound late. Nothing sends a request before it's assigned below.
            lateinit var identityManager: IdentityManager
            val httpClient = HTTPClient(
                appConfig,
                eTagManager,
                diagnosticsTracker,
                signingManager,
                cache,
                apiSourceFailover,
                localeProvider = localeProvider,
                forceServerErrorStrategy = forceServerErrorStrategy,
                timeoutManager = timeoutManager,
                tokenAuthenticator = TokenAuthenticator(tokenManager) { identityManager.currentAppUserID },
            )
            val backendHelper = BackendHelper(apiKey, backendDispatcher, appConfig, httpClient)
            val backend = Backend(
                appConfig,
                backendDispatcher,
                eventsDispatcher,
                httpClient,
                backendHelper,
                remoteConfigDispatcher,
            )
            val paywallAssetURLResolver: (URL) -> List<URL> = { url ->
                PaywallAssetURLResolver.resolve(url) { remoteConfigTopicStore.topic(RemoteConfigTopic.Sources) }
            }
            val fileRepository = DefaultFileRepository(application, paywallAssetURLResolver)
            val paywallAssetWarming = PaywallAssetWarming(application)

            val purchasesStateProvider = PurchasesStateCache(PurchasesState())

            // Override used for integration tests.
            val billing: BillingAbstract = overrideBillingAbstract ?: BillingFactory.createBilling(
                finalStore,
                application,
                backendHelper,
                cache,
                purchasesAreCompletedBy.finishTransactions,
                diagnosticsTracker,
                purchasesStateProvider,
                appConfig.applyObfuscatedAccountIdToSubscriptionChanges,
                pendingTransactionsForPrepaidPlansEnabled,
                configuration.galaxyBillingMode,
                backend,
            )

            val subscriberAttributesPoster = SubscriberAttributesPoster(backendHelper)

            val attributionFetcher = AttributionFetcherFactory.createAttributionFetcher(store, backendDispatcher)

            val subscriberAttributesCache = SubscriberAttributesCache(cache)

            val subscriberAttributesManager = SubscriberAttributesManager(
                subscriberAttributesCache,
                subscriberAttributesPoster,
                attributionFetcher,
                deviceIdentifierCollectionMode,
            )

            val localTransactionMetadataStore = LocalTransactionMetadataStore(contextForStorage, apiKey)
            val offeringsCache = OfferingsCache(
                deviceCache = cache,
                responseStore = PayloadFileStore(
                    contextForStorage.noBackupFilesDir,
                    OFFERINGS_RESPONSE_DIRECTORY_NAME,
                    syncWrites = true,
                ),
                ioDispatcher = Dispatcher(createOfferingsCacheExecutor()),
                localeProvider = localeProvider,
            )
            offeringsCache.migrateLegacyResponse()

            val remoteConfigBlobStore = RemoteConfigBlobStore(contextForStorage)
            val remoteConfigManager = RemoteConfigManager(
                backend = backend,
                diskCache = remoteConfigDiskCache,
                blobStore = remoteConfigBlobStore,
                topicStore = remoteConfigTopicStore,
                sourceProvider = apiSourceProvider,
                blobFetcher = RemoteConfigBlobFetcher(
                    remoteConfigBlobStore,
                    apiSourceProvider,
                    timeoutManager,
                    urlConnectionFactory = sourceUrlConnectionFactory(forceServerErrorStrategy),
                ),
                // Bootstrap source for a cold on-demand read's self-triggered sync (see blobData()); after
                // the first identity change the manager syncs for the user clearCache() binds instead.
                appUserIDProvider = { cache.getCachedAppUserID() },
                enabled = remoteConfigEnabled,
            )
            val productEntitlementMappingTopicProvider = createProductEntitlementMappingTopicProvider(
                remoteConfigEnabled,
                remoteConfigManager,
            )

            val offlineCustomerInfoCalculator = OfflineCustomerInfoCalculator(
                PurchasedProductsFetcher(cache, billing, localTransactionMetadataStore),
                appConfig,
                diagnosticsTracker,
            )

            val offlineEntitlementsManager = OfflineEntitlementsManager(
                offlineCustomerInfoCalculator,
                cache,
                appConfig,
                diagnosticsTracker,
                productEntitlementMappingTopicProvider,
            )

            val fontLoader = FontLoader(
                context = contextForStorage,
                assetURLResolver = paywallAssetURLResolver,
            )
            val offeringFontPreDownloader = OfferingFontPreDownloader(
                context = contextForStorage,
                fontLoader = fontLoader,
            )

            val configuredAdRewardsProvider = ConfiguredAdRewardsProvider(remoteConfigManager)

            // Single shared instances so the in-memory caches the render path reads synchronously are the same
            // ones the manager warms on commit.
            val uiConfigProvider = UiConfigProvider(remoteConfigManager)
            val workflowAssetPrewarmer = WorkflowAssetPrewarmer(
                uiConfigProvider,
                paywallAssetWarming,
                offeringFontPreDownloader,
            )
            val workflowsConfigProvider = WorkflowsConfigProvider(
                remoteConfigManager,
                currentOfferingIdProvider = { offeringsCache.cachedOfferings?.current?.identifier },
                prewarmOfferingIdsProvider = {
                    offeringsCache.cachedOfferings?.prewarmTargetOfferingIds().orEmpty()
                },
                onWorkflowLoaded = workflowAssetPrewarmer::onWorkflowLoaded,
            )
            val checkpointsConfigProvider = CheckpointsConfigProvider(remoteConfigManager)
            val audiencesConfigProvider = AudiencesConfigProvider(remoteConfigManager)
            val sdkSettingsConfigProvider = SdkSettingsConfigProvider(remoteConfigManager)
            val subscriberDimensionsConfigProvider = SubscriberDimensionsConfigProvider(remoteConfigManager)
            remoteConfigManager.registerListener(uiConfigProvider)
            remoteConfigManager.registerListener(workflowsConfigProvider)
            remoteConfigManager.registerListener(checkpointsConfigProvider)
            remoteConfigManager.registerListener(audiencesConfigProvider)
            remoteConfigManager.registerListener(sdkSettingsConfigProvider)
            remoteConfigManager.registerListener(subscriberDimensionsConfigProvider)
            // Cold-start-with-warm-disk: preload the in-memory caches from whatever is already committed on
            // disk without triggering a network config sync. A subsequent network commit re-warms with a
            // higher generation and supersedes this (store-if-newer). A no-op when the manager is disabled:
            // committed reads return null without touching disk.
            val initialGeneration = remoteConfigManager.configGeneration
            uiConfigProvider.warmAsync(initialGeneration)
            workflowsConfigProvider.warmAsync(initialGeneration)
            checkpointsConfigProvider.warmAsync(initialGeneration)
            audiencesConfigProvider.warmAsync(initialGeneration)
            sdkSettingsConfigProvider.preloadAsync(initialGeneration)
            subscriberDimensionsConfigProvider.warmAsync(initialGeneration)

            identityManager = IdentityManager(
                appConfig,
                cache,
                subscriberAttributesCache,
                subscriberAttributesManager,
                offeringsCache,
                remoteConfigManager,
                backend,
                offlineEntitlementsManager,
                dispatcher,
                paywallAssetWarming,
                tokenManager,
                TokenAPI(tokenManager, httpClient, backendHelper, backendDispatcher, appConfig),
                uiPreviewMode = appConfig.uiPreviewMode,
            )

            // Built after the identity manager so a dimension source reads the app user ID from this instance
            // rather than from whichever one is the singleton by the time a checkpoint is resolved. The evaluator
            // is a leaf, only consumed from there, so where it is built is otherwise unconstrained.
            RulesEngine.setLogger(RulesEngineLoggerBridge)
            val localRulesEvaluator = LocalRulesEvaluator(
                providers = localRulesDimensionProviders(
                    appConfig = appConfig,
                    localeProvider = localeProvider,
                    // Only read during a checkpoint evaluation, so the instance is configured by then. Same
                    // reasoning as CheckpointWorkflowResolverImpl's getOfferings.
                    storefront = { Purchases.sharedInstance.awaitStorefrontCountryCode() },
                    attributes = {
                        subscriberAttributesCache.getAllStoredSubscriberAttributes(
                            identityManager.currentAppUserID,
                        )
                    },
                    customerInfo = { appUserID ->
                        Purchases.sharedInstance.purchasesOrchestrator.awaitCustomerInfo(appUserID)
                    },
                    dimensions = { subscriberDimensionsConfigProvider.getDimensions() },
                    receiptStore = subscriberDimensionsReceiptStore,
                    currentAppUserId = { identityManager.currentAppUserID },
                ),
                currentAppUserId = { identityManager.currentAppUserID },
            )

            val customerInfoUpdateHandler = CustomerInfoUpdateHandler(
                cache,
                subscriberAttributesManager,
                identityManager,
                offlineEntitlementsManager,
                appConfig = appConfig,
                diagnosticsTracker = diagnosticsTracker,
            )

            val paywallPresentedCache = PaywallPresentedCache()

            val postReceiptHelper = PostReceiptHelper(
                appConfig,
                backend,
                billing,
                customerInfoUpdateHandler,
                cache,
                subscriberAttributesManager,
                offlineEntitlementsManager,
                paywallPresentedCache,
                localTransactionMetadataStore,
                subscriberDimensionsReceiptStore,
            )

            val postTransactionWithProductDetailsHelper = PostTransactionWithProductDetailsHelper(
                billing,
                postReceiptHelper,
            )

            val postPendingTransactionsHelper = PostPendingTransactionsHelper(
                appConfig,
                cache,
                billing,
                backendDispatcher,
                identityManager,
                postTransactionWithProductDetailsHelper,
                postReceiptHelper,
            )

            val customerInfoHelper = CustomerInfoHelper(
                cache,
                backend,
                offlineEntitlementsManager,
                customerInfoUpdateHandler,
                postPendingTransactionsHelper,
                diagnosticsTracker,
                uiPreviewMode = appConfig.uiPreviewMode,
            )
            val offeringParser = OfferingParserFactory.createOfferingParser(finalStore)

            var diagnosticsSynchronizer: DiagnosticsSynchronizer? = null
            @Suppress("ComplexCondition")
            if (diagnosticsFileHelper != null &&
                diagnosticsHelper != null &&
                diagnosticsTracker != null &&
                isAndroidNOrNewer()
            ) {
                diagnosticsSynchronizer = DiagnosticsSynchronizer(
                    diagnosticsHelper,
                    diagnosticsFileHelper,
                    diagnosticsTracker,
                    backend,
                    eventsDispatcher,
                )
                diagnosticsTracker.listener = diagnosticsSynchronizer
            }

            val syncPurchasesHelper = SyncPurchasesHelper(
                billing,
                identityManager,
                customerInfoHelper,
                postReceiptHelper,
                diagnosticsTracker,
            )

            // Workflows are served from the `/v1/config` layer: WorkflowManager stays the consumer-facing seam,
            // but behind it sit the RemoteConfig stack (sync + blob store + on-demand fetch) and the
            // WorkflowsConfigProvider. Lifecycle (foreground refresh, identity clearCache, teardown) is driven
            // through remoteConfigManager, which the orchestrator and IdentityManager already own.
            val workflowManager = WorkflowManager(
                workflowsConfigProvider,
                uiConfigProvider,
                workflowAssetPrewarmer,
                enabled = remoteConfigEnabled,
            )

            val offeringsManager = OfferingsManager(
                offeringsCache,
                backend,
                OfferingsFactory(billing, offeringParser, dispatcher, appConfig),
                OfferingImagePreDownloader(assetWarming = paywallAssetWarming),
                diagnosticsTracker,
                offeringFontPreDownloader = offeringFontPreDownloader,
                offeringWebViewPrewarmer = OfferingWebViewPrewarmer(assetWarming = paywallAssetWarming),
                dispatcher = dispatcher,
                uiPreviewMode = appConfig.uiPreviewMode,
                workflowManager = workflowManager,
            )

            log(LogIntent.DEBUG) { ConfigureStrings.DEBUG_ENABLED }
            log(LogIntent.DEBUG) { ConfigureStrings.SDK_VERSION.format(Purchases.frameworkVersion) }
            log(LogIntent.DEBUG) { ConfigureStrings.PACKAGE_NAME.format(appConfig.packageName) }
            log(LogIntent.USER) { ConfigureStrings.INITIAL_APP_USER_ID.format(appUserID) }
            log(LogIntent.DEBUG) {
                ConfigureStrings.VERIFICATION_MODE_SELECTED.format(configuration.verificationMode.name)
            }

            val virtualCurrencyManager = VirtualCurrencyManager(
                identityManager = identityManager,
                deviceCache = cache,
                backend = backend,
                appConfig = appConfig,
            )

            val purchaseParamsValidator = PurchaseParamsValidator()

            val eventsManager = createEventsManager(
                identityManager,
                eventsDispatcher,
                backend,
                legacyEventsFileHelper = EventsManager.paywalls(fileHelper = FileHelper(application)),
                fileHelper = EventsManager.backendEvents(fileHelper = FileHelper(application)),
                baseURL = appConfig.paywallEventsBaseURL,
            )

            val adEventsManager = createEventsManager(
                identityManager,
                eventsDispatcher,
                backend,
                legacyEventsFileHelper = null,
                fileHelper = EventsManager.adEvents(fileHelper = FileHelper(application)),
                baseURL = appConfig.adEventsBaseURL,
            )

            val purchasesOrchestrator = PurchasesOrchestrator(
                application,
                appUserID,
                backend,
                billing,
                cache,
                identityManager,
                subscriberAttributesManager,
                appConfig,
                customerInfoHelper,
                customerInfoUpdateHandler,
                diagnosticsSynchronizer,
                diagnosticsTracker,
                offlineEntitlementsManager = offlineEntitlementsManager,
                postReceiptHelper = postReceiptHelper,
                postTransactionWithProductDetailsHelper = postTransactionWithProductDetailsHelper,
                postPendingTransactionsHelper = postPendingTransactionsHelper,
                syncPurchasesHelper = syncPurchasesHelper,
                offeringsManager = offeringsManager,
                eventsManager = eventsManager,
                adEventsManager = adEventsManager,
                paywallPresentedCache = paywallPresentedCache,
                purchasesStateCache = purchasesStateProvider,
                dispatcher = dispatcher,
                initialConfiguration = configuration,
                fontLoader = fontLoader,
                localeProvider = localeProvider,
                virtualCurrencyManager = virtualCurrencyManager,
                purchaseParamsValidator = purchaseParamsValidator,
                workflowManager = workflowManager,
                fileRepository = fileRepository,
                remoteConfigManager = remoteConfigManager,
                configuredAdRewardsProvider = configuredAdRewardsProvider,
                uiConfigProvider = uiConfigProvider,
                workflowsConfigProvider = workflowsConfigProvider,
                checkpointsConfigProvider = checkpointsConfigProvider,
                audiencesConfigProvider = audiencesConfigProvider,
                sdkSettingsConfigProvider = sdkSettingsConfigProvider,
                subscriberDimensionsConfigProvider = subscriberDimensionsConfigProvider,
                localRulesEvaluator = localRulesEvaluator,
                tokenManager = tokenManager,
                processLifecycleOwnerProvider = processLifecycleOwnerProvider,
            )

            return Purchases(purchasesOrchestrator)
        }
    }

    @Suppress("LongParameterList")
    private fun createEventsManager(
        identityManager: IdentityManager,
        eventsDispatcher: Dispatcher,
        backend: Backend,
        legacyEventsFileHelper: EventsFileHelper<PaywallStoredEvent>?,
        fileHelper: EventsFileHelper<BackendStoredEvent>,
        baseURL: URL,
    ): EventsManager {
        return EventsManager(
            legacyEventsFileHelper = legacyEventsFileHelper,
            fileHelper = fileHelper,
            identityManager = identityManager,
            eventsDispatcher = eventsDispatcher,
            postEvents = { request, delay, onSuccess, onError ->
                backend.postEvents(
                    paywallEventRequest = request,
                    baseURL = baseURL,
                    delay = delay,
                    onSuccessHandler = onSuccess,
                    onErrorHandler = onError,
                )
            },
        )
    }

    @VisibleForTesting(otherwise = VisibleForTesting.PRIVATE)
    fun validateConfiguration(configuration: PurchasesConfiguration): APIKeyValidator.ValidationResult {
        with(configuration) {
            require(context.hasPermission(Manifest.permission.INTERNET)) {
                "Purchases requires INTERNET permission."
            }

            require(apiKey.isNotBlank()) { "API key must be set. Get this from the RevenueCat web app" }

            val apiKeyValidationResult = apiKeyValidator.validateAndLog(apiKey, store)
            val testStoreReleaseBuildAllowed = dangerousSettings.uiPreviewMode ||
                dangerousSettings.allowTestStoreInReleaseBuild

            if (!testStoreReleaseBuildAllowed &&
                apiKeyValidationResult == APIKeyValidator.ValidationResult.SIMULATED_STORE &&
                !isDebugBuild()
            ) {
                val redactedApiKey = apiKeyValidator.redactApiKey(apiKey)
                errorLog(
                    error = PurchasesError(
                        code = PurchasesErrorCode.ConfigurationError,
                        underlyingErrorMessage = "Test Store API key used in release build: $redactedApiKey. " +
                            "Please configure the Play Store/Amazon app on the RevenueCat dashboard " +
                            "and use its corresponding API key before releasing. " +
                            "Visit https://rev.cat/sdk-test-store to learn more.",
                    ),
                )
                SimulatedStoreErrorDialogActivity.show(context, redactedApiKey)
                // SimulatedStoreErrorDialogActivity will crash the app when the user dismisses it.
                return apiKeyValidationResult
            }

            require(context.applicationContext is Application) { "Needs an application context." }

            return apiKeyValidationResult
        }
    }

    private fun sourceUrlConnectionFactory(strategy: ForceServerErrorStrategy?): UrlConnectionFactory =
        DefaultUrlConnectionFactory().let { default ->
            strategy?.let { ForcedFailureUrlConnectionFactory(default, it) } ?: default
        }

    private fun Context.getApplication() = applicationContext as Application

    private fun Context.hasPermission(permission: String): Boolean {
        return checkCallingOrSelfPermission(permission) == PackageManager.PERMISSION_GRANTED
    }

    private fun createDefaultExecutor(): ExecutorService {
        return Executors.newSingleThreadScheduledExecutor()
    }

    private fun createEventsExecutor(): ExecutorService {
        return Executors.newSingleThreadScheduledExecutor(LowPriorityThreadFactory("revenuecat-events-thread"))
    }

    // Nothing closes this executor on reconfigure, so its thread must exit once idle.
    @VisibleForTesting(otherwise = VisibleForTesting.PRIVATE)
    fun createOfferingsCacheExecutor(): ThreadPoolExecutor {
        return ThreadPoolExecutor(
            1,
            1,
            OFFERINGS_CACHE_THREAD_KEEP_ALIVE_SECONDS,
            TimeUnit.SECONDS,
            LinkedBlockingQueue(),
            LowPriorityThreadFactory("revenuecat-offerings-cache-thread"),
        ).apply { allowCoreThreadTimeOut(true) }
    }

    private fun createRemoteConfigExecutor(): ExecutorService {
        return Executors.newSingleThreadScheduledExecutor()
    }

    private class LowPriorityThreadFactory(private val threadName: String) : ThreadFactory {
        @Suppress("ThreadPriorityConfusion")
        override fun newThread(r: Runnable?): Thread {
            val wrapperRunnable = Runnable {
                r?.let {
                    android.os.Process.setThreadPriority(Thread.NORM_PRIORITY)
                    r.run()
                }
            }
            return Thread(wrapperRunnable, threadName)
        }
    }

    companion object {
        private fun createProductEntitlementMappingTopicProvider(
            remoteConfigEnabled: Boolean,
            remoteConfigManager: RemoteConfigManager,
        ): ProductEntitlementMappingTopicProvider? = if (remoteConfigEnabled) {
            ProductEntitlementMappingTopicProvider(remoteConfigManager)
        } else {
            null
        }
    }
}

/**
 * The cache when it is warm, the initial fetch otherwise. Goes through the orchestrator because
 * `Purchases.awaitCustomerInfo` only exists in the `defaults` source set, while this is compiled for both flavors.
 */
private suspend fun PurchasesOrchestrator.awaitCustomerInfo(appUserID: String): CustomerInfo =
    suspendCancellableCoroutine { continuation ->
        getCustomerInfo(
            appUserID = appUserID,
            fetchPolicy = CacheFetchPolicy.default(),
            trackDiagnostics = false,
            callback = receiveCustomerInfoCallback(
                onSuccess = { continuation.safeResume(it) },
                onError = { continuation.safeResumeWithException(PurchasesException(it)) },
            ),
        )
    }
