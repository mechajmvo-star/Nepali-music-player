package com.nepali.musicplayer.ui.components

import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import com.nepali.musicplayer.data.Song
import com.nepali.musicplayer.playback.PlayerConnection

/** Adds one [SongRow] per song. [onPlay] receives the song's index in [songs]. */
fun LazyListScope.songItems(
    songs: List<Song>,
    player: PlayerConnection.PlayerState,
    favoriteIds: Set<Long>,
    onPlay: (Int) -> Unit,
    onMore: (Song) -> Unit,
) {
    items(songs, key = { it.id }) { song ->
        SongRow(
            song = song,
            isCurrent = song.id == player.songId,
            isPlaying = player.isPlaying,
            isFavorite = song.id in favoriteIds,
            onClick = { onPlay(songs.indexOf(song)) },
            onMore = { onMore(song) },
        )
    }
}
