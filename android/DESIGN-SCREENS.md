# Maisagip Android — screen-by-screen spec

Status: proposal for review. It uses the tokens and components in [DESIGN.md](DESIGN.md).

Each screen lists its layout, content, states, motion, its large-text variant (font scale 2.0) and what must stay unchanged. In the wireframes, `▢` is a kernel, `▣` a filled kernel, `◯` a round button, `[ ]` a button and `( )` a chip.

All screens keep their current routes, `MainViewModel` calls and callbacks. The only wiring changes are new **read-only** parameters passed from state that `MainActivity` already collects. Each one is listed under the screen that needs it.

---

## 0. App chrome

### BrandTopBar

```
Tab variant (Harvest)                     Detail variant
┌──────────────────────────────────────┐  ┌──────────────────────────────────────┐
│ Good morning                    ◯⚙  │  │ ◯←  Batch results                    │
│ Your harvest                         │  │                                      │
└──────────────────────────────────────┘  └──────────────────────────────────────┘
```

- **Tab:** eyebrow greeting (`labelSmall`, `inkMuted`) chosen by time of day, a title in `headlineMedium`, and on Harvest a 48dp settings button (see the navigation question at the end). History and Settings show their title only.
- **Detail:** a 48dp round back button (`surfaceHigh` circle, Back icon, contentDescription "Back") and the title in `titleLarge` Bricolage. The back button is hidden while an inspection is in progress, the same as today.
- **Hidden** on `welcome` (as today) and on `camera`, which becomes full-bleed with its own overlay back button.
- Edge-to-edge: the top bar draws under the status bar on `background`, with no tonal change on scroll.
- At font scale 2.0 the greeting is dropped and the title wraps to two lines.

### BrandNavBar

```
┌──────────────────────────────────────┐
│  ⌂ Harvest     ╭─────╮     ◷ History │
│  ▔▔▔▔▔▔▔▔     │ ◉📷 │               │
│  (gold pill)   ╰─────╯               │
│               Inspect                │
└──────────────────────────────────────┘
```

- Height 80dp plus the system inset, on `surfaceHigh` at elevation 2.
- **Tabs:** 48dp or larger targets. The selected tab gets a gold pill (64×32) behind its icon, sliding over 250ms, with a bold label. Unselected tabs use `inkMuted`.
- **Centre Inspect:** a 64dp gold circle raised 16dp above the bar, with a camera icon, an "Inspect" label beneath, and elevation 3. It calls the same `onInspect` lambda the Harvest screen uses (`clearInspectionState()` then `navigate("media")`). This works with no active harvest, because saving an inspection creates one.
- At font scale 2.0 labels stay on one line at a minimum of 13sp, and the bar grows in height rather than truncating.

### Dialogs

`AlertDialog` is restyled through the theme: 28dp radius, `surface` background, title in Bricolage, and the destructive confirm in `error`. The copy is unchanged.

---

## 1. Welcome (`welcome`)

```
┌──────────────────────────────────────┐
│  hero gradient #1F3A24 → #132017     │
│              M A I S A G I P         │  labelSmall, kernel gold
│                                      │
│         ▢▢▢   (kernel texture)       │
│            ╭───╮                     │
│            │▣▣▣│                     │
│            │▣▣▣│  CornEarIllustration │  220dp tall
│            │▣▣▣│  kernels pop in     │
│          ╲ │▣▣▣│ ╱                   │
│           ╲╰───╯╱  husk leaves       │
│                                      │
│    A clearer view                    │  headlineLarge, onHero
│    of your harvest.                  │
│    Grade every ear. Keep every       │  bodyLarge, onHero 80%
│    record on this phone.             │
│                                      │
│  [      Continue as guest       ]    │  Primary gold, 56dp
│  [           Log in             ]    │  Secondary, onHero outline
│          Create account              │  Quiet, onHero
│  Guest inspections stay on this      │  bodySmall
│  device.                             │
└──────────────────────────────────────┘
```

