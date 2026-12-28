# Component catalogue

| Component | States to exercise |
|---|---|
| CheckBox | Open, pressed, checked, partial, segmented, waiting, disabled |
| TaskCard | Plain, overdue, project, subtasks, shared, dragged, completed |
| HabitCard | Single target, partial, achieved, unavailable |
| SwipeCard | At rest, threshold, cancelled, committed |
| HeaderProgress | Empty, partial, multiple groups, complete |
| AnimatedSheet | Opening, keyboard visible, drag, Back, closing |
| IconButton and TextButton | Enabled, pressed, disabled |

Use the real component in debug previews with in-memory sample data. Keep callbacks at the screen boundary. A preview must never send writes to a repository. Preserve one gesture owner and one haptic source per activation.

## Running the gallery

From the android directory, with one test device selected via ANDROID_SERIAL, run

```sh
./gradlew -PgalleryPreview assembleDebug
adb install -r app/build/outputs/apk/debug/app-debug.apk
adb shell am start -n app.tasko.preview/app.tasko.ui.DesignGalleryActivity
```

The preview has its own package. The same gallery is also available in a normal debug install with the component name app.tasko/app.tasko.ui.DesignGalleryActivity. Release builds exclude the activity.

Use the sample task titles to open a sheet, swipe or check the rows and try the two-step walking habit. The dock previews selection independently of the sample list. Scroll down for the controls. Large type sets a 1.6× preview. Slow check stretches the drawn stroke, ring and rebound threefold. Replay starts a new sample check. These settings stay inside the gallery.

## Device examples

These are sample records rendered by the debug gallery on Android. The live board adds calendar and filter controls and moves completed tasks into their section.

| Light | Dark after completion | Large type |
|---|---|---|
| ![Light task list](examples/light.png) | ![All three tasks completed](examples/completed.png) | ![Long title wraps across lines](examples/large-type.png) |

[Edit sheet on a physical phone](examples/edit-sheet.png) shows the shared field at its content height with the keyboard closed.

## Full offline board

To exercise production Today, task capture and editing with a disposable dataset, start with a device that does not have the preview package installed. Select the test device using ANDROID_SERIAL. Run these commands from android.

```sh
./gradlew -PgalleryPreview assembleDebug
python3 docs/design/preview-board.py app/build/outputs/apk/debug/app-debug.apk
```

The script checks the APK package and debug flag, installs app.tasko.preview, writes sample records in that installation only and opens the main activity. The endpoint is a closed loopback port. Offline changes go to the preview's own cache and outbox. Leave this build disconnected from accounts. The script refuses to overwrite an existing preview. Remove only the disposable preview when finished.

The fixture includes projects, subtasks, a priority, a completed task and a two-step habit. Use the same fixture and grouping settings on both sides of a comparison.

## Grouped destinations

- Project rows use the project icon and colour, a count, a percentage and a single progress track. Show the create action in the dock. Provide a labelled create button in the empty state.
- When a project has milestones, keep its unassigned tasks accessible alongside the milestone selector. A project without milestones opens straight to its tasks. The sample Studio project exercises both an active milestone and unassigned work. Home has no milestones.
- Habit rows keep the title, current streak and disclosure arrow together. Allocate a second line only for real metadata, such as partial counts or sharing status. Show a single heading for an ungrouped Inbox.
- Settings groups use inset separators, named rows and one navigation indicator. The selected theme has a check and a radio selection state. Keep descriptive text for settings with an existing value.
- Task, project and milestone editors share the same header and submit action. Preserve the save guard while requests are in flight.
