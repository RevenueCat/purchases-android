@file:OptIn(InternalRevenueCatAPI::class, ExperimentalCoroutinesApi::class)

package com.revenuecat.purchases.checkpoints

import android.database.sqlite.SQLiteException
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.revenuecat.purchases.InternalRevenueCatAPI
import com.revenuecat.purchases.LogLevel
import com.revenuecat.purchases.LogMessage
import com.revenuecat.purchases.Package
import com.revenuecat.purchases.PackageType
import com.revenuecat.purchases.PresentedOfferingContext
import com.revenuecat.purchases.assertLog
import com.revenuecat.purchases.assertLogs
import com.revenuecat.purchases.Offering
import com.revenuecat.purchases.Offerings
import com.revenuecat.purchases.PurchasesError
import com.revenuecat.purchases.PurchasesErrorCode
import com.revenuecat.purchases.PurchasesException
import com.revenuecat.purchases.UiConfig
import com.revenuecat.purchases.ads.events.types.AdFormat
import com.revenuecat.purchases.ads.events.types.AdMediatorName
import com.revenuecat.purchases.common.DateProvider
import com.revenuecat.purchases.common.DefaultDateProvider
import com.revenuecat.purchases.common.audiences.Audience
import com.revenuecat.purchases.common.audiences.AudiencesConfigProvider
import com.revenuecat.purchases.common.checkpoints.CheckpointResponse
import com.revenuecat.purchases.common.checkpoints.CheckpointRule
import com.revenuecat.purchases.common.checkpoints.CheckpointRuleSchedule
import com.revenuecat.purchases.common.checkpoints.CheckpointRulesResolution
import com.revenuecat.purchases.common.checkpoints.CheckpointsConfigProvider
import com.revenuecat.purchases.common.events.BackendEvent
import com.revenuecat.purchases.common.events.BackendStoredEvent
import com.revenuecat.purchases.common.events.FeatureEvent
import com.revenuecat.purchases.common.events.toBackendStoredEvent
import com.revenuecat.purchases.common.localrules.LocalRulesEvaluator
import com.revenuecat.purchases.common.localrules.RulesDimensionProvider
import com.revenuecat.purchases.common.localrules.RulesDimensionValue
import com.revenuecat.purchases.common.remoteconfig.ConfigTopic
import com.revenuecat.purchases.common.remoteconfig.RemoteConfigManager
import com.revenuecat.purchases.common.remoteconfig.RemoteConfigTopic
import com.revenuecat.purchases.common.remoteconfig.RemoteConfiguration
import com.revenuecat.purchases.common.uiconfig.UiConfigProvider
import com.revenuecat.purchases.common.workflows.PublishedWorkflow
import com.revenuecat.purchases.common.workflows.WorkflowTriggerAction
import com.revenuecat.purchases.common.workflows.WorkflowManager
import com.revenuecat.purchases.common.workflows.WorkflowStep
import com.revenuecat.purchases.common.workflows.WorkflowTrigger
import com.revenuecat.purchases.common.workflows.WorkflowTriggerType
import com.revenuecat.purchases.common.workflows.events.WorkflowEvent
import com.revenuecat.purchases.models.Period
import com.revenuecat.purchases.models.Price
import com.revenuecat.purchases.models.TestStoreProduct
import com.revenuecat.purchases.paywalls.events.CustomPaywallEvent
import com.revenuecat.purchases.paywalls.events.CustomPaywallImpressionParams
import com.revenuecat.purchases.rules.EventCountMode
import com.revenuecat.purchases.rules.EventCountSource
import io.mockk.Runs
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.just
import io.mockk.mockk
import io.mockk.verify
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonObject
import org.assertj.core.api.Assertions.assertThat
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import java.util.Date
import java.util.concurrent.atomic.AtomicInteger

@RunWith(AndroidJUnit4::class)
@Config(manifest = Config.NONE)
class CheckpointWorkflowResolverImplTest {

    private val checkpointId = "test_checkpoint"
    private val unsuppliedDimensionPredicate = """{"in": [{"var": "last_seen.country"}, ["ES"]]}"""

    private lateinit var mockWorkflowManager: WorkflowManager
    private lateinit var mockUiConfigProvider: UiConfigProvider
    private lateinit var mockCheckpointsConfigProvider: CheckpointsConfigProvider
    private lateinit var mockAudiencesConfigProvider: AudiencesConfigProvider
    private lateinit var mockWorkflow: PublishedWorkflow
    private lateinit var mockUiConfig: UiConfig
    private lateinit var mockOffering: Offering
    private lateinit var mockOfferings: Offerings
    private var offeringsFetchError: PurchasesError? = null
    private val trackedEvents = mutableListOf<FeatureEvent>()
    private var eventCountSource: EventCountSource? = null
    private var offeringsFetched = 0
    private var nowMillis = 0L
    private val dateProvider = object : DateProvider {
        override val now: Date get() = Date(nowMillis)
    }

    private lateinit var resolver: CheckpointWorkflowResolverImpl

    @Before
    fun setup() {
        mockWorkflowManager = mockk()
        mockUiConfigProvider = mockk()
        mockCheckpointsConfigProvider = mockk()
        mockAudiencesConfigProvider = mockk()
        mockWorkflow = uiWorkflow("wf1234")
        mockUiConfig = mockk()
        mockOffering = offering("default")
        mockOfferings = Offerings(mockOffering, mapOf("default" to mockOffering))
        coEvery { mockWorkflowManager.getWorkflowBody(any()) } answers { uiWorkflow(firstArg()) }
        every { mockWorkflowManager.prewarmWorkflowAssets(any(), any()) } just Runs
        coEvery { mockWorkflowManager.workflowBlobRef(any()) } returns null
        coEvery { mockUiConfigProvider.getUiConfig() } returns mockUiConfig
        configureAudiences(
            alwaysMatching("aud_wf1234"),
            alwaysMatching("aud_wf5678"),
            alwaysMatching("aud_wf-ui"),
            alwaysMatching("aud_wf-offering"),
            alwaysMatching("aud_wf-invalid"),
        )
        every { mockCheckpointsConfigProvider.isCurrent(any()) } returns true
        configureRules(rule("wf1234"))
        resolver = newResolver()
    }

    private fun newResolver(
        clock: DateProvider = DefaultDateProvider(),
        providers: List<RulesDimensionProvider> = emptyList(),
    ) = CheckpointWorkflowResolverImpl(
        workflowManager = mockWorkflowManager,
        uiConfigProvider = mockUiConfigProvider,
        checkpointsConfigProvider = mockCheckpointsConfigProvider,
        audiencesConfigProvider = mockAudiencesConfigProvider,
        localRulesEvaluator = LocalRulesEvaluator(providers = providers, currentAppUserId = { "user" }),
        getOfferings = {
            offeringsFetched++
            offeringsFetchError?.let { throw PurchasesException(it) }
            mockOfferings
        },
        eventCountSourceAt = { eventCountSource },
        track = { trackedEvents.add(it) },
        dateProvider = clock,
    )

    @Test
    fun `cached rules respect the inclusive start and exclusive end on each hit`() = runTest {
        val manager = configureCachedSchedules("""{"start":"1970-01-01T00:00:01Z","end":"1970-01-01T00:00:02Z"}""")

        assertThat(workflowAt(999)).isEqualTo("wf1234")
        assertThat(workflowAt(1_000)).isEqualTo("scheduled-0")
        assertThat(workflowAt(1_999)).isEqualTo("scheduled-0")
        assertThat(workflowAt(2_000)).isEqualTo("wf1234")
        assertThat(workflowAt(2_001)).isEqualTo("wf1234")
        coVerify(exactly = 1) {
            manager.blobData(RemoteConfigTopic.CheckpointRules, checkpointId, any<(ByteArray) -> CheckpointResponse?>())
        }
    }

    @Test
    fun `a start-only schedule has no end and supports fractional timestamps`() = runTest {
        configureCachedSchedules("""{"start":"1970-01-01T00:00:01.000001Z"}""")

        assertThat(workflowAt(1_000)).isEqualTo("wf1234")
        assertThat(workflowAt(1_001)).isEqualTo("scheduled-0")
        assertThat(workflowAt(3_000)).isEqualTo("scheduled-0")
    }

    @Test
    fun `an end-only schedule has no start`() = runTest {
        configureCachedSchedules("""{"end":"1970-01-01T00:00:02Z"}""")

        assertThat(workflowAt(0)).isEqualTo("scheduled-0")
        assertThat(workflowAt(1_999)).isEqualTo("scheduled-0")
        assertThat(workflowAt(2_000)).isEqualTo("wf1234")
    }

    @Test
    fun `malformed schedules do not prevent an unscheduled fallback`() = runTest {
        configureCachedSchedules(
            """null""",
            """{}""",
            """[]""",
            """{"start":null}""",
            """{"start":10}""",
            """{"start":"1970-01-01"}""",
            """{"start":"1970-01-01T00:00:01Zextra"}""",
            """{"start":"1970-01-01T00:00:01Z","end":"1969-12-31T23:59:59Z"}""",
        )

        assertThat(workflowAt(0)).isEqualTo("wf1234")
    }

    @Test
    fun `out of window rules are skipped before audience evaluation`() = runTest {
        configureCachedSchedules(
            """{"start":"1970-01-01T00:00:01Z"}""",
            scheduledAudience = "unavailable",
        )

        assertThat(workflowAt(0)).isEqualTo("wf1234")
    }

    @Test
    fun `simulated error checkpoint throws ConfigurationError`() = runTest {
        val errorCode = try {
            resolver.resolve("f0rc3_3rr0r", emptyMap(), traceId = "invocation-trace")
            null
        } catch (e: PurchasesException) {
            e.code
        }

        assertThat(errorCode).isEqualTo(PurchasesErrorCode.ConfigurationError)
    }

    @Test
    fun `checkpoint resolves NoAction with UNKNOWN_CHECKPOINT when it is not configured`() = runTest {
        configureResolution(CheckpointRulesResolution.NotConfigured)

        assertThat(noActionReason(resolve()))
            .isEqualTo(CheckpointResolution.NoAction.Reason.UNKNOWN_CHECKPOINT)
    }

    @Test
    fun `checkpoint resolves NoAction with CONFIGURATION_UNAVAILABLE when its rules cannot be read`() = runTest {
        configureResolution(CheckpointRulesResolution.Unavailable)

        assertThat(noActionReason(resolve()))
            .isEqualTo(CheckpointResolution.NoAction.Reason.CONFIGURATION_UNAVAILABLE)
        coVerify(exactly = 0) { mockAudiencesConfigProvider.getAudiences() }
    }

    @Test
    fun `checkpoint resolves NoAction with NO_MATCH when it has no rules`() = runTest {
        configureRules()

        assertThat(noActionReason(resolve())).isEqualTo(CheckpointResolution.NoAction.Reason.NO_MATCH)
        assertThat(offeringsFetched).isZero()
        // With no rules to match, there is nothing to read the audiences for.
        coVerify(exactly = 0) { mockAudiencesConfigProvider.getAudiences() }
    }

    @Test
    fun `checkpoint resolves NoAction with CONFIGURATION_UNAVAILABLE when the workflow fails to load`() = runTest {
        coEvery { mockWorkflowManager.getWorkflowBody("wf1234") } throws PurchasesException(
            PurchasesError(PurchasesErrorCode.UnknownError, "Workflow unavailable."),
        )

        assertThat(noActionReason(resolve()))
            .isEqualTo(CheckpointResolution.NoAction.Reason.CONFIGURATION_UNAVAILABLE)
    }

