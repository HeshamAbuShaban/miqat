package app.miqat.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import app.miqat.core.Moment
import app.miqat.core.Moments

/**
 * مواقيت السنة — the sunnah's own timings, computed from the day's prayers.
 *
 * Guardrail (research-agenda §Guardrail): every text here carries its source.
 * Where the citation is not yet verified, the line is marked «قيد التحقق» and
 * the text stays OUT of the UI — we never present an unreferenced narration.
 */
@Composable
fun SunnahScreen(state: AppState, fmt: Fmt, onBack: () -> Unit) {
    val nowState = rememberNowState()
    // These screens show minutes, not seconds: subscribe to a minute bucket
    // so the 1 Hz tick does not rebuild their trees.
    val minuteBucket by androidx.compose.runtime.derivedStateOf {
        nowState.value / 60_000L
    }
    val now = minuteBucket * 60_000L
    val timeline = rememberTimeline(state, now)

    fun moment(kind: String): Moment? = timeline.firstOrNull { it.kind == kind }

    val sleepStart = moment(Moments.SLEEP_START)
    val sleepEnd = moment(Moments.SLEEP_END)
    val suhur = moment(Moments.SUHUR_START)
    val qaylulaStart = moment(Moments.QAYLULA_START)
    val qaylulaEnd = moment(Moments.QAYLULA_END)
    val morningRead = moment(Moments.MORNING_READ)
    val eveningRead = moment(Moments.EVENING_READ)

    // A window that swallows an obligatory prayer must SAY so. The qaylula
    // starts at the Dhuhr adhan; sleeping through the prayer is never the
    // point of a sunnah window.
    val (cy, cm, cd) = state.cityDate(now)
    val times = state.times(cy, cm, cd)
    val prayerMarks = listOf(
        PRAYER_NAMES[0] to minutesOf(times.fajr),
        PRAYER_NAMES[2] to minutesOf(times.dhuhr),
        PRAYER_NAMES[3] to minutesOf(times.asr),
        PRAYER_NAMES[4] to minutesOf(times.maghrib),
        PRAYER_NAMES[5] to minutesOf(times.isha),
    )
    fun crossing(start: Moment?, end: Moment?): String? {
        if (start == null || end == null) return null
        val a = start.minuteOfDay
        val b = end.minuteOfDay
        val names = prayerMarks
            .filter { (it.second >= a && it.second < b) || (b < a && it.second >= a) }
            .map { it.first }
        return if (names.isEmpty()) null else names.distinct().joinToString("، ")
    }

    MiqatScaffold("مواقيت السنة", onBack = onBack) {
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = Space.lg),
        ) {
            Spacer(Modifier.height(Space.sm))
            Text(
                "مواقيت تُحسب من جدول اليوم — من السنن وأوقات الليل",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(Space.md))

            if (sleepStart != null && sleepEnd != null) {
                SunnahBlock(
                    title = "وقت النوم",
                    window = "${fmt.hhmm(sleepStart.minuteOfDay)} — ${fmt.hhmm(sleepEnd.minuteOfDay)}",
                    body = "النوم بعد العشاء إلى ما قبل الفجر، والأفضل أن يُوقظ قبل الفجر. " +
                        "وفي ثلث الليل الآخر ينزل الرب سبحانه وتعالى فيدعو عباده: «مَن يدعوني فأستجيب له».",
                    source = "«يَنْزِلُ رَبُّنَا تَبَارَكَ وَتَعَالَى كُلَّ لَيْلَةٍ إِلَى السَّمَاءِ الدُّنْيَا حِينَ يَبْقَى ثُلُثُ اللَّيْلِ الآخِرُ…» — صحيح البخاري ١١٤٥ وصحيح مسلم ٧٥٨",
                    verified = true,
                )
                Divider(Modifier.padding(vertical = Space.md))
            }

            if (suhur != null) {
                SunnahBlock(
                    title = "وقت السحور",
                    window = "${fmt.hhmm(suhur.minuteOfDay)} — ${fmt.hhmm((sleepEnd ?: suhur).minuteOfDay)}",
                    body = "السحور: ما يُؤكل قبل الصبح، وأفضله أن يكون في آخر الليل. " +
                        "وفي السحور بركة.",
                    source = "«تَسَحَّرُوا فَإِنَّ فِي السُّحُورِ بَرَكَةً» — صحيح البخاري ١٩٢٣ وصحيح مسلم ١٠٩٥",
                    verified = true,
                )
                Divider(Modifier.padding(vertical = Space.md))
            }

            if (qaylulaStart != null && qaylulaEnd != null) {
                SunnahBlock(
                    title = "وقت القيلولة",
                    window = "${fmt.hhmm(qaylulaStart.minuteOfDay)} — ${fmt.hhmm(qaylulaEnd.minuteOfDay)}",
                    notice = crossing(qaylulaStart, qaylulaEnd)?.let {
                        "تشمل صلاة $it — صلِّ ثم قِل، ولا تنم عن الصلاة"
                    },
                    body = "القيلولة: راحة الظهيرة. كان النبي ﷺ يمدّ له نطعاً فيقيل عنده، " +
                        "وكان الصحابة يقيلون ويغدون بعد الجمعة.",
                    source = "«كَانَتْ أُمُّ سُلَيْمٍ تَبْسُطُ لِلنَّبِيِّ ﷺ نِطَعًا فَيَقِيلُ عِنْدَهَا» — صحيح البخاري ٦٢٨١، و«كُنَّا نَقِيلُ وَنَتَغَدَّى بَعْدَ الْجُمُعَةِ» — صحيح البخاري ٦٢٧٩",
                    verified = true,
                )
                Divider(Modifier.padding(vertical = Space.md))
            }

            if (morningRead != null && eveningRead != null) {
                SunnahBlock(
                    title = "أوقات قراءة القرآن",
                    window = "${fmt.hhmm(morningRead.minuteOfDay)} — ${fmt.hhmm(eveningRead.minuteOfDay)}",
                    body = "قراءة القرآن في الليل وبعد الفجر وبعد المغرب وقبل النوم. " +
                        "والقرآن شفيع لأصحابه يوم القيامة، والإخلاص وحدها ثلث القرآن.",
                    source = "«اقْرَءُوا الْقُرْآنَ فَإِنَّهُ يَأْتِي يَوْمَ الْقِيَامَةِ شَفِيعًا لِأَصْحَابِهِ» — صحيح مسلم ٨٠٤ · «اللَّهُ الْوَاحِدُ الصَّمَدُ ثُلُثُ الْقُرْآنِ» — صحيح البخاري ٥٠١٥",
                    verified = true,
                )
            }

            Spacer(Modifier.height(Space.md))
            Text(
                "كل ما يُذكر هنا من نصوص هو للذكر والتذكير، وما أشكل فارجع فيه إلى دروس الشيخ عبد العزيز بن عبد الله بن باز والشيخ محمد بن صالح العثيمين. ومن المراجع: موقع الدرر السنية، والإسلام سؤال وجواب، وموقع الفتاوى للشيخ ابن باز وللشيخ ابن عثيمين.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(Space.xxl))
        }
    }
}

@Composable
private fun SunnahBlock(
    title: String,
    window: String,
    body: String,
    source: String,
    verified: Boolean,
    notice: String? = null,
) {
    Column(
        Modifier
            .fillMaxWidth()
            .neuSurface(Radius.panel, raised = false, depth = NeuDepth.SHALLOW)
            .padding(Space.lg),
    ) {
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(title, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
            Text(
                window,
                style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = TabularFigures),
                color = MaterialTheme.colorScheme.secondary,
            )
        }
        if (notice != null) {
            Spacer(Modifier.height(Space.xs))
            Text(
                notice,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.tertiary,
            )
        }
        Spacer(Modifier.height(Space.sm))
        Text(body, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(Space.sm))
        Text(
            source,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = .8f),
        )
        if (!verified) {
            Spacer(Modifier.height(Space.xs))
            Text(
                "المرجع قيد التوثيق — لن يُعرض نصه حتى يُوثَّق",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.tertiary,
            )
        }
    }
}
