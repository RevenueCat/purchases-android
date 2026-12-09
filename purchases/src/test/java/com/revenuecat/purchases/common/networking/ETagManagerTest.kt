package com.revenuecat.purchases.common.networking

import android.content.Context
import android.content.SharedPreferences
import android.os.Build
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.revenuecat.purchases.VerificationResult
import com.revenuecat.purchases.VerificationResult.*
import com.revenuecat.purchases.common.DateProvider
import com.revenuecat.purchases.common.caching.PayloadFileStore
import com.revenuecat.purchases.common.createResult
import com.revenuecat.purchases.common.verification.SignatureVerificationResult
import com.revenuecat.purchases.common.verification.SignatureVerificationResult.FailureReason
import com.revenuecat.purchases.utils.Responses
import io.mockk.Runs
import io.mockk.every
import io.mockk.just
import io.mockk.mockk
import io.mockk.spyk
import io.mockk.verify
import org.assertj.core.api.Assertions.assertThat
import org.json.JSONObject
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import java.util.Date
import java.util.zip.CRC32

@RunWith(AndroidJUnit4::class)
@Config(manifest = Config.NONE)
class ETagManagerTest {

    // Epoch millis, matching the X-RC-Last-Refresh-Time wire format.
    private val testDate = Date(1675954145000L) // Thursday, February 9, 2023 2:49:05 PM GMT
    private val testDateProvider = object : DateProvider {
        override val now: Date
            get() = testDate
    }
    private val mockedPrefs = mockk<SharedPreferences>()
    private val payloadStore: PayloadFileStore by lazy { spyk(PayloadFileStore(temporaryFolder.newFolder())) }
    private val underTest: ETagManager by lazy {
        ETagManager(mockk(), lazy { mockedPrefs }, testDateProvider, payloadStore)
    }
    private val putStringKeys = mutableListOf<String>()
    private val putStringValues = mutableListOf<String>()
    private val mockEditor = mockk<SharedPreferences.Editor>()

    @get:Rule
    val temporaryFolder = TemporaryFolder()

    @Before
    fun setup() {
        every {
            mockedPrefs.edit()
        } returns mockEditor
        every {
            mockedPrefs.getString(any(), null)
        } returns null
        every {
            mockEditor.putString(capture(putStringKeys), capture(putStringValues))
        } returns mockEditor
        every {
            mockEditor.apply()
        } just Runs
        every {
            mockEditor.commit()
        } returns true
        every {
            mockEditor.clear()
        } returns mockEditor
    }

    @Test
    fun `ETag header is empty added if there is no ETag saved for that request`() {
        val urlString = "http://localhost:100/v1/subscribers/appUserID"
        mockCachedHTTPResult(expectedETag = null, urlString = urlString)

        val eTagHeaders = underTest.getETagHeaders(urlString, verificationRequested = false)
        val eTagHeader = eTagHeaders[HTTPRequest.ETAG_HEADER_NAME]
        assertThat(eTagHeader).isNotNull
        assertThat(eTagHeader).isBlank
    }

    @Test
    fun `ETag Last refresh time header is null if there is no ETag saved for that request`() {
        val urlString = "http://localhost:100/v1/subscribers/appUserID"
        mockCachedHTTPResult(expectedETag = null, urlString = urlString)

        val eTagHeaders = underTest.getETagHeaders(urlString, verificationRequested = false)
        val lastRefreshTimeHeader = eTagHeaders[HTTPRequest.LAST_REFRESH_TIME_HEADER_NAME]
        assertThat(lastRefreshTimeHeader).isNull()
    }

    @Test
    fun `ETag Last refresh time header is null if there is an ETag saved but no refresh time saved for that request`() {
        val urlString = "http://localhost:100/v1/subscribers/appUserID"
        mockCachedHTTPResult(expectedETag = "etag", expectedLastRefreshTime = null, urlString = urlString)

        val eTagHeaders = underTest.getETagHeaders(urlString, verificationRequested = false)
        val eTagHeader = eTagHeaders[HTTPRequest.ETAG_HEADER_NAME]
        assertThat(eTagHeader).isEqualTo("etag")

        val lastRefreshTimeHeader = eTagHeaders[HTTPRequest.LAST_REFRESH_TIME_HEADER_NAME]
        assertThat(lastRefreshTimeHeader).isNull()
    }

    @Test
    fun `An ETag header is added if there is an ETag saved for that request`() {
        val urlString = "http://localhost:100/v1/subscribers/appUserID"
        val expectedETag = "etag"
        mockCachedHTTPResult(expectedETag, urlString)

        val eTagHeaders = underTest.getETagHeaders(urlString, verificationRequested = false)
        val eTagHeader = eTagHeaders[HTTPRequest.ETAG_HEADER_NAME]
        assertThat(eTagHeader).isNotNull
        assertThat(eTagHeader).isEqualTo(expectedETag)
    }

    @Test
    fun `An ETag Last refresh time header is added if there is a refresh time saved for that request`() {
        val urlString = "http://localhost:100/v1/subscribers/appUserID"
        mockCachedHTTPResult(expectedETag = "etag", expectedLastRefreshTime = testDate, urlString = urlString)

        val eTagHeaders = underTest.getETagHeaders(urlString, verificationRequested = false)
        val lastRefreshTimeHeader = eTagHeaders[HTTPRequest.LAST_REFRESH_TIME_HEADER_NAME]
        assertThat(lastRefreshTimeHeader).isEqualTo("1675954145000")
    }

