package app.miqat.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.miqat.core.Hijri
import app.miqat.core.IslamicDays

/**
 * ONE DAY — ink only. 58dp floor: a 3dp turn pad, the numeral row (26dp, the
 * today plate's height), the secondary date (12dp), a reserved sigil strip
 * (12dp), 3dp of air.
 *
 * Depth is used ONCE in the grid and on ONE day: today's plate. Every other
 * mark is ink — at ~44dp wide a rim per cell smudged into its neighbours and
 * read as one texture (the founder's crowding complaint), so the cells are
 * separated by the board's 3dp gap and nothing else.
 */
internal val CellMinHeight = 58.dp

@Composable
internal fun DayCell(
    cell: app.miqat.core.CalendarCell,
    primaryHijri: Boolean,
    showPrimary: Boolean,
    showSecondary: Boolean,
    showEvents: Boolean,
    lens: String,
    fmt: Fmt,
    onClick: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    // the lens dims the MARKS of unmatched days; nothing disappears, and no
    // numeral is ever dimmed below AA — the ledger stays readable whole
    val relevant = when (lens) {
        "صيام" -> cell.isFast
        "مناسبات" -> cell.isRite || cell.occasion != app.miqat.core.DayOccasion.NONE
        else -> true
    }
    val dimmed = !relevant
    val markDim = if (dimmed) 0.25f else 1f
    val secondaryAlpha = if (dimmed) 0.45f else 1f
    // full ink either way: today is brass, every other day the body ink
    val primaryInk = if (cell.isToday) scheme.primary else scheme.onSurface
    val primary = if (primaryHijri) cell.hijriDay else cell.gregorianDay
    val secondary = if (primaryHijri) cell.gregorianDay else cell.hijriDay

    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(Radius.row))
            .neuClickable(
                label = buildString {
                    append("يوم ")
                    append(fmt.n(cell.hijriDay))
                    append(" ")
                    append(Hijri.MONTHS_AR.getOrElse(cell.hijriMonth - 1) { "" })
                    if (cell.isToday) append(" · اليوم")
                    if (cell.isFast) append(" · صيام")
                    if (cell.occasion != app.miqat.core.DayOccasion.NONE) append(" · مناسبة")
                    if (dimmed) append(" · خارج العدسة")
                },
            ) { onClick() }
            .heightIn(min = CellMinHeight)   // content-sized rows, blanks match
            .padding(vertical = 1.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        // turn pad: a short brass rule, never a full-width line
        Box(Modifier.height(3.dp).fillMaxWidth(), contentAlignment = Alignment.Center) {
            if (cell.turnsHere) {
                Box(
                    Modifier.width(12.dp).height(2.dp)
                        .clip(RoundedCornerShape(1.dp))
                        .background(scheme.primary),
                )
            }
        }

        // primary numeral; TODAY is the grid's only raised object: a 40x26
        // plate behind the numeral, with the ember tab on its reading edge
        Box(Modifier.heightIn(min = 26.dp).fillMaxWidth(), contentAlignment = Alignment.Center) {
            if (cell.isToday) {
                Box(
                    Modifier.width(40.dp).height(26.dp)
                        .neuSurface(Radius.control, raised = true, depth = NeuDepth.SHALLOW),
                ) {
                    // the ember tab sits ON the reading edge, inset from the
                    // plate's rim so it reads as a mark, not a slot
                    Box(
                        Modifier.align(Alignment.BottomCenter)
                            .padding(bottom = 3.dp)
                            .width(14.dp).height(2.dp)
                            .clip(RoundedCornerShape(1.dp))
                            .background(scheme.tertiary),
                    )
                }
            }
            if (showPrimary) {
                Text(
                    fmt.n(primary),
                    modifier = Modifier.capText(if (cell.isToday) 20f else 16f, 1.35f),
                    style = MaterialTheme.typography.bodyLarge.copy(
                        fontFamily = Kufi,
                        fontSize = if (cell.isToday) 20.sp else 16.sp,
                        fontWeight = if (cell.isToday) FontWeight.Bold else FontWeight.SemiBold,
                        fontFeatureSettings = TabularFigures,
                    ),
                    color = primaryInk,
                    maxLines = 1,
                )
            }
        }
        Spacer(Modifier.height(1.dp))

        // secondary date, 10sp floor
        Box(Modifier.heightIn(min = 12.dp), contentAlignment = Alignment.Center) {
            if (showSecondary) {
                Text(
                    fmt.n(secondary),
                    modifier = Modifier.capText(10f, 1.35f),
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = Plex, fontSize = 10.sp,
                        fontFeatureSettings = TabularFigures,
                    ),
                    color = scheme.onSurfaceVariant.copy(alpha = secondaryAlpha),
                    maxLines = 1,
                )
            }
        }
        Spacer(Modifier.height(1.dp))

        // sigil strip: always reserved, ink-only, <=30dp wide
        Row(
            Modifier.heightIn(min = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(2.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (showEvents) {
                FastSigil(cell.fastKind, markDim)
                OccasionSigil(cell.occasion, markDim)
            }
        }
        Spacer(Modifier.height(1.dp))
    }
}

