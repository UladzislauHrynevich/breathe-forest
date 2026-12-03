package com.uladzislau.breatheforest.ui.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** Soft rounded panel. Slightly translucent so the forest behind shows through. */
@Composable
fun ForestCard(
    modifier: Modifier = Modifier,
    corner: Dp = 24.dp,
    alpha: Float = 0.95f,
    content: @Composable ColumnScope.() -> Unit,
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(corner),
        color = MaterialTheme.colorScheme.surface.copy(alpha = alpha),
    ) {
        Column(Modifier.padding(20.dp), content = content)
    }
}

@Composable
fun ForestButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    primary: Boolean = true,
) {
    val m = modifier.defaultMinSize(minHeight = 52.dp)
    if (primary) {
        Button(onClick, m, enabled = enabled, colors = ButtonDefaults.buttonColors()) {
            Text(text, style = MaterialTheme.typography.titleMedium)
        }
    } else {
        OutlinedButton(onClick, m, enabled = enabled) {
            Text(text, style = MaterialTheme.typography.titleMedium)
        }
    }
}
