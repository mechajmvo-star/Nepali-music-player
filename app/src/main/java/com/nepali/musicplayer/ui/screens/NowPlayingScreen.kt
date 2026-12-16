package com.nepali.musicplayer.ui.screens

import android.net.Uri
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.RepeatOne
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Subject
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.Player
import com.nepali.musicplayer.LocalAppContainer
import com.nepali.musicplayer.data.LyricsEntity
import com.nepali.musicplayer.data.Song
import com.nepali.musicplayer.media.ArtworkColors
import com.nepali.musicplayer.media.ArtworkScheme
import com.nepali.musicplayer.playback.PlayerConnection
import com.nepali.musicplayer.ui.MusicViewModel
import com.nepali.musicplayer.ui.components.ArtworkImage
import com.nepali.musicplayer.ui.components.MutedText
import com.nepali.musicplayer.ui.components.VisualizerBars
import com.nepali.musicplayer.ui.theme.isDarkTheme
import com.nepali.musicplayer.util.Format
import com.nepali.musicplayer.util.LrcParser
import com.nepali.musicplayer.util.LyricLine
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

private val SPEEDS = listOf(0.75f, 1f, 1.25f, 1.5f, 2f)

private fun nextSpeed(current: Float): Float {
    val i = SPEEDS.indexOf(current)
    return SPEEDS.getOrElse(i + 1) { SPEEDS.first() }
}

