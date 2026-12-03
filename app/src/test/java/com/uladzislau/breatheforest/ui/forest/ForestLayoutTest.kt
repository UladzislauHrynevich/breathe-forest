package com.uladzislau.breatheforest.ui.forest

import com.uladzislau.breatheforest.domain.Species
import com.uladzislau.breatheforest.domain.Tree
import com.uladzislau.breatheforest.domain.TreeState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ForestLayoutTest {
    private fun tree(n: Int, state: TreeState = TreeState.HEALTHY, grown: Long = 0, since: Long = grown) =
        Tree(n, Species.OAK, 1, grown, state, since, null)

    @Test fun spotsAreStableAndInsideTheMeadow() {
        for (n in 1..200) {
            val (x, y) = ForestLayout.spot(n, 180)
            assertEquals(x to y, ForestLayout.spot(n, 180))
            assertTrue(x in 10..170)
            assertTrue(y - ForestLayout.SPRITE + 1 >= 0 && y < ForestLayout.height(n))
        }
    }

    @Test fun laterTreesStandLowerByRow() {
        val firstRow = (1..4).maxOf { ForestLayout.spot(it, 180).second }
        val secondRow = (5..8).minOf { ForestLayout.spot(it, 180).second }
        assertTrue(secondRow > firstRow)
    }

    @Test fun tapFindsTheFrontTree() {
        val trees = (1..8).map { tree(it) }
        val (x, y) = ForestLayout.spot(6, 180)
        assertEquals(6, ForestLayout.hit(trees, 180, x, y - 2)?.number)
        assertNull(ForestLayout.hit(trees, 180, x, ForestLayout.height(8) - 1))
    }

    @Test fun changeKinds() {
        assertEquals(ForestLayout.Change.GROW, ForestLayout.change(tree(1, grown = 5)))
        assertEquals(ForestLayout.Change.HEAL, ForestLayout.change(tree(1, grown = 5, since = 9)))
        assertEquals(ForestLayout.Change.YELLOW, ForestLayout.change(tree(1, TreeState.SICK, 5, 9)))
        assertEquals(ForestLayout.Change.GROW, ForestLayout.change(tree(1, TreeState.SICK, 5, 5)))
        assertEquals(ForestLayout.Change.WITHER, ForestLayout.change(tree(1, TreeState.WITHERED, 5, 9)))
    }
}
