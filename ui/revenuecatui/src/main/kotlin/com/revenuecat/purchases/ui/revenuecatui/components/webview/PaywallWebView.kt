@file:JvmSynthetic

package com.revenuecat.purchases.ui.revenuecatui.components.webview

import android.annotation.SuppressLint
import android.content.Context
import android.os.Looper
import android.os.SystemClock
import android.view.MotionEvent
import android.view.ViewConfiguration
import android.webkit.WebView
import kotlin.math.abs

/**
 * Directions the touched web content can still scroll by itself, as reported by the gesture probe.
 * [down] means it can show more content below, which is what a finger dragging up needs.
 */
internal data class WebContentDirections(
    val up: Boolean = false,
    val down: Boolean = false,
    val left: Boolean = false,
    val right: Boolean = false,
) {
    val isAll: Boolean get() = up && down && left && right

    companion object {
        val NONE = WebContentDirections()

        /** Converts a probe verdict (letters `u`, `d`, `l`, `r`, or `""`) to directions. */
        fun fromVerdict(verdict: String?) = WebContentDirections(
            up = verdict?.contains('u') == true,
            down = verdict?.contains('d') == true,
            left = verdict?.contains('l') == true,
            right = verdict?.contains('r') == true,
        )
    }
}

/** One verdict from the gesture probe: the [directions] and when the touch happened ([time], in ms since 1970). */
internal data class ProbeVerdict(val directions: WebContentDirections, val time: Long) {
    companion object {
        /** Reads a probe message (`"<letters> <time>"`). Returns `null` for anything malformed. */
        fun fromMessage(message: String?): ProbeVerdict? {
            val parts = message?.split(' ')?.takeIf { it.size == 2 } ?: return null
            return parts[1].toLongOrNull()?.let { ProbeVerdict(WebContentDirections.fromVerdict(parts[0]), it) }
        }
    }
}

// How much earlier than our touch-down the probe's clock may read and still be the same touch.
private const val VERDICT_CLOCK_TOLERANCE_MS = 50L

/**
 * Whether a verdict belongs to the gesture that started at [gestureStartTime] (ms since 1970). A verdict
 * from an earlier touch ran before this one started, so it can't claim it.
 */
internal fun isVerdictForGesture(verdictTime: Long, gestureStartTime: Long): Boolean =
    verdictTime > gestureStartTime - VERDICT_CLOCK_TOLERANCE_MS

/**
 * Whether the web_view should claim the drag. If not, the paywall scroll gets it.
 * - Content that pans in every direction (`touch-action: none`) claims immediately.
 * - Otherwise, once the drag passes the claim threshold, the web view claims it if the content can still
 *   scroll in the drag's direction, or if the web view itself can scroll that way.
 * [canScrollVertically]/[canScrollHorizontally] mirror View: `direction > 0` = down/end.
 *
 * The native-scrollability decision fires at half of [touchSlop], not the full slop: Compose's
 * scrollable consumes the drag on the MOVE that crosses the full slop, and interop views only receive
 * MOVEs in the Final pointer pass — so a claim decided at the full slop always loses (that MOVE
 * arrives as ACTION_CANCEL and the view is cut off for the rest of the gesture). Half slop is early
 * enough to win on a pre-slop MOVE while still reading a reliable drag direction.
 */
@Suppress("ReturnCount", "LongParameterList")
internal fun shouldWebViewOwnGesture(
    totalDx: Float,
    totalDy: Float,
    touchSlop: Int,
    webContentDirections: WebContentDirections?,
    canScrollHorizontally: (direction: Int) -> Boolean,
    canScrollVertically: (direction: Int) -> Boolean,
): Boolean {
    val content = webContentDirections ?: WebContentDirections.NONE
    if (content.isAll) return true
    val claimThreshold = (touchSlop / 2).coerceAtLeast(1)
    if (abs(totalDx) < claimThreshold && abs(totalDy) < claimThreshold) return false
    // A finger moving up or left scrolls the content toward its end (down or right).
    return if (abs(totalDy) >= abs(totalDx)) {
        val towardEnd = totalDy < 0
        (if (towardEnd) content.down else content.up) || canScrollVertically(if (towardEnd) 1 else -1)
    } else {
        val towardEnd = totalDx < 0
        (if (towardEnd) content.right else content.left) || canScrollHorizontally(if (towardEnd) 1 else -1)
    }
}

