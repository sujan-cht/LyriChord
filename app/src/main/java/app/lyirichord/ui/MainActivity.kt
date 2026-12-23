package app.lyirichord.ui

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import app.lyirichord.core.designsystem.theme.LyiriChordTheme
import app.lyirichord.ui.navigation.LyiriChordNavHost
import dagger.hilt.android.AndroidEntryPoint

/**
 * Single-Activity architecture entry point.
 *
 * Hosts the whole bottom-tab navigation (Home | Browse | Tuner & Tools | Library)
 * plus deep-linked screens (Player, Chord Popover, Submit flow).
 */
@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            LyiriChordTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background,
                ) {
                    LyiriChordNavHost()
                }
            }
        }
    }
}
