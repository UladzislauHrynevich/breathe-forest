package com.uladzislau.breatheforest

import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.remember
import com.uladzislau.breatheforest.ui.scene.SceneDebug
import com.uladzislau.breatheforest.ui.scene.rememberScenePalette
import com.uladzislau.breatheforest.ui.nav.MainScaffold
import com.uladzislau.breatheforest.ui.onboarding.OnboardingScreen
import com.uladzislau.breatheforest.ui.theme.BreatheTheme

// AppCompatActivity (not ComponentActivity) so the in-app language switch works on Android 8–12.
class MainActivity : AppCompatActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val container = (application as BreatheForestApp).container
        setContent {
            val settings by container.settings.settings.collectAsStateWithLifecycle(initialValue = null)
            val s = settings ?: return@setContent // first DataStore read takes a few ms
            val debug = remember { SceneDebug() }
            // One day/night for the whole app, taken from the pixel scene.
            val palette = rememberScenePalette(s.theme, debug)
            BreatheTheme(palette.night > 0.5f) {
                Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                    if (s.onboarded) MainScaffold(container, s, palette, debug) else OnboardingScreen(container)
                }
            }
        }
    }
}
