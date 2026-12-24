package com.revenuecat.purchases.common.workflows

import com.revenuecat.purchases.InternalRevenueCatAPI
import com.revenuecat.purchases.LogHandler
import com.revenuecat.purchases.assertErrorLog
import com.revenuecat.purchases.common.currentLogHandler
import com.revenuecat.purchases.common.remoteconfig.ConfigTopic
import com.revenuecat.purchases.common.remoteconfig.RemoteConfiguration
import com.revenuecat.purchases.common.remoteconfig.RemoteConfigManager
import com.revenuecat.purchases.common.remoteconfig.RemoteConfigTopic
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import io.mockk.mockkObject
import io.mockk.verify
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import org.assertj.core.api.Assertions.assertThat
import org.junit.After
import org.junit.Before
import org.junit.Test

@OptIn(InternalRevenueCatAPI::class)
internal class WorkflowsConfigProviderTest {

    private val manager = mockk<RemoteConfigManager>()
    private var currentOfferingId: String? = CURRENT_OFFERING
    private val provider = WorkflowsConfigProvider(manager, currentOfferingIdProvider = { currentOfferingId })

    private val originalLogHandler = currentLogHandler

    @Before
    fun setUp() {
        // Default: remote config enabled. Tests exercising the disabled manager override this to true.
        every { manager.isDisabled } returns false
        every { manager.configGeneration } returns 0
        currentLogHandler = object : LogHandler {
            override fun v(tag: String, msg: String) {}
            override fun d(tag: String, msg: String) {}
            override fun i(tag: String, msg: String) {}
            override fun w(tag: String, msg: String) {}
            override fun e(tag: String, msg: String, throwable: Throwable?) {}
        }
    }

    @After
    fun tearDown() {
        currentLogHandler = originalLogHandler
    }

    @Test
    fun `a fresh offering refreshes from a stable miss after one overlapping commit`() = runTest {
        var generation = 0
        every { manager.cacheEpoch } returns 0
        every { manager.configGeneration } answers { generation }
        coEvery { manager.committedTopicOrNull(RemoteConfigTopic.Workflows) } answers {
            if (generation == 0) generation++
            topicWith()
        }
        every { manager.refreshIfUnchanged(any(), any()) } returns Unit
        val workflows = WorkflowManager(provider, mockk(relaxed = true), mockk(), scope = this)
        val results = mutableListOf<WorkflowMappingCheck>()

        workflows.onWorkflowOfferingsReady(setOf(CURRENT_OFFERING), true, false, { true }) { results += it }
        advanceUntilIdle()

        verify(exactly = 1) { manager.refreshIfUnchanged(false, 1) }
        assertThat(results).containsExactly(WorkflowMappingCheck.Missing(1))
    }

    @Test
    fun `a retry that finds the mapping skips the repair`() = runTest {
        var generation = 0
        every { manager.cacheEpoch } returns 0
        every { manager.configGeneration } answers { generation }
        coEvery { manager.committedTopicOrNull(RemoteConfigTopic.Workflows) } answers {
            if (generation == 0) {
                generation++
                topicWith()
            } else {
                topicWith(WF_CURRENT to configItem(prefetch = false, offeringId = CURRENT_OFFERING))
            }
        }

        val result = provider.checkWorkflowMappings(setOf(CURRENT_OFFERING))

        assertThat(result).isEqualTo(WorkflowMappingCheck.UseReadinessGate)
        coVerify(exactly = 2) { manager.committedTopicOrNull(RemoteConfigTopic.Workflows) }
    }

    @Test
    fun `two interrupted reads release offerings without a third read or refresh`() = runTest {
        var generation = 0
        every { manager.cacheEpoch } returns 0
        every { manager.configGeneration } answers { generation }
        coEvery { manager.committedTopicOrNull(RemoteConfigTopic.Workflows) } answers {
            generation++
            topicWith()
        }
        val workflows = WorkflowManager(provider, mockk(relaxed = true), mockk(), scope = this)
        var delivered = 0

        workflows.onWorkflowOfferingsReady(setOf(CURRENT_OFFERING), true, false, { true }) { delivered++ }
        advanceUntilIdle()

        assertThat(delivered).isEqualTo(1)
        coVerify(exactly = 2) { manager.committedTopicOrNull(RemoteConfigTopic.Workflows) }
        coVerify(exactly = 0) { manager.awaitTopicAndPrefetchBlobsReady(any()) }
        verify(exactly = 0) { manager.refreshIfUnchanged(any(), any()) }
    }

