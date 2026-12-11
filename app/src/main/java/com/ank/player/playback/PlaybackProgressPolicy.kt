package com.ank.player.playback

/**
 * Shared rules for deciding when a resume position should be stored or cleared.
 * Kept free of Android dependencies so the behavior can be covered by JVM tests.
 */
internal object PlaybackProgressPolicy {
    const val COMPLETION_THRESHOLD_MS = 30_000L

    fun shouldClearSavedPosition(
        positionMs: Long,
        durationMs: Long,
        playbackEnded: Boolean
    ): Boolean {
        if (playbackEnded) return true
        if (durationMs <= 0L) return false

        val safePosition = positionMs.coerceAtLeast(0L)
        return durationMs - safePosition <= COMPLETION_THRESHOLD_MS
    }

    fun shouldStorePosition(
        positionMs: Long,
        durationMs: Long,
        playbackEnded: Boolean
    ): Boolean {
        return positionMs > 0L &&
            !shouldClearSavedPosition(positionMs, durationMs, playbackEnded)
    }
}
