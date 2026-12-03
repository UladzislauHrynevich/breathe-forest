package com.uladzislau.breatheforest.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.floor

/**
 * Box with a 1-"pixel" border and stepped corners, no blurred shadow.
 * [px] is the size of one art pixel.
 */
fun Modifier.pixelFrame(fill: Color, border: Color, px: Dp = 3.dp): Modifier = drawBehind {
    val p = px.toPx()
    val w = size.width
    val h = size.height
    fun rect(c: Color, x: Float, y: Float, rw: Float, rh: Float) = drawRect(c, Offset(x, y), Size(rw, rh))
    // fill: a centre column and two side strips, not overlapping (the fill may be translucent)
    rect(fill, 2 * p, p, w - 4 * p, h - 2 * p)
    rect(fill, p, 2 * p, p, h - 4 * p)
    rect(fill, w - 2 * p, 2 * p, p, h - 4 * p)
    // straight edges
    rect(border, 2 * p, 0f, w - 4 * p, p)
    rect(border, 2 * p, h - p, w - 4 * p, p)
    rect(border, 0f, 2 * p, p, h - 4 * p)
    rect(border, w - p, 2 * p, p, h - 4 * p)
    // corner steps
    rect(border, p, p, p, p)
    rect(border, w - 2 * p, p, p, p)
    rect(border, p, h - 2 * p, p, p)
    rect(border, w - 2 * p, h - 2 * p, p, p)
}

/** A small bar filled in whole pixel cells. */
@Composable
fun PixelProgressBar(progress: Float, fill: Color, track: Color, border: Color, modifier: Modifier = Modifier, px: Dp = 2.dp) {
    Canvas(modifier.height(px * 5)) {
        val p = px.toPx()
        drawRect(border, size = size)
        drawRect(track, Offset(p, p), Size(size.width - 2 * p, size.height - 2 * p))
        val cells = floor((size.width - 2 * p) / p)
        val filled = floor(cells * progress.coerceIn(0f, 1f)) * p
        if (filled > 0) drawRect(fill, Offset(p, p), Size(filled, size.height - 2 * p))
    }
}
