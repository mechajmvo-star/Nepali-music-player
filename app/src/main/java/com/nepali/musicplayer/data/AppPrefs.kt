package com.nepali.musicplayer.data

import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class ThemeMode(val label: String) { SYSTEM("System"), DARK("Dark"), LIGHT("Light") }

enum class SortOrder(val label: String) {
    NAME("Name"), ARTIST("Artist"), ALBUM("Album"), DATE_ADDED("Date added")
}

enum class Accent(val label: String, val argb: Long) {
    VIOLET("Violet", 0xFF7C5CFFL),
    CYAN("Cyan", 0xFF38D9FFL),
    ROSE("Rose", 0xFFFF4D8DL),
    EMERALD("Emerald", 0xFF2EE59DL),
    AMBER("Amber", 0xFFFFB648L),
}

/** Small per-device settings. Stored in SharedPreferences and mirrored in StateFlows for the UI. */
class AppPrefs(context: Context) {

    private val sp: SharedPreferences =
        context.applicationContext.getSharedPreferences("nmp_prefs", Context.MODE_PRIVATE)

    private val _theme = MutableStateFlow(readEnum("theme", ThemeMode.SYSTEM))
    val theme: StateFlow<ThemeMode> = _theme.asStateFlow()

    private val _accent = MutableStateFlow(readEnum("accent", Accent.VIOLET))
    val accent: StateFlow<Accent> = _accent.asStateFlow()

    private val _sort = MutableStateFlow(readEnum("sort", SortOrder.NAME))
    val sort: StateFlow<SortOrder> = _sort.asStateFlow()

    private val _eqEnabled = MutableStateFlow(sp.getBoolean("eq_enabled", false))
    val eqEnabled: StateFlow<Boolean> = _eqEnabled.asStateFlow()

    private val _bassEnabled = MutableStateFlow(sp.getBoolean("bass_enabled", false))
    val bassEnabled: StateFlow<Boolean> = _bassEnabled.asStateFlow()

    private val _bassStrength = MutableStateFlow(sp.getInt("bass_strength", 0))
    val bassStrength: StateFlow<Int> = _bassStrength.asStateFlow()

    fun setTheme(value: ThemeMode) {
        sp.edit().putString("theme", value.name).apply()
        _theme.value = value
    }

    fun setAccent(value: Accent) {
        sp.edit().putString("accent", value.name).apply()
        _accent.value = value
    }

    fun setSort(value: SortOrder) {
        sp.edit().putString("sort", value.name).apply()
        _sort.value = value
    }

    fun setEqEnabled(value: Boolean) {
        sp.edit().putBoolean("eq_enabled", value).apply()
        _eqEnabled.value = value
    }

    fun setBassEnabled(value: Boolean) {
        sp.edit().putBoolean("bass_enabled", value).apply()
        _bassEnabled.value = value
    }

    fun setBassStrength(value: Int) {
        val clamped = value.coerceIn(0, 1000)
        sp.edit().putInt("bass_strength", clamped).apply()
        _bassStrength.value = clamped
    }

    /** Equalizer band levels in millibels, keyed by band index. Null when never saved. */
    fun readBandLevels(): IntArray? {
        val raw = sp.getString("eq_levels", null) ?: return null
        return runCatching { raw.split(',').map { it.toInt() }.toIntArray() }.getOrNull()
    }

    fun saveBandLevels(levels: IntArray) {
        sp.edit().putString("eq_levels", levels.joinToString(",")).apply()
    }

    private inline fun <reified T : Enum<T>> readEnum(key: String, default: T): T {
        val raw = sp.getString(key, null) ?: return default
        return runCatching { enumValueOf<T>(raw) }.getOrDefault(default)
    }
}
