---
name: Tasko
description: Structured daily workspace with blue Tasks, orange Habits and AMOLED Dark
colors:
  bg: "#fff"
  surface: "#fff"
  sunken: "#f2f6fc"
  ink: "#19283e"
  muted: "#617088"
  faint: "#617088"
  line: "#e4eaf3"
  accent: "#265fe5"
  accent-hi: "#3066dc"
  task: "#265fe5"
  habit: "#ba5011"
  habit-hi: "#bd5618"
  habit-soft: "#fff2e9"
  on-tone: "#fff"
  danger: "#b74738"
  selected: "#edf3ff"
  selected-ink: "#265fe5"
  gold: "#956514"
  milestone: "#fff8e6"
  milestone-line: "#dfc17b"
  milestone-ink: "#80590e"
typography:
  card-title:
    fontFamily: "Switzer, system-ui, sans-serif"
    fontSize: "14px"
    fontWeight: 500
    lineHeight: 1.4
    letterSpacing: "-.15px"
  metadata:
    fontFamily: "Switzer, system-ui, sans-serif"
    fontSize: "11px"
    fontWeight: 400
    lineHeight: "16px"
  heading:
    fontFamily: "Switzer, system-ui, sans-serif"
    fontSize: "24px"
    fontWeight: 500
rounded:
  card: "16px"
  field: "12px"
  button: "14px"
spacing:
  row-gap: "8px"
  board-gutter: "16px"
  desktop-gutter: "34px"
components:
  daily-card:
    backgroundColor: "{colors.surface}"
    textColor: "{colors.ink}"
    rounded: "{rounded.card}"
    padding: "10px 12px 10px 8px"
  primary-button:
    textColor: "{colors.on-tone}"
    rounded: "{rounded.button}"
    height: "48px"
  field:
    backgroundColor: "{colors.sunken}"
    textColor: "{colors.ink}"
    rounded: "{rounded.field}"
    height: "48px"
---
# Design System: Tasko

## Overview
**Creative North Star: "The Structured Daily Workspace"**

Tasko puts the familiar daily workflow in a coherent order: calendar strip, horizontal group progress, filters, Tasks/Habits pill, work list, and one wide Add footer. White and cool blue define Light; true-black ground defines AMOLED Dark. Blue identifies Tasks and orange identifies Habits across Android and web.

Switzer typography, quiet borders and modest curves keep work legible. The layered checkmark brand and restrained directional gradients give selected controls a finished appearance without luminous halos or idle decoration. Capture, details, settings, Groups, account and Progress use the same roles and scale.

**Key Characteristics:**
- Calendar and real group completion above the work; one wide capture action below it.
- Blue Tasks and orange Habits on white Light or true-black AMOLED ground.
- Bordered compact cards with completion on the left, metadata inside and personal streak on the right.
- Shared Switzer typography and native platform interaction semantics.

This document records implemented source values. Web dimensions are CSS pixels; Android uses dp and sp. Sources: `client/src/workspace.css`, `Home.tsx`, `board.tsx`, `InlineDetails.tsx`, `Progress.tsx`, `WorkspaceNavigation.tsx`, and Android `Theme.kt`, `DayHome.kt`, `ActivityCardParts.kt`, `TaskoApp.kt`, `Progress.kt`. The approved brief is `client/.impeccable/surfaces/src-home-tsx.md`; PRODUCT.md remains authoritative for product behaviour.

## Colors
Cool neutral surfaces support distinct blue Tasks and orange Habits, with gold reserved for personal streak and milestone feedback.

### Primary
`task` and base `accent` are blue. Habit mode remaps `accent` to `habit`, its gradient endpoint to `habit-hi`, and quiet selection to `habit-soft`. `on-tone` is white in Light and #101724 in Dark. Group colours identify actual groups in progress segments and labelled metadata; they do not replace the work-mode hierarchy or semantic statuses.

### Neutral
`bg` is white in Light and #000 in Dark. Dark `surface` is #0e1117, `sunken` #161b24, `ink` #eef3fc, `muted` and `faint` #9aa9bf, and `line` #252e3c. Dark blue accent is #9bbaff with #c1d4ff endpoint; orange is #ffb17e with #ffd0ae endpoint and #301d13 quiet surface. Dark selection is #14213a, danger #ffada4, and gold #f1c56a. Android theme roles match these shared values. System, Light and Dark preferences remain supported.

`line` supplies quiet borders, `sunken` recessed fields and tabs, and `muted` readable secondary information. Danger indicates destructive/high-priority states. Gold and milestone roles refer to personal progress, never presumed shared completion. Progress uses actual task and habit counts; web heat colours are recorded in the sidecar from source.

### Named Rules
**The Two Work Modes Rule.** Blue means Tasks and orange means Habits; group colour remains a labelled secondary identity.

**The Quiet Finish Rule.** Use directional gradients on the layered brand, selected date and primary actions; keep ordinary work cards and settings surfaces quiet.

## Typography
Switzer is bundled locally in weights 400, 500, 600 and 700. Web loads WOFF2 with `font-display: swap`; Android `Plex` loads static TTF files and `Display` aliases it. Retain the distributed font licences at `client/public/fonts/switzer/LICENSE.txt` and `android/app/src/main/assets/switzer-license.txt`.

