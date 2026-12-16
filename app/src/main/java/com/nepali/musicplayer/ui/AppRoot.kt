package com.nepali.musicplayer.ui

import android.net.Uri
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.lifecycle.viewmodel.initializer
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.nepali.musicplayer.LocalAppContainer
import com.nepali.musicplayer.data.Song
import com.nepali.musicplayer.ui.components.AddToPlaylistDialog
import com.nepali.musicplayer.ui.components.ConfirmDialog
import com.nepali.musicplayer.ui.components.MiniPlayer
import com.nepali.musicplayer.ui.components.SongActions
import com.nepali.musicplayer.ui.components.SongActionsSheet
import com.nepali.musicplayer.ui.components.TextPromptDialog
import com.nepali.musicplayer.ui.screens.DetailScreen
import com.nepali.musicplayer.ui.screens.HomeScreen
import com.nepali.musicplayer.ui.screens.LibraryScreen
import com.nepali.musicplayer.ui.screens.NowPlayingScreen
import com.nepali.musicplayer.ui.screens.PermissionScreen
import com.nepali.musicplayer.ui.screens.SearchScreen
import com.nepali.musicplayer.ui.screens.SettingsScreen
import com.nepali.musicplayer.ui.theme.appBackground
import com.nepali.musicplayer.ui.theme.glass

object Routes {
    const val HOME = "home"
    const val LIBRARY = "library"
    const val SEARCH = "search"
    const val SETTINGS = "settings"
    const val NOW_PLAYING = "now_playing"
    const val DETAIL = "detail/{kind}/{key}"

    fun detail(kind: String, key: String = "all"): String = "detail/$kind/${Uri.encode(key)}"
}

/** A song whose actions sheet is open. [playlistId] is set when opened from a playlist. */
data class SheetRequest(val song: Song, val playlistId: Long?)

