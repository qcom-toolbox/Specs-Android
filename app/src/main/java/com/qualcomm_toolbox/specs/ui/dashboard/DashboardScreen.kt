package com.qualcomm_toolbox.specs.ui.dashboard

import android.graphics.BitmapFactory
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.animateIntOffsetAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.HideImage
import androidx.compose.material.icons.rounded.OpenInFull
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.qualcomm_toolbox.specs.MainViewModel
import com.qualcomm_toolbox.specs.data.HardwareProvider.Companion.formatBytes
import com.qualcomm_toolbox.specs.ui.components.IconBadge
import com.qualcomm_toolbox.specs.ui.components.SpecsCard
import com.qualcomm_toolbox.specs.ui.components.VendorIcons
import com.qualcomm_toolbox.specs.ui.components.VendorLogo
import com.qualcomm_toolbox.specs.ui.components.temperatureColor
import com.qualcomm_toolbox.specs.ui.screens.headroomColor
import com.qualcomm_toolbox.specs.ui.screens.thermalLevelColor
import com.qualcomm_toolbox.specs.ui.screens.throttlingText
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Locale
import kotlin.math.roundToInt

private const val COLUMNS = 4
private val GAP = 12.dp
private val ROW_HEIGHT = 150.dp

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
    val gpu: Map<String, String>,
    val device: Map<String, String>,
    val system: Map<String, String>,
    val extras: Map<String, String>,
    val display: Map<String, String>,
    val connectivity: Map<String, String>,
    val battery: Map<String, String>,
    val viewModel: MainViewModel,
)

internal data class Cell(val col: Int, val row: Int)

/** Launcher-style auto arrange: each block goes to the first free spot (row by row) where it fits. */
internal fun pack(blocks: List<Block>): Map<Long, Cell> {
    val taken = mutableListOf<BooleanArray>()
    fun free(r: Int, c: Int, b: Block): Boolean {
        if (c + b.size.cols > COLUMNS) return false
        for (rr in r until r + b.size.rows) {
            while (taken.size <= rr) taken += BooleanArray(COLUMNS)
            for (cc in c until c + b.size.cols) if (taken[rr][cc]) return false
        }
        return true
    }
    val out = LinkedHashMap<Long, Cell>()
    for (b in blocks) {
        var r = 0
        place@ while (true) {
            for (c in 0 until COLUMNS) {
                if (free(r, c, b)) {
                    for (rr in r until r + b.size.rows) for (cc in c until c + b.size.cols) taken[rr][cc] = true
                    out[b.id] = Cell(c, r)
                    break@place
                }
            }
            r++
        }
    }
    return out
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DashboardScreen(
    viewModel: MainViewModel,
    store: DashboardStore,
    editing: Boolean,
    onEditingChange: (Boolean) -> Unit,
    onValidate: () -> Unit,
) {
    val state by store.state.collectAsState()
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
        gpu = viewModel.gpuInfo.collectAsState().value,
        device = viewModel.deviceInfo.collectAsState().value,
        system = viewModel.systemInfo.collectAsState().value,
        extras = viewModel.systemExtras.collectAsState().value,
        display = viewModel.displayInfo.collectAsState().value,
        connectivity = viewModel.connectivity.collectAsState().value,
        battery = viewModel.batteryInfo.collectAsState().value,
        viewModel = viewModel,
    )

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState())
            .padding(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 150.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        AnimatedVisibility(editing) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    AssistChip(onClick = { showAdd = true }, label = { Text("Add block") },
                        leadingIcon = { Icon(Icons.Rounded.Add, null, Modifier.size(18.dp)) })
                    AssistChip(onClick = { store.reset() }, label = { Text("Reset layout") },
                        leadingIcon = { Icon(Icons.Rounded.Refresh, null, Modifier.size(18.dp)) },
                        colors = AssistChipDefaults.assistChipColors(leadingIconContentColor = MaterialTheme.colorScheme.error))
                }
                Text(
                    "Long-press and drag a block to move it · drag ⤢ to resize · × to remove",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        LauncherGrid(
            blocks = state.blocks,
            editing = editing,
            onStartEdit = { onEditingChange(true) },
            onCommit = store::setBlocks,
            onRemove = { b -> store.removeId(b.id) },
        ) { block ->
            BlockContent(block, snap, phone, logo, editing,
                onPickPhone = { pick(store.phoneImage) },
                onPickLogo = { pick(store.logoImage) },
                onClearPhone = { store.clearImage(store.phoneImage) },
                onClearLogo = { store.clearImage(store.logoImage) },
                onValidate = onValidate)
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
                        if (state.blocks.any { it.type == t }) {
                            Text("on page", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
                Spacer(Modifier.height(16.dp))
            }
        }
    }
}

