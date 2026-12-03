package com.uladzislau.breatheforest.ui.scene

import android.graphics.Bitmap
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.uladzislau.breatheforest.domain.Species
import kotlinx.coroutines.delay
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.roundToInt

/** Scene width in art pixels; the real width is the nearest whole-number scale of the screen. */
private const val TARGET_WIDTH = 180f
private const val FRAME_MS = 100L // ~10 fps: deliberately choppy, pixel-art style

@Composable
fun ForestScene(
    palette: ScenePalette,
    trees: List<SceneTree>,
    totalTrees: Int,
    growing: Pair<Species, Double>?,
    modifier: Modifier = Modifier,
) {
    BoxWithConstraints(modifier) {
        val density = LocalDensity.current
        val widthPx = with(density) { maxWidth.toPx() }
        val heightPx = with(density) { maxHeight.toPx() }
        val scale = max(1, (widthPx / TARGET_WIDTH).roundToInt())
        val w = ceil(widthPx / scale).toInt()
        val h = ceil(heightPx / scale).toInt()
        val renderer = remember(w, h) { ForestSceneRenderer(w, h) }
        val bitmap = remember(w, h) { Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888) }
        val image = remember(bitmap) { bitmap.asImageBitmap() }
        val pixels = remember(w, h) { IntArray(w * h) }

        // Animate only while the screen is visible.
        var frame by remember { mutableIntStateOf(0) }
        val lifecycle = LocalLifecycleOwner.current.lifecycle
        LaunchedEffect(lifecycle) {
            lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
                while (true) {
                    delay(FRAME_MS)
                    frame++
                }
            }
        }

        Canvas(Modifier.fillMaxSize()) {
            renderer.render(pixels, frame, palette, trees, totalTrees, growing)
            bitmap.setPixels(pixels, 0, w, 0, 0, w, h)
            image.prepareToDraw()
            drawImage(
                image,
                dstOffset = IntOffset.Zero,
                dstSize = IntSize(w * scale, h * scale),
                filterQuality = FilterQuality.None,
            )
        }
    }
}
