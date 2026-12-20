package io.github.ak800i.bodybuildinglog.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import io.github.ak800i.bblog.core.OneRmFormula
import io.github.ak800i.bblog.core.analytics.Analytics
import io.github.ak800i.bblog.core.model.DataBundle
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.time.ZoneId

enum class WeightUnit(val label: String) { KG("kg"), LB("lb") }
enum class LengthUnit(val label: String) { CM("cm"), IN("in") }
enum class ThemeMode(val label: String) { SYSTEM("System default"), LIGHT("Light"), DARK("Dark") }

data class AppSettings(
    val weightUnit: WeightUnit = WeightUnit.KG,
    val lengthUnit: LengthUnit = LengthUnit.CM,
    val theme: ThemeMode = ThemeMode.SYSTEM,
    val dynamicColor: Boolean = false,
    val formula: OneRmFormula = OneRmFormula.OCONNER,
    val excludeWarmups: Boolean = false,
    /** Workouts recorded as longer than this (e.g. never finished) are left out of duration stats; 0 = never. */
    val longWorkoutMinutes: Int = 300,
    val lastWorkoutsCount: Int = 3,
    val routineSort: RoutineSort = RoutineSort.CUSTOM,
    /** Short, Medium, Long, Short 2, Medium 2, Long 2 (original app's six presets). */
    val restPresets: List<Int> = DEFAULT_PRESETS,
    val customRest: Int = 90,
    val lastRest: Int = 0,
    val askRest: Boolean = true,
    val autoContinue: Boolean = true,
    val sound: Boolean = true,
    val soundUri: String = "",
    val vibrate: Boolean = true,
    /** Repeat the rest-over alert every [nagSeconds] until the user acknowledges it. */
    val nag: Boolean = false,
    val nagSeconds: Int = 30,
    val keepScreenOn: Boolean = true,
    val showOnLockScreen: Boolean = false,
    val weightStep: Double = 2.5,
    val barWeight: Double = 20.0,
    val seeded: Boolean = false,
    val activeExerciseId: Long = 0,
) {
    val durationCutoffSeconds: Long? get() = longWorkoutMinutes.takeIf { it > 0 }?.let { it * 60L }

    fun isOverlong(durationSeconds: Long): Boolean = durationCutoffSeconds?.let { durationSeconds > it } ?: false

    fun analytics(data: DataBundle, zone: ZoneId = ZoneId.systemDefault()) =
        Analytics(data, zone, formula, excludeWarmups, durationCutoffSeconds)

    companion object {
        val DEFAULT_PRESETS = listOf(60, 120, 180, 30, 90, 150)
        val PRESET_NAMES = listOf("Short", "Medium", "Long", "Short 2", "Medium 2", "Long 2")
        val LAST_WORKOUT_CHOICES = listOf(0, 1, 2, 3, 4, 5, 7)
        val LONG_WORKOUT_CHOICES = listOf(120, 180, 240, 300, 360, 480, 720, 0)
    }
}

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "settings")

class SettingsStore(private val context: Context) {
    private object K {
        val weightUnit = stringPreferencesKey("weight_unit")
        val lengthUnit = stringPreferencesKey("length_unit")
        val theme = stringPreferencesKey("theme")
        val dynamicColor = booleanPreferencesKey("dynamic_color")
        val formula = stringPreferencesKey("formula")
        val excludeWarmups = booleanPreferencesKey("exclude_warmups")
        val longWorkout = intPreferencesKey("long_workout_minutes")
        val lastWorkouts = intPreferencesKey("last_workouts")
        val routineSort = stringPreferencesKey("routine_sort")
        val restPresets = stringPreferencesKey("rest_presets")
        val customRest = intPreferencesKey("custom_rest")
        val lastRest = intPreferencesKey("last_rest")
        val askRest = booleanPreferencesKey("ask_rest")
        val autoContinue = booleanPreferencesKey("auto_continue")
        val sound = booleanPreferencesKey("sound")
        val soundUri = stringPreferencesKey("sound_uri")
        val vibrate = booleanPreferencesKey("vibrate")
        val nag = booleanPreferencesKey("nag")
        val nagSeconds = intPreferencesKey("nag_seconds")
        val keepScreenOn = booleanPreferencesKey("keep_screen_on")
        val showOnLockScreen = booleanPreferencesKey("show_on_lock_screen")
        val weightStep = doublePreferencesKey("weight_step")
        val barWeight = doublePreferencesKey("bar_weight")
        val seeded = booleanPreferencesKey("seeded")
        val activeExercise = longPreferencesKey("active_exercise")
    }

