package com.qualcomm_toolbox.specs.data

import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.hardware.Sensor
import android.hardware.SensorManager
import android.opengl.EGL14
import android.opengl.EGLConfig
import android.opengl.GLES20
import android.os.BatteryManager
import android.os.Build
import android.os.Environment
import android.os.PowerManager
import android.os.StatFs
import android.util.DisplayMetrics
import java.io.File
import java.util.Locale
import kotlin.math.abs
import kotlin.math.pow
import kotlin.math.sqrt

data class CoreFrequency(val index: Int, val currentMhz: Long?, val maxMhz: Long?, val minMhz: Long?)

data class ThermalReading(val name: String, val source: String, val celsius: Double)

/**
 * What a normal app can know about thermal stress without root: the system thermal status
 * (0 = none … 6 = shutdown) and, on Android 11+, the headroom before throttling
 * (0 = cool, 1.0 = the point where the system throttles CPU/GPU).
 */
data class ThermalStress(
    val level: Int?,
    val status: String?,
    val headroom: Float?,
    val forecastSeconds: Int,
    val batteryCelsius: Double?,
)

data class SensorItem(val name: String, val vendor: String, val type: String)

data class MemoryUsage(val totalBytes: Long, val usedBytes: Long) {
    val fraction: Float get() = if (totalBytes > 0) usedBytes.toFloat() / totalBytes else 0f
}

data class BatterySnapshot(val percent: Float, val charging: Boolean)

class HardwareProvider(private val context: Context) {

    private val cpuCount: Int by lazy { detectCpuCount() }

    /** GL strings never change at runtime, so the off-screen EGL context is created only once. */
    private val glStrings: Map<String, String> by lazy { queryGlStrings() }

    // ---------------------------------------------------------------- CPU

