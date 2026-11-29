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
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.foundation.layout.size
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
        if (w <= 0f || h <= 0f) return@drawWithCache onDrawBehind { }
        val r = radius.toPx().coerceAtMost(kotlin.math.min(w, h) / 2f)
        val plate = Path().apply { addRoundRect(RoundRect(0f, 0f, w, h, CornerRadius(r))) }
        val surface = material.surface
        // RAW physical dp→px light offset (mockup lx=4,ly=3); never RTL-mirrored.
        val lx = if (reduced) 0f else phase.lx.dp.toPx()
        val ly = if (reduced) 0f else phase.ly.dp.toPx()
        val spread = if (reduced) 0f else kotlin.math.min(SPREAD_DP.dp.toPx(), depth.spread.toPx() * 1.6f + 4f)
        val shadowColor = material.shadow
        val hlColor = material.highlight
        // `1-(1-a)^N == peak` → a = -ln(1-peak)/N for N identical layers.
        val shadowA = (-kotlin.math.ln(1.0 - SHADOW_ALPHA.toDouble()) / LAYERS).toFloat()
        val hlA = (-kotlin.math.ln(1.0 - HL_ALPHA.toDouble()) / LAYERS).toFloat()

        fun shiftMag(sign: Float, l: Float, inflate: Float) =
            kotlin.math.sign(l) * kotlin.math.min(kotlin.math.abs(l), inflate)

        onDrawBehind {
            if (reduced) {
                // §8: no depth at all — one hard line, no rotation, no spring.
                drawRoundRect(color = surface, topLeft = Offset.Zero, size = size, cornerRadius = CornerRadius(r))
                drawPath(plate, material.outline, style = androidx.compose.ui.graphics.drawscope.Stroke(1.dp.toPx()))
                return@onDrawBehind
            }
            if (raised) {
                // ---- RAISED: shadow OUTSIDE on +dir, highlight OUTSIDE on -dir, surface ON TOP.
                // shift never exceeds inflate ⇒ d=0 at the edge always has shadow.
                for (i in 0 until LAYERS) {
                    val t = (i + 1f) / LAYERS
                    val inflate = spread * t
                    drawRoundRect(
                        color = shadowColor.copy(alpha = shadowA),
                        topLeft = Offset(-inflate + shiftMag(1f, lx, inflate), -inflate + shiftMag(1f, ly, inflate)),
                        size = Size(w + inflate * 2f, h + inflate * 2f),
                        cornerRadius = CornerRadius(r + inflate),
                    )
                }
                for (i in 0 until LAYERS) {
                    val t = (i + 1f) / LAYERS
                    val inflate = spread * t
                    drawRoundRect(
                        color = hlColor.copy(alpha = hlA),
                        topLeft = Offset(-inflate + shiftMag(-1f, lx, inflate), -inflate + shiftMag(-1f, ly, inflate)),
                        size = Size(w + inflate * 2f, h + inflate * 2f),
                        cornerRadius = CornerRadius(r + inflate),
                    )
                }
                drawPath(plate, surface)
            } else {
                // ---- RECESSED: surface UNDER, shadow INSIDE on -dir, highlight INSIDE on +dir, clipPath.
                drawRoundRect(color = surface, topLeft = Offset.Zero, size = size, cornerRadius = CornerRadius(r))
                clipPath(plate) {
                    val inner = spread * 1.5f
                    for (i in 0 until LAYERS) {
                        val t = (i + 1f) / LAYERS
                        val inflate = inner * t
                        drawRoundRect(
                            color = shadowColor.copy(alpha = shadowA),
                            topLeft = Offset(-inflate + shiftMag(-1f, lx, inflate), -inflate + shiftMag(-1f, ly, inflate)),
                            size = Size(w + inflate * 2f, h + inflate * 2f),
                            cornerRadius = CornerRadius(r + inflate),
                        )
                    }
                    for (i in 0 until LAYERS) {
                        val t = (i + 1f) / LAYERS
                        val inflate = inner * t
                        drawRoundRect(
                            color = hlColor.copy(alpha = hlA),
                            topLeft = Offset(-inflate + shiftMag(1f, lx, inflate), -inflate + shiftMag(1f, ly, inflate)),
                            size = Size(w + inflate * 2f, h + inflate * 2f),
                            cornerRadius = CornerRadius(r + inflate),
                        )
                    }
                }
            }
        }
    }
}

private const val LAYERS = 10

/** Inset shadow peak (mockup --sh / CSS inset … 12px var(--sh-strong)≈.55). */
private const val SHADOW_ALPHA = 0.55f
/** Highlight peak (mockup --hl = rgba(255,250,235,.055)). */
private const val HL_ALPHA = 0.14f
/** Rim spread (dp); mockup inset 12px. */
private const val SPREAD_DP = 14f
/** Light-direction lean applied to inflated shadows. */
private const val SHIFT = 0.3f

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

/**
 * A single raised object. `size` >= half makes a disc (44dp disc: size=44dp).
 * Material and light phase come from the CompositionLocals, same as
 * `Modifier.neuSurface`. Used by the verification probe; not a screen.
 */
@Composable
fun NeuRaised(
    size: Dp,
    radius: Dp = size / 2,
    depth: NeuDepth = NeuDepth.NORMAL,
    modifier: Modifier = Modifier,
    content: @Composable androidx.compose.foundation.layout.BoxScope.() -> Unit = {},
) {
    androidx.compose.foundation.layout.Box(
        modifier = modifier
            .size(size)
            .neuSurface(radius = radius, raised = true, depth = depth),
        contentAlignment = androidx.compose.ui.Alignment.Center,
        content = content,
    )
}

/** A single recessed object (carved into the surface). Companion to [NeuRaised]. */
@Composable
fun NeuRecessed(
    size: Dp,
    radius: Dp = size / 2,
    depth: NeuDepth = NeuDepth.NORMAL,
    modifier: Modifier = Modifier,
    content: @Composable androidx.compose.foundation.layout.BoxScope.() -> Unit = {},
) {
    androidx.compose.foundation.layout.Box(
        modifier = modifier
            .size(size)
            .neuSurface(radius = radius, raised = false, depth = depth),
        contentAlignment = androidx.compose.ui.Alignment.Center,
        content = content,
    )
}
