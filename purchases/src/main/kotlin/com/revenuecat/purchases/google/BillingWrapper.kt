//  Purchases
//
//  Copyright © 2019 RevenueCat, Inc. All rights reserved.
//

package com.revenuecat.purchases.google

import android.app.Activity
import android.content.Context
import android.os.Handler
import android.os.HandlerThread
import android.os.SystemClock
import androidx.annotation.UiThread
import androidx.annotation.VisibleForTesting
import com.android.billingclient.api.BillingClient
import com.android.billingclient.api.BillingClientStateListener
import com.android.billingclient.api.BillingFlowParams
import com.android.billingclient.api.BillingFlowParams.ProductDetailsParams
import com.android.billingclient.api.BillingResult
import com.android.billingclient.api.GetBillingConfigParams
import com.android.billingclient.api.InAppMessageParams
import com.android.billingclient.api.InAppMessageResult
import com.android.billingclient.api.PendingPurchasesParams
import com.android.billingclient.api.Purchase
import com.android.billingclient.api.PurchasesUpdatedListener
import com.revenuecat.purchases.ExperimentalPreviewRevenueCatPurchasesAPI
import com.revenuecat.purchases.InternalRevenueCatAPI
import com.revenuecat.purchases.PostReceiptInitiationSource
import com.revenuecat.purchases.PresentedOfferingContext
import com.revenuecat.purchases.ProductType
import com.revenuecat.purchases.PurchasesError
import com.revenuecat.purchases.PurchasesErrorCallback
import com.revenuecat.purchases.PurchasesErrorCode
import com.revenuecat.purchases.PurchasesStateProvider
import com.revenuecat.purchases.common.BillingAbstract
import com.revenuecat.purchases.common.DateProvider
import com.revenuecat.purchases.common.DefaultDateProvider
import com.revenuecat.purchases.common.LogIntent
import com.revenuecat.purchases.common.ReplaceProductInfo
import com.revenuecat.purchases.common.StoreProductsCallback
import com.revenuecat.purchases.common.between
import com.revenuecat.purchases.common.caching.DeviceCache
import com.revenuecat.purchases.common.debugLog
import com.revenuecat.purchases.common.diagnostics.DiagnosticsTracker
import com.revenuecat.purchases.common.errorLog
import com.revenuecat.purchases.common.firstProductId
import com.revenuecat.purchases.common.log
import com.revenuecat.purchases.common.sha256
import com.revenuecat.purchases.common.toHumanReadableDescription
import com.revenuecat.purchases.common.verboseLog
import com.revenuecat.purchases.google.usecase.AcknowledgePurchaseUseCase
import com.revenuecat.purchases.google.usecase.AcknowledgePurchaseUseCaseParams
import com.revenuecat.purchases.google.usecase.ConsumePurchaseUseCase
import com.revenuecat.purchases.google.usecase.ConsumePurchaseUseCaseParams
import com.revenuecat.purchases.google.usecase.ExecuteRequestOnUIThreadFunction
import com.revenuecat.purchases.google.usecase.GetBillingConfigUseCase
import com.revenuecat.purchases.google.usecase.GetBillingConfigUseCaseParams
import com.revenuecat.purchases.google.usecase.QueryProductDetailsUseCase
import com.revenuecat.purchases.google.usecase.QueryProductDetailsUseCaseParams
import com.revenuecat.purchases.google.usecase.QueryPurchaseHistoryUseCase
import com.revenuecat.purchases.google.usecase.QueryPurchaseHistoryUseCaseParams
import com.revenuecat.purchases.google.usecase.QueryPurchasesByTypeUseCase
import com.revenuecat.purchases.google.usecase.QueryPurchasesByTypeUseCaseParams
import com.revenuecat.purchases.google.usecase.QueryPurchasesUseCase
import com.revenuecat.purchases.google.usecase.QueryPurchasesUseCaseParams
import com.revenuecat.purchases.models.GooglePurchasingData
import com.revenuecat.purchases.models.GooglePurchasingData.Subscription
import com.revenuecat.purchases.models.GoogleReplacementMode
import com.revenuecat.purchases.models.InAppMessageType
import com.revenuecat.purchases.models.PurchaseState
import com.revenuecat.purchases.models.PurchasingData
import com.revenuecat.purchases.models.StoreReplacementMode
import com.revenuecat.purchases.models.StoreTransaction
import com.revenuecat.purchases.models.toStoreReplacementModeOrNull
import com.revenuecat.purchases.strings.BillingStrings
import com.revenuecat.purchases.strings.OfferingStrings
import com.revenuecat.purchases.strings.PurchaseStrings
import com.revenuecat.purchases.strings.RestoreStrings
import com.revenuecat.purchases.utils.Result
import java.io.PrintWriter
import java.io.StringWriter
import java.lang.ref.WeakReference
import java.util.Date
import java.util.concurrent.ConcurrentLinkedQueue
import java.util.concurrent.atomic.AtomicLong
import kotlin.math.min
import kotlin.time.Duration

private const val RECONNECT_TIMER_START_MILLISECONDS = 1L * 1000L
private const val RECONNECT_TIMER_MAX_TIME_MILLISECONDS = 1000L * 60L * 15L // 15 minutes

// How long a request waits for the billing service to connect before failing with an error.
@VisibleForTesting
internal const val PENDING_REQUEST_TIMEOUT_MILLISECONDS = 10_000L

private data class BillingConnectionDiagnosticsSnapshot(
    val client: BillingClient?,
    val connectionStartedAtElapsedMillis: Long?,
    val setupCallbackReceived: Boolean?,
    val scheduledReconnectAtElapsedMillis: Long?,
)

