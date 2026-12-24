package com.revenuecat.purchases

import android.annotation.SuppressLint
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.annotation.VisibleForTesting
import com.revenuecat.purchases.Purchases.Companion.configure
import com.revenuecat.purchases.Purchases.Companion.debugLogsEnabled
import com.revenuecat.purchases.ads.AdRewardConfiguration
import com.revenuecat.purchases.ads.ConfiguredAdRewards
import com.revenuecat.purchases.ads.events.AdCaptureMethod
import com.revenuecat.purchases.ads.events.AdTracker
import com.revenuecat.purchases.ads.events.types.AdRewardEarnedUnverifiedData
import com.revenuecat.purchases.ads.events.types.AdRewardFailedToVerifyData
import com.revenuecat.purchases.ads.events.types.AdRewardGrantedData
import com.revenuecat.purchases.ads.events.types.AdRewardVerifiedData
import com.revenuecat.purchases.ads.rewardverification.Outcome
import com.revenuecat.purchases.ads.rewardverification.RewardVerificationPollLauncher
import com.revenuecat.purchases.ads.rewardverification.RewardVerificationResult
import com.revenuecat.purchases.ads.rewardverification.RewardVerificationToken
import com.revenuecat.purchases.ads.rewardverification.RewardedAdTrackingMetadata
import com.revenuecat.purchases.ads.rewardverification.VerifiedReward
import com.revenuecat.purchases.ads.rewardverification.toResult
import com.revenuecat.purchases.checkpoints.CheckpointResolution
import com.revenuecat.purchases.checkpoints.CheckpointType
import com.revenuecat.purchases.checkpoints.StandardCheckpointIdentifier
import com.revenuecat.purchases.common.LogIntent
import com.revenuecat.purchases.common.PlatformInfo
import com.revenuecat.purchases.common.errorLog
import com.revenuecat.purchases.common.events.FeatureEvent
import com.revenuecat.purchases.common.infoLog
import com.revenuecat.purchases.common.localrules.RulesDimensionValue
import com.revenuecat.purchases.common.log
import com.revenuecat.purchases.common.offlineentitlements.ProductEntitlementMapping
import com.revenuecat.purchases.common.workflows.PublishedWorkflow
import com.revenuecat.purchases.common.workflows.WorkflowActionID
import com.revenuecat.purchases.common.workflows.WorkflowResolution
import com.revenuecat.purchases.common.workflows.WorkflowStep
import com.revenuecat.purchases.common.workflows.WorkflowStepID
import com.revenuecat.purchases.common.workflows.WorkflowTriggerAction
import com.revenuecat.purchases.customercenter.CustomerCenterListener
import com.revenuecat.purchases.deeplinks.DeepLinkParser
import com.revenuecat.purchases.identity.Authentication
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
import com.revenuecat.purchases.interfaces.PollRewardVerificationCallback
import com.revenuecat.purchases.interfaces.PurchaseCallback
import com.revenuecat.purchases.interfaces.ReceiveCustomerInfoCallback
import com.revenuecat.purchases.interfaces.ReceiveOfferingsCallback
import com.revenuecat.purchases.interfaces.RedeemWebPurchaseListener
import com.revenuecat.purchases.interfaces.SyncAttributesAndOfferingsCallback
import com.revenuecat.purchases.interfaces.SyncPurchasesCallback
import com.revenuecat.purchases.interfaces.UpdatedCustomerInfoListener
import com.revenuecat.purchases.models.BillingFeature
import com.revenuecat.purchases.models.InAppMessageType
import com.revenuecat.purchases.models.StoreProduct
import com.revenuecat.purchases.paywalls.DownloadedFontFamily
import com.revenuecat.purchases.paywalls.events.CustomPaywallEvent
import com.revenuecat.purchases.paywalls.events.CustomPaywallImpressionParams
import com.revenuecat.purchases.storage.FileRepository
import com.revenuecat.purchases.strings.BillingStrings
import com.revenuecat.purchases.strings.ConfigureStrings
import com.revenuecat.purchases.utils.DefaultIsDebugBuildProvider
import com.revenuecat.purchases.virtualcurrencies.VirtualCurrencies
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import org.json.JSONObject
import java.net.URL
import java.util.Locale
import java.util.UUID
import com.revenuecat.purchases.VerifiedReward as CoreVerifiedReward

/**
 * Entry point for Purchases. It should be instantiated as soon as your app has a unique user id
 * for your user. This can be when a user logs in if you have accounts or on launch if you can
 * generate a random user identifier.
 * Make sure you follow the [quickstart](https://docs.revenuecat.com/docs/getting-started-1)
 * guide to setup your RevenueCat account.
 * @warning Only one instance of Purchases should be instantiated at a time!
 */
