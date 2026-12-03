package com.uladzislau.breatheforest.ui.forest

import com.uladzislau.breatheforest.domain.Tree
import com.uladzislau.breatheforest.domain.TreeState

/**
 * Where tree number n stands on the forest meadow, in art pixels. Depends only on n and the meadow
 * width, so a tree never moves when others grow, wither or heal.
 */
object ForestLayout {
    const val COLUMNS = 4
    const val ROW_HEIGHT = 26
    private const val MARGIN = 12
    const val TOP = 34 // the first row's tree tops stay on the meadow
    const val SPRITE = 32

    private fun hash(n: Int, salt: Int): Int {
        var x = n * -0x61c88647 + salt * 0x27d4eb2d
        x = x xor (x ushr 15)
        x *= 0x2c1b3c6d
        return x xor (x ushr 13)
    }

    /** Bottom-centre of tree [number] (1-based) on a meadow [width] art px wide. */
    fun spot(number: Int, width: Int): Pair<Int, Int> {
        val i = number - 1
        val row = i / COLUMNS
        // Odd rows are shifted, so trees stand in a staggered pattern instead of columns.
        val cell = (width - 2 * MARGIN) / COLUMNS.toFloat()
        val col = i % COLUMNS + if (row % 2 == 0) 0.3f else 0.7f
        val x = MARGIN + (cell * col).toInt() + Math.floorMod(hash(number, 1), 9) - 4
        val y = TOP + ROW_HEIGHT * row + Math.floorMod(hash(number, 2), 7) - 3
        return x to y
    }

    /** Meadow height in art px for [count] trees, with an empty row left for the next ones. */
    fun height(count: Int): Int = TOP + ROW_HEIGHT * (count / COLUMNS + 1) + 8

    /** Tree under the tap at art (x, y); front rows win. */
    fun hit(trees: List<Tree>, width: Int, x: Int, y: Int): Tree? = trees.asReversed().firstOrNull {
        val (cx, base) = spot(it.number, width)
        x in cx - 10..cx + 10 && y in base - SPRITE + 4..base
    }

    /** What the tree looked like before its latest change, for the change animation. */
    enum class Change { GROW, HEAL, YELLOW, WITHER }

    fun change(t: Tree): Change = when (t.state) {
        TreeState.HEALTHY -> if (t.stateSince > t.grownAt) Change.HEAL else Change.GROW
        TreeState.SICK -> if (t.stateSince > t.grownAt) Change.YELLOW else Change.GROW
        TreeState.WITHERED -> Change.WITHER
    }

    /** Pixel dissolve order: pixel (x, y) switches to the new look once progress passes this value. */
    fun threshold(x: Int, y: Int): Float = Math.floorMod(hash(x * 64 + y, 3), 1000) / 1000f
}
