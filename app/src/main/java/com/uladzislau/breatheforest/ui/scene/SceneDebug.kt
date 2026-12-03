package com.uladzislau.breatheforest.ui.scene

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/** Overrides for checking the scene by hand. Only the debug build has controls that set them. */
class SceneDebug {
    var phase by mutableStateOf<DayPhase?>(null)
    var progress by mutableStateOf<Double?>(null)
}