- A full-bleed vertical gradient on `hero` in both themes. Night Field uses the darker stop.
- The illustration sits in the upper half. All actions are in the bottom 40%, in the thumb zone.
- **Motion:** kernels pop in, then the leaves fade up, then the copy fades in 150ms later. Reduced motion shows everything at rest.
- **Behaviour is unchanged:** Log in and Create account still open the existing "coming later" dialog.
- **Accessibility:** the illustration's contentDescription is "Illustration of a corn ear". The headline is a heading.
- **Font scale 2.0:** the illustration shrinks to 140dp, the column scrolls, and the buttons stay full width.

## 2. Harvest home (`harvest`)

```
┌──────────────────────────────────────┐
│ Good morning                    ◯⚙  │
│ Your harvest                         │
│ ╭────────────────────────────── ▢▢ ╮ │  HuskShape hero card
│ │ STARTED 12 DEC              ▢▢▢   │ │  kernel texture, corner
│ │ 48  ears graded                   │ │  displayLarge, count-up
│ │ ▣▣▣▣▣▣▣▣▣ ▣▣▣▣▣▣ ▣▣▣ ▣▣           │ │  KernelBar, 20 kernels
│ │ ★ Extra 22  I 14  II 8  ✕ Rej 4   │ │  counts with grade icons
│ │ 3 batches · 2 to review           │ │
│ ╰───────────────────────────────────╯ │
│ [ 📷        Inspect corn          ]  │  Primary, 64dp
│                                      │
│ Recent batches                       │  titleLarge
│ ╭────────────────────────────────╮   │  KernelShape BatchCard
│ │ ┌────┐ 12 ears        Today    │   │
│ │ │img │ ▣▣▣▣▣▣▣▣▣▣ (mini bar)   │   │
│ │ └────┘ (◉ 2 review) (★ 5)    › │   │
│ ╰────────────────────────────────╯   │
│ ...                                  │
│        Start a new harvest           │  Quiet, end of list
├──────────────────────────────────────┤
│  ⌂ Harvest      ( 📷 )     ◷ History │
└──────────────────────────────────────┘
```

**Contents**

- **Hero card:** `hero` background with `HuskShape`. The eyebrow is "STARTED" plus the date. The count is `harvest.earCount`. The `KernelBar` uses `extraCount`, `classICount`, `classIICount` and `rejectCount`, and the Review segment counts `results.count { it.needsReinspection }`. Counts appear as text with grade icons. The last line shows the batch count and how many ears need review.
- **Inspect corn:** a Primary button directly under the hero.
- **BatchCard:** a 64dp thumbnail and a mini `KernelBar` computed from that batch's rows. The thumbnail is `batch.jpg` in the batch directory. If that file is missing, it falls back to the first ear's preview image, and then to the `Mark` illustration. The card shows the ear count, a relative date ("Today", "Yesterday", or "dd MMM"), and chips for review count and Extra count. The whole card is a single 88dp-minimum target.
- **"Start a new harvest":** demoted from an outlined button in the hero to a Quiet action at the end of the list, because it is destructive and rare. It opens the same confirmation dialog.

**States**

- **No active harvest:** an `EmptyState` with the illustration, "Start your harvest", "Keep every inspection from this harvest together." and a Primary "Start harvest" button (`onStartHarvest`).
- **Harvest with no batches:** the hero shows 0 with an empty `outline` kernel bar. Below it, an `EmptyState` reads "Your first ear starts here" and "Lay ears in one layer on a tray with space between them, then tap Inspect corn."

**Motion:** the count animates up, the kernel bar fills, and batch cards stagger in.

**Font scale 2.0:** the hero count drops to `displayMedium`. The grade counts reflow to a 2×2 grid. In BatchCard the thumbnail moves above the text.

## 3a. Add photos (`media`)

