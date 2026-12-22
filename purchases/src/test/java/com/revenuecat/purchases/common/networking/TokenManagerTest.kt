@file:OptIn(InternalRevenueCatAPI::class, ExperimentalCoroutinesApi::class)

package com.revenuecat.purchases.common.networking

import android.app.Application
import android.util.Base64
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.revenuecat.purchases.InternalRevenueCatAPI
import com.revenuecat.purchases.PurchasesError
import com.revenuecat.purchases.PurchasesErrorCode
import com.revenuecat.purchases.common.security.EncryptedItemStorage
import com.revenuecat.purchases.common.security.SecureItemAttributes
import com.revenuecat.purchases.common.security.SecureItemStorage
import com.revenuecat.purchases.common.security.SecureStorageException
import com.revenuecat.purchases.common.security.derivePassword
import com.revenuecat.purchases.identity.IdentitySource
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.isActive
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.assertj.core.api.Assertions.assertThat
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/**
 * Tests for [TokenManager]'s storage plumbing, construction, identity introspection and authorization
 * headers. These go through the real
 * `derivePassword -> EncryptedItemStorage.create` chain -- a real [Application] context, a real API key,
 * no test doubles for storage -- since this step's whole purpose is to own that chain correctly.
 */
@RunWith(AndroidJUnit4::class)
@Config(manifest = Config.NONE)
class TokenManagerTest {

    private val context: Application = ApplicationProvider.getApplicationContext()

    // region disabled

    @Test
    fun `construction is skipped entirely when disabled`() = runTest {
        val manager = TokenManager(context, "test_api_key", enabled = false, scope = testScope())

        assertThat(manager.currentAccessToken("user")).isNull()
        assertThat(manager.currentRefreshToken("user")).isNull()
        assertThat(manager.currentIDToken("user")).isNull()
        assertThat(manager.hasCurrentAccessToken("user")).isFalse()
    }

    @Test
    fun `save-delete calls are no-ops when disabled, not crashes`() = runTest {
        val manager = TokenManager(context, "test_api_key", enabled = false, scope = testScope())

        manager.saveTokens("user", "access", "refresh", "id")
        manager.deleteTokens("user")

        assertThat(manager.currentAccessToken("user")).isNull()
    }

    @Test
    fun `close on a disabled instance does not throw`() = runTest {
        val scope = testScope()
        val manager = TokenManager(context, "test_api_key", enabled = false, scope = scope)

        manager.close()

        assertThat(scope.isActive).isFalse()
    }

    // endregion

    // region construction

    @Test
    fun `a blank API key leaves storage permanently unavailable`() = runTest {
        val manager = unloadedManager(apiKey = "   ")
        advanceUntilIdle()

        assertThat(manager.currentAccessToken("user")).isNull()
        manager.saveTokens("user", "access", "refresh", "id")
        advanceUntilIdle()
        assertThat(manager.currentAccessToken("user")).isNull()
    }

    @Test
    fun `storage is readable and writable once construction resolves`() = runTest {
        val manager = manager()

        assertThat(manager.currentAccessToken("user")).isNull()
        manager.saveTokens("user", accessToken = "access-token-value", refreshToken = "refresh", idToken = "id")
        assertThat(manager.currentAccessToken("user")).isEqualTo("access-token-value")
    }

    @Test
    fun `two instances built from the same API key derive the same storage key`() = runTest {
        val first = manager(apiKey = "shared_api_key")
        first.saveTokens("user", accessToken = "from-first-instance", refreshToken = "refresh", idToken = "id")
        advanceUntilIdle()

        val second = manager(apiKey = "shared_api_key")
        assertThat(second.currentAccessToken("user")).isEqualTo("from-first-instance")
    }

    @Test
    fun `two instances built from different API keys do not share readable storage`() = runTest {
        val first = manager(apiKey = "api_key_one")
        first.saveTokens("user", accessToken = "from-first-instance", refreshToken = "refresh", idToken = "id")
        advanceUntilIdle()

        val second = manager(apiKey = "api_key_two")
        assertThat(second.currentAccessToken("user")).isNull()
    }

    // endregion

    // region cache loading and persistence

    @Test
    fun `reads return null until the cache has loaded`() = runTest {
        manager().apply {
            saveTokens("user", accessToken = "stored", refreshToken = "refresh", idToken = "id")
            advanceUntilIdle()
        }

        val manager = unloadedManager()

        assertThat(manager.currentAccessToken("user")).isNull()
        advanceUntilIdle()
        assertThat(manager.currentAccessToken("user")).isEqualTo("stored")
    }

