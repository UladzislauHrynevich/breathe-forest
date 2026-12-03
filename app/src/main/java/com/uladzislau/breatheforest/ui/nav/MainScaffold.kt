package com.uladzislau.breatheforest.ui.nav

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.uladzislau.breatheforest.AppContainer
import com.uladzislau.breatheforest.R
import com.uladzislau.breatheforest.data.Settings
import com.uladzislau.breatheforest.ui.equivalents.EquivalentsScreen
import com.uladzislau.breatheforest.ui.equivalents.ManageEquivalentsScreen
import com.uladzislau.breatheforest.ui.forest.ForestScreen
import com.uladzislau.breatheforest.ui.history.HistoryScreen
import com.uladzislau.breatheforest.ui.home.HomeScreen
import com.uladzislau.breatheforest.ui.settings.SettingsScreen
import com.uladzislau.breatheforest.ui.pixel.PixelIcons
import com.uladzislau.breatheforest.ui.pixel.PixelSprite
import com.uladzislau.breatheforest.ui.pixel.Sprite
import com.uladzislau.breatheforest.ui.scene.SceneChrome
import com.uladzislau.breatheforest.ui.scene.SceneDebug
import androidx.compose.ui.graphics.luminance
import com.uladzislau.breatheforest.ui.scene.SystemBarIcons
import com.uladzislau.breatheforest.ui.scene.chromeFor
import com.uladzislau.breatheforest.ui.scene.ScenePalette

private enum class Tab(val route: String, @param:StringRes val label: Int, val icon: Sprite) {
    HOME("home", R.string.tab_home, PixelIcons.Home),
    FOREST("forest", R.string.tab_forest, PixelIcons.Forest),
    COMPARE("compare", R.string.tab_compare, PixelIcons.Compare),
    HISTORY("history", R.string.tab_history, PixelIcons.History),
    SETTINGS("settings", R.string.tab_settings, PixelIcons.Settings),
}

/** "My equivalents" management; opened from the comparisons tab and from settings. */
const val MANAGE_ITEMS = "manage_items"

@Composable
fun MainScaffold(container: AppContainer, settings: Settings, palette: ScenePalette, debug: SceneDebug) {
    val nav = rememberNavController()
    val current by nav.currentBackStackEntryAsState()
    val route = current?.destination?.route
    // Same day/night as the app theme; scene screens use the scene's translucent tones.
    val onScene = route == Tab.HOME.route || route == Tab.FOREST.route
    val chrome = if (onScene) chromeFor(palette) else themeChrome()
    SystemBarIcons(chrome.night)
    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        bottomBar = {
            // Translucent and coloured by the time of day, so the scene shows through down to the bottom edge.
            NavigationBar(containerColor = chrome.fill) {
                Tab.entries.forEach { tab ->
                    NavigationBarItem(
                        selected = current?.destination?.route == tab.route,
                        onClick = {
                            nav.navigate(tab.route) {
                                popUpTo(nav.graph.findStartDestination().id) { saveState = true }
                                launchSingleTop = true
                                restoreState = true
                            }
                        },
                        icon = { PixelSprite(tab.icon, Modifier.size(24.dp), tint = LocalContentColor.current) },
                        label = { Text(stringResource(tab.label)) },
                        colors = NavigationBarItemDefaults.colors(
                            indicatorColor = chrome.track,
                            selectedIconColor = chrome.accent,
                            selectedTextColor = chrome.accent,
                            unselectedIconColor = chrome.muted,
                            unselectedTextColor = chrome.muted,
                        ),
                    )
                }
            }
        },
    ) { padding ->
        // No padding here: the home scene is drawn behind the bars; screens apply [padding] to their content.
        NavHost(nav, startDestination = Tab.HOME.route) {
            composable(Tab.HOME.route) { HomeScreen(container, settings, padding, palette, debug) }
            composable(Tab.FOREST.route) { ForestScreen(container, settings, padding, palette) }
            composable(Tab.COMPARE.route) { EquivalentsScreen(container, padding) { nav.navigate(MANAGE_ITEMS) } }
            composable(MANAGE_ITEMS) { ManageEquivalentsScreen(container, settings.currency, padding) { nav.popBackStack() } }
            composable(Tab.HISTORY.route) { HistoryScreen(container, settings, padding) }
            composable(Tab.SETTINGS.route) { SettingsScreen(container, settings, padding, onManageItems = { nav.navigate(MANAGE_ITEMS) }) }
        }
    }
}

@Composable
private fun themeChrome(): SceneChrome {
    val c = MaterialTheme.colorScheme
    return SceneChrome(
        night = c.background.luminance() < 0.5f,
        fill = c.surface, border = c.outline, text = c.onSurface, muted = c.onSurfaceVariant,
        accent = c.primary, track = c.surfaceVariant,
    )
}
