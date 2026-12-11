package com.example.data.local.db.entities

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import com.example.domain.model.TransactionType

@Entity(
    tableName = "transactions",
    foreignKeys = [
        ForeignKey(
            entity = AccountEntity::class,
            parentColumns = ["id"],
            childColumns = ["accountId"],
            onDelete = ForeignKey.RESTRICT
        ),
        ForeignKey(
            entity = PersonEntity::class,
            parentColumns = ["id"],
            childColumns = ["personId"],
            onDelete = ForeignKey.SET_NULL
        ),
        ForeignKey(
            entity = CurrencyEntity::class,
            parentColumns = ["code"],
            childColumns = ["currencyCode"],
            onDelete = ForeignKey.RESTRICT
        )
    ],
    indices = [
        Index(value = ["accountId"]),
        Index(value = ["personId"]),
        Index(value = ["currencyCode"]),
        Index(value = ["type"]),
        Index(value = ["date"]),
        Index(value = ["description"]),
        Index(value = ["parentTransactionId"]),
        Index(value = ["category"])
    ]
)
data class TransactionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val type: TransactionType,
    val accountId: Long,
    val personId: Long? = null,
    val amount: Long,
    val currencyCode: String,
    val description: String,
    val notes: String = "",
    val date: Long,
    val createdAt: Long,
    val updatedAt: Long,
    val linkedDebtId: Long? = null,
    val linkedDebtPaymentId: Long? = null,
    val commissionAmount: Long = 0L,
    val category: String = "",
    val parentTransactionId: Long? = null
)