    @Test
    fun `checkpoint resolves NoAction with CONFIGURATION_UNAVAILABLE when ui config is unavailable`() = runTest {
        coEvery { mockUiConfigProvider.getUiConfig() } returns null

        assertThat(noActionReason(resolve()))
            .isEqualTo(CheckpointResolution.NoAction.Reason.CONFIGURATION_UNAVAILABLE)
    }

    @Test
    fun `checkpoint resolves MatchedWorkflow with the workflow and the fetched offerings`() = runTest {
        val resolution = resolve() as CheckpointResolution.MatchedWorkflow

        assertThat(resolution.traceId).isEqualTo("invocation-trace")
        assertThat(resolution.workflow).isEqualTo(mockWorkflow)
        assertThat(resolution.uiConfig).isEqualTo(mockUiConfig)
        assertThat(resolution.offerings.all.keys).containsExactlyElementsOf(mockOfferings.all.keys)
        assertThat(resolution.offerings.current?.identifier).isEqualTo(mockOfferings.current?.identifier)
        assertThat(offeringsFetched).isEqualTo(1)
        verify(exactly = 1) { mockWorkflowManager.prewarmWorkflowAssets(mockWorkflow, mockUiConfig) }
    }

    @Test
    fun `a matched workflow leaves fetched offering contexts unchanged`() = runTest {
        val secondaryOffering = offering("secondary")
        mockOfferings = Offerings(
            current = mockOffering,
            all = mapOf(
                mockOffering.identifier to mockOffering,
                secondaryOffering.identifier to secondaryOffering,
            ),
        )

        val resolution = resolve() as CheckpointResolution.MatchedWorkflow

        assertThat(resolution.offerings).isSameAs(mockOfferings)
        assertThat(resolution.offerings.all.values.map { it.presentedOfferingContext?.checkpointIdentifier })
            .containsOnlyNulls()
        assertThat(resolution.offerings.current?.presentedOfferingContext?.checkpointIdentifier).isNull()
    }

    @Test
    fun `a matched workflow carries the served workflow's blob ref`() = runTest {
        coEvery { mockWorkflowManager.workflowBlobRef("wf1234") } returns "blob-ref-1"

        val resolution = resolve() as CheckpointResolution.MatchedWorkflow

        assertThat(resolution.workflowBlobRef).isEqualTo("blob-ref-1")
    }

    @Test
    fun `a matched workflow whose blob ref cannot be read still resolves without one`() = runTest {
        val resolution = resolve() as CheckpointResolution.MatchedWorkflow

        assertThat(resolution.workflowBlobRef).isNull()
    }

    @Test
    fun `a UI workflow resolves without checking its steps' offering identifiers`() = runTest {
        val workflow = workflow(
            "wf1234",
            screenStep("first", offeringIdentifier = null),
            screenStep("second", "missing"),
        )
        coEvery { mockWorkflowManager.getWorkflowBody("wf1234") } returns workflow

        val resolution = resolve() as CheckpointResolution.MatchedWorkflow

        assertThat(resolution.workflow).isEqualTo(workflow)
        assertThat(resolution.offerings.all.keys).containsExactlyElementsOf(mockOfferings.all.keys)
        verify(exactly = 1) { mockWorkflowManager.prewarmWorkflowAssets(workflow, mockUiConfig) }
    }

    @Test
    fun `a matched workflow reports the rule that was served`() = runTest {
        assertThat(matchedWorkflow(resolve()).checkpointRuleId).isEqualTo("rule_wf1234")
    }

    private fun cappedRule(workflowId: String, event: String = "rule_delivered"): CheckpointRule {
        val rule = rule(workflowId)
        val predicate = """{"===":[{"rc.eventCount":["$event","${rule.id}","period",300]},0]}"""
        return rule.copy(timingFrequencyPredicate = Json.parseToJsonElement(predicate))
    }

    @Test
    fun `a capped first rule falls through and the next eligible rule wins`() = runTest {
        configureRules(cappedRule("wf5678"), cappedRule("wf1234"))
        val snapshotDate = Date(1_000_000L)
        val sourceDates = mutableListOf<Date>()
        val reads = mutableListOf<String>()
        val source = EventCountSource { id, mode ->
            reads += id
            assertThat(mode).isEqualTo(EventCountMode.Period(300))
            if (id == "rule_wf5678") 1 else 0
        }
        resolver = CheckpointWorkflowResolverImpl(
            workflowManager = mockWorkflowManager,
            uiConfigProvider = mockUiConfigProvider,
            checkpointsConfigProvider = mockCheckpointsConfigProvider,
            audiencesConfigProvider = mockAudiencesConfigProvider,
            localRulesEvaluator = LocalRulesEvaluator(
                providers = emptyList(),
                currentAppUserId = { "user" },
                dateProvider = mockk { every { now } returns snapshotDate },
            ),
            getOfferings = { mockOfferings },
            eventCountSourceAt = { date ->
                sourceDates += date
                source
            },
        )

        assertThat(matchedWorkflow(resolve()).checkpointRuleId).isEqualTo("rule_wf1234")
        assertThat(reads).containsExactly("rule_wf5678", "rule_wf1234")
        assertThat(sourceDates).containsExactly(snapshotDate, snapshotDate)
    }

    @Test
    fun `skip bypasses schedule, missing audience and history before the next rule`() = runTest {
        val schedule = mockk<CheckpointRuleSchedule>()
        val skipped = cappedRule("wf5678").copy(
            schedule = schedule,
            requiredFeatures = Json.parseToJsonElement("""{"future_v1":{"type":"skip"}}"""),
        )
        configureRules(skipped, rule("wf1234"))
        configureAudiences(alwaysMatching("aud_wf1234"))
        eventCountSource = EventCountSource { _, _ -> throw AssertionError("unexpected count read") }

        assertThat(matchedWorkflow(resolve()).checkpointRuleId).isEqualTo("rule_wf1234")
        verify(exactly = 0) { schedule.includes(any()) }
    }

    @Test
    fun `skip with no remaining rule returns no match without reading audiences`() = runTest {
        val skipped = rule("wf5678").copy(requiredFeatures = Json.parseToJsonElement("""{"future":{"type":"skip"}}"""))
        configureRules(skipped)
        coEvery { mockAudiencesConfigProvider.getAudiences() } throws AssertionError("unexpected audience read")

        assertThat(noActionReason(resolve())).isEqualTo(CheckpointResolution.NoAction.Reason.NO_MATCH)
    }

    @Test
    fun `only the eligible rule reads a shared audience with mixed conditions`() = runTest {
        val shared = mockk<Audience>()
        every { shared.rules } returns """{"or":[{"and":[true,false]},true]}"""
        coEvery { mockAudiencesConfigProvider.getAudiences() } returns mapOf("shared" to shared)
        configureRules(
            rule("wf5678").copy(
                audienceId = "shared",
                requiredFeatures = Json.parseToJsonElement("""{"future":{"type":"skip"}}"""),
            ),
            rule("wf1234").copy(audienceId = "shared"),
        )

        assertThat(matchedWorkflow(resolve()).checkpointRuleId).isEqualTo("rule_wf1234")
        verify(exactly = 1) { shared.rules }
    }

    @Test
    fun `ignored unsupported feature keeps supported conditions in force`() = runTest {
        listOf("ignore", "stop").forEach { supportedFallback ->
            val first = cappedRule("wf5678").copy(
                requiredFeatures = Json.parseToJsonElement(
                    """{"future_v1":{"type":"ignore"},"frequency_cap_v1":{"type":"$supportedFallback"}}""",
                ),
            )
            configureRules(first, rule("wf1234"))
            eventCountSource = EventCountSource { _, _ -> 0 }
            assertThat(matchedWorkflow(resolve()).checkpointRuleId).isEqualTo("rule_wf5678")
            eventCountSource = EventCountSource { _, _ -> 1 }
            assertThat(matchedWorkflow(resolve()).checkpointRuleId).isEqualTo("rule_wf1234")
        }
    }

    @Test
    fun `stop and skip take precedence over ignore regardless of order`() = runTest {
        val cases = listOf(
            """{"a":{"type":"ignore"},"b":{"type":"skip"}}""" to false,
            """{"b":{"type":"skip"},"a":{"type":"ignore"}}""" to false,
            """{"a":{"type":"ignore"},"b":{"type":"skip"},"c":{"type":"stop"}}""" to true,
            """{"c":{"type":"stop"},"b":{"type":"skip"},"a":{"type":"ignore"}}""" to true,
            """{"a":{"type":"ignore"},"b":{"type":"unknown"}}""" to true,
            """{"a":{"type":"ignore"},"b":null}""" to true,
        )
        cases.forEach { (requirement, stops) ->
            configureRules(rule("wf5678").copy(requiredFeatures = Json.parseToJsonElement(requirement)), rule("wf1234"))
            if (stops) {
                assertThat(noActionReason(resolve())).describedAs(requirement)
                    .isEqualTo(CheckpointResolution.NoAction.Reason.CONFIGURATION_UNAVAILABLE)
            } else {
                assertThat(matchedWorkflow(resolve()).checkpointRuleId).describedAs(requirement).isEqualTo("rule_wf1234")
            }
        }
    }

    @Test
    fun `normal list reference without map entry stops`() = runTest {
        val response = Json.decodeFromString<CheckpointResponse>(
            """{"rules":[{"id":"source","audience_id":"aud_wf5678","workflow_id":"wf5678",
                "required_features":{"future":{"type":"rule","rule_id":"target"}}},
                {"id":"target","audience_id":"aud_wf1234","workflow_id":"wf1234"}]}""",
        )
        configureResolution(CheckpointRulesResolution.Found(response, 0))
        assertThat(noActionReason(resolve())).isEqualTo(CheckpointResolution.NoAction.Reason.CONFIGURATION_UNAVAILABLE)
    }

    @Test
    fun `map entry wins over matching normal lookup key without reading the source audience`() = runTest {
        configureAudiences(alwaysMatching("aud_wf1234"))
        val response = Json.decodeFromString<CheckpointResponse>(
            """{"rules":[{"id":"source","audience_id":"aud_wf5678","workflow_id":"wf5678",
                "required_features":{"future":{"type":"rule","rule_id":"target"}}},
                {"id":"target","audience_id":"aud_wf1234","workflow_id":"wf1234"}],
                "fallback_rules":{"target":{"id":"source","audience_id":"aud_wf1234","workflow_id":"wf1234"}}}""",
        )
        configureResolution(CheckpointRulesResolution.Found(response, 0))
        assertThat(matchedWorkflow(resolve()).checkpointRuleId).isEqualTo("source")
    }

    @Test
    fun `source id can be the map key and supported feature remains supported`() = runTest {
        val payload = """{"rules":[{"id":"source","audience_id":"aud_wf5678","workflow_id":"wf5678",
            "required_features":{"future":{"type":"rule","rule_id":"source"}}}],
            "fallback_rules":{"source":{"id":"source","audience_id":"aud_wf1234","workflow_id":"wf1234",
            "required_features":{"frequency_cap_v1":{"type":"rule","rule_id":"unused"}}}}}"""
        configureResolution(CheckpointRulesResolution.Found(Json.decodeFromString<CheckpointResponse>(payload), 0))
        assertThat(matchedWorkflow(resolve()).checkpointRuleId).isEqualTo("source")
    }

    @Test
    fun `malformed unrelated siblings do not block map target`() = runTest {
        val malformedSiblings = listOf(
            """{"id":"lookup","audience_id":"broken"}""",
            """{"id":"","audience_id":"broken"}""",
            """{"id":42,"audience_id":"broken"}""",
            """{"audience_id":"broken"}""",
            """[]""",
        )
        malformedSiblings.forEach { sibling ->
            val payload = """{"rules":[{"id":"source","audience_id":"aud_wf5678","workflow_id":"wf5678",
                "required_features":{"future":{"type":"rule","rule_id":"lookup"}}},
                $sibling],"fallback_rules":{"lookup":
                {"id":"source","audience_id":"aud_wf1234","workflow_id":"wf1234"}}}"""
            configureResolution(CheckpointRulesResolution.Found(Json.decodeFromString<CheckpointResponse>(payload), 0))
            assertThat(matchedWorkflow(resolve()).checkpointRuleId).describedAs(sibling).isEqualTo("source")
        }
    }

