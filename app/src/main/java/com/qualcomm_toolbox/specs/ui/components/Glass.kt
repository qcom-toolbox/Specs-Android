package com.qualcomm_toolbox.specs.ui.components

import android.os.Build
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.contentColorFor
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.unit.dp
import com.qualcomm_toolbox.specs.ui.theme.LocalAppearance
import kotlin.math.cos
import kotlin.math.sin

/**
 * Background of every card / bar. Follows the appearance settings:
 * - plain: tonal colour with the user's opacity,
 * - liquid glass: translucent tint, top-left specular sheen and a light rim.
 */
fun Modifier.specsSurface(shape: Shape, base: Color? = null, minAlpha: Float = 0f): Modifier = composed {
    val appearance = LocalAppearance.current
    val scheme = MaterialTheme.colorScheme
    val color = base ?: scheme.surfaceContainerLow
    val alpha by animateFloatAsState(appearance.surfaceAlpha, label = "alpha")
    val dark = scheme.surface.luminance() < 0.5f

    if (!appearance.liquidGlass) {
        clip(shape).background(color.copy(alpha = maxOf(alpha, minAlpha) * color.alpha), shape)
    } else {
        val tint = color.copy(alpha = maxOf(alpha * 0.55f, minAlpha).coerceIn(0.08f, 0.95f))
        val rimStrong = Color.White.copy(alpha = if (dark) 0.35f else 0.85f)
        val rimWeak = Color.White.copy(alpha = if (dark) 0.04f else 0.15f)
        this
            .clip(shape)
            .background(tint, shape)
            .drawWithContent {
                // Specular highlight: a soft diagonal sheen from the top-left corner.
                drawRect(
                    Brush.linearGradient(
                        0f to Color.White.copy(alpha = if (dark) 0.14f else 0.38f),
                        0.45f to Color.White.copy(alpha = 0f),
                        start = Offset.Zero,
                        end = Offset(size.width * 0.7f, size.height),
                    )
                )
                // Subtle inner shade at the bottom for depth.
                drawRect(
                    Brush.verticalGradient(
                        0.6f to Color.Transparent,
                        1f to Color.Black.copy(alpha = if (dark) 0.18f else 0.05f),
                    )
                )
                drawContent()
            }
            .border(
                width = 1.dp,
                brush = Brush.linearGradient(listOf(rimStrong, rimWeak, rimStrong.copy(alpha = rimStrong.alpha * 0.4f))),
                shape = shape,
            )
    }
}

@Composable
fun SpecsCard(
    modifier: Modifier = Modifier,
    shape: Shape = CardShape,
    base: Color? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val bg = base ?: MaterialTheme.colorScheme.surfaceContainerLow
    CompositionLocalProvider(LocalContentColor provides MaterialTheme.colorScheme.contentColorFor(bg)) {
        Column(modifier.specsSurface(shape, base), content = content)
    }
}

/**
 * Full screen backdrop: theme background plus slowly drifting colour blobs. With liquid glass the
 * blobs are brighter and blurred so the translucent cards look frosted.
 */
@Composable
fun AppBackdrop(modifier: Modifier = Modifier, content: @Composable BoxScope.() -> Unit) {
    val appearance = LocalAppearance.current
    val scheme = MaterialTheme.colorScheme
    Box(modifier.fillMaxSize().background(scheme.background)) {
        if (appearance.backdrop || appearance.liquidGlass) {
            val t by rememberInfiniteTransition(label = "blobs").animateFloat(
                0f, (2 * Math.PI).toFloat(),
                infiniteRepeatable(tween(40_000, easing = LinearEasing), RepeatMode.Restart),
                label = "phase",
            )
            val dark = scheme.background.luminance() < 0.5f
            val strength = when {
                appearance.liquidGlass -> if (dark) 0.55f else 0.65f
                else -> if (dark) 0.22f else 0.3f
            }
            val blobs = listOf(scheme.primary, scheme.tertiary, scheme.secondary, scheme.primaryContainer)
            Canvas(
                Modifier
                    .fillMaxSize()
                    .then(if (appearance.liquidGlass && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) Modifier.blur(48.dp) else Modifier)
            ) {
                val w = size.width
                val h = size.height
                blobs.forEachIndexed { i, c ->
                    val phase = t + i * 1.7f
                    val center = Offset(
                        w * (0.5f + 0.38f * cos(phase * (1 + i * 0.15f))),
                        h * (0.15f + i * 0.24f + 0.08f * sin(phase)),
                    )
                    val radius = w * (0.55f + 0.1f * i % 2)
                    drawCircle(
                        Brush.radialGradient(
                            listOf(c.copy(alpha = strength), c.copy(alpha = 0f)),
                            center = center,
                            radius = radius,
                        ),
                        radius = radius,
                        center = center,
                    )
                }
            }
        }
        content()
    }
}
