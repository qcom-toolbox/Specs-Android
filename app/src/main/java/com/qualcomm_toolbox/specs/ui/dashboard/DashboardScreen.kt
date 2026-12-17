package com.qualcomm_toolbox.specs.ui.dashboard

import android.graphics.BitmapFactory
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Done
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.HideImage
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.qualcomm_toolbox.specs.MainViewModel
import com.qualcomm_toolbox.specs.data.HardwareProvider.Companion.formatBytes
import com.qualcomm_toolbox.specs.ui.components.IconBadge
import com.qualcomm_toolbox.specs.ui.components.SpecsCard
import com.qualcomm_toolbox.specs.ui.components.VendorIcons
import com.qualcomm_toolbox.specs.ui.components.VendorLogo
import com.qualcomm_toolbox.specs.ui.components.temperatureColor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Locale

/** What a regular stat block shows. */
private data class Stat(
    val title: String,
    val value: String,
    val subtitle: String? = null,
    val icon: ImageVector,
    val logo: Int? = null,
    val progress: Float? = null,
    val accent: Color? = null,
)

/** Everything the blocks need, collected once per frame. */
private class Snapshot(
    val cpu: Map<String, String>,
    val cpuDetails: Map<String, String>,
    val gpu: Map<String, String>,
    val device: Map<String, String>,
    val system: Map<String, String>,
    val extras: Map<String, String>,
    val display: Map<String, String>,
    val connectivity: Map<String, String>,
    val battery: Map<String, String>,
    val viewModel: MainViewModel,
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DashboardScreen(viewModel: MainViewModel, store: DashboardStore, onValidate: () -> Unit) {
    val state by store.state.collectAsState()
    var editing by rememberSaveable { mutableStateOf(false) }
    var showAdd by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    var pickTarget by remember { mutableStateOf<File?>(null) }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        val target = pickTarget
        if (uri != null && target != null) scope.launch { store.importImage(uri, target) }
    }
    fun pick(target: File) {
        pickTarget = target
        picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
    }

    val phone = rememberImage(store.phoneImage, state.imageVersion)
    val logo = rememberImage(store.logoImage, state.imageVersion)

    val snap = Snapshot(
        cpu = viewModel.cpuInfo.collectAsState().value,
        cpuDetails = viewModel.cpuDetails.collectAsState().value,
        gpu = viewModel.gpuInfo.collectAsState().value,
        device = viewModel.deviceInfo.collectAsState().value,
        system = viewModel.systemInfo.collectAsState().value,
        extras = viewModel.systemExtras.collectAsState().value,
        display = viewModel.displayInfo.collectAsState().value,
        connectivity = viewModel.connectivity.collectAsState().value,
        battery = viewModel.batteryInfo.collectAsState().value,
        viewModel = viewModel,
    )

    // Pack small blocks two per row; medium and large take the full width.
    val rows = remember(state.blocks) {
        val out = mutableListOf<List<Int>>()
        var pending: Int? = null
        state.blocks.forEachIndexed { i, b ->
            if (b.size == BlockSize.Small) {
                if (pending == null) pending = i else { out += listOf(pending!!, i); pending = null }
            } else {
                pending?.let { out += listOf(it); pending = null }
                out += listOf(i)
            }
        }
        pending?.let { out += listOf(it) }
        out
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 150.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item(key = "toolbar") {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                FilterChip(
                    selected = editing,
                    onClick = { editing = !editing },
                    label = { Text(if (editing) "Done" else "Customise") },
                    leadingIcon = { Icon(if (editing) Icons.Rounded.Done else Icons.Rounded.Edit, null, Modifier.size(18.dp)) },
                )
                AnimatedVisibility(editing) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        AssistChip(onClick = { showAdd = true }, label = { Text("Add block") },
                            leadingIcon = { Icon(Icons.Rounded.Add, null, Modifier.size(18.dp)) })
                        AssistChip(onClick = { store.reset() }, label = { Text("Reset") },
                            leadingIcon = { Icon(Icons.Rounded.Refresh, null, Modifier.size(18.dp)) },
                            colors = AssistChipDefaults.assistChipColors(leadingIconContentColor = MaterialTheme.colorScheme.error))
                    }
                }
            }
        }
        itemsIndexed(rows, key = { _, r -> r.joinToString("-") { "${state.blocks[it].type}$it" } }) { _, row ->
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.animateContentSize()) {
                row.forEach { index ->
                    val block = state.blocks[index]
                    Box(Modifier.weight(1f)) {
                        BlockCard(
                            block = block,
                            editing = editing,
                            onUp = { store.move(index, -1) },
                            onDown = { store.move(index, 1) },
                            onResize = { store.resize(index) },
                            onRemove = { store.remove(index) },
                        ) {
                            BlockContent(block, snap, phone, logo, editing,
                                onPickPhone = { pick(store.phoneImage) },
                                onPickLogo = { pick(store.logoImage) },
                                onClearPhone = { store.clearImage(store.phoneImage) },
                                onClearLogo = { store.clearImage(store.logoImage) },
                                onValidate = onValidate)
                        }
                    }
                }
                if (row.size == 1 && state.blocks[row[0]].size == BlockSize.Small) Spacer(Modifier.weight(1f))
            }
        }
    }

    if (showAdd) {
        ModalBottomSheet(onDismissRequest = { showAdd = false }, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
            Column(Modifier.padding(horizontal = 24.dp).navigationBarsPadding().verticalScroll(rememberScrollState())) {
                Text("Add a block", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(12.dp))
                BlockType.entries.forEach { t ->
                    Row(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp))
                            .clickable { store.add(t); showAdd = false }
                            .padding(vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        IconBadge(t.icon, size = 40)
                        Spacer(Modifier.width(14.dp))
                        Text(t.label, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                        val count = state.blocks.count { it.type == t }
                        if (count > 0) Text("on page", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                Spacer(Modifier.height(16.dp))
            }
        }
    }
}

@Composable
private fun rememberImage(file: File, version: Int): ImageBitmap? {
    val bmp by produceState<ImageBitmap?>(null, file, version) {
        value = withContext(Dispatchers.IO) {
            if (!file.exists()) return@withContext null
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(file.path, bounds)
            var sample = 1
            while (maxOf(bounds.outWidth, bounds.outHeight) / sample > 1600) sample *= 2
            BitmapFactory.decodeFile(file.path, BitmapFactory.Options().apply { inSampleSize = sample })?.asImageBitmap()
        }
    }
    return bmp
}

@Composable
private fun BlockCard(
    block: Block,
    editing: Boolean,
    onUp: () -> Unit,
    onDown: () -> Unit,
    onResize: () -> Unit,
    onRemove: () -> Unit,
    content: @Composable ColumnScope.() -> Unit,
) {
    val base = if (block.type == BlockType.Hero) MaterialTheme.colorScheme.primaryContainer else null
    SpecsCard(base = base, shape = RoundedCornerShape(if (block.size == BlockSize.Small) 24.dp else 28.dp), modifier = Modifier.fillMaxWidth()) {
        content()
        AnimatedVisibility(editing) {
            Row(
                Modifier.fillMaxWidth().padding(start = 6.dp, end = 6.dp, bottom = 6.dp)
                    .clip(RoundedCornerShape(16.dp)).background(MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.7f)),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                SmallAction(Icons.Rounded.ArrowUpward, "Move up", onUp)
                SmallAction(Icons.Rounded.ArrowDownward, "Move down", onDown)
                Box(
                    Modifier.size(32.dp).clip(CircleShape).clickable(onClick = onResize).background(MaterialTheme.colorScheme.primary.copy(alpha = 0.15f)),
                    contentAlignment = Alignment.Center,
                ) { Text(block.size.label, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold) }
                SmallAction(Icons.Rounded.Close, "Remove", onRemove, MaterialTheme.colorScheme.error)
            }
        }
    }
}

@Composable
private fun SmallAction(icon: ImageVector, description: String, onClick: () -> Unit, tint: Color = MaterialTheme.colorScheme.onSurfaceVariant) {
    IconButton(onClick = onClick, modifier = Modifier.size(40.dp)) { Icon(icon, description, tint = tint, modifier = Modifier.size(20.dp)) }
}

@Composable
private fun BlockContent(
    block: Block,
    s: Snapshot,
    phone: ImageBitmap?,
    logo: ImageBitmap?,
    editing: Boolean,
    onPickPhone: () -> Unit,
    onPickLogo: () -> Unit,
    onClearPhone: () -> Unit,
    onClearLogo: () -> Unit,
    onValidate: () -> Unit,
) {
    when (block.type) {
        BlockType.Hero -> HeroBlock(block.size, s, phone, logo, editing, onPickPhone, onPickLogo)
        BlockType.PhonePicture -> PictureBlock(block.size, phone, editing, "Add a photo of your phone", onPickPhone, onClearPhone) {
            Icon(Icons.Rounded.PhoneAndroid, null, Modifier.size(56.dp), tint = MaterialTheme.colorScheme.primary)
        }
        BlockType.BrandLogo -> PictureBlock(block.size, logo, editing, "Add the brand logo", onPickLogo, onClearLogo, fit = true) {
            BrandMonogram(s.device["Brand"] ?: s.device["Manufacturer"] ?: "?", if (block.size == BlockSize.Small) 64 else 96)
        }
        BlockType.Cores -> CoresBlock(block.size, s)
        BlockType.Validate -> Column(Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconBadge(block.type.icon, MaterialTheme.colorScheme.secondary, size = 36)
                Spacer(Modifier.width(12.dp))
                Text("Validate", style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
            }
            if (block.size != BlockSize.Small) {
                Spacer(Modifier.height(6.dp))
                Text("Share these specs with a Specs server or save them as JSON.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Spacer(Modifier.height(10.dp))
            FilledTonalButton(onClick = onValidate, modifier = Modifier.fillMaxWidth()) { Text(if (block.size == BlockSize.Small) "Send" else "Validate this device") }
        }
        else -> StatBlock(block.size, statFor(block.type, s))
    }
}

@Composable
private fun statFor(type: BlockType, s: Snapshot): Stat {
    val vm = s.viewModel
    return when (type) {
        BlockType.Cpu -> Stat("Processor", s.cpu["Processor"] ?: "…",
            listOfNotNull(s.cpu["Cores"]?.let { "$it cores" }, s.cpu["Clusters"]).joinToString(" · "),
            type.icon, VendorIcons.cpu(s.cpu["Processor"]))
        BlockType.Gpu -> Stat("Graphics", s.gpu["Renderer"] ?: "…", s.gpu["Vulkan"]?.let { "Vulkan $it" } ?: s.gpu["OpenGL ES"],
            type.icon, VendorIcons.gpu(s.gpu["Renderer"]))
        BlockType.Ram -> {
            val ram by vm.ram.collectAsState()
            Stat("Memory", formatBytes(ram.totalBytes), "${formatBytes(ram.usedBytes)} used", type.icon, VendorIcons.ram, ram.fraction)
        }
        BlockType.Storage -> {
            val st by vm.storage.collectAsState()
            Stat("Storage", formatBytes(st.totalBytes), "${formatBytes(st.totalBytes - st.usedBytes)} free", type.icon, VendorIcons.storage, st.fraction, MaterialTheme.colorScheme.tertiary)
        }
        BlockType.Battery -> {
            val b by vm.battery.collectAsState()
            Stat("Battery", b?.let { String.format(Locale.US, "%.0f%%", it.percent) } ?: "–",
                listOfNotNull(s.battery["Status"], s.battery["Temperature"]).joinToString(" · "),
                type.icon, progress = b?.percent?.div(100f), accent = MaterialTheme.colorScheme.tertiary)
        }
        BlockType.Temperature -> {
            val t by vm.thermal.collectAsState()
            val status by vm.thermalStatus.collectAsState()
            val hot = t.maxByOrNull { it.celsius }
            Stat("Hottest sensor", hot?.let { String.format(Locale.US, "%.0f °C", it.celsius) } ?: "–",
                listOfNotNull(hot?.name, status?.let { "Status: $it" }).joinToString(" · "),
                type.icon, accent = hot?.let { temperatureColor(it.celsius) } ?: MaterialTheme.colorScheme.error)
        }
        BlockType.Display -> Stat("Display",
            s.display["Supported Refresh Rates"]?.split(",")?.lastOrNull()?.trim() ?: s.display["Current Refresh Rate"] ?: "–",
            listOfNotNull(s.display["Diagonal"]?.substringBefore(" ("), s.display["Resolution"]).joinToString(" · "),
            type.icon, accent = MaterialTheme.colorScheme.secondary)
        BlockType.Camera -> {
            val cams by vm.cameras.collectAsState()
            val best = cams.mapNotNull { Regex("([\\d.]+) MP").find(it.details["Resolution"].orEmpty())?.groupValues?.get(1)?.toDoubleOrNull() }.maxOrNull()
            Stat("Main camera", best?.let { String.format(Locale.US, "%.0f MP", it) } ?: "–", "${cams.size} cameras", type.icon)
        }
        BlockType.Android -> Stat("Android", s.system["Android Version"] ?: "–",
            listOfNotNull(s.system["API Level"]?.let { "API $it" }, s.system["Security Patch"]).joinToString(" · "),
            type.icon, accent = Color(0xFF3DDC84))
        BlockType.Network -> Stat("Network", s.connectivity["Active Network"] ?: "–",
            listOfNotNull(s.connectivity["Wi-Fi Standards"], s.connectivity["Operator"]).joinToString(" · "),
            type.icon, accent = MaterialTheme.colorScheme.secondary)
        BlockType.Uptime -> Stat("Uptime", s.extras["Uptime"] ?: "–", "since last boot", type.icon, accent = MaterialTheme.colorScheme.tertiary)
        else -> Stat(type.label, "", null, type.icon)
    }
}

@Composable
private fun StatBlock(size: BlockSize, stat: Stat) {
    val accent = stat.accent ?: MaterialTheme.colorScheme.primary
    Column(Modifier.padding(16.dp).heightIn(min = if (size == BlockSize.Small) 110.dp else 0.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (stat.logo != null) VendorLogo(stat.logo, size = if (size == BlockSize.Large) 48.dp else 36.dp)
            else IconBadge(stat.icon, accent, size = if (size == BlockSize.Large) 48 else 36)
            if (size != BlockSize.Small) {
                Spacer(Modifier.width(12.dp))
                Text(stat.title, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
            }
        }
        Spacer(Modifier.height(10.dp))
        Text(
            stat.value,
            style = when (size) {
                BlockSize.Small -> MaterialTheme.typography.titleLarge
                BlockSize.Medium -> MaterialTheme.typography.titleLarge
                BlockSize.Large -> MaterialTheme.typography.headlineMedium
            },
            fontWeight = FontWeight.Bold,
            maxLines = if (size == BlockSize.Small) 2 else 3,
            overflow = TextOverflow.Ellipsis,
        )
        if (size == BlockSize.Small) {
            Text(stat.title, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        } else if (!stat.subtitle.isNullOrBlank()) {
            Text(stat.subtitle, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = if (size == BlockSize.Large) 3 else 1, overflow = TextOverflow.Ellipsis)
        }
        if (stat.progress != null) {
            Spacer(Modifier.height(10.dp))
            LinearProgressIndicator(
                progress = { stat.progress.coerceIn(0f, 1f) },
                modifier = Modifier.fillMaxWidth().height(if (size == BlockSize.Large) 12.dp else 8.dp).clip(CircleShape),
                color = accent,
                trackColor = accent.copy(alpha = 0.15f),
                strokeCap = StrokeCap.Round,
                drawStopIndicator = {},
                gapSize = 0.dp,
            )
        }
    }
}

@Composable
private fun CoresBlock(size: BlockSize, s: Snapshot) {
    val cores by s.viewModel.cores.collectAsState()
    Column(Modifier.padding(16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconBadge(BlockType.Cores.icon, MaterialTheme.colorScheme.tertiary, size = 36)
            if (size != BlockSize.Small) {
                Spacer(Modifier.width(12.dp))
                Text("Core frequencies", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        Spacer(Modifier.height(12.dp))
        // Vertical bars, one per core.
        Row(
            Modifier.fillMaxWidth().height(if (size == BlockSize.Large) 110.dp else 64.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.Bottom,
        ) {
            cores.forEach { c ->
                val f = if (c.currentMhz != null && (c.maxMhz ?: 0) > 0) c.currentMhz.toFloat() / c.maxMhz!! else 0f
                Box(Modifier.weight(1f).fillMaxSize(), contentAlignment = Alignment.BottomCenter) {
                    Box(Modifier.fillMaxSize().clip(RoundedCornerShape(6.dp)).background(MaterialTheme.colorScheme.tertiary.copy(alpha = 0.12f)))
                    Box(
                        Modifier.fillMaxWidth().fillMaxHeight(f.coerceIn(0.04f, 1f)).clip(RoundedCornerShape(6.dp))
                            .background(Brush.verticalGradient(listOf(MaterialTheme.colorScheme.tertiary, MaterialTheme.colorScheme.primary)))
                    )
                }
            }
        }
        if (size != BlockSize.Small) {
            Spacer(Modifier.height(6.dp))
            val avg = cores.mapNotNull { it.currentMhz }.takeIf { it.isNotEmpty() }?.average()
            Text(avg?.let { String.format(Locale.US, "Average %.0f MHz", it) } ?: "Frequencies unavailable",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun HeroBlock(
    size: BlockSize, s: Snapshot, phone: ImageBitmap?, logo: ImageBitmap?, editing: Boolean,
    onPickPhone: () -> Unit, onPickLogo: () -> Unit,
) {
    val on = MaterialTheme.colorScheme.onPrimaryContainer
    Row(Modifier.padding(20.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.clickable(enabled = editing, onClick = onPickLogo)) {
                    if (logo != null) {
                        Image(logo, null, Modifier.size(36.dp).clip(RoundedCornerShape(10.dp)), contentScale = ContentScale.Fit)
                    } else BrandMonogram(s.device["Brand"] ?: "?", 36)
                }
                Spacer(Modifier.width(10.dp))
                Text(s.device["Manufacturer"].orEmpty(), style = MaterialTheme.typography.labelLarge, color = on.copy(alpha = 0.75f))
            }
            Spacer(Modifier.height(6.dp))
            Text(s.device["Model"].orEmpty(), style = if (size == BlockSize.Small) MaterialTheme.typography.titleLarge else MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold, color = on)
            if (size != BlockSize.Small) {
                Spacer(Modifier.height(10.dp))
                HeroLine(VendorIcons.cpu(s.cpu["Processor"]), s.cpu["Processor"] ?: "…")
                HeroLine(VendorIcons.gpu(s.gpu["Renderer"]), s.gpu["Renderer"] ?: "…")
                if (size == BlockSize.Large) {
                    HeroLine(VendorIcons.ram, s.device["Total RAM"] ?: "…")
                    HeroLine(VendorIcons.storage, s.device["Storage Total"] ?: "…")
                }
                Text("Android ${s.system["Android Version"].orEmpty()} · API ${s.system["API Level"].orEmpty()}",
                    style = MaterialTheme.typography.bodyMedium, color = on.copy(alpha = 0.85f), modifier = Modifier.padding(top = 6.dp))
            }
        }
        if (size != BlockSize.Small) {
            Spacer(Modifier.width(12.dp))
            Box(
                Modifier.width(if (size == BlockSize.Large) 110.dp else 80.dp).aspectRatio(0.5f)
                    .clip(RoundedCornerShape(18.dp))
                    .background(if (phone == null) on.copy(alpha = 0.08f) else Color.Transparent)
                    .clickable(enabled = editing || phone == null, onClick = onPickPhone),
                contentAlignment = Alignment.Center,
            ) {
                if (phone != null) Image(phone, "Phone picture", Modifier.fillMaxSize(), contentScale = ContentScale.Fit)
                else Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(Icons.Rounded.AddPhotoAlternate, null, tint = on.copy(alpha = 0.7f))
                    Text("Add\nphoto", style = MaterialTheme.typography.labelSmall, color = on.copy(alpha = 0.7f), textAlign = TextAlign.Center)
                }
            }
        }
    }
}

@Composable
private fun HeroLine(logo: Int, text: String) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(vertical = 3.dp)) {
        VendorLogo(logo, size = 26.dp)
        Spacer(Modifier.width(10.dp))
        Text(text, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium,
            color = MaterialTheme.colorScheme.onPrimaryContainer, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun PictureBlock(
    size: BlockSize,
    image: ImageBitmap?,
    editing: Boolean,
    emptyText: String,
    onPick: () -> Unit,
    onClear: () -> Unit,
    fit: Boolean = false,
    placeholder: @Composable () -> Unit,
) {
    val height = when (size) { BlockSize.Small -> 140.dp; BlockSize.Medium -> 200.dp; BlockSize.Large -> 320.dp }
    Box(
        Modifier.fillMaxWidth().height(height).clickable(enabled = editing || image == null, onClick = onPick),
        contentAlignment = Alignment.Center,
    ) {
        if (image != null) {
            Image(image, null, Modifier.fillMaxSize().padding(if (fit) 16.dp else 0.dp),
                contentScale = if (fit) ContentScale.Fit else ContentScale.Crop)
            if (editing) {
                IconButton(onClick = onClear, modifier = Modifier.align(Alignment.TopEnd).padding(6.dp)
                    .clip(CircleShape).background(Color.Black.copy(alpha = 0.4f))) {
                    Icon(Icons.Rounded.HideImage, "Remove picture", tint = Color.White)
                }
            }
        } else {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                placeholder()
                Spacer(Modifier.height(8.dp))
                Text(emptyText, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
            }
        }
    }
}

/** Big gradient initials of the brand, used until a logo is imported. */
@Composable
fun BrandMonogram(brand: String, sizeDp: Int) {
    val letters = brand.trim().split(" ").filter { it.isNotBlank() }.take(2).joinToString("") { it.take(1) }
        .uppercase(Locale.US).ifEmpty { "?" }
    Box(
        Modifier.size(sizeDp.dp).clip(RoundedCornerShape((sizeDp * 0.28f).dp))
            .background(Brush.linearGradient(listOf(MaterialTheme.colorScheme.primary, MaterialTheme.colorScheme.tertiary))),
        contentAlignment = Alignment.Center,
    ) {
        Text(letters, color = MaterialTheme.colorScheme.onPrimary, fontWeight = FontWeight.Black, fontSize = (sizeDp * 0.42f).sp)
    }
}
