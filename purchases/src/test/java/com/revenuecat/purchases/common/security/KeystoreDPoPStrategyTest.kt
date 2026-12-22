package com.revenuecat.purchases.common.security

import android.os.Build
import android.security.KeyStoreException as AndroidKeyStoreException
import android.security.keystore.KeyPermanentlyInvalidatedException
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.mockk.every
import io.mockk.mockk
import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.api.Assertions.assertThatThrownBy
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import java.io.InputStream
import java.io.OutputStream
import java.security.GeneralSecurityException
import java.security.Key
import java.security.KeyPair
import java.security.KeyStore
import java.security.KeyStoreException
import java.security.KeyStoreSpi
import java.security.PrivateKey
import java.security.ProviderException
import java.security.PublicKey
import java.security.UnrecoverableKeyException
import java.security.cert.Certificate
import java.util.Collections
import java.util.Date
import java.util.Enumeration
import javax.crypto.spec.SecretKeySpec

@RunWith(AndroidJUnit4::class)
@Config(manifest = Config.NONE)
class KeystoreDPoPStrategyTest {

    private val storage = InMemorySecureItemStorage()
    private val keyStore = FakeDPoPKeyStore()

    private fun strategy(storage: SecureItemStorage? = this.storage) =
        KeystoreDPoPStrategy(fallback = StoredDPoPStrategy { storage }, keyStore = keyStore)

    @Test
    fun `uses the existing Keystore key`() {
        val existing = generateP256KeyPair()
        keyStore.key = existing

        assertThat(strategy().publicKey()).isEqualTo(existing.public)
        assertThat(keyStore.generateCount).isZero()
    }

    @Test
    fun `creates a Keystore key when there is none`() {
        val publicKey = strategy().publicKey()

        assertThat(publicKey).isEqualTo(keyStore.key?.public)
        assertThat(storage.items).isEmpty()
    }

    @Test
    fun `signs with the Keystore key`() {
        val strategy = strategy()
        val data = "hello".toByteArray()

        assertThat(verifyDPoPSignature(strategy.publicKey(), data, strategy.signature(data))).isTrue()
    }

    @Test
    fun `creates a P-384 Keystore key when the Keystore supports it`() {
        val strategy = strategy()
        val data = "hello".toByteArray()

        assertThat(strategy.publicKey().dpopCurve).isEqualTo(DPoPCurve.P384)
        assertThat(verifyDPoPSignature(strategy.publicKey(), data, strategy.signature(data))).isTrue()
        assertThat(keyStore.generatedCurves).containsExactly(DPoPCurve.P384)
    }

    @Test
    fun `creates a P-256 Keystore key when the Keystore can't create a P-384 one`() {
        keyStore.unsupportedCurves = setOf(DPoPCurve.P384)

        val strategy = strategy()
        val data = "hello".toByteArray()

        assertThat(strategy.publicKey().dpopCurve).isEqualTo(DPoPCurve.P256)
        assertThat(verifyDPoPSignature(strategy.publicKey(), data, strategy.signature(data))).isTrue()
        assertThat(keyStore.generatedCurves).containsExactly(DPoPCurve.P384, DPoPCurve.P256)
        assertThat(storage.items).isEmpty()
    }

    @Test
    fun `keeps signing with an existing P-256 Keystore key`() {
        val existing = generateP256KeyPair()
        keyStore.key = existing
        val data = "hello".toByteArray()

        val strategy = strategy()

        assertThat(verifyDPoPSignature(existing.public, data, strategy.signature(data))).isTrue()
        assertThat(keyStore.generateCount).isZero()
    }

    @Test
    fun `falls back to a stored key when the Keystore can't create one`() {
        keyStore.generateError = ProviderException("no hardware")

        val publicKey = strategy().publicKey()

        assertThat(keyStore.key).isNull()
        assertThat(publicKey).isEqualTo(StoredDPoPStrategy { storage }.publicKey())
    }