    @Test
    fun `Expected number of headers are added when there is an Etag and last refresh time saved for that request`() {
        val urlString = "http://localhost:100/v1/subscribers/appUserID"
        mockCachedHTTPResult(expectedETag = "etag", expectedLastRefreshTime = testDate, urlString = urlString)

        val eTagHeaders = underTest.getETagHeaders(urlString, verificationRequested = false)
        assertThat(eTagHeaders.size).isEqualTo(2)
    }

    // region ETag headers usage verification tests

    @Test
    fun `ETag headers are added if cached result is verified and verification not requested`() {
        val urlString = "http://localhost:100/v1/subscribers/appUserID"
        val expectedETag = "etag"
        mockCachedHTTPResult(
            expectedETag,
            urlString,
            httpResult = HTTPResult.createResult(origin = HTTPResult.Origin.CACHE, verificationResult = SignatureVerificationResult.Verified),
        )

        val eTagHeaders = underTest.getETagHeaders(urlString, verificationRequested = false)
        val eTagHeader = eTagHeaders[HTTPRequest.ETAG_HEADER_NAME]
        assertThat(eTagHeader).isEqualTo(expectedETag)
    }

    @Test
    fun `ETag headers are added if cached result is not requested and verification not requested`() {
        val urlString = "http://localhost:100/v1/subscribers/appUserID"
        val expectedETag = "etag"
        mockCachedHTTPResult(
            expectedETag,
            urlString,
            httpResult = HTTPResult.createResult(origin = HTTPResult.Origin.CACHE, verificationResult = SignatureVerificationResult.NotRequested),
        )

        val eTagHeaders = underTest.getETagHeaders(urlString, verificationRequested = false)
        val eTagHeader = eTagHeaders[HTTPRequest.ETAG_HEADER_NAME]
        assertThat(eTagHeader).isEqualTo(expectedETag)
    }

    @Test
    fun `ETag headers are not added if cached result is not requested and verification requested`() {
        val urlString = "http://localhost:100/v1/subscribers/appUserID"
        mockCachedHTTPResult(
            "etag",
            urlString,
            httpResult = HTTPResult.createResult(origin = HTTPResult.Origin.CACHE, verificationResult = SignatureVerificationResult.NotRequested),
        )

        val eTagHeaders = underTest.getETagHeaders(urlString, verificationRequested = true)
        val eTagHeader = eTagHeaders[HTTPRequest.ETAG_HEADER_NAME]
        assertThat(eTagHeader).isEqualTo("")
    }

    @Test
    fun `ETag headers are not added if cached result errored`() {
        val urlString = "http://localhost:100/v1/subscribers/appUserID"
        mockCachedHTTPResult(
            "etag",
            urlString,
            httpResult = HTTPResult.createResult(origin = HTTPResult.Origin.CACHE, verificationResult = SignatureVerificationResult.Failed(SignatureVerificationResult.FailureReason.PAYLOAD_SIGNATURE_MISMATCH)),
        )

        val eTagHeaders = underTest.getETagHeaders(urlString, verificationRequested = false)
        val eTagHeader = eTagHeaders[HTTPRequest.ETAG_HEADER_NAME]
        assertThat(eTagHeader).isEqualTo("")
    }

    @Test
    fun `ETag headers are not added if cached result verified on device`() {
        val urlString = "http://localhost:100/v1/subscribers/appUserID"
        val metadata = ETagCacheMetadata(
            eTagData = ETagData("etag", testDate),
            responseCode = RCHTTPStatusCodes.SUCCESS,
            requestDate = null,
            verificationResult = VERIFIED_ON_DEVICE,
            isLoadShedderResponse = false,
            isFallbackURL = false,
            payloadChecksum = 0L,
        )
        every { mockedPrefs.getString(urlString, null) } returns metadata.serialize()

        val eTagHeaders = underTest.getETagHeaders(urlString, verificationRequested = false)
        val eTagHeader = eTagHeaders[HTTPRequest.ETAG_HEADER_NAME]
        assertThat(eTagHeader).isEqualTo("")
    }

    // endregion ETag headers usage verification tests

    @Test
    fun `getETagHeaders does not read the cached payload`() {
        val urlString = "http://localhost:100/v1/subscribers/appUserID"
        mockCachedHTTPResult(expectedETag = "etag", urlString = urlString)

        val eTagHeaders = underTest.getETagHeaders(urlString, verificationRequested = false)

        assertThat(eTagHeaders[HTTPRequest.ETAG_HEADER_NAME]).isEqualTo("etag")
        verify(exactly = 0) { payloadStore.read(any(), any()) }
    }

    @Test
    fun `If response code is 304, cached version should be used`() {
        val shouldUse = underTest.shouldUseCachedVersion(RCHTTPStatusCodes.NOT_MODIFIED)

        assertThat(shouldUse).isTrue
    }

    @Test
    fun `If response code is not 304, cached version should not be used`() {
        val shouldUse = underTest.shouldUseCachedVersion(RCHTTPStatusCodes.SUCCESS)

        assertThat(shouldUse).isFalse
    }

