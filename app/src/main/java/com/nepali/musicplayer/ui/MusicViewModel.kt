package com.nepali.musicplayer.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.nepali.musicplayer.AppContainer
import com.nepali.musicplayer.data.Album
import com.nepali.musicplayer.data.ArtistGroup
import com.nepali.musicplayer.data.FolderGroup
import com.nepali.musicplayer.data.LibraryState
import com.nepali.musicplayer.data.SortOrder
import com.nepali.musicplayer.data.Song
import com.nepali.musicplayer.playback.EqBand
import com.nepali.musicplayer.playback.PlayerConnection
import com.nepali.musicplayer.playback.SleepState
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

data class PlaylistUi(val id: Long, val name: String, val songs: List<Song>)

data class DetailData(
    val title: String,
    val subtitle: String,
    val songs: List<Song>,
    val playlistId: Long? = null,
)

/**
 * Turns the raw song list and the user's data (favorites, playlists, stats) into the lists the
 * screens show. Everything is derived from MediaStore data, so nothing here is invented.
 */
class MusicViewModel(private val container: AppContainer) : ViewModel() {

    val library: StateFlow<LibraryState> = container.library.state
    val sort: StateFlow<SortOrder> = container.prefs.sort
    val themeFlow = container.prefs.theme
    val accentFlow = container.prefs.accent
    val player: StateFlow<PlayerConnection.PlayerState> = container.player.state
    val sleep: StateFlow<SleepState> = container.sleepTimer.state
    val favoriteIds: StateFlow<Set<Long>> = container.userData.favoriteIds
    val lyrics = container.userData.lyrics
    val eqBands: StateFlow<List<EqBand>> = container.audioEffects.bands
    val eqSupported = container.audioEffects.equalizerSupported
    val bassSupported = container.audioEffects.bassSupported
    val visualizerSupported = container.audioEffects.visualizerSupported
    val spectrum = container.audioEffects.spectrum
    val eqEnabled = container.prefs.eqEnabled
    val bassEnabled = container.prefs.bassEnabled
    val bassStrength = container.prefs.bassStrength

    val songs: StateFlow<List<Song>> = combine(library, sort) { lib, order ->
        sortSongs(lib.songs, order)
    }.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val albums: StateFlow<List<Album>> = combine(songs, sort) { list, order ->
        buildAlbums(list, order)
    }.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val artists: StateFlow<List<ArtistGroup>> = songs.map { list ->
        list.groupBy { it.artist }
            .map { (name, group) -> ArtistGroup(name, group.sortedBy { it.title.lowercase() }) }
            .sortedBy { it.name.lowercase() }
    }.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val folders: StateFlow<List<FolderGroup>> = songs.map { list ->
        list.groupBy { it.folderPath }
            .map { (path, group) ->
                FolderGroup(
                    path = path,
                    name = path.substringAfterLast('/').ifEmpty { "Storage" },
                    songs = group.sortedBy { it.title.lowercase() },
                )
            }
            .sortedBy { it.name.lowercase() }
    }.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val favorites: StateFlow<List<Song>> = combine(songs, favoriteIds) { list, ids ->
        list.filter { it.id in ids }
    }.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val recentlyPlayed: StateFlow<List<Song>> =
        combine(songs, container.userData.playStats) { list, stats ->
            list.filter { stats.containsKey(it.id) }
                .sortedByDescending { stats[it.id]?.lastPlayed ?: 0L }
                .take(50)
        }.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val mostPlayed: StateFlow<List<Song>> =
        combine(songs, container.userData.playStats) { list, stats ->
            list.filter { stats.containsKey(it.id) }
                .sortedByDescending { stats[it.id]?.playCount ?: 0 }
                .take(50)
        }.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val recentlyAdded: StateFlow<List<Song>> = songs.map { list ->
        list.sortedByDescending { it.dateAddedSec }.take(100)
    }.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val playlists: StateFlow<List<PlaylistUi>> = combine(
        container.userData.playlists,
        container.userData.playlistSongs,
        songs,
    ) { lists, membership, all ->
        val byId = all.associateBy { it.id }
        lists.map { p ->
            PlaylistUi(
                id = p.id,
                name = p.name,
                songs = membership[p.id].orEmpty().mapNotNull { byId[it] },
            )
        }
    }.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    /** Songs for one detail screen. [kind] is album, artist, folder, playlist, favorites, recent, most or added. */
    fun detailFlow(kind: String, key: String): Flow<DetailData> = when (kind) {
        "album" -> albums.map { list ->
            val a = list.firstOrNull { it.id.toString() == key }
            DetailData(a?.title ?: "Album", a?.artist.orEmpty(), a?.songs.orEmpty())
        }
        "artist" -> artists.map { list ->
            val a = list.firstOrNull { it.name == key }
            DetailData(a?.name ?: "Artist", "Artist", a?.songs.orEmpty())
        }
        "folder" -> folders.map { list ->
            val f = list.firstOrNull { it.path == key }
            DetailData(f?.name ?: "Folder", f?.path.orEmpty(), f?.songs.orEmpty())
        }
        "playlist" -> playlists.map { list ->
            val p = list.firstOrNull { it.id.toString() == key }
            DetailData(p?.name ?: "Playlist", "Playlist", p?.songs.orEmpty(), p?.id)
        }
        "favorites" -> favorites.map { DetailData("Favorites", "Songs you liked", it) }
        "recent" -> recentlyPlayed.map { DetailData("Recently played", "Latest first", it) }
        "most" -> mostPlayed.map { DetailData("Most played", "By play count", it) }
        "added" -> recentlyAdded.map { DetailData("Recently added", "Newest files", it) }
        else -> songs.map { DetailData("Songs", "", it) }
    }

    fun lyricsFor(songId: Long) = container.userData.lyrics.map { it[songId] }

    companion object {
        fun sortSongs(list: List<Song>, order: SortOrder): List<Song> = when (order) {
            SortOrder.NAME -> list.sortedBy { it.title.lowercase() }
            SortOrder.ARTIST -> list.sortedWith(
                compareBy<Song>({ it.artist.lowercase() }, { it.title.lowercase() })
            )
            SortOrder.ALBUM -> list.sortedWith(
                compareBy<Song>({ it.album.lowercase() }, { it.title.lowercase() })
            )
            SortOrder.DATE_ADDED -> list.sortedByDescending { it.dateAddedSec }
        }

        fun buildAlbums(list: List<Song>, order: SortOrder): List<Album> {
            val albums = list.groupBy { it.albumId to it.album }.map { (key, group) ->
                Album(
                    id = key.first,
                    title = key.second,
                    artist = group.first().artist,
                    songs = group.sortedBy { it.title.lowercase() },
                )
            }
            return when (order) {
                SortOrder.NAME, SortOrder.ALBUM -> albums.sortedBy { it.title.lowercase() }
                SortOrder.ARTIST -> albums.sortedBy { it.artist.lowercase() }
                SortOrder.DATE_ADDED -> albums.sortedByDescending { a -> a.songs.maxOf { it.dateAddedSec } }
            }
        }

        /** Simple case-insensitive match on title, artist, album and file name. */
        fun matches(song: Song, query: String): Boolean {
            val q = query.trim().lowercase()
            if (q.isEmpty()) return false
            return song.title.lowercase().contains(q) ||
                song.artist.lowercase().contains(q) ||
                song.album.lowercase().contains(q) ||
                song.displayName.lowercase().contains(q)
        }
    }
}