    @Test
    fun `a retry after an account switch does not read the new user's mappings`() = runTest {
        var generation = 0
        every { manager.cacheEpoch } answers { generation }
        every { manager.configGeneration } answers { generation }
        coEvery { manager.committedTopicOrNull(RemoteConfigTopic.Workflows) } answers {
            generation++
            topicWith()
        }

        val result = provider.checkWorkflowMappings(setOf(CURRENT_OFFERING))

        assertThat(result).isEqualTo(WorkflowMappingCheck.Superseded)
        coVerify(exactly = 1) { manager.committedTopicOrNull(RemoteConfigTopic.Workflows) }
    }

    @Test
    fun `warm resolves only prefetch and current-offering workflow bodies`() = runTest {
        stubTopic()
        stubWorkflowBody(WF_PREFETCH)
        stubWorkflowBody(WF_CURRENT)

        provider.warm(generation = 0)

        coVerify(exactly = 1) { manager.blobData(RemoteConfigTopic.Workflows, WF_PREFETCH, any<(ByteArray) -> ByteArray?>()) }
        coVerify(exactly = 1) { manager.blobData(RemoteConfigTopic.Workflows, WF_CURRENT, any<(ByteArray) -> ByteArray?>()) }
        // The ineligible workflow's body is never read.
        coVerify(exactly = 0) { manager.blobData(RemoteConfigTopic.Workflows, WF_OTHER, any<(ByteArray) -> ByteArray?>()) }
        assertThat(provider.isWarmForCurrentOffering()).isTrue
    }

    @Test
    fun `workflowBlobRef uses the cached ref while the generation is unchanged`() = runTest {
        stubTopic()
        stubWorkflowBody(WF_PREFETCH)
        stubWorkflowBody(WF_CURRENT)
        provider.warm(generation = 0)
        val warmedRef = configItem(prefetch = false, offeringId = CURRENT_OFFERING).blobRef

        assertThat(provider.getWorkflow(WF_CURRENT)).isNotNull
        assertThat(provider.workflowBlobRef(WF_CURRENT)).isEqualTo(warmedRef)
        coVerify(exactly = 0) { manager.topic(RemoteConfigTopic.Workflows) }
    }

    @Test
    fun `workflowBlobRef retries when the same workflow is republished during the read`() = runTest {
        every { manager.configGeneration } returnsMany listOf(0, 1)
        coEvery { manager.topic(RemoteConfigTopic.Workflows) } returnsMany listOf(
            topicWith(WF_CURRENT to RemoteConfiguration.ConfigItem(blobRef = "original", prefetch = false)),
            topicWith(WF_CURRENT to RemoteConfiguration.ConfigItem(blobRef = "republished", prefetch = false)),
        )

        assertThat(provider.workflowBlobRef(WF_CURRENT)).isEqualTo("republished")
    }

    @Test
    fun `workflowIds include workflows that claim no offering`() = runTest {
        coEvery { manager.topic(RemoteConfigTopic.Workflows) } returns topicWith(
            WF_CURRENT to configItem(prefetch = false, offeringId = CURRENT_OFFERING),
            WF_PREFETCH to configItem(prefetch = true, offeringId = null),
        )

        assertThat(provider.workflowIds()).containsExactlyInAnyOrder(WF_CURRENT, WF_PREFETCH)
    }

    @Test
    fun `workflowBlobRef falls back to the topic when nothing is cached`() = runTest {
        coEvery { manager.topic(RemoteConfigTopic.Workflows) } returns topicWith(
            WF_CURRENT to RemoteConfiguration.ConfigItem(blobRef = "ref-from-topic", prefetch = false),
        )

        assertThat(provider.workflowBlobRef(WF_CURRENT)).isEqualTo("ref-from-topic")
    }

