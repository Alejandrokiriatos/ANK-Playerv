package com.ank.player.playback

import android.os.Handler
import android.os.Looper
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService

/**
 * Owns the single playback engine for the app. MediaSessionService keeps audio/video
 * playback alive when the activity or player screen is no longer visible and provides
 * the system media notification and lock-screen controls.
 */
@OptIn(UnstableApi::class)
class PlaybackService : MediaSessionService() {
    private lateinit var player: ExoPlayer
    private lateinit var mediaSession: MediaSession

    private val progressHandler = Handler(Looper.getMainLooper())
    private val progressSaver = object : Runnable {
        override fun run() {
            savePlaybackProgress()
            if (player.isPlaying) {
                progressHandler.postDelayed(this, PROGRESS_SAVE_INTERVAL_MS)
            }
        }
    }

    override fun onCreate() {
        super.onCreate()

        player = ExoPlayer.Builder(this)
            .setAudioAttributes(AudioAttributes.DEFAULT, true)
            .build()

        mediaSession = MediaSession.Builder(this, player).build()

        player.addListener(object : Player.Listener {
            override fun onIsPlayingChanged(isPlaying: Boolean) {
                progressHandler.removeCallbacks(progressSaver)
                if (isPlaying) {
                    progressHandler.postDelayed(progressSaver, PROGRESS_SAVE_INTERVAL_MS)
                } else {
                    savePlaybackProgress()
                }
            }

            override fun onPlaybackStateChanged(playbackState: Int) {
                if (playbackState == Player.STATE_ENDED) {
                    progressHandler.removeCallbacks(progressSaver)
                    removeSavedPosition()
                }
            }
        })
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession {
        return mediaSession
    }

    override fun onTaskRemoved(rootIntent: android.content.Intent?) {
        // Keep the service alive while media is actively playing. The base implementation
        // also handles stopping an idle service once there is no active playback.
        super.onTaskRemoved(rootIntent)
    }

    override fun onDestroy() {
        progressHandler.removeCallbacks(progressSaver)
        if (::player.isInitialized) {
            savePlaybackProgress()
        }
        if (::mediaSession.isInitialized) {
            mediaSession.release()
        }
        if (::player.isInitialized) {
            player.release()
        }
        super.onDestroy()
    }

    private fun savePlaybackProgress() {
        if (!::player.isInitialized) return
        val mediaUri = player.currentMediaItem?.localConfiguration?.uri ?: return
        val key = positionKey(mediaUri.toString())
        val position = player.currentPosition.coerceAtLeast(0L)
        val duration = player.duration
        val preferences = getSharedPreferences(PLAYBACK_PREFERENCES, MODE_PRIVATE)
        if (PlaybackProgressPolicy.shouldClearSavedPosition(
                position,
                duration,
                player.playbackState == Player.STATE_ENDED
            )
        ) {
            preferences.edit().remove(key).apply()
        } else if (PlaybackProgressPolicy.shouldStorePosition(
                position,
                duration,
                player.playbackState == Player.STATE_ENDED
            )
        ) {
            preferences.edit().putLong(key, position).apply()
        }
    }

    private fun removeSavedPosition() {
        val mediaUri = player.currentMediaItem?.localConfiguration?.uri ?: return
        getSharedPreferences(PLAYBACK_PREFERENCES, MODE_PRIVATE)
            .edit()
            .remove(positionKey(mediaUri.toString()))
            .apply()
    }

    private fun positionKey(uri: String): String = "position_$uri"

    private companion object {
        const val PLAYBACK_PREFERENCES = "ank_player_playback"
        const val PROGRESS_SAVE_INTERVAL_MS = 5_000L
    }
}