```
┌──────────────────────────────────────┐
│ ◯←  Add photos                       │
│ ┌──────────────────┬───────────────┐ │  SegmentedChips, 56dp
│ │▣ Without husk    │  With husk    │ │
│ └──────────────────┴───────────────┘ │
│ ╭────────────────────────────────╮   │  TrayGuide card
│ │  ┌──────────────────────┐ ✓    │   │  Canvas: tray, 3 ears apart
│ │  │ ▭   ▭   ▭            │      │   │
│ │  └──────────────────────┘      │   │
│ │  One layer · space between ears │   │
│ │  Several photos = one ear,     │   │
│ │  different sides                │   │
│ ╰────────────────────────────────╯   │
│ ╭──────────────╮ ╭──────────────╮    │  two source tiles, 96dp
│ │   📷         │ │   🖼          │    │
│ │ Take photo   │ │ Choose photos│    │
│ ╰──────────────╯ ╰──────────────╯    │
│ Selected · 3 photos, one ear         │
│ ┌────┐✕ ┌────┐✕ ┌────┐✕            │  PhotoThumb grid, 3 columns
│ │img │  │img │  │img │              │
│ └────┘  └────┘  └────┘              │
├──────────────────────────────────────┤
│ Visible surfaces only.               │  bodySmall, sticky bar
│ [ ▣     Inspect 3 photos          ]  │  Primary
└──────────────────────────────────────┘
```

- **SegmentedChips** replace the radio buttons. Each segment has an icon, a label and a one-line description under the control for the selected mode.
- **With husk:** the guide and sources are replaced by an info card (husk-wrapped illustration, `soil` accent) with the existing explanation copy.
- **TrayGuide:** a Canvas illustration. Its contentDescription is "Tray with three corn ears laid apart in one layer".
- **PhotoThumb:** a 104dp square clipped to `KernelShape`. A 28dp (×) badge in the top-right sits in a 48dp touch target, with contentDescription "Remove photo N". It fades out over 150ms on removal.
- **Sticky action bar:** pinned above the system inset. The label reflects the selection: "Inspect tray photo" for 1 file, "Inspect N photos" for more. While busy it shows a `KernelLoader` and "Preparing photos", and it is disabled.
- **Behaviour is unchanged:** picker limits, `busy` gating and callbacks.
- **Font scale 2.0:** source tiles stack, the thumbnail grid uses 2 columns, and the segment descriptions move below the control.

## 3b. Camera (`camera`)

```
┌──────────────────────────────────────┐
│ ◯←      (Without husk · tray)    ◯⚡ │  overlay on live preview
│                                      │
│   ┏━━                        ━━┓     │  gold corner brackets
│   ┃                            ┃     │  (same inset as today's
│                                      │   border: 32 / 80dp)
│                                      │
│   ┃                            ┃     │
│   ┗━━                        ━━┛     │
│      ( Keep the whole tray in view ) │  hint pill, hero at 80%
│                                      │
│                 ╭──╮                 │
│                 │◉ │                 │  ShutterButton 76dp
│                 ╰──╯                 │
└──────────────────────────────────────┘
```

- Full-bleed, with no BrandTopBar. The overlay back button calls `onBack` and is disabled while capturing, as today.
- **ViewfinderBrackets:** 4dp gold strokes with 28dp arms and rounded caps. They replace the white rounded border.
- **ShutterButton:** a 76dp white ring around a 60dp gold disc. Press scales it to 0.92. On capture it plays `HapticFeedbackType.Confirm` and a quick white flash. While capturing, the disc shows a `KernelLoader` and the button is disabled. contentDescription "Take photo".
- **Flash:** a round 48dp toggle with FlashOn or FlashOff icon, contentDescription "Flash on" or "Flash off". It appears only when the device has a flash unit, as today.
- **Permission state:** the `Mark` illustration with a camera badge, "Allow camera access to photograph your tray", a Primary "Allow camera" button and a Quiet "Open settings" link.
- **Errors:** an `error`-container pill above the shutter.
- **Unchanged:** all CameraX binding, capture and save code. Only the overlay composables change.

## 4. Inspection (`inspection`)

