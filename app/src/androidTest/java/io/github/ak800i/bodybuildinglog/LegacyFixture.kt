package io.github.ak800i.bodybuildinglog

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import io.github.ak800i.bblog.core.legacy.LegacyBackupCrypto
import java.io.File
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.ZoneId
import kotlin.math.roundToInt
import kotlin.random.Random

/**
 * Builds a database in the original app's (zev.bodybuilding_log) schema, filled with about three
 * months of push/pull/legs training, and optionally encrypts it like its `bbworkoutlog.db` backup.
 */
object LegacyFixture {
    data class Built(
        val sqlite: ByteArray,
        val exercises: Int,
        val routines: Int,
        val sessions: Int,
        val sets: Int,
        val measurements: Int,
    )

    const val PUSH = "Push Day"

    /** This Push Day (about three weeks ago) was never finished and ran until the next morning. */
    const val FORGOTTEN_ROTATION = 27
    const val FORGOTTEN_EXTRA_SECONDS = 10 * 3600
    const val PULL = "Pull Day"
    const val LEGS = "Leg Day"
    const val BENCH = "Barbell Bench Press"

    private val schema = listOf(
        "CREATE TABLE body_parts (_id INTEGER PRIMARY KEY, name VARCHAR, color VARCHAR)",
        "CREATE TABLE routines (_id INTEGER PRIMARY KEY AUTOINCREMENT, name VARCHAR, reuse_rest INTEGER)",
        "CREATE TABLE exercises (_id INTEGER PRIMARY KEY AUTOINCREMENT, body_part_id INTEGER, name VARCHAR)",
        "CREATE TABLE routine_exercises (_id INTEGER PRIMARY KEY AUTOINCREMENT, routine_id INTEGER, exercise_id INTEGER, rest_time INTEGER, order_id INTEGER, superset_id INTEGER, comment VARCHAR)",
        "CREATE TABLE logged_sets (_id INTEGER PRIMARY KEY AUTOINCREMENT, exercise_id INTEGER, routine_id INTEGER, order_id INTEGER, weight REAL, reps INTEGER, rest_after INTEGER, timestamp INTEGER, onerm REAL, notes VARCHAR, training_session_id INTEGER, difficulty INTEGER, superset_id INTEGER)",
        "CREATE TABLE best_logged_sets (_id INTEGER PRIMARY KEY, logged_set_id INTEGER, timestamp INTEGER)",
        "CREATE TABLE training_sessions (_id INTEGER PRIMARY KEY AUTOINCREMENT, duration INTEGER, startTimestamp INTEGER, isFinished INTEGER, isComplete INTEGER, routineId INTEGER, totalWeight REAL)",
        "CREATE TABLE measurements (_id INTEGER PRIMARY KEY, type INTEGER, measureTimestamp INTEGER, sizeRight REAL, sizeLeft REAL)",
        "CREATE TABLE training_session_exercises (_id INTEGER PRIMARY KEY AUTOINCREMENT, exerciseId INTEGER, trainingSessionId INTEGER, orderId INTEGER, superset_id INTEGER, comment VARCHAR, isCurrent INTEGER DEFAULT 0)",
        "CREATE TABLE supersets(_id INTEGER PRIMARY KEY AUTOINCREMENT, routine_id INTEGER NOT NULL)",
    )

    private val bodyParts = listOf(
        Triple(1, "Chest", "8D2B16"), Triple(2, "Back", "8D8816"), Triple(3, "Biceps", "558D16"), Triple(4, "Triceps", "168D8A"),
        Triple(5, "Shoulders", "16468D"), Triple(6, "Legs", "59168D"), Triple(7, "Abs", "8D1653"), Triple(8, "Other", "B4C71F"),
    )

    /** id, body part, name, starting weight (kg), weekly increase, base reps. Weight 0 = bodyweight. */
    private data class Ex(val id: Int, val bodyPart: Int, val name: String, val start: Double, val weekly: Double, val reps: Int)

