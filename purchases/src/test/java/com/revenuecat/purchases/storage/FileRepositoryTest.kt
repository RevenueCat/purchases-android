package com.revenuecat.purchases.storage

import com.revenuecat.purchases.LogHandler
import com.revenuecat.purchases.models.Checksum
import com.revenuecat.purchases.utils.CoroutineTest
import com.revenuecat.purchases.utils.TestUrlConnection
import com.revenuecat.purchases.utils.TestUrlConnectionFactory
import io.mockk.Runs
import io.mockk.every
import io.mockk.just
import io.mockk.mockk
import io.mockk.slot
import io.mockk.verify
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.assertj.core.api.Assertions.assertThat
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.IOException
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.URI
import java.net.URL
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger

@OptIn(ExperimentalCoroutinesApi::class)
class FileRepositoryTest : CoroutineTest() {
    private companion object {
        const val TEST_URL = "https://www.sample.com"
        const val TEST_URI = "data:sample/some/path"
        const val CONCURRENCY_LIMIT = 2
        const val TOTAL_DOWNLOADS = 6
        const val LATCH_TIMEOUT_SECONDS = 5L
        const val POLL_INTERVAL_MILLIS = 10L
        val cacheUri = URI(TEST_URI)
        val url: URL = URL(TEST_URL)
        val goodConnection = TestUrlConnection(
            responseCode = HttpURLConnection.HTTP_OK,
            inputStream = ByteArrayInputStream(ByteArray(0)),
        )

        val badConnection = TestUrlConnection(
            responseCode = HttpURLConnection.HTTP_BAD_REQUEST,
            inputStream = ByteArrayInputStream(ByteArray(0)),
        )
    }

    @Test
    fun `if content exists, network is not called`() = runTest {
        val factory = TestUrlConnectionFactory(emptyMap())

        val mockCache = mockk<LocalFileCache>()
        every { mockCache.generateLocalFilesystemURI(url, null) } returns cacheUri
        every { mockCache.cachedContentExists(cacheUri) } returns true

        val defaultFileRepository = DefaultFileRepository(
            store = KeyedDeferredValueStore(),
            fileCacheManager = mockCache,
            logHandler = mockk<LogHandler>(relaxed = true),
            urlConnectionFactory = factory,
        )

        val result = defaultFileRepository.generateOrGetCachedFileURL(url)

        assertThat(result).isEqualTo(cacheUri)
        assertThat(factory.createdConnections.size).isEqualTo(0)
    }

    @Test
    fun `prefetch invokes network and saves file`() = runTest {
        val factory = TestUrlConnectionFactory(mapOf(TEST_URL to goodConnection))
        val mockCache = mockk<LocalFileCache>()

        every { mockCache.generateLocalFilesystemURI(url, null) } returns cacheUri
        every { mockCache.cachedContentExists(cacheUri) } returns false
        every { mockCache.saveData(any<InputStream>(), cacheUri, null) } just Runs

        val defaultFileRepository = DefaultFileRepository(
            store = KeyedDeferredValueStore(),
            fileCacheManager = mockCache,
            ioScope = this,
            logHandler = mockk<LogHandler>(relaxed = true),
            urlConnectionFactory = factory,
        )

        defaultFileRepository.prefetch(listOf(url to null))

        advanceUntilIdle()

        defaultFileRepository.store.deferred.values.awaitAll()

        assertThat(factory.createdConnections.size).isEqualTo(1)
        assertThat(factory.createdConnections.first()).isEqualTo(TEST_URL)
        verify(exactly = 1) { mockCache.saveData(any<InputStream>(), cacheUri, null) }
    }

    @Test
    fun `when cacheUri cannot be assembled, throws exception`() = runTest {
        val factory = TestUrlConnectionFactory(emptyMap())

        val mockCache = mockk<LocalFileCache>()
        every { mockCache.generateLocalFilesystemURI(url, null) } returns null

        val defaultFileRepository = DefaultFileRepository(
            store = KeyedDeferredValueStore(),
            fileCacheManager = mockCache,
            logHandler = mockk<LogHandler>(relaxed = true),
            urlConnectionFactory = factory,
        )

        assertThrows(DefaultFileRepository.Error.FailedToCreateCacheDirectory::class) {
            defaultFileRepository.generateOrGetCachedFileURL(url)
        }
    }

