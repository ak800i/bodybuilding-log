package io.github.ak800i.bodybuildinglog.data

import io.github.ak800i.bblog.core.model.ExerciseType
import io.github.ak800i.bblog.core.model.ExerciseType.REPS_ONLY
import io.github.ak800i.bblog.core.model.ExerciseType.TIME
import io.github.ak800i.bblog.core.model.ExerciseType.WEIGHT_REPS

object SeedData {
    data class SeedExercise(val name: String, val bodyPart: String, val type: ExerciseType = WEIGHT_REPS)
    data class SeedItem(val exercise: String, val rest: Int = 90, val superset: Int = 0)
    data class SeedRoutine(val name: String, val items: List<SeedItem>)

    private fun group(bodyPart: String, vararg names: Pair<String, ExerciseType>) = names.map { SeedExercise(it.first, bodyPart, it.second) }
    private val String.w get() = this to WEIGHT_REPS
    private val String.r get() = this to REPS_ONLY
    private val String.t get() = this to TIME

    val exercises: List<SeedExercise> = buildList {
        addAll(group("Chest",
            "Bench Press".w, "Incline Bench Press".w, "Decline Bench Press".w, "Dumbbell Bench Press".w, "Incline Dumbbell Press".w,
            "Dumbbell Fly".w, "Cable Crossover".w, "Machine Chest Press".w, "Pec Deck".w, "Chest Dip".r, "Push-up".r))
        addAll(group("Back",
            "Deadlift".w, "Pull-up".r, "Chin-up".r, "Lat Pulldown".w, "Barbell Row".w, "Dumbbell Row".w, "Seated Cable Row".w,
            "T-Bar Row".w, "Rack Pull".w, "Back Extension".r, "Straight-Arm Pulldown".w))
        addAll(group("Biceps",
            "Barbell Curl".w, "EZ-Bar Curl".w, "Dumbbell Curl".w, "Hammer Curl".w, "Incline Dumbbell Curl".w, "Preacher Curl".w,
            "Concentration Curl".w, "Cable Curl".w))
        addAll(group("Triceps",
            "Close-Grip Bench Press".w, "Triceps Pushdown".w, "Rope Pushdown".w, "Skull Crusher".w, "Overhead Triceps Extension".w,
            "Dumbbell Kickback".w, "Triceps Dip".r))
        addAll(group("Shoulders",
            "Overhead Press".w, "Seated Dumbbell Press".w, "Arnold Press".w, "Lateral Raise".w, "Cable Lateral Raise".w,
            "Front Raise".w, "Rear Delt Fly".w, "Face Pull".w, "Upright Row".w, "Barbell Shrug".w, "Dumbbell Shrug".w))
        addAll(group("Legs",
            "Squat".w, "Front Squat".w, "Hack Squat".w, "Leg Press".w, "Romanian Deadlift".w, "Bulgarian Split Squat".w, "Lunge".w,
            "Goblet Squat".w, "Leg Extension".w, "Lying Leg Curl".w, "Seated Leg Curl".w, "Hip Thrust".w, "Standing Calf Raise".w,
            "Seated Calf Raise".w))
        addAll(group("Abs",
            "Crunch".r, "Cable Crunch".w, "Hanging Leg Raise".r, "Ab Wheel Rollout".r, "Russian Twist".w, "Sit-up".r, "Plank".t,
            "Side Plank".t))
        addAll(group("Other",
            "Farmer's Walk".w, "Burpee".r, "Running".t, "Cycling".t, "Rowing Machine".t, "Jump Rope".t))
    }

    val routines: List<SeedRoutine> = listOf(
        SeedRoutine("Push", listOf(
            SeedItem("Bench Press", 150), SeedItem("Incline Dumbbell Press", 120), SeedItem("Overhead Press", 120),
            SeedItem("Lateral Raise", 60, superset = 1), SeedItem("Triceps Pushdown", 60, superset = 1),
        )),
        SeedRoutine("Pull", listOf(
            SeedItem("Deadlift", 180), SeedItem("Pull-up", 120), SeedItem("Barbell Row", 120), SeedItem("Face Pull", 60),
            SeedItem("Barbell Curl", 60, superset = 2), SeedItem("Hammer Curl", 60, superset = 2),
        )),
        SeedRoutine("Legs", listOf(
            SeedItem("Squat", 180), SeedItem("Romanian Deadlift", 150), SeedItem("Leg Press", 120), SeedItem("Lying Leg Curl", 90),
            SeedItem("Standing Calf Raise", 60), SeedItem("Plank", 60),
        )),
    )
}
