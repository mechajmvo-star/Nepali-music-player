package com.nepali.musicplayer.media

import android.content.ContentUris
import android.content.Context
import android.graphics.Bitmap
import android.provider.MediaStore
import android.util.LruCache
import android.util.Size
import androidx.core.graphics.ColorUtils
import androidx.compose.ui.graphics.Color
import androidx.palette.graphics.Palette
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Loads cover art through ContentResolver.loadThumbnail, which returns the song's embedded
 * picture or the album art MediaStore has for it. Results are cached in memory.
 */
class ArtworkLoader(private val context: Context) {

    private val cache = object : LruCache<Long, Bitmap>(
        ((Runtime.getRuntime().maxMemory() / 1024) / 8).toInt()
    ) {
        override fun sizeOf(key: Long, value: Bitmap): Int = value.byteCount / 1024
    }

    /** Returns the cover for [songId], or null when the file has no artwork. */
    suspend fun load(songId: Long, sizePx: Int = 512): Bitmap? = withContext(Dispatchers.IO) {
        cache.get(songId)?.let { return@withContext it }
        val uri = ContentUris.withAppendedId(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, songId)
        val bitmap = runCatching {
            context.contentResolver.loadThumbnail(uri, Size(sizePx, sizePx), null)
        }.getOrNull()
        bitmap?.let { cache.put(songId, it) }
        bitmap
    }
}

/** Colours taken from a cover so the Now Playing screen can match the artwork. */
data class ArtworkScheme(val accent: Color, val top: Color, val bottom: Color)

object ArtworkColors {
    private val FALLBACK: Int = 0xFF7C5CFF.toInt()

    fun schemeFrom(bitmap: Bitmap?): ArtworkScheme? {
        if (bitmap == null) return null
        val palette = Palette.from(bitmap).maximumColorCount(16).generate()
        val dominant = palette.getDominantColor(FALLBACK)
        val vibrant = palette.getVibrantColor(palette.getMutedColor(dominant))
        val dark = ColorUtils.blendARGB(dominant, 0xFF000000.toInt(), 0.55f)
        val darker = ColorUtils.blendARGB(dominant, 0xFF000000.toInt(), 0.85f)
        return ArtworkScheme(
            accent = Color(vibrant),
            top = Color(dark),
            bottom = Color(darker),
        )
    }
}