    @Test
    fun `a write made before the cache loads wins over the stored value`() = runTest {
        manager().apply {
            saveTokens("user", accessToken = "stored", refreshToken = "refresh", idToken = "id")
            advanceUntilIdle()
        }

        val manager = unloadedManager()
        manager.saveTokens("user", accessToken = "newer", refreshToken = "refresh", idToken = "id")
        advanceUntilIdle()

        assertThat(manager.currentAccessToken("user")).isEqualTo("newer")
        assertThat(manager().currentAccessToken("user")).isEqualTo("newer")
    }

    @Test
    fun `a delete made before the cache loads is not resurrected by the load`() = runTest {
        manager().apply {
            saveTokens("user", accessToken = "stored", refreshToken = "refresh", idToken = "id")
            advanceUntilIdle()
        }

        val manager = unloadedManager()
        manager.deleteTokens("user")
        advanceUntilIdle()

        assertThat(manager.currentAccessToken("user")).isNull()
        assertThat(manager().currentAccessToken("user")).isNull()
    }

    @Test
    fun `writes are persisted in the order they were made`() = runTest {
        val manager = manager()
        manager.saveTokens("user", accessToken = "first", refreshToken = "refresh", idToken = "id")
        manager.deleteTokens("user")
        manager.saveTokens("user", accessToken = "second", refreshToken = "refresh", idToken = "id")
        manager.saveTokens("other", accessToken = "other-access", refreshToken = "refresh", idToken = "id")
        advanceUntilIdle()

        val reloaded = manager()
        assertThat(reloaded.currentAccessToken("user")).isEqualTo("second")
        assertThat(reloaded.currentAccessToken("other")).isEqualTo("other-access")
    }

    @Test
    fun `the load picks up every stored user`() = runTest {
        manager().apply {
            saveTokens("user-a", accessToken = "a-access", refreshToken = "a-refresh", idToken = "a-id")
            saveTokens("user-b", accessToken = "b-access", refreshToken = "b-refresh", idToken = "b-id")
            advanceUntilIdle()
        }

        val reloaded = manager()

        assertThat(reloaded.currentAccessToken("user-a")).isEqualTo("a-access")
        assertThat(reloaded.currentIDToken("user-b")).isEqualTo("b-id")
    }

    @Test
    fun `saveTokens with a null refresh or ID token clears that slot`() = runTest {
        val manager = manager()
        manager.saveTokens("user", accessToken = "access", refreshToken = "refresh", idToken = "id")

        manager.saveTokens("user", accessToken = "new-access", refreshToken = null, idToken = null)

        assertThat(manager.currentAccessToken("user")).isEqualTo("new-access")
        assertThat(manager.currentRefreshToken("user")).isNull()
        assertThat(manager.currentIDToken("user")).isNull()
    }

    // endregion

    // region read access

    @Test
    fun `tokens are isolated between users`() = runTest {
        val manager = manager()
        manager.saveTokens("user-a", accessToken = "a-access", refreshToken = "a-refresh", idToken = "a-id")
        manager.saveTokens("user-b", accessToken = "b-access", refreshToken = "b-refresh", idToken = "b-id")

        assertThat(manager.currentAccessToken("user-a")).isEqualTo("a-access")
        assertThat(manager.currentRefreshToken("user-a")).isEqualTo("a-refresh")
        assertThat(manager.currentAccessToken("user-b")).isEqualTo("b-access")
        assertThat(manager.currentRefreshToken("user-b")).isEqualTo("b-refresh")
    }

    @Test
    fun `hasCurrentAccessToken reflects whether an access token is stored`() = runTest {
        val manager = manager()
        assertThat(manager.hasCurrentAccessToken("user")).isFalse()

        manager.saveTokens("user", accessToken = "access-token", refreshToken = "refresh", idToken = "id")
        assertThat(manager.hasCurrentAccessToken("user")).isTrue()

        manager.deleteTokens("user")
        assertThat(manager.hasCurrentAccessToken("user")).isFalse()
    }

    // endregion

    // region resilience to unreadable stored data

    @Test
    fun `a value that can't be decrypted is treated as absent for every token, not as a crash`() = runTest {
        val first = manager(apiKey = "api_key_one")
        first.saveTokens("user", accessToken = "from-first-instance", refreshToken = "refresh", idToken = "id")
        advanceUntilIdle()

        // Same on-disk file, different derived key -- e.g. reconfiguring from a sandbox to a production key.
        val second = manager(apiKey = "api_key_two")

        assertThat(second.currentAccessToken("user")).isNull()
        assertThat(second.currentRefreshToken("user")).isNull()
        assertThat(second.currentIDToken("user")).isNull()
    }

