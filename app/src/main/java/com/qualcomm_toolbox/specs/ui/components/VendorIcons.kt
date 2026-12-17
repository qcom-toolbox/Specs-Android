package com.qualcomm_toolbox.specs.ui.components

import androidx.annotation.DrawableRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.qualcomm_toolbox.specs.R

/**
 * Vendor logos, same artwork and same matching rules as the desktop Specs app (InfoPanel.java),
 * plus the Android specific cases (Dimensity, Tensor/Exynos).
 */
object VendorIcons {

    @DrawableRes
    fun cpu(name: String?): Int {
        val n = name.orEmpty().lowercase()
        return when {
            n.contains("intel") -> R.drawable.ic_intel_cpu
            n.contains("amd") || n.contains("ryzen") -> R.drawable.ic_amd
            n.contains("apple") -> R.drawable.ic_apple_cpu
            n.contains("snapdragon") || n.contains("qualcomm") -> R.drawable.ic_snapdragon
            n.contains("helio") -> R.drawable.ic_helio
            n.contains("mediatek") || n.contains("dimensity") || n.startsWith("mt") -> R.drawable.ic_mediatek
            n.contains("arm") || n.contains("tensor") || n.contains("exynos") -> R.drawable.ic_arm
            else -> R.drawable.ic_unknown_cpu
        }
    }

    @DrawableRes
    fun gpu(name: String?): Int {
        val n = name.orEmpty().lowercase()
        return when {
            n.contains("adreno") -> R.drawable.ic_adreno
            n.contains("mali") || n.contains("immortalis") -> R.drawable.ic_mali
            n.contains("powervr") || n.contains("xclipse") -> R.drawable.ic_arm
            n.contains("nvidia") || n.contains("geforce") || n.contains("tegra") -> R.drawable.ic_nvidia
            n.contains("radeon") || n.contains("amd") -> R.drawable.ic_amd_radeon
            n.contains("intel") -> R.drawable.ic_intel_gpu
            n.contains("apple") -> R.drawable.ic_apple_gpu
            n.contains("swiftshader") || n.contains("emulat") || n.contains("virtual") || n.contains("llvmpipe") ->
                R.drawable.ic_virtual_machine
            else -> R.drawable.ic_unknown_gpu
        }
    }

    val ram: Int get() = R.drawable.ic_ram

    val storage: Int get() = R.drawable.ic_storage
}

/** A logo on a light rounded tile so dark logos stay visible in dark mode. */
@Composable
fun VendorLogo(@DrawableRes res: Int, size: Dp = 44.dp, modifier: Modifier = Modifier) {
    Box(
        modifier
            .size(size)
            .clip(RoundedCornerShape(size * 0.28f))
            .background(Color.White.copy(alpha = if (MaterialTheme.colorScheme.surface.luminance() < 0.5f) 0.92f else 1f)),
        contentAlignment = Alignment.Center,
    ) {
        Image(painterResource(res), contentDescription = null, modifier = Modifier.padding(size * 0.12f).size(size))
    }
}

private fun Color.luminance(): Float = 0.2126f * red + 0.7152f * green + 0.0722f * blue
