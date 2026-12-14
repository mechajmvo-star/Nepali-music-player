package com.nepali.musicplayer.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.item
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.nepali.musicplayer.LocalAppContainer
import com.nepali.musicplayer.data.Accent
import com.nepali.musicplayer.data.SortOrder
import com.nepali.musicplayer.data.ThemeMode
import com.nepali.musicplayer.ui.MusicViewModel
import com.nepali.musicplayer.ui.components.MutedText
import com.nepali.musicplayer.ui.theme.glass
import com.nepali.musicplayer.util.Format
import kotlin.math.roundToInt

@Composable
fun SettingsScreen(vm: MusicViewModel) {
    val container = LocalAppContainer.current
    val theme by vm.themeFlow.collectAsStateWithLifecycle()
    val accent by vm.accentFlow.collectAsStateWithLifecycle()
    val sort by vm.sort.collectAsStateWithLifecycle()
    val songs by vm.songs.collectAsStateWithLifecycle()
    val sleep by vm.sleep.collectAsStateWithLifecycle()
    val eqBands by vm.eqBands.collectAsStateWithLifecycle()
    val eqSupported by vm.eqSupported.collectAsStateWithLifecycle()
    val eqEnabled by vm.eqEnabled.collectAsStateWithLifecycle()
    val bassSupported by vm.bassSupported.collectAsStateWithLifecycle()
    val bassEnabled by vm.bassEnabled.collectAsStateWithLifecycle()
    val bassStrength by vm.bassStrength.collectAsStateWithLifecycle()
    val visualizerOk by vm.visualizerSupported.collectAsStateWithLifecycle()
    val cs = MaterialTheme.colorScheme

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 16.dp),
    ) {
        item {
            Text(
                "Settings",
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
                color = cs.onBackground,
                modifier = Modifier.padding(start = 20.dp, top = 12.dp, bottom = 4.dp),
            )
        }

        item {
            SettingsCard("Appearance") {
                Text("Theme", style = MaterialTheme.typography.bodyMedium, color = cs.onSurfaceVariant)
                ChoiceRow(
                    options = ThemeMode.entries,
                    selected = theme,
                    label = { it.label },
                    onPick = { container.prefs.setTheme(it) },
                )
                Spacer(Modifier.height(4.dp))
                Text("Accent colour", style = MaterialTheme.typography.bodyMedium, color = cs.onSurfaceVariant)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    Accent.entries.forEach { option ->
                        val selected = option == accent
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(CircleShape)
                                .background(Color(option.argb))
                                .border(
                                    width = if (selected) 3.dp else 0.dp,
                                    color = if (selected) cs.onBackground else Color.Transparent,
                                    shape = CircleShape,
                                )
                                .clickable { container.prefs.setAccent(option) },
                        )
                    }
                }
            }
        }

        item {
            SettingsCard("Library") {
                Text(
                    "${Format.songCount(songs.size)} found on this phone",
                    style = MaterialTheme.typography.bodyMedium,
                    color = cs.onBackground,
                )
                Text("Sort order", style = MaterialTheme.typography.bodyMedium, color = cs.onSurfaceVariant)
                ChoiceRow(
                    options = SortOrder.entries,
                    selected = sort,
                    label = { it.label },
                    onPick = { container.prefs.setSort(it) },
                )
                OutlinedButton(onClick = { container.library.refresh() }) { Text("Rescan now") }
                MutedText("Supported formats: MP3, WAV, FLAC, AAC, M4A and OGG. New downloads are detected automatically.")
            }
        }

        item {
            SettingsCard("Sleep timer") {
                if (sleep.active) {
                    Text(
                        if (sleep.endOfTrack) "Pauses when the current song ends" else "Timer is running",
                        style = MaterialTheme.typography.bodyMedium,
                        color = accent,
                    )
                    TextButton(onClick = { container.sleepTimer.cancel() }) { Text("Turn off timer") }
                } else {
                    MutedText("Choose how long music should play. You can also set this from the Now Playing screen.")
                }
                ChoiceRow(
                    options = listOf(5, 15, 30, 60),
                    selected = -1,
                    label = { "$it min" },
                    onPick = { container.sleepTimer.startMinutes(it) },
                )
                OutlinedButton(onClick = { container.sleepTimer.startAtEndOfTrack() }) {
                    Text("When this song ends")
                }
            }
        }

        item {
            SettingsCard("Equalizer") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text("Enabled", style = MaterialTheme.typography.bodyLarge, color = cs.onBackground)
                    Switch(
                        checked = eqEnabled,
                        onCheckedChange = { container.audioEffects.setEqualizerEnabled(it) },
                        enabled = eqSupported,
                    )
                }
                if (!eqSupported) {
                    MutedText(
                        "Not available yet. The equalizer attaches when a song plays, " +
                            "and not every phone supports it.",
                    )
                } else {
                    eqBands.forEach { band ->
                        Column {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                MutedText("${band.centerHz} Hz")
                                MutedText("${String.format("%+.1f", band.level / 100f)} dB")
                            }
                            Slider(
                                value = band.level.toFloat(),
                                valueRange = band.minLevel.toFloat()..band.maxLevel.toFloat(),
                                onValueChange = { container.audioEffects.setBandLevel(band.index, it.roundToInt()) },
                                enabled = eqEnabled,
                            )
                        }
                    }
                    TextButton(onClick = { container.audioEffects.resetEqualizer() }) { Text("Reset bands") }
                }
            }
        }

        item {
            SettingsCard("Bass boost") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text("Enabled", style = MaterialTheme.typography.bodyLarge, color = cs.onBackground)
                    Switch(
                        checked = bassEnabled,
                        onCheckedChange = { container.audioEffects.setBassEnabled(it) },
                        enabled = bassSupported,
                    )
                }
                if (!bassSupported) {
                    MutedText("Not available on this phone, or it starts after a song plays.")
                } else {
                    Slider(
                        value = bassStrength.toFloat(),
                        valueRange = 0f..1000f,
                        onValueChange = { container.audioEffects.setBassStrength(it.roundToInt()) },
                        enabled = bassEnabled,
                    )
                }
            }
        }

        item {
            SettingsCard("Visualizer") {
                MutedText(
                    if (visualizerOk) {
                        "Live spectrum is active while music plays on the Now Playing screen."
                    } else {
                        "Not available yet. It starts after a song plays, and needs device support."
                    },
                )
            }
        }

        item {
            SettingsCard("About") {
                MutedText(
                    "Plays only audio stored on this phone. Nothing is downloaded, and no demo songs are included. " +
                        "Favorites, playlists, statistics and lyrics links are kept on this phone only.",
                )
            }
        }
    }
}

@Composable
private fun SettingsCard(title: String, content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp)
            .glass(RoundedCornerShape(22.dp))
            .padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text(
            title,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onBackground,
        )
        content()
    }
}

@Composable
private fun <T> ChoiceRow(
    options: List<T>,
    selected: T,
    label: (T) -> String,
    onPick: (T) -> Unit,
) {
    Row(
        modifier = Modifier.horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        options.forEach { option ->
            FilterChip(
                selected = option == selected,
                onClick = { onPick(option) },
                label = { Text(label(option)) },
            )
        }
    }
}
