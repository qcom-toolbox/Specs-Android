package com.qualcomm_toolbox.specs

import com.qualcomm_toolbox.specs.data.SocNames
import com.qualcomm_toolbox.specs.data.SpecsUpload
import org.junit.Assert.assertEquals
import org.junit.Test

class SpecsUploadTest {

    @Test
    fun jsonMatchesDesktopLayout() {
        val json = SpecsUpload.Payload(
            os = "Android", version = "16", cpu = "MediaTek Dimensity 7300", cores = "8", threads = "8",
            gpu = "Mali G615", vram = "0", ram = "7680", owner = "Enzo", denomination = "Daily \"Phone\"", device = "mobile",
        ).toJson()
        assertEquals(
            "{\"os\": \"Android\", \"version\": \"16\", \"cpu\": \"MediaTek Dimensity 7300\", \"cores\": \"8\", " +
                "\"threads\": \"8\", \"gpu\": \"Mali G615\", \"vram\": \"0\", \"ram\": \"7680\", \"owner\": \"Enzo\", " +
                "\"denomination\": \"Daily \\\"Phone\\\"\", \"device\": \"mobile\"}",
            json,
        )
    }

    @Test
    fun namesAreCleanedLikeDesktop() {
        assertEquals("Mali G615 MC2", SpecsUpload.cleanGpuName("Mali-G615 MC2".replace("-", " ")))
        assertEquals("Adreno 740", SpecsUpload.cleanGpuName("Adreno (TM) 740"))
        assertEquals("Qualcomm Snapdragon 8 Gen 3", SpecsUpload.cleanCpuName("Qualcomm Snapdragon 8 Gen 3"))
        assertEquals("MediaTek MT6878V WZA", SpecsUpload.cleanCpuName("MediaTek MT6878V-WZA (ARMv9) @ 2.5 GHz"))
        assertEquals("Intel Core i7 13700K", SpecsUpload.cleanCpuName("13th Gen Intel(R) Core(TM) i7-13700K"))
        assertEquals("15 QPR1", SpecsUpload.cleanOsVersion("15-QPR1"))
        assertEquals("Specs_Daily_Phone.json", SpecsUpload.suggestedFileName("Daily Phone"))
        assertEquals("Specs_Unnamed.json", SpecsUpload.suggestedFileName(" "))
    }

    @Test
    fun socLookup() {
        assertEquals("MediaTek Dimensity 7300", SocNames.lookup("MT6878"))
        assertEquals("MediaTek Dimensity 7300", SocNames.lookup("mt6878v/wza"))
        assertEquals("Qualcomm Snapdragon 8 Gen 3", SocNames.lookup("SM8650"))
        assertEquals(null, SocNames.lookup("unknown"))
    }
}