@OptIn(InternalRevenueCatAPI::class)
@Suppress("LargeClass", "TooManyFunctions", "LongParameterList")
internal class BillingWrapper(
    private val clientFactory: ClientFactory,
    private val mainHandler: Handler,
    backgroundHandler: Handler? = null,
    private val deviceCache: DeviceCache,
    @Suppress("unused")
    private val diagnosticsTrackerIfEnabled: DiagnosticsTracker?,
    purchasesStateProvider: PurchasesStateProvider,
    private val applyObfuscatedAccountIdToSubscriptionChanges: Boolean = false,
    private val dateProvider: DateProvider = DefaultDateProvider(),
    private val elapsedRealtime: () -> Long = SystemClock::elapsedRealtime,
) : BillingAbstract(purchasesStateProvider), PurchasesUpdatedListener, BillingClientStateListener {

    // Only non-null when BillingWrapper created the thread itself — used to quit on close.
    @VisibleForTesting(otherwise = VisibleForTesting.PRIVATE)
    internal val ownedBackgroundThread: HandlerThread? = if (backgroundHandler == null) {
        HandlerThread("revenuecat-billing").apply { start() }
    } else {
        null
    }

    private val backgroundHandler: Handler =
        backgroundHandler ?: Handler(ownedBackgroundThread!!.looper)

    // Created at configure: measures how long a fresh install waits for its storefront.
    private val createdAt: Date = dateProvider.now

    private companion object {
        /**
         * The maximum number of pending requests we report to diagnostics.
         */
        private const val MAX_PENDING_REQUEST_COUNT_REPORTED = 100
    }

    @get:Synchronized
    @set:Synchronized
    @Volatile
    var billingClient: BillingClient? = null
        set(value) {
            if (field !== value) {
                hasCompletedInitialSetup = false
                serviceReconnection = null
            }
            field = value
        }

    @VisibleForTesting(otherwise = VisibleForTesting.PRIVATE)
    internal val purchaseContext = mutableMapOf<String, PurchaseContext>()

    private val serviceRequests =
        ConcurrentLinkedQueue<Pair<(connectionError: PurchasesError?) -> Unit, Long?>>()

    // how long before the data source tries to reconnect to Google play
    private var reconnectMilliseconds = RECONNECT_TIMER_START_MILLISECONDS

    @get:Synchronized
    @set:Synchronized
    private var reconnectionAlreadyScheduled = false

    private val connectionAttemptGeneration = AtomicLong()

    @Volatile
    private var connectionStartedAtElapsedMillis: Long? = null

    private var failedRetirementClient: BillingClient? = null

    @Volatile
    private var setupCallbackReceived: Boolean? = null

    @Volatile
    private var scheduledReconnectAtElapsedMillis: Long? = null

    // Initial setup belongs to the wrapper; subsequent connections belong to Play Billing.
    private var hasCompletedInitialSetup = false
    private var serviceReconnection: ServiceReconnection? = null

    private class ServiceReconnection(val client: BillingClient)

    val appInBackground: Boolean
        get() = purchasesStateProvider.purchasesState.appInBackground

    class ClientFactory(
        private val context: Context,
        private val pendingTransactionsForPrepaidPlansEnabled: Boolean,
    ) {
        fun buildClient(listener: com.android.billingclient.api.PurchasesUpdatedListener): BillingClient {
            val pendingPurchaseParams = PendingPurchasesParams.newBuilder()
                .enableOneTimeProducts()
                .apply { if (pendingTransactionsForPrepaidPlansEnabled) enablePrepaidPlans() }
                .build()
            return BillingClient.newBuilder(context)
                .enablePendingPurchases(pendingPurchaseParams)
                .setListener(listener)
                .enableAutoServiceReconnection()
                .build()
        }
    }

    // With automatic reconnection enabled, Play Billing's isReady can return true while disconnected.
    private val BillingClient.isServiceConnected: Boolean
        get() = connectionState == BillingClient.ConnectionState.CONNECTED

    private fun executePendingRequests() {
        synchronized(this@BillingWrapper) {
            while (billingClient?.isServiceConnected == true) {
                serviceReconnection = null
                serviceRequests.poll()?.let { (request, delayMilliseconds) ->
                    if (delayMilliseconds != null) {
                        mainHandler.postDelayed(
                            { request(null) },
                            delayMilliseconds,
                        )
                    } else {
                        mainHandler.post { request(null) }
                    }
                } ?: break
            }
        }
    }

    override fun startConnection(delayMilliseconds: Long) {
        backgroundHandler.postDelayed(
            { performStartConnection(clearScheduledReconnect = delayMilliseconds > 0) },
            delayMilliseconds,
        )
    }

    private fun performStartConnection(clearScheduledReconnect: Boolean) {
        try {
            // Keep the monitor scope limited to state mutation so the slow `startConnection(...)`
            // call below doesn't hold off main-thread callers that synchronize on this wrapper.
            val clientToStart = synchronized(this@BillingWrapper) {
                if (clearScheduledReconnect) scheduledReconnectAtElapsedMillis = null
                if (billingClient == null) {
                    billingClient = clientFactory.buildClient(this)
                }
                reconnectionAlreadyScheduled = false
                val client = billingClient?.takeIf {
                    !hasCompletedInitialSetup && !it.isServiceConnected &&
                        it.connectionState != BillingClient.ConnectionState.CONNECTING
                }
                if (client != null) {
                    connectionStartedAtElapsedMillis = elapsedRealtime()
                    connectionAttemptGeneration.incrementAndGet()
                    setupCallbackReceived = false
                }
                client
            } ?: return

            log(LogIntent.DEBUG) { BillingStrings.BILLING_CLIENT_STARTING.format(clientToStart) }
            diagnosticsTrackerIfEnabled?.trackGoogleBillingStartConnection()
            clientToStart.startConnection(object : BillingClientStateListener {
                override fun onBillingSetupFinished(billingResult: BillingResult) {
                    onBillingSetupFinishedForClient(billingResult, clientToStart)
                }

                override fun onBillingServiceDisconnected() {
                    if (billingClient === clientToStart) this@BillingWrapper.onBillingServiceDisconnected()
                }
            })
        } catch (e: IllegalStateException) {
            log(LogIntent.GOOGLE_ERROR) {
                BillingStrings.ILLEGAL_STATE_EXCEPTION_WHEN_CONNECTING.format(e)
            }
            val error = PurchasesError(PurchasesErrorCode.StoreProblemError, e.message)
            sendErrorsToAllPendingRequests(error)
        } catch (e: SecurityException) {
            errorLog(e) { BillingStrings.SECURITY_EXCEPTION_WHEN_CONNECTING }
            val error = PurchasesError(PurchasesErrorCode.StoreProblemError, e.message)
            sendErrorsToAllPendingRequests(error)
        } catch (@Suppress("TooGenericExceptionCaught") e: Throwable) {
            // Preserve pre-background-thread behavior: any other throwable would have surfaced
            // as an uncaught exception on the main thread and crashed the app. Rethrow on the
            // main thread so the failure is visible in the same way.
            errorLog(e) { "Unexpected error while starting the billing connection" }
            mainHandler.post { throw e }
        }
    }

    override fun endConnection() {
        backgroundHandler.post {
            synchronized(this@BillingWrapper) {
                billingClient?.let {
                    log(LogIntent.DEBUG) { BillingStrings.BILLING_CLIENT_ENDING.format(it) }
                    it.endConnection()
                }
                billingClient = null
                sendErrorsToAllPendingRequests(
                    PurchasesError(PurchasesErrorCode.StoreProblemError, BillingStrings.BILLING_SERVICE_DISCONNECTED),
                )
            }
        }
    }

    override fun close() {
        super.close()
        // quitSafely lets the cleanup runnable enqueued by endConnection() drain before the
        // looper exits, so the HandlerThread is released without dropping pending work.
        ownedBackgroundThread?.quitSafely()
    }

    @Synchronized
    private fun executeRequestOnUIThread(
        requestType: String,
        delayMilliseconds: Long? = null,
        request: (PurchasesError?) -> Unit,
    ) {
        if (purchasesUpdatedListener != null) {
            val pendingRequest = request to delayMilliseconds
            serviceRequests.add(pendingRequest)
            val client = billingClient
            when {
                client?.isServiceConnected == true -> executePendingRequests()
                client != null && hasCompletedInitialSetup -> reconnectServiceForPendingRequests(client)
                else -> startConnection()
            }
            // The client may disconnect between the readiness check and the queue drain.
            if (serviceRequests.contains(pendingRequest)) {
                failIfStillPendingAfterTimeout(pendingRequest, requestType)
            }
        } else {
            // This shouldn't happen, but if it does, we want to propagate an error instead of hanging.
            request(PurchasesError(PurchasesErrorCode.UnknownError, "BillingWrapper is not attached to a listener"))
        }
    }

    // A read-only call triggers lazy reconnection while queued purchases can still time out safely.
    private fun reconnectServiceForPendingRequests(client: BillingClient) {
        if (serviceReconnection != null || client.connectionState == BillingClient.ConnectionState.CONNECTING) return
        val attempt = ServiceReconnection(client)
        serviceReconnection = attempt
        setupCallbackReceived = false
        connectionStartedAtElapsedMillis = elapsedRealtime()
        connectionAttemptGeneration.incrementAndGet()
        backgroundHandler.post {
            synchronized(this@BillingWrapper) {
                if (serviceReconnection !== attempt || billingClient !== client || serviceRequests.isEmpty()) {
                    return@post
                }
            }
            client.getBillingConfigAsync(GetBillingConfigParams.newBuilder().build()) { result, _ ->
                mainHandler.post { finishServiceReconnection(attempt, result) }
            }
        }
    }

    @Synchronized
    private fun finishServiceReconnection(attempt: ServiceReconnection, result: BillingResult) {
        if (serviceReconnection !== attempt || billingClient !== attempt.client) return
        serviceReconnection = null
        if (attempt.client.isServiceConnected) {
            // Even an unsupported config query can restore the connection.
            executePendingRequests()
        } else {
            retireStuckClient(attempt.client)
            val error = if (result.responseCode == BillingClient.BillingResponseCode.OK) {
                PurchasesError(PurchasesErrorCode.StoreProblemError, BillingStrings.BILLING_SERVICE_DISCONNECTED)
            } else {
                result.responseCode.billingResponseToPurchasesError(result.toHumanReadableDescription())
            }
            sendErrorsToAllPendingRequests(error)
        }
    }

    // A billing service that is slow, never answers or keeps disconnecting would otherwise hang the request forever.
    private fun failIfStillPendingAfterTimeout(
        pendingRequest: Pair<(PurchasesError?) -> Unit, Long?>,
        requestType: String,
    ) {
        mainHandler.postDelayed(
            {
                val connectionSnapshot = synchronized(this@BillingWrapper) {
                    if (!serviceRequests.remove(pendingRequest)) return@postDelayed
                    if (serviceRequests.isEmpty()) serviceReconnection = null
                    BillingConnectionDiagnosticsSnapshot(
                        client = billingClient,
                        connectionStartedAtElapsedMillis = connectionStartedAtElapsedMillis,
                        setupCallbackReceived = setupCallbackReceived,
                        scheduledReconnectAtElapsedMillis = scheduledReconnectAtElapsedMillis,
                    )
                }
                log(LogIntent.GOOGLE_WARNING) { BillingStrings.BILLING_PENDING_REQUEST_TIMED_OUT }
                diagnosticsTrackerIfEnabled?.let { tracker ->
                    val now = elapsedRealtime()
                    val state = connectionSnapshot.client?.connectionState
                    tracker.trackGoogleBillingPendingRequestTimedOut(
                        pendingRequestCount = pendingRequestCount(),
                        requestType = requestType,
                        billingClientState = when (state) {
                            BillingClient.ConnectionState.DISCONNECTED -> "disconnected"
                            BillingClient.ConnectionState.CONNECTING -> "connecting"
                            BillingClient.ConnectionState.CONNECTED -> "connected"
                            BillingClient.ConnectionState.CLOSED -> "closed"
                            null -> "no_client"
                            else -> "unknown"
                        },
                        connectionDurationMillis = connectionSnapshot.connectionStartedAtElapsedMillis?.let {
                            (now - it).coerceAtLeast(0)
                        },
                        setupCallbackReceived = connectionSnapshot.setupCallbackReceived,
                        reconnectionDelayMillis = connectionSnapshot.scheduledReconnectAtElapsedMillis?.let {
                            (it - now).coerceAtLeast(0)
                        },
                    )
                }
                connectionSnapshot.client?.let { retireStuckClient(it) }
                pendingRequest.first(
                    PurchasesError(
                        PurchasesErrorCode.StoreProblemError,
                        BillingStrings.BILLING_PENDING_REQUEST_TIMED_OUT,
                    ),
                )
            },
            PENDING_REQUEST_TIMEOUT_MILLISECONDS,
        )
    }

    private fun retireStuckClient(client: BillingClient) {
        val (startedAt, generation) = synchronized(this@BillingWrapper) {
            if (!isStuckClient(client)) return
            (connectionStartedAtElapsedMillis ?: return) to connectionAttemptGeneration.get()
        }
        val elapsed = (elapsedRealtime() - startedAt).coerceAtLeast(0)
        val delay = (PENDING_REQUEST_TIMEOUT_MILLISECONDS - elapsed).coerceAtLeast(0)
        backgroundHandler.postDelayed({
            val retired = synchronized(this@BillingWrapper) {
                if (connectionAttemptGeneration.get() != generation || !isStuckClient(client)) {
                    false
                } else {
                    billingClient = null
                    true
                }
            }
            if (retired) {
                val closed = try {
                    client.endConnection()
                    true
                } catch (@Suppress("TooGenericExceptionCaught") e: Exception) {
                    errorLog(e) { "Error closing timed-out billing client" }
                    synchronized(this@BillingWrapper) {
                        failedRetirementClient = client
                        if (billingClient == null) billingClient = client
                    }
                    false
                }
                diagnosticsTrackerIfEnabled?.trackGoogleBillingClientRetired(closed)
            }
        }, delay)
    }

    // Called while holding the wrapper monitor, to keep the client identity and state checks together.
    private fun isStuckClient(client: BillingClient): Boolean {
        if (billingClient !== client || failedRetirementClient === client) return false
        return client.connectionState == BillingClient.ConnectionState.CONNECTING
    }

    private fun requestExecutor(requestType: String): ExecuteRequestOnUIThreadFunction = { delay, request ->
        executeRequestOnUIThread(requestType, delay, request)
    }

    // serviceRequests.size is O(n), so cap our count to MAX_PENDING_REQUEST_COUNT_REPORTED items.
    private fun pendingRequestCount(): Int =
        serviceRequests.asSequence().take(MAX_PENDING_REQUEST_COUNT_REPORTED).count()

    @Suppress("LongMethod")
    override fun queryProductDetailsAsync(
        productType: ProductType,
        productIds: Set<String>,
        onReceive: StoreProductsCallback,
        onError: PurchasesErrorCallback,
    ) {
        log(LogIntent.DEBUG) { OfferingStrings.FETCHING_PRODUCTS.format(productIds.joinToString()) }
        val useCase = QueryProductDetailsUseCase(
            QueryProductDetailsUseCaseParams(
                dateProvider,
                diagnosticsTrackerIfEnabled,
                productIds,
                productType,
                appInBackground,
            ),
            onReceive,
            onError,
            { withConnectedClient(onError, it) },
            requestExecutor("product_details"),
        )
        useCase.run()
    }

    @OptIn(ExperimentalPreviewRevenueCatPurchasesAPI::class)
    @Suppress("LongMethod")
    override fun makePurchaseAsync(
        activity: Activity,
        appUserID: String,
        purchasingData: PurchasingData,
        replaceProductInfo: ReplaceProductInfo?,
        presentedOfferingContext: PresentedOfferingContext?,
        isPersonalizedPrice: Boolean?,
    ) {
        val googlePurchasingData = purchasingData as? GooglePurchasingData
        if (googlePurchasingData == null) {
            val error = PurchasesError(
                PurchasesErrorCode.UnknownError,
                PurchaseStrings.INVALID_PURCHASE_TYPE.format(
                    "Play",
                    "GooglePurchasingData",
                ),
            )
            errorLog(error)
            purchasesUpdatedListener?.onPurchasesFailedToUpdate(error)
            return
        }

        val subscriptionOptionId = when (googlePurchasingData) {
            is GooglePurchasingData.InAppProduct -> {
                null
            }

            is GooglePurchasingData.Subscription -> {
                googlePurchasingData.optionId
            }
        }

        if (replaceProductInfo != null) {
            log(LogIntent.PURCHASE) {
                PurchaseStrings.UPGRADING_SKU
                    .format(replaceProductInfo.oldPurchase.productIds[0], googlePurchasingData.productId)
            }
        } else {
            log(LogIntent.PURCHASE) { PurchaseStrings.PURCHASING_PRODUCT.format(googlePurchasingData.productId) }
        }

        synchronized(this@BillingWrapper) {
            // When using DEFERRED proration mode, callback needs to be associated with the *old* product we are
            // switching from, because the transaction we receive on successful purchase is for the old product.
            val productId =
                if (replaceProductInfo?.replacementMode == StoreReplacementMode.DEFERRED ||
                    replaceProductInfo?.replacementMode == GoogleReplacementMode.DEFERRED
                ) {
                    replaceProductInfo.oldPurchase.productIds.first()
                } else {
                    googlePurchasingData.productId
                }

            // Create a map that tells us which subscription option ID was purchased for a given product ID.
            // This is required for multi-line subscriptions to set the platform_product_ids in the ReceiptInfo
            // after the purchase has completed.
            val subscriptionOptionIdForProductIDs = buildMap {
                subscriptionOptionId?.let { optionId -> put(googlePurchasingData.productId, optionId) }

                (googlePurchasingData as? GooglePurchasingData.Subscription)
                    ?.addOnProducts
                    ?.filterIsInstance<GooglePurchasingData.Subscription>()
                    ?.forEach { addOnProduct ->
                        put(addOnProduct.productId, addOnProduct.optionId)
                    }
            }

            purchaseContext[productId] = PurchaseContext(
                googlePurchasingData.productType,
                presentedOfferingContext,
                subscriptionOptionId,
                replaceProductInfo?.replacementMode.toStoreReplacementModeOrNull(),
                subscriptionOptionIdForProductIDs,
                initiationDate = dateProvider.now,
            )
        }
        launchPurchaseFlow(activity, appUserID, googlePurchasingData, replaceProductInfo, isPersonalizedPrice)
    }

    private fun launchPurchaseFlow(
        activity: Activity,
        appUserID: String,
        googlePurchasingData: GooglePurchasingData,
        replaceProductInfo: ReplaceProductInfo?,
        isPersonalizedPrice: Boolean?,
    ) {
        val buildParamsAndLaunch = { shouldSetObfuscatedAccountId: Boolean ->
            executeRequestOnUIThread("purchase_launch") { connectionError ->
                if (connectionError != null) {
                    purchasesUpdatedListener?.onPurchasesFailedToUpdate(connectionError)
                    return@executeRequestOnUIThread
                }
                val result = buildPurchaseParams(
                    googlePurchasingData,
                    replaceProductInfo,
                    appUserID,
                    isPersonalizedPrice,
                    shouldSetObfuscatedAccountId,
                )
                when (result) {
                    is Result.Success -> {
                        trackPurchaseStartIfNeeded(
                            googlePurchasingData,
                            replaceProductInfo?.oldPurchase?.productIds?.firstOrNull(),
                        )
                        launchBillingFlow(activity, result.value)
                    }
                    is Result.Error -> purchasesUpdatedListener?.onPurchasesFailedToUpdate(result.value)
                }
            }
        }

        when {
            applyObfuscatedAccountIdToSubscriptionChanges -> buildParamsAndLaunch(true)
            replaceProductInfo != null -> buildParamsAndLaunch(false)
            googlePurchasingData is GooglePurchasingData.Subscription -> findPurchaseInHistory(
                ProductType.SUBS,
                googlePurchasingData.productId,
                onCompletion = {
                    log(LogIntent.PURCHASE) {
                        PurchaseStrings.NOT_SETTING_OBFUSCATED_ACCOUNT_ID_ALREADY_OWNED
                            .format(googlePurchasingData.productId)
                    }
                    buildParamsAndLaunch(false)
                },
                onError = { buildParamsAndLaunch(true) },
                onConnectionError = { purchasesUpdatedListener?.onPurchasesFailedToUpdate(it) },
            )
            else -> buildParamsAndLaunch(true)
        }
    }

    @UiThread
    private fun launchBillingFlow(
        activity: Activity,
        params: BillingFlowParams,
    ) {
        if (activity.intent == null) {
            log(LogIntent.WARNING) { BillingStrings.NULL_ACTIVITY_INTENT }
        }
        withConnectedClient(onError = { purchasesUpdatedListener?.onPurchasesFailedToUpdate(it) }) {
            launchBillingFlow(activity, params)
                .takeIf { billingResult -> billingResult.responseCode != BillingClient.BillingResponseCode.OK }
                ?.let { billingResult ->
                    log(LogIntent.GOOGLE_ERROR) {
                        BillingStrings.BILLING_INTENT_FAILED
                            .format(billingResult.toHumanReadableDescription())
                    }
                }
        }
    }

    fun queryPurchaseHistoryAsync(
        @BillingClient.ProductType productType: String,
        onReceivePurchaseHistory: (List<StoreTransaction>) -> Unit,
        onReceivePurchaseHistoryError: (PurchasesError) -> Unit,
    ) {
        log(LogIntent.DEBUG) { RestoreStrings.QUERYING_PURCHASE_HISTORY.format(productType) }
        QueryPurchaseHistoryUseCase(
            QueryPurchaseHistoryUseCaseParams(
                dateProvider,
                diagnosticsTrackerIfEnabled,
                productType,
                appInBackground,
            ),
            onReceivePurchaseHistory,
            onReceivePurchaseHistoryError,
            { withConnectedClient(onReceivePurchaseHistoryError, it) },
            requestExecutor("purchase_history"),
        ).run()
    }

    override fun queryAllPurchases(
        appUserID: String,
        onReceivePurchaseHistory: (List<StoreTransaction>) -> Unit,
        onReceivePurchaseHistoryError: (PurchasesError) -> Unit,
    ) {
        queryPurchaseHistoryAsync(
            BillingClient.ProductType.SUBS,
            { subsPurchasesList ->
                queryPurchaseHistoryAsync(
                    BillingClient.ProductType.INAPP,
                    { inAppPurchasesList ->
                        onReceivePurchaseHistory(
                            subsPurchasesList + inAppPurchasesList,
                        )
                    },
                    onReceivePurchaseHistoryError,
                )
            },
            onReceivePurchaseHistoryError,
        )
    }

    override fun consumeAndSave(
        finishTransactions: Boolean,
        purchase: StoreTransaction,
        shouldConsume: Boolean,
        initiationSource: PostReceiptInitiationSource,
    ) {
        if (purchase.type == ProductType.UNKNOWN || purchase.purchaseState == PurchaseState.PENDING) {
            // Product type will be unknown if the purchase was triggered from outside of the app and there was
            // an issue getting the purchase type
            // Exit early if purchase type is unknown or purchase is pending
            return
        }

        val originalGooglePurchase = purchase.originalGooglePurchase
        val alreadyAcknowledged = originalGooglePurchase?.isAcknowledged ?: false
        val isInAppProduct = purchase.type == ProductType.INAPP

        val addToken = { token: String ->
            deviceCache.addSuccessfullyPostedToken(token, purchase.isAutoRenewing)
        }

        if (isInAppProduct) {
            if (finishTransactions && shouldConsume) {
                consumePurchase(
                    purchase.purchaseToken,
                    initiationSource,
                    onConsumed = addToken,
                )
            } else if (finishTransactions && !alreadyAcknowledged) {
                log(LogIntent.PURCHASE) { PurchaseStrings.NOT_CONSUMING_IN_APP_PURCHASE_ACCORDING_TO_BACKEND }
                acknowledge(
                    purchase.purchaseToken,
                    initiationSource,
                    onAcknowledged = addToken,
                )
            } else {
                addToken(purchase.purchaseToken)
            }
        } else {
            if (finishTransactions && !alreadyAcknowledged) {
                acknowledge(
                    purchase.purchaseToken,
                    initiationSource,
                    onAcknowledged = addToken,
                )
            } else {
                addToken(purchase.purchaseToken)
            }
        }
    }

    internal fun consumePurchase(
        token: String,
        initiationSource: PostReceiptInitiationSource,
        onConsumed: (purchaseToken: String) -> Unit,
    ) {
        log(LogIntent.PURCHASE) { PurchaseStrings.CONSUMING_PURCHASE.format(token) }
        ConsumePurchaseUseCase(
            ConsumePurchaseUseCaseParams(
                dateProvider,
                diagnosticsTrackerIfEnabled,
                token,
                initiationSource,
                appInBackground,
            ),
            onReceive = onConsumed,
            onError = { _ ->
                // TODO-retry: if ITEM_NOT_OWNED queryPurchasesAsync
            },
            { withConnectedClient(receivingFunction = it) },
            requestExecutor("consume"),
        ).run()
    }

    internal fun acknowledge(
        token: String,
        initiationSource: PostReceiptInitiationSource,
        onAcknowledged: (purchaseToken: String) -> Unit,
    ) {
        log(LogIntent.PURCHASE) { PurchaseStrings.ACKNOWLEDGING_PURCHASE.format(token) }
        AcknowledgePurchaseUseCase(
            AcknowledgePurchaseUseCaseParams(
                token,
                initiationSource,
                appInBackground,
            ),
            onReceive = onAcknowledged,
            { _ ->
                // TODO-retry: if ITEM_NOT_OWNED queryPurchasesAsync
            },
            { withConnectedClient(receivingFunction = it) },
            requestExecutor("acknowledge"),
        ).run()
    }

    @Suppress("ReturnCount", "LongMethod")
    override fun queryPurchases(
        appUserID: String,
        onSuccess: (Map<String, StoreTransaction>) -> Unit,
        onError: (PurchasesError) -> Unit,
    ) {
        log(LogIntent.DEBUG) { RestoreStrings.QUERYING_PURCHASE }
        QueryPurchasesUseCase(
            QueryPurchasesUseCaseParams(
                dateProvider,
                diagnosticsTrackerIfEnabled,
                appInBackground,
            ),
            { transactions -> onSuccess(attachCachedPurchaseContext(transactions)) },
            onError,
            { withConnectedClient(onError, it) },
            requestExecutor("query_purchases"),
        ).run()
    }

    override fun findPurchaseInPurchaseHistory(
        appUserID: String,
        productType: ProductType,
        productId: String,
        onCompletion: (StoreTransaction) -> Unit,
        onError: (PurchasesError) -> Unit,
    ) = findPurchaseInHistory(productType, productId, onCompletion, onError, onConnectionError = onError)

    private fun findPurchaseInHistory(
        productType: ProductType,
        productId: String,
        onCompletion: (StoreTransaction) -> Unit,
        onError: PurchasesErrorCallback,
        onConnectionError: PurchasesErrorCallback,
    ) {
        log(LogIntent.DEBUG) { RestoreStrings.QUERYING_PURCHASE_WITH_TYPE.format(productId, productType.name) }
        productType.toGoogleProductType()?.let { googleProductType ->
            QueryPurchaseHistoryUseCase(
                QueryPurchaseHistoryUseCaseParams(
                    dateProvider,
                    diagnosticsTrackerIfEnabled,
                    googleProductType,
                    appInBackground,
                ),
                { purchasesList ->
                    val purchaseTransaction =
                        purchasesList.firstOrNull { it.productIds.contains(productId) }
                    if (purchaseTransaction != null) {
                        onCompletion(purchaseTransaction)
                    } else {
                        val message = PurchaseStrings.NO_EXISTING_PURCHASE.format(productId)
                        val error = PurchasesError(PurchasesErrorCode.PurchaseInvalidError, message)
                        onError(error)
                    }
                },
                onError,
                { withConnectedClient(onConnectionError, it) },
                { delay, request ->
                    executeRequestOnUIThread("purchase_history_for_purchase", delay) { error ->
                        if (error == null) request(null) else onConnectionError(error)
                    }
                },
            ).run()
        } ?: onError(
            PurchasesError(PurchasesErrorCode.PurchaseInvalidError, PurchaseStrings.NOT_RECOGNIZED_PRODUCT_TYPE),
        )
    }

    @VisibleForTesting(otherwise = VisibleForTesting.PRIVATE)
    internal fun getPurchaseType(purchaseToken: String, listener: (ProductType) -> Unit) {
        queryPurchaseType(BillingClient.ProductType.SUBS, purchaseToken, listener) { subFound ->
            if (subFound) {
                listener(ProductType.SUBS)
            } else {
                queryPurchaseType(BillingClient.ProductType.INAPP, purchaseToken, listener) { inAppFound ->
                    if (inAppFound) {
                        listener(ProductType.INAPP)
                    } else {
                        listener(ProductType.UNKNOWN)
                    }
                }
            }
        }
    }

    private fun queryPurchaseType(
        productType: String,
        purchaseToken: String,
        listener: (ProductType) -> Unit,
        resultHandler: (Boolean) -> Unit,
    ) {
        val onError: PurchasesErrorCallback = {
            listener(ProductType.UNKNOWN)
        }
        QueryPurchasesByTypeUseCase(
            QueryPurchasesByTypeUseCaseParams(
                dateProvider,
                diagnosticsTrackerIfEnabled,
                appInBackground = appInBackground,
                productType = productType,
            ),
            onSuccess = { purchases ->
                resultHandler(purchases.values.any { it.purchaseToken == purchaseToken })
            },
            onError = onError,
            withConnectedClient = { withConnectedClient(onError, it) },
            executeRequestOnUIThread = requestExecutor("query_purchases_by_type"),
        ).run()
    }

    override fun onPurchasesUpdated(
        billingResult: BillingResult,
        purchases: List<Purchase>?,
    ) {
        trackPurchaseUpdateReceivedIfNeeded(billingResult, purchases)
        val notNullPurchasesList = purchases ?: emptyList()
        if (billingResult.responseCode == BillingClient.BillingResponseCode.OK && notNullPurchasesList.isNotEmpty()) {
            val storeTransactions = mutableListOf<StoreTransaction>()
            notNullPurchasesList.forEach { purchase ->
                getStoreTransaction(purchase) { storeTxn ->
                    storeTransactions.add(storeTxn)
                    if (storeTransactions.size == notNullPurchasesList.size) {
                        purchasesUpdatedListener?.onPurchasesUpdated(storeTransactions)
                    }
                }
            }
        } else {
            log(LogIntent.GOOGLE_ERROR) {
                BillingStrings.BILLING_WRAPPER_PURCHASES_ERROR
                    .format(billingResult.toHumanReadableDescription()) +
                    (
                        notNullPurchasesList.takeUnless { it.isEmpty() }?.let { purchase ->
                            " Purchases:" + purchase.joinToString(
                                ", ",
                                transform = { it.toHumanReadableDescription() },
                            )
                        } ?: " No purchases received"
                        )
            }

            var message = "Error updating purchases. ${billingResult.toHumanReadableDescription()}"
            var responseCode = billingResult.responseCode

            if (purchases == null && billingResult.responseCode == BillingClient.BillingResponseCode.OK) {
                // Result being ok but with a Null purchase used to happen when doing a product change
                // in DEFERRED proration mode in Billing Client <= 4. Should not happen in Billing Client 5+ since
                // we get the transaction for the previous product.
                message = "Error: onPurchasesUpdated received an OK BillingResult with a Null purchases list."
                responseCode = BillingClient.BillingResponseCode.ERROR
            }

            val purchasesError = responseCode.billingResponseToPurchasesError(message).also { errorLog(it) }

            purchasesUpdatedListener?.onPurchasesFailedToUpdate(purchasesError)
        }
    }

    @Suppress("LongMethod")
    override fun onBillingSetupFinished(billingResult: BillingResult) {
        onBillingSetupFinishedForClient(billingResult, null)
    }

    @Suppress("LongMethod", "CyclomaticComplexMethod")
    private fun onBillingSetupFinishedForClient(billingResult: BillingResult, client: BillingClient?) {
        val connectionStartedAt = synchronized(this@BillingWrapper) {
            if (client != null && billingClient !== client) return
            if (billingResult.responseCode == BillingClient.BillingResponseCode.OK) {
                hasCompletedInitialSetup = billingClient != null
            }
            setupCallbackReceived = true
            connectionStartedAtElapsedMillis
        }
        val connectionDurationMillis = connectionStartedAt?.let {
            (elapsedRealtime() - it).coerceAtLeast(0)
        }
        diagnosticsTrackerIfEnabled?.trackGoogleBillingSetupFinished(
            connectionDurationMillis = connectionDurationMillis,
            responseCode = billingResult.responseCode,
            debugMessage = billingResult.debugMessage,
            pendingRequestCount = pendingRequestCount(),
        )
        if (billingResult.responseCode == BillingClient.BillingResponseCode.OK) stateListener?.onConnectionReady()
        mainHandler.post {
            synchronized(this@BillingWrapper) {
                if (client != null && billingClient !== client) return@post
                // The triggering billing operation handles automatic reconnection failures.
                if (hasCompletedInitialSetup && billingResult.responseCode != BillingClient.BillingResponseCode.OK) {
                    return@post
                }
            }
            when (billingResult.responseCode) {
                BillingClient.BillingResponseCode.OK -> {
                    log(LogIntent.DEBUG) {
                        BillingStrings.BILLING_SERVICE_SETUP_FINISHED
                            .format(billingClient?.toString())
                    }
                    stateListener?.onConnected()
                    executePendingRequests()
                    reconnectMilliseconds = RECONNECT_TIMER_START_MILLISECONDS
                    trackProductDetailsNotSupportedIfNeeded()
                }

                BillingClient.BillingResponseCode.FEATURE_NOT_SUPPORTED,
                BillingClient.BillingResponseCode.BILLING_UNAVAILABLE,
                -> {
                    val originalErrorMessage = billingResult.toHumanReadableDescription()

                    /**
                     * We check for cases when Google sends Google Play In-app Billing API version is less than 3
                     * as a debug message. Version 3 is from 2012, so the message is a bit useless.
                     * We have detected this message in several cases:
                     *
                     * - When there's no Google account configured in the device
                     * - When there's no Play Store (this happens in incorrectly configured emulators)
                     * - When language is changed in the device and Play Store caches get corrupted. Opening the
                     * Play Store or clearing its caches would fix this case.
                     * See https://github.com/RevenueCat/purchases-android/issues/1288
                     */
                    val error = if (billingResult.debugMessage == IN_APP_BILLING_LESS_THAN_3_ERROR_MESSAGE) {
                        val underlyingErrorMessage =
                            BillingStrings.BILLING_UNAVAILABLE_LESS_THAN_3.format(originalErrorMessage)
                        PurchasesError(PurchasesErrorCode.StoreProblemError, underlyingErrorMessage)
                            .also { errorLog(it) }
                    } else {
                        val underlyingErrorMessage = BillingStrings.BILLING_UNAVAILABLE.format(originalErrorMessage)
                        billingResult.responseCode
                            .billingResponseToPurchasesError(underlyingErrorMessage)
                            .also { errorLog(it) }
                    }

                    // The storefront load only starts once setup succeeds, so a terminal setup failure ends it here.
                    if (isInitialStorefrontLoadPending()) trackInitialStorefrontLoadIfNeeded(successful = false)

                    sendErrorsToAllPendingRequests(error)
                }

                BillingClient.BillingResponseCode.ERROR,
                BillingClient.BillingResponseCode.SERVICE_UNAVAILABLE,
                BillingClient.BillingResponseCode.USER_CANCELED,
                BillingClient.BillingResponseCode.SERVICE_DISCONNECTED,
                BillingClient.BillingResponseCode.NETWORK_ERROR,
                -> {
                    log(LogIntent.GOOGLE_WARNING) {
                        BillingStrings.BILLING_CLIENT_ERROR
                            .format(billingResult.toHumanReadableDescription())
                    }
                    if (billingClient != null) retryBillingServiceConnectionWithExponentialBackoff()
                }

                BillingClient.BillingResponseCode.ITEM_UNAVAILABLE,
                BillingClient.BillingResponseCode.ITEM_ALREADY_OWNED,
                BillingClient.BillingResponseCode.ITEM_NOT_OWNED,
                -> {
                    log(LogIntent.GOOGLE_WARNING) {
                        BillingStrings.BILLING_CLIENT_ERROR
                            .format(billingResult.toHumanReadableDescription())
                    }
                }

                BillingClient.BillingResponseCode.DEVELOPER_ERROR -> {
                    // Billing service is already trying to connect. Don't do anything.
                }
            }
        }
    }

    override fun onBillingServiceDisconnected() {
        log(LogIntent.WARNING) {
            BillingStrings.BILLING_SERVICE_DISCONNECTED_INSTANCE.format(billingClient?.toString())
        }
        diagnosticsTrackerIfEnabled?.trackGoogleBillingServiceDisconnected()
    }

    /**
     * Retries the billing service connection with exponential backoff, maxing out at the time
     * specified by RECONNECT_TIMER_MAX_TIME_MILLISECONDS.
     *
     * This prevents ANRs, see https://github.com/android/play-billing-samples/issues/310
     */
    private fun retryBillingServiceConnectionWithExponentialBackoff() {
        val reconnectDelay = synchronized(this@BillingWrapper) {
            if (reconnectionAlreadyScheduled) {
                null
            } else {
                reconnectionAlreadyScheduled = true
                val delay = reconnectMilliseconds
                scheduledReconnectAtElapsedMillis = elapsedRealtime() + delay
                reconnectMilliseconds = min(
                    delay * 2,
                    RECONNECT_TIMER_MAX_TIME_MILLISECONDS,
                )
                delay
            }
        }
        if (reconnectDelay == null) {
            log(LogIntent.WARNING) { BillingStrings.BILLING_CLIENT_RETRY_ALREADY_SCHEDULED }
        } else {
            log(LogIntent.WARNING) { BillingStrings.BILLING_CLIENT_RETRY.format(reconnectDelay) }
            startConnection(reconnectDelay)
        }
    }

    override fun isConnected(): Boolean = billingClient?.isServiceConnected ?: false

    override fun showInAppMessagesIfNeeded(
        activity: Activity,
        inAppMessageTypes: List<InAppMessageType>,
        subscriptionStatusChange: () -> Unit,
    ) {
        if (inAppMessageTypes.isEmpty()) {
            errorLog { BillingStrings.BILLING_UNSPECIFIED_INAPP_MESSAGE_TYPES }
            return
        }

        val inAppMessageParamsBuilder = InAppMessageParams.newBuilder()
        for (inAppMessageType in inAppMessageTypes) {
            inAppMessageParamsBuilder.addInAppMessageCategoryToShow(inAppMessageType.inAppMessageCategoryId)
        }
        val inAppMessageParams = inAppMessageParamsBuilder.build()
        val weakActivity = WeakReference(activity)

        executeRequestOnUIThread("in_app_message") { error ->
            if (error != null) {
                errorLog { BillingStrings.BILLING_CONNECTION_ERROR_INAPP_MESSAGES.format(error) }
                return@executeRequestOnUIThread
            }
            withConnectedClient {
                val activity = weakActivity.get() ?: run {
                    debugLog { "Activity is null, not showing Google Play in-app message." }
                    return@withConnectedClient
                }
                if (activity.isFinishing) {
                    debugLog { "Activity is finishing, not showing Google Play in-app message." }
                    return@withConnectedClient
                }
                if (activity.isDestroyed) {
                    debugLog { "Activity is destroyed, not showing Google Play in-app message." }
                    return@withConnectedClient
                }
                if (activity.window?.peekDecorView()?.windowToken == null) {
                    debugLog { "Activity is not attached to a window, not showing Google Play in-app message." }
                    return@withConnectedClient
                }
                try {
                    showInAppMessages(
                        activity,
                        inAppMessageParams,
                    ) { inAppMessageResult ->
                        when (val responseCode = inAppMessageResult.responseCode) {
                            InAppMessageResult.InAppMessageResponseCode.NO_ACTION_NEEDED -> {
                                verboseLog { BillingStrings.BILLING_INAPP_MESSAGE_NONE }
                            }

                            InAppMessageResult.InAppMessageResponseCode.SUBSCRIPTION_STATUS_UPDATED -> {
                                debugLog { BillingStrings.BILLING_INAPP_MESSAGE_UPDATE }
                                subscriptionStatusChange()
                            }

                            else -> errorLog {
                                BillingStrings.BILLING_INAPP_MESSAGE_UNEXPECTED_CODE.format(
                                    responseCode,
                                )
                            }
                        }
                    }
                } catch (@SuppressWarnings("TooGenericExceptionCaught") e: RuntimeException) {
                    errorLog(e) { BillingStrings.BILLING_INAPP_MESSAGE_SHOW_EXCEPTION.format(e) }
                }
            }
        }
    }

    override fun getStorefront(
        onSuccess: (String) -> Unit,
        onError: PurchasesErrorCallback,
    ) {
        verboseLog { BillingStrings.BILLING_INITIATE_GETTING_COUNTRY_CODE }
        val isInitialLoad = isInitialStorefrontLoadPending()
        val trackingOnError: PurchasesErrorCallback = { error ->
            if (isInitialLoad) trackInitialStorefrontLoadIfNeeded(successful = false)
            onError(error)
        }
        GetBillingConfigUseCase(
            GetBillingConfigUseCaseParams(appInBackground),
            deviceCache = deviceCache,
            onReceive = { billingConfig ->
                if (isInitialLoad) trackInitialStorefrontLoadIfNeeded(successful = true)
                onSuccess(billingConfig.countryCode)
            },
            onError = trackingOnError,
            withConnectedClient = { withConnectedClient(trackingOnError, it) },
            executeRequestOnUIThread = ::executeRequestSkippingQueueIfConnected,
        ).run()
    }

    private fun executeRequestSkippingQueueIfConnected(delayMilliseconds: Long, request: (PurchasesError?) -> Unit) {
        if (delayMilliseconds == 0L && billingClient?.isServiceConnected == true) {
            request(null)
        } else {
            executeRequestOnUIThread("billing_config", delayMilliseconds, request)
        }
    }

    // A tracker can exist with collection disabled; it would drop the event, so the device must not be marked.
    private val storefrontLoadTracker: DiagnosticsTracker?
        get() = diagnosticsTrackerIfEnabled?.takeUnless { it.isCollectionDisabled }

    private fun isInitialStorefrontLoadPending(): Boolean =
        storefrontLoadTracker != null && deviceCache.getStorefront() == null

    private fun trackInitialStorefrontLoadIfNeeded(successful: Boolean) {
        val tracker = storefrontLoadTracker ?: return
        if (!deviceCache.markInitialStorefrontLoadTracked()) return
        tracker.trackGoogleInitialStorefrontLoad(
            successful = successful,
            responseTime = Duration.between(createdAt, dateProvider.now),
        )
    }

    private fun withConnectedClient(
        onError: PurchasesErrorCallback = {},
        receivingFunction: BillingClient.() -> Unit,
    ) {
        val connectedClient = billingClient?.takeIf { it.isServiceConnected }
        if (connectedClient != null) {
            connectedClient.receivingFunction()
        } else {
            // Billing can disconnect after the request is dequeued but before it runs.
            // Reconnecting won't retry that request, so report the error here.
            log(LogIntent.GOOGLE_WARNING) { BillingStrings.BILLING_CLIENT_DISCONNECTED.format(getStackTrace()) }
            onError(PurchasesError(PurchasesErrorCode.StoreProblemError, BillingStrings.BILLING_SERVICE_DISCONNECTED))
        }
    }

    private fun getStackTrace(): String {
        val stringWriter = StringWriter()
        val printWriter = PrintWriter(stringWriter)
        Throwable().printStackTrace(printWriter)
        return stringWriter.toString()
    }

    private fun attachCachedPurchaseContext(
        transactions: Map<String, StoreTransaction>,
    ): Map<String, StoreTransaction> {
        return transactions.mapValues { (_, transaction) ->
            if (transaction.presentedOfferingContext != null) {
                transaction
            } else {
                val productId = transaction.productIds.firstOrNull()
                val context = synchronized(this@BillingWrapper) {
                    productId?.let { purchaseContext[it] }
                }
                if (context != null && transaction.purchaseTime >= context.initiationDate.time) {
                    log(LogIntent.DEBUG) {
                        BillingStrings.BILLING_WRAPPER_ATTACHING_CACHED_PURCHASE_CONTEXT.format(productId)
                    }
                    transaction.originalGooglePurchase?.toStoreTransaction(context) ?: transaction
                } else {
                    transaction
                }
            }
        }
    }

    private fun getStoreTransaction(
        purchase: Purchase,
        completion: (storeTxn: StoreTransaction) -> Unit,
    ) {
        log(LogIntent.DEBUG) {
            BillingStrings.BILLING_WRAPPER_PURCHASES_UPDATED
                .format(purchase.toHumanReadableDescription())
        }

        synchronized(this@BillingWrapper) {
            val context = purchaseContext[purchase.firstProductId]
            context?.productType?.let { productType ->
                completion(
                    purchase.toStoreTransaction(context),
                )
                return
            }

            getPurchaseType(purchase.purchaseToken) { type ->
                completion(
                    purchase.toStoreTransaction(type),
                )
            }
        }
    }

    private fun trackProductDetailsNotSupportedIfNeeded() {
        if (diagnosticsTrackerIfEnabled == null) return
        val billingResult = billingClient?.isFeatureSupported(BillingClient.FeatureType.PRODUCT_DETAILS)
        if (
            billingResult != null &&
            billingResult.responseCode == BillingClient.BillingResponseCode.FEATURE_NOT_SUPPORTED
        ) {
            diagnosticsTrackerIfEnabled.trackProductDetailsNotSupported(
                billingResult.responseCode,
                billingResult.debugMessage,
            )
        }
    }

    private fun trackPurchaseStartIfNeeded(
        googlePurchasingData: GooglePurchasingData,
        oldProductId: String?,
    ) {
        if (diagnosticsTrackerIfEnabled == null) return
        val subscriptionPurchasingData = googlePurchasingData as? GooglePurchasingData.Subscription
        val subscriptionOfferChosenPricingPhaseList = subscriptionPurchasingData
            ?.productDetails
            ?.subscriptionOfferDetails
            ?.first {
                it.offerToken == subscriptionPurchasingData.token
            }
            ?.pricingPhases
            ?.pricingPhaseList
        val hasIntroTrial = subscriptionOfferChosenPricingPhaseList?.any { it.priceAmountMicros == 0L }
        val hasIntroPrice = subscriptionOfferChosenPricingPhaseList
            ?.dropLast(1) // drop the last pricing phase, which is the base price
            ?.any { it.priceAmountMicros > 0L }
        diagnosticsTrackerIfEnabled.trackGooglePurchaseStarted(
            productId = googlePurchasingData.productId,
            oldProductId = oldProductId,
            hasIntroTrial = hasIntroTrial,
            hasIntroPrice = hasIntroPrice,
        )
    }

    private fun trackPurchaseUpdateReceivedIfNeeded(billingResult: BillingResult, purchases: List<Purchase>?) {
        if (diagnosticsTrackerIfEnabled == null) return
        diagnosticsTrackerIfEnabled.trackGooglePurchaseUpdateReceived(
            productIds = purchases?.flatMap { it.products },
            purchaseStatuses = purchases?.map { it.purchaseState.toRevenueCatPurchaseState().name },
            billingResponseCode = billingResult.responseCode,
            billingDebugMessage = billingResult.debugMessage,
        )
    }

    private fun buildPurchaseParams(
        purchaseInfo: GooglePurchasingData,
        replaceProductInfo: ReplaceProductInfo?,
        appUserID: String,
        isPersonalizedPrice: Boolean?,
        shouldSetObfuscatedAccountId: Boolean,
    ): Result<BillingFlowParams, PurchasesError> {
        return when (purchaseInfo) {
            is GooglePurchasingData.InAppProduct -> {
                buildOneTimePurchaseParams(purchaseInfo, appUserID, isPersonalizedPrice)
            }

            is GooglePurchasingData.Subscription -> {
                buildSubscriptionPurchaseParams(
                    purchaseInfo,
                    replaceProductInfo,
                    appUserID,
                    isPersonalizedPrice,
                    shouldSetObfuscatedAccountId,
                )
            }
        }
    }

    private fun buildOneTimePurchaseParams(
        purchaseInfo: GooglePurchasingData.InAppProduct,
        appUserID: String,
        isPersonalizedPrice: Boolean?,
    ): Result<BillingFlowParams, PurchasesError> {
        val productDetailsParamsList = BillingFlowParams.ProductDetailsParams.newBuilder().apply {
            setProductDetails(purchaseInfo.productDetails)
        }.build()

        return Result.Success(
            BillingFlowParams.newBuilder()
                .setProductDetailsParamsList(listOf(productDetailsParamsList))
                .setObfuscatedAccountId(appUserID.sha256())
                .apply {
                    isPersonalizedPrice?.let {
                        setIsOfferPersonalized(it)
                    }
                }
                .build(),
        )
    }

    private fun buildSubscriptionPurchaseParams(
        purchaseInfo: GooglePurchasingData.Subscription,
        replaceProductInfo: ReplaceProductInfo?,
        appUserID: String,
        isPersonalizedPrice: Boolean?,
        shouldSetObfuscatedAccountId: Boolean,
    ): Result<BillingFlowParams, PurchasesError> {
        val productDetailsParamsList = buildSubscriptionProductDetailsParams(purchaseInfo = purchaseInfo)

        return Result.Success(
            BillingFlowParams.newBuilder()
                .setProductDetailsParamsList(productDetailsParamsList)
                .apply {
                    // Google rejects a purchase whose obfuscatedAccountId differs from the one on the subscription
                    // it replaces (https://issuetracker.google.com/issues/155005449), so the id is not set for
                    // product changes or for purchases of an already owned subscription, unless explicitly
                    // opted in via DangerousSettings.
                    replaceProductInfo?.let { setUpgradeInfo(it) }
                    if (shouldSetObfuscatedAccountId) {
                        setObfuscatedAccountId(appUserID.sha256())
                    }

                    isPersonalizedPrice?.let {
                        setIsOfferPersonalized(it)
                    }
                }
                .build(),
        )
    }

    @OptIn(ExperimentalPreviewRevenueCatPurchasesAPI::class)
    private fun buildSubscriptionProductDetailsParams(
        purchaseInfo: GooglePurchasingData.Subscription,
    ): List<BillingFlowParams.ProductDetailsParams> {
        fun buildProductDetailParams(subscription: Subscription): BillingFlowParams.ProductDetailsParams {
            return BillingFlowParams.ProductDetailsParams.newBuilder().apply {
                setOfferToken(subscription.token)
                setProductDetails(subscription.productDetails)
            }.build()
        }

        val productDetailsParamsList: MutableList<ProductDetailsParams> = ArrayList()
        productDetailsParamsList.add(buildProductDetailParams(subscription = purchaseInfo))

        purchaseInfo.addOnProducts?.let { addOnProducts ->
            val addOnSubscriptionProductDetailsParams = addOnProducts
                .filterIsInstance<GooglePurchasingData.Subscription>()
                .map { subscriptionPurchasingData ->
                    buildProductDetailParams(
                        subscription = subscriptionPurchasingData,
                    )
                }

            productDetailsParamsList.addAll(addOnSubscriptionProductDetailsParams)
        }

        return productDetailsParamsList
    }

    @Synchronized
    private fun sendErrorsToAllPendingRequests(error: PurchasesError) {
        while (true) {
            serviceRequests.poll()?.let { (serviceRequest, _) ->
                mainHandler.post {
                    serviceRequest(error)
                }
            } ?: break
        }
    }
}
