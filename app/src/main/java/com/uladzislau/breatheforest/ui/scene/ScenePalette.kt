package com.uladzislau.breatheforest.ui.scene

import kotlin.math.roundToInt

enum class DayPhase { DAWN, DAY, SUNSET, NIGHT }

/**
 * Colours and light of the scene at one moment. [c] holds ARGB colours by the index constants below,
 * so two palettes can be blended channel by channel.
 */
class ScenePalette(
    val c: IntArray,
    /** 0..1, how thick the fog is. */
    val fog: Float,
    /** Sun position: x as a fraction of width, y as a fraction of the horizon height (1 = on the horizon). */
    val sunX: Float,
    val sunY: Float,
    /** 0..1: stars, moon, fireflies, night panel. */
    val night: Float,
) {
    operator fun get(i: Int) = c[i]

    companion object {
        const val SKY_TOP = 0
        const val SKY_MID = 1
        const val SKY_LOW = 2
        const val HORIZON = 3
        const val SUN = 4
        const val SUN_CORE = 5
        const val CLOUD = 6
        const val CLOUD_SHADE = 7
        const val MOUNTAIN_FAR = 8
        const val MOUNTAIN_MID = 9
        const val MOUNTAIN_NEAR = 10
        const val FOREST_DARK = 11
        const val FOREST_MID = 12
        const val FOREST_LIGHT = 13
        const val FOG = 14
        const val GRASS_DARK = 15
        const val GRASS_MID = 16
        const val GRASS_LIGHT = 17
        const val ROCK_DARK = 18
        const val ROCK_MID = 19
        const val ROCK_LIGHT = 20
        const val BERRY = 21
        const val PATH = 22
        const val PATH_EDGE = 23
        const val COUNT = 24
    }
}

object ScenePalettes {
    private fun p(fog: Float, sunX: Float, sunY: Float, night: Float, vararg rgb: Long) =
        ScenePalette(IntArray(rgb.size) { (0xFF000000 or rgb[it]).toInt() }, fog, sunX, sunY, night)

    // Order: sky top, mid, low, horizon, sun, sun core, cloud, cloud shade, mountains far/mid/near,
    // forest dark/mid/light, fog, grass dark/mid/light, rock dark/mid/light, berry, path, path edge.
    val DAWN = p(
        0.45f, 0.25f, 0.76f, 0.25f,
        0x5B6A9E, 0xB88AAE, 0xEBA9A4, 0xF8CFA6, 0xFFE6B8, 0xFFF4DC, 0xF4C9C4, 0xD69FB0,
        0xB3A2C2, 0x9488AC, 0x757290, 0x2C3D45, 0x3E584F, 0x5A775B, 0xEBD5D8,
        0x3D5A38, 0x5B7E47, 0x86A25E, 0x6B6872, 0x8E8B94, 0xB5B0B8, 0x3D4C7E, 0xB59A86, 0x93786A,
    )
    val DAY = p(
        0.10f, 0.70f, 0.22f, 0f,
        0x5FA8DC, 0x93C8EA, 0xC2E2F2, 0xE2F1F4, 0xFFF7D8, 0xFFFFF0, 0xFFFFFF, 0xD6E6F1,
        0xA8C6D6, 0x86AEB4, 0x62907E, 0x1E4A2F, 0x2D6A3B, 0x4C8C46, 0xFFFFFF,
        0x4C8A2E, 0x7BB23E, 0xB3D65A, 0x74746C, 0x9A9A90, 0xC4C3B6, 0x35477F, 0xC9AE84, 0xA68A62,
    )
    val SUNSET = p(
        0.30f, 0.40f, 0.74f, 0.10f,
        0x3F4485, 0x9A5C96, 0xE57A5A, 0xF8B868, 0xFFE28A, 0xFFF6CF, 0xF7A27A, 0xB5637E,
        0xB98DAF, 0x8E6E98, 0x5B5279, 0x1C2B2D, 0x2D4639, 0x557044, 0xF2B49A,
        0x3A5629, 0x6C8B35, 0xA8B64C, 0x5E5560, 0x857680, 0xC29A8E, 0x3A3E6C, 0xC48E6E, 0x9A6A55,
    )
    val NIGHT = p(
        0.35f, 0.50f, 1.40f, 1f,
        0x0B1026, 0x151E45, 0x1F2B58, 0x2E3D6E, 0xEDE6C8, 0xFFFBEA, 0x2A3560, 0x1E2850,
        0x2F3B66, 0x232D50, 0x19213D, 0x0D181D, 0x132828, 0x1D3933, 0x5E6E9F,
        0x14261D, 0x1D3727, 0x2B4E34, 0x1E2230, 0x2C3244, 0x465070, 0x1A2140, 0x2E2C3A, 0x24222E,
    )

    fun of(phase: DayPhase) = when (phase) {
        DayPhase.DAWN -> DAWN
        DayPhase.DAY -> DAY
        DayPhase.SUNSET -> SUNSET
        DayPhase.NIGHT -> NIGHT
    }

    /** Minute of day -> palette; blends between these key moments. */
    private val keys = listOf(
        0 to NIGHT, 300 to NIGHT, 390 to DAWN, 540 to DAY,
        1050 to DAY, 1170 to SUNSET, 1290 to NIGHT, 1440 to NIGHT,
    )

    fun at(minuteOfDay: Int): ScenePalette {
        val m = minuteOfDay.coerceIn(0, 1439)
        val i = keys.indexOfLast { it.first <= m }
        val (m0, a) = keys[i]
        val (m1, b) = keys[i + 1]
        return blend(a, b, (m - m0).toFloat() / (m1 - m0))
    }

    fun blend(a: ScenePalette, b: ScenePalette, t: Float): ScenePalette {
        if (t <= 0f || a === b) return a
        if (t >= 1f) return b
        return ScenePalette(
            IntArray(ScenePalette.COUNT) { mix(a.c[it], b.c[it], t) },
            a.fog + (b.fog - a.fog) * t,
            a.sunX + (b.sunX - a.sunX) * t,
            a.sunY + (b.sunY - a.sunY) * t,
            a.night + (b.night - a.night) * t,
        )
    }
}

/** Blends two opaque ARGB colours. */
fun mix(a: Int, b: Int, t: Float): Int {
    fun ch(shift: Int): Int {
        val x = (a shr shift) and 0xFF
        val y = (b shr shift) and 0xFF
        return ((x + (y - x) * t).roundToInt() and 0xFF) shl shift
    }
    return (0xFF shl 24) or ch(16) or ch(8) or ch(0)
}
