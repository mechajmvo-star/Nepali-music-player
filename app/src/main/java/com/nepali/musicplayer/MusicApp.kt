package com.nepali.musicplayer

import android.app.Application
import androidx.compose.runtime.staticCompositionLocalOf
import com.nepali.musicplayer.data.AppPrefs
import com.nepali.musicplayer.data.LibraryRepository
import com.nepali.musicplayer.data.MusicDatabase
import com.nepali.musicplayer.data.UserDataRepository
import com.nepali.musicplayer.media.ArtworkLoader
import com.nepali.musicplayer.playback.AudioEffects
import com.nepali.musicplayer.playback.PlaybackStore
import com.nepali.musicplayer.playback.PlayerConnection
import com.nepali.musicplayer.playback.SleepTimer
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

class MusicApp : Application() {

    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
    }
}

/** Hand-wired dependencies, created once per process. */
class AppContainer(app: Application) {

    val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    val prefs = AppPrefs(app)
    private val database = MusicDatabase.get(app)
    val userData = UserDataRepository(database.dao(), appScope)
    val library = LibraryRepository(app, appScope)
    val artwork = ArtworkLoader(app)
    val audioEffects = AudioEffects(prefs)

    val player = PlayerConnection(app, appScope, PlaybackStore(app))
    val sleepTimer = SleepTimer(appScope) { player.pause() }

    init {
        player.connect()
    }
}

val LocalAppContainer = staticCompositionLocalOf<AppContainer> {
    error("AppContainer was not provided to the composition")
}
