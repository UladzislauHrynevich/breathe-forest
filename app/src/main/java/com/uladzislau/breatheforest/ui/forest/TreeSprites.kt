package com.uladzislau.breatheforest.ui.forest

import androidx.compose.ui.graphics.Color
import com.uladzislau.breatheforest.domain.Species
import com.uladzislau.breatheforest.domain.TreeState
import com.uladzislau.breatheforest.ui.pixel.Sprite
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * 32×32 tree sprites. Each species is two layers built from simple shapes in code:
 * wood (trunk + branches) and leaves. The three states reuse them:
 * healthy = green leaves over wood; sick = autumn leaves, crown drooped 1 px, fallen leaves;
 * withered = bare grey wood only. A dark outline is added around the final shape.
 */
object TreeSprites {
    // T trunk, S trunk shade, B branch, W birch bark, K birch mark,
    // H/L/D leaf highlight/mid/dark, F fallen leaf, O outline.
    private val wood = mapOf('T' to Color(0xFF8A5A35), 'S' to Color(0xFF5E3B22), 'B' to Color(0xFF8A5A35), 'W' to Color(0xFFEDE8DA), 'K' to Color(0xFF3A3530))
    private val dryWood = mapOf('T' to Color(0xFF8C8273), 'S' to Color(0xFF5F574C), 'B' to Color(0xFF8C8273), 'W' to Color(0xFFB9B2A5), 'K' to Color(0xFF5F574C))
    private val outline = mapOf('O' to Color(0xFF2E2A24))
    private val autumn = mapOf('H' to Color(0xFFF2C14E), 'L' to Color(0xFFD9902F), 'D' to Color(0xFFA85E26), 'F' to Color(0xFFD9902F))

    private fun greens(h: Long, l: Long, d: Long) = mapOf('H' to Color(h), 'L' to Color(l), 'D' to Color(d))
    private val leaves = mapOf(
        Species.OAK to greens(0xFF9CCB5E, 0xFF5E9C3A, 0xFF3B6B2A),
        Species.SPRUCE to greens(0xFF6FAE62, 0xFF3C7A46, 0xFF26553A),
        Species.PINE to greens(0xFF86B96C, 0xFF4E8A4E, 0xFF2F5E3A),
        Species.BIRCH to greens(0xFFB9D96A, 0xFF7FB24A, 0xFF507F35),
        Species.MAPLE to greens(0xFFA6C95A, 0xFF6E9E36, 0xFF4A7228),
    )

    /**
     * An n×n pixel grid. Shapes are given in 32×32 coordinates and scaled to n,
     * so the same tree can be drawn at 16, 24 or 32 pixels.
     */
    private class Layer(val n: Int) {
        val a = Array(n) { CharArray(n) { '.' } }
        private val f = n / 32f
        operator fun get(x: Int, y: Int) = if (x in 0 until n && y in 0 until n) a[y][x] else '.'
        fun put(x: Int, y: Int, c: Char) {
            if (x in 0 until n && y in 0 until n) a[y][x] = c
        }

        /** A single pixel given in 32-space. */
        fun mark(x: Int, y: Int, c: Char) = put((x * f).toInt(), (y * f).toInt(), c)

        fun rect(x0: Int, y0: Int, x1: Int, y1: Int, c: Char) {
            val ax = (x0 * f).toInt()
            val ay = (y0 * f).toInt()
            for (y in ay..max(ay, ((y1 + 1) * f).toInt() - 1)) for (x in ax..max(ax, ((x1 + 1) * f).toInt() - 1)) put(x, y, c)
        }

        fun line(x0: Int, y0: Int, x1: Int, y1: Int, c: Char) {
            val ax = (x0 * f).roundToInt()
            val ay = (y0 * f).roundToInt()
            val bx = (x1 * f).roundToInt()
            val by = (y1 * f).roundToInt()
            val steps = max(abs(bx - ax), abs(by - ay))
            for (i in 0..steps) {
                val t = if (steps == 0) 0f else i.toFloat() / steps
                put((ax + (bx - ax) * t).roundToInt(), (ay + (by - ay) * t).roundToInt(), c)
            }
        }

