package com.uladzislau.breatheforest.ui.pixel

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import kotlin.math.floor
import kotlin.math.min

/**
 * Pixel art defined in code: each string is a row, each char a pixel; '.' is transparent,
 * other chars look up [palette].
 */
class Sprite(val rows: List<String>, val palette: Map<Char, Color>) {
    val width = rows.maxOf { it.length }
    val height = rows.size
}

/**
 * Draws [sprite] with its top-left at [topLeft], [scale] screen pixels per art pixel.
 * Positions are snapped to whole pixels (nearest-neighbour look, no blurry edges).
 * [color] can recolour each pixel (tint, night dimming, haze).
 */
fun DrawScope.drawSprite(
    sprite: Sprite,
    topLeft: Offset,
    scale: Float,
    color: (Color) -> Color = { it },
    /** Draw only the art pixels where this is true (for reveal and dissolve effects). */
    visible: (x: Int, y: Int) -> Boolean = { _, _ -> true },
) {
    val left = floor(topLeft.x)
    val top = floor(topLeft.y)
    val px = Size(scale, scale)
    sprite.rows.forEachIndexed { y, row ->
        row.forEachIndexed { x, ch ->
            if (ch != '.' && visible(x, y)) sprite.palette[ch]?.let { drawRect(color(it), Offset(left + x * scale, top + y * scale), px) }
        }
    }
}

/** [sprite] scaled by a whole number, centred in the available space. */
@Composable
fun PixelSprite(sprite: Sprite, modifier: Modifier = Modifier, tint: Color? = null) {
    Canvas(modifier) {
        val scale = floor(min(size.width / sprite.width, size.height / sprite.height)).coerceAtLeast(1f)
        val offset = Offset((size.width - sprite.width * scale) / 2, (size.height - sprite.height * scale) / 2)
        drawSprite(sprite, offset, scale, color = { tint ?: it })
    }
}
