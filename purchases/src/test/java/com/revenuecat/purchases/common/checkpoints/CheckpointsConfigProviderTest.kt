package com.revenuecat.purchases.common.checkpoints

import com.revenuecat.purchases.JsonTools
import com.revenuecat.purchases.NoOpLogHandler
import com.revenuecat.purchases.assertErrorLog
import com.revenuecat.purchases.common.currentLogHandler
import com.revenuecat.purchases.common.remoteconfig.ConfigTopic
import com.revenuecat.purchases.common.remoteconfig.RemoteConfigManager
import com.revenuecat.purchases.common.remoteconfig.RemoteConfigTopic
import com.revenuecat.purchases.common.remoteconfig.RemoteConfiguration
import io.mockk.MockKAnswerScope
import io.mockk.MockKMatcherScope
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonPrimitive
import org.assertj.core.api.Assertions.assertThat
import org.junit.After
import org.junit.Before
import org.junit.Test

internal class CheckpointsConfigProviderTest {
    private val manager = mockk<RemoteConfigManager>()
    private val provider = CheckpointsConfigProvider(manager)
    private val originalLogHandler = currentLogHandler

    @Before
    fun setup() {
        currentLogHandler = NoOpLogHandler
        every { manager.isDisabled } returns false
        every { manager.configGeneration } returns 0
        coEvery { manager.committedTopicOrNull(RemoteConfigTopic.CheckpointRules) } returns null
    }

    @After
    fun tearDown() {
        currentLogHandler = originalLogHandler
    }

    @Test
    fun `checkpoints use the backend checkpoint_rules topic`() {
        assertThat(RemoteConfigTopic.CheckpointRules.wireName).isEqualTo("checkpoint_rules")
    }

    @Test
    fun `checkpointIds lists every checkpoint in the topic, sorted`() = runTest {
        coEvery { manager.topic(RemoteConfigTopic.CheckpointRules) } returns ConfigTopic(
            listOf("paywall_gate", "onboarding").associateWith {
                RemoteConfiguration.ConfigItem(blobRef = "blob_$it", prefetch = false)
            },
        )

        assertThat(provider.checkpointIds()).containsExactly("onboarding", "paywall_gate")
    }

    @Test
    fun `checkpointIds is empty without the topic`() = runTest {
        coEvery { manager.topic(RemoteConfigTopic.CheckpointRules) } returns null

        assertThat(provider.checkpointIds()).isEmpty()
    }

    @Test
    fun `resolveCheckpoint returns the parsed backend payload unchanged`() = runTest {
        returnBlob(
            "app_open",
            """
            {
              "rules": [
                {
                  "id": "chkptrule_first",
                  "audience_id": "aud_public_1",
                  "workflow_id": "wf_public_1"
                },
                {
                  "id": "chkptrule_second",
                  "audience_id": "aud_public_2",
                  "workflow_id": "wf_public_2"
                }
              ]
            }
            """.trimIndent(),
        )

        assertThat(checkpoint("app_open")).isEqualTo(
            CheckpointResponse(
                rules = listOf(
                    CheckpointRule(
                        id = "chkptrule_first",
                        audienceId = "aud_public_1",
                        workflowId = "wf_public_1",
                    ),
                    CheckpointRule(
                        id = "chkptrule_second",
                        audienceId = "aud_public_2",
                        workflowId = "wf_public_2",
                    ),
                ),
            ),
        )
    }

    @Test
    fun `checkpoint rules retain compiled timing frequency predicates independently of other rules`() {
        val predicate = """{"===":[{"rc.eventCount":["rule_delivered","first","period",300]},0]}"""
        val response = JsonTools.json.decodeFromString<CheckpointResponse>(
            """
            {"rules":[
              {"id":"first","audience_id":"aud","workflow_id":"wf","timing_frequency_predicate":$predicate},
              {"id":"second","audience_id":"aud","workflow_id":"wf"},
              {"id":"third","audience_id":"aud","workflow_id":"wf","timing_frequency_predicate":"malformed"},
              {"id":"fourth","audience_id":"aud","workflow_id":"wf","timing_frequency_predicate":null}
            ]}
            """.trimIndent(),
        )

        assertThat(response.rules.map { it.id }).containsExactly("first", "second", "third", "fourth")
        assertThat(response.rules.map { it.timingFrequencyPredicate })
            .containsExactly(JsonTools.json.parseToJsonElement(predicate), null, JsonPrimitive("malformed"), JsonNull)
    }

