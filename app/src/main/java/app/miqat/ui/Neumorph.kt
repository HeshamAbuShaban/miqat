package app.miqat.ui

import android.os.Build
import android.view.HapticFeedbackConstants
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.miqat.core.LightPhase
import app.miqat.core.NeumorphMetrics

/**
 * NEUMORPHIC MATERIAL — a surface with no fill of its own, only a soft rim.
 *
 * Compose has no CSS `box-shadow` and `Modifier.blur` is API 31+ (this app is
 * 24+), so a rim is painted as a stack of thin rounded-rect strokes with a
 * decreasing alpha — a fixed-width blur, not a gradient across the whole
 * shape (which reads as a bevel, the thing that made the first pass look
 * wrong). One directional brush gives the light its side; the stack gives the
 * falloff. The offsets come ONLY from [LocalLightPhase]; nothing here is
 * hardcoded per screen, and the direction is physical (RTL does not mirror a
 * light source).
 */
data class NeuMaterial(
    val surface: Color,
    val shadow: Color,
    val shadowStrong: Color,
    val highlight: Color,
    val outline: Color,
)

object NeumorphPalette {
    /** Charcoal: hl rgba(255,250,235,.055), sh rgba(0,0,0,.55). */
    val charcoal = NeuMaterial(
        surface = Color(0xFF2B2C28),
        shadow = Color(0x8C000000),
        shadowStrong = Color(0xB8000000),
        highlight = Color(0x0EFFFAEB),
        outline = Color(0xFF5A5A50),
    )

    /** Paper: the same object engraved in light — white highlight, soft ink. */
    val paper = NeuMaterial(
        surface = Color(0xFFE8E8E2),
        shadow = Color(0x29000000),
        shadowStrong = Color(0x42000000),
        highlight = Color(0xCCFFFFFF),
        outline = Color(0xFFB8B8AE),
    )
}

val LocalLightPhase = staticCompositionLocalOf { LightPhase.ISHA }
val LocalNeuMaterial = staticCompositionLocalOf { NeumorphPalette.charcoal }
val LocalReducedMaterial = staticCompositionLocalOf { false }

enum class NeuDepth(val spread: Dp) {
    SHALLOW(4.dp),
    NORMAL(7.dp),
    DEEP(12.dp),
}

enum class NeuHaptic {
    SELECTION, COMMIT, TOGGLE,
}