    @Test
    fun `keeps using the fallback key once one is stored`() {
        keyStore.generateError = GeneralSecurityException("no hardware")
        val fallbackKey = strategy().publicKey()

        keyStore.generateError = null

        assertThat(strategy().publicKey()).isEqualTo(fallbackKey)
        assertThat(keyStore.key).isNull()
    }

    @Test
    fun `replaces a permanently invalidated Keystore key`() {
        val invalidated = generateP256KeyPair()
        keyStore.key = invalidated
        keyStore.readError = KeyPermanentlyInvalidatedException("invalidated")

        val publicKey = strategy().publicKey()

        assertThat(keyStore.deleteCount).isEqualTo(1)
        assertThat(publicKey).isNotEqualTo(invalidated.public)
    }

    @Test
    fun `an UnrecoverableKeyException keeps the key and fails the call`() {
        // AndroidDPoPKeyStore rethrows the ones it can tell are permanent as KeyPermanentlyInvalidatedException
        keyStore.key = generateP256KeyPair()
        keyStore.readError = UnrecoverableKeyException("Failed to obtain information about key")

        assertThatThrownBy { strategy().publicKey() }.isInstanceOf(DPoPException::class.java)

        assertThat(keyStore.deleteCount).isZero()
        assertThat(keyStore.generateCount).isZero()
    }

    @Test
    fun `a transient Keystore error keeps the key and fails the call`() {
        keyStore.key = generateP256KeyPair()
        keyStore.readError = KeyStoreException("system error")

        assertThatThrownBy { strategy().publicKey() }.isInstanceOf(DPoPException::class.java)

        assertThat(keyStore.deleteCount).isZero()
        assertThat(keyStore.generateCount).isZero()
        assertThat(storage.items).isEmpty()
    }

    @Test
    fun `a transient ProviderException keeps the key and fails the call`() {
        keyStore.key = generateP256KeyPair()
        keyStore.readError = ProviderException("keystore2 busy")

        assertThatThrownBy { strategy().publicKey() }.isInstanceOf(DPoPException::class.java)

        assertThat(keyStore.deleteCount).isZero()
        assertThat(keyStore.generateCount).isZero()
        assertThat(storage.items).isEmpty()
    }

    @Test
    fun `uses the existing key once a transient Keystore error clears`() {
        val existing = generateP256KeyPair()
        keyStore.key = existing
        keyStore.readError = KeyStoreException("system error")
        val strategy = strategy()
        assertThatThrownBy { strategy.publicKey() }.isInstanceOf(DPoPException::class.java)

        keyStore.readError = null

        assertThat(strategy.publicKey()).isEqualTo(existing.public)
    }

    @Test
    fun `a device without an Android Keystore has no Keystore key`() {
        // Robolectric has no AndroidKeyStore provider
        assertThat(AndroidDPoPKeyStore().read()).isNull()
    }

    @Test
    fun `throws rather than replace a key when storage can't say whether a fallback key exists`() {
        assertThatThrownBy { strategy(storage = null).publicKey() }.isInstanceOf(DPoPException::class.java)
        assertThat(keyStore.generateCount).isZero()
    }

    @Test
    fun `caches the key`() {
        val strategy = strategy()
        strategy.publicKey()
        strategy.signature("hello".toByteArray())

        assertThat(keyStore.readCount).isEqualTo(1)
    }

    // region AndroidDPoPKeyStore

    @Test
    fun `reads the Keystore key with its certificate's public key`() {
        val stored = generateP256KeyPair()
        val spi = FakeKeyStoreSpi(key = stored.private, certificate = FakeCertificate(stored.public))

        val read = AndroidDPoPKeyStore { spi.keyStore() }.read()

        assertThat(read?.private).isEqualTo(stored.private)
        assertThat(read?.public).isEqualTo(stored.public)
    }

