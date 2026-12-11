package app.miqat.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import kotlin.math.cos
import kotlin.math.sin
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.miqat.core.CompassSensor
import app.miqat.core.Qibla
import android.hardware.SensorManager

/**
 * THE QIBLA COMPASS — the direction, not a number.
 *
 * Hesham: «اسلوب تحديد القبلة ليس فقط نص كما انت فاعله! بل … جيروسكوب وبوصلة
 * وهكذا تعقيدلان الحالي غريب لا يطلع على اتجاه وانما يعطي قيمة مبهمة».
 *
 * So this screen is drawn, not typed: the rose turns with the phone, the gold
 * needle points at the Kaaba, the sky inside the ring is the app's one rich
 * moment, and when the needle finds the Kaaba the ring closes and says so.
 */
@Composable
fun QiblaScreen(
    state: AppState,
    fmt: Fmt,
    onBack: () -> Unit,
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val scheme = MaterialTheme.colorScheme

    // ONE source of truth for the qibla math: core/Qibla (unit-tested).
    val bearing = remember(state.city.lat, state.city.lon) {
        Qibla.bearing(state.city.lat, state.city.lon).toFloat()
    }
    val distanceKm = remember(state.city.lat, state.city.lon) {
        Qibla.distanceKm(state.city.lat, state.city.lon)
    }

    // keyed on the city: a new fix must also refresh the declination
    val sensor = remember(state.city.lat, state.city.lon) {
        CompassSensor(context).apply { lastFix = CompassSensor.Fix(state.city.lat, state.city.lon) }
    }
    var heading by remember { mutableFloatStateOf(0f) }
    DisposableEffect(sensor) {
        sensor.onHeading = { heading = it }
        sensor.start()
        onDispose { sensor.stop() }
    }

    val needle = CompassSensor.needleAngle(bearing, heading)
    val available = sensor.available
    // never claim alignment on a device that cannot sense a heading
    val aligned = available && CompassSensor.aligned(needle)
    val accuracy = sensor.accuracy
    val accuracyLabel = when {
        accuracy >= SensorManager.SENSOR_STATUS_ACCURACY_HIGH -> "عالية"
        accuracy >= SensorManager.SENSOR_STATUS_ACCURACY_MEDIUM -> "متوسطة"
        else -> "منخفضة"
    }
    val needsCalibration =
        available && accuracy < SensorManager.SENSOR_STATUS_ACCURACY_MEDIUM
    val brass = if (isLightTheme()) Neo.paperBrass else Neo.brass
    val dim = if (isLightTheme()) Neo.paperDim else Neo.dim
    val locationLine =
        if (state.usingGps) "الموقع من نظام الموقع"
        else "المدينة: " + state.city.ar.ifBlank { state.city.en }

    MiqatScaffold("القبلة", onBack = onBack) {
        Column(
            Modifier.fillMaxSize().padding(horizontal = Space.lg),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Spacer(Modifier.height(Space.md))

            Box(
                Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentAlignment = Alignment.Center,
            ) {
                // fit the AVAILABLE space, not just the width: on a short
                // phone the rose was a full-width square that pushed the
                // numbers and the notice off the screen
                androidx.compose.foundation.layout.BoxWithConstraints(
                    Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center,
                ) {
                    val side = minOf(maxWidth, maxHeight)
                    CompassRose(
                        qiblaBearing = bearing,
                        heading = heading,
                        aligned = aligned,
                        sensorAvailable = available,
                        modifier = Modifier.size(side),
                    )
                }
            }

            // the numbers, now MEANINGFUL because the needle above points
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        fmt.decimal(bearing.toDouble(), 1),
                        style = MaterialTheme.typography.headlineSmall.copy(
                            fontFamily = Kufi, fontFeatureSettings = TabularFigures,
                        ),
                        color = if (aligned) scheme.primary else scheme.onSurface,
                    )
                    Text("درجة عن الشمال", style = MaterialTheme.typography.labelSmall.copy(fontFamily = Plex), color = scheme.onSurfaceVariant)
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        fmt.n(distanceKm.toInt()),
                        style = MaterialTheme.typography.headlineSmall.copy(
                            fontFamily = Kufi, fontFeatureSettings = TabularFigures,
                        ),
                        color = scheme.onSurface,
                    )
                    Text("كم إلى الكعبة", style = MaterialTheme.typography.labelSmall.copy(fontFamily = Plex), color = scheme.onSurfaceVariant)
                }
            }

            Spacer(Modifier.height(Space.md))
            Box(
                Modifier
                    .fillMaxWidth()
                    .neuSurface(Radius.panel, raised = false, depth = NeuDepth.NORMAL)
                    .padding(Space.md),
            ) {
                Column {
                    Text(
                        when {
                            aligned -> "أنت متجه إلى الكعبة"
                            available -> "أدِر الجهاز حتى يستقيم المؤشّر على الكعبة"
                            else -> "لا تحتوي هذا الجهاز على بوصلة — الزاوية والمسافة محسوبتان بدقّة"
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = if (aligned) brass else scheme.onSurfaceVariant,
                    )
                    if (available) {
                        Text(
                            "اتجاهك الحالي: ${fmt.decimal(heading.toDouble(), 1)}°",
                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = Plex),
                            color = scheme.onSurfaceVariant,
                        )
                        Text(
                            "دقّة البوصلة: $accuracyLabel",
                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = Plex),
                            color = if (needsCalibration) brass else scheme.onSurfaceVariant,
                        )
                    }
                    if (needsCalibration) {
                        Text(
                            "المعايرة منخفضة · حرّك الهاتف على شكل ٨ حتى ترتفع الدقّة",
                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = Plex),
                            color = brass,
                        )
                    }
                    Text(
                        locationLine,
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = Plex),
                        color = dim,
                    )
                }
            }
            Spacer(Modifier.height(Space.xl))
        }
    }
}

