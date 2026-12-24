package com.revenuecat.purchases.common.workflows

import android.content.Context
import android.util.Base64
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.revenuecat.purchases.ColorAlias
import com.revenuecat.purchases.InternalRevenueCatAPI
import com.revenuecat.purchases.JsonTools
import com.revenuecat.purchases.LogHandler
import com.revenuecat.purchases.Offering
import com.revenuecat.purchases.Offerings
import com.revenuecat.purchases.PurchasesError
import com.revenuecat.purchases.PurchasesErrorCode
import com.revenuecat.purchases.UiConfig
import com.revenuecat.purchases.common.verification.SignatureVerificationResult
import com.revenuecat.purchases.emptyUiConfig
import com.revenuecat.purchases.common.Backend
import com.revenuecat.purchases.common.DateProvider
import com.revenuecat.purchases.common.DefaultLocaleProvider
import com.revenuecat.purchases.common.GetRemoteConfigErrorHandlingBehavior
import com.revenuecat.purchases.common.HTTPResponseOriginalSource
import com.revenuecat.purchases.common.currentLogHandler
import com.revenuecat.purchases.common.networking.RCContainer
import com.revenuecat.purchases.common.networking.RCElement
import com.revenuecat.purchases.common.offerings.OfferingsCache
import com.revenuecat.purchases.common.offerings.OfferingsFactory
import com.revenuecat.purchases.common.offerings.OfferingsManager
import com.revenuecat.purchases.common.offerings.OfferingsResultData
import com.revenuecat.purchases.common.remoteconfig.PersistedRemoteConfigurationState
import com.revenuecat.purchases.common.remoteconfig.RemoteConfigBlobFetcher
import com.revenuecat.purchases.common.remoteconfig.RemoteConfigBlobStore
import com.revenuecat.purchases.common.remoteconfig.RemoteConfigDiskCache
import com.revenuecat.purchases.common.remoteconfig.RemoteConfigManager
import com.revenuecat.purchases.common.remoteconfig.RemoteConfigSource
import com.revenuecat.purchases.common.remoteconfig.RemoteConfigSourceHandle
import com.revenuecat.purchases.common.remoteconfig.RemoteConfigSourceProvider
import com.revenuecat.purchases.common.remoteconfig.RemoteConfigFetchContext
import com.revenuecat.purchases.common.remoteconfig.RemoteConfigTopic
import com.revenuecat.purchases.common.remoteconfig.RemoteConfigTopicStore
import com.revenuecat.purchases.common.uiconfig.UiConfigProvider
import com.revenuecat.purchases.common.uiconfig.UiConfigResolution
import com.revenuecat.purchases.utils.SyncDispatcher
import com.revenuecat.purchases.utils.UrlConnection
import com.revenuecat.purchases.utils.UrlConnectionFactory
import io.mockk.coEvery
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.delay
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.assertj.core.api.Assertions.assertThat
import org.json.JSONObject
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import java.io.ByteArrayInputStream
import java.net.HttpURLConnection
import java.security.MessageDigest
import java.util.ArrayDeque
import java.util.Date
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import kotlin.concurrent.thread
import kotlin.coroutines.CoroutineContext

/**
 * End-to-end: drives a fake `/v1/config` sync through the **real** [RemoteConfigManager] (the single read
 * front door via `topic()`/`body()`, and the owner of the generic best-effort prefetch) + [RemoteConfigBlobStore]
 * + [RemoteConfigBlobFetcher] + [WorkflowsConfigProvider]. Only the backend transport and the blob HTTP download
 * are faked; the disk cache is a stateful in-memory stand-in so reads see exactly what the sync committed.
 */
@OptIn(InternalRevenueCatAPI::class, ExperimentalCoroutinesApi::class)
@RunWith(AndroidJUnit4::class)
@Config(manifest = Config.NONE)
class WorkflowsConfigIntegrationTest {

    private lateinit var backend: Backend
    private lateinit var diskCache: RemoteConfigDiskCache
    private lateinit var blobStore: RemoteConfigBlobStore
    private lateinit var provider: WorkflowsConfigProvider
    private lateinit var manager: RemoteConfigManager

    private lateinit var onError: (PurchasesError, GetRemoteConfigErrorHandlingBehavior) -> Unit
    private lateinit var onSuccess: (RCContainer?, Date?, SignatureVerificationResult) -> Unit

    /** Stateful stand-in for the persisted config file: write stashes, read returns the latest. */
    private var persistedState: PersistedRemoteConfigurationState? = null

    /** Stand-in for the blob downloader: ref -> bytes the fake HTTP layer serves to the fetcher. */
    private val downloads = mutableMapOf<String, ByteArray>()
    private var downloadCount = 0
    private var downloadAttempts = 0

    // One scheduler for the manager's scope AND its ioDispatcher, so reads and the sync's persist all run
    // eagerly inline under runTest(testDispatcher).
    private val testDispatcher = UnconfinedTestDispatcher()
    private val testScope = CoroutineScope(testDispatcher)

    // A known app user, so cold reads can self-prime a sync the way they do in production.
    private var appUserID: String? = "user-1"

    // Mutable clock, so a test can age the committed config past the staleness window that gates read priming.
    private var currentTimeMillis = FIXED_MILLIS
    private val dateProvider = object : DateProvider {
        override val now: Date get() = Date(currentTimeMillis)
    }

    @Before
    fun setup() {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        backend = mockk()
        diskCache = mockk()
        every { diskCache.read() } answers { persistedState }
        coEvery { diskCache.readForPresentation(any()) } answers { persistedState }
        every { diskCache.write(any()) } answers { persistedState = firstArg(); true }
        blobStore = RemoteConfigBlobStore(context)
        blobStore.retainOnly(emptySet()) // start from a clean blob dir between runs
        manager = createManager(testDispatcher)
        // Same scheduler as the manager, so a commit-driven re-warm also runs inline under runTest.
        provider = WorkflowsConfigProvider(manager, scope = testScope)

        every {
            backend.getRemoteConfig(any(), any(), any(), any(), any(), any(), any(), any(), any())
        } answers {
            onSuccess = arg(7)
            onError = arg(8)
        }
    }

    private fun createManager(ioDispatcher: CoroutineDispatcher): RemoteConfigManager {
        val fetcher = RemoteConfigBlobFetcher(
            blobStore = blobStore,
            sourceProvider = FakeBlobSourceProvider,
            timeoutManager = mockk(relaxed = true),
            urlConnectionFactory = fakeUrlConnectionFactory(),
            scope = testScope,
        )
        return RemoteConfigManager(
            backend,
            diskCache,
            blobStore,
            dateProvider = dateProvider,
            blobFetcher = fetcher,
            scope = testScope,
            ioDispatcher = ioDispatcher,
            topicStore = RemoteConfigTopicStore { diskCache.read()?.topics?.get(it.wireName) },
            sourceProvider = FakeBlobSourceProvider,
            appUserIDProvider = { appUserID },
        )
    }

    @Test
    fun `a prefetched inline workflow is served without any download`() = runTest(testDispatcher) {
        val workflowJson = JsonTools.json.encodeToString(PublishedWorkflow.serializer(), minimalWorkflow("wf-1"))
        val config = """
            {
              "domain": "app",
              "manifest": "v1.workflows:etag1",
              "active_topics": ["workflows"],
              "prefetch_blobs": ["$INLINE_REF"],
              "topics": {
                "workflows": {
                  "wf-1": { "blob_ref": "$INLINE_REF", "offering_identifier": "premium_annual", "prefetch": true }
                }
              }
            }
        """.trimIndent()

        sync(config, INLINE_REF to workflowJson)

        assertThat(provider.workflowIdForOfferingId("premium_annual")).isEqualTo("wf-1")
        val result = provider.getWorkflow("wf-1")
        assertThat(result).isNotNull
        assertThat(result!!.id).isEqualTo("wf-1")
        // The body arrived inline, so neither prefetch nor the read touches the downloader.
        assertThat(downloadCount).isZero()
    }

    @Test
    fun `duplicate offering_identifier resolves to the last entry`() = runTest(testDispatcher) {
        val config = """
            {
              "domain": "app",
              "manifest": "v1.workflows:etag1",
              "active_topics": ["workflows"],
              "topics": {
                "workflows": {
                  "wf-1": { "blob_ref": "$INLINE_REF", "offering_identifier": "premium_annual" },
                  "wf-2": { "blob_ref": "$INLINE_REF", "offering_identifier": "premium_annual" }
                }
              }
            }
        """.trimIndent()

        sync(config)

        // Matches the old workflows-list map: last entry wins (and a warning is logged).
        assertThat(provider.workflowIdForOfferingId("premium_annual")).isEqualTo("wf-2")
    }

