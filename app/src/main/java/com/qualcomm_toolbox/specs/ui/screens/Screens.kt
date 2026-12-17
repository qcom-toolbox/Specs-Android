package com.qualcomm_toolbox.specs.ui.screens

import androidx.annotation.DrawableRes
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Android
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.BatteryStd
import androidx.compose.material.icons.rounded.CloudUpload
import androidx.compose.material.icons.rounded.DeveloperBoard
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Sensors
import androidx.compose.material.icons.rounded.SdStorage
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Thermostat
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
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
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.qualcomm_toolbox.specs.MainViewModel
import com.qualcomm_toolbox.specs.data.CoreFrequency
import com.qualcomm_toolbox.specs.data.HardwareProvider.Companion.formatBytes
import com.qualcomm_toolbox.specs.data.HardwareProvider.Companion.formatMhz
import com.qualcomm_toolbox.specs.data.ThermalReading
import com.qualcomm_toolbox.specs.ui.components.CardShape
import com.qualcomm_toolbox.specs.ui.components.IconBadge
import com.qualcomm_toolbox.specs.ui.components.InfoRow
import com.qualcomm_toolbox.specs.ui.components.InfoRows
import com.qualcomm_toolbox.specs.ui.components.SectionCard
import com.qualcomm_toolbox.specs.ui.components.StatTile
import com.qualcomm_toolbox.specs.ui.components.UsageBar
import com.qualcomm_toolbox.specs.ui.components.VendorIcons
import com.qualcomm_toolbox.specs.ui.components.VendorLogo
import com.qualcomm_toolbox.specs.ui.components.temperatureColor
import java.util.Locale

private val ScreenPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 24.dp)

@Composable
private fun ScreenList(content: LazyListScope.() -> Unit) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = ScreenPadding,
        verticalArrangement = Arrangement.spacedBy(12.dp),
        content = content,
    )
}

// ===================================================================== Overview

@Composable
fun OverviewScreen(viewModel: MainViewModel, onValidate: () -> Unit) {
    val cpu by viewModel.cpuInfo.collectAsState()
    val gpu by viewModel.gpuInfo.collectAsState()
    val device by viewModel.deviceInfo.collectAsState()
    val system by viewModel.systemInfo.collectAsState()
    val ram by viewModel.ram.collectAsState()
    val storage by viewModel.storage.collectAsState()
    val battery by viewModel.battery.collectAsState()
    val thermal by viewModel.thermal.collectAsState()

    ScreenList {
        item {
            Card(
                shape = CardShape,
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                ),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(Modifier.padding(24.dp)) {
                    Text(
                        device["Manufacturer"].orEmpty(),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.75f),
                    )
                    Text(
                        device["Model"].orEmpty(),
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Bold,
                    )
                    Spacer(Modifier.height(16.dp))
                    HeroLogoLine(VendorIcons.cpu(cpu["Processor"]), "Processor", cpu["Processor"] ?: "…")
                    HeroLogoLine(VendorIcons.gpu(gpu["Renderer"]), "Graphics", gpu["Renderer"] ?: "…")
                    HeroLogoLine(VendorIcons.ram, "Memory", device["Total RAM"] ?: "…")
                    HeroLogoLine(VendorIcons.storage, "Storage", device["Storage Total"] ?: "…")
                    HeroLine(Icons.Rounded.Android, "Android ${system["Android Version"].orEmpty()} · API ${system["API Level"].orEmpty()}")
                }
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                StatTile("CPU cores", cpu["Cores"] ?: "–", Icons.Rounded.Speed)
                StatTile(
                    "Battery",
                    battery?.let { String.format(Locale.US, "%.0f%%", it.percent) } ?: "–",
                    if (battery?.charging == true) Icons.Rounded.BatteryChargingFull else Icons.Rounded.BatteryStd,
                    MaterialTheme.colorScheme.tertiary,
                )
                val hottest = thermal.maxByOrNull { it.celsius }
                StatTile(
                    "Hottest",
                    hottest?.let { String.format(Locale.US, "%.0f °C", it.celsius) } ?: "–",
                    Icons.Rounded.Thermostat,
                    hottest?.let { temperatureColor(it.celsius) } ?: MaterialTheme.colorScheme.secondary,
                )
            }
        }
        item {
            SectionCard("Memory", Icons.Rounded.Memory, subtitle = formatBytes(ram.totalBytes), logo = VendorIcons.ram) {
                UsageBar("RAM", ram.fraction, "${formatBytes(ram.usedBytes)} used of ${formatBytes(ram.totalBytes)}")
            }
        }
        item {
            SectionCard("Storage", Icons.Rounded.SdStorage, subtitle = formatBytes(storage.totalBytes), logo = VendorIcons.storage) {
                UsageBar(
                    "Internal storage",
                    storage.fraction,
                    "${formatBytes(storage.usedBytes)} used of ${formatBytes(storage.totalBytes)}",
                    MaterialTheme.colorScheme.tertiary,
                )
            }
        }
        item {
            SectionCard(
                "Validate",
                Icons.Rounded.CloudUpload,
                subtitle = "Send this device's specs to a Specs server or save them as JSON, just like the desktop app.",
                accent = MaterialTheme.colorScheme.secondary,
            ) {
                FilledTonalButton(onClick = onValidate, modifier = Modifier.fillMaxWidth()) {
                    Icon(Icons.Rounded.CloudUpload, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Validate this device")
                }
            }
        }
    }
}

