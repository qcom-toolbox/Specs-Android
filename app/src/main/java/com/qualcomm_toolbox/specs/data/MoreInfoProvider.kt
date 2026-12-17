package com.qualcomm_toolbox.specs.data

import android.annotation.SuppressLint
import android.app.ActivityManager
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.ImageFormat
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.hardware.camera2.CameraMetadata
import android.media.MediaCodecList
import android.media.MediaDrm
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.wifi.ScanResult
import android.net.wifi.WifiManager
import android.nfc.NfcAdapter
import android.os.Build
import android.os.SystemClock
import android.telephony.TelephonyManager
import android.view.Display
import android.view.WindowManager
import java.io.File
import java.text.DateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import java.util.UUID
import kotlin.math.roundToInt
import kotlin.math.sqrt

data class CameraInfo(val title: String, val details: Map<String, String>)

data class CodecSupport(val mime: String, val label: String, val decode: String, val encode: String)

/** Everything beyond the basics: display, cameras, connectivity, features, codecs, DRM… */
class MoreInfoProvider(private val context: Context) {

    // ------------------------------------------------------------------ CPU micro-architecture

    /** e.g. "1× Cortex-A78 + 3× Cortex-A78 + 4× Cortex-A55" from /proc/cpuinfo "CPU part". */
    fun getCoreTypes(): List<String> {
        val lines = try { File("/proc/cpuinfo").readLines() } catch (e: Exception) { return emptyList() }
        val parts = mutableListOf<Pair<String?, String?>>() // implementer, part
        var impl: String? = null
        var part: String? = null
        for (l in lines) {
            val key = l.substringBefore(":").trim()
            val value = l.substringAfter(":", "").trim()
            when (key) {
                "processor" -> { if (part != null) parts += impl to part; impl = null; part = null }
                "CPU implementer" -> impl = value
                "CPU part" -> part = value
            }
        }
        if (part != null) parts += impl to part
        if (parts.isEmpty()) return emptyList()
        return parts.groupBy { coreName(it.first, it.second) }
            .map { (name, list) -> "${list.size}× $name" }
    }

    private fun coreName(implementer: String?, part: String?): String {
        val p = part?.lowercase(Locale.US)?.removePrefix("0x")?.toIntOrNull(16) ?: return "Unknown core"
        val i = implementer?.lowercase(Locale.US)?.removePrefix("0x")?.toIntOrNull(16)
        if (i == 0x41) {
            ARM_PARTS[p]?.let { return it }
        }
        if (i == 0x51) {
            QCOM_PARTS[p]?.let { return it }
        }
        return String.format(Locale.US, "Core 0x%03x", p)
    }

    fun getCpuDetails(): Map<String, String> {
        val info = linkedMapOf<String, String>()
        val types = getCoreTypes()
        if (types.isNotEmpty()) info["Core Types"] = types.joinToString("\n")
        readText("/sys/devices/system/cpu/cpu0/cpufreq/scaling_governor")?.let { info["Governor"] = it }
        readText("/sys/devices/system/cpu/cpu0/cpufreq/scaling_driver")?.let { info["Scaling Driver"] = it }
        try {
            val l = File("/proc/cpuinfo").readLines()
            l.firstOrNull { it.startsWith("CPU architecture") }?.substringAfter(":")?.trim()?.let { info["ARM Version"] = "ARMv$it" }
            l.firstOrNull { it.startsWith("Features") }?.substringAfter(":")?.trim()?.let {
                val f = it.split(" ").filter { s -> s.isNotBlank() }
                info["Instruction Sets"] = f.filter { s -> s in NOTABLE_FEATURES }.joinToString(", ").ifEmpty { "—" }
                info["CPU Features"] = f.size.toString()
            }
        } catch (e: Exception) { }
        return info
    }

    // ------------------------------------------------------------------ Memory