/** The fast's one type, four cuts: fill and inner rule carry the rank. */
@Composable
internal fun FastSigil(kind: IslamicDays.FastDay?, dim: Float) {
    if (kind == null) return
    val teal = MaterialTheme.colorScheme.secondary.copy(alpha = dim)
    when (kind) {
        // R1 — nafl: raw cut stone, hollow, square corners
        IslamicDays.FastDay.MON_THU -> Box(
            Modifier.size(10.dp, 5.dp).border(1.5.dp, teal, RoundedCornerShape(0.dp)),
        )
        // R2 — sunnah: dressed once, a trace of ink inside
        IslamicDays.FastDay.WHITE,
        IslamicDays.FastDay.ASHURA,
        IslamicDays.FastDay.SIX_SHAWWAL -> Box(
            Modifier.size(12.dp, 5.dp)
                .clip(RoundedCornerShape(1.dp))
                .background(teal.copy(alpha = 0.08f))
                .border(1.5.dp, teal, RoundedCornerShape(1.dp)),
        )
        // R3 — Arafah: double-ruled, the inner rule IS the mark
        IslamicDays.FastDay.ARAFAH -> Box(
            Modifier.size(14.dp, 5.dp)
                .border(2.dp, teal, RoundedCornerShape(1.dp)),
            contentAlignment = Alignment.Center,
        ) {
            Box(Modifier.size(10.dp, 1.5.dp).background(teal))
        }
        // R4 — Ramadan: filled, one contrasting inlay at the leading end
        IslamicDays.FastDay.RAMADAN -> Box(
            Modifier.size(17.dp, 5.dp)
                .clip(RoundedCornerShape(2.dp))
                .background(teal),
            contentAlignment = Alignment.CenterStart,
        ) {
            Box(
                Modifier.size(3.dp, 1.5.dp)
                    .background(MaterialTheme.colorScheme.onSecondary.copy(alpha = dim)),
            )
        }
        else -> Unit // Eid and tashreeq veto the fast mark
    }
}

/** One mark per occasion, all 8-9dp tall so the strip never spills. */
@Composable
internal fun OccasionSigil(occ: app.miqat.core.DayOccasion, dim: Float) {
    val ink = MaterialTheme.colorScheme.onTertiaryContainer.copy(alpha = dim)
    when (occ) {
        app.miqat.core.DayOccasion.ARAFAH -> Box(
            Modifier.size(8.dp)
                .graphicsLayer { rotationZ = 45f }
                .clip(RoundedCornerShape(1.dp))
                .background(ink),
        )
        app.miqat.core.DayOccasion.EID -> Box(
            Modifier.size(7.dp, 10.dp)
                .clip(RoundedCornerShape(3.dp, 3.dp, 0.dp, 0.dp))
                .background(ink),
        )
        app.miqat.core.DayOccasion.HAJJ_RITE -> Box(
            Modifier.size(7.dp, 10.dp)
                .clip(RoundedCornerShape(3.dp, 3.dp, 0.dp, 0.dp))
                .border(1.5.dp, ink, RoundedCornerShape(3.dp, 3.dp, 0.dp, 0.dp)),
        )
        app.miqat.core.DayOccasion.EVE_RAMADAN -> Box(
            // a ring, not a bar: it used to be indistinguishable from a fast
            Modifier.size(7.dp).border(1.5.dp, ink, RoundedCornerShape(50)),
        )
        else -> Unit
    }
}