    @Test
    fun `hasCurrentAccessToken is false, not true, for a value left over from a different API key`() = runTest {
        val first = manager(apiKey = "api_key_one")
        first.saveTokens("user", accessToken = "from-first-instance", refreshToken = "refresh", idToken = "id")
        advanceUntilIdle()

        val second = manager(apiKey = "api_key_two")
        assertThat(second.hasCurrentAccessToken("user")).isFalse()
    }

    @Test
    fun `a fresh write cleanly overwrites a leftover undecryptable value for the same identifier`() = runTest {
        val first = manager(apiKey = "api_key_one")
        first.saveTokens("user", accessToken = "from-first-instance", refreshToken = "refresh", idToken = "id")
        advanceUntilIdle()

        val second = manager(apiKey = "api_key_two")
        second.saveTokens("user", accessToken = "from-second-instance", refreshToken = "refresh", idToken = "id")

        assertThat(second.currentAccessToken("user")).isEqualTo("from-second-instance")
        assertThat(second.hasCurrentAccessToken("user")).isTrue()
    }

    // endregion

    // region identity introspection

    @Test
    fun `currentIdentitySources, isCurrentIdentityAnonymous and currentIdentitySource are null-ish with no ID token`() =
        runTest {
            val manager = manager()

            assertThat(manager.currentIdentitySources("user")).isNull()
            assertThat(manager.isCurrentIdentityAnonymous("user")).isFalse()
            assertThat(manager.currentIdentitySource("user")).isNull()
        }

    @Test
    fun `a malformed ID token is handled gracefully, not as a crash`() = runTest {
        val manager = manager()
        manager.saveTokens("user", accessToken = "access", refreshToken = "refresh", idToken = "not-a-jwt")

        assertThat(manager.currentIdentitySources("user")).isNull()
        assertThat(manager.isCurrentIdentityAnonymous("user")).isFalse()
        assertThat(manager.currentIdentitySource("user")).isNull()
    }

    @Test
    fun `a single anonymous source is reported as anonymous`() = runTest {
        val manager = manager()
        manager.saveTokens(
            "user",
            accessToken = "access",
            refreshToken = "refresh",
            idToken = fakeIDToken(amr = listOf("anonymous")),
        )

        assertThat(manager.currentIdentitySources("user")).containsExactly(IdentitySource.ANONYMOUS.rawValue)
        assertThat(manager.isCurrentIdentityAnonymous("user")).isTrue()
        assertThat(manager.currentIdentitySource("user")).isEqualTo(IdentitySource.ANONYMOUS)
    }

    @Test
    fun `mixed sources - a linked identity - are not reported as anonymous`() = runTest {
        val manager = manager()
        manager.saveTokens(
            "user",
            accessToken = "access",
            refreshToken = "refresh",
            idToken = fakeIDToken(amr = listOf("anonymous", "google")),
        )

        assertThat(manager.currentIdentitySources("user"))
            .containsExactly(IdentitySource.ANONYMOUS.rawValue, IdentitySource.GOOGLE.rawValue)
        assertThat(manager.isCurrentIdentityAnonymous("user")).isFalse()
        assertThat(manager.currentIdentitySource("user")).isEqualTo(IdentitySource.GOOGLE)
    }

    @Test
    fun `an empty amr list yields an empty, not null, list of sources - and is not anonymous`() = runTest {
        val manager = manager()
        manager.saveTokens(
            "user",
            accessToken = "access",
            refreshToken = "refresh",
            idToken = fakeIDToken(amr = emptyList()),
        )

        assertThat(manager.currentIdentitySources("user")).isEmpty()
        assertThat(manager.isCurrentIdentityAnonymous("user")).isFalse()
        assertThat(manager.currentIdentitySource("user")).isNull()
    }

    @Test
    fun `an unrecognized amr entry is kept as a raw string, not dropped`() = runTest {
        val manager = manager()
        manager.saveTokens(
            "user",
            accessToken = "access",
            refreshToken = "refresh",
            idToken = fakeIDToken(amr = listOf("google", "some_future_provider")),
        )

        assertThat(manager.currentIdentitySources("user")).containsExactly("google", "some_future_provider")
    }

