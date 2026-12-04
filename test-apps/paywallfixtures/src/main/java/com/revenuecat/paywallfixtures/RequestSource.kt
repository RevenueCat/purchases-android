package com.revenuecat.paywallfixtures

import android.content.Context
import android.net.Uri
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.URL

private const val MAX_REQUEST_BYTES = 16 * 1024 * 1024
private const val TIMEOUT_MS = 15_000
private const val HTTPS_PREFIX = "https://"
private const val FILE_PREFIX = "file://"
private const val SCHEME_SEPARATOR = "://"

/** Rendered when the app starts without a request, so the Maestro flow and a launcher tap show a paywall. */
private const val SAMPLE_REQUEST_ASSET = "sample_request.json"

/**
 * Reads the request text from [source]: an https:// URL, a file:// URL, an absolute path, or a path relative to
 * the app's files directory. A null [source] reads the bundled sample.
 */
internal fun readRequestText(context: Context, source: String?): String = when {
    source == null -> context.assets.open(SAMPLE_REQUEST_ASSET).use { it.readCapped() }
    source.startsWith(HTTPS_PREFIX) -> download(source)
    source.startsWith(FILE_PREFIX) -> File(requireNotNull(Uri.parse(source).path)).inputStream().use { it.readCapped() }
    SCHEME_SEPARATOR in source -> throw IllegalArgumentException("Unsupported request URL scheme: $source")
    else -> (File(source).takeIf { it.isAbsolute } ?: File(context.filesDir, source))
        .inputStream().use { it.readCapped() }
}

private fun download(url: String): String {
    val connection = URL(url).openConnection() as HttpURLConnection
    try {
        connection.connectTimeout = TIMEOUT_MS
        connection.readTimeout = TIMEOUT_MS
        val code = connection.responseCode
        check(code == HttpURLConnection.HTTP_OK) { "HTTP $code downloading the request" }
        return connection.inputStream.use { it.readCapped() }
    } finally {
        connection.disconnect()
    }
}

private fun InputStream.readCapped(): String {
    val bytes = readNBytesCompat(MAX_REQUEST_BYTES + 1)
    check(bytes.size <= MAX_REQUEST_BYTES) { "The request is larger than $MAX_REQUEST_BYTES bytes" }
    return String(bytes, Charsets.UTF_8)
}

/** InputStream.readNBytes needs API 33. */
private fun InputStream.readNBytesCompat(limit: Int): ByteArray {
    val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
    val output = ByteArrayOutputStream()
    while (output.size() < limit) {
        val read = read(buffer, 0, minOf(buffer.size, limit - output.size()))
        if (read < 0) break
        output.write(buffer, 0, read)
    }
    return output.toByteArray()
}
