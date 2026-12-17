package com.qualcomm_toolbox.specs

import com.qualcomm_toolbox.specs.ui.dashboard.Block
import com.qualcomm_toolbox.specs.ui.dashboard.BlockSize
import com.qualcomm_toolbox.specs.ui.dashboard.BlockType
import com.qualcomm_toolbox.specs.ui.dashboard.Cell
import com.qualcomm_toolbox.specs.ui.dashboard.pack
import org.junit.Assert.assertEquals
import org.junit.Test

class DashboardPackTest {
    @Test
    fun smallBlocksFillTheGapNextToATallOne() {
        val wide = Block(BlockType.Hero, BlockSize.Medium)
        val tall = Block(BlockType.PhonePicture, BlockSize.Tall)
        val a = Block(BlockType.BrandLogo, BlockSize.Small)
        val b = Block(BlockType.Battery, BlockSize.Small)
        val c = Block(BlockType.Gpu, BlockSize.Small)
        val p = pack(listOf(wide, tall, a, b, c))
        assertEquals(Cell(0, 0), p[wide.id])
        assertEquals(Cell(0, 1), p[tall.id])
        assertEquals(Cell(2, 1), p[a.id]) // right of the tall block
        assertEquals(Cell(2, 2), p[b.id]) // still right of the tall block
        assertEquals(Cell(0, 3), p[c.id]) // next free row
    }

    @Test
    fun freeSizesAndLegacyNames() {
        assertEquals(BlockSize(3, 2), BlockSize.parse("3x2"))
        assertEquals(BlockSize(4, 4), BlockSize.parse("9x9")) // clamped to the grid
        assertEquals(BlockSize.Tall, BlockSize.parse("Tall")) // layouts saved by build-14
        val big = Block(BlockType.Cpu, BlockSize(3, 1))
        val one = Block(BlockType.Gpu, BlockSize(1, 1))
        val p = pack(listOf(big, one))
        assertEquals(Cell(3, 0), p[one.id]) // a 1-column block fills the gap next to a 3-column one
    }
}
