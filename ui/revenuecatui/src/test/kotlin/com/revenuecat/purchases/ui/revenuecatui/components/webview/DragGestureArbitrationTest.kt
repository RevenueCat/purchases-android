package com.revenuecat.purchases.ui.revenuecatui.components.webview

import org.assertj.core.api.Assertions.assertThat
import org.junit.Test

internal class DragGestureArbitrationTest {

    private val slop = 8

    private val every = WebContentDirections(up = true, down = true, left = true, right = true)
    private val carousel = WebContentDirections(left = true, right = true)
    private val list = WebContentDirections(up = true, down = true)
    private val listAtBottom = WebContentDirections(up = true)
    private val listAtTop = WebContentDirections(down = true)

    @Suppress("LongParameterList")
    private fun shouldOwn(
        dx: Float,
        dy: Float,
        webContentDirections: WebContentDirections? = null,
        canScrollUp: Boolean = false,
        canScrollDown: Boolean = false,
        canScrollLeft: Boolean = false,
        canScrollRight: Boolean = false,
    ) = shouldWebViewOwnGesture(
        totalDx = dx,
        totalDy = dy,
        touchSlop = slop,
        webContentDirections = webContentDirections,
        // direction > 0 = towards the end (right/bottom), < 0 = towards the start (left/top)
        canScrollHorizontally = { direction -> if (direction > 0) canScrollRight else canScrollLeft },
        canScrollVertically = { direction -> if (direction > 0) canScrollDown else canScrollUp },
    )

    @Test
    fun `content verdict to own claims immediately, even within touch slop`() {
        assertThat(shouldOwn(dx = 0f, dy = 1f, webContentDirections = every)).isTrue()
    }

    @Test
    fun `content that wants the gesture owns it regardless of native scrollability`() {
        assertThat(shouldOwn(dx = 0f, dy = -50f, webContentDirections = every, canScrollDown = false)).isTrue()
    }

    @Test
    fun `a release verdict still yields to native root scroll when the page can scroll`() {
        assertThat(shouldOwn(dx = 0f, dy = -50f, webContentDirections = WebContentDirections.NONE, canScrollDown = true)).isTrue()
    }

    @Test
    fun `a release verdict with nothing to scroll hands off to the paywall`() {
        assertThat(shouldOwn(dx = 0f, dy = -50f, webContentDirections = WebContentDirections.NONE, canScrollDown = false)).isFalse()
    }

    @Test
    fun `no verdict yet - native root scroll owns while it can scroll the dragged direction`() {
        assertThat(shouldOwn(dx = 0f, dy = -50f, webContentDirections = null, canScrollDown = true)).isTrue()
    }

    @Test
    fun `no verdict yet - hands off to the paywall when the root cannot scroll`() {
        assertThat(shouldOwn(dx = 0f, dy = -50f, webContentDirections = null, canScrollDown = false)).isFalse()
    }

    @Test
    fun `movement below half the touch slop does not claim without an own verdict`() {
        assertThat(shouldOwn(dx = 0f, dy = -3f, canScrollDown = true)).isFalse()
    }

    // Compose's scrollable consumes the drag on the MOVE that crosses the system touch slop, and interop
    // views only receive MOVEs in the Final pointer pass — so a claim decided at the full slop always
    // loses (that MOVE arrives as ACTION_CANCEL). The claim must fire strictly below the system slop.
    @Test
    fun `native scrollability claims at half the touch slop, before Compose consumes at the full slop`() {
        assertThat(shouldOwn(dx = 0f, dy = -4f, canScrollDown = true)).isTrue()
        assertThat(shouldOwn(dx = 0f, dy = -7f, canScrollDown = true)).isTrue()
    }

    @Test
    fun `half-slop claim still hands off to the paywall when the root cannot scroll that direction`() {
        assertThat(shouldOwn(dx = 0f, dy = -4f, canScrollDown = false)).isFalse()
    }

    @Test
    fun `dragging up at the bottom edge hands off to the paywall`() {
        assertThat(shouldOwn(dx = 0f, dy = -50f, canScrollDown = false)).isFalse()
    }

    @Test
    fun `dragging down while the root can scroll up is owned by the web view`() {
        assertThat(shouldOwn(dx = 0f, dy = 50f, canScrollUp = true)).isTrue()
    }

    @Test
    fun `horizontal-dominant drag uses horizontal scrollability`() {
        assertThat(shouldOwn(dx = -50f, dy = 10f, canScrollRight = true)).isTrue()
        assertThat(shouldOwn(dx = -50f, dy = 10f, canScrollRight = false)).isFalse()
    }

