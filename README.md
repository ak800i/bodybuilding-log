# Bodybuilding Log

An Android workout log that does everything
[Bodybuilding Workout Log](https://play.google.com/store/apps/details?id=zev.bodybuilding_log)
(`zev.bodybuilding_log`) does. It imports that app's data, and adds in-depth
statistics and analytics on top. No ads, no account, everything stays on the phone.

**[Download the latest APK](https://github.com/ak800i/bodybuilding-log/releases/latest)**
(Android 8.0+). Open the downloaded file on your phone and allow installing from
that source. New releases install over old ones and keep your data.

<p>
  <img src="docs/screenshots/home.png" width="200" alt="Home">
  <img src="docs/screenshots/workout.png" width="200" alt="Logging a set">
  <img src="docs/screenshots/stats.png" width="200" alt="Statistics">
  <img src="docs/screenshots/stats-charts.png" width="200" alt="Statistics charts">
  <img src="docs/screenshots/exercise-progress.png" width="200" alt="Exercise progress">
  <img src="docs/screenshots/dark.png" width="200" alt="Dark theme">
</p>

## Moving over from Bodybuilding Workout Log

1. In the original app, tap **Export** on its home screen. Then pick one of these and choose a folder, for example Downloads:
   - **Backup for later restoration** writes **`bbworkoutlog.db`**. This is the recommended option: it is encrypted and holds everything, including routines, supersets, comments, difficulty, rest times and measurements.
   - **Export to CSV** writes **`bodybuilding_log.csv`**, which holds sets only.

   A plain copy of the original's SQLite database also works.
2. If the file was saved on another device, copy it to this phone.
3. In this app, open **Import / Export → Import file** and pick the file.
4. Check the preview: workouts, sets, exercises, routines, measurements and the date range.
5. Choose **Merge** (keeps existing data and skips duplicate workouts) or **Replace**.

## Features

**Same as the original**
- Exercises grouped by colour-coded body part. Popular exercises and sample routines are available in one tap.
- Routines:
  - rest time and comment per exercise;
  - supersets;
  - reorder exercises;
  - "reuse rest from last workout".
- Workout screen:
  - `2/5 #3 Exercise` titles;
  - weight and reps are pre-filled from your last session. **Weight** (or **Added weight**) appears above **Reps**, including in the set editor in History;
  - best 1RM and exercise history ("Heaviest only" and "Same routine" filters). **This workout** and each **History** card show the last set first;
  - difficulty 1–5 (none = warm-up) and per-set notes;
  - Save set, Save & next, and superset rotation;
  - replace an exercise, delete the last set, workout overview, and a %-of-1RM and plate calculator.
- Rest timer:
  - six presets plus a custom value, with a smart suggestion;
  - notification with sound, vibration and auto-continue;
  - the actual rest taken is stored with the set.
- Keep screen on, and show over the lock screen.
- Finish summary: time, weight moved, weight per minute, all-time and past-year records. Share it or save the workout as a routine.
- History as a list and a calendar. Edit date, time, title or any set; delete workouts.
- In **History → workout → Edit**, use an exercise's menu to **Replace exercise** or move it up/down. A set's menu can move it up/down or **Change exercise for this set**. These edits save immediately and retain logged values, notes and timestamps; routine templates and other workouts are unchanged.
- The workout keyboard opens when you tap an input, not when you return from choosing a rest duration or switch back to the app.
- Measurements: weight, body fat, shoulders, chest, waist, hips and neck, plus left/right biceps, forearms, thighs and calves.
- Settings: 1RM formula (O'Conner, Brzycki, Lander), exclude warm-ups from statistics, rest presets, sounds, and how many recent workouts to show.
- CSV export in the original's layout, and full backup and restore.

**Better than the original**
- **Routine order:** Open **Routines** and use the sort button at the top right. In **Custom**, drag a routine by its handle, or use **Move up / Move down** in its menu. **Last used** puts the most recently completed workouts' routines first, with unused routines last. Switching back restores your custom order. **Start workout** follows the same selection.
- **Statistics tab:**
  - pick a period (4 weeks, 3 months, 6 months, 1 year or all time); every total is compared with the previous period;
  - weekly or monthly workouts, volume, sets and time;
  - consistency heatmap with current and longest streak;
  - muscle-group balance;
  - workout duration per routine (range, each workout and average) on a shared scale;
  - day-of-week and time-of-day habits;
  - most-trained exercises;
  - trends in duration, volume, density and sets;
  - recent PRs and strongest lifts.
- **Routine stats** (insights button on each routine in *Start workout*, or *Statistics* in a routine's menu):
  - workout duration: average, median, shortest, longest and last-5 average, a chart per workout, and when you'll likely finish if you start now;
  - last time: date, duration, volume, sets and intensity compared with your average;
  - top set last time and best estimated 1RM for each exercise in the routine;
  - when each muscle group in the routine was last trained;
  - how often you do it, days since last time, average and best volume, and recent workouts;
  - start the workout straight from there.
- Routine cards in *Start workout* show the average and min–max duration; the workout screen shows how long that routine usually takes.
- **Ignore long workouts** (*Settings → Statistics*, default: over 5h): a workout you forgot to finish still counts as a workout, but its duration is left out of every duration figure. Exactly the cutoff still counts. These workouts are marked in routine stats and the workout details, with a quick way to fix the duration. Choose 2h–12h, a custom limit from 30 minutes to 48 hours (e.g. `4.5` or `4:30`), or *Never*.
- **Per-exercise progress:**
  - charts of estimated 1RM, max weight, volume, reps and duration;
  - a rep-max table for 1–12 reps;
  - a PR timeline;
  - a data table with the best session highlighted.
- Measurement charts with change, lowest and highest values.
- Exercise types: weight × reps, reps only (bodyweight, or assisted with negative weight), and timed with a stopwatch.
- kg/lb and cm/in, with optional conversion of stored values. Configurable plate increment and bar weight.
- Material 3 light, dark or system theme, with optional dynamic colours.

## Building

Requires JDK 17+ and the Android SDK (platform 35).

```bash
./gradlew -p core test            # JVM unit tests: import, decryption, analytics, records…
./gradlew :app:testDebugUnitTest  # settings-to-analytics cutoff and custom-input tests
./gradlew :app:assembleRelease    # signed APK in app/build/outputs/apk/release/
./gradlew :app:connectedDebugAndroidTest   # on a device/emulator: import tests + screenshot tour
```

The project has two parts:
- `core/` is a pure-Kotlin build. It holds everything that doesn't need Android: legacy-backup decryption and mapping, CSV, JSON backups, merging, unit conversion, 1RM formulas, analytics and records.
- `app/` is the Compose + Room UI.

CI (`.github/workflows/android.yml`) does the following:
- runs the unit tests;
- runs the instrumented tests on an emulator and uploads screenshots of every screen;
- publishes a signed release for every push to `main`.

### Notes
- `app/release.keystore` is committed on purpose, with password `bodybuilding-log`. Every build is then signed with the same key, so updates install over each other. It is not meant to protect anything. Use your own key if you publish a fork.
- The original app encrypts its backups with a fixed password embedded in its APK. `LegacyBackupPassword` reproduces it only so that users can read their own exported data.
- This project is not affiliated with the original app or its author.
