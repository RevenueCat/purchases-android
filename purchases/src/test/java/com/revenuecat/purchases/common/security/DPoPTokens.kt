package com.revenuecat.purchases.common.security

import org.json.JSONObject

/** An unsigned JWT access token bound (via `cnf.jkt`) to the key with [thumbprint]. */
internal fun dpopBoundAccessToken(thumbprint: String, subject: String = "user"): String {
    val header = """{"alg":"none"}""".toByteArray().base64URLEncoded()
    val payload = JSONObject()
        .put("sub", subject)
        .put("cnf", JSONObject().put("jkt", thumbprint))
        .toString()
        .toByteArray()
        .base64URLEncoded()
    return "$header.$payload."
}
