package com.nepali.musicplayer.data

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.database.ContentObserver
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.MediaStore
import androidx.core.content.ContextCompat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class LibraryState(
    val hasPermission: Boolean = false,
    val loading: Boolean = true,
    val songs: List<Song> = emptyList(),
)

/**
 * Keeps the list of songs on the device up to date.
 *
 * It scans MediaStore on start, and registers a ContentObserver on the audio table so that
 * newly downloaded (or deleted) songs are picked up automatically. Rapid changes, such as a
 * large download, are merged into one rescan.
 */
class LibraryRepository(private val context: Context, private val scope: CoroutineScope) {

    private val _state = MutableStateFlow(LibraryState())
    val state: StateFlow<LibraryState> = _state.asStateFlow()

    private var rescanJob: Job? = null
    private var observing = false

    private val observer = object : ContentObserver(Handler(Looper.getMainLooper())) {
        override fun onChange(selfChange: Boolean) = scheduleRescan()
    }

    fun start() {
        if (!observing) {
            context.contentResolver.registerContentObserver(
                MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
                /* notifyForDescendants = */ true,
                observer,
            )
            observing = true
        }
        refresh()
    }

    /** Re-reads the library. Safe to call at any time; does nothing without audio permission. */
    fun refresh() {
        val granted = hasAudioPermission(context)
        _state.update { it.copy(hasPermission = granted, loading = granted && it.loading) }
        if (!granted) return

        scope.launch {
            // MediaStore providers and permission state can vary by device. A scan failure
            // should leave the app open and preserve the last known library.
            val result = runCatching { withContext(Dispatchers.IO) { MediaScanner.scan(context) } }
            result.onSuccess { songs ->
                _state.update { it.copy(songs = songs, loading = false, hasPermission = true) }
            }.onFailure {
                _state.update { it.copy(loading = false, hasPermission = hasAudioPermission(context)) }
            }
        }
    }

    private fun scheduleRescan() {
        rescanJob?.cancel()
        rescanJob = scope.launch {
            delay(1200) // merge bursts of MediaStore changes into one scan
            refresh()
        }
    }

    companion object {
        /** Permissions needed to read audio files on this Android version. */
        fun requiredPermissions(): Array<String> =
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                arrayOf(Manifest.permission.READ_MEDIA_AUDIO)
            } else {
                arrayOf(Manifest.permission.READ_EXTERNAL_STORAGE)
            }

        fun hasAudioPermission(context: Context): Boolean =
            requiredPermissions().all {
                ContextCompat.checkSelfPermission(context, it) == PackageManager.PERMISSION_GRANTED
            }
    }
}
