# Tasko

A single-person task and habit list for your own network. No accounts. Projects hold tasks. A habit can sit in a project or stand on its own. Categories are a short name and a color.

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

This machine did not have an Android SDK, so the debug APK was not built here. The script above is the build.

### Home-screen widget

Add the **Today** widget. It is a real App Widget (`TaskoWidgetProvider`, a list service, and `WidgetClickReceiver`), medium by default (4×2) and resizable.

It shows open tasks due today, then overdue open tasks, then today's habits. A habit row calls `POST /api/habits/:id/done` for the phone's local date and then refreshes. Tapping a task opens Tasko. If the server address is missing, the widget says to set it in the app. The system also refreshes it about every 30 minutes, and the app refreshes it after you change data.

## iOS, phase 2

Not in this repo yet. Phase 2 is a fully native iOS app and a WidgetKit extension for today's habits and tasks. Installing that build needs a Mac, Xcode, and an Apple developer account so the app and the widget extension can be signed.

## Design

One typeface, IBM Plex Sans (SIL Open Font License, see `android/third_party/ibm-plex/OFL.txt`). Light and dark follow the system. One accent, a calm mint. A category is a color dot and a name. Filters are one chip row: project, category, open/done, today/overdue. A new task or habit is one sheet. An empty screen is one sentence and one action.

## License

MIT. See `LICENSE`.
