package com.revenuecat.purchases.ui.revenuecatui.components.webview

import android.webkit.WebView
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.webkit.WebViewCompat
import androidx.webkit.WebViewFeature
import io.mockk.every
import io.mockk.mockk
import io.mockk.mockkStatic
import io.mockk.unmockkAll
import io.mockk.verify
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
internal class WebViewGestureOwnershipProbeTest {

    private val webView = mockk<WebView>(relaxed = true)

    @Before
    fun setUp() {
        mockkStatic(WebViewFeature::class, WebViewCompat::class)
        every { WebViewFeature.isFeatureSupported(WebViewFeature.WEB_MESSAGE_LISTENER) } returns true
        every { WebViewFeature.isFeatureSupported(WebViewFeature.DOCUMENT_START_SCRIPT) } returns true
        every { WebViewCompat.addWebMessageListener(any(), any(), any(), any()) } returns Unit
        every { WebViewCompat.addDocumentStartJavaScript(any(), any(), any()) } returns mockk(relaxed = true)
    }

    @After
    fun tearDown() {
        unmockkAll()
    }

    @Test
    fun `installs the probe scoped to the bundle origin when supported`() {
        webView.installGestureOwnershipProbe("https://bundle.example.com") {}

        verify {
            WebViewCompat.addWebMessageListener(webView, any(), setOf("https://bundle.example.com"), any())
            WebViewCompat.addDocumentStartJavaScript(webView, any(), setOf("https://bundle.example.com"))
        }
    }

    @Test
    fun `does nothing when the expected origin is unknown`() {
        webView.installGestureOwnershipProbe(null) {}

        verify(exactly = 0) { WebViewCompat.addWebMessageListener(any(), any(), any(), any()) }
        verify(exactly = 0) { WebViewCompat.addDocumentStartJavaScript(any(), any(), any()) }
    }

    @Test
    fun `does nothing when the web message listener feature is unsupported`() {
        every { WebViewFeature.isFeatureSupported(WebViewFeature.WEB_MESSAGE_LISTENER) } returns false

        webView.installGestureOwnershipProbe("https://bundle.example.com") {}

        verify(exactly = 0) { WebViewCompat.addWebMessageListener(any(), any(), any(), any()) }
    }

    @Test
    fun `probe script only claims touch-action none, not pan-x or pan-y`() {
        webView.installGestureOwnershipProbe("https://bundle.example.com") {}

        verify {
            WebViewCompat.addDocumentStartJavaScript(
                webView,
                match { it.contains("s.touchAction === 'none') return 'udlr'") && !it.contains("!== 'auto'") },
                any(),
            )
        }
    }

    @Test
    fun `probe script skips the root scroller`() {
        webView.installGestureOwnershipProbe("https://bundle.example.com") {}

        verify {
            WebViewCompat.addDocumentStartJavaScript(
                webView,
                match {
                    it.contains("isRootScroller") &&
                        it.contains("document.scrollingElement") &&
                        it.contains("document.documentElement") &&
                        it.contains("document.body")
                },
                any(),
            )
        }
    }

    @Test
    fun `probe script keeps the drag with overscroll-behavior contain`() {
        webView.installGestureOwnershipProbe("https://bundle.example.com") {}

        verify {
            WebViewCompat.addDocumentStartJavaScript(
                webView,
                match {
                    it.contains("keepsDrag(s.overscrollBehaviorY)") && it.contains("keepsDrag(s.overscrollBehaviorX)")
                },
                any(),
            )
        }
    }

    // Scrollers that start at the right or bottom (right-to-left, reversed flex, vertical text) have
    // negative scroll offsets, so their range starts below 0.
    @Test
    fun `probe script handles scrollers that start at the bottom or right`() {
        webView.installGestureOwnershipProbe("https://bundle.example.com") {}

        verify {
            WebViewCompat.addDocumentStartJavaScript(
                webView,
                match {
                    it.contains("s.writingMode") &&
                        it.contains("s.direction === 'rtl'") &&
                        it.contains("s.flexDirection.slice(-8) === '-reverse'") &&
                        it.contains("s.flexWrap === 'wrap-reverse'")
                },
                any(),
            )
        }
    }

    // `event.target` stops at a shadow DOM host; the composed path includes the scroller inside.
    @Test
    fun `probe script looks inside shadow DOM`() {
        webView.installGestureOwnershipProbe("https://bundle.example.com") {}

        verify {
            WebViewCompat.addDocumentStartJavaScript(
                webView,
                match { it.contains("scrollableDirections(event.composedPath())") },
                any(),
            )
        }
    }

    @Test
    fun `probe script bails on a second finger`() {
        webView.installGestureOwnershipProbe("https://bundle.example.com") {}

        verify {
            WebViewCompat.addDocumentStartJavaScript(
                webView,
                match { it.contains("event.touches.length > 1") },
                any(),
            )
        }
    }
}
