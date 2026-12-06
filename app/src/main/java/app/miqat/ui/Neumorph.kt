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
import androidx.compose.ui.graphics.luminance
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
        val onPaper = surface.luminance() > 0.5f
        val peakSh = if (onPaper) SHADOW_ALPHA_PAPER else SHADOW_ALPHA
        val peakHl = if (onPaper) HL_ALPHA_PAPER else HL_ALPHA
        // UNIT light direction: physical, never RTL-mirrored
        val len = kotlin.math.hypot(phase.lx.toDouble(), phase.ly.toDouble())
            .toFloat().coerceAtLeast(1e-3f)
        val ux = phase.lx / len
        val uy = phase.ly / len
        // one spread per element, ranked by depth, capped by the element,
        // and a hairline on small marks (a 14dp cell cannot hold an 8dp rim)
        val spread = when {
            reduced -> 0f
            kotlin.math.min(w, h) < 24.dp.toPx() ->
                kotlin.math.min(depth.spread.toPx(), 2.dp.toPx())
            else -> kotlin.math.min(depth.spread.toPx(), kotlin.math.min(w, h) / 4f)
        }
        // offset applied ONCE to the whole rim, not accumulated per ring
        val shiftX = ux * spread * OFFSET_RATIO
        val shiftY = uy * spread * OFFSET_RATIO
        val ring = if (LAYERS > 0) spread / LAYERS else 0f

        // smoothstep: flat at both ends, so no hard inner line and no tail
        fun profile(t: Float): Float {
            val x = t.coerceIn(0f, 1f)
            return 1f - 3f * x * x + 2f * x * x * x
        }

        // DISJOINT annuli: ring i is the band between inflations (i-1) and i.
        // They never overlap, so the total is exactly the per-ring alpha (the
        // old filled rects compounded into a staircase and a glow).
        fun drawRim(
            scope: androidx.compose.ui.graphics.drawscope.DrawScope,
            sign: Float, peak: Float, color: Color,
        ) {
            val ox = sign * shiftX
            val oy = sign * shiftY
            for (i in 1..LAYERS) {
                val t = (i - 0.5f) / LAYERS
                val a = peak * profile(t)
                if (a <= 0.002f) continue
                val outer = ring * i
                val inner = ring * (i - 1)
                val band = Path().apply {
                    fillType = androidx.compose.ui.graphics.PathFillType.EvenOdd
                    addRoundRect(RoundRect(
                        -outer + ox, -outer + oy, w + outer + ox, h + outer + oy,
                        CornerRadius(r + outer),
                    ))
                    if (inner > 0f) addRoundRect(RoundRect(
                        -inner + ox, -inner + oy, w + inner + ox, h + inner + oy,
                        CornerRadius(r + inner),
                    ))
                }
                scope.drawPath(band, color.copy(alpha = a))
            }
        }

        // Rasterize once per cache entry; per-frame cost is one blit.
        val pad = if (raised) kotlin.math.ceil(spread + spread * OFFSET_RATIO).toInt() else 0
        val bw = (w + pad * 2f).toInt().coerceAtLeast(1)
        val bh = (h + pad * 2f).toInt().coerceAtLeast(1)
        val image = if (reduced) null else {
            val bmp = androidx.compose.ui.graphics.ImageBitmap(bw, bh)
            androidx.compose.ui.graphics.drawscope.CanvasDrawScope().draw(
                this, layoutDirection,
                androidx.compose.ui.graphics.Canvas(bmp),
                Size(bw.toFloat(), bh.toFloat()),
            ) {
                translate(pad.toFloat(), pad.toFloat()) {
                    if (raised) {
                        // RAISED: shadow outside on +dir, highlight outside on -dir
                        drawRim(this, +1f, peakSh, material.shadow)
                        drawRim(this, -1f, peakHl, material.highlight)
                        drawPath(plate, surface)
                    } else {
                        // RECESSED: surface under, inner shadow on -dir, inner highlight on +dir
                        drawRoundRect(color = surface, topLeft = Offset.Zero, size = Size(w, h), cornerRadius = CornerRadius(r))
                        clipPath(plate) {
                            drawRim(this, -1f, peakSh, material.shadow)
                            drawRim(this, +1f, peakHl, material.highlight)
                        }
                    }
                }
            }
            bmp
        }

        onDrawBehind {
            if (reduced) {
                // §8: no depth at all — one hard line, no rotation, no spring.
                drawRoundRect(color = surface, topLeft = Offset.Zero, size = size, cornerRadius = CornerRadius(r))
                drawPath(plate, material.outline, style = androidx.compose.ui.graphics.drawscope.Stroke(1.dp.toPx()))
                return@onDrawBehind
            }
            if (image != null) {
                drawImage(image, topLeft = Offset(-pad.toFloat(), -pad.toFloat()))
            }
        }
    }
}

private const val LAYERS = 24 // one annulus per layer; rasterized once
/** The rim offset as a fraction of the spread (a light, not a dragged shape). */
private const val OFFSET_RATIO = 0.3f

private const val SHADOW_ALPHA_PAPER = 0.16f
private const val HL_ALPHA_PAPER = 0.45f

/** Inset shadow peak (mockup --sh / CSS inset … 12px var(--sh-strong)≈.55). */
private const val SHADOW_ALPHA = 0.55f
/** Highlight peak (mockup --hl = rgba(255,250,235,.055)). */
private const val HL_ALPHA = 0.12f
/** Rim spread (dp); mockup inset 12px. */
/** Light-direction lean applied to inflated shadows. */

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
            role = androidx.compose.ui.semantics.Role.Button,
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