```
Running / Processing                      Failed (no corn)
┌──────────────────────────────────────┐  ┌──────────────────────────────────────┐
│ ◯   Inspection                       │  │ ◯←  Inspection                       │
│        ╭───╮                         │  │          ╭ ─ ╮                       │
│        │▣▣▣│ ← scan line sweeps     │  │          ┆ ? ┆  variant Unknown      │
│   ━━━━━│━━━│━━━━                    │  │          ╰ ─ ╯                       │
│        ╰───╯                         │  │  No corn detected                    │
│  Inspecting corn ears                │  │  <message>                           │
│  5 of 12 ready                       │  │                                      │
│  ▣▣▣▣▣▣▣▣▢▢▢▢▢▢▢▢▢▢▢▢ (progress)     │  │  [        Try again            ]     │
│ ╭────────────────────────────────╮   │  │  [  Retake or change photo     ]     │
│ │ 01  (★ Extra Class)        ✓   │   │  │       Back to harvest                │
│ ╰────────────────────────────────╯   │  └──────────────────────────────────────┘
│ ╭────────────────────────────────╮   │
│ │ 02  (◉ Review needed)          │   │
│ ╰────────────────────────────────╯   │
└──────────────────────────────────────┘
```

- **Running (no counts yet):** the illustration at 180dp with the scan line, "Finding corn ears", the existing explanation copy, and a `KernelLoader`.
- **Processing:** the illustration shrinks to 120dp and stays pinned at the top. A determinate 20-kernel progress row shows `completed / total`. The live list shows one compact `EarCard` per item in `state.findings`: the number kernel, a compact GradeBadge, and a "Needs review" badge or a check. New cards slide in.
- **Failed:** the `Unknown` illustration variant. Titles and actions are unchanged, with button hierarchy Primary, Secondary, Quiet.
- **NeedsReview (variety mismatch):** an alert card on the Review container with the message. Each photo row shows "Photo N", the variety name and a `LinearGauge` of confidence with the percentage printed. Actions are unchanged.
- **Saved and Idle:** restyled with the same components. Saved is visible for at most a frame before the existing redirect.
- **Accessibility:** progress uses a live region announcing "5 of 12 ears ready".
- **Font scale 2.0:** the illustration is 96dp, and cards wrap their badge under the number.

## 5. Batch result (`batch/{id}`)

```
┌──────────────────────────────────────┐
│ ◯←  Batch results                    │
│ 17 Dec 2026 · Without husk           │  bodyMedium, soil
│ 12 ears found                        │  headlineMedium
│ ╭────────────────────────────────╮   │  MilestoneBanner (fresh only)
│ │ ▣ Batch done · 12 ears graded. │   │
│ │   50 ears this harvest!     ✕  │   │
│ ╰────────────────────────────────╯   │
│ ┌────────────────────────────────┐   │
│ │  BatchPhoto — UNCHANGED         │   │  Box / Image / Canvas,
│ │  (photoRect, gradeColor,        │   │  gestures and labels
│ │   labels, 18dp clip)            │   │  exactly as they are now
│ └────────────────────────────────┘   │
│ Pinch to zoom · tap an ear           │
│ (★ Extra) (I Class I) (II Class II)  │  legend chips
│ (✕ Reject) (◉ Review)                │
│ ╭────────╮╭────────╮╭────────╮       │  StatTiles 3 + 2
│ │ ★  5   ││ I  4   ││ II 1   │       │
│ │ Extra  ││ Class I││ ClassII│       │
│ ╰────────╯╰────────╯╰────────╯       │
│ ╭────────╮╭────────╮                 │
│ │ ✕  1   ││ ◉  1   │                 │
│ ╰────────╯╰────────╯                 │
│ Individual results                   │
│ ╭────────────────────────────────╮   │  EarCard, KernelShape, 88dp
│ │ ┌───┐ Corn 01  (★ Extra Class) │   │
│ │ │img│ Kernels complete, no      │   │
│ │ └───┘ supported defects…     › │   │
│ ╰────────────────────────────────╯   │
└──────────────────────────────────────┘
```

