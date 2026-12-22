@file:OptIn(InternalRevenueCatAPI::class)

package com.revenuecat.purchases.common.networking

import android.content.Context
import com.revenuecat.purchases.InternalRevenueCatAPI
import com.revenuecat.purchases.JsonTools
import com.revenuecat.purchases.PurchasesError
import com.revenuecat.purchases.PurchasesErrorCode
import com.revenuecat.purchases.common.JWT
import com.revenuecat.purchases.common.errorLog
import com.revenuecat.purchases.common.security.DPoPException
import com.revenuecat.purchases.common.security.DPoPProofGenerator
import com.revenuecat.purchases.common.security.DPoPStrategy
import com.revenuecat.purchases.common.security.EncryptedItemStorage
import com.revenuecat.purchases.common.security.KeystoreDPoPStrategy
import com.revenuecat.purchases.common.security.SecureItemAttributes
import com.revenuecat.purchases.common.security.SecureItemStorage
import com.revenuecat.purchases.common.security.SecureStorageException
import com.revenuecat.purchases.common.security.StoredDPoPStrategy
import com.revenuecat.purchases.common.security.derivePassword
import com.revenuecat.purchases.identity.IdentitySource
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.channels.onFailure
import kotlinx.coroutines.launch
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import java.net.URL
import java.security.GeneralSecurityException
import java.util.Date

/**
 * Owns IAM login's persisted access/refresh/ID tokens.
 *
 * The API is synchronous and served from an in-memory cache. Construction builds the underlying
 * [SecureItemStorage] on [scope] and loads every stored token into the cache; until that finishes, reads
 * return `null`. Writes update the cache immediately and are persisted on [scope], in order.
 *
 * Each user's tokens are saved as a single item, so a failed write can't leave them inconsistent. Tokens
 * saved as one item each by earlier versions are migrated to a single item once loaded.
 *
 * A blank API key or a [GeneralSecurityException] building storage leaves the cache unloaded for this
 * instance's lifetime (logged, not thrown). An item that can't be decrypted (e.g. left over from a different
 * API key) is treated as absent; a failed write is logged and stays in memory only.
 *
 * @param enabled whether IAM login is enabled. When `false`, storage is never constructed and every
 *   operation is a no-op.
 * @param computationDispatcher runs storage key derivation; passed to [EncryptedItemStorage.create].
 * @param ioDispatcher runs storage file I/O, and is [scope]'s default dispatcher.
 * @param scope builds storage and persists writes; cancelled by [close].
 * @param dpopStrategyFactory creates the [DPoPStrategy] IAM tokens are bound to, given access to storage once
 *   it has loaded (`null` before then, or when it's unavailable).
 * @param decorateStorage wraps the storage once it's built. Tests use it to make storage operations fail.
 */
