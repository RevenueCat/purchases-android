@file:JvmSynthetic

package com.revenuecat.purchases.ui.revenuecatui.components.webview

import android.webkit.WebView
import androidx.webkit.WebViewCompat
import androidx.webkit.WebViewFeature
import com.revenuecat.purchases.ui.revenuecatui.helpers.Logger

private const val GESTURE_PROBE_OBJECT_NAME = "rcPaywallGestureProbe"

// On each touchstart, reports the directions the touched content (and everything around it, including
// elements inside shadow DOM) can still scroll by itself — the per-element signals native canScroll can't
// see — as letters: u (up), d (down), l (left), r (right).
// - `touch-action: none` (JS handles all panning, e.g. a map): "udlr".
// - An inner `overflow: auto`/`scroll` element: the directions it can still move from where it is now, so
//   a new drag that starts at its edge goes to the paywall. With `overscroll-behavior: contain` or `none` it
//   keeps both directions on that axis, like a browser.
// The letters are followed by a space and the time of the touch (`Date.now()`), so an answer that arrives
// late can't be applied to the next touch. Passive.
private val GESTURE_PROBE_SCRIPT =
    """
    (function () {
      var name = '$GESTURE_PROBE_OBJECT_NAME';
      var ELEMENT_NODE = Node.ELEMENT_NODE;
      function isRootScroller(n) {
        return n === document.scrollingElement || n === document.documentElement || n === document.body;
      }
      function keepsDrag(behavior) {
        return behavior === 'contain' || behavior === 'none';
      }
      // Whether a scroller starts at its right / bottom edge. Its scroll offset then runs from -max to 0
      // instead of 0 to max. This follows CSS: the writing mode and `direction` set where text starts, and
      // a flex container also flips with `*-reverse` and `wrap-reverse`.
      function startsAtEnd(s) {
        var mode = s.writingMode;
        var vertical = mode.indexOf('vertical') === 0 || mode.indexOf('sideways') === 0;
        var inlineFlipped = (s.direction === 'rtl') !== (mode === 'sideways-lr');
        var blockFlipped = vertical && mode.slice(-2) === 'rl';
        if (s.display.indexOf('flex') === -1) {
          return vertical ? { x: blockFlipped, y: inlineFlipped } : { x: inlineFlipped, y: blockFlipped };
        }
        var column = s.flexDirection.indexOf('column') === 0;
        var mainFlipped = (column ? blockFlipped : inlineFlipped) !== (s.flexDirection.slice(-8) === '-reverse');
        var crossFlipped = (column ? inlineFlipped : blockFlipped) !== (s.flexWrap === 'wrap-reverse');
        var mainIsX = column === vertical;
        return mainIsX ? { x: mainFlipped, y: crossFlipped } : { x: crossFlipped, y: mainFlipped };
      }
      // Which ways a scroller at `offset` can still move. An offset away from 0 shows which way the range
      // runs. Within 1px of 0 (Android can report e.g. 0.38 at the start) we use where the scroller starts.
      function canMove(offset, max, flipped) {
        var min = offset < -1 || (offset <= 1 && flipped) ? -max : 0;
        return { back: offset > min + 1, forward: offset < min + max - 1 };
      }
      // `path` is the touch event's composed path: the touched element first, then its ancestors, through
      // any open shadow roots.
      function scrollableDirections(path) {
        var up = false, down = false, left = false, right = false;
        for (var i = 0; i < path.length; i++) {
          var n = path[i];
          if (!n || n.nodeType !== ELEMENT_NODE) continue;
          var s = getComputedStyle(n);
          // Only `none` means the browser won't pan this element at all (JS owns every axis). `pan-x`/
          // `pan-y` still let native scroll handle an axis, already covered by canScroll*.
          if (s.touchAction === 'none') return 'udlr';
          // The root scroller is the WebView's own scroll, already tracked by canScroll* with correct
          // edge handoff; only inner scrollers are invisible to it.
          if (isRootScroller(n)) continue;
          // Report only the directions this scroller can still move in, so a carousel doesn't block
          // vertical drags and a list at its edge hands the next drag to the paywall.
          var scrollsY = (s.overflowY === 'auto' || s.overflowY === 'scroll') && n.scrollHeight > n.clientHeight;
          var scrollsX = (s.overflowX === 'auto' || s.overflowX === 'scroll') && n.scrollWidth > n.clientWidth;
          if (!scrollsX && !scrollsY) continue;
          var flipped = startsAtEnd(s);
          if (scrollsY) {
            var keepY = keepsDrag(s.overscrollBehaviorY);
            var y = canMove(n.scrollTop, n.scrollHeight - n.clientHeight, flipped.y);
            if (keepY || y.back) up = true;
            if (keepY || y.forward) down = true;
          }
          if (scrollsX) {
            var keepX = keepsDrag(s.overscrollBehaviorX);
            var x = canMove(n.scrollLeft, n.scrollWidth - n.clientWidth, flipped.x);
            if (keepX || x.back) left = true;
            if (keepX || x.forward) right = true;
          }
        }
        return (up ? 'u' : '') + (down ? 'd' : '') + (left ? 'l' : '') + (right ? 'r' : '');
      }
      document.addEventListener('touchstart', function (event) {
        // Only the first finger of a sequence: the recognizer tracks one gesture, so a second finger's
        // verdict must not overwrite it.
        if (event.touches.length > 1) return;
        try {
          // `event.target` would stop at a shadow DOM host; the composed path includes what's inside.
          window[name].postMessage(scrollableDirections(event.composedPath()) + ' ' + Date.now());
        } catch (e) {}
      }, { passive: true, capture: true });
    })();
    """.trimIndent()

