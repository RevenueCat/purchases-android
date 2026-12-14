@file:OptIn(InternalRevenueCatAPI::class)

package com.revenuecat.purchases

import android.content.Context
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.revenuecat.purchases.checkpoints.CheckpointResolution
import com.revenuecat.purchases.checkpoints.CheckpointType
import com.revenuecat.purchases.checkpoints.toCheckpointEvent
import com.revenuecat.purchases.common.SyncDispatcher
import com.revenuecat.purchases.common.audiences.Audience
import com.revenuecat.purchases.common.caching.DeviceCache
import com.revenuecat.purchases.common.checkpoints.CheckpointRuleDeliveryStore
import com.revenuecat.purchases.common.checkpoints.CheckpointsConfigProvider
import com.revenuecat.purchases.common.networking.RCContainerTestData
import com.revenuecat.purchases.common.remoteconfig.ConfigTopic
import com.revenuecat.purchases.common.remoteconfig.PersistedRemoteConfigurationState
import com.revenuecat.purchases.common.remoteconfig.RemoteConfigBlobStore
import com.revenuecat.purchases.common.remoteconfig.RemoteConfigDiskCache
import com.revenuecat.purchases.common.remoteconfig.RemoteConfigManager
import com.revenuecat.purchases.common.remoteconfig.RemoteConfigTopicStore
import com.revenuecat.purchases.common.remoteconfig.RemoteConfiguration
import com.revenuecat.purchases.common.workflows.PublishedWorkflow
import com.revenuecat.purchases.common.workflows.WorkflowStep
import com.revenuecat.purchases.identity.IdentityManager
import com.revenuecat.purchases.subscriberattributes.SubscriberAttributesManager
import io.mockk.Runs
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.just
import io.mockk.mockk
import io.mockk.spyk
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.JsonPrimitive
import org.assertj.core.api.Assertions.assertThat
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.SQLiteMode
import java.util.Date

@RunWith(AndroidJUnit4::class)
@Config(manifest = Config.NONE)
@SQLiteMode(SQLiteMode.Mode.NATIVE)
internal class CheckpointFrequencyCapIntegrationTest : BasePurchasesTest() {
    private fun openSdk(): Pair<IdentityManager, DeviceCache> {
        val preferences = mockContext.getSharedPreferences("checkpoint-test", Context.MODE_PRIVATE)
        val cache = spyk(DeviceCache(preferences, "test-api-key"))
        every { cache.cacheCustomerInfo(any(), any()) } just Runs
        val attributes = mockk<SubscriberAttributesManager>(relaxed = true)
        every { attributes.synchronizeSubscriberAttributesForAllUsers(any(), any(), any()) } answers {
            thirdArg<() -> Unit>().invoke()
        }
        val identity = IdentityManager(
            appConfig = appConfig,
            deviceCache = cache,
            subscriberAttributesCache = mockk(relaxed = true),
            subscriberAttributesManager = attributes,
            offeringsCache = mockk(relaxed = true),
            remoteConfigManager = mockk(relaxed = true),
            backend = mockk(relaxed = true) {
                every { logIn(any(), any(), any(), any()) } answers {
                    thirdArg<(CustomerInfo, Boolean) -> Unit>().invoke(mockInfo, true)
                }
            },
            offlineEntitlementsManager = mockk(relaxed = true),
            dispatcher = SyncDispatcher(),
            paywallAssetWarming = mockk(relaxed = true),
            tokenManager = mockk(relaxed = true) { every { currentIdentitySources(any()) } returns null },
            tokenAPI = mockk(),
        )
        val disk = RemoteConfigDiskCache(mockContext)
        val blobs = RemoteConfigBlobStore(mockContext)
        val config = RemoteConfigManager(
            backend = mockk(),
            diskCache = disk,
            blobStore = blobs,
            topicStore = RemoteConfigTopicStore { disk.read()?.topics?.get(it.wireName) },
            sourceProvider = mockk(),
            blobFetcher = mockk {
                coEvery { ensureDownloaded(any<String>()) } answers { blobs.contains(firstArg()) }
            },
        )
        buildPurchases(
            anonymous = false,
            checkpointsConfigProvider = CheckpointsConfigProvider(config),
            deviceCache = cache,
            identityManager = identity,
        )
        return identity to cache
    }

    private fun configureRules(
        rules: ByteArray = checkNotNull(javaClass.getResource("/checkpoints/frequency_cap_of_one.json")).readBytes(),
    ) {
        val ref = RCContainerTestData.refOf(rules)
        assertThat(RemoteConfigBlobStore(mockContext).write(ref, rules)).isTrue()
        val persisted = PersistedRemoteConfigurationState(
            domain = "fixture",
            manifest = "fixture",
            activeTopics = listOf("checkpoint_rules"),
            topics = mapOf("checkpoint_rules" to ConfigTopic(mapOf("local" to RemoteConfiguration.ConfigItem(ref)))),
        )
        assertThat(RemoteConfigDiskCache(mockContext).write(persisted)).isTrue()
        every { mockDateProvider.now } returns Date(1_000_000)

        coEvery { mockAudiencesConfigProvider.getAudiences() } returns mapOf("all" to Audience("all", "true"))
        coEvery { mockUiConfigProvider.getUiConfig() } returns mockk()
        every { mockEventsManager.track(any()) } just Runs
        val offerings = mockk<Offerings> {
            every { all } returns mapOf("local" to Offering("local", "", emptyMap(), emptyList()))
        }
        every { mockOfferingsManager.getOfferings(any(), any(), any(), any()) } answers {
            arg<(Offerings) -> Unit>(3).invoke(offerings)
        }
    }