    @Test
    fun `invalid fallback-only predicate is evaluated only when target audience matches`() = runTest {
        configureAudiences(alwaysMatching("aud_wf5678"), alwaysMatching("aud_wf1234"), Audience("no-match", "false"))
        listOf("null", "false", "{}", "{\"a\":1,\"b\":2}").forEach { predicate ->
            fun target(audience: String) = """{"id":"source","audience_id":"$audience","workflow_id":"wf1234",
                "timing_frequency_predicate":$predicate}"""
            configureFallbackTarget(target("no-match"))
            assertThat(matchedWorkflow(resolve()).checkpointRuleId).describedAs(predicate).isEqualTo("middle")
            configureFallbackTarget(target("aud_wf1234"))
            assertThat(noActionReason(resolve())).describedAs(predicate)
                .isEqualTo(CheckpointResolution.NoAction.Reason.CONFIGURATION_UNAVAILABLE)
        }
    }

    @Test
    fun `fallback stop and invalid requirements bypass the target audience`() = runTest {
        configureAudiences(alwaysMatching("aud_wf5678"), alwaysMatching("aud_wf1234"), Audience("no-match", "false"))
        val requirements = listOf(
            "null",
            """{"future":{"type":"stop"}}""",
            """{"future":{"type":"rule","rule_id":"middle"}}""",
            """{"a":{"type":"rule","rule_id":"middle"},"b":{"type":"rule","rule_id":"other"}}""",
        )
        requirements.forEach { requirement ->
            configureFallbackTarget(
                """{"id":"source","audience_id":"no-match","workflow_id":"wf1234",
                    "required_features":$requirement}""",
            )
            assertThat(noActionReason(resolve())).describedAs(requirement)
                .isEqualTo(CheckpointResolution.NoAction.Reason.CONFIGURATION_UNAVAILABLE)
        }
        coVerify(exactly = 0) { mockAudiencesConfigProvider.getAudiences() }
    }

    @Test
    fun `fallback-only targets fail closed on invalid identities and metadata`() = runTest {
        val source = """{"id":"source","audience_id":"aud_wf5678","workflow_id":"wf5678",
            "required_features":{"future":{"type":"rule","rule_id":"lookup"}}}"""
        val cases = listOf(
            """{"rules":[$source],"fallback_rules":{"lookup":{"id":"","audience_id":"aud_wf1234","workflow_id":"wf1234"}}}""",

            """{"rules":[$source],"fallback_rules":null}""",
            """{"rules":[$source],"fallback_rules":[]}""",
            """{"rules":[$source],"fallback_rules":{}}""",
            """{"rules":[$source],"fallback_rules":{"lookup":null}}""",
            """{"rules":[$source],"fallback_rules":{"lookup":{"audience_id":"aud_wf1234","workflow_id":"wf1234"}}}""",
            """{"rules":[$source,{"id":"middle","audience_id":"aud_wf1234","workflow_id":"wf1234"}],
                "fallback_rules":{"lookup":{"id":"source","audience_id":"aud_wf1234","workflow_id":"wf1234",
                "required_features":{"future":{"type":"rule","rule_id":"other"}}},
                "other":{"id":"source","audience_id":"aud_wf1234","workflow_id":"wf1234"}}}""",
            """{"rules":[$source],"fallback_rules":{"lookup":{"id":"source","audience_id":"aud_wf1234","workflow_id":"wf1234","timing_frequency_predicate":"invalid"}}}""",
        )
        cases.forEach { payload ->
            configureResolution(CheckpointRulesResolution.Found(Json.decodeFromString<CheckpointResponse>(payload), 0))
            assertThat(noActionReason(resolve())).describedAs(payload)
                .isEqualTo(CheckpointResolution.NoAction.Reason.CONFIGURATION_UNAVAILABLE)
        }
    }

    @Test
    fun `fallback-only schedule end resumes traversal at the exclusive boundary`() = runTest {
        resolver = newResolver(dateProvider)
        configureFallbackTarget(
            """{"id":"source","audience_id":"aud_wf1234","workflow_id":"wf1234",
                "schedule":{"end":"1970-01-01T00:00:01Z"}}""",
        )
        nowMillis = 999
        assertThat(matchedWorkflow(resolve()).checkpointRuleId).isEqualTo("source")
        nowMillis = 1_000
        assertThat(matchedWorkflow(resolve()).checkpointRuleId).isEqualTo("middle")
    }

    @Test
    fun `fallback-only nonmatch resumes traversal and unreferenced entries never run`() = runTest {
        resolver = newResolver(dateProvider)
        nowMillis = 1_000
        configureAudiences(alwaysMatching("aud_wf5678"), alwaysMatching("aud_wf1234"), Audience("no-match", "false"))
        val source = """{"id":"source","audience_id":"aud_wf5678","workflow_id":"wf5678",
            "required_features":{"future":{"type":"rule","rule_id":"lookup"}}}"""
        val middle = """{"id":"middle","audience_id":"aud_wf1234","workflow_id":"wf1234"}"""
        val targets = listOf(
            """{"id":"source","audience_id":"no-match","workflow_id":"wf1234"}""",
            """{"id":"source","audience_id":"aud_wf1234","workflow_id":"wf1234","schedule":{"end":"1970-01-01T00:00:01Z"}}""",
            """{"id":"source","audience_id":"missing","workflow_id":"wf1234","required_features":{"future":{"type":"skip"}}}""",
            """{"id":"source","audience_id":"aud_wf1234","workflow_id":"wf1234","timing_frequency_predicate":{"==":[1,2]}}""",
        )
        targets.forEach { target ->
            val payload = """{"rules":[$source,$middle],"fallback_rules":{"lookup":$target}}"""
            configureResolution(CheckpointRulesResolution.Found(Json.decodeFromString<CheckpointResponse>(payload), 0))
            assertThat(matchedWorkflow(resolve()).checkpointRuleId).describedAs(target).isEqualTo("middle")
        }
        val payload = """{"rules":[$middle],"fallback_rules":{"lookup":null}}"""
        configureResolution(CheckpointRulesResolution.Found(Json.decodeFromString<CheckpointResponse>(payload), 0))
        assertThat(matchedWorkflow(resolve()).checkpointRuleId).isEqualTo("middle")
        val unreferenced = """{"rules":[{"id":"middle","audience_id":"no-match","workflow_id":"wf1234"}],
            "fallback_rules":{"lookup":{"id":"middle","audience_id":"aud_wf1234","workflow_id":"wf1234"}}}"""
        configureResolution(CheckpointRulesResolution.Found(Json.decodeFromString<CheckpointResponse>(unreferenced), 0))
        assertThat(noActionReason(resolve())).isEqualTo(CheckpointResolution.NoAction.Reason.NO_MATCH)
    }

    @Test
    fun `an unsupported fallback audience operator fails only when no later rule matches`() = runTest {
        val fallbackAudience = Audience("fallback", """{"future_operator":[]}""")
        configureFallbackTarget("""{"id":"target","audience_id":"fallback","workflow_id":"wf5678"}""")

        configureAudiences(fallbackAudience, alwaysMatching("aud_wf1234"))
        assertThat(matchedWorkflow(resolve()).checkpointRuleId).isEqualTo("middle")

        configureAudiences(fallbackAudience, Audience("aud_wf1234", "false"))
        assertThat(noActionReason(resolve())).isEqualTo(CheckpointResolution.NoAction.Reason.CONFIGURATION_UNAVAILABLE)
    }

    @Test
    fun `nonmatching fallback audience shares the dimension snapshot with the next rule`() = runTest {
        var collections = 0
        val provider = object : RulesDimensionProvider {
            override val name = "counting"
            override suspend fun dimensions(date: Date): Map<String, RulesDimensionValue> {
                collections++
                return mapOf("app_version" to RulesDimensionValue.StringValue("1"))
            }
        }
        resolver = newResolver(providers = listOf(provider))
        configureAudiences(
            alwaysMatching("aud_wf5678"),
            alwaysMatching("aud_wf1234"),
            Audience("no-match", """{"==":[{"var":"app_version"},"2"]}"""),
        )
        configureFallbackTarget("""{"id":"target","audience_id":"no-match","workflow_id":"wf5678"}""")
        assertThat(matchedWorkflow(resolve()).checkpointRuleId).isEqualTo("middle")
        assertThat(collections).isEqualTo(1)
    }

    @Test
    fun `fallback stop precedes its schedule and audience`() = runTest {
        configureFallbackTarget(
            """{"id":"target","audience_id":"missing","workflow_id":"wf1234",
                "schedule":{"end":"1970-01-01T00:00:01Z"},"required_features":{"future":{"type":"stop"}}}""",
        )

        assertThat(noActionReason(resolve())).isEqualTo(CheckpointResolution.NoAction.Reason.CONFIGURATION_UNAVAILABLE)
        coVerify(exactly = 0) { mockAudiencesConfigProvider.getAudiences() }
    }

    @Test
    fun `redirect uses only the target schedule, audience and predicate`() = runTest {
        val payload = """{"rules":[{"id":"source","audience_id":"missing","workflow_id":"wf5678",
            "schedule":{"end":"1970-01-01T00:00:01Z"},"timing_frequency_predicate":false,
            "required_features":{"future":{"type":"rule","rule_id":"lookup"}}}],
            "fallback_rules":{"lookup":{"id":"target","audience_id":"aud_wf1234","workflow_id":"wf1234"}}}"""
        configureResolution(CheckpointRulesResolution.Found(Json.decodeFromString<CheckpointResponse>(payload), 0))

        assertThat(matchedWorkflow(resolve()).checkpointRuleId).isEqualTo("target")
    }

    private fun configureFallbackTarget(target: String) {
        val payload = """{"rules":[
            {"id":"source","audience_id":"aud_wf5678","workflow_id":"wf5678",
             "required_features":{"future":{"type":"rule","rule_id":"lookup"}}},
            {"id":"middle","audience_id":"aud_wf1234","workflow_id":"wf1234"}
        ],"fallback_rules":{"lookup":$target}}"""
        configureResolution(CheckpointRulesResolution.Found(Json.decodeFromString<CheckpointResponse>(payload), 0))
    }

    @Test
    fun `fallback-only obeys requirement precedence`() = runTest {
        val cases = listOf(
            """{"a":{"type":"rule","rule_id":"lookup"},"b":{"type":"ignore"}}""" to "source",
            """{"a":{"type":"rule","rule_id":"lookup"},"b":{"type":"skip"}}""" to "middle",
            """{"a":{"type":"rule","rule_id":"lookup"},"b":{"type":"stop"}}""" to null,
            """{"a":{"type":"rule","rule_id":"lookup"},"b":{"type":"rule","rule_id":"other"}}""" to null,
        )
        cases.forEach { (requirements, expected) ->
            val payload = """{"rules":[
                {"id":"source","audience_id":"aud_wf5678","workflow_id":"wf5678","required_features":$requirements},
                {"id":"middle","audience_id":"aud_wf1234","workflow_id":"wf1234"}
            ],"fallback_rules":{"lookup":{"id":"source","audience_id":"aud_wf1234","workflow_id":"wf1234"}}}"""
            configureResolution(CheckpointRulesResolution.Found(Json.decodeFromString<CheckpointResponse>(payload), 0))
            if (expected == null) {
                assertThat(noActionReason(resolve())).describedAs(requirements)
                    .isEqualTo(CheckpointResolution.NoAction.Reason.CONFIGURATION_UNAVAILABLE)
            } else {
                assertThat(matchedWorkflow(resolve()).checkpointRuleId).describedAs(requirements).isEqualTo(expected)
            }
        }
    }

