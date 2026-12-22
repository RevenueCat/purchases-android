@file:OptIn(InternalRevenueCatAPI::class, ExperimentalCoroutinesApi::class)

package com.revenuecat.purchases.common

import android.util.Base64
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.revenuecat.purchases.InternalRevenueCatAPI
import com.revenuecat.purchases.common.networking.Endpoint
import com.revenuecat.purchases.common.networking.HTTPResult
import com.revenuecat.purchases.common.networking.TokenAuthenticator
import com.revenuecat.purchases.common.networking.TokenManager
import com.revenuecat.purchases.common.security.DPoPException
import com.revenuecat.purchases.common.security.DPoPProofGenerator
import com.revenuecat.purchases.common.security.InMemoryDPoPStrategy
import com.revenuecat.purchases.common.security.dpopBoundAccessToken
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import okhttp3.mockwebserver.RecordedRequest
import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.api.Assertions.assertThatThrownBy
import org.json.JSONObject
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config as AnnotationConfig

/** DPoP behavior of [HTTPClient]: proofs on auth requests and with bound access tokens. */
@RunWith(AndroidJUnit4::class)
@AnnotationConfig(manifest = AnnotationConfig.NONE)
internal class HTTPClientDPoPTest : BaseHTTPClientTest() {

    private val appUserID = "user"
    private val apiKeyHeaders = mapOf("Authorization" to "Bearer api_key")
    private val customerInfo = Endpoint.GetCustomerInfo(appUserID)
    private val strategy = InMemoryDPoPStrategy()
    private val boundToken = dpopBoundAccessToken(DPoPProofGenerator(strategy).keyThumbprint())

    private lateinit var tokenManager: TokenManager

    @Before
    fun setupSigning() {
        mockSigningManager = mockk()
        every { mockSigningManager.shouldVerifyEndpoint(any()) } returns false
    }

    @Test
    fun `auth requests carry a proof without an access token, and the API key`() = runTest {
        client = iamClient()
        enqueue("/auth/login", HTTPResult.createResult())

        client.performRequest(baseURL, Endpoint.TokenLogin, mapOf("a" to "b"), null, apiKeyHeaders)

        val request = server.takeRequest()
        assertThat(request.getHeader("Authorization")).isEqualTo("Bearer api_key")
        val payload = proofPayload(request)
        assertThat(payload.getString("htm")).isEqualTo("POST")
        assertThat(payload.getString("htu")).isEqualTo(server.url("/auth/login").toString())
        assertThat(payload.has("ath")).isFalse()
    }

    @Test
    fun `a bound access token is sent with the DPoP scheme and a proof bound to it`() = runTest {
        client = iamClient()
        tokenManager.saveTokens(appUserID, boundToken, "refresh-token", "id-token")
        enqueue("/v1/customer", HTTPResult.createResult())

        client.performRequest(baseURL, customerInfo, body = null, postFieldsToSign = null, apiKeyHeaders)

        val request = server.takeRequest()
        assertThat(request.getHeader("Authorization")).isEqualTo("DPoP $boundToken")
        val payload = proofPayload(request)
        assertThat(payload.getString("htm")).isEqualTo("GET")
        assertThat(payload.getString("htu")).isEqualTo(server.url("/v1/customer").toString())
        assertThat(payload.has("ath")).isTrue()
    }

    @Test
    fun `an unbound access token is sent as Bearer without a proof`() = runTest {
        client = iamClient()
        tokenManager.saveTokens(appUserID, "unbound-token", "refresh-token", "id-token")
        enqueue("/v1/customer", HTTPResult.createResult())

        client.performRequest(baseURL, customerInfo, body = null, postFieldsToSign = null, apiKeyHeaders)

        val request = server.takeRequest()
        assertThat(request.getHeader("Authorization")).isEqualTo("Bearer unbound-token")
        assertThat(request.getHeader("DPoP")).isNull()
    }

    @Test
    fun `without IAM no proof is sent`() = runTest {
        client = iamClient(enabled = false)
        enqueue(Endpoint.TokenLogin.getPath(), HTTPResult.createResult())

        client.performRequest(baseURL, Endpoint.TokenLogin, mapOf("a" to "b"), null, apiKeyHeaders)

        assertThat(server.takeRequest().getHeader("DPoP")).isNull()
        assertThat(strategy.signatureCount).isZero()
    }

    @Test
    fun `retries after a refresh each get their own proof`() = runTest {
        client = iamClient()
        tokenManager.saveTokens(appUserID, boundToken, "refresh-token", "id-token")
        val newToken = dpopBoundAccessToken(DPoPProofGenerator(strategy).keyThumbprint(), subject = "new")
        enqueue("/v1/customer", HTTPResult.createResult(responseCode = 401, payload = "{}"))
        enqueue(
            "/auth/token",
            HTTPResult.createResult(payload = JSONObject().put("access_token", newToken).toString()),
        )
        enqueue("/v1/customer", HTTPResult.createResult())

        client.performRequest(baseURL, customerInfo, body = null, postFieldsToSign = null, apiKeyHeaders)

        val proofs = List(3) { server.takeRequest() }.map { it.getHeader("DPoP") }
        assertThat(proofs).doesNotContainNull()
        assertThat(proofs.map { JSONObject(decode(it!!.split(".")[1])).getString("jti") }.toSet()).hasSize(3)
    }

    @Test
    fun `tokens bound to another key fail the request without sending it`() = runTest {
        client = iamClient()
        tokenManager.saveTokens(appUserID, dpopBoundAccessToken("another-key"), "refresh-token", "id-token")

        assertThatThrownBy {
            client.performRequest(baseURL, customerInfo, body = null, postFieldsToSign = null, apiKeyHeaders)
        }.isInstanceOf(DPoPException::class.java)

        assertThat(server.requestCount).isZero()
        assertThat(tokenManager.currentAccessToken(appUserID)).isNull()
    }

    private fun TestScope.iamClient(enabled: Boolean = true): HTTPClient {
        val dispatcher = StandardTestDispatcher(testScheduler)
        tokenManager = TokenManager(
            ApplicationProvider.getApplicationContext(),
            "test_api_key",
            enabled,
            computationDispatcher = dispatcher,
            ioDispatcher = dispatcher,
            dpopStrategyFactory = { strategy },
        )
        advanceUntilIdle()
        return createClient(tokenAuthenticator = TokenAuthenticator(tokenManager) { appUserID })
    }

    private fun proofPayload(request: RecordedRequest): JSONObject {
        val proof = checkNotNull(request.getHeader("DPoP")) { "missing DPoP header" }
        return JSONObject(decode(proof.split(".")[1]))
    }

    private fun decode(segment: String): String =
        String(Base64.decode(segment, Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING))
}
