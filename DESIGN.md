---
name: Tasko
description: Compact daily task and habit workspace with neutral surfaces and functional color.
colors:
  background: "#F7F8FA"
  surface: "#FFFFFF"
  ink: "#171717"
  muted: "#626262"
  line: "#E3E4E7"
  task: "#294FE4"
  habit: "#5753BF"
  danger: "#B74738"
  primary: "#294FE4"
typography:
  body:
    fontFamily: "DM Sans, sans-serif"
    fontSize: "15px"
    fontWeight: 500
  metadata:
    fontSize: "12px"
    fontWeight: 400
  heading:
    fontSize: "24px"
    fontWeight: 600
rounded:
  card: "13px"
  field: "12px"
  dock: "30px"
spacing:
  gutter: "20px"
  card-gap: "8px"
---
# Tasko design system

Tasko uses a restrained, high-contrast professional interface. The Invenio logistics reference informs surface depth, compact information density, clear typography, and the floating navigation treatment. Tasko's own task and habit workflows define the composition.

## Color and type

Light mode uses white and cool neutral gray. Dark mode uses black, charcoal #171717, and a raised #242424 surface with near-white typography. Cobalt #294FE4 is the primary action color. Active task and habit states use blue and violet respectively, with brighter accessible dark-mode tones. Group colors retain their existing meaning. Red is reserved for destructive and overdue states, and gold for streak milestones.

Use DM Sans across the application including title, metadata, settings, sheets and widget. Use tabular numbers for time, date, progress and streak. Titles have weight 600, supporting labels weight 400 or 500. Preserve text wrapping and usable font scaling.

## Daily layout

Date, search and settings lead the daily Tasks and Habits screens, followed by the week calendar and a 15px/dp progress track divided proportionally by project or habit group, with flat tinted tracks, solid colour fills and adjacent completion count. Keep the project or group selector at the left edge and the Anytime and grouping toggles together at the right edge of the list. The floating dock holds Tasks, Projects, and Habits as icons, with a label on the active destination and a separate circular add action on the right. A bottom fade lets scrolling content pass behind the dock, with sufficient scroll padding for the last item. Long-press capture still offers project or group placement.

Projects is its own screen for browsing and tracking. The list shows each project's icon, colour, name, task completion, and a milestone track of done, current, and behind. Project detail is milestone-first: header, ordered milestones with nested tasks, then project tasks that sit on the project without a milestone.

Task and habit cards use compact neutral panels, rounded corners, a leading completion control and aligned metadata. Tapping a task opens detailed editing, with its editable subtasks immediately under the task title. Subtasks are visually subordinate to their parent without reducing touch targets. The habit week remains a seven-day display with distinct checked, missed, future and unscheduled states.

## Capture and management

A new task starts with its title, then editable subtasks. The property toolbar uses individually labelled accessible icons for date, project, milestone, priority, notes, recurrence, reminders and applicable collaboration options. Habits keep a group control. An active property is visually highlighted. Edit uses the same hierarchy with richer task information and activity. Quick capture gives immediate scheduling feedback when a time is typed. A time alone uses the device's current date unless a prior task date or explicit date applies.

Settings, projects, habit groups, account, progress, onboarding, dialogs, search and widget use the same color, typography, shape and interaction roles. Preserve product truth from PRODUCT.md including offline changes, ownership, shared completion, and actual personal progress.

## Motion and accessibility

Use brief, proportional transitions for navigation, disclosure and progress. Honor reduced motion. Maintain visible focus, accessible control names, readable secondary text, and 44px web / 48dp native touch targets. Keep destructive operations and offline feedback recognizable.
