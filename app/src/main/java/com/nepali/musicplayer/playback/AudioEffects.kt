package com.nepali.musicplayer.playback

import android.media.audiofx.BassBoost
import android.media.audiofx.Equalizer
import android.media.audiofx.Visualizer
import com.nepali.musicplayer.data.AppPrefs
import kotlin.math.min
import kotlin.math.sqrt
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

data class EqBand(
    val index: Int,
    val centerHz: Int,
    val minLevel: Int,   // millibels
    val maxLevel: Int,   // millibels
    val level: Int,      // millibels
)

/**
 * Equalizer, bass boost and a real-time spectrum visualizer, all attached to the player's audio session.
 *
 * Each effect is optional: many devices support only some of them. When an effect is not supported,
 * its *Supported flag stays false and the UI says so instead of pretending.
 */
class AudioEffects(private val prefs: AppPrefs) {

    private var sessionId = 0
    private var equalizer: Equalizer? = null
    private var bassBoost: BassBoost? = null
    private var visualizer: Visualizer? = null
    private var visualizerWanted = false

    private val _bands = MutableStateFlow<List<EqBand>>(emptyList())
    val bands: StateFlow<List<EqBand>> = _bands.asStateFlow()

    private val _equalizerSupported = MutableStateFlow(false)
    val equalizerSupported: StateFlow<Boolean> = _equalizerSupported.asStateFlow()

    private val _bassSupported = MutableStateFlow(false)
    val bassSupported: StateFlow<Boolean> = _bassSupported.asStateFlow()

    private val _visualizerSupported = MutableStateFlow(false)
    val visualizerSupported: StateFlow<Boolean> = _visualizerSupported.asStateFlow()

    /** [BAR_COUNT] magnitudes in 0..1, updated while the visualizer is active. */
    private val _spectrum = MutableStateFlow(FloatArray(BAR_COUNT))
    val spectrum: StateFlow<FloatArray> = _spectrum.asStateFlow()

    /** Called by the playback service whenever ExoPlayer opens a new audio session. */
    fun attach(session: Int) {
        if (session <= 0 || session == sessionId) return
        release()
        sessionId = session
        setupEqualizer(session)
        setupBassBoost(session)
        setupVisualizer(session)
    }

    fun release() {
        runCatching { visualizer?.enabled = false }
        runCatching { visualizer?.release() }
        runCatching { equalizer?.release() }
        runCatching { bassBoost?.release() }
        visualizer = null
        equalizer = null
        bassBoost = null
        sessionId = 0
        _bands.value = emptyList()
        _equalizerSupported.value = false
        _bassSupported.value = false
        _visualizerSupported.value = false
        _spectrum.value = FloatArray(BAR_COUNT)
    }

    // ---- Equalizer -----------------------------------------------------------------------

    private fun setupEqualizer(session: Int) {
        try {
            val eq = Equalizer(0, session)
            equalizer = eq
            val range = eq.bandLevelRange
            val minMb = range[0].toInt()
            val maxMb = range[1].toInt()
            val saved = prefs.readBandLevels()
            val count = eq.numberOfBands.toInt()

            val bands = (0 until count).map { b ->
                val wanted = saved?.takeIf { it.size == count }?.get(b)
                    ?: eq.getBandLevel(b.toShort()).toInt()
                val level = wanted.coerceIn(minMb, maxMb)
                eq.setBandLevel(b.toShort(), level.toShort())
                EqBand(
                    index = b,
                    centerHz = eq.getCenterFreq(b.toShort()) / 1000,
                    minLevel = minMb,
                    maxLevel = maxMb,
                    level = level,
                )
            }
            eq.enabled = prefs.eqEnabled.value
            _bands.value = bands
            _equalizerSupported.value = true
        } catch (e: RuntimeException) {
            equalizer = null
            _equalizerSupported.value = false
        }
    }

    fun setBandLevel(band: Int, levelMb: Int) {
        val eq = equalizer ?: return
        val current = _bands.value.getOrNull(band) ?: return
        val level = levelMb.coerceIn(current.minLevel, current.maxLevel)
        runCatching { eq.setBandLevel(band.toShort(), level.toShort()) }
        _bands.update { list -> list.map { if (it.index == band) it.copy(level = level) else it } }
        prefs.saveBandLevels(_bands.value.map { it.level }.toIntArray())
    }

    fun resetEqualizer() {
        _bands.value.forEach { setBandLevel(it.index, 0) }
    }

    fun setEqualizerEnabled(enabled: Boolean) {
        prefs.setEqEnabled(enabled)
        runCatching { equalizer?.enabled = enabled }
    }

