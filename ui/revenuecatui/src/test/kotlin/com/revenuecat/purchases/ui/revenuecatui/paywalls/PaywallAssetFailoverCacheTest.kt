package com.revenuecat.purchases.ui.revenuecatui.paywalls

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import android.os.Looper
import androidx.test.core.app.ApplicationProvider
import coil.ImageLoader
import coil.decode.DataSource
import coil.disk.DiskCache
import coil.memory.MemoryCache
import coil.request.ImageRequest
import coil.request.ImageResult
import coil.request.SuccessResult
import coil.size.Precision
import coil.size.Size
import coil.transform.Transformation
import kotlinx.coroutines.runBlocking
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import okio.FileSystem
import org.assertj.core.api.Assertions.assertThat
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.ByteArrayOutputStream
import java.net.URL
import java.util.concurrent.CompletableFuture
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.TimeUnit
import kotlin.concurrent.thread

/** Runs [PaywallAssetFailoverInterceptor] in a real Coil pipeline with a real disk cache and a fake network. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [26])
class PaywallAssetFailoverCacheTest {

    @get:Rule
    val temporaryFolder = TemporaryFolder()

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val primary = URL("https://assets.pawwalls.com/image.png")
    private val backup = URL("https://assets.8-lives-cat.io/image.png")
    private val requestedHosts = CopyOnWriteArrayList<String>()

    @Test
    fun `a corrupt cached image is fetched from the first CDN before trying the next one`() {
        val diskCache = DiskCache.Builder().directory(temporaryFolder.newFolder()).build()
        // An entry with empty metadata is served from disk as is, so these bytes reach the decoder.
        val editor = checkNotNull(diskCache.openEditor(primary.toString()))
        FileSystem.SYSTEM.write(editor.data) { writeUtf8("not an image") }
        editor.commit()
        val imageLoader = imageLoader(diskCache, healthyHosts = setOf(primary.host))

        val result = imageLoader.load(primary)

        assertThat(result).isInstanceOf(SuccessResult::class.java)
        assertThat(requestedHosts).containsExactly(primary.host)
    }

    @Test
    fun `a cached image loads without contacting any CDN`() {
        val diskCache = DiskCache.Builder().directory(temporaryFolder.newFolder()).build()
        val editor = checkNotNull(diskCache.openEditor(primary.toString()))
        FileSystem.SYSTEM.write(editor.data) { write(pngBytes()) }
        editor.commit()
        val imageLoader = imageLoader(diskCache, healthyHosts = emptySet())

        val result = imageLoader.load(primary)

        assertThat(result).isInstanceOf(SuccessResult::class.java)
        assertThat(requestedHosts).isEmpty()
    }

    @Test
    fun `an image from the next CDN is found in memory on the next load`() {
        // No disk cache, so a memory miss would contact the CDNs again.
        val imageLoader = imageLoader(
            diskCache = null,
            healthyHosts = setOf(backup.host),
            memoryCache = MemoryCache.Builder(context).build(),
        )
        imageLoader.load(primary)
        requestedHosts.clear()

        val result = imageLoader.load(primary)

        assertThat((result as SuccessResult).dataSource).isEqualTo(DataSource.MEMORY_CACHE)
        assertThat(requestedHosts).isEmpty()
    }

    @Test
    fun `an image whose transformation changes its size is found in memory on the next load`() {
        val imageLoader = imageLoader(
            diskCache = null,
            healthyHosts = setOf(backup.host),
            memoryCache = MemoryCache.Builder(context).build(),
        )
        // Like the paywall background blur, which shrinks the image. Coil accepts the smaller cached copy only when
        // the key carries the requested size under Coil's own name.
        val shrink = object : Transformation {
            override val cacheKey = "shrink"
            override suspend fun transform(input: Bitmap, size: Size): Bitmap =
                Bitmap.createScaledBitmap(input, 1, 1, false)
        }
        val configure: ImageRequest.Builder.() -> Unit = {
            size(REQUESTED_SIZE_PX)
            precision(Precision.EXACT)
            transformations(shrink)
        }
        imageLoader.load(primary, configure)
        requestedHosts.clear()

        val result = imageLoader.load(primary, configure)

        assertThat((result as SuccessResult).dataSource).isEqualTo(DataSource.MEMORY_CACHE)
        assertThat(requestedHosts).isEmpty()
    }

    // Loads off the main thread and runs the main looper meanwhile, since Coil posts work to it. Blocking the main
    // thread instead hung the whole test task when the suite ran together.
    private fun ImageLoader.load(url: URL, configure: ImageRequest.Builder.() -> Unit = {}): ImageResult {
        val request = ImageRequest.Builder(context).data(url.toString()).apply(configure).build()
        val result = CompletableFuture<ImageResult>()
        thread {
            runCatching { runBlocking { execute(request) } }
                .onSuccess { result.complete(it) }
                .onFailure { result.completeExceptionally(it) }
        }
        val deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(LOAD_TIMEOUT_SECONDS)
        while (!result.isDone) {
            check(System.nanoTime() < deadline) { "Loading $url took longer than $LOAD_TIMEOUT_SECONDS seconds" }
            shadowOf(Looper.getMainLooper()).idle()
            Thread.sleep(LOOPER_POLL_MILLIS)
        }
        return result.get()
    }

    private fun imageLoader(
        diskCache: DiskCache?,
        healthyHosts: Set<String>,
        memoryCache: MemoryCache? = null,
    ): ImageLoader {
        val png = pngBytes()
        val client = OkHttpClient.Builder()
            .addInterceptor { chain ->
                val request = chain.request()
                val response = Response.Builder()
                    .request(request)
                    .protocol(Protocol.HTTP_1_1)
                    .message("")
                // OkHttp answers a cache-only request with 504 when it has no cache of its own.
                if (request.cacheControl.onlyIfCached) {
                    return@addInterceptor response.code(HTTP_GATEWAY_TIMEOUT).body(ByteArray(0).toResponseBody())
                        .build()
                }
                requestedHosts += request.url.host
                if (request.url.host in healthyHosts) {
                    response.code(HTTP_OK).body(png.toResponseBody("image/png".toMediaType())).build()
                } else {
                    response.code(HTTP_UNAVAILABLE).body(ByteArray(0).toResponseBody()).build()
                }
            }
            .build()
        return ImageLoader.Builder(context)
            .okHttpClient(client)
            .diskCache(diskCache)
            .memoryCache(memoryCache)
            .allowHardware(false)
            .components { add(PaywallAssetFailoverInterceptor { listOf(primary, backup) }) }
            .build()
    }

    private fun pngBytes(): ByteArray {
        val bitmap = Bitmap.createBitmap(2, 2, Bitmap.Config.ARGB_8888).apply { eraseColor(Color.BLUE) }
        return ByteArrayOutputStream().also { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }.toByteArray()
    }

    private companion object {
        const val HTTP_OK = 200
        const val HTTP_UNAVAILABLE = 503
        const val HTTP_GATEWAY_TIMEOUT = 504
        const val LOAD_TIMEOUT_SECONDS = 10L
        const val LOOPER_POLL_MILLIS = 10L
        const val REQUESTED_SIZE_PX = 100
    }
}
