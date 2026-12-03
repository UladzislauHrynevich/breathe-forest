package com.uladzislau.breatheforest.ui.forest

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.uladzislau.breatheforest.AppContainer
import com.uladzislau.breatheforest.R
import com.uladzislau.breatheforest.data.Settings
import com.uladzislau.breatheforest.domain.ForestEngine
import com.uladzislau.breatheforest.domain.Tree
import com.uladzislau.breatheforest.domain.TreeState
import com.uladzislau.breatheforest.ui.appLocale
import com.uladzislau.breatheforest.ui.components.pixelFrame
import com.uladzislau.breatheforest.ui.formatDate
import com.uladzislau.breatheforest.ui.formatDuration
import com.uladzislau.breatheforest.ui.label
import com.uladzislau.breatheforest.ui.pixel.PixelSprite
import com.uladzislau.breatheforest.ui.pixel.drawSprite
import com.uladzislau.breatheforest.ui.rememberNow
import com.uladzislau.breatheforest.ui.scene.SceneChrome
import com.uladzislau.breatheforest.ui.scene.ScenePalette
import com.uladzislau.breatheforest.ui.scene.chromeFor
import com.uladzislau.breatheforest.ui.theme.BigNumber
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.random.Random

@Composable
fun ForestScreen(container: AppContainer, settings: Settings, contentPadding: PaddingValues, palette: ScenePalette) {
    val history by container.history.history.collectAsStateWithLifecycle(initialValue = null)
    val now by rememberNow()
    val h = history ?: return
    val prices = h.prices ?: return
    val forest = ForestEngine.compute(h.attempts, h.relapses, prices, settings.sticksPerTree, now)
    val colors = chromeFor(palette)

    // Changes since the last visit play once; the visit is recorded when they finish.
    val seenAt = remember { settings.forestSeenAt }
    val anim = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        anim.animateTo(1f, tween(1800, easing = LinearEasing))
        container.settings.markForestSeen(container.now())
    }
    var selected by rememberSaveable { mutableStateOf<Int?>(null) }

    val night = palette.night * 0.35f
    val sky = Color(palette[ScenePalette.SKY_MID])
    val dim = { c: Color -> lerp(c, sky, night) }
    val grass = dim(Color(palette[ScenePalette.GRASS_MID]))
    val grassLight = dim(Color(palette[ScenePalette.GRASS_LIGHT]))
    val grassDark = dim(Color(palette[ScenePalette.GRASS_DARK]))

    BoxWithConstraints(Modifier.fillMaxSize().background(grass)) {
        val scale = max(1, (constraints.maxWidth / 180f).roundToInt())
        val artW = constraints.maxWidth / scale
        val artH = ForestLayout.height(forest.trees.size)
        val tufts = remember(artW, artH) {
            val rnd = Random(7)
            List(artW * artH / 40) { Triple(rnd.nextInt(artW), rnd.nextInt(artH), rnd.nextBoolean()) }
        }
        Column(Modifier.verticalScroll(rememberScrollState()).padding(contentPadding)) {
            Summary(forest, colors, Modifier.padding(16.dp))
            val trees = forest.trees
            Canvas(
                Modifier
                    .fillMaxWidth()
                    .height(with(LocalDensity.current) { (artH * scale).toDp() })
                    .pointerInput(trees, artW, scale) {
                        detectTapGestures { o ->
                            ForestLayout.hit(trees, artW, (o.x / scale).toInt(), (o.y / scale).toInt())?.let { selected = it.number }
                        }
                    },
            ) {
                val s = scale.toFloat()
                for ((x, y, light) in tufts) {
                    drawRect(if (light) grassLight else grassDark, Offset(x * s, y * s), Size(s, 2 * s))
                }
                for (t in trees) {
                    val (cx, base) = ForestLayout.spot(t.number, artW)
                    drawTree(t, cx, base, s, if (t.stateSince > seenAt) anim.value else 1f, dim)
                }
            }
        }
    }

    forest.trees.firstOrNull { it.number == selected }?.let { TreeCard(it, now) { selected = null } }
}

