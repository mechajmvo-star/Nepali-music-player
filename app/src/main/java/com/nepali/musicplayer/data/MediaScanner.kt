package com.nepali.musicplayer.data

import android.content.Context
import android.provider.MediaStore
import java.io.File

/**
 * Reads every audio file the system has indexed, using the MediaStore API.
 * Nothing is generated: if MediaStore does not know a file, it is not shown.
 */
object MediaScanner {

    /** Formats the player is expected to handle. Other extensions are skipped. */
    val SUPPORTED_EXTENSIONS = setOf("mp3", "wav", "flac", "aac", "m4a", "ogg", "oga", "opus")

    private val PROJECTION = arrayOf(
        MediaStore.Audio.Media._ID,
        MediaStore.Audio.Media.TITLE,
        MediaStore.Audio.Media.ARTIST,
        MediaStore.Audio.Media.ALBUM,
        MediaStore.Audio.Media.ALBUM_ID,
        MediaStore.Audio.Media.DURATION,
        MediaStore.Audio.Media.DATA,
        MediaStore.Audio.Media.DISPLAY_NAME,
        MediaStore.Audio.Media.DATE_ADDED,
        MediaStore.Audio.Media.SIZE,
        MediaStore.Audio.Media.MIME_TYPE,
    )

    // Leave out ringtones, alarms and notification sounds; everything else is music.
    private const val SELECTION =
        "${MediaStore.Audio.Media.IS_ALARM} = 0 AND " +
            "${MediaStore.Audio.Media.IS_RINGTONE} = 0 AND " +
            "${MediaStore.Audio.Media.IS_NOTIFICATION} = 0"

    fun scan(context: Context): List<Song> {
        val songs = ArrayList<Song>()
        context.contentResolver.query(
            MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
            PROJECTION,
            SELECTION,
            null,
            "${MediaStore.Audio.Media.DATE_ADDED} DESC",
        )?.use { c ->
            val idCol = c.getColumnIndexOrThrow(MediaStore.Audio.Media._ID)
            val titleCol = c.getColumnIndexOrThrow(MediaStore.Audio.Media.TITLE)
            val artistCol = c.getColumnIndexOrThrow(MediaStore.Audio.Media.ARTIST)
            val albumCol = c.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM)
            val albumIdCol = c.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM_ID)
            val durCol = c.getColumnIndexOrThrow(MediaStore.Audio.Media.DURATION)
            val dataCol = c.getColumnIndexOrThrow(MediaStore.Audio.Media.DATA)
            val nameCol = c.getColumnIndexOrThrow(MediaStore.Audio.Media.DISPLAY_NAME)
            val addedCol = c.getColumnIndexOrThrow(MediaStore.Audio.Media.DATE_ADDED)
            val sizeCol = c.getColumnIndexOrThrow(MediaStore.Audio.Media.SIZE)
            val mimeCol = c.getColumnIndexOrThrow(MediaStore.Audio.Media.MIME_TYPE)

            while (c.moveToNext()) {
                val path = c.getString(dataCol).orEmpty()
                val displayName = c.getString(nameCol).orEmpty()
                val fileName = if (path.isNotEmpty()) File(path).name else displayName
                if (fileName.substringAfterLast('.', "").lowercase() !in SUPPORTED_EXTENSIONS) continue

                val title = c.getString(titleCol)?.takeIf { it.isNotBlank() }
                    ?: fileName.substringBeforeLast('.')

                songs += Song(
                    id = c.getLong(idCol),
                    title = title,
                    artist = cleanTag(c.getString(artistCol), UNKNOWN_ARTIST),
                    album = cleanTag(c.getString(albumCol), UNKNOWN_ALBUM),
                    albumId = c.getLong(albumIdCol),
                    durationMs = c.getLong(durCol),
                    path = path,
                    folderPath = File(path).parent.orEmpty(),
                    displayName = fileName,
                    dateAddedSec = c.getLong(addedCol),
                    sizeBytes = c.getLong(sizeCol),
                    mimeType = c.getString(mimeCol),
                )
            }
        }
        return songs
    }

    /** MediaStore writes "<unknown>" for missing tags; replace that and blanks with a readable label. */
    private fun cleanTag(value: String?, fallback: String): String {
        val v = value?.trim()
        return if (v.isNullOrEmpty() || v == "<unknown>") fallback else v
    }
}
