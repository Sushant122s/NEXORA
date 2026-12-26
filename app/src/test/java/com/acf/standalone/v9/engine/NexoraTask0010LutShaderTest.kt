package com.acf.standalone.v9.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class NexoraTask0010LutShaderTest {

    @Test
    fun identity3dCubePacksExactCornerTexels() {
        val cube = """
            TITLE "Identity 2"
            LUT_3D_SIZE 2
            0.0 0.0 0.0
            1.0 0.0 0.0
            0.0 1.0 0.0
            1.0 1.0 0.0
            0.0 0.0 1.0
            1.0 0.0 1.0
            0.0 1.0 1.0
            1.0 1.0 1.0
        """.trimIndent()
        val parsed = NexoraV9LutLoader.parseCubeText(cube).getOrThrow()
        val atlas = NexoraCubeLutAtlasBuilder.buildAtlas(parsed)

        assertEquals(2, atlas.size)
        assertEquals(4, atlas.width)
        assertEquals(2, atlas.height)
        assertEquals(4 * 2 * 4, atlas.rgbaBytes.size)

        fun px(col: Int, row: Int): Triple<Int, Int, Int> {
            val i = (row * atlas.width + col) * 4
            return Triple(
                atlas.rgbaBytes[i].toInt() and 0xFF,
                atlas.rgbaBytes[i + 1].toInt() and 0xFF,
                atlas.rgbaBytes[i + 2].toInt() and 0xFF
            )
        }

        // (r=0,g=0,b=0) -> col=0, row=0
        assertEquals(Triple(0, 0, 0), px(0, 0))
        // (r=1,g=0,b=0) -> col=1, row=0
        assertEquals(Triple(255, 0, 0), px(1, 0))
        // (r=0,g=1,b=1) -> col=z*N+x = 1*2+0=2, row=1
        assertEquals(Triple(0, 255, 255), px(2, 1))
        // (r=1,g=1,b=1) -> col=3, row=1
        assertEquals(Triple(255, 255, 255), px(3, 1))
    }

    @Test
    fun swapRedBlueLutPlacesMappedColorsAtExactSliceCoordinates() {
        val swapCube = """
            TITLE "Swap RB"
            LUT_3D_SIZE 2
            0.0 0.0 0.0
            0.0 0.0 1.0
            0.0 1.0 0.0
            0.0 1.0 1.0
            1.0 0.0 0.0
            1.0 0.0 1.0
            1.0 1.0 0.0
            1.0 1.0 1.0
        """.trimIndent()
        val parsed = NexoraV9LutLoader.parseCubeText(swapCube).getOrThrow()
        val atlas = NexoraCubeLutAtlasBuilder.buildAtlas(parsed)

        // Input pure red (r=1,g=0,b=0) sits at col=1, row=0 and must output pure blue (0,0,255)
        val i = (0 * atlas.width + 1) * 4
        assertEquals(0, atlas.rgbaBytes[i].toInt() and 0xFF)
        assertEquals(0, atlas.rgbaBytes[i + 1].toInt() and 0xFF)
        assertEquals(255, atlas.rgbaBytes[i + 2].toInt() and 0xFF)
    }

    @Test
    fun oneDimensionalLutExpandsSafelyToBoundedAtlas() {
        val lut1d = """
            TITLE "Gamma 1D"
            LUT_1D_SIZE 2
            0.1 0.1 0.1
            0.9 0.9 0.9
        """.trimIndent()
        val parsed = NexoraV9LutLoader.parseCubeText(lut1d).getOrThrow()
        val atlas = NexoraCubeLutAtlasBuilder.buildAtlas(parsed)
        assertTrue(atlas.size in 2..NexoraCubeLutAtlasBuilder.MAX_ATLAS_LUT_SIZE)
        assertEquals(atlas.size * atlas.size * atlas.size * 4, atlas.rgbaBytes.size)
    }
}
