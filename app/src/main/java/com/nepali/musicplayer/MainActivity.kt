package com.nepali.musicplayer

import android.app.Activity
import android.app.RecoverableSecurityException
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.provider.MediaStore
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.nepali.musicplayer.data.LibraryRepository
import com.nepali.musicplayer.data.Song
import com.nepali.musicplayer.ui.AppRoot
import com.nepali.musicplayer.ui.theme.NepaliMusicTheme

class MainActivity : ComponentActivity() {

    private val container: AppContainer
        get() = (application as MusicApp).container

    private var pendingDelete: List<Song> = emptyList()
    private var pendingLyricsSongId: Long? = null

    private val permissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { container.library.refresh() }

    private val deleteLauncher = registerForActivityResult(
        ActivityResultContracts.StartIntentSenderForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            pendingDelete.forEach { container.userData.forgetSong(it.id) }
        }
        pendingDelete = emptyList()
        container.library.refresh()
    }

    private val lyricsPicker = registerForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        val songId = pendingLyricsSongId
        pendingLyricsSongId = null
        if (uri != null && songId != null) {
            runCatching {
                contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            val name = uri.lastPathSegment?.substringAfterLast('/') ?: "lyrics"
            container.userData.attachLyrics(songId, uri, name)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        container.library.start()

        setContent {
            val themeMode by container.prefs.theme.collectAsStateWithLifecycle()
            val accent by container.prefs.accent.collectAsStateWithLifecycle()

            CompositionLocalProvider(LocalAppContainer provides container) {
                NepaliMusicTheme(themeMode = themeMode, accent = accent) {
                    AppRoot(
                        onRequestPermissions = ::requestPermissions,
                        onDeleteSongs = ::deleteSongs,
                        onShareSongs = ::shareSongs,
                        onPickLyrics = ::pickLyrics,
                    )
                }
            }
        }

        if (!LibraryRepository.hasAudioPermission(this)) requestPermissions()
    }

    override fun onResume() {
        super.onResume()
        // The user may have granted permission in system settings while the app was in the background.
        if (!container.library.state.value.hasPermission) container.library.refresh()
    }

    private fun requestPermissions() {
        val wanted = LibraryRepository.requiredPermissions().toMutableList()
        // Android requires runtime RECORD_AUDIO permission for Visualizer capture.
        // This is optional for playback; denying it must not stop music.
        wanted += android.Manifest.permission.RECORD_AUDIO
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            // Needed to show playback controls in the notification shade and on the lock screen.
            wanted += android.Manifest.permission.POST_NOTIFICATIONS
        }
        permissionLauncher.launch(wanted.toTypedArray())
    }

    /** Deletes songs from the device. Android asks the user to confirm each time. */
    private fun deleteSongs(songs: List<Song>) {
        if (songs.isEmpty()) return
        val uris = songs.map { it.uri }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            pendingDelete = songs
            val pending = MediaStore.createDeleteRequest(contentResolver, uris)
            deleteLauncher.launch(IntentSenderRequest.Builder(pending.intentSender).build())
            return
        }

        // Android 10: the system grants delete access per file through RecoverableSecurityException.
        for (song in songs) {
            try {
                contentResolver.delete(song.uri, null, null)
                container.userData.forgetSong(song.id)
            } catch (e: RecoverableSecurityException) {
                pendingDelete = listOf(song)
                deleteLauncher.launch(
                    IntentSenderRequest.Builder(e.userAction.actionIntent.intentSender).build()
                )
                Toast.makeText(this, "Confirm the delete, then delete again", Toast.LENGTH_LONG).show()
                return
            } catch (e: SecurityException) {
                Toast.makeText(this, "Could not delete ${song.title}", Toast.LENGTH_SHORT).show()
            }
        }
        container.library.refresh()
    }

    /** Shares the actual audio files through the system share sheet. */
    private fun shareSongs(songs: List<Song>) {
        if (songs.isEmpty()) return
        val intent = if (songs.size == 1) {
            Intent(Intent.ACTION_SEND).apply {
                type = songs[0].mimeType ?: "audio/*"
                putExtra(Intent.EXTRA_STREAM, songs[0].uri)
            }
        } else {
            Intent(Intent.ACTION_SEND_MULTIPLE).apply {
                type = "audio/*"
                putParcelableArrayListExtra(Intent.EXTRA_STREAM, ArrayList(songs.map { it.uri }))
            }
        }
        intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        startActivity(Intent.createChooser(intent, "Share"))
    }

    private fun pickLyrics(songId: Long) {
        pendingLyricsSongId = songId
        lyricsPicker.launch(arrayOf("text/*", "application/octet-stream", "*/*"))
    }
}
