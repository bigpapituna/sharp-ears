package com.bigpapituna.sharpears.engine.cooking

/** cook-audit: where a feed's fetch of its manifest stands this process (ui/cooking/Media.kt). */
enum class FeedState { IDLE, RUNNING, DONE, FAILED }

/**
 * cook-audit (media audit: one failed manifest request kept the library and the built-in clips away until the app was killed):
 * a start that cannot reach the host tries again after each of [WAITS_MS]; when every try failed, the next start (Tonight opened
 * again, a cook step) tries again once [AGAIN_AFTER_MS] have passed, and Tonight's Try again at once. A start that got the host's
 * manifest is the process's one (as before). Android-free, FeedRetryTest.
 */
object FeedRetry {
    val WAITS_MS = listOf(2_000L, 8_000L, 30_000L)
    const val AGAIN_AFTER_MS = 20_000L

    /** May a start run now: never while one runs or once one got the manifest; after a failed one, when [asked] or after the wait. */
    fun mayStart(state: FeedState, lastTryEnd: Long, now: Long, asked: Boolean = false): Boolean = when (state) {
        FeedState.IDLE -> true
        FeedState.RUNNING, FeedState.DONE -> false
        FeedState.FAILED -> asked || now - lastTryEnd >= AGAIN_AFTER_MS
    }
}
