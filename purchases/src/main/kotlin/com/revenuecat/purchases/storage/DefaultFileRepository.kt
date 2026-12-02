package com.revenuecat.purchases.storage

import android.content.Context
import androidx.annotation.VisibleForTesting
import com.revenuecat.purchases.InternalRevenueCatAPI
import com.revenuecat.purchases.LogHandler
import com.revenuecat.purchases.common.currentLogHandler
import com.revenuecat.purchases.common.md5Hex
import com.revenuecat.purchases.common.verboseLog
import com.revenuecat.purchases.models.Checksum
import com.revenuecat.purchases.models.toHexString
import com.revenuecat.purchases.paywalls.paywallAssetRetryMessage
import com.revenuecat.purchases.paywalls.performWithFailover
import com.revenuecat.purchases.utils.DEFAULT_CONNECTION_TIMEOUT_MS
import com.revenuecat.purchases.utils.DefaultUrlConnectionFactory
import com.revenuecat.purchases.utils.UrlConnection
import com.revenuecat.purchases.utils.UrlConnectionFactory
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.async
import kotlinx.coroutines.launch
import java.io.File
import java.io.FileOutputStream
import java.io.FilterInputStream
import java.io.IOException
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.URI
import java.net.URL
import java.security.MessageDigest

/**
 * A file repository that handles downloading and caching files from remote URLs.
 */
@InternalRevenueCatAPI
public interface FileRepository {
    /**
     * Prefetch files at the given urls.
     * @param urls An array of the pairs of URL to their checksum to fetch data from.
     * @param checksums Optional checksums for each URL (must match length of urls if provided)
     * @return The Job that is executing the prefetch
     */
    public fun prefetch(urls: List<Pair<URL, Checksum?>>)

    /**
     * Create and/or get the cached file url.
     * @param url The url for the remote data to cache into a file.
     * @param checksum Optional checksum to validate the downloaded file
     * @return The local file's URI where the data can be found after caching is complete.
     */
    public suspend fun generateOrGetCachedFileURL(url: URL, checksum: Checksum? = null): URI

    /**
     * Get the cached file url if it exists.
     * @param url The url for the remote data to cache into a file.
     * @param checksum Optional checksum (files cached with different checksums are separate)
     * @return The local file's URI where the data can be found after caching is complete.
     * */
    public fun getFile(url: URL, checksum: Checksum? = null): URI?

    /**
     * The URLs to download [url] from, in order: the configured CDNs, with [url] itself last. Just [url] when no
     * other CDN is configured for it.
     */
    public fun downloadURLs(url: URL): List<URL> = listOf(url)

    /**
     * The URL to stream [url] from: the first configured CDN that answers, checked without downloading the file.
     * Returns [url] without any request when no other CDN is configured for it.
     */
    public suspend fun streamingURL(url: URL): URL = url
}

/**
 * The file repository is a service capable of storing data and returning the URL where that stored data exists.
 */
@InternalRevenueCatAPI
public interface LocalFileCache {
    public fun generateLocalFilesystemURI(remoteURL: URL, checksum: Checksum? = null): URI?
    public fun cachedContentExists(uri: URI): Boolean
    public fun saveData(inputStream: InputStream, uri: URI, checksum: Checksum? = null)
}

