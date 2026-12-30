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

The Done button and checkbox share a per-row input marker. Consume it on state change and expire it after one second. The marker is transient UI state. It never enters a task record, the offline queue or a saved instance.

## Gesture feedback

Swipe distance is measured from the initial contact. The threshold is the smaller of 62dp and 22% of row width. Travel stops at the width of the revealed buttons. Tick at the threshold. Release reveals the buttons and a reverse drag of 65% of the threshold closes them. A return inside the threshold, interrupted gesture or second finger cancels the action. Velocity never substitutes for distance.

On supported Android versions, the system Back gesture moves the active browse page toward the opposite edge and scales it down by up to 5.5%. Cancelling returns it to full size. With reduced motion, keep the page still and close immediately on commit.

The last local check for today earns a seal in the Undo message. Require the full roster to have no outstanding task due today or earlier after the change. Future dates and unscheduled tasks do not block it. A shared task still waiting on others does.

## Check fill and press feedback

Fill the circle from its centre during the first 55% of stroke progress. Begin drawing the tick at 28% so its leading edge stays on the fill. Use one reversible progress value for both, including in slow replay. A rapid second tap reverses the paint and cancels the rebound. Keep the model update immediate.

Week dates compress to 94% on press and spring back on release or cancellation. Change the selection background and its text together. Larger project symbols use the same press source as their row. Reduced motion keeps scale at one.

## Moving between task sections

A local check keeps its original slot for 420ms to finish the stroke. Tapping Won’t do starts closing its slot. Both use the same 180ms exit and 280ms entrance. Fade and shrink the old slot while moving down by up to 12dp. Reveal the new slot from just above its resting position. Measure at the full width throughout so the title keeps its line breaks.

A new section reveals its header with the first task. An existing section rolls its count. Respect its expanded preference and leave the viewport under the user’s control. In grouped mode, avoid a second animation for a check that stays in place. With motion disabled, apply the roster change in one step.

Only the presentation tracks the handoff. The model updates immediately. A second toggle invalidates the previous transfer for that ID. Remote updates and shared checks waiting on another person do not start a transfer.
