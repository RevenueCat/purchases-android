package com.revenuecat.purchases.iam

import com.revenuecat.purchases.CacheFetchPolicy
import com.revenuecat.purchases.PurchasesError
import com.revenuecat.purchases.PurchasesErrorCode
import okhttp3.mockwebserver.MockResponse
import org.assertj.core.api.Assertions.assertThat
import org.json.JSONObject
import org.junit.Test
import java.util.concurrent.CopyOnWriteArrayList

/** Scenario 5: a 401 refreshes the access token and retries; failures reach the delegate. */
internal class IAMRefreshEndToEndTest : IAMEndToEndTest() {

    @Test
    fun `a 401 refreshes the token, retries once and publishes the new token`() {
        configure()
        foregroundAndBootstrap()
        val user = currentAppUserID
        val oldToken = delegate.tokens.single()!!
        backend.expire(oldToken)

        val result = awaitCustomerInfo { purchases.getCustomerInfo(CacheFetchPolicy.FETCH_CURRENT, it) }
        awaitQuiet()

        assertThat(result.isSuccess).isTrue()
        val refresh = backend.requests("/auth/token").single()
        assertThat(refresh.authorization).isEqualTo("Bearer $API_KEY")
        assertThat(refresh.body?.getString("refresh_token")).isEqualTo(issuedRefreshToken(0))
        val fetches = backend.requests("/v1/customer").takeLast(2)
        assertThat(fetches.map { it.bearerToken }).containsExactly(oldToken, delegate.tokens.last())
        assertThat(delegate.tokens.map { backend.ownerOf(it) }).containsExactly(user, user)
        assertThat(purchases.authentication.currentAccessToken).isNotEqualTo(oldToken)
    }

    @Test
    fun `several requests failing with the same expired token refresh once`() {
        configure()
        foregroundAndBootstrap()
        backend.expire(delegate.tokens.single()!!)
        val errors = CopyOnWriteArrayList<PurchasesError?>()

        purchases.getCustomerInfo(CacheFetchPolicy.FETCH_CURRENT, recordingCallback { errors.add(it.purchasesError) })
        purchases.getOfferings(offeringsCallback { errors.add(it) })
        purchases.syncAttributesAndOfferingsIfNeeded(syncCallback { errors.add(it) })
        awaitUntil("all three results") { errors.size == CALLS }
        awaitQuiet()

        assertThat(errors).containsOnlyNulls()
        assertThat(backend.requests("/auth/token")).hasSize(1)
    }

    @Test
    fun `a failed refresh reaches the delegate and fails the request`() {
        configure()
        foregroundAndBootstrap()
        val expiredToken = delegate.tokens.single()!!
        backend.expire(expiredToken)
        // Every refresh fails: a request still running after the bootstrap may hit the expired token first.
        backend.respondAlways("/auth/token") { MockResponse().setResponseCode(SERVER_ERROR).setBody("{}") }

        val result = awaitCustomerInfo { purchases.getCustomerInfo(CacheFetchPolicy.FETCH_CURRENT, it) }
        awaitQuiet()

        // The request fails with its own 401; the delegate hears why each refresh failed.
        assertThat(result.purchasesError?.code).isEqualTo(PurchasesErrorCode.InvalidCredentialsError)
        assertThat(backend.requests("/v1/customer").last().bearerToken).isEqualTo(expiredToken)
        assertThat(backend.requests("/auth/token")).isNotEmpty()
        assertThat(delegate.errors.map { it.code })
            .hasSameSizeAs(backend.requests("/auth/token"))
            .containsOnly(PurchasesErrorCode.UnknownBackendError)
    }

    @Test
    fun `a refresh response without a refresh token leaves the next 401 unrecoverable`() {
        // Pins today's behavior (Open question 1): the missing refresh token clears the stored one.
        configure()
        foregroundAndBootstrap()
        val user = currentAppUserID
        backend.expire(delegate.tokens.single()!!)
        backend.respondOnce("/auth/token") {
            val issued = backend.tokensFor(user, listOf("anonymous"))
            MockResponse().setResponseCode(OK)
                .setBody(JSONObject().put("access_token", issued.getString("access_token")).toString())
        }
        val first = awaitCustomerInfo { purchases.getCustomerInfo(CacheFetchPolicy.FETCH_CURRENT, it) }
        awaitQuiet()

        assertThat(first.getOrThrow().originalAppUserId).isEqualTo(user)
        backend.expire(purchases.authentication.currentAccessToken!!)
        val second = awaitCustomerInfo { purchases.getCustomerInfo(CacheFetchPolicy.FETCH_CURRENT, it) }
        awaitQuiet()

        assertThat(second.isFailure).isTrue()
        assertThat(backend.requests("/auth/token")).hasSize(1)
    }

    @Test
    fun `a 401 without a body isn't refreshed`() {
        // Pins a gap: HTTPClient fails a bodyless response as a network error before the refresh check.
        configure()
        foregroundAndBootstrap()
        backend.respondOnce("/v1/customer") { MockResponse().setResponseCode(UNAUTHORIZED) }

        val result = awaitCustomerInfo { purchases.getCustomerInfo(CacheFetchPolicy.FETCH_CURRENT, it) }
        awaitQuiet()

        assertThat(result.isFailure).isTrue()
        assertThat(backend.requests("/auth/token")).isEmpty()
    }

    private fun issuedRefreshToken(index: Int): String = backend.issuedTokens[index].getString("refresh_token")

    companion object {
        private const val OK = 200
        private const val UNAUTHORIZED = 401
        private const val SERVER_ERROR = 500
        private const val CALLS = 3
    }
}