@InternalRevenueCatAPI
internal class DefaultFileRepository(
    @get:VisibleForTesting(otherwise = VisibleForTesting.PRIVATE)
    internal val store: KeyedDeferredValueStore<CacheKey, URI> = KeyedDeferredValueStore(),
    private val fileCacheManager: LocalFileCache,
    private val ioScope: CoroutineScope = CoroutineScope(Dispatchers.IO + NonCancellable),
    private val logHandler: LogHandler = currentLogHandler,
    private val urlConnectionFactory: UrlConnectionFactory = DefaultUrlConnectionFactory(),
    /** Ordered download URLs for a URL, from the cached `sources` config. */
    private val assetURLResolver: (URL) -> List<URL> = { listOf(it) },
) : FileRepository {

    private val streamingURLs = KeyedDeferredValueStore<URL, URL>()

    private companion object {
        const val LOG_TAG = "FileRepository"

        // Short, so a CDN that doesn't answer delays the first frame as little as possible.
        const val STREAMING_CHECK_TIMEOUT_MS = 3000
    }

    internal data class CacheKey(
        val url: URL,
        val checksum: Checksum?,
    )

    constructor(
        context: Context,
        assetURLResolver: (URL) -> List<URL>,
        subDir: String = DefaultFileCache.DEFAULT_SUBDIR,
    ) : this(
        fileCacheManager = DefaultFileCache(context, subDir),
        assetURLResolver = assetURLResolver,
    )

    override fun prefetch(urls: List<Pair<URL, Checksum?>>) {
        ioScope.launch {
            urls.forEach { (url, checksum) ->
                try {
                    generateOrGetCachedFileURL(url, checksum)
                } catch (e: IOException) {
                    logHandler.e("FileRepository", "Prefetch failed for $url: $e", e)
                }
            }
        }
    }

    override suspend fun generateOrGetCachedFileURL(url: URL, checksum: Checksum?): URI {
        return store.getOrPut(CacheKey(url, checksum)) {
            ioScope.async {
                val cachedUri = fileCacheManager.generateLocalFilesystemURI(
                    remoteURL = url,
                    checksum = checksum,
                ) ?: {
                    val error = Error.FailedToCreateCacheDirectory(url.toString())
                    logHandler.e("FileRepository", "Failed to create cache directory for $url", error)
                    throw error
                }()

                if (fileCacheManager.cachedContentExists(cachedUri)) {
                    return@async cachedUri
                }

                downloadAndSave(url, cachedUri, checksum)
                return@async cachedUri
            }
        }.await()
    }

    override fun getFile(url: URL, checksum: Checksum?): URI? =
        fileCacheManager.generateLocalFilesystemURI(remoteURL = url, checksum = checksum)?.let {
            if (fileCacheManager.cachedContentExists(it)) it else null
        }

    override fun downloadURLs(url: URL): List<URL> = assetURLResolver(url)

    override suspend fun streamingURL(url: URL): URL {
        val candidates = assetURLResolver(url)
        if (candidates.size <= 1) return candidates.firstOrNull() ?: url
        // Shared per video, so several views of it, or a view scrolling back in, don't each check every CDN. Only a
        // source that answered is remembered: the store forgets a failed check.
        return try {
            streamingURLs.getOrPut(url) {
                ioScope.async {
                    candidates.dropLast(1).firstOrNull { isAvailable(it) } ?: throw NoSourceAnswered()
                }
            }.await()
        } catch (_: NoSourceAnswered) {
            // The last source is streamed without a check, since there's nothing left to fall back to. Nothing
            // answered, maybe because the device was offline, so the next call checks every source again.
            candidates.last()
        }
    }

    private class NoSourceAnswered : IOException("No paywall asset source answered")

    private fun isAvailable(url: URL): Boolean {
        val available = try {
            val connection = urlConnectionFactory.createConnection(
                url.toString(),
                STREAMING_CHECK_TIMEOUT_MS,
                STREAMING_CHECK_TIMEOUT_MS,
                requestMethod = "HEAD",
            )
            try {
                // A HEAD for a file the CDN can serve answers 200; other 2xx codes like 204 mean it has no file.
                connection.responseCode == HttpURLConnection.HTTP_OK
            } finally {
                connection.disconnect()
            }
        } catch (_: IOException) {
            false
        }
        if (!available) logHandler.w(LOG_TAG, "Paywall asset source '$url' did not answer, trying the next one")
        return available
    }

    private fun downloadAndSave(url: URL, cachedUri: URI, checksum: Checksum?) {
        try {
            performWithFailover(
                original = url,
                candidates = assetURLResolver(url),
                // A local write failure will not be repaired by downloading from another CDN.
                isRetryable = { it is Error.FailedToFetchFileFromRemoteSource || it is Error.ChecksumValidationFailed },
                onRetry = { failed, next, error ->
                    logHandler.w(
                        LOG_TAG,
                        paywallAssetRetryMessage(failed, next, error),
                    )
                },
            ) { downloadURL ->
                saveCachedFile(cachedUri, downloadFile(url = downloadURL), checksum)
            }
        } catch (e: Error.FailedToFetchFileFromRemoteSource) {
            // Logged here rather than per attempt, so a failure that a fallback CDN recovers stays a warning.
            logHandler.e(LOG_TAG, e.message.orEmpty(), e)
            throw e
        } catch (e: Error.ChecksumValidationFailed) {
            logHandler.e(LOG_TAG, e.message.orEmpty(), e)
            throw e
        }
    }

    private fun downloadFile(url: URL): UrlConnection = try {
        verboseLog { "Downloading remote file from $url" }

        val connection = urlConnectionFactory.createConnection(
            url.toString(),
            DEFAULT_CONNECTION_TIMEOUT_MS,
            DEFAULT_CONNECTION_TIMEOUT_MS,
        )

        val responseCode = try {
            connection.responseCode
        } catch (e: IOException) {
            connection.disconnect()
            throw e
        }
        if (responseCode != HttpURLConnection.HTTP_OK) {
            connection.disconnect()
            throw IOException("HTTP $responseCode when downloading file at: $url")
        }

        connection
    } catch (e: IOException) {
        val message = "Failed to fetch file from remote source: $url. Error: ${e.localizedMessage}"
        throw Error.FailedToFetchFileFromRemoteSource(message)
    }

    @Suppress("ThrowsCount") // Each failure maps to its own error so the caller knows whether to retry.
    private fun saveCachedFile(uri: URI, connectionWithStream: UrlConnection, checksum: Checksum?) {
        try {
            val stream = try {
                connectionWithStream.inputStream
            } catch (e: IOException) {
                throw RemoteReadException(e)
            }
            RemoteInputStream(stream).use { remoteStream ->
                fileCacheManager.saveData(remoteStream, uri, checksum)
            }
        } catch (e: Checksum.ChecksumValidationException) {
            val message = "Checksum validation failed for $uri: ${e.message}"
            throw Error.ChecksumValidationFailed(message)
        } catch (e: RemoteReadException) {
            // The connection dropped mid-download, which another CDN may not do.
            val message = "Failed to read file from remote source for $uri. Error: ${e.localizedMessage}"
            throw Error.FailedToFetchFileFromRemoteSource(message)
        } catch (e: IOException) {
            val message = "Failed to save cached file: $uri. Error: ${e.localizedMessage}"
            logHandler.e("FileRepository", message, e)
            throw Error.FailedToSaveCachedFile(message)
        } finally {
            connectionWithStream.disconnect()
        }
    }

    /** Marks a read failure on the download stream, so it isn't mistaken for a failure to write the cache file. */
    private class RemoteReadException(cause: IOException) : IOException(cause.localizedMessage, cause)

    private class RemoteInputStream(stream: InputStream) : FilterInputStream(stream) {
        override fun read(): Int = remote { super.read() }

        override fun read(b: ByteArray, off: Int, len: Int): Int = remote { super.read(b, off, len) }

        private inline fun remote(read: () -> Int): Int = try {
            read()
        } catch (e: IOException) {
            throw RemoteReadException(e)
        }
    }

    /**
     * File repository error cases.
     */
    sealed class Error(message: String) : IOException(message) {
        /**
         * Used when creating the folder on disk fails.
         */
        class FailedToCreateCacheDirectory(url: String) : Error("Failed to create cache directory for $url")

        /**
         * Used when saving the file on disk fails.
         */
        class FailedToSaveCachedFile(message: String) : Error(message)

        /**
         * Used when fetching the data fails.
         */
        class FailedToFetchFileFromRemoteSource(message: String) : Error(message)

        /**
         * Used when checksum validation fails.
         */
        class ChecksumValidationFailed(message: String) : Error(message)
    }
}

