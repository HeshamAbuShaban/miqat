<div dir="rtl">

# الميقات / Miqat

<p align="center"><b>مواقيت الصلاة والصيام — تقويم إسلامي ومؤقّت لكل شيء له ميقات</b></p>

<p align="center">
  <img alt="status" src="https://img.shields.io/badge/%D8%A7%D9%84%D9%85%D8%B1%D8%AD%D9%84%D8%A9-%D8%A7%D9%84%D9%85%D8%AD%D8%B1%D9%83%20S1%20%E2%9C%93-2ea043">
  <img alt="platform" src="https://img.shields.io/badge/Android-minSdk%2024-3ddc84">
  <img alt="offline" src="https://img.shields.io/badge/offline--first-100%25-blue">
  <img alt="privacy" src="https://img.shields.io/badge/telemetry-zero-success">
</p>

</div>

**الميقات / Miqat** — prayer, fasting, the special days (أيام البيض، عرفة، عاشوراء…),
Hajj season markers, night thirds — a sort of **Islamic calendar & timer for lots
of things**: everything in a Muslim's day and year that has an appointed time
(*miqāt*). Offline-first: no ads, no accounts, no telemetry — the network is
never needed for its core job.

<div dir="rtl">

> «الصلاة كانت على المؤمنين كتاباً موقوتاً» — والاسم متعمّد الاتساع: كل شيء موقوت
> في يوم المسلم وسنته، ليس الصلاة وحدها.

</div>

## Why this one (the differentiators)

| | |
|---|---|
| **Ministry-grade accuracy** | the time engine is a faithful, fully-decoded rebuild of a proven production prayer app's engine, then verified against its own official-timetable corpus — **87.8% @ ±1 min across 21 calculation methods** (100% on some), with the donor's seasonal-correction layer decoded and re-implemented ([engine-parity.md](docs/engine-parity.md)) |
| **Own time-zone database** | historical tz table shipped in-app — correct times on old devices, no ICU surprises |
| **Beyond prayer times** | Islamic-day engine: Eid, Arafah, Ashura, white days, Ramadan boundaries, night thirds (أثلاث الليل), voluntary-fasting reminders — all computed offline |
| **Times without opening the app** | «مواقيت اليوم»: one quiet notification with the five prayers, the next one marked, its iqama if set, and one sourced benefit. One tap on the Quick Settings tile «مواقيت الصلاة» or a long-press shortcut posts it; the adhan and iqama notifications carry the same care — iqama clock, next prayer, one fitting benefit with its source |
| **Quiet in prayer** | «سكينة الصلاة»: the phone silences itself (system Do Not Disturb) from the adhan for a chosen time, then restores the previous mode; optional night quiet from Isha to Fajr for sleep. The alarm clock and the app's own adhan stay audible ([prayer-quiet.md](docs/prayer-quiet.md)) |
| **Modern, kind UI** | Jetpack Compose, RTL-first (Arabic typography first-class). One neumorphic material (v4): charcoal or cream paper, no card fills, depth from a soft rim only, and the light source rotates with the sun's phase. Full accessibility — where the donor app stopped short |
| **Widgets that tell the truth** | a full 4×2 widget and a compact 2×1 widget, both following the app theme, drawing the real prayer arc at the real times; minute-only by design (RemoteViews cannot keep seconds true) |
| **Battery-kind scheduling** | exact alarms + re-arm receivers, no always-on foreground service, opt-in countdown notification |

## Status & roadmap

| stage | scope | status |
|---|---|---|
| **S0** | donor teardown & evidence | ✅ done |
| **S1** | prayer engine: decoded, ported, corpus-certified | ✅ done (87.8% @ ±1 min) |
| **S2** | data layer: cities DB (218k), own tz table, corrections | partial (tz table live) |
| **S3** | adhan/alarm machinery | ✅ built (exact alarms, opt-in countdown) |
| **S4** | qibla compass | ✅ built (sensor + drawn rose) |
| **S5** | Compose UI — Day-Arc design | ✅ built, RTL-first, dark + cream paper |
| **S6-S9** | athkar, exports, calendar expansion, quality/release | partly shipped |
| **S10-S11** | standing council + six-phase audit | ✅ done |
| **S12-S13** | light-mode craft, themed widgets, Acts redesign, floating pill | ✅ done |
| **S14** | deeper audit: broken More card, lying legend, 48dp floor | ✅ done |
| **S15** | neumorphic v4 rebrand, session 1: Home + shared chrome | ✅ done |
| **S16** | v4 rework after founder review: rim engine, Home, Times, Calendar, Qibla, Settings, Acts, More, Verify | 🚧 in progress (see ROADMAP) |

## Current state (v4, neumorphism)