    @Test
    fun `required features retain absent valid null and malformed values without losing sibling rules`() {
        val response = JsonTools.json.decodeFromString<CheckpointResponse>(
            """
            {"rules":[
              {"id":"absent","audience_id":"aud","workflow_id":"wf"},
              {"id":"valid","audience_id":"aud","workflow_id":"wf",
               "required_features":{"cap":{"type":"stop"},"future":{"type":"skip"}}},
              {"id":"null","audience_id":"aud","workflow_id":"wf","required_features":null},
              {"id":"malformed","audience_id":"aud","workflow_id":"wf","required_features":{"future":"stop"}},
              {"id":"unknown","audience_id":"aud","workflow_id":"wf","required_features":{"future":{"type":"ignore"}}},
              {"id":"sibling","audience_id":"aud","workflow_id":"wf"}
            ]}
            """.trimIndent(),
        )

        assertThat(response.rules.map { it.id }).containsExactly("absent", "valid", "null", "malformed", "unknown", "sibling")
        assertThat(response.rules.map { it.requiredFeatures }).containsExactly(
            null,
            JsonTools.json.parseToJsonElement("""{"cap":{"type":"stop"},"future":{"type":"skip"}}"""),
            JsonNull,
            JsonTools.json.parseToJsonElement("""{"future":"stop"}"""),
            JsonTools.json.parseToJsonElement("""{"future":{"type":"ignore"}}"""),
            null,
        )
    }

    @Test
    fun `rule fallback references and fallback rules preserve wire values`() {
        val response = JsonTools.json.decodeFromString<CheckpointResponse>(
            """{"rules":[
              {"id":"source","audience_id":"aud","workflow_id":"wf",
               "required_features":{"future":{"type":"rule","rule_id":"target"}}},
              {"id":"sibling","audience_id":"aud","workflow_id":"wf"}
            ],"fallback_rules":{"target":{"id":"source","audience_id":"aud2","workflow_id":"wf2"},
                                "bad":42}}""",
        )
        assertThat(response.rules.map { it.id }).containsExactly("source", "sibling")
        assertThat(response.rules.first().requiredFeatures).isEqualTo(
            JsonTools.json.parseToJsonElement("""{"future":{"type":"rule","rule_id":"target"}}"""),
        )
        val entries = (response.fallbackRules as CheckpointFallbackRules.Entries).rules
        assertThat(entries.keys).containsExactly("target", "bad")
        assertThat(entries["target"]).isEqualTo(CheckpointRule(id = "source", audienceId = "aud2", workflowId = "wf2"))
        assertThat(entries["bad"]).isNull()
    }

    @Test
    fun `rule fallback ids retain absent null and malformed values`() {
        val response = JsonTools.json.decodeFromString<CheckpointResponse>(
            """{"rules":[
              {"audience_id":"aud","workflow_id":"wf","required_features":{"future":{"type":"rule"}}},
              {"audience_id":"aud","workflow_id":"wf","required_features":{"future":{"type":"rule","rule_id":null}}},
              {"audience_id":"aud","workflow_id":"wf","required_features":{"future":{"type":"rule","rule_id":42}}},
              {"audience_id":"aud","workflow_id":"wf","required_features":{"future":{"type":"rule","rule_id":"target"}}}
            ]}""",
        )
        assertThat(response.rules.map { it.requiredFeatures }).containsExactly(
            JsonTools.json.parseToJsonElement("""{"future":{"type":"rule"}}"""),
            JsonTools.json.parseToJsonElement("""{"future":{"type":"rule","rule_id":null}}"""),
            JsonTools.json.parseToJsonElement("""{"future":{"type":"rule","rule_id":42}}"""),
            JsonTools.json.parseToJsonElement("""{"future":{"type":"rule","rule_id":"target"}}"""),
        )
    }

    @Test
    fun `fallback rules serialize and decode valid and invalid targets`() {
        val response = CheckpointResponse(
            fallbackRules = CheckpointFallbackRules.Entries(
                mapOf("target" to CheckpointRule(id = "source", audienceId = "aud", workflowId = "wf"), "bad" to null),
            ),
        )
        val encoded = JsonTools.json.encodeToString(response)
        assertThat(JsonTools.json.decodeFromString<CheckpointResponse>(encoded)).isEqualTo(response)

        val invalid = CheckpointResponse(fallbackRules = CheckpointFallbackRules.Invalid)
        assertThat(JsonTools.json.decodeFromString<CheckpointResponse>(JsonTools.json.encodeToString(invalid)))
            .isEqualTo(invalid)
    }