    private val exercises = listOf(
        Ex(1, 1, BENCH, 70.0, 1.25, 8),
        Ex(2, 1, "Incline Dumbbell Press", 24.0, 0.5, 10),
        Ex(3, 5, "Overhead Press", 42.5, 0.6, 8),
        Ex(4, 5, "Lateral Raise", 10.0, 0.2, 12),
        Ex(5, 4, "Triceps Pushdown", 25.0, 0.5, 12),
        Ex(6, 2, "Deadlift", 120.0, 2.5, 5),
        Ex(7, 2, "Pull Up", 0.0, 0.0, 8),
        Ex(8, 2, "Barbell Row", 60.0, 1.25, 8),
        Ex(9, 3, "Barbell Curl", 30.0, 0.4, 10),
        Ex(10, 3, "Hammer Curl", 14.0, 0.25, 12),
        Ex(11, 6, "Squat", 95.0, 2.5, 6),
        Ex(12, 6, "Romanian Deadlift", 80.0, 1.25, 10),
        Ex(13, 6, "Leg Press", 160.0, 5.0, 12),
        Ex(14, 6, "Standing Calf Raise", 60.0, 1.25, 15),
        Ex(15, 7, "Hanging Leg Raise", 0.0, 0.0, 12),
    )

    private data class Item(val exercise: Int, val rest: Int, val superset: Int = 0, val comment: String = "")

    private val routines = listOf(
        1 to (PUSH to listOf(Item(1, 150, comment = "Pause the first rep"), Item(2, 120), Item(3, 120), Item(4, 60, 1), Item(5, 60, 1))),
        2 to (PULL to listOf(Item(6, 180, comment = "Belt on top sets"), Item(7, 120), Item(8, 120), Item(9, 90), Item(10, 60))),
        3 to (LEGS to listOf(Item(11, 180), Item(12, 150), Item(13, 120), Item(14, 60, 2), Item(15, 60, 2))),
    )

