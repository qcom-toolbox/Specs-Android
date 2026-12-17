package com.qualcomm_toolbox.specs.data

import java.util.Locale

/** Maps SoC model codes (Build.SOC_MODEL / Build.BOARD / Build.HARDWARE) to marketing names. */
object SocNames {

    private val names = mapOf(
        // Qualcomm Snapdragon
        "SM8850" to "Qualcomm Snapdragon 8 Elite Gen 5",
        "SM8750" to "Qualcomm Snapdragon 8 Elite",
        "SM8735" to "Qualcomm Snapdragon 8s Gen 4",
        "SM8650" to "Qualcomm Snapdragon 8 Gen 3",
        "SM8635" to "Qualcomm Snapdragon 8s Gen 3",
        "SM8550" to "Qualcomm Snapdragon 8 Gen 2",
        "SM8475" to "Qualcomm Snapdragon 8+ Gen 1",
        "SM8450" to "Qualcomm Snapdragon 8 Gen 1",
        "SM8350" to "Qualcomm Snapdragon 888",
        "SM8250" to "Qualcomm Snapdragon 865",
        "SM8150" to "Qualcomm Snapdragon 855",
        "SDM845" to "Qualcomm Snapdragon 845",
        "MSM8998" to "Qualcomm Snapdragon 835",
        "MSM8996" to "Qualcomm Snapdragon 820",
        "SM7750" to "Qualcomm Snapdragon 7 Gen 4",
        "SM7675" to "Qualcomm Snapdragon 7+ Gen 3",
        "SM7635" to "Qualcomm Snapdragon 7s Gen 3",
        "SM7550" to "Qualcomm Snapdragon 7 Gen 3",
        "SM7475" to "Qualcomm Snapdragon 7+ Gen 2",
        "SM7435" to "Qualcomm Snapdragon 7s Gen 2",
        "SM7450" to "Qualcomm Snapdragon 7 Gen 1",
        "SM7325" to "Qualcomm Snapdragon 778G",
        "SM7250" to "Qualcomm Snapdragon 765G",
        "SM7150" to "Qualcomm Snapdragon 730",
        "SM6650" to "Qualcomm Snapdragon 6 Gen 4",
        "SM6475" to "Qualcomm Snapdragon 6 Gen 3",
        "SM6450" to "Qualcomm Snapdragon 6 Gen 1",
        "SM6375" to "Qualcomm Snapdragon 695",
        "SM6225" to "Qualcomm Snapdragon 680",
        "SM6115" to "Qualcomm Snapdragon 662",
        "SM4450" to "Qualcomm Snapdragon 4 Gen 2",
        "SM4375" to "Qualcomm Snapdragon 4 Gen 1",
        "SDM660" to "Qualcomm Snapdragon 660",
        "SDM636" to "Qualcomm Snapdragon 636",
        "MSM8953" to "Qualcomm Snapdragon 625",
        // MediaTek Dimensity / Helio
        "MT6993" to "MediaTek Dimensity 9500",
        "MT6991" to "MediaTek Dimensity 9400",
        "MT6989" to "MediaTek Dimensity 9300",
        "MT6985" to "MediaTek Dimensity 9200",
        "MT6983" to "MediaTek Dimensity 9000",
        "MT6899" to "MediaTek Dimensity 8450",
        "MT6897" to "MediaTek Dimensity 8300",
        "MT6896" to "MediaTek Dimensity 8200",
        "MT6895" to "MediaTek Dimensity 8100",
        "MT6893" to "MediaTek Dimensity 1200",
        "MT6891" to "MediaTek Dimensity 1100",
        "MT6889" to "MediaTek Dimensity 1000",
        "MT6886" to "MediaTek Dimensity 7200",
        "MT6878" to "MediaTek Dimensity 7300",
        "MT6879" to "MediaTek Dimensity 920",
        "MT6877" to "MediaTek Dimensity 900",
        "MT6878V" to "MediaTek Dimensity 7300",
        "MT6855" to "MediaTek Dimensity 7020",
        "MT6853" to "MediaTek Dimensity 720",
        "MT6835" to "MediaTek Dimensity 6100+",
        "MT6833" to "MediaTek Dimensity 700",
        "MT6789" to "MediaTek Helio G99",
        "MT6785" to "MediaTek Helio G90T",
        "MT6781" to "MediaTek Helio G96",
        "MT6769" to "MediaTek Helio G85",
        "MT6768" to "MediaTek Helio P65",
        "MT6765" to "MediaTek Helio P35",
        "MT6762" to "MediaTek Helio P22",
        // Google Tensor
        "GS101" to "Google Tensor",
        "GS201" to "Google Tensor G2",
        "ZUMA" to "Google Tensor G3",
        "ZUMAPRO" to "Google Tensor G4",
        "LAGUNA" to "Google Tensor G5",
        // Samsung Exynos
        "S5E9955" to "Samsung Exynos 2500",
        "S5E9945" to "Samsung Exynos 2400",
        "S5E9925" to "Samsung Exynos 2200",
        "S5E8845" to "Samsung Exynos 1480",
        "S5E8835" to "Samsung Exynos 1380",
        "S5E8825" to "Samsung Exynos 1280",
    )

    fun lookup(code: String?): String? {
        if (code.isNullOrBlank()) return null
        val c = code.trim().uppercase(Locale.US)
        names[c]?.let { return it }
        // Match the leading code, e.g. "MT6878V/WZA" or "SM8650-AB".
        val head = Regex("^[A-Z]+\\d+[A-Z]?").find(c)?.value ?: return null
        return names[head] ?: names[head.dropLastWhile { it.isLetter() }]
    }

    fun prettyVendor(raw: String?): String = when (raw?.trim()?.uppercase(Locale.US)) {
        null, "", "UNKNOWN" -> ""
        "QTI", "QCOM", "QUALCOMM" -> "Qualcomm"
        "MEDIATEK", "MTK" -> "MediaTek"
        "GOOGLE" -> "Google"
        "SAMSUNG" -> "Samsung"
        else -> raw.trim()
    }
}