    @Test
    fun `unsupported rule fallback stops before any workflow`() = runTest {
        val requirements = listOf(
            """{"future_v1":{"type":"rule"}}""",
            """{"future_v1":{"type":"rule","rule_id":null}}""",
            """{"future_v1":{"type":"rule","rule_id":42}}""",
            """{"future_v1":{"type":"rule","rule_id":""}}""",
            """{"future_v1":{"type":"rule","rule_id":[]}}""",
        )
        requirements.forEach { requirement ->
            configureRules(rule("wf5678").copy(requiredFeatures = Json.parseToJsonElement(requirement)), rule("wf1234"))
            assertThat(noActionReason(resolve())).describedAs(requirement)
                .isEqualTo(CheckpointResolution.NoAction.Reason.CONFIGURATION_UNAVAILABLE)
        }
        coVerify(exactly = 0) { mockWorkflowManager.getWorkflowBody(any()) }
    }

    @Test
    fun `stop and malformed requirements bypass schedule and audience`() = runTest {
        val schedule = mockk<CheckpointRuleSchedule>()
        val requirements = listOf(
            """{"future_v1":{"type":"stop"}}""",
            "null",
            "[]",
            """{"future_v1":null}""",
            """{"frequency_cap_v1":{"type":"unknown"}}""",
            """{"future_v1":{"type":"skip"},"other_v1":{"type":"stop"}}""",
            """{"other_v1":{"type":"stop"},"future_v1":{"type":"skip"}}""",
            """{"future_v1":{"type":"skip"},"frequency_cap_v1":null}""",
        )
        requirements.forEach { requirement ->
            configureRules(
                rule("wf5678").copy(schedule = schedule, requiredFeatures = Json.parseToJsonElement(requirement)),
                rule("wf1234"),
            )
            assertThat(noActionReason(resolve())).describedAs(requirement)
                .isEqualTo(CheckpointResolution.NoAction.Reason.CONFIGURATION_UNAVAILABLE)
        }
        verify(exactly = 0) { schedule.includes(any()) }
        coVerify(exactly = 0) { mockWorkflowManager.getWorkflowBody(any()) }
        coVerify(exactly = 0) { mockAudiencesConfigProvider.getAudiences() }
    }

    @Test
    fun `stop only applies if no earlier rule matches`() = runTest {
        val stop = rule("missing").copy(requiredFeatures = Json.parseToJsonElement("""{"future":{"type":"stop"}}"""))
        configureRules(rule("wf5678"), stop, rule("wf1234"))
        assertThat(matchedWorkflow(resolve()).checkpointRuleId).isEqualTo("rule_wf5678")

        configureAudiences(Audience("aud_wf5678", "false"), alwaysMatching("aud_wf1234"))
        assertThat(noActionReason(resolve())).isEqualTo(CheckpointResolution.NoAction.Reason.CONFIGURATION_UNAVAILABLE)
    }

    @Test
    fun `supported requirements and absent requirements keep the first matching rule`() = runTest {
        val first = cappedRule("wf5678")
        eventCountSource = EventCountSource { _, _ -> 0 }
        val supported = Json.parseToJsonElement("""{"frequency_cap_v1":{"type":"skip"}}""")

        configureRules(first, rule("wf1234"))
        assertThat(matchedWorkflow(resolve()).checkpointRuleId).isEqualTo("rule_wf5678")
        configureRules(first.copy(requiredFeatures = supported), rule("wf1234"))
        assertThat(matchedWorkflow(resolve()).checkpointRuleId).isEqualTo("rule_wf5678")
    }

    @Test
    fun `empty requirements continue and enforce the supported predicate`() = runTest {
        val first = cappedRule("wf5678").copy(requiredFeatures = Json.parseToJsonElement("{}"))
        configureRules(first, rule("wf1234"))
        eventCountSource = EventCountSource { _, _ -> 0 }
        assertThat(matchedWorkflow(resolve()).checkpointRuleId).isEqualTo("rule_wf5678")
        eventCountSource = EventCountSource { _, _ -> 1 }
        assertThat(matchedWorkflow(resolve()).checkpointRuleId).isEqualTo("rule_wf1234")
    }

    @Test
    fun `a false audience short circuits its timing frequency predicate`() = runTest {
        configureRules(cappedRule("wf5678"), rule("wf1234"))
        configureAudiences(Audience("aud_wf5678", "false"), alwaysMatching("aud_wf1234"))
        eventCountSource = EventCountSource { _, _ -> throw AssertionError("unexpected count read") }

        assertThat(matchedWorkflow(resolve()).checkpointRuleId).isEqualTo("rule_wf1234")
    }

    @Test
    fun `cancelling a count read cancels checkpoint resolution before fallback`() = runTest {
        configureRules(cappedRule("wf5678"), rule("wf1234"))
        val cancellation = CancellationException("count cancelled")
        eventCountSource = EventCountSource { _, _ -> throw cancellation }

        assertThat(runCatching { resolve() }.exceptionOrNull()).isSameAs(cancellation)
        coVerify(exactly = 0) { mockWorkflowManager.getWorkflowBody(any()) }
    }

    @Test
    fun `unavailable counts or malformed timing frequency predicates cannot select a fallback workflow`() = runTest {
        val first = cappedRule("wf5678")
        configureRules(first, rule("wf1234"))
        val unavailable = CheckpointResolution.NoAction.Reason.CONFIGURATION_UNAVAILABLE
        assertThat(noActionReason(resolve())).isEqualTo(unavailable)

        eventCountSource = EventCountSource { _, _ -> error("count unavailable") }
        assertThat(noActionReason(resolve())).isEqualTo(unavailable)

        eventCountSource = EventCountSource { _, _ -> 0 }
        configureRules(cappedRule("wf5678", "unknown"), rule("wf1234"))
        assertThat(noActionReason(resolve())).isEqualTo(unavailable)
        configureRules(first.copy(timingFrequencyPredicate = JsonPrimitive("invalid")), rule("wf1234"))
        assertThat(noActionReason(resolve())).isEqualTo(unavailable)
        coVerify(exactly = 0) { mockWorkflowManager.getWorkflowBody(any()) }
    }

    @Test
    fun `a timing frequency predicate failure logs a fixed reason`() {
        fun assertReason(reason: String, setUp: () -> Unit) {
            setUp()
            val prefix = "The rules for checkpoint '$checkpointId' could not be evaluated: rule at index 0 could not be"
            assertLog(LogMessage(LogLevel.ERROR, "$prefix evaluated: $reason")) {
                runTest {
                    assertThat(noActionReason(resolve()))
                        .isEqualTo(CheckpointResolution.NoAction.Reason.CONFIGURATION_UNAVAILABLE)
                }
            }
        }
        val first = cappedRule("wf5678")
        val historyUnreadable = "timing_frequency_predicate could not read the delivery history"

        assertReason("timing_frequency_predicate expected one operator") {
            configureRules(first.copy(timingFrequencyPredicate = JsonPrimitive("invalid")), rule("wf1234"))
        }
        assertReason("timing_frequency_predicate is invalid") {
            eventCountSource = EventCountSource { _, _ -> 0 }
            configureRules(cappedRule("wf5678", "unknown"), rule("wf1234"))
        }
        assertReason(historyUnreadable) {
            eventCountSource = null
            configureRules(first, rule("wf1234"))
        }
        assertReason(historyUnreadable) {
            eventCountSource = EventCountSource { _, _ -> error("Checkpoint delivery history is closed") }
        }
        assertReason(historyUnreadable) {
            eventCountSource = EventCountSource { _, _ -> throw SQLiteException("disk I/O error") }
        }
    }

    @Test
    fun `a timing frequency predicate error from a stale generation is retried`() = runTest {
        configureRules(cappedRule("wf1234"))
        every { mockCheckpointsConfigProvider.isCurrent(any()) } returnsMany listOf(false, true, true)
        var reads = 0
        eventCountSource = EventCountSource { _, _ ->
            if (++reads == 1) error("stale read")
            0
        }

        assertThat(matchedWorkflow(resolve()).checkpointRuleId).isEqualTo("rule_wf1234")
        assertThat(reads).isEqualTo(2)
    }

    @Test
    fun `the served rule id is the one whose audience matched`() = runTest {
        configureRules(rule("wf5678"), rule("wf1234"))
        configureAudiences(
            Audience("aud_wf5678", "false"),
            Audience("aud_wf1234", "true"),
        )

        assertThat(matchedWorkflow(resolve()).checkpointRuleId).isEqualTo("rule_wf1234")
    }

    @Test
    fun `a matched offering reports the rule that was served`() = runTest {
        coEvery { mockWorkflowManager.getWorkflowBody("wf1234") } returns offeringWorkflow("wf1234", "default")

        val resolution = resolve() as CheckpointResolution.MatchedOffering

        assertThat(resolution.checkpointRuleId).isEqualTo("rule_wf1234")
    }

    @Test
    fun `a matched offering adds the checkpoint identifier to its purchase contexts`() = runTest {
        coEvery { mockWorkflowManager.getWorkflowBody("wf1234") } returns offeringWorkflow("wf1234", "default")

        val resolution = resolve() as CheckpointResolution.MatchedOffering

        assertOfferingCheckpointContext(resolution.offering)
    }

    @Test
    fun `a matched offering adds its trace id to its purchase contexts`() = runTest {
        coEvery { mockWorkflowManager.getWorkflowBody("wf1234") } returns offeringWorkflow("wf1234", "default")

        val resolution = resolve() as CheckpointResolution.MatchedOffering

        val packageObject = resolution.offering.availablePackages.single()
        val product = packageObject.product
        val contexts = buildList {
            add(packageObject.presentedOfferingContext)
            add(product.presentedOfferingContext)
            add(product.defaultOption?.presentedOfferingContext)
            addAll(product.subscriptionOptions.orEmpty().map { it.presentedOfferingContext })
        }
        assertThat(resolution.traceId).isNotBlank
        assertThat(contexts.map { it?.traceId }).containsOnly(resolution.traceId)
    }

    @Test
    fun `a matched offering sends its served workflow step and blob in a custom impression`() = runTest {
        val embeddedStepId = "wf_offering~exp~b~offering"
        val workflow = offeringWorkflow("wf1234", "default", stepId = embeddedStepId)
        coEvery { mockWorkflowManager.getWorkflowBody("wf1234") } returns workflow
        coEvery { mockWorkflowManager.workflowBlobRef("wf1234") } returns "blob-ref"

        val resolution = resolve() as CheckpointResolution.MatchedOffering
        val params = CustomPaywallImpressionParams("custom", resolution.offering)
        val event = CustomPaywallEvent.Impression(
            data = CustomPaywallEvent.Impression.Data(
                paywallId = params.paywallId,
                offeringId = params.offeringId,
                presentedOfferingContext = params.presentedOfferingContext,
            ),
        )
        val stored = event.toBackendStoredEvent("user", "session") as BackendStoredEvent.CustomPaywall
        val payload = Json.parseToJsonElement(
            Json.encodeToString(BackendEvent.CustomPaywall.serializer(), stored.event),
        ).jsonObject
        val context = payload.getValue("presented_offering_context").jsonObject

        assertThat(context["workflow_id"]).isEqualTo(JsonPrimitive(workflow.id))
        assertThat(context["step_id"]).isEqualTo(JsonPrimitive(embeddedStepId))
        assertThat(context["blob_ref"]).isEqualTo(JsonPrimitive("blob-ref"))
        assertThat(params.presentedOfferingContext?.traceId).isEqualTo(resolution.traceId)
        assertThat(context).doesNotContainKey("trace_id")
        assertThat(payload).doesNotContainKey("trace_id")
        val product = resolution.offering.availablePackages.single().product
        val productContexts = buildList {
            add(product.presentedOfferingContext)
            add(product.defaultOption?.presentedOfferingContext)
            addAll(product.subscriptionOptions.orEmpty().map { it.presentedOfferingContext })
        }
        assertThat(productContexts).doesNotContainNull()
        assertThat(productContexts.map { it?.workflowId }).containsOnly(workflow.id)
        assertThat(productContexts.map { it?.stepId }).containsOnly(workflow.initialStepId)
        assertThat(productContexts.map { it?.blobRef }).containsOnly("blob-ref")
        assertOfferingCheckpointContext(resolution.offering)
        assertThat(mockOffering.presentedOfferingContext?.checkpointIdentifier).isNull()
        assertThat(mockOffering.presentedOfferingContext?.workflowId).isNull()
    }