    @Test
    fun `fallback rules preserve absent null and malformed values`() {
        val absent = JsonTools.json.decodeFromString<CheckpointResponse>("""{"rules":[]}""")
        val explicitNull = JsonTools.json.decodeFromString<CheckpointResponse>("""{"rules":[],"fallback_rules":null}""")
        val malformed = JsonTools.json.decodeFromString<CheckpointResponse>("""{"rules":[],"fallback_rules":42}""")
        assertThat(absent.fallbackRules).isEqualTo(CheckpointFallbackRules.Absent)
        assertThat(explicitNull.fallbackRules).isEqualTo(CheckpointFallbackRules.Invalid)
        assertThat(malformed.fallbackRules).isEqualTo(CheckpointFallbackRules.Invalid)
    }

    @Test
    fun `resolveCheckpoint isolates malformed rules and preserves valid rule order`() = runTest {
        returnBlob(
            "onboarding",
            """
            {
              "unknown_checkpoint_field": true,
              "rules": [
                {
                  "id": "first",
                  "audience_id": "aud-first",
                  "workflow_id": "wf-first",
                  "unknown_rule_field": "ignored"
                },
                "not-an-object",
                { "id": "missing-audience", "workflow_id": "wf-missing-audience" },
                { "id": "empty-audience", "audience_id": "", "workflow_id": "wf-empty-audience" },
                { "id": "wrong-audience", "audience_id": 123, "workflow_id": "wf-wrong-audience" },
                { "id": "missing-workflow", "audience_id": "aud-missing-workflow" },
                { "id": "empty-workflow", "audience_id": "aud-empty-workflow", "workflow_id": "" },
                { "id": "wrong-workflow", "audience_id": "aud-wrong-workflow", "workflow_id": 456 },
                { "id": "last", "audience_id": "aud-last", "workflow_id": "wf-last" }
              ]
            }
            """.trimIndent(),
        )

        val checkpoint = checkpoint("onboarding")

        assertThat(checkpoint.rules.map { it.id }).containsExactly("first", "last")
        assertThat(checkpoint.rules.map { it.workflowId }).containsExactly("wf-first", "wf-last")
    }

    @Test
    fun `checkpoint response deserialization isolates malformed rules`() {
        val decodedCheckpoint = JsonTools.json.decodeFromString<CheckpointResponse>(
            """
            {
              "rules": [
                { "id": "first", "audience_id": "aud-first", "workflow_id": "wf-first" },
                "not-an-object",
                { "id": "missing-audience", "workflow_id": "wf-missing-audience" },
                { "id": "last", "audience_id": "aud-last", "workflow_id": "wf-last" }
              ]
            }
            """.trimIndent(),
        )

        assertThat(decodedCheckpoint.rules.map { it.id }).containsExactly("first", "last")
    }

    @Test
    fun `resolveCheckpoint ignores the unused checkpoint id`() = runTest {
        returnBlob(
            "onboarding",
            """
            {
              "id": { "unexpected": "shape" },
              "rules": [
                { "id": "rule", "audience_id": "aud-1", "workflow_id": "wf-1" }
              ]
            }
            """.trimIndent(),
        )

        assertThat(checkpoint("onboarding").rules.single().id).isEqualTo("rule")
    }

    @Test
    fun `resolveCheckpoint keeps a checkpoint with no rules`() = runTest {
        returnBlob("onboarding", "{}")

        assertThat(checkpoint("onboarding").rules).isEmpty()
    }

    @Test
    fun `resolveCheckpoint reports Unavailable when the topic is not committed`() = runTest {
        returnNoBlob("missing")

        assertThat(provider.resolveCheckpoint("missing")).isEqualTo(CheckpointRulesResolution.Unavailable)
    }

    @Test
    fun `resolveCheckpoint reports NotConfigured when the topic carries no item for the identifier`() = runTest {
        returnNoBlob("missing")
        commitTopicWith("app_open")

        assertThat(provider.resolveCheckpoint("missing")).isEqualTo(CheckpointRulesResolution.NotConfigured)
    }

    @Test
    fun `resolveCheckpoint reports Unavailable with an error log when the manager is disabled`() {
        returnNoBlob("app_open")
        every { manager.isDisabled } returns true

        assertErrorLog(
            "Checkpoint 'app_open' is unavailable: remote config is disabled for this SDK configuration.",
        ) {
            runTest {
                assertThat(provider.resolveCheckpoint("app_open")).isEqualTo(CheckpointRulesResolution.Unavailable)
            }
        }
    }

    @Test
    fun `resolveCheckpoint reports Unavailable when a committed checkpoint's blob cannot be resolved`() = runTest {
        returnNoBlob("app_open")
        commitTopicWith("app_open")

        assertThat(provider.resolveCheckpoint("app_open")).isEqualTo(CheckpointRulesResolution.Unavailable)
    }

