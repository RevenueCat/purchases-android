package com.revenuecat.purchases.backend_integration_tests

import android.content.SharedPreferences
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.revenuecat.purchases.ForceServerErrorStrategy
import com.revenuecat.purchases.Store
import com.revenuecat.purchases.common.AppConfig
import com.revenuecat.purchases.common.Backend
import com.revenuecat.purchases.common.BackendHelper
import com.revenuecat.purchases.common.DefaultLocaleProvider
import com.revenuecat.purchases.common.Dispatcher
import com.revenuecat.purchases.common.HTTPClient
import com.revenuecat.purchases.common.PlatformInfo
import com.revenuecat.purchases.common.RequestResponseListener
import com.revenuecat.purchases.common.caching.DeviceCache
import com.revenuecat.purchases.common.caching.PayloadFileStore
import com.revenuecat.purchases.common.networking.ETagManager
import com.revenuecat.purchases.common.networking.disabledTokenAuthenticator
import com.revenuecat.purchases.common.verification.SignatureVerificationMode
import com.revenuecat.purchases.common.verification.SigningManager
import io.mockk.Runs
import io.mockk.every
import io.mockk.just
import io.mockk.mockk
import io.mockk.spyk
import io.mockk.verify
import org.assertj.core.api.Assertions.assertThat
import org.junit.Assume
import org.junit.Before
import org.junit.BeforeClass
import org.junit.Rule
import org.junit.rules.TemporaryFolder
import org.junit.rules.TestName
import org.junit.runner.RunWith
import java.io.File
import java.net.URL
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import kotlin.time.Duration.Companion.seconds

// To run these tests locally, set REVENUECAT_API_KEY and LOAD_SHEDDER_API_KEY in local.properties
@RunWith(AndroidJUnit4::class)
internal abstract class BaseBackendIntegrationTest {

    companion object {
        private val TIMEOUT = 10.seconds
        private val GOLDEN_FILES_BASE_DIR = File("src/test/resources/backend_integration_tests_golden")

        @BeforeClass
        @JvmStatic
        fun setupClass() {
            Assume.assumeTrue(
                "Skipping backend integration tests: API keys not configured. " +
                    "Set BACKEND_INTEGRATION_API_KEY and BACKEND_INTEGRATION_LOAD_SHEDDER_API_KEY in local.properties " +
                    "to run these tests.",
                canRunIntegrationTests(),
            )
        }

        private fun canRunIntegrationTests() = Constants.apiKey != "BACKEND_INTEGRATION_API_KEY" &&
            Constants.loadShedderApiKey != "BACKEND_INTEGRATION_LOAD_SHEDDER_API_KEY"
    }

    @get:Rule
    val testName = TestName()

    @get:Rule
    val temporaryFolder = TemporaryFolder()

    lateinit var appConfig: AppConfig
    lateinit var dispatcher: Dispatcher
    lateinit var diagnosticsDispatcher: Dispatcher
    lateinit var sharedPreferences: SharedPreferences
    lateinit var sharedPreferencesEditor: SharedPreferences.Editor
    lateinit var eTagManager: ETagManager
    lateinit var signingManager: SigningManager
    lateinit var httpClient: HTTPClient
    lateinit var backendHelper: BackendHelper
    lateinit var deviceCache: DeviceCache
    lateinit var goldenFileRecorder: GoldenFileRecorder

    /** Wire status codes of every response received, in order, before any ETag cache substitution. */
    val recordedResponseCodes = mutableListOf<Int>()

    lateinit var backend: Backend

    @Before
    fun setUp() {
        goldenFileRecorder = GoldenFileRecorder(
            className = this::class.simpleName ?: "UnknownClass",
            testName = testName.methodName,
            baseDirectory = GOLDEN_FILES_BASE_DIR
        )
        setupTest()
    }

    abstract fun apiKey(): String
    open val forceServerErrorStrategy: ForceServerErrorStrategy? = null

