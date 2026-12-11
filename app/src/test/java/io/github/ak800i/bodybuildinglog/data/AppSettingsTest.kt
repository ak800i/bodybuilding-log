package io.github.ak800i.bodybuildinglog.data

import io.github.ak800i.bblog.core.model.DataBundle
import io.github.ak800i.bblog.core.model.LoggedSet
import io.github.ak800i.bblog.core.model.Session
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.ZoneOffset

class AppSettingsTest {
    private fun history(vararg durations: Long): DataBundle {
        val sessions = durations.mapIndexed { i, seconds ->
            Session(
                id = i + 1L, routineId = 7, title = "Push", startTime = i * 86_400_000L,
                durationSeconds = seconds,
            )
        }
        return DataBundle(
            sessions = sessions,
            sets = sessions.map {
                LoggedSet(it.id, it.id, 1, 1, 100.0, 5, timestamp = it.startTime, difficulty = 3)
            },
        )
    }

    @Test
    fun defaultSettingsExcludeDurationsOverFiveHoursWithoutRemovingWorkouts() {
        val data = history(3_600, 18_000, 18_001, 39_600)
        val settings = AppSettings()
        val analytics = settings.analytics(data, ZoneOffset.UTC)
        val overview = analytics.overview()
        assertEquals(2, overview.ignoredDurations)
        assertEquals(21_600L, overview.totalDurationSeconds)
        assertEquals(10_800L, overview.avgDurationSeconds)
        assertEquals(4, overview.workouts)
        assertEquals(4, overview.totalSets)
        assertEquals(2_000.0, overview.totalVolume, 0.0)
        assertEquals(1_000.0 / 360, overview.avgVolumePerMinute, 1e-9)
        assertEquals(21_600L, analytics.weekly(null, null).sumOf { it.durationSeconds })
        assertEquals(21_600L, analytics.monthly(null, null).sumOf { it.durationSeconds })
        val duration = analytics.routineStats(7)!!.duration!!
        assertEquals(2, duration.count)
        assertEquals(3_600L, duration.minSeconds)
        assertEquals(18_000L, duration.maxSeconds)
        assertEquals(10_800L, duration.avgSeconds)
        assertEquals(10_800L, duration.medianSeconds)
        assertEquals(10_800L, duration.recentAvgSeconds)
        assertEquals(listOf(3_600L, 18_000L, 0L, 0L), analytics.sessionSeries().map { it.durationSeconds })
        assertEquals(listOf(3_600L, 18_000L, 18_001L, 39_600L), data.sessions.map { it.durationSeconds })
        assertFalse(settings.isOverlong(18_000))
        assertTrue(settings.isOverlong(18_001))
    }

    @Test
    fun customCutoffChangesDurationStatsAndKeepsTheExactBoundary() {
        val data = history(3_600, 16_200, 16_201, 39_600)
        val defaultStats = AppSettings().analytics(data, ZoneOffset.UTC)
        assertEquals(1, defaultStats.overview().ignoredDurations)
        assertEquals(16_201L, defaultStats.routineStats(7)!!.duration!!.maxSeconds)

        val settings = AppSettings(longWorkoutMinutes = 270)
        val analytics = settings.analytics(data, ZoneOffset.UTC)
        val overview = analytics.overview()
        assertEquals(2, overview.ignoredDurations)
        assertEquals(19_800L, overview.totalDurationSeconds)
        assertEquals(9_900L, overview.avgDurationSeconds)
        val duration = analytics.routineStats(7)!!.duration!!
        assertEquals(3_600L, duration.minSeconds)
        assertEquals(16_200L, duration.maxSeconds)
        assertEquals(9_900L, duration.avgSeconds)
        assertEquals(9_900L, duration.recentAvgSeconds)
        assertFalse(settings.isOverlong(16_200))
        assertTrue(settings.isOverlong(16_201))
        assertEquals(listOf(3_600L, 16_200L, 0L, 0L), analytics.sessionSeries().map { it.durationSeconds })
    }

    @Test
    fun neverRestoresLongDurationsButNotUnknownOrUnfinishedSessions() {
        val finished = history(3_600, 39_600, 0)
        val data = finished.copy(
            sessions = finished.sessions + Session(
                id = 4, routineId = 7, title = "In progress", startTime = 4 * 86_400_000L,
                durationSeconds = 50_000, finished = false,
            ),
        )
        val settings = AppSettings(longWorkoutMinutes = 0)
        val analytics = settings.analytics(data, ZoneOffset.UTC)
        val overview = analytics.overview()
        assertEquals(0, overview.ignoredDurations)
        assertEquals(3, overview.workouts)
        assertEquals(43_200L, overview.totalDurationSeconds)
        assertEquals(21_600L, overview.avgDurationSeconds)
        val duration = analytics.routineStats(7)!!.duration!!
        assertEquals(2, duration.count)
        assertEquals(39_600L, duration.maxSeconds)
        assertFalse(settings.isOverlong(39_600))
    }
}