    @Test
    fun `a prefetch-marked workflow is downloaded during the sync, before any read`() = runTest(testDispatcher) {
        val workflowJson = JsonTools.json.encodeToString(PublishedWorkflow.serializer(), minimalWorkflow("wf-1"))
        val ref = refOf(workflowJson.toByteArray())
        downloads[ref] = workflowJson.toByteArray()
        val config = """
            {
              "domain": "app",
              "manifest": "v1.workflows:etag1",
              "active_topics": ["workflows"],
              "topics": {
                "workflows": { "wf-1": { "blob_ref": "$ref", "prefetch": true } }
              }
            }
        """.trimIndent()

        sync(config) // no inline blob; the manager prefetches it during the sync

        assertThat(blobStore.contains(ref)).isTrue()
        assertThat(downloadCount).isEqualTo(1)
        // The read is then served from disk — the shared fetcher does not download again.
        assertThat(provider.getWorkflow("wf-1")).isNotNull
        assertThat(downloadCount).isEqualTo(1)
    }

    @Test
    fun `a non-prefetched workflow commits metadata and downloads its body on demand`() = runTest(testDispatcher) {
        val workflowJson = JsonTools.json.encodeToString(PublishedWorkflow.serializer(), minimalWorkflow("wf-1"))
        val ref = refOf(workflowJson.toByteArray())
        downloads[ref] = workflowJson.toByteArray()
        val config = """
            {
              "domain": "app",
              "manifest": "v1.workflows:etag1",
              "active_topics": ["workflows"],
              "topics": {
                "workflows": { "wf-1": { "blob_ref": "$ref", "offering_identifier": "premium_annual" } }
              }
            }
        """.trimIndent()

        sync(config) // not inlined, not prefetched: only the metadata commits during the sync
        assertThat(downloadCount).isZero()
        assertThat(manager.topic(RemoteConfigTopic.Workflows)?.containsKey("wf-1")).isTrue()

        // First read misses the blob store and pulls the body on demand.
        val result = provider.getWorkflow("wf-1")
        assertThat(result).isNotNull
        assertThat(result!!.id).isEqualTo("wf-1")
        assertThat(downloadCount).isEqualTo(1)

        // A second read is served from the store — no further download.
        assertThat(provider.getWorkflow("wf-1")).isNotNull
        assertThat(downloadCount).isEqualTo(1)
    }

    @Test
    fun `awaitReady waits for a non-inlined prefetch blob to finish downloading`() = runTest(testDispatcher) {
        val workflowJson = JsonTools.json.encodeToString(PublishedWorkflow.serializer(), minimalWorkflow("wf-1"))
        val ref = refOf(workflowJson.toByteArray())
        downloads[ref] = workflowJson.toByteArray()
        val config = """
            {
              "domain": "app",
              "manifest": "v1.workflows:etag1",
              "active_topics": ["workflows"],
              "topics": {
                "workflows": { "wf-1": { "blob_ref": "$ref", "prefetch": true } }
              }
            }
        """.trimIndent()

        sync(config) // not inlined; prefetched fire-and-forget during the sync

        provider.awaitReady()

        // awaitReady joined the prefetch: the blob is cached and a later read does not download again.
        assertThat(blobStore.contains(ref)).isTrue()
        assertThat(downloadCount).isEqualTo(1)
        assertThat(provider.getWorkflow("wf-1")).isNotNull
        assertThat(downloadCount).isEqualTo(1)
    }

    @Test
    fun `awaitReady returns without downloading when the prefetch blob is inlined`() = runTest(testDispatcher) {
        val workflowJson = JsonTools.json.encodeToString(PublishedWorkflow.serializer(), minimalWorkflow("wf-1"))
        val config = """
            {
              "domain": "app",
              "manifest": "v1.workflows:etag1",
              "active_topics": ["workflows"],
              "prefetch_blobs": ["$INLINE_REF"],
              "topics": {
                "workflows": { "wf-1": { "blob_ref": "$INLINE_REF", "prefetch": true } }
              }
            }
        """.trimIndent()

        sync(config, INLINE_REF to workflowJson)

        provider.awaitReady()

        assertThat(blobStore.contains(INLINE_REF)).isTrue()
        assertThat(downloadCount).isZero()
    }

    @Test
    fun `awaitReady does not download bodies of non-prefetched items`() = runTest(testDispatcher) {
        val workflowJson = JsonTools.json.encodeToString(PublishedWorkflow.serializer(), minimalWorkflow("wf-1"))
        val ref = refOf(workflowJson.toByteArray())
        downloads[ref] = workflowJson.toByteArray()
        val config = """
            {
              "domain": "app",
              "manifest": "v1.workflows:etag1",
              "active_topics": ["workflows"],
              "topics": {
                "workflows": { "wf-1": { "blob_ref": "$ref" } }
              }
            }
        """.trimIndent()

        sync(config) // not inlined, not prefetched

        provider.awaitReady()

        // Nothing prefetched, so the on-demand body is left untouched until an explicit read.
        assertThat(downloadCount).isZero()
        assertThat(blobStore.contains(ref)).isFalse()
    }

    @Test
    fun `awaitTopicAndPrefetchBlobsReady returns the committed topic`() = runTest(testDispatcher) {
        val workflowJson = JsonTools.json.encodeToString(PublishedWorkflow.serializer(), minimalWorkflow("wf-1"))
        val config = """
            {
              "domain": "app",
              "manifest": "v1.workflows:etag1",
              "active_topics": ["workflows"],
              "prefetch_blobs": ["$INLINE_REF"],
              "topics": {
                "workflows": { "wf-1": { "blob_ref": "$INLINE_REF", "prefetch": true } }
              }
            }
        """.trimIndent()

        sync(config, INLINE_REF to workflowJson)

        val topic = manager.awaitTopicAndPrefetchBlobsReady(RemoteConfigTopic.Workflows)
        assertThat(topic).isNotNull
        assertThat(topic!!.containsKey("wf-1")).isTrue()
    }
    @Test
    fun `WorkflowManager kept as the seam serves through the config path by offering id`() = runTest(testDispatcher) {
        val workflowJson = JsonTools.json.encodeToString(PublishedWorkflow.serializer(), minimalWorkflow("wf-1"))
        val ref = refOf(workflowJson.toByteArray())
        downloads[ref] = workflowJson.toByteArray()
        val config = """
            {
              "domain": "app",
              "manifest": "v1.workflows:etag1",
              "active_topics": ["workflows"],
              "topics": {
                "workflows": { "wf-1": { "blob_ref": "$ref", "offering_identifier": "premium_annual" } }
              }
            }
        """.trimIndent()
        sync(config)

        // WorkflowManager is kept as the consumer-facing seam; only its data source moved to the config layer.
        val workflowManager = workflowManagerWith(provider)

        // By offering id; resolved via config metadata, not a backend call.
        val delivered = workflowManager.getWorkflow("premium_annual")

        assertThat(delivered.id).isEqualTo("wf-1")
        assertThat(downloadCount).isEqualTo(1) // body pulled on demand through the manager
    }

    @Test
    fun `onPaywallConfigReady completes once the topic is committed, without forcing a second sync`() =
        runTest(testDispatcher) {
            val config = """
                {
                  "domain": "app",
                  "manifest": "v1.workflows:etag1",
                  "active_topics": ["workflows"],
                  "topics": {
                    "workflows": { "wf-1": { "blob_ref": "$INLINE_REF", "offering_identifier": "premium_annual" } }
                  }
                }
            """.trimIndent()
            sync(config)

            val workflowManager = workflowManagerWith(provider)
            var completed = false
            workflowManager.onPaywallConfigReady { completed = true }

            assertThat(completed).isTrue()
            // The topic was already committed by the sync() above — onPaywallConfigReady must not trigger
            // another one; this is what keeps OfferingsManager's gate cheap on a warm cache.
            verify(exactly = 1) { backend.getRemoteConfig(any(), any(), any(), any(), any(), any(), any(), any(), any()) }
        }

    @Test
    fun `cold onPaywallConfigReady completes an empty config fetch without blob warnings or downloads`() =
        runTest(testDispatcher) {
            // A project with no paywalls configured still gets both paywall topics, committed with no items, so
            // readiness should self-prime one config request, then treat the empty ui_config as not configured.
            assertThat(persistedState).isNull()
            val workflowManager = workflowManagerWithRealUiConfig()
            val warningLogs = mutableListOf<String>()
            val previousLogHandler = currentLogHandler
            try {
                currentLogHandler = object : LogHandler {
                    override fun v(tag: String, msg: String) = Unit
                    override fun d(tag: String, msg: String) = Unit
                    override fun i(tag: String, msg: String) = Unit
                    override fun w(tag: String, msg: String) {
                        warningLogs += msg
                    }
                    override fun e(tag: String, msg: String, throwable: Throwable?) = Unit
                }

                var completed = false
                workflowManager.onPaywallConfigReady { completed = true }

                assertThat(completed).isFalse()
                verify(exactly = 1) {
                    backend.getRemoteConfig(any(), any(), any(), any(), any(), any(), any(), any(), any())
                }

                onSuccess.invoke(containerWith(NO_PAYWALLS_CONFIG), Date(), SignatureVerificationResult.Verified)

                assertThat(completed).isTrue()
                repeat(2) {
                    var warmCompleted = false
                    workflowManager.onPaywallConfigReady { warmCompleted = true }
                    assertThat(warmCompleted).isTrue()
                }
            } finally {
                currentLogHandler = previousLogHandler
            }

            verify(exactly = 1) { backend.getRemoteConfig(any(), any(), any(), any(), any(), any(), any(), any(), any()) }
            assertThat(downloadCount).isZero()
            assertThat(warningLogs).noneMatch { it.contains("Could not resolve remote config blob(s)") }
        }