    @Test
    fun `Cached result is returned when calling getStoredResult`() {
        val urlString = "http://localhost:100/v1/subscribers/appUserID"
        val eTag = "eTag"
        val cachedHTTPResult = HTTPResult.createResult(origin = HTTPResult.Origin.CACHE)

        mockCachedHTTPResult(eTag, urlString, httpResult = cachedHTTPResult)

        val storedResult = underTest.getStoredResult(urlString)

        assertThat(storedResult).isNotNull
        assertThat(storedResult!!.payload).isEqualTo(cachedHTTPResult.payload)
        assertThat(storedResult.responseCode).isEqualTo(cachedHTTPResult.responseCode)
    }

    @Test
    fun `GetStoredResult returns null if there's nothing cached`() {
        val urlString = "http://localhost:100/v1/subscribers/appUserID"
        every {
            mockedPrefs.getString(urlString, null)
        } returns null
        val storedResult = underTest.getStoredResult(urlString)

        assertThat(storedResult).isNull()
    }

    @Test
    fun `If response code is 304, don't store response in cache`() {
        val urlString = "http://localhost:100/v1/subscribers/appUserID"
        val eTag = "eTag"

        val resultFromBackend = HTTPResult.createResult(RCHTTPStatusCodes.NOT_MODIFIED, "")

        underTest.storeBackendResultIfNoError(urlString, resultFromBackend, eTag)

        assertThat(putStringKeys).isEmpty()
    }

    @Test
    fun `If response code is not 304, store response in cache`() {
        val urlString = "http://localhost:100/v1/subscribers/appUserID"
        val eTag = "eTag"

        val resultFromBackend = HTTPResult.createResult(
            RCHTTPStatusCodes.SUCCESS, Responses.validEmptyPurchaserResponse
        )

        underTest.storeBackendResultIfNoError(urlString, resultFromBackend, eTag)

        assertStoredResponse(urlString, eTag, testDate, Responses.validEmptyPurchaserResponse)
    }

    @Test
    fun `If response code is 500, don't store response in cache`() {
        val urlString = "http://localhost:100/v1/subscribers/appUserID"
        val eTag = "eTag"

        val resultFromBackend = HTTPResult.createResult(500)

        underTest.storeBackendResultIfNoError(urlString, resultFromBackend, eTag)

        assertThat(putStringKeys).isEmpty()
    }

    @Test
    fun `If verification failed, don't store response in cache`() {
        val urlString = "http://localhost:100/v1/subscribers/appUserID"
        val eTag = "eTag"

        val resultFromBackend = HTTPResult.createResult(
            verificationResult = SignatureVerificationResult.Failed(SignatureVerificationResult.FailureReason.PAYLOAD_SIGNATURE_MISMATCH),
            payload = Responses.validEmptyPurchaserResponse
        )

        underTest.storeBackendResultIfNoError(urlString, resultFromBackend, eTag)

        assertThat(putStringKeys).isEmpty()
    }

    @Test
    fun `If verification successful, store response in cache`() {
        val urlString = "http://localhost:100/v1/subscribers/appUserID"
        val eTag = "eTag"

        val resultFromBackend = HTTPResult.createResult(
            verificationResult = SignatureVerificationResult.Verified,
            payload = Responses.validEmptyPurchaserResponse
        )

        underTest.storeBackendResultIfNoError(urlString, resultFromBackend, eTag)

        assertStoredResponse(urlString, eTag, testDate, Responses.validEmptyPurchaserResponse)
    }

    @Test
    fun `storeBackendResultIfNoError stores metadata in prefs and the payload in the payload store`() {
        val urlString = "http://localhost:100/v1/subscribers/appUserID"
        val payload = "{\"key\":\"value\"}"
        val result = HTTPResult.createResult(payload = payload)

        underTest.storeBackendResultIfNoError(urlString, result, eTagInResponse = "etag")

        assertStoredResponse(urlString, "etag", testDate, payload)
    }

    @Test
    fun `storeBackendResultIfNoError stores the payload without JSON re-encoding`() {
        val urlString = "http://localhost:100/v1/subscribers/appUserID"
        // Quote-dense payload: the legacy combined format would escape every quote twice.
        val payload = "{\"offerings\":[{\"id\":\"premium\",\"desc\":\"a \\\"quoted\\\" name\"}]}"
        val result = HTTPResult.createResult(payload = payload)

        underTest.storeBackendResultIfNoError(urlString, result, eTagInResponse = "etag")

        // Byte-for-byte what we received: never escaped, and never written into the prefs JSON.
        // (ETagManagerMemoryTest gates the allocation cost of this path.)
        assertStoredResponse(urlString, "etag", testDate, payload)
        assertThat(putStringKeys).containsExactly(urlString)
    }

    @Test
    fun `storeBackendResultIfNoError does not mutate the result being stored`() {
        val urlString = "http://localhost:100/v1/subscribers/appUserID"
        val result = HTTPResult.createResult(origin = HTTPResult.Origin.BACKEND)

        underTest.storeBackendResultIfNoError(urlString, result, eTagInResponse = "etag")

        assertThat(result.origin).isEqualTo(HTTPResult.Origin.BACKEND)
    }

    @Test
    fun `Clearing caches removes all shared preferences and stored payloads`() {
        val urlString = "http://localhost:100/v1/subscribers/appUserID"
        val checksum = payloadStore.write(urlString, "payload")!!

        underTest.clearCaches()

        assertThat(payloadStore.read(urlString, checksum)).isNull()
        verify {
            mockEditor.clear()
        }
    }