    @Test
    fun `an offering workflow without a blob reference keeps the flow and step identifiers`() = runTest {
        val workflow = offeringWorkflow("wf1234", "default")
        coEvery { mockWorkflowManager.getWorkflowBody("wf1234") } returns workflow
        coEvery { mockWorkflowManager.workflowBlobRef("wf1234") } returns null

        val resolution = resolve() as CheckpointResolution.MatchedOffering
        val context = resolution.offering.presentedOfferingContext

        assertThat(context?.workflowId).isEqualTo(workflow.id)
        assertThat(context?.stepId).isEqualTo(workflow.initialStepId)
        assertThat(context?.blobRef).isNull()
    }

    @Test
    fun `a matched workflow reports no rule id when the rules topic omits it`() = runTest {
        configureRules(CheckpointRule(id = null, audienceId = "aud_wf1234", workflowId = "wf1234"))

        assertThat(matchedWorkflow(resolve()).checkpointRuleId).isNull()
    }

    @Test
    fun `each rule evaluation is logged under the checkpoint's prefix with its position`() {
        configureRules(rule("wf5678"), rule("wf1234"))
        configureAudiences(
            Audience("aud_wf5678", "false"),
            Audience("aud_wf1234", "true"),
        )

        assertLogs(
            listOf(
                LogMessage(LogLevel.VERBOSE, "[Checkpoint '$checkpointId'] Rule 1 did not match."),
                LogMessage(LogLevel.VERBOSE, "[Checkpoint '$checkpointId'] Rule 2 matched."),
            ),
        ) {
            runTest { resolve() }
        }
    }

    @Test
    fun `the first matching audience determines the workflow`() = runTest {
        configureRules(rule("wf5678"), rule("wf1234"))
        configureAudiences(
            Audience("aud_wf5678", "false"),
            Audience("aud_wf1234", "true"),
        )

        val resolution = resolve() as CheckpointResolution.MatchedWorkflow

        assertThat(resolution.workflow).isEqualTo(mockWorkflow)
    }

    @Test
    fun `config changing once during the audiences read is retried`() = runTest {
        val generation = AtomicInteger(1)
        val snapshotReads = AtomicInteger(0)
        resolver = resolverBackedBy(
            stalenessManager(generation) { if (snapshotReads.getAndIncrement() == 0) generation.incrementAndGet() },
        )

        assertThat(resolve()).isInstanceOf(CheckpointResolution.MatchedWorkflow::class.java)
    }

    @Test
    fun `config changing on every audiences read is configuration unavailable after one retry`() = runTest {
        val generation = AtomicInteger(1)
        val snapshotReads = AtomicInteger(0)
        resolver = resolverBackedBy(
            stalenessManager(generation) {
                snapshotReads.incrementAndGet()
                generation.incrementAndGet()
            },
        )

        assertThat(noActionReason(resolve()))
            .isEqualTo(CheckpointResolution.NoAction.Reason.CONFIGURATION_UNAVAILABLE)
        // Two resolution attempts, each reading the snapshot twice (its own consistent re-read), and no more: a
        // burst of commits can't keep resolution spinning.
        assertThat(snapshotReads.get()).isEqualTo(4)
    }

    @Test
    fun `config changing during a failed audiences read is retried`() = runTest {
        // A snapshot that could not be read while the generation moved is stale, not authoritative: the commit
        // that moved the generation is the likely reason the read failed, so the retry gets a consistent view.
        var generation = 0
        var snapshotReads = 0
        configureRulesReadAt { generation }
        coEvery { mockAudiencesConfigProvider.getAudiences() } answers {
            if (snapshotReads++ == 0) {
                generation++
                null
            } else {
                mapOf("aud_wf1234" to alwaysMatching("aud_wf1234"))
            }
        }

        assertThat(resolve()).isInstanceOf(CheckpointResolution.MatchedWorkflow::class.java)
    }

    @Test
    fun `config changing during every failed audiences read is configuration unavailable after one retry`() =
        runTest {
            var generation = 0
            var snapshotReads = 0
            configureRulesReadAt { generation }
            coEvery { mockAudiencesConfigProvider.getAudiences() } answers {
                snapshotReads++
                generation++
                null
            }

            assertThat(noActionReason(resolve()))
                .isEqualTo(CheckpointResolution.NoAction.Reason.CONFIGURATION_UNAVAILABLE)
            // Two resolution attempts, no more: a burst of commits can't keep resolution spinning.
            assertThat(snapshotReads).isEqualTo(2)
        }

    @Test
    fun `config changing once while resolving the workflow is retried`() = runTest {
        var generation = 0
        var workflowFetches = 0
        configureRulesReadAt { generation }
        coEvery { mockWorkflowManager.getWorkflowBody("wf1234") } answers {
            if (workflowFetches++ == 0) generation++
            mockWorkflow
        }

        assertThat(resolve()).isInstanceOf(CheckpointResolution.MatchedWorkflow::class.java)
    }

    @Test
    fun `config changing on every workflow resolution is configuration unavailable after one retry`() = runTest {
        var generation = 0
        configureRulesReadAt { generation }
        coEvery { mockWorkflowManager.getWorkflowBody("wf1234") } answers {
            generation++
            mockWorkflow
        }

        assertThat(noActionReason(resolve()))
            .isEqualTo(CheckpointResolution.NoAction.Reason.CONFIGURATION_UNAVAILABLE)
        // Two resolution attempts, no more: a burst of commits can't keep resolution spinning.
        coVerify(exactly = 2) { mockWorkflowManager.getWorkflowBody("wf1234") }
    }

    @Test
    fun `rules after the first match do not need their audience`() = runTest {
        configureRules(rule("wf1234"), rule("wf5678"))
        // aud_wf5678 is absent from the audiences, so consulting it would fail the resolution.
        configureAudiences(alwaysMatching("aud_wf1234"))

        val resolution = resolve() as CheckpointResolution.MatchedWorkflow

        assertThat(resolution.workflow).isEqualTo(mockWorkflow)
        coVerify(exactly = 1) { mockAudiencesConfigProvider.getAudiences() }
    }

    @Test
    fun `unavailable audiences are configuration unavailable`() = runTest {
        coEvery { mockAudiencesConfigProvider.getAudiences() } returns null

        assertThat(noActionReason(resolve()))
            .isEqualTo(CheckpointResolution.NoAction.Reason.CONFIGURATION_UNAVAILABLE)
        coVerify(exactly = 0) { mockWorkflowManager.getWorkflowBody(any()) }
    }

    @Test
    fun `a missing audience before a match is configuration unavailable`() = runTest {
        configureRules(rule("missing"), rule("wf1234"))
        configureAudiences(alwaysMatching("aud_wf1234"))

        assertThat(noActionReason(resolve()))
            .isEqualTo(CheckpointResolution.NoAction.Reason.CONFIGURATION_UNAVAILABLE)
        coVerify(exactly = 0) { mockWorkflowManager.getWorkflowBody(any()) }
    }

    @Test
    fun `false audiences resolve to no match`() = runTest {
        configureAudiences(Audience("aud_wf1234", "false"))

        assertThat(noActionReason(resolve())).isEqualTo(CheckpointResolution.NoAction.Reason.NO_MATCH)
        assertThat(offeringsFetched).isZero()
    }

    @Test
    fun `an audience on an unsupplied dimension resolves to no match`() = runTest {
        configureAudiences(Audience("aud_wf1234", unsuppliedDimensionPredicate))

        assertThat(noActionReason(resolve())).isEqualTo(CheckpointResolution.NoAction.Reason.NO_MATCH)
        coVerify(exactly = 0) { mockWorkflowManager.getWorkflowBody(any()) }
    }

    @Test
    fun `an audience on an unsupplied dimension does not block a later matching workflow`() = runTest {
        configureRules(rule("wf5678"), rule("wf1234"))
        configureAudiences(
            Audience("aud_wf5678", unsuppliedDimensionPredicate),
            Audience("aud_wf1234", "true"),
        )

        val resolution = resolve() as CheckpointResolution.MatchedWorkflow

        assertThat(resolution.workflow).isEqualTo(mockWorkflow)
        coVerify(exactly = 0) { mockWorkflowManager.getWorkflowBody("wf5678") }
    }

    @Test
    fun `a malformed audience before a match does not prevent a later matching workflow`() = runTest {
        configureRules(rule("wf5678"), rule("wf1234"))
        configureAudiences(
            Audience("aud_wf5678", "{not json"),
            Audience("aud_wf1234", "true"),
        )

        val resolution = resolve() as CheckpointResolution.MatchedWorkflow

        assertThat(resolution.workflow).isEqualTo(mockWorkflow)
        coVerify(exactly = 0) { mockWorkflowManager.getWorkflowBody("wf5678") }
    }

    @Test
    fun `a matched rule whose workflow fails to load does not fall through`() = runTest {
        configureRules(rule("wf5678"), rule("wf1234"))
        coEvery { mockWorkflowManager.getWorkflowBody("wf5678") } throws PurchasesException(
            PurchasesError(PurchasesErrorCode.UnknownError, "Workflow unavailable."),
        )

        assertThat(noActionReason(resolve()))
            .isEqualTo(CheckpointResolution.NoAction.Reason.CONFIGURATION_UNAVAILABLE)
        coVerify(exactly = 0) { mockWorkflowManager.getWorkflowBody("wf1234") }
    }

    @Test
    fun `checkpoint resolves NoAction with CONFIGURATION_UNAVAILABLE when audiences cannot be evaluated`() =
        runTest {
            resolver = CheckpointWorkflowResolverImpl(
                workflowManager = mockWorkflowManager,
                uiConfigProvider = mockUiConfigProvider,
                checkpointsConfigProvider = mockCheckpointsConfigProvider,
                audiencesConfigProvider = mockAudiencesConfigProvider,
                localRulesEvaluator = LocalRulesEvaluator(providers = listOf(FailingDimensionProvider), currentAppUserId = { "user" }),
                getOfferings = { mockOfferings },
            )

            assertThat(noActionReason(resolve()))
                .isEqualTo(CheckpointResolution.NoAction.Reason.CONFIGURATION_UNAVAILABLE)
            coVerify(exactly = 0) { mockWorkflowManager.getWorkflowBody(any()) }
        }

    @Test
    fun `checkpoint resolves NoAction with CONFIGURATION_UNAVAILABLE when the offerings fetch fails`() = runTest {
        offeringsFetchError = PurchasesError(PurchasesErrorCode.NetworkError, "Offline.")

        assertThat(noActionReason(resolve()))
            .isEqualTo(CheckpointResolution.NoAction.Reason.CONFIGURATION_UNAVAILABLE)
    }