    val flow: Flow<AppSettings> = context.dataStore.data.map { read(it) }

    private fun read(p: Preferences): AppSettings {
        val d = AppSettings()
        return AppSettings(
            weightUnit = p[K.weightUnit]?.let { runCatching { WeightUnit.valueOf(it) }.getOrNull() } ?: d.weightUnit,
            lengthUnit = p[K.lengthUnit]?.let { runCatching { LengthUnit.valueOf(it) }.getOrNull() } ?: d.lengthUnit,
            theme = p[K.theme]?.let { runCatching { ThemeMode.valueOf(it) }.getOrNull() } ?: d.theme,
            dynamicColor = p[K.dynamicColor] ?: d.dynamicColor,
            formula = p[K.formula]?.let { runCatching { OneRmFormula.valueOf(it) }.getOrNull() } ?: d.formula,
            excludeWarmups = p[K.excludeWarmups] ?: d.excludeWarmups,
            longWorkoutMinutes = p[K.longWorkout] ?: d.longWorkoutMinutes,
            lastWorkoutsCount = p[K.lastWorkouts] ?: d.lastWorkoutsCount,
            routineSort = RoutineSort.entries.firstOrNull { it.name == p[K.routineSort] } ?: d.routineSort,
            restPresets = p[K.restPresets]?.split(',')?.mapNotNull { it.toIntOrNull() }?.takeIf { it.size == 6 } ?: d.restPresets,
            customRest = p[K.customRest] ?: d.customRest,
            lastRest = p[K.lastRest] ?: d.lastRest,
            askRest = p[K.askRest] ?: d.askRest,
            autoContinue = p[K.autoContinue] ?: d.autoContinue,
            sound = p[K.sound] ?: d.sound,
            soundUri = p[K.soundUri] ?: d.soundUri,
            vibrate = p[K.vibrate] ?: d.vibrate,
            nag = p[K.nag] ?: d.nag,
            nagSeconds = p[K.nagSeconds] ?: d.nagSeconds,
            keepScreenOn = p[K.keepScreenOn] ?: d.keepScreenOn,
            showOnLockScreen = p[K.showOnLockScreen] ?: d.showOnLockScreen,
            weightStep = p[K.weightStep] ?: d.weightStep,
            barWeight = p[K.barWeight] ?: d.barWeight,
            seeded = p[K.seeded] ?: d.seeded,
            activeExerciseId = p[K.activeExercise] ?: d.activeExerciseId,
        )
    }

    suspend fun current(): AppSettings = flow.first()

    suspend fun update(transform: (AppSettings) -> AppSettings) {
        context.dataStore.edit { p ->
            val s = transform(read(p))
            p[K.weightUnit] = s.weightUnit.name
            p[K.lengthUnit] = s.lengthUnit.name
            p[K.theme] = s.theme.name
            p[K.dynamicColor] = s.dynamicColor
            p[K.formula] = s.formula.name
            p[K.excludeWarmups] = s.excludeWarmups
            p[K.longWorkout] = s.longWorkoutMinutes
            p[K.lastWorkouts] = s.lastWorkoutsCount
            p[K.routineSort] = s.routineSort.name
            p[K.restPresets] = s.restPresets.joinToString(",")
            p[K.customRest] = s.customRest
            p[K.lastRest] = s.lastRest
            p[K.askRest] = s.askRest
            p[K.autoContinue] = s.autoContinue
            p[K.sound] = s.sound
            p[K.soundUri] = s.soundUri
            p[K.vibrate] = s.vibrate
            p[K.nag] = s.nag
            p[K.nagSeconds] = s.nagSeconds
            p[K.keepScreenOn] = s.keepScreenOn
            p[K.showOnLockScreen] = s.showOnLockScreen
            p[K.weightStep] = s.weightStep
            p[K.barWeight] = s.barWeight
            p[K.seeded] = s.seeded
            p[K.activeExercise] = s.activeExerciseId
        }
    }
}