    @Test
    fun `when network fails, throws exception`() = runTest {
        val factory = TestUrlConnectionFactory(mapOf(TEST_URL to badConnection))
        val mockCache = mockk<LocalFileCache>()
        every { mockCache.generateLocalFilesystemURI(url, null) } returns cacheUri
        every { mockCache.cachedContentExists(cacheUri) } returns false

        val defaultFileRepository = DefaultFileRepository(
            store = KeyedDeferredValueStore(),
            fileCacheManager = mockCache,
            logHandler = mockk<LogHandler>(relaxed = true),
            urlConnectionFactory = factory,
        )

        assertThrows(DefaultFileRepository.Error.FailedToFetchFileFromRemoteSource::class) {
            defaultFileRepository.generateOrGetCachedFileURL(url)
        }

        assertThat(factory.createdConnections.size).isEqualTo(1)
        assertThat(factory.createdConnections.first()).isEqualTo(TEST_URL)
    }

    @Test
    fun `when network succeeds, saves file, returns uri`() = runTest {
        val factory = TestUrlConnectionFactory(mapOf(TEST_URL to goodConnection))
        val mockCache = mockk<LocalFileCache>()
        every { mockCache.generateLocalFilesystemURI(url, null) } returns cacheUri
        every { mockCache.cachedContentExists(cacheUri) } returns false
        every { mockCache.saveData(any<InputStream>(), cacheUri, null) } just Runs

        val defaultFileRepository = DefaultFileRepository(
            store = KeyedDeferredValueStore(),
            fileCacheManager = mockCache,
            logHandler = mockk<LogHandler>(relaxed = true),
            urlConnectionFactory = factory,
        )

        val result = defaultFileRepository.generateOrGetCachedFileURL(url)
        assertThat(result).isEqualTo(cacheUri)
        verify(exactly = 1) { mockCache.saveData(any<InputStream>(), cacheUri, null) }
    }

    @Test
    fun `when save fails, throws exception`() = runTest {
        val factory = TestUrlConnectionFactory(mapOf(TEST_URL to goodConnection))
        val mockCache = mockk<LocalFileCache>()
        every { mockCache.generateLocalFilesystemURI(url, null) } returns cacheUri
        every { mockCache.cachedContentExists(cacheUri) } returns false
        every {
            mockCache.saveData(any<InputStream>(), cacheUri, null)
        } throws IOException("Failed to save data")

        val defaultFileRepository = DefaultFileRepository(
            store = KeyedDeferredValueStore(),
            fileCacheManager = mockCache,
            logHandler = mockk<LogHandler>(relaxed = true),
            urlConnectionFactory = factory,
        )

        assertThrows(DefaultFileRepository.Error.FailedToSaveCachedFile::class) {
            defaultFileRepository.generateOrGetCachedFileURL(url)
        }

        verify(exactly = 1) { mockCache.saveData(any<InputStream>(), cacheUri, null) }
    }

    @Test
    fun `connection is closed after successful save`() = runTest {
        val connection = TestUrlConnection(
            responseCode = HttpURLConnection.HTTP_OK,
            inputStream = ByteArrayInputStream("test data".toByteArray()),
        )
        val factory = TestUrlConnectionFactory(mapOf(TEST_URL to connection))
        val mockCache = mockk<LocalFileCache>()
        every { mockCache.generateLocalFilesystemURI(url, null) } returns cacheUri
        every { mockCache.cachedContentExists(cacheUri) } returns false
        every { mockCache.saveData(any<InputStream>(), cacheUri, null) } just Runs

        val defaultFileRepository = DefaultFileRepository(
            store = KeyedDeferredValueStore(),
            fileCacheManager = mockCache,
            logHandler = mockk<LogHandler>(relaxed = true),
            urlConnectionFactory = factory,
        )

        defaultFileRepository.generateOrGetCachedFileURL(url)

        // Verify connection was disconnected
        assertThat(connection.isDisconnected).isTrue()
    }

