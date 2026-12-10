package com.revenuecat.purchases.common.diagnostics

import androidx.annotation.VisibleForTesting
import com.revenuecat.purchases.CacheFetchPolicy
import com.revenuecat.purchases.CustomerInfo
import com.revenuecat.purchases.InternalRevenueCatAPI
import com.revenuecat.purchases.ProductType
import com.revenuecat.purchases.PurchasesConfiguration
import com.revenuecat.purchases.PurchasesError
import com.revenuecat.purchases.PurchasesErrorCode
import com.revenuecat.purchases.Store
import com.revenuecat.purchases.VerificationResult
import com.revenuecat.purchases.common.AppConfig
import com.revenuecat.purchases.common.Dispatcher
import com.revenuecat.purchases.common.debugLog
import com.revenuecat.purchases.common.networking.ConnectionErrorReason
import com.revenuecat.purchases.common.networking.Endpoint
import com.revenuecat.purchases.common.networking.HTTPResult
import com.revenuecat.purchases.common.verboseLog
import com.revenuecat.purchases.common.verification.SignatureVerificationResult
import com.revenuecat.purchases.strings.OfflineEntitlementsStrings
import com.revenuecat.purchases.utils.filterNotNullValues
import java.io.IOException
import java.util.UUID
import java.util.concurrent.Semaphore
import java.util.concurrent.atomic.AtomicReference
import kotlin.time.Duration

internal fun interface DiagnosticsEventTrackerListener {
    fun onEventTracked()

    // Default no-op so a listener that only reacts to tracked events needn't handle the collection decision.
    fun onCollectionEnabled() {}
}

internal const val MAX_PENDING_DIAGNOSTICS_ENTRIES = 1000

/**
 * This class is the entry point for all diagnostics tracking. It contains all information for all events
 * sent and their properties. Use this class if you want to send a a diagnostics entry.
 */

