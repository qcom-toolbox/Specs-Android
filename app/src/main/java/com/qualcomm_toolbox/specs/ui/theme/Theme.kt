package com.qualcomm_toolbox.specs.ui.theme

import android.os.Build
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import kotlin.math.abs

@Composable
fun SpecsTheme(
    appearance: Appearance = Appearance(),
    content: @Composable () -> Unit,
) {
    val dark = when (appearance.mode) {
        ThemeMode.System -> isSystemInDarkTheme()
        ThemeMode.Light -> false
        ThemeMode.Dark -> true
    }
    val seed = appearance.palette.seed
    var scheme = when {
        seed == null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            val context = LocalContext.current
            if (dark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }
        else -> seedScheme(seed ?: Palette.Ocean.seed!!, dark, mono = appearance.palette == Palette.Mono)
    }
    if (dark && appearance.amoled) scheme = scheme.amoled()

    MaterialTheme(
        colorScheme = scheme.animated(),
        typography = Typography,
    ) {
        CompositionLocalProvider(LocalAppearance provides appearance, content = content)
    }
}

/** Smoothly cross-fade the main roles when the palette changes. */
@Composable
private fun ColorScheme.animated(): ColorScheme {
    @Composable fun a(c: Color) = animateColorAsState(c, tween(400), label = "scheme").value
    return copy(
        primary = a(primary), onPrimary = a(onPrimary),
        primaryContainer = a(primaryContainer), onPrimaryContainer = a(onPrimaryContainer),
        secondary = a(secondary), secondaryContainer = a(secondaryContainer),
        tertiary = a(tertiary), tertiaryContainer = a(tertiaryContainer),
        background = a(background), surface = a(surface),
        surfaceContainerLowest = a(surfaceContainerLowest), surfaceContainerLow = a(surfaceContainerLow),
        surfaceContainer = a(surfaceContainer), surfaceContainerHigh = a(surfaceContainerHigh),
        surfaceContainerHighest = a(surfaceContainerHighest),
    )
}

private fun ColorScheme.amoled(): ColorScheme = copy(
    background = Color.Black,
    surface = Color.Black,
    surfaceContainerLowest = Color.Black,
    surfaceContainerLow = Color(0xFF0B0B0D),
    surfaceContainer = Color(0xFF111114),
    surfaceContainerHigh = Color(0xFF18181C),
    surfaceContainerHighest = Color(0xFF202025),
)

// --------------------------------------------------------------------- seed → Material 3 scheme

/** Tonal palette in HSL space: tone 0 = black, 100 = white, hue / saturation from the seed. */
private class Tones(val hue: Float, val sat: Float) {
    fun t(tone: Int): Color {
        val l = tone / 100f
        // Keep colours vivid in the middle tones and soften them near black / white.
        val s = sat * (1f - abs(l - 0.5f) * 0.6f)
        return Color.hsl(hue, s.coerceIn(0f, 1f), l)
    }
}

private fun hsl(color: Color): Pair<Float, Float> {
    val hsv = FloatArray(3)
    android.graphics.Color.colorToHSV(color.toArgb(), hsv)
    return hsv[0] to hsv[1]
}

fun seedScheme(seed: Color, dark: Boolean, mono: Boolean = false): ColorScheme {
    val (h, s) = hsl(seed)
    val p = Tones(h, if (mono) 0f else s.coerceAtLeast(0.55f))
    val sec = Tones(h, if (mono) 0f else s * 0.3f)
    val ter = Tones((h + 60f) % 360f, if (mono) 0f else s * 0.45f)
    val n = Tones(h, if (mono) 0f else 0.06f)
    val nv = Tones(h, if (mono) 0f else 0.12f)
    val err = Tones(4f, 0.75f)

    return if (!dark) lightColorScheme(
        primary = p.t(40), onPrimary = p.t(100), primaryContainer = p.t(90), onPrimaryContainer = p.t(10),
        inversePrimary = p.t(80),
        secondary = sec.t(40), onSecondary = sec.t(100), secondaryContainer = sec.t(90), onSecondaryContainer = sec.t(10),
        tertiary = ter.t(40), onTertiary = ter.t(100), tertiaryContainer = ter.t(90), onTertiaryContainer = ter.t(10),
        error = err.t(40), onError = err.t(100), errorContainer = err.t(90), onErrorContainer = err.t(10),
        background = n.t(98), onBackground = n.t(10),
        surface = n.t(98), onSurface = n.t(10), surfaceVariant = nv.t(90), onSurfaceVariant = nv.t(30),
        surfaceTint = p.t(40), inverseSurface = n.t(20), inverseOnSurface = n.t(95),
        outline = nv.t(50), outlineVariant = nv.t(80), scrim = Color.Black,
        surfaceBright = n.t(98), surfaceDim = n.t(87),
        surfaceContainerLowest = n.t(100), surfaceContainerLow = n.t(96), surfaceContainer = n.t(94),
        surfaceContainerHigh = n.t(92), surfaceContainerHighest = n.t(90),
    ) else darkColorScheme(
        primary = p.t(80), onPrimary = p.t(20), primaryContainer = p.t(30), onPrimaryContainer = p.t(90),
        inversePrimary = p.t(40),
        secondary = sec.t(80), onSecondary = sec.t(20), secondaryContainer = sec.t(30), onSecondaryContainer = sec.t(90),
        tertiary = ter.t(80), onTertiary = ter.t(20), tertiaryContainer = ter.t(30), onTertiaryContainer = ter.t(90),
        error = err.t(80), onError = err.t(20), errorContainer = err.t(30), onErrorContainer = err.t(90),
        background = n.t(6), onBackground = n.t(90),
        surface = n.t(6), onSurface = n.t(90), surfaceVariant = nv.t(30), onSurfaceVariant = nv.t(80),
        surfaceTint = p.t(80), inverseSurface = n.t(90), inverseOnSurface = n.t(20),
        outline = nv.t(60), outlineVariant = nv.t(30), scrim = Color.Black,
        surfaceBright = n.t(24), surfaceDim = n.t(6),
        surfaceContainerLowest = n.t(4), surfaceContainerLow = n.t(10), surfaceContainer = n.t(12),
        surfaceContainerHigh = n.t(17), surfaceContainerHighest = n.t(22),
    )
}