    @Test
    fun `getWorkflow returns a warmed workflow from memory without re-reading`() = runTest {
        stubTopic()
        stubWorkflowBody(WF_PREFETCH)
        stubWorkflowBody(WF_CURRENT)
        provider.warm(generation = 0)

        val workflow = provider.getWorkflow(WF_CURRENT)

        assertThat(workflow).isNotNull
        // Only the one read during warm; the memory-first getWorkflow did not touch the config layer again.
        coVerify(exactly = 1) { manager.blobData(RemoteConfigTopic.Workflows, WF_CURRENT, any<(ByteArray) -> ByteArray?>()) }
    }

    @Test
    fun `warm pre-loads bytes but defers the decode until the first getWorkflow, then retains it`() = runTest {
        mockkObject(WorkflowJsonParser) {
            stubTopic()
            stubWorkflowBody(WF_PREFETCH)
            stubWorkflowBody(WF_CURRENT)

            provider.warm(generation = 0)
            // Bytes are in memory (the offering is warm), but nothing has been decoded yet.
            assertThat(provider.isWarmForCurrentOffering()).isTrue
            verify(exactly = 0) { WorkflowJsonParser.parsePublishedWorkflow(any()) }

            assertThat(provider.getWorkflow(WF_CURRENT)).isNotNull
            verify(exactly = 1) { WorkflowJsonParser.parsePublishedWorkflow(any()) }

            // A second read is served from the retained decode, not re-parsed.
            assertThat(provider.getWorkflow(WF_CURRENT)).isNotNull
            verify(exactly = 1) { WorkflowJsonParser.parsePublishedWorkflow(any()) }
        }
    }

    @Test
    fun `a malformed workflow body warms as bytes but reads back null`() = runTest {
        stubTopic()
        stubWorkflowBody(WF_PREFETCH)
        // WF_CURRENT's body resolves but is not valid PublishedWorkflow JSON.
        coEvery {
            manager.blobData(RemoteConfigTopic.Workflows, WF_CURRENT, any<(ByteArray) -> ByteArray?>())
        } answers { thirdArg<(ByteArray) -> ByteArray?>().invoke("not a workflow".toByteArray()) }

        provider.warm(generation = 0)

        // The body was cached (bytes resolved), so the gate treats the current offering as warm...
        assertThat(provider.isWarmForCurrentOffering()).isTrue
        // ...but the deferred decode fails synchronously on read, surfacing as null (no warm-time exclusion).
        assertThat(provider.getWorkflow(WF_CURRENT)).isNull()
    }

    @Test
    fun `workflowIdForOfferingId resolves from memory without reading the topic`() = runTest {
        stubTopic()
        stubWorkflowBody(WF_PREFETCH)
        stubWorkflowBody(WF_CURRENT)
        provider.warm(generation = 0)

        assertThat(provider.workflowIdForOfferingId(CURRENT_OFFERING)).isEqualTo(WF_CURRENT)
        // Even the ineligible workflow's offering mapping is cached (metadata is cheap).
        assertThat(provider.workflowIdForOfferingId(OTHER_OFFERING)).isEqualTo(WF_OTHER)
        // A strict mock: manager.topic() is never stubbed, so a cache miss would throw. It doesn't → memory hit.
        coVerify(exactly = 0) { manager.topic(RemoteConfigTopic.Workflows) }
    }

    @Test
    fun `workflowIdForOfferingId returns null from the warm cache for a non-offering id without reading the topic`() =
        runTest {
            // Regression: WorkflowManager.getWorkflow re-resolves with a workflow id (not an offering id). When
            // warm, that must return null from the complete cached map, NOT fall through to manager.topic() and
            // suspend — which would reintroduce a one-frame loading flash on an otherwise-warm render.
            stubTopic()
            stubWorkflowBody(WF_PREFETCH)
            stubWorkflowBody(WF_CURRENT)
            provider.warm(generation = 0)

            assertThat(provider.workflowIdForOfferingId(WF_CURRENT)).isNull()
            coVerify(exactly = 0) { manager.topic(RemoteConfigTopic.Workflows) }
        }

    @Test
    fun `warm is a no-op and never reads bodies when the workflows topic is not committed`() = runTest {
        coEvery { manager.committedTopicOrNull(RemoteConfigTopic.Workflows) } returns null

        provider.warm(generation = 0)

        assertThat(provider.isWarmForCurrentOffering()).isFalse
        coVerify(exactly = 0) {
            manager.blobData(RemoteConfigTopic.Workflows, any(), any<(ByteArray) -> ByteArray?>())
        }
    }

