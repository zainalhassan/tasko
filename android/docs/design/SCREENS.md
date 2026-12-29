# Screen hierarchy

**Today** leads with the day and date. Follow with the calendar, segmented progress, filters and grouped rows. Keep project identity adjacent to the task. Give completed work a collapsible section. Keep the last row clear of the dock.

**Capture and edit** share a title-first sheet. Keep inferred schedules visible while typing. Show date, project and the applicable milestone above subtasks. Keep secondary properties in a reachable toolbar. One container owns keyboard insets. Support outside tap, swipe and Back.

**Projects** show milestones in order followed by unassigned project tasks. **Habits** distinguish today's check-in, group completion, missed days and future dates.

**Search, settings and collaboration** reuse the same type and action roles. Report offline and ownership state in text. **Widgets** use native RemoteViews with the same palette and font. Keep widget actions independent of Compose.

## Today details

Show the date once. Put the month toggle next to Search and give the week rail weekday initials, day numbers and schedule marks. A tap on the segmented progress row reveals the project names and individual counts when several groups are present. Keep the total visible while the breakdown is closed.

Group headers sit directly on the canvas. Separate neighbouring rows with an inset rule aligned to their titles. Project colour identifies the section. Use a neutral surface behind the rows. Leave room for the dock at the bottom of the list.

Give quick capture one save action below the property toolbar. Let the sheet fit its contents above the keyboard. Parsed dates, times and priorities appear directly in the editable controls. Keep longer notes and recurrence information visible even when the corresponding controls are offscreen.

## Phone reference

The same six sample tasks are shown on the offline board in both captures. The first row moved up by about 80dp. Two more task titles are visible above the dock.

| Previous grouping | Current grouping |
|---|---|
| ![Earlier board](examples/today-before.png) | ![Today with section headings](examples/today.png) |

[Expanded project progress](examples/breakdown.png) · [Monthly calendar](examples/month.png) · [Quick capture](examples/new-task.png)

| Dark theme | Scheduling in capture |
|---|---|
| ![Dark grouped tasks](examples/today-dark.png) | ![Parsed title and reminder](examples/parsed.png) |

[Completed task](examples/completed-task.png) · [After Undo](examples/restored-task.png) · [Habits](examples/habits.png) · [Projects](examples/projects.png)

## Projects, habits and settings

| Projects | Habits | Settings |
|---|---|---|
| ![Projects](examples/projects.png) | ![Habits](examples/habits.png) | ![Settings](examples/settings.png) |
| ![Projects in dark mode](examples/projects-dark.png) | ![Habits in dark mode](examples/habits-dark.png) | ![Settings in dark mode](examples/settings-dark.png) |

[Milestone selection](examples/milestone.png) · [Unassigned tasks](examples/unassigned.png) · [New project](examples/project-sheet.png) · [Appearance](examples/appearance.png)

## Browsing tasks

Upcoming groups the next 30 days by due date for available tasks and start date for deferred tasks. Overdue and Anytime have separate sections outside the count. Timeline keeps names fixed beside a shared six-week date axis. Dates outside that window retain their text labels.

Search groups tasks and habits, reports offline results and opens the parent editor for a matching subtask. Activity distinguishes a failed request from a successful empty history. A pending note keeps its draft and disables posting a second copy.

[Last task of the day with Undo](examples/day-complete.png)

[Offline search result](examples/search-result.png) · [Parent task and matching subtask](examples/search-editor.png) · [Upcoming](examples/upcoming.png)

| Timeline at opening | After panning forward |
|---|---|
| ![Full titles next to the date axis](examples/timeline.png) | ![The task column stays fixed as dates move](examples/timeline-pan.png) |

## First run and history

The opening sample uses the real completion control. It changes only local display state. The four steps introduce completion, ask for a display name, offer an optional account and let the person select starter projects. Back from registration returns to the account choice. Leaving both projects off skips the project request.

| Welcome | After checking the sample |
|---|---|
| ![Practice a check](examples/welcome.png) | ![Completed example with undo hint](examples/welcome-done.png) |

[Starter projects](examples/starter-projects.png) · [Welcome at large type in the gallery](examples/welcome-large.png) · [Habit history in dark mode](examples/habit-history-dark.png)

Today’s count comes from the local habit. Past dates rely on loaded history. During an outage keep those dates neutral, provide Retry and preserve the ability to check in today. A partial check-in remains distinct from a miss. The current month is the latest browsable month.

## Compact cards and project identity

The same six offline sample tasks on the CPH2841 show four combinations of priority and time. Studio has a milestone, Home uses a second project colour and Inbox keeps the default accent.

| Today | Dark theme | After completing the Studio task |
|---|---|---|
| ![Today with six tasks](examples/compact-today.png) | ![Dark Today](examples/compact-dark.png) | ![Checked Studio task](examples/compact-checked.png) |

| Edit task | Projects |
|---|---|
| ![Studio followed by Design review](examples/compact-edit.png) | ![Raised tiles in Projects](examples/compact-projects.png) |

## Project symbols

The Android 14 gallery compares the same project headers in both themes. The outline leaves the largest readable glyph at 22dp. Tinted fields work well in the larger space on Projects. The solid field repeats the visual weight of a completed check, so it stays in the gallery.

![Outline, tinted and solid project icons in both themes](examples/project-symbols.png)

| Today | Dark theme |
|---|---|
| ![Today with aligned tray and project symbols](examples/outline-light.png) | ![Dark board with brighter project symbols](examples/outline-dark.png) |

| Projects | Dark gallery at 1.6× with reduced motion |
|---|---|
| ![Larger icons with a soft tint](examples/tinted-projects.png) | ![Wrapped task title with flag and time on a separate line](examples/outline-large.png) |

## Task destinations

On the ungrouped daily board, completing the bread task and setting the project timeline aside produces these two sections. Restore returns a set-aside task to the open list. The same sections are available within a project milestone.

| Light | Dark |
|---|---|
| ![Completed and Won’t do sections](examples/transfer-light.png) | ![Completed and Won’t do in dark mode](examples/transfer-dark.png) |
