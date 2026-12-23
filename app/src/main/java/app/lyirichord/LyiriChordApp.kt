package app.lyirichord

import android.app.Application
import dagger.hilt.android.HiltAndroidApp

/**
 * Root Application class for LyiriChord.
 *
 * Boots Hilt dependency injection, and is the single place where process-wide
 * singletons (MediaPlayer, download WorkManager policies, etc.) will later be
 * eagerly configured.
 */
@HiltAndroidApp
class LyiriChordApp : Application() {

    override fun onCreate() {
        super.onCreate()
        // Intentionally kept lightweight; heavy init (Media3, Room) is lazily
        // provided through Hilt modules in the :core:* modules.
    }
}