    @Test
    fun `warm(generation) never triggers a sync`() = runTest {
        // The commit/init overload must stay a pure read: a strict mock would throw if it touched the
        // sync-triggering path, but assert it explicitly to lock the contract in.
        stubTopic()
        stubWorkflowBody(WF_PREFETCH)
        stubWorkflowBody(WF_CURRENT)

        provider.warm(generation = 0)

        coVerify(exactly = 0) { manager.awaitTopicAndPrefetchBlobsReady(any()) }
    }

    @Test
    fun `no-arg warm triggers a sync for an uncommitted topic, then warms from the freshly committed config`() =
        runTest {
            // Regression: the gate's no-arg warm() must be able to force a /v1/config sync. onPaywallConfigReady
            // primes the sync via getUiConfig() only on a COLD ui_config cache; when ui_config is already warm it
            // short-circuits, so the workflows step is the only thing left that can sync. A pure
            // committedTopicOrNull read (the old warm()) would see the not-yet-committed topic, no-op, and let the
            // offerings gate fire without workflows ready — reintroducing the loading flash at render time.
            every { manager.configGeneration } returns 0
            var synced = false
            coEvery { manager.committedTopicOrNull(RemoteConfigTopic.Workflows) } answers {
                if (synced) {
                    topicWith(
                        WF_PREFETCH to configItem(prefetch = true, offeringId = null),
                        WF_CURRENT to configItem(prefetch = false, offeringId = CURRENT_OFFERING),
                    )
                } else {
                    null
                }
            }
            // The sync is what commits the topic.
            coEvery { manager.awaitTopicAndPrefetchBlobsReady(RemoteConfigTopic.Workflows) } answers {
                synced = true
                null
            }
            stubWorkflowBody(WF_PREFETCH)
            stubWorkflowBody(WF_CURRENT)

            provider.warm()

            coVerify(exactly = 1) { manager.awaitTopicAndPrefetchBlobsReady(RemoteConfigTopic.Workflows) }
            assertThat(provider.isWarmForCurrentOffering()).isTrue
        }

    @Test
    fun `isWarmForCurrentOffering is false when the current offering changes to an uncached workflow`() = runTest {
        stubTopic()
        stubWorkflowBody(WF_PREFETCH)
        stubWorkflowBody(WF_CURRENT)
        provider.warm(generation = 0)
        assertThat(provider.isWarmForCurrentOffering()).isTrue

        // The current offering switches to one whose workflow was not eligible (so its body was not cached).
        currentOfferingId = OTHER_OFFERING

        assertThat(provider.isWarmForCurrentOffering()).isFalse
    }

    @Test
    fun `onConfigInvalidated drops the cache`() = runTest {
        stubTopic()
        stubWorkflowBody(WF_PREFETCH)
        stubWorkflowBody(WF_CURRENT)
        provider.warm(generation = 0)
        assertThat(provider.isWarmForCurrentOffering()).isTrue

        provider.onConfigInvalidated(generation = 1)

        assertThat(provider.isWarmForCurrentOffering()).isFalse
    }

    @Test
    fun `a lower-generation warm does not clobber a higher-generation value`() = runTest {
        stubTopic()
        stubWorkflowBody(WF_PREFETCH)
        stubWorkflowBody(WF_CURRENT)

        provider.warm(generation = 5)
        val higher = provider.getWorkflow(WF_CURRENT)

        provider.warm(generation = 2)

        assertThat(provider.getWorkflow(WF_CURRENT)).isSameAs(higher)
    }

    @Test
    fun `getWorkflow cold miss returns the resolved workflow when the generation is unchanged`() = runTest {
        every { manager.configGeneration } returns 0
        stubWorkflowBody(WF_CURRENT)

        assertThat(provider.getWorkflow(WF_CURRENT)).isNotNull
    }

    @Test
    fun `getWorkflow re-resolves once and serves the fresh body when the config changes during the read`() =
        runTest {
            every { manager.configGeneration } returnsMany listOf(0, 1)
            stubWorkflowBody(WF_CURRENT)

            assertThat(provider.getWorkflow(WF_CURRENT)).isNotNull
            coVerify(exactly = 2) {
                manager.blobData(RemoteConfigTopic.Workflows, WF_CURRENT, any<(ByteArray) -> ByteArray?>())
            }
        }