    @Test
    fun `connection is closed even when save fails`() = runTest {
        val connection = TestUrlConnection(
            responseCode = HttpURLConnection.HTTP_OK,
            inputStream = ByteArrayInputStream("test data".toByteArray()),
        )
        val factory = TestUrlConnectionFactory(mapOf(TEST_URL to connection))
        val mockCache = mockk<LocalFileCache>()
        every { mockCache.generateLocalFilesystemURI(url, null) } returns cacheUri
        every { mockCache.cachedContentExists(cacheUri) } returns false
        every {
            mockCache.saveData(any<InputStream>(), cacheUri, null)
        } throws IOException("Save failed")

        val defaultFileRepository = DefaultFileRepository(
            store = KeyedDeferredValueStore(),
            fileCacheManager = mockCache,
            logHandler = mockk<LogHandler>(relaxed = true),
            urlConnectionFactory = factory,
        )

        assertThrows(DefaultFileRepository.Error.FailedToSaveCachedFile::class) {
            defaultFileRepository.generateOrGetCachedFileURL(url)
        }

        // Verify connection was disconnected even on failure
        assertThat(connection.isDisconnected).isTrue()
    }

    @Test
    fun `stream is passed to saveData with correct content`() = runTest {
        val testData = "test file content".toByteArray()
        val connection = TestUrlConnection(
            responseCode = HttpURLConnection.HTTP_OK,
            inputStream = ByteArrayInputStream(testData),
        )
        val factory = TestUrlConnectionFactory(mapOf(TEST_URL to connection))
        val mockCache = mockk<LocalFileCache>()
        val streamSlot = slot<InputStream>()

        every { mockCache.generateLocalFilesystemURI(url, null) } returns cacheUri
        every { mockCache.cachedContentExists(cacheUri) } returns false
        every { mockCache.saveData(capture(streamSlot), cacheUri) } answers {
            // Verify stream content
            val capturedStream = streamSlot.captured
            val readData = capturedStream.readBytes()
            assertThat(readData).isEqualTo(testData)
        }

        val defaultFileRepository = DefaultFileRepository(
            store = KeyedDeferredValueStore(),
            fileCacheManager = mockCache,
            logHandler = mockk<LogHandler>(relaxed = true),
            urlConnectionFactory = factory,
        )

        defaultFileRepository.generateOrGetCachedFileURL(url)

        verify(exactly = 1) { mockCache.saveData(any<InputStream>(), cacheUri, null) }
    }

    @Test
    fun `concurrent requests for same URL only download once`() = runTest {
        val connection = TestUrlConnection(
            responseCode = HttpURLConnection.HTTP_OK,
            inputStream = ByteArrayInputStream("data".toByteArray()),
        )
        val factory = TestUrlConnectionFactory(mapOf(TEST_URL to connection))
        val mockCache = mockk<LocalFileCache>()

        every { mockCache.generateLocalFilesystemURI(url, null) } returns cacheUri
        every { mockCache.cachedContentExists(cacheUri) } returns false
        every { mockCache.saveData(any<InputStream>(), cacheUri, null) } just Runs

        val store = KeyedDeferredValueStore<DefaultFileRepository.CacheKey, URI>()
        val defaultFileRepository = DefaultFileRepository(
            store = store,
            fileCacheManager = mockCache,
            ioScope = this,
            logHandler = mockk<LogHandler>(relaxed = true),
            urlConnectionFactory = factory,
        )

        // Launch multiple concurrent requests for same URL
        val deferred1 = async { defaultFileRepository.generateOrGetCachedFileURL(url) }
        val deferred2 = async { defaultFileRepository.generateOrGetCachedFileURL(url) }
        val deferred3 = async { defaultFileRepository.generateOrGetCachedFileURL(url) }

        val results = awaitAll(deferred1, deferred2, deferred3)

        // All return same URI
        assertThat(results).allMatch { it == cacheUri }

        // Network was only called once
        assertThat(factory.createdConnections.size).isEqualTo(1)
        verify(exactly = 1) { mockCache.saveData(any<InputStream>(), cacheUri, null) }
    }