    fun getSocName(): String {
        val socModel = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) Build.SOC_MODEL else ""
        val socVendor = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) Build.SOC_MANUFACTURER else ""

        val candidates = listOf(socModel, Build.BOARD, Build.HARDWARE, readCpuInfoHardware() ?: "")
        for (candidate in candidates) {
            SocNames.lookup(candidate)?.let { return it }
        }

        readCpuInfoHardware()?.takeIf { it.isNotBlank() }?.let { return it }
        if (socModel.isNotBlank() && !socModel.equals("unknown", true)) {
            val vendor = SocNames.prettyVendor(socVendor)
            return if (vendor.isNotBlank()) "$vendor $socModel" else socModel
        }
        return Build.HARDWARE
    }

    fun getCpuInfo(): Map<String, String> {
        val info = linkedMapOf<String, String>()
        info["Processor"] = getSocName()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            if (Build.SOC_MANUFACTURER.isNotBlank()) info["SoC Manufacturer"] = SocNames.prettyVendor(Build.SOC_MANUFACTURER)
            if (Build.SOC_MODEL.isNotBlank()) info["SoC Model"] = Build.SOC_MODEL
        }
        info["Cores"] = cpuCount.toString()
        info["Architecture"] = System.getProperty("os.arch") ?: "Unknown"
        info["ABIs"] = Build.SUPPORTED_ABIS.joinToString(", ")
        info["Clusters"] = describeClusters(getCoreFrequencies())
        return info
    }

    fun getCoreFrequencies(): List<CoreFrequency> = (0 until cpuCount).map { i ->
        val base = "/sys/devices/system/cpu/cpu$i/cpufreq"
        CoreFrequency(
            index = i,
            currentMhz = readLong("$base/scaling_cur_freq")?.div(1000),
            maxMhz = (readLong("$base/cpuinfo_max_freq") ?: readLong("$base/scaling_max_freq"))?.div(1000),
            minMhz = (readLong("$base/cpuinfo_min_freq") ?: readLong("$base/scaling_min_freq"))?.div(1000),
        )
    }

    private fun describeClusters(cores: List<CoreFrequency>): String {
        val groups = cores.groupBy { it.maxMhz }.filterKeys { it != null }
        if (groups.isEmpty()) return "Unknown"
        return groups.entries
            .sortedByDescending { it.key }
            .joinToString(" + ") { (max, list) -> "${list.size}× ${formatMhz(max!!)}" }
    }

    private fun detectCpuCount(): Int {
        // "possible" gives e.g. "0-7"; it also counts cores the kernel has parked.
        val possible = readText("/sys/devices/system/cpu/possible")
        val count = possible?.let { parseCpuRange(it) } ?: 0
        return maxOf(count, Runtime.getRuntime().availableProcessors())
    }

    private fun parseCpuRange(range: String): Int = range.split(",").sumOf { part ->
        val bounds = part.trim().split("-")
        when (bounds.size) {
            1 -> if (bounds[0].toIntOrNull() != null) 1 else 0
            2 -> {
                val a = bounds[0].toIntOrNull()
                val b = bounds[1].toIntOrNull()
                if (a != null && b != null) b - a + 1 else 0
            }
            else -> 0
        }
    }

    private fun readCpuInfoHardware(): String? = try {
        File("/proc/cpuinfo").readLines()
            .firstOrNull { it.startsWith("Hardware") }
            ?.substringAfter(":")?.trim()
            ?.takeIf { it.isNotBlank() }
    } catch (e: Exception) {
        null
    }

    // ---------------------------------------------------------------- GPU

    fun getGpuName(): String = glStrings["Renderer"]?.takeIf { it.isNotBlank() } ?: guessGpu()

    fun getGpuInfo(): Map<String, String> {
        val info = linkedMapOf<String, String>()
        info["Renderer"] = getGpuName()
        info["Vendor"] = glStrings["Vendor"] ?: guessGpuVendor()
        glStrings["Version"]?.let { info["OpenGL ES"] = it }
        val activityManager = context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        info["GLES Supported"] = activityManager.deviceConfigurationInfo.glEsVersion
        glStrings["Extensions"]?.let { info["Extensions"] = it }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            @Suppress("USELESS_CAST")
            val vulkan = (context.packageManager.systemAvailableFeatures as Array<android.content.pm.FeatureInfo>?).orEmpty()
                .firstOrNull { it.name == "android.hardware.vulkan.version" }?.version
            if (vulkan != null && vulkan != 0) {
                info["Vulkan"] = "${vulkan shr 22}.${(vulkan shr 12) and 0x3FF}.${vulkan and 0xFFF}"
            }
        }
        return info
    }

    private fun queryGlStrings(): Map<String, String> {
        val result = mutableMapOf<String, String>()
        try {
            val display = EGL14.eglGetDisplay(EGL14.EGL_DEFAULT_DISPLAY)
            val version = IntArray(2)
            if (!EGL14.eglInitialize(display, version, 0, version, 1)) return result
            val attribs = intArrayOf(
                EGL14.EGL_RENDERABLE_TYPE, EGL14.EGL_OPENGL_ES2_BIT,
                EGL14.EGL_SURFACE_TYPE, EGL14.EGL_PBUFFER_BIT,
                EGL14.EGL_NONE
            )
            val configs = arrayOfNulls<EGLConfig>(1)
            val num = IntArray(1)
            EGL14.eglChooseConfig(display, attribs, 0, configs, 0, 1, num, 0)
            if (num[0] > 0) {
                val ctx = EGL14.eglCreateContext(
                    display, configs[0], EGL14.EGL_NO_CONTEXT,
                    intArrayOf(EGL14.EGL_CONTEXT_CLIENT_VERSION, 2, EGL14.EGL_NONE), 0
                )
                val surface = EGL14.eglCreatePbufferSurface(
                    display, configs[0], intArrayOf(EGL14.EGL_WIDTH, 1, EGL14.EGL_HEIGHT, 1, EGL14.EGL_NONE), 0
                )
                if (EGL14.eglMakeCurrent(display, surface, surface, ctx)) {
                    GLES20.glGetString(GLES20.GL_RENDERER)?.let { result["Renderer"] = it }
                    GLES20.glGetString(GLES20.GL_VENDOR)?.let { result["Vendor"] = it }
                    GLES20.glGetString(GLES20.GL_VERSION)?.let { result["Version"] = it }
                    GLES20.glGetString(GLES20.GL_EXTENSIONS)?.let {
                        result["Extensions"] = it.trim().split(" ").count { e -> e.isNotBlank() }.toString()
                    }
                    EGL14.eglMakeCurrent(display, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_CONTEXT)
                }
                EGL14.eglDestroySurface(display, surface)
                EGL14.eglDestroyContext(display, ctx)
            }
            EGL14.eglTerminate(display)
        } catch (e: Throwable) {
            // Fall back to the heuristics below.
        }
        return result
    }

    private fun guessGpuVendor(): String {
        val hw = (Build.HARDWARE + " " + Build.BOARD).lowercase()
        return when {
            hw.contains("qcom") || hw.contains("sm") -> "Qualcomm"
            hw.contains("mt") -> "ARM"
            hw.contains("exynos") || hw.contains("s5e") -> "Samsung"
            else -> "Unknown"
        }
    }

    private fun guessGpu(): String = when (guessGpuVendor()) {
        "Qualcomm" -> "Adreno"
        "ARM" -> "Mali"
        "Samsung" -> "Xclipse / Mali"
        else -> "Unknown GPU"
    }

    // ---------------------------------------------------------------- Memory / storage

    fun getMemoryUsage(): MemoryUsage {
        val memInfo = ActivityManager.MemoryInfo()
        (context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager).getMemoryInfo(memInfo)
        return MemoryUsage(memInfo.totalMem, memInfo.totalMem - memInfo.availMem)
    }

    fun getStorageUsage(): MemoryUsage {
        val stat = StatFs(Environment.getDataDirectory().path)
        val total = stat.blockSizeLong * stat.blockCountLong
        val free = stat.blockSizeLong * stat.availableBlocksLong
        return MemoryUsage(total, total - free)
    }

    /** Total RAM in MB, the unit the desktop Specs app uses. */
    fun getRamSizeMb(): Long = getMemoryUsage().totalBytes / (1024 * 1024)

    // ---------------------------------------------------------------- Device / system

    fun getDeviceInfo(): Map<String, String> {
        val info = linkedMapOf<String, String>()
        info["Model"] = Build.MODEL
        info["Manufacturer"] = Build.MANUFACTURER.replaceFirstChar { it.titlecase(Locale.US) }
        info["Brand"] = Build.BRAND.replaceFirstChar { it.titlecase(Locale.US) }
        info["Device"] = Build.DEVICE
        info["Product"] = Build.PRODUCT
        info["Board"] = Build.BOARD
        info["Hardware"] = Build.HARDWARE

        val metrics = context.resources.displayMetrics
        info["Screen Size"] = getScreenSize(metrics)
        info["Resolution"] = "${metrics.widthPixels} × ${metrics.heightPixels}"
        info["Density"] = "${metrics.densityDpi} dpi"
        @Suppress("DEPRECATION")
        val refresh = (context.getSystemService(Context.WINDOW_SERVICE) as android.view.WindowManager)
            .defaultDisplay.refreshRate
        info["Refresh Rate"] = String.format(Locale.US, "%.0f Hz", refresh)

        val ram = getMemoryUsage()
        info["Total RAM"] = formatBytes(ram.totalBytes)
        info["Used RAM"] = formatBytes(ram.usedBytes)
        info["Available RAM"] = formatBytes(ram.totalBytes - ram.usedBytes)

        val storage = getStorageUsage()
        info["Storage Total"] = formatBytes(storage.totalBytes)
        info["Storage Used"] = formatBytes(storage.usedBytes)
        info["Storage Free"] = formatBytes(storage.totalBytes - storage.usedBytes)
        return info
    }

    fun getSystemInfo(): Map<String, String> {
        val info = linkedMapOf<String, String>()
        info["Android Version"] = Build.VERSION.RELEASE
        info["API Level"] = Build.VERSION.SDK_INT.toString()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            info["Security Patch"] = Build.VERSION.SECURITY_PATCH
        }
        info["Build ID"] = Build.ID
        info["Build Type"] = Build.TYPE
        info["Fingerprint"] = Build.FINGERPRINT
        info["Kernel"] = System.getProperty("os.version") ?: "Unknown"
        info["Java VM"] = System.getProperty("java.vm.version") ?: "Unknown"
        info["Bootloader"] = Build.BOOTLOADER
        return info
    }

    // ---------------------------------------------------------------- Battery

    fun getBatterySnapshot(): BatterySnapshot? {
        val intent = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED)) ?: return null
        val level = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
        val scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, -1)
        if (level < 0 || scale <= 0) return null
        val status = intent.getIntExtra(BatteryManager.EXTRA_STATUS, -1)
        return BatterySnapshot(
            level * 100f / scale,
            status == BatteryManager.BATTERY_STATUS_CHARGING || status == BatteryManager.BATTERY_STATUS_FULL
        )
    }

    fun getBatteryInfo(): Map<String, String> {
        val info = linkedMapOf<String, String>()
        val intent = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED)) ?: return info
        val level = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
        val scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, -1)
        if (level >= 0 && scale > 0) info["Level"] = String.format(Locale.US, "%.0f%%", level * 100f / scale)

        info["Status"] = when (intent.getIntExtra(BatteryManager.EXTRA_STATUS, -1)) {
            BatteryManager.BATTERY_STATUS_CHARGING -> "Charging"
            BatteryManager.BATTERY_STATUS_DISCHARGING -> "Discharging"
            BatteryManager.BATTERY_STATUS_FULL -> "Full"
            BatteryManager.BATTERY_STATUS_NOT_CHARGING -> "Not charging"
            else -> "Unknown"
        }
        info["Power Source"] = when (intent.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0)) {
            BatteryManager.BATTERY_PLUGGED_AC -> "AC"
            BatteryManager.BATTERY_PLUGGED_USB -> "USB"
            BatteryManager.BATTERY_PLUGGED_WIRELESS -> "Wireless"
            0 -> "Battery"
            else -> "Other"
        }
        info["Health"] = when (intent.getIntExtra(BatteryManager.EXTRA_HEALTH, -1)) {
            BatteryManager.BATTERY_HEALTH_GOOD -> "Good"
            BatteryManager.BATTERY_HEALTH_OVERHEAT -> "Overheat"
            BatteryManager.BATTERY_HEALTH_DEAD -> "Dead"
            BatteryManager.BATTERY_HEALTH_OVER_VOLTAGE -> "Over voltage"
            BatteryManager.BATTERY_HEALTH_COLD -> "Cold"
            BatteryManager.BATTERY_HEALTH_UNSPECIFIED_FAILURE -> "Failure"
            else -> "Unknown"
        }
        info["Temperature"] = String.format(Locale.US, "%.1f °C", intent.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 0) / 10.0)
        info["Voltage"] = "${intent.getIntExtra(BatteryManager.EXTRA_VOLTAGE, 0)} mV"
        info["Technology"] = intent.getStringExtra(BatteryManager.EXTRA_TECHNOLOGY)?.takeIf { it.isNotBlank() } ?: "Unknown"

        val bm = context.getSystemService(Context.BATTERY_SERVICE) as BatteryManager
        val currentUa = bm.getIntProperty(BatteryManager.BATTERY_PROPERTY_CURRENT_NOW)
        if (currentUa != Int.MIN_VALUE && currentUa != 0) {
            // Some vendors report mA instead of µA.
            val ma = if (abs(currentUa) > 20_000) currentUa / 1000 else currentUa
            info["Current"] = "$ma mA"
        }
        val counterUah = bm.getIntProperty(BatteryManager.BATTERY_PROPERTY_CHARGE_COUNTER)
        if (counterUah > 0) info["Charge Counter"] = "${counterUah / 1000} mAh"
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            val cycles = intent.getIntExtra(BatteryManager.EXTRA_CYCLE_COUNT, -1)
            if (cycles >= 0) info["Cycle Count"] = cycles.toString()
        }
        return info
    }

    // ---------------------------------------------------------------- Thermal

    fun getThermalStatus(): String? = getThermalLevel()?.let { THERMAL_LABELS.getOrElse(it) { "Unknown" } }

    /** PowerManager thermal status 0..6, or null before Android 10. */
    fun getThermalLevel(): Int? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return null
        return (context.getSystemService(Context.POWER_SERVICE) as PowerManager).currentThermalStatus
    }

    private var lastHeadroom: Float? = null

    /**
     * PowerManager.getThermalHeadroom (Android 11+). Android returns NaN when it's called too often
     * or the device doesn't support it; the last valid value is kept in that case.
     */
    fun getThermalHeadroom(forecastSeconds: Int = 10): Float? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) return null
        val pm = context.getSystemService(Context.POWER_SERVICE) as PowerManager
        val h = try { pm.getThermalHeadroom(forecastSeconds) } catch (e: Exception) { Float.NaN }
        if (!h.isNaN()) lastHeadroom = h
        return lastHeadroom
    }

    fun getThermalStress(forecastSeconds: Int = 10): ThermalStress {
        val level = getThermalLevel()
        val battery = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
            ?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, Int.MIN_VALUE)
            ?.takeIf { it != Int.MIN_VALUE }?.div(10.0)
        return ThermalStress(
            level = level,
            status = level?.let { THERMAL_LABELS.getOrElse(it) { "Unknown" } },
            headroom = getThermalHeadroom(forecastSeconds),
            forecastSeconds = forecastSeconds,
            batteryCelsius = battery,
        )
    }

    /**
     * Collects every temperature the app is allowed to read. Phones expose them in different places
     * (MediaTek devices such as the Nothing Phone (3a) Lite use many thermal zones with duplicated
     * names plus hwmon / power_supply nodes), so every known location is scanned and nothing is
     * dropped because its name collides with another sensor.
     */
    fun getThermalReadings(): List<ThermalReading> {
        val readings = mutableListOf<ThermalReading>()
        val seen = mutableSetOf<String>()

        fun add(name: String, source: String, celsius: Double?) {
            if (celsius == null || celsius.isNaN() || celsius < -40 || celsius > 200) return
            val key = "$source|$name"
            if (!seen.add(key)) return
            readings += ThermalReading(name, source, celsius)
        }

        // 1. Thermal zones: thermal_zone0, thermal_zone1, ... sorted numerically.
        listZones("/sys/class/thermal", "thermal_zone").forEach { (index, dir) ->
            val type = readText("${dir.path}/type")?.takeIf { it.isNotBlank() } ?: "zone $index"
            add(type, "thermal_zone$index", normalizeTemperature(readText("${dir.path}/temp")))
        }
        // Some kernels only populate the virtual tree.
        listZones("/sys/devices/virtual/thermal", "thermal_zone").forEach { (index, dir) ->
            val type = readText("${dir.path}/type")?.takeIf { it.isNotBlank() } ?: "zone $index"
            add(type, "thermal_zone$index", normalizeTemperature(readText("${dir.path}/temp")))
        }

        // 2. hwmon sensors (temp1_input, temp2_input, ...).
        listZones("/sys/class/hwmon", "hwmon").forEach { (index, dir) ->
            val chip = readText("${dir.path}/name") ?: "hwmon$index"
            dir.listFiles()?.filter { it.name.matches(Regex("temp\\d+_input")) }?.sortedBy { it.name }?.forEach { f ->
                val n = f.name.removeSuffix("_input")
                val label = readText("${dir.path}/${n}_label") ?: n
                add("$chip $label", "hwmon$index", normalizeTemperature(readText(f.path)))
            }
        }

        // 3. Power supplies (battery, usb, charger...) report deci-degrees.
        File("/sys/class/power_supply").listFiles()?.sortedBy { it.name }?.forEach { dir ->
            listOf("temp", "temp_ambient").forEach { node ->
                readText("${dir.path}/$node")?.toDoubleOrNull()?.let {
                    add(if (node == "temp") dir.name else "${dir.name} ambient", "power_supply", it / 10.0)
                }
            }
        }

        // 4. Legacy MediaTek thermal driver.
        File("/proc/mtktz").listFiles()?.sortedBy { it.name }?.forEach { f ->
            normalizeTemperature(readText(f.path)?.lineSequence()?.firstOrNull()?.trim())?.let {
                add(f.name, "mtktz", it)
            }
        }

        // 5. Battery temperature from the public API (always available).
        context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))?.let {
            val t = it.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, Int.MIN_VALUE)
            if (t != Int.MIN_VALUE) add("Battery", "BatteryManager", t / 10.0)
        }
        return readings
    }

    private fun listZones(root: String, prefix: String): List<Pair<Int, File>> =
        File(root).listFiles()
            ?.mapNotNull { f -> f.name.removePrefix(prefix).toIntOrNull()?.takeIf { f.name.startsWith(prefix) }?.let { it to f } }
            ?.sortedBy { it.first }
            ?: emptyList()

    /** Kernels report millidegrees, decidegrees or plain degrees depending on the driver. */
    private fun normalizeTemperature(raw: String?): Double? {
        val value = raw?.trim()?.toDoubleOrNull() ?: return null
        val a = abs(value)
        return when {
            a >= 1000 -> value / 1000.0
            a >= 200 -> value / 10.0
            else -> value
        }
    }

    fun getThermalInfo(): Map<String, String> =
        getThermalReadings().associate { "${it.name} (${it.source})" to String.format(Locale.US, "%.1f °C", it.celsius) }

    // ---------------------------------------------------------------- Sensors

    fun getSensors(): List<SensorItem> {
        val sensorManager = context.getSystemService(Context.SENSOR_SERVICE) as SensorManager
        return sensorManager.getSensorList(Sensor.TYPE_ALL).map {
            SensorItem(it.name, it.vendor ?: "", sensorTypeName(it))
        }
    }

    fun getSensorInfo(): List<String> = getSensors().map { it.name }

    private fun sensorTypeName(sensor: Sensor): String {
        val raw = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.KITKAT_WATCH) sensor.stringType else ""
        return raw.substringAfterLast('.').replace('_', ' ').replaceFirstChar { it.titlecase(Locale.US) }
            .ifBlank { "Type ${sensor.type}" }
    }

    // ---------------------------------------------------------------- Helpers

    private fun readText(path: String): String? = try {
        File(path).takeIf { it.canRead() }?.readText()?.trim()
    } catch (e: Exception) {
        null
    }

    private fun readLong(path: String): Long? = readText(path)?.toLongOrNull()

    private fun getScreenSize(metrics: DisplayMetrics): String {
        val x = (metrics.widthPixels / metrics.xdpi).toDouble().pow(2.0)
        val y = (metrics.heightPixels / metrics.ydpi).toDouble().pow(2.0)
        return String.format(Locale.US, "%.2f\"", sqrt(x + y))
    }

    companion object {
        val THERMAL_LABELS = listOf("Normal", "Light", "Moderate", "Severe", "Critical", "Emergency", "Shutdown")

        fun formatBytes(bytes: Long): String {
            val unit = 1024
            if (bytes < unit) return "$bytes B"
            val exp = (Math.log(bytes.toDouble()) / Math.log(unit.toDouble())).toInt()
            val pre = "KMGTPE"[exp - 1]
            return String.format(Locale.US, "%.2f %cB", bytes / unit.toDouble().pow(exp.toDouble()), pre)
        }

        fun formatMhz(mhz: Long): String =
            if (mhz >= 1000) String.format(Locale.US, "%.2f GHz", mhz / 1000.0) else "$mhz MHz"
    }
}