private fun speedLabel(s: Float): String =
    if (s % 1f == 0f) "${s.toInt()}x" else "${s}x"

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NowPlayingScreen(
    vm: MusicViewModel,
    onBack: () -> Unit,
    onMore: (Song, Long?) -> Unit,
    onPickLyrics: (Long) -> Unit,
) {
    val container = LocalAppContainer.current
    val player by vm.player.collectAsStateWithLifecycle()
    val songs by vm.songs.collectAsStateWithLifecycle()
    val favoriteIds by vm.favoriteIds.collectAsStateWithLifecycle()
    val sleep by vm.sleep.collectAsStateWithLifecycle()
    val spectrum by vm.spectrum.collectAsStateWithLifecycle()
    val visualizerOk by vm.visualizerSupported.collectAsStateWithLifecycle()
    val lyricsMap by vm.lyrics.collectAsStateWithLifecycle()
    val cs = MaterialTheme.colorScheme
    val dark = isDarkTheme()

    var showLyrics by rememberSaveable { mutableStateOf(false) }
    var showQueue by remember { mutableStateOf(false) }
    var showSleep by remember { mutableStateOf(false) }

    val songId = player.songId
    val currentSong = songs.firstOrNull { it.id == songId }
    val isFavorite = songId != null && songId in favoriteIds
    val lyricEntity = songId?.let { lyricsMap[it] }

    // The visualizer only captures while this screen is open and music is playing (saves battery).
    LaunchedEffect(player.isPlaying) { container.audioEffects.setVisualizerActive(player.isPlaying) }
    DisposableEffect(Unit) { onDispose { container.audioEffects.setVisualizerActive(false) } }

    // Colours taken from the current cover art.
    val scheme by produceState<ArtworkScheme?>(initialValue = null, songId) {
        value = songId?.let { ArtworkColors.schemeFrom(container.artwork.load(it, 256)) }
    }
    val fallbackTop = lerp(cs.background, cs.primary, if (dark) 0.35f else 0.2f)
    val topTarget = scheme?.top?.let { if (dark) it else lerp(it, Color.White, 0.5f) } ?: fallbackTop
    val bottomTarget = scheme?.bottom?.let { if (dark) it else lerp(it, Color.White, 0.5f) } ?: cs.background
    val accentTarget = scheme?.accent ?: cs.primary
    val top by animateColorAsState(topTarget, tween(900, easing = FastOutSlowInEasing), label = "top")
    val bottom by animateColorAsState(bottomTarget, tween(900, easing = FastOutSlowInEasing), label = "bottom")
    val accent by animateColorAsState(accentTarget, tween(900, easing = FastOutSlowInEasing), label = "accent")

    Box(
        Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(top, bottom))),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 20.dp, vertical = 6.dp),
        ) {
            // ---- Top bar ----
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) {
                    Icon(Icons.Rounded.KeyboardArrowDown, contentDescription = "Close", tint = cs.onBackground)
                }
                Column(
                    modifier = Modifier.weight(1f),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        "PLAYING",
                        style = MaterialTheme.typography.labelSmall,
                        letterSpacing = 2.sp,
                        color = cs.onSurfaceVariant,
                    )
                    Text(
                        player.album.ifEmpty { "Your music" },
                        style = MaterialTheme.typography.titleSmall,
                        color = cs.onBackground,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                IconButton(onClick = { showLyrics = !showLyrics }) {
                    Icon(
                        Icons.Rounded.Subject,
                        contentDescription = "Lyrics",
                        tint = if (showLyrics) accent else cs.onBackground,
                    )
                }
                IconButton(
                    onClick = { currentSong?.let { onMore(it, null) } },
                    enabled = currentSong != null,
                ) {
                    Icon(Icons.Rounded.MoreVert, contentDescription = "More", tint = cs.onBackground)
                }
            }

            // ---- Cover or lyrics ----
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentAlignment = Alignment.Center,
            ) {
                if (showLyrics) {
                    LyricsPanel(
                        songId = songId,
                        positionMs = player.positionMs,
                        entity = lyricEntity,
                        accent = accent,
                        onAttach = { songId?.let(onPickLyrics) },
                        onRemove = { songId?.let { container.userData.removeLyrics(it) } },
                    )
                } else {
                    CoverStage(
                        songId = songId,
                        isPlaying = player.isPlaying,
                        accent = accent,
                        onNext = { container.player.next() },
                        onPrevious = { container.player.previous() },
                    )
                }
            }

            // ---- Title ----
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    player.title.ifEmpty { "Nothing playing" },
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    color = cs.onBackground,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center,
                )
                Text(
                    player.artist.ifEmpty { "Choose a song to start" },
                    style = MaterialTheme.typography.titleMedium,
                    color = cs.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center,
                )
            }

            // ---- Real-time visualizer ----
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp)
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                contentAlignment = Alignment.Center,
            ) {
                if (visualizerOk) {
                    VisualizerBars(spectrum = spectrum, color = accent, modifier = Modifier.fillMaxSize())
                } else {
                    MutedText("Visualizer not supported on this device")
                }
            }

            // ---- Seek bar ----
            var dragging by remember { mutableStateOf(false) }
            var dragFraction by remember { mutableFloatStateOf(0f) }
            val duration = player.durationMs
            val positionFraction =
                if (duration > 0) (player.positionMs.toFloat() / duration).coerceIn(0f, 1f) else 0f
            Slider(
                value = if (dragging) dragFraction else positionFraction,
                onValueChange = {
                    dragging = true
                    dragFraction = it
                },
                onValueChangeFinished = {
                    if (duration > 0) container.player.seekTo((dragFraction * duration).toLong())
                    dragging = false
                },
                enabled = duration > 0,
                colors = SliderDefaults.colors(
                    thumbColor = accent,
                    activeTrackColor = accent,
                    inactiveTrackColor = cs.onBackground.copy(alpha = 0.2f),
                ),
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                MutedText(
                    Format.time(if (dragging) (dragFraction * duration).toLong() else player.positionMs),
                )
                MutedText(Format.time(duration))
            }

            // ---- Transport ----
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 6.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = { container.player.toggleShuffle() }) {
                    Icon(
                        Icons.Rounded.Shuffle,
                        contentDescription = "Shuffle",
                        tint = if (player.shuffle) accent else cs.onBackground.copy(alpha = 0.6f),
                    )
                }
                IconButton(onClick = { container.player.previous() }, enabled = player.hasPrevious || player.hasMedia) {
                    Icon(Icons.Rounded.SkipPrevious, contentDescription = "Previous", tint = cs.onBackground, modifier = Modifier.size(38.dp))
                }
                Box(
                    modifier = Modifier
                        .size(78.dp)
                        .shadow(22.dp, CircleShape, ambientColor = accent, spotColor = accent)
                        .clip(CircleShape)
                        .background(Brush.linearGradient(listOf(accent, accent.copy(alpha = 0.7f))))
                        .clickable { container.player.togglePlayPause() },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = if (player.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        contentDescription = if (player.isPlaying) "Pause" else "Play",
                        tint = Color.White,
                        modifier = Modifier.size(40.dp),
                    )
                }
                IconButton(onClick = { container.player.next() }, enabled = player.hasNext) {
                    Icon(Icons.Rounded.SkipNext, contentDescription = "Next", tint = cs.onBackground, modifier = Modifier.size(38.dp))
                }
                IconButton(onClick = { container.player.cycleRepeat() }) {
                    when (player.repeatMode) {
                        Player.REPEAT_MODE_ONE -> Icon(Icons.Rounded.RepeatOne, contentDescription = "Repeat one", tint = accent)
                        Player.REPEAT_MODE_ALL -> Icon(Icons.Rounded.Repeat, contentDescription = "Repeat all", tint = accent)
                        else -> Icon(Icons.Rounded.Repeat, contentDescription = "Repeat off", tint = cs.onBackground.copy(alpha = 0.6f))
                    }
                }
            }

            // ---- Secondary row ----
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = { showQueue = true }) {
                    Icon(Icons.Rounded.QueueMusic, contentDescription = "Queue", tint = cs.onBackground)
                }
                TextButton(onClick = { container.player.setSpeed(nextSpeed(player.speed)) }) {
                    Text(speedLabel(player.speed), style = MaterialTheme.typography.titleSmall, color = accent)
                }
                IconButton(
                    onClick = { songId?.let { container.userData.toggleFavorite(it) } },
                    enabled = songId != null,
                ) {
                    Icon(
                        imageVector = if (isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                        contentDescription = "Favorite",
                        tint = if (isFavorite) accent else cs.onBackground,
                    )
                }
                IconButton(onClick = { showSleep = true }) {
                    Icon(
                        Icons.Rounded.Timer,
                        contentDescription = "Sleep timer",
                        tint = if (sleep.active) accent else cs.onBackground,
                    )
                }
            }

            // ---- Sleep countdown ----
            val nowMs by produceState(System.currentTimeMillis(), sleep.endsAtMs) {
                if (sleep.endsAtMs != null) {
                    while (true) {
                        value = System.currentTimeMillis()
                        delay(1000L)
                    }
                }
            }
            if (sleep.active) {
                val label = if (sleep.endOfTrack) {
                    "Sleeps after this song"
                } else {
                    "Sleeps in ${Format.time((sleep.endsAtMs ?: 0L) - nowMs)}"
                }
                Text(
                    label,
                    style = MaterialTheme.typography.labelLarge,
                    color = accent,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            Spacer(Modifier.height(8.dp))
        }
    }

    if (showQueue) {
        QueueSheet(player = player, onDismiss = { showQueue = false })
    }

    if (showSleep) {
        AlertDialog(
            onDismissRequest = { showSleep = false },
            title = { Text("Sleep timer") },
            text = {
                Column {
                    listOf(5, 10, 15, 30, 45, 60).forEach { minutes ->
                        TextButton(
                            onClick = {
                                container.sleepTimer.startMinutes(minutes)
                                showSleep = false
                            },
                            modifier = Modifier.fillMaxWidth(),
                        ) { Text("$minutes minutes") }
                    }
                    TextButton(
                        onClick = {
                            container.sleepTimer.startAtEndOfTrack()
                            showSleep = false
                        },
                        modifier = Modifier.fillMaxWidth(),
                    ) { Text("When this song ends") }
                    if (sleep.active) {
                        TextButton(
                            onClick = {
                                container.sleepTimer.cancel()
                                showSleep = false
                            },
                            modifier = Modifier.fillMaxWidth(),
                        ) { Text("Turn off timer", color = cs.error) }
                    }
                }
            },
            confirmButton = {},
            dismissButton = { TextButton(onClick = { showSleep = false }) { Text("Close") } },
        )
    }
}

