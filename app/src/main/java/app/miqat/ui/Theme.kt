package app.miqat.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.miqat.R

/**
 * THE MIQAT DESIGN SYSTEM (v4 — neumorphism; docs/mockups/neumorphism.html).
 *
 * One charcoal surface; every element is either CARVED into it or RAISED from
 * it. There is no card fill and no coloured stroke. Depth and the direction
 * of every shadow come from [Neumorph.kt] and [LocalLightPhase], never from
 * a Material elevation. The palette below is semantic: brass is "ours",
 * ember is urgency, teal is a window of time. Tokens with older names are
 * kept as aliases only until their screens are re-materialed in later
 * sessions — the app must build between sessions.
 */
object Neo {
    val bg = Color(0xFF2B2C28)
    val surface = bg
    val surfaceHigh = Color(0xFF32332E)
    val outline = Color(0xFF5A5A50)
    val outlineVariant = Color(0xFF46463E)
    val brass = Color(0xFFE8C97A)
    val brassDeep = Color(0xFFB8934A)
    val brassDark = Color(0xFF5A4A28)
    val ember = Color(0xFFFF8566)
    val teal = Color(0xFF6DD4C8)
    val text = Color(0xFFDAD8CE)
    val dim = Color(0xFF9C9C90)      // 5.07:1 — the mockup's --dim was 4.04
    val dimSoft = Color(0xFF7A7A70)  // 3.24:1 — MARKS only, never text

    val paperBg = Color(0xFFE8E8E2)
    val paperHigh = Color(0xFFF2F2ED)
    val paperOutline = Color(0xFFB8B8AE)
    val paperText = Color(0xFF2A2B26)
    val paperDim = Color(0xFF5C5C54)
    val paperDimSoft = Color(0xFF767669)
    val paperBrass = Color(0xFF7A5C14)
    val paperEmber = Color(0xFFA83A1D)
    val paperTeal = Color(0xFF1C6B60)
    // the luminary is a physical object: metal, not a flat swatch
    val sunCore = Color(0xFFFFF8E0)
    val sunMid = Color(0xFFF0C875)
    val sunDeep = Color(0xFFD4A857)
    val sunEdge = Color(0xFF8A6B30)
    val sunRim = Color(0xFF5A4A28)
    val moonPale = Color(0xFFF8F4E0)
}

// --- legacy names, now pointing at the new material -----------------------
val Gold = Neo.brass
val Saffron = Neo.ember
val Lapis = Neo.bg
val Cream = Neo.brass
val Amber = Neo.brass
val Teal = Neo.teal
val Sunset = Neo.ember
val UrgencySoon = Neo.ember.copy(alpha = 0.85f)
val UrgencyImminent = Neo.ember

val NightBg = Neo.bg
val NightSurface = Neo.surface
val NightSurfaceHigh = Neo.surfaceHigh
val NightOutline = Neo.outline
val NightOutlineVariant = Neo.outlineVariant
val NightText = Neo.text
val NightTextDim = Neo.dim

val PaperBg = Neo.paperBg
val PaperSurface = Neo.paperBg
val PaperSurfaceHigh = Neo.paperHigh
val PaperOutline = Neo.paperOutline
val InkText = Neo.paperText
val InkTextDim = Neo.paperDim

val PaperGold = Color(0xFF6F5610)
val PaperWarm = Neo.paperBrass
val PaperSaffron = Neo.paperEmber
val PaperEmber = Neo.paperEmber
val PaperTeal = Neo.paperTeal
val PaperFaint = Color(0xFF645C4F)
val PaperGround = Neo.paperBg
val PaperTrack = Color(0xFFC3C3BE)
val PaperTrackHigh = Color(0xFFD2D2CC)
val PaperFastMid = Color(0xFFDDEDE8)
val PaperFastEnd = Color(0xFFD1E7E1)
val PaperMint = Neo.teal
val PaperSunCore = Neo.brass
val PaperSunHighlight = Color(0xFFFFFFFF)

/** Fixed ink for the moments that keep their own ground in both schemes. */
val OnDark = Neo.text
val OnDarkDim = Neo.dim
val OnDarkFaint = Neo.dimSoft
val OnDarkWarm = Neo.brass
val OnDarkTrack = Neo.outlineVariant

/** Radius of a carved or raised object — the mockup's 14/22/24/28 ramp. */
object Radius {
    val chip = 10.dp
    val control = 12.dp
    val row = 14.dp
    val card = 18.dp
    val panel = 22.dp
    val hero = 28.dp
    val nav = 20.dp
}

@Composable
fun isLightTheme(): Boolean = MaterialTheme.colorScheme.background.luminance() > 0.5f

/** A single material: the page has NO gradient (§9 — no decorative gradient). */
@Composable
fun pageWash(): List<Color> = listOf(
    MaterialTheme.colorScheme.background,
    MaterialTheme.colorScheme.background,
)

private fun darkColors(accent: Accent) = darkColorScheme(
    primary = Color(accent.dark),
    onPrimary = Neo.bg,
    primaryContainer = Neo.brassDark,
    onPrimaryContainer = Neo.brass,
    secondary = Neo.teal,
    onSecondary = Neo.bg,
    tertiary = Neo.ember,
    onTertiary = Neo.bg,
    tertiaryContainer = Neo.bg,
    onTertiaryContainer = Neo.brass,
    background = Neo.bg,
    onBackground = Neo.text,
    surface = Neo.surface,
    onSurface = Neo.text,
    surfaceVariant = Neo.surfaceHigh,
    onSurfaceVariant = Neo.dim,
    outline = Neo.outline,
    outlineVariant = Neo.outlineVariant,
    error = Neo.ember,
    onError = Neo.bg,
)

