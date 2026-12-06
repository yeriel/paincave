package com.paincave.app.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        WorkoutEntity::class,
        RoutineEntity::class,
        CycleDayEntity::class,
        WeightEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class PainCaveDatabase : RoomDatabase() {
    abstract fun workoutDao(): WorkoutDao
    abstract fun routineDao(): RoutineDao
    abstract fun cycleDayDao(): CycleDayDao
    abstract fun weightDao(): WeightDao

    companion object {
        @Volatile
        private var INSTANCE: PainCaveDatabase? = null

        fun getInstance(context: Context): PainCaveDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    PainCaveDatabase::class.java,
                    "paincave.db"
                ).build().also { INSTANCE = it }
            }
        }
    }
}
