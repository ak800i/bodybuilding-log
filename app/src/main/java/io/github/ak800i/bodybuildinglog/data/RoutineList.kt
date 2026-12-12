package io.github.ak800i.bodybuildinglog.data

import io.github.ak800i.bblog.core.model.DataBundle
import io.github.ak800i.bblog.core.model.Routine
import io.github.ak800i.bblog.core.model.Session

enum class RoutineSort(val label: String) { CUSTOM("Custom"), LAST_USED("Last used") }

data class RoutineListEntry(val routine: Routine, val lastUsed: Long?, val timesUsed: Int)

fun DataBundle.routineList(sort: RoutineSort): List<RoutineListEntry> {
    val history = sessions.filter { it.finished && it.routineId != null }.groupBy { it.routineId }
    val custom = routines.sortedWith(compareBy(Routine::sortOrder, Routine::id)).map { routine ->
        val workouts = history[routine.id].orEmpty()
        RoutineListEntry(routine, workouts.maxOfOrNull(Session::startTime), workouts.size)
    }
    return when (sort) {
        RoutineSort.CUSTOM -> custom
        RoutineSort.LAST_USED -> custom.sortedByDescending { it.lastUsed }
    }
}