@OptIn(InternalRevenueCatAPI::class)
@Suppress("TooManyFunctions")
internal class DiagnosticsTracker(
    private val appConfig: AppConfig,
    private val diagnosticsFileHelper: DiagnosticsFileHelper,
    private val diagnosticsHelper: DiagnosticsHelper,
    private val diagnosticsDispatcher: Dispatcher,
    private val enabledBySdkConfiguration: Boolean,
    private val diagnosticsSessionID: UUID = DiagnosticsTracker.diagnosticsSessionID,
) {
    private enum class CollectionState { UNDETERMINED, ENABLED, DISABLED }

    // Written before the delete is enqueued and re-read on the diagnostics thread right before an append, so an
    // event that raced the decision either lands in the file before the delete or is dropped after it.
    private val collectionState = AtomicReference(CollectionState.UNDETERMINED)

    private val pendingEntryPermits = Semaphore(MAX_PENDING_DIAGNOSTICS_ENTRIES)

    val isCollectionEnabled: Boolean
        get() = collectionState.get() == CollectionState.ENABLED

    val isCollectionDisabled: Boolean
        get() = collectionState.get() == CollectionState.DISABLED

    private companion object {
        val diagnosticsSessionID: UUID = UUID.randomUUID()

        const val HOST_KEY = "host"
        const val ENDPOINT_NAME_KEY = "endpoint_name"
        const val SUCCESSFUL_KEY = "successful"
        const val RESPONSE_CODE_KEY = "response_code"
        const val BACKEND_ERROR_CODE_KEY = "backend_error_code"
        const val ETAG_HIT_KEY = "etag_hit"
        const val VERIFICATION_RESULT_KEY = "verification_result"
        const val VERIFICATION_FAILURE_REASON_KEY = "verification_failure_reason"
        const val VERIFICATION_DEVICE_CLOCK_OFFSET_MINUTES_KEY = "verification_device_clock_offset_minutes"
        const val RESPONSE_TIME_MILLIS_KEY = "response_time_millis"
        const val PRODUCT_TYPE_QUERIED_KEY = "product_type_queried"
        const val PRODUCT_ID_KEY = "product_id"
        const val PRODUCT_TYPE_KEY = "product_type"
        const val OLD_PRODUCT_ID_KEY = "old_product_id"
        const val HAS_INTRO_TRIAL_KEY = "has_intro_trial"
        const val HAS_INTRO_PRICE_KEY = "has_intro_price"
        const val PRODUCT_IDS_KEY = "product_ids"
        const val PURCHASE_STATUSES_KEY = "purchase_statuses"
        const val BILLING_RESPONSE_CODE = "billing_response_code"
        const val BILLING_DEBUG_MESSAGE = "billing_debug_message"
        const val PENDING_REQUEST_COUNT = "pending_request_count"
        const val REQUESTED_PRODUCT_IDS_KEY = "requested_product_ids"
        const val NOT_FOUND_PRODUCT_IDS_KEY = "not_found_product_ids"
        const val FOUND_PRODUCT_IDS_KEY = "found_product_ids"
        const val ERROR_MESSAGE_KEY = "error_message"
        const val ERROR_CODE_KEY = "error_code"
        const val CACHE_STATUS_KEY = "cache_status"
        const val FETCH_POLICY_KEY = "fetch_policy"
        const val HAD_UNSYNCED_PURCHASES_BEFORE_KEY = "had_unsynced_purchases_before"
        const val IS_RETRY = "is_retry"
        const val REQUEST_STATUS_KEY = "request_status"
        const val CONNECTION_ERROR_REASON_KEY = "connection_error_reason"
        const val CONNECTION_DURATION_MILLIS = "connection_duration_millis"
        const val REQUEST_TYPE = "request_type"
        const val BILLING_CLIENT_STATE = "billing_client_state"
        const val SETUP_CALLBACK_RECEIVED = "setup_callback_received"
        const val RECONNECTION_SCHEDULED = "reconnection_scheduled"
        const val RECONNECTION_DELAY_MILLIS = "reconnection_delay_millis"
        const val REASON = "reason"
        const val CLOSED = "closed"
    }

    private val commonProperties = if (appConfig.store == Store.PLAY_STORE) {
        mapOf(
            "play_store_version" to appConfig.playStoreVersionName,
            "play_services_version" to appConfig.playServicesVersionName,
        ).filterNotNullValues()
    } else {
        emptyMap()
    }

    var listener: DiagnosticsEventTrackerListener? = null

    /**
     * Applies the remote `diagnostics.enabled` setting, falling back to
     * [PurchasesConfiguration.Builder.diagnosticsEnabled] when the backend did not send one. The remote setting is
     * enabled only at the developer's request or with their explicit approval. Until this is called, events are
     * collected on disk but never synced. Disabling deletes the diagnostics file on the diagnostics thread, behind
     * any append already queued; enabling lets the listener sync whatever was collected while the decision was
     * pending.
     */
    fun applyRemoteCollectionSetting(remoteEnabled: Boolean?) {
        val enabled = remoteEnabled ?: enabledBySdkConfiguration
        val newState = if (enabled) CollectionState.ENABLED else CollectionState.DISABLED
        if (collectionState.getAndSet(newState) == newState) return
        debugLog {
            "Diagnostics collection ${if (enabled) "enabled" else "disabled"} " +
                "(remote setting: $remoteEnabled, SDK configuration: $enabledBySdkConfiguration)."
        }
        if (enabled) {
            listener?.onCollectionEnabled()
        } else {
            enqueue {
                verboseLog { "Diagnostics collection disabled. Deleting the diagnostics file." }
                diagnosticsHelper.resetDiagnosticsStatus()
            }
        }
    }

    @Suppress("LongParameterList")
    fun trackHttpRequestPerformed(
        host: String,
        endpoint: Endpoint,
        responseTime: Duration,
        wasSuccessful: Boolean,
        responseCode: Int,
        backendErrorCode: Int?,
        resultOrigin: HTTPResult.Origin?,
        verificationResult: SignatureVerificationResult,
        deviceClockOffset: Duration?,
        isRetry: Boolean,
        connectionErrorReason: ConnectionErrorReason?,
    ) {
        val eTagHit = resultOrigin == HTTPResult.Origin.CACHE
        trackEvent(
            eventName = DiagnosticsEntryName.HTTP_REQUEST_PERFORMED,
            properties = mapOf(
                HOST_KEY to host,
                ENDPOINT_NAME_KEY to endpoint.name,
                RESPONSE_TIME_MILLIS_KEY to responseTime.inWholeMilliseconds,
                SUCCESSFUL_KEY to wasSuccessful,
                RESPONSE_CODE_KEY to responseCode,
                BACKEND_ERROR_CODE_KEY to backendErrorCode,
                ETAG_HIT_KEY to eTagHit,
                VERIFICATION_RESULT_KEY to verificationResult.result.name,
                VERIFICATION_FAILURE_REASON_KEY to verificationResult.failureReason?.name,
                VERIFICATION_DEVICE_CLOCK_OFFSET_MINUTES_KEY to deviceClockOffset?.inWholeMinutes,
                IS_RETRY to isRetry,
                CONNECTION_ERROR_REASON_KEY to connectionErrorReason?.name,
            ).filterNotNullValues(),
        )
    }

    // region Google

    fun trackGoogleQueryProductDetailsRequest(
        requestedProductIds: Set<String>,
        productType: String,
        billingResponseCode: Int,
        billingDebugMessage: String,
        responseTime: Duration,
    ) {
        trackEvent(
            eventName = DiagnosticsEntryName.GOOGLE_QUERY_PRODUCT_DETAILS_REQUEST,
            properties = mapOf(
                REQUESTED_PRODUCT_IDS_KEY to requestedProductIds,
                PRODUCT_TYPE_QUERIED_KEY to productType,
                BILLING_RESPONSE_CODE to billingResponseCode,
                BILLING_DEBUG_MESSAGE to billingDebugMessage,
                RESPONSE_TIME_MILLIS_KEY to responseTime.inWholeMilliseconds,
            ),
        )
    }

    fun trackGoogleQueryPurchasesRequest(
        productType: String,
        billingResponseCode: Int,
        billingDebugMessage: String,
        responseTime: Duration,
        foundProductIds: List<String>,
    ) {
        trackEvent(
            eventName = DiagnosticsEntryName.GOOGLE_QUERY_PURCHASES_REQUEST,
            properties = mapOf(
                PRODUCT_TYPE_QUERIED_KEY to productType,
                BILLING_RESPONSE_CODE to billingResponseCode,
                BILLING_DEBUG_MESSAGE to billingDebugMessage,
                RESPONSE_TIME_MILLIS_KEY to responseTime.inWholeMilliseconds,
                FOUND_PRODUCT_IDS_KEY to foundProductIds,
            ),
        )
    }

    fun trackGoogleQueryPurchaseHistoryRequest(
        productType: String,
        billingResponseCode: Int,
        billingDebugMessage: String,
        responseTime: Duration,
    ) {
        trackEvent(
            eventName = DiagnosticsEntryName.GOOGLE_QUERY_PURCHASE_HISTORY_REQUEST,
            properties = mapOf(
                PRODUCT_TYPE_QUERIED_KEY to productType,
                BILLING_RESPONSE_CODE to billingResponseCode,
                BILLING_DEBUG_MESSAGE to billingDebugMessage,
                RESPONSE_TIME_MILLIS_KEY to responseTime.inWholeMilliseconds,
            ),
        )
    }

    fun trackGoogleConsumePurchaseRequest(
        billingResponseCode: Int,
        billingDebugMessage: String,
        responseTime: Duration,
    ) {
        trackEvent(
            eventName = DiagnosticsEntryName.GOOGLE_CONSUME_PURCHASE_REQUEST,
            properties = mapOf(
                BILLING_RESPONSE_CODE to billingResponseCode,
                BILLING_DEBUG_MESSAGE to billingDebugMessage,
                RESPONSE_TIME_MILLIS_KEY to responseTime.inWholeMilliseconds,
            ),
        )
    }

    fun trackGoogleBillingStartConnection() {
        trackEvent(
            eventName = DiagnosticsEntryName.GOOGLE_BILLING_START_CONNECTION,
            properties = emptyMap(),
        )
    }

    fun trackGoogleBillingSetupFinished(
        responseCode: Int,
        debugMessage: String,
        pendingRequestCount: Int,
        connectionDurationMillis: Long?,
    ) {
        trackEvent(
            eventName = DiagnosticsEntryName.GOOGLE_BILLING_SETUP_FINISHED,
            properties = buildMap {
                put(BILLING_RESPONSE_CODE, responseCode)
                put(BILLING_DEBUG_MESSAGE, debugMessage)
                put(PENDING_REQUEST_COUNT, pendingRequestCount)
                connectionDurationMillis?.let { put(CONNECTION_DURATION_MILLIS, it) }
            },
        )
    }

    fun trackGoogleInitialStorefrontLoad(successful: Boolean, responseTime: Duration) {
        trackEvent(
            eventName = DiagnosticsEntryName.GOOGLE_INITIAL_STOREFRONT_LOAD,
            properties = mapOf(
                SUCCESSFUL_KEY to successful,
                RESPONSE_TIME_MILLIS_KEY to responseTime.inWholeMilliseconds,
            ),
        )
    }

    fun trackGoogleBillingServiceDisconnected() {
        trackEvent(
            eventName = DiagnosticsEntryName.GOOGLE_BILLING_SERVICE_DISCONNECTED,
            properties = emptyMap(),
        )
    }

    fun trackGoogleBillingClientRetired(closed: Boolean) {
        trackEvent(
            eventName = DiagnosticsEntryName.GOOGLE_BILLING_CLIENT_RETIRED,
            properties = mapOf(REASON to "connection_timeout", CLOSED to closed),
        )
    }

    @Suppress("LongParameterList")
    fun trackGoogleBillingPendingRequestTimedOut(
        pendingRequestCount: Int,
        requestType: String,
        billingClientState: String,
        connectionDurationMillis: Long?,
        setupCallbackReceived: Boolean?,
        reconnectionDelayMillis: Long?,
    ) {
        trackEvent(
            eventName = DiagnosticsEntryName.GOOGLE_BILLING_PENDING_REQUEST_TIMED_OUT,
            properties = buildMap {
                // Count is measured after the timed-out request is removed.
                put(PENDING_REQUEST_COUNT, pendingRequestCount)
                put(REQUEST_TYPE, requestType)
                put(BILLING_CLIENT_STATE, billingClientState)
                connectionDurationMillis?.let { put(CONNECTION_DURATION_MILLIS, it) }
                setupCallbackReceived?.let { put(SETUP_CALLBACK_RECEIVED, it) }
                put(RECONNECTION_SCHEDULED, reconnectionDelayMillis != null)
                reconnectionDelayMillis?.let { put(RECONNECTION_DELAY_MILLIS, it) }
            },
        )
    }

    fun trackGooglePurchaseStarted(
        productId: String,
        oldProductId: String?,
        hasIntroTrial: Boolean?,
        hasIntroPrice: Boolean?,
    ) {
        trackEvent(
            eventName = DiagnosticsEntryName.GOOGLE_PURCHASE_STARTED,
            properties = mapOf(
                PRODUCT_ID_KEY to productId,
                OLD_PRODUCT_ID_KEY to oldProductId,
                HAS_INTRO_TRIAL_KEY to hasIntroTrial,
                HAS_INTRO_PRICE_KEY to hasIntroPrice,
            ).filterNotNullValues(),
        )
    }

    fun trackGooglePurchaseUpdateReceived(
        productIds: List<String>?,
        purchaseStatuses: List<String>?,
        billingResponseCode: Int,
        billingDebugMessage: String,
    ) {
        trackEvent(
            eventName = DiagnosticsEntryName.GOOGLE_PURCHASES_UPDATE_RECEIVED,
            properties = mapOf(
                PRODUCT_IDS_KEY to productIds,
                PURCHASE_STATUSES_KEY to purchaseStatuses,
                BILLING_RESPONSE_CODE to billingResponseCode,
                BILLING_DEBUG_MESSAGE to billingDebugMessage,
            ).filterNotNullValues(),
        )
    }

    // endregion

    // region Amazon

    fun trackAmazonQueryProductDetailsRequest(
        responseTime: Duration,
        wasSuccessful: Boolean,
        requestedProductIds: Set<String>,
    ) {
        trackEvent(
            eventName = DiagnosticsEntryName.AMAZON_QUERY_PRODUCT_DETAILS_REQUEST,
            properties = mapOf(
                SUCCESSFUL_KEY to wasSuccessful,
                RESPONSE_TIME_MILLIS_KEY to responseTime.inWholeMilliseconds,
                REQUESTED_PRODUCT_IDS_KEY to requestedProductIds,
            ),
        )
    }

    fun trackAmazonQueryPurchasesRequest(
        responseTime: Duration,
        wasSuccessful: Boolean,
        foundProductIds: List<String>?,
    ) {
        trackEvent(
            eventName = DiagnosticsEntryName.AMAZON_QUERY_PURCHASES_REQUEST,
            properties = mapOf(
                SUCCESSFUL_KEY to wasSuccessful,
                RESPONSE_TIME_MILLIS_KEY to responseTime.inWholeMilliseconds,
                FOUND_PRODUCT_IDS_KEY to foundProductIds,
            ).filterNotNullValues(),
        )
    }

    fun trackAmazonPurchaseAttempt(
        productId: String,
        requestStatus: String?,
        errorCode: Int?,
        errorMessage: String?,
        responseTime: Duration,
    ) {
        trackEvent(
            eventName = DiagnosticsEntryName.AMAZON_PURCHASE_ATTEMPT,
            properties = mapOf(
                PRODUCT_ID_KEY to productId,
                REQUEST_STATUS_KEY to requestStatus,
                ERROR_CODE_KEY to errorCode,
                ERROR_MESSAGE_KEY to errorMessage,
                RESPONSE_TIME_MILLIS_KEY to responseTime.inWholeMilliseconds,
            ).filterNotNullValues(),
        )
    }

    // endregion

    fun trackMaxEventsStoredLimitReached(useCurrentThread: Boolean = true) {
        val event = DiagnosticsEntry(
            name = DiagnosticsEntryName.MAX_EVENTS_STORED_LIMIT_REACHED,
            properties = commonProperties,
            diagnosticsSessionID = diagnosticsSessionID,
        )
        if (useCurrentThread) {
            trackEventInCurrentThread(event)
        } else {
            trackEvent(event)
        }
    }

    fun trackMaxDiagnosticsSyncRetriesReached() {
        trackEvent(
            eventName = DiagnosticsEntryName.MAX_DIAGNOSTICS_SYNC_RETRIES_REACHED,
            properties = emptyMap(),
        )
    }

    fun trackClearingDiagnosticsAfterFailedSync() {
        trackEvent(
            eventName = DiagnosticsEntryName.CLEARING_DIAGNOSTICS_AFTER_FAILED_SYNC,
            properties = emptyMap(),
        )
    }

    fun trackProductDetailsNotSupported(
        billingResponseCode: Int,
        billingDebugMessage: String,
    ) {
        trackEvent(
            eventName = DiagnosticsEntryName.PRODUCT_DETAILS_NOT_SUPPORTED,
            properties = mapOf(
                "play_store_version" to (appConfig.playStoreVersionName ?: ""),
                "play_services_version" to (appConfig.playServicesVersionName ?: ""),
                BILLING_RESPONSE_CODE to billingResponseCode,
                BILLING_DEBUG_MESSAGE to billingDebugMessage,
            ),
        )
    }

    fun trackCustomerInfoVerificationResultIfNeeded(
        customerInfo: CustomerInfo,
    ) {
        val verificationResult = customerInfo.entitlements.verification
        if (verificationResult == VerificationResult.NOT_REQUESTED) {
            return
        }
        trackEvent(
            eventName = DiagnosticsEntryName.CUSTOMER_INFO_VERIFICATION_RESULT,
            properties = mapOf(
                VERIFICATION_RESULT_KEY to verificationResult.name,
            ),
        )
    }

    // region Offline Entitlements

    fun trackEnteredOfflineEntitlementsMode() {
        trackEvent(
            eventName = DiagnosticsEntryName.ENTERED_OFFLINE_ENTITLEMENTS_MODE,
            properties = mapOf(),
        )
    }

    fun trackErrorEnteringOfflineEntitlementsMode(error: PurchasesError) {
        val reason = if (
            error.code == PurchasesErrorCode.UnsupportedError &&
            error.underlyingErrorMessage == OfflineEntitlementsStrings.OFFLINE_ENTITLEMENTS_UNSUPPORTED_INAPP_PURCHASES
        ) {
            "one_time_purchase_found"
        } else if (
            error.code == PurchasesErrorCode.CustomerInfoError &&
            error.underlyingErrorMessage == OfflineEntitlementsStrings.PRODUCT_ENTITLEMENT_MAPPING_REQUIRED
        ) {
            "no_entitlement_mapping_available"
        } else {
            "unknown"
        }
        trackEvent(
            eventName = DiagnosticsEntryName.ERROR_ENTERING_OFFLINE_ENTITLEMENTS_MODE,
            properties = mapOf(
                "offline_entitlement_error_reason" to reason,
                "error_message" to "${error.message} Underlying error: ${error.underlyingErrorMessage}",
            ),
        )
    }

    // endregion

    // region Get Offerings

    fun trackGetOfferingsStarted() {
        trackEvent(
            eventName = DiagnosticsEntryName.GET_OFFERINGS_STARTED,
            properties = emptyMap(),
        )
    }

    enum class CacheStatus {
        NOT_CHECKED,
        NOT_FOUND,
        STALE,
        VALID,
    }

    @Suppress("LongParameterList")
    fun trackGetOfferingsResult(
        requestedProductIds: Set<String>?,
        notFoundProductIds: Set<String>?,
        errorMessage: String?,
        errorCode: Int?,
        verificationResult: String?,
        cacheStatus: CacheStatus,
        responseTime: Duration,
    ) {
        trackEvent(
            eventName = DiagnosticsEntryName.GET_OFFERINGS_RESULT,
            properties = mapOf(
                REQUESTED_PRODUCT_IDS_KEY to requestedProductIds,
                NOT_FOUND_PRODUCT_IDS_KEY to notFoundProductIds,
                ERROR_MESSAGE_KEY to errorMessage,
                ERROR_CODE_KEY to errorCode,
                VERIFICATION_RESULT_KEY to verificationResult,
                CACHE_STATUS_KEY to cacheStatus.name,
                RESPONSE_TIME_MILLIS_KEY to responseTime.inWholeMilliseconds,
            ).filterNotNullValues(),
        )
    }

    // endregion

    // region Get Products

    fun trackGetProductsStarted(requestedProductIds: Set<String>) {
        trackEvent(
            eventName = DiagnosticsEntryName.GET_PRODUCTS_STARTED,
            properties = mapOf(
                REQUESTED_PRODUCT_IDS_KEY to requestedProductIds,
            ),
        )
    }

    fun trackGetProductsResult(
        requestedProductIds: Set<String>,
        notFoundProductIds: Set<String>,
        errorMessage: String?,
        errorCode: Int?,
        responseTime: Duration,
    ) {
        trackEvent(
            eventName = DiagnosticsEntryName.GET_PRODUCTS_RESULT,
            properties = mapOf(
                REQUESTED_PRODUCT_IDS_KEY to requestedProductIds,
                NOT_FOUND_PRODUCT_IDS_KEY to notFoundProductIds,
                ERROR_MESSAGE_KEY to errorMessage,
                ERROR_CODE_KEY to errorCode,
                RESPONSE_TIME_MILLIS_KEY to responseTime.inWholeMilliseconds,
            ).filterNotNullValues(),
        )
    }

    // endregion

    // region Sync purchases

    fun trackSyncPurchasesStarted() {
        trackEvent(
            eventName = DiagnosticsEntryName.SYNC_PURCHASES_STARTED,
            properties = emptyMap(),
        )
    }

    fun trackSyncPurchasesResult(
        errorCode: Int?,
        errorMessage: String?,
        responseTime: Duration,
    ) {
        trackEvent(
            eventName = DiagnosticsEntryName.SYNC_PURCHASES_RESULT,
            properties = mapOf(
                ERROR_CODE_KEY to errorCode,
                ERROR_MESSAGE_KEY to errorMessage,
                RESPONSE_TIME_MILLIS_KEY to responseTime.inWholeMilliseconds,
            ).filterNotNullValues(),
        )
    }

    // endregion Sync purchases

    // region Restore purchases

    fun trackRestorePurchasesStarted() {
        trackEvent(
            eventName = DiagnosticsEntryName.RESTORE_PURCHASES_STARTED,
            properties = emptyMap(),
        )
    }

    fun trackRestorePurchasesResult(
        errorCode: Int?,
        errorMessage: String?,
        responseTime: Duration,
    ) {
        trackEvent(
            eventName = DiagnosticsEntryName.RESTORE_PURCHASES_RESULT,
            properties = mapOf(
                ERROR_CODE_KEY to errorCode,
                ERROR_MESSAGE_KEY to errorMessage,
                RESPONSE_TIME_MILLIS_KEY to responseTime.inWholeMilliseconds,
            ).filterNotNullValues(),
        )
    }

    // endregion Restore purchases

    // region Get Customer Info

    fun trackGetCustomerInfoStarted() {
        trackEvent(
            eventName = DiagnosticsEntryName.GET_CUSTOMER_INFO_STARTED,
            properties = emptyMap(),
        )
    }

    @Suppress("LongParameterList")
    fun trackGetCustomerInfoResult(
        cacheFetchPolicy: CacheFetchPolicy,
        verificationResult: VerificationResult?,
        hadUnsyncedPurchasesBefore: Boolean?,
        errorMessage: String?,
        errorCode: Int?,
        responseTime: Duration,
    ) {
        trackEvent(
            eventName = DiagnosticsEntryName.GET_CUSTOMER_INFO_RESULT,
            properties = mapOf(
                FETCH_POLICY_KEY to cacheFetchPolicy.name,
                VERIFICATION_RESULT_KEY to verificationResult?.name,
                HAD_UNSYNCED_PURCHASES_BEFORE_KEY to hadUnsyncedPurchasesBefore,
                ERROR_MESSAGE_KEY to errorMessage,
                ERROR_CODE_KEY to errorCode,
                RESPONSE_TIME_MILLIS_KEY to responseTime.inWholeMilliseconds,
            ).filterNotNullValues(),
        )
    }

    // endregion Get Customer Info

    // region Purchase

    fun trackPurchaseStarted(productId: String, productType: ProductType) {
        trackEvent(
            eventName = DiagnosticsEntryName.PURCHASE_STARTED,
            properties = mapOf(
                PRODUCT_ID_KEY to productId,
                PRODUCT_TYPE_KEY to productType.diagnosticsName,
            ),
        )
    }

    @Suppress("LongParameterList")
    fun trackPurchaseResult(
        productId: String,
        productType: ProductType,
        errorCode: Int?,
        errorMessage: String?,
        responseTime: Duration,
        verificationResult: VerificationResult?,
    ) {
        trackEvent(
            eventName = DiagnosticsEntryName.PURCHASE_RESULT,
            properties = mapOf(
                PRODUCT_ID_KEY to productId,
                PRODUCT_TYPE_KEY to productType.diagnosticsName,
                ERROR_CODE_KEY to errorCode,
                ERROR_MESSAGE_KEY to errorMessage,
                RESPONSE_TIME_MILLIS_KEY to responseTime.inWholeMilliseconds,
                VERIFICATION_RESULT_KEY to verificationResult?.name,
            ).filterNotNullValues(),
        )
    }

    // endregion Purchase

    private fun trackEvent(eventName: DiagnosticsEntryName, properties: Map<String, Any>) {
        trackEvent(
            DiagnosticsEntry(
                name = eventName,
                properties = commonProperties + properties,
                diagnosticsSessionID = diagnosticsSessionID,
            ),
        )
    }

    @VisibleForTesting(otherwise = VisibleForTesting.PRIVATE)
    fun trackEvent(diagnosticsEntry: DiagnosticsEntry) {
        if (collectionState.get() == CollectionState.DISABLED) return
        if (!pendingEntryPermits.tryAcquire()) {
            verboseLog { "Too many pending diagnostics entries. Dropping entry: ${diagnosticsEntry.name}" }
            return
        }
        enqueue {
            try {
                clearDiagnosticsFileIfTooBig()
                trackEventInCurrentThread(diagnosticsEntry)
            } finally {
                pendingEntryPermits.release()
            }
        }
    }

    internal fun trackEventInCurrentThread(diagnosticsEntry: DiagnosticsEntry) {
        if (collectionState.get() == CollectionState.DISABLED) {
            verboseLog { "Diagnostics collection is disabled. Dropping entry: ${diagnosticsEntry.name}" }
            return
        }
        verboseLog { "Tracking diagnostics entry: $diagnosticsEntry" }
        try {
            diagnosticsFileHelper.appendEvent(diagnosticsEntry)
            listener?.onEventTracked()
        } catch (e: IOException) {
            verboseLog { "Error tracking diagnostics entry: $e" }
        }
    }

    private fun clearDiagnosticsFileIfTooBig() {
        if (diagnosticsFileHelper.isDiagnosticsFileTooBig()) {
            verboseLog { "Diagnostics file is too big. Deleting it." }
            diagnosticsHelper.resetDiagnosticsStatus()
            trackMaxEventsStoredLimitReached()
        }
    }

    private fun enqueue(command: () -> Unit) {
        diagnosticsDispatcher.enqueue(command = command)
    }
}

private val ProductType.diagnosticsName: String
    get() = when (this) {
        ProductType.SUBS -> "AUTO_RENEWABLE_SUBSCRIPTION"
        ProductType.INAPP -> "NON_SUBSCRIPTION"
        ProductType.UNKNOWN -> "UNKNOWN"
    }