@Composable
fun AppRoot(
    onRequestPermissions: () -> Unit,
    onDeleteSongs: (List<Song>) -> Unit,
    onShareSongs: (List<Song>) -> Unit,
    onPickLyrics: (Long) -> Unit,
) {
    val container = LocalAppContainer.current
    val vm: MusicViewModel = viewModel(
        factory = viewModelFactory { initializer { MusicViewModel(container) } },
    )
    val library by vm.library.collectAsStateWithLifecycle()

    if (!library.hasPermission) {
        PermissionScreen(onRequest = onRequestPermissions)
        return
    }

    val navController = rememberNavController()
    val backStack by navController.currentBackStackEntryAsState()
    val route = backStack?.destination?.route.orEmpty()
    val isNowPlaying = route == Routes.NOW_PLAYING
    val isTab = route in setOf(Routes.HOME, Routes.LIBRARY, Routes.SEARCH, Routes.SETTINGS)

    val player by vm.player.collectAsStateWithLifecycle()
    val favorites by vm.favoriteIds.collectAsStateWithLifecycle()
    val playlists by vm.playlists.collectAsStateWithLifecycle()

    var sheet by remember { mutableStateOf<SheetRequest?>(null) }
    var addToPlaylistIds by remember { mutableStateOf<List<Long>?>(null) }
    var newPlaylistIds by remember { mutableStateOf<List<Long>?>(null) }
    var deleteRequest by remember { mutableStateOf<List<Song>?>(null) }

    val openMore: (Song, Long?) -> Unit = { song, playlistId -> sheet = SheetRequest(song, playlistId) }
    val openDetail: (String, String) -> Unit = { kind, key -> navController.navigate(Routes.detail(kind, key)) }

    Box(Modifier.fillMaxSize().background(appBackground())) {
        Scaffold(
            containerColor = Color.Transparent,
            bottomBar = {
                if (!isNowPlaying) {
                    Column {
                        AnimatedVisibility(
                            visible = player.hasMedia,
                            enter = slideInVertically(animationSpec = spring(dampingRatio = 0.86f, stiffness = 380f), initialOffsetY = { it / 2 }) + fadeIn(tween(220, easing = FastOutSlowInEasing)),
                            exit = slideOutVertically(animationSpec = tween(220, easing = FastOutSlowInEasing), targetOffsetY = { it / 2 }) + fadeOut(tween(180, easing = FastOutSlowInEasing)),
                        ) {
                            MiniPlayer(
                                state = player,
                                onOpen = { navController.navigate(Routes.NOW_PLAYING) },
                                onToggle = { container.player.togglePlayPause() },
                                onNext = { container.player.next() },
                                onPrevious = { container.player.previous() },
                                modifier = Modifier.padding(bottom = 6.dp),
                            )
                        }
                        if (isTab) {
                            BottomTabs(
                                current = route,
                                onSelect = { target ->
                                    navController.navigate(target) {
                                        popUpTo(navController.graph.startDestinationId) { saveState = true }
                                        launchSingleTop = true
                                        restoreState = true
                                    }
                                },
                            )
                        }
                    }
                }
            },
        ) { innerPadding ->
            NavHost(
                navController = navController,
                startDestination = Routes.HOME,
                modifier = Modifier.padding(innerPadding),
                enterTransition = { fadeIn(tween(300, easing = FastOutSlowInEasing)) },
                exitTransition = { fadeOut(tween(220, easing = FastOutSlowInEasing)) },
            ) {
                composable(Routes.HOME) {
                    HomeScreen(vm = vm, onMore = openMore, onOpenDetail = openDetail)
                }
                composable(Routes.LIBRARY) {
                    LibraryScreen(vm = vm, onMore = openMore, onOpenDetail = openDetail)
                }
                composable(Routes.SEARCH) {
                    SearchScreen(vm = vm, onMore = openMore)
                }
                composable(Routes.SETTINGS) {
                    SettingsScreen(vm = vm)
                }
                composable(
                    route = Routes.DETAIL,
                    arguments = listOf(
                        navArgument("kind") { type = NavType.StringType },
                        navArgument("key") { type = NavType.StringType },
                    ),
                    enterTransition = {
                        slideInVertically(animationSpec = spring(dampingRatio = 0.88f, stiffness = 360f), initialOffsetY = { it / 10 }) + fadeIn(tween(320, easing = FastOutSlowInEasing))
                    },
                    exitTransition = { fadeOut(tween(220, easing = FastOutSlowInEasing)) },
                ) { entry ->
                    DetailScreen(
                        vm = vm,
                        kind = entry.arguments?.getString("kind").orEmpty(),
                        key = entry.arguments?.getString("key").orEmpty(),
                        onBack = { navController.popBackStack() },
                        onMore = openMore,
                    )
                }
                composable(
                    route = Routes.NOW_PLAYING,
                    enterTransition = { slideInVertically(animationSpec = spring(dampingRatio = 0.86f, stiffness = 340f), initialOffsetY = { it / 2 }) + fadeIn(tween(360, easing = FastOutSlowInEasing)) },
                    exitTransition = { slideOutVertically(animationSpec = tween(300, easing = FastOutSlowInEasing), targetOffsetY = { it / 2 }) + fadeOut(tween(240, easing = FastOutSlowInEasing)) },
                ) {
                    NowPlayingScreen(
                        vm = vm,
                        onBack = { navController.popBackStack() },
                        onMore = openMore,
                        onPickLyrics = onPickLyrics,
                    )
                }
            }
        }
    }

    // ---- Song actions, shared by every screen ---------------------------------------------

    sheet?.let { req ->
        val song = req.song
        SongActionsSheet(
            song = song,
            isFavorite = song.id in favorites,
            actions = SongActions(
                onPlay = { container.player.playSongs(listOf(song)) },
                onPlayNext = { container.player.playNext(song) },
                onAddToQueue = { container.player.addToQueue(listOf(song)) },
                onToggleFavorite = { container.userData.toggleFavorite(song.id) },
                onAddToPlaylist = { addToPlaylistIds = listOf(song.id) },
                onAttachLyrics = { onPickLyrics(song.id) },
                onShare = { onShareSongs(listOf(song)) },
                onDelete = { deleteRequest = listOf(song) },
                onRemoveFromPlaylist = req.playlistId?.let { pid ->
                    { container.userData.removeSongFromPlaylist(pid, song.id) }
                },
            ),
            onDismiss = { sheet = null },
        )
    }

    addToPlaylistIds?.let { ids ->
        AddToPlaylistDialog(
            playlists = playlists,
            onPick = { p ->
                container.userData.addSongsToPlaylist(p.id, ids)
                addToPlaylistIds = null
            },
            onNew = {
                newPlaylistIds = ids
                addToPlaylistIds = null
            },
            onDismiss = { addToPlaylistIds = null },
        )
    }

    newPlaylistIds?.let { ids ->
        TextPromptDialog(
            title = "New playlist",
            confirmLabel = "Create",
            onConfirm = { name ->
                container.userData.createPlaylist(name, ids)
                newPlaylistIds = null
            },
            onDismiss = { newPlaylistIds = null },
        )
    }

    deleteRequest?.let { songs ->
        ConfirmDialog(
            title = if (songs.size == 1) "Delete this song?" else "Delete ${songs.size} songs?",
            message = "The file is permanently removed from this phone. Android will ask you to confirm.",
            confirmLabel = "Delete",
            destructive = true,
            onConfirm = {
                onDeleteSongs(songs)
                deleteRequest = null
            },
            onDismiss = { deleteRequest = null },
        )
    }
}

@Composable
private fun BottomTabs(current: String, onSelect: (String) -> Unit) {
    val tabs = listOf(
        Triple(Routes.HOME, "Home", Icons.Rounded.Home),
        Triple(Routes.LIBRARY, "Library", Icons.Rounded.LibraryMusic),
        Triple(Routes.SEARCH, "Search", Icons.Rounded.Search),
        Triple(Routes.SETTINGS, "Settings", Icons.Rounded.Settings),
    )
    Box(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 8.dp)
            .glass(RoundedCornerShape(28.dp)),
    ) {
        NavigationBar(containerColor = Color.Transparent, tonalElevation = 0.dp) {
            tabs.forEach { (route, label, icon) ->
                NavigationBarItem(
                    selected = current == route,
                    onClick = { onSelect(route) },
                    icon = { Icon(icon, contentDescription = label) },
                    label = { Text(label) },
                )
            }
        }
    }
}
