# Bodybuilding Log Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Ship a signed Android APK with feature parity to `zev.bodybuilding_log`, legacy data import, and a statistics/analytics suite.

**Architecture:** Pure-Kotlin `core` included build (domain logic, legacy import, analytics) unit-tested on the JVM; `app` module (Compose + Room + DataStore) consumes it. GitHub Actions builds, tests (JVM + emulator), signs and releases.

**Tech Stack:** Gradle 8.11.1, AGP 8.7.3, Kotlin 2.1.0, KSP 2.1.0-1.0.29, Compose BOM 2024.12.01, Material 3, Room 2.6.1, navigation-compose 2.8.5, DataStore 1.1.1, kotlinx-serialization 1.7.3, coroutines 1.9.0, JUnit 4, sqlite-jdbc (tests only).

**Spec:** `docs/superpowers/specs/2026-12-11-bodybuilding-log-design.md`

## Global Constraints

- applicationId `io.github.ak800i.bodybuildinglog`, app label "Bodybuilding Log".
- minSdk 26, targetSdk 35, compileSdk 35, Java 17 bytecode.
- No ads, no network permission, no paywalled features.
- App times are epoch milliseconds; legacy times are epoch seconds (convert ×1000).
- 1RM formulas: O'Conner `w*(1+0.025*r)` (default), Brzycki `w/(1.0278-0.0278*r)`, Lander `100*w/(101.3-2.67123*r)`; reps ≤ 1 → `w`.
- Rest presets default: 60/120/180 and 30/90/150 seconds.
- Difficulty 0 = none/warmup, 1–5 levels; warmup-exclusion setting removes difficulty-0 sets from stats when on.
- Legacy CSV parsed by column position, never by header text.
- Import is all-or-nothing (single DB transaction).
- Release APK signed with the committed keystore `app/release.keystore`.

## Review Focus

- Legacy DB older than v30 (missing columns such as `difficulty`, `superset_id`, `isComplete`) → import still succeeds with defaults. Test: mapper test with a minimal-column fixture (Task 3).
- Legacy sessions whose routine was deleted / sets with unknown exercise → imported with "Deleted exercise" placeholder, not dropped silently or crashing. Test: mapper test (Task 3).
- CSV with commas/quotes inside exercise names, Windows line endings, decimal comma weights → parsed correctly. Test: CSV parser test (Task 2).
- Analytics over empty history or a single workout → zero values, no division by zero, no crash. Test: analytics test (Task 5).
- Rest timer when app is backgrounded / screen off → alarm still fires and notification shows countdown. Verified by service design (foreground service) and emulator smoke run (Task 12).

---

### Task 1: Scaffold + 1RM formulas
Files: `settings.gradle.kts`, `build.gradle.kts`, `gradle/libs.versions.toml`, wrapper, `core/settings.gradle.kts`, `core/build.gradle.kts`, `core/src/main/kotlin/.../core/OneRm.kt`, test.
- [ ] Write failing `OneRmTest` (each formula at 100×10, reps 1 → weight, reps 0 → 0).
- [ ] Implement `enum class OneRmFormula { OCONNER, BRZYCKI, LANDER; fun estimate(weight: Double, reps: Int): Double }`.
- [ ] `./gradlew -p core test` green; commit.

### Task 2: Legacy CSV parser + CSV exporter
Files: `core/.../legacy/LegacyCsv.kt`, `core/.../csv/CsvWriter.kt`.
- [ ] Tests: quoted fields, embedded quotes/commas/newlines, CRLF, decimal comma, header skipped by detecting non-date first cell, grouping into sessions by (date, routine), set order kept.
- [ ] Implement `LegacyCsvParser.parse(text): ImportBundle` and `CsvExporter.export(bundle-like data): String` producing the original layout.

### Task 3: Legacy backup decryptor + DB mapper
Files: `core/.../legacy/LegacyBackupCrypto.kt`, `LegacyRowSource.kt`, `LegacyDbMapper.kt`.
- [ ] Tests: encrypt→decrypt round trip; wrong password → `WrongPasswordException`; plain SQLite passthrough; mapper over sqlite-jdbc fixture with full schema and with old minimal schema.
- [ ] Implement decrypt per spec; mapper converts seconds→millis, routines, supersets, session exercises, sets, measurements, body parts.

### Task 4: Domain model + JSON backup
Files: `core/.../model/*.kt`, `core/.../backup/JsonBackup.kt`.
- [ ] Round-trip test; version field; unknown-field tolerance.

### Task 5: Analytics engine
Files: `core/.../analytics/*.kt`.
- [ ] Tests for overview totals, weekly series, streaks, heatmap days, body-part distribution, day-of-week, per-exercise series (best e1RM/max weight/volume/reps per session), rep-max table, PR timeline, warmup exclusion, empty input.

### Task 6: Records + workout summary
Files: `core/.../records/*.kt`.
- [ ] Tests: new best 1RM, max weight, volume, +N reps at weight; all-time vs past-year split; summary totals and weight/min.

### Task 7: Training logic
Files: `core/.../training/*.kt`.
- [ ] Tests: title format, smart weight/reps pre-fill (same set number of last session, else last set), smart rest (routine rest → reuse previous session's rest → last used), superset rotation wraparound, relative "N days ago" labels.

### Task 8: App scaffold, Room, repositories, settings
- [ ] Room entities/DAOs/DB, mappers to core models, DataStore settings, seed body parts, popular exercises + sample routines.

### Task 9: UI shell, theme, home, exercises, routines
- [ ] Material 3 theme, navigation graph, home (resume, last workouts, tiles), exercise list/editor, routine list/editor with reorder, rest/comment, supersets.

### Task 10: Training, rest timer service, finish summary
- [ ] Workout screen, rest selection/countdown, `RestTimerService` (foreground, notification, sound, vibration), finish summary + share, save as routine.

### Task 11: History, progress, measurements, statistics, settings, import/export
- [ ] Screens + charts; SAF import/export with progress & error dialogs.

### Task 12: CI, instrumented smoke tests, release
- [ ] Workflow: core tests, app unit tests, lint-free assemble, emulator smoke tests with screenshots, signed release APK, GitHub Release.
