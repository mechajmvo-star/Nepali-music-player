package com.nepali.musicplayer.playback

import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture
import com.nepali.musicplayer.MusicApp

/**
 * Owns the ExoPlayer instance and the MediaSession.
 *
 * Because this is a MediaSessionService, playback keeps going when the screen is off or the app
 * is in the background. The system notification, lock-screen controls, Bluetooth and wired
 * headset buttons, and Android Auto all talk to this same session.
 */
@OptIn(UnstableApi::class)
class PlaybackService : MediaSessionService() {

    private lateinit var player: ExoPlayer
    private lateinit var store: PlaybackStore
    private var session: MediaSession? = null

    private val container get() = (application as MusicApp).container

    override fun onCreate() {
        super.onCreate()
        store = PlaybackStore(this)

        val audioAttributes = AudioAttributes.Builder()
            .setUsage(C.USAGE_MEDIA)
            .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
            .build()

        player = ExoPlayer.Builder(this)
            // handleAudioFocus = true: pauses for calls and other apps, ducks for notifications.
            .setAudioAttributes(audioAttributes, /* handleAudioFocus = */ true)
            // Pause when headphones are unplugged or a Bluetooth device disconnects.
            .setHandleAudioBecomingNoisy(true)
            // Keeps the CPU awake while playing, but nothing more.
            .setWakeMode(C.WAKE_MODE_LOCAL)
            .setSeekBackIncrementMs(10_000)
            .setSeekForwardIncrementMs(10_000)
            .build()

        player.addListener(playerListener)

        session = MediaSession.Builder(this, player)
            .setCallback(SessionCallback())
            .build()
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? = session

    override fun onDestroy() {
        saveState()
        session?.release()
        session = null
        player.removeListener(playerListener)
        container.audioEffects.release()
        player.release()
        super.onDestroy()
    }

    private val playerListener = object : Player.Listener {

        override fun onAudioSessionIdChanged(audioSessionId: Int) {
            // The equalizer, bass boost and visualizer attach to the player's audio session.
            container.audioEffects.attach(audioSessionId)
        }

        override fun onIsPlayingChanged(isPlaying: Boolean) {
            if (!isPlaying) saveState()
        }

        override fun onPositionDiscontinuity(
            oldPosition: Player.PositionInfo,
            newPosition: Player.PositionInfo,
            reason: Int,
        ) {
            if (reason == Player.DISCONTINUITY_REASON_SEEK) saveState()
        }

        override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
            saveState()
            mediaItem?.mediaId?.toLongOrNull()?.let { container.userData.recordPlay(it) }
            if (reason == Player.MEDIA_ITEM_TRANSITION_REASON_AUTO) {
                container.sleepTimer.onTrackFinished()
            }
        }

        override fun onPlayerError(error: PlaybackException) {
            // A file that cannot be played (for example, moved or deleted) is skipped
            // so the rest of the queue keeps playing.
            if (player.hasNextMediaItem()) {
                player.seekToNextMediaItem()
                player.prepare()
                player.play()
            }
        }
    }

    private fun saveState() {
        if (!::player.isInitialized || !::store.isInitialized) return
        val count = player.mediaItemCount
        if (count == 0) {
            store.clear()
            return
        }
        val items = (0 until count).map { player.getMediaItemAt(it) }
        store.save(items, player.currentMediaItemIndex, player.currentPosition)
    }

    private inner class SessionCallback : MediaSession.Callback {

        /**
         * Called by the system (for example, the Quick Settings media tile on Android 13+)
         * when playback should resume after the app was closed.
         */
        override fun onPlaybackResumption(
            mediaSession: MediaSession,
            controller: MediaSession.ControllerInfo,
        ): ListenableFuture<MediaSession.MediaItemsWithStartPosition> {
            val saved = store.load()
                ?: return Futures.immediateFailedFuture(IllegalStateException("No saved queue"))
            return Futures.immediateFuture(
                MediaSession.MediaItemsWithStartPosition(saved.items, saved.index, saved.positionMs)
            )
        }
    }
}