@Suppress("TooManyFunctions")
internal class TokenManager
@Suppress("LongParameterList")
constructor(
    context: Context,
    apiKey: String,
    val enabled: Boolean,
    computationDispatcher: CoroutineDispatcher = Dispatchers.Default,
    ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
    private val scope: CoroutineScope = CoroutineScope(SupervisorJob() + ioDispatcher),
    dpopStrategyFactory: (storage: () -> SecureItemStorage?) -> DPoPStrategy = { storage ->
        KeystoreDPoPStrategy(fallback = StoredDPoPStrategy(storage))
    },
    decorateStorage: (SecureItemStorage) -> SecureItemStorage = { it },
) {

    @Volatile
    private var loadedStorage: SecureItemStorage? = null

    // DPoP binds IAM tokens to this install's key, so it's only needed when IAM is enabled
    private val dpop: DPoPProofGenerator? =
        if (enabled) DPoPProofGenerator(dpopStrategyFactory { loadedStorage }) else null

    // App user ID -> tokens. A null value is a deletion made before the load finished, so the load doesn't
    // resurrect it. Guarded by `this`, along with the load state and loadCallbacks.
    private val cache = mutableMapOf<String, StoredTokens?>()
    private var isLoaded = false
    private var isLoadFinished = false
    private val loadCallbacks = mutableListOf<(Boolean) -> Unit>()

    // Users who may still have legacy items. `null` until the load has listed storage, or if it couldn't.
    // Users stay in it for the instance's lifetime: their legacy items' deletion is only queued, and may fail.
    private var legacyUsers: MutableSet<String>? = null

    @Volatile
    private var updateListener: ((TokenUpdate) -> Unit)? = null

    // Drained in order by a single coroutine, once storage is built and loaded.
    private val pendingWrites = Channel<PendingWrite>(Channel.UNLIMITED)

    init {
        if (enabled) {
            scope.launch {
                val storage = createStorage(context, apiKey, computationDispatcher, ioDispatcher)?.let(decorateStorage)
                loadedStorage = storage
                finishLoad(storage?.let { readStoredTokens(it) })
                for (write in pendingWrites) {
                    if (storage != null) persist(storage, write)
                }
            }
        }
    }

    /**
     * Runs [callback] once loading has finished, with whether the cache loaded (`false` when storage is
     * unavailable): immediately on the calling thread if it already has, otherwise on [scope]. Never runs when
     * disabled.
     */
    fun onLoadFinished(callback: (loaded: Boolean) -> Unit) {
        if (!enabled) return
        val loaded = synchronized(this) {
            if (!isLoadFinished) loadCallbacks.add(callback)
            isLoaded.takeIf { isLoadFinished }
        }
        loaded?.let(callback)
    }

    // region Read access

    /** The current access token stored for [appUserID], or `null` if none is stored (or not yet loaded). */
    fun currentAccessToken(appUserID: String): String? = read(appUserID)?.accessToken

    /** The current refresh token stored for [appUserID], or `null` if none is stored (or not yet loaded). */
    fun currentRefreshToken(appUserID: String): String? = read(appUserID)?.refreshToken

    /** The current ID token stored for [appUserID], or `null` if none is stored (or not yet loaded). */
    fun currentIDToken(appUserID: String): String? = read(appUserID)?.idToken

    /** Whether an access token is currently available for [appUserID]. */
    fun hasCurrentAccessToken(appUserID: String): Boolean = currentAccessToken(appUserID) != null

    // endregion

    // region Identity introspection

    /**
     * The `amr` claim of the ID token stored for [appUserID], as raw wire values (e.g. `"anonymous"`,
     * `"google"`) -- not mapped through [IdentitySource.fromRawValue] here, so an unrecognized value is
     * never silently dropped. [isCurrentIdentityAnonymous] needs every entry, recognized or not, to tell a
     * genuinely anonymous identity apart from one that only looks anonymous once an unrecognized,
     * non-anonymous source has been filtered out.
     *
     * `null` if there's no ID token stored, or it isn't a well-formed JWT; an empty `amr` claim yields an
     * empty list, not `null`.
     */
    fun currentIdentitySources(appUserID: String): List<String>? =
        currentIDToken(appUserID)?.let { JWT.decode(it) }?.amr

    /**
     * Whether [appUserID]'s currently stored identity is anonymous: every raw value in
     * [currentIdentitySources] equals [IdentitySource.ANONYMOUS]'s raw value, and at least one is listed.
     * `false` if there's nothing to introspect ([currentIdentitySources] is `null` or empty).
     */
    fun isCurrentIdentityAnonymous(appUserID: String): Boolean {
        val sources = currentIdentitySources(appUserID)
        return !sources.isNullOrEmpty() && sources.all { it == IdentitySource.ANONYMOUS.rawValue }
    }

    /**
     * The last raw value in [currentIdentitySources], mapped through [IdentitySource.fromRawValue]. `null`
     * if there's nothing to introspect, or that last entry isn't a source this SDK version recognizes.
     */
    fun currentIdentitySource(appUserID: String): IdentitySource? =
        currentIdentitySources(appUserID)?.lastOrNull()?.let { IdentitySource.fromRawValue(it) }

    // endregion

    // region Authorization headers

    /**
     * The `Authorization` header to attach to a request made on behalf of [appUserID]: a `DPoP` header for a
     * current access token bound to this install's DPoP key, a `Bearer` header for an unbound one, and an empty
     * map otherwise -- when disabled, when no token is available, or when [isIAMEndpoint] is `true`, since the
     * `/auth` endpoints always authenticate with the API key.
     *
     * Deterministic for a given token, so callers can compare it to what an earlier request sent. The proof a
     * bound token also needs is per-request: see [dpopHeaders].
     *
     * @throws DPoPException if the token is bound to a key this install no longer has (the tokens are then
     *   discarded and the listener told), or the key can't be loaded.
     */
    @Throws(DPoPException::class)
    fun authorizationHeaders(appUserID: String, isIAMEndpoint: Boolean): Map<String, String> {
        val token = (if (enabled && !isIAMEndpoint) currentAccessToken(appUserID) else null)
            ?: return emptyMap()

        val boundKeyThumbprint = JWT.decode(token)?.dpopKeyThumbprint

        // tokens bound to a different key (e.g. one that couldn't be restored and was replaced) can never be used
        return if (boundKeyThumbprint != null && dpop != null && dpop.keyThumbprint() != boundKeyThumbprint) {
            discardTokensBoundToAnotherKey(appUserID, token)?.let { throw it }
            // a login or refresh replaced the token while its key was being checked
            authorizationHeaders(appUserID, isIAMEndpoint)
        } else {
            // only a bound token needs a proof, and it must use the `DPoP` scheme rather than `Bearer`
            val scheme = if (boundKeyThumbprint != null) DPoPProofGenerator.AUTHORIZATION_PREFIX else "Bearer "
            mapOf(AUTHORIZATION_HEADER to scheme + token)
        }
    }

    /**
     * The `DPoP` proof header for one attempt of a request sent to [url] with [authorization], its
     * `Authorization` header. Proofs are single-use and bound to [httpMethod] and [url], so every attempt
     * (retries and fallback hosts included) needs its own.
     *
     * `/auth` endpoints ([isIAMEndpoint]) get a proof without an access token, so the tokens they issue are
     * bound to this install's key: without one, the backend would issue unbound tokens, and this install would
     * never be bound again. A `DPoP` [authorization] gets a proof bound to its access token. Anything else gets
     * an empty map.
     *
     * @throws DPoPException if a proof is needed but can't be created. The request would be rejected without one.
     */
    @Throws(DPoPException::class)
    fun dpopHeaders(
        authorization: String?,
        isIAMEndpoint: Boolean,
        httpMethod: String,
        url: URL,
    ): Map<String, String> {
        val accessToken = authorization
            ?.takeIf { it.startsWith(DPoPProofGenerator.AUTHORIZATION_PREFIX) }
            ?.removePrefix(DPoPProofGenerator.AUTHORIZATION_PREFIX)
        val proof = dpop
            ?.takeIf { isIAMEndpoint || accessToken != null }
            ?.proof(httpMethod, url, accessToken, Date())
        return proof?.let { mapOf(DPoPProofGenerator.HEADER_NAME to it) } ?: emptyMap()
    }

    /**
     * Deletes [appUserID]'s tokens and tells the listener the app needs to authenticate again, unless
     * [accessToken] has been replaced.
     *
     * @return the error to throw, or `null` if [accessToken] has been replaced. If another request already deleted
     *   the tokens, that request told the listener.
     */
    private fun discardTokensBoundToAnotherKey(appUserID: String, accessToken: String): DPoPException? {
        val storedAccessToken = synchronized(this) {
            currentAccessToken(appUserID).also { if (it == accessToken) write(appUserID, StoredTokens.EMPTY) }
        }
        if (storedAccessToken != null && storedAccessToken != accessToken) return null

        val message = "The stored IAM tokens are bound to a DPoP key this device no longer has. Log in again."
        if (storedAccessToken != null) {
            errorLog { message }
            report(TokenUpdate.RefreshFailed(appUserID, PurchasesError(PurchasesErrorCode.UnknownError, message)))
        }
        return DPoPException(message)
    }

    // endregion

    // region Bulk operations

    /**
     * Saves all three tokens for [appUserID], e.g. after login or a token refresh. A `null` [refreshToken]
     * or [idToken] clears that slot, mirroring iOS.
     */
    fun saveTokens(appUserID: String, accessToken: String, refreshToken: String?, idToken: String?) {
        replace(appUserID, StoredTokens(accessToken = accessToken, refreshToken = refreshToken, idToken = idToken))
        report(TokenUpdate.AccessToken(appUserID, accessToken))
    }

    /** Clears all three token slots for [appUserID], e.g. for a full logout. */
    fun deleteTokens(appUserID: String) {
        replace(appUserID, StoredTokens.EMPTY)
        report(TokenUpdate.AccessToken(appUserID, null))
    }

    // endregion

    // region Updates

    /**
     * What the update listener hears: a new access token (`null` = cleared), a refresh that failed, or a save or
     * delete that couldn't be persisted.
     */
    /** A change to [appUserID]'s tokens, who may no longer be (or not yet be) the current user. */
    sealed interface TokenUpdate {
        val appUserID: String

        data class AccessToken(override val appUserID: String, val accessToken: String?) : TokenUpdate
        data class RefreshFailed(override val appUserID: String, val error: PurchasesError) : TokenUpdate
        data class SaveFailed(override val appUserID: String, val error: PurchasesError) : TokenUpdate
    }

    /**
     * Sets the one listener told about every save and delete, mirroring iOS's `reportTokenUpdate`. Called on
     * the writing thread; `null` removes it. Never called when disabled.
     */
    fun setTokenUpdateListener(listener: ((TokenUpdate) -> Unit)?) {
        updateListener = listener
    }

    /** Tells the listener [appUserID]'s refresh failed; the refresh itself lives in `TokenAuthenticator`. */
    fun reportRefreshFailure(appUserID: String, error: PurchasesError) {
        report(TokenUpdate.RefreshFailed(appUserID, error))
    }

    // endregion

    /** The tokens a successful `/auth/login` or `/auth/token` call produced. */
    data class TokenSet(val accessToken: String, val refreshToken: String?, val idToken: String?)

    /** Cancels [scope], including storage construction and any writes not yet persisted. */
    fun close() {
        pendingWrites.close()
        scope.cancel()
    }

    private fun report(update: TokenUpdate) {
        if (enabled) updateListener?.invoke(update)
    }

    private fun read(appUserID: String): StoredTokens? =
        synchronized(this) { if (isLoaded) cache[appUserID] else null }

    private fun replace(appUserID: String, tokens: StoredTokens) {
        if (!enabled) return
        synchronized(this) { write(appUserID, tokens) }
    }

    /**
     * Saves [tokens], or deletes them when they're empty, and deletes any legacy items they replace.
     *
     * Legacy tokens are only migrated when there's no saved item, so while legacy items may remain, empty tokens
     * are saved too: deleting the item would let them be migrated back. The next load deletes that empty item.
     *
     * Must hold the lock: writes are sent under it so persistence order matches cache order.
     */
    private fun write(appUserID: String, tokens: StoredTokens) {
        val stored = tokens.takeUnless { it.isEmpty }
        cache[appUserID] = stored
        val write = if (legacyUsers?.contains(appUserID) != false) {
            // The legacy items are kept unless they've been replaced. A logout deletes them regardless.
            PendingWrite(
                tokensKey(appUserID),
                tokens.encode(),
                legacyIdentifiers = legacyKeys(appUserID),
                deletesLegacyIfFailed = stored == null,
                reportsFailureFor = appUserID,
            )
        } else {
            PendingWrite(
                tokensKey(appUserID),
                stored?.encode(),
                legacyIdentifiers = emptyList(),
                deletesLegacyIfFailed = false,
                reportsFailureFor = appUserID,
            )
        }
        enqueue(write)
    }

    // Must hold the lock.
    private fun enqueue(write: PendingWrite) {
        pendingWrites.trySend(write).onFailure {
            // Only after close(), which cancels persistence.
            errorLog(it) { "Failed to queue IAM token write '${write.identifier}'; it will not survive a restart." }
        }
    }

    private fun readStoredTokens(storage: SecureItemStorage): LoadedTokens {
        val identifiers = try {
            storage.allItemIdentifiers()
        } catch (e: SecureStorageException) {
            errorLog(e) { "Failed to list IAM tokens; treating storage as empty." }
            return LoadedTokens(emptyMap(), emptyMap(), unreadableLegacyUsers = emptySet(), isListed = false)
        }
        val tokens = mutableMapOf<String, StoredTokens>()
        val legacy = mutableMapOf<String, StoredTokens>()
        val unreadableLegacy = mutableSetOf<String>()
        // the DPoP fallback key shares this storage, but isn't a token
        for (identifier in identifiers.filter { it != StoredDPoPStrategy.STORAGE_IDENTIFIER }) {
            val legacyField = LegacyField.parse(identifier)
            val value = try {
                storage.readItem(identifier)?.toString(Charsets.UTF_8)
            } catch (e: SecureStorageException) {
                errorLog(e) { "Failed to read IAM token '$identifier'; treating it as absent." }
                legacyField?.let { (appUserID, _) -> unreadableLegacy.add(appUserID) }
                null
            } ?: continue
            when {
                identifier.startsWith(TOKENS_PREFIX) -> StoredTokens.decode(identifier, value)?.let {
                    tokens[identifier.removePrefix(TOKENS_PREFIX)] = it
                }
                legacyField != null -> {
                    val (appUserID, field) = legacyField
                    legacy[appUserID] = field.set(legacy[appUserID] ?: StoredTokens.EMPTY, value)
                }
            }
        }
        return LoadedTokens(tokens, legacy, unreadableLegacy, isListed = true)
    }

    // [stored] is null when storage is unavailable: the cache stays unloaded, but waiters are released.
    private fun finishLoad(stored: LoadedTokens?) {
        val callbacks = synchronized(this) {
            // Writes made while loading are newer than what's on disk.
            stored?.tokens?.forEach { (appUserID, tokens) ->
                if (!cache.containsKey(appUserID)) cache[appUserID] = tokens
            }
            if (stored?.isListed == true) {
                val users = (stored.legacy.keys + stored.unreadableLegacyUsers).toMutableSet()
                legacyUsers = users
                users.forEach { appUserID ->
                    val legacy = stored.legacy[appUserID].takeUnless { appUserID in stored.unreadableLegacyUsers }
                    migrate(appUserID, legacy, isSaved = appUserID in stored.tokens)
                }
                deleteEmptyItems(stored, users)
            }
            isLoaded = stored != null
            isLoadFinished = true
            loadCallbacks.toList().also { loadCallbacks.clear() }
        }
        callbacks.forEach { it(stored != null) }
    }

    /**
     * @param legacy the legacy tokens, or `null` if one couldn't be read: migrating the others would lose it.
     * @param isSaved whether the user has a saved item, which is newer than their legacy items. Tokens written
     *   while loading are newer too, and their write already deletes the legacy items once it's saved.
     *
     * Must hold the lock.
     */
    private fun migrate(appUserID: String, legacy: StoredTokens?, isSaved: Boolean) {
        when {
            isSaved -> deleteLegacyItems(appUserID)
            cache.containsKey(appUserID) || legacy == null -> Unit
            else -> {
                cache[appUserID] = legacy
                enqueue(
                    PendingWrite(
                        tokensKey(appUserID),
                        legacy.encode(),
                        legacyIdentifiers = legacyKeys(appUserID),
                        deletesLegacyIfFailed = false,
                        reportsFailureFor = null,
                    ),
                )
            }
        }
    }

    // Must hold the lock.
    private fun deleteLegacyItems(appUserID: String) {
        legacyKeys(appUserID).forEach { enqueue(deletion(it)) }
    }

    /**
     * Deletes the empty items a logout saved to keep legacy items from being migrated back, once those are gone.
     *
     * Must hold the lock.
     */
    private fun deleteEmptyItems(stored: LoadedTokens, legacyUsers: Set<String>) {
        stored.tokens.forEach { (appUserID, tokens) ->
            // A write made while loading replaces the item anyway.
            val isFromStorage = cache[appUserID] === tokens
            if (tokens.isEmpty && isFromStorage && appUserID !in legacyUsers) {
                cache[appUserID] = null
                enqueue(deletion(tokensKey(appUserID)))
            }
        }
    }

    private fun persist(storage: SecureItemStorage, write: PendingWrite) {
        val writeError = modify(storage, write.identifier, write.value)
        // The legacy items are kept unless they've been replaced, so a migration is retried on the next launch.
        // A logout deletes them regardless. A failed delete is only logged: the next load deletes them again.
        if (writeError == null || write.deletesLegacyIfFailed) {
            write.legacyIdentifiers.forEach { modify(storage, it, value = null) }
        }
        val appUserID = write.reportsFailureFor
        if (writeError != null && appUserID != null) {
            val message = "Failed to save the IAM tokens: ${writeError.message}"
            report(TokenUpdate.SaveFailed(appUserID, PurchasesError(PurchasesErrorCode.UnknownError, message)))
        }
    }

    /** @return the error, or `null` if [value] was written to [identifier] (`null` deletes it). */
    private fun modify(storage: SecureItemStorage, identifier: String, value: ByteArray?): SecureStorageException? =
        try {
            storage.modifyItem(identifier, value, TOKEN_ATTRIBUTES)
            null
        } catch (e: SecureStorageException) {
            errorLog(e) { "Failed to write IAM token item '$identifier'; it will not survive a restart." }
            e
        }

    private fun deletion(identifier: String) = PendingWrite(
        identifier,
        value = null,
        legacyIdentifiers = emptyList(),
        deletesLegacyIfFailed = false,
        reportsFailureFor = null,
    )

    /**
     * A write of [value] to [identifier] (`null` deletes it). Once it succeeds, or even if it fails when
     * [deletesLegacyIfFailed], [legacyIdentifiers] are deleted. A failure is logged, and also reported for
     * [reportsFailureFor] when it's a save or delete the app asked for rather than housekeeping.
     */
    private class PendingWrite(
        val identifier: String,
        val value: ByteArray?,
        val legacyIdentifiers: List<String>,
        val deletesLegacyIfFailed: Boolean,
        val reportsFailureFor: String?,
    )

    /** A user's tokens. Saved as a single item, so they're always read and written together. */
    @Serializable
    private data class StoredTokens(
        @SerialName("access_token") val accessToken: String? = null,
        @SerialName("refresh_token") val refreshToken: String? = null,
        @SerialName("id_token") val idToken: String? = null,
    ) {
        val isEmpty: Boolean get() = accessToken == null && refreshToken == null && idToken == null

        fun encode(): ByteArray = JsonTools.json.encodeToString(serializer(), this).toByteArray(Charsets.UTF_8)

        companion object {
            val EMPTY = StoredTokens()

            fun decode(identifier: String, value: String): StoredTokens? = try {
                JsonTools.json.decodeFromString(serializer(), value)
            } catch (e: SerializationException) {
                errorLog(e) { "Failed to decode IAM tokens '$identifier'; treating them as absent." }
                null
            } catch (e: IllegalArgumentException) {
                errorLog(e) { "Failed to decode IAM tokens '$identifier'; treating them as absent." }
                null
            }
        }
    }

    /**
     * What the load found. [legacy] holds the tokens earlier versions saved as one item each, and
     * [unreadableLegacyUsers] the users with such an item that couldn't be read. [isListed] is `false` if storage
     * couldn't be listed, so nothing is known about legacy items.
     */
    private class LoadedTokens(
        val tokens: Map<String, StoredTokens>,
        val legacy: Map<String, StoredTokens>,
        val unreadableLegacyUsers: Set<String>,
        val isListed: Boolean,
    )

    private enum class LegacyField(val prefix: String) {
        ACCESS("RC-access-"),
        REFRESH("RC-refresh-"),
        ID("RC-id-"),
        ;

        fun set(tokens: StoredTokens, value: String): StoredTokens = when (this) {
            ACCESS -> tokens.copy(accessToken = value)
            REFRESH -> tokens.copy(refreshToken = value)
            ID -> tokens.copy(idToken = value)
        }

        companion object {
            /** The app user ID and field of a legacy token's identifier, or `null` if it isn't one. */
            fun parse(identifier: String): Pair<String, LegacyField>? = entries.firstNotNullOfOrNull { field ->
                identifier.takeIf { it.startsWith(field.prefix) }?.let { it.removePrefix(field.prefix) to field }
            }
        }
    }

    private companion object {
        const val AUTHORIZATION_HEADER = "Authorization"
        const val TOKENS_PREFIX = "RC-tokens-"

        // tokens may be bound to a DPoP key that never leaves this device, so they mustn't either
        val TOKEN_ATTRIBUTES = SecureItemAttributes(includedInBackup = false)

        fun tokensKey(appUserID: String) = "$TOKENS_PREFIX$appUserID"

        fun legacyKeys(appUserID: String) = LegacyField.entries.map { "${it.prefix}$appUserID" }

        suspend fun createStorage(
            context: Context,
            apiKey: String,
            computationDispatcher: CoroutineDispatcher,
            ioDispatcher: CoroutineDispatcher,
        ): SecureItemStorage? {
            val password = derivePassword(apiKey) ?: return null
            return try {
                EncryptedItemStorage.create(
                    context,
                    password,
                    computationDispatcher = computationDispatcher,
                    ioDispatcher = ioDispatcher,
                )
            } catch (e: GeneralSecurityException) {
                errorLog(e) { "Failed to initialize IAM secure storage; IAM login will be unavailable." }
                null
            } finally {
                password.fill('\u0000') // caller's responsibility to zero once consumed
            }
        }
    }
}