    @Test
    fun `HTTP Header is empty when refreshing etag`() {
        val urlString = "http://localhost:100/v1/subscribers/appUserID"
        mockCachedHTTPResult(expectedETag = null, urlString = urlString)

        val requestWithETagHeader = underTest.getETagHeaders(urlString, verificationRequested = false, refreshETag = true)
        val eTagHeader = requestWithETagHeader[HTTPRequest.ETAG_HEADER_NAME]
        assertThat(eTagHeader).isNotNull
        assertThat(eTagHeader).isBlank
    }

    @Test
    fun `if backend returns a 200, store result from backend`() {
        val urlString = "http://localhost:100/v1/subscribers/appUserID"
        val responsePayload = "{}"
        val eTagInResponse = "etagInResponse"

        underTest.getHTTPResultFromCacheOrBackend(
            responseCode = RCHTTPStatusCodes.SUCCESS,
            payload = responsePayload,
            eTagHeader = eTagInResponse,
            urlString = urlString,
            refreshETag = false,
            requestDate = null,
            verificationResult = SignatureVerificationResult.NotRequested,
            isLoadShedderResponse = false,
            isFallbackURL = false,
        )

        assertStoredResponse(urlString, eTagInResponse, testDate, responsePayload)
    }

    @Test
    fun `don't store result from backend if the response code is 304 and there is a cached result`() {
        val urlString = "http://localhost:100/v1/subscribers/appUserID"
        val responsePayload = ""
        val eTagInResponse = "etagInResponse"

        val expectedETag = "etag"
        mockCachedHTTPResult(expectedETag, urlString)

        underTest.getHTTPResultFromCacheOrBackend(
            responseCode = RCHTTPStatusCodes.NOT_MODIFIED,
            payload = responsePayload,
            eTagHeader = eTagInResponse,
            urlString = urlString,
            refreshETag = false,
            requestDate = null,
            verificationResult = SignatureVerificationResult.NotRequested,
            isLoadShedderResponse = false,
            isFallbackURL = false,
        )

        assertThat(putStringKeys).isEmpty()
    }

    @Test
    fun `if should use cached version, but there's nothing cached, return null when getting result and don't cache anything`() {
        val urlString = "http://localhost:100/v1/subscribers/appUserID"
        val responsePayload = ""
        val eTagInResponse = "etagInResponse"

        every {
            mockedPrefs.getString(urlString, null)
        } returns null

        val result = underTest.getHTTPResultFromCacheOrBackend(
            responseCode = RCHTTPStatusCodes.NOT_MODIFIED,
            payload = responsePayload,
            eTagHeader = eTagInResponse,
            urlString = urlString,
            refreshETag = false,
            requestDate = null,
            verificationResult = SignatureVerificationResult.NotRequested,
            isLoadShedderResponse = false,
            isFallbackURL = false,
        )

        assertThat(result).isNull()
        assertThat(putStringKeys).isEmpty()
    }

    @Test
    fun `if should use cached version, but there's nothing cached, use backend result and don't cache anything if etag is already being refreshed`() {
        val urlString = "http://localhost:100/v1/subscribers/appUserID"
        val responsePayload = ""
        val eTagInResponse = "etagInResponse"

        every {
            mockedPrefs.getString(urlString, null)
        } returns null

        val result = underTest.getHTTPResultFromCacheOrBackend(
            responseCode = RCHTTPStatusCodes.NOT_MODIFIED,
            payload = responsePayload,
            eTagHeader = eTagInResponse,
            urlString = urlString,
            refreshETag = true,
            requestDate = null,
            verificationResult = SignatureVerificationResult.NotRequested,
            isLoadShedderResponse = false,
            isFallbackURL = false,
        )

        assertThat(result).isNotNull
        assertThat(result!!.responseCode).isEqualTo(RCHTTPStatusCodes.NOT_MODIFIED)
        assertThat(result.payloadText).isEqualTo(responsePayload)
        assertThat(result.origin).isEqualTo(HTTPResult.Origin.BACKEND)
        assertThat(putStringKeys).isEmpty()
    }

    @Test
    fun `if it should not use the cached version, use and cache backend result`() {
        val urlString = "http://localhost:100/v1/subscribers/appUserID"
        val responsePayload = ""
        val eTagInResponse = "etagInResponse"

        val result = underTest.getHTTPResultFromCacheOrBackend(
            responseCode = RCHTTPStatusCodes.SUCCESS,
            payload = responsePayload,
            eTagHeader = eTagInResponse,
            urlString = urlString,
            refreshETag = false,
            requestDate = null,
            verificationResult = SignatureVerificationResult.NotRequested,
            isLoadShedderResponse = false,
            isFallbackURL = false,
        )

        assertThat(result).isNotNull
        assertThat(result!!.responseCode).isEqualTo(RCHTTPStatusCodes.SUCCESS)
        assertThat(result.payloadText).isEqualTo(responsePayload)
        assertThat(result.origin).isEqualTo(HTTPResult.Origin.BACKEND)

        assertStoredResponse(urlString, eTagInResponse, testDate, responsePayload)
    }

