package com.ank.player.playback

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PlaybackProgressPolicyTest {
    @Test
    fun clearsSavedPositionWhenPlaybackEnds() {
        assertTrue(
            PlaybackProgressPolicy.shouldClearSavedPosition(
                positionMs = 12_000L,
                durationMs = 300_000L,
                playbackEnded = true
            )
        )
    }

    @Test
    fun clearsSavedPositionWhenThirtySecondsOrLessRemain() {
        assertTrue(
            PlaybackProgressPolicy.shouldClearSavedPosition(
                positionMs = 270_000L,
                durationMs = 300_000L,
                playbackEnded = false
            )
        )
    }

    @Test
    fun keepsSavedPositionWhenMoreThanThirtySecondsRemain() {
        assertFalse(
            PlaybackProgressPolicy.shouldClearSavedPosition(
                positionMs = 269_999L,
                durationMs = 300_000L,
                playbackEnded = false
            )
        )
        assertTrue(
            PlaybackProgressPolicy.shouldStorePosition(
                positionMs = 269_999L,
                durationMs = 300_000L,
                playbackEnded = false
            )
        )
    }

    @Test
    fun keepsProgressWhenDurationIsUnknown() {
        assertFalse(
            PlaybackProgressPolicy.shouldClearSavedPosition(
                positionMs = 60_000L,
                durationMs = -1L,
                playbackEnded = false
            )
        )
    }

    @Test
    fun doesNotStoreZeroOrNegativeProgress() {
        assertFalse(
            PlaybackProgressPolicy.shouldStorePosition(
                positionMs = 0L,
                durationMs = 300_000L,
                playbackEnded = false
            )
        )
        assertFalse(
            PlaybackProgressPolicy.shouldStorePosition(
                positionMs = -10L,
                durationMs = 300_000L,
                playbackEnded = false
            )
        )
    }
}
