package app.miqat.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import app.miqat.core.OfficialTimes
import app.miqat.core.Reconciliation

/**
 * VERIFICATION — «تحقّق من المواعيد»: the official timetable is compared
 * prayer by prayer with the app's computation, then optionally adopted as
 * manual adjustments. Nothing is sent anywhere.
 */
@Composable
fun VerifyScreen(state: AppState, fmt: Fmt, onBack: () -> Unit) {
    val (y, m, d) = state.cityDate(System.currentTimeMillis())
    val computed = state.times(y, m, d).list.map { minutesOf(it) }
    val focus = LocalFocusManager.current
    val scheme = MaterialTheme.colorScheme
    val dim = scheme.onSurfaceVariant

    // PREFILLED with the app's own times: the user edits only the fields the
    // masjid's table differs on, instead of typing six values from scratch.
    val appTimes = computed.map { h ->
        app.miqat.core.NumFmt.digits("%d:%02d".format(h / 60, h % 60), fmt.ar)
    }
    var fajr by remember(appTimes) { mutableStateOf(appTimes[0]) }
    var sunrise by remember(appTimes) { mutableStateOf(appTimes[1]) }
    var dhuhr by remember(appTimes) { mutableStateOf(appTimes[2]) }
    var asr by remember(appTimes) { mutableStateOf(appTimes[3]) }
    var maghrib by remember(appTimes) { mutableStateOf(appTimes[4]) }
    var isha by remember(appTimes) { mutableStateOf(appTimes[5]) }
    var applied by remember { mutableStateOf(false) }
    var beforeAdjusts by remember { mutableStateOf(state.adjusts) }
    var beforeOfficial by remember { mutableStateOf(state.officialAdopted) }

    val labels = listOf("الفجر", "الشروق", "الظهر", "العصر", "المغرب", "العشاء")
    val values = listOf(fajr, sunrise, dhuhr, asr, maghrib, isha)
    val setters = listOf<(String) -> Unit>(
        { fajr = it }, { sunrise = it }, { dhuhr = it }, { asr = it }, { maghrib = it }, { isha = it },
    )
    val parsed = values.map { OfficialTimes.parse(normalizeTime(it)) }
    val official = if (parsed.all { it != null }) OfficialTimes(
        parsed[0]!!, parsed[1]!!, parsed[2]!!, parsed[3]!!, parsed[4]!!, parsed[5]!!,
    ) else null
    val reconciliation = official?.let { Reconciliation(computed, it.asList()) }
    val invalid = labels.indices.filter { values[it].isNotBlank() && parsed[it] == null }
    val filled = values.count { it.isNotBlank() }

    MiqatScaffold("تحقّق من المواعيد", onBack = onBack) {
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = Space.lg)) {
            Spacer(Modifier.height(Space.sm))
            Text(
                "أدخل مواقيت مدينتك الرسمية — من المسجد أو الجهة التي تعتمدها — وسيقارنها التطبيق بحسابه.",
                style = MaterialTheme.typography.bodyMedium, color = dim,
            )
            Text("لا يُرسل شيء إلى أي جهة — المقارنة على جهازك وحده.", style = MaterialTheme.typography.bodySmall, color = dim)

            StepTitle("١", "المواعيد الرسمية", "الحقول مملوءة بحساب التطبيق — غيّر ما يختلف عندك فقط")
            labels.forEachIndexed { i, label ->
                Row(
                    Modifier.fillMaxWidth().padding(vertical = Space.xs),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(label, style = MaterialTheme.typography.bodyLarge, color = scheme.onSurface)
                    OutlinedTextField(
                        value = values[i],
                        onValueChange = { setters[i](it); applied = false },
                        modifier = Modifier.weight(1f),
                        singleLine = true,
                        isError = values[i].isNotBlank() && parsed[i] == null,
                        placeholder = { Text("٥:١٠", color = dim) },
                        keyboardOptions = KeyboardOptions(imeAction = if (i == labels.lastIndex) ImeAction.Done else ImeAction.Next),
                        keyboardActions = KeyboardActions(
                            onNext = { focus.moveFocus(FocusDirection.Next) }, onDone = { focus.clearFocus() },
                        ),
                        textStyle = MaterialTheme.typography.bodyLarge.copy(textAlign = TextAlign.Center, fontFeatureSettings = TabularFigures),
                    )
                    Spacer(Modifier.width(Space.sm))
                    // the live difference for THIS prayer, as you edit
                    val rowDelta = parsed[i]?.minus(computed[i])
                    Text(
                        when {
                            values[i].isBlank() -> "—"
                            rowDelta == null -> "؟"
                            rowDelta == 0 -> "مطابق"
                            else -> fmt.signed(rowDelta) + " د"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = when {
                            rowDelta == null -> scheme.error
                            rowDelta == 0 -> scheme.secondary
                            else -> scheme.tertiary
                        },
                        modifier = Modifier.width(56.dp),
                        textAlign = TextAlign.End,
                        maxLines = 1,
                    )
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(Space.md)) {
                Text(
                    "مواقيت التطبيق",
                    style = MaterialTheme.typography.labelMedium,
                    color = scheme.primary,
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .clickable { setters.forEachIndexed { i, set -> set(appTimes[i]) }; applied = false }
                        .padding(vertical = Space.sm),
                )
                Text(
                    "امسح الكل",
                    style = MaterialTheme.typography.labelMedium,
                    color = dim,
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .clickable { setters.forEach { it("") }; applied = false }
                        .padding(vertical = Space.sm),
                )
            }
            Text(
                when {
                    invalid.isNotEmpty() -> "وقت غير صالح: " + invalid.joinToString("، ") { labels[it] } + " — استخدم ٥:١٠ أو 17:10."
                    filled == 0 -> "أدخل المواعيد الستة لتظهر المقارنة."
                    filled < labels.size -> "بقي ${fmt.n(labels.size - filled)} مواعيد لإكمال المقارنة."
                    else -> "المواعيد الستة جاهزة للمقارنة."
                },
                style = MaterialTheme.typography.bodySmall, color = if (invalid.isEmpty()) dim else scheme.error,
                modifier = Modifier.padding(top = Space.xs),
            )

            if (reconciliation != null) {
                val match = reconciliation.maxDelta <= 1
                val tab = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = TabularFigures)
                StepTitle("٢", "المقارنة", "حساب التطبيق مقابل الجدول الرسمي")
                Column(
                    Modifier.fillMaxWidth()
                        .neuSurface(Radius.panel, raised = false, depth = NeuDepth.NORMAL)
                        .padding(Space.lg),
                ) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text(if (match) "مطابق" else "مختلف", style = MaterialTheme.typography.titleLarge,
                            color = if (match) scheme.secondary else scheme.tertiary)
                        Spacer(Modifier.weight(1f))
                        Text("أقصى فرق ${fmt.n(reconciliation.maxDelta)} د",
                            style = MaterialTheme.typography.bodySmall, color = dim)
                    }
                    Text(
                        if (match) "المواعيد الرسمية توافق حساب التطبيق ضمن دقيقة."
                        else "${fmt.n(reconciliation.mismatches)} من ٦ مواعيد تختلف بأكثر من دقيقة.",
                        style = MaterialTheme.typography.bodySmall, color = dim,
                    )
                    Spacer(Modifier.height(Space.md))
                    Row(Modifier.fillMaxWidth().padding(vertical = Space.xs)) {
                        Text("الصلاة", Modifier.weight(0.85f), style = MaterialTheme.typography.labelMedium, color = dim)
                        Text("التطبيق", Modifier.weight(1.1f), textAlign = TextAlign.Center, style = MaterialTheme.typography.labelMedium, color = dim)
                        Text("الرسمي", Modifier.weight(1.1f), textAlign = TextAlign.Center, style = MaterialTheme.typography.labelMedium, color = dim)
                        Text("الفرق (د)", Modifier.weight(0.8f), textAlign = TextAlign.End, style = MaterialTheme.typography.labelMedium, color = dim)
                    }
                    Divider()
                    PRAYER_NAMES.forEachIndexed { i, name ->
                        val delta = reconciliation.deltas[i]
                        Row(
                            Modifier.fillMaxWidth().padding(vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(name, Modifier.weight(0.85f), style = MaterialTheme.typography.bodyMedium, color = scheme.onSurface, maxLines = 1)
                            Text(fmt.hhmm(computed[i]), Modifier.weight(1.1f), textAlign = TextAlign.Center, style = tab, color = dim, maxLines = 1)
                            Text(fmt.hhmm(reconciliation.official[i]), Modifier.weight(1.1f), textAlign = TextAlign.Center, style = tab, color = scheme.onSurface, maxLines = 1)
                            Text(
                                fmt.signed(delta), Modifier.weight(0.8f), textAlign = TextAlign.End, style = tab,
                                color = if (kotlin.math.abs(delta) <= 1) dim else scheme.tertiary, maxLines = 1,
                            )
                        }
                    }
                }

                StepTitle("٣", "الاعتماد", "اختياري — يجعل الفروق تعديلات يدوية")
                if (reconciliation.maxDelta > 1 || applied) {
                    Box(
                        Modifier.fillMaxWidth().heightIn(min = 48.dp)
                            .neuSurface(Radius.control, raised = !applied, depth = NeuDepth.NORMAL)
                            .neuClickable(
                                label = if (applied) "التراجع عن التعديلات" else "اعتماد الفروق كتعديلات",
                                haptic = NeuHaptic.COMMIT,
                            ) {
                                if (applied) {
                                    state.updateAdjusts(beforeAdjusts); state.markOfficial(beforeOfficial); applied = false
                                } else {
                                    beforeAdjusts = state.adjusts; beforeOfficial = state.officialAdopted
                                    state.updateAdjusts(reconciliation.asAdjusts()); state.markOfficial(true)
                                    applied = true
                                }
                            }
                            .padding(vertical = Space.md, horizontal = Space.lg),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(if (applied) "تراجَع عن التعديلات" else "اعتمد الفروق كتعديلات يدوية",
                            style = MaterialTheme.typography.titleMedium, color = if (applied) dim else scheme.primary,
                            textAlign = TextAlign.Center)
                    }
                    Spacer(Modifier.height(Space.xs))
                    Text(
                        if (applied) "اعتُمدت الفروق؛ يمكنك التراجع الآن."
                        else "سيحل هذا محل تعديلاتك اليدوية الحالية، ويمكنك التراجع ما دمت في الصفحة.",
                        style = MaterialTheme.typography.bodySmall, color = dim,
                    )
                } else {
                    Text("لا حاجة إلى تعديل: الحساب يوافق الجدول ضمن دقيقة.",
                        style = MaterialTheme.typography.bodySmall, color = dim)
                }
            }
            Spacer(Modifier.height(Space.xxl))
        }
    }
}

/** A numbered step heading — the screen reads input → compare → result. */
@Composable
private fun StepTitle(num: String, title: String, hint: String) {
    Column(Modifier.padding(top = Space.lg, bottom = Space.sm)) {
        Text("$num · $title", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
        Text(hint, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** Arabic-Indic digits and the Arabic decimal separator, as typed or pasted. */
private fun normalizeTime(raw: String): String = buildString {
    raw.trim().forEach { c ->
        append(
            when {
                c in '٠'..'٩' -> '0' + (c - '٠')
                c in '۰'..'۹' -> '0' + (c - '۰')
                c == '٫' -> ':'
                c == 'ص' || c == 'م' -> ' '
                else -> c
            },
        )
    }
}
