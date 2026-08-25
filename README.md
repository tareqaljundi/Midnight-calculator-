# Third of the Night — Zarqa

A small offline Android app (Kotlin) that calculates Maghrib, Fajr, and the
Islamic midnight/thirds of the night for Zarqa, Jordan — and sends a daily
notification 1 hour before midnight.

## How the times are calculated
- Fixed coordinates for Zarqa: 32.0728° N, 36.0876° E (no GPS/location
  permission needed).
- Fajr angle: 18° below horizon — matches Jordan's Ministry of Awqaf method.
- Maghrib: standard sunset (0.833° below horizon, accounting for refraction).
- Midnight = the exact midpoint in time between today's Maghrib and
  tomorrow's Fajr (not clock midnight — the classical Islamic "middle of the
  night").
- Everything is computed on-device from solar astronomy formulas, so it's
  accurate and automatically adjusts every single day as sunset/dawn shift
  through the year — no internet connection, no hardcoded monthly tables that
  go stale.
- `Prefs.maghribOffsetMin` / `Prefs.fajrOffsetMin` (both default 0) let you
  nudge the calculation by a minute or two if you ever want to match the
  printed Awqaf calendar exactly — small differences of 1-3 minutes between
  independently-computed astronomical times and an official authority's
  published table are normal and expected.

## How the notification stays accurate every day
`AlarmScheduler` doesn't schedule a single repeating daily alarm (which would
drift, since the Islamic midnight time changes by a few minutes every day).
Instead:
1. Every time the alarm fires, it recalculates *tomorrow's* midnight from
   scratch, subtracts `LEAD_TIME_MINUTES` (60, i.e. 1 hour), and schedules
   exactly one new exact alarm for that instant.
2. `BootReceiver` reschedules it after a phone restart (Android clears exact
   alarms on reboot).

The notification text itself still tells you the actual midnight time (e.g.
"Midnight tonight is at 12:47 AM — about an hour from now"), computed from
the stored value at the moment it fires.

So the time notified is always freshly computed for that specific night.

## Building it — no PC required (GitHub Actions, from your phone)
1. On your phone, create a free GitHub account at github.com if you don't have one.
2. Tap **+ → New repository**. Name it anything (e.g. `third-of-the-night`), keep it **Private** or Public, don't add a README, and create it.
3. Open the new repo → **Add file → Upload files**. Upload this whole unzipped folder's contents (or the zip — if it only accepts the zip, see step 4 for a code space that can unzip it).
4. Simplest reliable path: on the repo page, tap **Code → Codespaces → Create codespace on main**. This opens a full browser-based dev environment (works in mobile Chrome).
   - In the Codespace's file explorer, upload `ThirdOfTheNight-Zarqa.zip`.
   - Open the terminal (hamburger menu → Terminal, or swipe up) and run:
     ```
     unzip ThirdOfTheNight-Zarqa.zip -d .
     git add .
     git commit -m "Add app"
     git push
     ```
5. Go to the repo's **Actions** tab. A "Build APK" run starts automatically (or tap **Run workflow** if it didn't). It takes a few minutes.
6. When it finishes (green check), open the run → scroll to **Artifacts** → download `third-of-the-night-zarqa-apk`. It's a zip containing the `.apk`.
7. On your phone, open that zip with your file manager, extract `app-debug.apk`, tap it, and allow "install unknown apps" for your file manager/browser when prompted. Install.

This produces a **debug-signed APK** — perfectly fine to install and use on your own phone, it just isn't signed for Play Store distribution.

## Building it — with a PC (Android Studio)
You need [Android Studio](https://developer.android.com/studio) (free).

1. Unzip the project.
3. Let Gradle sync (first sync downloads the Android Gradle Plugin — needs
   internet).
4. Plug in your phone (with USB debugging on) or use an emulator, then hit
   **Run ▶**.
5. To install without a cable: **Build → Generate Signed Bundle / APK →
   APK**, then copy the resulting `.apk` to your phone and install it
   (you'll need to allow "install unknown apps" for whichever app you copy it
   over with).

## Permissions it asks for
- **Notifications** (Android 13+): required to show the daily alert.
- **Alarms & reminders / "Schedule exact alarms"** (Android 12+): required so
  the notification fires at the precise minute rather than being delayed by
  battery optimization. The app will prompt you to enable this the first
  time you turn notifications on.

No internet, location, or storage permissions are requested — coordinates
are fixed to Amman as you asked.

## Project layout
```
app/src/main/java/com/tariq/midnightcalc/
  PrayerTimeCalculator.kt   - the astronomy (Maghrib/Fajr/midnight/thirds)
  AlarmScheduler.kt         - schedules the next exact alarm
  MidnightAlarmReceiver.kt  - fires the notification, reschedules next night
  BootReceiver.kt           - re-arms the alarm after a reboot
  NotificationHelper.kt     - notification channel + builder
  Prefs.kt                  - tiny SharedPreferences wrapper
  MainActivity.kt           - shows today's times, on/off switch, permissions
```
