# Motion

| Spring | Damping ratio | Stiffness | Use |
|---|---:|---:|---|
| Press | .90 | 1200 | Compress on contact |
| Release | .65 | 650 | Return on lift |
| Settle | .85 | 450 | Rows and progress |
| Surface | .82 | 380 | Reveals |
| Celebrate | .55 | 550 | Local completion |
| Navigation | .95 | 420 | Page travel |

Use 110ms for feedback, 200ms for colour changes, 280ms for entrances and 180ms for exits. Position and scale should retarget from the current value. Clamp progress to its bounds. Leave sheet travel to Material. Never wait for a spring before saving.

Draw the short stroke of the check first, then the long stroke. Let one ring dissipate as the control rebounds. Keep completed items legible. Undo cancels the ring. Restoring state, scrolling an item into view and receiving remote changes must stay quiet.

## Timing details

For Today and project tasks, the state update happens immediately. Keep the original row key in the list for 420ms while drawing the check. Then let the list settle around the gap. Reopening during this window invalidates the earlier removal. Skip the hold when motion is reduced. The expanding ring runs for up to 480ms. The streak highlight lasts 760ms and requires a local check-in.

Swipes and taps share a per-row input marker. Consume it on state change and expire it after one second. The marker is transient UI state. It never enters a task record, the offline queue or a saved instance.

## Gesture feedback

Swipe distance is measured from the initial contact. The threshold is the smaller of 112dp and 40% of row width. Travel beyond that point meets increasing resistance. Give a tick when the row crosses the threshold and confirm on release. A return inside the threshold, interrupted gesture or second finger cancels the action. Velocity never substitutes for distance.

On supported Android versions, the system Back gesture moves the active browse page toward the opposite edge and scales it down by up to 5.5%. Cancelling returns it to full size. With reduced motion, keep the page still and close immediately on commit.

The last local check for today earns a seal in the Undo message. Require the full roster to have no outstanding task due today or earlier after the change. Future dates and unscheduled tasks do not block it. A shared task still waiting on others does.
