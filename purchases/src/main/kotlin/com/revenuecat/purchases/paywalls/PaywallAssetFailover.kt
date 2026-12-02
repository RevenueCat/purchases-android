package com.revenuecat.purchases.paywalls

import com.revenuecat.purchases.common.warnLog
import kotlinx.coroutines.CancellationException
import java.net.URL

/** The warning logged when a paywall asset download moves on from [failed] to [next]. */
internal fun paywallAssetRetryMessage(failed: URL, next: URL, error: Throwable): String =
    "Failed to download paywall asset from '$failed', retrying from '$next': ${error.message}"

/**
 * Runs [attempt] against each of [candidates] in order and returns the first success. A failure moves on to the
 * next candidate unless it's a cancellation, [isRetryable] rejects it, or no candidates are left, in which case it's
 * thrown. Falls back to [original] when [candidates] is empty. [onRetry] is called before moving on.
 */
@Suppress("TooGenericExceptionCaught")
internal inline fun <T> performWithFailover(
    original: URL,
    candidates: List<URL>,
    isRetryable: (Throwable) -> Boolean = { true },
    onRetry: (failed: URL, next: URL, error: Throwable) -> Unit = { failed, next, error ->
        warnLog { paywallAssetRetryMessage(failed, next, error) }
    },
    attempt: (URL) -> T,
): T {
    val urls = candidates.ifEmpty { listOf(original) }
    for ((index, url) in urls.withIndex()) {
        try {
            return attempt(url)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            val next = urls.getOrNull(index + 1)
            if (next == null || !isRetryable(e)) throw e
            onRetry(url, next, e)
        }
    }
    error("Unreachable: the last attempt either returns or throws")
}
