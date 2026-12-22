package com.revenuecat.purchases.identity

import com.revenuecat.purchases.CustomerInfo
import com.revenuecat.purchases.InternalRevenueCatAPI
import com.revenuecat.purchases.PurchasesError
import com.revenuecat.purchases.PurchasesErrorCode
import com.revenuecat.purchases.PurchasesException
import com.revenuecat.purchases.common.networking.TokenManager
import com.revenuecat.purchases.common.safeResume
import com.revenuecat.purchases.common.safeResumeWithException
import com.revenuecat.purchases.interfaces.ReceiveCustomerInfoCallback
import kotlinx.coroutines.CancellableContinuation
import kotlinx.coroutines.suspendCancellableCoroutine
import java.util.concurrent.atomic.AtomicBoolean

/**
 * IAM login and logout for other RevenueCat SDKs, reached through `Purchases.sharedInstance.authentication`.
 * Mirrors iOS's `Authentication`. With IAM disabled, [logIn] fails with
 * [PurchasesErrorCode.ConfigurationError] and makes no request.
 */
@InternalRevenueCatAPI
public class Authentication internal constructor(
    private val reporter: AuthenticationReporter,
    private val tokenManager: TokenManager,
    private val currentAppUserID: () -> String,
    private val flows: IdentityFlows,
    private val customEntitlementComputation: Boolean,
    private val mainDispatch: (() -> Unit) -> Unit,
) {

    private val isOperationInProgress = AtomicBoolean(false)

    /**
     * Hears about authentication errors no explicit call reports, and access-token changes. Held weakly:
     * keep your own reference to it.
     */
    public var delegate: AuthenticationDelegate?
        get() = reporter.delegate
        set(value) {
            reporter.delegate = value
        }

    /** The current user's access token, if there is one and the token cache has loaded. */
    public val currentAccessToken: String?
        get() = tokenManager.currentAccessToken(currentAppUserID())

    /**
     * Logs in with [identity], moving from an anonymous identity to it. Fails with
     * [PurchasesErrorCode.UnsupportedError] if the current identity isn't anonymous: to add an identity to the
     * current one, use [linkIdentity], and to switch to another identity, [logOut] first. [callback] gets the new
     * user's [CustomerInfo] on the main thread.
     */
    public fun logIn(identity: Identity, callback: ReceiveCustomerInfoCallback) {
        performExclusively(callback) { flows.logIn(identity, IdentityLinking.REPLACE, it) }
    }

    /**
     * Logs in with [identity], linking it to the current identity. Use it to keep the current user's purchases and
     * data when they sign in with another identity, such as an anonymous user creating an account. To replace the
     * current identity instead, use [logIn]. [callback] gets the user's [CustomerInfo] on the main thread.
     * An anonymous [identity] can't be linked: it fails with [PurchasesErrorCode.UnsupportedError].
     */
    public fun linkIdentity(identity: Identity, callback: ReceiveCustomerInfoCallback) {
        if (identity.authToken == IdentityAuthToken.Anonymous) {
            val error = PurchasesError(PurchasesErrorCode.UnsupportedError, "An anonymous identity can't be linked.")
            mainDispatch { callback.onError(error) }
            return
        }
        performExclusively(callback) { flows.logIn(identity, IdentityLinking.LINK, it) }
    }

    /**
     * Logs the current user out, reverting to an anonymous user. [callback] gets that user's [CustomerInfo] on the
     * main thread.
     */
    public fun logOut(callback: ReceiveCustomerInfoCallback? = null) {
        if (customEntitlementComputation) {
            val error = PurchasesError(
                PurchasesErrorCode.UnsupportedError,
                "Logging out isn't available in custom entitlement computation mode.",
            )
            mainDispatch { callback?.onError(error) }
            return
        }
        performExclusively(callback) { flows.logOut(it) }
    }

    /**
     * Coroutine version of [logIn]. Cancelling stops the wait, not the login: it still completes, and the
     * identity still changes.
     *
     * @throws PurchasesException with the login's error.
     */
    @JvmSynthetic
    @Throws(PurchasesException::class)
    public suspend fun awaitLogIn(identity: Identity): CustomerInfo =
        suspendCancellableCoroutine { continuation -> logIn(identity, resuming(continuation)) }

    /**
     * Coroutine version of [linkIdentity]. Cancelling stops the wait, not the login: it still completes,
     * and the identities are still linked.
     *
     * @throws PurchasesException with the login's error.
     */
    @JvmSynthetic
    @Throws(PurchasesException::class)
    public suspend fun awaitLinkIdentity(identity: Identity): CustomerInfo =
        suspendCancellableCoroutine { continuation -> linkIdentity(identity, resuming(continuation)) }

    /**
     * Coroutine version of [logOut]. Cancelling stops the wait, not the logout.
     *
     * @throws PurchasesException with the logout's error.
     */
    @JvmSynthetic
    @Throws(PurchasesException::class)
    public suspend fun awaitLogOut(): CustomerInfo =
        suspendCancellableCoroutine { continuation -> logOut(resuming(continuation)) }

    private fun resuming(continuation: CancellableContinuation<CustomerInfo>) =
        object : ReceiveCustomerInfoCallback {
            override fun onReceived(customerInfo: CustomerInfo) = continuation.safeResume(customerInfo)
            override fun onError(error: PurchasesError) =
                continuation.safeResumeWithException(PurchasesException(error))
        }

    /** Runs [operation] unless another [logIn], [linkIdentity] or [logOut] is in progress, failing [callback] if so. */
    private fun performExclusively(
        callback: ReceiveCustomerInfoCallback?,
        operation: (ReceiveCustomerInfoCallback) -> Unit,
    ) {
        if (!isOperationInProgress.compareAndSet(false, true)) {
            val error = PurchasesError(
                PurchasesErrorCode.OperationAlreadyInProgressError,
                "Another logIn, linkIdentity or logOut is in progress.",
            )
            mainDispatch { callback?.onError(error) }
            return
        }
        reporter.userInitiatedStarted()
        operation(finishing(callback))
    }

    // Results go to the main thread whatever thread the flow finished on; mainDispatch runs inline when already there.
    // The operation ends before the caller hears back, so its callback can start the next one.
    private fun finishing(callback: ReceiveCustomerInfoCallback?) = object : ReceiveCustomerInfoCallback {
        override fun onReceived(customerInfo: CustomerInfo) {
            reporter.userInitiatedFinished()
            isOperationInProgress.set(false)
            mainDispatch { callback?.onReceived(customerInfo) }
        }

        override fun onError(error: PurchasesError) {
            reporter.userInitiatedFinished()
            isOperationInProgress.set(false)
            mainDispatch { callback?.onError(error) }
        }
    }

    /** The orchestrator-level login and logout, so listeners, offerings and remote config follow the switch. */
    internal interface IdentityFlows {
        fun logIn(identity: Identity, linking: IdentityLinking, callback: ReceiveCustomerInfoCallback)
        fun logOut(callback: ReceiveCustomerInfoCallback)
    }
}
