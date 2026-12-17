# Maisagip Android — "Golden Harvest" design system

Status: proposal for review. Nothing is implemented yet.

This document defines the visual language for the Maisagip Android app. The screen-by-screen wireframes are in [DESIGN-SCREENS.md](DESIGN-SCREENS.md).

## 1. Principles

1. **Corn first, chrome second.** Every screen carries at least one corn cue: the ear mark, the kernel grid, or kernel-shaped geometry. Nothing else is decorative.
2. **Minimal and warm.** Use few elements with generous space. Use one gold accent per view. Cream and husk tones replace white and grey.
3. **Readable in the field.** Body text is 17sp, primary targets are at least 56dp, and the main action sits in the bottom 40% of the screen. All text meets WCAG AA in both themes.
4. **Grades are never just a colour.** Every grade appears as icon, label and colour together.
5. **Motion explains.** Animation shows progress, arrival or success, and it switches off when the system asks it to.

## 2. Colour tokens

Tokens live in `ui/theme/Color.kt`. The Material `ColorScheme` is mapped from them, and the corn-specific tokens are exposed through `MaisTheme.colors` (a `CompositionLocal`).

### 2.1 Brand palette

| Token | Light "Golden Harvest" | Dark "Night Field" | Use |
|---|---|---|---|
| `background` | `#FBF6E9` silk cream | `#0E1510` night soil | App background |
| `surface` | `#FFFDF7` | `#16211A` | Cards and sheets |
| `surfaceHigh` | `#F3ECD8` husk wash | `#1E2B22` | Nav bar, inputs, chip tracks |
| `hero` | `#1F3A24` deep husk | `#132017` | Hero cards, welcome background, camera chrome |
| `onHero` | `#FBF6E9` | `#F3EEDC` | Text on hero |
| `ink` (`onBackground`, `onSurface`) | `#1E2A14` | `#F3EEDC` | Primary text |
| `inkMuted` (`onSurfaceVariant`) | `#4D5743` | `#B8BFA8` | Secondary text |
| `outline` | `#D9CFB2` | `#34443A` | 1dp borders and dividers |
| `kernel` (`primary`) | `#F2B705` kernel gold | `#F5C542` | Primary buttons, nav pill, accents |
| `onKernel` (`onPrimary`) | `#1E2A14` | `#1A1405` | Text on gold |
| `kernelSoft` (`primaryContainer`) | `#FCE9A8` | `#3A3010` | Selected chip, highlight |
| `husk` (`secondary`) | `#2F6B3A` | `#8FCB8F` | Secondary buttons, links, checkmarks |
| `onHusk` | `#FFFFFF` | `#0E1510` | Text on husk |
| `huskLeaf` | `#5FA35A` | `#5FA35A` | Illustration leaves only |
| `soil` (`tertiary`) | `#7A4E2D` | `#D9A77C` | Dates, metadata accents, history timeline |
| `silk` | `#E9D9A6` | `#6B5A2E` | Illustration silk, kernel texture |
| `error` | `#B42318` | `#FF8A80` | Errors only, never grades |

Measured contrast for the main pairs: ink on cream 13.9, inkMuted on cream 7.1, ink on gold 8.3, cream on hero 11.5, gold on hero 6.8, husk on cream 5.9, soil on cream 6.6. In dark: ink on background 16.0, inkMuted on surface 8.7, gold on background 11.4, husk on surface 8.8, soil on surface 7.7.

Gold on cream is only 1.7:1, so gold is never text on a light surface and never the only edge of a component on cream. Gold appears as a fill with ink on top, or on `hero`.

### 2.2 Grade tokens

`gradeColor()` in `BatchResultScreen.kt` keeps its exact values and signature, because the photo overlay and `BatchPhotoGeometryTest` depend on that screen. Its values become the `fill` of each grade family, and the theme adds paired `ink` and `container` tones so that grade colour can be used safely in text and chips.

| Grade | Icon | `fill` (= `gradeColor`) | Light `container` / `ink` | Dark `container` / `ink` |
|---|---|---|---|---|
| Extra | star kernel | `#3EAE48` | `#DDF2DA` / `#1F6B2A` | `#163A20` / `#BFEFC6` |
| Class I | single kernel "I" | `#AFCC32` lime | `#EEF5C8` / `#4D5A00` | `#33390A` / `#E8F5A8` |
| Class II | double kernel "II" | `#FFB300` | `#FFEBC2` / `#8A4B00` | `#40300A` / `#FFE0A3` |
| Reject | crossed kernel | `#E53935` | `#FDDAD6` / `#9E1C12` | `#5A1410` / `#FFD3CE` |
| Review needed | eye with question mark | `#FFB300` | `#FFE6B8` / `#7A3E00` | `#3F2A08` / `#FFD9A0` |
| Unknown | dot | `#8B8B8B` | `surfaceHigh` / `inkMuted` | `surfaceHigh` / `inkMuted` |