/**
 * The rose: the sky inside, the degrees on the rim, the Kaaba's needle in
 * gold, and the phone's own heading marked at the top. Drawn with Canvas so it
 * stays light and sharp at any size.
 */
@Composable
private fun CompassRose(
    qiblaBearing: Float,
    heading: Float,
    aligned: Boolean,
    sensorAvailable: Boolean,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    val light = isLightTheme()
    val needleAngle = CompassSensor.needleAngle(qiblaBearing, heading)

    Canvas(modifier.aspectRatio(1f)) {
        val u = 1.dp.toPx()               // every dimension in dp, not raw px
        val side = size.minDimension
        val center = Offset(size.width / 2f, size.height / 2f)
        val radius = side / 2f - 6f * u

        // the sky inside the ring — the one rich moment
        drawCircle(
            brush = Brush.verticalGradient(
                if (light) Sky.lightBands(SkyPhase.NIGHT) else Sky.bands(SkyPhase.NIGHT),
                startY = center.y - radius,
                endY = center.y + radius,
            ),
            radius = radius,
            center = center,
        )

        // the rose turns with the phone
        rotate(-heading, center) {
            drawCircle(
                color = if (aligned) (if (light) PaperGold else Gold)
                    else (if (light) PaperFaint else OnDarkFaint),
                radius = radius,
                center = center,
                style = Stroke(width = if (aligned) 3f * u else 2f * u),
            )
            for (deg in 0 until 360 step 5) {
                val major = deg % 30 == 0
                val a = Math.toRadians((deg - 90).toDouble())
                val inner = radius - (if (major) 8f else 4f) * u
                val c = if (major) (if (light) InkText else Color(0xFFEBE8E0))
                    else (if (light) PaperFaint else Sky.tick)
                drawLine(
                    color = c,
                    start = Offset(
                        center.x + (radius * cos(a)).toFloat(),
                        center.y + (radius * sin(a)).toFloat(),
                    ),
                    end = Offset(
                        center.x + (inner * cos(a)).toFloat(),
                        center.y + (inner * sin(a)).toFloat(),
                    ),
                    strokeWidth = if (major) 1.5f * u else 1f * u,
                    cap = StrokeCap.Round,
                )
            }
        }

        // cardinal WORDS stay upright: the position follows the rose, the
        // text does not rotate upside-down with the bezel
        listOf("شمال" to 0f, "شرق" to 90f, "جنوب" to 180f, "غرب" to 270f)
            .forEach { (word, deg) ->
                val a = Math.toRadians(((deg - heading) - 90).toDouble())
                val r = radius - 20f * u
                val p = Offset(
                    center.x + (r * cos(a)).toFloat(),
                    center.y + (r * sin(a)).toFloat(),
                )
                drawIntoCanvas { canvas ->
                    val paint = android.graphics.Paint().apply {
                        isAntiAlias = true
                        color = if (light) android.graphics.Color.argb(210, 31, 27, 22)
                            else android.graphics.Color.argb(210, 230, 226, 214)
                        textSize = 10f * u
                        textAlign = android.graphics.Paint.Align.CENTER
                    }
                    canvas.nativeCanvas.drawText(word, p.x, p.y + 3.5f * u, paint)
                }
            }

        // the phone's heading at the top of the dial (only if it can know it)
        if (sensorAvailable) {
            val top = Offset(center.x, center.y - radius + 22f * u)
            drawPath(
                Path().apply {
                    moveTo(top.x, top.y)
                    lineTo(top.x - 6f * u, top.y - 10f * u)
                    lineTo(top.x + 6f * u, top.y - 10f * u)
                    close()
                },
                color = if (light) PaperEmber else Neo.ember, // the phone's "now"
            )
        }

        // the Kaaba's needle — the gold that means something
        rotate(needleAngle, center) {
            val tip = Offset(center.x, center.y - radius * .72f)
            val tail = Offset(center.x, center.y + radius * .30f)
            drawLine(
                color = scheme.primary,
                start = tail,
                end = tip,
                strokeWidth = 3f * u,
                cap = StrokeCap.Round,
            )
            drawPath(
                Path().apply {
                    moveTo(tip.x, tip.y)
                    lineTo(tip.x - 6f * u, tip.y + 12f * u)
                    lineTo(tip.x + 6f * u, tip.y + 12f * u)
                    close()
                },
                color = scheme.primary,
            )
        }
        // the Kaaba at the centre: a small cuboid with its kiswa band
        val k = 8f * u
        drawRoundRect(
            color = scheme.primary,
            topLeft = Offset(center.x - k, center.y - k),
            size = Size(k * 2, k * 2),
            cornerRadius = androidx.compose.ui.geometry.CornerRadius(2f * u),
            style = Stroke(width = 2f * u),
        )
        drawLine(
            color = scheme.primary,
            start = Offset(center.x - k, center.y - k * .3f),
            end = Offset(center.x + k, center.y - k * .3f),
            strokeWidth = 2f * u,
        )
    }
}
