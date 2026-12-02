package com.revenuecat.purchases.ui.revenuecatui.components.video

import com.revenuecat.purchases.models.Checksum
import com.revenuecat.purchases.storage.FileRepository
import java.net.URI
import java.net.URL

internal class FakeFileRepository(
    private val cachedFiles: Map<URL, URI> = emptyMap(),
    private val failingUrls: Set<URL> = emptySet(),
    private val streamingUrls: Map<URL, URL> = emptyMap(),
) : FileRepository {

    val getFileRequests: MutableList<URL> = mutableListOf()
    val generateRequests: MutableList<URL> = mutableListOf()
    val streamingRequests: MutableList<URL> = mutableListOf()

    override fun prefetch(urls: List<Pair<URL, Checksum?>>) = Unit

    override fun downloadURLs(url: URL): List<URL> = listOfNotNull(streamingUrls[url], url)

    override suspend fun streamingURL(url: URL): URL {
        streamingRequests += url
        return streamingUrls[url] ?: url
    }

    override fun getFile(url: URL, checksum: Checksum?): URI? {
        getFileRequests += url
        return cachedFiles[url]
    }

    @Suppress("TooGenericExceptionCaught")
    override suspend fun generateOrGetCachedFileURL(url: URL, checksum: Checksum?): URI {
        generateRequests += url
        if (url in failingUrls) {
            throw RuntimeException("Simulated failure for $url")
        }
        return cachedFiles[url] ?: throw RuntimeException("Missing fake URI for $url")
    }
}
