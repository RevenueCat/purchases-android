package com.revenuecat.purchases.common.security

import android.util.Base64
import org.json.JSONObject
import java.math.BigInteger
import java.net.URL
import java.security.GeneralSecurityException
import java.security.MessageDigest
import java.security.PrivateKey
import java.security.ProviderException
import java.security.Signature
import java.security.interfaces.ECKey
import java.security.interfaces.ECPublicKey
import java.util.Date
import java.util.UUID

/**
 * Holds the key that DPoP proofs (RFC 9449) are signed with, and that IAM tokens get bound to. Its curve
 * decides the proofs' algorithm: see [DPoPCurve].
 *
 * There is one key per install, not per user: logging in with `link_to_id` requires a proof from the same key
 * the previous user's ID token was bound to.
 */
internal interface DPoPStrategy {

    /** The public half of the signing key. */
    @Throws(DPoPException::class)
    fun publicKey(): ECPublicKey

    /** Signs [data] with the algorithm of the key's curve, returning the raw `r || s` signature JWS expects. */
    @Throws(DPoPException::class)
    fun signature(data: ByteArray): ByteArray
}

/**
 * The curves a DPoP key can use, most preferred first, each with the JWS algorithm (RFC 7518 section 3.4) its
 * proofs are signed with.
 *
 * @property stdName the curve's name for [java.security.spec.ECGenParameterSpec]
 * @property digest the digest its signature algorithm uses, as Android Keystore names it
 */
internal enum class DPoPCurve(
    val jwsAlgorithm: String,
    val jwkCurve: String,
    val coordinateLength: Int,
    val stdName: String,
    val digest: String,
    private val signatureAlgorithm: String,
) {
    P384(
        jwsAlgorithm = "ES384",
        jwkCurve = "P-384",
        coordinateLength = 48,
        stdName = "secp384r1",
        digest = "SHA-384",
        signatureAlgorithm = "SHA384withECDSA",
    ),
    P256(
        jwsAlgorithm = "ES256",
        jwkCurve = "P-256",
        coordinateLength = 32,
        stdName = "secp256r1",
        digest = "SHA-256",
        signatureAlgorithm = "SHA256withECDSA",
    ),
    ;

    /** Signs [data] with [privateKey], a key on this curve, returning the raw `r || s` signature JWS expects. */
    @Throws(DPoPException::class)
    fun sign(privateKey: PrivateKey, data: ByteArray): ByteArray {
        val der = try {
            Signature.getInstance(signatureAlgorithm).run {
                initSign(privateKey)
                update(data)
                sign()
            }
        } catch (e: GeneralSecurityException) {
            throw DPoPException("Failed to sign DPoP proof", e)
        } catch (e: ProviderException) {
            // Android Keystore reports some failures as unchecked ProviderExceptions
            throw DPoPException("Failed to sign DPoP proof", e)
        }
        return derToRawECDSASignature(der, coordinateLength)
    }
}

/** The curve of this key. */
internal val ECKey.dpopCurve: DPoPCurve
    @Throws(DPoPException::class)
    get() = DPoPCurve.entries.firstOrNull { it.coordinateLength * Byte.SIZE_BITS == params.curve.field.fieldSize }
        ?: throw DPoPException("Unsupported DPoP key curve: ${params.curve.field.fieldSize} bits")

/** A DPoP key or proof couldn't be created. A request that needs a proof can't be sent without one. */
internal class DPoPException(message: String, cause: Throwable? = null) : Exception(message, cause)

/** Builds DPoP proofs signed by [strategy]'s key. */
internal class DPoPProofGenerator(private val strategy: DPoPStrategy) {

    companion object {
        const val HEADER_NAME = "DPoP"

        // DPoP-bound access tokens use the `DPoP` authorization scheme (RFC 9449 section 7.1)
        const val AUTHORIZATION_PREFIX = "DPoP "
    }

    @Volatile
    private var cachedThumbprint: String? = null

