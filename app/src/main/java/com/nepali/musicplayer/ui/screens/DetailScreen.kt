package com.nepali.musicplayer.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.nepali.musicplayer.LocalAppContainer
import com.nepali.musicplayer.data.Song
import com.nepali.musicplayer.ui.DetailData
import com.nepali.musicplayer.ui.MusicViewModel
import com.nepali.musicplayer.ui.components.ConfirmDialog
import com.nepali.musicplayer.ui.components.EmptyState
import com.nepali.musicplayer.ui.components.TextPromptDialog
import com.nepali.musicplayer.ui.components.songItems
import com.nepali.musicplayer.util.Format

/** One list of songs: an album, artist, folder, playlist, or one of the shortcut lists. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DetailScreen(
    vm: MusicViewModel,
    kind: String,
    key: String,
    onBack: () -> Unit,
    onMore: (Song, Long?) -> Unit,
) {
    val container = LocalAppContainer.current
    val flow = remember(kind, key) { vm.detailFlow(kind, key) }
    val detail by flow.collectAsStateWithLifecycle(initialValue = DetailData("", "", emptyList()))
    val player by vm.player.collectAsStateWithLifecycle()
    val favoriteIds by vm.favoriteIds.collectAsStateWithLifecycle()
    val cs = MaterialTheme.colorScheme

    var menuOpen by remember { mutableStateOf(false) }
    var renaming by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }
    val isPlaylist = detail.playlistId != null

    Column(Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back", tint = cs.onBackground)
            }
            Column(Modifier.weight(1f).padding(horizontal = 8.dp)) {
                Text(
                    detail.title,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = cs.onBackground,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (detail.subtitle.isNotEmpty()) {
                    Text(
                        detail.subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = cs.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            if (isPlaylist) {
                Box {
                    IconButton(onClick = { menuOpen = true }) {
                        Icon(Icons.Rounded.MoreVert, contentDescription = "Playlist options", tint = cs.onBackground)
                    }
                    DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                        DropdownMenuItem(
                            text = { Text("Rename") },
                            onClick = {
                                menuOpen = false
                                renaming = true
                            },
                        )
                        DropdownMenuItem(
                            text = { Text("Delete playlist") },
                            onClick = {
                                menuOpen = false
                                confirmDelete = true
                            },
                        )
                    }
                }
            }
        }

        Text(
            "${Format.songCount(detail.songs.size)} · ${Format.totalDuration(detail.songs.sumOf { it.durationMs })}",
            style = MaterialTheme.typography.bodyMedium,
            color = cs.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp),
        )

        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Button(
                onClick = { container.player.playSongs(detail.songs) },
                enabled = detail.songs.isNotEmpty(),
            ) {
                Icon(Icons.Rounded.PlayArrow, contentDescription = null)
                Spacer(Modifier.width(6.dp))
                Text("Play")
            }
            OutlinedButton(
                onClick = { container.player.playSongs(detail.songs, shuffle = true) },
                enabled = detail.songs.isNotEmpty(),
            ) {
                Icon(Icons.Rounded.Shuffle, contentDescription = null)
                Spacer(Modifier.width(6.dp))
                Text("Shuffle")
            }
        }

        if (detail.songs.isEmpty()) {
            EmptyState(
                title = if (isPlaylist) "This playlist is empty" else "Nothing here yet",
                message = if (isPlaylist) {
                    "Open any song's menu and choose Add to playlist."
                } else {
                    "No songs are in this list."
                },
            )
        } else {
            LazyColumn(contentPadding = PaddingValues(bottom = 12.dp)) {
                songItems(
                    songs = detail.songs,
                    player = player,
                    favoriteIds = favoriteIds,
                    onPlay = { i -> container.player.playSongs(detail.songs, i) },
                    onMore = { onMore(it, detail.playlistId) },
                )
            }
        }
    }

    if (renaming) {
        TextPromptDialog(
            title = "Rename playlist",
            initial = detail.title,
            confirmLabel = "Save",
            onConfirm = { name ->
                detail.playlistId?.let { container.userData.renamePlaylist(it, name) }
                renaming = false
            },
            onDismiss = { renaming = false },
        )
    }

    if (confirmDelete) {
        ConfirmDialog(
            title = "Delete playlist?",
            message = "The songs stay on your phone. Only this playlist is removed.",
            confirmLabel = "Delete",
            destructive = true,
            onConfirm = {
                detail.playlistId?.let { container.userData.deletePlaylist(it) }
                confirmDelete = false
                onBack()
            },
            onDismiss = { confirmDelete = false },
        )
    }
}