### Hierarchy
- Work card title: web 14px/1.4, weight 500, increasing to 15px on desktop.
- Metadata: web 11px/16px, weight 400; important metadata must remain readable and wrap rather than collapse into decorative microtype.
- Daily, settings and page headings: web 24px, weight 500. Month heading: 19px/24px, weight 600. Date numbers: 16px, weight 500.
- Personal streak: web 16px, weight 500; compact screens use 15px. Progress totals: 32px, 38px desktop, weight 500. Numeric progress remains tied to actual records.

## Layout
Preserve the pinned order: calendar strip → horizontal group progress → filter/group controls → Tasks/Habits pill → list → wide Add footer. Progress and Upcoming remain available from header controls. Do not turn the work-mode pill into a floating navigation dock or move metadata into a timeline column.

Mobile web uses 16px board gutters, 20px heading/footer gutters, 8px card gaps, and 76px minimum summaries with 10px vertical padding. Left circular controls have a 44×48px target. Cards may grow for text. The wide Add action is 49px high. Android mirrors the hierarchy using native Compose controls, scrolling and safe insets.

At 800px web adds a 184px labelled rail and 34px content gutters. Home content has a 1200px maximum width; calendar/progress heading is capped at 760px. The in-content Tasks/Habits pill and Add action remain visible on desktop, capped at 690px. Group columns stack through 1120px and become two columns above that threshold, separated by 24px. Progress uses 1.3fr/1fr columns from 800px. At 360px and below, board gutters are 12px and card padding tightens while text remains readable.

Retain independent Tasks/Habits grouped or flat preferences, saved group order, keyboard access and explicit reorder controls. Loading, retry, empty, offline and owner-only states belong within the same hierarchy.

## Elevation & Depth
Cards, settings, group and Progress surfaces are flat, defined by fine borders and tonal separation. Web overlays use `0 12px 30px rgb(25 40 62 / .13)`. Add uses `0 4px 8px rgb(36 79 165 / .10)`; selected dates use `0 4px 9px rgb(35 91 221 / .12)`. The layered brand has small structural shadows. Modal backdrop blur is 4px, removed for reduced motion. Avoid broad glow or heavy card lift.

## Shapes
Work cards, settings cards, group cards and Progress panels share 16px web corners and fine 1px borders. Work card inner surfaces use 15px corners. Fields use 12px, buttons 14px, work-mode track 14px and its active inset 11px. Day selection uses 16px corners. Mobile sheets use 24px top corners; desktop sheets use 26px. Android follows the shared compact shapes with native control geometry where appropriate.

## Components
- **Brand:** Layered rounded tiles with a checkmark and subtle blue/white gradients. The web/native marks are code/vector based; rendered launcher PNGs derive from the authored icon rather than AI imagery.
- **Calendar and group progress:** Horizontal dates precede actual coloured completion segments and labelled group legend. The selected date uses the mode gradient. Keep counts and statuses understandable without colour alone.
- **Work-mode pill:** Two labelled Tasks/Habits choices inside a recessed track; a quiet active surface carries the current mode colour. It sits between filters and the list on both platforms.
- **Work cards:** Circular segmented completion control on the left, title and group/reminder/status metadata within the card, partner participation where applicable, and personal gold streak on the right. Preserve swipe actions with accessible alternatives. Group colour is metadata, not a full coloured card fill.
- **Inline details:** A title tap reveals real habit history or actionable task subtasks without moving the summary. Full details remain reachable. Web opens in 320ms and closes in 220ms with `cubic-bezier(.16,1,.3,1)`; Android uses its native anchored reveal and reduced-motion state. Errors stay recoverable and visible.
- **Completion and streak:** Preserve segmented subtask/shared progress and distinct Waiting state. Personal check-in and group completion are different facts. Rolling number, flame and gold sweep respond to completion; web check feedback is 280ms, flame 520ms and sweep 850ms. Honour reduced motion; no idle loops.
- **Capture and fields:** One wide mode-coloured Add footer remains visible on desktop too. Primary actions use a restrained gradient and on-tone text. Fields use recessed ground and quiet borders; buttons/fields retain 48px minimum height. Web focus-visible is a 2px accent outline offset by 3px. Android uses native accessible controls.
- **Secondary surfaces:** Settings, Groups, account, capture, details and Progress reuse the same type, borders, surfaces and tonal icon treatments. Group management has one home in Settings; retain ownership restrictions and the keep-in-Inbox/delete-items choice.
- **Progress:** Task check-offs and personal habit check-ins drive stacked bars, disabled future days, history-derived personal milestones and 12-week heatmaps. Periods remain This week, 30 days and All time. Preserve loading, retry and server-version fallback; unscheduled days are not missed goals.

## Do's and Don'ts
### Do:
- **Do** preserve the calendar, group progress, filters, work-mode pill, list and wide Add hierarchy.
- **Do** use blue Tasks, orange Habits, white Light and true-black AMOLED ground consistently across screens.
- **Do** use bundled Switzer, readable metadata, quiet borders and restrained gradients.
- **Do** preserve records, preferences, saved group order, ownership and queued offline work.
- **Do** show real personal progress separately from shared completion.

### Don't:
- **Don't** restore the rejected timeline columns, group-filled rows or floating capsule navigation dock.
- **Don't** infer group completion from one person's check-in or fabricate progress metrics.
- **Don't** add luminous halos, textures, decorative engravings or idle animation loops.
- **Don't** rely on colour, swiping or dragging alone for essential meaning or actions.
- **Don't** replace native Android interactions with web controls or clear app data as an update strategy.
