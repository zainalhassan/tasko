# Tasko Android

The shared [Tasko design system](../DESIGN.md) defines the visual direction. The native implementation uses Compose and Android-appropriate safe areas, accessibility semantics, haptics and animation preferences.

The daily board has a neutral header with date, search and settings. Its calendar and 15dp segmented flat progress track with project- or group-colored fills and an adjacent completion count precede the left-aligned project or group filter and right-aligned Anytime and grouping toggles. A floating dock sits at the bottom over a fading edge, with Tasks, Projects, and Habits as icons, a label on the active destination, and a separate 56dp circular capture button. Its long-press project or group placement is preserved. Projects is its own screen, not a date-board mode: a compact list and a milestone-first project detail.

Task and habit cards use charcoal surfaces in Dark and neutral panels in Light. DM Sans is bundled in the native app and used in the widget. Tapping a task summary opens the edit sheet, which shows its editable subtasks directly below the task title. Capture opens with a title and subtask editor, followed by horizontally reachable icon controls. Keep the week breakdown in habit details.

Quick add parses natural-language scheduling and displays the inferred date/time. Preserve queued offline changes and stable record identities, including milestone writes. Keep settings, projects, habit groups, progress, collaboration, dialogs and account surfaces on the shared type and color roles. System, Light and Dark appearance options retain their existing behavior.

Capture sheets use a single native slide transition and one keyboard-inset owner. Their handle and content share the same surface color, and dismissal uses swipe, outside tap or system Back.
