package com.qualcomm_toolbox.specs.ui.screens

import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Contrast
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.Opacity
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Wallpaper
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.qualcomm_toolbox.specs.ui.components.IconBadge
import com.qualcomm_toolbox.specs.ui.theme.Appearance
import com.qualcomm_toolbox.specs.ui.theme.Palette
import com.qualcomm_toolbox.specs.ui.theme.ThemeMode
import com.qualcomm_toolbox.specs.ui.theme.seedScheme

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun AppearanceSheet(
    appearance: Appearance,
    onChange: ((Appearance) -> Appearance) -> Unit,
    onDismiss: () -> Unit,
) {
    // Keep the sheet itself readable whatever the transparency is.
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
    ) {
        Column(
            Modifier.padding(horizontal = 24.dp).navigationBarsPadding().verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            Text("Appearance", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)

            // ---- Theme mode
            SettingHeader(Icons.Rounded.DarkMode, "Theme")
            SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                ThemeMode.entries.forEachIndexed { i, m ->
                    SegmentedButton(
                        selected = appearance.mode == m,
                        onClick = { onChange { it.copy(mode = m) } },
                        shape = SegmentedButtonDefaults.itemShape(i, ThemeMode.entries.size),
                    ) { Text(m.label) }
                }
            }
            SwitchRow(Icons.Rounded.Contrast, "AMOLED black", "Pure black backgrounds in dark mode", appearance.amoled) { v ->
                onChange { it.copy(amoled = v) }
            }

            // ---- Palette
            SettingHeader(Icons.Rounded.Palette, "Colors")
            FlowRow(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Palette.entries.forEach { p ->
                    val enabled = p.seed != null || Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
                    if (enabled) PaletteSwatch(p, appearance.palette == p) { onChange { it.copy(palette = p) } }
                }
            }
            Text(
                appearance.palette.label + if (appearance.palette == Palette.Dynamic) " · colours from your wallpaper" else "",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            // ---- Transparency
            SettingHeader(Icons.Rounded.Opacity, "Card opacity · ${(appearance.surfaceAlpha * 100).toInt()}%")
            Slider(
                value = appearance.surfaceAlpha,
                onValueChange = { v -> onChange { it.copy(surfaceAlpha = v) } },
                valueRange = 0.15f..1f,
            )

            // ---- Effects
            SwitchRow(Icons.Rounded.AutoAwesome, "Liquid glass", "Frosted translucent cards, glossy edges and a floating tab bar", appearance.liquidGlass) { v ->
                onChange { it.copy(liquidGlass = v, surfaceAlpha = if (v && it.surfaceAlpha > 0.8f) 0.6f else it.surfaceAlpha) }
            }
            SwitchRow(Icons.Rounded.Wallpaper, "Colourful backdrop", "Soft animated colours behind the content", appearance.backdrop) { v ->
                onChange { it.copy(backdrop = v) }
            }
            Spacer(Modifier.height(16.dp))
        }
    }
}

@Composable
private fun SettingHeader(icon: ImageVector, title: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(10.dp))
        Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun SwitchRow(icon: ImageVector, title: String, subtitle: String, checked: Boolean, onChecked: (Boolean) -> Unit) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).clickable { onChecked(!checked) }.padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconBadge(icon, MaterialTheme.colorScheme.primary, size = 40)
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(checked = checked, onCheckedChange = onChecked)
    }
}

@Composable
private fun PaletteSwatch(palette: Palette, selected: Boolean, onClick: () -> Unit) {
    val colors = if (palette.seed == null) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val scheme = androidx.compose.material3.dynamicLightColorScheme(LocalContext.current)
            listOf(scheme.primary, scheme.tertiary, scheme.secondaryContainer)
        } else listOf(Color.Gray, Color.LightGray, Color.DarkGray)
    } else {
        val s = seedScheme(palette.seed, dark = false, mono = palette == Palette.Mono)
        listOf(s.primary, s.tertiary, s.secondaryContainer)
    }
    Box(
        Modifier
            .size(52.dp)
            .clip(CircleShape)
            .clickable(onClick = onClick)
            .border(if (selected) 3.dp else 1.dp, if (selected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.outlineVariant, CircleShape)
            .padding(4.dp)
            .clip(CircleShape)
            .background(Brush.sweepGradient(listOf(colors[0], colors[0], colors[1], colors[2], colors[0]))),
        contentAlignment = Alignment.Center,
    ) {
        if (selected) {
            Box(Modifier.size(22.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.9f)), contentAlignment = Alignment.Center) {
                Icon(Icons.Rounded.Check, null, tint = Color.Black, modifier = Modifier.size(16.dp))
            }
        }
    }
}
