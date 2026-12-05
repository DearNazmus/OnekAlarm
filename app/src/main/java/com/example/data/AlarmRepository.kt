package com.example.data

import kotlinx.coroutines.flow.Flow

class AlarmRepository(private val alarmDao: AlarmDao) {

    val allChains: Flow<List<AlarmChain>> = alarmDao.getAllChains()

    suspend fun getEnabledChains(): List<AlarmChain> = alarmDao.getEnabledChains()

    suspend fun getChainCount(): Int = alarmDao.getChainCount()

    suspend fun getChainById(id: Long): AlarmChain? = alarmDao.getChainById(id)

    suspend fun insertChain(chain: AlarmChain): Long = alarmDao.insertChain(chain)

    suspend fun updateChain(chain: AlarmChain) = alarmDao.updateChain(chain)

    suspend fun deleteChain(chain: AlarmChain) = alarmDao.deleteChain(chain)

    suspend fun setChainEnabled(id: Long, isEnabled: Boolean) = alarmDao.setChainEnabled(id, isEnabled)
}