    protected fun setupTest(
        signatureVerificationMode: SignatureVerificationMode = SignatureVerificationMode.Disabled
    ) {
        recordedResponseCodes.clear()
        appConfig = mockk<AppConfig>().apply {
            every { baseURL } returns URL("https://api.revenuecat.com")
            every { store } returns Store.PLAY_STORE
            every { isSimulatedStore } returns false
            every { isDebugBuild } returns true
            every { platformInfo } returns PlatformInfo("test-flavor", version = null)
            every { platformAdditionalHeaders } returns emptyMap()
            every { languageTag } returns "en-US"
            every { versionName } returns "test-version-name"
            every { packageName } returns "com.revenuecat.purchases.backend_tests"
            every { customEntitlementComputation } returns false
            every { uiPreviewMode } returns false
            every { finishTransactions } returns true
            every { forceSigningErrors } returns false
            every { isAppBackgrounded } returns false
            every { fallbackBaseURLs } returns listOf(AppConfig.fallbackURL)
            every { runningTests } returns true
            every { hasProxyURL } returns false
        }
        dispatcher = Dispatcher(Executors.newSingleThreadScheduledExecutor(), runningIntegrationTests = true)
        diagnosticsDispatcher = Dispatcher(Executors.newSingleThreadScheduledExecutor(), runningIntegrationTests = true)
        sharedPreferencesEditor = mockk<SharedPreferences.Editor>().apply {
            every { putString(any(), any()) } returns this
            every { remove(any()) } returns this
            every { apply() } just Runs
        }
        sharedPreferences = mockk<SharedPreferences>().apply {
            every { getString(any(), any()) } answers { secondArg() as String? }
            every { edit() } returns sharedPreferencesEditor
        }
        eTagManager = ETagManager(
            mockk(),
            lazy { sharedPreferences },
            payloadStore = PayloadFileStore(temporaryFolder.newFolder()),
        )
        signingManager = spyk(SigningManager(signatureVerificationMode, appConfig, apiKey()))
        deviceCache = DeviceCache(sharedPreferences, apiKey())
        httpClient = HTTPClient(
            appConfig,
            eTagManager,
            diagnosticsTrackerIfEnabled = null,
            signingManager,
            deviceCache,
            apiSourceFailover = null,
            localeProvider = DefaultLocaleProvider(),
            forceServerErrorStrategy = forceServerErrorStrategy,
            requestResponseListener = ResponseCodeRecordingListener(goldenFileRecorder, recordedResponseCodes),
            tokenAuthenticator = disabledTokenAuthenticator(),
        )
        backendHelper = BackendHelper(apiKey(), dispatcher, appConfig, httpClient)
        backend = Backend(
            appConfig,
            dispatcher,
            diagnosticsDispatcher,
            httpClient,
            backendHelper,
        )
    }

    /**
     * The base prefs mock does not persist, so back it with a real map: otherwise the stored ETag is never read
     * back and a second request could not send `X-RevenueCat-ETag`. Must run after [setupTest], which recreates
     * the mocks.
     */
    protected fun backSharedPreferencesWithMap(): MutableMap<String, String?> {
        val prefsBacking = mutableMapOf<String, String?>()
        every { sharedPreferences.getString(any(), any()) } answers { prefsBacking[firstArg()] ?: secondArg() as String? }
        every { sharedPreferencesEditor.putString(any(), any()) } answers {
            prefsBacking[firstArg()] = secondArg()
            sharedPreferencesEditor
        }
        return prefsBacking
    }

    protected fun ensureBlockFinishes(block: (CountDownLatch) -> Unit) {
        val latch = CountDownLatch(1)
        block(latch)
        latch.await(TIMEOUT.inWholeSeconds, TimeUnit.SECONDS)
        assertThat(latch.count).isEqualTo(0)
    }

    private class ResponseCodeRecordingListener(
        private val delegate: RequestResponseListener,
        private val responseCodes: MutableList<Int>,
    ) : RequestResponseListener {
        @Suppress("LongParameterList")
        override fun onRequestResponse(
            url: String,
            method: String,
            requestHeaders: Map<String, String>,
            requestBody: String?,
            responseCode: Int,
            responseHeaders: Map<String, String>,
            responseBody: String,
        ) {
            responseCodes += responseCode
            delegate.onRequestResponse(
                url,
                method,
                requestHeaders,
                requestBody,
                responseCode,
                responseHeaders,
                responseBody,
            )
        }
    }

    protected fun assertSigningPerformed(times: Int = 1) {
        verify(exactly = times) {
            signingManager.verifyResponse(any(), any(), any(), any(), any(), any(), any(), any())
        }
    }

    protected fun assertRCFormatSigningPerformed(times: Int = 1) {
        verify(exactly = times) {
            signingManager.verifyRCFormatResponse(any(), any(), any(), any(), any(), any(), any())
        }
    }

    protected fun assertSigningNotPerformed() {
        verify(exactly = 0) { signingManager.verifyResponse(any(), any(), any(), any(), any(), any(), any(), any())  }
        verify(exactly = 0) { signingManager.verifyRCFormatResponse(any(), any(), any(), any(), any(), any(), any()) }
    }
}
