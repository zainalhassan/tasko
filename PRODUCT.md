# Tasko

<!-- impeccable:product-schema 1 -->

## Platform

adaptive

One shared product with a native Android app and an installable web app. Adapt interactions to each platform while keeping terminology, capabilities, and product behaviour consistent. Android is native, not a web view. A native iOS app is a future possibility, not a shipped capability.

## Users

Tasko primarily serves its owner and the people they choose to share with. They manage daily tasks and recurring habits, including personal routines and work coordinated with other people.

## Product Purpose

Help people capture what needs doing, follow daily routines, and understand their own and their collaborators' progress. Success means everyday actions are quick, progress is understandable, and managing the system does not become another task.

## Operating Context

- Android and web use the same self-hosted API. The server is configured by its owner; connectivity can be intermittent.
- The Android app is used on a real phone, with reminders, swipe actions, and a home-screen widget as additional entry points.
- Android queues supported changes locally and syncs them when the server becomes reachable. Preserve queued work and distinguish pending or offline states from confirmed server results.
- People can use a guest board or sign in for collaboration. Signing in and signing out must preserve the intended separation between guest and account data.
- The owner manages server deployments. Phone updates must preserve app data, account state, preferences, and queued changes.

## Capabilities and Constraints

- Tasks and habits are distinct kinds of work. Tasks belong to projects; habits belong to habit groups. Each has an independently saved grouped or flat-list preference.
- A task can sit on a project, on a milestone of that project, or in Inbox. Inbox holds unfiled items. All is a view across projects or habit groups. Neither is an editable user-created project or group.
- Project and habit-group management live in Settings. Names, icons, colours, ordering, sharing, and deletion belong in Manage projects and Manage habit groups.
- Projects contain milestones for tracking. Milestone create, rename, due date, reorder, and delete live on the project screen. A milestone is complete when it has at least one task and every task on it is done or won’t-do. Behind means the due date has passed and the milestone is not complete.
- Project and group owners control editing and membership. Projects and groups shared with a user must clearly communicate owner-only controls. People who can use a shared project can add tasks to its milestones.
- Tasks support scheduling, priorities, reminders, completion, subtasks, and setting work aside. Habits support recurring schedules, reminders, check-ins, history, streaks, and archiving.
- Shared completion can mean Anyone, Everyone, or Each of us. A person's check-in and the group's completion are different facts; never show a completed state merely because that person has checked in when everyone is required.
- Habit streaks and leaderboards represent personal progress. Keep the user's own streak distinct from collaborators' streaks and the group's completion state.
- Deleting a project or habit group must make the consequences explicit and offer the existing choice to keep its items in Inbox or delete them with it. Deleting a milestone leaves its tasks on the project.
- Preserve existing records, saved preferences, and offline changes during improvements and updates. Updating the phone in place is the established workflow; uninstalling or clearing app data is not an update strategy.
- Server and clients may update at different times. New persisted fields require compatible server support and a migration that preserves existing data.

## Brand Commitments

- The product name is Tasko.
- Use direct, familiar language grounded in the user's work: Tasks, Projects, Habits, habit groups, milestones, Inbox, check-in, streak, and sharing.
- Preserve the established product identity during refinements. A request to simplify or align one surface is not permission to redesign unrelated screens or replace product copy.

## Evidence on Hand

- `README.md` documents the product, self-hosted server, Android app, PWA, update workflow, reminders, widget, and collaboration.
- `client/src/` contains the React web app and its current UI behaviour.
- `android/app/src/main/` contains the native Android app, widget, reminders, and local data handling.
- `server/src/` and `server/test/` provide the shared API, persistence rules, and integration tests.
- `shared/` contains scheduling rules and icon catalogues used across the product.
- The owner has reviewed the working Android app on their phone and confirmed the priorities recorded here.

## Product Principles

1. Make everyday capture and completion quick; keep management out of the way of daily work.
2. Provide one understandable place for each management job rather than parallel settings flows.
3. Make personal progress, shared participation, and group completion unambiguous.
4. Preserve user data and offline work through edits, failures, and upgrades.
5. Keep Android and web coherent while respecting their native interaction patterns.

## Accessibility & Inclusion

- Everyday actions and settings must be accessible without relying on precise gestures or dragging. Reordering needs explicit move controls.
- Give icons, colours, status indicators, and controls meaningful labels. Colour alone must not carry essential meaning.
- Support screen readers, visible focus and keyboard use on web, readable text, adequate touch targets, and reduced-motion preferences.
- Keep loading, offline, validation, and failure states understandable, with a way to recover where available.
- No specific certification target or additional user-specific accessibility requirement has been established.

## Open Decisions

- Expansion beyond the owner and their chosen collaborators is not part of the confirmed audience brief.
- Native iOS scope and timing remain undecided.
