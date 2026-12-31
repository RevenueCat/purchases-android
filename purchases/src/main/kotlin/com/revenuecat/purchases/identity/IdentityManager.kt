package com.revenuecat.purchases.identity

import com.revenuecat.purchases.CustomerInfo
import com.revenuecat.purchases.InternalRevenueCatAPI
import com.revenuecat.purchases.PurchasesError
import com.revenuecat.purchases.PurchasesErrorCode
import com.revenuecat.purchases.PurchasesException
import com.revenuecat.purchases.VerificationResult
import com.revenuecat.purchases.common.AppConfig
import com.revenuecat.purchases.common.Backend
import com.revenuecat.purchases.common.Delay
import com.revenuecat.purchases.common.Dispatcher
import com.revenuecat.purchases.common.LogIntent
import com.revenuecat.purchases.common.caching.DeviceCache
import com.revenuecat.purchases.common.debugLog
import com.revenuecat.purchases.common.errorLog
import com.revenuecat.purchases.common.infoLog
import com.revenuecat.purchases.common.log
import com.revenuecat.purchases.common.networking.TokenAPI
import com.revenuecat.purchases.common.networking.TokenManager
import com.revenuecat.purchases.common.offerings.OfferingsCache
import com.revenuecat.purchases.common.offlineentitlements.OfflineEntitlementsManager
import com.revenuecat.purchases.common.remoteconfig.RemoteConfigManager
import com.revenuecat.purchases.common.safeResume
import com.revenuecat.purchases.common.safeResumeWithException
import com.revenuecat.purchases.common.verification.SignatureVerificationMode
import com.revenuecat.purchases.paywalls.PaywallAssetWarming
import com.revenuecat.purchases.strings.IdentityStrings
import com.revenuecat.purchases.subscriberattributes.SubscriberAttributesManager
import com.revenuecat.purchases.subscriberattributes.caching.SubscriberAttributesCache
import kotlinx.coroutines.suspendCancellableCoroutine
import java.util.UUID

