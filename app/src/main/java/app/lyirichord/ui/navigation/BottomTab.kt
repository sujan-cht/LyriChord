package app.lyirichord.ui.navigation

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.LibraryMusic
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Tune
import androidx.compose.ui.graphics.vector.ImageVector

/**
 * The four persistent bottom-tab destinations.
 *
 * `Home` | `Browse` | `Tuner & Tools` | `Library` — emerald accent when active,
 * muted grey when inactive, per the spec's bottom navigation structure.
 *
 * Labels are plain [String]s here (not string resources) to keep this module
 * resource-free; localisation can be layered in later without changing the
 * navigation contract.
 */
enum class BottomTab(
    val route: String,
    val label: String,
    val icon: ImageVector,
) {
    HOME("home", "Home", Icons.Filled.Home),
    BROWSE("browse", "Browse", Icons.Filled.Search),
    TUNER_TOOLS("tuner_tools", "Tuner & Tools", Icons.Filled.Tune),
    LIBRARY("library", "Library", Icons.Filled.LibraryMusic),
}
