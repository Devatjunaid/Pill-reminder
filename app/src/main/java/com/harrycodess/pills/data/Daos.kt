package com.harrycodess.pills.data

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface MedicationDao {
    @Query("SELECT * FROM medications ORDER BY name COLLATE NOCASE")
    fun observeAll(): Flow<List<Medication>>

    @Query("SELECT * FROM medications")
    suspend fun getAll(): List<Medication>

    @Query("SELECT * FROM medications WHERE id = :id")
    suspend fun get(id: Long): Medication?

    @Insert
    suspend fun insert(med: Medication): Long

    @Update
    suspend fun update(med: Medication)

    @Delete
    suspend fun delete(med: Medication)
}

@Dao
interface DoseLogDao {
    @Query("SELECT * FROM dose_logs WHERE slotAt >= :from AND slotAt < :to")
    fun observeBetween(from: Long, to: Long): Flow<List<DoseLog>>

    @Query("SELECT * FROM dose_logs WHERE medId = :medId AND slotAt >= :from AND slotAt < :to")
    suspend fun forMedicationBetween(medId: Long, from: Long, to: Long): List<DoseLog>

    @Query("SELECT * FROM dose_logs WHERE medId = :medId AND slotAt = :slotAt LIMIT 1")
    suspend fun find(medId: Long, slotAt: Long): DoseLog?

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insert(log: DoseLog): Long

    @Query("DELETE FROM dose_logs WHERE medId = :medId AND slotAt = :slotAt")
    suspend fun delete(medId: Long, slotAt: Long): Int
}
