package com.qualcomm_toolbox.specs.ui.screens

import android.os.Build
import androidx.annotation.DrawableRes
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Android
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.BatteryStd
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.CloudUpload
import androidx.compose.material.icons.rounded.DeveloperBoard
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Fingerprint
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Sensors
import androidx.compose.material.icons.rounded.SdStorage
import androidx.compose.material.icons.rounded.Smartphone
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Thermostat
import androidx.compose.material.icons.rounded.Tv
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.qualcomm_toolbox.specs.MainViewModel
import com.qualcomm_toolbox.specs.data.CodecSupport
import com.qualcomm_toolbox.specs.data.CoreFrequency
import com.qualcomm_toolbox.specs.data.HardwareProvider.Companion.formatBytes
import com.qualcomm_toolbox.specs.data.HardwareProvider.Companion.formatMhz
import com.qualcomm_toolbox.specs.data.HardwareProvider
import com.qualcomm_toolbox.specs.data.ThermalReading
import com.qualcomm_toolbox.specs.data.ThermalStress
import com.qualcomm_toolbox.specs.ui.components.IconBadge
import com.qualcomm_toolbox.specs.ui.components.InfoRow
import com.qualcomm_toolbox.specs.ui.components.InfoRows
import com.qualcomm_toolbox.specs.ui.components.SectionCard
import com.qualcomm_toolbox.specs.ui.components.SpecsCard
import com.qualcomm_toolbox.specs.ui.components.StatTile
import com.qualcomm_toolbox.specs.ui.components.UsageBar
import com.qualcomm_toolbox.specs.ui.components.VendorIcons
import com.qualcomm_toolbox.specs.ui.components.VendorLogo
import com.qualcomm_toolbox.specs.ui.components.specsSurface
import com.qualcomm_toolbox.specs.ui.components.temperatureColor
import java.util.Locale

private val ScreenPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 150.dp)

@Composable
private fun ScreenList(content: LazyListScope.() -> Unit) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = ScreenPadding,
        verticalArrangement = Arrangement.spacedBy(12.dp),
        content = content,
    )
}

/** Section card that can be collapsed to keep long lists tidy. */
@Composable
private fun CollapsibleCard(
    title: String,
    icon: ImageVector,
    subtitle: String? = null,
    accent: Color = MaterialTheme.colorScheme.primary,
    @DrawableRes logo: Int? = null,
    initiallyExpanded: Boolean = true,
    content: @Composable () -> Unit,
) {
    var expanded by rememberSaveable(title) { mutableStateOf(initiallyExpanded) }
    SectionCard(
        title, icon, subtitle = subtitle, accent = accent, logo = logo,
        onHeaderClick = { expanded = !expanded },
        trailing = { Icon(if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore, contentDescription = null) },
    ) {
        AnimatedVisibility(expanded) { Column { content() } }
    }
}

// ===================================================================== Hardware

@Composable
fun HardwareScreen(viewModel: MainViewModel) {
    val cpu by viewModel.cpuInfo.collectAsState()
    val cpuDetails by viewModel.cpuDetails.collectAsState()
    val cores by viewModel.cores.collectAsState()
    val gpu by viewModel.gpuInfo.collectAsState()
    val memory by viewModel.memoryDetails.collectAsState()
    val storageDetails by viewModel.storageDetails.collectAsState()
    val ram by viewModel.ram.collectAsState()
    val storage by viewModel.storage.collectAsState()

    ScreenList {
        item {
            CollapsibleCard("Processor", Icons.Rounded.Memory, subtitle = cpu["Processor"], logo = VendorIcons.cpu(cpu["Processor"])) {
                InfoRows(cpu + cpuDetails, skip = setOf("Processor"))
            }
        }
        item {
            CollapsibleCard("Live core frequencies", Icons.Rounded.Speed, accent = MaterialTheme.colorScheme.tertiary) {
                cores.chunked(2).forEach { pair ->
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.padding(vertical = 6.dp)) {
                        pair.forEach { CoreCell(it, Modifier.weight(1f)) }
                        if (pair.size == 1) Spacer(Modifier.weight(1f))
                    }
                }
            }
        }
        item {
            CollapsibleCard("Graphics", Icons.Rounded.DeveloperBoard, subtitle = gpu["Renderer"], accent = MaterialTheme.colorScheme.secondary, logo = VendorIcons.gpu(gpu["Renderer"])) {
                InfoRows(gpu, skip = setOf("Renderer"))
            }
        }
        item {
            CollapsibleCard("Memory", Icons.Rounded.Memory, subtitle = formatBytes(ram.totalBytes), logo = VendorIcons.ram) {
                UsageBar("RAM", ram.fraction, "${formatBytes(ram.usedBytes)} used of ${formatBytes(ram.totalBytes)}")
                InfoRows(memory)
            }
        }
        item {
            CollapsibleCard("Storage", Icons.Rounded.SdStorage, subtitle = formatBytes(storage.totalBytes), logo = VendorIcons.storage) {
                UsageBar("Internal storage", storage.fraction, "${formatBytes(storage.usedBytes)} used of ${formatBytes(storage.totalBytes)}", MaterialTheme.colorScheme.tertiary)
                InfoRows(storageDetails)
            }
        }
    }
}