    @Test
    fun `offering checkpoint resolves CONFIGURATION_UNAVAILABLE when the fetched offerings lack its identifier`() =
        runTest {
            coEvery { mockWorkflowManager.getWorkflowBody("wf1234") } returns offeringWorkflow("wf1234", "default")
            mockOfferings = Offerings(current = null, all = emptyMap())

            assertThat(noActionReason(resolve()))
                .isEqualTo(CheckpointResolution.NoAction.Reason.CONFIGURATION_UNAVAILABLE)
        }

    @Test
    fun `a custom variable the audience requires resolves the workflow`() = runTest {
        configureAudiences(Audience("aud_wf1234", """{"==": [{"var": "custom.source"}, "settings"]}"""))

        val resolution =
            resolver.resolve(
                checkpointId,
                mapOf("source" to RulesDimensionValue.StringValue("settings")),
                traceId = "invocation-trace",
            )

        assertThat(resolution).isInstanceOf(CheckpointResolution.MatchedWorkflow::class.java)
    }

    @Test
    fun `a custom variable the audience does not accept resolves NoAction with NO_MATCH`() = runTest {
        configureAudiences(Audience("aud_wf1234", """{"==": [{"var": "custom.source"}, "settings"]}"""))

        assertThat(
            noActionReason(
                resolver.resolve(
                    checkpointId,
                    mapOf("source" to RulesDimensionValue.StringValue("onboarding")),
                    traceId = "invocation-trace",
                ),
            ),
        )
            .isEqualTo(CheckpointResolution.NoAction.Reason.NO_MATCH)
    }

    @Test
    fun `a custom variable the audience requires but the app omitted resolves NoAction with NO_MATCH`() = runTest {
        configureAudiences(Audience("aud_wf1234", """{"==": [{"var": "custom.source"}, "settings"]}"""))

        assertThat(noActionReason(resolver.resolve(checkpointId, emptyMap(), traceId = "invocation-trace")))
            .isEqualTo(CheckpointResolution.NoAction.Reason.NO_MATCH)
    }

    @Test
    fun `negating an audience on an omitted variable does not manufacture a match`() = runTest {
        // Negation is where an unanswerable comparison does the most damage: a false inner result
        // becomes a match, admitting exactly the customers the audience was written to exclude.
        configureAudiences(Audience("aud_wf1234", """{"!": [{"==": [{"var": "custom.source"}, "settings"]}]}"""))

        val resolution = resolver.resolve(checkpointId, emptyMap(), traceId = "invocation-trace")

        assertThat(resolution).isNotInstanceOf(CheckpointResolution.MatchedWorkflow::class.java)
        assertThat(noActionReason(resolution)).isEqualTo(CheckpointResolution.NoAction.Reason.NO_MATCH)
    }

    @Test
    fun `offerings and ui config are resolved once`() = runTest {
        configureRules(rule("wf1234"), rule("wf5678"))

        assertThat(resolve()).isInstanceOf(CheckpointResolution.MatchedWorkflow::class.java)
        assertThat(offeringsFetched).isEqualTo(1)
        coVerify(exactly = 1) { mockUiConfigProvider.getUiConfig() }
    }

    @Test
    fun `terminal offering workflow requires ui config`() = runTest {
        coEvery { mockWorkflowManager.getWorkflowBody("wf1234") } returns offeringWorkflow("wf1234", "default")

        val resolution = resolve() as CheckpointResolution.MatchedOffering

        assertThat(resolution.offering.identifier).isEqualTo(mockOffering.identifier)
        assertThat(offeringsFetched).isEqualTo(1)
        coVerify(exactly = 1) { mockUiConfigProvider.getUiConfig() }
        verify(exactly = 0) { mockWorkflowManager.prewarmWorkflowAssets(any(), any()) }
    }

    @Test
    fun `offering checkpoint resolves CONFIGURATION_UNAVAILABLE when ui config is unavailable`() = runTest {
        coEvery { mockWorkflowManager.getWorkflowBody("wf1234") } returns offeringWorkflow("wf1234", "default")
        coEvery { mockUiConfigProvider.getUiConfig() } returns null

        assertThat(noActionReason(resolve()))
            .isEqualTo(CheckpointResolution.NoAction.Reason.CONFIGURATION_UNAVAILABLE)
        assertThat(offeringsFetched).isZero()
        coVerify(exactly = 0) { mockWorkflowManager.getWorkflowBody(any()) }
    }

    @Test
    fun `offering step tracks step started then completed sharing the resolution trace id`() = runTest {
        coEvery { mockWorkflowManager.getWorkflowBody("wf1234") } returns offeringWorkflow("wf1234", "default")

        val resolution = resolve() as CheckpointResolution.MatchedOffering

        assertThat(trackedEvents).hasSize(2)
        val started = trackedEvents[0] as WorkflowEvent.StepStarted
        val completed = trackedEvents[1] as WorkflowEvent.StepCompleted
        assertThat(started.workflowId).isEqualTo("wf1234")
        assertThat(started.entryReason).isEqualTo("start")
        assertThat(started.isFirstStep).isTrue()
        assertThat(started.isLastStep).isTrue()
        assertThat(completed.stepId).isEqualTo(started.stepId)
        assertThat(completed.toStepId).isNull()
        assertThat(started.traceId).isEqualTo(resolution.traceId)
        assertThat(completed.traceId).isEqualTo(resolution.traceId)
    }

    @Test
    fun `offering step events carry the blob ref, experiment data and fallback step id`() = runTest {
        coEvery { mockWorkflowManager.workflowBlobRef("wf1234") } returns "blob-ref-1"
        coEvery { mockWorkflowManager.getWorkflowBody("wf1234") } returns workflow("wf1234", experimentOfferingStep())

        resolve()

        val expectedExperiment = WorkflowEvent.ExperimentData(experimentId = "exp_abc", experimentVariant = "b")
        val started = trackedEvents[0] as WorkflowEvent.StepStarted
        val completed = trackedEvents[1] as WorkflowEvent.StepCompleted
        assertThat(started.workflowBlobRef).isEqualTo("blob-ref-1")
        assertThat(started.experiment).isEqualTo(expectedExperiment)
        assertThat(started.fallbackOriginalStepId).isEqualTo("paywall_a")
        assertThat(completed.workflowBlobRef).isEqualTo("blob-ref-1")
        assertThat(completed.experiment).isEqualTo(expectedExperiment)
        assertThat(completed.fallbackOriginalStepId).isEqualTo("paywall_a")
    }

    @Test
    fun `offering step events have no experiment data without a blob ref`() = runTest {
        coEvery { mockWorkflowManager.workflowBlobRef("wf1234") } returns null
        coEvery { mockWorkflowManager.getWorkflowBody("wf1234") } returns workflow("wf1234", experimentOfferingStep())

        resolve()

        val started = trackedEvents[0] as WorkflowEvent.StepStarted
        val completed = trackedEvents[1] as WorkflowEvent.StepCompleted
        assertThat(started.workflowBlobRef).isNull()
        assertThat(started.experiment).isNull()
        assertThat(completed.workflowBlobRef).isNull()
        assertThat(completed.experiment).isNull()
    }

    @Test
    fun `offering step that cannot load its offering tracks started but not completed`() = runTest {
        coEvery { mockWorkflowManager.getWorkflowBody("wf1234") } returns offeringWorkflow("wf1234", "missing")

        val resolution = resolve() as CheckpointResolution.NoAction

        val started = trackedEvents.single() as WorkflowEvent.StepStarted
        assertThat(resolution.traceId).isEqualTo(started.traceId)
    }

    @Test
    fun `offering step events of a stale attempt are discarded so only the retried answer is tracked`() = runTest {
        var generation = 0
        configureRulesReadAt { generation }
        // The first attempt's config generation moves while it is resolving; the retry is stable.
        coEvery { mockWorkflowManager.getWorkflowBody("wf1234") } answers {
            if (generation == 0) generation++
            offeringWorkflow("wf1234", "default")
        }

        val resolution = resolve() as CheckpointResolution.MatchedOffering

        assertThat(offeringsFetched).isEqualTo(2)
        assertThat(resolution.traceId).isEqualTo("invocation-trace")
        assertThat(trackedEvents.map { it::class }).containsExactly(
            WorkflowEvent.StepStarted::class,
            WorkflowEvent.StepCompleted::class,
        )
        assertThat(trackedEvents.map { (it as WorkflowEvent).traceId }).containsOnly(resolution.traceId)
    }

    @Test
    fun `offering step ancillary fields do not prevent resolution`() = runTest {
        val step = offeringStep("default").copy(
            screenId = "screen-id",
            triggers = listOf(
                WorkflowTrigger(
                    name = "continue",
                    type = WorkflowTriggerType.ON_PRESS,
                    actionId = "action-id",
                    componentId = "component-id",
                ),
            ),
            outputs = mapOf("selected" to JsonPrimitive(true)),
            triggerActions = mapOf("action-id" to WorkflowTriggerAction.Unknown),
            metadata = JsonPrimitive("metadata"),
        )
        coEvery { mockWorkflowManager.getWorkflowBody("wf1234") } returns workflow("wf1234", step)

        assertThat(resolve()).isInstanceOf(CheckpointResolution.MatchedOffering::class.java)
    }

    @Test
    fun `offering step carrying a flat offering_identifier resolves to that offering`() = runTest {
        val step = offeringStep("default").copy(
            paramValues = mapOf("offering_identifier" to JsonPrimitive("default")),
        )
        coEvery { mockWorkflowManager.getWorkflowBody("wf1234") } returns workflow("wf1234", step)

        val resolution = resolve()

        assertThat(resolution).isInstanceOf(CheckpointResolution.MatchedOffering::class.java)
        assertThat((resolution as CheckpointResolution.MatchedOffering).offering.identifier).isEqualTo("default")
    }

    @Test
    fun `unsupported workflow shapes do not fall through to a later rule`() = runTest {
        val baseOfferingStep = offeringStep("default")
        val invalidWorkflows = listOf(
            workflow(
                "multiple-offering-steps",
                baseOfferingStep,
                baseOfferingStep.copy(id = "second-offering-step"),
            ),
            workflow(
                "mixed-offering-and-ui",
                baseOfferingStep,
                WorkflowStep("screen-step", "screen", screenId = "screen-id"),
            ),
            workflow(
                "mixed-ui-and-offering",
                WorkflowStep("screen-step", "screen", screenId = "screen-id"),
                baseOfferingStep,
            ),
            workflow("missing-initial-step", baseOfferingStep).copy(initialStepId = "missing-step"),
            workflow("mismatched-step-map-key", baseOfferingStep).copy(
                steps = mapOf("different-key" to baseOfferingStep),
            ),
            workflow("offering-without-identifier", baseOfferingStep.copy(paramValues = emptyMap())),
            workflow(
                "offering-with-non-string-identifier",
                baseOfferingStep.copy(paramValues = offeringParams(JsonPrimitive(42))),
            ),
            workflow(
                "offering-with-null-identifier",
                baseOfferingStep.copy(paramValues = offeringParams(JsonNull)),
            ),
            workflow(
                "offering-with-non-object-offering",
                baseOfferingStep.copy(paramValues = mapOf("offering" to JsonPrimitive("default"))),
            ),
            workflow("offering-with-blank-identifier", offeringStep("  ")),
        )
        configureRules(rule("wf-invalid"), rule("wf1234"))
        coEvery { mockWorkflowManager.getWorkflowBody("wf1234") } returns offeringWorkflow("wf1234", "default")

        invalidWorkflows.forEach { invalidWorkflow ->
            coEvery { mockWorkflowManager.getWorkflowBody("wf-invalid") } returns invalidWorkflow

            assertThat(noActionReason(resolve()))
                .describedAs(invalidWorkflow.displayName)
                .isEqualTo(CheckpointResolution.NoAction.Reason.CONFIGURATION_UNAVAILABLE)
        }
        assertThat(offeringsFetched).isZero()
        coVerify(exactly = 0) { mockWorkflowManager.getWorkflowBody("wf1234") }
    }

