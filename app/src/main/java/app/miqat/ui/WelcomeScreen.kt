package app.miqat.ui

import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

/**
 * The first-run introduction. Five things a new user should know before the
 * first prayer: where the times come from, that nothing rings until asked,
 * «سكينة الصلاة» and its system permission, what else the app carries, and
 * that it never touches the network.
 *
 * It is shown ONCE (the flag lives in UserSettings) and can be opened again
 * from Settings → «التعريف بالتطبيق».
 */
@Composable
fun WelcomeScreen(
    onStart: () -> Unit,
    showBack: Boolean = false,
    onBack: () -> Unit = {},
) {
    val scheme = MaterialTheme.colorScheme
    Box(Modifier.fillMaxSize().background(scheme.background)) {
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState())
                .padding(horizontal = Space.lg, vertical = Space.xl),
        ) {
            if (showBack) {
                Row(
                    Modifier
                        .heightIn(min = 48.dp)
                        .clickable(onClickLabel = "رجوع") { onBack() }
                        .padding(end = Space.md),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(Space.xs),
                ) {
                    Icon(
                        Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "رجوع",
                        tint = scheme.primary,
                        modifier = Modifier.size(24.dp),
                    )
                    Text("رجوع", style = MaterialTheme.typography.bodyMedium, color = scheme.primary)
                }
                Spacer(Modifier.height(Space.sm))
            }
            Text(
                "أهلًا بك في الميقات",
                style = MaterialTheme.typography.headlineMedium,
                color = scheme.onBackground,
            )
            Spacer(Modifier.height(Space.sm))
            Text(
                "خمسة أشياء تُغني عن البحث عنها:",
                style = MaterialTheme.typography.bodyMedium,
                color = scheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(Space.lg))
            IntroItem(
                "١ — المواقيت تُحسب على جهازك",
                "اختر مدينتك مرة واحدة، ويحسب التطبيق الصلوات من إحداثياتها بلا إنترنت ولا حساب.",
            )
            IntroItem(
                "٢ — لا شيء يرنّ من أول تشغيل",
                "الإشعارات وصوت الأذان والاهتزاز كلها مطفأة. شغّل ما تريد وحدك من «الإعدادات ← التنبيهات». " +
                    "ومواقيت اليوم الخمس تظهر كلها في إشعار من زر الإعدادات السريعة «مواقيت الصلاة» أو الضغط المطوّل على الأيقونة، بلا فتح التطبيق.",
            )
            IntroItem(
                "٣ — سكينة الصلاة",
                "وقت الصلاة يصمت الهاتف حتى لا يشوّش على المصلّين، ثم يعود إلى وضعه. " +
                    "يحتاج إذن «عدم الإزعاج» من النظام مرة واحدة، ويُشغَّل من «الإعدادات ← سكينة الصلاة». " +
                    "وفيه «سكون الليل» من العشاء إلى الفجر لنومٍ بلا مقاطعة.",
            )
            IntroItem(
                "٤ — القبلة والطاعات والصيام والتقويم",
                "كلها في التطبيق: اتجاه القبلة من مدينتك، ودليل الطاعات، والصيام، والتقويم الهجري وتحويله.",
            )
            IntroItem(
                "٥ — بلا إنترنت وبلا تتبّع",
                "التطبيق لا يملك إذن الإنترنت أصلًا، ولا إعلانات ولا حسابات. كل شيء على جهازك.",
            )
            Spacer(Modifier.height(Space.lg))
            Button(
                onClick = onStart,
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
            ) {
                Text("ابدأ", style = MaterialTheme.typography.titleMedium)
            }
            Spacer(Modifier.height(Space.md))
            Text(
                "تجد هذا التعريف مرة أخرى في: الإعدادات ← التعريف بالتطبيق.",
                style = MaterialTheme.typography.bodySmall,
                color = scheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun IntroItem(title: String, body: String) {
    Column(Modifier.fillMaxWidth().padding(bottom = Space.lg)) {
        Text(
            title,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onBackground,
        )
        Spacer(Modifier.height(2.dp))
        Text(
            body,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