/**
 * The tracked finger's total drag delta from [downX]/[downY], or `null` once that finger is no longer
 * in [event] (lifted, or another pointer's index shifted it out). Reading [MotionEvent.getX]/[getY]
 * unconditionally (pointer index 0) would silently jump to a different finger's position once the
 * original one lifts mid-gesture.
 */
internal fun trackedPointerDelta(
    event: MotionEvent,
    trackedPointerId: Int,
    downX: Float,
    downY: Float,
): Pair<Float, Float>? {
    val pointerIndex = event.findPointerIndex(trackedPointerId)
    if (pointerIndex == -1) return null
    return (event.getX(pointerIndex) - downX) to (event.getY(pointerIndex) - downY)
}

/**
 * A [WebView] that claims a drag from the paywall scroll it's embedded in, via
 * [android.view.ViewParent.requestDisallowInterceptTouchEvent]. Compose won't hand a gesture back once
 * decided, so we never pre-claim and claim exactly once, when [shouldWebViewOwnGesture] says so.
 */
@SuppressLint("ViewConstructor")
internal class PaywallWebView(context: Context) : WebView(context) {

    private val touchSlop = ViewConfiguration.get(context).scaledTouchSlop

    // Bound once to avoid allocating a reference on every ACTION_MOVE.
    private val canScrollHorizontallyReference: (Int) -> Boolean = ::canScrollHorizontally
    private val canScrollVerticallyReference: (Int) -> Boolean = ::canScrollVertically

    private var downX = 0f
    private var downY = 0f
    private var trackedPointerId = MotionEvent.INVALID_POINTER_ID
    private var lastTotalDx = 0f
    private var lastTotalDy = 0f
    private var webContentDirections: WebContentDirections? = null
    private var gestureStartTime = 0L
    private var claimedForWebView = false

    // A verdict can arrive (asynchronously) after the finger is up; only act on it during a gesture.
    private var gestureActive = false

    @SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(event: MotionEvent): Boolean {
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                downX = event.x
                downY = event.y
                trackedPointerId = event.getPointerId(0)
                // The probe stamps its verdict with the wall clock; MotionEvent times are since boot.
                gestureStartTime = System.currentTimeMillis() - (SystemClock.uptimeMillis() - event.downTime)
                lastTotalDx = 0f
                lastTotalDy = 0f
                webContentDirections = null
                claimedForWebView = false
                gestureActive = true
            }
            MotionEvent.ACTION_MOVE -> {
                val delta = trackedPointerDelta(event, trackedPointerId, downX, downY)
                    ?: return super.onTouchEvent(event)
                lastTotalDx = delta.first
                lastTotalDy = delta.second
                claimForWebViewIfNeeded()
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> gestureActive = false
        }
        return super.onTouchEvent(event)
    }

    /**
     * Records the content's verdict and claims immediately if it owns the gesture. A late verdict from an
     * earlier touch is ignored. The
     * [WebMessageListener][androidx.webkit.WebViewCompat] callback may run off the UI thread, so hop to
     * it (inline when already there, to keep the claim within touch-slop).
     */
    @JvmSynthetic
    fun onContentGestureVerdict(verdict: ProbeVerdict) {
        if (Looper.myLooper() != Looper.getMainLooper()) {
            post { onContentGestureVerdict(verdict) }
            return
        }
        if (!gestureActive || !isVerdictForGesture(verdict.time, gestureStartTime)) return
        webContentDirections = verdict.directions
        claimForWebViewIfNeeded()
    }

    private fun claimForWebViewIfNeeded() {
        if (claimedForWebView) return
        val shouldOwn = shouldWebViewOwnGesture(
            totalDx = lastTotalDx,
            totalDy = lastTotalDy,
            touchSlop = touchSlop,
            webContentDirections = webContentDirections,
            canScrollHorizontally = canScrollHorizontallyReference,
            canScrollVertically = canScrollVerticallyReference,
        )
        if (shouldOwn) {
            claimedForWebView = true
            parent?.requestDisallowInterceptTouchEvent(true)
        }
    }
}