    fun getMemoryDetails(): Map<String, String> {
        val info = linkedMapOf<String, String>()
        val mem = try {
            File("/proc/meminfo").readLines().associate {
                it.substringBefore(":").trim() to (it.substringAfter(":").trim().substringBefore(" ").toLongOrNull() ?: 0L) * 1024
            }
        } catch (e: Exception) { emptyMap() }
        fun put(label: String, key: String) { mem[key]?.takeIf { it > 0 }?.let { info[label] = HardwareProvider.formatBytes(it) } }
        put("Total", "MemTotal")
        put("Available", "MemAvailable")
        put("Free", "MemFree")
        put("Cached", "Cached")
        put("Buffers", "Buffers")
        put("Swap / zRAM Total", "SwapTotal")
        put("Swap / zRAM Free", "SwapFree")
        readText("/sys/block/zram0/comp_algorithm")?.let { raw ->
            Regex("\\[(\\w+)]").find(raw)?.groupValues?.get(1)?.let { info["zRAM Algorithm"] = it }
        }
        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        info["App Heap Limit"] = "${am.memoryClass} MB (large: ${am.largeMemoryClass} MB)"
        info["Low RAM Device"] = if (am.isLowRamDevice) "Yes" else "No"
        val am2 = ActivityManager.MemoryInfo().also { am.getMemoryInfo(it) }
        info["Low Memory Threshold"] = HardwareProvider.formatBytes(am2.threshold)
        return info
    }

    fun getStorageDetails(): Map<String, String> {
        val info = linkedMapOf<String, String>()
        try {
            File("/proc/mounts").readLines().map { it.split(" ") }.firstOrNull { it.size > 2 && it[1] == "/data" }?.let {
                info["/data File System"] = it[2]
            }
        } catch (e: Exception) { }
        val dirs = context.getExternalFilesDirs(null)
        info["Storage Volumes"] = dirs.size.toString()
        info["SD Card"] = if (dirs.size > 1 && dirs[1] != null) "Present" else "None"
        val ufs = listOf("/sys/devices/platform/soc/1d84000.ufshc/health_descriptor/life_time_estimation_a")
        ufs.firstNotNullOfOrNull { readText(it) }?.let { info["UFS Wear"] = it }
        info["Storage Type"] = when {
            File("/sys/class/ufs").exists() || File("/dev/block/by-name").exists() && File("/sys/bus/platform/drivers/ufshcd").exists() -> "UFS"
            File("/sys/class/mmc_host/mmc0").exists() -> "eMMC"
            else -> "Unknown"
        }
        return info
    }

    // ------------------------------------------------------------------ Display

