package com.example.data.local.db.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.example.data.local.db.entities.TransactionEntity
import com.example.domain.model.AccountType
import com.example.domain.model.TransactionType
import kotlinx.coroutines.flow.Flow

data class TransactionJoinedRow(
    val id: Long,
    val type: TransactionType,
    val accountId: Long,
    val accountName: String,
    val accountType: AccountType,
    val personId: Long?,
    val personName: String?,
    val amount: Long,
    val currencyCode: String,
    val description: String,
    val notes: String,
    val date: Long,
    val createdAt: Long,
    val updatedAt: Long,
    val linkedDebtId: Long?,
    val linkedDebtPaymentId: Long?,
    val commissionAmount: Long,
    val category: String,
    val parentTransactionId: Long?
)

@Dao
interface TransactionDao {
    @Query(
        """
        SELECT t.id, t.type, t.accountId, a.name AS accountName, a.accountType AS accountType,
               t.personId, p.name AS personName, t.amount, t.currencyCode, t.description, t.notes,
               t.date, t.createdAt, t.updatedAt, t.linkedDebtId, t.linkedDebtPaymentId,
               t.commissionAmount, t.category, t.parentTransactionId
        FROM transactions t
        INNER JOIN accounts a ON t.accountId = a.id
        LEFT JOIN persons p ON t.personId = p.id
        ORDER BY t.date DESC, t.createdAt DESC, t.id DESC
        """
    )
    fun observeAllJoined(): Flow<List<TransactionJoinedRow>>

    @Query(
        """
        SELECT t.id, t.type, t.accountId, a.name AS accountName, a.accountType AS accountType,
               t.personId, p.name AS personName, t.amount, t.currencyCode, t.description, t.notes,
               t.date, t.createdAt, t.updatedAt, t.linkedDebtId, t.linkedDebtPaymentId,
               t.commissionAmount, t.category, t.parentTransactionId
        FROM transactions t
        INNER JOIN accounts a ON t.accountId = a.id
        LEFT JOIN persons p ON t.personId = p.id
        WHERE t.id = :id
        """
    )
    fun observeJoinedById(id: Long): Flow<TransactionJoinedRow?>

    @Query("SELECT * FROM transactions ORDER BY id ASC")
    suspend fun getAllOnce(): List<TransactionEntity>

    @Query("SELECT * FROM transactions WHERE id = :id")
    suspend fun getByIdOnce(id: Long): TransactionEntity?

    @Query("SELECT * FROM transactions WHERE linkedDebtPaymentId = :paymentId")
    suspend fun getByLinkedPaymentId(paymentId: Long): TransactionEntity?

    @Query("SELECT * FROM transactions WHERE linkedDebtId = :debtId")
    suspend fun getByLinkedDebtId(debtId: Long): List<TransactionEntity>

    @Query("SELECT * FROM transactions WHERE parentTransactionId = :parentId LIMIT 1")
    suspend fun getByParentTransactionId(parentId: Long): TransactionEntity?

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(tx: TransactionEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(txs: List<TransactionEntity>)

    @Update
    suspend fun update(tx: TransactionEntity)

    @Query("DELETE FROM transactions WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM transactions WHERE parentTransactionId = :parentId")
    suspend fun deleteByParentTransactionId(parentId: Long)

    @Query("DELETE FROM transactions WHERE linkedDebtPaymentId = :paymentId")
    suspend fun deleteByLinkedPaymentId(paymentId: Long)

    @Query("DELETE FROM transactions WHERE linkedDebtId = :debtId")
    suspend fun deleteByLinkedDebtId(debtId: Long)

    @Query("DELETE FROM transactions")
    suspend fun deleteAll()
}