/** Spinning vinyl behind the cover. The cover flips in 3D on each new song and can be swiped to skip. */
@Composable
private fun CoverStage(
    songId: Long?,
    isPlaying: Boolean,
    accent: Color,
    onNext: () -> Unit,
    onPrevious: () -> Unit,
) {
    BoxWithConstraints(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        val side = minOf(maxWidth, maxHeight) * 0.74f

        val spin = remember { Animatable(0f) }
        LaunchedEffect(isPlaying) {
            if (isPlaying) {
                while (true) {
                    spin.animateTo(spin.value + 360f, tween(durationMillis = 18_000, easing = LinearEasing))
                }
            }
        }

        Canvas(
            Modifier
                .size(side)
                .offset(x = side * 0.26f)
                .graphicsLayer { rotationZ = spin.value },
        ) {
            val r = this.size.minDimension / 2f
            drawCircle(color = Color(0xFF0C0B14), radius = r)
            listOf(0.94f, 0.86f, 0.78f, 0.70f).forEach { f ->
                drawCircle(color = Color.White.copy(alpha = 0.06f), radius = r * f, style = Stroke(width = 1.5f))
            }
            drawCircle(color = accent, radius = r * 0.36f)
            drawCircle(color = Color(0xFF07060F), radius = r * 0.05f)
        }

        val drag = remember { mutableFloatStateOf(0f) }
        val flip = remember { Animatable(0f) }
        LaunchedEffect(songId) {
            if (songId != null) {
                flip.snapTo(-40f)
                flip.animateTo(0f, spring(dampingRatio = 0.82f, stiffness = 240f))
            }
        }

        Box(
            Modifier
                .size(side)
                .graphicsLayer {
                    rotationY = flip.value + drag.floatValue * 0.12f
                    cameraDistance = 16f * density
                }
                .shadow(28.dp, RoundedCornerShape(26.dp), ambientColor = accent, spotColor = accent)
                .pointerInput(Unit) {
                    detectHorizontalDragGestures(
                        onDragStart = { drag.floatValue = 0f },
                        onHorizontalDrag = { _, dx -> drag.floatValue += dx },
                        onDragEnd = {
                            when {
                                drag.floatValue > 160f -> onPrevious()
                                drag.floatValue < -160f -> onNext()
                            }
                            drag.floatValue = 0f
                        },
                        onDragCancel = { drag.floatValue = 0f },
                    )
                },
        ) {
            ArtworkImage(
                songId = songId,
                modifier = Modifier.fillMaxSize(),
                shape = RoundedCornerShape(26.dp),
            )
        }
    }
}

