package com.qualcomm_toolbox.specs.ui.dashboard

import android.content.Context
import android.net.Uri
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Android
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.CloudUpload
import androidx.compose.material.icons.rounded.DeveloperBoard
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.SdStorage
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Thermostat
import androidx.compose.material.icons.rounded.Tv
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.ui.graphics.vector.ImageVector
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import java.io.File

/** Launcher-style spans on a 4-column grid. Names are persisted, so don't rename them. */
enum class BlockSize(val label: String, val cols: Int, val rows: Int) {
    Small("Small", 2, 1),
    Tall("Tall", 2, 2),
    Medium("Wide", 4, 1),
    Large("Large", 4, 2),
}

enum class BlockType(val label: String, val icon: ImageVector, val defaultSize: BlockSize) {
    Hero("Device header", Icons.Rounded.PhoneAndroid, BlockSize.Large),
    PhonePicture("Phone picture", Icons.Rounded.Image, BlockSize.Tall),
    BrandLogo("Brand logo", Icons.Rounded.Verified, BlockSize.Small),
    Cpu("Processor", Icons.Rounded.Memory, BlockSize.Medium),
    Cores("Core frequencies", Icons.Rounded.Speed, BlockSize.Large),
    Gpu("Graphics", Icons.Rounded.DeveloperBoard, BlockSize.Small),
    Ram("Memory", Icons.Rounded.Memory, BlockSize.Small),
    Storage("Storage", Icons.Rounded.SdStorage, BlockSize.Small),
    Battery("Battery", Icons.Rounded.BatteryChargingFull, BlockSize.Small),
    Temperature("Temperature", Icons.Rounded.Thermostat, BlockSize.Small),
    ThermalStress("Thermal stress", Icons.Rounded.Speed, BlockSize.Small),
    Display("Display", Icons.Rounded.Tv, BlockSize.Small),
    Camera("Camera", Icons.Rounded.CameraAlt, BlockSize.Small),
    Android("Android", Icons.Rounded.Android, BlockSize.Small),
    Network("Network", Icons.Rounded.Wifi, BlockSize.Small),
    Uptime("Uptime", Icons.Rounded.Schedule, BlockSize.Small),
    Validate("Validate", Icons.Rounded.CloudUpload, BlockSize.Medium),
}

data class Block(val type: BlockType, val size: BlockSize, val id: Long = nextId++)

private var nextId = 1L

data class DashboardState(
    val blocks: List<Block>,
    /** Bumped whenever an image changes so the UI reloads it. */
    val imageVersion: Int = 0,
)

/** Persists the home page layout and the imported pictures (copied into the app's private files). */
class DashboardStore(private val context: Context) {
    private val prefs = context.getSharedPreferences("dashboard", Context.MODE_PRIVATE)
    private val _state = MutableStateFlow(DashboardState(load()))
    val state: StateFlow<DashboardState> = _state.asStateFlow()

    val phoneImage: File get() = File(context.filesDir, "dashboard_phone.img")
    val logoImage: File get() = File(context.filesDir, "dashboard_logo.img")

    private fun load(): List<Block> {
        val raw = prefs.getString("layout_v2", null) ?: return DEFAULT
        return raw.split(",").mapNotNull { entry ->
            val (t, s) = entry.split(":").takeIf { it.size == 2 } ?: return@mapNotNull null
            val type = BlockType.entries.firstOrNull { it.name == t } ?: return@mapNotNull null
            Block(type, BlockSize.entries.firstOrNull { it.name == s } ?: type.defaultSize)
        }
    }

    private fun save(blocks: List<Block>) {
        _state.value = _state.value.copy(blocks = blocks)
        prefs.edit().putString("layout_v2", blocks.joinToString(",") { "${it.type.name}:${it.size.name}" }).apply()
    }

    /** Replace the whole order (used when a drag ends). */
    fun setBlocks(blocks: List<Block>) = save(blocks)

    fun resizeTo(id: Long, size: BlockSize) = save(_state.value.blocks.map { if (it.id == id) it.copy(size = size) else it })

    fun removeId(id: Long) = save(_state.value.blocks.filter { it.id != id })

    fun move(index: Int, delta: Int) {
        val list = _state.value.blocks.toMutableList()
        val target = index + delta
        if (index !in list.indices || target !in list.indices) return
        list.add(target, list.removeAt(index))
        save(list)
    }

    fun resize(index: Int) {
        val list = _state.value.blocks.toMutableList()
        val b = list.getOrNull(index) ?: return
        val next = BlockSize.entries[(b.size.ordinal + 1) % BlockSize.entries.size]
        list[index] = b.copy(size = next)
        save(list)
    }

    fun remove(index: Int) = save(_state.value.blocks.filterIndexed { i, _ -> i != index })

    fun add(type: BlockType) = save(_state.value.blocks + Block(type, type.defaultSize))

    fun reset() = save(DEFAULT)

    suspend fun importImage(uri: Uri, target: File) = withContext(Dispatchers.IO) {
        context.contentResolver.openInputStream(uri)?.use { input ->
            target.outputStream().use { input.copyTo(it) }
        }
        _state.value = _state.value.copy(imageVersion = _state.value.imageVersion + 1)
    }

    fun clearImage(target: File) {
        target.delete()
        _state.value = _state.value.copy(imageVersion = _state.value.imageVersion + 1)
    }

    companion object {
        val DEFAULT get() = listOf(
            Block(BlockType.Hero, BlockSize.Medium),
            Block(BlockType.PhonePicture, BlockSize.Tall),
            Block(BlockType.BrandLogo, BlockSize.Small),
            Block(BlockType.Battery, BlockSize.Small),
            Block(BlockType.Cpu, BlockSize.Medium),
            Block(BlockType.Gpu, BlockSize.Small),
            Block(BlockType.Ram, BlockSize.Small),
            Block(BlockType.Storage, BlockSize.Small),
            Block(BlockType.Temperature, BlockSize.Small),
            Block(BlockType.ThermalStress, BlockSize.Small),
            Block(BlockType.Cores, BlockSize.Medium),
            Block(BlockType.Display, BlockSize.Small),
            Block(BlockType.Camera, BlockSize.Small),
            Block(BlockType.Android, BlockSize.Small),
            Block(BlockType.Uptime, BlockSize.Small),
            Block(BlockType.Validate, BlockSize.Medium),
        )
    }
}
