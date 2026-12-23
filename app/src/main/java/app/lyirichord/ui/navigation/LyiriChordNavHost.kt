package app.lyirichord.ui.navigation

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import app.lyirichord.core.designsystem.theme.emerald
import app.lyirichord.feature.browse.ui.BrowseScreen
import app.lyirichord.feature.home.ui.HomeScreen
import app.lyirichord.feature.library.ui.LibraryScreen
import app.lyirichord.feature.player.ui.PlayerScreen
import app.lyirichord.feature.submit.ui.SubmitLyricsScreen
import app.lyirichord.feature.tuner.ui.TunerToolsScreen

/**
 * Top-level navigation graph.
 *
 * One nested host (`main_tabs`) holds the four persistent tab destinations and
 * their bottom bar. `player/{songId}` and `submit` live at the outer level so
 * the bottom bar un-composes on those full-screen flows.
 */
@Composable
fun LyiriChordNavHost(modifier: Modifier = Modifier) {
    val navController = rememberNavController()

    // Wire the tab-level navigation side-channel to this outer controller so
    // that e.g. Home -> Player works without threading `navController`
    // through three composition levels.
    LaunchedEffect(Unit) {
        LyiriChordNavigationSideChannel.setListener { event ->
            when (event) {
                is NavEvent.Player -> navController.navigate("player/${event.songId}")
                is NavEvent.Submit -> navController.navigate("submit")
            }
        }
    }
    DisposableEffect(Unit) {
        onDispose { LyiriChordNavigationSideChannel.setListener(null) }
    }

    NavHost(
        navController = navController,
        startDestination = "main_tabs",
        modifier = modifier,
    ) {
        composable("main_tabs") { MainTabsScreen() }

        composable(
            route = "player/{songId}",
            arguments = listOf(navArgument("songId") { type = NavType.StringType }),
        ) { backStackEntry ->
            PlayerScreen(
                songId = backStackEntry.arguments?.getString("songId").orEmpty(),
                onBack = { navController.popBackStack() },
            )
        }

        composable("submit") {
            SubmitLyricsScreen(onBack = { navController.popBackStack() })
        }
    }
}

/**
 * The four tab destinations plus the persistent bottom navigation bar.
 */
@Composable
private fun MainTabsScreen() {
    val tabsNav = rememberNavController()
    val backStackEntry by tabsNav.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route

    Column(modifier = Modifier.fillMaxSize()) {
        NavHost(
            navController = tabsNav,
            startDestination = BottomTab.HOME.route,
            modifier = Modifier
                .weight(1f)
                .fillMaxSize(),
        ) {
            composable(BottomTab.HOME.route) {
                HomeScreen(
                    onNavigateToPlayer = { id ->
                        LyiriChordNavigationSideChannel.post(NavEvent.Player(id))
                    },
                    onNavigateToSubmit = {
                        LyiriChordNavigationSideChannel.post(NavEvent.Submit)
                    },
                    onNavigateToBrowseTab = {
                        tabsNav.navigate(BottomTab.BROWSE.route) {
                            popUpTo("main_tabs") { saveState = true }
                            launchSingleTop = true
                            restoreState = true
                        }
                    },
                )
            }
            composable(BottomTab.BROWSE.route) {
                BrowseScreen(onNavigateToPlayer = { id ->
                    LyiriChordNavigationSideChannel.post(NavEvent.Player(id))
                })
            }
            composable(BottomTab.TUNER_TOOLS.route) {
                TunerToolsScreen()
            }
            composable(BottomTab.LIBRARY.route) {
                LibraryScreen(onNavigateToPlayer = { id ->
                    LyiriChordNavigationSideChannel.post(NavEvent.Player(id))
                })
            }
        }

        LyiriChordBottomNavigationBar(
            tabs = BottomTab.values().toList(),
            currentRoute = currentRoute.orEmpty(),
            onTabSelected = { tab ->
                tabsNav.navigate(tab.route) {
                    popUpTo("main_tabs") { saveState = true }
                    launchSingleTop = true
                    restoreState = true
                }
            },
        )
    }
}

/**
 * Persistent 4-tab bottom navigation bar matching the LyiriChord spec:
 * emerald active icon + label, muted grey inactive state.
 */
@Composable
fun LyiriChordBottomNavigationBar(
    tabs: List<BottomTab>,
    currentRoute: String,
    onTabSelected: (BottomTab) -> Unit,
) {
    NavigationBar(
        containerColor = MaterialTheme.colorScheme.surface,
        contentColor = MaterialTheme.colorScheme.onSurface,
    ) {
        tabs.forEach { tab ->
            val selected = tab.route == currentRoute
            NavigationBarItem(
                selected = selected,
                onClick = { onTabSelected(tab) },
                icon = {
                    Icon(
                        imageVector = tab.icon,
                        contentDescription = tab.label,
                        tint = if (selected) emerald else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                },
                label = {
                    Text(
                        text = tab.label,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (selected) emerald else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                },
            )
        }
    }
}

/**
 * Event side-channel letting nested (tab) controllers trigger outer-level
 * navigations (Home/Browse/Library -> Player, and Home -> Submit) without
 * threading `navController` through multiple composition levels.
 */
sealed interface NavEvent {
    data class Player(val songId: String) : NavEvent
    data object Submit : NavEvent
}

object LyiriChordNavigationSideChannel {
    private var listener: ((NavEvent) -> Unit)? = null

    fun setListener(listener: ((NavEvent) -> Unit)?) {
        this.listener = listener
    }

    fun post(event: NavEvent) {
        listener?.invoke(event)
    }
}