/** A tree at its spot; [p] < 1 plays its latest change (grow, heal, yellow, wither). */
private fun DrawScope.drawTree(t: Tree, cx: Int, base: Int, s: Float, p: Float, dim: (Color) -> Color) {
    val sprite = TreeSprites.get(t.species, t.state)
    fun at(w: Int, hgt: Int) = Offset((cx - w / 2) * s, (base - hgt + 1) * s)
    val topLeft = at(sprite.width, sprite.height)
    if (p >= 1f) return drawSprite(sprite, topLeft, s, dim)
    when (ForestLayout.change(t)) {
        ForestLayout.Change.GROW -> {
            // Sprout first, then the tree rises from the ground row by row.
            if (p < 0.35f) return drawSprite(TreeSprites.sprout, at(TreeSprites.sprout.width, TreeSprites.sprout.height), s, dim)
            val from = sprite.height * (1f - (p - 0.35f) / 0.65f)
            drawSprite(sprite, topLeft, s, dim) { _, y -> y >= from }
        }
        else -> {
            val before = when (ForestLayout.change(t)) {
                ForestLayout.Change.HEAL -> TreeState.SICK
                else -> TreeState.HEALTHY
            }
            val old = TreeSprites.get(t.species, before)
            drawSprite(old, topLeft, s, dim) { x, y -> ForestLayout.threshold(x, y) >= p }
            drawSprite(sprite, topLeft, s, dim) { x, y -> ForestLayout.threshold(x, y) < p }
        }
    }
}

@Composable
private fun Summary(forest: com.uladzislau.breatheforest.domain.Forest, colors: SceneChrome, modifier: Modifier) {
    Column(
        modifier.fillMaxWidth().pixelFrame(colors.fill, colors.border, 3.dp).padding(horizontal = 20.dp, vertical = 14.dp),
    ) {
        Text(stringResource(R.string.forest_title), style = MaterialTheme.typography.titleLarge, color = colors.text)
        if (forest.trees.isEmpty()) {
            Text(
                stringResource(R.string.forest_first, pluralStringResource(R.plurals.sticks_count, forest.sticksToNext, forest.sticksToNext)),
                style = MaterialTheme.typography.bodyMedium, color = colors.muted,
            )
        } else {
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Count(stringResource(R.string.forest_total), forest.trees.size, colors, Modifier.weight(1f))
                Count(stringResource(R.string.forest_healthy), forest.healthy, colors, Modifier.weight(1f))
                Count(stringResource(R.string.forest_sick), forest.sick, colors, Modifier.weight(1f))
                Count(stringResource(R.string.forest_withered), forest.withered, colors, Modifier.weight(1f))
            }
        }
        if (forest.penaltyPending) {
            Spacer(Modifier.height(6.dp))
            Text(stringResource(R.string.forest_penalty), style = MaterialTheme.typography.bodySmall, color = colors.muted)
        }
    }
}

@Composable
private fun Count(label: String, value: Int, colors: SceneChrome, modifier: Modifier) {
    Column(modifier) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = colors.muted, maxLines = 1)
        Text(value.toString(), style = BigNumber.copy(fontSize = 20.sp), color = colors.text)
    }
}

@Composable
private fun TreeCard(t: Tree, now: Long, onDismiss: () -> Unit) {
    val locale = appLocale()
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(t.species.label)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                PixelSprite(TreeSprites.get(t.species, t.state), Modifier.size(128.dp).align(Alignment.CenterHorizontally))
                Spacer(Modifier.height(8.dp))
                Text(stringResource(R.string.tree_grown, formatDate(t.grownAt, locale)))
                Text(stringResource(R.string.tree_attempt, t.attemptNumber))
                Text(stringResource(R.string.tree_state, stringResource(t.state.label)))
                t.recoversAt?.let { Text(stringResource(R.string.tree_recovers, formatDuration(it - now))) }
            }
        },
        confirmButton = { TextButton(onDismiss) { Text(stringResource(R.string.close)) } },
    )
}

val TreeState.label: Int
    get() = when (this) {
        TreeState.HEALTHY -> R.string.state_healthy
        TreeState.SICK -> R.string.state_sick
        TreeState.WITHERED -> R.string.state_withered
    }
