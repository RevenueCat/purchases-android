package com.revenuecat.purchases.paywalls

import com.revenuecat.purchases.common.JsonProvider
import com.revenuecat.purchases.common.remoteconfig.ConfigTopic
import com.revenuecat.purchases.common.remoteconfig.ConfigTopicSerializer
import com.revenuecat.purchases.common.remoteconfig.RemoteConfiguration
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import org.assertj.core.api.Assertions.assertThat
import org.junit.Test
import java.net.URL
import kotlin.random.Random

class PaywallAssetURLResolverTest {

    private fun sources(vararg origins: Pair<String, List<Any>>): ConfigTopic = ConfigTopic(
        mapOf(
            "assets" to RemoteConfiguration.ConfigItem(
                metadata = JsonObject(
                    mapOf(
                        "base_url_sources" to JsonObject(
                            origins.associate { (origin, destinations) ->
                                origin to JsonArray(destinations.mapIndexed(::json))
                            },
                        ),
                    ),
                ),
            ),
        ),
    )

    /** A URL string becomes a source with its list position as its priority, like khepri sends today. */
    private fun json(index: Int, value: Any): JsonElement = when (value) {
        is String -> source(value, priority = index)
        is JsonElement -> value
        is Int -> JsonPrimitive(value)
        else -> error("Unsupported $value")
    }

    private fun source(url: String, priority: Int, weight: Int = 100): JsonObject = JsonObject(
        mapOf("url" to JsonPrimitive(url), "priority" to JsonPrimitive(priority), "weight" to JsonPrimitive(weight)),
    )

    private fun resolve(url: String, topic: ConfigTopic?, random: Random = Random.Default): List<String> =
        PaywallAssetURLResolver.resolve(URL(url), random) { topic }.map { it.toString() }

    @Test
    fun `lower priority comes first whatever the list order`() {
        val topic = sources(
            "https://assets.pawwalls.com" to listOf(
                source("https://rc-paywall-assets.global.ssl.fastly.net", priority = 2),
                source("https://assets.pawwalls.com", priority = 1),
                source("https://assets.8-lives-cat.io", priority = 0),
            ),
        )

        assertThat(resolve("https://assets.pawwalls.com/image.heic", topic)).containsExactly(
            "https://assets.8-lives-cat.io/image.heic",
            "https://assets.pawwalls.com/image.heic",
            "https://rc-paywall-assets.global.ssl.fastly.net/image.heic",
        )
    }

    @Test
    fun `sources with the same priority are split by weight`() {
        val topic = sources(
            "https://assets.pawwalls.com" to listOf(
                source("https://assets.pawwalls.com", priority = 0, weight = 70),
                source("https://assets.8-lives-cat.io", priority = 0, weight = 30),
            ),
        )
        val random = Random(seed = 42)

        val firstChoices = (1..1000).map { resolve("https://assets.pawwalls.com/image.heic", topic, random).first() }
        val cloudFrontFirst = firstChoices.count { it == "https://assets.pawwalls.com/image.heic" }

        assertThat(cloudFrontFirst).isBetween(650, 750)
        assertThat(firstChoices.toSet()).containsExactlyInAnyOrder(
            "https://assets.pawwalls.com/image.heic",
            "https://assets.8-lives-cat.io/image.heic",
        )
    }

    @Test
    fun `every asset in an app run gets the same CDN order`() {
        val topic = sources(
            "https://assets.pawwalls.com" to listOf(
                source("https://assets.pawwalls.com", priority = 0, weight = 50),
                source("https://assets.8-lives-cat.io", priority = 0, weight = 50),
            ),
        )

        // If the shuffle were rolled per asset, this would pass by chance about once in 500,000 runs.
        val hostOrders = (1..20).map { index ->
            val url = URL("https://assets.pawwalls.com/image$index.heic")
            PaywallAssetURLResolver.resolve(url) { topic }.map { it.host }
        }

        assertThat(hostOrders.toSet()).hasSize(1)
    }

    @Test
    fun `the eight source cap keeps the highest priority sources whatever the list order`() {
        val topic = sources(
            "https://assets.pawwalls.com" to (1..10).map { source("https://cdn$it.example.com", priority = 10 - it) },
        )

        val resolved = resolve("https://assets.pawwalls.com/image.heic", topic)

        assertThat(resolved.first()).isEqualTo("https://cdn10.example.com/image.heic")
        assertThat(resolved).hasSize(9).doesNotContain("https://cdn1.example.com/image.heic")
    }

    @Test
    fun `a host listed twice keeps its highest priority`() {
        val topic = sources(
            "https://assets.pawwalls.com" to listOf(
                source("https://assets.8-lives-cat.io", priority = 5),
                source("https://assets.pawwalls.com", priority = 1),
                source("https://assets.8-lives-cat.io", priority = 0),
            ),
        )

        assertThat(resolve("https://assets.pawwalls.com/image.heic", topic)).containsExactly(
            "https://assets.8-lives-cat.io/image.heic",
            "https://assets.pawwalls.com/image.heic",
        )
    }

    @Test
    fun `decodes the sources topic khepri sends`() {
        // The sources topic's assets item exactly as khepri serializes it, with Cloudflare made primary.
        val json = """
            {"assets": {"base_url_sources": {"https://assets.pawwalls.com": [
              {"id": "primary", "url": "https://assets.8-lives-cat.io", "priority": 0, "weight": 100},
              {"id": "source_1", "url": "https://assets.pawwalls.com", "priority": 1, "weight": 100},
              {"id": "source_2", "url": "https://rc-paywall-assets.global.ssl.fastly.net", "priority": 2, "weight": 100}
            ]}}}
        """.trimIndent()
        val topic = JsonProvider.defaultJson.decodeFromString(ConfigTopicSerializer, json)

        assertThat(resolve("https://assets.pawwalls.com/image.heic", topic)).containsExactly(
            "https://assets.8-lives-cat.io/image.heic",
            "https://assets.pawwalls.com/image.heic",
            "https://rc-paywall-assets.global.ssl.fastly.net/image.heic",
        )
    }