        /** Leafy ellipse lit from the top-left, with a little texture. */
        fun blob(cx: Int, cy: Int, rx: Int, ry: Int) {
            val fx = (cx + 0.5f) * f
            val fy = (cy + 0.5f) * f
            val frx = max(1f, rx * f)
            val fry = max(1f, ry * f)
            for (y in (fy - fry).toInt() - 1..(fy + fry).toInt() + 1) for (x in (fx - frx).toInt() - 1..(fx + frx).toInt() + 1) {
                val dx = (x + 0.5f - fx) / frx
                val dy = (y + 0.5f - fy) / fry
                if (dx * dx + dy * dy <= 1.05f) put(x, y, shade(x, y, dx * 0.6f + dy * 0.8f))
            }
        }

        /** Spruce tier: a triangle from apex row [top] to [bottom] with half-width [hw] at the bottom. */
        fun tier(cx: Int, top: Int, bottom: Int, hw: Int) {
            val c = (cx * f).roundToInt()
            val t = (top * f).toInt()
            val b = max(t + 1, (bottom * f).toInt())
            for (y in t..b) {
                val w = ((y - t + 1).toFloat() / (b - t + 1) * hw * f).roundToInt()
                for (x in c - w..c + w) {
                    val dx = if (w == 0) 0f else (x - c).toFloat() / w
                    put(x, y, shade(x, y, dx * 0.7f + (y - t).toFloat() / (b - t) * 0.6f - 0.2f))
                }
            }
        }

        private fun shade(x: Int, y: Int, s: Float): Char {
            val base = when {
                s < -0.45f -> 'H'
                s > 0.35f -> 'D'
                else -> 'L'
            }
            return when {
                base == 'L' && (x * 7 + y * 13) % 11 == 0 -> 'D'
                base == 'L' && (x + y * 3) % 9 == 0 -> 'H'
                else -> base
            }
        }
    }

    private class Shape(val wood: Layer, val leaves: Layer)

    private fun shape(species: Species, n: Int): Shape {
        val w = Layer(n)
        val l = Layer(n)
        when (species) {
            Species.OAK -> {
                w.rect(14, 19, 17, 31, 'T'); w.rect(17, 19, 17, 31, 'S'); w.rect(12, 30, 19, 31, 'T')
                w.line(14, 21, 8, 14, 'B'); w.line(17, 20, 24, 13, 'B'); w.line(15, 19, 15, 6, 'B'); w.line(16, 17, 20, 9, 'B')
                l.blob(16, 12, 11, 8); l.blob(8, 15, 6, 5); l.blob(24, 15, 6, 5); l.blob(16, 6, 7, 5)
            }
            Species.SPRUCE -> {
                w.rect(15, 26, 16, 31, 'T'); w.rect(16, 26, 16, 31, 'S'); w.line(15, 26, 15, 2, 'B')
                for (y in listOf(10, 16, 22)) { w.line(15, y, 10, y + 2, 'B'); w.line(16, y, 20, y + 2, 'B') }
                l.tier(15, 1, 9, 4); l.tier(15, 6, 15, 7); l.tier(15, 11, 21, 10); l.tier(15, 16, 27, 13)
            }
            Species.PINE -> {
                w.rect(15, 10, 16, 31, 'T'); w.rect(16, 10, 16, 31, 'S'); w.rect(14, 30, 17, 31, 'T')
                w.line(15, 15, 9, 11, 'B'); w.line(16, 12, 22, 8, 'B'); w.line(16, 17, 21, 15, 'B'); w.line(15, 8, 15, 3, 'B')
                l.blob(11, 12, 7, 3); l.blob(21, 9, 7, 3); l.blob(16, 5, 6, 3); l.blob(20, 15, 5, 2)
            }
            Species.BIRCH -> {
                w.rect(15, 12, 16, 31, 'W')
                for ((y, x) in listOf(14 to 15, 17 to 16, 21 to 15, 24 to 16, 28 to 15)) w.mark(x, y, 'K')
                w.line(15, 18, 10, 13, 'B'); w.line(16, 16, 21, 11, 'B'); w.line(15, 12, 15, 3, 'B')
                l.blob(16, 10, 7, 9); l.blob(11, 15, 4, 4); l.blob(21, 14, 4, 4)
            }
            Species.MAPLE -> {
                w.rect(15, 20, 16, 31, 'T'); w.rect(16, 20, 16, 31, 'S'); w.rect(14, 30, 17, 31, 'T')
                w.line(15, 21, 9, 13, 'B'); w.line(16, 21, 23, 13, 'B'); w.line(15, 20, 15, 5, 'B')
                l.blob(16, 12, 10, 8); l.blob(8, 9, 4, 4); l.blob(24, 9, 4, 4); l.blob(16, 3, 4, 3)
            }
        }
        return Shape(w, l)
    }