@Composable
private fun HeroLogoLine(@DrawableRes logo: Int, label: String, text: String) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(vertical = 5.dp)) {
        VendorLogo(logo, size = 36.dp)
        Spacer(Modifier.width(12.dp))
        Column {
            Text(
                label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.7f),
            )
            Text(text, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
private fun HeroLine(icon: androidx.compose.ui.graphics.vector.ImageVector, text: String) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(vertical = 3.dp)) {
        Icon(icon, contentDescription = null, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(10.dp))
        Text(text, style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

// ===================================================================== Hardware

@Composable
fun HardwareScreen(viewModel: MainViewModel) {
    val cpu by viewModel.cpuInfo.collectAsState()
    val cores by viewModel.cores.collectAsState()
    val gpu by viewModel.gpuInfo.collectAsState()

    ScreenList {
        item {
            SectionCard("Processor", Icons.Rounded.Memory, subtitle = cpu["Processor"], logo = VendorIcons.cpu(cpu["Processor"])) {
                InfoRows(cpu, skip = setOf("Processor"))
            }
        }
        item {
            SectionCard("Live core frequencies", Icons.Rounded.Speed, accent = MaterialTheme.colorScheme.tertiary) {
                cores.chunked(2).forEach { pair ->
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.padding(vertical = 6.dp)) {
                        pair.forEach { CoreCell(it, Modifier.weight(1f)) }
                        if (pair.size == 1) Spacer(Modifier.weight(1f))
                    }
                }
            }
        }
        item {
            SectionCard("Graphics", Icons.Rounded.DeveloperBoard, subtitle = gpu["Renderer"], accent = MaterialTheme.colorScheme.secondary, logo = VendorIcons.gpu(gpu["Renderer"])) {
                InfoRows(gpu, skip = setOf("Renderer"))
            }
        }
    }
}

@Composable
private fun CoreCell(core: CoreFrequency, modifier: Modifier) {
    val max = core.maxMhz ?: 0
    val cur = core.currentMhz
    val fraction = if (cur != null && max > 0) cur.toFloat() / max else 0f
    Surface(modifier = modifier, shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.surfaceContainerHigh) {
        Column(Modifier.padding(12.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("Core ${core.index}", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                if (max > 0) Text(formatMhz(max), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Text(
                cur?.let { "$it MHz" } ?: "Offline",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
            )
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
}

// ===================================================================== Device

@Composable
fun DeviceScreen(viewModel: MainViewModel) {
    val device by viewModel.deviceInfo.collectAsState()
    val system by viewModel.systemInfo.collectAsState()
    ScreenList {
        item {
            SectionCard("Device", Icons.Rounded.PhoneAndroid, subtitle = device["Model"]) { InfoRows(device) }
        }
        item {
            SectionCard("System", Icons.Rounded.Android, subtitle = "Android ${system["Android Version"].orEmpty()}", accent = MaterialTheme.colorScheme.tertiary) {
                InfoRows(system)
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
    val status by viewModel.thermalStatus.collectAsState()

    ScreenList {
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
            SectionCard(
                "Thermal sensors",
                Icons.Rounded.Thermostat,
                subtitle = buildString {
                    append("${thermal.size} sensors")
                    status?.let { append(" · Status: $it") }
                },
                accent = MaterialTheme.colorScheme.error,
            ) {
                if (thermal.isEmpty()) {
                    Text(
                        "No readable thermal sensors. This device restricts access to them.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                thermal.forEachIndexed { i, t -> ThermalRow(t, i != thermal.lastIndex) }
            }
        }
    }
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
            Surface(shape = RoundedCornerShape(12.dp), color = color.copy(alpha = 0.15f)) {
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

// ===================================================================== Sensors

@Composable
fun SensorsScreen(viewModel: MainViewModel) {
    val sensors by viewModel.sensors.collectAsState()
    var query by rememberSaveable { mutableStateOf("") }
    val filtered = remember(sensors, query) {
        if (query.isBlank()) sensors
        else sensors.filter { s -> listOf(s.name, s.vendor, s.type).any { it.contains(query, ignoreCase = true) } }
    }

    ScreenList {
        item {
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                shape = RoundedCornerShape(24.dp),
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                placeholder = { Text("Search ${sensors.size} sensors") },
            )
        }
        items(filtered, key = { "${it.name}|${it.vendor}|${it.type}" }) { s ->
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                    IconBadge(Icons.Rounded.Sensors, MaterialTheme.colorScheme.secondary, size = 36)
                    Spacer(Modifier.width(14.dp))
                    Column {
                        Text(s.name, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
                        Text(
                            listOf(s.type, s.vendor).filter { it.isNotBlank() }.joinToString(" · "),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
}

// ===================================================================== About

@Composable
fun AboutContent() {
    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
        Text("Specs", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
        Text("Version 1.1.0", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(12.dp))
        InfoRow("Desktop app", "github.com/qcom-toolbox/specs")
        InfoRow("Android app", "github.com/qcom-toolbox/specs-android", showDivider = false)
    }
}
