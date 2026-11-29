package com.example.data.local.db.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.example.data.local.db.entities.CurrencyEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface CurrencyDao {
    @Query("SELECT * FROM currencies ORDER BY isBase DESC, createdAt ASC")
    fun observeAll(): Flow<List<CurrencyEntity>>

    @Query("SELECT * FROM currencies WHERE isActive = 1 ORDER BY isBase DESC, createdAt ASC")
    fun observeActive(): Flow<List<CurrencyEntity>>

    @Query("SELECT * FROM currencies ORDER BY isBase DESC, createdAt ASC")
    suspend fun getAllOnce(): List<CurrencyEntity>

    @Query("SELECT * FROM currencies WHERE code = :code")
    suspend fun getByCodeOnce(code: String): CurrencyEntity?

    @Query("SELECT COUNT(*) FROM currencies")
    suspend fun count(): Int

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(currency: CurrencyEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(currencies: List<CurrencyEntity>)

    @Update
    suspend fun update(currency: CurrencyEntity)

    @Query("UPDATE currencies SET isBase = CASE WHEN code = :code THEN 1 ELSE 0 END")
    suspend fun setBaseCurrency(code: String)

    @Query("UPDATE currencies SET exchangeRateToBaseScaled = :rateScaled WHERE code = :code")
    suspend fun updateExchangeRate(code: String, rateScaled: Long?)

    @Query("UPDATE currencies SET isActive = :isActive WHERE code = :code")
    suspend fun setActive(code: String, isActive: Boolean)

    @Query("DELETE FROM currencies")
    suspend fun deleteAll()
}