    @Test
    fun `an unrecognized, non-anonymous source alongside anonymous is not reported as anonymous`() = runTest {
        // The regression this guards against: dropping an unrecognized amr entry before the anonymous check
        // ran would make this look anonymous once "some_future_provider" -- a real, non-anonymous linked
        // identity this SDK version just doesn't have a name for yet -- had been filtered out.
        val manager = manager()
        manager.saveTokens(
            "user",
            accessToken = "access",
            refreshToken = "refresh",
            idToken = fakeIDToken(amr = listOf("anonymous", "some_future_provider")),
        )

        assertThat(manager.currentIdentitySources("user")).containsExactly("anonymous", "some_future_provider")
        assertThat(manager.isCurrentIdentityAnonymous("user")).isFalse()
    }

    @Test
    fun `currentIdentitySource is the last listed source, not the first`() = runTest {
        val manager = manager()
        manager.saveTokens(
            "user",
            accessToken = "access",
            refreshToken = "refresh",
            idToken = fakeIDToken(amr = listOf("google", "apple")),
        )

        assertThat(manager.currentIdentitySource("user")).isEqualTo(IdentitySource.SIGN_IN_WITH_APPLE)
    }

    @Test
    fun `currentIdentitySource is null, not a stale earlier value, when the last entry is unrecognized`() = runTest {
        val manager = manager()
        manager.saveTokens(
            "user",
            accessToken = "access",
            refreshToken = "refresh",
            idToken = fakeIDToken(amr = listOf("google", "some_future_provider")),
        )

        assertThat(manager.currentIdentitySource("user")).isNull()
    }

    // endregion

    // region authorization headers

    @Test
    fun `authorizationHeaders is empty when disabled, even with a token present`() = runTest {
        // A disabled instance never has readable storage to begin with, so this also locks in that
        // authorizationHeaders checks `enabled` directly rather than only ever seeing "no token".
        val manager = TokenManager(context, "test_api_key", enabled = false, scope = testScope())

        assertThat(manager.authorizationHeaders("user", isIAMEndpoint = false)).isEmpty()
    }

    @Test
    fun `authorizationHeaders is empty when enabled but no access token is stored`() = runTest {
        val manager = manager()

        assertThat(manager.authorizationHeaders("user", isIAMEndpoint = false)).isEmpty()
    }

    @Test
    fun `authorizationHeaders carries a Bearer header for the stored access token`() = runTest {
        val manager = manager()
        manager.saveTokens("user", accessToken = "access-token-value", refreshToken = "refresh", idToken = "id")

        assertThat(manager.authorizationHeaders("user", isIAMEndpoint = false))
            .isEqualTo(mapOf("Authorization" to "Bearer access-token-value"))
    }

    @Test
    fun `authorizationHeaders is empty for an IAM auth endpoint, even with a token present`() = runTest {
        val manager = manager()
        manager.saveTokens("user", accessToken = "access-token-value", refreshToken = "refresh", idToken = "id")

        assertThat(manager.authorizationHeaders("user", isIAMEndpoint = true)).isEmpty()
    }

    @Test
    fun `authorizationHeaders is empty for the real auth endpoints' isIAMEndpoint flag`() = runTest {
        val manager = manager()
        manager.saveTokens("user", accessToken = "access-token-value", refreshToken = "refresh", idToken = "id")

        val authEndpoints = listOf(Endpoint.TokenLogin, Endpoint.TokenRefresh, Endpoint.TokenLogout)
        for (endpoint in authEndpoints) {
            assertThat(manager.authorizationHeaders("user", isIAMEndpoint = endpoint.isIAMEndpoint))
                .withFailMessage { "Endpoint $endpoint expected no Authorization header" }
                .isEmpty()
        }
    }

    // endregion

    // region bulk operations

    @Test
    fun `saveTokens writes all three slots for a user`() = runTest {
        val manager = manager()
        manager.saveTokens("user", accessToken = "access", refreshToken = "refresh", idToken = "id")

        assertThat(manager.currentAccessToken("user")).isEqualTo("access")
        assertThat(manager.currentRefreshToken("user")).isEqualTo("refresh")
        assertThat(manager.currentIDToken("user")).isEqualTo("id")
    }

    @Test
    fun `deleteTokens clears all three slots for a user`() = runTest {
        val manager = manager()
        manager.saveTokens("user", accessToken = "access", refreshToken = "refresh", idToken = "id")

        manager.deleteTokens("user")

        assertThat(manager.currentAccessToken("user")).isNull()
        assertThat(manager.currentRefreshToken("user")).isNull()
        assertThat(manager.currentIDToken("user")).isNull()
        assertThat(manager.hasCurrentAccessToken("user")).isFalse()
    }

