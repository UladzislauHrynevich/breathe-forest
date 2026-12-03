package com.uladzislau.breatheforest.ui.scene

import androidx.compose.ui.graphics.toArgb
import com.uladzislau.breatheforest.domain.Species
import com.uladzislau.breatheforest.domain.TreeState
import com.uladzislau.breatheforest.ui.forest.TreeSprites
import com.uladzislau.breatheforest.ui.pixel.Sprite
import com.uladzislau.breatheforest.ui.scene.ScenePalette.Companion.BERRY
import com.uladzislau.breatheforest.ui.scene.ScenePalette.Companion.CLOUD
import com.uladzislau.breatheforest.ui.scene.ScenePalette.Companion.CLOUD_SHADE
import com.uladzislau.breatheforest.ui.scene.ScenePalette.Companion.FOG
import com.uladzislau.breatheforest.ui.scene.ScenePalette.Companion.FOREST_DARK
import com.uladzislau.breatheforest.ui.scene.ScenePalette.Companion.FOREST_LIGHT
import com.uladzislau.breatheforest.ui.scene.ScenePalette.Companion.FOREST_MID
import com.uladzislau.breatheforest.ui.scene.ScenePalette.Companion.GRASS_DARK
import com.uladzislau.breatheforest.ui.scene.ScenePalette.Companion.GRASS_LIGHT
import com.uladzislau.breatheforest.ui.scene.ScenePalette.Companion.GRASS_MID
import com.uladzislau.breatheforest.ui.scene.ScenePalette.Companion.HORIZON
import com.uladzislau.breatheforest.ui.scene.ScenePalette.Companion.MOUNTAIN_FAR
import com.uladzislau.breatheforest.ui.scene.ScenePalette.Companion.MOUNTAIN_NEAR
import com.uladzislau.breatheforest.ui.scene.ScenePalette.Companion.PATH
import com.uladzislau.breatheforest.ui.scene.ScenePalette.Companion.PATH_EDGE
import com.uladzislau.breatheforest.ui.scene.ScenePalette.Companion.ROCK_DARK
import com.uladzislau.breatheforest.ui.scene.ScenePalette.Companion.ROCK_LIGHT
import com.uladzislau.breatheforest.ui.scene.ScenePalette.Companion.ROCK_MID
import com.uladzislau.breatheforest.ui.scene.ScenePalette.Companion.SKY_LOW
import com.uladzislau.breatheforest.ui.scene.ScenePalette.Companion.SKY_MID
import com.uladzislau.breatheforest.ui.scene.ScenePalette.Companion.SKY_TOP
import com.uladzislau.breatheforest.ui.scene.ScenePalette.Companion.SUN
import com.uladzislau.breatheforest.ui.scene.ScenePalette.Companion.SUN_CORE
import java.util.IdentityHashMap
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.random.Random

/** One of my trees as the scene needs it. */
data class SceneTree(val number: Int, val species: Species, val state: TreeState)

/**
 * The home background: a low-resolution pixel landscape, w×h pixels, scaled up by the caller.
 * Everything is generated from a fixed seed, so the scene is the same every time.
 * Static layers (sky, mountains, hills, meadow) are cached; [render] only adds what moves.
 */
class ForestSceneRenderer(val w: Int, val h: Int, seed: Int = 2026) {
    private val rnd = Random(seed)
    private val horizon = (h * 0.50f).toInt()

    // ---- geometry, generated once ----
    private fun wave(amp: Float): (Int) -> Float {
        val a = rnd.nextFloat() * 6f
        val b = rnd.nextFloat() * 6f
        val c = rnd.nextFloat() * 6f
        val f1 = 0.02f + rnd.nextFloat() * 0.02f
        val f2 = 0.05f + rnd.nextFloat() * 0.04f
        val f3 = 0.13f + rnd.nextFloat() * 0.08f
        return { x -> amp * (0.5f + 0.28f * sin(x * f1 + a) + 0.15f * sin(x * f2 + b) + 0.07f * sin(x * f3 + c)) }
    }

