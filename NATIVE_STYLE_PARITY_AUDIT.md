# Native visual parity audit

## Baseline protection

The web repositories are the read-only source of truth. No web file, stylesheet, script, route, or deployment was changed during this audit. All implementation changes in this phase are confined to `seemsfunny21/android-applications`, branch `native-voltes-parity-phase1`.

## Web sources inspected

| Native module | Read-only web source |
|---|---|
| Launcher and Games Hub | `applications/index.html`, `applications/icon.svg`, `applications/games-hero.svg` |
| Admin | `admin/index.html` |
| Voltes | `voltes/index.html`, `voltes/style.css` |
| Activity | `activity/index.html` |
| Dromologia | `douleia/index.html` |
| Reminders | `reminder/index.html`, `styles.css`, `premium.css`, `midnight.css`, `split-40-60.css` |
| Parking | `Parking/index.html` |
| TV Guide | `tvguide/index.html` |
| Weather | `applications/kairos/index.html`, `applications/kairos/styles.css` |
| Predictions | `predictions/index.html`, `predictions/style.css` |
| Apothiki | `Apothiki/index.html` |
| Adeies | `adeies/index.html` |
| Staff | `staff/index.html` |
| Sudoku | `games/sudokufunny/index.html`, `games/sudokufunny/style.css`, shared game theme |
| Reversi | `games/reversifunny/index.html`, `games/reversifunny/style.css`, shared game theme |

## Extracted visual specifications

### Launcher

- Background: `#071426`, radial blue highlight `#193D68`.
- App tile: 145-degree gradient `#163C68 → #0A2442`, border `#5DA8F27A`, 17px radius, 112px minimum height.
- Icon tile: 48px square, `#205A89 → #10375D`, border `#82C6FF66`.
- Three columns on portrait; four columns in short landscape; compact-width and tablet breakpoints.
- Tile label typography: `clamp(11px, 3.1vw, 15px)`; launcher title: `clamp(24px, 6vw, 32px)`.
- Native implementation: responsive Compose grid, line icons redrawn to match the web icon silhouettes, custom four-quadrant brand mark, and matching launcher back control.

### Admin

- Background: `#071426`, radial highlight `#193D68`.
- Cards: `#163C68 → #0A2442`, border `#5DA8F26B`, 16px radius.
- Primary action: `#28699D`, border `#94D3FF`; secondary: `#1A4770`.
- Fields: `#071A31`, border `#5DA8F27A`; foreground `#F4F9FF`; muted `#A9C5DF`.

### Voltes

- Blue theme: background `#0B1220`; panel `#17365F`; edge `#356295`; field `#101E32`.
- Primary action `#307DDD` / edge `#80B8FF`; secondary `#22558F` / edge `#547EB0`.
- Cards: 18px radius; primary controls: 13px radius; navigation surface `#122B50`, active surface `#214D8C`.
- Native implementation: matching primary/secondary button variants, card surfaces, field fill/border/focus colors, and existing blue palette.

### Activity

- Background: `#0B1628`; panel `rgba(16,31,53,.88)`; strong panel `#102541`.
- Edge: `rgba(105,157,218,.22)`; blue `#48A5FF`; cyan `#51E0E0`; green `#59E6A5`.
- Controls: `rgba(24,46,74,.88)`, edge `rgba(108,158,207,.34)`, 12px radius.
- Native implementation: background, panel surface, accent colors, and primary/secondary button variants updated.

### Dromologia

- Effective blue palette: background `#061428`; panel `#102B4B`; edge `#427DB3`; secondary text `#C9DFF5`; field `#0B213B`.
- Card gradient `#123A64 → #0B2544`, border `#5796D4`, 19px radius.
- Primary button gradient `#159BFF → #075BC9`; secondary `#275B8E → #17416D`; primary edge `#82DBFF`.
- Native implementation: module card, background, field, button, filter-chip, dialog, and heading styles updated.

### Reminders