private fun lightColors(accent: Accent) = lightColorScheme(
    primary = Color(accent.light),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFF1E4C4),
    onPrimaryContainer = Color(0xFF4A3708),
    secondary = Neo.paperTeal,
    onSecondary = Color(0xFFFFFFFF),
    tertiary = Neo.paperEmber,
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFF4DCD0),
    onTertiaryContainer = Color(0xFF7A2A14),
    background = Neo.paperBg,
    onBackground = Neo.paperText,
    surface = Neo.paperBg,
    onSurface = Neo.paperText,
    surfaceVariant = Neo.paperHigh,
    onSurfaceVariant = Neo.paperDim,
    outline = Neo.paperOutline,
    outlineVariant = Color(0xFFCFCFC8),
    error = Neo.paperEmber,
    onError = Color(0xFFFFFFFF),
)

/** Noto Kufi — the display face for numerals, countdowns and section names. */
val Kufi = FontFamily(
    Font(R.font.notokufiarabic_regular, FontWeight.Normal),
    Font(R.font.notokufiarabic_semibold, FontWeight.SemiBold),
    Font(R.font.notokufiarabic_bold, FontWeight.Bold),
)

/** IBM Plex Sans Arabic — the body face. Bundled; never fetched at runtime. */
val Plex = FontFamily(
    Font(R.font.ibmplexsansarabic_regular, FontWeight.Normal),
    Font(R.font.ibmplexsansarabic_medium, FontWeight.Medium),
    Font(R.font.ibmplexsansarabic_semibold, FontWeight.SemiBold),
)

/** Cairo is retained for legacy numeral call sites until their screen's pass. */
val Cairo = FontFamily(
    Font(R.font.cairo_regular, FontWeight.Normal),
    Font(R.font.cairo_medium, FontWeight.Medium),
    Font(R.font.cairo_bold, FontWeight.Bold),
)

val TabularFigures = "tnum"

/**
 * Kufi and Plex both carry tall ascent/descent, and on Android < 29 the
 * platform adds font padding on top. A 48sp numeral measured 101dp tall on a
 * real API 27 phone. Drop the padding once, here, for every style: line boxes
 * follow lineHeight instead of the font's extremes.
 */
private val noFontPad = androidx.compose.ui.text.PlatformTextStyle(includeFontPadding = false)
// Font metrics (not just padding) can exceed lineHeight: Kufi at 48sp
// measured a 101dp line box on a real phone. Trim.Both makes lineHeight the
// line box, symmetric around the glyphs.
private val tightLine = androidx.compose.ui.text.style.LineHeightStyle(
    alignment = androidx.compose.ui.text.style.LineHeightStyle.Alignment.Center,
    trim = androidx.compose.ui.text.style.LineHeightStyle.Trim.Both,
)

private fun kufi(size: Int, lh: Int, weight: FontWeight) = TextStyle(
    fontFamily = Kufi, fontWeight = weight, fontSize = size.sp, lineHeight = lh.sp,
    platformStyle = noFontPad,
    lineHeightStyle = tightLine,
)

private fun plex(size: Int, lh: Int, weight: FontWeight = FontWeight.Normal) = TextStyle(
    fontFamily = Plex, fontWeight = weight, fontSize = size.sp, lineHeight = lh.sp,
    platformStyle = noFontPad,
    lineHeightStyle = tightLine,
)

private val MiqatType = Typography(
    displayLarge = kufi(58, 64, FontWeight.Bold),
    displayMedium = kufi(45, 52, FontWeight.Bold),
    displaySmall = kufi(36, 44, FontWeight.Bold),
    headlineLarge = kufi(30, 38, FontWeight.Bold),
    headlineMedium = kufi(26, 34, FontWeight.Bold),
    headlineSmall = kufi(22, 30, FontWeight.SemiBold),
    titleLarge = plex(20, 28, FontWeight.SemiBold),
    titleMedium = plex(16, 24, FontWeight.Medium),
    titleSmall = plex(14, 20, FontWeight.Medium),
    bodyLarge = plex(16, 24),
    bodyMedium = plex(14, 21),
    bodySmall = plex(12, 18),
    labelLarge = plex(14, 20, FontWeight.Medium),
    labelMedium = plex(12, 16, FontWeight.Medium),
    labelSmall = plex(11, 16, FontWeight.Medium),
)

object Space {
    val xs = 4.dp
    val sm = 8.dp
    val md = 12.dp
    val lg = 16.dp
    val xl = 24.dp
    val xxl = 32.dp
}

@Composable
fun MiqatTheme(
    dark: Boolean = isSystemInDarkTheme(),
    accent: Accent = Accent.GOLD,
    reducedMaterial: Boolean = false,
    content: @Composable () -> Unit,
) {
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
        CompositionLocalProvider(
            LocalNeuMaterial provides if (dark) NeumorphPalette.charcoal else NeumorphPalette.paper,
            LocalReducedMaterial provides reducedMaterial,
        ) {
            MaterialTheme(
                colorScheme = if (dark) darkColors(accent) else lightColors(accent),
                typography = MiqatType,
                content = content,
            )
        }
    }
}
