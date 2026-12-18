---
name: Tasko
description: Clear blue Group workspace for tasks, habits, and personal progress
colors:
  bg: "#f7f9fd"
  surface: "#fff"
  sunken: "#edf3fb"
  ink: "#182a40"
  muted: "#53677f"
  faint: "#657991"
  line: "#dce5f1"
  accent: "#245fab"
  on-tone: "#fff"
  danger: "#ad3c38"
  selected: "#e4eefc"
  selected-ink: "#164a8c"
  milestone: "#fff9e9"
  milestone-line: "#e5c98d"
  milestone-ink: "#70521e"
  gold: "#8a5f16"
typography:
  card-title:
    fontFamily: "-apple-system, BlinkMacSystemFont, \"Segoe UI\", Roboto, \"Helvetica Neue\", Arial, sans-serif"
    fontSize: "16px"
    fontWeight: 600
    lineHeight: 1.4
    letterSpacing: "-.018em"
  streak:
    fontSize: "18px"
    fontWeight: 600
    letterSpacing: "-.025em"
rounded:
  card: "16px"
  field: "10px"
  progress-panel: "13px"
spacing:
  card-gap: "9px"
  desktop-column-gap: "24px"
components:
  daily-card:
    backgroundColor: "{colors.surface}"
    textColor: "{colors.ink}"
    rounded: "{rounded.card}"
    padding: "8px 16px 8px 6px"
  primary-button:
    backgroundColor: "{colors.accent}"
    textColor: "{colors.on-tone}"
    rounded: "{rounded.field}"
---
# Design System: Tasko

## Overview
**Creative North Star: "Clear blue Group workspace"**

Tasko uses the approved Clear blue Group workspace: cool white and blue-tinted surfaces, system sans typography, fine complete card outlines, restrained blue selection, and gold personal-best milestones. The same semantic roles connect native Android and responsive web while controls and navigation follow their platform.

**Key Characteristics:**
- Separate Tasks and Habits with a compact visible week calendar.
- Individual outlined cards under compact group headers.
- Personal progress stays distinct from shared completion.

This document records implemented values. Web values in frontmatter are CSS pixels; Android uses dp for dimensions and sp for text. Sources: `client/src/workspace.css`, `client/src/board.tsx`, `client/src/Progress.tsx`, and native `Theme.kt`, `DayHome.kt`, `Progress.kt`. The approved surface contract is in `client/.impeccable/surfaces/src-home-tsx.md`.

## Colors
The shared palette uses blue for Tasks, Habits, today, and primary actions; group colors remain item-specific accents.

### Primary
Blue accent (`accent`) identifies actions and selected states. `on-tone` supplies contrasting text. Web selection uses `selected` and `selected-ink`; Android Material controls adapt selection natively.

### Neutral
`bg`, `surface`, and `sunken` separate the workspace, cards, and recessed controls. `ink`, `muted`, and `faint` establish text hierarchy; `line` outlines cards. Danger marks destructive or high-priority states. Gold and milestone roles identify personal-best feedback.

### Dark mode
Both clients resolve system, light, and dark preference. Shared dark roles: background #101824, surface #172231, sunken #1d2b3e, ink #e6edf7, muted #acbdd3, faint #91a6c1, line #30435c, accent #a6c9ff, on-accent #10325c, danger #ffb4ab. Web dark selection is #233e60 / #cfe2ff. Milestone surface/line/ink are #30291c / #75603c / #f3d69a. Web charts use #aac7ed in light mode and #547baa in dark mode for habits; Android uses accent at 40% alpha. Web heat levels are #eaf0f8, #d4e2f8, #a6c2ea, #668fcb, #245fab (light) and #203047, #2c496c, #416b9d, #739bce, #a6c9ff (dark). Android heat intensity uses accent alpha, rather than these discrete web values.

## Typography
Web uses the platform system sans stack in the frontmatter. Android's `Plex` and `Display` names both resolve to `FontFamily.Default`; they do not load a custom typeface.