    @Test
    fun `original delivery caps fallback-only target`() = runTest {
        verifySharedFallbackHistory(firstIsFallback = false)
    }

    @Test
    fun `fallback-only delivery caps original target`() = runTest {
        verifySharedFallbackHistory(firstIsFallback = true)
    }

    private suspend fun verifySharedFallbackHistory(firstIsFallback: Boolean) {
        fun payload(useFallback: Boolean): ByteArray {
            val requirements = if (useFallback) {
                """, "required_features":{"future":{"type":"rule","rule_id":"lookup"}}"""
            } else ""
            return """{"rules":[
                {"id":"source","audience_id":"all","workflow_id":"original"$requirements,
                 "timing_frequency_predicate":{"<":[{"rc.eventCount":["rule_delivered","source","ever"]},1]}},
                {"id":"next","audience_id":"all","workflow_id":"next"}
            ],"fallback_rules":{"lookup":{
                "id":"source","audience_id":"all","workflow_id":"generated",
                "timing_frequency_predicate":{"<":[{"rc.eventCount":["rule_delivered","source","ever"]},1]}
            }}}""".encodeToByteArray()
        }
        val step = WorkflowStep(id = "offer", type = "offering", paramValues = mapOf("offering_identifier" to JsonPrimitive("local")))
        coEvery { mockWorkflowManager.getWorkflowBody(any()) } answers {
            PublishedWorkflow(firstArg(), "Local", step.id, steps = mapOf(step.id to step), screens = emptyMap())
        }
        configureRules(payload(firstIsFallback))
        openSdk()
        suspend fun winner() = purchases.internalResolveCheckpoint("local", emptyMap(), "trace") as CheckpointResolution.MatchedOffering
        val abandoned = winner()
        coVerify(exactly = 1) { mockWorkflowManager.getWorkflowBody(if (firstIsFallback) "generated" else "original") }
        assertThat(abandoned.checkpointRuleId).isEqualTo("source")
        assertThat(abandoned.toCheckpointEvent("local", Date(1_000_000), CheckpointType.CUSTOM).checkpointRuleId)
            .isEqualTo("source")
        assertThat(winner().checkpointRuleId).isEqualTo("source")
        abandoned.confirmPresentation()
        configureRules(payload(!firstIsFallback))
        openSdk()
        assertThat(winner().checkpointRuleId).isEqualTo("next")
        val database = CheckpointRuleDeliveryStore.directory(mockContext).listFiles { it.name.endsWith(".db") }
        CheckpointRuleDeliveryStore(mockContext, checkNotNull(database).single().name).use {
            assertThat(it.countDeliveriesInWindow("source", 1_000_000, 1_000_000)).isEqualTo(1L)
            assertThat(it.countDeliveriesInWindow("lookup", 1_000_000, 1_000_000)).isZero()
            assertThat(it.countDeliveriesInWindow("next", 1_000_000, 1_000_000)).isZero()
        }
    }

    @Test
    fun `confirming a terminal offering once exhausts its cap`() = runTest {
        configureRules()
        val step = WorkflowStep(
            id = "offer",
            type = "offering",
            paramValues = mapOf("offering_identifier" to JsonPrimitive("local")),
        )
        coEvery { mockWorkflowManager.getWorkflowBody(any()) } answers {
            PublishedWorkflow(firstArg(), "Local", step.id, steps = mapOf(step.id to step), screens = emptyMap())
        }
        openSdk()
        suspend fun winner() = purchases.internalResolveCheckpoint("local", emptyMap(), "trace") as CheckpointResolution.MatchedOffering
        assertThat(winner().checkpointRuleId).isEqualTo("first")
        val presented = winner()
        assertThat(presented.checkpointRuleId).isEqualTo("first")
        presented.confirmPresentation()
        assertThat(winner().checkpointRuleId).isEqualTo("fallback")
    }

    @Test
    fun `offline checkpoint chooses the capped workflow until its presentation is confirmed`() = runTest {
        configureRules()
        coEvery { mockWorkflowManager.getWorkflowBody(any()) } answers {
            PublishedWorkflow(
                id = firstArg(),
                displayName = "Local",
                initialStepId = "screen",
                steps = mapOf("screen" to WorkflowStep(id = "screen", type = "screen", screenId = "s")),
                screens = emptyMap(),
            )
        }
        openSdk()
        suspend fun winner() = purchases.internalResolveCheckpoint("local", emptyMap(), "trace") as CheckpointResolution.MatchedWorkflow
        val abandoned = winner()
        val presented = winner()
        assertThat(abandoned.checkpointRuleId).isEqualTo("first")
        assertThat(presented.checkpointRuleId).isEqualTo("first")
        presented.confirmPresentation()
        presented.confirmPresentation()
        assertThat(winner().checkpointRuleId).isEqualTo("fallback")

        val database = CheckpointRuleDeliveryStore.directory(mockContext).listFiles { file -> file.name.endsWith(".db") }
        CheckpointRuleDeliveryStore(mockContext, checkNotNull(database).single().name).use {
            assertThat(it.countDeliveriesInWindow("first", 1_000_000, 1_000_000)).isEqualTo(1L)
        }
        val (identity, _) = openSdk()
        assertThat(winner().checkpointRuleId).isEqualTo("fallback")

        identity.logIn("another-user", { _, _ -> }, { error(it.toString()) })
        val previousUserHit = winner()
        assertThat(previousUserHit.checkpointRuleId).isEqualTo("first")
        val beforeLogout = winner()
        previousUserHit.confirmPresentation()
        assertThat(winner().checkpointRuleId).isEqualTo("fallback")
        identity.logOut { assertThat(it).isNull() }
        beforeLogout.confirmPresentation()
        assertThat(winner().checkpointRuleId).isEqualTo("first")
    }
}