    @Test
    fun `onPaywallConfigReady awaits an in-flight refresh when the cached ui_config topic is empty`() =
        runTest(testDispatcher) {
            sync(NO_PAYWALLS_CONFIG)
            val uiConfigProvider = UiConfigProvider(manager, scope = testScope)
            val workflowManager = WorkflowManager(
                workflowsConfigProvider = provider,
                uiConfigProvider = uiConfigProvider,
                workflowAssetPrewarmer = mockk(relaxed = true),
                scope = testScope,
            )

            manager.refreshRemoteConfig(
                appInBackground = false,
                appUserID = "user-1",
                fetchContext = RemoteConfigFetchContext.Foreground,
            )
            var completed = false
            workflowManager.onPaywallConfigReady { completed = true }

            assertThat(completed).isFalse()

            val app = """{"colors":{},"fonts":{}}"""
            val localizations = "{}"
            val variableConfig = """{"variable_compatibility_map":{},"function_compatibility_map":{}}"""
            val customVariables = "{}"
            val appRef = refOf(app.toByteArray())
            val localizationsRef = refOf(localizations.toByteArray())
            val variableConfigRef = refOf(variableConfig.toByteArray())
            val customVariablesRef = refOf(customVariables.toByteArray())
            val config = """
                {
                  "domain": "app",
                  "manifest": "v1.ui_config:etag2",
                  "active_topics": ["workflows", "ui_config"],
                  "topics": {
                    "workflows": {},
                    "ui_config": {
                      "app": { "blob_ref": "$appRef" },
                      "localizations": { "blob_ref": "$localizationsRef" },
                      "variable_config": { "blob_ref": "$variableConfigRef" },
                      "custom_variables": { "blob_ref": "$customVariablesRef" }
                    }
                  }
                }
            """.trimIndent()
            onSuccess.invoke(
                containerWith(
                    config,
                    appRef to app,
                    localizationsRef to localizations,
                    variableConfigRef to variableConfig,
                    customVariablesRef to customVariables,
                ),
                Date(),
                SignatureVerificationResult.Verified,
            )

            assertThat(completed).isTrue()
            assertThat(uiConfigProvider.isWarm()).isTrue()
            verify(exactly = 2) {
                backend.getRemoteConfig(any(), any(), any(), any(), any(), any(), any(), any(), any())
            }
            assertThat(downloadCount).isZero()
        }

    @Test
    fun `a paywall published later is picked up on the next commit`() = runTest(testDispatcher) {
        // The flip side of gating read priming: a project that had no paywalls must still converge on one
        // published later. That happens on the next ordinary (stale-driven) sync, not on every getOfferings.
        val uiConfigProvider = UiConfigProvider(manager, scope = testScope)
        manager.registerListener(provider)
        manager.registerListener(uiConfigProvider)
        val workflowManager = WorkflowManager(provider, uiConfigProvider, mockk(relaxed = true), scope = testScope)

        sync(NO_PAYWALLS_CONFIG)
        workflowManager.onPaywallConfigReady { }
        assertThat(provider.resolveWorkflow("premium_annual")).isEqualTo(WorkflowResolution.NoWorkflow)

        // The developer configures a paywall; the config goes stale and the next sync commits it.
        currentTimeMillis += STALE_FOREGROUND_AGE_MILLIS
        val workflowJson = JsonTools.json.encodeToString(PublishedWorkflow.serializer(), minimalWorkflow("wf-1"))
        val config = """
            {
              "domain": "app",
              "manifest": "v1.workflows:etag2",
              "active_topics": ["workflows", "ui_config"],
              "topics": {
                "workflows": { "wf-1": { "blob_ref": "$INLINE_REF", "offering_identifier": "premium_annual" } },
                "ui_config": {}
              }
            }
        """.trimIndent()
        sync(config, INLINE_REF to workflowJson)

        assertThat(provider.resolveWorkflow("premium_annual")).isEqualTo(WorkflowResolution.Found("wf-1"))
    }

    @Test
    fun `commit listeners warm the new paywall when both mapping reads are interrupted`() =
        runTest(testDispatcher) {
            val io = StandardTestDispatcher(testScheduler)
            manager = createManager(io)
            manager.refreshRemoteConfig(false, "user-1", RemoteConfigFetchContext.AppStart)
            finishPlacementRefresh()
            val listeners = CoroutineScope(io)
            val prewarmed = mutableListOf<String>()
            provider = WorkflowsConfigProvider(
                manager,
                currentOfferingIdProvider = { "launch" },
                onWorkflowLoaded = { id, _ -> prewarmed += id },
                scope = listeners,
            )
            val uiConfig = UiConfigProvider(manager, scope = listeners)
            manager.registerListener(uiConfig)
            manager.registerListener(provider)
            val checks = QueuedChecks()
            val workflows = WorkflowManager(provider, uiConfig, mockk(), scope = CoroutineScope(checks))
            var delivered = 0
            workflows.onWorkflowOfferingsReady(setOf("launch"), true, false, { true }) { delivered++ }

            // Commit a new config after each disk read but before its result reaches the mapping check.
            checks.runNext()
            runCurrent()
            sync(NO_PAYWALLS_CONFIG)
            checks.runNext()
            runCurrent()
            manager.refreshRemoteConfig(false, "user-1", RemoteConfigFetchContext.Foreground)
            onSuccess(placementContainer("wf-launch"), Date(), SignatureVerificationResult.Verified)
            checks.drain()

            assertThat(delivered).isEqualTo(1)
            assertThat(uiConfig.isWarm()).isFalse()
            assertThat(prewarmed).isEmpty()
            runCurrent()

            assertThat(uiConfig.isWarm()).isTrue()
            assertThat(provider.isWarmForCurrentOffering()).isTrue()
            assertThat(prewarmed).containsExactly("wf-launch")
            verifyConfigRequests(3)
        }

    @Test
    fun `cached or disk offerings wait for the first sync without requesting a repair`() = runTest(testDispatcher) {
        manager.refreshRemoteConfig(false, "user-1", RemoteConfigFetchContext.AppStart)
        val workflows = workflowManagerWithRealUiConfig()
        var delivered = 0
        workflows.onWorkflowOfferingsReady(setOf("launch"), false, false, { true }) { delivered++ }
        runCurrent()
        assertThat(delivered).isZero()
        verifyConfigRequests(1)

        onSuccess(containerWith(NO_PAYWALLS_CONFIG), Date(), SignatureVerificationResult.Verified)
        runCurrent()
        assertThat(delivered).isEqualTo(1)
        verifyConfigRequests(1)
    }

    @Test
    fun `cached read joining a fresh check still waits for the first sync`() = runTest(testDispatcher) {
        manager.refreshRemoteConfig(false, "user-1", RemoteConfigFetchContext.AppStart)
        val checks = QueuedChecks()
        val (offerings, _) = placementManagers(checks, "launch")
        val delivered = mutableListOf<String>()
        offerings.getOfferings("user-1", false, onSuccess = { delivered += "fresh" })
        offerings.getOfferings("user-1", false, onSuccess = { delivered += "cached" })
        checks.drain()
        assertThat(delivered).containsExactly("fresh")
        verifyConfigRequests(1)

        finishPlacementRefresh()
        checks.drain()
        assertThat(delivered).containsExactly("fresh", "cached")
        verifyConfigRequests(1)
    }

