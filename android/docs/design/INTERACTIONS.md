# Interaction contracts

| Action | Expected result |
|---|---|
| Tap title | Open editor with subtasks under title |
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