    @Test
    fun `a workflow with an invalid gate on any step does not fall through to a later rule`() = runTest {
        val invalidGates = listOf(
            JsonNull,
            JsonPrimitive("hard"),
            JsonObject(mapOf("type" to JsonPrimitive("unknown"))),
            JsonObject(mapOf("type" to JsonPrimitive("hard"))),
        )
        configureRules(rule("wf-invalid"), rule("wf1234"))
        coEvery { mockWorkflowManager.getWorkflowBody("wf1234") } returns uiWorkflow("wf1234")

        invalidGates.forEach { gate ->
            coEvery { mockWorkflowManager.getWorkflowBody("wf-invalid") } returns workflow(
                "wf-invalid",
                screenStep("first", "default"),
                screenStep("second", "default").gated(gate),
            )

            assertThat(noActionReason(resolve()))
                .describedAs(gate.toString())
                .isEqualTo(CheckpointResolution.NoAction.Reason.CONFIGURATION_UNAVAILABLE)
        }
        assertThat(offeringsFetched).isZero()
        coVerify(exactly = 0) { mockWorkflowManager.getWorkflowBody("wf1234") }
    }

    @Test
    fun `a workflow with soft and hard gates resolves`() = runTest {
        val workflow = workflow(
            "wf1234",
            screenStep("soft", "default").gated(JsonObject(mapOf("type" to JsonPrimitive("soft")))),
            screenStep("hard", "default").gated(
                JsonObject(
                    mapOf(
                        "type" to JsonPrimitive("hard"),
                        "entitlement_identifiers" to JsonArray(listOf(JsonPrimitive("pro"))),
                    ),
                ),
            ),
        )
        coEvery { mockWorkflowManager.getWorkflowBody("wf1234") } returns workflow

        assertThat(matchedWorkflow(resolve()).workflow).isEqualTo(workflow)
    }

    @Test
    fun `UI rule without UI config does not fall through to a later offering rule`() = runTest {
        configureRules(rule("wf-ui"), rule("wf-offering"))
        coEvery { mockWorkflowManager.getWorkflowBody("wf-ui") } returns uiWorkflow("wf-ui")
        coEvery { mockWorkflowManager.getWorkflowBody("wf-offering") } returns
            offeringWorkflow("wf-offering", "default")
        coEvery { mockUiConfigProvider.getUiConfig() } returns null

        assertThat(noActionReason(resolve()))
            .isEqualTo(CheckpointResolution.NoAction.Reason.CONFIGURATION_UNAVAILABLE)
        coVerify(exactly = 1) { mockUiConfigProvider.getUiConfig() }
        coVerify(exactly = 0) { mockWorkflowManager.getWorkflowBody(any()) }
        assertThat(offeringsFetched).isZero()
    }

    @Test
    fun `missing offering for offering rule does not fall through to a later UI rule`() = runTest {
        configureRules(rule("wf-offering"), rule("wf-ui"))
        coEvery { mockWorkflowManager.getWorkflowBody("wf-offering") } returns
            offeringWorkflow("wf-offering", "missing")
        coEvery { mockWorkflowManager.getWorkflowBody("wf-ui") } returns uiWorkflow("wf-ui")

        assertThat(noActionReason(resolve()))
            .isEqualTo(CheckpointResolution.NoAction.Reason.CONFIGURATION_UNAVAILABLE)
        assertThat(offeringsFetched).isEqualTo(1)
        coVerify(exactly = 0) { mockWorkflowManager.getWorkflowBody("wf-ui") }
    }

    @Test
    fun `offerings cancellation propagates`() = runTest {
        coEvery { mockWorkflowManager.getWorkflowBody("wf1234") } returns offeringWorkflow("wf1234", "default")
        resolver = CheckpointWorkflowResolverImpl(
            workflowManager = mockWorkflowManager,
            uiConfigProvider = mockUiConfigProvider,
            checkpointsConfigProvider = mockCheckpointsConfigProvider,
            audiencesConfigProvider = mockAudiencesConfigProvider,
            localRulesEvaluator = LocalRulesEvaluator(providers = emptyList(), currentAppUserId = { "user" }),
            getOfferings = { throw CancellationException("cancelled") },
        )

        val thrown = runCatching { resolve() }.exceptionOrNull()

        assertThat(thrown).isInstanceOf(CancellationException::class.java)
    }

    private object FailingDimensionProvider : RulesDimensionProvider {
        override val name = "device"
        override suspend fun dimensions(date: Date): Map<String, RulesDimensionValue> =
            throw IllegalStateException("no dimensions")
    }

    @Test
    fun `ad checkpoint resolves MatchedAd from the ad step's params`() = runTest {
        coEvery { mockWorkflowManager.getWorkflowBody("wf1234") } returns workflow("wf1234", adStep())

        val resolution = resolve() as CheckpointResolution.MatchedAd

        assertThat(resolution.adIdentifier).isEqualTo("ca-app-pub-1/2")
        assertThat(resolution.mediator).isEqualTo(AdMediatorName.AD_MOB)
        assertThat(resolution.adFormat).isEqualTo(AdFormat.REWARDED)
        assertThat(resolution.rewardVerificationEnabled).isTrue()
        assertThat(resolution.checkpointRuleId).isEqualTo("rule_wf1234")
        assertThat(offeringsFetched).isZero()
    }

    @Test
    fun `ad step mediator is matched to the known mediator whatever its case`() = runTest {
        listOf("admob", "AdMob", "ADMOB").forEach { mediator ->
            coEvery { mockWorkflowManager.getWorkflowBody("wf1234") } returns
                workflow("wf1234", adStep(mediator = mediator))

            assertThat((resolve() as CheckpointResolution.MatchedAd).mediator)
                .describedAs(mediator)
                .isEqualTo(AdMediatorName.AD_MOB)
        }
    }

    @Test
    fun `ad step with a mediator checkpoints do not know passes it through untouched`() = runTest {
        coEvery { mockWorkflowManager.getWorkflowBody("wf1234") } returns
            workflow("wf1234", adStep(mediator = "applovin"))

        assertThat((resolve() as CheckpointResolution.MatchedAd).mediator)
            .isEqualTo(AdMediatorName.fromString("applovin"))
    }

    @Test
    fun `ad step with a format the SDK does not know passes it through untouched`() = runTest {
        coEvery { mockWorkflowManager.getWorkflowBody("wf1234") } returns
            workflow("wf1234", adStep(adFormat = "holographic"))

        assertThat((resolve() as CheckpointResolution.MatchedAd).adFormat)
            .isEqualTo(AdFormat.fromString("holographic"))
    }

    @Test
    fun `ad step reward verification is off only when it is none`() = runTest {
        val expectations = mapOf<JsonElement?, Boolean>(
            null to true,
            JsonPrimitive("server_side") to true,
            JsonPrimitive("something_new") to true,
            JsonPrimitive(42) to true,
            JsonPrimitive("none") to false,
        )

        expectations.forEach { (rewardVerification, expected) ->
            coEvery { mockWorkflowManager.getWorkflowBody("wf1234") } returns
                workflow("wf1234", adStep(rewardVerification = rewardVerification))

            assertThat((resolve() as CheckpointResolution.MatchedAd).rewardVerificationEnabled)
                .describedAs(rewardVerification.toString())
                .isEqualTo(expected)
        }
    }

    @Test
    fun `ad step ancillary params do not prevent resolution`() = runTest {
        val step = adStep().let { it.copy(paramValues = it.paramValues + ("placement" to JsonPrimitive("home"))) }
        coEvery { mockWorkflowManager.getWorkflowBody("wf1234") } returns workflow("wf1234", step)

        assertThat(resolve()).isInstanceOf(CheckpointResolution.MatchedAd::class.java)
    }

    @Test
    fun `unsupported ad workflow shapes do not fall through to a later rule`() = runTest {
        val screenStep = WorkflowStep("screen-step", "screen", screenId = "screen-id")
        val invalidWorkflows = listOf(
            workflow("multiple-ad-steps", adStep(), adStep().copy(id = "second-ad-step")),
            workflow("mixed-ad-and-ui", adStep(), screenStep),
            workflow("mixed-ui-and-ad", screenStep, adStep()),
            workflow("mixed-ad-and-offering", adStep(), offeringStep("default")),
            workflow("ad-without-identifier", adStep().without("ad_identifier")),
            workflow("ad-without-mediator", adStep().without("mediator")),
            workflow("ad-without-format", adStep().without("ad_format")),
            workflow("ad-with-empty-identifier", adStep(adIdentifier = "")),
            workflow("ad-with-empty-mediator", adStep(mediator = "")),
            workflow("ad-with-empty-format", adStep(adFormat = "")),
            workflow("ad-with-non-string-identifier", adStep().with("ad_identifier", JsonPrimitive(42))),
            workflow("ad-with-non-string-mediator", adStep().with("mediator", JsonPrimitive(42))),
            workflow("ad-with-non-string-format", adStep().with("ad_format", JsonNull)),
        )
        configureRules(rule("wf-invalid"), rule("wf1234"))

        invalidWorkflows.forEach { invalidWorkflow ->
            coEvery { mockWorkflowManager.getWorkflowBody("wf-invalid") } returns invalidWorkflow

            assertThat(noActionReason(resolve()))
                .describedAs(invalidWorkflow.displayName)
                .isEqualTo(CheckpointResolution.NoAction.Reason.CONFIGURATION_UNAVAILABLE)
        }
        coVerify(exactly = 0) { mockWorkflowManager.getWorkflowBody("wf1234") }
    }

    @Test
    fun `ad step tracks step started then completed sharing the resolution trace id`() = runTest {
        coEvery { mockWorkflowManager.getWorkflowBody("wf1234") } returns workflow("wf1234", adStep())

        val resolution = resolve() as CheckpointResolution.MatchedAd

        assertThat(trackedEvents).hasSize(2)
        val started = trackedEvents[0] as WorkflowEvent.StepStarted
        val completed = trackedEvents[1] as WorkflowEvent.StepCompleted
        assertThat(started.workflowId).isEqualTo("wf1234")
        assertThat(started.stepId).isEqualTo("ad-step")
        assertThat(started.entryReason).isEqualTo("start")
        assertThat(started.isFirstStep).isTrue()
        assertThat(started.isLastStep).isTrue()
        assertThat(completed.stepId).isEqualTo(started.stepId)
        assertThat(completed.toStepId).isNull()
        assertThat(started.traceId).isEqualTo(resolution.traceId)
        assertThat(completed.traceId).isEqualTo(resolution.traceId)
    }

    @Test
    fun `ad step events carry the blob ref, experiment data and fallback step id`() = runTest {
        coEvery { mockWorkflowManager.workflowBlobRef("wf1234") } returns "blob-ref-1"
        val step = adStep().copy(metadata = experimentOfferingStep().metadata)
        coEvery { mockWorkflowManager.getWorkflowBody("wf1234") } returns workflow("wf1234", step)

        resolve()

        val expectedExperiment = WorkflowEvent.ExperimentData(experimentId = "exp_abc", experimentVariant = "b")
        val started = trackedEvents[0] as WorkflowEvent.StepStarted
        val completed = trackedEvents[1] as WorkflowEvent.StepCompleted
        assertThat(started.workflowBlobRef).isEqualTo("blob-ref-1")
        assertThat(started.experiment).isEqualTo(expectedExperiment)
        assertThat(started.fallbackOriginalStepId).isEqualTo("paywall_a")
        assertThat(completed.workflowBlobRef).isEqualTo("blob-ref-1")
        assertThat(completed.experiment).isEqualTo(expectedExperiment)
        assertThat(completed.fallbackOriginalStepId).isEqualTo("paywall_a")
    }