    @Test
    fun `cached join still prepares UI config when first sync commits before readiness runs`() =
        runTest(testDispatcher) {
            val listeners = QueuedChecks()
            val uiConfig = UiConfigProvider(manager, scope = CoroutineScope(listeners))
            provider = WorkflowsConfigProvider(manager, scope = CoroutineScope(listeners))
            manager.registerListener(uiConfig)
            manager.registerListener(provider)
            manager.refreshRemoteConfig(false, "user-1", RemoteConfigFetchContext.AppStart)
            val checks = QueuedChecks()
            val (offerings, _) = placementManagers(checks, "launch", uiConfig = uiConfig)
            val delivered = mutableListOf<String>()
            var uiReadyAtDelivery: Boolean? = null
            offerings.getOfferings("user-1", false, onSuccess = { delivered += "fresh" })
            offerings.getOfferings("user-1", false, onSuccess = {
                uiReadyAtDelivery = uiConfig.isWarm()
                delivered += "cached"
            })

            checks.runNext()
            assertThat(delivered).containsExactly("fresh")
            // Commit between the shared mapping check and cached delivery. Keep both listeners queued.
            onSuccess(placementContainer("wf-launch"), Date(), SignatureVerificationResult.Verified)
            assertThat(manager.hasInFlightRefresh).isFalse()
            assertThat(uiConfig.isWarm()).isFalse()
            checks.drain()
            assertThat(delivered).containsExactly("fresh", "cached")
            assertThat(uiReadyAtDelivery).isTrue()
            listeners.drain()
            verifyConfigRequests(1)
        }

    @Test
    fun `cold start delivers cached offerings after the first response even if the workflow is missing`() =
        runTest(testDispatcher) {
            manager.refreshRemoteConfig(false, "user-1", RemoteConfigFetchContext.AppStart)
            val workflows = workflowManagerWithRealUiConfig()
            val delivered = mutableListOf<String>()
            workflows.onWorkflowOfferingsReady(setOf("launch"), true, false, { true }) { delivered += "fresh" }
            workflows.onWorkflowOfferingsReady(setOf("launch"), false, false, { true }) { delivered += "cached" }
            val presented = async { workflows.resolveWorkflowForPresentation("launch", true) }
            runCurrent()
            assertThat(delivered).containsExactly("fresh")
            assertThat(presented.isCompleted).isFalse()

            onSuccess(containerWith(NO_PAYWALLS_CONFIG), Date(), SignatureVerificationResult.Verified)
            runCurrent()
            assertThat(delivered).containsExactly("fresh", "cached")
            assertThat(presented.await()).isEqualTo(WorkflowResolution.NoWorkflow)
            assertThat(manager.hasInFlightRefresh).isFalse()
            verifyConfigRequests(1)
        }

    @Test
    fun `cold start skips repair when the older request contains the workflow`() = runTest(testDispatcher) {
        manager.refreshRemoteConfig(false, "user-1", RemoteConfigFetchContext.AppStart)
        val workflows = workflowManagerWithRealUiConfig()
        var delivered = 0
        workflows.onWorkflowOfferingsReady(setOf("launch"), true, false, { true }) { delivered++ }
        runCurrent()
        assertThat(delivered).isEqualTo(1)
        finishPlacementRefresh()
        runCurrent()
        assertThat(workflows.resolveWorkflowForPresentation("launch", true))
            .isEqualTo(WorkflowResolution.Found("wf-launch"))
        verifyConfigRequests(1)
    }

    @Test
    fun `a first launch with no saved config still primes a single readiness request`() = runTest(testDispatcher) {
        val workflows = workflowManagerWithRealUiConfig()
        var delivered = 0
        workflows.onWorkflowOfferingsReady(setOf("launch"), true, false, { true }) { delivered++ }
        runCurrent()
        assertThat(delivered).isZero()
        verifyConfigRequests(1)
        finishPlacementRefresh()
        runCurrent()
        assertThat(delivered).isEqualTo(1)
        assertThat(workflows.resolveWorkflowForPresentation("launch", true))
            .isEqualTo(WorkflowResolution.Found("wf-launch"))
        verifyConfigRequests(1)
    }

    @Test
    fun `changing users releases a waiting presentation without serving the old workflow map`() =
        runTest(testDispatcher) {
            sync(NO_PAYWALLS_CONFIG)
            provider.warm()
            manager.refreshRemoteConfig(false, "user-1", RemoteConfigFetchContext.AppStart)
            val presented = async { provider.resolveWorkflowForPresentation("launch", true) }
            runCurrent()
            assertThat(presented.isCompleted).isFalse()
            every { diskCache.clear() } answers { persistedState = null }
            manager.clearCache("user-2")
            runCurrent()
            assertThat(presented.isCompleted).isTrue()
            assertThat(presented.await()).isEqualTo(WorkflowResolution.Unavailable)
            verifyConfigRequests(2)
        }

    @Test
    fun `a disk miss starts one refresh and cached offerings return before presentation waits`() =
        runTest(testDispatcher) {
            sync(NO_PAYWALLS_CONFIG)
            val workflows = workflowManagerWithRealUiConfig()
            var delivered = 0
            for (fresh in listOf(true, false)) {
                workflows.onWorkflowOfferingsReady(setOf("launch", "fallback"), fresh, false, { true }) {
                    delivered++
                }
            }
            assertThat(delivered).isEqualTo(2)
            verify(exactly = 1) {
                backend.getRemoteConfig(false, "user-1", RemoteConfigFetchContext.Read, any(), any(), any(), any(), any(), any())
            }
            val presented = async { workflows.resolveWorkflowForPresentation("launch", waitForRefreshOnMiss = true) }
            runCurrent()
            assertThat(presented.isCompleted).isFalse()
            finishPlacementRefresh()
            assertThat(presented.await()).isEqualTo(WorkflowResolution.Found("wf-launch"))
            verifyConfigRequests(2)
        }

    @Test
    fun `presentation bypasses a stale memory map while the commit listener is still warming`() =
        runTest(testDispatcher) {
            sync(NO_PAYWALLS_CONFIG)
            provider.warm()
            manager.refreshRemoteConfig(false, "user-1", RemoteConfigFetchContext.AppStart)
            val workflows = workflowManagerWithRealUiConfig()
            var delivered = false
            workflows.onWorkflowOfferingsReady(setOf("launch"), true, false, { true }) { delivered = true }
            assertThat(delivered).isTrue()
            val presented = async { workflows.resolveWorkflowForPresentation("launch", waitForRefreshOnMiss = true) }
            runCurrent()
            assertThat(presented.isCompleted).isFalse()
            // Deliberately leave the provider unregistered so the cache still holds the old generation.
            finishPlacementRefresh()
            assertThat(presented.await()).isEqualTo(WorkflowResolution.Found("wf-launch"))
            verifyConfigRequests(2)
        }

    @Test
    fun `an older check cannot release a cached placement before its own refresh starts`() =
        runTest(testDispatcher) {
            sync(
                """
                {
                  "domain":"app", "manifest":"v1.workflows:old", "active_topics":["workflows","ui_config"],
                  "topics":{"workflows":{"wf-old":{"offering_identifier":"old"}},"ui_config":{}}
                }
                """.trimIndent(),
            )
            provider.warm()
            val checks = QueuedChecks()
            val (offerings, workflows) = placementManagers(checks, "old", "launch")
            val delivered = mutableListOf<String>()
            offerings.getOfferings("user-1", false, onSuccess = { delivered += "old" })
            offerings.getOfferings("user-1", false, fetchCurrent = true, onSuccess = { delivered += "fresh" })
            checks.runNext()
            assertThat(delivered).containsExactly("old")

            var cached: Offerings? = null
            offerings.getOfferings("user-1", false, onSuccess = {
                cached = it
                delivered += "cached"
            })
            assertThat(delivered).containsExactly("old")
            assertThat(manager.hasInFlightRefresh).isFalse()
            checks.runNext()
            assertThat(delivered).containsExactlyInAnyOrder("old", "fresh", "cached")
            assertThat(manager.hasInFlightRefresh).isTrue()
            val placement = requireNotNull(cached?.getCurrentOfferingForPlacement("app_launch"))
            val presented = async { workflows.resolveWorkflowForPresentation(placement.identifier, true) }
            runCurrent()
            assertThat(presented.isCompleted).isFalse()
            finishPlacementRefresh()
            assertThat(presented.await()).isEqualTo(WorkflowResolution.Found("wf-launch"))
            verifyConfigRequests(2)
            verify(exactly = 2) { backend.getOfferings(any(), any(), any(), any()) }
        }

    @Test
    fun `cached callers share one check even when a 204 finishes before another check could run`() =
        runTest(testDispatcher) {
            sync(NO_PAYWALLS_CONFIG)
            val checks = QueuedChecks()
            val (offerings, _) = placementManagers(checks, "launch")
            var deliveries = 0
            repeat(3) {
                offerings.getOfferings("user-1", false, onSuccess = { deliveries++ })
            }
            assertThat(deliveries).isZero()
            // If a cached caller started a separate check, let it win and finish before the fresh one.
            // The mapping is on disk only. Joined readers should reuse the result without another disk read.
            checks.runLast()
            assertThat(manager.hasInFlightRefresh).isTrue()
            val deliveredBeforeResponse = deliveries
            onSuccess(null, Date(), SignatureVerificationResult.Verified)
            runCurrent()
            assertThat(manager.hasInFlightRefresh).isFalse()
            checks.drain()
            verifyConfigRequests(2)
            assertThat(deliveredBeforeResponse).isEqualTo(3)
            provider.warm()
            offerings.getOfferings("user-1", false, onSuccess = { deliveries++ })
            assertThat(deliveries).isEqualTo(4)
            verifyConfigRequests(2)
            verify(exactly = 1) { backend.getOfferings(any(), any(), any(), any()) }
        }

