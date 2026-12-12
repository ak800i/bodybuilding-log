package io.github.ak800i.bodybuildinglog.data

import io.github.ak800i.bblog.core.model.DataBundle
import io.github.ak800i.bblog.core.model.Routine
import io.github.ak800i.bblog.core.model.Session
import org.junit.Assert.assertEquals
import org.junit.Test

class RoutineListTest {
    @Test
    fun lastUseRanksCompletedSessionsByIdWithoutOverwritingCustomOrder() {
        val data = DataBundle(
            routines = listOf(4L, 3L, 2L, 1L, 5L).map { Routine(it, "Same name", sortOrder = if (it == 5L) 0 else it.toInt()) },
            sessions = listOf(
                Session(1, 4, "Renamed", 20), Session(2, 4, "Old", 10), Session(3, 3, "Old", 20),
                Session(4, 1, "Old", 5), Session(5, 2, "Active", 90, finished = false),
                Session(6, null, "Same name", 99),
            ),
        )
        val recent = data.routineList(RoutineSort.LAST_USED)
        assertEquals(listOf(3L, 4L, 1L, 5L, 2L), recent.map { it.routine.id })
        assertEquals(20L, recent[1].lastUsed)
        assertEquals(2, recent[1].timesUsed)
        assertEquals(listOf(5L, 1L, 2L, 3L, 4L), data.routineList(AppSettings().routineSort).map { it.routine.id })
    }
}
