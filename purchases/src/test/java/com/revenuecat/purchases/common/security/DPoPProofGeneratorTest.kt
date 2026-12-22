package com.revenuecat.purchases.common.security

import android.util.Base64
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.api.Assertions.assertThatThrownBy
import org.json.JSONObject
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import java.math.BigInteger
import java.net.URL
import java.security.KeyPairGenerator
import java.security.MessageDigest
import java.security.spec.ECGenParameterSpec
import java.util.Date

@RunWith(AndroidJUnit4::class)
@Config(manifest = Config.NONE)
class DPoPProofGeneratorTest {

    private val strategy = InMemoryDPoPStrategy()
    private val generator = DPoPProofGenerator(strategy)
    private val url = URL("https://api.revenuecat.com/v1/customer?foo=bar#fragment")
    private val issuedAt = Date(1_700_000_000_123L)

    // region proof

    @Test
    fun `proof header identifies a dpop JWT signed with ES256 by the strategy's key`() {
        val header = decodeSegment(generator.proof("GET", url, null, issuedAt), 0)

        assertThat(header.getString("typ")).isEqualTo("dpop+jwt")
        assertThat(header.getString("alg")).isEqualTo("ES256")
        val jwk = header.getJSONObject("jwk")
        assertThat(jwk.getString("kty")).isEqualTo("EC")
        assertThat(jwk.getString("crv")).isEqualTo("P-256")
        assertThat(BigInteger(1, decode(jwk.getString("x")))).isEqualTo(strategy.publicKey().w.affineX)
        assertThat(BigInteger(1, decode(jwk.getString("y")))).isEqualTo(strategy.publicKey().w.affineY)
        assertThat(jwk.keys().asSequence().toSet()).containsExactlyInAnyOrder("kty", "crv", "x", "y")
    }

    @Test
    fun `proof payload binds the method, the URL without query or fragment, and the issue time`() {
        val payload = decodeSegment(generator.proof("POST", url, null, issuedAt), 1)

        assertThat(payload.getString("htm")).isEqualTo("POST")
        assertThat(payload.getString("htu")).isEqualTo("https://api.revenuecat.com/v1/customer")
        assertThat(payload.getLong("iat")).isEqualTo(1_700_000_000L)
        assertThat(payload.has("ath")).isFalse()
    }

    @Test
    fun `proof keeps a non-default port in htu`() {
        val payload = decodeSegment(generator.proof("GET", URL("http://localhost:8080/auth/login"), null, issuedAt), 1)

        assertThat(payload.getString("htu")).isEqualTo("http://localhost:8080/auth/login")
    }

    @Test
    fun `proof hashes the access token into ath`() {
        val payload = decodeSegment(generator.proof("GET", url, "access-token", issuedAt), 1)

        val expected = MessageDigest.getInstance("SHA-256").digest("access-token".toByteArray()).base64URLEncoded()
        assertThat(payload.getString("ath")).isEqualTo(expected)
    }

    @Test
    fun `every proof has a unique jti`() {
        val first = decodeSegment(generator.proof("GET", url, null, issuedAt), 1).getString("jti")
        val second = decodeSegment(generator.proof("GET", url, null, issuedAt), 1).getString("jti")

        assertThat(first).isNotEqualTo(second)
    }

    @Test
    fun `proof signature verifies against the strategy's public key`() {
        val proof = generator.proof("GET", url, "access-token", issuedAt)
        val segments = proof.split(".")
        val signingInput = "${segments[0]}.${segments[1]}".toByteArray()

        val signature = decode(segments[2])
        assertThat(signature).hasSize(64)
        assertThat(verifyDPoPSignature(strategy.keyPair.public, signingInput, signature)).isTrue()
    }

    @Test
    fun `a P-384 key signs ES384 proofs`() {
        val p384 = InMemoryDPoPStrategy(generateKeyPair(DPoPCurve.P384))
        val proof = DPoPProofGenerator(p384).proof("GET", url, "access-token", issuedAt)
        val segments = proof.split(".")

        val header = decodeSegment(proof, 0)
        assertThat(header.getString("alg")).isEqualTo("ES384")
        val jwk = header.getJSONObject("jwk")
        assertThat(jwk.getString("crv")).isEqualTo("P-384")
        assertThat(decode(jwk.getString("x"))).hasSize(48)
        assertThat(decode(jwk.getString("y"))).hasSize(48)
        assertThat(BigInteger(1, decode(jwk.getString("x")))).isEqualTo(p384.publicKey().w.affineX)
        val signature = decode(segments[2])
        assertThat(signature).hasSize(96)
        assertThat(verifyDPoPSignature(p384.keyPair.public, "${segments[0]}.${segments[1]}".toByteArray(), signature))
            .isTrue()
    }