    @Test
    fun `if should not use cached version, and it's refreshing the etag, use and cache backend result`() {
        val urlString = "http://localhost:100/v1/subscribers/appUserID"
        val responsePayload = ""
        val eTagInResponse = "etagInResponse"

        val result = underTest.getHTTPResultFromCacheOrBackend(
            responseCode = RCHTTPStatusCodes.SUCCESS,
            payload = responsePayload,
            eTagHeader = eTagInResponse,
            urlString = urlString,
            refreshETag = true,
            requestDate = null,
            verificationResult = SignatureVerificationResult.NotRequested,
            isLoadShedderResponse = false,
            isFallbackURL = false,
        )

        assertThat(result).isNotNull
        assertThat(result!!.responseCode).isEqualTo(RCHTTPStatusCodes.SUCCESS)
        assertThat(result.payloadText).isEqualTo(responsePayload)
        assertThat(result.origin).isEqualTo(HTTPResult.Origin.BACKEND)

        assertStoredResponse(urlString, eTagInResponse, testDate, responsePayload)
    }

    @Test
    fun `getHTTPResultFromCacheOrBackend should use verification result parameter when coming from backend`() {
        val result = underTest.getHTTPResultFromCacheOrBackend(
            responseCode = RCHTTPStatusCodes.SUCCESS,
            payload = "",
            eTagHeader = "etag",
            urlString = "http://localhost:100/v1/subscribers/appUserID",
            refreshETag = false,
            requestDate = null,
            verificationResult = SignatureVerificationResult.Verified,
            isLoadShedderResponse = false,
            isFallbackURL = false,
        )

        assertThat(result?.verificationResult).isEqualTo(SignatureVerificationResult.Verified)
    }

    @Test
    fun `getHTTPResultFromCacheOrBackend should use requestDate from header when no cached version exists`() {
        val expectedDate = Date(1234567890)
        mockCachedHTTPResult(expectedETag = null, "/v1/subscribers/appUserID")
        val result = underTest.getHTTPResultFromCacheOrBackend(
            responseCode = RCHTTPStatusCodes.SUCCESS,
            payload = "",
            eTagHeader = "etag",
            urlString = "http://localhost:100/v1/subscribers/appUserID",
            refreshETag = false,
            requestDate = expectedDate,
            verificationResult = SignatureVerificationResult.NotRequested,
            isLoadShedderResponse = false,
            isFallbackURL = false,
        )

        assertThat(result?.requestDate).isEqualTo(expectedDate)
    }

    @Test
    fun `getHTTPResultFromCacheOrBackend should use requestDate from header even if cached is different`() {
        val expectedDate = Date(1234567890)
        val cachedHttpResult = HTTPResult.createResult(
            origin = HTTPResult.Origin.CACHE,
            requestDate = Date(1000)
        )
        val urlString = "http://localhost:100/v1/subscribers/appUserID"
        mockCachedHTTPResult("etag", urlString, httpResult = cachedHttpResult)
        val result = underTest.getHTTPResultFromCacheOrBackend(
            responseCode = RCHTTPStatusCodes.SUCCESS,
            payload = "",
            eTagHeader = "etag",
            urlString = urlString,
            refreshETag = false,
            requestDate = expectedDate,
            verificationResult = SignatureVerificationResult.NotRequested,
            isLoadShedderResponse = false,
            isFallbackURL = false,
        )

        assertThat(result?.requestDate).isEqualTo(expectedDate)
    }

    @Test
    fun `getHTTPResultFromCacheOrBackend on 304 returns cached payload and origin while updating verification and requestDate`() {
        val cachedPayload = "{\"cached\":true}"
        val newRequestDate = Date(1234567890)
        val cachedHttpResult = HTTPResult.createResult(
            responseCode = RCHTTPStatusCodes.SUCCESS,
            payload = cachedPayload,
            origin = HTTPResult.Origin.CACHE,
            requestDate = Date(1000),
            verificationResult = SignatureVerificationResult.NotRequested,
        )
        val urlString = "http://localhost:100/v1/subscribers/appUserID"
        mockCachedHTTPResult("etag", urlString, httpResult = cachedHttpResult)

        val result = underTest.getHTTPResultFromCacheOrBackend(
            responseCode = RCHTTPStatusCodes.NOT_MODIFIED,
            payload = "",
            eTagHeader = "etag",
            urlString = urlString,
            refreshETag = false,
            requestDate = newRequestDate,
            verificationResult = SignatureVerificationResult.Verified,
            isLoadShedderResponse = false,
            isFallbackURL = false,
        )

        assertThat(result).isNotNull
        assertThat(result!!.payloadText).isEqualTo(cachedPayload)
        assertThat(result.origin).isEqualTo(HTTPResult.Origin.CACHE)
        assertThat(result.verificationResult).isEqualTo(SignatureVerificationResult.Verified)
        assertThat(result.requestDate).isEqualTo(newRequestDate)
    }

    @Test
    fun `getHTTPResultFromCacheOrBackend on 304 with a different eTag than the stored one is treated as a miss`() {
        val urlString = "http://localhost:100/v1/subscribers/appUserID"
        val cachedHttpResult = HTTPResult.createResult(
            payload = "{\"cached\":true}",
            origin = HTTPResult.Origin.CACHE,
            verificationResult = SignatureVerificationResult.Verified,
        )
        mockCachedHTTPResult("storedETag", urlString, httpResult = cachedHttpResult)

        val result = underTest.getHTTPResultFromCacheOrBackend(
            responseCode = RCHTTPStatusCodes.NOT_MODIFIED,
            payload = "",
            eTagHeader = "otherETag",
            urlString = urlString,
            refreshETag = false,
            requestDate = null,
            verificationResult = SignatureVerificationResult.Verified,
            isLoadShedderResponse = false,
            isFallbackURL = false,
        )

        assertThat(result).isNull()
        assertThat(putStringKeys).isEmpty()
    }