All container/ink pairs measure 5.6:1 or higher in light and 9.9:1 or higher in dark.

Usage rules:

- **Compact and regular badges** use `container` background, `ink` label and a solid `fill` icon. They pass AA at every size.
- **Hero badge** (24sp and larger) uses a solid `fill` background with `#1E2A14` text. Ink on fill measures Extra 5.3, Class I 8.2, Class II 8.4 and Reject 3.6. Reject passes only as large text, which is why the solid style is limited to the hero size.
- **Class II and Review share `#FFB300`.** They are told apart by icon and label, and the kernel bar draws Review kernels hollow (2dp stroke, no fill).
- **Charts on `hero` in light theme:** Reject `#E53935` is 2.9:1 against `#1F3A24`, so kernel-bar segments always carry 2dp gaps in `onHero` at 0.9 alpha, and the bar always sits next to text counts.
- **Gold is not a grade colour.** The Extra shimmer uses gold as a moving highlight over the green fill, never as the fill.

## 3. Typography

Two bundled families in `res/font`, both under the SIL Open Font License. The licence texts are committed beside them as `.txt` files.

- **Display: Bricolage Grotesque** (SemiBold 600, Bold 700, ExtraBold 800). It is a contemporary grotesque with soft, slightly organic curves and ink-trap details. It reads as modern rather than rustic, and it carries the large grade names and counts.
- **Body: Atkinson Hyperlegible Next** (Regular 400, Medium 500, Bold 700). It was designed by the Braille Institute for low-vision legibility, and its distinct letterforms (Il1, 0O) hold up under glare. All numerals in lists and tables use `fontFeatureSettings = "tnum"`.

Static TTF files are used, not variable fonts, to keep rendering predictable on API 28. The estimated size is about 450 KB.

| Style | Family / weight | Size / line height | Use |
|---|---|---|---|
| `displayLarge` | Bricolage 800 | 56 / 60, tracking -1% | Hero ear count |
| `displayMedium` | Bricolage 700 | 40 / 44 | Grade hero ("Extra Class") |
| `headlineLarge` | Bricolage 700 | 32 / 38 | Welcome headline |
| `headlineMedium` | Bricolage 700 | 26 / 32 | Screen title |
| `titleLarge` | Bricolage 600 | 22 / 28 | Section and card titles |
| `titleMedium` | Atkinson 700 | 18 / 24 | List item titles |
| `bodyLarge` | Atkinson 400 | 17 / 26 | Default body |
| `bodyMedium` | Atkinson 400 | 15 / 22 | Supporting text |
| `bodySmall` | Atkinson 400 | 13 / 18 | Disclaimers only, never essential info |
| `labelLarge` | Atkinson 700 | 17 / 22 | Buttons |
| `labelMedium` | Atkinson 700 | 14 / 18 | Chips and badges |
| `labelSmall` | Atkinson 700 | 12 / 16, tracking +12%, uppercase | Eyebrows ("MAISAGIP", "YOUR HARVEST") |

Font scaling: every style uses `sp`, nothing uses fixed heights around text, and all rows use `heightIn(min = …)`. When `LocalDensity.current.fontScale >= 1.5`, layouts switch to their large-text variants, which are listed per screen in DESIGN-SCREENS.md.

## 4. Spacing, radius, shape

### 4.1 Spacing (4dp base)

`xxs 4 · xs 8 · sm 12 · md 16 · lg 20 · xl 24 · xxl 32 · xxxl 48`

- Screen gutter: 20dp. Space between cards: 12dp. Space between sections: 32dp.
- Minimum touch target: 48dp. Primary action height: 56dp. Shutter: 76dp.

### 4.2 Radius

`xs 8 · sm 12 · md 20 · lg 28 · xl 36 · full 50%`

### 4.3 Named shapes (`ui/theme/Shapes.kt`)

| Shape | Definition | Used for |
|---|---|---|
| `KernelShape` | Rounded rect, top corners 28dp, bottom corners 20dp | List cards (batch, ear, timeline entry), photo frames |
| `HuskShape` | Top-start 36, top-end 12, bottom-end 36, bottom-start 12 (a leaf silhouette) | One hero card per screen at most |
| `PillShape` | Full radius | Buttons, chips, nav pill, badges |
| `KernelDot` | Rounded rect with aspect 1 : 1.15 and corners at 45% of width | The motif unit |

Material shapes map to `extraSmall 8`, `small 12`, `medium 20`, `large 28` and `extraLarge 36`, so dialogs and menus pick up the same softness.

## 5. Elevation

The look stays flat. Tone does the layering, and shadows are reserved for things that float.

