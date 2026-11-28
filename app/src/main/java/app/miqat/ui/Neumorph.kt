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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.miqat.core.LightPhase
import app.miqat.core.NeumorphMetrics

/**
 * NEUMORPHIC MATERIAL — a surface with no fill of its own, only two rims.
 *
 * Compose has no CSS `box-shadow` and `Modifier.blur` is API 31+ (this app is
 * 24+), so the two rims are painted as a single linear-gradient stroke around
 * the shape: dark at the down-light edge, highlight at the up-light edge,
 * transparent in between. One far + one near pass give the falloff. The
 * offsets come ONLY from [LocalLightPhase]; nothing here is hardcoded per
 * screen, and the direction is physical (RTL does not mirror a light source).
 */
data class NeuMaterial(
    val surface: Color,
    val shadow: Color,
    val shadowSoft: Color,
    val highlight: Color,
    val highlightSoft: Color,
    val outline: Color,
)

object NeumorphPalette {
    /** Charcoal: hl rgba(255,250,235,.055), sh rgba(0,0,0,.55). */
    val charcoal = NeuMaterial(
        surface = Color(0xFF2B2C28),
        shadow = Color(0x8C000000),
        shadowSoft = Color(0x2E000000),
        highlight = Color(0x0EFFFAEB),
        highlightSoft = Color(0x06FFFAEB),
        outline = Color(0xFF5A5A50),
    )

    /** Paper: the same object engraved in light — white highlight, soft ink. */
    val paper = NeuMaterial(
        surface = Color(0xFFE8E8E2),
        shadow = Color(0x29000000),
        shadowSoft = Color(0x12000000),
        highlight = Color(0xE6FFFFFF),
        highlightSoft = Color(0x80FFFFFF),
        outline = Color(0xFFB8B8AE),
    )
}

val LocalLightPhase = staticCompositionLocalOf { LightPhase.ISHA }
val LocalNeuMaterial = staticCompositionLocalOf { NeumorphPalette.charcoal }
val LocalReducedMaterial = staticCompositionLocalOf { false }

enum class NeuDepth(val spread: Dp) {
    SHALLOW(4.dp),
    NORMAL(7.dp),
    DEEP(11.dp),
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
        val r = radius.toPx().coerceAtMost(kotlin.math.min(w, h) / 2f)
        val spread = if (reduced) 0f else depth.spread.toPx()
        val near = spread * 0.55f
        val dir = NeumorphMetrics.direction(phase.lx, phase.ly)
        val extent = (w + h) / 2f + spread
        val cx = w / 2f
        val cy = h / 2f
        val start = Offset(cx + dir.first * extent, cy + dir.second * extent)
        val end = Offset(cx - dir.first * extent, cy - dir.second * extent)
        val stops = NeumorphMetrics.stops

        fun rim(dark: Color, light: Color) = Brush.linearGradient(
            colorStops = stops.zip(
                listOf(
                    dark,
                    dark.copy(alpha = dark.alpha * 0.45f),
                    Color.Transparent,
                    light.copy(alpha = light.alpha * 0.5f),
                    light,
                ),
            ).toTypedArray(),
            start = start,
            end = end,
        )

        // A raised lip and a carved hole shade OPPOSITE inner walls: the
        // hole's up-light wall faces away from the source. That is also what
        // CSS `inset +lx +ly` does (the shifted shadow leaves the top-left
        // strip uncovered) — the mockup's two primitives are not identical.
        val farBrush = if (raised) rim(material.shadowSoft, material.highlightSoft)
        else rim(material.highlightSoft, material.shadowSoft)
        val nearBrush = if (raised) rim(material.shadow, material.highlight)
        else rim(material.highlight, material.shadow)
        val plate = Path().apply { addRoundRect(RoundRect(0f, 0f, w, h, CornerRadius(r))) }
        val outerSize = androidx.compose.ui.geometry.Size(w + spread * 2, h + spread * 2)
        val nearSize = androidx.compose.ui.geometry.Size(w + near * 2, h + near * 2)

        onDrawBehind {
            if (reduced) {
                // §8: no depth at all — one hard line, no rotation, no spring.
                drawPath(
                    path = plate,
                    color = material.outline,
                    style = androidx.compose.ui.graphics.drawscope.Stroke(1.dp.toPx()),
                )
                drawRoundRect(
                    topLeft = Offset.Zero,
                    size = size,
                    cornerRadius = CornerRadius(r),
                    color = material.surface,
                )
                return@onDrawBehind
            }
            if (raised) {
                drawRoundRect(
                    topLeft = Offset(-spread, -spread),
                    size = outerSize,
                    cornerRadius = CornerRadius(r + spread),
                    brush = farBrush,
                )
                drawRoundRect(
                    topLeft = Offset(-near, -near),
                    size = nearSize,
                    cornerRadius = CornerRadius(r + near),
                    brush = nearBrush,
                )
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
                    drawRoundRect(
                        topLeft = Offset(-spread, -spread),
                        size = outerSize,
                        cornerRadius = CornerRadius(r + spread),
                        brush = farBrush,
                    )
                    drawRoundRect(
                        topLeft = Offset(-near, -near),
                        size = nearSize,
                        cornerRadius = CornerRadius(r + near),
                        brush = nearBrush,
                    )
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
    val dip by animateDpAsState(if (pressed && !reduced) 2.dp else 0.dp, spring(dampingRatio = 0.55f, stiffness = 420f))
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