    @Test
    fun `getHTTPResultFromCacheOrBackend on 304 with a different eTag uses the backend result when already retried`() {
        val urlString = "http://localhost:100/v1/subscribers/appUserID"
        val cachedPayload = "{\"cached\":true}"
        val cachedHttpResult = HTTPResult.createResult(
            payload = cachedPayload,
            origin = HTTPResult.Origin.CACHE,
            verificationResult = SignatureVerificationResult.Verified,
        )
        mockCachedHTTPResult("storedETag", urlString, httpResult = cachedHttpResult)

        val result = underTest.getHTTPResultFromCacheOrBackend(
            responseCode = RCHTTPStatusCodes.NOT_MODIFIED,
            payload = "",
            eTagHeader = "otherETag",
            urlString = urlString,
            refreshETag = true,
            requestDate = null,
            verificationResult = SignatureVerificationResult.Verified,
            isLoadShedderResponse = false,
            isFallbackURL = false,
        )

        assertThat(result).isNotNull
        assertThat(result!!.responseCode).isEqualTo(RCHTTPStatusCodes.NOT_MODIFIED)
        assertThat(result.origin).isEqualTo(HTTPResult.Origin.BACKEND)
        assertThat(result.payloadText).isNotEqualTo(cachedPayload)
        assertThat(putStringKeys).isEmpty()
    }

    @Test
    fun `verificationResults are expected between cache and backend`() {
        data class TestCase(
            val cachedVerificationResult: SignatureVerificationResult,
            val backendVerificationResult: SignatureVerificationResult,
            val expectedVerificationResult: SignatureVerificationResult
            )
        val notRequested = SignatureVerificationResult.NotRequested
        val verified = SignatureVerificationResult.Verified
        val failed = SignatureVerificationResult.Failed(FailureReason.PAYLOAD_SIGNATURE_MISMATCH)
        val testCases = listOf(
            TestCase(notRequested, notRequested, notRequested),
            TestCase(notRequested, verified, verified),
            TestCase(notRequested, failed, failed),
            TestCase(verified, notRequested, notRequested),
            TestCase(verified, verified, verified),
            TestCase(verified, failed, failed),
            TestCase(failed, notRequested, notRequested),
            TestCase(failed, verified, verified),
            TestCase(failed, failed, failed)
            )
        testCases.onEach {
            assertCorrectVerificationResult(
                it.cachedVerificationResult, it.backendVerificationResult, it.expectedVerificationResult
            )
        }
    }

    @Test
    fun `ETagCacheMetadata serialization round-trips all fields`() {
        val metadata = ETagCacheMetadata(
            eTagData = ETagData("etag", testDate),
            responseCode = RCHTTPStatusCodes.SUCCESS,
            requestDate = Date(1234567890),
            verificationResult = VERIFIED,
            isLoadShedderResponse = true,
            isFallbackURL = true,
            payloadChecksum = 12345L,
        )

        val deserialized = ETagCacheMetadata.deserialize(metadata.serialize())

        assertThat(deserialized).isEqualTo(metadata)
    }

    @Test
    fun `ETagCacheMetadata serialization round-trips null dates`() {
        val metadata = ETagCacheMetadata(
            eTagData = ETagData("etag", lastRefreshTime = null),
            responseCode = RCHTTPStatusCodes.SUCCESS,
            requestDate = null,
            verificationResult = NOT_REQUESTED,
            isLoadShedderResponse = false,
            isFallbackURL = false,
            payloadChecksum = 12345L,
        )

        val deserialized = ETagCacheMetadata.deserialize(metadata.serialize())

        assertThat(deserialized).isEqualTo(metadata)
    }

    @Test
    fun `ETagCacheMetadata deserialize returns null for unparseable data`() {
        assertThat(ETagCacheMetadata.deserialize("not json")).isNull()
    }

    @Test
    fun `a v2 entry with an unknown verification result reads as a miss`() {
        val urlString = "http://localhost:100/v1/subscribers/appUserID"
        val metadata = ETagCacheMetadata.fromResult(
            HTTPResult.createResult(origin = HTTPResult.Origin.CACHE),
            ETagData("etag", testDate),
            payloadChecksum = 12345L,
        )
        val corrupted = metadata.serialize().replace("NOT_REQUESTED", "SOMETHING_UNKNOWN")
        every { mockedPrefs.getString(urlString, null) } returns corrupted

        val eTagHeaders = underTest.getETagHeaders(urlString, verificationRequested = false)

        assertThat(eTagHeaders[HTTPRequest.ETAG_HEADER_NAME]).isEmpty()
    }

    @Test
    fun `a payload file whose checksum does not match the metadata is treated as a miss`() {
        val urlString = "http://localhost:100/v1/subscribers/appUserID"
        val result = HTTPResult.createResult(payload = "{\"key\":\"value\"}", origin = HTTPResult.Origin.CACHE)
        val metadata = storeMetadataFor(urlString, result)
            .let { it.copy(payloadChecksum = it.payloadChecksum + 1L) }
        every { mockedPrefs.getString(urlString, null) } returns metadata.serialize()

        assertThat(underTest.getStoredResult(urlString)).isNull()
    }