@OptIn(InternalRevenueCatAPI::class)
@Suppress("TooManyFunctions", "LongParameterList")
internal class IdentityManager(
    private val appConfig: AppConfig,
    private val deviceCache: DeviceCache,
    private val subscriberAttributesCache: SubscriberAttributesCache,
    private val subscriberAttributesManager: SubscriberAttributesManager,
    private val offeringsCache: OfferingsCache,
    private val remoteConfigManager: RemoteConfigManager,
    private val backend: Backend,
    private val offlineEntitlementsManager: OfflineEntitlementsManager,
    private val dispatcher: Dispatcher,
    private val paywallAssetWarming: PaywallAssetWarming,
    private val tokenManager: TokenManager,
    private val tokenAPI: TokenAPI,
    private val uiPreviewMode: Boolean = false,
) {
    companion object {
        private val anonymousIdRegex = "^\\\$RCAnonymousID:([a-f0-9]{32})$".toRegex()
        internal const val UI_PREVIEW_MODE_APP_USER_ID = "\$RC_PREVIEW_MODE_USER"

        fun isUserIDAnonymous(appUserID: String): Boolean {
            return anonymousIdRegex.matches(appUserID)
        }

        // The one error for a result dropped because the identity changed during the request. Recognized by
        // reference: its code also covers backend request-already-in-progress failures, which are real failures.
        internal val identityChangedError = PurchasesError(
            PurchasesErrorCode.OperationAlreadyInProgressError,
            IdentityStrings.IAM_IDENTITY_CHANGED_DURING_REQUEST,
        )

        fun isIdentityChangedError(error: PurchasesError): Boolean = error === identityChangedError
    }

    @Volatile
    private var identityChangeListener: (() -> Unit)? = null

    /** Told, on the committing thread, each time the current user changes after [configure]. */
    fun setIdentityChangeListener(listener: (() -> Unit)?) {
        identityChangeListener = listener
    }

    val currentAppUserID: String
        get() = deviceCache.getCachedAppUserID() ?: ""

    // region Public functions

    @Synchronized
    fun configure(
        appUserID: String?,
    ) {
        val appUserIDToUse = when {
            uiPreviewMode -> {
                log(LogIntent.USER) { IdentityStrings.CONFIGURING_WITH_PREVIEW_MODE_USER_ID }
                UI_PREVIEW_MODE_APP_USER_ID
            }
            appUserID.isNullOrBlank() -> {
                if (appUserID?.isBlank() == true) {
                    log(LogIntent.WARNING) { IdentityStrings.EMPTY_APP_USER_ID_WILL_BECOME_ANONYMOUS }
                }
                deviceCache.getCachedAppUserID()
                    ?: deviceCache.getLegacyCachedAppUserID()
                    ?: generateRandomID()
            }
            else -> {
                val cachedAppUserID = deviceCache.getCachedAppUserID() ?: deviceCache.getLegacyCachedAppUserID()
                if (cachedAppUserID != null && appUserID != cachedAppUserID) {
                    log(LogIntent.WARNING) { IdentityStrings.CONFIGURED_APP_USER_ID_DIFFERS_FROM_CACHED }
                }
                appUserID
            }
        }
        log(LogIntent.USER) { IdentityStrings.IDENTIFYING_APP_USER_ID.format(appUserIDToUse) }

        val cacheEditor = deviceCache.startEditing()
        deviceCache.cacheAppUserID(appUserIDToUse, cacheEditor)
        subscriberAttributesCache.cleanUpSubscriberAttributeCache(appUserIDToUse, cacheEditor)
        invalidateETagCacheIfNeeded(appUserIDToUse)
        cacheEditor.apply()

        enqueue {
            deviceCache.cleanupOldAttributionData()
        }
    }

    suspend fun aliasCurrentUserIdTo(
        oldAppUserID: String,
    ) {
        val newAppUserID = currentAppUserID
        return suspendCancellableCoroutine { continuation ->
            backend.aliasUsers(
                oldAppUserID = oldAppUserID,
                newAppUserID = newAppUserID,
                onSuccessHandler = {
                    // Cache wipe runs unconditionally: the backend alias has already committed
                    // server-side, so local caches must be cleared to stay consistent even if
                    // the caller cancelled mid-flight. safeResume then no-ops if cancelled.
                    synchronized(this@IdentityManager) {
                        log(LogIntent.USER) {
                            IdentityStrings.ALIAS_OLD_USER_ID_TO_CURRENT_SUCCESSFUL.format(oldAppUserID, newAppUserID)
                        }
                        clearRemoteConfigThenOfferingsCaches(newAppUserID)
                        deviceCache.clearCustomerInfoCache(newAppUserID)
                        // The active user may have changed while the alias was in flight.
                        offlineEntitlementsManager.resetOfflineCustomerInfoCache(oldAppUserID)
                        offlineEntitlementsManager.resetOfflineCustomerInfoCache(newAppUserID)
                    }
                    continuation.safeResume(Unit)
                },
                onErrorHandler = { error ->
                    continuation.safeResumeWithException(PurchasesException(error))
                },
            )
        }
    }

    fun logIn(
        newAppUserID: String,
        onSuccess: (CustomerInfo, Boolean) -> Unit,
        onError: (PurchasesError) -> Unit,
    ) {
        if (currentAppUserID == UI_PREVIEW_MODE_APP_USER_ID ||
            newAppUserID == UI_PREVIEW_MODE_APP_USER_ID
        ) {
            onError(
                PurchasesError(
                    PurchasesErrorCode.UnsupportedError,
                    IdentityStrings.OPERATION_NOT_SUPPORTED_IN_PREVIEW_MODE,
                ).also { errorLog(it) },
            )
            return
        }

        if (newAppUserID.isBlank()) {
            onError(
                PurchasesError(
                    PurchasesErrorCode.InvalidAppUserIdError,
                    IdentityStrings.LOG_IN_ERROR_MISSING_APP_USER_ID,
                ).also { errorLog(it) },
            )
            return
        }

        log(LogIntent.USER) { IdentityStrings.LOGGING_IN.format(currentAppUserID, newAppUserID) }
        val oldAppUserID = currentAppUserID
        subscriberAttributesManager.synchronizeSubscriberAttributesForAllUsers(
            newAppUserID,
            Delay.jitterOnlyIfInBackground(appConfig.isAppBackgrounded),
        ) {
            backend.logIn(
                oldAppUserID,
                newAppUserID,
                { customerInfo, created ->
                    synchronized(this@IdentityManager) {
                        log(LogIntent.USER) {
                            IdentityStrings.LOG_IN_SUCCESSFUL.format(newAppUserID, created)
                        }
                        deviceCache.clearCachesForAppUserID(oldAppUserID)
                        clearRemoteConfigThenOfferingsCaches(newAppUserID)
                        subscriberAttributesCache.clearSubscriberAttributesIfSyncedForSubscriber(oldAppUserID)

                        commitAppUserID(newAppUserID)
                        deviceCache.cacheCustomerInfo(newAppUserID, customerInfo)
                        copySubscriberAttributesToNewUserIfOldIsAnonymous(oldAppUserID, newAppUserID)
                        // after the copy, so copied attributes are reconciled with the server's like any others
                        subscriberAttributesManager.mergeAttributes(customerInfo, newAppUserID)
                        clearPaywallWebViewStorageIfUserChanged(oldAppUserID, newAppUserID)
                        offlineEntitlementsManager.resetOfflineCustomerInfoCache(appUserId = null)
                    }
                    onSuccess(customerInfo, created)
                },
                onError,
            )
        }
    }

    /**
     * Logs in with [identity] through IAM, then switches to the app user ID the server assigned and fetches
     * its [CustomerInfo]. [onSuccess] receives that app user ID. A replacing login requires an anonymous current
     * user, and fails with [PurchasesErrorCode.UnsupportedError] otherwise.
     */
    fun logIn(
        identity: Identity,
        linking: IdentityLinking,
        onSuccess: (customerInfo: CustomerInfo, appUserID: String) -> Unit,
        onError: (PurchasesError) -> Unit,
    ) {
        if (currentAppUserID == UI_PREVIEW_MODE_APP_USER_ID) {
            onError(
                PurchasesError(
                    PurchasesErrorCode.UnsupportedError,
                    IdentityStrings.OPERATION_NOT_SUPPORTED_IN_PREVIEW_MODE,
                ).also { errorLog(it) },
            )
            return
        }
        if (!tokenManager.enabled) {
            onError(PurchasesError(PurchasesErrorCode.ConfigurationError, "IAM login is not enabled."))
            return
        }
        // Linking and the anonymous checks read the current user's ID token.
        afterTokensLoad(onError) {
            if (linking == IdentityLinking.REPLACE && !currentUserIsAnonymous()) {
                val error = PurchasesError(
                    PurchasesErrorCode.UnsupportedError,
                    IdentityStrings.IAM_LOG_IN_CALLED_ON_IDENTIFIED_USER,
                )
                onError(error.also { errorLog(it) })
                return@afterTokensLoad
            }
            logInThroughIAM(identity, linking, onSuccess, onError)
        }
    }

    private fun logInThroughIAM(
        identity: Identity,
        linking: IdentityLinking,
        onSuccess: (customerInfo: CustomerInfo, appUserID: String) -> Unit,
        onError: (PurchasesError) -> Unit,
    ) {
        val oldAppUserID = currentAppUserID
        log(LogIntent.USER) { IdentityStrings.IAM_LOGGING_IN.format(oldAppUserID, identity.identitySource) }
        subscriberAttributesManager.synchronizeSubscriberAttributesForAllUsers(
            oldAppUserID,
            Delay.jitterOnlyIfInBackground(appConfig.isAppBackgrounded),
        ) {
            tokenAPI.logIn(
                oldAppUserID,
                identity,
                linking,
                onSuccess = { newAppUserID ->
                    if (switchToIAMUserIfStillCurrent(oldAppUserID, newAppUserID)) {
                        log(LogIntent.USER) { IdentityStrings.IAM_LOG_IN_SUCCESSFUL.format(newAppUserID) }
                        fetchCustomerInfo(newAppUserID, onSuccess, onError)
                    } else {
                        onError(identityChangedError)
                    }
                },
                onError = onError,
            )
        }
    }

    fun switchUser(newAppUserID: String) {
        if (currentAppUserID == UI_PREVIEW_MODE_APP_USER_ID ||
            newAppUserID == UI_PREVIEW_MODE_APP_USER_ID
        ) {
            errorLog(
                PurchasesError(
                    PurchasesErrorCode.UnsupportedError,
                    IdentityStrings.OPERATION_NOT_SUPPORTED_IN_PREVIEW_MODE,
                ),
            )
            return
        }
        debugLog { IdentityStrings.SWITCHING_USER.format(newAppUserID) }
        resetAndSaveUserID(newAppUserID)
    }

    fun logOut(completion: ((PurchasesError?) -> Unit)) {
        if (currentAppUserID == UI_PREVIEW_MODE_APP_USER_ID) {
            completion(
                PurchasesError(
                    PurchasesErrorCode.UnsupportedError,
                    IdentityStrings.OPERATION_NOT_SUPPORTED_IN_PREVIEW_MODE,
                ).also { errorLog(it) },
            )
            return
        }
        // The anonymous check and the revoke both read tokens; before the load they'd see none.
        afterTokensLoad(completion) { logOutAfterTokensLoad(completion) }
    }

    @Synchronized
    private fun logOutAfterTokensLoad(completion: (PurchasesError?) -> Unit) {
        if (currentUserIsAnonymous()) {
            log(LogIntent.RC_ERROR) { IdentityStrings.LOG_OUT_CALLED_ON_ANONYMOUS_USER }
            completion(PurchasesError(PurchasesErrorCode.LogOutWithAnonymousUserError))
            return
        }
        val oldAppUserID = currentAppUserID
        subscriberAttributesManager.synchronizeSubscriberAttributesForAllUsers(
            oldAppUserID,
            Delay.jitterOnlyIfInBackground(appConfig.isAppBackgrounded),
        ) {
            if (tokenManager.enabled) {
                logOutThroughIAM(oldAppUserID, completion)
            } else {
                resetAndSaveUserID(generateRandomID())
                log(LogIntent.USER) { IdentityStrings.LOG_OUT_SUCCESSFUL }
                completion(null)
            }
        }
    }

    @Synchronized
    fun currentUserIsAnonymous(): Boolean {
        val isLegacyAnonymousAppUserID =
            deviceCache.getCachedAppUserID() == deviceCache.getLegacyCachedAppUserID()
        return isAnonymous(currentAppUserID) || isLegacyAnonymousAppUserID
    }

    /**
     * Calls [callback] with whether the current user needs an IAM login, once that can be known: right away when
     * IAM is disabled, otherwise after the token cache load (`false` if storage is unavailable). Never evaluated
     * before the load, since a missing token is indistinguishable from an unloaded cache.
     */
    fun checkIAMLoginNeeded(callback: (needed: Boolean) -> Unit) {
        if (!tokenManager.enabled) {
            callback(false)
            return
        }
        tokenManager.onLoadFinished { loaded -> callback(loaded && needsIAMLogin()) }
    }

    /**
     * Whether the current user needs an IAM login, from the tokens as they are now. Only meaningful once
     * [checkIAMLoginNeeded] has answered, for re-checking that answer when acting on it later.
     */
    fun needsIAMLogin(): Boolean =
        tokenManager.enabled && currentUserIsAnonymous() && !tokenManager.hasCurrentAccessToken(currentAppUserID)

    // endregion

    // region Private functions

    /**
     * Switches to [newAppUserID] only if [oldAppUserID] is still current, so a late IAM result can't undo an
     * identity change made meanwhile. IAM paths aren't user-specific, so the URL-keyed ETag cache goes too.
     */
    @Synchronized
    private fun switchToIAMUserIfStillCurrent(oldAppUserID: String, newAppUserID: String): Boolean {
        if (currentAppUserID != oldAppUserID) return false
        deviceCache.clearCachesForAppUserID(oldAppUserID)
        clearRemoteConfigThenOfferingsCaches(newAppUserID)
        subscriberAttributesCache.clearSubscriberAttributesIfSyncedForSubscriber(oldAppUserID)
        commitAppUserID(newAppUserID)
        copySubscriberAttributesToNewUserIfOldIsAnonymous(oldAppUserID, newAppUserID)
        clearPaywallWebViewStorageIfUserChanged(oldAppUserID, newAppUserID)
        offlineEntitlementsManager.resetOfflineCustomerInfoCache(appUserId = null)
        backend.clearCaches()
        return true
    }

    /**
     * Revokes the current user's tokens, then logs in anonymously; the server assigns the new app user ID.
     * A revocation failure changes nothing. If the anonymous login then fails, the user falls back to a local
     * anonymous ID with no tokens, which [checkIAMLoginNeeded] reports on the next foreground; that still counts
     * as a successful logout, since the identity did change. Neither happens if the identity changed while the
     * requests were in flight.
     */
    private fun logOutThroughIAM(oldAppUserID: String, completion: (PurchasesError?) -> Unit) {
        // A login or switchUser finished during the attribute sync: that user isn't the one logging out.
        if (currentAppUserID != oldAppUserID) {
            completion(identityChangedError)
            return
        }
        tokenAPI.revokeTokens(
            oldAppUserID,
            onSuccess = {
                tokenAPI.logIn(
                    oldAppUserID,
                    Identity.anonymous,
                    IdentityLinking.REPLACE,
                    onSuccess = { newAppUserID ->
                        if (switchToIAMUserIfStillCurrent(oldAppUserID, newAppUserID)) {
                            log(LogIntent.USER) { IdentityStrings.LOG_OUT_SUCCESSFUL }
                            completion(null)
                        } else {
                            completion(identityChangedError)
                        }
                    },
                    onError = { error ->
                        val fellBack = synchronized(this@IdentityManager) {
                            (currentAppUserID == oldAppUserID).also {
                                if (it) resetAndSaveUserID(generateRandomID())
                            }
                        }
                        if (fellBack) {
                            log(LogIntent.WARNING) {
                                IdentityStrings.IAM_LOG_OUT_ANONYMOUS_LOGIN_FAILED.format(error)
                            }
                            log(LogIntent.USER) { IdentityStrings.LOG_OUT_SUCCESSFUL }
                            completion(null)
                        } else {
                            completion(identityChangedError)
                        }
                    },
                )
            },
            onError = completion,
        )
    }

    /**
     * Runs [action] once the token cache has loaded, since IAM state read before then looks empty: a missing
     * token or ID token would be mistaken for none stored. Runs it right away when IAM is disabled, and fails
     * through [onError] if token storage is unavailable.
     */
    private fun afterTokensLoad(onError: (PurchasesError) -> Unit, action: () -> Unit) {
        if (!tokenManager.enabled) {
            action()
            return
        }
        tokenManager.onLoadFinished { loaded ->
            if (loaded) {
                action()
            } else {
                onError(
                    PurchasesError(PurchasesErrorCode.UnknownError, IdentityStrings.IAM_TOKEN_STORAGE_UNAVAILABLE)
                        .also { errorLog(it) },
                )
            }
        }
    }

    private fun fetchCustomerInfo(
        appUserID: String,
        onSuccess: (CustomerInfo, String) -> Unit,
        onError: (PurchasesError) -> Unit,
    ) {
        backend.getCustomerInfo(
            appUserID,
            appConfig.isAppBackgrounded,
            onSuccess = { customerInfo ->
                // Like the switch itself: a result for a user who's no longer current must have no effect.
                val stillCurrent = synchronized(this@IdentityManager) {
                    (currentAppUserID == appUserID).also {
                        if (it) {
                            deviceCache.cacheCustomerInfo(appUserID, customerInfo)
                            subscriberAttributesManager.mergeAttributes(customerInfo, appUserID)
                        }
                    }
                }
                if (stillCurrent) onSuccess(customerInfo, appUserID) else onError(identityChangedError)
            },
            onError = { error, _ -> onError(error) },
        )
    }

    /**
     * Clears the remote-config caches and then the offerings cache on an identity change, always in this
     * order. The order is load-bearing: [remoteConfigManager]'s clearCache synchronously invalidates the
     * in-memory workflow / ui_config caches, whereas clearing the offerings cache makes the current offering
     * null. If offerings were cleared first, a concurrent getOfferings / paywall present in the gap would see
     * no current offering (so WorkflowsConfigProvider.isWarmForCurrentOffering reports "warm") and the
     * memory-first reads would serve the previous user's per-user config (app_user_id / enrolled_variants).
     * Clearing remote config first drops those caches so no stale read is possible. Callers already hold the
     * [IdentityManager] monitor.
     */
    private fun clearRemoteConfigThenOfferingsCaches(newAppUserID: String) {
        remoteConfigManager.clearCache(newAppUserID)
        offeringsCache.clearCache()
    }

    // Server-assigned anonymous IDs needn't match the regex. When there's an ID token, it decides: a cached
    // CustomerInfo can be stale after linking. The cache only covers having no ID token (or none loaded yet).
    private fun isAnonymous(appUserID: String): Boolean = when {
        isUserIDAnonymous(appUserID) -> true
        tokenManager.currentIdentitySources(appUserID) != null -> tokenManager.isCurrentIdentityAnonymous(appUserID)
        else -> tokenManager.enabled && deviceCache.getCachedCustomerInfo(appUserID)?.allIdentitiesAreAnonymous == true
    }

    // Anonymous is exempt: signing in mid-flow is the multipage paywall case, same customer either side.
    private fun clearPaywallWebViewStorageIfUserChanged(oldAppUserID: String, newAppUserID: String) {
        if (oldAppUserID != newAppUserID && !isAnonymous(oldAppUserID)) {
            paywallAssetWarming.clearWebViewStorage()
        }
    }

    private fun copySubscriberAttributesToNewUserIfOldIsAnonymous(oldAppUserId: String, newAppUserId: String) {
        if (isAnonymous(oldAppUserId)) {
            subscriberAttributesManager.copyUnsyncedSubscriberAttributes(oldAppUserId, newAppUserId)
        }
    }

    private fun invalidateETagCacheIfNeeded(
        appUserID: String,
    ) {
        if (backend.verificationMode == SignatureVerificationMode.Disabled) {
            return
        }
        val cachedCustomerInfo = deviceCache.getCachedCustomerInfo(appUserID)
        if (shouldInvalidateETagCache(cachedCustomerInfo)) {
            infoLog { IdentityStrings.INVALIDATING_CACHED_ETAG_CACHE }
            backend.clearCaches()
        }
    }

    @Suppress("UnusedPrivateMember", "FunctionOnlyReturningConstant")
    private fun shouldInvalidateETagCache(customerInfo: CustomerInfo?): Boolean {
        return customerInfo != null &&
            customerInfo.entitlements.verification == VerificationResult.NOT_REQUESTED &&
            backend.verificationMode != SignatureVerificationMode.Disabled
    }

    private fun generateRandomID(): String {
        return "\$RCAnonymousID:" + UUID.randomUUID().toString().lowercase().replace("-", "")
            .also {
                log(LogIntent.USER) { IdentityStrings.SETTING_NEW_ANON_ID }
            }
    }

    @Synchronized
    private fun resetAndSaveUserID(newUserID: String) {
        clearPaywallWebViewStorageIfUserChanged(currentAppUserID, newUserID)
        deviceCache.clearCachesForAppUserID(currentAppUserID)
        clearRemoteConfigThenOfferingsCaches(newUserID)
        subscriberAttributesCache.clearSubscriberAttributesIfSyncedForSubscriber(currentAppUserID)
        offlineEntitlementsManager.resetOfflineCustomerInfoCache(appUserId = null)
        commitAppUserID(newUserID)
        backend.clearCaches()
    }

    private fun commitAppUserID(newAppUserID: String) {
        deviceCache.cacheAppUserID(newAppUserID)
        identityChangeListener?.invoke()
    }

    @Synchronized
    private fun enqueue(command: () -> Unit) {
        dispatcher.enqueue({ command() }, Delay.NONE)
    }

    // endregion
}
