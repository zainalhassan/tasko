# Tasko for Android

## Direction

The day is a single rounded canvas floating over a quiet colored base. The date is the screen title. Title, group identity and completion define compact agenda cards, and the week rail sits at the bottom of the canvas where it can rise into a full month. Daily work has the center of the screen. The shell's three controls open personal progress, switch between Tasks and Habits, and capture a new entry.

The date and its small search and menu control share a single header. The group filter, grouping preference, anytime toggle and segmented progress belong to one rounded toolbar. Its count expands the detailed group totals. The bottom action rail connects the mode selector, progress and capture in a single surface. The offline message, overdue section, completed and set-aside work, shared participation and reminders retain their actual meanings.

## Appearance

| Role | Light | AMOLED dark |
| --- | --- | --- |
| Background | #FAF9F8 | #000000 |
| Surface | #FFFFFF | #141416 |
| Work cards | #F1F0EF | #19191C |
| Field | #EDEBEF | #232326 |
| Text | #19181B | #F7F6F4 |
| Secondary text | #605D66 | #B8B6BE |
| Task action | #242227 | #F4F1ED |
| Habit action | #705393 | #D3BBF4 |
| Danger | #AE403C | #FFADA4 |

The exposed base uses blush, lavender and blue in Light, with deep tinted counterparts in Dark. The canvas, capture sheet, dock and selected option treatments derive their tones from this same palette, subtly following the animated Tasks/Habits accent. Group colors identify real groups. System, Light and AMOLED preferences control theme selection.

Switzer shapes the date as two lines with 27sp month and day and a 34sp weekday. The compact agenda uses a 17sp title with group identity in a small tinted capsule beneath it. The 48dp completion control sits at the leading edge. Reminder time and priority sit at the trailing edge. The usual card height is 66dp, with room to grow for long titles or shared participation. Habit streak and check-in metadata stay readable within the same layout. Rounded 18dp agenda cards and a 32dp canvas edge define the surface geometry.

## Motion

The capture control compresses under touch. Opening a native capture sheet retracts the day canvas on a damped spring while its top corners round and the underlying base becomes visible. Capture headings transition between sections. Cards acknowledge presses and use tonal expansion. The mode indicator and selected calendar date settle with damped springs, while navigation and reveals share the same decelerating easing and tempo. New entries open as a compact sheet with a task or habit name field and a clear Add action. Date, group, priority and reminder shortcuts sit immediately below the field. More options expands the other entry settings in place. Selecting a date, group or priority returns to the entry sheet. Time, group, reminders and other options remain editable, with parsing and persistence driven by the existing composer.

Calendar pull opens upward from the bottom, and the calendar grows around its lower anchor. Day changes use a consistent directional date transition, paired with shorter agenda motion. Completion and item placement retain animated progress feedback. All authored movement respects Android reduced motion.

## Scope

The product remains an offline-capable daily task and habit manager. The layout serves existing data, actions and native Android accessibility. Web keeps its own existing design specification.