    fun build(context: Context, today: LocalDate = LocalDate.now(), zone: ZoneId = ZoneId.systemDefault()): Built {
        val file = File(context.cacheDir, "legacy-fixture.db")
        file.delete()
        File(file.path + "-journal").delete()
        val db = SQLiteDatabase.openOrCreateDatabase(file, null)
        var sessions = 0
        var sets = 0
        var measurements = 0
        db.use {
            schema.forEach(db::execSQL)
            db.beginTransaction()
            bodyParts.forEach { (id, name, color) -> db.insertOrThrow("body_parts", null, cv("_id" to id, "name" to name, "color" to color)) }
            exercises.forEach { db.insertOrThrow("exercises", null, cv("_id" to it.id, "body_part_id" to it.bodyPart, "name" to it.name)) }
            routines.forEach { (rid, def) ->
                db.insertOrThrow("routines", null, cv("_id" to rid, "name" to def.first, "reuse_rest" to if (rid == 2) 1 else 0))
                def.second.forEachIndexed { i, (ex, rest, ss, comment) ->
                    db.insertOrThrow(
                        "routine_exercises", null,
                        cv("routine_id" to rid, "exercise_id" to ex, "rest_time" to rest, "order_id" to i + 1, "superset_id" to ss, "comment" to comment),
                    )
                }
            }
            db.insertOrThrow("supersets", null, cv("_id" to 1, "routine_id" to 1))
            db.insertOrThrow("supersets", null, cv("_id" to 2, "routine_id" to 3))

            // Mon/Wed/Fri rotation (plus the odd Saturday), ending a couple of days before today.
            val rnd = Random(42)
            val first = today.minusWeeks(13).with(DayOfWeek.MONDAY)
            var day = first
            var rotation = 0
            var setId = 1
            while (day.isBefore(today.minusDays(1))) {
                val train = when (day.dayOfWeek) {
                    DayOfWeek.MONDAY, DayOfWeek.WEDNESDAY, DayOfWeek.FRIDAY -> rnd.nextInt(10) != 0
                    DayOfWeek.SATURDAY -> rnd.nextInt(4) == 0
                    else -> false
                }
                if (train) {
                    val (rid, def) = routines[rotation % routines.size]
                    val forgotten = rotation == FORGOTTEN_ROTATION
                    rotation++
                    val sessionId = ++sessions
                    val weeks = java.time.temporal.ChronoUnit.DAYS.between(first, day) / 7.0
                    val hour = if (day.dayOfWeek == DayOfWeek.SATURDAY) 10 else if (rnd.nextInt(5) == 0) 7 else 18
                    val start = day.atTime(hour, rnd.nextInt(0, 45)).atZone(zone).toEpochSecond()
                    var t = start + 120
                    var total = 0.0
                    def.second.forEachIndexed { order, (exId, rest, ss, _) ->
                        val ex = exercises.first { it.id == exId }
                        db.insertOrThrow(
                            "training_session_exercises", null,
                            cv("exerciseId" to exId, "trainingSessionId" to sessionId, "orderId" to order + 1, "superset_id" to ss, "comment" to null),
                        )
                        val working = roundTo(ex.start + ex.weekly * weeks + rnd.nextDouble(-1.0, 1.0) * ex.weekly, if (ex.start >= 40) 2.5 else 1.0)
                        val setCount = if (ex.reps <= 6) 5 else if (rnd.nextInt(3) == 0) 4 else 3
                        for (n in 1..setCount) {
                            val warmup = n == 1 && ex.start >= 60
                            val weight = if (warmup) roundTo(working * 0.6, 2.5) else working
                            val reps = (if (warmup) ex.reps + 2 else ex.reps + (ex.weekly * weeks / 4).toInt() % 3 - (n - 1) / 2 + rnd.nextInt(-1, 2)).coerceAtLeast(1)
                            val restAfter = if (n == setCount) 0 else (rest + rnd.nextInt(-20, 40)).coerceAtLeast(30)
                            db.insertOrThrow(
                                "logged_sets", null,
                                cv(
                                    "_id" to setId++, "exercise_id" to exId, "routine_id" to rid, "order_id" to n, "weight" to weight, "reps" to reps,
                                    "rest_after" to restAfter, "timestamp" to t, "onerm" to weight * (1 + reps / 30.0),
                                    "notes" to if (n == setCount && rnd.nextInt(12) == 0) "Felt strong" else null,
                                    "training_session_id" to sessionId, "difficulty" to if (warmup) 0 else (1 + n + rnd.nextInt(2)).coerceAtMost(5),
                                    "superset_id" to ss,
                                ),
                            )
                            sets++
                            total += weight.coerceAtLeast(0.0) * reps
                            t += 45 + restAfter + if (n == setCount) 90 else 0
                        }
                    }
                    db.insertOrThrow(
                        "training_sessions", null,
                        cv(
                            "_id" to sessionId, "duration" to (t - start) + if (forgotten) FORGOTTEN_EXTRA_SECONDS else 0, "startTimestamp" to start, "isFinished" to 1, "isComplete" to 1,
                            "routineId" to rid, "totalWeight" to total,
                        ),
                    )
                }
                day = day.plusDays(1)
            }

            // Weekly body weight, fortnightly body fat and waist, monthly biceps (paired).
            var mDay = first
            var w = 0
            while (!mDay.isAfter(today)) {
                val ts = mDay.atTime(7, 30).atZone(zone).toEpochSecond()
                fun measure(type: Int, right: Double, left: Double = 0.0) {
                    db.insertOrThrow("measurements", null, cv("_id" to ++measurements, "type" to type, "measureTimestamp" to ts, "sizeRight" to right, "sizeLeft" to left))
                }
                measure(1, round1(84.0 - w * 0.25 + rnd.nextDouble(-0.4, 0.4)))
                if (w % 2 == 0) {
                    measure(2, round1(18.5 - w * 0.2))
                    measure(11, round1(88.0 - w * 0.3))
                }
                if (w % 4 == 0) measure(4, round1(37.0 + w * 0.06), round1(36.8 + w * 0.06))
                mDay = mDay.plusWeeks(1)
                w++
            }
            db.setTransactionSuccessful()
            db.endTransaction()
        }
        val bytes = file.readBytes()
        file.delete()
        return Built(bytes, exercises.size, routines.size, sessions, sets, measurements)
    }

    fun encrypted(built: Built, password: CharArray = LegacyBackupCrypto.ORIGINAL_PASSWORD): ByteArray =
        LegacyBackupCrypto.encrypt(built.sqlite, password)

    private fun roundTo(v: Double, step: Double) = (v / step).roundToInt() * step
    private fun round1(v: Double) = (v * 10).roundToInt() / 10.0

    private fun cv(vararg pairs: Pair<String, Any?>) = ContentValues().apply {
        pairs.forEach { (k, v) ->
            when (v) {
                null -> putNull(k)
                is Int -> put(k, v)
                is Long -> put(k, v)
                is Double -> put(k, v)
                is String -> put(k, v)
                else -> error("Unsupported value $v")
            }
        }
    }
}
