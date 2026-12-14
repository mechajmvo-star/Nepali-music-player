package com.nepali.musicplayer.playback

import android.content.Context
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import org.json.JSONArray
import org.json.JSONObject

/** The queue as it was when playback last paused or changed song. */
data class SavedQueue(val items: List<MediaItem>, val index: Int, val positionMs: Long)

/**
 * Remembers the queue on disk so playback can resume after the app is closed or the phone restarts.
 * Only the song id, URI and display text are stored; the audio itself stays where it is.
 */
class PlaybackStore(context: Context) {

    private val sp = context.applicationContext
        .getSharedPreferences("playback_state", Context.MODE_PRIVATE)

    fun save(items: List<MediaItem>, index: Int, positionMs: Long) {
        val array = JSONArray()
        items.forEach { item ->
            val uri = item.localConfiguration?.uri?.toString() ?: return@forEach
            array.put(
                JSONObject()
                    .put("id", item.mediaId)
                    .put("uri", uri)
                    .put("title", item.mediaMetadata.title?.toString().orEmpty())
                    .put("artist", item.mediaMetadata.artist?.toString().orEmpty())
                    .put("album", item.mediaMetadata.albumTitle?.toString().orEmpty())
            )
        }
        if (array.length() == 0) {
            clear()
            return
        }
        sp.edit()
            .putString("queue", array.toString())
            .putInt("index", index)
            .putLong("position", positionMs)
            .apply()
    }

    fun load(): SavedQueue? {
        val raw = sp.getString("queue", null) ?: return null
        return runCatching {
            val array = JSONArray(raw)
            val items = (0 until array.length()).map { i ->
                val o = array.getJSONObject(i)
                MediaItem.Builder()
                    .setMediaId(o.getString("id"))
                    .setUri(o.getString("uri"))
                    .setMediaMetadata(
                        MediaMetadata.Builder()
                            .setTitle(o.optString("title"))
                            .setArtist(o.optString("artist"))
                            .setAlbumTitle(o.optString("album"))
                            .build()
                    )
                    .build()
            }
            if (items.isEmpty()) {
                null
            } else {
                SavedQueue(
                    items = items,
                    index = sp.getInt("index", 0).coerceIn(0, items.lastIndex),
                    positionMs = sp.getLong("position", 0L).coerceAtLeast(0L),
                )
            }
        }.getOrNull()
    }

    fun clear() {
        sp.edit().remove("queue").remove("index").remove("position").apply()
    }
}
