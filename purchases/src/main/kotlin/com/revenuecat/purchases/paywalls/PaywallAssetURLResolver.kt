package com.revenuecat.purchases.paywalls

import com.revenuecat.purchases.common.remoteconfig.ConfigTopic
import com.revenuecat.purchases.common.remoteconfig.WeightedSource
import com.revenuecat.purchases.common.remoteconfig.WeightedSourceSelector
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.intOrNull
import java.net.MalformedURLException
import java.net.URI
import java.net.URISyntaxException
import java.net.URL
import kotlin.random.Random

/**
 * Maps a URL to the CDN URLs configured for its origin in the `sources` topic, in the order to try them. Each
 * configured CDN has a `url`, `priority` and `weight`, like the API and blob sources: lower priorities come first, and
 * CDNs with the same priority are shuffled by weight. Only the host changes; the path, query and fragment are kept.
 * The canonical host is appended last when the config leaves it out, so it is always tried.
 *
 * The weighted shuffle is rolled once per app run, not per asset, so while the config is unchanged every asset from an
 * origin tries the CDNs in the same order and shares a connection.
 */
internal object PaywallAssetURLResolver {

    private const val ASSETS_ITEM = "assets"
    private const val BASE_URL_SOURCES_KEY = "base_url_sources"
    private const val URL_KEY = "url"
    private const val PRIORITY_KEY = "priority"
    private const val WEIGHT_KEY = "weight"
    private const val MAX_SOURCES_PER_ORIGIN = 8
    private const val HTTPS = "https"
    private const val HTTPS_PORT = 443
    private const val NO_PORT = -1

    /** Each resolve gets a fresh Random with this seed, so the same config always gives the same order in this run. */
    private val appRunSeed = Random.nextLong()

    /** [sources] reads the cached `sources` topic; it's only called for HTTPS URLs. */
    fun resolve(url: URL, random: Random = Random(appRunSeed), sources: () -> ConfigTopic?): List<URL> {
        val destinations = httpsOrigin(url)?.let { origin -> sourcesByOrigin(sources())?.get(origin) as? JsonArray }
            ?: return listOf(url)
        // A host listed twice keeps its highest priority, and the cap applies after ordering so it can't drop a
        // preferred CDN that's listed late.
        val configured = destinations.mapNotNull(::assetSource)
            .sortedBy { it.priority }
            .distinctBy { it.host }
        val selector = WeightedSourceSelector(configured, random)
        val configuredHosts = generateSequence(selector.current) { selector.advance() }
            .map { it.host }
            .take(MAX_SOURCES_PER_ORIGIN)
            .toList()
        // Keep the canonical host as a last resort so a config that omits it can't strand an asset.
        val hosts = (configuredHosts + url.host.lowercase()).distinct()
        return hosts.mapNotNull { withHost(url, it) }
    }

    private class AssetSource(val host: String, override val priority: Int, override val weight: Int) : WeightedSource

    private fun assetSource(element: JsonElement): AssetSource? {
        val source = element as? JsonObject ?: return null
        val host = (source[URL_KEY] as? JsonPrimitive)?.takeIf { it.isString }?.content?.let(::originHost)
        val priority = (source[PRIORITY_KEY] as? JsonPrimitive)?.intOrNull
        val weight = (source[WEIGHT_KEY] as? JsonPrimitive)?.intOrNull
        return if (host != null && priority != null && weight != null) AssetSource(host, priority, weight) else null
    }

    private fun sourcesByOrigin(sources: ConfigTopic?): JsonObject? =
        sources?.get(ASSETS_ITEM)?.metadata?.get(BASE_URL_SOURCES_KEY) as? JsonObject

    /** The `https://host` origin of [url], or null when it isn't HTTPS on the default port. */
    private fun httpsOrigin(url: URL): String? {
        val host = url.host?.lowercase()?.takeIf { it.isNotEmpty() }
        val isHttps = url.protocol.equals(HTTPS, ignoreCase = true)
        val hasPlainOrigin = url.userInfo == null && (url.port == NO_PORT || url.port == HTTPS_PORT)
        return if (host != null && isHttps && hasPlainOrigin) "$HTTPS://$host" else null
    }

    /** Returns the lowercased host of an HTTPS root origin such as `https://assets.example.com`, or null. */
    private fun originHost(value: String): String? {
        val uri = try {
            URI(value)
        } catch (_: URISyntaxException) {
            null
        }
        val host = uri?.host?.lowercase()?.takeIf { it.isNotEmpty() }
        val path = uri?.rawPath.orEmpty()
        val isRootHttpsOrigin = uri != null &&
            uri.scheme.equals(HTTPS, ignoreCase = true) &&
            uri.rawUserInfo == null &&
            (uri.port == NO_PORT || uri.port == HTTPS_PORT) &&
            (path.isEmpty() || path == "/") &&
            uri.rawQuery == null &&
            uri.rawFragment == null
        return host.takeIf { isRootHttpsOrigin }
    }

    private fun withHost(url: URL, host: String): URL? = try {
        URL(HTTPS, host, url.file + (url.ref?.let { "#$it" } ?: ""))
    } catch (_: MalformedURLException) {
        null
    }
}