@Composable
private fun CoreCell(core: CoreFrequency, modifier: Modifier) {
    val max = core.maxMhz ?: 0
    val cur = core.currentMhz
    val fraction = if (cur != null && max > 0) cur.toFloat() / max else 0f
    Column(modifier.specsSurface(RoundedCornerShape(16.dp), MaterialTheme.colorScheme.surfaceContainerHigh).padding(12.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("Core ${core.index}", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (max > 0) Text(formatMhz(max), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Text(cur?.let { "$it MHz" } ?: "Offline", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.height(6.dp))
        LinearProgressIndicator(
            progress = { fraction.coerceIn(0f, 1f) },
            modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp)),
            strokeCap = StrokeCap.Round,
            drawStopIndicator = {},
            gapSize = 0.dp,
        )
    }
}

// ===================================================================== Device

@Composable
fun DeviceScreen(viewModel: MainViewModel) {
    val device by viewModel.deviceInfo.collectAsState()
    val display by viewModel.displayInfo.collectAsState()
    val cameras by viewModel.cameras.collectAsState()
    val system by viewModel.systemInfo.collectAsState()
    val extras by viewModel.systemExtras.collectAsState()
    ScreenList {
        item {
            CollapsibleCard("Device", Icons.Rounded.PhoneAndroid, subtitle = device["Model"]) {
                InfoRows(device.filterKeys { it !in setOf("Screen Size", "Resolution", "Density", "Refresh Rate") })
            }
        }
        item {
            CollapsibleCard("Display", Icons.Rounded.Smartphone, subtitle = display["Diagonal"], accent = MaterialTheme.colorScheme.secondary) {
                InfoRows(display)
            }
        }
        items(cameras, key = { it.title }) { cam ->
            CollapsibleCard(cam.title.substringBefore(" (id"), Icons.Rounded.CameraAlt, subtitle = cam.details["Resolution"], accent = MaterialTheme.colorScheme.tertiary, initiallyExpanded = false) {
                InfoRows(cam.details)
            }
        }
        item {
            CollapsibleCard("System", Icons.Rounded.Android, subtitle = "Android ${system["Android Version"].orEmpty()}") {
                InfoRows(system + extras)
            }
        }
    }
}

// ===================================================================== Power & thermal

@Composable
fun PowerScreen(viewModel: MainViewModel) {
    val batteryInfo by viewModel.batteryInfo.collectAsState()
    val battery by viewModel.battery.collectAsState()
    val thermal by viewModel.thermal.collectAsState()
    val stress by viewModel.thermalStress.collectAsState()
    // BatteryManager is already shown in the stress card; keep only kernel / hwmon sensors here.
    val raw = thermal.filter { it.source != "BatteryManager" }

    ScreenList {
        item { ThermalStressCard(stress) }
        item {
            SectionCard(
                "Battery",
                if (battery?.charging == true) Icons.Rounded.BatteryChargingFull else Icons.Rounded.BatteryStd,
                subtitle = batteryInfo["Status"],
                accent = MaterialTheme.colorScheme.tertiary,
            ) {
                battery?.let {
                    UsageBar("Charge", it.percent / 100f, batteryInfo["Health"]?.let { h -> "Health: $h" } ?: "", MaterialTheme.colorScheme.tertiary)
                }
                InfoRows(batteryInfo, skip = setOf("Level"))
            }
        }
        item {
            CollapsibleCard(
                "Raw thermal sensors",
                Icons.Rounded.Thermostat,
                subtitle = if (raw.isEmpty()) "Not readable on this device" else "${raw.size} kernel sensors",
                accent = MaterialTheme.colorScheme.error,
                initiallyExpanded = false,
            ) {
                if (raw.isEmpty()) {
                    Text(
                        "Android's SELinux blocks normal apps from reading the CPU temperature sensors on this device. " +
                            "The thermal status, headroom and battery temperature above come from official Android APIs and work without root.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                raw.forEachIndexed { i, t -> ThermalRow(t, i != raw.lastIndex) }
            }
        }
    }
}

/** Colour for PowerManager thermal status 0 (none) … 6 (shutdown). */
@Composable
fun thermalLevelColor(level: Int?): Color = when (level) {
    null, 0 -> Color(0xFF2E9E6B)
    1 -> Color(0xFF8BC34A)
    2 -> Color(0xFFE0A100)
    3 -> Color(0xFFE56A1F)
    else -> MaterialTheme.colorScheme.error
}

@Composable
private fun ThermalStressCard(stress: ThermalStress) {
    val color = thermalLevelColor(stress.level)
    SectionCard(
        "Thermal stress",
        Icons.Rounded.Speed,
        subtitle = when {
            stress.level == null -> "Requires Android 10+"
            else -> "Throttling: " + throttlingText(stress)
        },
        accent = color,
    ) {
        Row(verticalAlignment = Alignment.Bottom) {
            Column(Modifier.weight(1f)) {
                Text("System status", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(stress.status ?: "Unavailable", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, color = color)
            }
            Column(horizontalAlignment = Alignment.End) {
                Text("Battery", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(
                    stress.batteryCelsius?.let { String.format(Locale.US, "%.1f °C", it) } ?: "–",
                    style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold,
                    color = stress.batteryCelsius?.let { temperatureColor(it) } ?: MaterialTheme.colorScheme.onSurface,
                )
            }
        }
        Spacer(Modifier.height(12.dp))
        // 7-step level meter: None … Shutdown.
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.fillMaxWidth()) {
            HardwareProvider.THERMAL_LABELS.indices.forEach { i ->
                val on = stress.level != null && i <= stress.level
                Box(
                    Modifier.weight(1f).height(10.dp).clip(RoundedCornerShape(5.dp))
                        .background(if (on) thermalLevelColor(i) else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
                )
            }
        }
        Row(Modifier.fillMaxWidth().padding(top = 4.dp), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("Normal", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text("Shutdown", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Spacer(Modifier.height(14.dp))
        val headroom = stress.headroom
        if (headroom != null) {
            UsageBar(
                "Thermal headroom (${stress.forecastSeconds} s forecast)",
                headroom.coerceIn(0f, 1f),
                "100% is the point where Android throttles the CPU and GPU" +
                    if (headroom > 1f) String.format(Locale.US, " · currently %.0f%%", headroom * 100) else "",
                headroomColor(headroom),
            )
        } else {
            Text(
                if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) "Thermal headroom needs Android 11 or newer."
                else "Thermal headroom isn't reported by this device yet.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

fun throttlingText(stress: ThermalStress): String {
    val h = stress.headroom
    return when {
        (stress.level ?: 0) >= 3 -> "heavy"
        (stress.level ?: 0) >= 1 -> "light"
        h != null && h >= 1f -> "imminent"
        h != null && h >= 0.75f -> "approaching"
        else -> "none"
    }
}

@Composable
fun headroomColor(h: Float): Color = when {
    h < 0.5f -> Color(0xFF2E9E6B)
    h < 0.75f -> Color(0xFF8BC34A)
    h < 0.9f -> Color(0xFFE0A100)
    h < 1f -> Color(0xFFE56A1F)
    else -> MaterialTheme.colorScheme.error
}

@Composable
private fun ThermalRow(reading: ThermalReading, divider: Boolean) {
    val color = temperatureColor(reading.celsius)
    Column {
        Row(Modifier.fillMaxWidth().padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(reading.name, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                Text(reading.source, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Box(Modifier.clip(RoundedCornerShape(12.dp)).background(color.copy(alpha = 0.15f))) {
                Text(
                    String.format(Locale.US, "%.1f °C", reading.celsius),
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                    style = MaterialTheme.typography.labelLarge,
                    color = color,
                    fontWeight = FontWeight.Bold,
                )
            }
        }
        if (divider) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
    }
}

// ===================================================================== More (connectivity, features, codecs, DRM, sensors)

@Composable
fun MoreScreen(viewModel: MainViewModel) {
    val connectivity by viewModel.connectivity.collectAsState()
    val features by viewModel.features.collectAsState()
    val codecs by viewModel.codecs.collectAsState()
    val drm by viewModel.drm.collectAsState()
    val sensors by viewModel.sensors.collectAsState()
    var query by rememberSaveable { mutableStateOf("") }
    val filtered = remember(sensors, query) {
        if (query.isBlank()) sensors
        else sensors.filter { s -> listOf(s.name, s.vendor, s.type).any { it.contains(query, ignoreCase = true) } }
    }

    ScreenList {
        item {
            CollapsibleCard("Connectivity", Icons.Rounded.Wifi, subtitle = connectivity["Active Network"]) { InfoRows(connectivity) }
        }
        item {
            CollapsibleCard(
                "Features", Icons.Rounded.Fingerprint,
                subtitle = "${features.count { it.value == "Yes" }} supported",
                accent = MaterialTheme.colorScheme.secondary,
                initiallyExpanded = false,
            ) { FeatureChips(features) }
        }
        item {
            CollapsibleCard(
                "Media codecs", Icons.Rounded.Movie,
                subtitle = "${codecs.count { it.decode == "HW" || it.encode == "HW" }} hardware accelerated",
                accent = MaterialTheme.colorScheme.tertiary,
                initiallyExpanded = false,
            ) { CodecTable(codecs) }
        }
        item {
            CollapsibleCard("DRM", Icons.Rounded.Security, subtitle = drm["Widevine Security Level"]?.let { "Widevine $it" } ?: drm["Widevine"]) {
                InfoRows(drm)
            }
        }
        item {
            SectionCard("Sensors", Icons.Rounded.Sensors, subtitle = "${sensors.size} sensors", accent = MaterialTheme.colorScheme.secondary) {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    shape = RoundedCornerShape(24.dp),
                    leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                    placeholder = { Text("Search sensors") },
                    colors = OutlinedTextFieldDefaults.colors(unfocusedContainerColor = Color.Transparent, focusedContainerColor = Color.Transparent),
                )
                Spacer(Modifier.height(8.dp))
                filtered.forEachIndexed { i, s ->
                    Row(Modifier.padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                        IconBadge(Icons.Rounded.Sensors, MaterialTheme.colorScheme.secondary, size = 32)
                        Spacer(Modifier.width(12.dp))
                        Column {
                            Text(s.name, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                            Text(
                                listOf(s.type, s.vendor).filter { it.isNotBlank() }.joinToString(" · "),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    if (i != filtered.lastIndex) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                }
            }
        }
    }
}

@Composable
private fun FeatureChips(features: Map<String, String>) {
    // Supported first, then the rest.
    val sorted = features.entries.sortedBy { if (it.value == "No") 1 else 0 }
    sorted.forEachIndexed { i, (k, v) ->
        Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            val on = v != "No"
            Box(
                Modifier.size(10.dp).clip(CircleShape)
                    .background(if (on) Color(0xFF2E9E6B) else MaterialTheme.colorScheme.outlineVariant)
            )
            Spacer(Modifier.width(12.dp))
            Text(k, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
            Text(v, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium,
                color = if (on) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (i != sorted.lastIndex) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
    }
}

@Composable
private fun CodecTable(codecs: List<CodecSupport>) {
    Row(Modifier.fillMaxWidth().padding(bottom = 6.dp)) {
        Text("Codec", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
        Text("Decode", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.width(64.dp))
        Text("Encode", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.width(64.dp))
    }
    codecs.forEachIndexed { i, c ->
        Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(c.label, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                Text(c.mime, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            CodecBadge(c.decode, Modifier.width(64.dp))
            CodecBadge(c.encode, Modifier.width(64.dp))
        }
        if (i != codecs.lastIndex) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
    }
}

@Composable
private fun CodecBadge(value: String, modifier: Modifier) {
    val color = when (value) {
        "HW" -> Color(0xFF2E9E6B)
        "SW" -> MaterialTheme.colorScheme.secondary
        else -> MaterialTheme.colorScheme.outlineVariant
    }
    Box(modifier) {
        Text(
            value,
            modifier = Modifier.clip(RoundedCornerShape(8.dp)).background(color.copy(alpha = 0.15f)).padding(horizontal = 8.dp, vertical = 2.dp),
            color = color,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Bold,
        )
    }
}

// ===================================================================== About

@Composable
fun AboutContent() {
    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
        Text("Specs", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
        Text("Version 1.2.0", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(12.dp))
        InfoRow("Desktop app", "github.com/qcom-toolbox/specs")
        InfoRow("Android app", "github.com/qcom-toolbox/specs-android", showDivider = false)
    }
}
