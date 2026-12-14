package com.nepali.musicplayer.data

import android.content.ContentUris
import android.net.Uri
import android.provider.MediaStore

const val UNKNOWN_ARTIST = "Unknown artist"
const val UNKNOWN_ALBUM = "Unknown album"

/** One audio file read from MediaStore. Every field comes from the device; nothing is invented. */
data class Song(
    val id: Long,
    val title: String,
    val artist: String,
    val album: String,
    val albumId: Long,
    val durationMs: Long,
    val path: String,
    val folderPath: String,
    val displayName: String,
    val dateAddedSec: Long,
    val sizeBytes: Long,
    val mimeType: String?,
) {
    val uri: Uri
        get() = ContentUris.withAppendedId(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, id)

    val extension: String
        get() = displayName.substringAfterLast('.', "").lowercase()
}

data class Album(val id: Long, val title: String, val artist: String, val songs: List<Song>)
data class ArtistGroup(val name: String, val songs: List<Song>)
data class FolderGroup(val path: String, val name: String, val songs: List<Song>)
