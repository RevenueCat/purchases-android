package com.revenuecat.purchases.ui.revenuecatui.paywalls

import android.R as AndroidR
import android.content.Context
import android.graphics.drawable.ColorDrawable
import androidx.test.core.app.ApplicationProvider
import coil.decode.DataSource
import coil.intercept.Interceptor
import coil.request.CachePolicy
import coil.request.ErrorResult
import coil.request.ImageRequest
import coil.request.ImageResult
import coil.request.SuccessResult
import coil.size.Size
import kotlinx.coroutines.test.runTest
import org.assertj.core.api.Assertions.assertThat
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.io.IOException
import java.net.URL

@RunWith(RobolectricTestRunner::class)
class PaywallAssetFailoverInterceptorTest {

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val primary = URL("https://assets.pawwalls.com/image.heic")
    private val backup = URL("https://assets.8-lives-cat.io/image.heic")
    private val last = URL("https://rc-paywall-assets.global.ssl.fastly.net/image.heic")

    private class FakeChain(
        override val request: ImageRequest,
        private val succeedingData: Set<String>,
        private val cached: Boolean = false,
    ) : Interceptor.Chain {
        val proceeded = mutableListOf<ImageRequest>()
        override val size: Size = Size.ORIGINAL
        override fun withSize(size: Size): Interceptor.Chain = this
        override suspend fun proceed(request: ImageRequest): ImageResult {
            proceeded += request
            val fromCacheOnly = !request.networkCachePolicy.readEnabled
            return when {
                fromCacheOnly && cached -> SuccessResult(ColorDrawable(), request, DataSource.DISK)
                !fromCacheOnly && request.data.toString() in succeedingData ->
                    SuccessResult(ColorDrawable(), request, DataSource.NETWORK)
                else -> ErrorResult(null, request, IOException("failed"))
            }
        }
    }

    private fun request(data: Any = primary.toString(), networkPolicy: CachePolicy = CachePolicy.ENABLED) =
        ImageRequest.Builder(context).data(data).networkCachePolicy(networkPolicy).build()

    @Test
    fun `failed request retries the next CDN with the canonical disk cache key`() = runTest {
        val chain = FakeChain(request(), succeedingData = setOf(backup.toString()))

        val result = PaywallAssetFailoverInterceptor { listOf(primary, backup, last) }.intercept(chain)

        assertThat(result).isInstanceOf(SuccessResult::class.java)
        assertThat(chain.proceeded.map { it.data })
            .containsExactly(primary.toString(), primary.toString(), backup.toString())
        assertThat(chain.proceeded.map { it.diskCacheKey }).containsOnly(primary.toString())
        // The cache is read once on its own; CDN attempts write the disk cache but don't read it.
        assertThat(chain.proceeded.map { it.networkCachePolicy })
            .containsExactly(CachePolicy.DISABLED, CachePolicy.ENABLED, CachePolicy.ENABLED)
        assertThat(chain.proceeded.map { it.diskCachePolicy })
            .containsExactly(CachePolicy.ENABLED, CachePolicy.WRITE_ONLY, CachePolicy.WRITE_ONLY)
    }

    @Test
    fun `a cached image is returned without contacting any CDN`() = runTest {
        val chain = FakeChain(request(), succeedingData = emptySet(), cached = true)

        val result = PaywallAssetFailoverInterceptor { listOf(primary, backup) }.intercept(chain)

        assertThat(result).isInstanceOf(SuccessResult::class.java)
        assertThat(chain.proceeded.map { it.networkCachePolicy }).containsExactly(CachePolicy.DISABLED)
    }

    @Test
    fun `returns the last error when every CDN fails`() = runTest {
        val chain = FakeChain(request(), succeedingData = emptySet())

        val result = PaywallAssetFailoverInterceptor { listOf(primary, backup) }.intercept(chain)

        assertThat(result).isInstanceOf(ErrorResult::class.java)
        assertThat(result.request.data).isEqualTo(backup.toString())
        assertThat(chain.proceeded).hasSize(3)
    }

    @Test
    fun `requests without other CDNs pass through unchanged`() = runTest {
        val original = request()
        val chain = FakeChain(original, succeedingData = emptySet())

        PaywallAssetFailoverInterceptor { listOf(it) }.intercept(chain)

        assertThat(chain.proceeded).containsExactly(original)
    }

    @Test
    fun `cache-only and non-URL requests pass through unchanged`() = runTest {
        val cacheOnly = request(networkPolicy = CachePolicy.DISABLED)
        val resource = request(data = AndroidR.drawable.ic_delete)
        val resolver = PaywallAssetFailoverInterceptor { listOf(primary, backup) }

        for (original in listOf(cacheOnly, resource)) {
            val chain = FakeChain(original, succeedingData = emptySet())
            resolver.intercept(chain)
            assertThat(chain.proceeded).containsExactly(original)
        }
    }
}