    @Test
    fun `getWorkflow does not serve a body resolved before a concurrent newer invalidation`() = runTest {
        // Cold read snapshots generation 0, then an identity-change invalidation at a newer generation lands
        // while the body is being resolved (and the config keeps moving during the retry). Those bodies may
        // belong to the previous user, so they must not be served.
        every { manager.configGeneration } returnsMany listOf(0, 5, 5, 6)
        val body = workflowJson(WF_CURRENT).toByteArray()
        coEvery {
            manager.blobData(RemoteConfigTopic.Workflows, WF_CURRENT, any<(ByteArray) -> ByteArray?>())
        } answers {
            provider.onConfigInvalidated(generation = 5)
            thirdArg<(ByteArray) -> ByteArray?>().invoke(body)
        }

        assertThat(provider.getWorkflow(WF_CURRENT)).isNull()
    }

    @Test
    fun `workflowIdForOfferingId cold miss returns the resolved id when the generation is unchanged`() = runTest {
        every { manager.configGeneration } returns 0
        coEvery { manager.topic(RemoteConfigTopic.Workflows) } returns topicWith(
            WF_CURRENT to configItem(prefetch = false, offeringId = CURRENT_OFFERING),
        )

        assertThat(provider.workflowIdForOfferingId(CURRENT_OFFERING)).isEqualTo(WF_CURRENT)
    }

    @Test
    fun `workflowIdForOfferingId re-resolves once when the config changes during the read`() = runTest {
        every { manager.configGeneration } returnsMany listOf(0, 1)
        coEvery { manager.topic(RemoteConfigTopic.Workflows) } returns topicWith(
            WF_CURRENT to configItem(prefetch = false, offeringId = CURRENT_OFFERING),
        )

        assertThat(provider.workflowIdForOfferingId(CURRENT_OFFERING)).isEqualTo(WF_CURRENT)
        coVerify(exactly = 2) { manager.topic(RemoteConfigTopic.Workflows) }
    }

    @Test
    fun `workflowIdForOfferingId does not serve an id resolved before a concurrent newer invalidation`() = runTest {
        every { manager.configGeneration } returnsMany listOf(0, 5, 5, 6)
        coEvery { manager.topic(RemoteConfigTopic.Workflows) } answers {
            provider.onConfigInvalidated(generation = 5)
            topicWith(WF_CURRENT to configItem(prefetch = false, offeringId = CURRENT_OFFERING))
        }

        assertThat(provider.workflowIdForOfferingId(CURRENT_OFFERING)).isNull()
    }

    @Test
    fun `presentation rechecks disk when a write fails before the lookup can join the refresh`() = runTest {
        every { manager.cacheEpoch } returns 0
        every { manager.isPersisting(0) } returnsMany listOf(true, false)
        coEvery { manager.awaitInFlightRefresh(0) } returns false
        coEvery { manager.presentationTopic(RemoteConfigTopic.Workflows) } returns topicWith(
            WF_CURRENT to configItem(prefetch = false, offeringId = CURRENT_OFFERING),
        )

        val result = provider.resolveWorkflowForPresentation(CURRENT_OFFERING, waitForRefreshOnMiss = true)

        assertThat(result).isEqualTo(WorkflowResolution.Found(WF_CURRENT))
        coVerify(exactly = 1) { manager.presentationTopic(RemoteConfigTopic.Workflows) }
    }

    @Test
    fun `resolveWorkflow returns Found when the topic maps the offering to a workflow`() = runTest {
        every { manager.configGeneration } returns 0
        coEvery { manager.topic(RemoteConfigTopic.Workflows) } returns topicWith(
            WF_CURRENT to configItem(prefetch = false, offeringId = CURRENT_OFFERING),
        )

        assertThat(provider.resolveWorkflow(CURRENT_OFFERING))
            .isEqualTo(WorkflowResolution.Found(WF_CURRENT))
    }

    @Test
    fun `resolveWorkflow returns NoWorkflow when the topic is readable but has no mapping`() = runTest {
        every { manager.configGeneration } returns 0
        coEvery { manager.topic(RemoteConfigTopic.Workflows) } returns topicWith(
            WF_CURRENT to configItem(prefetch = false, offeringId = CURRENT_OFFERING),
        )

        // The topic committed fine; this offering simply has no workflow, so it is workflowless (not unknown).
        assertThat(provider.resolveWorkflow(OTHER_OFFERING)).isEqualTo(WorkflowResolution.NoWorkflow)
    }

