package com.nepali.musicplayer.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.nepali.musicplayer.LocalAppContainer
import com.nepali.musicplayer.data.Song
import com.nepali.musicplayer.data.SortOrder
import com.nepali.musicplayer.ui.MusicViewModel
import com.nepali.musicplayer.ui.PlaylistUi
import com.nepali.musicplayer.ui.components.ArtworkImage
import com.nepali.musicplayer.ui.components.EmptyState
import com.nepali.musicplayer.ui.components.TextPromptDialog
import com.nepali.musicplayer.ui.components.songItems
import com.nepali.musicplayer.ui.theme.glass
import com.nepali.musicplayer.util.Format

private val TAB_TITLES = listOf("Songs", "Albums", "Artists", "Folders", "Playlists")

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LibraryScreen(
    vm: MusicViewModel,
    onMore: (Song, Long?) -> Unit,
    onOpenDetail: (String, String) -> Unit,
) {
    val container = LocalAppContainer.current
    var tab by rememberSaveable { mutableStateOf(0) }
    val sort by vm.sort.collectAsStateWithLifecycle()
    val cs = MaterialTheme.colorScheme

    Column(Modifier.fillMaxSize()) {
        Text(
            "Library",
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Bold,
            color = cs.onBackground,
            modifier = Modifier.padding(start = 20.dp, top = 12.dp, bottom = 4.dp),
        )
        ScrollableTabRow(
            selectedTabIndex = tab,
            edgePadding = 16.dp,
            containerColor = Color.Transparent,
            contentColor = cs.primary,
            divider = {},
        ) {
            TAB_TITLES.forEachIndexed { i, title ->
                Tab(
                    selected = tab == i,
                    onClick = { tab = i },
                    text = { Text(title) },
                )
            }
        }

        if (tab != 4) SortChips(current = sort, onPick = { container.prefs.setSort(it) })

        when (tab) {
            0 -> SongsTab(vm, onMore)
            1 -> AlbumsTab(vm, onOpenDetail)
            2 -> ArtistsTab(vm, onOpenDetail)
            3 -> FoldersTab(vm, onOpenDetail)
            else -> PlaylistsTab(vm, onOpenDetail)
        }
    }
}