    /**
     * Creates a single-use proof for one request.
     *
     * @param httpMethod the request's HTTP method
     * @param url the exact URL the request is sent to; the backend compares `htu` to it literally
     * @param accessToken the access token sent with the request, if any
     * @param issuedAt the proof's `iat`
     * @return the value of the `DPoP` header
     */
    @Throws(DPoPException::class)
    fun proof(httpMethod: String, url: URL, accessToken: String?, issuedAt: Date): String {
        val curve = strategy.publicKey().dpopCurve
        val header = JSONObject()
            .put("typ", "dpop+jwt")
            .put("alg", curve.jwsAlgorithm)
            .put("jwk", JSONObject(publicJWK()))

        val payload = JSONObject()
            .put("jti", UUID.randomUUID().toString())
            .put("htm", httpMethod)
            .put("htu", htu(url))
            .put("iat", issuedAt.time / MILLIS_PER_SECOND)
        accessToken?.let { payload.put("ath", sha256(it.toByteArray(Charsets.UTF_8)).base64URLEncoded()) }

        val signingInput = header.toString().toByteArray(Charsets.UTF_8).base64URLEncoded() + "." +
            payload.toString().toByteArray(Charsets.UTF_8).base64URLEncoded()
        val signature = strategy.signature(signingInput.toByteArray(Charsets.UTF_8))
        return signingInput + "." + signature.base64URLEncoded()
    }

    /** The RFC 7638 thumbprint of the public key: the value a bound token's `cnf.jkt` claim holds. */
    @Throws(DPoPException::class)
    fun keyThumbprint(): String = cachedThumbprint ?: computeThumbprint().also { cachedThumbprint = it }

    private fun computeThumbprint(): String {
        // RFC 7638 hashes the required members in lexicographic order, with no whitespace. Built by hand
        // since JSONObject guarantees neither the order nor the escaping.
        val jwk = publicJWK()
        val canonical = """{"crv":"${jwk["crv"]}","kty":"${jwk["kty"]}","x":"${jwk["x"]}","y":"${jwk["y"]}"}"""
        return sha256(canonical.toByteArray(Charsets.UTF_8)).base64URLEncoded()
    }

    /** The public key as a JWK (RFC 7517), with only the members RFC 7638 requires. */
    private fun publicJWK(): Map<String, String> {
        val publicKey = strategy.publicKey()
        val curve = publicKey.dpopCurve
        return mapOf(
            "kty" to "EC",
            "crv" to curve.jwkCurve,
            "x" to publicKey.w.affineX.toFixedLengthBytes(curve.coordinateLength).base64URLEncoded(),
            "y" to publicKey.w.affineY.toFixedLengthBytes(curve.coordinateLength).base64URLEncoded(),
        )
    }

    /** The `htu` claim: the request URL without its query or fragment. */
    private fun htu(url: URL): String = URL(url.protocol, url.host, url.port, url.path).toString()
}

private const val MILLIS_PER_SECOND = 1000L

/**
 * Converts a DER `SEQUENCE { INTEGER r, INTEGER s }` ECDSA signature to the raw `r || s` form, each padded to
 * [coordinateLength] bytes.
 */
@Throws(DPoPException::class)
internal fun derToRawECDSASignature(der: ByteArray, coordinateLength: Int): ByteArray {
    // P-384 signatures are at most 104 bytes, so every DER length here fits in a single byte
    var offset = 0
    fun readByte(): Int {
        if (offset >= der.size) throw DPoPException("Malformed ECDSA signature")
        return der[offset++].toInt() and BYTE_MASK
    }
    fun readInteger(): BigInteger {
        if (readByte() != DER_INTEGER) throw DPoPException("Malformed ECDSA signature")
        val length = readByte()
        if (offset + length > der.size) throw DPoPException("Malformed ECDSA signature")
        return BigInteger(1, der.copyOfRange(offset, offset + length)).also { offset += length }
    }

    if (readByte() != DER_SEQUENCE) throw DPoPException("Malformed ECDSA signature")
    readByte() // sequence length
    val r = readInteger()
    val s = readInteger()
    return r.toFixedLengthBytes(coordinateLength) + s.toFixedLengthBytes(coordinateLength)
}

private const val BYTE_MASK = 0xFF
private const val DER_SEQUENCE = 0x30
private const val DER_INTEGER = 0x02

/** The unsigned big-endian bytes of this integer, left-padded with zeros to [length]. */
internal fun BigInteger.toFixedLengthBytes(length: Int): ByteArray {
    // toByteArray() is signed, so it may carry an extra leading zero byte
    val bytes = toByteArray().dropWhile { it == 0.toByte() }.toByteArray()
    if (bytes.size > length) throw DPoPException("Value too large for $length bytes")
    return ByteArray(length - bytes.size) + bytes
}

/** The base64url encoding of these bytes, without padding (RFC 4648 section 5). */
internal fun ByteArray.base64URLEncoded(): String =
    Base64.encodeToString(this, Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING)

private fun sha256(data: ByteArray): ByteArray = MessageDigest.getInstance("SHA-256").digest(data)
