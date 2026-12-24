@file:OptIn(InternalRevenueCatAPI::class)

package com.revenuecat.purchases.common.workflows

import com.revenuecat.purchases.InternalRevenueCatAPI
import com.revenuecat.purchases.common.debugLog
import com.revenuecat.purchases.common.errorLog
import com.revenuecat.purchases.common.remoteconfig.ConfigTopic
import com.revenuecat.purchases.common.remoteconfig.GenerationGuardedCache
import com.revenuecat.purchases.common.remoteconfig.RemoteConfigCommitListener
import com.revenuecat.purchases.common.remoteconfig.RemoteConfigManager
import com.revenuecat.purchases.common.remoteconfig.RemoteConfigTopic
import com.revenuecat.purchases.common.remoteconfig.readConsistent
import com.revenuecat.purchases.common.verboseLog
import com.revenuecat.purchases.common.warnLog
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.cancel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlin.time.Duration.Companion.seconds

/**
 * The topic-specific front door for workflows — the config-endpoint replacement for `WorkflowManager`'s read
 * path. It knows only the `workflows` topic, that an item's `offering_identifier` lives in its inline
 * content, and how to parse a [PublishedWorkflow]. Everything else — reading metadata, waiting on an in-flight
 * sync, resolving inline vs `blob_ref`, downloading and reading the body — it delegates to [RemoteConfigManager]
 * through `topic()` / `blobData()`. It never sees the blob store, the fetcher, or the disk cache.
 *
 * On top of the on-demand suspend reads it keeps a small in-memory cache so a paywall render can read a workflow
 * without a disk + JSON hop: [getWorkflow] and [workflowIdForOfferingId] are **memory-first** — a cache hit
 * returns synchronously (the suspend fn never actually suspends, so it resumes on the caller's thread with no
 * dispatch), and only a miss touches [RemoteConfigManager]. To keep memory low the cache holds the **raw workflow
 * body bytes**, not the decoded [PublishedWorkflow] graph (which retains an entire paywall component tree +
 * localizations per screen); the decode is deferred behind a [Lazy] and runs on first [getWorkflow] access, on
 * the caller's (main) thread, and is retained thereafter — mirroring `Offering.PaywallComponents`. Only workflows
 * worth holding are cached: an item flagged `prefetch`, or the one associated with the current offering (its
 * `offering_identifier` equals [currentOfferingIdProvider]'s value). The full `offering_identifier -> workflowId`
 * map (metadata only) is cached for every offering. Both are re-warmed on every config commit and dropped on
 * identity change / disable, guarded by [RemoteConfigManager.configGeneration] (store-if-newer) so a slower disk
 * warm never clobbers a fresher network commit.
 */
