@file:OptIn(InternalRevenueCatAPI::class, ExperimentalCoroutinesApi::class)

package com.revenuecat.purchases.common.networking

import android.app.Application
import android.util.Base64
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.revenuecat.purchases.InternalRevenueCatAPI
import com.revenuecat.purchases.common.security.DPoPException
import com.revenuecat.purchases.common.security.DPoPProofGenerator
import com.revenuecat.purchases.common.security.DPoPStrategy
import com.revenuecat.purchases.common.security.InMemoryDPoPStrategy
import com.revenuecat.purchases.common.security.dpopBoundAccessToken
import com.revenuecat.purchases.common.security.verifyDPoPSignature
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.api.Assertions.assertThatThrownBy
import org.json.JSONObject
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import java.io.File
import java.net.URL
import java.security.interfaces.ECPublicKey

/** DPoP behavior of [TokenManager]: authorization schemes, proofs, and tokens bound to another key. */
@RunWith(AndroidJUnit4::class)
@Config(manifest = Config.NONE)
class TokenManagerDPoPTest {

    private val context: Application = ApplicationProvider.getApplicationContext()
    private val strategy = InMemoryDPoPStrategy()
    private val thumbprint = DPoPProofGenerator(strategy).keyThumbprint()
    private val url = URL("https://api.revenuecat.com/v1/customer")

    // region authorization headers

    @Test
    fun `an unbound access token uses the Bearer scheme`() = runTest {
        val manager = manager()
        manager.saveTokens("user", "unbound-token", "refresh", "id")

        assertThat(manager.authorizationHeaders("user", isIAMEndpoint = false))
            .isEqualTo(mapOf("Authorization" to "Bearer unbound-token"))
    }

    @Test
    fun `an access token bound to this install's key uses the DPoP scheme`() = runTest {
        val manager = manager()
        val token = dpopBoundAccessToken(thumbprint)
        manager.saveTokens("user", token, "refresh", "id")

        assertThat(manager.authorizationHeaders("user", isIAMEndpoint = false))
            .isEqualTo(mapOf("Authorization" to "DPoP $token"))
    }

    @Test
    fun `tokens bound to another key are discarded and reported`() = runTest {
        val manager = manager()
        val updates = mutableListOf<TokenManager.TokenUpdate>()
        manager.saveTokens("user", dpopBoundAccessToken("another-key"), "refresh", "id")
        manager.setTokenUpdateListener { updates.add(it) }

        assertThatThrownBy { manager.authorizationHeaders("user", isIAMEndpoint = false) }
            .isInstanceOf(DPoPException::class.java)

        assertThat(manager.currentAccessToken("user")).isNull()
        assertThat(manager.currentRefreshToken("user")).isNull()
        assertThat(manager.currentIDToken("user")).isNull()
        assertThat(updates.single()).isInstanceOf(TokenManager.TokenUpdate.RefreshFailed::class.java)
        assertThat(updates.single().appUserID).isEqualTo("user")
    }

    @Test
    fun `tokens saved while checking the previous ones are kept and used`() = runTest {
        val newToken = dpopBoundAccessToken(thumbprint)
        lateinit var manager: TokenManager
        manager = manager(onceWhileLoadingKey { manager.saveTokens("user", newToken, "new-refresh", "new-id") })
        val updates = mutableListOf<TokenManager.TokenUpdate>()
        manager.saveTokens("user", dpopBoundAccessToken("another-key"), "refresh", "id")
        manager.setTokenUpdateListener { updates.add(it) }

        val headers = manager.authorizationHeaders("user", isIAMEndpoint = false)

        assertThat(headers).isEqualTo(mapOf("Authorization" to "DPoP $newToken"))
        assertThat(manager.currentAccessToken("user")).isEqualTo(newToken)
        assertThat(manager.currentRefreshToken("user")).isEqualTo("new-refresh")
        assertThat(updates).containsExactly(TokenManager.TokenUpdate.AccessToken("user", newToken))
    }

    @Test
    fun `tokens another request discarded while checking them fail the request without reporting again`() = runTest {
        lateinit var manager: TokenManager
        manager = manager(onceWhileLoadingKey { manager.deleteTokens("user") })
        val updates = mutableListOf<TokenManager.TokenUpdate>()
        manager.saveTokens("user", dpopBoundAccessToken("another-key"), "refresh", "id")
        manager.setTokenUpdateListener { updates.add(it) }

        // without a token, the request would be sent with the API key instead
        assertThatThrownBy { manager.authorizationHeaders("user", isIAMEndpoint = false) }
            .isInstanceOf(DPoPException::class.java)

        assertThat(updates).containsExactly(TokenManager.TokenUpdate.AccessToken("user", null))
    }

