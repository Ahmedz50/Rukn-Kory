package com.example.data.local.db.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.example.data.local.db.entities.AccountEntity
import kotlinx.coroutines.flow.Flow

data class AccountBalanceTuple(
    val accountId: Long,
    val currencyCode: String,
    val balanceMinor: Long
)

data class AccountTxCountTuple(
    val accountId: Long,
    val txCount: Int
)

@Dao
interface AccountDao {
    @Query("SELECT * FROM accounts ORDER BY isActive DESC, id ASC")
    fun observeAll(): Flow<List<AccountEntity>>

    @Query("SELECT * FROM accounts WHERE isActive = 1 ORDER BY id ASC")
    fun observeActive(): Flow<List<AccountEntity>>

    @Query("SELECT * FROM accounts WHERE id = :id")
    fun observeById(id: Long): Flow<AccountEntity?>

    @Query("SELECT * FROM accounts ORDER BY id ASC")
    suspend fun getAllOnce(): List<AccountEntity>

    @Query("SELECT * FROM accounts WHERE id = :id")
    suspend fun getByIdOnce(id: Long): AccountEntity?

    @Query("SELECT COUNT(*) FROM accounts")
    suspend fun count(): Int

    @Query(
        """
        SELECT accountId, currencyCode,
        SUM(CASE WHEN type = 'DEPOSIT' THEN amount ELSE -amount END) AS balanceMinor
        FROM transactions
        GROUP BY accountId, currencyCode
        """
    )
    fun observeAccountBalances(): Flow<List<AccountBalanceTuple>>

    @Query("SELECT accountId, COUNT(*) AS txCount FROM transactions GROUP BY accountId")
    fun observeAccountTxCounts(): Flow<List<AccountTxCountTuple>>

    @Query("SELECT COUNT(*) FROM transactions WHERE accountId = :accountId")
    suspend fun countTransactionsForAccount(accountId: Long): Int

    @Query("SELECT COUNT(*) FROM debt_payments WHERE accountId = :accountId")
    suspend fun countDebtPaymentsForAccount(accountId: Long): Int

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(account: AccountEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(accounts: List<AccountEntity>)

    @Update
    suspend fun update(account: AccountEntity)

    @Query("UPDATE accounts SET name = :name WHERE id = :id")
    suspend fun rename(id: Long, name: String)

    @Query("UPDATE accounts SET isActive = :isActive WHERE id = :id")
    suspend fun setActive(id: Long, isActive: Boolean)

    @Query("DELETE FROM accounts WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM accounts")
    suspend fun deleteAll()
}
