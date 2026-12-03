package com.uladzislau.breatheforest.ui.scene

import com.uladzislau.breatheforest.domain.Species
import com.uladzislau.breatheforest.domain.TreeState
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import com.uladzislau.breatheforest.ui.forest.TreeSprites
import org.junit.Test

class ScenePaletteTest {
    @Test fun `every palette has all colours`() {
        DayPhase.entries.forEach { assertEquals(ScenePalette.COUNT, ScenePalettes.of(it).c.size) }
    }

    @Test fun `key moments use the pure phase palettes`() {
        assertArrayEquals(ScenePalettes.DAY.c, ScenePalettes.at(12 * 60).c)
        assertArrayEquals(ScenePalettes.SUNSET.c, ScenePalettes.at(19 * 60 + 30).c)
        assertArrayEquals(ScenePalettes.NIGHT.c, ScenePalettes.at(3 * 60).c)
        assertArrayEquals(ScenePalettes.DAWN.c, ScenePalettes.at(6 * 60 + 30).c)
    }

    @Test fun `transitions blend smoothly`() {
        val mid = ScenePalettes.at(7 * 60 + 45) // halfway dawn -> day
        assertEquals((ScenePalettes.DAWN.fog + ScenePalettes.DAY.fog) / 2, mid.fog, 1e-3f)
        val a = ScenePalettes.DAWN[ScenePalette.SKY_TOP] and 0xFF
        val b = ScenePalettes.DAY[ScenePalette.SKY_TOP] and 0xFF
        assertEquals((a + b) / 2.0, (mid[ScenePalette.SKY_TOP] and 0xFF).toDouble(), 1.0)
        assertSame(ScenePalettes.NIGHT, ScenePalettes.at(23 * 60))
    }

    @Test fun `mix keeps colours opaque`() {
        assertEquals(0xFF808080.toInt(), mix(0xFF000000.toInt(), 0xFFFFFFFF.toInt(), 0.5f))
    }
}

class GrowingTreeTest {
    @Test fun `seed, sprout, then the tree grows steadily to full size`() {
        assertSame(TreeSprites.seed, TreeSprites.growing(Species.OAK, 0.0))
        assertSame(TreeSprites.sprout, TreeSprites.growing(Species.OAK, 0.2))
        val heights = (25..100).map { TreeSprites.growing(Species.OAK, it / 100.0).height }
        assertEquals(12, heights.first())
        assertEquals(32, heights.last())
        assertTrue(heights.zipWithNext().all { (a, b) -> b - a in 0..2 })
    }
}

class ForestSceneRendererTest {
    private val trees = (1..12).map { SceneTree(it, Species.entries[it % 5], TreeState.entries[it % 3]) }

    private fun render(r: ForestSceneRenderer, frame: Int, p: ScenePalette = ScenePalettes.SUNSET) =
        IntArray(r.w * r.h).also { r.render(it, frame, p, trees, 12, Species.OAK to 0.5) }

    @Test fun `no tree stands on the path`() {
        for ((w, h) in listOf(180 to 400, 180 to 330, 200 to 450)) assertFalse("$w×$h", ForestSceneRenderer(w, h).treeOnPath())
    }

    @Test fun `same seed gives the same scene`() {
        assertArrayEquals(render(ForestSceneRenderer(180, 400), 7), render(ForestSceneRenderer(180, 400), 7))
    }

    @Test fun `scene moves between frames but stays opaque`() {
        val r = ForestSceneRenderer(180, 400)
        val a = render(r, 0)
        val b = render(r, 300)
        assertFalse(a.contentEquals(b))
        assertTrue(a.all { it ushr 24 == 0xFF })
    }

    @Test fun `hill forest fills up with my trees`() {
        val r = ForestSceneRenderer(180, 400)
        assertTrue(r.hillTreesFor(0) < r.hillTreesFor(20))
        assertEquals(r.hillTreesFor(40), r.hillTreesFor(100))
    }
}
