# Bodybuilding Log — Design

## Intent

Build an Android workout log that matches the feature set of
"Bodybuilding Workout Log" (`zev.bodybuilding_log` v2.7.22), imports everything
that app can export, and is better in one major way: rich statistics and
analytics over the whole training history. Every feature is free, there are no
ads, and the APK is published as a GitHub Release.

## Goals

1. Feature parity with the original (inventory below).
2. Lossless import of the original's data:
   - the encrypted full backup `bbworkoutlog.db`,
   - an unencrypted copy of its SQLite database,
   - its CSV export `bodybuilding_log.csv`.
3. Statistics & analytics dashboard plus per-exercise progress analytics.
4. Fixes for the most common complaints in Play reviews: edit any logged set,
   free supersets, reorder routines/exercises, add/replace exercises mid
   workout, rep-only / timed / assisted (negative weight) exercises, kg/lb,
   light + dark theme.

## Non-goals

- Cloud sync, accounts, ads, in-app purchases, wearables, localisation beyond
  English (strings live in resources so they can be translated later).

## Approaches considered

| Approach | Verdict |
| --- | --- |
| Kotlin + Jetpack Compose + Room, single activity | **Chosen.** Modern, testable, small APK. |
| Flutter / React Native | Rejected: larger APK, no benefit for a single platform. |
| Views + XML (like the original) | Rejected: slower to build a polished UI. |

Business logic that does not need Android (formulas, import parsing/decryption,
analytics, records, rest/weight suggestions, backup format) lives in a pure
Kotlin `core` build so it is unit-tested on the JVM without an emulator.

## Original app inventory (parity checklist)

Home
- Last workouts list ("1 day ago: home push light"), count configurable
  (0 = hidden, 1, 2, 3 default, 4, 5, 7).
- Resume prompt for an unfinished workout.
- Navigation to Exercises, Routines, Training, History, Progress, Measurements,
  Export/Import, Settings.

Exercises
- Exercises grouped by body part (Chest, Back, Biceps, Triceps, Shoulders, Legs,
  Abs, Other) with colours; add, rename, change body part, delete.
- "Import popular exercises" + sample routine.

Routines
- Create, rename, delete routines; add/remove/reorder exercises.
- Per routine exercise: rest time and comment.
- "Reuse rest intervals from previous session" per routine.
- Supersets: group exercises, edit, reset.
- Dynamic session ("select exercises as you go") and "save performed exercises
  as a new routine".

Training
- Title `1/3 #1 incline dumbbell press` (exercise index / count, set number).
- Weight × reps input, smart pre-fill, percent calculator.
- Best 1RM line with date.
- Save set → rest; save & finish exercise; save & finish superset; finish.
- History of the exercise below, grouped by session, with set #, w × r, rest,
  notes, difficulty; filters "largest weights only" and "same routine only".
- Set comment + difficulty (1–5; none = warmup), replace exercise, delete last
  set, previous/next exercise, session overview (add/remove/reorder).
- Superset rotation: after a set go to the next exercise of the superset,
  wrapping to the first.
- Rest selection: custom value + presets Short/Medium/Long 60/120/180 s and
  Short2/Medium2/Long2 30/90/150 s; smart automatic selection; 0 skips rest.
- Rest timer: countdown, sound, vibration, notification, optional
  auto-continue; actual rest stored on the previous set.
- Keep screen on; show over lock screen.

Finish summary
- Training time, weight moved, weight/minute.
- Records per exercise: best 1RM, max weight, volume, +N reps at weight;
  split into "all time" and "past year".
- Share results.

History
- Session list and calendar with workout days marked; multiple sessions per
  day selectable.
- Detail: title, start, duration, weight moved, weight/min, exercises with
  volume and sets `w x r ·rest s·` and notes.
- Edit date/time, title, sets; delete session.

Progress
- Per exercise: 1RM graph and data table (Date, Result, 1RM; best
  highlighted).

Measurements
- Weight, Body fat, Shoulders, Biceps*, Calves*, Chest, Forearms*, Hips,
  Neck, Thighs*, Waist (* = left/right). Add/edit/delete dated values.

