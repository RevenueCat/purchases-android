package com.revenuecat.purchases.common.uiconfig

import com.revenuecat.purchases.ColorAlias
import com.revenuecat.purchases.FontAlias
import com.revenuecat.purchases.InternalRevenueCatAPI
import com.revenuecat.purchases.LogHandler
import com.revenuecat.purchases.UiConfig
import com.revenuecat.purchases.assertErrorLog
import com.revenuecat.purchases.common.currentLogHandler
import com.revenuecat.purchases.common.remoteconfig.ConfigTopic
import com.revenuecat.purchases.common.remoteconfig.RemoteConfigManager
import com.revenuecat.purchases.common.remoteconfig.RemoteConfigTopic
import com.revenuecat.purchases.common.remoteconfig.RemoteConfiguration
import com.revenuecat.purchases.paywalls.components.common.LocaleId
import com.revenuecat.purchases.paywalls.components.common.VariableLocalizationKey
import com.revenuecat.purchases.paywalls.components.properties.FontStyle
import io.mockk.CapturingSlot
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.coVerifyOrder
import io.mockk.every
import io.mockk.mockk
import io.mockk.slot
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import kotlinx.serialization.json.putJsonObject
import org.assertj.core.api.Assertions.assertThat
import org.junit.After
import org.junit.Before
import org.junit.Test

@OptIn(InternalRevenueCatAPI::class)
internal class UiConfigProviderTest {

    private val manager = mockk<RemoteConfigManager>()
    private val provider = UiConfigProvider(manager)

    // This is a plain JUnit test (no Robolectric), so the default log handler's android.util.Log calls aren't
    // mocked. Swap in a no-op handler so the undecodable-merge path can log without blowing up.
    private val originalLogHandler = currentLogHandler