    @Test
    fun `resolveCheckpoint reports Unavailable for a malformed checkpoint`() = runTest {
        returnBlob("malformed", "not-json")
        commitTopicWith("malformed")

        assertThat(provider.resolveCheckpoint("malformed")).isEqualTo(CheckpointRulesResolution.Unavailable)
    }

    @Test
    fun `resolveCheckpoint reports Unavailable for a checkpoint that is not an object`() = runTest {
        returnBlob("malformed", """["not", "an", "object"]""")
        commitTopicWith("malformed")

        assertThat(provider.resolveCheckpoint("malformed")).isEqualTo(CheckpointRulesResolution.Unavailable)
    }

    @Test
    fun `resolveCheckpoint reads once when the config generation is stable`() = runTest {
        returnBlob("app_open", """{ "rules": [] }""")

        provider.resolveCheckpoint("app_open")

        coVerify(exactly = 1) { blobRead("app_open") }
    }

    @Test
    fun `resolveCheckpoint reads again when the config generation changes during the read`() = runTest {
        every { manager.configGeneration } returnsMany listOf(0, 1)
        returnNoBlobThenBlob(
            "app_open",
            """{ "rules": [{ "id": "rule", "audience_id": "aud-1", "workflow_id": "wf-1" }] }""",
        )

        assertThat(checkpoint("app_open").rules.single().workflowId).isEqualTo("wf-1")
    }

    @Test
    fun `resolveCheckpoint reads at most twice when the config generation changes`() = runTest {
        every { manager.configGeneration } returnsMany listOf(0, 1)
        returnNoBlob("missing")

        assertThat(provider.resolveCheckpoint("missing")).isEqualTo(CheckpointRulesResolution.Unavailable)
        coVerify(exactly = 2) { blobRead("missing") }
    }

    @Test
    fun `resolveCheckpoint reports Unavailable when the config changes during both reads`() = runTest {
        every { manager.configGeneration } returnsMany listOf(0, 1, 1, 2)
        returnBlob("app_open", """{ "rules": [] }""")

        assertThat(provider.resolveCheckpoint("app_open")).isEqualTo(CheckpointRulesResolution.Unavailable)
        coVerify(exactly = 2) { blobRead("app_open") }
    }

    @Test
    fun `warm is a no-op and never reads blobs when the topic is not committed`() = runTest {
        provider.warm(generation = 0)

        coVerify(exactly = 0) { blobRead(any()) }
    }

    @Test
    fun `warm skips checkpoints the server did not flag for prefetch`() = runTest {
        commitTopicWith(mapOf("app_open" to true, "lazy" to false))
        returnBlob("app_open", """{ "rules": [] }""")
        returnBlob("lazy", """{ "rules": [{ "id": "lazy", "audience_id": "aud-1", "workflow_id": "wf-1" }] }""")

        provider.warm(generation = 0)

        coVerify(exactly = 0) { blobRead("lazy") }
        assertThat(checkpoint("lazy").rules.single().id).isEqualTo("lazy")
        coVerify(exactly = 1) { blobRead("lazy") }
        coVerify(exactly = 1) { blobRead("app_open") }
    }

    @Test
    fun `resolveCheckpoint serves every warmed checkpoint from memory without re-reading its blob`() = runTest {
        commitTopicWith("app_open", "onboarding")
        returnBlob("app_open", """{ "rules": [{ "id": "open", "audience_id": "aud-1", "workflow_id": "wf-1" }] }""")
        returnBlob("onboarding", """{ "rules": [{ "id": "board", "audience_id": "aud-2", "workflow_id": "wf-2" }] }""")

        provider.warm(generation = 0)
        val appOpen = provider.resolveCheckpoint("app_open")
        val onboarding = provider.resolveCheckpoint("onboarding")

        assertThat((appOpen as CheckpointRulesResolution.Found).checkpoint.rules.single().id).isEqualTo("open")
        assertThat(appOpen.configGeneration).isEqualTo(0)
        assertThat((onboarding as CheckpointRulesResolution.Found).checkpoint.rules.single().id).isEqualTo("board")
        coVerify(exactly = 1) { blobRead("app_open") }
        coVerify(exactly = 1) { blobRead("onboarding") }
    }

    @Test
    fun `a checkpoint whose blob could not be read at warm time is not cached and falls through`() = runTest {
        commitTopicWith("app_open", "broken")
        returnBlob("app_open", """{ "rules": [] }""")
        returnNoBlob("broken")

        provider.warm(generation = 0)

        assertThat(provider.resolveCheckpoint("broken")).isEqualTo(CheckpointRulesResolution.Unavailable)
        coVerify(exactly = 2) { blobRead("broken") }
    }

