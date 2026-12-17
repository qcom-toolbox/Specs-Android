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
}