    // Run one workflow check at a time so the test controls which response wins.
    private class QueuedChecks : CoroutineDispatcher() {
        private val tasks = ArrayDeque<Runnable>()

        override fun dispatch(context: CoroutineContext, block: Runnable) {
            tasks.addLast(block)
        }

        fun runNext() = tasks.removeFirst().run()

        fun runLast() = tasks.removeLast().run()

        fun drain() {
            while (tasks.isNotEmpty()) runNext()
        }
    }

    private fun placementManagers(
        dispatcher: CoroutineDispatcher,
        vararg placementIds: String,
        uiConfig: UiConfigProvider = mockk { every { isWarm() } returns true },
    ): Pair<OfferingsManager, WorkflowManager> {
        val workflows = WorkflowManager(
            workflowsConfigProvider = provider,
            uiConfigProvider = uiConfig,
            workflowAssetPrewarmer = mockk(relaxed = true),
            scope = CoroutineScope(dispatcher),
        )
        val ids = placementIds.iterator()
        val factory = mockk<OfferingsFactory>()
        every { factory.createOfferings(any(), any(), any(), any(), any()) } answers {
            val id = ids.next()
            val target = Offering(id, "Test", emptyMap(), emptyList()).apply { hasPaywallComponents = true }
            val response = Offerings(
                current = null,
                all = mapOf(id to target),
                placements = Offerings.Placements(null, mapOf("app_launch" to id)),
            )
            arg<(OfferingsResultData) -> Unit>(4)(OfferingsResultData(response, emptySet(), emptySet()))
        }
        every { backend.getOfferings(any(), any(), any(), any()) } answers {
            thirdArg<(JSONObject, HTTPResponseOriginalSource, String) -> Unit>()(
                JSONObject(), HTTPResponseOriginalSource.MAIN, "payload",
            )
        }
        val cache = OfferingsCache(
            deviceCache = mockk(relaxed = true),
            responseStore = mockk(relaxed = true),
            ioDispatcher = SyncDispatcher(),
            localeProvider = DefaultLocaleProvider(),
        )
        val offerings = OfferingsManager(
            offeringsCache = cache,
            backend = backend,
            offeringsFactory = factory,
            offeringImagePreDownloader = mockk(relaxed = true),
            diagnosticsTrackerIfEnabled = null,
            offeringFontPreDownloader = mockk(relaxed = true),
            offeringWebViewPrewarmer = mockk(relaxed = true),
            dispatcher = SyncDispatcher(),
            workflowManager = workflows,
        )
        return offerings to workflows
    }

    @Test
    fun `fresh misses during an app start refresh share its 204 without another request`() =
        runTest(testDispatcher) {
            sync(NO_PAYWALLS_CONFIG)
            manager.refreshRemoteConfig(false, "user-1", RemoteConfigFetchContext.AppStart)
            val workflows = workflowManagerWithRealUiConfig()
            repeat(2) { workflows.onWorkflowOfferingsReady(setOf("launch"), true, false, { true }) {} }
            val presenters = List(2) { async { workflows.resolveWorkflowForPresentation("launch", true) } }
            advanceTimeBy(4_000)
            assertThat(presenters.all { it.isActive }).isTrue()
            onSuccess(null, Date(), SignatureVerificationResult.Verified)
            runCurrent()

            assertThat(presenters.all { it.isCompleted }).isTrue()
            presenters.forEach { assertThat(it.await()).isEqualTo(WorkflowResolution.NoWorkflow) }
            assertThat(manager.hasInFlightRefresh).isFalse()
            verifyConfigRequests(2)
        }

    @Test
    fun `a running refresh resolves available placements and leaves later misses for the next fresh offering`() =
        runTest(testDispatcher) {
            sync(NO_PAYWALLS_CONFIG)
            val workflows = workflowManagerWithRealUiConfig()
            workflows.onWorkflowOfferingsReady(setOf("launch"), true, false, { true }) {}
            workflows.onWorkflowOfferingsReady(setOf("second"), true, false, { true }) {}
            val launch = async { workflows.resolveWorkflowForPresentation("launch", true) }
            val second = async { workflows.resolveWorkflowForPresentation("second", true) }
            runCurrent()
            finishPlacementRefresh()
            runCurrent()

            assertThat(launch.await()).isEqualTo(WorkflowResolution.Found("wf-launch"))
            assertThat(second.await()).isEqualTo(WorkflowResolution.NoWorkflow)
            assertThat(manager.hasInFlightRefresh).isFalse()
            verifyConfigRequests(2)

            workflows.onWorkflowOfferingsReady(setOf("second"), false, false, { true }) {}
            verifyConfigRequests(2)
            workflows.onWorkflowOfferingsReady(setOf("second"), true, false, { true }) {}
            verifyConfigRequests(3)
            onSuccess(null, Date(), SignatureVerificationResult.Verified)
            assertThat(manager.hasInFlightRefresh).isFalse()
        }

    @Test
    fun `an older request that fails does not trigger a workflow repair`() = runTest(testDispatcher) {
        sync(NO_PAYWALLS_CONFIG)
        manager.refreshRemoteConfig(false, "user-1", RemoteConfigFetchContext.AppStart)
        val workflows = workflowManagerWithRealUiConfig()
        workflows.onWorkflowOfferingsReady(setOf("launch"), true, false, { true }) {}
        val presented = async { workflows.resolveWorkflowForPresentation("launch", true) }
        runCurrent()
        onError(PurchasesError(PurchasesErrorCode.NetworkError), GetRemoteConfigErrorHandlingBehavior.SHOULD_RETRY)
        assertThat(presented.await()).isEqualTo(WorkflowResolution.NoWorkflow)
        assertThat(manager.hasInFlightRefresh).isFalse()
        verifyConfigRequests(2)
    }

    @Test
    fun `an identity change releases the previous presenter without refreshing again`() =
        runTest(testDispatcher) {
            sync(NO_PAYWALLS_CONFIG)
            manager.refreshRemoteConfig(false, "user-1", RemoteConfigFetchContext.AppStart)
            val workflows = workflowManagerWithRealUiConfig()
            workflows.onWorkflowOfferingsReady(setOf("launch"), true, false, { true }) {}
            val presented = async { workflows.resolveWorkflowForPresentation("launch", true) }
            runCurrent()
            every { diskCache.clear() } answers { persistedState = null }
            manager.clearCache("user-2")
            onSuccess(null, Date(), SignatureVerificationResult.Verified)
            assertThat(presented.await()).isEqualTo(WorkflowResolution.Unavailable)
            assertThat(manager.hasInFlightRefresh).isFalse()
            verifyConfigRequests(2)
        }

    @Test
    fun `an unchanged response releases all waiters without retrying the missing workflow`() =
        runTest(testDispatcher) {
            sync(NO_PAYWALLS_CONFIG)
            val workflows = workflowManagerWithRealUiConfig()
            workflows.onWorkflowOfferingsReady(setOf("launch"), true, false, { true }) {}
            val pending = List(2) { async { workflows.resolveWorkflowForPresentation("launch", true) } }
            runCurrent()
            assertThat(pending.all { it.isActive }).isTrue()
            onSuccess(null, Date(), SignatureVerificationResult.Verified)
            runCurrent()
            pending.forEach {
                assertThat(it.isCompleted).isTrue()
                assertThat(it.await()).isEqualTo(WorkflowResolution.NoWorkflow)
            }
            assertThat(workflows.resolveWorkflowForPresentation("launch", true))
                .isEqualTo(WorkflowResolution.NoWorkflow)
            verifyConfigRequests(2)
        }

    @Test
    fun `a missing workflow only waits for an in-flight refresh when requested`() =
        runTest(testDispatcher) {
            sync(NO_PAYWALLS_CONFIG)
            manager.refreshRemoteConfig(false, "user-1", RemoteConfigFetchContext.AppStart)
            val waiting = async { provider.resolveWorkflowForPresentation("launch", waitForRefreshOnMiss = true) }
            val immediate = async { provider.resolveWorkflowForPresentation("launch", waitForRefreshOnMiss = false) }
            runCurrent()

            assertThat(immediate.isCompleted).isTrue()
            assertThat(immediate.await()).isEqualTo(WorkflowResolution.NoWorkflow)
            assertThat(waiting.isCompleted).isFalse()
            finishPlacementRefresh()
            assertThat(waiting.await()).isEqualTo(WorkflowResolution.Found("wf-launch"))
            verifyConfigRequests(2)
        }