    private val mountainTop: List<IntArray> = listOf(0.12f, 0.08f, 0.045f).map { amp ->
        val f = wave(h * amp)
        IntArray(w) { x -> (horizon + 4 - f(x)).toInt() }
    }
    private val hillTop: List<IntArray> = run {
        val back = wave(h * 0.04f)
        val front = wave(h * 0.035f)
        listOf(
            IntArray(w) { x -> (horizon + 1 - back(x)).toInt() },
            IntArray(w) { x -> (horizon + h * 0.045f - front(x)).toInt() },
        )
    }
    private val meadowTop = IntArray(w) { x -> (h * 0.575f + 1.5f * sin(x * 0.07f)).toInt() }

    private class HillTree(val x: Int, val base: Int, val height: Int, val hill: Int, val rank: Float)

    /** Spruces on the hills; [rank] decides which appear first as the forest fills up. */
    private val hillTrees: List<HillTree> = (0..1).flatMap { hill ->
        List(120) {
            val x = rnd.nextInt(w)
            val from = hillTop[hill][x] + 2
            val to = if (hill == 0) hillTop[1][x] + 3 else meadowTop[x] + 1
            val base = from + rnd.nextInt(max(1, to - from))
            val height = if (hill == 0) 4 + rnd.nextInt(3) else 5 + rnd.nextInt(5)
            HillTree(x, base, height, hill, rnd.nextFloat())
        }
    }.sortedBy { it.base }

    private class Cloud(val x: Int, val y: Int, val framesPerPixel: Int, val cells: List<Triple<Int, Int, Boolean>>)

    private val clouds: List<Cloud> = List(5) {
        val width = 18 + rnd.nextInt(22)
        val height = 5 + rnd.nextInt(5)
        val puffs = List(4) { Triple(rnd.nextInt(width), rnd.nextInt(height / 2 + 1), 3 + rnd.nextInt(height / 2 + 2)) }
        val cells = mutableListOf<Triple<Int, Int, Boolean>>()
        for (y in 0 until height) for (x in 0 until width) {
            val inside = puffs.any { (px, py, r) -> (x - px) * (x - px) / 2 + (y - py - r) * (y - py - r) <= r * r } && y >= height / 3
            if (inside) cells += Triple(x, y, y >= height - 2)
        }
        Cloud(rnd.nextInt(w + 70), (h * (0.05f + 0.28f * rnd.nextFloat())).toInt(), 15 + rnd.nextInt(16), cells)
    }

    private class Star(val x: Int, val y: Int, val brightness: Float)

    private val stars = List(70) { Star(rnd.nextInt(w), rnd.nextInt((horizon * 0.85f).toInt()), 0.4f + rnd.nextFloat() * 0.6f) }

    private class Rock(val x: Int, val y: Int, val rx: Int, val ry: Int)

    private val rocks = listOf(
        // Kept above the bottom bar so they stay visible.
        Rock((w * 0.05f).toInt(), (h * 0.86f).toInt(), 12, 8),
        Rock((w * 0.17f).toInt(), (h * 0.875f).toInt(), 7, 5),
        Rock((w * 0.93f).toInt(), (h * 0.85f).toInt(), 9, 6),
        Rock((w * 0.80f).toInt(), (h * 0.875f).toInt(), 6, 4),
    )
    private val bushes = listOf(0.13f to 0.84f, 0.24f to 0.87f, 0.86f to 0.83f, 0.72f to 0.86f, 0.05f to 0.75f)
        .map { (fx, fy) -> (w * fx).toInt() to (h * fy).toInt() }

    private val tufts = List(70) {
        val x = rnd.nextInt(w)
        x to meadowTop[x] + 2 + rnd.nextInt(max(1, h - meadowTop[x] - 4))
    }
    private val fireflies = List(5) { (w * (0.1f + 0.8f * rnd.nextFloat())).toInt() to (h * (0.60f + 0.22f * rnd.nextFloat())).toInt() }

    // ---- my trees: fixed spots, far row first ----
    private class Spot(val fx: Float, val row: Int)

