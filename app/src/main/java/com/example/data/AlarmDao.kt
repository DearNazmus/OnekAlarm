package com.example.data

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface AlarmDao {
    @Query("SELECT * FROM alarm_chains ORDER BY startHour ASC, startMinute ASC")
    fun getAllChains(): Flow<List<AlarmChain>>

    @Query("SELECT * FROM alarm_chains WHERE isEnabled = 1")
    suspend fun getEnabledChains(): List<AlarmChain>

    @Query("SELECT COUNT(*) FROM alarm_chains")
    suspend fun getChainCount(): Int

    @Query("SELECT * FROM alarm_chains WHERE id = :id LIMIT 1")
    suspend fun getChainById(id: Long): AlarmChain?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertChain(chain: AlarmChain): Long

    @Update
    suspend fun updateChain(chain: AlarmChain)

    @Delete
    suspend fun deleteChain(chain: AlarmChain)

    @Query("UPDATE alarm_chains SET isEnabled = :isEnabled WHERE id = :id")
    suspend fun setChainEnabled(id: Long, isEnabled: Boolean)
}
