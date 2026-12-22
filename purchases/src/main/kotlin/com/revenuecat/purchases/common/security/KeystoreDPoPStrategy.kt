package com.revenuecat.purchases.common.security

import android.os.Build
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyPermanentlyInvalidatedException
import android.security.keystore.KeyProperties
import androidx.annotation.RequiresApi
import com.revenuecat.purchases.common.errorLog
import com.revenuecat.purchases.common.warnLog
import java.io.IOException
import java.security.GeneralSecurityException
import java.security.KeyPair
import java.security.KeyPairGenerator
import java.security.KeyStore
import java.security.KeyStoreException
import java.security.PrivateKey
import java.security.ProviderException
import java.security.UnrecoverableKeyException
import java.security.interfaces.ECPublicKey
import java.security.spec.ECGenParameterSpec
import android.security.KeyStoreException as AndroidKeyStoreException

/**
 * A [DPoPStrategy] whose private key lives in the Android Keystore, where it's non-exportable, excluded from
 * backups, and hardware-backed on most devices. A new key uses the most preferred [DPoPCurve] the Keystore
 * supports; an existing key keeps its curve.
 *
 * If the Keystore can't create a key, this uses [fallback] instead, and keeps using it while the Keystore has no
 * key, so that tokens bound to it stay valid. A readable Keystore key always wins: checking the fallback first
 * would make every request depend on secure storage, which may not have loaded, or may never load.
 */
internal class KeystoreDPoPStrategy(
    private val fallback: StoredDPoPStrategy,
    private val keyStore: DPoPKeyStore = AndroidDPoPKeyStore(),
) : DPoPStrategy {

    private sealed interface SigningKey {
        class Keystore(val keyPair: KeyPair) : SigningKey
        object Fallback : SigningKey
    }

    // Guarded by `this`, which is held while loading so that concurrent callers don't each create a key.
    private var cachedKey: SigningKey? = null

    override fun publicKey(): ECPublicKey = when (val key = signingKey()) {
        is SigningKey.Keystore -> key.keyPair.public as ECPublicKey
        SigningKey.Fallback -> fallback.publicKey()
    }

    override fun signature(data: ByteArray): ByteArray = when (val key = signingKey()) {
        is SigningKey.Keystore -> (key.keyPair.public as ECPublicKey).dpopCurve.sign(key.keyPair.private, data)
        SigningKey.Fallback -> fallback.signature(data)
    }

    private fun signingKey(): SigningKey = synchronized(this) {
        cachedKey ?: loadOrCreateKey().also { cachedKey = it }
    }

    private fun loadOrCreateKey(): SigningKey {
        readKey()?.let { return SigningKey.Keystore(it) }

        // a stored fallback key means creating a Keystore key failed before.
        // if storage can't tell us, throw rather than risk replacing the key existing tokens are bound to
        return if (fallback.hasStoredKey()) SigningKey.Fallback else createKey()
    }

    // the first curve the Keystore can create a key on, so proofs use the strongest algorithm the device supports
    private fun createKey(): SigningKey {
        for (curve in DPoPCurve.entries) {
            try {
                return SigningKey.Keystore(keyStore.generate(curve))
            } catch (e: GeneralSecurityException) {
                warnLog { "Failed to create ${curve.jwkCurve} DPoP key in the Android Keystore: $e" }
            } catch (e: ProviderException) {
                warnLog { "Failed to create ${curve.jwkCurve} DPoP key in the Android Keystore: $e" }
            }
        }
        warnLog { "Using a software DPoP key instead of the Android Keystore." }
        return SigningKey.Fallback
    }

    /**
     * Reads the Keystore key. One that can never be restored is deleted, so that a new one can replace it.
     *
     * @throws DPoPException if the Keystore fails in a way that may be transient (e.g. keystore2 is busy during
     *   boot or after an OS update): replacing the key then would orphan every token bound to it.
     */
    private fun readKey(): KeyPair? = try {
        keyStore.read()
    } catch (e: KeyPermanentlyInvalidatedException) {
        replaceUnusableKey(e)
    } catch (e: GeneralSecurityException) {
        throw DPoPException("Failed to read DPoP key from the Android Keystore", e)
    } catch (e: ProviderException) {
        // Android Keystore reports some failures as unchecked ProviderExceptions
        throw DPoPException("Failed to read DPoP key from the Android Keystore", e)
    }

    private fun replaceUnusableKey(error: GeneralSecurityException): KeyPair? {
        // TokenManager discards tokens bound to this key and asks the app to log in again
        errorLog(error) { "Stored DPoP key is unusable and will be replaced." }
        try {
            keyStore.delete()
        } catch (e: GeneralSecurityException) {
            warnLog { "Failed to delete unusable DPoP key: $e" }
        } catch (e: ProviderException) {
            warnLog { "Failed to delete unusable DPoP key: $e" }
        }
        return null
    }
}

/** The Keystore operations [KeystoreDPoPStrategy] needs, so its fallback logic can be tested off-device. */
internal interface DPoPKeyStore {