/**
 * Home-screen style grid: blocks snap to a 4-column grid, long-press picks a block up, dragging it
 * over another block moves it there and everything else re-flows around it.
 */
@Composable
private fun LauncherGrid(
    blocks: List<Block>,
    editing: Boolean,
    onStartEdit: () -> Unit,
    onCommit: (List<Block>) -> Unit,
    onRemove: (Block) -> Unit,
    content: @Composable (Block) -> Unit,
) {
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val density = LocalDensity.current
        val haptics = LocalHapticFeedback.current
        val gapPx = with(density) { GAP.toPx() }
        val rowPx = with(density) { ROW_HEIGHT.toPx() }
        val cellPx = (constraints.maxWidth - gapPx * (COLUMNS - 1)) / COLUMNS

        var order by remember { mutableStateOf(blocks) }
        var draggingId by remember { mutableStateOf<Long?>(null) }
        var dragOffset by remember { mutableStateOf(Offset.Zero) }
        var lastHover by remember { mutableStateOf<Long?>(null) }
        // Live resize: the block follows the finger, the span snaps to the grid as it goes.
        var resizingId by remember { mutableStateOf<Long?>(null) }
        var liveSize by remember { mutableStateOf(Offset.Zero) }
        var grab by remember { mutableStateOf(Offset.Zero) }
        var gridCoords by remember { mutableStateOf<LayoutCoordinates?>(null) }
        LaunchedEffect(blocks) { if (draggingId == null && resizingId == null) order = blocks }

        val placement = remember(order) { pack(order) }
        fun topLeft(cell: Cell) = Offset(cell.col * (cellPx + gapPx), cell.row * (rowPx + gapPx))
        fun sizeOf(b: Block) = Offset(b.size.cols * cellPx + (b.size.cols - 1) * gapPx, b.size.rows * rowPx + (b.size.rows - 1) * gapPx)

        val totalRows = order.maxOfOrNull { b -> (placement[b.id]?.row ?: 0) + b.size.rows } ?: 0
        val totalHeight = with(density) { (totalRows * rowPx + (totalRows - 1).coerceAtLeast(0) * gapPx).toDp() }

        // Launcher-like jiggle while editing (no animation running otherwise).
        val wiggleState = if (editing) {
            rememberInfiniteTransition(label = "wiggle").animateFloat(
                -0.6f, 0.6f, infiniteRepeatable(tween(260), RepeatMode.Reverse), label = "angle",
            )
        } else null

        val maxW = constraints.maxWidth.toFloat()
        val maxH = BlockSize.MAX_ROWS * rowPx + (BlockSize.MAX_ROWS - 1) * gapPx
        fun spanFor(w: Float, h: Float) = BlockSize.of(
            ((w + gapPx) / (cellPx + gapPx)).roundToInt(),
            ((h + gapPx) / (rowPx + gapPx)).roundToInt(),
        )

        Box(Modifier.fillMaxWidth().height(totalHeight).onGloballyPositioned { gridCoords = it }) {
            order.forEachIndexed { index, block ->
                key(block.id) {
                    val cell = placement[block.id] ?: Cell(0, 0)
                    val base = topLeft(cell)
                    val isDragged = draggingId == block.id
                    val animated by animateIntOffsetAsState(
                        IntOffset(base.x.roundToInt(), base.y.roundToInt()),
                        spring(stiffness = 500f, dampingRatio = 0.8f),
                        label = "pos",
                    )
                    val pos = if (isDragged) IntOffset((base.x + dragOffset.x).roundToInt(), (base.y + dragOffset.y).roundToInt()) else animated
                    val isResizing = resizingId == block.id
                    val scale by animateFloatAsState(if (isDragged) 1.06f else 1f, label = "lift")
                    val target = sizeOf(block)
                    val animW by animateFloatAsState(target.x, spring(stiffness = 600f, dampingRatio = 0.85f), label = "w")
                    val animH by animateFloatAsState(target.y, spring(stiffness = 600f, dampingRatio = 0.85f), label = "h")
                    val sz = if (isResizing) liveSize else Offset(animW, animH)
                    var handleCoords by remember { mutableStateOf<LayoutCoordinates?>(null) }

                    Box(
                        Modifier
                            .offset { pos }
                            .size(with(density) { sz.x.toDp() }, with(density) { sz.y.toDp() })
                            .zIndex(if (isDragged || isResizing) 10f else 0f)
                            .graphicsLayer {
                                scaleX = scale; scaleY = scale
                                rotationZ = if (!isDragged) (wiggleState?.value ?: 0f) * (if (index % 2 == 0) 1 else -1) else 0f
                            }
                            .shadow(if (isDragged || isResizing) 16.dp else 0.dp, RoundedCornerShape(24.dp))
                            .pointerInput(block.id, cellPx) {
                                detectDragGesturesAfterLongPress(
                                    onDragStart = {
                                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                        onStartEdit()
                                        draggingId = block.id
                                        dragOffset = Offset.Zero
                                        lastHover = null
                                    },
                                    onDrag = { change, amount ->
                                        change.consume()
                                        dragOffset += amount
                                        val current = order
                                        val me = current.firstOrNull { it.id == block.id } ?: return@detectDragGesturesAfterLongPress
                                        val myPlace = pack(current)
                                        val myBase = topLeft(myPlace[me.id] ?: return@detectDragGesturesAfterLongPress)
                                        val center = myBase + dragOffset + sizeOf(me) / 2f
                                        val hover = current.firstOrNull { other ->
                                            if (other.id == me.id) return@firstOrNull false
                                            val tl = topLeft(myPlace[other.id] ?: return@firstOrNull false)
                                            val s = sizeOf(other)
                                            center.x in tl.x..(tl.x + s.x) && center.y in tl.y..(tl.y + s.y)
                                        }
                                        if (hover == null) { lastHover = null; return@detectDragGesturesAfterLongPress }
                                        if (hover.id == lastHover) return@detectDragGesturesAfterLongPress
                                        lastHover = hover.id
                                        val newOrder = current.toMutableList().apply {
                                            remove(me)
                                            add(current.indexOf(hover).coerceAtMost(size), me)
                                        }
                                        val newBase = topLeft(pack(newOrder)[me.id] ?: return@detectDragGesturesAfterLongPress)
                                        // Keep the block under the finger while the grid re-flows.
                                        dragOffset += myBase - newBase
                                        order = newOrder
                                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    },
                                    onDragEnd = {
                                        draggingId = null
                                        dragOffset = Offset.Zero
                                        onCommit(order)
                                    },
                                    onDragCancel = {
                                        draggingId = null
                                        dragOffset = Offset.Zero
                                        onCommit(order)
                                    },
                                )
                            },
                    ) {
                        val base0 = if (block.type == BlockType.Hero) MaterialTheme.colorScheme.primaryContainer else null
                        SpecsCard(base = base0, shape = RoundedCornerShape(24.dp), modifier = Modifier.fillMaxSize()) {
                            content(block)
                        }
                        androidx.compose.animation.AnimatedVisibility(
                            editing && !isDragged,
                            enter = fadeIn() + scaleIn(),
                            exit = fadeOut() + scaleOut(),
                            modifier = Modifier.align(Alignment.TopEnd),
                        ) {
                            EditBadge(Icons.Rounded.Close, "Remove", MaterialTheme.colorScheme.error) { onRemove(block) }
                        }
                        if (isResizing) {
                            // Size read-out while resizing, e.g. "3×2".
                            Box(
                                Modifier.align(Alignment.Center).clip(RoundedCornerShape(12.dp))
                                    .background(Color.Black.copy(alpha = 0.55f)).padding(horizontal = 14.dp, vertical = 6.dp),
                            ) { Text(block.size.label, color = Color.White, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold) }
                        }
                        androidx.compose.animation.AnimatedVisibility(
                            editing && !isDragged,
                            enter = fadeIn() + scaleIn(),
                            exit = fadeOut() + scaleOut(),
                            modifier = Modifier.align(Alignment.BottomEnd),
                        ) {
                            // Drag this corner to resize; positions are measured in the (static) grid's
                            // coordinates because the handle itself moves with the corner.
                            Box(
                                Modifier
                                    .onGloballyPositioned { handleCoords = it }
                                    .pointerInput(block.id, cellPx) {
                                        detectDragGestures(
                                            onDragStart = { start ->
                                                val g = gridCoords ?: return@detectDragGestures
                                                val h = handleCoords ?: return@detectDragGestures
                                                val p = g.localPositionOf(h, start)
                                                val me = order.firstOrNull { it.id == block.id } ?: return@detectDragGestures
                                                val tl = topLeft(pack(order)[me.id] ?: return@detectDragGestures)
                                                liveSize = sizeOf(me)
                                                grab = tl + liveSize - p
                                                resizingId = block.id
                                                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                            },
                                            onDrag = { change, _ ->
                                                change.consume()
                                                val g = gridCoords ?: return@detectDragGestures
                                                val h = handleCoords ?: return@detectDragGestures
                                                val p = g.localPositionOf(h, change.position)
                                                val me = order.firstOrNull { it.id == block.id } ?: return@detectDragGestures
                                                val tl = topLeft(pack(order)[me.id] ?: return@detectDragGestures)
                                                val w = (p.x + grab.x - tl.x).coerceIn(cellPx * 0.75f, maxW - tl.x)
                                                val hh = (p.y + grab.y - tl.y).coerceIn(rowPx * 0.75f, maxH)
                                                liveSize = Offset(w, hh)
                                                val span = spanFor(w, hh)
                                                if (span != me.size) {
                                                    order = order.map { if (it.id == me.id) it.copy(size = span) else it }
                                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                }
                                            },
                                            onDragEnd = { resizingId = null; onCommit(order) },
                                            onDragCancel = { resizingId = null; onCommit(order) },
                                        )
                                    },
                            ) {
                                EditBadge(Icons.Rounded.OpenInFull, "Drag to resize (${block.size.label})", MaterialTheme.colorScheme.primary, null)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun EditBadge(icon: ImageVector, description: String, color: Color, onClick: (() -> Unit)?) {
    Box(
        Modifier.padding(6.dp).size(30.dp).shadow(4.dp, CircleShape).clip(CircleShape)
            .background(color).then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, description, tint = Color.White, modifier = Modifier.size(16.dp))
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
        BlockType.Hero -> HeroBlock(block.size, s)
        BlockType.PhonePicture -> PictureBlock(phone, editing, "Tap to add a photo of your phone", onPickPhone, onClearPhone) {
            Icon(Icons.Rounded.AddPhotoAlternate, null, Modifier.size(44.dp), tint = MaterialTheme.colorScheme.primary)
        }
        BlockType.BrandLogo -> PictureBlock(logo, editing, "Tap to add the brand logo", onPickLogo, onClearLogo, fit = true) {
            BrandMonogram(s.device["Brand"] ?: s.device["Manufacturer"] ?: "?", if (block.size.rows == 1) 52 else 88)
        }
        BlockType.Cores -> CoresBlock(block.size, s)
        BlockType.Validate -> Column(Modifier.fillMaxSize().padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconBadge(block.type.icon, MaterialTheme.colorScheme.secondary, size = 36)
                Spacer(Modifier.width(12.dp))
                Text("Validate", style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            if (block.size.cols >= 3 || block.size.rows >= 2) {
                Spacer(Modifier.height(6.dp))
                Text("Share these specs with a Specs server or save them as JSON.",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 3)
            }
            Spacer(Modifier.weight(1f))
            if (block.size.cols == 1) {
                IconButton(onClick = onValidate) { Icon(block.type.icon, "Validate") }
            } else {
                FilledTonalButton(onClick = onValidate, modifier = Modifier.fillMaxWidth()) {
                    Text(if (block.size.cols == 2) "Send" else "Validate this device", maxLines = 1)
                }
            }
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
            // Exact °C from BatteryManager (CPU sensors are blocked by SELinux on most phones).
            val st by vm.thermalStress.collectAsState()
            Stat("Battery temperature", st.batteryCelsius?.let { String.format(Locale.US, "%.1f °C", it) } ?: "–",
                st.status?.let { "Thermal status: $it" },
                type.icon, accent = st.batteryCelsius?.let { temperatureColor(it) } ?: MaterialTheme.colorScheme.error)
        }
        BlockType.ThermalStress -> {
            val st by vm.thermalStress.collectAsState()
            Stat("Thermal stress", st.status ?: "–",
                listOfNotNull(
                    st.headroom?.let { String.format(Locale.US, "Headroom %.0f%%", it * 100) },
                    "Throttling: ${throttlingText(st)}",
                ).joinToString(" · "),
                type.icon,
                progress = st.headroom?.coerceIn(0f, 1f),
                accent = st.headroom?.let { headroomColor(it) } ?: thermalLevelColor(st.level))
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
        BlockType.VendorOs -> Stat("Vendor OS", vm.vendorOs.display,
            s.system["Build ID"]?.let { "Build $it" }, type.icon, accent = MaterialTheme.colorScheme.secondary)
        BlockType.Software -> {
            val v = vm.vendorOs
            val android = "Android ${s.system["Android Version"] ?: "–"}"
            Stat("Software",
                if (v.name == "Android") android else "${v.display} · $android",
                listOfNotNull(s.system["API Level"]?.let { "API $it" }, s.system["Security Patch"]?.let { "Patch $it" }).joinToString(" · "),
                type.icon, accent = Color(0xFF3DDC84))
        }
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
    val big = size.rows == 2
    Column(Modifier.fillMaxSize().padding(16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (stat.logo != null) VendorLogo(stat.logo, size = if (big) 48.dp else 34.dp)
            else IconBadge(stat.icon, accent, size = if (big) 48 else 34)
            if (size.cols >= 3 || (big && size.cols >= 2)) {
                Spacer(Modifier.width(12.dp))
                Text(stat.title, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
            }
        }
        Spacer(Modifier.height(if (big) 14.dp else 8.dp))
        Text(
            stat.value,
            style = when {
                size.cols == 1 -> MaterialTheme.typography.titleMedium
                !big -> MaterialTheme.typography.titleLarge
                size.cols <= 2 -> MaterialTheme.typography.headlineSmall
                else -> MaterialTheme.typography.headlineMedium
            },
            fontWeight = FontWeight.Bold,
            maxLines = if (big || size.cols == 1) 3 else 1,
            overflow = TextOverflow.Ellipsis,
        )
        if (size.cols == 1) {
            // Tiny 1-column block: icon and value only.
        } else if (size.cols <= 2 && !big) {
            Text(stat.title, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
        } else if (!stat.subtitle.isNullOrBlank()) {
            Text(stat.subtitle, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = if (big) 4 else 1, overflow = TextOverflow.Ellipsis)
        }
        Spacer(Modifier.weight(1f))
        if (stat.progress != null) {
            LinearProgressIndicator(
                progress = { stat.progress.coerceIn(0f, 1f) },
                modifier = Modifier.fillMaxWidth().height(if (big) 12.dp else 8.dp).clip(CircleShape),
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
    Column(Modifier.fillMaxSize().padding(16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconBadge(BlockType.Cores.icon, MaterialTheme.colorScheme.tertiary, size = 30)
            Spacer(Modifier.width(10.dp))
            val avg = cores.mapNotNull { it.currentMhz }.takeIf { it.isNotEmpty() }?.average()
            Text(
                if (size.cols == 4) avg?.let { String.format(Locale.US, "Cores · avg %.0f MHz", it) } ?: "Core frequencies"
                else "Cores",
                style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1,
            )
        }
        Spacer(Modifier.height(10.dp))
        Row(
            Modifier.fillMaxWidth().weight(1f),
            horizontalArrangement = Arrangement.spacedBy(5.dp),
            verticalAlignment = Alignment.Bottom,
        ) {
            cores.forEach { c ->
                val f = if (c.currentMhz != null && (c.maxMhz ?: 0) > 0) c.currentMhz.toFloat() / c.maxMhz!! else 0f
                val animated by animateFloatAsState(f.coerceIn(0.04f, 1f), label = "core")
                Box(Modifier.weight(1f).fillMaxHeight(), contentAlignment = Alignment.BottomCenter) {
                    Box(Modifier.fillMaxSize().clip(RoundedCornerShape(6.dp)).background(MaterialTheme.colorScheme.tertiary.copy(alpha = 0.12f)))
                    Box(
                        Modifier.fillMaxWidth().fillMaxHeight(animated).clip(RoundedCornerShape(6.dp))
                            .background(Brush.verticalGradient(listOf(MaterialTheme.colorScheme.tertiary, MaterialTheme.colorScheme.primary)))
                    )
                }
            }
        }
    }
}

/** Device header: brand, model and the key specs. Photo and logo have their own blocks. */
@Composable
private fun HeroBlock(size: BlockSize, s: Snapshot) {
    val on = MaterialTheme.colorScheme.onPrimaryContainer
    Column(Modifier.fillMaxSize().padding(horizontal = 20.dp, vertical = 16.dp)) {
        Text(s.device["Manufacturer"].orEmpty(), style = MaterialTheme.typography.labelLarge, color = on.copy(alpha = 0.75f), maxLines = 1)
        Text(
            s.device["Model"].orEmpty(),
            style = if (size.cols <= 2) MaterialTheme.typography.titleLarge else MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold, color = on, maxLines = if (size.cols <= 2) 2 else 1, overflow = TextOverflow.Ellipsis,
        )
        when {
            size.rows == 2 -> {
                Spacer(Modifier.height(10.dp))
                HeroLine(VendorIcons.cpu(s.cpu["Processor"]), s.cpu["Processor"] ?: "…")
                HeroLine(VendorIcons.gpu(s.gpu["Renderer"]), s.gpu["Renderer"] ?: "…")
                HeroLine(VendorIcons.ram, s.device["Total RAM"] ?: "…")
                HeroLine(VendorIcons.storage, s.device["Storage Total"] ?: "…")
                Spacer(Modifier.weight(1f))
                Text("Android ${s.system["Android Version"].orEmpty()} · API ${s.system["API Level"].orEmpty()}",
                    style = MaterialTheme.typography.bodyMedium, color = on.copy(alpha = 0.85f), maxLines = 1)
            }
            size.cols >= 3 -> {
                Spacer(Modifier.weight(1f))
                HeroLine(VendorIcons.cpu(s.cpu["Processor"]), s.cpu["Processor"] ?: "…")
                Text("Android ${s.system["Android Version"].orEmpty()} · ${s.device["Total RAM"].orEmpty()} RAM",
                    style = MaterialTheme.typography.bodyMedium, color = on.copy(alpha = 0.85f), maxLines = 1)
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
    image: ImageBitmap?,
    editing: Boolean,
    emptyText: String,
    onPick: () -> Unit,
    onClear: () -> Unit,
    fit: Boolean = false,
    placeholder: @Composable () -> Unit,
) {
    Box(
        Modifier.fillMaxSize().clickable(enabled = editing || image == null, onClick = onPick),
        contentAlignment = Alignment.Center,
    ) {
        if (image != null) {
            Image(image, null, Modifier.fillMaxSize().padding(if (fit) 14.dp else 0.dp),
                contentScale = if (fit) ContentScale.Fit else ContentScale.Crop)
            if (editing) {
                IconButton(onClick = onClear, modifier = Modifier.align(Alignment.TopStart).padding(6.dp).size(32.dp)
                    .clip(CircleShape).background(Color.Black.copy(alpha = 0.45f))) {
                    Icon(Icons.Rounded.HideImage, "Remove picture", tint = Color.White, modifier = Modifier.size(18.dp))
                }
            }
        } else {
            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(10.dp)) {
                placeholder()
                Spacer(Modifier.height(6.dp))
                Text(emptyText, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center, maxLines = 2)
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
