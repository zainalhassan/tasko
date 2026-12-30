# Redesign plan: modern card style

## Goal
Make the whole app match the new task and habit cards. The new cards use soft gradients, rounded corners, and a sleek look. The old flat style should go away.

## Scope
- Phase 1: Android app.
- Phase 2: Web client (PWA).
- Keep all data, offline, and accessibility behaviour unchanged.

## Design rules (from the new cards)
1. Surfaces use a soft vertical gradient, not a flat fill.
2. Cards use 24dp corner radius.
3. A thin accent bar on the left shows the project or habit group colour.
4. No project or group text on the card; colour carries the meaning.
5. Shadows stay subtle (2dp or none on small cards).
6. Checkboxes keep their project or group colour.
7. Reduced motion and large text still work.

## Phase 1: Tokens and base surfaces (Android)
- Update `TaskoColors` and `TaskoSize` if needed.
- Add a `softGradient(color)` helper in `designsystem/Theme.kt` or `ProjectTile.kt`.
- Replace flat `colors.card` backgrounds with the gradient in:
  - `groupPaper` (done for cards).
  - `paper()` modifier used by rows and sheets.
  - Settings rows, project rows, habit group rows.
- Remove harsh borders; use 1dp borders at low alpha or none.

## Phase 2: Cards everywhere
- TaskCard and HabitCard already updated.
- Apply the same gradient and radius to:
  - WontDoRow
  - BoardAccordion headers
  - Project rows in Projects screen
  - Habit group rows
  - Milestone rows
- Remove flat white backgrounds where they look out of place.

## Phase 3: Navigation and filters
- Day filter tabs already updated (pill style).
- Apply pill style to other filter rows (project selector, group selector).
- Bottom dock: add subtle gradient to the active pill.
- Keep touch targets at 48dp.

## Phase 4: Forms and sheets
- Inputs use soft gradient or sunken fill with rounded corners.
- Buttons use the existing gradient style (already in web).
- Sheets use the same corner radius and gradient.

## Phase 5: Progress and calendar
- Progress bars keep their colours.
- Calendar day pills use the same rounded style.
- Header progress uses soft gradient.

## Phase 6: Motion and polish
- Keep reduced motion support.
- Add brief fade/slide for card entry where safe.
- Check large text and dark mode.

## Phase 7: Web client
- Update CSS variables and card styles to match.
- Apply gradient backgrounds to cards and panels.
- Update pill tabs and filters.

## Files to touch (Android)
- `ui/designsystem/Theme.kt`
- `ui/designsystem/ProjectTile.kt`
- `ui/DayHome.kt`
- `ui/TaskCardContent.kt`
- `ui/Projects.kt`
- `ui/Progress.kt`
- `ui/ActivityCardParts.kt`
- `ui/Collaboration.kt`

## Acceptance criteria
- Cards look modern with soft gradients and no flat fills.
- No project or group text on cards; colour defines the group.
- All screens use the same corner radius and gradient.
- Dark mode and large text still work.
- Unit tests pass.
- Debug APK installs and runs on the connected device.