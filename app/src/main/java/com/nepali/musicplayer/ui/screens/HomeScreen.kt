package com.nepali.musicplayer.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.LibraryAdd
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.TrendingUp
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.nepali.musicplayer.LocalAppContainer
import com.nepali.musicplayer.data.Song
import com.nepali.musicplayer.ui.MusicViewModel
import com.nepali.musicplayer.ui.components.ArtworkImage
import com.nepali.musicplayer.ui.components.EmptyState
import com.nepali.musicplayer.ui.components.SectionTitle
import com.nepali.musicplayer.ui.components.songItems
import com.nepali.musicplayer.ui.theme.glass
import com.nepali.musicplayer.util.Format

@Composable
fun HomeScreen(
    vm: MusicViewModel,
    onMore: (Song, Long?) -> Unit,
    onOpenDetail: (String, String) -> Unit,
) {
    val container = LocalAppContainer.current
    val songs by vm.songs.collectAsStateWithLifecycle()
    val albums by vm.albums.collectAsStateWithLifecycle()
    val favorites by vm.favorites.collectAsStateWithLifecycle()
    val recent by vm.recentlyPlayed.collectAsStateWithLifecycle()
    val most by vm.mostPlayed.collectAsStateWithLifecycle()
    val added by vm.recentlyAdded.collectAsStateWithLifecycle()
    val player by vm.player.collectAsStateWithLifecycle()
    val favoriteIds by vm.favoriteIds.collectAsStateWithLifecycle()
    val cs = MaterialTheme.colorScheme

    if (songs.isEmpty()) {
        EmptyState(
            title = "No music found on this phone",
            message = "Download or copy songs to this phone. They appear here automatically.",
            modifier = Modifier.fillMaxSize(),
        )
        return
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 12.dp),
    ) {
        item {
            Column(Modifier.padding(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 4.dp)) {
                Text(
                    "Your music",
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold,
                    color = cs.onBackground,
                )
                Text(
                    "${Format.songCount(songs.size)} · ${albums.size} albums",
                    style = MaterialTheme.typography.bodyMedium,
                    color = cs.onSurfaceVariant,
                )
            }
        }

        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp)
                    .glass(RoundedCornerShape(24.dp))
                    .clickable { container.player.playSongs(songs, shuffle = true) }
                    .padding(18.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Rounded.Shuffle, contentDescription = null, tint = cs.primary, modifier = Modifier.size(28.dp))
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f)) {
                    Text("Shuffle all", style = MaterialTheme.typography.titleMedium, color = cs.onBackground)
                    Text(
                        "Play every song on this phone in random order",
                        style = MaterialTheme.typography.bodySmall,
                        color = cs.onSurfaceVariant,
                    )
                }
            }
        }

        item {
            Column(Modifier.padding(horizontal = 16.dp)) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    ShortcutTile(
                        icon = Icons.Rounded.Favorite,
                        label = "Favorites",
                        count = favorites.size,
                        modifier = Modifier.weight(1f),
                    ) { onOpenDetail("favorites", "all") }
                    ShortcutTile(
                        icon = Icons.Rounded.History,
                        label = "Recently played",
                        count = recent.size,
                        modifier = Modifier.weight(1f),
                    ) { onOpenDetail("recent", "all") }
                }
                Spacer(Modifier.height(12.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    ShortcutTile(
                        icon = Icons.Rounded.TrendingUp,
                        label = "Most played",
                        count = most.size,
                        modifier = Modifier.weight(1f),
                    ) { onOpenDetail("most", "all") }
                    ShortcutTile(
                        icon = Icons.Rounded.LibraryAdd,
                        label = "Recently added",
                        count = added.size,
                        modifier = Modifier.weight(1f),
                    ) { onOpenDetail("added", "all") }
                }
            }
        }

        item { SectionTitle("Recently added") }
        item {
            LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                items(
    items = added.take(20),
    key = { song -> "${song.id}_${song.path}" }
) { song ->
                    Column(
                        modifier = Modifier
                            .width(136.dp)
                            .clickable { container.player.playSongs(added, added.indexOf(song)) },
                    ) {
                        ArtworkImage(songId = song.id, modifier = Modifier.size(136.dp))
                        Spacer(Modifier.height(8.dp))
                        Text(
                            song.title,
                            style = MaterialTheme.typography.bodyMedium,
                            color = cs.onBackground,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            song.artist,
                            style = MaterialTheme.typography.bodySmall,
                            color = cs.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }

        if (recent.isNotEmpty()) {
            item { SectionTitle("Recently played") }
            songItems(
                songs = recent.take(5),
                player = player,
                favoriteIds = favoriteIds,
                onPlay = { i -> container.player.playSongs(recent, i) },
                onMore = { onMore(it, null) },
            )
        }

        if (most.isNotEmpty()) {
            item { SectionTitle("Most played") }
            songItems(
                songs = most.take(5),
                player = player,
                favoriteIds = favoriteIds,
                onPlay = { i -> container.player.playSongs(most, i) },
                onMore = { onMore(it, null) },
            )
        }
    }
}

@Composable
private fun ShortcutTile(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    count: Int,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    Column(
        modifier = modifier
            .glass(RoundedCornerShape(22.dp))
            .clickable(onClick = onClick)
            .padding(16.dp),
    ) {
        Icon(icon, contentDescription = null, tint = cs.primary, modifier = Modifier.size(26.dp))
        Spacer(Modifier.height(18.dp))
        Text(label, style = MaterialTheme.typography.titleSmall, color = cs.onBackground, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(
            if (count == 1) "1 song" else "$count songs",
            style = MaterialTheme.typography.bodySmall,
            color = cs.onSurfaceVariant,
        )
    }
}
