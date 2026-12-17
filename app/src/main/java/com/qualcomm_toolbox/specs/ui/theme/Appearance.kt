package com.qualcomm_toolbox.specs.ui.theme

import android.content.Context
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class ThemeMode(val label: String) { System("System"), Light("Light"), Dark("Dark") }

/** Colour palettes. [seed] == null means Material You (wallpaper colours, Android 12+). */
enum class Palette(val label: String, val seed: Color?) {
    Dynamic("Material You", null),
    Ocean("Ocean", Color(0xFF1A5CC4)),
    Teal("Teal", Color(0xFF00897B)),
    Forest("Forest", Color(0xFF2E7D32)),
    Lime("Lime", Color(0xFF7CB342)),
    Sunset("Sunset", Color(0xFFEF6C00)),
    Crimson("Crimson", Color(0xFFC62828)),
    Rose("Rose", Color(0xFFD81B60)),
    Grape("Grape", Color(0xFF7B1FA2)),
    Indigo("Indigo", Color(0xFF3949AB)),
    Snapdragon("Snapdragon", Color(0xFFE53935)),
    Mono("Monochrome", Color(0xFF616161)),
}

data class Appearance(
    val mode: ThemeMode = ThemeMode.System,
    val palette: Palette = Palette.Dynamic,
    /** Pure black backgrounds in dark mode. */
    val amoled: Boolean = false,
    /** Opacity of cards and bars, 0.15 – 1. */
    val surfaceAlpha: Float = 1f,
    /** Frosted, translucent "liquid glass" cards over a blurred colourful backdrop. */
    val liquidGlass: Boolean = false,
    /** Coloured gradient blobs behind the content. */
    val backdrop: Boolean = true,
)

val LocalAppearance = staticCompositionLocalOf { Appearance() }

/** Persists the appearance in SharedPreferences and exposes it as a flow. */
class AppearanceStore(context: Context) {
    private val prefs = context.getSharedPreferences("appearance", Context.MODE_PRIVATE)
    private val _state = MutableStateFlow(load())
    val state: StateFlow<Appearance> = _state.asStateFlow()

    private fun load() = Appearance(
        mode = enumOr(prefs.getString("mode", null), ThemeMode.System),
        palette = enumOr(prefs.getString("palette", null), Palette.Dynamic),
        amoled = prefs.getBoolean("amoled", false),
        surfaceAlpha = prefs.getFloat("alpha", 1f),
        liquidGlass = prefs.getBoolean("glass", false),
        backdrop = prefs.getBoolean("backdrop", true),
    )

    fun update(transform: (Appearance) -> Appearance) {
        val a = transform(_state.value)
        _state.value = a
        prefs.edit()
            .putString("mode", a.mode.name)
            .putString("palette", a.palette.name)
            .putBoolean("amoled", a.amoled)
            .putFloat("alpha", a.surfaceAlpha)
            .putBoolean("glass", a.liquidGlass)
            .putBoolean("backdrop", a.backdrop)
            .apply()
    }

    private inline fun <reified E : Enum<E>> enumOr(name: String?, default: E): E =
        enumValues<E>().firstOrNull { it.name == name } ?: default
}
