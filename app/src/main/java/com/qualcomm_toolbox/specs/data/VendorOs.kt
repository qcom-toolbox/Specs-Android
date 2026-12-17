package com.qualcomm_toolbox.specs.data

import android.annotation.SuppressLint
import android.os.Build
import java.util.Locale

/** The manufacturer's Android skin, e.g. One UI 6.1, Nothing OS 3.0, HyperOS 2.0. */
data class VendorOs(val name: String, val version: String?) {
    val display: String get() = listOfNotNull(name, version).joinToString(" ")

    companion object {
        /** Reads the skin from system properties (no permission needed). */
        fun detect(): VendorOs {
            val brand = (Build.BRAND + " " + Build.MANUFACTURER).lowercase(Locale.US)

            // Samsung One UI: "60100" -> 6.1, "70000" -> 7.0
            prop("ro.build.version.oneui")?.toIntOrNull()?.let { v ->
                val major = v / 10000; val minor = (v / 100) % 100; val patch = v % 100
                return VendorOs("One UI", "$major.$minor" + if (patch > 0) ".$patch" else "")
            }
            if (brand.contains("samsung")) return VendorOs("One UI", null)

            // Nothing OS: build number like "Spacewar-U2.5-240317-2245" or "Pong-V3.0-250108-1717".
            if (brand.contains("nothing") || brand.contains("cmf")) {
                val v = prop("ro.build.nothing.version") ?: nothingVersion(Build.DISPLAY)
                return VendorOs("Nothing OS", v)
            }

            // Xiaomi HyperOS / MIUI
            prop("ro.mi.os.version.name")?.let { name ->
                val inc = prop("ro.mi.os.version.incremental")
                val v = Regex("OS(\\d+(?:\\.\\d+){0,2})").find(inc ?: name)?.groupValues?.get(1)
                return VendorOs("HyperOS", v ?: name.removePrefix("OS"))
            }
            prop("ro.miui.ui.version.name")?.let { name ->
                val v = Regex("V(\\d+(?:\\.\\d+){0,2})").find(prop("ro.build.version.incremental") ?: name)?.groupValues?.get(1)
                return VendorOs("MIUI", v ?: name.removePrefix("V"))
            }

            // OPPO / OnePlus / realme (ColorOS family)
            val oplus = prop("ro.build.version.oplusrom") ?: prop("ro.build.version.opporom")
            prop("ro.build.version.realmeui")?.let { return VendorOs("realme UI", it.removePrefix("V")) }
            if (oplus != null || brand.contains("oneplus") || brand.contains("oppo")) {
                val name = when {
                    brand.contains("oneplus") -> "OxygenOS"
                    brand.contains("realme") -> "realme UI"
                    else -> "ColorOS"
                }
                val v = prop("ro.oxygen.version")?.takeIf { brand.contains("oneplus") } ?: oplus
                return VendorOs(name, v?.removePrefix("V")?.trimVersion())
            }

            // vivo / iQOO
            prop("ro.vivo.os.name")?.let { name ->
                return VendorOs(if (name.contains("origin", true)) "OriginOS" else "Funtouch OS", prop("ro.vivo.os.version"))
            }

            // Huawei / Honor
            prop("hw_sc.build.platform.version")?.let { return VendorOs("HarmonyOS", it.trimVersion()) }
            prop("ro.build.version.emui")?.let { return VendorOs("EMUI", it.substringAfter("_").trimVersion()) }
            prop("ro.build.version.magic")?.let { return VendorOs("MagicOS", it.substringAfter("_").trimVersion()) }

            // Transsion (Tecno HiOS, Infinix XOS, itel OS)
            prop("ro.tranos.type")?.let { type ->
                val name = when (type.uppercase(Locale.US)) { "HIOS" -> "HiOS"; "XOS" -> "XOS"; else -> type }
                return VendorOs(name, prop("ro.tranos.version")?.trimVersion())
            }

            // Lenovo ZUI, Meizu Flyme
            prop("ro.com.zui.version")?.let { return VendorOs("ZUI", it.trimVersion()) }
            Regex("Flyme\\s*(?:OS\\s*)?([\\d.]+)", RegexOption.IGNORE_CASE).find(Build.DISPLAY)?.let {
                return VendorOs("Flyme", it.groupValues[1].trimVersion())
            }

            // Custom ROMs
            prop("ro.lineage.build.version")?.let { return VendorOs("LineageOS", it) }
            prop("ro.crdroid.build.version")?.let { return VendorOs("crDroid", it) }

            return when {
                brand.contains("google") -> VendorOs("Pixel UI", null)
                brand.contains("motorola") -> VendorOs("Hello UI", null)
                brand.contains("sony") -> VendorOs("Xperia UI", null)
                brand.contains("asus") -> VendorOs("ZenUI", null)
                else -> VendorOs("Android", null)
            }
        }

        /** "Spacewar-U2.5-240317-2245" -> "2.5" (letter = Android release, number = Nothing OS). */
        internal fun nothingVersion(display: String?): String? =
            display?.let { Regex("-[A-Z](\\d+(?:\\.\\d+)+)-").find(it)?.groupValues?.get(1) }

        /** "13.0.0" -> "13.0", "14.0" stays. */
        private fun String.trimVersion(): String {
            val parts = trim().split(".")
            return if (parts.size > 2 && parts.drop(2).all { it == "0" }) parts.take(2).joinToString(".") else trim()
        }

        @SuppressLint("PrivateApi")
        private fun prop(key: String): String? = try {
            val c = Class.forName("android.os.SystemProperties")
            (c.getMethod("get", String::class.java).invoke(null, key) as String).trim().ifBlank { null }
        } catch (e: Throwable) { null }
    }
}