/** Synced lyrics from a user-attached .lrc file, or plain text when the file has no timestamps. */
@Composable
private fun LyricsPanel(
    songId: Long?,
    positionMs: Long,
    entity: LyricsEntity?,
    accent: Color,
    onAttach: () -> Unit,
    onRemove: () -> Unit,
) {
    val context = LocalContext.current
    val cs = MaterialTheme.colorScheme

    val loaded by produceState<List<LyricLine>?>(initialValue = null, entity?.uri) {
        value = if (entity == null) {
            emptyList()
        } else {
            withContext(Dispatchers.IO) {
                runCatching {
                    context.contentResolver.openInputStream(Uri.parse(entity.uri))
                        ?.bufferedReader()
                        ?.use { LrcParser.parse(it.readText()) }
                }.getOrNull() ?: emptyList()
            }
        }
    }

    Column(
        modifier = Modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        if (entity != null) {
            TextButton(onClick = onRemove) { Text("Remove lyrics (${entity.fileName})") }
        }
        Box(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
            val lines = loaded
            when {
                entity == null -> Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    MutedText("No lyrics attached to this song.")
                    Spacer(Modifier.height(10.dp))
                    TextButton(onClick = onAttach, enabled = songId != null) {
                        Text("Attach a .lrc or .txt file")
                    }
                }
                lines == null -> CircularProgressIndicator(color = accent)
                lines.isEmpty() -> MutedText("This lyrics file is empty or could not be read.")
                else -> {
                    val active = LrcParser.activeIndex(lines, positionMs)
                    val listState = rememberLazyListState()
                    LaunchedEffect(active) {
                        if (active >= 0) listState.animateScrollToItem(maxOf(0, active - 2))
                    }
                    LazyColumn(
                        state = listState,
                        modifier = Modifier.fillMaxSize(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        contentPadding = PaddingValues(vertical = 48.dp),
                    ) {
                        itemsIndexed(lines) { i, line ->
                            val isActive = i == active
                            val dim = active >= 0 && !isActive
                            Text(
                                text = line.text.ifEmpty { " " },
                                style = if (isActive) MaterialTheme.typography.titleLarge else MaterialTheme.typography.titleMedium,
                                fontWeight = if (isActive) FontWeight.Bold else FontWeight.Normal,
                                color = if (isActive) accent else cs.onBackground.copy(alpha = if (dim) 0.5f else 1f),
                                textAlign = TextAlign.Center,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 8.dp, horizontal = 12.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun QueueSheet(player: PlayerConnection.PlayerState, onDismiss: () -> Unit) {
    val container = LocalAppContainer.current
    val cs = MaterialTheme.colorScheme

    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = cs.surface) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column {
                Text("Up next", style = MaterialTheme.typography.titleLarge, color = cs.onSurface)
                MutedText(Format.songCount(player.queue.size) + " in queue")
            }
            TextButton(onClick = {
                container.player.clearQueue()
                onDismiss()
            }) { Text("Clear", color = cs.error) }
        }

        LazyColumn(
            modifier = Modifier.heightIn(max = 520.dp),
            contentPadding = PaddingValues(bottom = 28.dp),
        ) {
            itemsIndexed(player.queue, key = { i, e -> "$i-${e.songId}" }) { index, entry ->
                val isCurrent = index == player.currentIndex
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { container.player.jumpTo(index) }
                        .padding(horizontal = 12.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        "${index + 1}",
                        style = MaterialTheme.typography.bodySmall,
                        color = cs.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.width(32.dp),
                    )
                    Column(Modifier.weight(1f).padding(horizontal = 8.dp)) {
                        Text(
                            entry.title.ifEmpty { "Unknown title" },
                            style = MaterialTheme.typography.bodyLarge,
                            color = if (isCurrent) cs.primary else cs.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            entry.artist,
                            style = MaterialTheme.typography.bodySmall,
                            color = cs.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    IconButton(
                        onClick = { container.player.moveInQueue(index, index - 1) },
                        enabled = index > 0,
                    ) { Icon(Icons.Rounded.KeyboardArrowUp, contentDescription = "Move up") }
                    IconButton(
                        onClick = { container.player.moveInQueue(index, index + 1) },
                        enabled = index < player.queue.lastIndex,
                    ) { Icon(Icons.Rounded.KeyboardArrowDown, contentDescription = "Move down") }
                    IconButton(onClick = { container.player.removeFromQueue(index) }) {
                        Icon(Icons.Rounded.Close, contentDescription = "Remove from queue")
                    }
                }
            }
        }
    }
}
