package io.github.ak800i.bodybuildinglog.data.db

import android.content.Context
import androidx.room.AutoMigration
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        BodyPartEntity::class, ExerciseEntity::class, RoutineEntity::class, RoutineExerciseEntity::class,
        SessionEntity::class, SessionExerciseEntity::class, SetEntity::class, MeasurementEntity::class,
    ],
    version = 2,
    exportSchema = true,
    autoMigrations = [AutoMigration(from = 1, to = 2)],
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun dao(): AppDao

    companion object {
        const val NAME = "bodybuilding-log.db"

        fun create(context: Context, inMemory: Boolean = false): AppDatabase =
            (if (inMemory) Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            else Room.databaseBuilder(context, AppDatabase::class.java, NAME)).build()
    }
}