    @Test
    fun `reads no key when the Keystore has none`() {
        assertThat(AndroidDPoPKeyStore { FakeKeyStoreSpi().keyStore() }.read()).isNull()
    }

    @Test
    fun `a failed read is a failure, not a missing key`() {
        // keystore2 reports a failed alias check as "no key", so getEntry would have returned null here
        val spi = FakeKeyStoreSpi(
            key = generateP256KeyPair().private,
            keyError = UnrecoverableKeyException("Failed to obtain information about key"),
        )

        assertThatThrownBy { AndroidDPoPKeyStore { spi.keyStore() }.read() }
            .isInstanceOf(UnrecoverableKeyException::class.java)
            .isNotInstanceOf(KeyPermanentlyInvalidatedException::class.java)
    }

    @Test
    fun `a key without a certificate is a failure that may clear`() {
        val spi = FakeKeyStoreSpi(key = generateP256KeyPair().private, certificate = null)

        assertThatThrownBy { AndroidDPoPKeyStore { spi.keyStore() }.read() }
            .isInstanceOf(KeyStoreException::class.java)
    }

    @Test
    @Config(sdk = [Build.VERSION_CODES.TIRAMISU])
    fun `a corrupted key can never be used`() {
        val spi = FakeKeyStoreSpi(
            key = generateP256KeyPair().private,
            keyError = unrecoverable(keystoreError(AndroidKeyStoreException.ERROR_KEY_CORRUPTED)),
        )

        assertThatThrownBy { AndroidDPoPKeyStore { spi.keyStore() }.read() }
            .isInstanceOf(KeyPermanentlyInvalidatedException::class.java)
    }

    @Test
    fun `a key that isn't a private key can never be used`() {
        val spi = FakeKeyStoreSpi(key = SecretKeySpec(ByteArray(16), "AES"))

        assertThatThrownBy { AndroidDPoPKeyStore { spi.keyStore() }.read() }
            .isInstanceOf(KeyPermanentlyInvalidatedException::class.java)
    }

    // endregion AndroidDPoPKeyStore

    // region isPermanentKeyFailure

    @Test
    @Config(sdk = [Build.VERSION_CODES.S_V2])
    fun `nothing is permanent below API 33`() {
        // the cause's error code is hidden before API 33
        assertThat(isPermanentKeyFailure(unrecoverable(Exception("corrupt key")))).isFalse()
    }

    @Test
    @Config(sdk = [Build.VERSION_CODES.TIRAMISU])
    fun `a corrupted key is permanent on API 33+`() {
        assertThat(isPermanentKeyFailure(unrecoverable(keystoreError(AndroidKeyStoreException.ERROR_KEY_CORRUPTED))))
            .isTrue()
    }

    @Test
    @Config(sdk = [Build.VERSION_CODES.TIRAMISU])
    fun `a key that doesn't exist is permanent on API 33+`() {
        val error = unrecoverable(keystoreError(AndroidKeyStoreException.ERROR_KEY_DOES_NOT_EXIST))

        assertThat(isPermanentKeyFailure(error)).isTrue()
    }

    @Test
    @Config(sdk = [Build.VERSION_CODES.TIRAMISU])
    fun `a KeyMint failure is not permanent on API 33+`() {
        // GENERAL_KEYMINT_ERROR is neither transient nor a system error, but covers failures like low memory
        val error = unrecoverable(keystoreError(AndroidKeyStoreException.ERROR_KEYMINT_FAILURE))

        assertThat(isPermanentKeyFailure(error)).isFalse()
    }

    @Test
    @Config(sdk = [Build.VERSION_CODES.TIRAMISU])
    fun `a system error is not permanent on API 33+`() {
        val error = unrecoverable(keystoreError(AndroidKeyStoreException.ERROR_INTERNAL_SYSTEM_ERROR))

        assertThat(isPermanentKeyFailure(error)).isFalse()
    }