    @Test
    fun `ad step that cannot be served tracks started but not completed`() = runTest {
        coEvery { mockWorkflowManager.getWorkflowBody("wf1234") } returns
            workflow("wf1234", adStep().without("ad_identifier"))

        val resolution = resolve() as CheckpointResolution.NoAction

        val started = trackedEvents.single() as WorkflowEvent.StepStarted
        assertThat(resolution.traceId).isEqualTo(started.traceId)
    }

    @Test
    fun `ad step mixed with other steps tracks no step events`() = runTest {
        coEvery { mockWorkflowManager.getWorkflowBody("wf1234") } returns
            workflow("wf1234", adStep(), adStep().copy(id = "second-ad-step"))

        resolve()

        assertThat(trackedEvents).isEmpty()
    }

    @Test
    fun `ad step events of a stale attempt are discarded so only the retried answer is tracked`() = runTest {
        var generation = 0
        configureRulesReadAt { generation }
        // The first attempt's config generation moves while it is resolving; the retry is stable.
        coEvery { mockWorkflowManager.getWorkflowBody("wf1234") } answers {
            if (generation == 0) generation++
            workflow("wf1234", adStep())
        }

        val resolution = resolve() as CheckpointResolution.MatchedAd

        assertThat(trackedEvents.map { it::class }).containsExactly(
            WorkflowEvent.StepStarted::class,
            WorkflowEvent.StepCompleted::class,
        )
        assertThat(trackedEvents.map { (it as WorkflowEvent).traceId }).containsOnly(resolution.traceId)
    }

    private fun rule(workflowId: String) = CheckpointRule(
        id = "rule_$workflowId",
        audienceId = "aud_$workflowId",
        workflowId = workflowId,
    )

    private fun alwaysMatching(audienceId: String) = Audience(id = audienceId, rules = "true")

    private fun offering(
        identifier: String,
        placementIdentifier: String? = "test_placement",
        targetingRuleId: String? = "test_targeting_rule",
    ): Offering {
        val context = PresentedOfferingContext(
            offeringIdentifier = identifier,
            placementIdentifier = placementIdentifier,
            targetingContext = targetingRuleId?.let {
                PresentedOfferingContext.TargetingContext(
                    revision = 1,
                    ruleId = it,
                )
            },
        )
        val product = TestStoreProduct(
            id = "product_$identifier",
            name = "Test product",
            title = "Test product",
            description = "Test product",
            price = Price("$4.99", 4_990_000, "USD"),
            period = Period(1, Period.Unit.MONTH, "P1M"),
            presentedOfferingContext = context,
        )
        val packageObject = Package(
            identifier = PackageType.MONTHLY.identifier!!,
            packageType = PackageType.MONTHLY,
            product = product,
            presentedOfferingContext = context,
        )
        return Offering(
            identifier = identifier,
            serverDescription = "Test offering",
            metadata = emptyMap(),
            availablePackages = listOf(packageObject),
        )
    }

    private fun assertOfferingCheckpointContext(offering: Offering) {
        val packageObject = offering.availablePackages.single()
        val product = packageObject.product
        val contexts = buildList {
            add(packageObject.presentedOfferingContext)
            add(product.presentedOfferingContext)
            add(product.defaultOption?.presentedOfferingContext)
            addAll(product.subscriptionOptions.orEmpty().map { it.presentedOfferingContext })
        }

        assertThat(contexts).doesNotContainNull()
        assertThat(contexts.map { it?.checkpointIdentifier }).containsOnly(checkpointId)
        assertThat(contexts.map { it?.placementIdentifier }).containsOnly("test_placement")
        assertThat(contexts.map { it?.targetingContext?.ruleId }).containsOnly("test_targeting_rule")
    }

    private fun configureAudiences(vararg audiences: Audience) {
        coEvery { mockAudiencesConfigProvider.getAudiences() } returns audiences.associateBy { it.id }
    }

    private fun configureRules(vararg rules: CheckpointRule) {
        configureResolution(
            CheckpointRulesResolution.Found(
                checkpoint = CheckpointResponse(rules = rules.toList()),
                configGeneration = 0,
            ),
        )
    }

    private fun configureResolution(resolution: CheckpointRulesResolution) {
        coEvery { mockCheckpointsConfigProvider.resolveCheckpoint(checkpointId) } returns resolution
    }

    /**
     * Rules that are always read against whatever [generation] is current, so an attempt only looks stale if the
     * generation moves after its own read.
     */
    private fun configureRulesReadAt(generation: () -> Int) {
        coEvery { mockCheckpointsConfigProvider.resolveCheckpoint(checkpointId) } answers {
            CheckpointRulesResolution.Found(
                checkpoint = CheckpointResponse(rules = listOf(rule("wf1234"))),
                configGeneration = generation(),
            )
        }
        every { mockCheckpointsConfigProvider.isCurrent(any()) } answers {
            firstArg<CheckpointRulesResolution.Found>().configGeneration == generation()
        }
    }

    /** A manager serving one checkpoint and one always-matching audience, running [onSnapshotRead] on each read. */
    private fun stalenessManager(generation: AtomicInteger, onSnapshotRead: () -> Unit): RemoteConfigManager =
        mockk<RemoteConfigManager>().also { manager ->
            every { manager.configGeneration } answers { generation.get() }
            coEvery {
                manager.blobData(
                    RemoteConfigTopic.CheckpointRules,
                    checkpointId,
                    any<(ByteArray) -> CheckpointResponse?>(),
                )
            } returns CheckpointResponse(rules = listOf(rule("wf1234")))
            coEvery {
                manager.blobData(
                    RemoteConfigTopic.Audiences,
                    "default",
                    any<(ByteArray) -> Map<String, Audience>?>(),
                )
            } answers {
                onSnapshotRead()
                mapOf("aud_wf1234" to Audience(id = "aud_wf1234", rules = """{"==":[1,1]}"""))
            }
        }

    private suspend fun configureCachedSchedules(
        vararg schedules: String,
        scheduledAudience: String = "aud_wf1234",
    ): RemoteConfigManager {
        val scheduledRules = schedules.mapIndexed { index, schedule ->
            """{"audience_id":"$scheduledAudience","workflow_id":"scheduled-$index","schedule":$schedule}"""
        }
        val rules = scheduledRules + """{"audience_id":"aud_wf1234","workflow_id":"wf1234"}"""
        val blob = """{"rules":[${rules.joinToString(",")}]}""".encodeToByteArray()
        val manager = stalenessManager(AtomicInteger(0)) {}
        coEvery { manager.committedTopicOrNull(RemoteConfigTopic.CheckpointRules) } returns
            ConfigTopic(mapOf(checkpointId to RemoteConfiguration.ConfigItem(blobRef = "rules", prefetch = true)))
        coEvery {
            manager.blobData(RemoteConfigTopic.CheckpointRules, checkpointId, any<(ByteArray) -> CheckpointResponse?>())
        } answers { thirdArg<(ByteArray) -> CheckpointResponse?>()(blob) }
        val provider = CheckpointsConfigProvider(manager)
        provider.warm(generation = 0)
        resolver = resolverBackedBy(manager, provider)
        return manager
    }

    private suspend fun workflowAt(epochMillis: Long): String {
        nowMillis = epochMillis
        return matchedWorkflow(resolve()).workflow.id
    }

    private fun resolverBackedBy(
        manager: RemoteConfigManager,
        checkpointsConfigProvider: CheckpointsConfigProvider = CheckpointsConfigProvider(manager),
    ) = CheckpointWorkflowResolverImpl(
        workflowManager = mockWorkflowManager,
        uiConfigProvider = mockUiConfigProvider,
        checkpointsConfigProvider = checkpointsConfigProvider,
        audiencesConfigProvider = AudiencesConfigProvider(manager),
        localRulesEvaluator = LocalRulesEvaluator(providers = emptyList(), currentAppUserId = { "user" }),
        getOfferings = { mockOfferings },
        dateProvider = dateProvider,
    )

    private suspend fun resolve(): CheckpointResolution =
        resolver.resolve(checkpointId, emptyMap(), traceId = "invocation-trace")

    private fun noActionReason(resolution: CheckpointResolution): CheckpointResolution.NoAction.Reason =
        (resolution as CheckpointResolution.NoAction).reason

    private fun matchedWorkflow(resolution: CheckpointResolution): CheckpointResolution.MatchedWorkflow =
        resolution as CheckpointResolution.MatchedWorkflow

    private fun uiWorkflow(id: String): PublishedWorkflow = PublishedWorkflow(
        id = id,
        displayName = "UI workflow",
        initialStepId = "screen-step",
        steps = mapOf("screen-step" to screenStep("screen-step", "default")),
        screens = emptyMap(),
    )

    private fun offeringWorkflow(
        id: String,
        offeringIdentifier: String,
        stepId: String = "offering-step",
    ): PublishedWorkflow = PublishedWorkflow(
        id = id,
        displayName = "Offering workflow",
        initialStepId = stepId,
        steps = mapOf(stepId to offeringStep(offeringIdentifier).copy(id = stepId)),
        screens = emptyMap(),
    )

    private fun workflow(id: String, vararg steps: WorkflowStep): PublishedWorkflow = PublishedWorkflow(
        id = id,
        displayName = id,
        initialStepId = steps.first().id,
        steps = steps.associateBy { it.id },
        screens = emptyMap(),
    )

    private fun experimentOfferingStep(): WorkflowStep = offeringStep("default").copy(
        metadata = JsonObject(
            mapOf(
                "experiment_id" to JsonPrimitive("exp_abc"),
                "experiment_variant" to JsonPrimitive("b"),
                "fallback_original_step_id" to JsonPrimitive("paywall_a"),
            ),
        ),
    )

    private fun offeringStep(offeringIdentifier: String): WorkflowStep = WorkflowStep(
        id = "offering-step",
        type = "offering",
        paramValues = offeringParams(offeringIdentifier),
    )

    private fun screenStep(id: String, offeringIdentifier: String?): WorkflowStep = WorkflowStep(
        id = id,
        type = "screen",
        screenId = "screen-id",
        paramValues = offeringParams(offeringIdentifier),
    )

    private fun WorkflowStep.gated(gate: JsonElement): WorkflowStep = copy(paramValues = paramValues + ("gating" to gate))

    private fun offeringParams(offeringIdentifier: String?) =
        offeringIdentifier?.let { offeringParams(JsonPrimitive(it)) }.orEmpty()

    private fun offeringParams(identifier: JsonElement) =
        mapOf("offering" to JsonObject(mapOf("identifier" to identifier)))

    private fun adStep(
        adIdentifier: String = "ca-app-pub-1/2",
        mediator: String = "admob",
        adFormat: String = "rewarded",
        rewardVerification: JsonElement? = null,
    ): WorkflowStep = WorkflowStep(
        id = "ad-step",
        type = "ad",
        paramValues = buildMap {
            put("ad_identifier", JsonPrimitive(adIdentifier))
            put("mediator", JsonPrimitive(mediator))
            put("ad_format", JsonPrimitive(adFormat))
            rewardVerification?.let { put("reward_verification", it) }
        },
    )

    private fun WorkflowStep.without(param: String): WorkflowStep = copy(paramValues = paramValues - param)

    private fun WorkflowStep.with(param: String, value: JsonElement): WorkflowStep =
        copy(paramValues = paramValues + (param to value))
}
