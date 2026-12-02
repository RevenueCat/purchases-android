package com.revenuecat.purchases.ui.revenuecatui.paywalls

import coil.intercept.Interceptor
import coil.memory.MemoryCache
import coil.request.CachePolicy
import coil.request.ErrorResult
import coil.request.ImageRequest
import coil.request.ImageResult
import coil.request.SuccessResult
import coil.size.Size
import com.revenuecat.purchases.ui.revenuecatui.helpers.Logger
import java.net.MalformedURLException
import java.net.URL

/**
 * Retries a failed paywall image or icon request on the next CDN configured for its host. The disk and memory cache
 * keys stay the canonical URL, so an image cached from one CDN is reused whichever CDN is first.
 *
 * @param downloadURLs The URLs to try for a URL, in order, with the URL itself last.
 */
internal class PaywallAssetFailoverInterceptor(
    private val downloadURLs: (URL) -> List<URL>,
) : Interceptor {

    @Suppress("ReturnCount")
    override suspend fun intercept(chain: Interceptor.Chain): ImageResult {
        val request = chain.request
        // A cache-only read can't be repaired by another CDN.
        if (!request.networkCachePolicy.readEnabled) return chain.proceed(request)
        val original = request.data.toHttpsURL() ?: return chain.proceed(request)
        val candidates = downloadURLs(original)
        if (candidates.size <= 1) return chain.proceed(request)

        val diskCacheKey = request.diskCacheKey ?: original.toString()
        val memoryCacheKey = request.memoryCacheKey ?: memoryCacheKey(original, request, chain.size)
        // Read the cache on its own first, so a cached copy that fails to decode can't use up the first CDN's
        // attempt without that CDN ever being contacted.
        if (request.memoryCachePolicy.readEnabled || request.diskCachePolicy.readEnabled) {
            val cacheOnly = request.newBuilder()
                .data(candidates.first().toString())
                .diskCacheKey(diskCacheKey)
                .memoryCacheKey(memoryCacheKey)
                .networkCachePolicy(CachePolicy.DISABLED)
                .build()
            val cached = chain.proceed(cacheOnly)
            if (cached is SuccessResult) return cached
        }
        var result: ImageResult? = null
        for ((index, candidate) in candidates.withIndex()) {
            val attempt = request.newBuilder()
                .data(candidate.toString())
                .diskCacheKey(diskCacheKey)
                .memoryCacheKey(memoryCacheKey)
                // Coil caches a response before decoding it, so reading the disk cache here could return the same
                // bad bytes instead of contacting the CDN.
                .diskCachePolicy(withoutDiskReads(request.diskCachePolicy))
                .build()
            result = chain.proceed(attempt)
            if (result is SuccessResult) return result
            candidates.getOrNull(index + 1)?.let { next ->
                val reason = (result as? ErrorResult)?.throwable?.message
                Logger.w("Failed to load paywall image from '$candidate', retrying from '$next': $reason")
            }
        }
        return checkNotNull(result)
    }

    /**
     * Coil keys memory by the request's URL, so an image from a fallback CDN would be missed on the next load, which
     * asks for the first CDN. Keyed by the canonical URL like the disk cache, it's found whichever CDN served it. The
     * extras are the ones Coil's `MemoryCacheService.newCacheKey` adds, with the same names: Coil reads the size one
     * back to accept a transformed image whose size differs from the requested size.
     */
    private fun memoryCacheKey(original: URL, request: ImageRequest, size: Size): MemoryCache.Key {
        val extras = request.parameters.memoryCacheKeys().toMutableMap()
        if (request.transformations.isNotEmpty()) {
            request.transformations.forEachIndexed { index, transformation ->
                extras["$COIL_TRANSFORMATION_EXTRA$index"] = transformation.cacheKey
            }
            extras[COIL_TRANSFORMATION_SIZE_EXTRA] = size.toString()
        }
        return MemoryCache.Key(original.toString(), extras)
    }

    private fun withoutDiskReads(policy: CachePolicy): CachePolicy =
        if (policy.writeEnabled) CachePolicy.WRITE_ONLY else CachePolicy.DISABLED

    private fun Any.toHttpsURL(): URL? {
        val value = toString()
        if (!value.startsWith("https://", ignoreCase = true)) return null
        return try {
            URL(value)
        } catch (_: MalformedURLException) {
            null
        }
    }

    private companion object {
        // Coil 2's own names for these memory cache key extras.
        const val COIL_TRANSFORMATION_EXTRA = "coil#transformation_"
        const val COIL_TRANSFORMATION_SIZE_EXTRA = "coil#transformation_size"
    }
}
