package com.revenuecat.purchases.identity

import com.revenuecat.purchases.InternalRevenueCatAPI
import com.revenuecat.purchases.PurchasesConfiguration
import java.lang.ref.WeakReference

/**
 * Enables IAM when passed to [PurchasesConfiguration.Builder.authenticationConfiguration]: the SDK prefers
 * token-based user sessions for talking to the server, and [Authentication.logIn] becomes available. Without one,
 * IAM is disabled.
 *
 * Create one with [Builder], set any values you need, and pass it while building the [PurchasesConfiguration]:
 *
 * ```kotlin
 * val authConfiguration = AuthenticationConfiguration.Builder()
 *     .delegate(authenticationDelegate)
 *     .build()
 *
 * Purchases.configure(
 *     PurchasesConfiguration.Builder(context, apiKey)
 *         .authenticationConfiguration(authConfiguration)
 *         .build()
 * )
 * ```
 *
 * All values are optional; `AuthenticationConfiguration.Builder().build()` is enough to enable IAM.
 */
@InternalRevenueCatAPI
public class AuthenticationConfiguration private constructor(
    delegate: AuthenticationDelegate?,
) {

    // Not @Poko: the delegate is held weakly, and Poko would compare the WeakReference rather than the delegate.
    private val delegateReference: WeakReference<AuthenticationDelegate>? = delegate?.let { WeakReference(it) }

    /**
     * Set as [Authentication.delegate] when the SDK is configured. Setting it here, instead of after configuring,
     * means the delegate is in place before the SDK performs any authenticated requests.
     *
     * Like [Authentication.delegate], the delegate is held weakly: keep your own reference to it.
     */
    public val delegate: AuthenticationDelegate?
        get() = delegateReference?.get()

    override fun equals(other: Any?): Boolean =
        other is AuthenticationConfiguration && other.delegate === delegate

    // The delegate is left out: it can be collected while this is in a hashed collection, changing its hash.
    override fun hashCode(): Int = AuthenticationConfiguration::class.hashCode()

    override fun toString(): String = "AuthenticationConfiguration(delegate=$delegate)"

    public class Builder {

        private var delegate: AuthenticationDelegate? = null

        /** See [AuthenticationConfiguration.delegate]. */
        public fun delegate(delegate: AuthenticationDelegate?): Builder = apply {
            this.delegate = delegate
        }

        public fun build(): AuthenticationConfiguration = AuthenticationConfiguration(delegate)
    }
}
