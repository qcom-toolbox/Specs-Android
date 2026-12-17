package com.qualcomm_toolbox.specs

import com.qualcomm_toolbox.specs.data.VendorOs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class VendorOsTest {
    @Test
    fun nothingBuildNumbers() {
        assertEquals("2.5", VendorOs.nothingVersion("Spacewar-U2.5-240317-2245"))
        assertEquals("2.6", VendorOs.nothingVersion("Pong-U2.6-241016-1700"))
        assertEquals("3.0", VendorOs.nothingVersion("Pong-V3.0-250108-1717"))
        assertEquals("2.5.3", VendorOs.nothingVersion("Spacewar-U2.5.3-240301-1852-EEA"))
        assertNull(VendorOs.nothingVersion("UP1A.231005.007"))
    }

    @Test
    fun display() {
        assertEquals("One UI 6.1", VendorOs("One UI", "6.1").display)
        assertEquals("Pixel UI", VendorOs("Pixel UI", null).display)
    }
}