    @Test
    fun `five seconds start at presentation and timeout leaves the shared download running`() =
        runTest(testDispatcher) {
            sync(NO_PAYWALLS_CONFIG)
            manager.refreshRemoteConfig(false, "user-1", RemoteConfigFetchContext.AppStart)
            advanceTimeBy(6_000)
            val presented = async { provider.resolveWorkflowForPresentation("launch", waitForRefreshOnMiss = true) }
            advanceTimeBy(4_999)
            assertThat(presented.isCompleted).isFalse()
            advanceTimeBy(1)
            runCurrent()
            assertThat(presented.isCompleted).isTrue()
            assertThat(presented.await()).isEqualTo(WorkflowResolution.Unavailable)
            assertThat(manager.hasInFlightRefresh).isTrue()
            finishPlacementRefresh()
            assertThat(provider.resolveWorkflowForPresentation("launch", true))
                .isEqualTo(WorkflowResolution.Found("wf-launch"))
            verifyConfigRequests(2)
        }

    @Test
    fun `failed replacement write keeps the saved mapping for waiting and later presentations`() =
        runTest(testDispatcher) {
            startPlacementReplacement()
            checkPresentationAfterFailedWrite(WorkflowResolution.Found("wf-old"))
        }

    @Test
    fun `failed replacement write leaves an unmapped offering on the default paywall`() =
        runTest(testDispatcher) {
            sync(NO_PAYWALLS_CONFIG)
            manager.refreshRemoteConfig(false, "user-1", RemoteConfigFetchContext.AppStart)
            checkPresentationAfterFailedWrite(WorkflowResolution.NoWorkflow)
        }

    private suspend fun TestScope.checkPresentationAfterFailedWrite(expected: WorkflowResolution) {
        val writeStarted = CountDownLatch(1)
        val releaseWrite = CountDownLatch(1)
        every { diskCache.write(any()) } answers {
            writeStarted.countDown()
            check(releaseWrite.await(WRITE_TIMEOUT_SECONDS, TimeUnit.SECONDS))
            false
        }
        val writer = thread { finishPlacementRefresh() }
        val waiting = try {
            check(writeStarted.await(WRITE_TIMEOUT_SECONDS, TimeUnit.SECONDS))
            async { provider.resolveWorkflowForPresentation("launch", waitForRefreshOnMiss = true) }.also {
                runCurrent()
                assertThat(it.isCompleted).isFalse()
            }
        } finally {
            releaseWrite.countDown()
            writer.join(TimeUnit.SECONDS.toMillis(WRITE_TIMEOUT_SECONDS))
        }

        assertThat(writer.isAlive).isFalse()
        assertThat(waiting.await()).isEqualTo(expected)
        assertThat(provider.resolveWorkflowForPresentation("launch", waitForRefreshOnMiss = true)).isEqualTo(expected)
        verifyConfigRequests(2)
    }

    @Test
    fun `presentation can time out while a config write holds the cache lock`() =
        runTest(testDispatcher) {
            sync(NO_PAYWALLS_CONFIG)
            provider.warm()
            val writeStarted = CountDownLatch(1)
            val releaseWrite = CountDownLatch(1)
            every { diskCache.write(any()) } answers {
                writeStarted.countDown()
                // A real-time safety bound only. Presentation uses the virtual clock below.
                releaseWrite.await(WRITE_TIMEOUT_SECONDS, TimeUnit.SECONDS)
                persistedState = firstArg()
                true
            }
            manager.refreshRemoteConfig(false, "user-1", RemoteConfigFetchContext.AppStart)
            val writer = thread { finishPlacementRefresh() }
            try {
                check(writeStarted.await(WRITE_TIMEOUT_SECONDS, TimeUnit.SECONDS))
                val presented = async { provider.resolveWorkflowForPresentation("launch", waitForRefreshOnMiss = true) }
                runCurrent()
                assertThat(presented.isCompleted).isFalse()
                advanceTimeBy(5_000)
                runCurrent()
                assertThat(presented.isCompleted).isTrue()
                assertThat(presented.await()).isEqualTo(WorkflowResolution.Unavailable)
                assertThat(manager.hasInFlightRefresh).isTrue()
            } finally {
                releaseWrite.countDown()
                writer.join(TimeUnit.SECONDS.toMillis(WRITE_TIMEOUT_SECONDS))
            }
            assertThat(writer.isAlive).isFalse()
            assertThat(provider.resolveWorkflowForPresentation("launch", true))
                .isEqualTo(WorkflowResolution.Found("wf-launch"))
            verifyConfigRequests(2)
        }

    @Test
    fun `a slow cold lookup does not restart the five second budget before joining the refresh`() =
        runTest(testDispatcher) {
            sync(NO_PAYWALLS_CONFIG)
            manager.refreshRemoteConfig(false, "user-1", RemoteConfigFetchContext.AppStart)
            coEvery { diskCache.readForPresentation(any()) } coAnswers {
                delay(1_500)
                persistedState
            }
            val lookup = async { provider.resolveWorkflowForPresentation("launch", true) }
            advanceTimeBy(4_999)
            runCurrent()
            assertThat(lookup.isCompleted).isFalse()
            advanceTimeBy(1)
            runCurrent()
            assertThat(lookup.isCompleted).isTrue()
            assertThat(lookup.await()).isEqualTo(WorkflowResolution.Unavailable)
            assertThat(manager.hasInFlightRefresh).isTrue()
            finishPlacementRefresh()
            verifyConfigRequests(2)
        }

    @Test
    fun `presentations can time out while the first disk read is still blocked`() =
        runTest(testDispatcher) {
            val directory = ApplicationProvider.getApplicationContext<Context>().noBackupFilesDir
            val reading = CountDownLatch(1)
            val release = CountDownLatch(1)
            val context = mockk<Context>()
            every { context.noBackupFilesDir } answers {
                reading.countDown()
                check(release.await(WRITE_TIMEOUT_SECONDS, TimeUnit.SECONDS))
                directory
            }
            val disk = RemoteConfigDiskCache(context)
            val coldManager = RemoteConfigManager(
                backend,
                disk,
                blobStore,
                scope = testScope,
                topicStore = RemoteConfigTopicStore { disk.read()?.topics?.get(it.wireName) },
                sourceProvider = FakeBlobSourceProvider,
                blobFetcher = mockk(relaxed = true),
            )
            val cold = WorkflowsConfigProvider(coldManager, scope = testScope)
            val first = async { cold.resolveWorkflowForPresentation("launch", true) }
            try {
                runCurrent()
                check(reading.await(WRITE_TIMEOUT_SECONDS, TimeUnit.SECONDS))
                val second = async { cold.resolveWorkflowForPresentation("launch", true) }
                advanceTimeBy(4_999)
                assertThat(first.isCompleted).isFalse()
                assertThat(second.isCompleted).isFalse()
                advanceTimeBy(1)
                runCurrent()
                assertThat(first.isCompleted).isTrue()
                assertThat(second.isCompleted).isTrue()
                assertThat(first.await()).isEqualTo(WorkflowResolution.Unavailable)
                assertThat(second.await()).isEqualTo(WorkflowResolution.Unavailable)
            } finally {
                release.countDown()
                disk.read() // Wait for the shared read to release the disk lock before verifying its call count.
            }
            verify(exactly = 1) { context.noBackupFilesDir }
            verifyConfigRequests(0)
        }

    @Test
    fun `a cold workflow lookup uses the disk snapshot while a timestamp write holds the lock`() =
        runTest(testDispatcher) {
            val app = ApplicationProvider.getApplicationContext<Context>()
            val writing = CountDownLatch(1)
            val release = CountDownLatch(1)
            val context = mockk<Context>()
            every { context.noBackupFilesDir } returns app.noBackupFilesDir
            val disk = RemoteConfigDiskCache(context)
            disk.clear()
            val coldManager = RemoteConfigManager(
                backend,
                disk,
                blobStore,
                scope = testScope,
                ioDispatcher = StandardTestDispatcher(testScheduler),
                topicStore = RemoteConfigTopicStore { disk.read()?.topics?.get(it.wireName) },
                sourceProvider = FakeBlobSourceProvider,
                blobFetcher = mockk(relaxed = true),
            )
            val cold = WorkflowsConfigProvider(coldManager, scope = testScope)
            coldManager.refreshRemoteConfig(false, "user-1", RemoteConfigFetchContext.AppStart)
            onSuccess(containerWith(NO_PAYWALLS_CONFIG), Date(), SignatureVerificationResult.Verified)
            coldManager.refreshRemoteConfig(false, "user-1", RemoteConfigFetchContext.AppStart)

            // Hold the real disk lock inside the timestamp write for a 204.
            every { context.noBackupFilesDir } answers {
                writing.countDown()
                release.await(WRITE_TIMEOUT_SECONDS, TimeUnit.SECONDS)
                app.noBackupFilesDir
            }
            val writer = thread { onSuccess(null, Date(), SignatureVerificationResult.Verified) }
            try {
                check(writing.await(WRITE_TIMEOUT_SECONDS, TimeUnit.SECONDS))
                val lookup = async(start = CoroutineStart.UNDISPATCHED) {
                    cold.resolveWorkflowForPresentation("launch", true)
                }
                advanceTimeBy(4_999)
                runCurrent()
                assertThat(lookup.isCompleted).isFalse()
                advanceTimeBy(1)
                runCurrent()
                assertThat(lookup.isCompleted).isTrue()
                assertThat(lookup.await()).isEqualTo(WorkflowResolution.Unavailable)
                assertThat(coldManager.hasInFlightRefresh).isTrue()
            } finally {
                release.countDown()
                writer.join(TimeUnit.SECONDS.toMillis(WRITE_TIMEOUT_SECONDS))
                disk.clear()
            }
            assertThat(writer.isAlive).isFalse()
            verifyConfigRequests(2)
        }