    @Test
    fun `injected concurrency-limited scope caps concurrent downloads`() = runBlocking<Unit> {
        val active = AtomicInteger(0)
        val maxConcurrent = AtomicInteger(0)
        val release = CountDownLatch(1)

        // createConnection runs on the injected dispatcher (downloadFile no longer switches dispatchers),
        // so blocking here holds a limited slot and makes the in-flight count observable.
        val factory = TestUrlConnectionFactory(connectionProvider = {
            maxConcurrent.accumulateAndGet(active.incrementAndGet()) { a, b -> maxOf(a, b) }
            release.await(LATCH_TIMEOUT_SECONDS, TimeUnit.SECONDS)
            active.decrementAndGet()
            TestUrlConnection(HttpURLConnection.HTTP_OK, ByteArrayInputStream(ByteArray(0)))
        })

        // A real fake (not a mock): MockK serializes concurrent invocations, which would mask the
        // parallelism this test is measuring.
        val fakeCache = object : LocalFileCache {
            override fun generateLocalFilesystemURI(remoteURL: URL, checksum: Checksum?): URI =
                URI("data:" + remoteURL.file)

            override fun cachedContentExists(uri: URI): Boolean = false

            override fun saveData(inputStream: InputStream, uri: URI, checksum: Checksum?) = Unit
        }

        val repository = DefaultFileRepository(
            store = KeyedDeferredValueStore(),
            fileCacheManager = fakeCache,
            ioScope = CoroutineScope(Dispatchers.IO.limitedParallelism(CONCURRENCY_LIMIT)),
            logHandler = mockk<LogHandler>(relaxed = true),
            urlConnectionFactory = factory,
        )

        // Distinct URLs so the dedup store doesn't coalesce them into a single download. Dispatched on
        // Dispatchers.Default so they run on real threads, independent of the polling thread below.
        val downloads = (0 until TOTAL_DOWNLOADS).map { index ->
            async(Dispatchers.Default) {
                repository.generateOrGetCachedFileURL(URL("https://cdn.example.com/file_$index"))
            }
        }

        // Let the dispatcher saturate, then release everything.
        val deadline = System.currentTimeMillis() + TimeUnit.SECONDS.toMillis(LATCH_TIMEOUT_SECONDS)
        while (maxConcurrent.get() < CONCURRENCY_LIMIT && System.currentTimeMillis() < deadline) {
            Thread.sleep(POLL_INTERVAL_MILLIS)
        }
        release.countDown()
        val results = downloads.awaitAll()

        // Never more than the limit ran at once, and every download still completed.
        assertThat(maxConcurrent.get()).isEqualTo(CONCURRENCY_LIMIT)
        assertThat(results).hasSize(TOTAL_DOWNLOADS)
    }

    // Checksum validation tests

    @Test
    fun `generateOrGetCachedFileURL with checksum validation succeeds`() = runTest {
        val testData = "test content".toByteArray()
        val expectedChecksum = Checksum.generate(testData, Checksum.Algorithm.SHA256)
        val checksumUri = URI("$TEST_URI.${expectedChecksum.value}")

        val connection = TestUrlConnection(
            responseCode = HttpURLConnection.HTTP_OK,
            inputStream = ByteArrayInputStream(testData),
        )
        val factory = TestUrlConnectionFactory(mapOf(TEST_URL to connection))
        val mockCache = mockk<LocalFileCache>()

        every { mockCache.generateLocalFilesystemURI(url, expectedChecksum) } returns checksumUri
        every { mockCache.cachedContentExists(checksumUri) } returns false
        every { mockCache.saveData(any<InputStream>(), checksumUri, expectedChecksum) } just Runs

        val defaultFileRepository = DefaultFileRepository(
            store = KeyedDeferredValueStore(),
            fileCacheManager = mockCache,
            logHandler = mockk<LogHandler>(relaxed = true),
            urlConnectionFactory = factory,
        )

        val uri = defaultFileRepository.generateOrGetCachedFileURL(url, expectedChecksum)

        assertThat(uri).isEqualTo(checksumUri)
        verify(exactly = 1) { mockCache.saveData(any<InputStream>(), checksumUri, expectedChecksum) }
    }

