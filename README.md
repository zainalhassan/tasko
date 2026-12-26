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

The Android project in `android/` is a normal Gradle app. The UI is native. It is not a web view.

On first launch, enter the server address, for example `http://192.168.1.10:8787`. Tasko saves it on the device and uses it for the list and the home-screen widget. Cleartext HTTP is allowed so a local server works. Change the address later under Manage.

### Debug APK

Install Android SDK platform 35 and build-tools, set `ANDROID_HOME`, then:

```bash
./scripts/build-debug-apk.sh
```

The APK is written to `android/app/build/outputs/apk/debug/app-debug.apk`. Install it with `adb install -r` that file.

### Update the phone

Build and install in place without losing anything on the phone:

```bash
./scripts/update-phone.sh [host:port]
```

It backs up the app's files and preferences to `backups/`, then runs `adb install -r`. An in-place install keeps the saved server address, the account token, and any queued offline changes as long as the package name and the debug signing key stay the same, which they do for every local build. Never run `adb uninstall` or clear the app's data to install a build; that is what erases it. Raise `versionCode` in `android/app/build.gradle.kts` for each new build, because Android refuses to install an older code over a newer one.

### Subtasks and quick capture

New Android tasks default to **No date**. The Add sheet starts with the task name and subtasks, followed by an icon-only toolbar for scheduling, grouping, reminders and other properties. Typing a time without a date schedules the task for today.

Tap a task card to open its editor. Subtasks appear immediately below the task name, with completion controls, editable titles, a reorder handle and a remove action. Swipe down to dismiss the editor or use Android Back.

### Home-screen widget

Add the **Today** widget. It is a real App Widget (`TaskoWidgetProvider`, a list service, and `WidgetClickReceiver`), medium by default (4×2) and resizable.

**Upcoming**, **Timeline**, and **Activity** live under the top-right settings menu with Archived and Settings. The week strip can expand to a month calendar while the task and habit list stays visible below. The bottom dock switches between Tasks, Projects, and Habits with icons, showing a label on the active destination, plus a separate circular Add button. The header includes a segmented progress bar whose slices match each project's or habit group's color and size. Checkboxes use the project or group color. Settings → Manage projects and Settings → Manage habit groups are where you create, rename, choose icons and colours, reorder, share, and delete. The Projects tab is for browsing and tracking: each project shows a milestone track, and a project screen lists milestones with their tasks. Milestone create, rename, due date, reorder, and delete live on that project screen. Move up/down buttons work without dragging; deleting a project or group lets you keep items in Inbox; deleting a milestone leaves its tasks on the project. Settings → Reminders has a **Morning agenda** toggle and time, which posts one daily summary of today's tasks and habits from the copy on the phone. Reminder notifications offer Done, one Postpone, and Won't do (sets a task aside or mutes a habit’s reminder for that occurrence).

Search sits next to the ⋮ menu and looks through task and habit titles and notes. Tasko also accepts Android's share and process-text actions, so sharing text from any app opens a new task with that text ready to edit. Swipe settings apply to tasks and habits; both directions can be Done, Won't do (Mute reminder on habits), Open, or Off. A task set aside waits under a "Won't do" section on its day, where a tap restores it.

It shows open tasks due today, then overdue open tasks, then today's habits. A habit row calls `POST /api/habits/:id/done` for the phone's local date and then refreshes. Tapping a task opens Tasko. If the server address is missing, the widget says to set it in the app. The system also refreshes it about every 30 minutes, and the app refreshes it after you change data.

## iPhone (PWA)

The browser client is a Progressive Web App. Open your Tasko HTTPS URL in Safari on iPhone, then Share → Add to Home Screen. That installs Tasko without the App Store. A fully native iOS app remains later work.

Create an account or sign in from onboarding or Settings. In **Settings → Collaboration**, open a group you own and enter the username of the person you want to share it with. The group appears on their board. Signing in on the web keeps the guest board separate.

## Design

A professional visual system with neutral light and charcoal dark surfaces, DM Sans typography and compact cards. Android and the PWA share the date-led header, segmented group progress, floating task/habit dock, task editor and swipe actions.

## License

MIT. See `LICENSE`.