- **One material**: a single surface per scheme (charcoal `#2B2C28`, paper
  `#E8E8E2`) with **no card fills**. Depth comes only from a soft rim drawn as
  disjoint annuli with a smoothstep falloff (no `box-shadow` on Android, no
  `Modifier.blur` below API 31): the light direction is a unit vector from the
  current sun phase, physical and never RTL-mirrored. Raised = chrome and
  controls; recessed = content and data.
- **The light rotates with the sun**: five phases from the real prayer times;
  every raised or carved edge reads the same `CompositionLocal`.
- **Calendar**: one month board, Hijri/Gregorian axis, lens filter, real
  per-day marks (fasting ranks, occasions, today), a month ledger with each
  row's true date, and a saved-position story on the roadmap.
- **Notifications**: exact alarms with cancel-and-rebuild on every change, so
  turning something off actually disarms it; the adhan Stop action stops; the
  countdown has one cancellable chain; quiet hours are silent. Everything
  starts off: nothing rings, vibrates or wakes the lock screen until asked.
- **Quiet in prayer**: «سكينة الصلاة» asks the system for Do Not Disturb at
  each chosen prayer's adhan (10–60 minutes, default 25), restores the user's
  previous mode afterwards, and leaves a hand-set mode alone. It needs the
  system's Do Not Disturb access, granted once by the user. «سكون الليل» keeps
  the phone quiet from Isha to Fajr.
- **First run**: one welcome screen explains the offline-computed times, the
  silent defaults, «سكينة الصلاة» and its permission, the rest of the app, and
  the missing internet permission. It shows once and reopens from Settings.
- **Notifications that answer on the spot**: the adhan and iqama
  notifications show the iqama clock, the next prayer and one short benefit
  with its verified source. «مواقيت اليوم» posts all five prayer times as one
  quiet notification — from the Quick Settings tile, the launcher shortcut,
  or the action buttons — and never needs the app open.
- **Release**: every push to `main` tags `v<versionName>` and publishes one
  GitHub release with `Miqat-<version>-debug.apk` and that version's
  CHANGELOG section as its notes.
- **Sources**: every religious text carries a verified citation or is
  withheld. The app points readers to the lessons of الشيخ عبد العزيز بن باز
  والشيخ محمد بن صالح العثيمين, and to الدرر السنية والإسلام سؤال وجواب.
- **Brand**: the founder's reference mark — the الميقات wordmark with diamond
  dots and the crescent dome, traced in its own grid — black ink `#141412` on
  cream `#F5F1E6` on the launcher, and the same mark, flat white, as the
  notification icon. The SVG lives at [docs/design/logo.svg](docs/design/logo.svg);
  `tools/build_logo.py` regenerates the icon, the notification vectors and the SVG.

The full ladder lives in [ROADMAP.md](ROADMAP.md); decisions in
[docs/decisions.md](docs/decisions.md); the reverse-engineering teardown in
[docs/TEARDOWN.md](docs/TEARDOWN.md); the engine parity report in
[docs/engine-parity.md](docs/engine-parity.md); the design brief in
[docs/design-brief.md](docs/design-brief.md); the design system every agent
must read in [DESIGN.md](DESIGN.md); the prayer-time silence study in
[docs/prayer-quiet.md](docs/prayer-quiet.md); what changed in
[CHANGELOG.md](CHANGELOG.md); the store copy in
[docs/store-listing.md](docs/store-listing.md).

## Build

```bash
git clone https://github.com/HeshamAbuShaban/miqat.git
cd miqat
$HOME/gradle-8.10.2/bin/gradle :app:assembleDebug :app:testDebugUnitTest
# JDK 17, Android SDK 35. There is no gradlew wrapper in this repo.
```

### Verification gates

Every UI change must leave these green (158 unit tests at last run):

```bash
python3 -I tools/verify_engine.py        # donor-engine parity, 87.78% @ ±1m
python3 -I tools/verify_tz.py            # timezone convention
python3 -I tools/verify_contrast.py      # WCAG AA, dark AND paper schemes
python3 -I tools/verify_regressions.py   # 11 gates: dead settings, seconds,
                                         # palette, citations, monoliths,
                                         # Hijri offset, light ink, widget theme,
                                         # touch targets, tiny type, stray colour
bash tools/check_docs.sh                # ladder + journal are current
```

`donor/` is gitignored (33MB APK + decompiles), so a fresh clone and CI do not
have the parity corpus. `verify_engine.py` then prints one line,
`SKIPPED: donor corpus not present`, and exits 0; the CI run summary repeats
that line so the skip is visible. With the corpus in place the gate keeps its
strict pass/fail behaviour.

## Principles

1. **Offline-first, zero telemetry** — a proven prayer app did it; we keep it and go further.
2. **The data is the moat** — an algorithm alone does not match ministries; algorithm + seasonal corrections + per-city defaults does.
3. **Everything has a miqat** — one brand, one home, every feature as a contextual card.

---

*License: to be decided before the first public release. The research donor
artifacts referenced in `docs/` are local-only and never distributed.*
