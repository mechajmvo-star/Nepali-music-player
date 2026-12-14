package com.nepali.musicplayer.playback

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class SleepState(
    val endsAtMs: Long? = null,     // wall-clock time the timer fires, if a duration was chosen
    val endOfTrack: Boolean = false, // fire when the current song finishes
) {
    val active: Boolean get() = endsAtMs != null || endOfTrack
}

/** Pauses playback after a chosen time, or when the current song finishes. */
class SleepTimer(
    private val scope: CoroutineScope,
    private val pauseAction: () -> Unit,
) {
    private val _state = MutableStateFlow(SleepState())
    val state: StateFlow<SleepState> = _state.asStateFlow()

    private var job: Job? = null

    fun startMinutes(minutes: Int) {
        cancel()
        val durationMs = minutes * 60_000L
        _state.value = SleepState(endsAtMs = System.currentTimeMillis() + durationMs)
        job = scope.launch {
            delay(durationMs)
            fire()
        }
    }

    fun startAtEndOfTrack() {
        cancel()
        _state.value = SleepState(endOfTrack = true)
    }

    fun cancel() {
        job?.cancel()
        job = null
        _state.value = SleepState()
    }

    /** Called by the playback service when a song finishes on its own. */
    fun onTrackFinished() {
        if (_state.value.endOfTrack) fire()
    }

    private fun fire() {
        job = null
        _state.value = SleepState()
        pauseAction()
    }
}