    private fun compose(species: Species, state: TreeState, n: Int): Sprite {
        val s = shape(species, n)
        val out = Layer(n)
        for (y in 0 until n) for (x in 0 until n) out.put(x, y, s.wood[x, y])
        when (state) {
            TreeState.HEALTHY -> copyLeaves(s.leaves, out, dy = 0)
            TreeState.SICK -> {
                copyLeaves(s.leaves, out, dy = 1)
                for ((x, y) in listOf(8 to 31, 11 to 30, 20 to 31, 23 to 30, 25 to 31)) out.mark(x, y, 'F')
            }
            TreeState.WITHERED -> Unit
        }
        // Outline: every empty pixel touching the shape.
        val rows = Array(n) { y ->
            CharArray(n) { x ->
                val c = out[x, y]
                if (c != '.') c
                else if (listOf(out[x - 1, y], out[x + 1, y], out[x, y - 1], out[x, y + 1]).any { it != '.' }) 'O'
                else '.'
            }.concatToString()
        }
        val palette = outline + when (state) {
            TreeState.HEALTHY -> wood + leaves.getValue(species)
            TreeState.SICK -> wood + autumn
            TreeState.WITHERED -> dryWood
        }
        return Sprite(rows.toList(), palette)
    }

    private fun copyLeaves(leaves: Layer, out: Layer, dy: Int) {
        for (y in 0 until out.n) for (x in 0 until out.n) leaves[x, y - dy].takeIf { it != '.' }?.let { out.put(x, y, it) }
    }

    private val cache = HashMap<Triple<Species, TreeState, Int>, Sprite>()

    /** [size]: 32 for the forest screen and near trees, 24 and 16 for trees further away. */
    fun get(species: Species, state: TreeState, size: Int = 32): Sprite =
        cache.getOrPut(Triple(species, state, size)) { compose(species, state, size) }

    /**
     * The next tree at [progress] 0..1: a seed, a sprout, then the species growing smoothly
     * from 12 to 32 px (2 px steps), so at 100 % it is the size of a grown tree in the near row.
     */
    fun growing(species: Species, progress: Double): Sprite = when {
        progress < 0.10 -> seed
        progress < 0.25 -> sprout
        else -> get(species, TreeState.HEALTHY, 12 + 2 * ((progress.coerceAtMost(1.0) - 0.25) / 0.75 * 10).roundToInt())
    }

    /** A mound of earth with a seed: the next tree before it sprouts. */
    val seed: Sprite = Sprite(
        listOf(
            "....OO....",
            "...OLHO...",
            ".OOSOOSOO.",
            "OSTTSTTTSO",
        ),
        outline + wood + leaves.getValue(Species.OAK),
    )

    /** The next tree, just sprouted. */
    val sprout: Sprite = Sprite(
        listOf(
            "..OOO...OOO..",
            ".OHHHO.OHHHO.",
            "OHHHHLOOLHHHO",
            ".OHLLDTODLLO.",
            "..OOO.T.OOO..",
            ".....OTO.....",
            ".....OTO.....",
            "....OOTOO....",
        ),
        outline + wood + leaves.getValue(Species.OAK),
    )
}