### Hierarchy
- Daily card titles: web 16px/1.4, weight 600; Android 16sp semibold, habit title 20sp line height and −0.3sp tracking.
- Right-side streaks: web 18px, weight 600, tabular numerals; Android 18sp semibold with −0.5sp tracking.
- Compact metadata: generally 11px web / 11sp Android; native task status can use 12sp/16sp.
- Workspace title: web 26px/1.2, weight 650, increasing to 29px on desktop; Android 26sp semibold.
- Progress title: 27px web / 27sp Android; web desktop 29px. Progress totals: 32px/sp, increasing to 38px on desktop web.

## Layout
Mobile web uses 20px board gutters, 22px headings, and a bottom navigation bar. At 800px, an 88px persistent rail replaces bottom navigation, board gutters become 34px, and grouped boards use two equal columns with 24px gaps. Final cascade keeps two columns at 1400px. Board maximum width is 1280px; compact calendar and workspace heading maximum width is 760px. Progress uses 1.3fr/1fr desktop columns; mobile stacks panels. At 360px and below, web card titles reduce to 15px and streaks to 16px.

Android uses native Compose rows, wrapping metadata, scrollable screens, and Material navigation bars. Daily cards have 72dp minimum height with 8dp vertical padding, 6dp leading padding when a check control is present, and 16dp trailing padding. Habit cards without a check control use 16dp leading padding. Web cards use the frontmatter padding and 72px minimum height, with 9px between cards. Minimum heights allow content to grow.

## Elevation & Depth
Daily cards are flat outlined surfaces. Web bottom navigation has no shadow. Raised web overlays use `0 12px 36px rgb(25 45 73 / .15)`; the add action uses `0 3px 10px rgb(23 44 73 / .1)`. Native `paper` is flat by default with a 1dp border; its raised variant uses 10dp light or 8dp dark elevation. Native navigation has zero tonal elevation.

## Shapes
Daily cards have 16px/dp corners and fine full outlines (1px/dp). Web fields and period-tab containers use 10px corners; settings cards 14px, Progress panels 13px. Native Progress panels use 12dp corners. Native paper defaults to 16dp. Navigation selection uses pill-like rounded indicators while retaining visible labels.

## Components
- **Daily cards:** Check control at the leading edge, title and compact metadata in the flexible centre, partner avatars and personal streak at the right for habits. Web avatars are 24px. Desktop hover strengthens the outline to `faint`. Checked web cards mix 28% selected surface into the card; native checked habit cards use accent at 6% alpha.
- **Completion controls:** Selected uses accent and on-accent. Waiting for partners has a distinct partial state and accessible label; it must not imply shared completion. Subtask/partner segments show actual partial progress.
- **Buttons and inputs:** Web primary buttons and fields have 48px minimum height and 10px radius. Fields gain an accent border on focus. Web focus-visible uses a 2px accent outline offset by 3px. Android uses native Material controls.
- **Navigation:** Tasks, Habits, Upcoming, and Progress remain separately labeled. Mobile web selection sits behind the 21px icon in a 56×28px indicator; desktop selection fills the rail item. Android uses Material NavigationBar and system insets.
- **Calendar:** A visible compact week strip exposes date selection. Web week days have 64px minimum height; date pills are 38px wide with 10px corners. The calendar action remains in the workspace heading.
- **Progress:** Actual task check-offs and personal habit check-ins appear as stacked bars, with disabled future days. Period controls offer This week, 30 days, and All time. The gold milestone derives distance to a personal best from history. Habit heatmaps cover 12 weeks; unscheduled days are not described as missed goals. Preserve loading, retry, and server-version fallback messages.

## Do's and Don'ts
### Do:
- **Do** use 16px web / 16dp Android radii and 72px / 72dp minimum height for daily task and habit cards.
- **Do** retain platform system fonts and semantic light/dark colors.
- **Do** show actual personal check-ins, task check-offs, and history-derived milestones.

### Don't:
- **Don't** infer group completion from a personal check-in.
- **Don't** use decorative card engravings; the web group engraving is hidden.
- **Don't** replace native Android navigation with the desktop web rail.