    @Test
    fun `resolveWorkflow returns Unavailable with an error log when the manager is disabled`() {
        every { manager.configGeneration } returns 0
        coEvery { manager.topic(RemoteConfigTopic.Workflows) } returns null
        every { manager.isDisabled } returns true

        assertErrorLog(
            "Workflows are unavailable: remote config is disabled for this SDK configuration.",
        ) {
            runTest {
                assertThat(provider.resolveWorkflow(CURRENT_OFFERING)).isEqualTo(WorkflowResolution.Unavailable)
            }
        }
        // The topic is never read: the gate short-circuits before any config access.
        coVerify(exactly = 0) { manager.topic(any()) }
    }

    @Test
    fun `resolveWorkflow returns Unavailable when the topic cannot be read`() =
        runTest {
            every { manager.configGeneration } returns 0
            coEvery { manager.topic(RemoteConfigTopic.Workflows) } returns null
            // A transient failure: the caller falls back to the offering's default paywall.
            every { manager.isDisabled } returns false

            assertThat(provider.resolveWorkflow(CURRENT_OFFERING)).isEqualTo(WorkflowResolution.Unavailable)
        }

    @Test
    fun `warm does not announce a workflow outside the prewarm set`() = runTest {
        var announcedId: String? = null
        val providerWithListener = WorkflowsConfigProvider(
            manager,
            currentOfferingIdProvider = { currentOfferingId },
            onWorkflowLoaded = { workflowId, _ -> announcedId = workflowId },
            scope = CoroutineScope(UnconfinedTestDispatcher(testScheduler)),
        )
        stubTopic()
        stubWorkflowBody(WF_PREFETCH)
        stubWorkflowBody(WF_CURRENT)

        providerWithListener.warm(generation = 0)

        // WF_PREFETCH's bytes are cached, but it sits behind no offering this customer could be served.
        assertThat(announcedId).isEqualTo(WF_CURRENT)
    }

    // A project using placements gets one current offering per placement, and each can have its own workflow.
    @Test
    fun `warm announces the workflow behind every offering in the prewarm set`() = runTest {
        val announced = mutableListOf<String>()
        val providerWithListener = WorkflowsConfigProvider(
            manager,
            currentOfferingIdProvider = { currentOfferingId },
            prewarmOfferingIdsProvider = { setOf(CURRENT_OFFERING, OTHER_OFFERING) },
            onWorkflowLoaded = { workflowId, _ -> announced += workflowId },
            scope = CoroutineScope(UnconfinedTestDispatcher(testScheduler)),
        )
        stubTopic()
        stubWorkflowBody(WF_PREFETCH)
        stubWorkflowBody(WF_CURRENT)
        stubWorkflowBody(WF_OTHER)

        providerWithListener.warm(generation = 0)

        assertThat(announced).containsExactlyInAnyOrder(WF_CURRENT, WF_OTHER)
    }

    @Test
    fun `a queued preload skips a placement that has been removed since the refresh`() = runTest {
        var targets = setOf(OTHER_OFFERING)
        var load: (suspend () -> PublishedWorkflow?)? = null
        val placements = WorkflowsConfigProvider(
            manager,
            currentOfferingIdProvider = { currentOfferingId },
            prewarmOfferingIdsProvider = { targets },
            onWorkflowLoaded = { id, decode -> load = { decode(id) } },
            scope = CoroutineScope(UnconfinedTestDispatcher(testScheduler)),
        )
        stubTopic()
        stubWorkflowBody(WF_PREFETCH)
        stubWorkflowBody(WF_CURRENT)
        stubWorkflowBody(WF_OTHER)
        placements.warm(generation = 0)
        targets = emptySet()
        assertThat(requireNotNull(load).invoke()).isNull()
        coVerify(exactly = 0) {
            manager.blobData(RemoteConfigTopic.Workflows, WF_OTHER, any<(ByteArray) -> ByteArray?>())
        }
    }

