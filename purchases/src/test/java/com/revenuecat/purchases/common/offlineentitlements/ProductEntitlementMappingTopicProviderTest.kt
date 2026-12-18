package com.revenuecat.purchases.common.offlineentitlements

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.revenuecat.purchases.LogHandler
import com.revenuecat.purchases.LogLevel
import com.revenuecat.purchases.common.Config as PurchasesConfig
import com.revenuecat.purchases.common.currentLogHandler
import com.revenuecat.purchases.common.remoteconfig.ConfigTopic
import com.revenuecat.purchases.common.remoteconfig.RemoteConfigManager
import com.revenuecat.purchases.common.remoteconfig.RemoteConfigTopic
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import org.assertj.core.api.Assertions.assertThat
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(manifest = Config.NONE)
internal class ProductEntitlementMappingTopicProviderTest {

    private lateinit var manager: RemoteConfigManager
    private lateinit var provider: ProductEntitlementMappingTopicProvider
    private val logs = mutableListOf<Pair<LogLevel, String>>()
    private val originalLogHandler = currentLogHandler
    private val originalLogLevel = PurchasesConfig.logLevel

    @Before
    fun setUp() {
        PurchasesConfig.logLevel = LogLevel.VERBOSE
        currentLogHandler = object : LogHandler {
            override fun v(tag: String, msg: String) = Unit
            override fun d(tag: String, msg: String) { logs += LogLevel.DEBUG to msg }
            override fun i(tag: String, msg: String) = Unit
            override fun w(tag: String, msg: String) { logs += LogLevel.WARN to msg }
            override fun e(tag: String, msg: String, throwable: Throwable?) = Unit
        }
        manager = mockk()
        provider = ProductEntitlementMappingTopicProvider(manager)
        every { manager.configGeneration } returns 0
        coEvery {
            manager.committedTopicAfterInFlightRefresh(RemoteConfigTopic.ProductEntitlementMapping)
        } returns ConfigTopic(emptyMap())
    }

    @After
    fun tearDown() {
        currentLogHandler = originalLogHandler
        PurchasesConfig.logLevel = originalLogLevel
    }

    @Test
    fun `getProductEntitlementMapping decodes the default blob`() = runTest {
        val blob = """
            {
              "product_entitlement_mapping": {
                "monthly": {
                  "product_identifier": "monthly",
                  "base_plan_id": "monthly-base-plan",
                  "entitlements": ["pro"]
                }
              }
            }
        """.trimIndent().toByteArray()
        stubBlobRead(blob)

        val result = provider.getProductEntitlementMapping()

        assertThat(result?.mapping?.mappings).containsOnlyKeys("monthly")
        assertThat(result?.mapping?.mappings?.get("monthly")).isEqualTo(
            ProductEntitlementMapping.Mapping(
                productIdentifier = "monthly",
                basePlanId = "monthly-base-plan",
                entitlements = listOf("pro"),
            ),
        )
        coVerify(exactly = 1) {
            manager.blobData(
                RemoteConfigTopic.ProductEntitlementMapping,
                "default",
                any<(ByteArray) -> ProductEntitlementMappingSnapshot?>(),
            )
        }
    }

    @Test
    fun `getProductEntitlementMapping waits for in-flight refresh before reading a warm blob`() = runTest {
        val oldBlob = """{"product_entitlement_mapping":{"old":{"product_identifier":"old","entitlements":[]}}}"""
            .toByteArray()
        val refreshedBlob =
            """{"product_entitlement_mapping":{"new":{"product_identifier":"new","entitlements":[]}}}"""
                .toByteArray()
        var currentBlob = oldBlob
        coEvery {
            manager.committedTopicAfterInFlightRefresh(RemoteConfigTopic.ProductEntitlementMapping)
        } answers {
            currentBlob = refreshedBlob
            ConfigTopic(emptyMap())
        }
        coEvery {
            manager.blobData(
                RemoteConfigTopic.ProductEntitlementMapping,
                "default",
                any<(ByteArray) -> ProductEntitlementMappingSnapshot?>(),
            )
        } answers {
            thirdArg<(ByteArray) -> ProductEntitlementMappingSnapshot?>().invoke(currentBlob)
        }

        val result = provider.getProductEntitlementMapping()

        assertThat(result?.mapping?.mappings).containsOnlyKeys("new")
        coVerify(exactly = 1) {
            manager.committedTopicAfterInFlightRefresh(RemoteConfigTopic.ProductEntitlementMapping)
        }
    }