    // ---- Bass boost ----------------------------------------------------------------------

    private fun setupBassBoost(session: Int) {
        try {
            val bb = BassBoost(0, session)
            bassBoost = bb
            if (!bb.strengthSupported) {
                bb.release()
                bassBoost = null
                _bassSupported.value = false
                return
            }
            bb.setStrength(prefs.bassStrength.value.toShort())
            bb.enabled = prefs.bassEnabled.value
            _bassSupported.value = true
        } catch (e: RuntimeException) {
            bassBoost = null
            _bassSupported.value = false
        }
    }

    fun setBassStrength(strength: Int) {
        prefs.setBassStrength(strength)
        runCatching { bassBoost?.setStrength(prefs.bassStrength.value.toShort()) }
    }

    fun setBassEnabled(enabled: Boolean) {
        prefs.setBassEnabled(enabled)
        runCatching { bassBoost?.enabled = enabled }
    }

    // ---- Visualizer ----------------------------------------------------------------------

    private fun setupVisualizer(session: Int) {
        // AudioFX implementations differ between manufacturers. Treat every Visualizer
        // operation as optional and never let a vendor implementation crash playback/UI.
        val created = runCatching { Visualizer(session) }.getOrNull()
        if (created == null) {
            visualizer = null
            _visualizerSupported.value = false
            _spectrum.value = FloatArray(BAR_COUNT)
            return
        }

        val configured = runCatching {
            val range = Visualizer.getCaptureSizeRange()
            require(range.size >= 2 && range[1] > 0) { "Invalid visualizer capture range" }
            created.captureSize = range[1]
            val listenerStatus = created.setDataCaptureListener(
                object : Visualizer.OnDataCaptureListener {
                    override fun onWaveFormDataCapture(
                        visualizer: Visualizer?, waveform: ByteArray?, samplingRate: Int,
                    ) = Unit

                    override fun onFftDataCapture(
                        visualizer: Visualizer?, fft: ByteArray?, samplingRate: Int,
                    ) {
                        // Vendor callbacks can arrive after release; keep callback work tiny.
                        if (fft != null && fft.size >= 4) {
                            runCatching { _spectrum.value = toBars(fft) }
                        }
                    }
                },
                (Visualizer.getMaxCaptureRate() / 2).coerceAtLeast(1),
                false,
                true,
            )
            listenerStatus == Visualizer.SUCCESS
        }.getOrDefault(false)

        if (!configured) {
            runCatching { created.enabled = false }
            runCatching { created.release() }
            visualizer = null
            _visualizerSupported.value = false
            _spectrum.value = FloatArray(BAR_COUNT)
            return
        }

        visualizer = created
        _visualizerSupported.value = true
        val enableStatus = runCatching { created.enabled = visualizerWanted }.isSuccess
        if (!enableStatus) {
            runCatching { created.enabled = false }
            runCatching { created.release() }
            visualizer = null
            _visualizerSupported.value = false
            _spectrum.value = FloatArray(BAR_COUNT)
        }
    }

    /** The visualizer only captures while the Now Playing screen is open and music is playing, to save battery. */
    fun setVisualizerActive(active: Boolean) {
        visualizerWanted = active
        val v = visualizer ?: return
        val ok = runCatching { v.enabled = active }.isSuccess
        if (!ok) {
            runCatching { v.enabled = false }
            runCatching { v.release() }
            visualizer = null
            _visualizerSupported.value = false
            _spectrum.value = FloatArray(BAR_COUNT)
        }
    }

    /** Groups the FFT bins (low frequencies first) into [BAR_COUNT] magnitudes. */
    private fun toBars(fft: ByteArray): FloatArray {
        val bins = fft.size / 2                 // each complex bin is a (re, im) byte pair; bin 0 is DC
        val usable = min(bins - 1, 128)         // the musically active low/mid range
        val out = FloatArray(BAR_COUNT)
        for (bar in 0 until BAR_COUNT) {
            val from = 1 + bar * usable / BAR_COUNT
            val to = maxOf(from + 1, 1 + (bar + 1) * usable / BAR_COUNT)
            var sum = 0f
            var count = 0
            for (k in from until minOf(to, bins)) {
                val re = fft[2 * k].toFloat()
                val im = fft[2 * k + 1].toFloat()
                sum += sqrt(re * re + im * im)
                count++
            }
            out[bar] = if (count == 0) 0f else min(1f, (sum / count) / 64f)
        }
        return out
    }

    companion object {
        const val BAR_COUNT = 32
    }
}