| Level | Light | Dark | Used for |
|---|---|---|---|
| 0 | `background` | `background` | Screen |
| 1 | `surface` + 1dp `outline` | `surface`, no border | Cards |
| 2 | `surfaceHigh`, 3dp shadow at 8% | `surfaceHigh`, no shadow | Bottom nav, sticky action bar |
| 3 | `kernel`, 6dp shadow at 16% | `kernel` with 12% gold glow | Centre Inspect button, shutter |
| Hero | `hero`, no shadow | `hero` + 1dp `outline` | Hero cards |

## 6. Motion

All durations live in `ui/theme/Motion.kt`.

| Token | Duration | Easing | Use |
|---|---|---|---|
| `quick` | 150ms | standard `(0.2, 0, 0, 1)` | Press states, chip toggle, badge remove |
| `standard` | 250ms | standard | Enter and exit, nav pill slide, card expand |
| `emphasized` | 400ms | decelerate `(0.05, 0.7, 0.1, 1)` | Hero illustration, count-up, milestone |
| `settle` | spring, damping 0.55, stiffness 500 (about 300ms) | — | Grade badge arrival, shutter release |
| `stagger` | 40ms per item, first 8 items only | — | Lists arriving |

Choreography:

| Moment | Behaviour |
|---|---|
| Welcome | Kernels pop in row by row, bottom to top: scale 0.4 to 1 with a 30ms step and a 400ms total. Then the husk leaves fade up 8dp. |
| Home | Counts animate from 0 to their value over 400ms with `animateIntAsState`. Kernel-bar kernels fill left to right with a 15ms stagger. |
| Inspection | A scan line sweeps over the ear illustration (1600ms linear loop). Each new ear card slides up 12dp and fades in over 250ms. |
| Batch result | Ear cards stagger in. Each grade badge settles with `settle`, scaling from 0.85 to 1. |
| Ear result | The hero badge settles. Gauges fill over 400ms. An Extra Class badge gets one gold shimmer sweep (900ms, once). |
| Camera | The shutter scales to 0.92 on press, then springs back. Capture triggers `HapticFeedbackType.Confirm` and a 120ms white flash at 30% alpha. |
| Milestone | The banner slides down 250ms. Kernel confetti (12 kernels) rises 24dp and fades over 600ms. |

Loops (the scan line and the kernel loader) are the only animations longer than 400ms, and they run only while work is in progress.

**Reduced motion.** `LocalReducedMotion` is true when `Settings.Global.ANIMATOR_DURATION_SCALE == 0f`. When it is true:

- every tween becomes `snap()`
- counts show their final value immediately
- the scan line becomes a static line at 50% with a pulsing "Inspecting…" label (opacity only)
- the shimmer and confetti are skipped
- the stagger delay is 0

## 7. The kernel-grid motif

The kernel is the one recurring visual element. Everything is drawn in Compose `Canvas`, with no bitmaps.

### 7.1 Geometry

- **Kernel:** `KernelDot`, width `k`, height `1.15k`, corner radius `0.45k`.
- **Grid:** column pitch `1.35k`, row pitch `1.3k`. Odd rows are offset by half a pitch, which gives the packed look of a real cob.
- **Highlight:** an optional inner ellipse at 30% size, offset to the top-left, at 25% white. It is used only on the illustration and the launcher icon, never on texture.

### 7.2 Variants

| Component | Spec |
|---|---|
| `KernelTexture` | Grid of `k = 10dp` in `kernel` at 16% alpha on `hero`, or `silk` at 40% on cream. Masked by a radial gradient so it fades out within about 120dp of its anchor corner. At most one per screen, always anchored to a hero card corner. |
| `KernelDivider` | A single row of `k = 6dp` kernels with 4dp gaps in `outline`. Its 3 centre kernels are `kernel`. Replaces `HorizontalDivider` between major sections, at most one per screen. |
| `KernelBar` | The grade distribution, drawn as **20 kernels in a row** (each about 5% of ears). Kernel counts use largest-remainder rounding, and any grade with at least one ear gets at least one kernel. Order: Extra, Class I, Class II, Reject, Review. Empty slots (no ears yet) are `outline`. Size `k = 12dp` full, `k = 7dp` mini. Review kernels are hollow. Always paired with text counts. |
| `KernelLoader` | 7 kernels in a row that fill gold one by one (80ms step), hold, then reset. It is the indeterminate progress indicator and replaces `CircularProgressIndicator`. |
| `KernelConfetti` | 12 kernels in grade and gold colours for the milestone moment only. |

`KernelBar` semantics: one merged node with a `contentDescription` such as "Grade distribution: Extra 22, Class I 14, Class II 8, Reject 4, Review 0".

### 7.3 Corn-ear illustration (`CornEarIllustration`)

Vector paths drawn in a 120×160 viewbox and scaled to fit.