    @Before
    fun setUp() {
        every { manager.configGeneration } returns 0
        // Defaults for the outcome classification a failed resolve now runs; per-test stubs override them.
        every { manager.isDisabled } returns false
        coEvery { manager.topic(RemoteConfigTopic.UiConfig) } returns uiConfigTopic()
        coEvery { manager.committedTopicOrNull(RemoteConfigTopic.UiConfig) } returns null
        coEvery { manager.committedTopicAfterInFlightRefresh(RemoteConfigTopic.UiConfig) } returns null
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
    fun `getUiConfig decodes the merged four-part object into one UiConfig`() = runTest {
        // Production serves every ui_config part (app, localizations, variable_config, custom_variables) as
        // its own blob-ref item under the topic — never as inline item metadata. An earlier revision read
        // item.metadata directly, which silently produced an all-defaults UiConfig against real backend data.
        val requestedKeys = stubMergedRead(
            buildJsonObject {
                putJsonObject("app") {
                    put("colors", buildJsonObject {})
                    put("fonts", buildJsonObject {})
                }
                putJsonObject("localizations") {
                    putJsonObject("en_US") { put("day", "Day") }
                }
                putJsonObject("variable_config") {
                    putJsonObject("variable_compatibility_map") { put("old_var", "new_var") }
                    put("function_compatibility_map", buildJsonObject {})
                }
                putJsonObject("custom_variables") {
                    putJsonObject("user_name") {
                        put("type", "string")
                        put("default_value", "Friend")
                    }
                }
            },
        )

        val uiConfig = provider.getUiConfig()

        assertThat(requestedKeys.captured)
            .containsExactly("app", "localizations", "variable_config", "custom_variables")
        val resolvedUiConfig = requireNotNull(uiConfig)
        assertThat(resolvedUiConfig.localizations)
            .isEqualTo(mapOf(LocaleId("en_US") to mapOf(VariableLocalizationKey.DAY to "Day")))
        assertThat(resolvedUiConfig.variableConfig.variableCompatibilityMap).isEqualTo(mapOf("old_var" to "new_var"))
        assertThat(resolvedUiConfig.customVariables).containsKey("user_name")
        assertThat(resolvedUiConfig.customVariables["user_name"]?.type).isEqualTo("string")
        assertThat(resolvedUiConfig.customVariables["user_name"]?.defaultValue).isEqualTo("Friend")
    }

    @Test
    fun `getUiConfig decodes a font whose discriminator uses the real backend key`() = runTest {
        // Regression test: the backend sends FontInfo's sealed-type discriminator under "type" (as in this
        // real payload shape). The merge decode must use a Json instance that resolves that key correctly
        // (JsonTools.json), not JsonProvider.defaultJson, whose classDiscriminator is overridden to
        // "discriminator" for BackendEvent and would silently drop the font instead of decoding it.
        stubMergedRead(
            buildJsonObject {
                putJsonObject("app") {
                    put("colors", buildJsonObject {})
                    putJsonObject("fonts") {
                        putJsonObject("primary") {
                            putJsonObject("android") {
                                put("type", "name")
                                put("value", "CinzelDecorative-Bold")
                                put("url", "https://fonts.pawwalls.com/1195295_cb0a3b55_5b882c667007133983d5.ttf")
                                put("hash", "a388d4f6e855b334da95b975bb30bf4d")
                                put("family", "Cinzel Decorative")
                                put("weight", 700)
                                put("style", "normal")
                            }
                        }
                    }
                }
                put("localizations", buildJsonObject {})
                putJsonObject("variable_config") {
                    put("variable_compatibility_map", buildJsonObject {})
                    put("function_compatibility_map", buildJsonObject {})
                }
                put("custom_variables", buildJsonObject {})
            },
        )

        val uiConfig = requireNotNull(provider.getUiConfig())

        assertThat(uiConfig.app.fonts).containsKey(FontAlias("primary"))
        assertThat(uiConfig.app.fonts[FontAlias("primary")]?.android).isEqualTo(
            UiConfig.AppConfig.FontsConfig.FontInfo.Name(
                value = "CinzelDecorative-Bold",
                url = "https://fonts.pawwalls.com/1195295_cb0a3b55_5b882c667007133983d5.ttf",
                hash = "a388d4f6e855b334da95b975bb30bf4d",
                family = "Cinzel Decorative",
                weight = 700,
                style = FontStyle.NORMAL,
            ),
        )
    }

    @Test
    fun `getUiConfig returns null when the merged read returns null`() = runTest {
        // mergeItemsBlobData is all-or-nothing: any unresolvable part nulls the whole merge, so the provider
        // returns no UiConfig rather than a partially-populated or default one.
        coEvery {
            manager.mergeItemsBlobData(RemoteConfigTopic.UiConfig, any(), any<(JsonObject) -> UiConfig?>())
        } returns null

        val uiConfig = provider.getUiConfig()

        assertThat(uiConfig).isNull()
    }

    @Test
    fun `getUiConfig returns null when the merged object doesn't decode`() = runTest {
        // A localizations part that isn't the expected locale->map shape makes the whole merged object
        // undecodable; the reified mergeItemsBlobData swallows that to null instead of throwing out of the provider.
        stubMergedRead(
            buildJsonObject {
                putJsonObject("app") {
                    put("colors", buildJsonObject {})
                    put("fonts", buildJsonObject {})
                }
                putJsonArray("localizations") { add(JsonPrimitive("not an object")) }
                putJsonObject("variable_config") {
                    put("variable_compatibility_map", buildJsonObject {})
                    put("function_compatibility_map", buildJsonObject {})
                }
                put("custom_variables", buildJsonObject {})
            },
        )

        val uiConfig = provider.getUiConfig()

        assertThat(uiConfig).isNull()
    }

    @Test
    fun `resolveUiConfig returns Unavailable when a custom variable is not an object`() = runTest {
        coEvery { manager.committedTopicOrNull(RemoteConfigTopic.UiConfig) } returns uiConfigTopic()
        val variables = buildJsonObject { put("headline", "invalid") }
        stubMergedRead(JsonObject(minimalUiConfigJson() + ("custom_variables" to variables)))

        assertThat(provider.resolveUiConfig()).isEqualTo(UiConfigResolution.Unavailable)
    }

    @Test
    fun `resolveUiConfig serves Found from the in-memory cache without touching the config layer`() = runTest {
        stubMergedRead(minimalUiConfigJson())
        val first = provider.resolveUiConfig()

        val second = provider.resolveUiConfig()

        assertThat(first).isInstanceOf(UiConfigResolution.Found::class.java)
        assertThat((second as UiConfigResolution.Found).uiConfig)
            .isSameAs((first as UiConfigResolution.Found).uiConfig)
        coVerify(exactly = 1) {
            manager.mergeItemsBlobData(RemoteConfigTopic.UiConfig, any(), any<(JsonObject) -> UiConfig?>())
        }
        coVerify(exactly = 0) { manager.committedTopicOrNull(any()) }
    }

    @Test
    fun `resolveUiConfig returns NotConfigured when the ui_config topic is absent`() = runTest {
        // A project with no paywalls configured publishes no ui_config topic at all. That is a valid state, not
        // a failure the caller should report as an error.
        coEvery { manager.topic(RemoteConfigTopic.UiConfig) } returns null
        coEvery { manager.committedTopicOrNull(RemoteConfigTopic.UiConfig) } returns null

        assertThat(provider.resolveUiConfig()).isEqualTo(UiConfigResolution.NotConfigured)
        coVerify(exactly = 0) {
            manager.mergeItemsBlobData(RemoteConfigTopic.UiConfig, any(), any<(JsonObject) -> UiConfig?>())
        }
    }

    @Test
    fun `resolveUiConfig returns NotConfigured when the committed topic carries no ui_config part`() = runTest {
        coEvery { manager.topic(RemoteConfigTopic.UiConfig) } returns ConfigTopic(emptyMap())
        coEvery { manager.committedTopicOrNull(RemoteConfigTopic.UiConfig) } returns ConfigTopic(emptyMap())

        assertThat(provider.resolveUiConfig()).isEqualTo(UiConfigResolution.NotConfigured)

        // Same for a topic that only carries items the ui_config merge doesn't read.
        coEvery { manager.topic(RemoteConfigTopic.UiConfig) } returns uiConfigTopic("something_else")
        coEvery { manager.committedTopicOrNull(RemoteConfigTopic.UiConfig) } returns uiConfigTopic("something_else")

        assertThat(provider.resolveUiConfig()).isEqualTo(UiConfigResolution.NotConfigured)
        coVerify(exactly = 0) {
            manager.mergeItemsBlobData(RemoteConfigTopic.UiConfig, any(), any<(JsonObject) -> UiConfig?>())
        }
    }

    @Test
    fun `resolveUiConfig uses ui_config parts committed by an in-flight refresh`() = runTest {
        coEvery { manager.topic(RemoteConfigTopic.UiConfig) } returns ConfigTopic(emptyMap())
        coEvery {
            manager.committedTopicAfterInFlightRefresh(RemoteConfigTopic.UiConfig)
        } returns uiConfigTopic()
        stubMergedRead(minimalUiConfigJson())

        assertThat(provider.resolveUiConfig()).isInstanceOf(UiConfigResolution.Found::class.java)
        coVerifyOrder {
            manager.topic(RemoteConfigTopic.UiConfig)
            manager.committedTopicAfterInFlightRefresh(RemoteConfigTopic.UiConfig)
            manager.mergeItemsBlobData(RemoteConfigTopic.UiConfig, any(), any<(JsonObject) -> UiConfig?>())
        }
    }

    @Test
    fun `resolveUiConfig returns Unavailable when published ui_config parts cannot be resolved`() = runTest {
        // The topic does carry ui_config parts, so failing to assemble them into a UiConfig is a real failure —
        // including a partially published topic, since the merge is all-or-nothing.
        stubUnresolvableMergedRead()
        coEvery { manager.topic(RemoteConfigTopic.UiConfig) } returns uiConfigTopic("app")
        coEvery { manager.committedTopicOrNull(RemoteConfigTopic.UiConfig) } returns uiConfigTopic("app")

        assertThat(provider.resolveUiConfig()).isEqualTo(UiConfigResolution.Unavailable)
    }

    @Test
    fun `resolveUiConfig returns Unavailable without reading the topic when the manager is disabled`() {
        // committedTopicOrNull also returns null when disabled, so the disabled check has to come first or a
        // disabled manager would look like a project with no ui_config.
        stubUnresolvableMergedRead()
        every { manager.isDisabled } returns true

        assertErrorLog(
            "ui_config is unavailable: remote config is disabled for this SDK configuration.",
        ) {
            runTest {
                assertThat(provider.resolveUiConfig()).isEqualTo(UiConfigResolution.Unavailable)
            }
        }
        coVerify(exactly = 0) { manager.topic(any()) }
        coVerify(exactly = 0) { manager.committedTopicOrNull(any()) }
    }

    @Test
    fun `resolveUiConfig primes the topic before attempting the resolve and classifies afterwards`() = runTest {
        // topic() waits for (or triggers) a /v1/config sync on a cold cache. Only after it confirms that ui_config
        // parts are published should the provider attempt the all-or-nothing merge and classify a failure.
        stubUnresolvableMergedRead()

        provider.resolveUiConfig()

        coVerifyOrder {
            manager.topic(RemoteConfigTopic.UiConfig)
            manager.mergeItemsBlobData(RemoteConfigTopic.UiConfig, any(), any<(JsonObject) -> UiConfig?>())
            manager.committedTopicOrNull(RemoteConfigTopic.UiConfig)
        }
    }

    @Test
    fun `resolveUiConfig re-resolves once and serves the fresh value when the config changes mid-read`() = runTest {
        // A commit advanced the generation while the first resolve was in flight; its value can't be trusted, so
        // the read re-resolves once against the new state and serves (and caches) that result.
        every { manager.configGeneration } returnsMany listOf(0, 1)
        stubMergedRead(minimalUiConfigJson())

        assertThat(provider.resolveUiConfig()).isInstanceOf(UiConfigResolution.Found::class.java)
        assertThat(provider.isWarm()).isTrue
        coVerify(exactly = 2) {
            manager.mergeItemsBlobData(RemoteConfigTopic.UiConfig, any(), any<(JsonObject) -> UiConfig?>())
        }
    }

    @Test
    fun `resolveUiConfig returns Superseded when the config changes during both reads`() = runTest {
        // Values resolved fine but each belongs to a superseded generation, so they are dropped rather than
        // served. That is not a resolution failure, and must not be classified from the committed state (an
        // identity change may have already wiped it).
        every { manager.configGeneration } returnsMany listOf(0, 1, 1, 1, 2, 2)
        stubMergedRead(minimalUiConfigJson())

        assertThat(provider.resolveUiConfig()).isEqualTo(UiConfigResolution.Superseded)
        assertThat(provider.isWarm()).isFalse
        coVerify(exactly = 2) {
            manager.mergeItemsBlobData(RemoteConfigTopic.UiConfig, any(), any<(JsonObject) -> UiConfig?>())
        }
        coVerify(exactly = 0) { manager.committedTopicOrNull(any()) }
    }

    @Test
    fun `isWarm is false before warm and true after`() = runTest {
        coEvery { manager.committedTopicOrNull(RemoteConfigTopic.UiConfig) } returns uiConfigTopic()
        stubMergedRead(minimalUiConfigJson())

        assertThat(provider.isWarm()).isFalse
        provider.warm(generation = 0)

        assertThat(provider.isWarm()).isTrue
    }

    @Test
    fun `warm is a no-op and never reads blobs when the ui_config topic is not committed`() = runTest {
        coEvery { manager.committedTopicOrNull(RemoteConfigTopic.UiConfig) } returns null

        provider.warm(generation = 0)

        assertThat(provider.isWarm()).isFalse
        coVerify(exactly = 0) {
            manager.mergeItemsBlobData(RemoteConfigTopic.UiConfig, any(), any<(JsonObject) -> UiConfig?>())
        }
    }

    @Test
    fun `warm is a no-op when already warm at or above the generation`() = runTest {
        coEvery { manager.committedTopicOrNull(RemoteConfigTopic.UiConfig) } returns uiConfigTopic()
        stubMergedRead(minimalUiConfigJson())
        provider.warm(generation = 3)
        val warmed = requireNotNull(provider.getUiConfig())

        // A warm at the same or an older generation short-circuits before touching the topic or blobs.
        provider.warm(generation = 3)
        provider.warm(generation = 1)

        assertThat(provider.getUiConfig()).isSameAs(warmed)
        coVerify(exactly = 1) { manager.committedTopicOrNull(RemoteConfigTopic.UiConfig) }
        coVerify(exactly = 1) {
            manager.mergeItemsBlobData(RemoteConfigTopic.UiConfig, any(), any<(JsonObject) -> UiConfig?>())
        }
    }

    @Test
    fun `getUiConfig serves the second call from the in-memory cache without re-reading`() = runTest {
        stubMergedRead(minimalUiConfigJson())

        val first = provider.getUiConfig()
        val second = provider.getUiConfig()

        assertThat(first).isNotNull
        assertThat(second).isSameAs(first)
        coVerify(exactly = 1) {
            manager.mergeItemsBlobData(RemoteConfigTopic.UiConfig, any(), any<(JsonObject) -> UiConfig?>())
        }
    }

    @Test
    fun `onConfigInvalidated drops the cached ui_config`() = runTest {
        stubMergedRead(minimalUiConfigJson())
        provider.getUiConfig()
        assertThat(provider.isWarm()).isTrue

        provider.onConfigInvalidated(generation = 1)

        assertThat(provider.isWarm()).isFalse
    }

    @Test
    fun `a lower-generation warm does not clobber a higher-generation value`() = runTest {
        coEvery { manager.committedTopicOrNull(RemoteConfigTopic.UiConfig) } returns uiConfigTopic()
        stubMergedRead(minimalUiConfigJson())

        // A fresh (higher-generation) commit warmed the cache.
        provider.warm(generation = 5)
        val higher = requireNotNull(provider.getUiConfig())

        // A slower disk warm for an older generation must not overwrite it.
        provider.warm(generation = 2)

        assertThat(provider.getUiConfig()).isSameAs(higher)
    }

    @Test
    fun `a presentation reads the new color alias before the commit warm runs`() = runTest {
        val ui = UiConfigProvider(manager, scope = this)
        stubMergedRead(minimalUiConfigJson())
        assertThat(requireNotNull(ui.getUiConfig()).app.colors).isEmpty()

        val app = buildJsonObject {
            putJsonObject("colors") {
                putJsonObject("new_accent") {
                    putJsonObject("light") {
                        put("type", "hex")
                        put("value", "#ffcc00")
                    }
                }
            }
            putJsonObject("fonts") {}
        }
        stubMergedRead(JsonObject(minimalUiConfigJson() + ("app" to app)))
        coEvery { manager.committedTopicOrNull(RemoteConfigTopic.UiConfig) } returns uiConfigTopic()
        every { manager.configGeneration } returns 1
        ui.onConfigCommitted(generation = 1)

        // The commit listener is queued on the test dispatcher. Present before it runs.
        val presented = requireNotNull(ui.getUiConfig())
        assertThat(presented.app.colors).containsKey(ColorAlias("new_accent"))
        assertThat(ui.getUiConfig()).isSameAs(presented)
    }

    @Test
    fun `warm drops a stale ui_config when a newer commit's resolve fails, so getUiConfig re-reads`() = runTest {
        // Regression: onConfigCommitted re-warms asynchronously and doesn't pre-invalidate. If that warm can't
        // resolve the body (e.g. a transient blob read) it must not leave the previous snapshot behind tagged
        // with an older generation — memory-first getUiConfig would keep serving it after the config advanced.
        coEvery { manager.committedTopicOrNull(RemoteConfigTopic.UiConfig) } returns uiConfigTopic()
        stubMergedRead(minimalUiConfigJson())
        val original = requireNotNull(provider.getUiConfig())

        // A newer commit advanced the generation; the warm finds the topic committed but can't resolve now.
        every { manager.configGeneration } returns 1
        coEvery {
            manager.mergeItemsBlobData(RemoteConfigTopic.UiConfig, any(), any<(JsonObject) -> UiConfig?>())
        } returns null
        provider.warm(generation = 1)

        assertThat(provider.isWarm()).isFalse

        // The next read re-resolves the committed config instead of serving the outdated snapshot.
        stubMergedRead(minimalUiConfigJson())
        val refreshed = requireNotNull(provider.getUiConfig())
        assertThat(refreshed).isNotSameAs(original)
    }

    @Test
    fun `a stale warm cannot repopulate the cache after a newer invalidation`() = runTest {
        coEvery { manager.committedTopicOrNull(RemoteConfigTopic.UiConfig) } returns uiConfigTopic()
        stubMergedRead(minimalUiConfigJson())

        // Identity change / disable invalidated at a newer generation.
        provider.onConfigInvalidated(generation = 5)
        // An in-flight warm started for an older generation lands afterward.
        provider.warm(generation = 3)

        assertThat(provider.isWarm()).isFalse
    }

    @Test
    fun `getUiConfig does not serve a value resolved before a concurrent newer invalidation`() = runTest {
        // Cold read snapshots generation 0, then an identity-change invalidation at a newer generation lands
        // while the merge is in flight (and the config keeps moving during the retry). The values resolved
        // mid-change may belong to the previous user, so they must not be returned to the in-flight caller,
        // nor repopulate the cache.
        every { manager.configGeneration } returnsMany listOf(0, 5, 5, 5, 6, 6)
        val merged = minimalUiConfigJson()
        coEvery {
            manager.mergeItemsBlobData(RemoteConfigTopic.UiConfig, any(), any<(JsonObject) -> UiConfig?>())
        } answers {
            provider.onConfigInvalidated(generation = 5)
            thirdArg<(JsonObject) -> UiConfig?>().invoke(merged)
        }

        val uiConfig = provider.getUiConfig()

        assertThat(uiConfig).isNull()
        assertThat(provider.isWarm()).isFalse
    }

    private fun stubUnresolvableMergedRead() {
        coEvery {
            manager.mergeItemsBlobData(RemoteConfigTopic.UiConfig, any(), any<(JsonObject) -> UiConfig?>())
        } returns null
    }

    private fun uiConfigTopic(
        vararg parts: String = arrayOf("app", "localizations", "variable_config", "custom_variables"),
    ): ConfigTopic = ConfigTopic(parts.associateWith { RemoteConfiguration.ConfigItem(blobRef = "ref-$it") })

    private fun minimalUiConfigJson(): JsonObject = buildJsonObject {
        putJsonObject("app") {
            put("colors", buildJsonObject {})
            put("fonts", buildJsonObject {})
        }
        put("localizations", buildJsonObject {})
        putJsonObject("variable_config") {
            put("variable_compatibility_map", buildJsonObject {})
            put("function_compatibility_map", buildJsonObject {})
        }
        put("custom_variables", buildJsonObject {})
    }

    // The provider calls the reified mergeItemsBlobData overload, which compiles down to the transform
    // overload. Stubbing that overload to run the provided transform against [merged] exercises the real
    // UiConfig decode — including each field's real serializer — exactly as production does.
    private fun stubMergedRead(merged: JsonObject): CapturingSlot<Collection<String>> {
        val keys = slot<Collection<String>>()
        coEvery {
            manager.mergeItemsBlobData(RemoteConfigTopic.UiConfig, capture(keys), any<(JsonObject) -> UiConfig?>())
        } answers {
            thirdArg<(JsonObject) -> UiConfig?>().invoke(merged)
        }
        return keys
    }
}