    @Test
    fun `deleteTokens for one user does not affect another user's tokens`() = runTest {
        val manager = manager()
        manager.saveTokens("user-a", accessToken = "a-access", refreshToken = "a-refresh", idToken = "a-id")
        manager.saveTokens("user-b", accessToken = "b-access", refreshToken = "b-refresh", idToken = "b-id")

        manager.deleteTokens("user-a")

        assertThat(manager.currentAccessToken("user-a")).isNull()
        assertThat(manager.currentRefreshToken("user-a")).isNull()
        assertThat(manager.currentIDToken("user-a")).isNull()
        assertThat(manager.currentAccessToken("user-b")).isEqualTo("b-access")
        assertThat(manager.currentRefreshToken("user-b")).isEqualTo("b-refresh")
        assertThat(manager.currentIDToken("user-b")).isEqualTo("b-id")
    }

    // endregion

    // region onLoadFinished

    @Test
    fun `onLoadFinished runs the callback once, after the load`() = runTest {
        val manager = unloadedManager()
        val results = mutableListOf<Boolean>()
        var tokenSeenByCallback: String? = null
        manager.saveTokens("user", accessToken = "access", refreshToken = null, idToken = null)

        manager.onLoadFinished {
            results.add(it)
            tokenSeenByCallback = manager.currentAccessToken("user")
        }
        assertThat(results).isEmpty()

        advanceUntilIdle()
        assertThat(results).containsExactly(true)
        assertThat(tokenSeenByCallback).isEqualTo("access")

        manager.saveTokens("user", accessToken = "other", refreshToken = null, idToken = null)
        advanceUntilIdle()
        assertThat(results).containsExactly(true)
    }

    @Test
    fun `onLoadFinished runs the callback immediately when already loaded`() = runTest {
        val manager = manager()
        val results = mutableListOf<Boolean>()

        manager.onLoadFinished { results.add(it) }

        assertThat(results).containsExactly(true)
    }

    @Test
    fun `onLoadFinished runs every callback registered before the load`() = runTest {
        val manager = unloadedManager()
        val calls = mutableListOf<Int>()

        manager.onLoadFinished { calls.add(1) }
        manager.onLoadFinished { calls.add(2) }
        advanceUntilIdle()

        assertThat(calls).containsExactly(1, 2)
    }

    @Test
    fun `onLoadFinished never runs the callback when disabled`() = runTest {
        val manager = TokenManager(context, "test_api_key", enabled = false, scope = testScope())
        var calls = 0

        manager.onLoadFinished { calls++ }
        advanceUntilIdle()

        assertThat(calls).isZero()
    }

    @Test
    fun `onLoadFinished reports false when storage is unavailable, and the cache stays unloaded`() = runTest {
        val manager = unloadedManager(apiKey = "   ")
        val results = mutableListOf<Boolean>()

        manager.onLoadFinished { results.add(it) }
        advanceUntilIdle()
        manager.onLoadFinished { results.add(it) }
        manager.saveTokens("user", accessToken = "access", refreshToken = null, idToken = null)

        assertThat(results).containsExactly(false, false)
        assertThat(manager.currentAccessToken("user")).isNull()
    }

    // endregion

    // region update listener

    @Test
    fun `the update listener hears every save and delete`() = runTest {
        val manager = manager()
        val updates = mutableListOf<TokenManager.TokenUpdate>()
        manager.setTokenUpdateListener { updates.add(it) }

        manager.saveTokens("user", accessToken = "access", refreshToken = "refresh", idToken = null)
        manager.deleteTokens("user")
        manager.reportRefreshFailure("user", PurchasesError(PurchasesErrorCode.NetworkError))

        assertThat(updates).containsExactly(
            TokenManager.TokenUpdate.AccessToken("user", "access"),
            TokenManager.TokenUpdate.AccessToken("user", null),
            TokenManager.TokenUpdate.RefreshFailed("user", PurchasesError(PurchasesErrorCode.NetworkError)),
        )
    }

    @Test
    fun `the update listener can be removed`() = runTest {
        val manager = manager()
        val updates = mutableListOf<TokenManager.TokenUpdate>()
        manager.setTokenUpdateListener { updates.add(it) }
        manager.setTokenUpdateListener(null)

        manager.saveTokens("user", accessToken = "access", refreshToken = null, idToken = null)

        assertThat(updates).isEmpty()
    }