- Active cascade: base `styles.css`, then `premium.css`, `midnight.css`, and the split layout stylesheet.
- Midnight backdrop: `#0A172B → #081222`; reminder card gradient `rgba(26,57,97,.96) → rgba(19,45,78,.90)`, edge `rgba(103,157,218,.39)`, 13px radius.
- Primary button gradient `#448CFF → #1B58DE`; outline surface `#1A3960 → #1B4576`.
- Bottom navigation has four filters: All, Today, Upcoming, Completed; active surface `rgba(36,91,156,.44)`.
- Native implementation: card/button/input/dialog styles updated and filters moved into a matching bottom navigation bar without changing filter behavior.

### Parking

- Background `#071426` with `#0A1D35` highlight; panels `rgba(18,39,67,.84)` and `rgba(20,48,84,.92)`.
- Text `#F6FBFF`; secondary text `#AEC6E6`; blue `#1A7DFF / #34A0FF`; green `#1FBA72 / #3AE091`.
- Panel edges `rgba(116,165,255,.24)`; large action radius 24px.
- Native implementation: screen backdrop, panel gradient/border, and button variants updated.

### TV Guide

- Backdrop: linear dark navy `#04101D → #081629 → #071426`.
- Channel card gradient `#193B60 → #0D2440`; border `rgba(106,168,255,.32)`; 10px radius.
- Native implementation: backdrop, channel-card gradient, button gradient, typography, and shared back control updated.

### Weather

- Backdrop highlight `#133B69` over `#061321`.
- Panel gradient `#0E2945 → #0A1E35`; border `rgba(62,112,155,.40)`; 18px radius.
- Native implementation: screen background, panel surface, typography, and action buttons updated.

### Predictions

- Background `#0A1220`; panel `#142439`; edge `#28435E`; foreground `#EDF5FF`; muted `#A0B3CB`.
- Blue `#70B8FF`; green `#6CE0AC`; red `#FF9BA5`.
- Primary action gradient `#2867AD → #3868D1`; secondary `#1B3350`; bottom navigation `#101C2DED`, active `#22436A`.
- Native implementation: panel, controls, text fields, dialogs, heading scale, and bottom navigation updated.

### Apothiki

- Effective blue theme: background `#071426`; panel gradient `#123A64 → #0B2544`; edge `#5796D4`; foreground `#F4F9FF`; muted `#C2DEF9`; accent `#8DEAFF`.
- Primary wizard action gradient `#159BFF → #075BC9`; secondary `#275B8E → #17416D`.
- Fields: `#0B2442` with `#6196C4` edge and 11px radius.
- Native implementation: card, screen background, button, field, and dialog styles updated.

### Adeies and Staff

- Background `#0D203B`; cards `#173350`; border `#365C84`; foreground `#E5EFFF`.
- Controls: `#203E61`, border `#5278A3`, 9px radius.
- Native implementation: matching solid card surfaces, button states, dialogs, typography, and back controls.

### Games Hub, Sudoku and Reversi

- Games Hub: background radial `#183D6D → #071426`; hero banner 3:1 ratio (native illustration is a Compose recreation, not a byte-for-byte SVG render); game choices gradient `#163C68 → #0A2442`, border `#5DA8F284`, 18px radius; game marks 65×46px.
- Sudoku: background radial `#133C74 → #071426`; panel `#0C233B`; edge `#274A6D); accent `#2489FF`; muted `#AAC9E9`.
- Reversi: background radial `#174678 → #071426`; panel `#0C233B`; edge `#274A6D); green board surface `#176B4B`.
- Native implementation: only SudokuFunny and ReversiFunny remain in the native hub; hub cards and a native-drawn approximation of the web hero composition, game panels, and button variants updated.

## Native files changed in this pass

- Per-module `NativeButtonStyles.kt` and `NativeCard.kt`.
- Screen-specific backdrops, text-field colors/radii, dialog surfaces, and headings.
- Predictions and Reminders bottom navigation presentation.
- Launcher responsive grid, brand mark, and line-icon rendering.
- Games Hub and Sudoku/Reversi surfaces.

## Verification still required

The web baseline remains untouched. This is a source-code style audit and implementation pass, not a visual sign-off: no new Android build has yet been confirmed after these changes, and no emulator/device screenshot comparison has been completed. The remaining parity review must compare each screen state at matching viewport sizes, including dialogs, selected/disabled states, empty/loading states, and navigation. Any structural mismatch in a native screen must be addressed in the native repository only.