    @Test
    fun `a placement change while the workflow body loads skips preloading its assets`() = runTest {
        var targets = setOf(OTHER_OFFERING)
        val body = CompletableDeferred<ByteArray>()
        val result = CompletableDeferred<PublishedWorkflow?>()
        val placements = WorkflowsConfigProvider(
            manager,
            currentOfferingIdProvider = { currentOfferingId },
            prewarmOfferingIdsProvider = { targets },
            onWorkflowLoaded = { id, decode -> result.complete(decode(id)) },
            scope = this,
        )
        stubTopic()
        stubWorkflowBody(WF_PREFETCH)
        stubWorkflowBody(WF_CURRENT)
        coEvery {
            manager.blobData(RemoteConfigTopic.Workflows, WF_OTHER, any<(ByteArray) -> ByteArray?>())
        } coAnswers {
            thirdArg<(ByteArray) -> ByteArray?>().invoke(body.await())
        }

        placements.warm(generation = 0)
        runCurrent()
        coVerify(exactly = 1) {
            manager.blobData(RemoteConfigTopic.Workflows, WF_OTHER, any<(ByteArray) -> ByteArray?>())
        }
        assertThat(result.isCompleted).isFalse()

        targets = setOf(CURRENT_OFFERING)
        body.complete(workflowJson(WF_OTHER).toByteArray())
        assertThat(result.await()).isNull()
    }

    @Test
    fun `warm announces each workflow once when the current offering is also in the prewarm set`() = runTest {
        val announced = mutableListOf<String>()
        val providerWithListener = WorkflowsConfigProvider(
            manager,
            currentOfferingIdProvider = { currentOfferingId },
            prewarmOfferingIdsProvider = { setOf(CURRENT_OFFERING) },
            onWorkflowLoaded = { workflowId, _ -> announced += workflowId },
            scope = CoroutineScope(UnconfinedTestDispatcher(testScheduler)),
        )
        stubTopic()
        stubWorkflowBody(WF_PREFETCH)
        stubWorkflowBody(WF_CURRENT)

        providerWithListener.warm(generation = 0)

        assertThat(announced).containsExactly(WF_CURRENT)
    }

    @Test
    fun `warm notifies onWorkflowLoaded even when the workflow body was not byte-warmed`() = runTest {
        var announcedId: String? = null
        val providerWithListener = WorkflowsConfigProvider(
            manager,
            currentOfferingIdProvider = { currentOfferingId },
            onWorkflowLoaded = { workflowId, _ -> announcedId = workflowId },
            scope = CoroutineScope(UnconfinedTestDispatcher(testScheduler)),
        )
        stubTopic()
        stubWorkflowBody(WF_PREFETCH)
        // The current offering's workflow body isn't ready during the parallel preload (e.g. its prefetch blob
        // hasn't landed), so it is dropped from the byte-warm cache...
        coEvery {
            manager.blobData(RemoteConfigTopic.Workflows, WF_CURRENT, any<(ByteArray) -> ByteArray?>())
        } returns null

        providerWithListener.warm(generation = 0)

        // ...but it must still be announced for asset prewarming — resolveWorkflowBody fetches the body on demand,
        // so gating on the byte-warm cache would drop it purely on preload timing.
        assertThat(announcedId).isEqualTo(WF_CURRENT)
    }

    // Cold start: warm() runs before the offerings response, so it has no current offering to announce.
    @Test
    fun `prewarmOfferingAssets announces once the offering is known after a warm that had none`() = runTest {
        var announcedId: String? = null
        currentOfferingId = null
        val providerWithListener = WorkflowsConfigProvider(
            manager,
            currentOfferingIdProvider = { currentOfferingId },
            onWorkflowLoaded = { workflowId, _ -> announcedId = workflowId },
            scope = CoroutineScope(UnconfinedTestDispatcher(testScheduler)),
        )
        stubTopic()
        stubWorkflowBody(WF_PREFETCH)
        stubWorkflowBody(WF_CURRENT)

        providerWithListener.warm(generation = 0)
        assertThat(announcedId).isNull()
        // Bytes are warm, so the guards would now short-circuit any further warm().
        assertThat(providerWithListener.isWarmForCurrentOffering()).isTrue

        currentOfferingId = CURRENT_OFFERING
        providerWithListener.prewarmOfferingAssets()

        assertThat(announcedId).isEqualTo(WF_CURRENT)
    }

