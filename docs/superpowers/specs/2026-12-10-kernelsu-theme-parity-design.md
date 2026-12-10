# KernelSU theme & motion parity

**Date:** 2026-12-10
**Status:** Implemented
**Scope:** `core:designsystem`, `:app` settings, app theme wiring

## Goal

Match the Material-only half of KernelSU's manager UI: its motion, predictive
back behaviour, theme modes, and its color pipeline (`TonalSpot` palette style
with color spec `SPEC_2025`). The MIUIX theme path is intentionally excluded.

## Color pipeline

KernelSU derives every scheme from one seed through
`com.materialkolor:material-color-utilities`:

1. seed = fixed key color, else Android wallpaper primary, else fallback;
2. one `Scheme*` constructor for the chosen palette style at contrast 0;
3. the effective color spec for that style;
4. AMOLED surface override.

Bitstream now does the same in `MaterialColorScheme.kt`:

- `ThemeMode` = `SYSTEM`, `LIGHT`, `DARK`, `AMOLED` (KernelSU's non-Monet modes).
- `PaletteStyle` = KernelSU's full list, defaulting to `TonalSpot`.
- `ColorSpecVersion` = `SPEC_2021`, `SPEC_2025` (default), `SPEC_2026`.
- `effectiveFor(style)` mirrors KernelSU exactly: CMF forces `SPEC_2026`,
  `SPEC_2026` outside CMF falls back to `SPEC_2021`, and `SPEC_2025` only
  applies to the styles that define it.
- `materialColorScheme(...)` is the pure, unit-tested mapping into Compose's
  `ColorScheme`; `rememberMaterialColorScheme` is the composable wrapper.
- `ColorScheme.animateAsState()` springs every role, so switching albums
  retargets mid-flight instead of snapping through a fixed tween.

The seed precedence in `BitstreamTheme` is: fixed key color → playing artwork
(album art colors on) → wallpaper primary (API 31+) → brand teal.

Album art used to contribute only an OKLCH hue. Because material-color-utilities
needs a real color, `dominantArtworkColor` now returns the chroma-weighted
average of the dominant hue bin, and tracks without artwork seed from their
generated cover's primary (`seedColorForTrack`).

### AMOLED

KernelSU blackens every container role as well, because its cards paint with
`surfaceBright`. Bitstream's cards paint with `surfaceContainerHigh`, so that
role keeps its dark tone: background and `surface` are pure black while sections
stay visible. This is the one deliberate deviation; the test
`amoled keeps elevated containers legible on black` pins it.

## Theme modes and settings

`SettingsStore` persists `theme`, `dynamic_color` (existing key), `palette_style`,
`color_spec`, and `key_color` (`0` = auto). The appearance page copies
KernelSU's palette screen structure: a connected icon-only theme toggle group,
dropdown rows for palette style and color spec (with SPEC 2026 filtered to CMF),
and a key-color strip whose swatches are painted with the scheme that color
would produce.

## Motion and predictive back

- `MaterialExpressiveTheme(motionScheme = MotionScheme.expressive())`.
- Segmented islands animate corner radii and gaps with KernelSU's spring
  (stiffness 800, damping 0.9).
- `ExpressiveSwitch` carries a check/close glyph in the thumb.
- Key-color swatches scale 1.1x and cross-fade their check/dot.
- Predictive back stays on Navigation Compose's built-in support:
  `android:enableOnBackInvokedCallback="true"` plus the
  `predictivePopEnter/ExitTransition` pair in `BitstreamApp` that follows the
  gesture and exits toward the grabbed edge.
- System bar icon polarity follows the *app* theme (`ThemeMode`), not the system
  setting, so a light override in a dark system stays readable.

## Tests

- `ThemeTest` — mode resolution, spec effectiveness matrix, scheme generation,
  AMOLED roles, palette preview parity.
- `ArtworkPaletteTest` — dominant color extraction.
- `SettingsViewModelTest` — appearance defaults and persistence.
- `SettingsSnapshotTest` — renders the appearance page in light and AMOLED.