package com.nepali.musicplayer.playback

import android.content.ComponentName
import android.content.Context
import android.content.ContentUris
import android.net.Uri
import androidx.core.content.ContextCompat
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.google.common.util.concurrent.ListenableFuture
import com.nepali.musicplayer.data.Song
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * The app's side of the playback session: a MediaController connected to [PlaybackService].
 * Every control in the UI goes through here, and the UI reads [state] to update itself.
 */
@OptIn(UnstableApi::class)
class PlayerConnection(
    private val context: Context,
    private val scope: CoroutineScope,
    private val store: PlaybackStore,
) {

    data class QueueEntry(val index: Int, val songId: Long, val title: String, val artist: String)

    data class PlayerState(
        val connected: Boolean = false,
        val isPlaying: Boolean = false,
        val isBuffering: Boolean = false,
        val currentIndex: Int = -1,
        val songId: Long? = null,
        val title: String = "",
        val artist: String = "",
        val album: String = "",
        val positionMs: Long = 0L,
        val durationMs: Long = 0L,
        val shuffle: Boolean = false,
        val repeatMode: Int = Player.REPEAT_MODE_OFF,
        val speed: Float = 1f,
        val queue: List<QueueEntry> = emptyList(),
        val hasNext: Boolean = false,
        val hasPrevious: Boolean = false,
    ) {
        val hasMedia: Boolean get() = queue.isNotEmpty()
    }

    private val _state = MutableStateFlow(PlayerState())
    val state: StateFlow<PlayerState> = _state.asStateFlow()

    private var future: ListenableFuture<MediaController>? = null
    private var controller: MediaController? = null
    private var tickerStarted = false

    /** Connects to the playback service. Safe to call more than once. */
    fun connect() {
        if (future != null) return
        val token = SessionToken(context, ComponentName(context, PlaybackService::class.java))
        val f = MediaController.Builder(context, token).buildAsync()
        future = f
        f.addListener({
            val c = runCatching { f.get() }.getOrElse {
                future = null // allow a later retry
                return@addListener
            }
            controller = c
            c.addListener(listener)
            restoreIfIdle(c)
            syncState()
            startTicker()
        }, ContextCompat.getMainExecutor(context))
    }

    private val listener = object : Player.Listener {
        override fun onEvents(player: Player, events: Player.Events) {
            syncState()
        }
    }

    private fun restoreIfIdle(c: MediaController) {
        if (c.mediaItemCount > 0) return
        val saved = store.load() ?: return
        // Restore the last queue paused, at the saved position. The user presses play.
        c.setMediaItems(saved.items, saved.index, saved.positionMs)
        c.prepare()
    }

    private fun syncState() {
        val c = controller ?: return
        val item = c.currentMediaItem
        val queue = (0 until c.mediaItemCount).map { i ->
            val mi = c.getMediaItemAt(i)
            QueueEntry(
                index = i,
                songId = mi.mediaId.toLongOrNull() ?: -1L,
                title = mi.mediaMetadata.title?.toString().orEmpty(),
                artist = mi.mediaMetadata.artist?.toString().orEmpty(),
            )
        }
        _state.update {
            it.copy(
                connected = true,
                isPlaying = c.isPlaying,
                isBuffering = c.playbackState == Player.STATE_BUFFERING,
                currentIndex = c.currentMediaItemIndex,
                songId = item?.mediaId?.toLongOrNull(),
                title = item?.mediaMetadata?.title?.toString().orEmpty(),
                artist = item?.mediaMetadata?.artist?.toString().orEmpty(),
                album = item?.mediaMetadata?.albumTitle?.toString().orEmpty(),
                positionMs = c.currentPosition.coerceAtLeast(0L),
                durationMs = c.duration.takeIf { d -> d > 0 } ?: 0L,
                shuffle = c.shuffleModeEnabled,
                repeatMode = c.repeatMode,
                speed = c.playbackParameters.speed,
                queue = queue,
                hasNext = c.hasNextMediaItem(),
                hasPrevious = c.hasPreviousMediaItem(),
            )
        }
    }

    /** Keeps the seek bar moving: fast while playing, slow while paused. */
    private fun startTicker() {
        if (tickerStarted) return
        tickerStarted = true
        scope.launch {
            while (true) {
                val c = controller
                if (c != null) {
                    _state.update {
                        it.copy(
                            positionMs = c.currentPosition.coerceAtLeast(0L),
                            durationMs = c.duration.takeIf { d -> d > 0 } ?: 0L,
                        )
                    }
                }
                delay(if (c?.isPlaying == true) 250L else 1000L)
            }
        }
    }

    // ---- Starting playback ----------------------------------------------------------------

    /** Replaces the queue with [songs] and starts playing from [startIndex]. */
    fun playSongs(songs: List<Song>, startIndex: Int = 0, shuffle: Boolean = false) {
        val c = controller ?: return
        if (songs.isEmpty()) return
        val start = if (shuffle) songs.indices.random() else startIndex.coerceIn(0, songs.lastIndex)
        c.setMediaItems(songs.map(::toMediaItem), start, 0L)
        if (shuffle) c.shuffleModeEnabled = true
        c.prepare()
        c.play()
    }

    // ---- Queue management ------------------------------------------------------------------

    fun playNext(song: Song) {
        val c = controller ?: return
        if (c.mediaItemCount == 0) {
            playSongs(listOf(song))
        } else {
            c.addMediaItem(c.currentMediaItemIndex + 1, toMediaItem(song))
        }
    }

    fun addToQueue(songs: List<Song>) {
        val c = controller ?: return
        if (c.mediaItemCount == 0) {
            playSongs(songs)
        } else {
            c.addMediaItems(songs.map(::toMediaItem))
        }
    }

    fun removeFromQueue(index: Int) {
        controller?.takeIf { index in 0 until it.mediaItemCount }?.removeMediaItem(index)
    }

    fun moveInQueue(from: Int, to: Int) {
        val c = controller ?: return
        if (from in 0 until c.mediaItemCount && to in 0 until c.mediaItemCount) {
            c.moveMediaItem(from, to)
        }
    }

    fun jumpTo(index: Int) {
        controller?.seekTo(index, 0L)
    }

    fun clearQueue() {
        val c = controller ?: return
        c.stop()
        c.clearMediaItems()
        store.clear()
    }

    // ---- Transport controls ----------------------------------------------------------------

    fun togglePlayPause() {
        val c = controller ?: return
        when {
            c.isPlaying -> c.pause()
            c.playbackState == Player.STATE_ENDED -> {
                c.seekTo(0L, 0L)
                c.play()
            }
            else -> {
                if (c.playbackState == Player.STATE_IDLE) c.prepare()
                c.play()
            }
        }
    }

    fun pause() {
        controller?.pause()
    }

    fun next() {
        controller?.seekToNextMediaItem()
    }

    /** Like most players: the first press goes back to the start of the song; a second press goes back a song. */
    fun previous() {
        val c = controller ?: return
        if (c.currentPosition > 3_000L) c.seekTo(0L) else c.seekToPreviousMediaItem()
    }

    fun seekTo(positionMs: Long) {
        controller?.seekTo(positionMs.coerceAtLeast(0L))
    }

    fun toggleShuffle() {
        controller?.let { it.shuffleModeEnabled = !it.shuffleModeEnabled }
    }

    fun cycleRepeat() {
        val c = controller ?: return
        c.repeatMode = when (c.repeatMode) {
            Player.REPEAT_MODE_OFF -> Player.REPEAT_MODE_ALL
            Player.REPEAT_MODE_ALL -> Player.REPEAT_MODE_ONE
            else -> Player.REPEAT_MODE_OFF
        }
    }

    fun setSpeed(speed: Float) {
        controller?.setPlaybackSpeed(speed.coerceIn(0.5f, 2f))
    }

    // ---- Helpers ---------------------------------------------------------------------------

    private fun toMediaItem(song: Song): MediaItem {
        val metadata = MediaMetadata.Builder()
            .setTitle(song.title)
            .setArtist(song.artist)
            .setAlbumTitle(song.album)
            .setIsPlayable(true)
            .setArtworkUri(albumArtUri(song.albumId))
            .build()
        return MediaItem.Builder()
            .setMediaId(song.id.toString())
            .setUri(song.uri)
            .setMediaMetadata(metadata)
            .build()
    }

    /** Album art for the notification and lock screen; null when the album has no id. */
    private fun albumArtUri(albumId: Long): Uri? =
        if (albumId > 0) ContentUris.withAppendedId(ALBUM_ART_BASE, albumId) else null

    companion object {
        private val ALBUM_ART_BASE: Uri = Uri.parse("content://media/external/audio/albumart")
    }
}