    @Test
    fun `prewarmOfferingAssets does not announce when nothing has been warmed yet`() = runTest {
        var announced = false
        val providerWithListener = WorkflowsConfigProvider(
            manager,
            currentOfferingIdProvider = { currentOfferingId },
            onWorkflowLoaded = { _, _ -> announced = true },
            scope = CoroutineScope(UnconfinedTestDispatcher(testScheduler)),
        )

        providerWithListener.prewarmOfferingAssets()

        assertThat(announced).isFalse
    }

    @Test
    fun `warm runs at most four onWorkflowLoaded calls at a time`() = runTest {
        val offeringIds = (1..10).map { "offering_$it" }
        val announced = mutableListOf<String>()
        var inFlight = 0
        var maxInFlight = 0
        val providerWithListener = WorkflowsConfigProvider(
            manager,
            currentOfferingIdProvider = { currentOfferingId },
            prewarmOfferingIdsProvider = { offeringIds.toSet() },
            onWorkflowLoaded = { workflowId, _ ->
                inFlight++
                maxInFlight = maxOf(maxInFlight, inFlight)
                delay(10)
                inFlight--
                announced += workflowId
            },
            scope = CoroutineScope(StandardTestDispatcher(testScheduler)),
        )
        coEvery { manager.committedTopicOrNull(RemoteConfigTopic.Workflows) } returns topicWith(
            *offeringIds.map { "wf_$it" to configItem(prefetch = false, offeringId = it) }.toTypedArray(),
        )

        providerWithListener.warm(generation = 0)
        advanceUntilIdle()

        assertThat(maxInFlight).isEqualTo(4)
        assertThat(announced).containsExactlyInAnyOrderElementsOf(offeringIds.map { "wf_$it" })
    }

    @Test
    fun `warm does not notify onWorkflowLoaded when the current offering has no workflow`() = runTest {
        var announced = false
        currentOfferingId = "offering_without_workflow"
        val providerWithListener = WorkflowsConfigProvider(
            manager,
            currentOfferingIdProvider = { currentOfferingId },
            onWorkflowLoaded = { _, _ -> announced = true },
            scope = CoroutineScope(UnconfinedTestDispatcher(testScheduler)),
        )
        stubTopic()
        stubWorkflowBody(WF_PREFETCH)

        providerWithListener.warm(generation = 0)

        assertThat(announced).isFalse
    }

    private fun stubTopic() {
        coEvery { manager.committedTopicOrNull(RemoteConfigTopic.Workflows) } returns topicWith(
            WF_PREFETCH to configItem(prefetch = true, offeringId = null),
            WF_CURRENT to configItem(prefetch = false, offeringId = CURRENT_OFFERING),
            WF_OTHER to configItem(prefetch = false, offeringId = OTHER_OFFERING),
        )
    }

    private fun stubWorkflowBody(workflowId: String) {
        val body = workflowJson(workflowId).toByteArray()
        coEvery {
            manager.blobData(RemoteConfigTopic.Workflows, workflowId, any<(ByteArray) -> ByteArray?>())
        } answers {
            thirdArg<(ByteArray) -> ByteArray?>().invoke(body)
        }
    }

    private fun topicWith(vararg items: Pair<String, RemoteConfiguration.ConfigItem>): ConfigTopic =
        ConfigTopic(linkedMapOf(*items))

    private fun configItem(prefetch: Boolean, offeringId: String?): RemoteConfiguration.ConfigItem =
        RemoteConfiguration.ConfigItem(
            blobRef = "ref-${offeringId ?: "none"}-$prefetch",
            prefetch = prefetch,
            metadata = offeringId?.let { buildJsonObject { put("offering_identifier", it) } } ?: JsonObject(emptyMap()),
        )

    private fun workflowJson(id: String): String =
        """{"id":"$id","display_name":"Workflow $id","initial_step_id":"step-1","steps":{},"screens":{}}"""

    private companion object {
        private const val CURRENT_OFFERING = "current_off"
        private const val OTHER_OFFERING = "other_off"
        private const val WF_PREFETCH = "wf_prefetch"
        private const val WF_CURRENT = "wf_current"
        private const val WF_OTHER = "wf_other"
    }
}
