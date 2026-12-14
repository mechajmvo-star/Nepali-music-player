package com.nepali.musicplayer.data

import android.net.Uri
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** Favorites, playlists, play statistics and attached lyrics. All changes are saved to Room. */
class UserDataRepository(private val dao: MusicDao, private val scope: CoroutineScope) {

    val favoriteIds: StateFlow<Set<Long>> = dao.observeFavoriteIds()
        .map { it.toSet() }
        .stateIn(scope, SharingStarted.Eagerly, emptySet())

    val playlists: StateFlow<List<PlaylistEntity>> = dao.observePlaylists()
        .stateIn(scope, SharingStarted.Eagerly, emptyList())

    /** playlistId -> ordered song ids */
    val playlistSongs: StateFlow<Map<Long, List<Long>>> = dao.observePlaylistSongs()
        .map { rows -> rows.groupBy({ it.playlistId }, { it.songId }) }
        .stateIn(scope, SharingStarted.Eagerly, emptyMap())

    val playStats: StateFlow<Map<Long, PlayStatEntity>> = dao.observePlayStats()
        .map { rows -> rows.associateBy { it.songId } }
        .stateIn(scope, SharingStarted.Eagerly, emptyMap())

    val lyrics: StateFlow<Map<Long, LyricsEntity>> = dao.observeLyrics()
        .map { rows -> rows.associateBy { it.songId } }
        .stateIn(scope, SharingStarted.Eagerly, emptyMap())

    fun toggleFavorite(songId: Long) {
        val isFav = songId in favoriteIds.value
        scope.launch(Dispatchers.IO) {
            if (isFav) dao.removeFavorite(songId) else dao.addFavorite(FavoriteEntity(songId))
        }
    }

    /** Creates a playlist and, optionally, puts songs in it straight away. */
    fun createPlaylist(name: String, songIds: List<Long> = emptyList()) {
        val clean = name.trim().ifEmpty { return }
        scope.launch(Dispatchers.IO) {
            val id = dao.insertPlaylist(PlaylistEntity(name = clean))
            songIds.distinct().forEachIndexed { i, songId ->
                dao.addPlaylistSong(PlaylistSongEntity(id, songId, i))
            }
        }
    }

    fun renamePlaylist(playlistId: Long, name: String) {
        val clean = name.trim().ifEmpty { return }
        scope.launch(Dispatchers.IO) { dao.renamePlaylist(playlistId, clean) }
    }

    fun deletePlaylist(playlistId: Long) {
        scope.launch(Dispatchers.IO) { dao.deletePlaylist(playlistId) }
    }

    fun addSongsToPlaylist(playlistId: Long, songIds: List<Long>) {
        scope.launch(Dispatchers.IO) {
            var position = dao.nextPlaylistPosition(playlistId)
            songIds.distinct().forEach { id ->
                dao.addPlaylistSong(PlaylistSongEntity(playlistId, id, position++))
            }
        }
    }

    fun removeSongFromPlaylist(playlistId: Long, songId: Long) {
        scope.launch(Dispatchers.IO) { dao.removePlaylistSong(playlistId, songId) }
    }

    fun recordPlay(songId: Long) {
        scope.launch(Dispatchers.IO) { dao.recordPlay(songId, System.currentTimeMillis()) }
    }

    fun attachLyrics(songId: Long, uri: Uri, fileName: String) {
        scope.launch(Dispatchers.IO) {
            dao.upsertLyrics(LyricsEntity(songId, uri.toString(), fileName))
        }
    }

    fun removeLyrics(songId: Long) {
        scope.launch(Dispatchers.IO) { dao.deleteLyrics(songId) }
    }

    /** Called after a song has been deleted from the device, so no stale references remain. */
    fun forgetSong(songId: Long) {
        scope.launch(Dispatchers.IO) {
            dao.forgetSongFavorite(songId)
            dao.forgetSongFromPlaylists(songId)
            dao.forgetSongStats(songId)
            dao.forgetSongLyrics(songId)
        }
    }
}
