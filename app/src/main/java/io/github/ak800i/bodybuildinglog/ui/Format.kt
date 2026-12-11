package io.github.ak800i.bodybuildinglog.ui

import io.github.ak800i.bblog.core.model.Exercise
import io.github.ak800i.bblog.core.model.ExerciseType
import io.github.ak800i.bblog.core.model.LoggedSet
import io.github.ak800i.bodybuildinglog.data.WeightUnit
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToLong

object Fmt {
    private val symbols = DecimalFormatSymbols(Locale.US)
    private val num = DecimalFormat("#,##0.##", symbols)
    private val plainNum = DecimalFormat("0.##", symbols)
    private val one = DecimalFormat("#,##0.0", symbols)
    private val int = DecimalFormat("#,##0", symbols)
    val zone: ZoneId get() = ZoneId.systemDefault()

    /** "1 set", "3 sets". */
    fun count(n: Int, word: String, plural: String = word + "s"): String = "${int.format(n)} ${if (n == 1) word else plural}"

    private val dateLong = DateTimeFormatter.ofPattern("EEE, d MMM yyyy", Locale.US)
    private val dateMed = DateTimeFormatter.ofPattern("d MMM yyyy", Locale.US)
    private val dateShort = DateTimeFormatter.ofPattern("d MMM", Locale.US)
    private val monthYear = DateTimeFormatter.ofPattern("MMMM yyyy", Locale.US)
    private val monthShort = DateTimeFormatter.ofPattern("MMM", Locale.US)
    private val time = DateTimeFormatter.ofPattern("HH:mm", Locale.US)

    /** 80 → "80", 82.5 → "82.5". */
    fun num(v: Double): String = num.format(v)
    /** Without grouping, for text fields. */
    fun plain(v: Double): String = plainNum.format(v)
    fun one(v: Double): String = one.format(v)
    fun int(v: Number): String = int.format(v)

    fun weight(v: Double, unit: WeightUnit) = "${num(v)} ${unit.label}"

    /** Rounded to one decimal: 156.19 → "156.2". */
    fun num1(v: Double): String = num(Math.round(v * 10) / 10.0)

    /** Large volumes: 12,340 kg, 1.2M kg. */
    fun volume(v: Double, unit: WeightUnit): String = when {
        abs(v) >= 10_000_000 -> "${one(v / 1_000_000)}M ${unit.label}"
        else -> "${int(v.roundToLong())} ${unit.label}"
    }

    fun compact(v: Double): String = when {
        abs(v) >= 1_000_000 -> "${plainNum.format(v / 1_000_000)}M"
        abs(v) >= 10_000 -> "${int(v / 1000)}k"
        abs(v) >= 1_000 -> "${plainNum.format(Math.round(v / 100) / 10.0)}k"
        else -> plainNum.format(Math.round(v * 10) / 10.0)
    }

    /** 3725 → "1:02:05", 125 → "2:05". */
    fun clock(seconds: Long): String {
        val s = abs(seconds)
        val h = s / 3600
        val m = (s % 3600) / 60
        val sec = s % 60
        val sign = if (seconds < 0) "-" else ""
        return if (h > 0) "%s%d:%02d:%02d".format(sign, h, m, sec) else "%s%d:%02d".format(sign, m, sec)
    }

    /** 3725 → "1h 02m", 125 → "2m". */
    /** A whole-minute length such as a cutoff: "5h", "4h 30m", "45m". */
    fun hours(minutes: Int): String {
        val h = minutes / 60
        val m = minutes % 60
        return when {
            h == 0 -> "${m}m"
            m == 0 -> "${h}h"
            else -> "${h}h ${m}m"
        }
    }

    fun duration(seconds: Long): String {
        val h = seconds / 3600
        val m = (seconds % 3600) / 60
        return when {
            h > 0 -> "%dh %02dm".format(h, m)
            m > 0 -> "${m}m"
            else -> "${seconds}s"
        }
    }

    /** 45 → "45s", 120 → "2 min", 90 → "1:30". */
    fun rest(seconds: Int): String = when {
        seconds < 60 -> "${seconds}s"
        seconds % 60 == 0 -> "${seconds / 60} min"
        else -> "%d:%02d".format(seconds / 60, seconds % 60)
    }

    fun date(millis: Long): LocalDate = Instant.ofEpochMilli(millis).atZone(zone).toLocalDate()
    fun dateLong(millis: Long): String = dateLong.format(Instant.ofEpochMilli(millis).atZone(zone))
    fun dateMed(millis: Long): String = dateMed.format(Instant.ofEpochMilli(millis).atZone(zone))
    fun dateMed(d: LocalDate): String = dateMed.format(d)
    fun dateShort(millis: Long): String = dateShort.format(Instant.ofEpochMilli(millis).atZone(zone))
    fun dateShort(d: LocalDate): String = dateShort.format(d)
    fun monthYear(d: LocalDate): String = monthYear.format(d)
    fun monthShort(d: LocalDate): String = monthShort.format(d)
    fun time(millis: Long): String = time.format(Instant.ofEpochMilli(millis).atZone(zone))

    /** Set as shown in lists: "80 × 8", "12 reps", "+10 × 12", "1:30". */
    fun set(s: LoggedSet, type: ExerciseType): String = when (type) {
        ExerciseType.WEIGHT_REPS -> "${num(s.weight)} × ${s.reps}"
        ExerciseType.REPS_ONLY -> if (s.weight != 0.0) "${signed(s.weight)} × ${s.reps}" else "${s.reps} reps"
        ExerciseType.TIME -> clock(s.durationSeconds.toLong()) + if (s.weight != 0.0) " @ ${signed(s.weight)}" else ""
    }

    fun set(s: LoggedSet, ex: Exercise?): String = set(s, ex?.type ?: ExerciseType.WEIGHT_REPS)

    fun signed(v: Double) = if (v > 0) "+${num(v)}" else num(v)

    fun delta(v: Double, suffix: String = ""): String = when {
        v > 0 -> "+${num(v)}$suffix"
        v < 0 -> "−${num(-v)}$suffix"
        else -> "±0$suffix"
    }
}
