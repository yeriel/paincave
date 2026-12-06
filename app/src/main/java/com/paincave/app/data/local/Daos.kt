package com.paincave.app.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface WorkoutDao {
    @Query("SELECT * FROM workouts ORDER BY timestamp DESC")
    fun observeAll(): Flow<List<WorkoutEntity>>

    @Query("SELECT * FROM workouts ORDER BY timestamp DESC")
    suspend fun getAll(): List<WorkoutEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entity: WorkoutEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(entities: List<WorkoutEntity>)

    @Query("DELETE FROM workouts WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM workouts")
    suspend fun deleteAll()

    @Query(
        "SELECT resistanceLevel FROM workouts " +
            "WHERE (routineId = :routineId OR title = :title) " +
            "AND resistanceLevel IS NOT NULL AND resistanceLevel != '' " +
            "ORDER BY timestamp DESC LIMIT 1"
    )
    suspend fun getLastResistanceFor(routineId: String, title: String): String?
}

@Dao
interface RoutineDao {
    @Query("SELECT * FROM routines ORDER BY sortOrder ASC, name ASC")
    fun observeAll(): Flow<List<RoutineEntity>>

    @Query("SELECT * FROM routines ORDER BY sortOrder ASC, name ASC")
    suspend fun getAll(): List<RoutineEntity>

    @Query("SELECT COUNT(*) FROM routines")
    suspend fun count(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: RoutineEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(entities: List<RoutineEntity>)

    @Query("DELETE FROM routines WHERE id = :id")
    suspend fun deleteById(id: String)

    @Query("DELETE FROM routines")
    suspend fun deleteAll()
}

@Dao
interface CycleDayDao {
    @Query("SELECT * FROM cycle_days ORDER BY dayIndex ASC")
    fun observeAll(): Flow<List<CycleDayEntity>>

    @Query("SELECT * FROM cycle_days ORDER BY dayIndex ASC")
    suspend fun getAll(): List<CycleDayEntity>

    @Query("SELECT COUNT(*) FROM cycle_days")
    suspend fun count(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(entities: List<CycleDayEntity>)

    @Query("DELETE FROM cycle_days")
    suspend fun deleteAll()
}

@Dao
interface WeightDao {
    @Query("SELECT * FROM weights ORDER BY date ASC")
    fun observeAll(): Flow<List<WeightEntity>>

    @Query("SELECT * FROM weights ORDER BY date ASC")
    suspend fun getAll(): List<WeightEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: WeightEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(entities: List<WeightEntity>)

    @Query("DELETE FROM weights WHERE date = :date")
    suspend fun deleteByDate(date: String)
}