    @Test
    fun `the update listener never hears anything when disabled`() = runTest {
        val manager = TokenManager(context, "test_api_key", enabled = false, scope = testScope())
        val updates = mutableListOf<TokenManager.TokenUpdate>()
        manager.setTokenUpdateListener { updates.add(it) }

        manager.saveTokens("user", accessToken = "access", refreshToken = null, idToken = null)
        manager.deleteTokens("user")
        manager.reportRefreshFailure("user", PurchasesError(PurchasesErrorCode.NetworkError))

        assertThat(updates).isEmpty()
    }

    // endregion

    // region single token item

    @Test
    fun `a user's tokens are saved as a single item`() = runTest {
        manager().apply {
            saveTokens("user", accessToken = "access", refreshToken = "refresh", idToken = "id")
            advanceUntilIdle()
        }

        assertThat(storage().allItemIdentifiers()).containsExactly("RC-tokens-user")
    }

    @Test
    fun `deleteTokens deletes the user's item`() = runTest {
        manager().apply {
            saveTokens("user", accessToken = "access", refreshToken = "refresh", idToken = "id")
            deleteTokens("user")
            advanceUntilIdle()
        }

        assertThat(storage().allItemIdentifiers()).isEmpty()
    }

    @Test
    fun `stored tokens that can't be decoded are treated as absent`() = runTest {
        storage().modifyItem("RC-tokens-user", "not json".toByteArray(Charsets.UTF_8))

        val manager = manager()

        assertThat(manager.currentAccessToken("user")).isNull()
        assertThat(manager.currentRefreshToken("user")).isNull()
        assertThat(manager.currentIDToken("user")).isNull()
    }

    // endregion

    // region legacy token migration

    @Test
    fun `legacy tokens are migrated to a single item on load`() = runTest {
        seedLegacyTokens()

        val manager = manager()
        advanceUntilIdle()

        assertThat(manager.currentAccessToken("user")).isEqualTo("legacy-access")
        assertThat(manager.currentRefreshToken("user")).isEqualTo("legacy-refresh")
        assertThat(manager.currentIDToken("user")).isEqualTo("legacy-id")
        assertThat(storage().allItemIdentifiers()).containsExactly("RC-tokens-user")
        assertThat(manager().currentRefreshToken("user")).isEqualTo("legacy-refresh")
    }

    @Test
    fun `legacy tokens are deleted when the user already has a single item`() = runTest {
        manager().apply {
            saveTokens("user", accessToken = "access", refreshToken = "refresh", idToken = "id")
            advanceUntilIdle()
        }
        seedLegacyTokens()

        val manager = manager()
        advanceUntilIdle()

        assertThat(manager.currentAccessToken("user")).isEqualTo("access")
        assertThat(storage().allItemIdentifiers()).containsExactly("RC-tokens-user")
    }

    @Test
    fun `tokens saved before the cache loads replace legacy tokens`() = runTest {
        seedLegacyTokens()

        val manager = unloadedManager()
        manager.saveTokens("user", accessToken = "newer", refreshToken = "refresh", idToken = "id")
        advanceUntilIdle()

        assertThat(manager.currentAccessToken("user")).isEqualTo("newer")
        assertThat(manager().currentAccessToken("user")).isEqualTo("newer")
        assertThat(storage().allItemIdentifiers()).containsExactly("RC-tokens-user")
    }

    @Test
    fun `a delete made before the cache loads is not resurrected by legacy tokens`() = runTest {
        seedLegacyTokens()

        val manager = unloadedManager()
        manager.deleteTokens("user")
        advanceUntilIdle()

        assertThat(manager.currentAccessToken("user")).isNull()
        assertThat(manager().currentAccessToken("user")).isNull()
        assertThat(storage().allItemIdentifiers()).isEmpty()
    }

    @Test
    fun `legacy tokens are not migrated when one can't be read`() = runTest {
        seedLegacyTokensWithAnUnreadableRefreshToken()

        val manager = manager()
        advanceUntilIdle()

        assertThat(manager.currentAccessToken("user")).isNull()
        assertThat(storage().allItemIdentifiers())
            .containsExactlyInAnyOrder("RC-access-user", "RC-refresh-user", "RC-id-user")
    }

    @Test
    fun `deleteTokens deletes legacy tokens that can't be read`() = runTest {
        seedLegacyTokensWithAnUnreadableRefreshToken()

        manager().apply {
            deleteTokens("user")
            advanceUntilIdle()
        }

        // Only the empty item the logout saved is left, and it keeps them from being migrated back.
        assertThat(storage().allItemIdentifiers()).containsExactly("RC-tokens-user")
        assertThat(manager().currentAccessToken("user")).isNull()
    }

