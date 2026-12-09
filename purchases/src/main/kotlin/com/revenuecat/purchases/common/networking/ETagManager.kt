package com.revenuecat.purchases.common.networking

import android.content.Context
import android.content.SharedPreferences
import androidx.annotation.VisibleForTesting
import com.revenuecat.purchases.InternalRevenueCatAPI
import com.revenuecat.purchases.VerificationResult
import com.revenuecat.purchases.common.DateProvider
import com.revenuecat.purchases.common.DefaultDateProvider
import com.revenuecat.purchases.common.LogIntent
import com.revenuecat.purchases.common.caching.PayloadFileStore
import com.revenuecat.purchases.common.errorLog
import com.revenuecat.purchases.common.log
import com.revenuecat.purchases.common.verification.SignatureVerificationResult
import com.revenuecat.purchases.strings.NetworkStrings
import com.revenuecat.purchases.utils.isAndroidNOrNewer
import org.json.JSONException
import org.json.JSONObject
import java.util.Date

@VisibleForTesting(otherwise = VisibleForTesting.PRIVATE)
internal data class ETagData(
    val eTag: String,
    val lastRefreshTime: Date?,
)

/**
 * Everything the ETag cache persists about a response except its payload, stored as a small flat JSON
 * under the URL key; the payload lives in a [PayloadFileStore] file. The prefs file name is versioned,
 * which keeps downgrades safe: older SDKs read their own file and simply refetch, and their file is
 * deleted, unparsed, at the next upgraded launch ([ETagManager.deleteLegacyPreferencesFile]).
 *
 * `origin` is intentionally not persisted: stored results always read back as [HTTPResult.Origin.CACHE].
 */
@OptIn(InternalRevenueCatAPI::class)
@VisibleForTesting(otherwise = VisibleForTesting.PRIVATE)
internal data class ETagCacheMetadata(
    val eTagData: ETagData,
    val responseCode: Int,
    val requestDate: Date?,
    val verificationResult: VerificationResult,
    val isLoadShedderResponse: Boolean,
    val isFallbackURL: Boolean,
    /**
     * CRC32 of the stored payload, verified on read. Kept here rather than inside the payload file
     * because [ETagManager.storeResult] writes the file before committing these prefs: a
     * self-describing file would still validate after a crash between the two, serving fresh bytes
     * under the previous entry's eTag.
     */
    val payloadChecksum: Long,
) {
    fun serialize(): String {
        return JSONObject().apply {
            put(SERIALIZATION_NAME_ETAG, eTagData.eTag)
            eTagData.lastRefreshTime?.let { put(SERIALIZATION_NAME_LAST_REFRESH_TIME, it.time) }
            put(SERIALIZATION_NAME_RESPONSE_CODE, responseCode)
            requestDate?.let { put(SERIALIZATION_NAME_REQUEST_DATE, it.time) }
            put(SERIALIZATION_NAME_VERIFICATION_RESULT, verificationResult.name)
            put(SERIALIZATION_NAME_IS_LOAD_SHEDDER_RESPONSE, isLoadShedderResponse)
            put(SERIALIZATION_NAME_IS_FALLBACK_URL, isFallbackURL)
            put(SERIALIZATION_NAME_PAYLOAD_CHECKSUM, payloadChecksum)
        }.toString()
    }

    fun toHTTPResult(payload: String): HTTPResult {
        return HTTPResult(
            responseCode,
            payload,
            HTTPResult.Origin.CACHE,
            requestDate,
            verificationResult.toSignatureVerificationResult(),
            isLoadShedderResponse,
            isFallbackURL,
        )
    }

    companion object {
        private const val SERIALIZATION_NAME_ETAG = "eTag"
        private const val SERIALIZATION_NAME_LAST_REFRESH_TIME = "lastRefreshTime"
        private const val SERIALIZATION_NAME_RESPONSE_CODE = "responseCode"
        private const val SERIALIZATION_NAME_REQUEST_DATE = "requestDate"
        private const val SERIALIZATION_NAME_VERIFICATION_RESULT = "verificationResult"
        private const val SERIALIZATION_NAME_IS_LOAD_SHEDDER_RESPONSE = "isLoadShedderResponse"
        private const val SERIALIZATION_NAME_IS_FALLBACK_URL = "isFallbackURL"
        private const val SERIALIZATION_NAME_PAYLOAD_CHECKSUM = "payloadChecksum"

        fun fromResult(result: HTTPResult, eTagData: ETagData, payloadChecksum: Long): ETagCacheMetadata {
            return ETagCacheMetadata(
                eTagData = eTagData,
                responseCode = result.responseCode,
                requestDate = result.requestDate,
                verificationResult = result.verificationResult.result,
                isLoadShedderResponse = result.isLoadShedderResponse,
                isFallbackURL = result.isFallbackURL,
                payloadChecksum = payloadChecksum,
            )
        }

        /**
         * Null when [serialized] is unparseable, including older formats that stored a payload size
         * instead of a checksum, which therefore read as a miss rather than being served unverified.
         */
        @Suppress("SwallowedException")
        fun deserialize(serialized: String): ETagCacheMetadata? {
            return try {
                val jsonObject = JSONObject(serialized)
                val lastRefreshTime = jsonObject.optLong(SERIALIZATION_NAME_LAST_REFRESH_TIME, -1L)
                    .takeIf { it != -1L }
                    ?.let { Date(it) }
                val requestDate = jsonObject.optLong(SERIALIZATION_NAME_REQUEST_DATE, -1L)
                    .takeIf { it != -1L }
                    ?.let { Date(it) }
                val verificationResult = if (jsonObject.has(SERIALIZATION_NAME_VERIFICATION_RESULT)) {
                    VerificationResult.valueOf(jsonObject.getString(SERIALIZATION_NAME_VERIFICATION_RESULT))
                } else {
                    VerificationResult.NOT_REQUESTED
                }
                ETagCacheMetadata(
                    eTagData = ETagData(jsonObject.getString(SERIALIZATION_NAME_ETAG), lastRefreshTime),
                    responseCode = jsonObject.getInt(SERIALIZATION_NAME_RESPONSE_CODE),
                    requestDate = requestDate,
                    verificationResult = verificationResult,
                    isLoadShedderResponse = jsonObject.optBoolean(SERIALIZATION_NAME_IS_LOAD_SHEDDER_RESPONSE, false),
                    isFallbackURL = jsonObject.optBoolean(SERIALIZATION_NAME_IS_FALLBACK_URL, false),
                    payloadChecksum = jsonObject.getLong(SERIALIZATION_NAME_PAYLOAD_CHECKSUM),
                )
            } catch (e: JSONException) {
                null
            } catch (e: IllegalArgumentException) {
                null
            }
        }
    }
}

