# DESIGN.md — Miqat (الميقات)

> The design system of this app, in tokens. **Every AI agent reads this file
> before touching the UI.** It is derived from `docs/mockups/neumorphism.html`
> (primary), `docs/mockups/dark-aero-sun.html` (sun treatment) and the
> founder's v2 brief. When this file disagrees with a screen's old code, the
> new direction wins. The flat Material You direction (v3) is **retired**,
> not deleted: `git tag design/flat-v1`. It is not a user-facing theme.

## 1. Visual Theme & Atmosphere

- **World**: one charcoal material, carved and raised. A single light source
  moves across it with the sun. **Character**: exact, tactile, unhurried.
  Banned adjectives: clean / modern / premium / sleek.
- **One rich moment per screen**, always a physical object: Home = the sun
  track, Qibla = the compass, Fasting = the liquid channel, Acts = the day
  ribbon, Tasbih = beads, Duha/الأسحار = the window drawing. Times and
  Calendar are the list and the grid themselves — no extra hero.
- **The signature is the LIGHT, not the arc.** Every raised and recessed edge
  reads from the same rotating source (§3d). No two light directions on one
  screen.
- **No emoji, no uppercase, no tracked Arabic** (letter-spacing breaks the
  joins), no fake scores, no decorative gradient. Gradients only render a real
  surface: brass, liquid, glass, the sun.
- Status: `بدء 0.2.1` — v4 shipped on Home + shared chrome in session 1;
  the other four screens keep their old bodies (and their old sky) until their
  own session. This is sequenced, not a mixed identity.

## 2. Colour Palette & Roles

| Token | Dark | Light (paper ramp) | Role |
|---|---|---|---|
| `bg` / `surface` | `#2B2C28` | `#E8E8E2` | ONE material — no card fill |
| `hl` / `hlStrong` | `#FFFAEB`@5.5% / 9% | `#FFFFFF`@90% / 100% | top-left rim |
| `sh` / `shStrong` | `#000`@55% / 72% | `#000`@16% / 26% | bottom-right rim |
| `brass` (`primary`) | `#E8C97A` | `#7A5C14` | **ours**: brand, active destination, sun, countdown |
| `brassDeep` / `brassDark` | `#B8934A` / `#5A4A28` | — | the metal's mid and shadow tones |
| `ember` (`tertiary`) | `#FF8566` | `#A83A1D` | **urgency ONLY**: the next prayer, imminent |
| `teal` (`secondary`) | `#6DD4C8` | `#1C6B60` | **a window**: a span of time, fast liquid, acts |
| `text` | `#DAD8CE` | `#2A2B26` | primary text (9.84 / 11.60) |
| `dim` | `#9C9C90` | `#5C5C54` | secondary text (5.07 / 5.48) |
| `dimSoft` | `#7A7A70` | `#767669` | MARKS and 2dp ticks only, never text |

- The mockup's `--dim` (`#8A8A80`, 4.04) and `--dim-soft` (`#6E6E64`, 2.73)
  **failed AA** on charcoal. The shipped ramp is the visually identical
  corrected pair; `tools/verify_contrast.py` checks every pair in both schemes.
- Accent choice is **warm metals only**: brass / copper / rose-gold. Teal
  cannot be an accent because teal means "a window"; a legacy saved TEAL or
  EMERALD accent falls back to brass on load.
- No red beyond ember; there is no violet anywhere.

## 3. Typography Rules

- **Body**: IBM Plex Sans Arabic (400/500/600). **Display**: Noto Kufi Arabic
  (600/700/800) for countdowns, hero numbers, section names. Both `.ttf`s are
  bundled in `res/font/` — never a fonts.googleapis.com reference at runtime.
- All ten Arabic-Indic digits are present in both bundled families (checked
  against their cmap tables), so Kufi can finally own the countdown; Cairo is
  a legacy alias until its screens are re-materialed.
- Every digit-bearing composable sets `fontFeatureSettings = "tnum"`.
- Every numeric run is wrapped in U+2066 … U+2069 (LTR isolate).
- Arabic-Indic digits are the default; Latin is a setting.
- Hierarchy is size, weight and colour — never tracking or case.

| Token | Size sp | Weight | Family |
|---|---|---|---|
| `hero.number` | 58 | 800 | Kufi |
| `display` | 45 | 700 | Kufi |
| `section` | 22–26 | 700 | Kufi |
| `title` | 16–20 | 500 | Plex |
| `body` | 14–16 | 400 | Plex |
| `label` | 10–12 | 500 | Plex |

## 3d. Light phases (the signature)

The offsets below are the CSS variables from the mockup's rotation strip.
They are physical — RTL does **not** mirror them.

| Phase | Window | `--lx` | `--ly` | Shadow falls |
|---|---|---:|---:|---|
| FAJR | Fajr → Shuruq | −4 | 4 | left |
| DHUHR | Shuruq → Asr | 0 | 5 | straight down |
| ASR | Asr → Maghrib | 3 | 4 | bottom-right |
| MAGHRIB | Maghrib → Isha | 4 | 3 | bottom-right, strong |
| ISHA | Isha → Fajr | 0 | 4 | straight down, neutral |