    private val spots = listOf(
        Spot(0.15f, 0), Spot(0.80f, 1), Spot(0.90f, 2), Spot(0.45f, 0), Spot(0.10f, 1),
        Spot(0.30f, 0), Spot(0.52f, 1), Spot(0.12f, 2), Spot(0.92f, 0),
    )
    private val rowBase = listOf((h * 0.635f).toInt(), (h * 0.715f).toInt(), (h * 0.80f).toInt())
    private val rowSize = listOf(16, 24, 32)
    private val growingX = (w * 0.35f).toInt()

    /** True if any of my trees (or the growing one) would stand on the path. For tests. */
    internal fun treeOnPath(): Boolean {
        val top = meadowTop[pathCenter(0f).coerceIn(0, w - 1)] + 1
        fun clash(x: Int, base: Int, size: Int): Boolean {
            val t = (base - top).toFloat() / (h - top)
            val half = 0.5f + 11f * t.pow(1.4f)
            return abs(x - pathCenter(t)) < half + size / 2
        }
        return spots.any { clash((w * it.fx).toInt(), rowBase[it.row], rowSize[it.row]) } || clash(growingX, rowBase[2], 32)
    }

    // ---- cached static layers (0 = transparent) ----
    private val sky = IntArray(w * h)
    private val mountains = IntArray(w * h)
    private val land = IntArray(w * h)
    private var cachedPalette: ScenePalette? = null
    private var cachedHillTrees = -1

    /** Number of hill spruces shown for [myTrees] grown trees: almost bare at first, full at 40. */
    fun hillTreesFor(myTrees: Int): Int = ((0.08f + 0.92f * min(1f, myTrees / 40f)) * hillTrees.size).roundToInt()

    private fun prepare(p: ScenePalette, myTrees: Int) {
        val count = hillTreesFor(myTrees)
        if (p === cachedPalette && count == cachedHillTrees) return
        cachedPalette = p
        cachedHillTrees = count
        paintSky(p)
        paintMountains(p)
        paintLand(p, count)
    }

    private fun paintSky(p: ScenePalette) {
        val stops = intArrayOf(p[SKY_TOP], p[SKY_MID], p[SKY_LOW], p[HORIZON])
        val at = floatArrayOf(0f, 0.45f, 0.8f, 1f)
        for (y in 0 until h) {
            val t = min(1f, y.toFloat() / horizon)
            val i = if (t >= 1f) 2 else (0..2).last { at[it] <= t }
            val frac = ((t - at[i]) / (at[i + 1] - at[i])).coerceIn(0f, 1f)
            for (x in 0 until w) sky[y * w + x] = dithered(stops[i], stops[i + 1], frac, x, y)
        }
    }

    private fun paintMountains(p: ScenePalette) {
        mountains.fill(0)
        for (k in 0..2) {
            val color = p[MOUNTAIN_FAR + k]
            val ridge = mix(color, p[SKY_LOW], 0.25f)
            for (x in 0 until w) {
                val top = mountainTop[k][x]
                for (y in max(0, top)..min(h - 1, horizon + 8)) mountains[y * w + x] = if (y == top && k < 2) ridge else color
            }
        }
    }

    private fun paintLand(p: ScenePalette, hillTreeCount: Int) {
        land.fill(0)
        val shown = hillTrees.sortedBy { it.rank }.take(hillTreeCount).toSet()
        for (hill in 0..1) {
            val ground = mix(p[GRASS_MID], p[MOUNTAIN_NEAR], if (hill == 0) 0.45f else 0.2f)
            for (x in 0 until w) for (y in max(0, hillTop[hill][x]) until h) land[y * w + x] = ground
            val haze = if (hill == 0) 0.35f else 0f
            val dark = mix(p[FOREST_DARK], p[MOUNTAIN_NEAR], haze)
            val mid = mix(p[FOREST_MID], p[MOUNTAIN_NEAR], haze)
            val light = mix(p[FOREST_LIGHT], p[MOUNTAIN_NEAR], haze)
            for (t in hillTrees) if (t.hill == hill && t in shown) spruce(land, t.x, t.base, t.height, dark, mid, light)
        }
        // Meadow: three greens, darker towards the viewer, broken up with noise and dithering.
        for (x in 0 until w) for (y in meadowTop[x] until h) {
            val t = (y - meadowTop[x]).toFloat() / (h - meadowTop[x])
            val v = (0.55f - 0.25f * t + 0.35f * (noise(x, y) - 0.5f)).coerceIn(0f, 0.999f) * 2f
            val lo = v.toInt()
            val tone = if (threshold(x, y) < v - lo) lo + 1 else lo
            land[y * w + x] = if (y == meadowTop[x]) p[GRASS_LIGHT] else p[GRASS_DARK + min(2, tone)]
        }
        paintPath(p)
        for (b in bushes) bush(b.first, b.second, p)
        for (r in rocks) rock(r, p)
    }