@OptIn(InternalRevenueCatAPI::class)
@Suppress("TooManyFunctions")
internal class ETagManager(
    context: Context,
    private val prefs: Lazy<SharedPreferences> = lazy {
        // The unlink is negligible next to the blocking prefs load that follows, and the first prefs
        // touch is normally an ETag header read on a dispatcher thread anyway.
        deleteLegacyPreferencesFile(context)
        initializeSharedPreferences(context)
    },
    private val dateProvider: DateProvider = DefaultDateProvider(),
    private val payloadStore: PayloadFileStore = PayloadFileStore(context.cacheDir, PAYLOAD_DIRECTORY_NAME),
) {

    internal fun getETagHeaders(
        urlString: String,
        verificationRequested: Boolean,
        refreshETag: Boolean = false,
    ): Map<String, String?> {
        val metadata = if (refreshETag) null else getStoredMetadata(urlString)
        val eTagData = metadata?.eTagData?.takeIf { shouldUseETag(metadata.verificationResult, verificationRequested) }
        return mapOf(
            HTTPRequest.ETAG_HEADER_NAME to eTagData?.eTag.orEmpty(),
            HTTPRequest.LAST_REFRESH_TIME_HEADER_NAME to eTagData?.lastRefreshTime?.time?.toString(),
        )
    }

    @Suppress("LongParameterList")
    internal fun getHTTPResultFromCacheOrBackend(
        responseCode: Int,
        payload: String,
        eTagHeader: String?,
        urlString: String,
        refreshETag: Boolean,
        requestDate: Date?,
        verificationResult: SignatureVerificationResult,
        isLoadShedderResponse: Boolean,
        isFallbackURL: Boolean,
    ): HTTPResult? {
        val resultFromBackend = HTTPResult(
            responseCode,
            payload,
            HTTPResult.Origin.BACKEND,
            requestDate,
            verificationResult,
            isLoadShedderResponse,
            isFallbackURL,
        )
        eTagHeader?.let { eTagInResponse ->
            if (shouldUseCachedVersion(responseCode)) {
                val storedResult = getStoredResultForETag(urlString, eTagInResponse)?.let { storedResult ->
                    storedResult.copy(
                        // This assumes we won't store verification failures in the cache and we will clear the cache
                        // when enabling verification.
                        verificationResult = verificationResult,
                        requestDate = requestDate ?: storedResult.requestDate,
                    )
                }
                return storedResult
                    ?: if (refreshETag) {
                        log(LogIntent.WARNING) { NetworkStrings.ETAG_CALL_ALREADY_RETRIED.format(resultFromBackend) }
                        resultFromBackend
                    } else {
                        null
                    }
            }

            storeBackendResultIfNoError(urlString, resultFromBackend, eTagInResponse)
        }
        return resultFromBackend
    }

    internal fun shouldUseCachedVersion(responseCode: Int) = responseCode == RCHTTPStatusCodes.NOT_MODIFIED

    internal fun getStoredResult(urlString: String): HTTPResult? {
        return getStoredMetadata(urlString)?.let { readStoredResult(urlString, it) }
    }

    // A 304 only vouches for the eTag it carries, so the stored payload is used only when it was stored
    // under that same eTag. Anything else reads as a miss.
    private fun getStoredResultForETag(urlString: String, eTag: String): HTTPResult? {
        return getStoredMetadata(urlString)
            ?.takeIf { it.eTagData.eTag == eTag }
            ?.let { readStoredResult(urlString, it) }
    }

    private fun readStoredResult(urlString: String, metadata: ETagCacheMetadata): HTTPResult? {
        // Lock-free read: a store racing this fails the checksum, costing one spurious miss plus its
        // refresh retry. Without that check a bad entry never heals, because HTTPResult.body swallows
        // the parse failure and the server keeps answering 304 for its eTag.
        val payload = payloadStore.read(urlString, metadata.payloadChecksum) ?: return null
        return metadata.toHTTPResult(payload)
    }

    internal fun storeBackendResultIfNoError(
        urlString: String,
        resultFromBackend: HTTPResult,
        eTagInResponse: String,
    ) {
        if (shouldStoreBackendResult(resultFromBackend)) {
            storeResult(urlString, resultFromBackend, eTagInResponse)
        }
    }

    @Synchronized
    internal fun clearCaches() {
        // Metadata first: its in-memory clear is immediate, so readers miss before ever touching files.
        // A crash before the async disk flush leaves metadata without payloads, a self-healing miss.
        prefs.value.edit().clear().apply()
        payloadStore.clear()
    }

    /**
     * Payload file first, metadata only once that write succeeded: metadata present always implies its
     * payload was written.
     */
    @Synchronized
    private fun storeResult(
        urlString: String,
        result: HTTPResult,
        eTag: String,
    ) {
        val payloadChecksum = payloadStore.write(urlString, result.payloadText) ?: return
        val metadata = ETagCacheMetadata.fromResult(result, ETagData(eTag, dateProvider.now), payloadChecksum)
        prefs.value.edit()
            .putString(urlString, metadata.serialize())
            .apply()
    }

    private fun getStoredMetadata(urlString: String): ETagCacheMetadata? {
        return prefs.value.getString(urlString, null)?.let { ETagCacheMetadata.deserialize(it) }
    }

    private fun shouldStoreBackendResult(resultFromBackend: HTTPResult): Boolean {
        val responseCode = resultFromBackend.responseCode
        return responseCode != RCHTTPStatusCodes.NOT_MODIFIED &&
            responseCode < RCHTTPStatusCodes.ERROR &&
            !resultFromBackend.verificationResult.isFailed
    }

    private fun shouldUseETag(verificationResult: VerificationResult, verificationRequested: Boolean): Boolean {
        return when (verificationResult) {
            VerificationResult.VERIFIED -> true
            VerificationResult.NOT_REQUESTED -> !verificationRequested
            // Should never happen since we don't store these verification results in the cache
            VerificationResult.FAILED, VerificationResult.VERIFIED_ON_DEVICE -> false
        }
    }

    companion object {
        // Bumped whenever older SDK versions could not use what this one stores. v2 held every response as
        // the backend sent it; offerings responses are now stored without the contents of their paywall
        // components, which SDK versions up to 10.19 read from them.
        private val LEGACY_PREFERENCES_FILE_SUFFIXES = listOf("_preferences_etags", "_preferences_etags_v2")
        private const val PREFERENCES_FILE_SUFFIX = "_preferences_etags_v3"
        private const val PAYLOAD_DIRECTORY_NAME = "etag_payloads"

        /**
         * Deletes the prefs files of earlier formats without ever loading them, so the multi-MB payload
         * values of the oldest one are dropped rather than parsed into memory. Not supported below API 24;
         * the stale files are left in place there.
         */
        @VisibleForTesting(otherwise = VisibleForTesting.PRIVATE)
        internal fun deleteLegacyPreferencesFile(context: Context) {
            if (isAndroidNOrNewer()) {
                LEGACY_PREFERENCES_FILE_SUFFIXES.forEach { suffix ->
                    try {
                        context.deleteSharedPreferences("${context.packageName}$suffix")
                    } catch (@Suppress("TooGenericExceptionCaught") e: Exception) {
                        // Best-effort cleanup: a failure here must never break the cache itself.
                        errorLog(e) { "Failed to delete the legacy ETag preferences file." }
                    }
                }
            }
        }

        fun initializeSharedPreferences(context: Context): SharedPreferences =
            context.getSharedPreferences(
                "${context.packageName}$PREFERENCES_FILE_SUFFIX",
                Context.MODE_PRIVATE,
            )
    }
}

private fun VerificationResult.toSignatureVerificationResult(): SignatureVerificationResult {
    return when (this) {
        VerificationResult.NOT_REQUESTED -> SignatureVerificationResult.NotRequested
        VerificationResult.VERIFIED -> SignatureVerificationResult.Verified
        // Never stored: failures are not cached and on-device verification never reaches the HTTP layer.
        VerificationResult.FAILED, VerificationResult.VERIFIED_ON_DEVICE ->
            SignatureVerificationResult.Failed(SignatureVerificationResult.FailureReason.UNKNOWN)
    }
}
