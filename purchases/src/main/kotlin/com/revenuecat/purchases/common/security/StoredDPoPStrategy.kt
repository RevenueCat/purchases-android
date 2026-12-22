package com.revenuecat.purchases.common.security

import android.util.Base64
import com.revenuecat.purchases.common.errorLog
import com.revenuecat.purchases.common.warnLog
import org.json.JSONException
import org.json.JSONObject
import java.security.GeneralSecurityException
import java.security.KeyFactory
import java.security.KeyPair
import java.security.KeyPairGenerator
import java.security.interfaces.ECPublicKey
import java.security.spec.ECGenParameterSpec
import java.security.spec.PKCS8EncodedKeySpec
import java.security.spec.X509EncodedKeySpec

/**
 * A [DPoPStrategy] whose private key is kept in [SecureItemStorage], for devices whose Android Keystore can't
 * create one.
 *
 * @param storage the storage to keep the key in, or `null` while it's unavailable (e.g. not yet loaded)
 */
internal class StoredDPoPStrategy(private val storage: () -> SecureItemStorage?) : DPoPStrategy {

    companion object {
        const val STORAGE_IDENTIFIER = "RC-dpop-stored-key"

        private const val PRIVATE_KEY = "private"
        private const val PUBLIC_KEY = "public"

        // DPoP keys never leave this device
        private val ATTRIBUTES = SecureItemAttributes(includedInBackup = false)
    }

    // Guarded by `this`, which is held while loading so that concurrent callers don't each create a key.
    private var cachedKey: KeyPair? = null

    /**
     * Whether a key has already been stored.
     * @throws DPoPException if storage is unavailable or can't be checked
     */
    @Throws(DPoPException::class)
    fun hasStoredKey(): Boolean = try {
        requireStorage().containsItem(STORAGE_IDENTIFIER)
    } catch (e: SecureStorageException) {
        throw DPoPException("Failed to check for a stored DPoP key", e)
    }

    override fun publicKey(): ECPublicKey = keyPair().public as ECPublicKey

    override fun signature(data: ByteArray): ByteArray = keyPair().let { key ->
        (key.public as ECPublicKey).dpopCurve.sign(key.private, data)
    }

    private fun keyPair(): KeyPair = synchronized(this) {
        cachedKey ?: loadOrCreateKey().also { cachedKey = it }
    }

    private fun loadOrCreateKey(): KeyPair {
        val storage = requireStorage()
        readKey(storage)?.let { return it }

        val newKey = try {
            KeyPairGenerator.getInstance("EC").run {
                // every JCA provider can make the most preferred curve, so there's nothing to fall back to
                initialize(ECGenParameterSpec(DPoPCurve.entries.first().stdName))
                generateKeyPair()
            }
        } catch (e: GeneralSecurityException) {
            throw DPoPException("Failed to create DPoP key", e)
        }

        try {
            storage.saveItem(STORAGE_IDENTIFIER, encode(newKey), ATTRIBUTES)
        } catch (e: SecureStorageException) {
            // an unsaved key would be replaced on the next launch, orphaning every token bound to it
            throw DPoPException("Failed to store DPoP key", e)
        }
        return newKey
    }

    /** Reads the stored key. A key that can't be restored is deleted, so that a new one can replace it. */
    private fun readKey(storage: SecureItemStorage): KeyPair? {
        val data = try {
            storage.readItem(STORAGE_IDENTIFIER) ?: return null
        } catch (e: SecureStorageException) {
            // e.g. encrypted with a different API key's password: as unusable as a corrupt key
            warnLog { "Failed to read DPoP key: $e" }
            null
        }

        return try {
            data?.let { decode(it) } ?: throw DPoPException("Unreadable DPoP key")
        } catch (@Suppress("TooGenericExceptionCaught") e: Exception) {
            // TokenManager discards tokens bound to this key and asks the app to log in again
            errorLog(e) { "Stored DPoP key is unusable and will be replaced." }
            try {
                storage.deleteItem(STORAGE_IDENTIFIER)
            } catch (deleteError: SecureStorageException) {
                warnLog { "Failed to delete unusable DPoP key: $deleteError" }
            }
            null
        }
    }

    private fun requireStorage(): SecureItemStorage =
        storage() ?: throw DPoPException("DPoP key storage is unavailable")

    private fun encode(key: KeyPair): ByteArray = JSONObject()
        .put(PRIVATE_KEY, Base64.encodeToString(key.private.encoded, Base64.NO_WRAP))
        .put(PUBLIC_KEY, Base64.encodeToString(key.public.encoded, Base64.NO_WRAP))
        .toString()
        .toByteArray(Charsets.UTF_8)

    @Throws(GeneralSecurityException::class, JSONException::class)
    private fun decode(data: ByteArray): KeyPair {
        val json = JSONObject(data.toString(Charsets.UTF_8))
        val factory = KeyFactory.getInstance("EC")
        val privateBytes = Base64.decode(json.getString(PRIVATE_KEY), Base64.NO_WRAP)
        val publicBytes = Base64.decode(json.getString(PUBLIC_KEY), Base64.NO_WRAP)
        val privateKey = factory.generatePrivate(PKCS8EncodedKeySpec(privateBytes))
        val publicKey = factory.generatePublic(X509EncodedKeySpec(publicBytes))
        return KeyPair(publicKey, privateKey)
    }
}
