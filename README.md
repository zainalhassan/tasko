# Tasko

A task and habit list for your own network. Use the guest board or sign in to share projects and habit groups. A task can sit on a project, on a milestone of that project, or in Inbox. A habit can sit in a habit group or stand on its own. Categories are a short name and a color.

The phone app is native Android (Kotlin and Jetpack Compose). It talks to the same API as the browser. iOS is phase 2: a fully native app, later.

## Run with Docker

From this directory:

```bash
docker compose up --build
```

Open `http://<this-machine>:8787` on your LAN. The server listens on all interfaces. There is no passphrase. Do not publish that port on the public internet.

Data is stored in the `tasko-data` volume (`/data/tasko.db` inside the container).

## Run without Docker

Node 22 or newer:

```bash
npm install
npm test
npm run build
npm start
```

The app listens on port 8787. For UI work, run `npm run dev` and `npm run dev:client` in two terminals. The Vite dev server proxies `/api` to port 8787.

## Android

[Tasko 2.14.1 for Android](https://github.com/zainalhassan/tasko/releases/tag/v2.14.1) uses Kotlin and Jetpack Compose. Update the server to 2.14.0 or later to sync day-specific reminders and load historical habit progress.

Today groups tasks by project and shows progress for the day. Tap a circle to complete a task. By default, swipe right to reveal Done or Undo. Swipe left for Postpone and Won’t do on tasks, including overdue ones, or Open and Mute reminder on habits. Tap a button to act or swipe back to close. The last task due today earns a completion badge when no overdue tasks remain. Undo applies to the most recent check.

The week strip shows progress for the current tab. Tasks and Habits each count their own items, and Day combines them. A plain date has nothing scheduled. An empty ring means nothing is complete yet. Blue shows partial progress, green means complete and red flags overdue tasks. The selected date uses a white ring. Each habit counts as one item, so one of two check-ins fills half its share.

Open **Day** to see the next activity, a live countdown and a timeline above the agenda. Tap Up next to jump to that activity. The counts below the timeline show what’s past due, upcoming or available anytime on the selected date. Use All, Tasks or Habits to filter the list. Hold a row and drag vertically to preview a new time in 15-minute steps, or tap its time to use the picker. Moving an item sets a personal reminder for that date only. Undo restores the previous time. The Timeline in the gear menu still shows the longer schedule.

Project colours carry through to checkboxes. The milestone appears below the task title and follows Project in the editor. Swipe the week strip or open board space to change days. Android Back leaves Tasko from any main tab.

When a task moves into Completed or Won’t do, the gap closes and the task settles into its section. Collapsed sections stay closed and update their counts. Turn off animations in Android to skip the movement.

Search opens a matching subtask in its parent editor. Upcoming shows the next 30 days. Timeline keeps task names visible as you scroll across dates. Habit history keeps today’s count available offline and offers Retry when earlier check-ins cannot load.

See the [Android design guide](android/DESIGN.md), [sample screens](android/docs/design/SCREENS.md) and [verification notes](android/docs/design/ROADMAP.md).

On first launch, enter the server address, for example `http://192.168.1.10:8787`. Tasko saves it on the device and uses it for the list and the home-screen widget. Cleartext HTTP is allowed so a local server works. To change the address, open Settings and select Server under Connection.

### Debug APK

Install Android SDK platform 35 and build-tools, set `ANDROID_HOME`, then:

```bash
./scripts/build-debug-apk.sh
```

The APK is written to `android/app/build/outputs/apk/debug/app-debug.apk`. GitHub releases also include a debug APK. Use it for testing on a trusted device. The standard Android package is `app.tasko`. The separate design preview uses `app.tasko.preview` and its own data.

### Update the phone

Build and install in place without losing anything on the phone:

```bash
./scripts/update-phone.sh [host:port]
```

The script backs up files and preferences to `backups/` before running `adb install -r`. Keep backups private. They can contain account tokens and unsynced changes. Android requires a matching package name and signing key for an in-place update. If the signature differs, keep the original installation and rebuild with its key. Uninstalling or clearing app data erases local changes.

### Subtasks and quick capture

New Android tasks default to **No date**. The Add sheet starts with the task name and subtasks, followed by an icon-only toolbar for scheduling, grouping, reminders and other properties. Typing a time without a date schedules the task for today.

Tap a task card to open its editor. Subtasks appear immediately below the task name, with completion controls, editable titles, a reorder handle and a remove action. Swipe down to dismiss the editor or use Android Back.

### Navigation and settings

Use the dock to switch between Projects, Tasks, Habits and Day. Tap the calendar icon to expand the week into a month. The gear menu opens Upcoming, Timeline, Activity, Progress and Settings. Search looks through titles and notes. Sharing text to Tasko opens a draft.

- **Profile and account** lets you sign in. To share a project or habit group, open **Projects** or **Habit groups** under Workspace, expand an item you own and enter the other person’s username.
- **Swipe actions** lets you configure each direction. Setting a task aside puts it in the Won’t do section on its day. The equivalent action on a habit mutes that occurrence’s reminder.
- **Notifications and reminders** includes Morning agenda, a daily summary based on the phone’s saved data.

Open a project from the dock to manage its milestones. Deleting a milestone keeps its tasks in the project. When deleting a project or group, you can move its items to Inbox.

### Home-screen widget

Add the resizable **Today** widget and switch between Tasks and Habits. Tap a task to toggle completion or a habit to update its check-in count. The add button opens the corresponding editor. When the server is unavailable, the widget can show saved items with an offline notice.

## iPhone (PWA)

The browser client is a Progressive Web App. Open your Tasko HTTPS URL in Safari on iPhone, then Share → Add to Home Screen. That installs Tasko without the App Store. A fully native iOS app remains later work.

Create an account or sign in from onboarding or Settings. In **Settings → Collaboration**, open a group you own and enter the username of the person you want to share it with. The group appears on their board. Signing in on the web keeps the guest board separate.

## Design

A professional visual system with neutral light and charcoal dark surfaces, DM Sans typography and compact cards. Android and the PWA share the date-led header, segmented group progress, floating task/habit dock, task editor and swipe actions.

## License

MIT. See `LICENSE`.