@Suppress("LargeClass")
public class Purchases internal constructor(
    @get:JvmSynthetic internal val purchasesOrchestrator: PurchasesOrchestrator,
) : LifecycleDelegate {

    private val rewardVerificationPollLauncher = RewardVerificationPollLauncher()

    /**
     * The current configuration parameters of the Purchases SDK.
     */
    public val currentConfiguration: PurchasesConfiguration
        get() = purchasesOrchestrator.currentConfiguration

    /**
     * Default to TRUE, set this to FALSE if you are consuming and acknowledging transactions
     * outside of the Purchases SDK.
     */
    @Deprecated(
        "\"Finishing transactions\" is not a platform-agnostic term.",
        ReplaceWith("purchasesAreCompletedBy"),
    )
    public var finishTransactions: Boolean
        @Synchronized get() = purchasesOrchestrator.finishTransactions

        @Synchronized set(value) {
            purchasesOrchestrator.finishTransactions = value
        }

    /**
     * Default to TRUE, set this to FALSE if you are consuming and acknowledging transactions
     * outside of the Purchases SDK.
     */
    public var purchasesAreCompletedBy: PurchasesAreCompletedBy
        @Synchronized get() =
            if (purchasesOrchestrator.finishTransactions) {
                PurchasesAreCompletedBy.REVENUECAT
            } else {
                PurchasesAreCompletedBy.MY_APP
            }

        @Synchronized set(value) {
            purchasesOrchestrator.finishTransactions = when (value) {
                PurchasesAreCompletedBy.REVENUECAT -> true
                PurchasesAreCompletedBy.MY_APP -> false
            }
        }

    /**
     * The passed in or generated app user ID
     */
    public val appUserID: String
        @Synchronized get() = purchasesOrchestrator.appUserID

    /**
     * IAM login and logout, for other RevenueCat SDKs. Requires
     * `PurchasesConfiguration.Builder.authenticationConfiguration`; see [Authentication].
     */
    @InternalRevenueCatAPI
    public val authentication: Authentication
        get() = purchasesOrchestrator.authentication

    /**
     * The storefront country code in ISO-3166-1 alpha2.
     * This may be null if the store hasn't connected yet or fetching the country code hasn't finished or failed.
     * To get the country code asynchronously use [getStorefrontCountryCode] or [awaitStorefrontCountryCode].
     *
     * Not supported for the Galaxy Store.
     */
    public val storefrontCountryCode: String?
        @Synchronized get() = purchasesOrchestrator.storefrontCountryCode

    /**
     * The storefront locale. **Note:** this locale only has a region set.
     * This may be null if the store hasn't connected yet or fetching the country code hasn't finished or failed.
     * To get the country code asynchronously use [getStorefrontLocale] or [awaitStorefrontLocale].
     */
    @ExperimentalPreviewRevenueCatPurchasesAPI
    public val storefrontLocale: Locale?
        get() = purchasesOrchestrator.storefrontLocale

    /**
     * The listener is responsible for handling changes to customer information.
     * Make sure [removeUpdatedCustomerInfoListener] is called when the listener needs to be destroyed.
     */
    public var updatedCustomerInfoListener: UpdatedCustomerInfoListener?
        @Synchronized get() = purchasesOrchestrator.updatedCustomerInfoListener

        @Synchronized set(value) {
            purchasesOrchestrator.updatedCustomerInfoListener = value
        }

    /**
     * Listener that receives callbacks for Customer Center events such as restore initiated,
     * subscription cancellations, and customer feedback submission.
     *
     * The Customer Center is a self-service UI component that helps users manage their subscriptions
     * and provides support features. This listener allows your app to respond to various user
     * actions taken within the Customer Center.
     *
     * Take a look at [our docs] (https://rev.cat/customer-center) for more information.
     *
     * @important To prevent memory leaks, always set this property to null when the listener's
     * lifecycle ends (e.g., in Activity.onDestroy() or Fragment.onDestroyView()).
     *
     * @note To use the Customer Center functionality, you need to include the RevenueCat UI SDK
     * by adding the 'purchases-ui' dependency to your app's build.gradle file.
     */
    public var customerCenterListener: CustomerCenterListener? by purchasesOrchestrator::customerCenterListener

    /**
     * Listener for receiving tracked feature events.
     * This is an internal debug API for monitoring events tracked by RevenueCatUI.
     */
    @get:JvmSynthetic
    @set:JvmSynthetic
    @InternalRevenueCatAPI
    public var trackedEventListener: TrackedEventListener? by purchasesOrchestrator::trackedEventListener

    /**
     * Listener for receiving debug events from the SDK's internal event storage and flushing pipeline.
     * This is an internal debug API for monitoring low-level SDK operations and will likely be removed in future
     * versions without warning.
     */
    @get:JvmSynthetic
    @set:JvmSynthetic
    @InternalRevenueCatAPI
    public var debugEventListener: DebugEventListener? by purchasesOrchestrator::debugEventListener

    /**
     * Storage for the RevenueCat UI module's checkpoints manager, which owns the checkpoints API: its
     * listener and any in-flight checkpoint presentation. Untyped because that type lives in the UI module,
     * which this module must not depend on. Read and written only through the UI module's
     * `Purchases.checkpointsManager`. Living here means that state dies with this instance.
     */
    @get:JvmSynthetic
    @set:JvmSynthetic
    @InternalRevenueCatAPI
    public var internalCpManagerSlot: Any? by purchasesOrchestrator::checkpointManagerSlot

    /**
     * The most recently started [Activity] that is still usable, tracked from the SDK's activity lifecycle
     * callbacks so components that present UI don't have to track it themselves.
     */
    @get:JvmSynthetic
    @InternalRevenueCatAPI
    public val currentActivity: Activity?
        get() = purchasesOrchestrator.currentActivity

    /**
     * Resolves [checkpointIdentifier] to the workflow that should be served for it, or to the reason none
     * should be. The RevenueCat UI module owns the checkpoints API and presents what this resolves to.
     *
     * @throws PurchasesException when the checkpoint should be served but can't be resolved.
     */
    @JvmSynthetic
    @Throws(PurchasesException::class)
    @InternalRevenueCatAPI
    public suspend fun internalResolveCheckpoint(
        checkpointIdentifier: String,
        customVariables: Map<String, RulesDimensionValue>,
        traceId: String,
    ): CheckpointResolution = purchasesOrchestrator.resolveCheckpoint(checkpointIdentifier, customVariables, traceId)

    /** Resolves a checkpoint and records the explicit source type on its hit event. */
    @JvmSynthetic
    @Throws(PurchasesException::class)
    @InternalRevenueCatAPI
    public suspend fun internalResolveCheckpoint(
        checkpointIdentifier: String,
        customVariables: Map<String, RulesDimensionValue>,
        traceId: String,
        checkpointType: CheckpointType,
    ): CheckpointResolution =
        purchasesOrchestrator.resolveCheckpoint(checkpointIdentifier, customVariables, traceId, checkpointType)

    /**
     * Foreground transitions ready for automatic checkpoints after identity settles and a host Activity is available.
     */
    @get:JvmSynthetic
    @InternalRevenueCatAPI
    public val internalCheckpointForegrounds: Flow<Long>
        get() = purchasesOrchestrator.checkpointForegrounds

    /** Whether the current foreground token qualified as a session start when it was created. */
    @JvmSynthetic
    @InternalRevenueCatAPI
    public fun internalIsCheckpointSessionStart(foreground: Long): Boolean =
        purchasesOrchestrator.isCheckpointSessionStart(foreground)

    /**
     * Waits for a usable host [Activity] to present the checkpoint. Returns whether the Activity is
     * available while [foreground] is still current.
     *
     * @param foreground The token emitted by [internalCheckpointForegrounds] for this checkpoint invocation.
     */
    @JvmSynthetic
    @InternalRevenueCatAPI
    public suspend fun internalAwaitStandardCheckpointActivity(foreground: Long): Boolean =
        purchasesOrchestrator.awaitStandardCheckpointActivity(foreground)

    /** Resolves a standard checkpoint for the account that owns the foreground invocation. */
    @JvmSynthetic
    @InternalRevenueCatAPI
    public suspend fun internalResolveStandardCheckpoint(
        checkpointIdentifier: StandardCheckpointIdentifier,
        foreground: Long,
        traceId: String,
        expectedAppUserID: String,
    ): CheckpointResolution? =
        purchasesOrchestrator.resolveStandardCheckpoint(checkpointIdentifier, foreground, traceId, expectedAppUserID)

    /** Resolves an SDK-owned checkpoint whose trigger is independent of the process foreground lifecycle. */
    @JvmSynthetic
    @InternalRevenueCatAPI
    public suspend fun internalResolveStandardCheckpoint(
        checkpointIdentifier: StandardCheckpointIdentifier,
        traceId: String,
        expectedAppUserID: String,
    ): CheckpointResolution? = if (sharedInstanceOrNull === this) {
        purchasesOrchestrator.resolveStandardCheckpoint(checkpointIdentifier, null, traceId, expectedAppUserID)
    } else {
        null
    }

    /** Resolves a dismissal or cancellation with the time captured by its UI callback. */
    @JvmSynthetic
    @InternalRevenueCatAPI
    public suspend fun internalResolveStandardCheckpointAtTime(
        checkpointIdentifier: StandardCheckpointIdentifier,
        traceId: String,
        expectedAppUserID: String,
        triggerTimeMillis: Long,
    ): CheckpointResolution? = if (sharedInstanceOrNull === this) {
        purchasesOrchestrator.resolveStandardCheckpointAtTime(
            checkpointIdentifier,
            traceId,
            expectedAppUserID,
            triggerTimeMillis,
        )
    } else {
        null
    }

    /**
     * The product-entitlement mapping cached by the SDK, or null when it has not been fetched yet: it is only
     * fetched when purchases are completed by RevenueCat on a real store. Read and parsed on each call.
     */
    @JvmSynthetic
    @InternalRevenueCatAPI
    public fun internalProductEntitlementMapping(): ProductEntitlementMapping? =
        purchasesOrchestrator.productEntitlementMapping()

    /**
     * If the `appUserID` has been generated by RevenueCat
     */
    public val isAnonymous: Boolean
        get() = purchasesOrchestrator.isAnonymous

    /**
     * The currently configured store
     */
    public val store: Store
        get() = purchasesOrchestrator.store

    /**
     * The currently configured FileRepository
     */
    @get:JvmSynthetic
    @InternalRevenueCatAPI
    public val fileRepository: FileRepository
        get() = purchasesOrchestrator.fileRepository

    /**
     * The AdTracker used to track ad attribution data.
     */
    public val adTracker: AdTracker
        get() = purchasesOrchestrator.adTracker

    /**
     * Returns configured rewards for the exact, case-sensitive [adUnitId], using cached configuration when available
     * and loading it when needed. These values are for display and may differ from the reward ultimately granted;
     * use reward verification to determine what was granted.
     *
     * The callback runs on the main thread with null when configuration is unavailable or [adUnitId] is empty.
     * A result with a null [ConfiguredAdRewards.reward] means no rewards are configured.
     * Unknown or invalid individual rewards use [AdRewardConfiguration.UnsupportedReward].
     */
    public fun getAdRewards(adUnitId: String, callback: GetAdRewardsCallback) {
        purchasesOrchestrator.getAdRewards(adUnitId, callback)
    }

    @Suppress("EmptyFunctionBlock", "DeprecatedCallableAddReplaceWith")
    @Deprecated("Will be removed in next major. Logic has been moved to PurchasesOrchestrator")
    override fun onAppBackgrounded() {
        purchasesOrchestrator.onAppBackgrounded()
    }

    @Suppress("EmptyFunctionBlock", "DeprecatedCallableAddReplaceWith")
    @Deprecated("Will be removed in next major. Logic has been moved to PurchasesOrchestrator")
    override fun onAppForegrounded() {
        purchasesOrchestrator.onAppForegrounded()
    }

    // region Public Methods

    /**
     * This method will try to obtain the Store (Google/Amazon) country code in ISO-3166-1 alpha2.
     * If there is any error, it will return null and log said error.
     *
     * Not supported for the Galaxy Store. Invocations for the Galaxy Store will always return an error.
     */
    public fun getStorefrontCountryCode(callback: GetStorefrontCallback) {
        purchasesOrchestrator.getStorefrontCountryCode(callback)
    }

    /**
     * This method will try to obtain the Store (Google/Amazon) locale.
     * If there is any error, it will return null and log said error.
     *
     * Not supported for the Galaxy Store. Invocations for the Galaxy Store will always return an error.
     */
    @ExperimentalPreviewRevenueCatPurchasesAPI
    public fun getStorefrontLocale(callback: GetStorefrontLocaleCallback) {
        purchasesOrchestrator.getStorefrontLocale(callback)
    }

    /**
     * This method will send active subscriptions and unconsumed one time purchases to the RevenueCat backend.
     * Call this when using your own implementation for subscriptions anytime a sync is needed, such as when migrating
     * existing users to RevenueCat. The [SyncPurchasesCallback.onSuccess] callback will be called if all purchases
     * have been synced successfully or there are no purchases.
     * Otherwise, the [SyncPurchasesCallback.onError] callback will be called with a
     * [PurchasesError] indicating the first error found.
     *
     * Note: For Amazon, this method will also send expired subscriptions and consumed one time purchases to RevenueCat.
     *
     * @param [listener] Called when all purchases have been synced with the backend, either successfully or with
     * an error. If no purchases are present, the success function will be called.
     * @warning This function should only be called if you're migrating to RevenueCat or if you have set
     * [purchasesAreCompletedBy] to [MY_APP][PurchasesAreCompletedBy.MY_APP].
     * @warning This function could take a relatively long time to execute, depending on the amount of purchases
     * the user has. Consider that when waiting for this operation to complete.
     */
    @JvmOverloads
    public fun syncPurchases(
        listener: SyncPurchasesCallback? = null,
    ) {
        purchasesOrchestrator.syncPurchases(listener)
    }

    /**
     * This method will send an Amazon purchase to the RevenueCat backend. This function should only be called if you
     * have set [purchasesAreCompletedBy] to [MY_APP][PurchasesAreCompletedBy.MY_APP] or when performing a client side
     * migration of your current users to RevenueCat.
     *
     * The receipt IDs are cached if successfully posted so they are not posted more than once.
     *
     * @param [productID] Product ID associated to the purchase.
     * @param [receiptID] ReceiptId that represents the Amazon purchase.
     * @param [amazonUserID] Amazon's userID. This parameter will be ignored when syncing a Google purchase.
     * @param [isoCurrencyCode] Product's currency code in ISO 4217 format.
     * @param [price] Product's price.
     */
    @Deprecated(
        "syncObserverModeAmazonPurchase is being deprecated in favor of syncAmazonPurchase.",
        ReplaceWith("syncAmazonPurchase(productID, receiptID, amazonUserID, isoCurrencyCode, price)"),
    )
    public fun syncObserverModeAmazonPurchase(
        productID: String,
        receiptID: String,
        amazonUserID: String,
        isoCurrencyCode: String?,
        price: Double?,
    ) {
        syncAmazonPurchase(
            productID = productID,
            receiptID = receiptID,
            amazonUserID = amazonUserID,
            isoCurrencyCode = isoCurrencyCode,
            price = price,
        )
    }

    /**
     * This method will send an Amazon purchase to the RevenueCat backend. This function should only be called if you
     * have set [purchasesAreCompletedBy] to [MY_APP][PurchasesAreCompletedBy.MY_APP] or when performing a client side
     * migration of your current users to RevenueCat.
     *
     * The receipt IDs are cached if successfully posted so they are not posted more than once.
     *
     * @param [productID] Product ID associated to the purchase.
     * @param [receiptID] ReceiptId that represents the Amazon purchase.
     * @param [amazonUserID] Amazon's userID. This parameter will be ignored when syncing a Google purchase.
     * @param [isoCurrencyCode] Product's currency code in ISO 4217 format.
     * @param [price] Product's price.
     */
    @Suppress("LongParameterList")
    @Deprecated(
        "Use syncAmazonPurchase with purchaseTime parameter instead.",
        ReplaceWith("syncAmazonPurchase(productID, receiptID, amazonUserID, isoCurrencyCode, price, purchaseTime)"),
    )
    public fun syncAmazonPurchase(
        productID: String,
        receiptID: String,
        amazonUserID: String,
        isoCurrencyCode: String?,
        price: Double?,
    ) {
        purchasesOrchestrator.syncAmazonPurchase(
            productID,
            receiptID,
            amazonUserID,
            isoCurrencyCode,
            price,
            null,
        )
    }

    /**
     * This method will send an Amazon purchase to the RevenueCat backend. This function should only be called if you
     * have set [purchasesAreCompletedBy] to [MY_APP][PurchasesAreCompletedBy.MY_APP] or when performing a client side
     * migration of your current users to RevenueCat.
     *
     * The receipt IDs are cached if successfully posted so they are not posted more than once.
     *
     * @param [productID] Product ID associated to the purchase.
     * @param [receiptID] ReceiptId that represents the Amazon purchase.
     * @param [amazonUserID] Amazon's userID. This parameter will be ignored when syncing a Google purchase.
     * @param [isoCurrencyCode] Product's currency code in ISO 4217 format.
     * @param [price] Product's price.
     * @param [purchaseTime] Time the product was purchased, in milliseconds since the epoch.
     * Can be obtained from the PurchaseResponse > Receipt > purchaseTime.
     */
    @Suppress("LongParameterList")
    public fun syncAmazonPurchase(
        productID: String,
        receiptID: String,
        amazonUserID: String,
        isoCurrencyCode: String?,
        price: Double?,
        purchaseTime: Long,
    ) {
        purchasesOrchestrator.syncAmazonPurchase(
            productID,
            receiptID,
            amazonUserID,
            isoCurrencyCode,
            price,
            purchaseTime,
        )
    }

    /**
     * Syncs subscriber attributes and then fetches the configured offerings for this user. This method is intended to
     * be called when using Targeting Rules with Custom Attributes. Any subscriber attributes should be set before
     * calling this method to ensure the returned offerings are applied with the latest subscriber attributes.
     *
     * This method is rate limited to 5 calls per minute. It will log a warning and return offerings cache when reached.
     *
     * Refer to [the guide](https://www.revenuecat.com/docs/tools/targeting) for more targeting information
     * For more offerings information, see [getOfferings]
     *
     * @param [listener] Called when subscriber attribute syncing is finished and offerings are available. Called
     * immediately if rate limit is reached.
     */
    public fun syncAttributesAndOfferingsIfNeeded(
        callback: SyncAttributesAndOfferingsCallback,
    ) {
        purchasesOrchestrator.syncAttributesAndOfferingsIfNeeded(callback)
    }

    /**
     * Fetch the configured offerings for this user. Offerings allows you to configure your in-app
     * products vis RevenueCat and greatly simplifies management. See
     * [the guide](https://docs.revenuecat.com/offerings) for more info.
     *
     * Offerings will be fetched and cached on instantiation so that, by the time they are needed,
     * your prices are loaded for your purchase flow. Time is money.
     *
     * @param [listener] Called when offerings are available. Called immediately if offerings are cached.
     */
    public fun getOfferings(
        listener: ReceiveOfferingsCallback,
    ) {
        purchasesOrchestrator.getOfferings(listener)
    }

    /**
     * Resolves the main package and ordered add-on packages for a hybrid purchase from one offerings snapshot.
     * The main package identifier is matched case-insensitively; add-on identifiers are matched exactly.
     * In-memory cached packages do not wait for paywall configuration. A cache miss uses normal offerings fetching.
     */
    @InternalRevenueCatAPI
    public fun getPackagesForPurchase(
        packageReference: PackagePurchaseReference,
        addOnPackageReferences: List<PackagePurchaseReference>,
        callback: GetPackagesForPurchaseCallback,
    ) {
        purchasesOrchestrator.getPackagesForPurchase(packageReference, addOnPackageReferences, callback)
    }

    @InternalRevenueCatAPI
    @JvmSynthetic
    @Throws(PurchasesException::class)
    public suspend fun awaitWorkflowPreview(
        workflowId: String,
        token: String,
        selection: Map<String, String>,
    ): PublishedWorkflow = purchasesOrchestrator.getWorkflowPreview(workflowId, token, selection)

    @InternalRevenueCatAPI
    @JvmSynthetic
    @Throws(PurchasesException::class)
    public suspend fun awaitGetWorkflow(
        workflowId: String,
    ): PublishedWorkflow = purchasesOrchestrator.getWorkflow(workflowId)

    @InternalRevenueCatAPI
    @JvmSynthetic
    @Throws(PurchasesException::class)
    public suspend fun awaitGetUiConfig(): UiConfig = purchasesOrchestrator.getUiConfig()

    /** Every workflow id in the synced config, including ones that claim no offering. For internal test apps. */
    @InternalRevenueCatAPI
    @JvmSynthetic
    public suspend fun awaitGetWorkflowIds(): List<String> = purchasesOrchestrator.workflowIds()

    /** Every checkpoint id in the synced config. For internal test apps. */
    @InternalRevenueCatAPI
    @JvmSynthetic
    public suspend fun awaitGetCheckpointIds(): List<String> = purchasesOrchestrator.checkpointIds()

    @InternalRevenueCatAPI
    @JvmSynthetic
    public suspend fun resolveWorkflow(offeringId: String): WorkflowResolution =
        purchasesOrchestrator.resolveWorkflow(offeringId)

    @InternalRevenueCatAPI
    @JvmSynthetic
    public suspend fun resolveWorkflowForPresentation(offering: Offering): WorkflowResolution =
        purchasesOrchestrator.resolveWorkflowForPresentation(offering)

    @InternalRevenueCatAPI
    @JvmSynthetic
    public suspend fun resolveBranches(
        step: WorkflowStep,
        customVariables: Map<String, RulesDimensionValue> = emptyMap(),
    ): Map<WorkflowActionID, WorkflowStepID> = resolveBranches(step, customVariables, entryCheckpointIdentifier = null)

    @InternalRevenueCatAPI
    @JvmSynthetic
    public suspend fun resolveBranches(
        step: WorkflowStep,
        customVariables: Map<String, RulesDimensionValue>,
        entryCheckpointIdentifier: String?,
    ): Map<WorkflowActionID, WorkflowStepID> =
        purchasesOrchestrator.resolveBranches(step, customVariables, entryCheckpointIdentifier)

    /** Routes one branch to the step its audiences pick, or to the branch's fallback. */
    @JvmSynthetic
    @InternalRevenueCatAPI
    public suspend fun resolveBranch(
        branch: WorkflowTriggerAction.Branch,
        customVariables: Map<String, RulesDimensionValue> = emptyMap(),
    ): WorkflowStepID = resolveBranch(branch, customVariables, entryCheckpointIdentifier = null)

    @InternalRevenueCatAPI
    @JvmSynthetic
    public suspend fun resolveBranch(
        branch: WorkflowTriggerAction.Branch,
        customVariables: Map<String, RulesDimensionValue>,
        entryCheckpointIdentifier: String?,
    ): WorkflowStepID = purchasesOrchestrator.resolveBranch(branch, customVariables, entryCheckpointIdentifier)

    @InternalRevenueCatAPI
    @JvmSynthetic
    public suspend fun awaitWorkflowBlobRef(workflowId: String): String? =
        purchasesOrchestrator.workflowBlobRef(workflowId)

    /**
     * Gets the StoreProduct(s) for the given list of product ids for all product types.
     * @param [productIds] List of productIds
     * @param [callback] Response callback
     */
    public fun getProducts(
        productIds: List<String>,
        callback: GetStoreProductsCallback,
    ) {
        getProducts(productIds, null, callback)
    }

    /**
     * Gets the StoreProduct(s) for the given list of product ids of type [type]
     * @param [productIds] List of productIds
     * @param [type] A product type to filter (no filtering applied if null)
     * @param [callback] Response callback
     */
    public fun getProducts(
        productIds: List<String>,
        type: ProductType? = null,
        callback: GetStoreProductsCallback,
    ) {
        purchasesOrchestrator.getProducts(productIds, type, callback)
    }

    /**
     * Initiate a purchase with the given [PurchaseParams].
     * Initialized with an [Activity] either a [Package], [StoreProduct], or [SubscriptionOption].
     *
     * If a [Package] or [StoreProduct] is used to build the [PurchaseParams], the [StoreProduct.defaultOption] will
     * be purchased.
     * [StoreProduct.defaultOption] is selected via the following logic:
     *   - Filters out offers with "rc-ignore-offer" and "rc-customer-center" tag
     *   - Uses [SubscriptionOption] with the longest free trial or cheapest first phase
     *   - Falls back to use base plan
     *
     *   @params [purchaseParams] The parameters configuring the purchase. See [PurchaseParams.Builder] for options.
     *   @params [callback] The PurchaseCallback that will be called when purchase completes.
     */
    public fun purchase(
        purchaseParams: PurchaseParams,
        callback: PurchaseCallback,
    ) {
        purchasesOrchestrator.purchase(purchaseParams, callback)
    }

    /**
     * Purchases a [StoreProduct]. If purchasing a subscription, it will choose the default [SubscriptionOption].
     *
     * The default [SubscriptionOption] logic:
     *   - Filters out offers with "rc-ignore-offer" and "rc-customer-center" tag
     *   - Uses [SubscriptionOption] WITH longest free trial or cheapest first phase
     *   - Falls back to use base plan
     *
     * @param [activity] Current activity
     * @param [storeProduct] The StoreProduct of the product you wish to purchase
     * @param [callback] The PurchaseCallback that will be called when purchase completes.
     */
    @Deprecated(
        "Use purchase() and PurchaseParams.Builder instead",
        ReplaceWith("purchase()"),
    )
    public fun purchaseProduct(
        activity: Activity,
        storeProduct: StoreProduct,
        callback: PurchaseCallback,
    ) {
        purchase(PurchaseParams.Builder(activity, storeProduct).build(), callback)
    }

    /**
     * Purchase a [Package]. If purchasing a subscription, it will choose the default [SubscriptionOption].
     *
     * The default [SubscriptionOption] logic:
     *   - Filters out offers with "rc-ignore-offer" and "rc-customer-center" tag
     *   - Uses [SubscriptionOption] WITH longest free trial or cheapest first phase
     *   - Falls back to use base plan
     *
     * @param [activity] Current activity
     * @param [packageToPurchase] The Package you wish to purchase
     * @param [listener] The listener that will be called when purchase completes.
     */
    @Deprecated(
        "Use purchase() and PurchaseParams.Builder instead",
        ReplaceWith("purchase()"),
    )
    public fun purchasePackage(
        activity: Activity,
        packageToPurchase: Package,
        listener: PurchaseCallback,
    ) {
        purchase(PurchaseParams.Builder(activity, packageToPurchase).build(), listener)
    }

    /**
     * Restores purchases made with the current Play Store account for the current user.
     * This method will post all active subscriptions and non consumed one time purchases associated with the current
     * Play Store account to RevenueCat and become associated with the current `appUserID`. If the receipt token is
     * being used by an existing user, the current `appUserID` will be aliased together with the
     * `appUserID` of the existing user. Going forward, either `appUserID` will be able to reference
     * the same user.
     *
     * Note: For Amazon, this method will also send expired subscriptions and consumed one time purchases to RevenueCat.
     *
     * You shouldn't use this method if you have your own account system. In that case
     * "restoration" is provided by your app passing the same `appUserId` used to purchase originally.
     * @param [callback] The listener that will be called when purchase restore completes.
     */
    public fun restorePurchases(
        callback: ReceiveCustomerInfoCallback,
    ) {
        purchasesOrchestrator.restorePurchases(callback)
    }

    /**
     * This function will change the current appUserID.
     * Typically this would be used after a log out to identify a new user without calling configure
     * @param newAppUserID The new appUserID that should be linked to the currently user
     * @param [callback] An optional listener to listen for successes or errors.
     */
    @JvmOverloads
    public fun logIn(
        newAppUserID: String,
        callback: LogInCallback? = null,
    ) {
        purchasesOrchestrator.logIn(newAppUserID, callback)
    }

    /**
     * Resets the Purchases client clearing the save appUserID. This will generate a random user
     * id and save it in the cache.
     * @param [callback] An optional listener to listen for successes or errors.
     */
    @JvmOverloads
    public fun logOut(callback: ReceiveCustomerInfoCallback? = null) {
        purchasesOrchestrator.logOut(callback)
    }

    /**
     * Call close when you are done with this instance of Purchases.
     * Do not call `Purchases.sharedInstance` after calling this method unless you intend to re-initialize.
     */
    public fun close() {
        notifyLifecycleClosed()
        purchasesOrchestrator.close()
        rewardVerificationPollLauncher.close()
        backingFieldSharedInstance = null
    }

    private fun notifyLifecycleClosed() {
        serviceDispatcher.close(this)
    }

    /**
     * Get latest available customer info.
     * @param callback A listener called when purchaser info is available and not stale.
     * Called immediately if purchaser info is cached. Purchaser info can be null if an error occurred.
     */
    public fun getCustomerInfo(
        callback: ReceiveCustomerInfoCallback,
    ) {
        purchasesOrchestrator.getCustomerInfo(CacheFetchPolicy.default(), true, callback)
    }

    /**
     * Get latest available customer info.
     * @param fetchPolicy Specifies cache behavior for customer info retrieval
     * @param callback A listener called when purchaser info is available and not stale.
     * Purchaser info can be null if an error occurred.
     */
    public fun getCustomerInfo(
        fetchPolicy: CacheFetchPolicy,
        callback: ReceiveCustomerInfoCallback,
    ) {
        purchasesOrchestrator.getCustomerInfo(fetchPolicy, true, callback)
    }

    /**
     * Fetches the virtual currencies for the current subscriber.
     *
     * @param callback A listener called when the virtual currencies are available.
     */
    public fun getVirtualCurrencies(
        callback: GetVirtualCurrenciesCallback,
    ) {
        purchasesOrchestrator.getVirtualCurrencies(callback = callback)
    }

    /**
     * Spends virtual currencies for the current subscriber. Requires the SDK to be configured with
     * [PurchasesConfiguration.Builder.iamEnabled]; otherwise the callback receives an
     * [PurchasesErrorCode.UnsupportedError].
     *
     * @param amounts How much of each currency to spend, keyed by currency code. Non-positive amounts are ignored;
     * if none are left, nothing is spent and the callback receives the current balances.
     * @param reference An optional app-specific reference for this transaction.
     * @param callback Called with the subscriber's balances after the spend.
     */
    @InternalRevenueCatAPI
    public fun spendVirtualCurrencies(
        amounts: Map<String, Int>,
        reference: String? = null,
        callback: GetVirtualCurrenciesCallback,
    ) {
        purchasesOrchestrator.spendVirtualCurrencies(amounts, reference, callback)
    }

    /**
     * Spends [amount] of the virtual currency [code]. See [spendVirtualCurrencies].
     */
    @InternalRevenueCatAPI
    public fun spendVirtualCurrency(
        code: String,
        amount: Int,
        reference: String? = null,
        callback: GetVirtualCurrenciesCallback,
    ) {
        spendVirtualCurrencies(mapOf(code to amount), reference, callback)
    }

    /**
     * Invalidates the cache for virtual currencies.
     *
     * This is useful for cases where a virtual currency's balance might have been updated
     * outside of the app, like if you decreased a user's balance from the user spending a virtual currency,
     * or if you increased the balance from your backend using the server APIs.
     *
     * For more info, see our [virtual currency docs](https://www.revenuecat.com/docs/offerings/virtual-currency)
     */
    public fun invalidateVirtualCurrenciesCache() {
        purchasesOrchestrator.invalidateVirtualCurrenciesCache()
    }

    /**
     * The currently cached [VirtualCurrencies] if one is available.
     * This is synchronous, and therefore useful for contexts where an app needs a [VirtualCurrencies]
     * right away without waiting for a callback. This value will remain null until virtual currencies
     * have been fetched at least once with [Purchases.getVirtualCurrencies] or an equivalent function.
     *
     * This allows initializing state to ensure that UI can be loaded from the very first frame.
     */
    public val cachedVirtualCurrencies: VirtualCurrencies?
        get() = purchasesOrchestrator.cachedVirtualCurrencies

    /**
     * Call this when you are finished using the [UpdatedCustomerInfoListener]. You should call this
     * to avoid memory leaks.
     */
    @Suppress("MemberVisibilityCanBePrivate")
    public fun removeUpdatedCustomerInfoListener() {
        purchasesOrchestrator.removeUpdatedCustomerInfoListener()
    }

    /**
     * Google Play only, no-op for Amazon.
     * Displays the specified in-app message types to the user as a snackbar if there are any available to be shown.
     * If [PurchasesConfiguration.showInAppMessagesAutomatically] is enabled, this will be done
     * automatically on each Activity's onStart.
     *
     * For more info: https://rev.cat/googleplayinappmessaging
     */
    @JvmOverloads
    public fun showInAppMessagesIfNeeded(
        activity: Activity,
        inAppMessageTypes: List<InAppMessageType> = listOf(InAppMessageType.BILLING_ISSUES),
    ) {
        purchasesOrchestrator.showInAppMessagesIfNeeded(activity, inAppMessageTypes)
    }

    /**
     * Opens the subscription management page for the current user.
     *
     * Uses [CustomerInfo.managementURL] if available, which covers non-Play purchases such as
     * Stripe or web purchases. Otherwise falls back to the store's default subscription management
     * URL for the configured store.
     *
     * The page is opened in a new task, so an application context is enough. Note that
     * [CustomerInfo] may be fetched from the network first, so the page can end up being requested
     * after your app is no longer in the foreground. In that case Android may silently drop the
     * launch, and [ManageSubscriptionsCallback.onSuccess] is still reported.
     *
     * @param context Context used to start the subscription management page. An application
     * context is sufficient.
     * @param callback Optional [ManageSubscriptionsCallback] called on success or error.
     */
    @JvmOverloads
    public fun showManageSubscriptions(
        context: Context,
        callback: ManageSubscriptionsCallback? = null,
    ) {
        purchasesOrchestrator.showManageSubscriptions(context, callback)
    }

    /**
     * Invalidates the cache for customer information.
     *
     * Most apps will not need to use this method; invalidating the cache can leave your app in an invalid state.
     * Refer to https://rev.cat/customer-info-cache for more information on
     * using the cache properly.
     *
     * This is useful for cases where purchaser information might have been updated outside of the
     * app, like if a promotional subscription is granted through the RevenueCat dashboard.
     */
    public fun invalidateCustomerInfoCache() {
        purchasesOrchestrator.invalidateCustomerInfoCache()
    }

    /**
     * Used by `RevenueCatUI` to keep track of [FeatureEvent]s.
     */
    @InternalRevenueCatAPI
    @JvmSynthetic
    public fun track(event: FeatureEvent) {
        purchasesOrchestrator.track(event)
    }

    /**
     * Tracks an impression for a custom paywall.
     *
     * Call this method when your custom (non-RevenueCat) paywall is displayed to a user.
     * This enables RevenueCat to track paywall impressions for analytics.
     *
     * @param params Parameters for the custom paywall impression event.
     */
    @OptIn(InternalRevenueCatAPI::class)
    @JvmOverloads
    public fun trackCustomPaywallImpression(params: CustomPaywallImpressionParams = CustomPaywallImpressionParams()) {
        val cachedOfferings = purchasesOrchestrator.cachedOfferings
        val resolvedOfferingId: String?
        val resolvedPresentedOfferingContext: PresentedOfferingContext?

        when {
            params.presentedOfferingContext != null -> {
                resolvedOfferingId = params.offeringId
                resolvedPresentedOfferingContext = params.presentedOfferingContext
            }
            params.offeringId != null -> {
                val resolvedOffering = cachedOfferings?.get(params.offeringId)
                resolvedOfferingId = params.offeringId
                resolvedPresentedOfferingContext = resolvedOffering
                    ?.availablePackages
                    ?.firstOrNull()
                    ?.presentedOfferingContext
            }
            else -> {
                val resolvedOffering = cachedOfferings?.current
                resolvedOfferingId = resolvedOffering?.identifier
                resolvedPresentedOfferingContext = resolvedOffering
                    ?.availablePackages
                    ?.firstOrNull()
                    ?.presentedOfferingContext
            }
        }

        purchasesOrchestrator.track(
            CustomPaywallEvent.Impression(
                data = CustomPaywallEvent.Impression.Data(
                    paywallId = params.paywallId,
                    offeringId = resolvedOfferingId,
                    presentedOfferingContext = resolvedPresentedOfferingContext,
                ),
            ),
        )
    }

    // Kept internal since it's not meant for public usage.
    internal fun getCustomerCenterConfigData(
        callback: GetCustomerCenterConfigCallback,
    ) {
        purchasesOrchestrator.getCustomerCenterConfig(callback)
    }

    /**
     * Creates a support ticket for the current user.
     * @param email The user's email address for the support ticket.
     * @param description The description of the support request.
     * @param onSuccess Called when the support ticket is created successfully with a Boolean indicating if it was sent.
     * @param onError Called when there's an error creating the support ticket.
     */
    @InternalRevenueCatAPI
    public fun createSupportTicket(
        email: String,
        description: String,
        onSuccess: (Boolean) -> Unit,
        onError: (PurchasesError) -> Unit,
    ) {
        purchasesOrchestrator.createSupportTicket(email, description, onSuccess, onError)
    }

    /**
     * Generates a reward verification token for a loaded rewarded ad.
     *
     * Call after the ad has loaded. Forward [RewardVerificationToken.customData] and
     * [RewardVerificationToken.appUserID] to your ad network's server-side verification options, then keep
     * [RewardVerificationToken.clientTransactionId] for use with [pollRewardVerification] when the reward
     * callback fires.
     *
     * @param impressionId The ad network's impression identifier for the loaded ad.
     */
    public fun generateRewardVerificationToken(impressionId: String): RewardVerificationToken {
        val clientTransactionId = UUID.randomUUID().toString()
        val appConfig = purchasesOrchestrator.appConfig
        // Keys inserted in sorted order so the serialized customData is deterministic and matches the
        // other SDKs byte-for-byte. The backend parses by key, so order is not semantically significant.
        val customData = JSONObject()
            .put("api_key", purchasesOrchestrator.currentConfiguration.apiKey)
            .put("client_transaction_id", clientTransactionId)
            .put("impression_id", impressionId)
            .put("is_debug", appConfig.isDebugBuild)
            .put("is_sandbox", appConfig.isSimulatedStore)
            .toString()
        return RewardVerificationToken(
            customData = customData,
            clientTransactionId = clientTransactionId,
            appUserID = purchasesOrchestrator.appUserID,
        )
    }

    /**
     * Polls the backend until reward verification completes or the attempt budget is exhausted.
     *
     * [generateRewardVerificationToken]. Reflects any verified reward locally before returning. The
     * [callback] is invoked on the main thread.
     *
     * Pass [trackingMetadata] to track reward-verification events (see [adTracker]) for the ad it belongs
     * to; omit it to poll without tracking.
     *
     * For coroutines, use the `awaitPollRewardVerification` suspend extension instead.
     */
    @JvmOverloads
    public fun pollRewardVerification(
        clientTransactionId: String,
        callback: PollRewardVerificationCallback,
        trackingMetadata: RewardedAdTrackingMetadata? = null,
    ) {
        rewardVerificationPollLauncher.launch(
            poll = { awaitPollRewardVerification(clientTransactionId, trackingMetadata) },
            onCompleted = { callback.onCompleted(it) },
        )
    }

    /**
     * [pollRewardVerification] overload that stamps the capture method that initiated the poll. Used by
     * purchases-hybrid-common on behalf of the official RevenueCat hybrid AdMob adapters.
     */
    @InternalRevenueCatAPI
    public fun pollRewardVerification(
        clientTransactionId: String,
        callback: PollRewardVerificationCallback,
        trackingMetadata: RewardedAdTrackingMetadata?,
        captureMethod: AdCaptureMethod,
    ) {
        rewardVerificationPollLauncher.launch(
            poll = { awaitPollRewardVerification(clientTransactionId, trackingMetadata, captureMethod) },
            onCompleted = { callback.onCompleted(it) },
        )
    }

    @OptIn(InternalRevenueCatAPI::class)
    internal suspend fun pollRewardVerification(
        clientTransactionId: String,
        trackingMetadata: RewardedAdTrackingMetadata?,
        captureMethod: AdCaptureMethod,
        poll: suspend (clientTransactionId: String, appUserID: String) -> Outcome,
    ): RewardVerificationResult {
        if (trackingMetadata != null) {
            adTracker.trackAdRewardEarnedUnverified(
                data = AdRewardEarnedUnverifiedData(
                    networkName = trackingMetadata.networkName,
                    mediatorName = trackingMetadata.mediatorName,
                    adFormat = trackingMetadata.adFormat,
                    placement = trackingMetadata.placement,
                    adUnitId = trackingMetadata.adUnitId,
                    impressionId = trackingMetadata.impressionId,
                    rewardVerificationEnabled = true,
                ),
                captureMethod = captureMethod,
            )
        }

        // Captured once so the poll requests and the cached CustomerInfo always refer to the same user,
        // even if logIn lands mid-poll.
        val appUserID = this.appUserID
        val outcome = try {
            poll(clientTransactionId, appUserID)
        } catch (e: CancellationException) {
            if (trackingMetadata != null) {
                trackRewardOutcome(trackingMetadata, Outcome.Failed.Cancelled, captureMethod)
            }
            throw e
        }
        if (trackingMetadata != null) {
            trackRewardOutcome(trackingMetadata, outcome, captureMethod)
        }

        val result = outcome.toResult()
        val rewards = result.verifiedReward?.let { listOf(it) + result.moreRewards } ?: return result

        if (rewards.any { it is VerifiedReward.VirtualCurrency }) {
            purchasesOrchestrator.invalidateVirtualCurrenciesCache()
        }
        if (rewards.any { it is VerifiedReward.Entitlement }) {
            (outcome as? Outcome.Verified)?.customerInfo?.let { purchasesOrchestrator.cacheCustomerInfo(it, appUserID) }
        }
        return result
    }

    @OptIn(InternalRevenueCatAPI::class)
    private fun trackRewardOutcome(
        trackingMetadata: RewardedAdTrackingMetadata,
        outcome: Outcome,
        captureMethod: AdCaptureMethod,
    ) {
        when (outcome) {
            is Outcome.Verified -> {
                adTracker.trackAdRewardVerified(
                    data = AdRewardVerifiedData(
                        networkName = trackingMetadata.networkName,
                        mediatorName = trackingMetadata.mediatorName,
                        adFormat = trackingMetadata.adFormat,
                        placement = trackingMetadata.placement,
                        adUnitId = trackingMetadata.adUnitId,
                        impressionId = trackingMetadata.impressionId,
                    ),
                    captureMethod = captureMethod,
                )
                // A grant is never reported as NoReward: that value means "verified, nothing configured",
                // and the absence of a granted event already conveys that.
                (listOf(outcome.reward) + outcome.moreRewards)
                    .filterNot { it is VerifiedReward.NoReward }
                    .forEach { reward ->
                        adTracker.trackAdRewardGranted(
                            data = AdRewardGrantedData(
                                networkName = trackingMetadata.networkName,
                                mediatorName = trackingMetadata.mediatorName,
                                adFormat = trackingMetadata.adFormat,
                                placement = trackingMetadata.placement,
                                adUnitId = trackingMetadata.adUnitId,
                                impressionId = trackingMetadata.impressionId,
                                reward = reward.toCoreVerifiedReward(),
                            ),
                            captureMethod = captureMethod,
                        )
                    }
            }
            is Outcome.Failed -> {
                adTracker.trackAdRewardFailedToVerify(
                    data = AdRewardFailedToVerifyData(
                        networkName = trackingMetadata.networkName,
                        mediatorName = trackingMetadata.mediatorName,
                        adFormat = trackingMetadata.adFormat,
                        placement = trackingMetadata.placement,
                        adUnitId = trackingMetadata.adUnitId,
                        impressionId = trackingMetadata.impressionId,
                        failureReason = outcome.trackingFailureReason,
                    ),
                    captureMethod = captureMethod,
                )
            }
        }
    }

    @OptIn(InternalRevenueCatAPI::class)
    private fun VerifiedReward.toCoreVerifiedReward(): CoreVerifiedReward {
        return when (this) {
            is VerifiedReward.VirtualCurrency -> CoreVerifiedReward.VirtualCurrency(code = code, amount = amount)
            is VerifiedReward.Entitlement ->
                CoreVerifiedReward.Entitlement(identifier = identifier, expiresAt = expiresAt)
            VerifiedReward.NoReward -> CoreVerifiedReward.NoReward
            else -> CoreVerifiedReward.UnsupportedReward
        }
    }

    @OptIn(InternalRevenueCatAPI::class)
    internal fun getRewardVerificationResult(
        appUserID: String,
        clientTransactionId: String,
        adUnitId: String?,
        callback: GetRewardVerificationResultCallback,
    ) {
        purchasesOrchestrator.getRewardVerificationResult(
            appUserID = appUserID,
            clientTransactionId = clientTransactionId,
            adUnitId = adUnitId,
            callback = callback,
        )
    }

    // region Subscriber Attributes

    /**
     * The subscriber attributes for the current user, sorted by key.
     *
     * Typically this only includes attributes that were set on this device. If the current user was authenticated
     * through IAM, it includes all readable attributes on the user's customer profile, as of the last time
     * [CustomerInfo] was fetched. Deleted attributes are not included.
     */
    @InternalRevenueCatAPI
    public val attributesForCurrentUser: List<CustomerAttribute>
        get() = purchasesOrchestrator.attributesForCurrentUser

    // region Special Attributes

    /**
     * Subscriber attributes are useful for storing additional, structured information on a user.
     * Since attributes are writable using a public key they should not be used for
     * managing secure or sensitive information such as subscription status, coins, etc.
     *
     * Key names starting with "$" are reserved names used by RevenueCat. For a full list of key
     * restrictions refer to our guide: https://docs.revenuecat.com/docs/subscriber-attributes
     *
     * @param attributes Map of attributes by key. Set the value as null to delete an attribute.
     */
    public fun setAttributes(attributes: Map<String, String?>) {
        purchasesOrchestrator.setAttributes(attributes)
    }

    /**
     * Subscriber attribute associated with the Email address for the user
     *
     * @param email Null or empty will delete the subscriber attribute.
     */
    public fun setEmail(email: String?) {
        purchasesOrchestrator.setEmail(email)
    }

    /**
     * Subscriber attribute associated with the phone number for the user
     *
     * @param phoneNumber Null or empty will delete the subscriber attribute.
     */
    public fun setPhoneNumber(phoneNumber: String?) {
        purchasesOrchestrator.setPhoneNumber(phoneNumber)
    }

    /**
     * Subscriber attribute associated with the display name for the user
     *
     * @param displayName Null or empty will delete the subscriber attribute.
     */
    public fun setDisplayName(displayName: String?) {
        purchasesOrchestrator.setDisplayName(displayName)
    }

    /**
     * Subscriber attribute associated with the push token for the user
     *
     * @param fcmToken Null or empty will delete the subscriber attribute.
     */
    public fun setPushToken(fcmToken: String?) {
        purchasesOrchestrator.setPushToken(fcmToken)
    }

    // endregion
    // region Integration IDs

    /**
     * Subscriber attribute associated with the Mixpanel Distinct ID for the user
     *
     * @param mixpanelDistinctID null or an empty string will delete the subscriber attribute.
     */
    public fun setMixpanelDistinctID(mixpanelDistinctID: String?) {
        purchasesOrchestrator.setMixpanelDistinctID(mixpanelDistinctID)
    }

    /**
     * Subscriber attribute associated with the OneSignal Player Id for the user
     * Required for the RevenueCat OneSignal integration. Deprecated for OneSignal versions above v9.0.
     *
     * @param onesignalID null or an empty string will delete the subscriber attribute
     */
    public fun setOnesignalID(onesignalID: String?) {
        purchasesOrchestrator.setOnesignalID(onesignalID)
    }

    /**
     * Subscriber attribute associated with the OneSignal User ID for the user
     * Required for the RevenueCat OneSignal integration with versions v11.0 and above.
     *
     * @param onesignalUserID null or an empty string will delete the subscriber attribute
     */
    public fun setOnesignalUserID(onesignalUserID: String?) {
        purchasesOrchestrator.setOnesignalUserID(onesignalUserID)
    }

    /**
     * Subscriber attribute associated with the Airship Channel ID
     * Required for the RevenueCat Airship integration
     *
     * @param airshipChannelID null or an empty string will delete the subscriber attribute
     */
    public fun setAirshipChannelID(airshipChannelID: String?) {
        purchasesOrchestrator.setAirshipChannelID(airshipChannelID)
    }

    /**
     * Subscriber attribute associated with the Firebase App Instance ID for the user
     * Required for the RevenueCat Firebase integration
     *
     * @param firebaseAppInstanceID null or an empty string will delete the subscriber attribute.
     */
    public fun setFirebaseAppInstanceID(firebaseAppInstanceID: String?) {
        purchasesOrchestrator.setFirebaseAppInstanceID(firebaseAppInstanceID)
    }

    /**
     * Subscriber attribute associated with the Tenjin Analytics installation ID for the user
     * Required for the RevenueCat Tenjin integration
     *
     * @param tenjinAnalyticsInstallationID null or an empty string will delete the subscriber attribute.
     */
    public fun setTenjinAnalyticsInstallationID(tenjinAnalyticsInstallationID: String?) {
        purchasesOrchestrator.setTenjinAnalyticsInstallationID(tenjinAnalyticsInstallationID)
    }

    /**
     * Subscriber attribute associated with the PostHog User ID for the user
     * Required for the RevenueCat PostHog integration
     *
     * @param postHogUserId null or an empty string will delete the subscriber attribute
     */
    public fun setPostHogUserId(postHogUserId: String?) {
        purchasesOrchestrator.setPostHogUserId(postHogUserId)
    }

    // endregion
    // region Attribution IDs

    /**
     * Automatically collect subscriber attributes associated with the device identifiers
     * $gpsAdId, $androidId, $ip
     *
     * @warning In accordance with [Google Play's data safety guidelines] (https://rev.cat/google-plays-data-safety),
     * you should not be calling this function if your app targets children.
     *
     * @warning You must declare the [AD_ID Permission](https://rev.cat/google-advertising-id) when your app targets
     * Android 13 or above. Apps that don't declare the permission will get a string of zeros.
     */
    public fun collectDeviceIdentifiers() {
        purchasesOrchestrator.collectDeviceIdentifiers()
    }

    /**
     * Subscriber attribute associated with the Adjust Id for the user
     * Required for the RevenueCat Adjust integration
     *
     * @param adjustID null or an empty string will delete the subscriber attribute
     */
    public fun setAdjustID(adjustID: String?) {
        purchasesOrchestrator.setAdjustID(adjustID)
    }

    /**
     * Subscriber attribute associated with the AppsFlyer Id for the user
     * Required for the RevenueCat AppsFlyer integration
     *
     * @param appsflyerID null or an empty string will delete the subscriber attribute
     */
    public fun setAppsflyerID(appsflyerID: String?) {
        purchasesOrchestrator.setAppsflyerID(appsflyerID)
    }

    /**
     * Subscriber attribute associated with the Facebook SDK Anonymous Id for the user
     * Recommended for the RevenueCat Facebook integration
     *
     * @param fbAnonymousID null or an empty string will delete the subscriber attribute
     */
    public fun setFBAnonymousID(fbAnonymousID: String?) {
        purchasesOrchestrator.setFBAnonymousID(fbAnonymousID)
    }

    /**
     * Subscriber attribute associated with the mParticle Id for the user
     * Recommended for the RevenueCat mParticle integration
     *
     * @param mparticleID null or an empty string will delete the subscriber attribute
     */
    public fun setMparticleID(mparticleID: String?) {
        purchasesOrchestrator.setMparticleID(mparticleID)
    }

    /**
     * Subscriber attribute associated with the CleverTap ID for the user
     * Required for the RevenueCat CleverTap integration
     *
     * @param cleverTapID null or an empty string will delete the subscriber attribute.
     */
    public fun setCleverTapID(cleverTapID: String?) {
        purchasesOrchestrator.setCleverTapID(cleverTapID)
    }

    /**
     * Subscriber attribute associated with the Kochava Device ID for the user
     * Recommended for the RevenueCat Kochava integration
     *
     * @param kochavaDeviceID null or an empty string will delete the subscriber attribute.
     */
    public fun setKochavaDeviceID(kochavaDeviceID: String?) {
        purchasesOrchestrator.setKochavaDeviceID(kochavaDeviceID)
    }

    /**
     * Subscriber attribute associated with the Airbridge Device ID for the user
     * Recommended for the RevenueCat Airbridge integration
     *
     * @param airbridgeDeviceID null or an empty string will delete the subscriber attribute.
     */
    public fun setAirbridgeDeviceID(airbridgeDeviceID: String?) {
        purchasesOrchestrator.setAirbridgeDeviceID(airbridgeDeviceID)
    }

    /**
     * Subscriber attribute associated with the Solar Engine Distinct ID for the user
     * Recommended for the RevenueCat Solar Engine integration
     *
     * @param solarEngineDistinctId null or an empty string will delete the subscriber attribute.
     */
    public fun setSolarEngineDistinctId(solarEngineDistinctId: String?) {
        purchasesOrchestrator.setSolarEngineDistinctId(solarEngineDistinctId)
    }

    /**
     * Subscriber attribute associated with the Solar Engine Account ID for the user
     * Recommended for the RevenueCat Solar Engine integration
     *
     * @param solarEngineAccountId null or an empty string will delete the subscriber attribute.
     */
    public fun setSolarEngineAccountId(solarEngineAccountId: String?) {
        purchasesOrchestrator.setSolarEngineAccountId(solarEngineAccountId)
    }

    /**
     * Subscriber attribute associated with the Solar Engine Visitor ID for the user
     * Recommended for the RevenueCat Solar Engine integration
     *
     * @param solarEngineVisitorId null or an empty string will delete the subscriber attribute.
     */
    public fun setSolarEngineVisitorId(solarEngineVisitorId: String?) {
        purchasesOrchestrator.setSolarEngineVisitorId(solarEngineVisitorId)
    }

    /**
     * Subscriber attribute associated with the Singular Device ID (SDID) for the user
     * Required for the RevenueCat Singular integration when using Singular's Event Endpoint V2
     *
     * @param singularDeviceID null or an empty string will delete the subscriber attribute.
     */
    public fun setSingularDeviceID(singularDeviceID: String?) {
        purchasesOrchestrator.setSingularDeviceID(singularDeviceID)
    }

    /**
     * Sets attribution data from AppsFlyer's conversion data.
     *
     * Pass the map received from AppsFlyer's `onConversionDataSuccess` callback directly to this method.
     * The SDK will extract relevant attribution information and set the appropriate subscriber attributes. Note that
     * this method will never unset any attributes, even if passed `null`. To unset attributes, call the setter method
     * for the individual attribute that should be unset with a `null` value.
     *
     * The following RevenueCat attributes will be set based on the AppsFlyer data:
     * - `$mediaSource`: From `media_source`, or "Organic" if `af_status` is "Organic"
     * - `$campaign`: From `campaign`
     * - `$adGroup`: From `adgroup`, with fallback to `adset`
     * - `$ad`: From `af_ad`, with fallback to `ad_id`
     * - `$keyword`: From `af_keywords`, with fallback to `keyword`
     * - `$creative`: From `creative`, with fallback to `af_creative`
     *
     * @param data The conversion data map from AppsFlyer's `onConversionDataSuccess` callback.
     */
    public fun setAppsFlyerConversionData(data: Map<*, *>?) {
        purchasesOrchestrator.setAppsFlyerConversionData(data)
    }

    /**
     * Sets attribution data from Appstack's attribution params, then syncs attributes and fetches
     * fresh offerings so that Appstack-based targeting is applied before the callback returns.
     *
     * Note: Offerings retrieval is rate limited to 5 calls per minute. If the rate limit is reached,
     * cached offerings will be returned instead.
     *
     * Pass the map received from `AppstackAttributionSdk.getAttributionParams()` directly to this method.
     * The SDK will extract relevant attribution information and set the appropriate attributes.
     * Note that this method will never unset any attributes. To unset an attribute, call the individual
     * setter with a `null` value.
     *
     * @param data The attribution params map from `AppstackAttributionSdk.getAttributionParams()`.
     * @param callback Called with fresh [Offerings] (targeted with Appstack data) or a [PurchasesError].
     */
    public fun setAppstackAttributionParams(
        data: Map<String, String>,
        callback: SyncAttributesAndOfferingsCallback,
    ) {
        purchasesOrchestrator.setAppstackAttributionParams(data, callback)
    }

    // endregion
    // region Campaign parameters

    /**
     * Subscriber attribute associated with the install media source for the user
     *
     * @param mediaSource null or an empty string will delete the subscriber attribute.
     */
    public fun setMediaSource(mediaSource: String?) {
        purchasesOrchestrator.setMediaSource(mediaSource)
    }

    /**
     * Subscriber attribute associated with the install campaign for the user
     *
     * @param campaign null or an empty string will delete the subscriber attribute.
     */
    public fun setCampaign(campaign: String?) {
        purchasesOrchestrator.setCampaign(campaign)
    }

    /**
     * Subscriber attribute associated with the install ad group for the user
     *
     * @param adGroup null or an empty string will delete the subscriber attribute.
     */
    public fun setAdGroup(adGroup: String?) {
        purchasesOrchestrator.setAdGroup(adGroup)
    }

    /**
     * Subscriber attribute associated with the install ad for the user
     *
     * @param ad null or an empty string will delete the subscriber attribute.
     */
    public fun setAd(ad: String?) {
        purchasesOrchestrator.setAd(ad)
    }

    /**
     * Subscriber attribute associated with the install keyword for the user
     *
     * @param keyword null or an empty string will delete the subscriber attribute.
     */
    public fun setKeyword(keyword: String?) {
        purchasesOrchestrator.setKeyword(keyword)
    }

    /**
     * Subscriber attribute associated with the install ad creative for the user
     *
     * @param creative null or an empty string will delete the subscriber attribute.
     */
    public fun setCreative(creative: String?) {
        purchasesOrchestrator.setCreative(creative)
    }

    //endregion
    //endregion
    //endregion

    // region Paywall fonts

    @InternalRevenueCatAPI
    public fun getCachedFontFamilyOrStartDownload(
        fontInfo: UiConfig.AppConfig.FontsConfig.FontInfo.Name,
    ): DownloadedFontFamily? {
        return purchasesOrchestrator.getCachedFontFamilyOrStartDownload(fontInfo)
    }

    // endregion Paywall Fonts

    // region Deprecated

    /**
     * If it should allow sharing Play Store accounts. False by
     * default. If true treats all purchases as restores, aliasing together appUserIDs that share a
     * Play Store account.
     */
    @Deprecated(
        "Replaced with configuration in the RevenueCat dashboard",
        ReplaceWith("configure through the RevenueCat dashboard"),
    )
    public var allowSharingPlayStoreAccount: Boolean
        @Synchronized get() = purchasesOrchestrator.allowSharingPlayStoreAccount

        @Synchronized set(value) {
            purchasesOrchestrator.allowSharingPlayStoreAccount = value
        }

    /**
     * The preferred UI locale override for RevenueCat UI components.
     * This affects both API requests and UI rendering.
     *
     * @return The preferred UI locale override, or null if using system default
     */
    public val preferredUILocaleOverride: String?
        @Synchronized get() = purchasesOrchestrator.preferredUILocaleOverride

    /**
     * Override the preferred UI locale for RevenueCat UI components at runtime.
     * This affects both API requests and UI rendering.
     *
     * If the locale changes, this will automatically clear the offerings cache and trigger
     * a background refetch to get paywall templates with the correct localizations.
     *
     * @param localeString The locale string (e.g., "es-ES", "en-US") or null to use system default
     */
    public fun overridePreferredUILocale(localeString: String?): Boolean {
        return purchasesOrchestrator.overridePreferredUILocale(localeString)
    }

    /**
     * Gets the StoreProduct for the given list of subscription products.
     * @param [productIds] List of productIds
     * @param [callback] Response callback
     */
    @Deprecated(
        "Replaced with getProducts() which returns both subscriptions and non-subscriptions",
        ReplaceWith("getProducts()"),
    )
    public fun getSubscriptionSkus(
        productIds: List<String>,
        callback: GetStoreProductsCallback,
    ) {
        purchasesOrchestrator.getProductsOfTypes(productIds.toSet(), setOf(ProductType.SUBS), callback)
    }

    /**
     * Gets the StoreProduct for the given list of non-subscription products.
     * @param [productIds] List of productIds
     * @param [callback] Response callback
     */
    @Deprecated(
        "Replaced with getProducts() which returns both subscriptions and non-subscriptions",
        ReplaceWith("getProducts()"),
    )
    public fun getNonSubscriptionSkus(
        productIds: List<String>,
        callback: GetStoreProductsCallback,
    ) {
        purchasesOrchestrator.getProductsOfTypes(productIds.toSet(), setOf(ProductType.INAPP), callback)
    }

    /**
     * Note: This method only works for the Amazon Appstore. There is no Google equivalent at this time.
     * Calling from a Google-configured app will always return AmazonLWAConsentStatus.UNAVAILABLE.
     *
     * Get the Login with Amazon consent status for the current user. Used to implement one-click
     * account creation using Quick Subscribe.
     *
     * For more information, check the documentation:
     * https://developer.amazon.com/docs/in-app-purchasing/iap-quicksubscribe.html
     *
     * @param [callback] Response callback
     */
    public fun getAmazonLWAConsentStatus(callback: GetAmazonLWAConsentStatusCallback) {
        purchasesOrchestrator.getAmazonLWAConsentStatus(callback)
    }
    // endregion

    /**
     * Redeem a web purchase using a [WebPurchaseRedemption] object obtained
     * through [Intent.asWebPurchaseRedemption] or [Purchases.parseAsWebPurchaseRedemption].
     */
    public fun redeemWebPurchase(webPurchaseRedemption: WebPurchaseRedemption, listener: RedeemWebPurchaseListener) {
        purchasesOrchestrator.redeemWebPurchase(webPurchaseRedemption, listener)
    }

    // region Static
    public companion object {
        @VisibleForTesting(otherwise = VisibleForTesting.PRIVATE)
        internal var serviceDispatcher: PurchasesServiceDispatcher = PurchasesServices.default()

        /**
         * Given an intent, parses the associated link if any and returns a [WebPurchaseRedemption], which can
         * be used to redeem a web purchase using [Purchases.redeemWebPurchase]
         * @return A parsed version of the link or null if it's not a valid RevenueCat web purchase redemption link.
         */
        @JvmStatic
        public fun parseAsWebPurchaseRedemption(intent: Intent): WebPurchaseRedemption? {
            val intentData = intent.data ?: return null
            return DeepLinkParser.parseWebPurchaseRedemption(intentData)
        }

        /**
         * Given a url string, parses the link and returns a [WebPurchaseRedemption], which can
         * be used to redeem a web purchase using [Purchases.redeemWebPurchase]
         * @return A parsed version of the link or null if it's not a valid RevenueCat web purchase redemption link.
         */
        @JvmStatic
        public fun parseAsWebPurchaseRedemption(string: String): WebPurchaseRedemption? {
            try {
                val uri = Uri.parse(string)
                return DeepLinkParser.parseWebPurchaseRedemption(uri)
            } catch (@Suppress("TooGenericExceptionCaught") e: Throwable) {
                errorLog(e) { "Error parsing URL: $string" }
                return null
            }
        }

        /**
         * DO NOT MODIFY. This is used internally by the Hybrid SDKs to indicate which platform is
         * being used
         */
        @JvmStatic
        public var platformInfo: PlatformInfo
            get() = PurchasesOrchestrator.platformInfo
            set(value) { PurchasesOrchestrator.platformInfo = value }

        /**
         * Enable debug logging. Useful for debugging issues with the lovely team @RevenueCat
         */
        @JvmStatic
        @Deprecated(message = "Use logLevel instead")
        public var debugLogsEnabled: Boolean
            get() = PurchasesOrchestrator.debugLogsEnabled
            set(value) {
                PurchasesOrchestrator.debugLogsEnabled = value
            }

        /**
         * Configure log level. Useful for debugging issues with the lovely team @RevenueCat
         * By default, LogLevel.DEBUG in debug builds, and LogLevel.INFO in release builds.
         */
        @JvmStatic
        public var logLevel: LogLevel
            get() = PurchasesOrchestrator.logLevel
            set(value) {
                PurchasesOrchestrator.logLevel = value
            }

        /**
         * Set a custom log handler for redirecting logs to your own logging system.
         * Defaults to [android.util.Log].
         *
         * By default, this sends info, warning, and error messages.
         * If you wish to receive Debug level messages, see [debugLogsEnabled].
         */
        @JvmStatic
        public var logHandler: LogHandler
            @Synchronized get() = PurchasesOrchestrator.logHandler

            @Synchronized set(value) {
                PurchasesOrchestrator.logHandler = value
            }

        @JvmSynthetic
        internal var backingFieldSharedInstance: Purchases? = null

        /**
         * Singleton instance of Purchases. [configure] will set this
         * @return A previously set singleton Purchases instance
         * @throws UninitializedPropertyAccessException if the shared instance has not been configured.
         */
        @JvmStatic
        public var sharedInstance: Purchases
            get() =
                backingFieldSharedInstance
                    ?: throw UninitializedPropertyAccessException(ConfigureStrings.NO_SINGLETON_INSTANCE)

            @VisibleForTesting(otherwise = VisibleForTesting.NONE)
            internal set(value) {
                backingFieldSharedInstance?.close()
                backingFieldSharedInstance = value
            }

        /**
         * Current version of the Purchases SDK
         */
        @JvmStatic
        public val frameworkVersion: String = PurchasesOrchestrator.frameworkVersion

        /**
         * Set this property to your proxy URL before configuring Purchases *only*
         * if you've received a proxy key value from your RevenueCat contact.
         */
        @JvmStatic
        public var proxyURL: URL?
            get() = PurchasesOrchestrator.proxyURL
            set(value) { PurchasesOrchestrator.proxyURL = value }

        /**
         * API hosts to treat as failing, so API source failover can be tested by hand from a test app.
         * Set it before calling [configure] to arm the hook (an instance with empty sets arms it without failing
         * anything); later assignments take effect on the next request. Leaving it null at configure time
         * leaves the instance without the hook. Never set this in production.
         */
        @InternalRevenueCatAPI
        @JvmStatic
        public var internalSimulatedHostFailures: SimulatedHostFailures?
            get() = PurchasesOrchestrator.internalSimulatedHostFailures
            set(value) { PurchasesOrchestrator.internalSimulatedHostFailures = value }

        /**
         * True if [configure] has been called and [Purchases.sharedInstance] is set
         */
        @JvmStatic
        public val isConfigured: Boolean
            get() = this.backingFieldSharedInstance != null

        /**
         * The shared instance, or null if [configure] hasn't been called. Unlike checking [isConfigured] and then
         * reading [sharedInstance], it can't throw if the instance is cleared in between.
         */
        @InternalRevenueCatAPI
        @JvmStatic
        public val sharedInstanceOrNull: Purchases?
            get() = this.backingFieldSharedInstance

        /**
         * Configures an instance of the Purchases SDK with a specified API key. The instance will
         * be set as a singleton. You should access the singleton instance using [Purchases.sharedInstance]
         * @param configuration: the [PurchasesConfiguration] object you wish to use to configure [Purchases].
         * @return An instantiated `[Purchases] object that has been set as a singleton.
         */
        @OptIn(InternalRevenueCatAPI::class)
        @JvmStatic
        public fun configure(
            configuration: PurchasesConfiguration,
        ): Purchases {
            if (isConfigured) {
                if (backingFieldSharedInstance?.purchasesOrchestrator?.currentConfiguration == configuration) {
                    infoLog { ConfigureStrings.INSTANCE_ALREADY_EXISTS_WITH_SAME_CONFIG }
                    return sharedInstance
                } else {
                    infoLog { ConfigureStrings.INSTANCE_ALREADY_EXISTS }
                }
            }
            return PurchasesFactory(
                isDebugBuild = DefaultIsDebugBuildProvider(configuration.context),
            ).createPurchases(
                configuration,
                platformInfo,
                proxyURL,
                forceServerErrorStrategy = internalSimulatedHostFailures?.let {
                    SimulatedHostFailures.strategy { internalSimulatedHostFailures }
                },
            ).also {
                @SuppressLint("RestrictedApi")
                sharedInstance = it
                serviceDispatcher.initialize(it)
            }
        }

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
        @JvmStatic
        @JvmOverloads
        public fun canMakePayments(
            context: Context,
            features: List<BillingFeature> = listOf(),
            callback: Callback<Boolean>,
        ) {
            val currentStore = sharedInstance.purchasesOrchestrator.appConfig.store
            if (currentStore != Store.PLAY_STORE) {
                log(LogIntent.RC_ERROR) { BillingStrings.CANNOT_CALL_CAN_MAKE_PAYMENTS }
                callback.onReceived(true)
                return
            }
            PurchasesOrchestrator.canMakePayments(context, features, callback)
        }
    }

    // endregion
}