@Suppress("TooManyFunctions")
internal class WorkflowsConfigProvider(
    private val manager: RemoteConfigManager,
    private val currentOfferingIdProvider: () -> String? = { null },
    private val prewarmOfferingIdsProvider: () -> Set<String> = { setOfNotNull(currentOfferingIdProvider()) },
    // transientDecode must not populate the retained decode cache: the workflows cache stays raw-bytes-only.
    private val onWorkflowLoaded: (
        suspend (workflowId: String, transientDecode: suspend (String) -> PublishedWorkflow?) -> Unit
    )? = null,
    private val scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.IO),
) : RemoteConfigCommitListener {

    private class Cached(
        // Raw body bytes per workflow, decoded lazily (on first access, on the caller's thread) and retained.
        val workflows: Map<String, Lazy<PublishedWorkflow?>>,
        val offeringToWorkflowId: Map<String, String>,
        // Captured in the same pass as the bodies so a cached body and its ref cannot come from
        // different generations.
        val workflowBlobRefs: Map<String, String>,
    )

    private val cache = GenerationGuardedCache<Cached>()

    // Each prewarm fully decodes a workflow body; left unbounded, one launch per prewarm offering can saturate
    // the CPU and starve the main thread (reported as ANRs).
    private val prewarmPermits = Semaphore(MAX_CONCURRENT_PREWARM_LOADS)

    /**
     * Whether the in-memory cache already holds what the current offering's paywall needs, so the offerings
     * readiness gate can deliver synchronously. True when the cache is populated and either there is no current
     * offering, the current offering has no workflow mapping (legacy/embedded paywall), or its body is in memory
     * (ready to decode synchronously on read).
     */
    fun isWarmForCurrentOffering(): Boolean {
        val cached = cache.cached ?: return false
        val workflowId = currentOfferingIdProvider()?.let { cached.offeringToWorkflowId[it] }
        // "Has the body in memory" — the decode is deferred, so this never forces a parse.
        return workflowId == null || cached.workflows.containsKey(workflowId)
    }

    /**
     * Resolves an offering to its workflow through the `/v1/config` workflows topic, distinguishing a genuinely
     * workflowless offering ([WorkflowResolution.NoWorkflow]) from a topic that could not be read
     * ([WorkflowResolution.Unavailable]). Memory-first: a warm cache resolves synchronously; only a miss reads the
     * topic (which may trigger a sync).
     */
    @Suppress("ReturnCount")
    suspend fun resolveWorkflow(offeringId: String): WorkflowResolution {
        // Workflows are never resolved with remote config off (customEntitlementComputation), so a call here is
        // a wiring bug worth surfacing rather than a state to recover from.
        if (manager.isDisabled) {
            errorLog { "Workflows are unavailable: remote config is disabled for this SDK configuration." }
            return WorkflowResolution.Unavailable
        }
        cache.cached?.let { cached ->
            return cached.offeringToWorkflowId[offeringId]?.let { WorkflowResolution.Found(it) }
                ?: WorkflowResolution.NoWorkflow
        }
        // Superseded on both attempts: an id resolved against a generation that moved may belong to the previous
        // user, and there is nothing trustworthy to serve. Callers treat Unavailable as "fall back to the
        // offering's default paywall".
        return manager.readConsistent(what = { "the workflow for offering '$offeringId'" }) { _ ->
            resolveMapping(offeringId, manager.topic(RemoteConfigTopic.Workflows))
        } ?: WorkflowResolution.Unavailable
    }

    /**
     * If no workflow is found and [waitForRefreshOnMiss] is true, wait for an in-flight config refresh
     * within the presentation timeout. This lookup never starts a refresh.
     */
    suspend fun resolveWorkflowForPresentation(offeringId: String, waitForRefreshOnMiss: Boolean): WorkflowResolution {
        if (manager.isDisabled) return WorkflowResolution.Unavailable
        val epoch = manager.cacheEpoch
        val generation = manager.configGeneration
        // A timeout ends this presentation's lookup, even if a replacement is already partly on disk.
        val result = withTimeoutOrNull(PRESENTATION_TIMEOUT) {
            val initial = committedMapping(offeringId, generation)
            if (waitForRefreshOnMiss && initial !is WorkflowResolution.Found) {
                manager.awaitInFlightRefresh(generation)
            }
            // A failed write leaves the generation unchanged. If the write blocked the first read,
            // read the saved mapping now, within the original presentation timeout.
            if (generation == manager.configGeneration && initial != null) {
                initial
            } else {
                // A commit can precede its asynchronous memory warm.
                manager.readConsistent(what = { "the refreshed workflow for '$offeringId'" }) {
                    committedMapping(offeringId, it)
                }
            }
        }
        return result?.takeIf { epoch == manager.cacheEpoch } ?: WorkflowResolution.Unavailable
    }

    /** Null means a write prevented a stable read. An absent topic resolves to [WorkflowResolution.Unavailable]. */
    private suspend fun committedMapping(offeringId: String, generation: Int): WorkflowResolution? {
        if (manager.isPersisting(generation)) return null
        val cached = cache.cachedAtOrAbove(generation)
        val saved = if (cached == null) manager.presentationTopic(RemoteConfigTopic.Workflows) else null
        // A write can start during a cold read. Wait for the commit before using either mapping.
        return when {
            manager.isPersisting(generation) -> null
            cached != null -> cached.offeringToWorkflowId[offeringId]?.let { WorkflowResolution.Found(it) }
                ?: WorkflowResolution.NoWorkflow
            else -> resolveMapping(offeringId, saved)
        }
    }

    private fun resolveMapping(offeringId: String, topic: ConfigTopic?): WorkflowResolution {
        if (topic == null) {
            verboseLog { "Workflows topic unavailable resolving offering '$offeringId'" }
            return WorkflowResolution.Unavailable
        }
        val matches = topic.entries.filter { (_, item) ->
            item.metadata.stringOrNull(KEY_OFFERING_IDENTIFIER) == offeringId
        }
        if (matches.size > 1) {
            warnLog { "Duplicate offering_identifier '$offeringId' in workflows topic: ${matches.map { it.key }}" }
        }
        val id = matches.lastOrNull()?.key
        verboseLog {
            if (id == null) {
                "No workflow found for offering '$offeringId'"
            } else {
                "Resolved offering '$offeringId' to workflow '$id'"
            }
        }
        return id?.let { WorkflowResolution.Found(it) } ?: WorkflowResolution.NoWorkflow
    }

    val hasInFlightRefresh: Boolean get() = manager.hasInFlightRefresh

    /** Retry once on a config commit, but never check another user's mappings. */
    suspend fun checkWorkflowMappings(offeringIds: Set<String>): WorkflowMappingCheck {
        val epoch = manager.cacheEpoch
        return manager.readConsistent(what = { "workflow mappings" }) { generation ->
            if (manager.cacheEpoch != epoch) return@readConsistent WorkflowMappingCheck.Superseded
            val mapped = committedOfferingIds(generation)
            when {
                mapped == null && manager.hasInFlightRefresh -> WorkflowMappingCheck.InitialSync
                mapped == null || mapped.containsAll(offeringIds) -> WorkflowMappingCheck.UseReadinessGate
                else -> WorkflowMappingCheck.Missing(generation)
            }
        } ?: WorkflowMappingCheck.Superseded
    }

    /** Null means there is no committed config yet. A config without workflows maps no offerings. */
    private suspend fun committedOfferingIds(generation: Int): Set<String>? {
        cache.cachedAtOrAbove(generation)?.let { return it.offeringToWorkflowId.keys }
        val topic = manager.committedTopicOrNull(RemoteConfigTopic.Workflows)
        return if (topic != null || manager.hasCommittedConfig()) topic.mappedOfferingIds() else null
    }

    fun refreshIfUnchanged(appInBackground: Boolean, generation: Int) {
        manager.refreshIfUnchanged(appInBackground, generation)
    }

    /** The resolved workflow id for [offeringId], or `null` when none is mapped or the topic is unavailable. */
    suspend fun workflowIdForOfferingId(offeringId: String): String? =
        (resolveWorkflow(offeringId) as? WorkflowResolution.Found)?.workflowId

    /**
     * Every workflow in the `workflows` topic, including ones that claim no offering and so are unreachable
     * through [workflowIdForOfferingId]. Empty when the topic is unavailable.
     */
    suspend fun workflowIds(): List<String> =
        manager.topic(RemoteConfigTopic.Workflows)?.keys?.sorted().orEmpty()

    suspend fun workflowBlobRef(workflowId: String): String? =
        manager.readConsistent(what = { "blob reference for workflow '$workflowId'" }) { generation ->
            cache.cachedAtOrAbove(generation)?.workflowBlobRefs?.get(workflowId)
                ?: manager.topic(RemoteConfigTopic.Workflows)?.get(workflowId)?.blobRef
        }

    /**
     * Resolves [workflowId] into a [PublishedWorkflow], or `null` when the item is unknown, its body can be
     * neither read nor downloaded, or the body fails to parse. Memory-first: a cached workflow returns
     * synchronously — the body bytes are already in memory, so the [Lazy] decode runs on this (caller) thread
     * without suspending. Only a miss reads through [RemoteConfigManager] (disk/network + JSON parse).
     */
    suspend fun getWorkflow(workflowId: String): PublishedWorkflow? =
        manager.readConsistent(what = { "workflow '$workflowId'" }) { generation ->
            // A republish can keep the same ID while the previous body is still in memory.
            cache.cachedAtOrAbove(generation)?.workflows?.get(workflowId)?.let {
                return@readConsistent it.value
            }
            resolveWorkflowBody(workflowId)
        }

    /** Reads + parses a workflow body straight from the config layer, bypassing the in-memory cache. */
    private suspend fun resolveWorkflowBody(workflowId: String): PublishedWorkflow? {
        val body = resolveWorkflowBytes(workflowId) ?: return null
        return decodeWorkflow(workflowId, body)
    }

    /** Reads a workflow body's raw bytes from the config layer (disk/network); no decode. */
    private suspend fun resolveWorkflowBytes(workflowId: String): ByteArray? =
        manager.blobData(RemoteConfigTopic.Workflows, workflowId) { it }
            ?: run {
                errorLog { "Workflow '$workflowId' is unavailable from remote config." }
                null
            }

    /** Parses raw workflow body bytes into a [PublishedWorkflow], or `null` on a parse failure. */
    private fun decodeWorkflow(workflowId: String, body: ByteArray): PublishedWorkflow? =
        try {
            val workflow = WorkflowJsonParser.parsePublishedWorkflow(body.decodeToString())
            debugLog { "Parsed workflow '$workflowId' (${workflow.steps.size} step(s))" }
            workflow
        } catch (@Suppress("TooGenericExceptionCaught") e: Exception) {
            errorLog(e) { "Failed to parse workflow '$workflowId' body." }
            null
        }

    /**
     * Forces the `workflows` topic to be synced (or confirms it already is) **and** waits for its
     * `prefetch`-marked workflow blobs to finish caching, discarding the result. Called by the no-arg [warm]
     * (the offerings readiness gate path) so `OfferingsManager` can gate its `onSuccess` callback on workflow
     * data being ready, the way it used to gate on the old `getWorkflowsList` fetch — cheap on a warm cache
     * since [RemoteConfigManager.awaitTopicAndPrefetchBlobsReady] returns immediately once the topic is
     * committed and its prefetch blobs are cached. Unlike [warm]`(generation)`, this **can** trigger a
     * `/v1/config` sync on a miss, which is exactly why the gate needs it.
     */
    suspend fun awaitReady() {
        manager.awaitTopicAndPrefetchBlobsReady(RemoteConfigTopic.Workflows)
    }

    /**
     * Best-effort populate of the in-memory caches from already-committed config, tagged with [generation]. No-op
     * (no `/v1/config` sync) when the `workflows` topic isn't committed yet, so a cold-disk init warm never
     * triggers a network config fetch. Caches only eligible workflows (prefetch or current offering); the
     * offering->workflowId map covers every offering.
     *
     * Only the **raw body bytes** are pre-loaded here (the expensive IO/network hop, on this warm's dispatcher);
     * the [PublishedWorkflow] decode is deferred behind a [Lazy] and runs on first [getWorkflow] access, so
     * warming never retains a decoded workflow graph. An eligible workflow is cached iff its bytes resolve;
     * whether those bytes later parse is decided lazily on read (a bad body reads back as `null`, not a warm-time
     * exclusion).
     */
    suspend fun warm(generation: Int) {
        // Already warm for this (or a newer) generation and the current offering — nothing to do.
        if (isWarmAtOrAbove(generation)) return
        val topic = manager.committedTopicOrNull(RemoteConfigTopic.Workflows) ?: return
        val offeringToWorkflowId = LinkedHashMap<String, String>()
        val workflowBlobRefs = LinkedHashMap<String, String>()
        val currentOfferingId = currentOfferingIdProvider()
        val eligibleIds = mutableListOf<String>()
        topic.entries.forEach { (workflowId, item) ->
            val offeringId = item.metadata.stringOrNull(KEY_OFFERING_IDENTIFIER)
            if (offeringId != null) {
                // Last entry wins on duplicates, matching workflowIdForOfferingId.
                offeringToWorkflowId[offeringId] = workflowId
            }
            item.blobRef?.let { workflowBlobRefs[workflowId] = it }
            if (item.prefetch || (offeringId != null && offeringId == currentOfferingId)) {
                eligibleIds += workflowId
            }
        }
        // Pre-load bytes from committed config (not the cache we're rebuilding); defer the decode.
        val workflows = coroutineScope {
            eligibleIds.distinct()
                .map { id -> async { id to resolveWorkflowBytes(id) } }
                .awaitAll()
        }.mapNotNull { (id, bytes) ->
            bytes?.let { id to lazy(LazyThreadSafetyMode.SYNCHRONIZED) { decodeWorkflow(id, it) } }
        }.toMap()
        verboseLog {
            "Warmed workflows cache: ${workflows.size} eligible workflow(s), " +
                "${offeringToWorkflowId.size} offering mapping(s)."
        }
        if (cache.store(generation, Cached(workflows, offeringToWorkflowId, workflowBlobRefs))) {
            announceWorkflowsToPrewarm(offeringToWorkflowId)
        }
    }

    /** For callers that learn the current offerings after [warm]. */
    fun prewarmOfferingAssets() {
        announceWorkflowsToPrewarm(cache.cached?.offeringToWorkflowId)
    }

    private fun announceWorkflowsToPrewarm(offeringToWorkflowId: Map<String, String>?) {
        val notify = onWorkflowLoaded ?: return
        // Never gated on the byte-warm map: a body's LOW-priority prefetch may still be in flight, and
        // resolveWorkflowBody fetches on demand anyway.
        val workflowIds = offeringToWorkflowId?.let { mapping ->
            prewarmOfferingIdsProvider().mapNotNullTo(linkedSetOf(), mapping::get)
        }
        if (workflowIds.isNullOrEmpty()) return
        workflowIds.forEach { workflowId ->
            scope.launch {
                prewarmPermits.withPermit {
                    notify(workflowId) { id ->
                        // Skip unnecessary downloads, then recheck before preloading assets because the placement
                        // or config can change while the workflow body is loading.
                        if (!isStillTargeted(id, offeringToWorkflowId)) return@notify null
                        resolveWorkflowBody(id)?.takeIf { isStillTargeted(id, offeringToWorkflowId) }
                    }
                }
            }
        }
    }

    private fun isStillTargeted(workflowId: String, mapping: Map<String, String>?): Boolean =
        mapping != null && cache.cachedAtOrAbove(manager.configGeneration)?.offeringToWorkflowId === mapping &&
            prewarmOfferingIdsProvider().any { mapping[it] == workflowId }

    /** Warms at the current config generation; used by the offerings readiness gate. */
    suspend fun warm() {
        // Gate-only: unlike warm(generation) (commit/init callers, which must never fetch), the gate must be
        // able to trigger/await a /v1/config sync when the workflows topic isn't committed yet — the
        // ui_config-first priming in onPaywallConfigReady short-circuits on a warm ui_config cache and never
        // syncs. No-op/fast on an already-committed topic; best-effort (a failed/absent sync leaves the warm
        // below a no-op). configGeneration is read after the sync so it reflects any fresh commit.
        awaitReady()
        warm(manager.configGeneration)
    }

    /** Fire-and-forget [warm] on this provider's own scope; used for the cold-start init warm. */
    fun warmAsync(generation: Int) {
        scope.launch { warm(generation) }
    }

    override fun onConfigCommitted(generation: Int) {
        scope.launch { warm(generation) }
    }

    override fun onConfigInvalidated(generation: Int) {
        cache.invalidate(generation)
    }

    fun close() {
        scope.cancel()
    }

    private fun isWarmAtOrAbove(generation: Int): Boolean =
        cache.isAtOrAbove(generation) && isWarmForCurrentOffering()

    private companion object {
        private val PRESENTATION_TIMEOUT = 5.seconds
        private const val MAX_CONCURRENT_PREWARM_LOADS = 4
    }
}

private const val KEY_OFFERING_IDENTIFIER = "offering_identifier"

private fun JsonObject.stringOrNull(key: String): String? =
    (this[key] as? JsonPrimitive)?.takeIf { it.isString }?.content

private fun ConfigTopic?.mappedOfferingIds(): Set<String> =
    this?.values.orEmpty().mapNotNullTo(mutableSetOf()) { it.metadata.stringOrNull(KEY_OFFERING_IDENTIFIER) }

internal sealed interface WorkflowMappingCheck {
    data class Missing(val generation: Int) : WorkflowMappingCheck
    object InitialSync : WorkflowMappingCheck
    object UseReadinessGate : WorkflowMappingCheck
    object Superseded : WorkflowMappingCheck
}