    @Suppress("DEPRECATION")
    fun getDisplayInfo(): Map<String, String> {
        val info = linkedMapOf<String, String>()
        val display = (context.getSystemService(Context.WINDOW_SERVICE) as WindowManager).defaultDisplay
        val mode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) display.mode else null
        val metrics = android.util.DisplayMetrics().also { display.getRealMetrics(it) }
        info["Resolution"] = "${mode?.physicalWidth ?: metrics.widthPixels} × ${mode?.physicalHeight ?: metrics.heightPixels}"
        val inches = sqrt(
            (metrics.widthPixels / metrics.xdpi).toDouble().let { it * it } +
                (metrics.heightPixels / metrics.ydpi).toDouble().let { it * it }
        )
        info["Diagonal"] = String.format(Locale.US, "%.2f\" (%.1f cm)", inches, inches * 2.54)
        info["Pixel Density"] = "${((metrics.xdpi + metrics.ydpi) / 2).roundToInt()} ppi (${metrics.densityDpi} dpi, ${densityBucket(metrics.densityDpi)})"
        val g = gcd(metrics.widthPixels, metrics.heightPixels)
        if (g > 0) info["Aspect Ratio"] = "${maxOf(metrics.widthPixels, metrics.heightPixels) / g}:${minOf(metrics.widthPixels, metrics.heightPixels) / g}"
        info["Current Refresh Rate"] = String.format(Locale.US, "%.0f Hz", display.refreshRate)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            val rates = display.supportedModes.map { it.refreshRate.roundToInt() }.distinct().sorted()
            info["Supported Refresh Rates"] = rates.joinToString(", ") { "$it Hz" }
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            val hdr = display.hdrCapabilities?.supportedHdrTypes?.map {
                when (it) {
                    Display.HdrCapabilities.HDR_TYPE_DOLBY_VISION -> "Dolby Vision"
                    Display.HdrCapabilities.HDR_TYPE_HDR10 -> "HDR10"
                    Display.HdrCapabilities.HDR_TYPE_HLG -> "HLG"
                    4 -> "HDR10+"
                    else -> "Type $it"
                }
            }.orEmpty()
            info["HDR"] = hdr.joinToString(", ").ifEmpty { "Not supported" }
            display.hdrCapabilities?.desiredMaxLuminance?.takeIf { it > 0 }?.let {
                info["Peak Brightness (HDR)"] = "${it.roundToInt()} nits"
            }
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            info["Wide Color Gamut"] = if (display.isWideColorGamut) "Yes" else "No"
        }
        val fontScale = context.resources.configuration.fontScale
        info["Font Scale"] = String.format(Locale.US, "%.2f×", fontScale)
        return info
    }

    private fun densityBucket(dpi: Int) = when {
        dpi <= 120 -> "ldpi"
        dpi <= 160 -> "mdpi"
        dpi <= 240 -> "hdpi"
        dpi <= 320 -> "xhdpi"
        dpi <= 480 -> "xxhdpi"
        else -> "xxxhdpi"
    }

    private tailrec fun gcd(a: Int, b: Int): Int = if (b == 0) a else gcd(b, a % b)

    // ------------------------------------------------------------------ Cameras

    fun getCameras(): List<CameraInfo> {
        val cm = context.getSystemService(Context.CAMERA_SERVICE) as? CameraManager ?: return emptyList()
        return try {
            cm.cameraIdList.mapNotNull { id ->
                try {
                    val c = cm.getCameraCharacteristics(id)
                    val facing = when (c.get(CameraCharacteristics.LENS_FACING)) {
                        CameraMetadata.LENS_FACING_FRONT -> "Front"
                        CameraMetadata.LENS_FACING_BACK -> "Back"
                        else -> "External"
                    }
                    val d = linkedMapOf<String, String>()
                    val px = c.get(CameraCharacteristics.SENSOR_INFO_PIXEL_ARRAY_SIZE)
                    val mp = px?.let { it.width.toLong() * it.height / 1_000_000.0 }
                    if (px != null) d["Resolution"] = String.format(Locale.US, "%.1f MP (%d × %d)", mp, px.width, px.height)
                    c.get(CameraCharacteristics.SENSOR_INFO_PHYSICAL_SIZE)?.let {
                        d["Sensor Size"] = String.format(Locale.US, "%.2f × %.2f mm", it.width, it.height)
                        // 35 mm equivalent focal length uses the sensor diagonal (43.27 mm for full frame).
                        val diag = sqrt((it.width * it.width + it.height * it.height).toDouble())
                        c.get(CameraCharacteristics.LENS_INFO_AVAILABLE_FOCAL_LENGTHS)?.firstOrNull()?.let { f ->
                            d["Focal Length"] = String.format(Locale.US, "%.2f mm (≈%d mm eq.)", f, (f * 43.27 / diag).roundToInt())
                        }
                    }
                    c.get(CameraCharacteristics.LENS_INFO_AVAILABLE_APERTURES)?.let { a ->
                        d["Aperture"] = a.joinToString(", ") { String.format(Locale.US, "f/%.2f", it) }
                    }
                    if (px != null && c.get(CameraCharacteristics.SENSOR_INFO_PHYSICAL_SIZE) != null) {
                        val s = c.get(CameraCharacteristics.SENSOR_INFO_PHYSICAL_SIZE)!!
                        d["Pixel Size"] = String.format(Locale.US, "%.2f µm", s.width / px.width * 1000)
                    }
                    d["Flash"] = if (c.get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true) "Yes" else "No"
                    val ois = c.get(CameraCharacteristics.LENS_INFO_AVAILABLE_OPTICAL_STABILIZATION)
                    d["OIS"] = if (ois?.any { it == CameraMetadata.LENS_OPTICAL_STABILIZATION_MODE_ON } == true) "Yes" else "No"
                    c.get(CameraCharacteristics.SCALER_AVAILABLE_MAX_DIGITAL_ZOOM)?.let {
                        d["Max Digital Zoom"] = String.format(Locale.US, "%.1f×", it)
                    }
                    val afModes = c.get(CameraCharacteristics.CONTROL_AF_AVAILABLE_MODES)
                    d["Autofocus"] = if (afModes != null && afModes.size > 1) "Yes" else "Fixed focus"
                    c.get(CameraCharacteristics.SCALER_STREAM_CONFIGURATION_MAP)?.let { map ->
                        val video = map.getOutputSizes(android.media.MediaRecorder::class.java)
                            ?.maxByOrNull { it.width.toLong() * it.height }
                        video?.let { d["Max Video Size"] = "${it.width} × ${it.height}" }
                        d["RAW Capture"] = if (map.outputFormats.contains(ImageFormat.RAW_SENSOR)) "Yes" else "No"
                    }
                    d["Hardware Level"] = when (c.get(CameraCharacteristics.INFO_SUPPORTED_HARDWARE_LEVEL)) {
                        CameraMetadata.INFO_SUPPORTED_HARDWARE_LEVEL_LEGACY -> "Legacy"
                        CameraMetadata.INFO_SUPPORTED_HARDWARE_LEVEL_LIMITED -> "Limited"
                        CameraMetadata.INFO_SUPPORTED_HARDWARE_LEVEL_FULL -> "Full"
                        3 -> "Level 3"
                        4 -> "External"
                        else -> "Unknown"
                    }
                    val title = "$facing camera" + (mp?.let { String.format(Locale.US, " · %.0f MP", it) } ?: "") + " (id $id)"
                    CameraInfo(title, d)
                } catch (e: Exception) {
                    null
                }
            }
        } catch (e: Exception) {
            emptyList()
        }
    }

    // ------------------------------------------------------------------ Connectivity

    @SuppressLint("MissingPermission")
    fun getConnectivityInfo(): Map<String, String> {
        val info = linkedMapOf<String, String>()
        val pm = context.packageManager

        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                val caps = cm.getNetworkCapabilities(cm.activeNetwork)
                info["Active Network"] = when {
                    caps == null -> "Offline"
                    caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> "Wi-Fi"
                    caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> "Mobile data"
                    caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) -> "Ethernet"
                    caps.hasTransport(NetworkCapabilities.TRANSPORT_VPN) -> "VPN"
                    caps.hasTransport(NetworkCapabilities.TRANSPORT_BLUETOOTH) -> "Bluetooth"
                    else -> "Other"
                }
                caps?.let {
                    info["Bandwidth (down / up)"] = "${it.linkDownstreamBandwidthKbps / 1000} / ${it.linkUpstreamBandwidthKbps / 1000} Mbps"
                    info["Metered"] = if (!it.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_METERED)) "Yes" else "No"
                }
            }
        } catch (e: Exception) { }

        val wifi = context.applicationContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager
        if (wifi != null) {
            info["Wi-Fi"] = if (wifi.isWifiEnabled) "On" else "Off"
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                val standards = listOf(
                    ScanResult.WIFI_STANDARD_11N to "Wi-Fi 4",
                    ScanResult.WIFI_STANDARD_11AC to "Wi-Fi 5",
                    ScanResult.WIFI_STANDARD_11AX to "Wi-Fi 6",
                ).toMutableList()
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) standards += ScanResult.WIFI_STANDARD_11BE to "Wi-Fi 7"
                info["Wi-Fi Standards"] = standards.filter { wifi.isWifiStandardSupported(it.first) }
                    .joinToString(", ") { it.second }.ifEmpty { "Unknown" }
            }
            val bands = mutableListOf("2.4 GHz")
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP && wifi.is5GHzBandSupported) bands += "5 GHz"
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && wifi.is6GHzBandSupported) bands += "6 GHz"
            info["Wi-Fi Bands"] = bands.joinToString(", ")
            info["Wi-Fi Direct"] = yesNo(pm.hasSystemFeature(PackageManager.FEATURE_WIFI_DIRECT))
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) info["Wi-Fi Aware"] = yesNo(pm.hasSystemFeature(PackageManager.FEATURE_WIFI_AWARE))
        }

        info["Bluetooth"] = yesNo(pm.hasSystemFeature(PackageManager.FEATURE_BLUETOOTH))
        info["Bluetooth LE"] = yesNo(pm.hasSystemFeature(PackageManager.FEATURE_BLUETOOTH_LE))
        try {
            val bt = (context.getSystemService(Context.BLUETOOTH_SERVICE) as? android.bluetooth.BluetoothManager)?.adapter
            if (bt != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val le = mutableListOf<String>()
                if (bt.isLe2MPhySupported) le += "2M PHY"
                if (bt.isLeCodedPhySupported) le += "Coded PHY"
                if (bt.isLeExtendedAdvertisingSupported) le += "Ext. advertising"
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                    bt.isLeAudioSupported == android.bluetooth.BluetoothStatusCodes.FEATURE_SUPPORTED) le += "LE Audio"
                info["Bluetooth 5 Features"] = le.joinToString(", ").ifEmpty { "None" }
            }
        } catch (e: Exception) { }

        val nfc = NfcAdapter.getDefaultAdapter(context)
        info["NFC"] = if (nfc == null) "No" else if (nfc.isEnabled) "Yes (on)" else "Yes (off)"
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) info["UWB"] = yesNo(pm.hasSystemFeature("android.hardware.uwb"))
        info["Infrared"] = yesNo(pm.hasSystemFeature(PackageManager.FEATURE_CONSUMER_IR))
        info["GPS"] = yesNo(pm.hasSystemFeature(PackageManager.FEATURE_LOCATION_GPS))
        info["USB Host (OTG)"] = yesNo(pm.hasSystemFeature(PackageManager.FEATURE_USB_HOST))

        val tm = context.getSystemService(Context.TELEPHONY_SERVICE) as? TelephonyManager
        if (tm != null && pm.hasSystemFeature(PackageManager.FEATURE_TELEPHONY)) {
            info["Phone Type"] = when (tm.phoneType) {
                TelephonyManager.PHONE_TYPE_GSM -> "GSM"
                TelephonyManager.PHONE_TYPE_CDMA -> "CDMA"
                TelephonyManager.PHONE_TYPE_SIP -> "SIP"
                else -> "None"
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) info["SIM Slots"] = tm.activeModemCount.toString()
            else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) info["SIM Slots"] = legacyPhoneCount(tm).toString()
            tm.networkOperatorName?.takeIf { it.isNotBlank() }?.let { info["Operator"] = it }
            tm.simCountryIso?.takeIf { it.isNotBlank() }?.let { info["SIM Country"] = it.uppercase(Locale.US) }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                info["eSIM"] = yesNo(pm.hasSystemFeature("android.hardware.telephony.euicc"))
            }
        } else {
            info["Telephony"] = "No"
        }
        return info
    }

    // ------------------------------------------------------------------ Features

    fun getFeatures(): Map<String, String> {
        val pm = context.packageManager
        val info = linkedMapOf<String, String>()
        val checks = listOf(
            "Fingerprint" to PackageManager.FEATURE_FINGERPRINT,
            "Face Unlock" to "android.hardware.biometrics.face",
            "Iris" to "android.hardware.biometrics.iris",
            "Strongbox Keystore" to "android.hardware.strongbox_keystore",
            "Hardware Keystore" to "android.hardware.hardware_keystore",
            "Vulkan Compute" to "android.hardware.vulkan.compute",
            "OpenGL ES AEP" to "android.hardware.opengles.aep",
            "Barometer" to PackageManager.FEATURE_SENSOR_BAROMETER,
            "Step Counter" to PackageManager.FEATURE_SENSOR_STEP_COUNTER,
            "Heart Rate" to PackageManager.FEATURE_SENSOR_HEART_RATE,
            "Gyroscope" to PackageManager.FEATURE_SENSOR_GYROSCOPE,
            "Hinge (foldable)" to "android.hardware.sensor.hinge_angle",
            "Stylus" to "android.hardware.touchscreen.multitouch.jazzhand",
            "Picture-in-Picture" to PackageManager.FEATURE_PICTURE_IN_PICTURE,
            "Freeform Windows" to "android.software.freeform_window_management",
            "Android Auto" to "android.hardware.type.automotive",
            "Wireless Charging" to "android.hardware.wireless_charging",
            "VR High Performance" to "android.hardware.vr.high_performance",
            "AR (ARCore)" to "android.hardware.camera.ar",
            "Device Admin" to PackageManager.FEATURE_DEVICE_ADMIN,
            "Managed Users" to PackageManager.FEATURE_MANAGED_USERS,
            "Secure Lock Screen" to "android.software.secure_lock_screen",
            "Verified Boot" to "android.software.verified_boot",
        )
        for ((label, feature) in checks) info[label] = yesNo(pm.hasSystemFeature(feature))
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            pm.features().firstOrNull { it.name == "android.hardware.vulkan.level" }?.let {
                info["Vulkan Hardware Level"] = it.version.toString()
            }
        }
        info["Total System Features"] = pm.features().size.toString()
        return info
    }

    // ------------------------------------------------------------------ Codecs

    fun getCodecs(): List<CodecSupport> {
        val codecs = try { MediaCodecList(MediaCodecList.ALL_CODECS).codecInfos } catch (e: Exception) { return emptyList() }
        data class Acc(var decHw: Boolean = false, var decSw: Boolean = false, var encHw: Boolean = false, var encSw: Boolean = false)
        val map = sortedMapOf<String, Acc>()
        for (c in codecs) {
            val hw = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) c.isHardwareAccelerated
            else !c.name.startsWith("OMX.google.") && !c.name.startsWith("c2.android.")
            for (type in c.supportedTypes) {
                val t = type.lowercase(Locale.US)
                if (!t.startsWith("video/") && !t.startsWith("audio/")) continue
                val a = map.getOrPut(t) { Acc() }
                if (c.isEncoder) { if (hw) a.encHw = true else a.encSw = true } else { if (hw) a.decHw = true else a.decSw = true }
            }
        }
        fun s(hw: Boolean, sw: Boolean) = when { hw -> "HW"; sw -> "SW"; else -> "—" }
        return map.map { (mime, a) -> CodecSupport(mime, CODEC_NAMES[mime] ?: mime.substringAfter("/"), s(a.decHw, a.decSw), s(a.encHw, a.encSw)) }
            .sortedWith(compareBy({ !it.mime.startsWith("video") }, { it.label }))
    }

    // ------------------------------------------------------------------ DRM

    fun getDrmInfo(): Map<String, String> {
        val info = linkedMapOf<String, String>()
        val widevine = UUID(-0x121074568629b532L, -0x5c37d8232ae2de13L)
        if (!MediaDrm.isCryptoSchemeSupported(widevine)) {
            info["Widevine"] = "Not supported"
            return info
        }
        var drm: MediaDrm? = null
        try {
            drm = MediaDrm(widevine)
            info["Widevine Security Level"] = drm.getPropertyString("securityLevel")
            info["Widevine Version"] = drm.getPropertyString(MediaDrm.PROPERTY_VERSION)
            info["Widevine Vendor"] = drm.getPropertyString(MediaDrm.PROPERTY_VENDOR)
            try { info["System ID"] = drm.getPropertyString("systemId") } catch (e: Exception) { }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                info["Max HDCP Level"] = hdcp(drm.maxHdcpLevel)
                info["Max Sessions"] = drm.maxSessionCount.toString()
            }
        } catch (e: Exception) {
            info["Widevine"] = "Unavailable"
        } finally {
            try {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) drm?.close() else legacyRelease(drm)
            } catch (e: Exception) { }
        }
        val clearKey = UUID(-0x1d8e62a7567a4c37L, 0x781AB030AF78D30EL)
        info["ClearKey"] = yesNo(MediaDrm.isCryptoSchemeSupported(clearKey))
        return info
    }

    private fun hdcp(level: Int) = when (level) {
        MediaDrm.HDCP_NONE -> "None"
        MediaDrm.HDCP_V1 -> "HDCP 1.x"
        MediaDrm.HDCP_V2 -> "HDCP 2.0"
        MediaDrm.HDCP_V2_1 -> "HDCP 2.1"
        MediaDrm.HDCP_V2_2 -> "HDCP 2.2"
        MediaDrm.HDCP_V2_3 -> "HDCP 2.3"
        MediaDrm.HDCP_NO_DIGITAL_OUTPUT -> "No digital output"
        else -> "Unknown"
    }

    // ------------------------------------------------------------------ System extras

    fun getSystemExtras(): Map<String, String> {
        val info = linkedMapOf<String, String>()
        info["Build Date"] = DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT).format(Date(Build.TIME))
        info["Build Tags"] = Build.TAGS ?: "—"
        Build.getRadioVersion()?.takeIf { it.isNotBlank() }?.let { info["Baseband"] = it }
        readText("/proc/version")?.let { info["Kernel Full"] = it }
        info["Uptime"] = formatDuration(SystemClock.elapsedRealtime())
        info["Treble"] = yesNo(prop("ro.treble.enabled") == "true")
        info["A/B Seamless Updates"] = yesNo(prop("ro.build.ab_update") == "true")
        prop("ro.boot.slot_suffix")?.takeIf { it.isNotBlank() }?.let { info["Active Slot"] = it.removePrefix("_").uppercase(Locale.US) }
        info["Dynamic Partitions"] = yesNo(prop("ro.boot.dynamic_partitions") == "true")
        prop("ro.crypto.type")?.takeIf { it.isNotBlank() }?.let { info["Encryption"] = if (it == "file") "File-based" else it }
        prop("ro.boot.verifiedbootstate")?.takeIf { it.isNotBlank() }?.let { info["Verified Boot State"] = it }
        prop("ro.boot.flash.locked")?.takeIf { it.isNotBlank() }?.let { info["Bootloader Locked"] = if (it == "1") "Yes" else "No" }
        info["SELinux"] = when (readText("/sys/fs/selinux/enforce")) {
            "1" -> "Enforcing"
            "0" -> "Permissive"
            else -> if (File("/sys/fs/selinux").exists()) "Enforcing" else "Unknown"
        }
        info["Root"] = if (listOf("/system/bin/su", "/system/xbin/su", "/sbin/su", "/data/adb/magisk").any { File(it).exists() }) "Likely" else "Not detected"
        prop("ro.product.first_api_level")?.takeIf { it.isNotBlank() }?.let { info["Launched With API"] = it }
        prop("ro.vndk.version")?.takeIf { it.isNotBlank() }?.let { info["VNDK"] = it }
        prop("ro.build.version.incremental")?.let { info["Incremental"] = it }
        prop("ro.build.display.id")?.let { info["Display Build"] = it }
        prop("ro.com.google.gmsversion")?.takeIf { it.isNotBlank() }?.let { info["GMS Version"] = it }
        info["Google Play Services"] = try {
            context.packageManager.getPackageInfo("com.google.android.gms", 0).versionName ?: "Installed"
        } catch (e: Exception) { "Not installed" }
        info["Language"] = Locale.getDefault().displayName
        info["Time Zone"] = TimeZone.getDefault().id
        info["Java Runtime"] = "${System.getProperty("java.vm.name")} ${System.getProperty("java.vm.version")}"
        return info
    }

    fun getBatteryDesignCapacity(): String? = try {
        val cls = Class.forName("com.android.internal.os.PowerProfile")
        val profile = cls.getConstructor(Context::class.java).newInstance(context)
        val cap = cls.getMethod("getBatteryCapacity").invoke(profile) as Double
        if (cap > 100) "${cap.roundToInt()} mAh" else null
    } catch (e: Throwable) { null }

    // ------------------------------------------------------------------ helpers

    @Suppress("USELESS_CAST")
    private fun PackageManager.features() = (systemAvailableFeatures as Array<android.content.pm.FeatureInfo>?).orEmpty()

    @Suppress("DEPRECATION")
    private fun legacyPhoneCount(tm: TelephonyManager) = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) tm.phoneCount else 1

    @Suppress("DEPRECATION")
    private fun legacyRelease(drm: MediaDrm?) { drm?.release() }

    private fun formatDuration(ms: Long): String {
        val s = ms / 1000
        val d = s / 86400
        val h = (s % 86400) / 3600
        val m = (s % 3600) / 60
        return if (d > 0) "${d}d ${h}h ${m}m" else "${h}h ${m}m"
    }

    private fun yesNo(b: Boolean) = if (b) "Yes" else "No"

    @SuppressLint("PrivateApi")
    private fun prop(key: String): String? = try {
        val c = Class.forName("android.os.SystemProperties")
        (c.getMethod("get", String::class.java).invoke(null, key) as String).ifBlank { null }
    } catch (e: Throwable) { null }

    private fun readText(path: String): String? = try {
        File(path).takeIf { it.canRead() }?.readText()?.trim()?.ifBlank { null }
    } catch (e: Exception) { null }

    companion object {
        private val NOTABLE_FEATURES = setOf(
            "neon", "asimd", "fp", "aes", "pmull", "sha1", "sha2", "sha3", "sha512", "crc32", "atomics",
            "fphp", "asimdhp", "asimddp", "asimdrdm", "lrcpc", "dcpop", "sve", "sve2", "i8mm", "bf16", "bti", "mte", "sm3", "sm4",
        )

        private val ARM_PARTS = mapOf(
            0xd03 to "Cortex-A53", 0xd04 to "Cortex-A35", 0xd05 to "Cortex-A55", 0xd07 to "Cortex-A57",
            0xd08 to "Cortex-A72", 0xd09 to "Cortex-A73", 0xd0a to "Cortex-A75", 0xd0b to "Cortex-A76",
            0xd0d to "Cortex-A77", 0xd41 to "Cortex-A78", 0xd44 to "Cortex-X1", 0xd46 to "Cortex-A510",
            0xd47 to "Cortex-A710", 0xd48 to "Cortex-X2", 0xd4b to "Cortex-A78C", 0xd4d to "Cortex-A715",
            0xd4e to "Cortex-X3", 0xd80 to "Cortex-A520", 0xd81 to "Cortex-A720", 0xd82 to "Cortex-X4",
            0xd85 to "Cortex-X925", 0xd87 to "Cortex-A725", 0xd88 to "Cortex-A520AE", 0xd8e to "Cortex-A720AE",
            0xd4f to "Neoverse V2", 0xd0c to "Neoverse N1", 0xd49 to "Neoverse N2",
        )

        private val QCOM_PARTS = mapOf(
            0x800 to "Kryo 2xx Gold", 0x801 to "Kryo 2xx Silver", 0x802 to "Kryo 3xx Gold", 0x803 to "Kryo 3xx Silver",
            0x804 to "Kryo 4xx Gold", 0x805 to "Kryo 4xx Silver", 0x001 to "Oryon",
        )

        private val CODEC_NAMES = mapOf(
            "video/av01" to "AV1", "video/hevc" to "H.265 / HEVC", "video/avc" to "H.264 / AVC",
            "video/x-vnd.on2.vp9" to "VP9", "video/x-vnd.on2.vp8" to "VP8", "video/dolby-vision" to "Dolby Vision",
            "video/mp4v-es" to "MPEG-4", "video/3gpp" to "H.263", "video/mpeg2" to "MPEG-2", "video/apv" to "APV",
            "audio/mp4a-latm" to "AAC", "audio/opus" to "Opus", "audio/flac" to "FLAC", "audio/mpeg" to "MP3",
            "audio/vorbis" to "Vorbis", "audio/ac3" to "Dolby AC-3", "audio/eac3" to "Dolby E-AC-3",
            "audio/eac3-joc" to "Dolby Atmos (E-AC-3 JOC)", "audio/ac4" to "Dolby AC-4", "audio/raw" to "PCM",
            "audio/3gpp" to "AMR-NB", "audio/amr-wb" to "AMR-WB", "audio/g711-alaw" to "G.711 A-law",
            "audio/g711-mlaw" to "G.711 µ-law", "audio/alac" to "ALAC", "audio/x-ape" to "APE",
            "audio/vnd.dts" to "DTS", "audio/vnd.dts.hd" to "DTS-HD",
        )
    }
}