@Composable
private fun SortChips(current: SortOrder, onPick: (SortOrder) -> Unit) {
    LazyRow(
        contentPadding = PaddingValues(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.padding(vertical = 8.dp),
    ) {
        items(SortOrder.entries, key = { it.name }) { order ->
            FilterChip(
                selected = order == current,
                onClick = { onPick(order) },
                label = { Text("Sort: ${order.label}") },
            )
        }
    }
}

@Composable
private fun SongsTab(vm: MusicViewModel, onMore: (Song, Long?) -> Unit) {
    val container = LocalAppContainer.current
    val songs by vm.songs.collectAsStateWithLifecycle()
    val player by vm.player.collectAsStateWithLifecycle()
    val favoriteIds by vm.favoriteIds.collectAsStateWithLifecycle()

    if (songs.isEmpty()) {
        EmptyState("No songs yet", "Songs on this phone show up here automatically.")
        return
    }
    LazyColumn(contentPadding = PaddingValues(bottom = 12.dp)) {
        item {
            Row(Modifier.padding(horizontal = 12.dp, vertical = 4.dp)) {
                TextButton(onClick = { container.player.playSongs(songs) }) {
                    Icon(Icons.Rounded.PlayArrow, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text("Play all")
                }
                TextButton(onClick = { container.player.playSongs(songs, shuffle = true) }) {
                    Icon(Icons.Rounded.Shuffle, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text("Shuffle")
                }
            }
        }
        songItems(
            songs = songs,
            player = player,
            favoriteIds = favoriteIds,
            onPlay = { i -> container.player.playSongs(songs, i) },
            onMore = { onMore(it, null) },
        )
    }
}

@Composable
private fun AlbumsTab(vm: MusicViewModel, onOpenDetail: (String, String) -> Unit) {
    val albums by vm.albums.collectAsStateWithLifecycle()
    val cs = MaterialTheme.colorScheme
    if (albums.isEmpty()) {
        EmptyState("No albums yet", "Albums appear once songs with album tags are found.")
        return
    }
    LazyVerticalGrid(
        columns = GridCells.Fixed(2),
        contentPadding = PaddingValues(12.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        items(albums, key = { "${it.id}|${it.title}" }) { album ->
            Column(Modifier.clickable { onOpenDetail("album", album.id.toString()) }) {
                ArtworkImage(
                    songId = album.songs.first().id,
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(1f),
                )
                Spacer(Modifier.height(8.dp))
                Text(album.title, style = MaterialTheme.typography.titleSmall, color = cs.onBackground, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(
                    "${album.artist} · ${Format.songCount(album.songs.size)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = cs.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun ArtistsTab(vm: MusicViewModel, onOpenDetail: (String, String) -> Unit) {
    val artists by vm.artists.collectAsStateWithLifecycle()
    val cs = MaterialTheme.colorScheme
    if (artists.isEmpty()) {
        EmptyState("No artists yet", "Artists appear once songs with artist tags are found.")
        return
    }
    LazyColumn(contentPadding = PaddingValues(bottom = 12.dp)) {
        items(artists, key = { it.name }) { artist ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onOpenDetail("artist", artist.name) }
                    .padding(horizontal = 20.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .glass(CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        artist.name.firstOrNull()?.uppercase() ?: "?",
                        style = MaterialTheme.typography.titleMedium,
                        color = cs.primary,
                    )
                }
                Column(Modifier.padding(start = 14.dp).weight(1f)) {
                    Text(artist.name, style = MaterialTheme.typography.bodyLarge, color = cs.onBackground, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(Format.songCount(artist.songs.size), style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
                }
            }
        }
    }
}

@Composable
private fun FoldersTab(vm: MusicViewModel, onOpenDetail: (String, String) -> Unit) {
    val folders by vm.folders.collectAsStateWithLifecycle()
    val cs = MaterialTheme.colorScheme
    if (folders.isEmpty()) {
        EmptyState("No folders with music", "Folders that contain songs are listed here.")
        return
    }
    LazyColumn(contentPadding = PaddingValues(bottom = 12.dp)) {
        items(folders, key = { it.path }) { folder ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onOpenDetail("folder", folder.path) }
                    .padding(horizontal = 20.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Rounded.Folder, contentDescription = null, tint = cs.primary, modifier = Modifier.size(34.dp))
                Column(Modifier.padding(start = 14.dp).weight(1f)) {
                    Text(folder.name, style = MaterialTheme.typography.bodyLarge, color = cs.onBackground, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(
                        folder.path,
                        style = MaterialTheme.typography.bodySmall,
                        color = cs.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Text(Format.songCount(folder.songs.size), style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun PlaylistsTab(vm: MusicViewModel, onOpenDetail: (String, String) -> Unit) {
    val container = LocalAppContainer.current
    val playlists by vm.playlists.collectAsStateWithLifecycle()
    var creating by remember { mutableStateOf(false) }
    val cs = MaterialTheme.colorScheme

    LazyColumn(contentPadding = PaddingValues(bottom = 12.dp)) {
        item {
            Row(Modifier.padding(horizontal = 12.dp, vertical = 4.dp)) {
                TextButton(onClick = { creating = true }) {
                    Icon(Icons.Rounded.Add, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text("New playlist")
                }
            }
        }
        if (playlists.isEmpty()) {
            item {
                EmptyState("No playlists yet", "Create one, then add songs from any song's menu.")
            }
        }
        items(playlists, key = { it.id }) { p: PlaylistUi ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onOpenDetail("playlist", p.id.toString()) }
                    .padding(horizontal = 20.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(52.dp)
                        .glass(RoundedCornerShape(14.dp)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Rounded.PlayArrow, contentDescription = null, tint = cs.primary)
                }
                Column(Modifier.padding(start = 14.dp).weight(1f)) {
                    Text(p.name, style = MaterialTheme.typography.bodyLarge, color = cs.onBackground, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(Format.songCount(p.songs.size), style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
                }
            }
        }
    }

    if (creating) {
        TextPromptDialog(
            title = "New playlist",
            confirmLabel = "Create",
            onConfirm = { name ->
                container.userData.createPlaylist(name)
                creating = false
            },
            onDismiss = { creating = false },
        )
    }
}