    @Test
    fun `an entry without a payload checksum sends no eTag, so the server answers in full`() {
        // An entry that misses must also stop advertising its eTag, or the server keeps answering 304
        // for a payload we refuse to serve.
        val urlString = "http://localhost:100/v1/subscribers/appUserID"
        val result = HTTPResult.createResult(payload = "{\"key\":\"value\"}", origin = HTTPResult.Origin.CACHE)
        val legacy = JSONObject(storeMetadataFor(urlString, result).serialize())
            .apply { remove("payloadChecksum") }
            .toString()
        every { mockedPrefs.getString(urlString, null) } returns legacy

        val eTagHeaders = underTest.getETagHeaders(urlString, verificationRequested = false)

        assertThat(eTagHeaders[HTTPRequest.ETAG_HEADER_NAME]).isEmpty()
        assertThat(eTagHeaders[HTTPRequest.LAST_REFRESH_TIME_HEADER_NAME]).isNull()
    }

    @Test
    fun `an entry without a payload checksum is treated as a miss`() {
        // Older format: a payload size instead of a checksum, so serving it would go unverified.
        val urlString = "http://localhost:100/v1/subscribers/appUserID"
        val result = HTTPResult.createResult(payload = "{\"key\":\"value\"}", origin = HTTPResult.Origin.CACHE)
        val legacy = JSONObject(storeMetadataFor(urlString, result).serialize())
            .apply { remove("payloadChecksum") }
            .toString()
        every { mockedPrefs.getString(urlString, null) } returns legacy

        assertThat(underTest.getStoredResult(urlString)).isNull()
    }

    @Test
    fun `metadata without a stored payload is treated as a miss on read`() {
        val urlString = "http://localhost:100/v1/subscribers/appUserID"
        val metadata = ETagCacheMetadata.fromResult(
            HTTPResult.createResult(origin = HTTPResult.Origin.CACHE),
            ETagData("etag", testDate),
            payloadChecksum = 12345L,
        )
        every { mockedPrefs.getString(urlString, null) } returns metadata.serialize()

        assertThat(underTest.getStoredResult(urlString)).isNull()
    }

    @Test
    fun `a corrupt versioned entry reads as a miss for cached results`() {
        val urlString = "http://localhost:100/v1/subscribers/appUserID"
        every { mockedPrefs.getString(urlString, null) } returns "not json"

        assertThat(underTest.getStoredResult(urlString)).isNull()
    }

    @Test
    fun `metadata is not stored when the payload write fails`() {
        val urlString = "http://localhost:100/v1/subscribers/appUserID"
        every { payloadStore.write(urlString, any()) } returns null

        underTest.storeBackendResultIfNoError(urlString, HTTPResult.createResult(), eTagInResponse = "etag")

        assertThat(putStringKeys).isEmpty()
    }

    @Test
    fun `deleting the legacy prefs file drops its entries and leaves the current file untouched`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val urlString = "http://localhost:100/v1/subscribers/appUserID"
        legacyPrefs(context).edit().putString(urlString, "legacy blob").commit()
        ETagManager.initializeSharedPreferences(context).edit().putString(urlString, "{}").commit()

        ETagManager.deleteLegacyPreferencesFile(context)