    /** A winding path that narrows into the forest. */
    private fun paintPath(p: ScenePalette) {
        val cx0 = pathCenter(0f)
        val top = meadowTop[cx0.coerceIn(0, w - 1)] + 1
        for (y in top until h) {
            val t = (y - top).toFloat() / (h - top)
            val cx = pathCenter(t)
            val half = 0.5f + 11f * t.pow(1.4f)
            for (x in (cx - half).roundToInt()..(cx + half).roundToInt()) {
                if (x !in 0 until w) continue
                val edge = abs(x - cx) > half - 1.2f
                land[y * w + x] = if (edge || noise(x * 3, y * 3) > 0.82f) p[PATH_EDGE] else p[PATH]
            }
        }
    }

    private fun pathCenter(t: Float): Int = (w * (0.60f + 0.12f * sin(t * 3.2f + 0.6f))).toInt()

    private fun bush(cx: Int, cy: Int, p: ScenePalette) {
        for (y in cy - 3..cy + 1) for (x in cx - 6..cx + 6) {
            val dx = (x - cx) / 6f
            val dy = (y - cy + 1) / 3f
            if (dx * dx + dy * dy > 1f || x !in 0 until w || y !in 0 until h) continue
            val c = when {
                (x * 5 + y * 3) % 7 == 0 -> p[BERRY]
                dx + dy < -0.4f -> p[GRASS_MID]
                dx + dy > 0.5f -> p[FOREST_DARK]
                else -> p[FOREST_MID]
            }
            land[y * w + x] = c
        }
    }

    private fun rock(r: Rock, p: ScenePalette) {
        val outline = mix(p[ROCK_DARK], 0xFF000000.toInt(), 0.3f)
        for (y in r.y - r.ry..r.y + r.ry) for (x in r.x - r.rx..r.x + r.rx) {
            if (x !in 0 until w || y !in 0 until h) continue
            val dx = (x - r.x).toFloat() / r.rx
            val dy = (y - r.y).toFloat() / r.ry
            val d = dx * dx + dy * dy
            if (d > 1f || y > r.y + r.ry / 2) continue // flat bottom, sunk into the grass
            val s = dx * 0.6f + dy * 0.8f
            land[y * w + x] = when {
                d > 0.8f -> outline
                y == r.y - r.ry + 1 && (x % 3 == 0) -> p[GRASS_MID] // a bit of moss
                s < -0.35f -> p[ROCK_LIGHT]
                s > 0.3f -> p[ROCK_DARK]
                else -> p[ROCK_MID]
            }
        }
    }

    private fun spruce(buf: IntArray, x: Int, base: Int, height: Int, dark: Int, mid: Int, light: Int) {
        for (r in 0 until height) {
            val y = base - height + r
            var hw = (r * 0.5f).toInt()
            if (r > 2 && r % 3 == 0) hw--
            for (dx in -hw..hw) put(buf, x + dx, y, if (dx < 0) light else if (dx == 0) mid else dark)
        }
        put(buf, x, base, dark)
    }