    @Test
    fun `saveTokens replaces legacy tokens that can't be read`() = runTest {
        seedLegacyTokensWithAnUnreadableRefreshToken()

        manager().apply {
            saveTokens("user", accessToken = "access", refreshToken = "refresh", idToken = "id")
            advanceUntilIdle()
        }

        assertThat(storage().allItemIdentifiers()).containsExactly("RC-tokens-user")
        assertThat(manager().currentRefreshToken("user")).isEqualTo("refresh")
    }

    @Test
    fun `a logout whose legacy deletes fail does not let the legacy tokens come back`() = runTest {
        seedLegacyTokens()

        manager(failing = FailingStorage(failingDeletes = legacyIdentifiers)).apply {
            deleteTokens("user")
            advanceUntilIdle()
        }

        assertThat(manager().currentAccessToken("user")).isNull()
        advanceUntilIdle()
        // The empty item the logout saved stays until a load finds no legacy items.
        assertThat(storage().allItemIdentifiers()).containsExactly("RC-tokens-user")
    }

    @Test
    fun `a logout after a failed migration does not let the legacy tokens come back`() = runTest {
        seedLegacyTokens()

        manager(failing = FailingStorage(failingSaves = setOf("RC-tokens-user"))).apply {
            deleteTokens("user")
            advanceUntilIdle()
        }

        assertThat(manager().currentAccessToken("user")).isNull()
        assertThat(storage().allItemIdentifiers()).isEmpty()
    }

    @Test
    fun `a failed save keeps legacy tokens, even when made before the cache loads`() = runTest {
        seedLegacyTokens()

        unloadedManager(failing = FailingStorage(failingSaves = setOf("RC-tokens-user"))).apply {
            saveTokens("user", accessToken = "access", refreshToken = "refresh", idToken = "id")
            advanceUntilIdle()
        }

        assertThat(storage().allItemIdentifiers()).containsExactlyInAnyOrderElementsOf(legacyIdentifiers)
    }

    @Test
    fun `the empty item a logout saves over legacy tokens is deleted by the next load`() = runTest {
        seedLegacyTokens()
        manager().apply {
            deleteTokens("user")
            advanceUntilIdle()
        }
        assertThat(storage().allItemIdentifiers()).containsExactly("RC-tokens-user")

        manager()
        advanceUntilIdle()

        assertThat(storage().allItemIdentifiers()).isEmpty()
    }

    @Test
    fun `a save that can't be persisted is reported to the update listener`() = runTest {
        val manager = manager(failing = FailingStorage(failingSaves = setOf("RC-tokens-user")))
        val updates = mutableListOf<TokenManager.TokenUpdate>()
        manager.setTokenUpdateListener { updates.add(it) }

        manager.saveTokens("user", accessToken = "access", refreshToken = "refresh", idToken = "id")
        advanceUntilIdle()

        assertThat(updates.filterIsInstance<TokenManager.TokenUpdate.SaveFailed>().map { it.appUserID })
            .containsExactly("user")
    }

    @Test
    fun `a delete that can't be persisted is reported to the update listener`() = runTest {
        val manager = manager(failing = FailingStorage(failingDeletes = setOf("RC-tokens-user")))
        manager.saveTokens("user", accessToken = "access", refreshToken = "refresh", idToken = "id")
        advanceUntilIdle()
        val updates = mutableListOf<TokenManager.TokenUpdate>()
        manager.setTokenUpdateListener { updates.add(it) }

        manager.deleteTokens("user")
        advanceUntilIdle()

        assertThat(updates.filterIsInstance<TokenManager.TokenUpdate.SaveFailed>().map { it.appUserID })
            .containsExactly("user")
    }

    @Test
    fun `a save whose legacy cleanup fails is logged, not reported`() = runTest {
        seedLegacyTokens()
        val manager = manager(failing = FailingStorage(failingDeletes = legacyIdentifiers))
        val updates = mutableListOf<TokenManager.TokenUpdate>()
        manager.setTokenUpdateListener { updates.add(it) }

        manager.saveTokens("user", accessToken = "access", refreshToken = "refresh", idToken = "id")
        advanceUntilIdle()

        assertThat(updates.filterIsInstance<TokenManager.TokenUpdate.SaveFailed>()).isEmpty()
        assertThat(manager().currentAccessToken("user")).isEqualTo("access")
    }

    @Test
    fun `a failed migration cleanup is logged, not reported`() = runTest {
        seedLegacyTokens()
        val manager = unloadedManager(failing = FailingStorage(failingDeletes = legacyIdentifiers))
        val updates = mutableListOf<TokenManager.TokenUpdate>()
        manager.setTokenUpdateListener { updates.add(it) }

        advanceUntilIdle()

        assertThat(manager.currentAccessToken("user")).isEqualTo("legacy-access")
        assertThat(updates).isEmpty()
    }