Settings
- Notification sound, vibration, auto-continue after rest, last workouts
  count, 1RM formula (O'Conner default, Brzycki, Lander), warmup sets
  (difficulty-less sets excluded from stats), rest presets, keep screen on,
  disable screen lock.

Export
- CSV export, full backup, restore.

## Improvements over the original

- Statistics tab: period filter (4 weeks, 3 months, 6 months, 1 year, all);
  totals (workouts, time, volume, sets, reps); workouts/week and volume/week
  charts; average duration; current and longest weekly streak; consistency
  heatmap; body part distribution; day-of-week distribution; top exercises;
  recent personal records; average rest; intensity (weight/min) trend.
- Per-exercise analytics: e1RM, max weight, volume and total reps per session
  charts; rep-max table (best weight for 1–12 reps); PR timeline; data table.
- Measurement charts and change since first/previous entry.
- Edit/delete any set anytime; add exercises mid workout; free supersets.
- Exercise types: weight & reps, reps only (bodyweight / assisted with
  negative weight), time.
- Units: kg/lb, cm/in, with optional conversion of stored values.
- Material 3 light/dark/system theme.
- Our own JSON backup/restore and CSV export in the original's CSV layout.

## Legacy import formats

SQLite schema (`fitness_log`, version ≤ 30): `body_parts`, `exercises`,
`routines`, `routine_exercises`, `supersets`, `training_sessions`,
`training_session_exercises`, `logged_sets`, `best_logged_sets`,
`measurements`. Timestamps and durations are Unix **seconds**. Older
databases miss later columns; the importer treats missing columns as defaults.

Backup file layout (`bbworkoutlog.db`):
`[1 byte keyBytes][16 salt][8 auth][16 IV][AES/CBC/PKCS5 ciphertext]`,
key material = PBKDF2-HMAC-SHA1(password, salt, 32768, keyBits + 64);
first 8 bytes authenticate, the remainder is the AES key. The password is a
constant embedded in the original app; it is reproduced as an interoperability
constant. Plain SQLite files (header `SQLite format 3\0`) are accepted too.

CSV: every field quoted, comma separated, header row localised (parsed by
position): `Date (yyyy-MM-dd), Exercise, Set #, Weight, Reps, Rest, Routine`.
Rows are grouped into sessions by (date, routine); unknown exercises are
created under "Other" unless an exercise of the same name exists.

Import modes: replace all data, or merge (body parts and exercises matched by
case-insensitive name).

## Architecture

- `core/` — included Gradle build, Kotlin/JVM: `model`, `onerm`, `legacy`
  (CSV parser, backup decryptor, DB mapper over a `LegacyRowSource`),
  `analytics`, `records`, `training` (title, rest and weight suggestion,
  superset rotation), `backup` (JSON), `csv` (export).
- `app/` — Android, Compose, Room, DataStore, navigation-compose. Repositories
  convert Room entities ⇄ core models. A foreground service runs the rest
  timer. Charts are drawn with Compose `Canvas`.
- CI (GitHub Actions) builds, runs JVM tests, runs instrumented smoke tests
  with screenshots on an emulator, signs with a committed release keystore and
  attaches the APK to a GitHub Release.

## Data model (app)

`BodyPart(id, name, color, sortOrder)`,
`Exercise(id, name, bodyPartId, type, notes, archived)`,
`Routine(id, name, reuseRest, sortOrder)`,
`RoutineExercise(id, routineId, exerciseId, position, restSeconds, comment, supersetGroup)`,
`Session(id, routineId?, title, startTime, durationSeconds, finished, notes)`,
`SessionExercise(id, sessionId, exerciseId, position, supersetGroup, comment)`,
`LoggedSet(id, sessionId, exerciseId, setNumber, weight, reps, durationSeconds, restSeconds, timestamp, difficulty, notes, supersetGroup)`,
`Measurement(id, type, timestamp, value, valueLeft)`.
Times are epoch milliseconds; durations in seconds.

## Error handling

- Import never partially applies: parse/decrypt fully first, then write in one
  transaction. Wrong file / password → clear message.
- Empty unfinished sessions are discarded on start.
- Numeric input validated inline; invalid values disable Save.

## Testing

- Core: JVM unit tests (TDD) for formulas, CSV parse/export, decryptor
  (round-trip with a test encryptor), legacy DB mapping (sqlite-jdbc fixture),
  analytics, records, suggestions, JSON backup round-trip.
- App: Compose instrumented smoke tests on an emulator that walk every
  screen, log a workout, import a legacy backup, and capture screenshots.