    @Test
    fun `republishing the same workflow ID serves the new body with the new UI config before warming`() =
        runTest(testDispatcher) {
            republishLaunchWorkflow()
            val ui = UiConfigProvider(manager, scope = testScope)
            assertThat(requireNotNull(ui.getUiConfig()).app.colors).containsKey(ColorAlias("accent"))
            assertThat(provider.getWorkflow("wf-launch")).isEqualTo(minimalWorkflow("wf-launch"))
            assertThat(downloadAttempts).isZero()
            verifyConfigRequests(2)
        }

    @Test
    fun `republishing the same workflow ID serves the new blob ref before warming`() =
        runTest(testDispatcher) {
            republishLaunchWorkflow()
            val updated = JsonTools.json.encodeToString(PublishedWorkflow.serializer(), minimalWorkflow("wf-launch"))
            assertThat(provider.workflowBlobRef("wf-launch")).isEqualTo(refOf(updated.toByteArray()))
            assertThat(downloadAttempts).isZero()
            verifyConfigRequests(2)
        }

    private suspend fun republishLaunchWorkflow() {
        val original = minimalWorkflow("wf-launch").copy(displayName = "Original")
        val body = JsonTools.json.encodeToString(PublishedWorkflow.serializer(), original)
        val ref = refOf(body.toByteArray())
        sync(
            """
            {
              "domain":"app", "manifest":"v1.workflows:etag1", "active_topics":["workflows"],
              "topics":{"workflows":{"wf-launch":{"offering_identifier":"launch","blob_ref":"$ref"}}}
            }
            """.trimIndent(),
            ref to body,
        )
        // Hold the commit-driven warm in the queue while the new config is already readable.
        provider = WorkflowsConfigProvider(
            manager,
            currentOfferingIdProvider = { "launch" },
            scope = CoroutineScope(StandardTestDispatcher(testDispatcher.scheduler)),
        )
        provider.warm(manager.configGeneration)
        assertThat(provider.isWarmForCurrentOffering()).isTrue()
        assertThat(provider.getWorkflow("wf-launch")).isEqualTo(original)
        assertThat(provider.workflowBlobRef("wf-launch")).isEqualTo(ref)
        manager.registerListener(provider)
        manager.refreshRemoteConfig(false, "user-1", RemoteConfigFetchContext.AppStart)
        onSuccess(placementContainer("wf-launch"), Date(), SignatureVerificationResult.Verified)
    }

    @Test
    fun `presentation waits for the replacement even when the previous workflow is complete`() =
        runTest(testDispatcher) {
            startPlacementReplacement()
            val lookup = duringExtraction(placementContainer("wf-launch")) {
                async { provider.resolveWorkflowForPresentation("launch", true) }.also {
                    advanceTimeBy(4_999)
                    runCurrent()
                    assertThat(it.isCompleted).isFalse()
                }
            }
            assertThat(lookup.await()).isEqualTo(WorkflowResolution.Found("wf-launch"))
            assertThat(downloadAttempts).isZero()
            verifyConfigRequests(2)
        }

    @Test
    fun `timeout skips both the previous paywall and a locally complete replacement during extraction`() =
        runTest(testDispatcher) {
            startPlacementReplacement()
            duringExtraction(placementContainer("wf-launch")) {
                val lookup = async { provider.resolveWorkflowForPresentation("launch", true) }
                advanceTimeBy(4_999)
                runCurrent()
                assertThat(lookup.isCompleted).isFalse()
                advanceTimeBy(1)
                runCurrent()
                assertThat(lookup.isCompleted).isTrue()
                assertThat(lookup.await()).isEqualTo(WorkflowResolution.Unavailable)
                assertThat(manager.hasInFlightRefresh).isTrue()
                assertThat(downloadAttempts).isZero()
            }
            assertThat(provider.resolveWorkflowForPresentation("launch", true))
                .isEqualTo(WorkflowResolution.Found("wf-launch"))
            verifyConfigRequests(2)
        }

    private suspend fun startPlacementReplacement() {
        manager.refreshRemoteConfig(false, "user-1", RemoteConfigFetchContext.AppStart)
        onSuccess(placementContainer("wf-old"), Date(), SignatureVerificationResult.Verified)
        provider.warm()
        assertThat(provider.resolveWorkflowForPresentation("launch", true))
            .isEqualTo(WorkflowResolution.Found("wf-old"))
        manager.refreshRemoteConfig(false, "user-1", RemoteConfigFetchContext.AppStart)
    }

    private suspend fun <T> duringExtraction(
        container: RCContainer,
        block: suspend () -> T,
    ): T {
        val element = container.contentElements.last()
        val bytes = element.decode()
        val decoding = CountDownLatch(1)
        val release = CountDownLatch(1)
        every { element.decode() } answers {
            decoding.countDown()
            check(release.await(WRITE_TIMEOUT_SECONDS, TimeUnit.SECONDS))
            bytes
        }
        val writer = thread { onSuccess(container, Date(), SignatureVerificationResult.Verified) }
        return try {
            check(decoding.await(WRITE_TIMEOUT_SECONDS, TimeUnit.SECONDS))
            check(requireNotNull(manager.committedTopicOrNull(RemoteConfigTopic.Workflows)).containsKey("wf-launch"))
            block()
        } finally {
            release.countDown()
            writer.join(TimeUnit.SECONDS.toMillis(WRITE_TIMEOUT_SECONDS))
            assertThat(writer.isAlive).isFalse()
        }
    }

    // Pause on the unrelated final blob, after the workflow and all of its UI config are on disk.
    private fun placementContainer(workflowId: String): RCContainer {
        val parts = linkedMapOf(
            "body" to JsonTools.json.encodeToString(PublishedWorkflow.serializer(), minimalWorkflow(workflowId)),
            "app" to """{"colors":{"accent":{"light":{"type":"hex","value":"#ffcc00"}}},"fonts":{}}""",
            "empty" to "{}",
            "variables" to """{"variable_compatibility_map":{},"function_compatibility_map":{}}""",
            "other" to JsonTools.json.encodeToString(PublishedWorkflow.serializer(), minimalWorkflow("other-$workflowId")),
        )
        val refs = parts.mapValues { refOf(it.value.toByteArray()) }
        val config = """
            {
              "domain":"app", "manifest":"v1.workflows:etag2", "active_topics":["workflows","ui_config"],
              "topics":{
                "workflows":{
                  "$workflowId":{"offering_identifier":"launch","blob_ref":"${refs["body"]}"},
                  "other-$workflowId":{"offering_identifier":"other","blob_ref":"${refs["other"]}"}
                },
                "ui_config":{
                  "app":{"blob_ref":"${refs["app"]}"},
                  "localizations":{"blob_ref":"${refs["empty"]}"},
                  "variable_config":{"blob_ref":"${refs["variables"]}"},
                  "custom_variables":{"blob_ref":"${refs["empty"]}"}
                }
              }
            }
        """.trimIndent()
        return containerWith(config, *parts.map { (key, value) -> refs.getValue(key) to value }.toTypedArray())
    }

    @Test
    fun `presentation from an older generation does not join a replacement refresh`() =
        runTest(testDispatcher) {
            val previousGeneration = manager.configGeneration
            sync(NO_PAYWALLS_CONFIG)
            manager.refreshRemoteConfig(false, "user-1", RemoteConfigFetchContext.AppStart)
            val waiter = async { manager.awaitInFlightRefresh(previousGeneration) }
            runCurrent()
            assertThat(waiter.isCompleted).isTrue()
            assertThat(waiter.await()).isFalse()
            assertThat(manager.hasInFlightRefresh).isTrue()
            finishPlacementRefresh()
        }

