package com.uladzislau.breatheforest.ui.scene

import androidx.activity.compose.LocalActivity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import com.uladzislau.breatheforest.data.ThemeMode
import kotlinx.coroutines.delay
import java.time.LocalTime

/** Colours of everything drawn over the scene. They follow the scene's time of day, like the app theme. */
class SceneChrome(val night: Boolean, val fill: Color, val border: Color, val text: Color, val muted: Color, val accent: Color, val track: Color)

private val DayChrome = SceneChrome(
    false, Color(0xFFFFF6E3).copy(alpha = 0.8f), Color(0xFF5C4A32), Color(0xFF2E3B26), Color(0xFF5A5340), Color(0xFF3F6B2E), Color(0xFFE3D8BC),
)
private val NightChrome = SceneChrome(
    true, Color(0xFF131A2C).copy(alpha = 0.8f), Color(0xFF0A0E1A), Color(0xFFE8E4D4), Color(0xFFB8B4A4), Color(0xFF9CCB6E), Color(0xFF2A3550),
)

fun chromeFor(p: ScenePalette) = if (p.night > 0.5f) NightChrome else DayChrome

/** Minute of the day, refreshed every 15 s (the palette changes slowly). */
@Composable
fun rememberMinuteOfDay(): State<Int> = produceState(LocalTime.now().let { it.hour * 60 + it.minute }) {
    while (true) {
        delay(15_000)
        value = LocalTime.now().let { it.hour * 60 + it.minute }
    }
}

/**
 * One palette for the whole app: it drives the scene and, through [ScenePalette.night], the light/dark theme.
 * Auto follows the time of day; Light never shows night; Dark is always night.
 */
@Composable
fun rememberScenePalette(theme: ThemeMode, debug: SceneDebug): ScenePalette {
    val minute = rememberMinuteOfDay().value
    return remember(minute, debug.phase, theme) {
        debug.phase?.let(ScenePalettes::of) ?: when (theme) {
            ThemeMode.SYSTEM -> ScenePalettes.at(minute)
            ThemeMode.LIGHT -> ScenePalettes.at(minute).takeIf { it.night <= 0.5f } ?: ScenePalettes.of(DayPhase.DAY)
            ThemeMode.DARK -> ScenePalettes.of(DayPhase.NIGHT)
        }
    }
}

/** Light or dark status/navigation bar icons, so they stay visible on the sky. */
@Composable
fun SystemBarIcons(night: Boolean) {
    val window = LocalActivity.current?.window ?: return
    val view = LocalView.current
    SideEffect {
        WindowCompat.getInsetsController(window, view).apply {
            isAppearanceLightStatusBars = !night
            isAppearanceLightNavigationBars = !night
        }
    }
}
