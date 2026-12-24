package com.gsbtechnologies.lotto642modeltracker.data

import androidx.room.withTransaction

class BaselineRepository(private val db: AppDatabase) {
    /** Safe to call repeatedly and within another Room transaction. */
    suspend fun refresh(): List<BaselineFrequencyEntity> = db.withTransaction {
        val dao = db.lottoDao()
        BaselineCalculator.calculate(dao.allDraws()).also { dao.insertBaseline(it) }
    }
}
