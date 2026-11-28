#!/usr/bin/env python3
"""The palette's contrast audit — does the app really pass WCAG AA?

`DESIGN.md` claims: «Contrast pairs are checked for WCAG AA on both
schemes». This script is that check, run on the tokens the app actually
renders. A pair that fails here is a pair a user in the sun cannot read.

    python3 -I tools/verify_contrast.py
"""

from __future__ import annotations

import re
import sys

# --- the tokens (ui/Theme.kt) --------------------------------------------
DARK = {
    # v4 — docs/mockups/neumorphism.html, §2 of the founder's brief
    "bg": "#2B2C28",
    "surface": "#2B2C28",       # neumorphism has NO card fill
    "surfaceHigh": "#32332E",
    "outline": "#5A5A50",
    "outlineVariant": "#46463E",
    "primary": "#E8C97A",       # brass = ours
    "onPrimary": "#2B2C28",
    "primaryContainer": "#5A4A28",
    "onPrimaryContainer": "#E8C97A",
    "secondary": "#6DD4C8",     # teal = a window
    "onSecondary": "#2B2C28",
    "tertiary": "#FF8566",      # ember = urgency
    "onTertiary": "#2B2C28",
    "tertiaryContainer": "#2B2C28",
    "onTertiaryContainer": "#E8C97A",
    "text": "#DAD8CE",
    "dim": "#9C9C90",           # the mockup's --dim #8A8A80 failed at 4.04
    "dimSoft": "#7A7A70",       # marks only, never body text
    "error": "#FF8566",
    "onError": "#2B2C28",
    # the widget's fixed dark moments — unchanged until its own session
    "onDark": "#DAD8CE",
    "onDarkDim": "#9C9C90",
    "onDarkWarm": "#E8C97A",
    "onDarkFaint": "#7A7A70",
    "skyMid": "#1A1E32",
    "skyHorizon": "#4A2F28",
    "ground": "#0B0908",
    "paperSurface": "#E8E8E2",
    "paperInk": "#2A2B26",
    "paperDim": "#5C5C54",
    "paperDimSoft": "#767669",
    "paperGold": "#6F5610",
    "paperFaint": "#645C4F",
    "paperTeal": "#1C6B60",
    "paperEmber": "#A83A1D",
    "paperGround": "#E8E8E2",
    "paperDayTop": "#F9F6EF",
    "paperDayHorizon": "#E7DDCB",
    "paperNightHorizon": "#D3D8E8",
    "paperSunsetHorizon": "#EBB18F",
}
LIGHT = {
    "bg": "#E8E8E2",
    "surface": "#E8E8E2",
    "surfaceHigh": "#F2F2ED",
    "outline": "#B8B8AE",
    "outlineVariant": "#CFCFC8",
    "primary": "#7A5C14",
    "onPrimary": "#FFFFFF",
    "primaryContainer": "#F1E4C4",
    "onPrimaryContainer": "#4A3708",
    "secondary": "#1C6B60",
    "onSecondary": "#FFFFFF",
    "tertiary": "#A83A1D",
    "onTertiary": "#FFFFFF",
    "tertiaryContainer": "#F4DCD0",
    "onTertiaryContainer": "#7A2A14",
    "text": "#2A2B26",
    "dim": "#5C5C54",
    "dimSoft": "#767669",
    "error": "#A83A1D",
    "onError": "#FFFFFF",
    "onDark": "#DAD8CE",
    "onDarkDim": "#9C9C90",
    "onDarkWarm": "#E8C97A",
    "onDarkFaint": "#7A7A70",
    "skyMid": "#1A1E32",
    "skyHorizon": "#4A2F28",
    "ground": "#0B0908",
    "paperSurface": "#E8E8E2",
    "paperInk": "#2A2B26",
    "paperDim": "#5C5C54",
    "paperDimSoft": "#767669",
    "paperGold": "#6F5610",
    "paperFaint": "#645C4F",
    "paperTeal": "#1C6B60",
    "paperEmber": "#A83A1D",
    "paperGround": "#E8E8E2",
    "paperDayTop": "#F9F6EF",
    "paperDayHorizon": "#E7DDCB",
    "paperNightHorizon": "#D3D8E8",
    "paperSunsetHorizon": "#EBB18F",
}

