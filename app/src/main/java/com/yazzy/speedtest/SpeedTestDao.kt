package com.yazzy.speedtest

import androidx.room.*
import kotlinx.coroutines.flow.Flow

@Dao
interface SpeedTestDao {
    @Insert
    suspend fun insert(result: SpeedTestResult)

    @Query("SELECT * FROM speed_test_results ORDER BY date DESC")
    fun getAllResults(): Flow<List<SpeedTestResult>>

    @Delete
    suspend fun delete(result: SpeedTestResult)

    @Query("DELETE FROM speed_test_results")
    suspend fun deleteAll()
}