    // endregion

    // region close

    @Test
    fun `close cancels the scope`() = runTest {
        val scope = testScope()
        // Never awaited, so storage construction may still be in flight when close() runs.
        val manager = TokenManager(context, "test_api_key", enabled = true, scope = scope)

        manager.close()

        assertThat(scope.isActive).isFalse()
    }

    // endregion

    private fun testScope(): CoroutineScope = CoroutineScope(UnconfinedTestDispatcher())

    // Storage construction and persistence run on the test scheduler; advanceUntilIdle() completes them.
    private fun TestScope.unloadedManager(
        apiKey: String = "test_api_key",
        failing: FailingStorage = FailingStorage(),
    ): TokenManager {
        val dispatcher = StandardTestDispatcher(testScheduler)
        return TokenManager(
            context,
            apiKey,
            enabled = true,
            computationDispatcher = dispatcher,
            ioDispatcher = dispatcher,
            decorateStorage = failing::wrapping,
        )
    }

    private fun TestScope.manager(
        apiKey: String = "test_api_key",
        failing: FailingStorage = FailingStorage(),
    ): TokenManager = unloadedManager(apiKey, failing).also { advanceUntilIdle() }

    private val legacyIdentifiers = setOf("RC-access-user", "RC-refresh-user", "RC-id-user")

    /** Makes saves and deletes of the given identifiers fail, and passes everything else to the real storage. */
    private class FailingStorage(
        private val failingSaves: Set<String> = emptySet(),
        private val failingDeletes: Set<String> = emptySet(),
    ) {
        fun wrapping(storage: SecureItemStorage): SecureItemStorage = object : SecureItemStorage by storage {
            override fun modifyItem(identifier: String, contents: ByteArray?, attributes: SecureItemAttributes) {
                if (contents != null) saveItem(identifier, contents, attributes) else deleteItem(identifier)
            }

            override fun saveItem(identifier: String, contents: ByteArray, attributes: SecureItemAttributes) {
                if (identifier in failingSaves) throw SecureStorageException("Failing save of '$identifier'")
                storage.saveItem(identifier, contents, attributes)
            }

            override fun deleteItem(identifier: String) {
                if (identifier in failingDeletes) throw SecureStorageException("Failing delete of '$identifier'")
                storage.deleteItem(identifier)
            }
        }
    }

    /** The storage a [manager] built from the same [apiKey] reads and writes. */
    private suspend fun TestScope.storage(apiKey: String = "test_api_key"): SecureItemStorage {
        val dispatcher = StandardTestDispatcher(testScheduler)
        val password = checkNotNull(derivePassword(apiKey))
        return EncryptedItemStorage.create(
            context,
            password,
            computationDispatcher = dispatcher,
            ioDispatcher = dispatcher,
        )
    }

    /** Like [seedLegacyTokens], but the refresh token is encrypted with another API key, so it can't be read. */
    private suspend fun TestScope.seedLegacyTokensWithAnUnreadableRefreshToken() {
        seedLegacyTokens()
        storage(apiKey = "other_api_key").modifyItem("RC-refresh-user", "unreadable".toByteArray(Charsets.UTF_8))
    }

    /** Saves "user"'s tokens as separate items, the way they were saved before being combined. */
    private suspend fun TestScope.seedLegacyTokens() {
        storage().apply {
            modifyItem("RC-access-user", "legacy-access".toByteArray(Charsets.UTF_8))
            modifyItem("RC-refresh-user", "legacy-refresh".toByteArray(Charsets.UTF_8))
            modifyItem("RC-id-user", "legacy-id".toByteArray(Charsets.UTF_8))
        }
    }

    /**
     * A syntactically-valid (but unsigned and unverified) JWT with the given [amr] claim -- or no `amr`
     * claim at all when [amr] is `null` -- suitable for exercising identity-introspection methods, which
     * only ever read that one claim out of a stored ID token.
     */
    private fun fakeIDToken(amr: List<String>?): String {
        val payload = JSONObject().apply {
            if (amr != null) put("amr", JSONArray(amr))
        }
        val header = base64Url("""{"alg":"none"}""")
        val body = base64Url(payload.toString())
        val signature = base64Url("")
        return "$header.$body.$signature"
    }

    private fun base64Url(value: String): String =
        Base64.encodeToString(value.toByteArray(Charsets.UTF_8), Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING)
}