    @Test
    fun `vertical-dominant diagonal drag uses vertical scrollability`() {
        assertThat(shouldOwn(dx = 30f, dy = -50f, canScrollDown = true, canScrollLeft = true)).isTrue()
        assertThat(shouldOwn(dx = 30f, dy = -50f, canScrollDown = false, canScrollLeft = true)).isFalse()
    }

    // A vertical drag on an `overflow-x: auto` carousel should scroll the paywall.
    @Test
    fun `horizontal scroller verdict hands a vertical drag to the paywall`() {
        assertThat(shouldOwn(dx = 1f, dy = -50f, webContentDirections = carousel)).isFalse()
    }

    @Test
    fun `horizontal scroller verdict owns a horizontal drag`() {
        assertThat(shouldOwn(dx = -50f, dy = 1f, webContentDirections = carousel)).isTrue()
    }

    @Test
    fun `vertical scroller verdict owns a vertical drag and releases a horizontal one`() {
        assertThat(shouldOwn(dx = 0f, dy = -50f, webContentDirections = list)).isTrue()
        assertThat(shouldOwn(dx = -50f, dy = 0f, webContentDirections = list)).isFalse()
    }

    @Test
    fun `inner list at its bottom hands an upward drag to the paywall`() {
        assertThat(shouldOwn(dx = 0f, dy = -50f, webContentDirections = listAtBottom)).isFalse()
    }

    @Test
    fun `inner list at its bottom still owns a downward drag`() {
        assertThat(shouldOwn(dx = 0f, dy = 50f, webContentDirections = listAtBottom)).isTrue()
    }

    @Test
    fun `inner list at its top hands a downward drag to the paywall`() {
        assertThat(shouldOwn(dx = 0f, dy = 50f, webContentDirections = listAtTop)).isFalse()
    }

    @Test
    fun `direction verdict waits for the drag direction`() {
        assertThat(shouldOwn(dx = 1f, dy = 1f, webContentDirections = carousel)).isFalse()
    }

    @Test
    fun `direction verdict still yields to native root scroll`() {
        assertThat(shouldOwn(dx = 0f, dy = -50f, webContentDirections = listAtBottom, canScrollDown = true)).isTrue()
    }

    @Test
    fun `probe verdicts parse into directions`() {
        assertThat(WebContentDirections.fromVerdict("")).isEqualTo(WebContentDirections.NONE)
        assertThat(WebContentDirections.fromVerdict("u")).isEqualTo(listAtBottom)
        assertThat(WebContentDirections.fromVerdict("d")).isEqualTo(listAtTop)
        assertThat(WebContentDirections.fromVerdict("lr")).isEqualTo(carousel)
        assertThat(WebContentDirections.fromVerdict("udlr")).isEqualTo(every)
        assertThat(WebContentDirections.fromVerdict(null)).isEqualTo(WebContentDirections.NONE)
    }

    @Test
    fun `probe messages carry the directions and the touch time`() {
        assertThat(ProbeVerdict.fromMessage("lr 1700000000000"))
            .isEqualTo(ProbeVerdict(carousel, 1_700_000_000_000L))
        assertThat(ProbeVerdict.fromMessage(" 1700000000000"))
            .isEqualTo(ProbeVerdict(WebContentDirections.NONE, 1_700_000_000_000L))
    }

    @Test
    fun `malformed probe messages are ignored`() {
        assertThat(ProbeVerdict.fromMessage(null)).isNull()
        assertThat(ProbeVerdict.fromMessage("udlr")).isNull()
        assertThat(ProbeVerdict.fromMessage("udlr soon")).isNull()
        assertThat(ProbeVerdict.fromMessage("u d 1")).isNull()
    }

    @Test
    fun `an answer for this touch applies`() {
        assertThat(isVerdictForGesture(verdictTime = 1_000L, gestureStartTime = 1_000L)).isTrue()
        assertThat(isVerdictForGesture(verdictTime = 1_020L, gestureStartTime = 1_000L)).isTrue()
        // The two clocks can differ slightly.
        assertThat(isVerdictForGesture(verdictTime = 960L, gestureStartTime = 1_000L)).isTrue()
    }

    @Test
    fun `a late answer from an earlier touch is ignored`() {
        assertThat(isVerdictForGesture(verdictTime = 700L, gestureStartTime = 1_000L)).isFalse()
        assertThat(isVerdictForGesture(verdictTime = 950L, gestureStartTime = 1_000L)).isFalse()
    }
}
