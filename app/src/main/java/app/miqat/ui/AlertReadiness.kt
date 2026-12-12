package app.miqat.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp

/**
 * The four system doors an alarm needs, checked on the spot. Plain words, one
 * tap to open each: the user should never wonder why nothing rang.
 *
 * Android grants none of these by itself (except the exact alarm on older
 * releases), and each has its own screen, so a single "enable" switch would
 * lie. This card shows the truth and the way there.
 */
@Composable
internal fun AlertReadiness(context: android.content.Context, onRequestPermission: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val nm = context.getSystemService(android.app.NotificationManager::class.java)
    val am = context.getSystemService(android.app.AlarmManager::class.java)
    val pm = context.getSystemService(android.os.PowerManager::class.java)
    val notifications =
        androidx.core.app.NotificationManagerCompat.from(context).areNotificationsEnabled()
    val exact = android.os.Build.VERSION.SDK_INT < 31 || am?.canScheduleExactAlarms() != false
    val fullScreen = android.os.Build.VERSION.SDK_INT < 34 || nm?.canUseFullScreenIntent() != false
    val battery = pm?.isIgnoringBatteryOptimizations(context.packageName) == true
    val all = notifications && exact && fullScreen && battery
    Column(
        Modifier.fillMaxWidth().padding(bottom = Space.lg)
            .clip(RoundedCornerShape(Radius.card))
            .background(scheme.surfaceVariant.copy(alpha = .45f))
            .padding(vertical = Space.sm),
    ) {
        Text(
            if (all) "التنبيهات مهيّأة على هذا الجهاز" else "أكمل ما يلزم ليصل التنبيه في وقته",
            style = MaterialTheme.typography.titleSmall,
            color = scheme.onSurface,
            modifier = Modifier.padding(horizontal = Space.lg, vertical = Space.xs),
        )
        Text(
            if (all) "لا حاجة إلى خطوة أخرى." else "اضغط أي صف لتفعيله.",
            style = MaterialTheme.typography.bodySmall,
            color = scheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = Space.lg),
        )
        ReadinessRow("إشعارات التطبيق", notifications, "السماح") { onRequestPermission() }
        ReadinessRow("مواعيد دقيقة", exact, "فتح") {
            if (android.os.Build.VERSION.SDK_INT >= 31) {
                runCatching {
                    context.startActivity(
                        android.content.Intent(
                            android.provider.Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM,
                            android.net.Uri.parse("package:${context.packageName}"),
                        ).addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK),
                    )
                }
            }
        }
        ReadinessRow("شاشة تنبيه كاملة", fullScreen, "فتح") {
            if (android.os.Build.VERSION.SDK_INT >= 34) {
                runCatching {
                    context.startActivity(
                        android.content.Intent(
                            android.provider.Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT,
                            android.net.Uri.parse("package:${context.packageName}"),
                        ).addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK),
                    )
                }
            }
        }
        ReadinessRow("منع إيقاف البطارية", battery, "فتح") {
            app.miqat.core.CountdownController.openBatterySettings(context)
        }
    }
}

@Composable
private fun ReadinessRow(title: String, ok: Boolean, action: String, onClick: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    Row(
        Modifier.fillMaxWidth().clickable(enabled = !ok) { onClick() }
            .padding(horizontal = Space.lg, vertical = Space.sm),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Start,
    ) {
        Text(
            if (ok) "✓" else "•",
            style = MaterialTheme.typography.titleMedium,
            color = if (ok) scheme.primary else scheme.tertiary,
            modifier = Modifier.width(22.dp),
        )
        Text(
            title,
            style = MaterialTheme.typography.bodyMedium,
            color = scheme.onSurface,
            modifier = Modifier.weight(1f),
        )
        Text(
            if (ok) "جاهز" else action,
            style = MaterialTheme.typography.labelLarge,
            color = if (ok) scheme.onSurfaceVariant else scheme.primary,
        )
    }
}