- **Unchanged:** `photoRect()`, `gradeColor()`, `PhotoState` handling, and the whole `BatchPhoto` Box, Image and Canvas block, including the 18dp clip and the label drawing. Only the hint text style around it changes.
- **Legend chips:** replace nothing visual today. They make the box colours readable, because Class II and Review share `#FFB300` on the photo.
- **StatTiles:** keep the existing counting rule (Review = `needsReinspection || gradeKey == "Review"`). Each tile has an icon, a count-up, and the grade container colour.
- **EarCard:** a 64dp preview clipped to `KernelShape`, "Corn NN", a regular GradeBadge, the first reason line (same selection logic as today), and a chevron. The whole card is the target. Cards stagger in, and the badge settles.
- **MilestoneBanner:** shown only when the batch was just inspected. It says "Batch done · N ears graded". If the harvest total crossed 10, 25, 50, 100, 250, 500 or 1,000 with this batch, it adds "M ears this harvest!" and plays kernel confetti. It is dismissible. It does not reappear when the batch is opened later from Home.
  - New read-only wiring: `BatchResultScreen(…, harvestEarCount: Int?, fresh: Boolean)`. `fresh` is a `rememberSaveable` UI flag in `MainActivity`, set in the existing `LaunchedEffect` that handles `Saved` and cleared when the user leaves the route. No ViewModel change.
- **Font scale 2.0:** StatTiles go to 2 columns, legend chips wrap, and the EarCard thumbnail moves above the text.

## 6. Ear result (`ear/{id}`)

```
┌──────────────────────────────────────┐
│ ◯←  Ear result                       │
│ CORN 03 · SWEET FORTUNE              │  labelSmall eyebrow
│ ╭──────────────────────────╮         │  Hero GradeBadge, solid fill
│ │ ★  Extra Class   ✦shimmer│         │  displayMedium, settles
│ ╰──────────────────────────╯         │
│ ╭────────────────────────────────╮   │  only if needsReinspection:
│ │ ◉ Review this result           │   │  Review container, reasons
│ │   Ear detection confidence…    │   │  (moved up from the bottom)
│ ╰────────────────────────────────╯   │
│ ┌────────────────────────────────┐   │  annotated preview,
│ │        annotated photo         │   │  KernelShape frame, 260dp
│ └────────────────────────────────┘   │
│ ╭──────────────╮ ╭──────────────╮    │
│ │   ◜‾‾‾◝      │ │ Defect cover │    │  RadialGauge / LinearGauge
│ │   96%        │ │ ▬▬▭▭▭▭ 1.8%  │    │
│ │ Kernel       │ │ Ear size     │    │
│ │ completeness │ │ (Large)      │    │
│ ╰──────────────╯ ╰──────────────╯    │
│ Detection confidence 94%             │  bodySmall
│ Defects                              │
│ (Tip unfilled · 1 · 0.4%) (Worm…)    │  DefectChips, FlowRow
│ Why this grade                       │
│ • Kernel completeness is above…      │
│ Use                                  │
│ ╭ Fresh market · <reason> ╮          │
│ Recommendations                      │
│ ✓ Sell as fresh ear                  │  ChecklistRow, husk check
│ ✓ Store below 4 °C                   │
│ Visual findings do not determine     │
│ food safety.                         │
├──────────────────────────────────────┤
│ [ 📷        Inspect more          ]  │  sticky Primary
└──────────────────────────────────────┘
```

- **Hero badge:** `GradeBadge(size = Hero)` uses a solid grade fill with ink text, an icon and the label from `finding.gradeLabel`. If `needsReinspection`, it shows the grade and a separate Review badge, keeping both signals. Extra Class gets one gold shimmer sweep, which reduced motion skips.
- **Gauges:** they only display values the finding already contains. The fill is `husk` on an `outline` track. Gauges show no good or bad colouring, so the UI does not imply grading thresholds. The percentage is always printed as text, using the existing `percent()` format.
- **Defects:** shown as chips. The empty state is a single chip, "No supported defects detected", with a check icon.
- **Recommendations:** a visual checklist with husk check-circle icons. The rows are not interactive, because nothing is saved.
- **Moved:** `reviewReasons` moves from the bottom (red text) to the alert card under the badge. The copy is the same.
- **Font scale 2.0:** the gauges stack and the hero badge text wraps.

## 7. History (`history`)

```
┌──────────────────────────────────────┐
│ History                              │
│ ●─╮ 12 – 17 Dec 2026                 │  soil timeline rail,
│ │ │ 48 ears                          │  kernel nodes
│ │ │ ▣▣▣▣▣▣▣▣▣▣▣▣▣▣▣▣▣▣▣▣ (mini bar)   │
│ │ │ ★22 · I 14 · II 8 · ✕4           │
│ │ ╰──────────────────────────────    │
│ ●─╮ 1 – 9 Dec 2026                   │
│ │ │ ...                              │
├──────────────────────────────────────┤
│  ⌂ Harvest      ( 📷 )     ◷ History │
└──────────────────────────────────────┘
```