    @Test
    fun `generateOrGetCachedFileURL with wrong checksum throws`() = runTest {
        val testData = "test content".toByteArray()
        val wrongChecksum = Checksum(
            Checksum.Algorithm.SHA256,
            "wrong_hash_0123456789abcdef0123456789abcdef0123456789abcdef0123456789abcdef",
        )
        val checksumUri = URI("$TEST_URI.${wrongChecksum.value}")

        val connection = TestUrlConnection(
            responseCode = HttpURLConnection.HTTP_OK,
            inputStream = ByteArrayInputStream(testData),
        )
        val factory = TestUrlConnectionFactory(mapOf(TEST_URL to connection))
        val mockCache = mockk<LocalFileCache>()

        every { mockCache.generateLocalFilesystemURI(url, wrongChecksum) } returns checksumUri
        every { mockCache.cachedContentExists(checksumUri) } returns false
        every {
            mockCache.saveData(any<InputStream>(), checksumUri, wrongChecksum)
        } throws Checksum.ChecksumValidationException()

        val defaultFileRepository = DefaultFileRepository(
            store = KeyedDeferredValueStore(),
            fileCacheManager = mockCache,
            logHandler = mockk<LogHandler>(relaxed = true),
            urlConnectionFactory = factory,
        )

        assertThrows(DefaultFileRepository.Error.ChecksumValidationFailed::class) {
            defaultFileRepository.generateOrGetCachedFileURL(url, wrongChecksum)
        }
    }

    @Test
    fun `different checksums create separate cache entries`() = runTest {
        val testData = "test content".toByteArray()
        val checksum1 = Checksum(Checksum.Algorithm.SHA256, "hash1")
        val checksum2 = Checksum(Checksum.Algorithm.SHA256, "hash2")
        val uri1 = URI("$TEST_URI.hash1")
        val uri2 = URI("$TEST_URI.hash2")

        val connection = TestUrlConnection(
            responseCode = HttpURLConnection.HTTP_OK,
            inputStream = ByteArrayInputStream(testData),
        )
        val factory = TestUrlConnectionFactory(mapOf(TEST_URL to connection))
        val mockCache = mockk<LocalFileCache>()

        every { mockCache.generateLocalFilesystemURI(url, checksum1) } returns uri1
        every { mockCache.generateLocalFilesystemURI(url, checksum2) } returns uri2
        every { mockCache.cachedContentExists(uri1) } returns false
        every { mockCache.cachedContentExists(uri2) } returns false
        every { mockCache.saveData(any<InputStream>(), uri1, checksum1) } just Runs
        every { mockCache.saveData(any<InputStream>(), uri2, checksum2) } just Runs

        val defaultFileRepository = DefaultFileRepository(
            store = KeyedDeferredValueStore(),
            fileCacheManager = mockCache,
            logHandler = mockk<LogHandler>(relaxed = true),
            urlConnectionFactory = factory,
        )

        val result1 = defaultFileRepository.generateOrGetCachedFileURL(url, checksum1)
        val result2 = defaultFileRepository.generateOrGetCachedFileURL(url, checksum2)

        assertThat(result1).isEqualTo(uri1)
        assertThat(result2).isEqualTo(uri2)
        assertThat(result1).isNotEqualTo(result2)
    }

    // CDN fallback tests

    private val primaryUrl = URL("https://assets.pawwalls.com/image.heic")
    private val backupUrl = URL("https://assets.8-lives-cat.io/image.heic")
    private val lastUrl = URL("https://rc-paywall-assets.global.ssl.fastly.net/image.heic")

    private fun okConnection(data: ByteArray = ByteArray(0)) = TestUrlConnection(
        responseCode = HttpURLConnection.HTTP_OK,
        inputStream = ByteArrayInputStream(data),
    )

    private fun failingConnection() = TestUrlConnection(
        responseCode = HttpURLConnection.HTTP_UNAVAILABLE,
        inputStream = ByteArrayInputStream(ByteArray(0)),
    )

    private fun cdnRepository(
        factory: TestUrlConnectionFactory,
        cache: LocalFileCache,
        logHandler: LogHandler = mockk(relaxed = true),
        candidates: List<URL> = listOf(primaryUrl, backupUrl),
    ) = DefaultFileRepository(
        store = KeyedDeferredValueStore(),
        fileCacheManager = cache,
        logHandler = logHandler,
        urlConnectionFactory = factory,
        assetURLResolver = { candidates },
    )

