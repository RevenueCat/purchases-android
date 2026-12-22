package com.revenuecat.purchases.common.networking

import org.json.JSONObject
import java.net.URL

internal data class HTTPRequest(
    val fullURL: URL,
    val headers: Map<String, String>,
    val body: JSONObject?,
) {
    companion object {
        const val ETAG_HEADER_NAME = "X-RevenueCat-ETag"
        const val LAST_REFRESH_TIME_HEADER_NAME = "X-RC-Last-Refresh-Time"
        const val POST_PARAMS_HASH = "X-Post-Params-Hash"
        const val WORKFLOW_PREVIEW_TOKEN_HEADER_NAME = "X-RC-Workflow-Preview-Token"
        const val IDEMPOTENCY_KEY_HEADER_NAME = "Idempotency-Key"
        const val PRICE_STRING_HEADER_NAME = "price_string"
        const val MARKETPLACE_HEADER_NAME = "marketplace"

        // The characters that the HTTP spec allows in a header name.
        private val VALID_HEADER_NAME_REGEX = Regex("""[A-Za-z0-9!#\$%&'*+.\^_`|~-]+""")

        // Visible ASCII characters, spaces and tabs.
        private val VALID_HEADER_VALUE_REGEX = Regex("""[\x20-\x7E\t]*""")

        fun isValidHeader(name: String, value: String): Boolean =
            VALID_HEADER_NAME_REGEX.matches(name) && VALID_HEADER_VALUE_REGEX.matches(value)
    }
}
