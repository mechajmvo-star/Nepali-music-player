package com.nepali.musicplayer.ui.screens

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.nepali.musicplayer.LocalAppContainer
import com.nepali.musicplayer.data.Song
import com.nepali.musicplayer.ui.MusicViewModel
import com.nepali.musicplayer.ui.components.EmptyState
import com.nepali.musicplayer.ui.components.songItems

@Composable
fun SearchScreen(
    vm: MusicViewModel,
    onMore: (Song, Long?) -> Unit,
) {
    val container = LocalAppContainer.current
    var query by rememberSaveable { mutableStateOf("") }
    val songs by vm.songs.collectAsStateWithLifecycle()
    val player by vm.player.collectAsStateWithLifecycle()
    val favoriteIds by vm.favoriteIds.collectAsStateWithLifecycle()
    val cs = MaterialTheme.colorScheme

    val results = remember(query, songs) {
        if (query.isBlank()) emptyList() else songs.filter { MusicViewModel.matches(it, query) }
    }

    Column(Modifier.fillMaxSize()) {
        Text(
            "Search",
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Bold,
            color = cs.onBackground,
            modifier = Modifier.padding(start = 20.dp, top = 12.dp, bottom = 8.dp),
        )
        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            singleLine = true,
            shape = RoundedCornerShape(20.dp),
            placeholder = { Text("Songs, artists, albums…") },
            leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
            trailingIcon = {
                if (query.isNotEmpty()) {
                    IconButton(onClick = { query = "" }) {
                        Icon(Icons.Rounded.Close, contentDescription = "Clear search")
                    }
                }
            },
        )
        Spacer(Modifier.height(8.dp))

        when {
            query.isBlank() -> EmptyState(
                title = "Search your music",
                message = "Find songs by title, artist, album or file name.",
            )
            results.isEmpty() -> EmptyState(
                title = "No matches",
                message = "Nothing on this phone matches \"$query\".",
            )
            else -> {
                Text(
                    "${results.size} results",
                    style = MaterialTheme.typography.bodySmall,
                    color = cs.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp),
                )
                LazyColumn(contentPadding = androidx.compose.foundation.layout.PaddingValues(bottom = 12.dp)) {
                    songItems(
                        songs = results,
                        player = player,
                        favoriteIds = favoriteIds,
                        onPlay = { i -> container.player.playSongs(results, i) },
                        onMore = { onMore(it, null) },
                    )
                }
            }
        }
    }
}