    @Test
    fun `network failure retries the next CDN and keeps the canonical cache file`() = runTest {
        val factory = TestUrlConnectionFactory(
            mapOf(primaryUrl.toString() to failingConnection(), backupUrl.toString() to okConnection()),
        )
        val mockCache = mockk<LocalFileCache>()
        val logHandler = mockk<LogHandler>(relaxed = true)
        every { mockCache.generateLocalFilesystemURI(primaryUrl, null) } returns cacheUri
        every { mockCache.cachedContentExists(cacheUri) } returns false
        every { mockCache.saveData(any<InputStream>(), cacheUri, null) } just Runs

        val result = cdnRepository(factory, mockCache, logHandler).generateOrGetCachedFileURL(primaryUrl)

        assertThat(result).isEqualTo(cacheUri)
        assertThat(factory.createdConnections).containsExactly(primaryUrl.toString(), backupUrl.toString())
        verify(exactly = 0) { mockCache.generateLocalFilesystemURI(backupUrl, any()) }
        verify(exactly = 0) { logHandler.e(any(), any(), any()) }
    }

    @Test
    fun `connection dropping mid-download retries the next CDN`() = runTest {
        val droppingStream = object : InputStream() {
            override fun read(): Int = throw IOException("connection reset")
        }
        val factory = TestUrlConnectionFactory(
            mapOf(
                primaryUrl.toString() to TestUrlConnection(HttpURLConnection.HTTP_OK, droppingStream),
                backupUrl.toString() to okConnection(),
            ),
        )
        val mockCache = mockk<LocalFileCache>()
        every { mockCache.generateLocalFilesystemURI(primaryUrl, null) } returns cacheUri
        every { mockCache.cachedContentExists(cacheUri) } returns false
        every { mockCache.saveData(any<InputStream>(), cacheUri, null) } answers {
            firstArg<InputStream>().read()
            Unit
        }

        val result = cdnRepository(factory, mockCache).generateOrGetCachedFileURL(primaryUrl)

        assertThat(result).isEqualTo(cacheUri)
        assertThat(factory.createdConnections).containsExactly(primaryUrl.toString(), backupUrl.toString())
    }

    @Test
    fun `checksum failure retries the next CDN`() = runTest {
        val checksum = Checksum(Checksum.Algorithm.SHA256, "abc")
        val factory = TestUrlConnectionFactory(
            mapOf(primaryUrl.toString() to okConnection(), backupUrl.toString() to okConnection()),
        )
        val mockCache = mockk<LocalFileCache>()
        every { mockCache.generateLocalFilesystemURI(primaryUrl, checksum) } returns cacheUri
        every { mockCache.cachedContentExists(cacheUri) } returns false
        every {
            mockCache.saveData(any<InputStream>(), cacheUri, checksum)
        } throws Checksum.ChecksumValidationException() andThen Unit

        cdnRepository(factory, mockCache).generateOrGetCachedFileURL(primaryUrl, checksum)

        assertThat(factory.createdConnections).containsExactly(primaryUrl.toString(), backupUrl.toString())
    }

    @Test
    fun `local write failure does not try the next CDN`() = runTest {
        val factory = TestUrlConnectionFactory(
            mapOf(primaryUrl.toString() to okConnection(), backupUrl.toString() to okConnection()),
        )
        val mockCache = mockk<LocalFileCache>()
        every { mockCache.generateLocalFilesystemURI(primaryUrl, null) } returns cacheUri
        every { mockCache.cachedContentExists(cacheUri) } returns false
        every { mockCache.saveData(any<InputStream>(), cacheUri, null) } throws IOException("disk full")

        assertThrows(DefaultFileRepository.Error.FailedToSaveCachedFile::class) {
            cdnRepository(factory, mockCache).generateOrGetCachedFileURL(primaryUrl)
        }
        assertThat(factory.createdConnections).containsExactly(primaryUrl.toString())
    }