- `core/LightPhase.kt` — `LightPhaseRules.of(now, fajr, sunrise, asr,
  maghrib, isha)`, pure and unit-tested, including the midnight wrap, exact
  boundaries, a DST-shifted table and a missing polar bound (→ ISHA).
- `ui/Neumorph.kt` — one `CompositionLocal<LightPhase>` at the app root;
  `Modifier.neuSurface()` reads it for every raised/recessed rim. Transition
  is INSTANT: a rotating shadow direction animated would look broken.
- A carved well shades the OPPOSITE inner wall from a raised lip (CSS
  `inset +lx +ly` leaves the top-left strip uncovered). Do not use one brush
  for both.
- Compose has no `box-shadow`, and `Modifier.blur` is API 31+ (minSdk 24), so
  the soft rim is a STACK of thin rounded-rect strokes with quadratic falloff
  (12 layers over `NeuDepth` spread) under one directional brush, painted with
  `drawWithCache`. No Material elevation, no hard-coded offsets in screens.

## 4. Component Stylings

- **Raised**: a faint-stack rim outside the shape + the surface fill on top.
  **Recessed**: fill first, then the stack rim clipped inside the shape.
- Press: 2dp depress + `scale 0.97`, spring `dampingRatio 0.55 / stiffness
  420`, haptic immediately (`TextHandleMove` selection, `LongPress` commit,
  guarded `SEGMENT_TICK` toggle). Reduced material removes all of it.
- **Sun track**: 56dp carved trough, 44dp disc with radial metal gradient, a
  specular highlight and a glow that bleeds past the bounds; moon from Isha
  to Fajr on the night's own span.
- **Chip**: 10sp caption, radius 10; «تقديري بحسب الاصطلاح» and source lines
  stay text, never icons, never hidden.
- Radius ladder: 10 (chip) → 12 (control) → 14 (row) → 18 (card) → 22 (panel)
  → 28 (hero). Touch targets ≥48dp even when the mark is smaller.

## 5. Layout Principles

- 4dp scale: 4 / 8 / 12 / 16 / 24 / 32. Page edge 16, content capped 600dp.
- One column. At least 40% of a screen stays empty at default density.
- The nav is ONE raised slab; the active destination is carved into it. Five
  destinations only: الرئيسية · المواقيت · الصيام · التقويم · الطاعات.
- Every screen has one hero and does not borrow another screen's.
- Portrait first; landscape compresses the hero without reordering chrome.

## 6. Depth & Elevation

Depth is **neumorphic**, not luminance steps and not Material elevation:
a single surface with a dark rim on the down-light edge and a faint highlight
on the up-light edge. There is no card fill and no coloured stroke; a card is
legible only because it is carved or raised. One scrim only (`bg` at 40%)
behind sheets. No `Modifier.shadow(elevation = …)`, no `Card`, no blur filter.

## 7. Do's and Don'ts

- **Do** put the citation chip on every religious line; **don't** render a
  narration without its source slot or make a personal claim («صائم», «أتممت»)
  the app cannot know. State the WINDOW: «مضى ٨١٪ من النافذة».
- **Do** keep the hero the only loud element; **don't** repeat the six prayer
  times twice on one screen — the sun-track labels ARE the schedule.
- **Do** use one icon family: 20dp, 2dp stroke, round caps, no fill/duotone.
- **Do** force RTL; **don't** flip a physical light source with the locale,
  and don't use `Modifier.offset` for track geometry (it mirrors in RTL) —
  use `absoluteOffset` with a left anchor.
- **Don't** animate a shadow's direction, add ambient motion, or bring back
  the violet, the blue dashboard cast or the flat Material You identity.

## 8. Responsive Behaviour & Accessibility

- Tap targets ≥48dp; nav items ≥56dp; 8dp minimum gaps. Font scale 2.0 must
  not clip — countdowns scale down, never wrap.
- Reduced material: no rotating light, no soft rim (one hard line), no
  spring, no blur. It is an accessibility setting, not a theme toggle.
- The sun on the track is decorative; the labels and the Times screen carry
  the semantic data. Every tappable surface has a label.
- WCAG AA for every text pair, in both schemes, verified by
  `tools/verify_contrast.py`.

## 9. Agent Prompt Guide

**Quick colours**: charcoal `#2B2C28` / paper `#E8E8E2` · brass `#E8C97A` /
`#7A5C14` · ember `#FF8566` / `#A83A1D` · teal `#6DD4C8` / `#1C6B60` ·
text `#DAD8CE` / `#2A2B26` · dim `#9C9C90` / `#5C5C54`.

1. "Carve a 28dp well in the charcoal surface: one fill, one dark rim at
   `--lx/--ly`, one faint opposite highlight; no border, no card colour."
2. "Draw the sun track: a 56dp trough, six ticks at `SunTrack.tickPositions`,
   a 44dp radial-gradient disc at `positionFromRight`, moon at night, labels
   in two staggered rows at the ticks' own x."
3. "Prefix every computed window with «تقديري بحسب الاصطلاح» and every
   narration with its source. Write about the window, never about a person."