    @Test
    fun `getProductEntitlementMapping falls back to fetch-capable topic read when no committed topic is available`() = runTest {
        val oldBlob = """{"product_entitlement_mapping":{"old":{"product_identifier":"old","entitlements":[]}}}"""
            .toByteArray()
        stubBlobRead(oldBlob)
        coEvery {
            manager.committedTopicAfterInFlightRefresh(RemoteConfigTopic.ProductEntitlementMapping)
        } returns null
        coEvery { manager.topic(RemoteConfigTopic.ProductEntitlementMapping) } returns ConfigTopic(emptyMap())

        val result = provider.getProductEntitlementMapping()

        assertThat(result?.mapping?.mappings).containsOnlyKeys("old")
        coVerify(exactly = 1) { manager.topic(RemoteConfigTopic.ProductEntitlementMapping) }
        coVerify(exactly = 1) {
            manager.blobData(
                RemoteConfigTopic.ProductEntitlementMapping,
                "default",
                any<(ByteArray) -> ProductEntitlementMappingSnapshot?>(),
            )
        }
    }

    @Test
    fun `getProductEntitlementMapping reads again when the config generation changes during the read`() = runTest {
        val oldBlob = """{"product_entitlement_mapping":{"old":{"product_identifier":"old","entitlements":[]}}}"""
            .toByteArray()
        val newBlob = """{"product_entitlement_mapping":{"new":{"product_identifier":"new","entitlements":[]}}}"""
            .toByteArray()
        var reads = 0
        every { manager.configGeneration } returnsMany listOf(0, 1)
        coEvery {
            manager.blobData(
                RemoteConfigTopic.ProductEntitlementMapping,
                "default",
                any<(ByteArray) -> ProductEntitlementMappingSnapshot?>(),
            )
        } answers {
            thirdArg<(ByteArray) -> ProductEntitlementMappingSnapshot?>().invoke(if (reads++ == 0) oldBlob else newBlob)
        }

        val result = provider.getProductEntitlementMapping()

        assertThat(result?.mapping?.mappings).containsOnlyKeys("new")
        coVerify(exactly = 2) {
            manager.blobData(
                RemoteConfigTopic.ProductEntitlementMapping,
                "default",
                any<(ByteArray) -> ProductEntitlementMappingSnapshot?>(),
            )
        }
    }

    @Test
    fun `getProductEntitlementMapping returns null when the default blob is unavailable`() = runTest {
        coEvery {
            manager.blobData(
                RemoteConfigTopic.ProductEntitlementMapping,
                "default",
                any<(ByteArray) -> ProductEntitlementMappingSnapshot?>(),
            )
        } returns null

        assertThat(provider.getProductEntitlementMapping()).isNull()
        assertThat(logs).contains(
            LogLevel.DEBUG to "Product entitlement mapping not found in Remote Config.",
        )
    }

    @Test
    fun `getProductEntitlementMapping returns null when the default blob is malformed`() = runTest {
        stubBlobRead("{ malformed".toByteArray())

        assertThat(provider.getProductEntitlementMapping()).isNull()
        assertThat(logs).anySatisfy { (level, message) ->
            assertThat(level).isEqualTo(LogLevel.WARN)
            assertThat(message).startsWith("Failed decoding product entitlement mapping from Remote Config:")
        }
    }

    @Test
    fun `getProductEntitlementMapping returns an empty mapping for a valid empty blob`() = runTest {
        stubBlobRead("""{"product_entitlement_mapping":{}}""".toByteArray())

        assertThat(provider.getProductEntitlementMapping()?.mapping?.mappings).isEmpty()
    }

    @Test
    fun `getProductEntitlementMapping returns null when the mapping envelope is missing`() = runTest {
        stubBlobRead("{}".toByteArray())

        assertThat(provider.getProductEntitlementMapping()).isNull()
    }

    private fun stubBlobRead(blob: ByteArray) {
        coEvery {
            manager.blobData(
                RemoteConfigTopic.ProductEntitlementMapping,
                "default",
                any<(ByteArray) -> ProductEntitlementMappingSnapshot?>(),
            )
        } answers {
            thirdArg<(ByteArray) -> ProductEntitlementMappingSnapshot?>().invoke(blob)
        }
    }
}
