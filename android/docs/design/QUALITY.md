# Android review checklist

Build with ./gradlew assembleDebug assembleRelease testDebugUnitTest from android. Review a separate preview install with sample data. Use the same device, refresh rate, theme and font size for before and after captures.

1. Record the date switch, completion and undo, swipe cancellation and sheet dismissal. Replay slowly to spot jumps.
2. Toggle several different rows quickly. Scroll during completion. Verify stable IDs and one change per activation.
3. Check a recurring task, a shared task awaiting others, a two-step habit and an offline edit followed by sync.
4. Inspect light and dark modes, large text, reduced motion, TalkBack, keyboard and Back.
5. Reset adb shell dumpsys gfxinfo PACKAGE reset before a repeated interaction, then collect adb shell dumpsys gfxinfo PACKAGE framestats. Compare p50, p95, p99 and missed deadlines on the same build type. Use a release build for performance claims.
6. Check widget refresh, reminder delivery and no replay of celebrations after relaunch.

Record device, build, scenario and gaps in the roadmap. A successful build alone does not establish smoothness.

## Fast checks

Run `python3 android/docs/design/check.py` from the repository root. It checks default text contrast against both backgrounds, widget palette parity, documentation links and daily screen timing references. These checks cover default colours only. Test custom colours and tinted backgrounds on device.

Run `./gradlew testDebugUnitTest` from `android` for the gesture, day completion, schedule and search rules. Verify the following separately on a sample board.

- Flick the first row a short distance, then drag past the threshold and reverse before release. The count should stay unchanged. A full right swipe should reveal Done without changing the count. Tap Done to add exactly one.
- Finish the remaining tasks. Verify the seal and Undo, then relaunch and check that the seal stays quiet.
- Search for “charts” offline. Open the match and verify that “Prepare slides for the design review” appears with its two subtasks.
- Start Back on Upcoming, cancel halfway and check the scroll position. Complete Back and verify the original board is still selected.

Pass `--schedule` after the APK path to `preview-board.py` to add a project brief starting tomorrow and a planting task starting in 50 days. Upcoming should report six scheduled tasks. Timeline should list seven open tasks and show no bar for the planting task. Drag across the space immediately above a bar, then across a bar. Both gestures should pan the date axis while titles stay still.

## Release preview measurements

Build the debug fixture with `./gradlew -PgalleryPreview assembleDebug` and copy its APK outside the build directory. Build the non-debuggable preview with `./gradlew -PbenchmarkPreview assembleRelease`. This opt-in property sets the isolated preview ID and uses the local debug signing key. Keep this APK for measurements only. A regular release build remains unsigned.

Seed the isolated debug APK using [the preview script](preview-board.py). The optional flags `--setup` and `--dark` cover onboarding and appearance. For timings, use the default board. Force-stop only `app.tasko.preview`, then update it with the benchmark APK using `adb install -r`. Both APKs must have the preview package ID and matching signatures. Confirm the sample Inbox task is visible before interacting.

For each pass, reset gfxinfo for the preview, toggle the Inbox check four times with an 850ms pause after each input command, then read gfxinfo. Check the foreground package before each input. Discard one warm-up pass and record three passes. Verify the count returns to one of six. Compare the same phone and board in both builds. Do not use a production account for this test.

## Compact board fixture

Add `--cards` to the preview command for a warm Studio briefcase and a green Home icon. Review the project timeline has both a flag and a reminder, bread has only a reminder, the train has only a flag and library books have neither. Open the Studio task and check that Design review follows Studio. Switch to Inbox, reopen the editor and verify the milestone is gone. Repeat in dark mode using `--dark`. The component gallery includes a pale project colour and a long task title.

## Task transfers

Add `--transfers --cards` to the isolated preview command. This disables grouping, opens both sections and sets the left swipe to Won’t do in the sample installation. Check bread and swipe the timeline task left, then tap Won’t do. Verify Completed shows two and Won’t do shows one. Collapse both sections, repeat with two other rows and confirm the headers remain collapsed. Check and immediately uncheck the last row. Verify it stays open. Repeat with Android animations disabled before launch. Check default grouping separately, including the last item of a project.