    @Test
    fun `when every CDN fails, throws and logs one error`() = runTest {
        val factory = TestUrlConnectionFactory(
            mapOf(primaryUrl.toString() to failingConnection(), backupUrl.toString() to failingConnection()),
        )
        val mockCache = mockk<LocalFileCache>()
        val logHandler = mockk<LogHandler>(relaxed = true)
        every { mockCache.generateLocalFilesystemURI(primaryUrl, null) } returns cacheUri
        every { mockCache.cachedContentExists(cacheUri) } returns false

        assertThrows(DefaultFileRepository.Error.FailedToFetchFileFromRemoteSource::class) {
            cdnRepository(factory, mockCache, logHandler).generateOrGetCachedFileURL(primaryUrl)
        }
        assertThat(factory.createdConnections).containsExactly(primaryUrl.toString(), backupUrl.toString())
        verify(exactly = 1) { logHandler.e(any(), match { it.contains(backupUrl.toString()) }, any()) }
    }

    @Test
    fun `streamingURL without other CDNs makes no request`() = runTest {
        val factory = TestUrlConnectionFactory()

        val result = cdnRepository(factory, mockk(), candidates = listOf(primaryUrl)).streamingURL(primaryUrl)

        assertThat(result).isEqualTo(primaryUrl)
        assertThat(factory.createdConnections).isEmpty()
    }

    @Test
    fun `streamingURL uses the first CDN that answers`() = runTest {
        val factory = TestUrlConnectionFactory(mapOf(primaryUrl.toString() to okConnection()))

        val result = cdnRepository(factory, mockk()).streamingURL(primaryUrl)

        assertThat(result).isEqualTo(primaryUrl)
        assertThat(factory.createdConnections).containsExactly(primaryUrl.toString())
        assertThat(factory.requestMethods).containsExactly("HEAD")
    }

    @Test
    fun `streamingURL skips a CDN that answers with an error status`() = runTest {
        val factory = TestUrlConnectionFactory(
            mapOf(
                primaryUrl.toString() to TestUrlConnection(
                    HttpURLConnection.HTTP_NOT_FOUND,
                    ByteArrayInputStream(ByteArray(0)),
                ),
            ),
        )

        val result = cdnRepository(factory, mockk()).streamingURL(primaryUrl)

        assertThat(result).isEqualTo(backupUrl)
    }

    @Test
    fun `streamingURL skips a CDN that answers with no content`() = runTest {
        val factory = TestUrlConnectionFactory(
            mapOf(
                primaryUrl.toString() to TestUrlConnection(
                    HttpURLConnection.HTTP_NO_CONTENT,
                    ByteArrayInputStream(ByteArray(0)),
                ),
            ),
        )

        val result = cdnRepository(factory, mockk()).streamingURL(primaryUrl)

        assertThat(result).isEqualTo(backupUrl)
    }

    @Test
    fun `streamingURL checks each video once`() = runTest {
        val factory = TestUrlConnectionFactory(mapOf(primaryUrl.toString() to okConnection()))
        val repository = cdnRepository(factory, mockk())

        val results = listOf(
            async { repository.streamingURL(primaryUrl) },
            async { repository.streamingURL(primaryUrl) },
        ).awaitAll() + repository.streamingURL(primaryUrl)

        assertThat(results).containsOnly(primaryUrl)
        assertThat(factory.createdConnections).containsExactly(primaryUrl.toString())
    }

    @Test
    fun `streamingURL skips CDNs that fail and streams the last one without checking`() = runTest {
        val factory = TestUrlConnectionFactory(
            connectionProvider = { url ->
                if (url == primaryUrl.toString()) throw IOException("refused") else failingConnection()
            },
        )

        val result = cdnRepository(factory, mockk(), candidates = listOf(primaryUrl, backupUrl, lastUrl))
            .streamingURL(primaryUrl)

        assertThat(result).isEqualTo(lastUrl)
        assertThat(factory.createdConnections).containsExactly(primaryUrl.toString(), backupUrl.toString())
    }

    @Test
    fun `streamingURL checks again after no CDN answered`() = runTest {
        var offline = true
        val factory = TestUrlConnectionFactory(
            connectionProvider = { if (offline) throw IOException("offline") else okConnection() },
        )
        val repository = cdnRepository(factory, mockk())

        val whileOffline = repository.streamingURL(primaryUrl)
        offline = false
        val whenBackOnline = repository.streamingURL(primaryUrl)

        assertThat(whileOffline).isEqualTo(backupUrl)
        assertThat(whenBackOnline).isEqualTo(primaryUrl)
        assertThat(factory.createdConnections).containsExactly(primaryUrl.toString(), primaryUrl.toString())
    }
}