    @Test
    fun `sources without a priority or weight are skipped`() {
        val topic = sources(
            "https://assets.pawwalls.com" to listOf(
                JsonObject(mapOf("url" to JsonPrimitive("https://cdn1.example.com"), "weight" to JsonPrimitive(100))),
                JsonObject(mapOf("url" to JsonPrimitive("https://cdn2.example.com"), "priority" to JsonPrimitive(0))),
                JsonPrimitive("https://cdn3.example.com"),
                source("https://assets.8-lives-cat.io", priority = 1),
            ),
        )

        assertThat(resolve("https://assets.pawwalls.com/image.heic", topic)).containsExactly(
            "https://assets.8-lives-cat.io/image.heic",
            "https://assets.pawwalls.com/image.heic",
        )
    }

    @Test
    fun `uses configured order and keeps path and query`() {
        val topic = sources(
            "https://assets.pawwalls.com" to listOf("https://assets.8-lives-cat.io", "https://assets.pawwalls.com"),
        )

        assertThat(resolve("https://assets.pawwalls.com/a/b.heic?w=2", topic)).containsExactly(
            "https://assets.8-lives-cat.io/a/b.heic?w=2",
            "https://assets.pawwalls.com/a/b.heic?w=2",
        )
    }

    @Test
    fun `canonical host is tried last when the config omits it`() {
        val topic = sources("https://fonts.pawwalls.com" to listOf("https://fonts.8-lives-cat.io"))

        assertThat(resolve("https://fonts.pawwalls.com/font.ttf", topic)).containsExactly(
            "https://fonts.8-lives-cat.io/font.ttf",
            "https://fonts.pawwalls.com/font.ttf",
        )
    }

    @Test
    fun `configured order wins when the config lists the canonical host first`() {
        val topic = sources(
            "https://assets.pawwalls.com" to listOf("https://assets.pawwalls.com", "https://assets.8-lives-cat.io"),
        )

        assertThat(resolve("https://assets.pawwalls.com/image.heic", topic)).containsExactly(
            "https://assets.pawwalls.com/image.heic",
            "https://assets.8-lives-cat.io/image.heic",
        )
    }

    @Test
    fun `icons and videos use their own lists`() {
        val topic = sources(
            "https://icons.pawwalls.com" to listOf("https://icons.8-lives-cat.io"),
            "https://video.pawwalls.com" to listOf("https://rc-paywall-video.global.ssl.fastly.net"),
        )

        assertThat(resolve("https://icons.pawwalls.com/icons/check.png", topic).first())
            .isEqualTo("https://icons.8-lives-cat.io/icons/check.png")
        assertThat(resolve("https://video.pawwalls.com/v_processed_highres.mp4", topic).first())
            .isEqualTo("https://rc-paywall-video.global.ssl.fastly.net/v_processed_highres.mp4")
    }

    @Test
    fun `missing config or list keeps the original URL`() {
        val url = "https://assets.pawwalls.com/image.heic"

        assertThat(resolve(url, null)).containsExactly(url)
        assertThat(resolve(url, ConfigTopic(emptyMap()))).containsExactly(url)
        assertThat(resolve(url, sources("https://fonts.pawwalls.com" to listOf("https://fonts.8-lives-cat.io"))))
            .containsExactly(url)
    }

    @Test
    fun `any host in the config uses its list`() {
        val topic = sources("https://media.example.com" to listOf("https://media-backup.example.com"))

        assertThat(resolve("https://media.example.com/clip.mp4", topic)).containsExactly(
            "https://media-backup.example.com/clip.mp4",
            "https://media.example.com/clip.mp4",
        )
    }

    @Test
    fun `hosts missing from the config and non-default origins are left alone`() {
        val topic = sources("https://assets.pawwalls.com" to listOf("https://assets.8-lives-cat.io"))

        assertThat(resolve("https://example.com/image.heic", topic)).containsExactly("https://example.com/image.heic")
        assertThat(resolve("http://assets.pawwalls.com/image.heic", topic))
            .containsExactly("http://assets.pawwalls.com/image.heic")
        assertThat(resolve("https://assets.pawwalls.com:8443/image.heic", topic))
            .containsExactly("https://assets.pawwalls.com:8443/image.heic")
    }

    @Test
    fun `invalid and duplicate destinations are skipped`() {
        val topic = sources(
            "https://assets.pawwalls.com" to listOf(
                "http://insecure.example.com",
                "https://cdn.example.com/prefix",
                "https://cdn.example.com?query=1",
                "https://user@cdn.example.com",
                "https://cdn.example.com:8443",
                42,
                "https://ASSETS.8-lives-cat.io",
                "https://assets.8-lives-cat.io/",
            ),
        )

        assertThat(resolve("https://assets.pawwalls.com/image.heic", topic)).containsExactly(
            "https://assets.8-lives-cat.io/image.heic",
            "https://assets.pawwalls.com/image.heic",
        )
    }

    @Test
    fun `at most eight configured sources are used`() {
        val topic = sources(
            "https://assets.pawwalls.com" to (1..10).map { "https://cdn$it.example.com" },
        )

        val resolved = resolve("https://assets.pawwalls.com/image.heic", topic)

        assertThat(resolved).hasSize(9)
        assertThat(resolved.last()).isEqualTo("https://assets.pawwalls.com/image.heic")
    }
}