    @Test
    fun `a key that can't be loaded fails the request and keeps the tokens`() = runTest {
        val failing = object : DPoPStrategy by strategy {
            override fun publicKey() = throw DPoPException("no key")
        }
        val manager = manager(failing)
        val updates = mutableListOf<TokenManager.TokenUpdate>()
        val token = dpopBoundAccessToken(thumbprint)
        manager.saveTokens("user", token, "refresh", "id")
        manager.setTokenUpdateListener { updates.add(it) }

        assertThatThrownBy { manager.authorizationHeaders("user", isIAMEndpoint = false) }
            .isInstanceOf(DPoPException::class.java)

        // the failure may be transient, so a later request can still use them
        assertThat(manager.currentAccessToken("user")).isEqualTo(token)
        assertThat(manager.currentRefreshToken("user")).isEqualTo("refresh")
        assertThat(updates).isEmpty()
    }

    // endregion authorization headers

    // region proofs

    @Test
    fun `auth endpoints get a proof without an access token`() = runTest {
        val headers = manager().dpopHeaders("Bearer api_key", isIAMEndpoint = true, httpMethod = "POST", url = url)

        val payload = payload(headers.getValue("DPoP"))
        assertThat(payload.getString("htm")).isEqualTo("POST")
        assertThat(payload.getString("htu")).isEqualTo(url.toString())
        assertThat(payload.has("ath")).isFalse()
    }

    @Test
    fun `a DPoP-bound access token gets a proof bound to it`() = runTest {
        val token = dpopBoundAccessToken(thumbprint)

        val headers = manager().dpopHeaders("DPoP $token", isIAMEndpoint = false, httpMethod = "GET", url = url)

        val proof = headers.getValue("DPoP")
        assertThat(payload(proof).has("ath")).isTrue()
        val segments = proof.split(".")
        val signature = Base64.decode(segments[2], Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING)
        assertThat(verifyDPoPSignature(strategy.publicKey(), "${segments[0]}.${segments[1]}".toByteArray(), signature))
            .isTrue()
    }

    @Test
    fun `Bearer requests to other endpoints get no proof`() = runTest {
        val manager = manager()

        assertThat(manager.dpopHeaders("Bearer api_key", isIAMEndpoint = false, httpMethod = "GET", url = url))
            .isEmpty()
        assertThat(manager.dpopHeaders("Bearer unbound", isIAMEndpoint = false, httpMethod = "GET", url = url))
            .isEmpty()
        assertThat(manager.dpopHeaders(null, isIAMEndpoint = false, httpMethod = "GET", url = url)).isEmpty()
    }

    @Test
    fun `a disabled manager never signs`() = runTest {
        val manager = TokenManager(context, "test_api_key", enabled = false, dpopStrategyFactory = { strategy })

        assertThat(manager.dpopHeaders("Bearer api_key", isIAMEndpoint = true, httpMethod = "POST", url = url))
            .isEmpty()
        assertThat(strategy.signatureCount).isZero()
    }

    // endregion proofs

    // region storage

    @Test
    fun `tokens are stored outside of backups`() = runTest {
        val manager = manager()
        manager.saveTokens("user", "access-token-value", "refresh", "id")
        advanceUntilIdle()

        val noBackupFile = File(context.noBackupFilesDir, "RevenueCat/rc_secure_no_backup.json")
        assertThat(JSONObject(noBackupFile.readText()).has("RC-tokens-user")).isTrue()
        val backupFile = File(context.filesDir, "RevenueCat/rc_secure_backup.json")
        assertThat(backupFile.exists() && JSONObject(backupFile.readText()).has("RC-tokens-user")).isFalse()
    }

    // endregion storage

    private fun TestScope.manager(dpopStrategy: DPoPStrategy = strategy): TokenManager {
        val dispatcher = StandardTestDispatcher(testScheduler)
        return TokenManager(
            context,
            "test_api_key",
            enabled = true,
            computationDispatcher = dispatcher,
            ioDispatcher = dispatcher,
            dpopStrategyFactory = { dpopStrategy },
        ).also { advanceUntilIdle() }
    }

    /** Runs [action] the first time the key is loaded, which is while a bound token is being checked. */
    private fun onceWhileLoadingKey(action: () -> Unit) = object : DPoPStrategy by strategy {
        private var hasRun = false

        override fun publicKey(): ECPublicKey {
            if (!hasRun) {
                hasRun = true
                action()
            }
            return strategy.publicKey()
        }
    }

    private fun payload(proof: String): JSONObject = JSONObject(
        String(Base64.decode(proof.split(".")[1], Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING)),
    )
}
