package app.miqat.ui

/**
 * THE ACCENT — the identity the user chooses.
 *
 * The v4 palette gives every colour a meaning: brass is "ours", ember is
 * urgency, teal is a WINDOW OF TIME. A teal or emerald "accent" would steal
 * teal's meaning, so the choice is now warm metals only. A saved legacy accent
 * (TEAL/EMERALD) falls back to brass on load; no migration prompt, no loss of
 * data, no second identity.
 */
enum class Accent(
    val labelAr: String,
    val dark: Long,
    val darkOn: Long,
    val darkContainer: Long,
    val darkOnContainer: Long,
    val light: Long,
    val lightOn: Long,
    val lightContainer: Long,
    val lightOnContainer: Long,
) {
    GOLD(
        "الذهبي", 0xFFE8C97A, 0xFF2B2C28, 0xFF5A4A28, 0xFFE8C97A,
        0xFF7A5C14, 0xFFFFFFFF, 0xFFF1E4C4, 0xFF4A3708,
    ),
    COPPER(
        "النحاسي", 0xFFE0A47A, 0xFF2B2C28, 0xFF5A3A22, 0xFFE0A47A,
        0xFF8A4A1E, 0xFFFFFFFF, 0xFFF2DED0, 0xFF5A2E12,
    ),
    ROSE_GOLD(
        "الوردي", 0xFFE8B0A0, 0xFF2B2C28, 0xFF5A3A32, 0xFFE8B0A0,
        0xFF8A4A42, 0xFFFFFFFF, 0xFFF2DEDA, 0xFF5A2A24,
    ),
    ;

    companion object {
        fun of(name: String?): Accent =
            entries.firstOrNull { it.name == name } ?: GOLD
    }
}