        assertThat(legacyPrefs(context).all).isEmpty()
        assertThat(ETagManager.initializeSharedPreferences(context).contains(urlString)).isTrue
    }

    @Test
    fun `the prefs file of SDK versions that stored offerings responses as received is deleted and not read`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val urlString = "http://localhost:100/v1/offerings"
        val storedByOlderVersion = ETagCacheMetadata.fromResult(
            HTTPResult.createResult(),
            ETagData("etag-of-the-response-as-received", lastRefreshTime = null),
            payloadChecksum = 1L,
        )
        previousPrefs(context).edit().putString(urlString, storedByOlderVersion.serialize()).commit()

        val eTagHeaders = ETagManager(context).getETagHeaders(urlString, verificationRequested = false)

        assertThat(eTagHeaders[HTTPRequest.ETAG_HEADER_NAME]).isEmpty()
        assertThat(previousPrefs(context).all).isEmpty()
    }

    @Test
    fun `a failure deleting the legacy prefs file is swallowed`() {
        val context = mockk<Context>()
        every { context.packageName } returns "com.test"
        every { context.deleteSharedPreferences(any()) } throws RuntimeException("boom")

        ETagManager.deleteLegacyPreferencesFile(context)
    }

    @Test
    fun `the legacy prefs file is deleted when the default prefs initialize`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val urlString = "http://localhost:100/v1/subscribers/appUserID"
        legacyPrefs(context).edit().putString(urlString, "legacy blob").commit()

        ETagManager(context).getETagHeaders(urlString, verificationRequested = false)

        assertThat(legacyPrefs(context).all).isEmpty()
    }

    @Config(sdk = [Build.VERSION_CODES.M])
    @Test
    fun `below API 24 the legacy prefs file is left in place`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val urlString = "http://localhost:100/v1/subscribers/appUserID"
        legacyPrefs(context).edit().putString(urlString, "legacy blob").commit()

        ETagManager.deleteLegacyPreferencesFile(context)

        assertThat(legacyPrefs(context).contains(urlString)).isTrue
    }

    // Hardcoded on purpose: this is the name older SDK versions wrote, it must never change.
    private fun legacyPrefs(context: Context): SharedPreferences =
        context.getSharedPreferences("${context.packageName}_preferences_etags", Context.MODE_PRIVATE)

    // Hardcoded for the same reason: SDK versions from 10.14.1 wrote this one.
    private fun previousPrefs(context: Context): SharedPreferences =
        context.getSharedPreferences("${context.packageName}_preferences_etags_v2", Context.MODE_PRIVATE)

    @Test
    fun `ETagCacheMetadata toHTTPResult rebuilds the result with CACHE origin`() {
        val metadata = ETagCacheMetadata.fromResult(
            HTTPResult.createResult(
                responseCode = RCHTTPStatusCodes.SUCCESS,
                payload = "{\"key\":\"value\"}",
                origin = HTTPResult.Origin.BACKEND,
                requestDate = Date(1000),
                verificationResult = SignatureVerificationResult.Verified,
            ),
            ETagData("etag", testDate),
            payloadChecksum = 12345L,
        )

        val result = metadata.toHTTPResult("{\"key\":\"value\"}")

        assertThat(result.responseCode).isEqualTo(RCHTTPStatusCodes.SUCCESS)
        assertThat(result.payloadText).isEqualTo("{\"key\":\"value\"}")
        assertThat(result.origin).isEqualTo(HTTPResult.Origin.CACHE)
        assertThat(result.requestDate).isEqualTo(Date(1000))
        assertThat(result.verificationResult).isEqualTo(SignatureVerificationResult.Verified)
    }

    @Test
    fun `ETagCacheMetadata toHTTPResult maps a stored FAILED to an unknown failure`() {
        val metadata = ETagCacheMetadata(
            eTagData = ETagData("etag", testDate),
            responseCode = RCHTTPStatusCodes.SUCCESS,
            requestDate = Date(1000),
            verificationResult = FAILED,
            isLoadShedderResponse = false,
            isFallbackURL = false,
            payloadChecksum = 12345L,
        )

        val result = metadata.toHTTPResult("{}")

        assertThat(result.verificationResult)
            .isEqualTo(SignatureVerificationResult.Failed(FailureReason.UNKNOWN))
    }

    private fun assertCorrectVerificationResult(
        cachedVerificationResult: SignatureVerificationResult,
        backendVerificationResult: SignatureVerificationResult,
        expectedVerificationResult: SignatureVerificationResult
    ) {
        val httpResult = HTTPResult.createResult(
            origin = HTTPResult.Origin.CACHE,
            verificationResult = cachedVerificationResult
        )
        val urlString = "http://localhost:100/v1/subscribers/appUserID"
        mockCachedHTTPResult("etag",urlString, httpResult = httpResult)
        val result = underTest.getHTTPResultFromCacheOrBackend(
            responseCode = RCHTTPStatusCodes.NOT_MODIFIED,
            payload = "",
            eTagHeader = "etag",
            urlString = urlString,
            refreshETag = false,
            requestDate = null,
            verificationResult = backendVerificationResult,
            isLoadShedderResponse = false,
            isFallbackURL = false,
        )

        assertThat(result?.verificationResult).isEqualTo(expectedVerificationResult)
    }

    private fun mockCachedHTTPResult(
        expectedETag: String?,
        urlString: String,
        expectedLastRefreshTime: Date? = Date(),
        httpResult: HTTPResult = HTTPResult.createResult(origin = HTTPResult.Origin.CACHE)
    ) {
        val metadata = expectedETag?.let {
            storeMetadataFor(urlString, httpResult, expectedETag, expectedLastRefreshTime)
        }
        every {
            mockedPrefs.getString(urlString, null)
        } returns metadata?.serialize()
    }

    /**
     * Writes [result]'s payload to the store and returns metadata paired with it by checksum, which is
     * what [ETagManager.storeResult] does and what [ETagManager.getStoredResult] requires to hit.
     */
    private fun storeMetadataFor(
        urlString: String,
        result: HTTPResult,
        eTag: String = "etag",
        lastRefreshTime: Date? = testDate,
    ): ETagCacheMetadata {
        val checksum = payloadStore.write(urlString, result.payloadText)!!
        return ETagCacheMetadata.fromResult(result, ETagData(eTag, lastRefreshTime), checksum)
    }

    private fun assertStoredResponse(
        urlString: String,
        eTagInResponse: String,
        lastRefreshTime: Date?,
        responsePayload: String
    ) {
        val storedByKey = putStringKeys.zip(putStringValues).toMap()

        val metadata = ETagCacheMetadata.deserialize(storedByKey.getValue(urlString))
        assertThat(metadata).isNotNull
        assertThat(metadata!!.eTagData.eTag).isEqualTo(eTagInResponse)
        assertThat(metadata.eTagData.lastRefreshTime?.time).isEqualTo(lastRefreshTime?.time)
        assertThat(metadata.responseCode).isEqualTo(RCHTTPStatusCodes.SUCCESS)
        // Reading through the stored checksum asserts payload and metadata agree, the pairing
        // getStoredResult depends on.
        assertThat(payloadStore.read(urlString, metadata.payloadChecksum)).isEqualTo(responsePayload)
    }
}