    /**
     * Draws one frame into [out] (w*h ARGB). [frame] counts at about 10 fps.
     * [growing] is the next tree: its species and stage, or null.
     */
    fun render(
        out: IntArray,
        frame: Int,
        p: ScenePalette,
        trees: List<SceneTree>,
        totalTrees: Int,
        growing: Pair<Species, Double>?,
    ) {
        prepare(p, totalTrees)
        sky.copyInto(out)
        if (p.night > 0.05f) {
            stars.forEachIndexed { i, s ->
                if ((frame / 3 + i * 5) % 23 != 0) blend(out, s.x, s.y, 0xFFFFFFFF.toInt(), p.night * s.brightness)
            }
            moon(out, p)
        }
        sun(out, p)
        for (c in clouds) {
            val ox = Math.floorMod(c.x + frame / c.framesPerPixel, w + 70) - 35
            val a = 0.9f - p.night * 0.5f
            for ((x, y, shade) in c.cells) blend(out, ox + x, c.y + y, if (shade) p[CLOUD_SHADE] else p[CLOUD], a)
        }
        overlay(out, mountains)
        fog(out, p, frame, horizon - 4, 7)
        overlay(out, land)
        fog(out, p, frame / 2, (horizon + h * 0.06f).toInt(), 5)
        tufts.forEachIndexed { i, (x, y) ->
            val sway = if ((frame / 5 + i) % 6 == 0) 1 else 0
            put(out, x, y, p[GRASS_DARK]); put(out, x + sway, y - 1, p[GRASS_LIGHT]); put(out, x + 2, y, p[GRASS_DARK])
        }
        val visible = trees.takeLast(spots.size).map { it to spots[(it.number - 1) % spots.size] }.sortedBy { it.second.row }
        var growingDrawn = false
        for ((tree, spot) in visible) {
            if (spot.row == 2 && !growingDrawn) { drawGrowing(out, p, frame, growing); growingDrawn = true }
            val sprite = TreeSprites.get(tree.species, tree.state, rowSize[spot.row])
            drawTree(out, p, sprite, (w * spot.fx).toInt(), rowBase[spot.row], spot.row, sway(frame, tree.number))
        }
        if (!growingDrawn) drawGrowing(out, p, frame, growing)
        if (p.night > 0.5f) fireflies.forEachIndexed { i, (fx, fy) ->
            if ((frame / 4 + i * 5) % 9 < 4) {
                val x = fx + (3 * sin((frame + i * 13) / 9f)).roundToInt()
                val y = fy + (2 * sin((frame + i * 7) / 13f)).roundToInt()
                blend(out, x, y, 0xFFF4EE9A.toInt(), p.night)
                blend(out, x + 1, y, 0xFFF4EE9A.toInt(), p.night * 0.35f)
            }
        }
    }

    private fun sway(frame: Int, n: Int) = if ((frame / 6 + n * 3) % 5 == 0) 1 else 0

    private fun drawGrowing(out: IntArray, p: ScenePalette, frame: Int, growing: Pair<Species, Double>?) {
        val (species, progress) = growing ?: return
        val sprite = TreeSprites.growing(species, progress)
        drawTree(out, p, sprite, growingX, rowBase[2], 2, if (sprite.height >= 12) sway(frame, 0) else 0)
    }

    private val argb = IdentityHashMap<Sprite, Map<Char, Int>>()

    /** Bottom-centre at (cx, base); the crown (upper 55 %) shifts by [sway] px; night and distance tint. */
    private fun drawTree(out: IntArray, p: ScenePalette, s: Sprite, cx: Int, base: Int, row: Int, sway: Int) {
        val colors = argb.getOrPut(s) { s.palette.mapValues { it.value.toArgb() } }
        val haze = listOf(0.30f, 0.12f, 0f)[row]
        val night = p.night * 0.35f
        val left = cx - s.width / 2
        val top = base - s.height + 1
        val crownRows = (s.height * 0.55f).toInt()
        s.rows.forEachIndexed { y, row ->
            val dx = if (y < crownRows) sway else 0
            row.forEachIndexed { x, ch ->
                val c = colors[ch] ?: return@forEachIndexed
                put(out, left + x + dx, top + y, mix(mix(c, p[MOUNTAIN_NEAR], haze), p[SKY_MID], night))
            }
        }
    }