    @Test
    fun `cancelling one paywall does not cancel a second waiter when the workflows topic is absent`() =
        runTest(testDispatcher) {
            manager.refreshRemoteConfig(false, "user-1", RemoteConfigFetchContext.AppStart)
            val dismissed = async { provider.resolveWorkflowForPresentation("launch", true) }
            val next = async { provider.resolveWorkflowForPresentation("launch", true) }
            runCurrent()
            dismissed.cancelAndJoin()
            assertThat(dismissed.isCancelled).isTrue()
            assertThat(next.isCompleted).isFalse()
            assertThat(provider.resolveWorkflowForPresentation("plain", false)).isEqualTo(WorkflowResolution.Unavailable)
            finishPlacementRefresh()
            assertThat(next.await()).isEqualTo(WorkflowResolution.Found("wf-launch"))
            verifyConfigRequests(1)
        }

    @Test
    fun `no refresh for mapped or cached offerings and presentation never starts a download`() =
        runTest(testDispatcher) {
            manager.refreshRemoteConfig(false, "user-1", RemoteConfigFetchContext.AppStart)
            finishPlacementRefresh()
            val workflows = workflowManagerWithRealUiConfig()
            var delivered = 0
            workflows.onWorkflowOfferingsReady(setOf("launch"), true, false, { true }) { delivered++ }
            workflows.onWorkflowOfferingsReady(setOf("other"), false, false, { true }) { delivered++ }
            workflows.onWorkflowOfferingsReady(setOf("other"), true, false, { false }) { delivered++ }
            runCurrent()
            assertThat(delivered).isEqualTo(3)
            assertThat(provider.resolveWorkflowForPresentation("other", true)).isEqualTo(WorkflowResolution.NoWorkflow)
            verifyConfigRequests(1)
        }

    @Test
    fun `an older miss cannot force another request after a newer config commits`() = runTest(testDispatcher) {
        sync(NO_PAYWALLS_CONFIG)
        val missing = provider.checkWorkflowMappings(setOf("launch")) as WorkflowMappingCheck.Missing
        manager.refreshRemoteConfig(false, "user-1", RemoteConfigFetchContext.AppStart)
        finishPlacementRefresh()
        provider.refreshIfUnchanged(false, missing.generation)
        verifyConfigRequests(2)
    }

    @Test
    fun `a recovered placement without a prefetch flag preloads its assets once after the refresh`() =
        runTest(testDispatcher) {
            sync(NO_PAYWALLS_CONFIG)
            val warmed = mutableListOf<String>()
            val placements = WorkflowsConfigProvider(
                manager,
                currentOfferingIdProvider = { "current" },
                prewarmOfferingIdsProvider = { setOf("current", "launch") },
                onWorkflowLoaded = { id, decode -> decode(id)?.let { warmed += it.id } },
                scope = testScope,
            )
            manager.registerListener(placements)
            placements.warm()
            val workflows = workflowManagerWith(placements)
            var delivered = false
            workflows.onWorkflowOfferingsReady(setOf("launch"), true, true, { true }) { delivered = true }
            assertThat(delivered).isTrue()
            assertThat(warmed).isEmpty()
            finishPlacementRefresh()
            runCurrent()
            assertThat(warmed).containsExactly("wf-launch")
            verifyConfigRequests(2)
        }

    private fun finishPlacementRefresh() {
        val body = JsonTools.json.encodeToString(PublishedWorkflow.serializer(), minimalWorkflow("wf-launch"))
        val config = """
            {
              "domain":"app", "manifest":"v1.workflows:etag2", "active_topics":["workflows","ui_config"],
              "topics":{
                "workflows":{"wf-launch":{"offering_identifier":"launch","blob_ref":"$INLINE_REF","prefetch":false}},
                "ui_config":{}
              }
            }
        """.trimIndent()
        onSuccess(containerWith(config, INLINE_REF to body), Date(), SignatureVerificationResult.Verified)
    }

    private fun verifyConfigRequests(count: Int) {
        verify(exactly = count) {
            backend.getRemoteConfig(any(), any(), any(), any(), any(), any(), any(), any(), any())
        }
    }

    // Asset prewarming is out of scope here (covered by WorkflowManagerTest), so the manager gets a stubbed
    // ui-config provider and a no-op prewarmer.
    private fun workflowManagerWith(provider: WorkflowsConfigProvider) = WorkflowManager(
        workflowsConfigProvider = provider,
        uiConfigProvider = mockk {
            every { isWarm() } returns false
            coEvery { getUiConfig() } returns emptyUiConfig()
            coEvery { resolveUiConfig() } returns UiConfigResolution.Found(emptyUiConfig())
        },
        workflowAssetPrewarmer = mockk(relaxed = true),
        scope = testScope,
    )

    // Unlike [workflowManagerWith], this drives the REAL ui_config read path through the manager, which is where
    // the readiness gate's cold reads (and their config-request priming) actually live.
    private fun workflowManagerWithRealUiConfig() = WorkflowManager(
        workflowsConfigProvider = provider,
        uiConfigProvider = UiConfigProvider(manager, scope = testScope),
        workflowAssetPrewarmer = mockk(relaxed = true),
        scope = testScope,
    )

    private fun sync(configJson: String, vararg blobs: Pair<String, String>) {
        manager.refreshRemoteConfig(appInBackground = false, appUserID = "user-1", fetchContext = RemoteConfigFetchContext.AppStart)
        onSuccess.invoke(containerWith(configJson, *blobs), Date(), SignatureVerificationResult.Verified)
    }

    private fun minimalWorkflow(id: String) = PublishedWorkflow(
        id = id,
        displayName = "Workflow $id",
        initialStepId = "step-1",
        steps = emptyMap(),
        screens = emptyMap(),
    )

    private fun containerWith(configJson: String, vararg blobs: Pair<String, String>): RCContainer {
        val blobElements = blobs.map { (ref, json) ->
            val element = mockk<RCElement>()
            every { element.checksumBase64() } returns ref
            every { element.decode() } returns json.toByteArray()
            element
        }
        val container = mockk<RCContainer>()
        every { container.config } returns configJson.toByteArray()
        every { container.contentElements } returns blobElements
        return container
    }

    private fun fakeUrlConnectionFactory() = object : UrlConnectionFactory {
        override fun createConnection(
            url: String,
            connectTimeoutMillis: Int,
            readTimeoutMillis: Int,
            requestMethod: String,
        ): UrlConnection {
            val ref = url.substringAfterLast("/")
            downloadAttempts++
            val bytes = downloads[ref]
            if (bytes != null) {
                downloadCount++
            }
            return object : UrlConnection {
                override val responseCode: Int = if (bytes == null) {
                    HttpURLConnection.HTTP_NOT_FOUND
                } else {
                    HttpURLConnection.HTTP_OK
                }
                override val inputStream = ByteArrayInputStream(bytes ?: byteArrayOf())
                override fun disconnect() = Unit
            }
        }
    }

    private companion object {
        private val FakeBlobSourceProvider = object : RemoteConfigSourceProvider {
            override fun getCurrent(purpose: RemoteConfigSourceHandle.Purpose): RemoteConfigSourceHandle =
                RemoteConfigSourceHandle(
                    purpose = purpose,
                    source = RemoteConfigSource(url = "https://blob.test/{blob_ref}", priority = 1, weight = 1),
                    token = 0,
                )

            override fun reportUnhealthy(handle: RemoteConfigSourceHandle) = Unit

            override fun restart(purpose: RemoteConfigSourceHandle.Purpose) = Unit

            override fun restartIfExhausted(purpose: RemoteConfigSourceHandle.Purpose): Boolean = false
        }

        // A valid content-address ref for the inline path (the store checks shape, not hash, on write).
        private const val INLINE_REF = "abcdefghijklmnopqrstuvwxyz012345"

        private const val FIXED_MILLIS = 1_710_000_000_000L
        private const val WRITE_TIMEOUT_SECONDS = 5L

        // Older than the 5-minute foreground staleness window that gates read priming (see Date?.isCacheStale).
        private const val STALE_FOREGROUND_AGE_MILLIS = 6 * 60 * 1000L

        // What a project with no paywalls configured gets: both paywall topics active and committed, but empty.
        private val NO_PAYWALLS_CONFIG = """
            {
              "domain": "app",
              "manifest": "v1.workflows:etag1",
              "active_topics": ["workflows", "ui_config"],
              "topics": { "workflows": {}, "ui_config": {} }
            }
        """.trimIndent()

        /** `base64url-nopad(sha256(bytes)[0 until 24])` — the ref the workflow body hashes to. */
        private fun refOf(bytes: ByteArray): String {
            val digest = MessageDigest.getInstance("SHA-256").digest(bytes).copyOf(24)
            return Base64.encodeToString(digest, Base64.URL_SAFE or Base64.NO_PADDING or Base64.NO_WRAP)
        }
    }
}
