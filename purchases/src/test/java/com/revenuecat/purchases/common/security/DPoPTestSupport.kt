package com.revenuecat.purchases.common.security

import java.math.BigInteger
import java.security.KeyPair
import java.security.KeyPairGenerator
import java.security.PublicKey
import java.security.Signature
import java.security.interfaces.ECPublicKey
import java.security.spec.ECGenParameterSpec

/** A [SecureItemStorage] kept in memory, recording the attributes each item was saved with. */
internal class InMemorySecureItemStorage : SecureItemStorage {
    val items = mutableMapOf<String, ByteArray>()
    val attributes = mutableMapOf<String, SecureItemAttributes>()
    var failReads = false
    var failWrites = false

    override fun allItemIdentifiers(): List<String> = items.keys.toList()

    override fun readItem(identifier: String): ByteArray? {
        if (failReads) throw SecureStorageException("read failed")
        return items[identifier]
    }

    override fun saveItem(identifier: String, contents: ByteArray, attributes: SecureItemAttributes) {
        if (failWrites) throw SecureStorageException("write failed")
        items[identifier] = contents
        this.attributes[identifier] = attributes
    }

    override fun deleteItem(identifier: String) {
        items.remove(identifier)
        attributes.remove(identifier)
    }
}

/** A [DPoPStrategy] over a software key, for tests that don't care where the key lives. */
internal class InMemoryDPoPStrategy(val keyPair: KeyPair = generateP256KeyPair()) : DPoPStrategy {
    var signatureCount = 0

    override fun publicKey(): ECPublicKey = keyPair.public as ECPublicKey

    override fun signature(data: ByteArray): ByteArray {
        signatureCount++
        return publicKey().dpopCurve.sign(keyPair.private, data)
    }
}

internal fun generateKeyPair(curve: DPoPCurve): KeyPair = KeyPairGenerator.getInstance("EC").run {
    initialize(ECGenParameterSpec(curve.stdName))
    generateKeyPair()
}

internal fun generateP256KeyPair(): KeyPair = generateKeyPair(DPoPCurve.P256)

/**
 * Whether [rawSignature], in JWS's `r || s` form, is a valid signature of [data] by [publicKey], with the algorithm
 * of the key's curve.
 */
internal fun verifyDPoPSignature(publicKey: PublicKey, data: ByteArray, rawSignature: ByteArray): Boolean {
    val curve = (publicKey as ECPublicKey).dpopCurve
    if (rawSignature.size != 2 * curve.coordinateLength) return false
    val r = BigInteger(1, rawSignature.copyOfRange(0, curve.coordinateLength))
    val s = BigInteger(1, rawSignature.copyOfRange(curve.coordinateLength, rawSignature.size))
    val algorithm = if (curve == DPoPCurve.P384) "SHA384withECDSA" else "SHA256withECDSA"
    return Signature.getInstance(algorithm).run {
        initVerify(publicKey)
        update(data)
        verify(derSignature(r, s))
    }
}

private fun derSignature(r: BigInteger, s: BigInteger): ByteArray {
    fun integer(value: BigInteger): ByteArray = value.toByteArray().let { byteArrayOf(0x02, it.size.toByte()) + it }
    val body = integer(r) + integer(s)
    return byteArrayOf(0x30, body.size.toByte()) + body
}