    private fun sun(out: IntArray, p: ScenePalette) {
        if (p.sunY > 1.2f) return
        val cx = (p.sunX * w).toInt()
        val cy = (p.sunY * horizon).toInt()
        val r = 6
        for (y in cy - r - 5..cy + r + 5) for (x in cx - r - 5..cx + r + 5) {
            val d = kotlin.math.sqrt(((x - cx) * (x - cx) + (y - cy) * (y - cy)).toFloat())
            when {
                d <= r * 0.5f -> put(out, x, y, p[SUN_CORE])
                d <= r -> put(out, x, y, p[SUN])
                d <= r + 5 && threshold(x, y) < (1f - (d - r) / 5f) * 0.6f -> blend(out, x, y, p[SUN], 0.45f)
            }
        }
    }

    private fun moon(out: IntArray, p: ScenePalette) {
        val cx = (w * 0.82f).toInt()
        val cy = (h * 0.37f).toInt() // below the info panel
        val r = 5
        for (y in cy - r..cy + r) for (x in cx - r..cx + r) {
            val dx = x - cx
            val dy = y - cy
            if (dx * dx + dy * dy > r * r) continue
            val shadow = (dx + 3) * (dx + 3) + (dy - 1) * (dy - 1) < r * r // crescent
            if (!shadow) blend(out, x, y, 0xFFEDE6C8.toInt(), p.night)
        }
    }

    /** A drifting band of fog around row [cy]; pixel-dithered, thicker in the morning and at night. */
    private fun fog(out: IntArray, p: ScenePalette, shift: Int, cy: Int, half: Int) {
        if (p.fog < 0.02f) return
        for (y in cy - half..cy + half) {
            if (y !in 0 until h) continue
            val profile = 1f - abs(y - cy).toFloat() / (half + 1)
            for (x in 0 until w) {
                val wave = 0.55f + 0.45f * sin((x + shift / 10f) * 0.09f + y * 0.4f) * sin((x - shift / 25f) * 0.031f)
                val a = p.fog * profile * wave * 1.6f
                val level = floor(a * 3f + threshold(x, y)) / 3f
                if (level > 0f) blend(out, x, y, p[FOG], min(0.75f, level))
            }
        }
    }

    // ---- pixel helpers ----
    private fun put(buf: IntArray, x: Int, y: Int, c: Int) {
        if (x in 0 until w && y in 0 until h) buf[y * w + x] = c
    }

    private fun blend(buf: IntArray, x: Int, y: Int, c: Int, a: Float) {
        if (x in 0 until w && y in 0 until h && a > 0f) buf[y * w + x] = mix(buf[y * w + x], c, min(1f, a))
    }

    private fun overlay(out: IntArray, layer: IntArray) {
        for (i in layer.indices) if (layer[i] != 0) out[i] = layer[i]
    }

    private fun dithered(a: Int, b: Int, frac: Float, x: Int, y: Int): Int {
        val v = frac * 4f
        val lo = v.toInt()
        val level = if (threshold(x, y) < v - lo) lo + 1 else lo
        return mix(a, b, min(4, level) / 4f)
    }

    private val noiseSeed = rnd.nextInt()

    /** Smooth value noise 0..1 on an 8-pixel grid. */
    private fun noise(x: Int, y: Int): Float {
        fun hash(i: Int, j: Int): Float {
            var n = i * 374761393 + j * 668265263 + noiseSeed
            n = (n xor (n ushr 13)) * 1274126177
            return ((n xor (n ushr 16)) and 0xFFFF) / 65535f
        }
        val gx = x / 8f
        val gy = y / 8f
        val ix = floor(gx).toInt()
        val iy = floor(gy).toInt()
        val fx = gx - ix
        val fy = gy - iy
        val top = hash(ix, iy) + (hash(ix + 1, iy) - hash(ix, iy)) * fx
        val bottom = hash(ix, iy + 1) + (hash(ix + 1, iy + 1) - hash(ix, iy + 1)) * fx
        return top + (bottom - top) * fy
    }

    private companion object {
        val BAYER = intArrayOf(0, 8, 2, 10, 12, 4, 14, 6, 3, 11, 1, 9, 15, 7, 13, 5)
        fun threshold(x: Int, y: Int) = (BAYER[(y and 3) * 4 + (x and 3)] + 0.5f) / 16f
    }
}
