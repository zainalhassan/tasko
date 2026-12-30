# Android rollout

## Android 2.14.0 · Day view and weekly progress

The week strip uses progress rings for Tasks, Habits and the combined Day tab. The board cache stores historical habit counts and personal times by date. Overdue and Completed share the same accordion header.

On the Android emulator, the gallery showed the ring states in light and dark themes, including large text with reduced motion. On an offline sample board, dragging a task from 13:30 to 15:30 updated its position and queued the selected date and time for sync. Check TalkBack, physical haptics and background reminder delivery on a device.

## Swipe buttons

On an Android 14 emulator with synthetic data, swiping revealed buttons without changing the completion count. Tapping Done increased it once. The offline board offered Undo after postponing an overdue task and after setting a task aside. The gallery covered both themes, 1.6× text, reduced motion, Back, short drags and reverse swipes. Physical haptics and TalkBack still need device checks.

## Android 2.13.0 · task transitions and project symbols

Completed and Won’t do now share a [row transition](MOTION.md#moving-between-task-sections). Project details separate set-aside tasks from open tasks and offer Restore. In the [sample board](SCREENS.md#task-destinations) on Android 14, a check and a left swipe produced two completed tasks and one set-aside task. Repeating both with the sections closed updated the counts to three and two without expanding either. Rapidly checking and unchecking the last open task kept it in place. The dark theme with system animations disabled reached the same final state.

The [icon comparison](SCREENS.md#project-symbols) uses real group headings. Compact views use outlines and Projects uses a softly tinted backing. The tray identifies Inbox in the board, filter, progress details and editor. Week dates and project rows respond to touch. Completion fills from the centre before the tick finishes drawing.

**Checked on an Android 14 emulator.** The six offline tasks fit on Today in both themes. The Studio filter showed two tasks. The expanded progress totals matched the groups. A short card swipe left the count unchanged. A rapid check and uncheck returned the total to one of six. The gallery covered slow replay, reduced motion and 1.6× text. These checks used synthetic data. The Android release uses version code 44.

**Still open.** Check physical feedback and frame timing on a phone. Verify TalkBack, 200% type on a narrow device and interrupted transitions. Further design candidates include continuous day dragging, an editor transition that preserves the row position, faster capture and milestone reordering. Keep these separate from the 2.12.0 release.

## Android 2.12.0 · compact cards and gestures

**Implemented.** Project colours now carry through to checks and raised icon tiles. Task cards pair the flag with the reminder on the right and show the assigned milestone below the title. In the editor the milestone follows its project. See [phone examples](SCREENS.md#compact-cards-and-project-identity) and [gesture rules](INTERACTIONS.md#android-gesture-ownership).

**Verified on the CPH2841 with offline samples.** All six cards fit above the dock in light and dark mode. A short right swipe left the count unchanged. A full swipe completed the task and a left swipe opened its editor. Swiping the calendar advanced one day and swiping open space returned to Today. Back from the milestone picker preserved the editor. Moving the task to Inbox cleared its milestone in the visible list and saved roster. An edge swipe returned from Studio to Projects. Back from all three root tabs left the preview, including a right-edge swipe beside a task on Today.

**Still to check.** Verify predictive Back cancellation, three-button navigation, TalkBack order, large text on narrow screens, perceived haptic strength and long-press reorder during scrolling. Test milestone reassignment with another account and offline replay. The online, widget and large-board checks below remain open.


## Baseline

The original debug build passed. Source review found two spring families, a checkbox reacting to remote state, IBM Plex in production despite DM Sans in the brief and repeated task metadata dividers. No comparable live before recording was captured.

## Implemented

- Shared DM Sans typography, light and dark palettes, named springs and a single completion control. The previous Mochy definitions have been retired.
- Today heading, compact progress, grouped row corners, aligned metadata, a sliding dock and local check feedback. The live board defers removal of a newly completed row while the model changes immediately.
- Shared controls and type updates reach capture, details, projects, habits, search, settings, collaboration, progress and widgets. Existing data and navigation contracts remain in place.
- Debug gallery with local task and habit fixtures, replay, slow checks, large type, reduced motion and theme controls. See [gallery instructions](COMPONENTS.md).

- Distance-based row gestures, a final-day seal with Undo and shared Back handling for browse pages.
- Search, Upcoming, Activity and Timeline now live in `BrowsePages.kt`. Date grouping and editor lookup are tested independently of Compose.

## Device evidence

On 28 December 2026 the separate debug gallery ran on a CPH2841. Two task checks moved the displayed count from 1 of 3 to 3 of 3. The walking habit moved from 1/2 to 2/2. Removing a check with reduced motion selected returned the count to 2 of 3. At 1.6× type the longer title wrapped and both lines showed their strike. The initial sheet test exposed a single-line field filling the available height. The first light preview also showed low-contrast status icons.

An initial debug sample across task checks, habit completion, theme switching and sheet navigation reported 124 frames, 5 janky frames, 8ms median and 36ms at p95. This mixed sample includes first-use work. It cannot establish production smoothness or an improvement over the baseline.

## Remaining verification

- Test the live board against a disposable account, including rapid toggles, offline replay, failed writes, shared check-ins and recurrence. The gallery exercises components independently of data and list removal.
- Check account setup, collaboration, online habit history, notifications and launcher widgets. Review TalkBack, large type, keyboard dismissal and custom project colour contrast across the full app.
- Compare repeated runs of the same scripted flow in signed release builds. Separate warm-up from steady scrolling. Record video only on a dedicated test device.

## Follow-up checks on the same phone

The field now measures its content with a 56dp minimum. The activity and modal window set their own system icon contrast. Both changes were verified in light mode. A slow 130px swipe over 1.1s left the preview unchanged. A faster 230px gesture over 440ms committed, as did a full swipe. Material dismissal considers release velocity alongside distance. The later distance-based gesture addresses this behaviour.

Five alternating task taps were sampled before and after moving progress painting from layout to Canvas. The earlier debug run had 5 janky frames of 84 with p95 of 23ms. The final run had 7 of 100 with p95 of 22ms. These short runs do not demonstrate a consistent speed improvement. Profile the full flow before claiming one. The preview package was removed after testing.

## Full-board follow-up

The isolated preview exercised the main activity with a synthetic local board. Both themes, grouped and ungrouped completion, the calendar, project breakdown, navigation, capture and Undo were checked on the same CPH2841. The offline queue recorded two separate task completions followed by Undo for only the second. A two-step habit returned from 2 to 1. A captured task retained its title and 16:00 time after force-stop and relaunch. The preview was removed afterward. [See the screen comparisons](SCREENS.md#phone-reference).

Four taps on the single Inbox task with about 850ms between commands gave these debug gfxinfo samples. The original sample and layout sample used the same test install. The final sample used a fresh install with the same board.

| Build | Janky frames | Median | p95 | p99 |
|---|---:|---:|---:|---:|
| Before board changes | 12/183 | 6ms | 31ms | 97ms |
| Layout changes | 15/173 | 6ms | 40ms | 93ms |
| Background reminder publication and latest Undo | 4/193 | 8ms | 19ms | 85ms |

These are single runs with different warm-up histories. They do not isolate causality. Slow outliers remain. Before a production release, measure multiple runs in a signed release build, verify reminder delivery through process death and widget updates, and exercise server sync, collaboration, recurrence and TalkBack. This run preceded the Android unit tests. Debug and unsigned release assembly, release lint and the design checks passed.

## Secondary screens

Verified on the CPH2841 with the disposable preview package. Checked project lists, habit lists and settings in light and dark themes. Selected a milestone, completed its task, reversed the completion and switched to unassigned tasks. The outbox contained the matching check and undo for the same ID. Theme selection retained the project and the unassigned view. Expanded and collapsed a habit offline. Confirmed that the project editor shows one save action and keeps the typed name when the server is unavailable. Project creation requires a reachable server. Successful online creation and history loading remain untested.

The updated debug and unsigned release builds passed, including release lint. This run also preceded the Android unit tests. The preview package was removed and the primary installation was left in place. See [reference screens](SCREENS.md#projects-habits-and-settings).

## Completion and browsing

The new row gesture replaces velocity-based dismissal. On the CPH2841 a 235px gesture over 70ms left the count at one of six. A 600px gesture over 350ms changed it to two. Completing the remaining rows displayed the day seal with Undo. These distances describe this test phone. The implementation uses density and measured row width.

In a fresh isolated installation with the optional schedule sample, Upcoming reported six and Timeline listed seven. The out-of-range task retained its actual date. A left-edge Back gesture from Upcoming restored Today. An offline search for “charts” opened the slide task with both subtasks. Activity offered Retry, and Progress switched from This week to All time. Online history, live posting, predictive Back cancellation and physical haptic quality still need review.

A swipe just above the date bar originally opened the library task. After expanding the scroll surface to full row height, repeating the same 715px drag over 670ms panned the dates. A reverse drag across a bar brought the dates back. All seven sample titles fit in the fixed column. See the [phone comparison](SCREENS.md#browsing-tasks).

On Android API 37, a system Back swipe from Timeline returned to Today. The mid-gesture capture showed the system arrow without visible page travel. Verify interactive progress events and cancellation on another device. The disposable preview was removed and the primary package remained installed.

The final debug and unsigned release builds passed. Seven Android unit tests and four design checks passed. Release lint reported 0 errors and 62 warnings. Review those warnings and run signed release performance checks before distribution.

## Setup, history and performance

On the CPH2841, checking the welcome example left the six saved sample tasks unchanged. With the keyboard up, Continue remained visible. Back from registration restored the account choice. Skipping the account and deselecting both projects opened the existing sample board offline. The gallery also showed the finished welcome example in dark mode at 1.6× font scale with reduced motion. The offline calendar displayed the local check count and Retry. Completing a two-step habit from the calendar updated the streak and day marker. [See the captures](SCREENS.md#first-run-and-history).

The sharing panel now retains edits made to the invite field while a request is pending. The widget exposes the row title, status, subtask counts and metadata together. These changes still need a live collaboration account and launcher review. No invitation was sent.

### Repeated release preview checks

Both APKs used the non-debuggable release variant with a local test signature and the isolated preview ID. Each run used four alternating taps on the same Inbox task on the offline sample board. Exclude the first warm-up run from each set. The final build caches progress bands and reuses the existing filtered habit list. See [the measurement procedure](QUALITY.md#release-preview-measurements).

| Build | Run | Janky frames | Median | p95 | p99 |
|---|---:|---:|---:|---:|---:|
| Before | 1 | 4/192 | 6ms | 12ms | 29ms |
| Before | 2 | 4/195 | 6ms | 11ms | 34ms |
| Before | 3 | 4/196 | 6ms | 11ms | 25ms |
| Updated | 1 | 4/196 | 7ms | 11ms | 40ms |
| Updated | 2 | 6/200 | 6ms | 12ms | 30ms |
| Updated | 3 | 4/196 | 7ms | 11ms | 32ms |

Janky frames went from 12/583 (2.06%) to 14/592 (2.36%). These samples show no clear improvement. Investigate long frames with a trace of local persistence, widget refresh and layout before changing write ordering. Repeat with a large board and online sync. The preview was removed after testing. The main installation remained in place.

The standard debug and unsigned release APKs built successfully. Nine unit tests and four design checks passed. Release lint reported zero errors and 62 warnings.

## Android 2.11.0

The redesign was installed over the existing Android app in an in-place test before the release version bump. The signing certificates matched. The installed APK matched the build, and the saved board and preferences matched their pre-update checksums before launch. Tasko then opened successfully. The test used version code 41. Release 2.11.0 uses version code 42.

The GitHub asset follows the existing debug APK distribution process. The preview and benchmark packages are for isolated tests only. Online collaboration, launcher behaviour, full TalkBack traversal and predictive Back cancellation remain open checks.

## Compact card performance

On the CPH2841, the [release preview procedure](QUALITY.md#release-preview-measurements) returned the board to one of six after four toggles per pass. After warm-up the runs recorded 4/196, 4/195 and 4/196 janky frames. The respective p95 times were 12, 11 and 10ms, with p99 at 36, 28 and 29ms. The total was 12/587 (2.04%) compared with 14/592 (2.36%) previously. A difference of two frames is too small to establish a speed improvement. The disposable preview was removed. The main app remained installed.

Debug and unsigned release builds passed, along with 13 unit tests and four design checks. Release lint reported zero errors and 62 warnings.