/**
 * Best-effort per-gesture probe reporting via [onVerdict] the directions the touched content can still scroll.
 * No-op on old WebViews lacking the features (native scrollability arbitrates alone). Content panning
 * purely via a non-passive `preventDefault` without a `touch-action` isn't detected.
 */
@Suppress("TooGenericExceptionCaught", "ReturnCount")
internal fun WebView.installGestureOwnershipProbe(
    expectedOrigin: String?,
    onVerdict: (verdict: ProbeVerdict) -> Unit,
) {
    if (!WebViewFeature.isFeatureSupported(WebViewFeature.WEB_MESSAGE_LISTENER)) return
    if (!WebViewFeature.isFeatureSupported(WebViewFeature.DOCUMENT_START_SCRIPT)) return
    val origin = expectedOrigin ?: return
    val allowedOrigins = setOf(origin)
    try {
        WebViewCompat.addWebMessageListener(
            this,
            GESTURE_PROBE_OBJECT_NAME,
            allowedOrigins,
        ) { _, message, _, isMainFrame, _ ->
            val verdict = ProbeVerdict.fromMessage(message.data)
            if (isMainFrame && verdict != null) onVerdict(verdict)
        }
        WebViewCompat.addDocumentStartJavaScript(this, GESTURE_PROBE_SCRIPT, allowedOrigins)
    } catch (error: RuntimeException) {
        Logger.w(
            "Paywalls V2 web_view could not install the gesture-ownership probe; drag arbitration " +
                "will use native scrollability only. $error",
        )
    }
}

/** Symmetric teardown for [installGestureOwnershipProbe] so a late verdict can't fire after release. */
@Suppress("TooGenericExceptionCaught")
internal fun WebView.removeGestureOwnershipProbe() {
    if (!WebViewFeature.isFeatureSupported(WebViewFeature.WEB_MESSAGE_LISTENER)) return
    try {
        WebViewCompat.removeWebMessageListener(this, GESTURE_PROBE_OBJECT_NAME)
    } catch (error: RuntimeException) {
        Logger.d("Paywalls V2 web_view gesture probe listener already removed. $error")
    }
}
