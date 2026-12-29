# Interaction contracts

| Action | Expected result |
|---|---|
| Tap title | Open editor with project and milestone above subtasks |
| Tap check | Change personal state once, confirm by touch and update progress |
| Swipe | Follow finger, tick at threshold, commit the configured action on release |
| Cancel or scroll | Release compression without committing |
| Long press row | Lift when reorder is enabled, move neighbours and persist order on drop |
| Long press add | Choose project or habit group |
| Undo | Restore prior state, including partial habit counts |

A shared check can mean waiting for others. Show this explicitly. Only celebrate the last task when the whole current day is complete. A filtered list reaching zero is insufficient.

## Consecutive checks

Only the most recent completion or check-in offers Undo. A later tap replaces the previous message, even if the earlier request finishes last. Starting another action must never cancel a write already in progress. When Undo runs, verify the record still has the expected state. A habit check-in also belongs to the day on which it was made.

The board posts reminder snapshots to a single background worker. Widget and receiver publications keep their synchronous contract. The cache accepts updates in submission order and ignores an older UI snapshot if a newer publication has already run. Board persistence and the offline queue remain independent from that worker.

## Android gesture ownership

Android owns the left and right system gesture insets. A horizontal drag on a card uses the configured action in that direction. An action set to Off must not turn into a date swipe. A horizontal drag in open list space or across the week strip changes the focused date by one day. The expanded month view and habit history page by month. Vertical scrolling and long-press reorder cancel competing row gestures.

Dismiss the active input or picker before closing its sheet. Menus and sheets use their own windows. Back closes the foreground page before acting on its parent. A project detail returns to Projects. Completed tasks and archived habits return to their respective boards. From a root tab, leave Back to Android. Do not maintain a tab history. Predictive Back cancellation restores the original page without committing a navigation change.