    @Test
    fun `a checkpoint warmed at an older generation is not served once the config generation advances`() = runTest {
        commitTopicWith("app_open")
        returnBlob("app_open", """{ "rules": [] }""")
        provider.warm(generation = 0)
        every { manager.configGeneration } returns 1

        val resolution = provider.resolveCheckpoint("app_open")

        assertThat((resolution as CheckpointRulesResolution.Found).configGeneration).isEqualTo(1)
        coVerify(exactly = 2) { blobRead("app_open") }
    }

    @Test
    fun `a re-warm landing during a memory read is served with its own rules, not the previous snapshot`() = runTest {
        val provider = CheckpointsConfigProvider(manager, scope = CoroutineScope(Dispatchers.Unconfined))
        commitTopicWith("app_open")
        returnBlob("app_open", """{ "rules": [{ "id": "old", "audience_id": "aud-1", "workflow_id": "wf-1" }] }""")
        provider.warm(generation = 0)
        returnBlob("app_open", """{ "rules": [{ "id": "new", "audience_id": "aud-1", "workflow_id": "wf-1" }] }""")
        // The commit re-warm lands between the generation read and the cache read.
        var committed = false
        every { manager.configGeneration } answers {
            if (!committed) {
                committed = true
                provider.onConfigCommitted(generation = 1)
            }
            1
        }

        val resolution = provider.resolveCheckpoint("app_open") as CheckpointRulesResolution.Found

        assertThat(resolution.checkpoint.rules.single().id).isEqualTo("new")
        assertThat(resolution.configGeneration).isEqualTo(1)
    }

    @Test
    fun `onConfigInvalidated drops the warmed checkpoints`() = runTest {
        commitTopicWith("app_open")
        returnBlob("app_open", """{ "rules": [] }""")
        provider.warm(generation = 0)

        provider.onConfigInvalidated(generation = 1)
        every { manager.configGeneration } returns 1
        provider.resolveCheckpoint("app_open")

        coVerify(exactly = 2) { blobRead("app_open") }
    }

    @Test
    fun `a lower-generation warm neither re-reads nor clobbers a higher-generation value`() = runTest {
        commitTopicWith("app_open")
        returnBlob("app_open", """{ "rules": [{ "id": "newer", "audience_id": "aud-1", "workflow_id": "wf-1" }] }""")
        every { manager.configGeneration } returns 5
        provider.warm(generation = 5)
        returnBlob("app_open", """{ "rules": [{ "id": "older", "audience_id": "aud-1", "workflow_id": "wf-1" }] }""")

        provider.warm(generation = 2)

        assertThat(checkpoint("app_open").rules.single().id).isEqualTo("newer")
        coVerify(exactly = 1) { blobRead("app_open") }
    }

    private suspend fun checkpoint(identifier: String): CheckpointResponse =
        (provider.resolveCheckpoint(identifier) as CheckpointRulesResolution.Found).checkpoint

    private fun commitTopicWith(vararg identifiers: String, prefetch: Boolean = true) {
        coEvery { manager.committedTopicOrNull(RemoteConfigTopic.CheckpointRules) } returns ConfigTopic(
            identifiers.associateWith { RemoteConfiguration.ConfigItem(blobRef = "blob_$it", prefetch = prefetch) },
        )
    }

    private fun commitTopicWith(items: Map<String, Boolean>) {
        coEvery { manager.committedTopicOrNull(RemoteConfigTopic.CheckpointRules) } returns ConfigTopic(
            items.mapValues { (identifier, prefetch) ->
                RemoteConfiguration.ConfigItem(blobRef = "blob_$identifier", prefetch = prefetch)
            },
        )
    }

    private suspend fun MockKMatcherScope.blobRead(identifier: String): CheckpointResponse? =
        manager.blobData(
            RemoteConfigTopic.CheckpointRules,
            identifier,
            any<(ByteArray) -> CheckpointResponse?>(),
        )

    private fun returnNoBlob(identifier: String) {
        coEvery { blobRead(identifier) } returns null
    }

    private fun returnBlob(identifier: String, json: String) {
        coEvery { blobRead(identifier) } answers { parseBlob(json) }
    }

    private fun returnNoBlobThenBlob(identifier: String, json: String) {
        var reads = 0
        coEvery { blobRead(identifier) } answers { if (reads++ == 0) null else parseBlob(json) }
    }

    private fun MockKAnswerScope<CheckpointResponse?, CheckpointResponse?>.parseBlob(json: String) =
        thirdArg<(ByteArray) -> CheckpointResponse?>().invoke(json.toByteArray())
}
