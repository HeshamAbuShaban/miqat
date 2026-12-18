package app.miqat.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import app.miqat.core.PrayerQuietController
import app.miqat.core.PrayerQuietRules
import app.miqat.core.PrayerQuietScheduler

/**
 * «سكينة الصلاة» — the screen that explains the idea, shows the truth about
 * the system permission, and lets the user choose when and how long the phone
 * goes quiet.
 */
@Composable
fun PrayerQuietSection(state: AppState, fmt: Fmt) {
    val context = LocalContext.current
    val p = state.prayerQuiet
    val scheme = MaterialTheme.colorScheme
    // The permission lives in the SYSTEM settings, so re-read it every time the
    // user comes back — a stale "not granted" would make the feature look dead.
    val lifecycleOwner = LocalLifecycleOwner.current
    var access by remember { mutableStateOf(PrayerQuietController.hasAccess(context)) }
    var explain by remember { mutableStateOf(false) }
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                access = PrayerQuietController.hasAccess(context)
                if (access) PrayerQuietScheduler.reschedule(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    if (explain) {
        AlertDialog(
            onDismissRequest = { explain = false },
            title = { Text("إذن عدم الإزعاج") },
            text = {
                Text(
                    "«سكينة الصلاة» يستعمل وضع عدم الإزعاج في النظام ليصمت الهاتف وقت " +
                        "الصلاة، ثم يعيد وضعك السابق بعدها. يحتاج إذن «الوصول إلى عدم " +
                        "الإزعاج» من شاشة النظام مرة واحدة، ولا يستعمل شيئًا غيره."
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    explain = false
                    PrayerQuietController.openAccessSettings(context)
                }) { Text("فتح الإعدادات") }
            },
            dismissButton = {
                TextButton(onClick = { explain = false }) { Text("لاحقًا") }
            },
        )
    }

    Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = Space.lg)) {
        SettingsScreenTitle("سكينة الصلاة", "الهاتف يصمت وقت الصلاة، ويعود كما كان بعدها")
        Text(
            "في الصلاة ينبغي أن يخشع المصلّي، وهاتفٌ يرنّ في الصفّ يشوّش على الجميع. " +
                "عند تشغيل هذا الخيار يطلب التطبيق من النظام إسكات الهاتف (وضع عدم " +
                "الإزعاج) من دخول الوقت ولمدة تختارها، ثم يعيد الهاتف إلى وضعه السابق.",
            style = MaterialTheme.typography.bodyMedium,
            color = scheme.onSurfaceVariant,
            modifier = Modifier.padding(bottom = Space.md),
        )
        Column(
            Modifier.fillMaxWidth().padding(bottom = Space.lg)
                .clip(RoundedCornerShape(Radius.card))
                .background(scheme.surfaceVariant.copy(alpha = .45f))
                .padding(vertical = Space.sm),
        ) {
            Text(
                if (access) "الإذن ممنوح — سكينة الصلاة جاهزة" else "خطوة واحدة باقية: إذن عدم الإزعاج",
                style = MaterialTheme.typography.titleSmall,
                color = scheme.onSurface,
                modifier = Modifier.padding(horizontal = Space.lg, vertical = Space.xs),
            )
            if (!access) {
                NavRow(
                    "إذن عدم الإزعاج",
                    "غير ممنوح — اضغط لفتح شاشة النظام",
                    onClick = { PrayerQuietController.openAccessSettings(context) },
                )
            }
        }

        ToggleRow(
            "سكينة الصلاة",
            if (p.enabled) "تعمل وقت الصلوات المختارة" else "مطفأة — الهاتف يرنّ كعادته",
            p.enabled,
        ) { v ->
            if (v && !access) {
                explain = true
            } else {
                state.updatePrayerQuiet(p.copy(enabled = v))
            }
        }
        Divider(Modifier.padding(horizontal = Space.lg))

        if (p.enabled) {
            NavRow(
                "طريقة الصمت",
                if (p.mode == PrayerQuietRules.MODE_PRIORITY) {
                    "الأولويات فقط — لا يزعجك إلا من سمحت له"
                } else {
                    "صامت تمامًا — المنبّه يبقى مسموعًا"
                },
                onClick = {
                    state.updatePrayerQuiet(
                        p.copy(
                            mode = if (p.mode == PrayerQuietRules.MODE_PRIORITY) PrayerQuietRules.MODE_ALARMS
                            else PrayerQuietRules.MODE_PRIORITY
                        )
                    )
                },
            )
            Divider(Modifier.padding(horizontal = Space.lg))
            NavRow(
                "مدة الصمت بعد الأذان",
                "بعد دخول الوقت بـ ${fmt.n(p.durationMinutes)} دقيقة",
                onClick = {
                    val options = PrayerQuietRules.DURATIONS
                    val next = options[(options.indexOf(p.durationMinutes).takeIf { it >= 0 }?.plus(1) ?: 0) % options.size]
                    state.updatePrayerQuiet(p.copy(durationMinutes = next))
                },
            )
            Divider(Modifier.padding(horizontal = Space.lg))
            SectionLabel("أي صلاة؟", Modifier.padding(top = Space.md))
            PrayerQuietRules.PRAYER_LABELS.forEachIndexed { k, label ->
                ToggleRow(label, null, p.prayerOn(k)) { v ->
                    val list = p.perPrayer.toMutableList().also { it[k] = v }
                    state.updatePrayerQuiet(p.copy(perPrayer = list))
                }
            }
            Divider(Modifier.padding(horizontal = Space.lg, vertical = Space.sm))
            ToggleRow(
                "سكون الليل",
                "صامت من العشاء إلى الفجر — لنومٍ بلا مقاطعة. المنبّه يبقى مسموعًا",
                p.nightQuiet,
            ) { v -> state.updatePrayerQuiet(p.copy(nightQuiet = v)) }
            ToggleRow(
                "إشعار صامت أثناء السكون",
                "يقول لك لماذا الهاتف صامت وإلى متى",
                p.notify,
            ) { v -> state.updatePrayerQuiet(p.copy(notify = v)) }
            Divider(Modifier.padding(horizontal = Space.lg))
        }

        Spacer(Modifier.height(Space.md))
        Text(
            "لا يتصل التطبيق بأي شبكة، ولا يغيّر صوت المكالمات أو الوسائط إلا عبر وضع " +
                "عدم الإزعاج في النظام. إن غيّرت الوضع بنفسك أثناء السكون فاختيارك يبقى، " +
                "وإن أطفأت الإذن توقّفت الميزة. بعض الهواتف قد تؤخّر البدء إذا وفّرت " +
                "الطاقة بقوة؛ ففعّل «منع النظام من إيقاف التنبيهات» في الإشعارات.",
            style = MaterialTheme.typography.bodySmall,
            color = scheme.onSurfaceVariant,
            modifier = Modifier.padding(bottom = Space.xl),
        )
    }
}