    @Test
    @Config(sdk = [Build.VERSION_CODES.TIRAMISU])
    fun `an invalidated key is not permanent on API 33+`() {
        // keystore2 rethrows KeyPermanentlyInvalidatedException like this, without a cause
        assertThat(isPermanentKeyFailure(UnrecoverableKeyException("Key permanently invalidated"))).isFalse()
    }

    private fun unrecoverable(cause: Throwable) =
        UnrecoverableKeyException("Failed to obtain information about key").apply { initCause(cause) }

    private fun keystoreError(errorCode: Int): AndroidKeyStoreException =
        mockk {
            every { numericErrorCode } returns errorCode
            every { cause } returns null
        }

    // endregion isPermanentKeyFailure

    /** Mirrors AndroidKeyStoreSpi, whose alias checks report a failed key read as "no key". */
    private class FakeKeyStoreSpi(
        private val key: Key? = null,
        private val keyError: UnrecoverableKeyException? = null,
        private val certificate: Certificate? = FakeCertificate(generateP256KeyPair().public),
    ) : KeyStoreSpi() {

        fun keyStore(): KeyStore = object : KeyStore(this, null, "Fake") {}.apply { load(null) }

        private val hasReadableKey get() = key != null && keyError == null

        override fun engineGetKey(alias: String?, password: CharArray?): Key? = keyError?.let { throw it } ?: key
        override fun engineGetCertificate(alias: String?): Certificate? = certificate.takeIf { hasReadableKey }
        override fun engineContainsAlias(alias: String?): Boolean = hasReadableKey
        override fun engineIsKeyEntry(alias: String?): Boolean = hasReadableKey
        override fun engineSize(): Int = if (hasReadableKey) 1 else 0
        override fun engineAliases(): Enumeration<String> = Collections.emptyEnumeration()
        override fun engineGetCertificateChain(alias: String?): Array<Certificate>? = null
        override fun engineGetCreationDate(alias: String?): Date? = null
        override fun engineSetKeyEntry(alias: String?, key: Key?, password: CharArray?, chain: Array<Certificate>?) =
            Unit
        override fun engineSetKeyEntry(alias: String?, key: ByteArray?, chain: Array<Certificate>?) = Unit
        override fun engineSetCertificateEntry(alias: String?, cert: Certificate?) = Unit
        override fun engineDeleteEntry(alias: String?) = Unit
        override fun engineIsCertificateEntry(alias: String?): Boolean = false
        override fun engineGetCertificateAlias(cert: Certificate?): String? = null
        override fun engineStore(stream: OutputStream?, password: CharArray?) = Unit
        override fun engineLoad(stream: InputStream?, password: CharArray?) = Unit
    }

    private class FakeCertificate(private val key: PublicKey) : Certificate("X.509") {
        override fun getPublicKey(): PublicKey = key
        override fun getEncoded(): ByteArray = key.encoded
        override fun verify(key: PublicKey?) = Unit
        override fun verify(key: PublicKey?, sigProvider: String?) = Unit
        override fun toString(): String = "FakeCertificate"
    }

    private class FakeDPoPKeyStore : DPoPKeyStore {
        var key: KeyPair? = null
        var readError: Exception? = null
        var generateError: Exception? = null
        var unsupportedCurves: Set<DPoPCurve> = emptySet()
        val generatedCurves = mutableListOf<DPoPCurve>()
        val generateCount get() = generatedCurves.size
        var readCount = 0
        var deleteCount = 0

        override fun read(): KeyPair? {
            readCount++
            readError?.let { throw it }
            return key
        }

        override fun generate(curve: DPoPCurve): KeyPair {
            generatedCurves += curve
            generateError?.let { throw it }
            if (curve in unsupportedCurves) throw ProviderException("${curve.stdName} is not supported")
            return generateKeyPair(curve).also { key = it }
        }

        override fun delete() {
            deleteCount++
            key = null
            readError = null
        }
    }
}