- **TimelineEntry:** the date range runs from `startedAtMillis` to `archivedAtMillis`, or "Started …" if missing. It shows the ear count in `titleLarge`, a mini `KernelBar` and counts with grade icons, on a `KernelShape` card attached to a 2dp `soil` rail with kernel-dot nodes.
- **Empty state:** the illustration, "Finished harvests appear here" and "When you start a new harvest, the current one is saved here as a summary."
- Entries stagger in.
- **Font scale 2.0:** the rail stays, and the counts wrap under the bar.

## 8. Settings (`settings`)

```
┌──────────────────────────────────────┐
│ Settings                             │
│ INSPECTION                           │
│ ╭────────────────────────────────╮   │
│ │ Review threshold         65%   │   │  titleMedium + value chip
│ │ ●━━━━━━━━━○──────────          │   │  Slider, gold thumb 28dp
│ │ Flags fewer      Flags more    │   │  end labels
│ │ When Maisagip is less than 65% │   │  live plain-language text
│ │ sure it found an ear or its    │   │
│ │ variety, it marks the result   │   │
│ │ "Review needed" so a person    │   │
│ │ checks it.                     │   │
│ ╰────────────────────────────────╯   │
│ YOUR DATA                            │
│ ╭────────────────────────────────╮   │
│ │ 🔒 Everything stays on this     │   │
│ │ device. No internet needed.     │   │
│ ╰────────────────────────────────╯   │
│ ABOUT                                │
│ ╭────────────────────────────────╮   │
│ │ Maisagip 1.0.3 · results show   │   │
│ │ visible surfaces only           │   │
│ ╰────────────────────────────────╯   │
└──────────────────────────────────────┘
```

- **Slider:** the range is unchanged (0.50 to 0.80) and so is the `onConfidenceChanged` callback. The value displays as a percentage. The explanation matches the code: a result is flagged when ear-detection or variety confidence is below the threshold, so raising the value flags more ears.
- The semantics state description reads "65 percent, flags more ears as it increases".
- The version comes from `PackageManager` at runtime. No `BuildConfig` change is needed.

---

## Launcher icon

- `res/drawable/ic_launcher.xml` is redrawn as the `Mark` variant: a `hero` background, a gold cob with 4 kernel rows and a highlight, and two husk leaves.
- New `mipmap-anydpi-v26/ic_launcher.xml` with foreground, background and monochrome layers. The manifest keeps `@drawable/ic_launcher` unless you approve pointing it at the mipmap.

## Previews

Every screen file gets a `@MaisPreviews` multipreview with four previews: light 1.0×, dark 1.0×, light 2.0× and dark 2.0×. They use fixture data in `ui/preview/PreviewData.kt`. Composables that need files or CameraX are previewed through their stateless inner layouts.

## Decisions needed before implementation

1. **Fonts vs. the comment checker.** `.ttf` is neither parsed nor listed in `NON_CODE` in `scripts/check_no_new_comments.py`, so bundled fonts fail CI as "unclassified". Should I add `.ttf` to `NON_CODE`, the same treatment `.png` and `.pdf` already get? The alternative is no custom fonts.
2. **Preview dependencies.** `@Preview` needs `androidx.compose.ui:ui-tooling-preview` (implementation) and `ui-tooling` (`debugImplementation`). Both are version-managed by the existing Compose BOM and need no network at runtime. Is adding them OK?
3. **Nav layout.** With three tabs, a true centre Inspect button needs one tab elsewhere. Recommended: **Harvest · Inspect · History**, with Settings moved to a gear in the Harvest top bar. The alternative is four slots: Harvest · History · Inspect · Settings, where Inspect is raised but off-centre. Routes are unchanged in both.
4. **Milestone wiring.** Is it OK to pass `harvest.earCount` and a UI-only `fresh` flag into `BatchResultScreen` from `MainActivity`? It is presentation-only and reads state that is already collected.
