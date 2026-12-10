package dev.hien.bitstream.core.designsystem

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ArtworkPaletteTest {
    @Test
    fun dominantColorIsTheActualColorNotJustItsHue() {
        val red = dominantArtworkColor(IntArray(64) { 0xFFFF0000.toInt() })
        assertEquals(0xFFFF0000.toInt(), red)

        val blue = dominantArtworkColor(IntArray(64) { 0xFF0000FF.toInt() })
        assertEquals(0xFF0000FF.toInt(), blue)
    }

    @Test
    fun dominantColorIgnoresGreyAndTransparentPixels() {
        assertNull(dominantArtworkColor(intArrayOf(0xFF808080.toInt(), 0xFF101010.toInt())))
        assertNull(dominantArtworkColor(intArrayOf(0x00FF0000)))
        assertNull(dominantArtworkColor(IntArray(0)))
    }

    @Test
    fun dominantColorFollowsTheChromaWeightedMajority() {
        val pixels = IntArray(64) { index ->
            if (index < 60) 0xFF00FF00.toInt() else 0xFFFF0000.toInt()
        }
        val color = dominantArtworkColor(pixels)!!
        assertTrue((color ushr 8) and 0xFF > (color ushr 16) and 0xFF)
    }

    @Test
    fun mixedArtworkStillProducesAColor() {
        val pixels = IntArray(64) { index ->
            if (index % 2 == 0) 0xFFFF0000.toInt() else 0xFF0000FF.toInt()
        }
        val color = dominantArtworkColor(pixels)
        assertNotNull(color)
    }
}