/** The raised/recessed primitive. A radius >= half the size makes a disc. */
@Composable
fun Modifier.neuSurface(
    radius: Dp,
    raised: Boolean = true,
    depth: NeuDepth = NeuDepth.NORMAL,
): Modifier {
    val phase = LocalLightPhase.current
    val material = LocalNeuMaterial.current
    val reduced = LocalReducedMaterial.current
    return drawWithCache {
        val w = size.width
        val h = size.height
        if (w <= 0f || h <= 0f) return@drawWithCache onDrawBehind { }
        val r = radius.toPx().coerceAtMost(kotlin.math.min(w, h) / 2f)
        val spread = if (reduced) 0f else depth.spread.toPx()
        val dir = NeumorphMetrics.direction(phase.lx, phase.ly)
        val cx = w / 2f
        val cy = h / 2f
        val extent = (w + h) / 2f + spread
        val start = Offset(cx + dir.first * extent, cy + dir.second * extent)
        val end = Offset(cx - dir.first * extent, cy - dir.second * extent)
        val dark = if (!raised && depth == NeuDepth.DEEP) material.shadowStrong
        else material.shadow
        val light = material.highlight
        val plate = Path().apply { addRoundRect(RoundRect(0f, 0f, w, h, CornerRadius(r))) }
        val layers = if (reduced) 0 else 12
        val step = if (layers > 0) spread / layers else 0f

        // A raised lip and a carved hole shade OPPOSITE walls: the hole's
        // up-light wall faces away from the source (CSS `inset +lx +ly`).
        val colors = if (raised) {
            arrayOf(
                0f to dark,
                0.20f to dark.copy(alpha = dark.alpha * 0.5f),
                0.50f to Color.Transparent,
                0.80f to light.copy(alpha = light.alpha * 0.5f),
                1f to light,
            )
        } else {
            arrayOf(
                0f to light,
                0.20f to light.copy(alpha = light.alpha * 0.5f),
                0.50f to Color.Transparent,
                0.80f to dark.copy(alpha = dark.alpha * 0.5f),
                1f to dark,
            )
        }
        val brush = Brush.linearGradient(colorStops = colors, start = start, end = end)

        onDrawBehind {
            if (reduced) {
                // §8: no depth at all — one hard line, no rotation, no spring.
                drawRoundRect(
                    topLeft = Offset.Zero,
                    size = size,
                    cornerRadius = CornerRadius(r),
                    color = material.surface,
                )
                drawPath(
                    path = plate,
                    color = material.outline,
                    style = Stroke(1.dp.toPx()),
                )
                return@onDrawBehind
            }
            if (raised) {
                // outer blur: outermost (faintest) first, then inward
                for (i in layers - 1 downTo 1) {
                    val e = step * i
                    val weight = 1f - i / layers.toFloat()
                    val a = weight * weight * (3.0f / layers)
                    drawRoundRect(
                        brush = brush,
                        topLeft = Offset(-e, -e),
                        size = Size(w + 2f * e, h + 2f * e),
                        cornerRadius = CornerRadius(r + e),
                        alpha = a,
                        style = Stroke(width = step * 2.2f),
                    )
                }
                drawRoundRect(
                    topLeft = Offset.Zero,
                    size = size,
                    cornerRadius = CornerRadius(r),
                    color = material.surface,
                )
            } else {
                drawRoundRect(
                    topLeft = Offset.Zero,
                    size = size,
                    cornerRadius = CornerRadius(r),
                    color = material.surface,
                )
                clipPath(plate) {
                    // inner blur: edge first, then inward
                    for (i in 0 until layers) {
                        val inset = step * i
                        val weight = 1f - i / layers.toFloat()
                        val a = weight * weight * (3.0f / layers)
                        drawRoundRect(
                            brush = brush,
                            topLeft = Offset(inset, inset),
                            size = Size(w - 2f * inset, h - 2f * inset),
                            cornerRadius = CornerRadius((r - inset).coerceAtLeast(0f)),
                            alpha = a,
                            style = Stroke(width = step * 2.2f),
                        )
                    }
                }
            }
        }
    }
}

/**
 * One tap vocabulary for the whole new UI: spring depress (2dp, 0.97),
 * immediate haptic, no Material ripple, and a semantic label. Reduced
 * material turns the motion off but keeps the touch target.
 */
@Composable
fun Modifier.neuClickable(
    label: String,
    haptic: NeuHaptic = NeuHaptic.SELECTION,
    onClick: () -> Unit,
): Modifier {
    val feedback = LocalHapticFeedback.current
    val view = androidx.compose.ui.platform.LocalView.current
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val reduced = LocalReducedMaterial.current
    LaunchedEffect(interaction) {
        interaction.interactions.collect { event ->
            if (event is PressInteraction.Press) {
                when (haptic) {
                    NeuHaptic.SELECTION ->
                        feedback.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    NeuHaptic.COMMIT ->
                        feedback.performHapticFeedback(HapticFeedbackType.LongPress)
                    NeuHaptic.TOGGLE -> if (Build.VERSION.SDK_INT >= 34) {
                        view.performHapticFeedback(HapticFeedbackConstants.SEGMENT_TICK)
                    } else {
                        feedback.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    }
                }
            }
        }
    }
    val spec = spring<Float>(dampingRatio = 0.55f, stiffness = 420f)
    val scale by animateFloatAsState(if (pressed && !reduced) 0.97f else 1f, spec)
    val dip by animateDpAsState(
        if (pressed && !reduced) 2.dp else 0.dp,
        spring(dampingRatio = 0.55f, stiffness = 420f),
    )
    return this
        .graphicsLayer {
            scaleX = scale
            scaleY = scale
            translationY = dip.toPx()
        }
        .clickable(
            interactionSource = interaction,
            indication = null,
            onClickLabel = label,
            onClick = onClick,
        )
}