    /**
     * The stored key, or `null` if there is none or the device has no Keystore.
     *
     * @throws KeyPermanentlyInvalidatedException if the stored key can never be used, and any other
     *   [GeneralSecurityException] if the Keystore failed and might succeed later.
     */
    @Throws(GeneralSecurityException::class)
    fun read(): KeyPair?

    /** Creates and stores a key on [curve], replacing any stored key. */
    @Throws(GeneralSecurityException::class)
    fun generate(curve: DPoPCurve): KeyPair

    @Throws(GeneralSecurityException::class)
    fun delete()
}

/**
 * @param loadKeyStore returns the loaded Android Keystore, or `null` if the device has none.
 */
internal class AndroidDPoPKeyStore(
    private val loadKeyStore: () -> KeyStore? = ::loadAndroidKeyStore,
) : DPoPKeyStore {

    private companion object {
        const val ALIAS = "RC-dpop-keystore-key"
    }

    override fun read(): KeyPair? {
        val keyStore = loadKeyStore() ?: return null
        return readPrivateKey(keyStore)?.let { privateKey ->
            // getCertificate also reports keystore2 failures as null, so a missing one may be there on a later read
            val certificate = keyStore.getCertificate(ALIAS)
                ?: throw KeyStoreException("Failed to read the certificate for $ALIAS")
            KeyPair(certificate.publicKey, privateKey)
        }
    }

    // not getEntry: it checks the alias first, and keystore2 reports a failed check as "no key", which would
    // replace the key. getKey returns null only when the key doesn't exist, and throws for anything else.
    private fun readPrivateKey(keyStore: KeyStore): PrivateKey? {
        val key = try {
            keyStore.getKey(ALIAS, null)
        } catch (e: UnrecoverableKeyException) {
            throw if (isPermanentKeyFailure(e)) {
                KeyPermanentlyInvalidatedException("DPoP key can never be used", e)
            } else {
                e
            }
        } ?: return null
        return key as? PrivateKey
            ?: throw KeyPermanentlyInvalidatedException("Unexpected Keystore key for $ALIAS: ${key.javaClass.name}")
    }

    override fun generate(curve: DPoPCurve): KeyPair =
        KeyPairGenerator.getInstance(KeyProperties.KEY_ALGORITHM_EC, ANDROID_KEYSTORE_PROVIDER).run {
            // not StrongBox: it can take hundreds of milliseconds per signature, and every IAM request signs
            initialize(
                KeyGenParameterSpec.Builder(ALIAS, KeyProperties.PURPOSE_SIGN)
                    .setAlgorithmParameterSpec(ECGenParameterSpec(curve.stdName))
                    .setDigests(curve.digest)
                    .build(),
            )
            generateKeyPair()
        }

    override fun delete() {
        loadKeyStore()?.deleteEntry(ALIAS)
    }
}

private const val ANDROID_KEYSTORE_PROVIDER = "AndroidKeyStore"

// no Keystore provider at all (e.g. some emulators and unit tests) means the fallback is used instead.
// one that exists but fails to load throws, so callers don't mistake a transient failure for "no key"
@Throws(GeneralSecurityException::class)
private fun loadAndroidKeyStore(): KeyStore? {
    val keyStore = try {
        KeyStore.getInstance(ANDROID_KEYSTORE_PROVIDER)
    } catch (e: KeyStoreException) {
        warnLog { "Android Keystore is unavailable: $e" }
        return null
    }
    try {
        keyStore.load(null)
    } catch (e: IOException) {
        throw KeyStoreException("Failed to load the Android Keystore", e)
    }
    return keyStore
}

/**
 * Whether [error], from reading a Keystore key, means the key can never be used.
 *
 * keystore2 reports every failure other than "not found" as an [UnrecoverableKeyException], transient ones
 * included, so only its cause can tell them apart. Deleting the key can't be undone, so only error codes that
 * mean the key is gone for good count; anything else keeps it.
 *
 * An invalidated key can't be recognized: keystore2 rethrows [KeyPermanentlyInvalidatedException] without a
 * cause. This key has no user authentication requirement, so it's never invalidated.
 */
internal fun isPermanentKeyFailure(error: UnrecoverableKeyException): Boolean =
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        hasPermanentKeystoreCause(generateSequence<Throwable>(error) { it.cause })
    } else {
        // the error code isn't public here, so a corrupt key and a transient failure look the same and the key
        // is kept. A truly corrupt key then fails DPoP until the app is reinstalled. See AUT-254.
        false
    }

@RequiresApi(Build.VERSION_CODES.TIRAMISU)
private fun hasPermanentKeystoreCause(causes: Sequence<Throwable>): Boolean =
    causes.filterIsInstance<AndroidKeyStoreException>().any {
        when (it.numericErrorCode) {
            AndroidKeyStoreException.ERROR_KEY_CORRUPTED,
            AndroidKeyStoreException.ERROR_KEY_DOES_NOT_EXIST,
            -> true
            else -> false
        }
    }
