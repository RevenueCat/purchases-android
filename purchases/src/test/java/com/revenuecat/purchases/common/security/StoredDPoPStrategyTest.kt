package com.revenuecat.purchases.common.security

import android.util.Base64
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.api.Assertions.assertThatThrownBy
import org.json.JSONObject
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(manifest = Config.NONE)
class StoredDPoPStrategyTest {

    private val storage = InMemorySecureItemStorage()
    private val strategy = StoredDPoPStrategy { storage }

    @Test
    fun `creates a key and stores it outside of backups`() {
        assertThat(strategy.hasStoredKey()).isFalse()

        strategy.publicKey()

        assertThat(strategy.hasStoredKey()).isTrue()
        assertThat(storage.attributes[StoredDPoPStrategy.STORAGE_IDENTIFIER]?.includedInBackup).isFalse()
    }

    @Test
    fun `signatures verify against the public key`() {
        val data = "hello".toByteArray()

        assertThat(verifyDPoPSignature(strategy.publicKey(), data, strategy.signature(data))).isTrue()
    }

    @Test
    fun `creates a P-384 key`() {
        assertThat(strategy.publicKey().dpopCurve).isEqualTo(DPoPCurve.P384)
    }

    @Test
    fun `keeps signing with a stored P-256 key`() {
        val stored = generateP256KeyPair()
        storage.items[StoredDPoPStrategy.STORAGE_IDENTIFIER] = JSONObject()
            .put("private", Base64.encodeToString(stored.private.encoded, Base64.NO_WRAP))
            .put("public", Base64.encodeToString(stored.public.encoded, Base64.NO_WRAP))
            .toString()
            .toByteArray()
        val data = "hello".toByteArray()

        assertThat(strategy.publicKey()).isEqualTo(stored.public)
        assertThat(verifyDPoPSignature(stored.public, data, strategy.signature(data))).isTrue()
    }

    @Test
    fun `another instance restores the stored key`() {
        val publicKey = strategy.publicKey()

        assertThat(StoredDPoPStrategy { storage }.publicKey()).isEqualTo(publicKey)
    }

    @Test
    fun `an unusable stored key is replaced`() {
        storage.items[StoredDPoPStrategy.STORAGE_IDENTIFIER] = "garbage".toByteArray()

        val publicKey = strategy.publicKey()

        assertThat(StoredDPoPStrategy { storage }.publicKey()).isEqualTo(publicKey)
        assertThat(String(storage.items.getValue(StoredDPoPStrategy.STORAGE_IDENTIFIER))).isNotEqualTo("garbage")
    }

    @Test
    fun `an unreadable stored key is replaced`() {
        val original = strategy.publicKey()
        storage.failReads = true

        val replacement = StoredDPoPStrategy { storage }.publicKey()

        assertThat(replacement).isNotEqualTo(original)
    }

    @Test
    fun `throws when storage is unavailable`() {
        val unavailable = StoredDPoPStrategy { null }

        assertThatThrownBy { unavailable.publicKey() }.isInstanceOf(DPoPException::class.java)
        assertThatThrownBy { unavailable.hasStoredKey() }.isInstanceOf(DPoPException::class.java)
    }

    @Test
    fun `throws rather than using a key it couldn't store`() {
        storage.failWrites = true

        assertThatThrownBy { strategy.publicKey() }.isInstanceOf(DPoPException::class.java)
    }

    @Test
    fun `becomes usable once storage is available`() {
        var available: SecureItemStorage? = null
        val lateStrategy = StoredDPoPStrategy { available }
        assertThatThrownBy { lateStrategy.publicKey() }.isInstanceOf(DPoPException::class.java)

        available = storage

        assertThat(lateStrategy.publicKey()).isNotNull
    }
}