- **Cob:** a gold ellipse-capsule clipped to a tapered top. Kernels are drawn as the kernel grid clipped to the cob, in `kernel`, with `kernel` darkened 12% at the edges for roundness.
- **Husk:** three leaves in `huskLeaf` and `husk`. Two wrap from the base, one is a centre leaf. They are drawn as cubic Béziers.
- **Silk:** three thin strokes in `silk` at the tip (optional).
- **Parameters:** `kernelProgress: Float` (0 to 1, how many kernels are visible, used by the welcome pop-in), `scan: Float?` (scan-line position, used by inspection) and `variant` (`Full`, `Mark` for small sizes with fewer kernels and no silk, `Unknown` for a dashed outline with a "?", used by the no-corn state).
- **Accessibility:** a `contentDescription` is required. Purely decorative uses pass `null` explicitly and say so in the screen spec.

The launcher icon (`res/drawable/ic_launcher.xml`) is the `Mark` variant as a static vector: a gold cob with 4 visible kernel rows and two husk leaves on a `hero` disc. Adaptive icon layers (`mipmap-anydpi-v26`) wrap the same paths with a 66dp safe zone and a monochrome layer for themed icons.

## 8. Component inventory

Shared components live in `ui/components/`, and icons live in `ui/icons/MaisIcons.kt` as `ImageVector`s built in code. The new code does not use `material-icons`.

| Component | Purpose | Key parameters |
|---|---|---|
| `MaisagipTheme` | Wraps `MaterialTheme` and provides `MaisColors`, `LocalReducedMotion` and the typography | `darkTheme` |
| `CornEarIllustration` | The ear illustration in all its uses | `variant`, `kernelProgress`, `scan`, `contentDescription` |
| `KernelTexture`, `KernelDivider`, `KernelBar`, `KernelLoader` | The motif (§7) | `counts`, `size` |
| `GradeBadge` | Grade as icon + label + colour | `grade`, `review`, `size = Hero / Regular / Compact`, `shimmer` |
| `GradeIcon` | One icon per grade (§2.2) | `grade`, `review` |
| `StatTile` | Count and label, with count-up and optional grade icon | `value`, `label`, `grade?` |
| `BrandTopBar` | Replaces `TopAppBar` | `Tab(greeting, title)`, `Detail(title, onBack?)`, `Overlay(onBack)` |
| `BrandNavBar` | Three tabs with a sliding gold pill, plus a centre Inspect button | `selected`, `onSelect`, `onInspect` |
| `MaisButton` | `Primary` (gold, 56dp, pill), `Secondary` (husk outline), `Quiet` (text, 48dp) | `icon?`, `loading` |
| `SegmentedChips` | Two or three option toggle, 56dp tall | `options`, `selected` |
| `PhotoThumb` | Rounded photo with a 28dp (×) badge in a 48dp hit area | `file`, `onRemove` |
| `BatchCard`, `EarCard`, `TimelineEntry` | Rich list rows on `KernelShape` | — |
| `RadialGauge`, `LinearGauge` | Metrics, with the value always printed as text | `value`, `goodWhen = High / Low` |
| `DefectChip` | "Tip unfilled · 1 · 0.4%" | — |
| `ChecklistRow` | A recommendation with a husk check-circle | — |
| `EmptyState` | Illustration + title + body + optional action | — |
| `MilestoneBanner` | Shown after a batch finishes | `earsInBatch`, `harvestTotal`, `milestone?` |
| `ViewfinderBrackets`, `ShutterButton` | Camera | — |

`MaisIcons`: Harvest (ear), History (clock with kernel hand), Settings (sliders), Camera, Gallery, Back, Close, Check, ChevronRight, FlashOn, FlashOff, Info, Alert, plus the five grade icons. Each icon is a 24dp viewbox with a 2dp stroke and rounded caps.

## 9. Accessibility checklist (applies to every screen)

- Touch targets are 48dp or larger, primary actions 56dp, and the shutter 76dp.
- All text meets AA in both themes. Measured pairs are in §2.
- Every grade is shown with icon, label and colour together.
- Every icon and illustration has a `contentDescription`, or is explicitly `null` when its sibling text already says the same thing.
- At 200% font scale nothing is clipped. Rows wrap, grids reflow to fewer columns, and the nav bar keeps labels on one line by dropping to icon-and-label stacked at 13sp minimum.
- Reduced motion is respected (§6).
- `KernelBar`, gauges and stat tiles expose merged semantics with their spoken values.

## 10. Out of scope

- Inference, Room and data, `MainViewModel` logic and navigation routes do not change.
- `photoRect()` and `gradeColor()` are not edited. The photo `Box`, `Image` and `Canvas` block in `BatchPhoto` stays as it is, and only the surroundings are restyled.
- No network-dependent dependencies are added.