    @Test
    fun `proof rejects a key on an unsupported curve`() {
        val p521 = InMemoryDPoPStrategy(
            KeyPairGenerator.getInstance("EC").run {
                initialize(ECGenParameterSpec("secp521r1"))
                generateKeyPair()
            },
        )

        assertThatThrownBy { DPoPProofGenerator(p521).proof("GET", url, null, issuedAt) }
            .isInstanceOf(DPoPException::class.java)
    }

    @Test
    fun `proof propagates a strategy failure`() {
        val failing = object : DPoPStrategy by strategy {
            override fun signature(data: ByteArray): ByteArray = throw DPoPException("boom")
        }

        assertThatThrownBy { DPoPProofGenerator(failing).proof("GET", url, null, issuedAt) }
            .isInstanceOf(DPoPException::class.java)
    }

    // endregion proof

    // region thumbprint

    @Test
    fun `keyThumbprint is the RFC 7638 thumbprint of the public key`() {
        val jwk = decodeSegment(generator.proof("GET", url, null, issuedAt), 0).getJSONObject("jwk")
        val canonical = """{"crv":"P-256","kty":"EC","x":"${jwk.getString("x")}","y":"${jwk.getString("y")}"}"""
        val expected = MessageDigest.getInstance("SHA-256").digest(canonical.toByteArray()).base64URLEncoded()

        assertThat(generator.keyThumbprint()).isEqualTo(expected)
    }

    @Test
    fun `keyThumbprint of a P-384 key uses its curve`() {
        val p384 = DPoPProofGenerator(InMemoryDPoPStrategy(generateKeyPair(DPoPCurve.P384)))
        val jwk = decodeSegment(p384.proof("GET", url, null, issuedAt), 0).getJSONObject("jwk")
        val canonical = """{"crv":"P-384","kty":"EC","x":"${jwk.getString("x")}","y":"${jwk.getString("y")}"}"""
        val expected = MessageDigest.getInstance("SHA-256").digest(canonical.toByteArray()).base64URLEncoded()

        assertThat(p384.keyThumbprint()).isEqualTo(expected)
    }

    @Test
    fun `keyThumbprint differs between keys`() {
        assertThat(generator.keyThumbprint())
            .isNotEqualTo(DPoPProofGenerator(InMemoryDPoPStrategy()).keyThumbprint())
    }

    // endregion thumbprint

    // region encoding

    @Test
    fun `derToRawECDSASignature pads short integers and strips sign bytes`() {
        // r has a sign byte (high bit set), s is short
        val r = ByteArray(32) { 0xFF.toByte() }
        val s = byteArrayOf(0x01, 0x02)
        val der = byteArrayOf(0x30, (4 + 33 + 2).toByte(), 0x02, 33, 0x00) + r + byteArrayOf(0x02, 2) + s

        val raw = derToRawECDSASignature(der, coordinateLength = 32)

        assertThat(raw).hasSize(64)
        assertThat(raw.copyOfRange(0, 32)).isEqualTo(r)
        assertThat(raw.copyOfRange(32, 64)).isEqualTo(ByteArray(30) + s)
    }

    @Test
    fun `derToRawECDSASignature pads to the curve's coordinate length`() {
        val r = ByteArray(48) { 0x7F }
        val s = byteArrayOf(0x01)
        val der = byteArrayOf(0x30, (4 + 48 + 1).toByte(), 0x02, 48) + r + byteArrayOf(0x02, 1) + s

        val raw = derToRawECDSASignature(der, coordinateLength = 48)

        assertThat(raw).hasSize(96)
        assertThat(raw.copyOfRange(0, 48)).isEqualTo(r)
        assertThat(raw.copyOfRange(48, 96)).isEqualTo(ByteArray(47) + s)
    }

    @Test
    fun `derToRawECDSASignature rejects malformed input`() {
        assertThatThrownBy { derToRawECDSASignature(byteArrayOf(0x30, 0x06, 0x02, 0x05, 0x01), 32) }
            .isInstanceOf(DPoPException::class.java)
        assertThatThrownBy { derToRawECDSASignature(byteArrayOf(0x31, 0x00), 32) }
            .isInstanceOf(DPoPException::class.java)
    }

    @Test
    fun `base64URLEncoded is unpadded base64url`() {
        assertThat(byteArrayOf(0xFB.toByte(), 0xFF.toByte()).base64URLEncoded()).isEqualTo("-_8")
    }

    // endregion encoding

    private fun decodeSegment(jwt: String, index: Int): JSONObject = JSONObject(String(decode(jwt.split(".")[index])))

    private fun decode(value: String): ByteArray =
        Base64.decode(value, Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING)
}
