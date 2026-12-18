---
version: 1
slug: "src-home-tsx"
primary_target: "src/Home.tsx"
related_targets: ["src/Progress.tsx"]
---

# Tasko Group workspace redesign

Mode: Operate. Scope: native Android and responsive web, including daily work, capture, details, groups/settings, search/history, and Progress. Preserve data, offline changes, sharing, reminder actions, and existing filters. Android adapts through native Compose/Material components; desktop web uses persistent navigation and group columns. Keep separate Tasks and Habits with fast switching and a visible compact week calendar.

## Direction contract

**THESIS:** Group workspace makes routines feel organised and completion rewarding, without the oversized dock, headings, or decorative card engravings of the incumbent.

**OWN-WORLD:** Approved Clear blue: cool white and blue-tinted surfaces, readable system sans, fine full card outlines, restrained blue selection, and gold personal-best milestones. Dark mode uses equivalent semantic roles.

**STORY:** Choose a date and work mode, scan group headers and compact cards, complete or check in, then inspect real personal progress. Keep self check-ins distinct from group completion.

**FIRST VIEWPORT:** Compact app bar and date strip above group headers and individual cards; centred avatars and streaks; one add action. Desktop has a fixed navigation rail and responsive group columns. Progress exposes weekly activity and personal-best targets.

**FORM:** Grounded structure 6, Group workspace, seed:03ef9569f6016d49. User approved refined task, habit, and Progress previews in client/.impeccable/mocks/decision/refined-*.html. Code-led implementation; native screenshots are required for Android evidence.

**FINISH:** "unreviewed and undocumented is unfinished; this build ends with the finish review, the verdict, DESIGN.md, and every shipping raster carrying its provenance".

## Behaviour and verification

Use actual completion and check-in data. Respect schedules, reduced motion, large text, touch targets, focus and keyboard access, offline/error/empty states, and owner permissions. Personal-best feedback must be derived from history; do not invent activity, rewards, points, or completion counts. Existing grouped/flat preferences remain independent for Tasks and Habits. User will deploy the server themselves; prepare a matching release and install the phone update in place after backing up.