@OptIn(InternalRevenueCatAPI::class)
internal class DefaultFileCache(
    private val context: Context,
    private val subDir: String = DEFAULT_SUBDIR,
) : LocalFileCache {

    companion object {
        internal const val DEFAULT_SUBDIR = "rc_files"
        private const val BUFFER_SIZE = 256 * 1024 // 256KB
    }

    private val cacheDir: File by lazy {
        val dir = File(context.cacheDir, subDir)
        if (!dir.exists()) {
            dir.mkdirs()
        }
        dir
    }

    override fun generateLocalFilesystemURI(remoteURL: URL, checksum: Checksum?): URI? {
        val urlHash = remoteURL.toString().toByteArray().md5Hex()
        // Use checksum value as part of the file name (like iOS)
        val fileName = File(urlHash).name + (checksum?.value ?: "")
        if (fileName.isEmpty()) return null

        val extension = remoteURL.path.substringAfterLast('.', "")
        val fileWithExtension = "$fileName.$extension"

        return File(cacheDir, fileWithExtension).toURI()
    }

    override fun cachedContentExists(uri: URI): Boolean =
        File(uri).exists()

    // For readability. I reads like a sentence and ! is harder to see than isFalse
    private val Boolean.isFalse: Boolean get() = !this

    override fun saveData(inputStream: InputStream, uri: URI, checksum: Checksum?) {
        val finalFile = File(uri)
        val tempFile = File.createTempFile(
            "rc_download_",
            ".tmp",
            finalFile.parentFile,
        )

        try {
            // Stream to temp file, optionally calculating checksum if available
            if (checksum != null) {
                if (streamToFileAndCompareChecksum(inputStream, tempFile, checksum).isFalse) {
                    throw Checksum.ChecksumValidationException()
                }
            } else {
                streamToFile(inputStream, tempFile)
            }

            // We will first attempt to just move the file in one shot. This is an atomic and very fast operation
            // but it is prone to failure if the temp directory and cache directory are on different volumes
            // like the SDCard and the device's internal storage
            if (!tempFile.renameTo(finalFile)) {
                // If that rename fails, we will try again with a slower,
                // non-atomic, operation that will work across volumes
                @Suppress("TooGenericExceptionCaught")
                try {
                    tempFile.copyTo(finalFile, overwrite = true)
                } catch (e: Exception) {
                    verboseLog { "Failed to copy temp file to final file: ${e.message}" }
                    finalFile.delete()
                }
            }
        } finally {
            tempFile.delete()
        }
    }

    @Throws(IOException::class)
    private fun streamToFile(inputStream: InputStream, file: File) {
        FileOutputStream(file).use { outputStream ->
            inputStream.copyTo(outputStream, bufferSize = BUFFER_SIZE)
        }
    }

    @Throws(IOException::class)
    private fun streamToFileAndCompareChecksum(
        inputStream: InputStream,
        file: File,
        checksum: Checksum,
    ): Boolean {
        val digest = MessageDigest.getInstance(checksum.algorithm.algorithmName)

        FileOutputStream(file).use { outputStream ->
            val buffer = ByteArray(BUFFER_SIZE)
            var bytesRead: Int

            while (inputStream.read(buffer).also { bytesRead = it } != -1) {
                // Update checksum
                digest.update(buffer, 0, bytesRead)

                // Write to file
                outputStream.write(buffer, 0, bytesRead)
            }

            outputStream.flush()
        }

        val hash = digest.digest()

        val computedChecksum = Checksum(
            checksum.algorithm,
            hash.toHexString(),
        )

        return checksum == computedChecksum
    }
}