# (foreground, background, minimum, what it is)
PAIRS = [
    ("text", "surface", 4.5, "the body text on a card"),
    ("text", "bg", 4.5, "the body text on the page"),
    ("text", "surfaceHigh", 4.5, "the body text on a raised chip"),
    ("dim", "surface", 4.5, "the labelSmall / the meta on a card"),
    ("dim", "bg", 4.5, "the dim line on the page"),
    ("dim", "surfaceHigh", 4.5, "the dim text on a chip"),
    ("primary", "surface", 4.5, "the gold prayer name on a card"),
    ("primary", "bg", 4.5, "the gold on the page"),
    ("primary", "primaryContainer", 4.5, "the gold on the lapis container (the today cell)"),
    ("onPrimaryContainer", "primaryContainer", 4.5, "the today cell's number"),
    ("onPrimary", "primary", 4.5, "the label on a gold chip"),
    ("secondary", "surface", 4.5, "the teal (the worship windows) on a card"),
    ("secondary", "surfaceHigh", 3.0, "the teal on a chip"),
    ("tertiary", "surface", 4.5, "the amber (the live moment) on a card"),
    ("tertiary", "tertiaryContainer", 4.5, "the amber on its container"),
    ("onTertiaryContainer", "tertiaryContainer", 4.5, "the text on the amber container"),
    ("onSecondary", "secondary", 4.5, "the label on a teal chip"),
    ("onTertiary", "tertiary", 4.5, "the label on an amber chip"),
    ("dimSoft", "bg", 3.0, "a non-text tick or marker on the page"),
    ("paperDimSoft", "paperGround", 3.0, "a non-text mark on paper"),
    ("outline", "surface", 1.25, "the card edge (a hairline, not a stroke)"),
    ("outline", "bg", 1.15, "the divider on the page"),
    ("outlineVariant", "surface", 1.10, "the faint hairline (a non-text UI part)"),
    ("error", "surface", 4.5, "the error colour on a card"),
    # The sky, the fast bar and the day-rail are FIXED dark surfaces. Their
    # ink must stay light in the paper scheme too — this is the light-mode
    # disaster that put scheme.onSurface (dark) on a dark sky.
    ("onDark", "skyMid", 4.5, "the countdown on the sky"),
    ("onDarkDim", "skyMid", 4.5, "the captions on the sky"),
    ("onDarkWarm", "skyMid", 4.5, "the cream iqama line on the sky"),
    ("onDark", "skyHorizon", 4.5, "text on the sunset horizon"),
    ("onDark", "ground", 4.5, "the prayer rail on the ground"),
    ("onDarkFaint", "ground", 3.0, "a passed prayer on the ground"),
    # The paper sky is NOT a dark postcard: its ink must still pass on every
    # phase's horizon and on the ground where the widget's type sits.
    ("paperInk", "paperDayHorizon", 4.5, "ink on the paper day horizon"),
    ("paperDim", "paperDayHorizon", 4.5, "dim ink on the paper day horizon"),
    ("paperFaint", "paperDayHorizon", 4.5, "a passed prayer on paper"),
    ("paperGold", "paperDayHorizon", 4.5, "the gold rail on paper"),
    ("paperGold", "paperNightHorizon", 4.5, "the gold mark on moonlit paper"),
    ("paperGold", "paperSunsetHorizon", 3.0, "the large countdown on sunset paper"),
    ("paperInk", "paperGround", 4.5, "ink on the paper ground"),
    ("paperFaint", "paperGround", 4.5, "the faint meta on the paper ground"),
    ("paperGold", "paperSurface", 4.5, "the paper widget's gold on its card"),
    ("paperTeal", "paperSurface", 4.5, "the paper widget's teal on its card"),
    ("paperEmber", "paperSurface", 4.5, "the paper widget's urgency on its card"),
]


def srgb(channel: int) -> float:
    c = channel / 255.0
    return c / 12.92 if c <= 0.03928 else ((c + 0.055) / 1.055) ** 2.4


def luminance(hex_color: str) -> float:
    h = hex_color.lstrip("#")
    r, g, b = (int(h[i:i + 2], 16) for i in (0, 2, 4))
    return 0.2126 * srgb(r) + 0.7152 * srgb(g) + 0.0722 * srgb(b)


def ratio(fg: str, bg: str) -> float:
    a, b = luminance(fg), luminance(bg)
    hi, lo = max(a, b), min(a, b)
    return (hi + 0.05) / (lo + 0.05)


def audit(name: str, tokens: dict) -> list[tuple]:
    fails = []
    print(f"\n=== {name}")
    for fg, bg, minimum, what in PAIRS:
        if fg not in tokens or bg not in tokens:
            continue
        r = ratio(tokens[fg], tokens[bg])
        ok = r >= minimum
        flag = "ok  " if ok else "FAIL"
        print(f"  {flag} {r:5.2f} (min {minimum}) {fg:>18} on {bg:<18} {what}")
        if not ok:
            fails.append((fg, bg, r, minimum, what))
    return fails


def main() -> int:
    dark_fails = audit("DARK", DARK)
    light_fails = audit("LIGHT", LIGHT)
    total = len(dark_fails) + len(light_fails)
    print(f"\n{total} failing pairs")
    if total:
        print("the claim in DESIGN.md ('checked for WCAG AA on both schemes') is not true yet")
        return 1
    print("every pair passes")
    return 0


if __name__ == "__main__":
    sys.exit(main())
