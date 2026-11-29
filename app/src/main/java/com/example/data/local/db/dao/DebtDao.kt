package com.example.data.local.db.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.example.data.local.db.entities.DebtEntity
import com.example.data.local.db.entities.DebtPaymentEntity
import com.example.domain.model.DebtStatus
import com.example.domain.model.DebtType
import kotlinx.coroutines.flow.Flow

data class DebtJoinedRow(
    val id: Long,
    val personId: Long,
    val personName: String,
    val personPhone: String?,
    val debtType: DebtType,
    val originalAmount: Long,
    val paidAmount: Long,
    val currencyCode: String,
    val accountId: Long?,
    val accountName: String?,
    val description: String,
    val date: Long,
    val status: DebtStatus,
    val createdAt: Long,
    val updatedAt: Long
)

data class DebtPaymentJoinedRow(
    val id: Long,
    val debtId: Long,
    val accountId: Long?,
    val accountName: String?,
    val amount: Long,
    val paymentDate: Long,
    val description: String,
    val isAdjustment: Boolean,
    val createdAt: Long
)

@Dao
interface DebtDao {
    @Query(
        """
        SELECT d.id, d.personId, p.name AS personName, p.phone AS personPhone,
               d.debtType, d.originalAmount,
               COALESCE((SELECT SUM(dp.amount) FROM debt_payments dp WHERE dp.debtId = d.id), 0) AS paidAmount,
               d.currencyCode, d.accountId, a.name AS accountName,
               d.description, d.date, d.status, d.createdAt, d.updatedAt
        FROM debts d
        INNER JOIN persons p ON d.personId = p.id
        LEFT JOIN accounts a ON d.accountId = a.id
        ORDER BY d.date DESC, d.createdAt DESC, d.id DESC
        """
    )
    fun observeAllJoined(): Flow<List<DebtJoinedRow>>

    @Query(
        """
        SELECT d.id, d.personId, p.name AS personName, p.phone AS personPhone,
               d.debtType, d.originalAmount,
               COALESCE((SELECT SUM(dp.amount) FROM debt_payments dp WHERE dp.debtId = d.id), 0) AS paidAmount,
               d.currencyCode, d.accountId, a.name AS accountName,
               d.description, d.date, d.status, d.createdAt, d.updatedAt
        FROM debts d
        INNER JOIN persons p ON d.personId = p.id
        LEFT JOIN accounts a ON d.accountId = a.id
        WHERE d.id = :debtId
        """
    )
    fun observeJoinedById(debtId: Long): Flow<DebtJoinedRow?>

    @Query(
        """
        SELECT dp.id, dp.debtId, dp.accountId, a.name AS accountName,
               dp.amount, dp.paymentDate, dp.description, dp.isAdjustment, dp.createdAt
        FROM debt_payments dp
        LEFT JOIN accounts a ON dp.accountId = a.id
        WHERE dp.debtId = :debtId
        ORDER BY dp.paymentDate DESC, dp.createdAt DESC, dp.id DESC
        """
    )
    fun observePaymentsForDebt(debtId: Long): Flow<List<DebtPaymentJoinedRow>>

    @Query("SELECT * FROM debts ORDER BY id ASC")
    suspend fun getAllDebtsOnce(): List<DebtEntity>

    @Query("SELECT * FROM debt_payments ORDER BY id ASC")
    suspend fun getAllPaymentsOnce(): List<DebtPaymentEntity>

    @Query("SELECT * FROM debts WHERE id = :debtId")
    suspend fun getDebtByIdOnce(debtId: Long): DebtEntity?

    @Query("SELECT COALESCE(SUM(amount), 0) FROM debt_payments WHERE debtId = :debtId")
    suspend fun getTotalPaidForDebt(debtId: Long): Long

    @Query("SELECT COUNT(*) FROM debts WHERE personId = :personId")
    suspend fun countDebtsForPerson(personId: Long): Int

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertDebt(debt: DebtEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAllDebts(debts: List<DebtEntity>)

    @Update
    suspend fun updateDebt(debt: DebtEntity)

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertPayment(payment: DebtPaymentEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAllPayments(payments: List<DebtPaymentEntity>)

    @Query("DELETE FROM debt_payments WHERE id = :paymentId")
    suspend fun deletePaymentById(paymentId: Long)

    @Query("DELETE FROM debt_payments WHERE debtId = :debtId")
    suspend fun deletePaymentsByDebtId(debtId: Long)

    @Query("DELETE FROM debts WHERE id = :debtId")
    suspend fun deleteDebtById(debtId: Long)

    @Query("DELETE FROM debt_payments")
    suspend fun deleteAllPayments()

    @Query("DELETE FROM debts")
    suspend fun deleteAllDebts()
}
