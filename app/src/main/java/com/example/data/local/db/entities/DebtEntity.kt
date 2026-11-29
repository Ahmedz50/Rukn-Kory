package com.example.data.local.db.entities

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import com.example.domain.model.DebtStatus
import com.example.domain.model.DebtType

@Entity(
    tableName = "debts",
    foreignKeys = [
        ForeignKey(
            entity = PersonEntity::class,
            parentColumns = ["id"],
            childColumns = ["personId"],
            onDelete = ForeignKey.RESTRICT
        ),
        ForeignKey(
            entity = CurrencyEntity::class,
            parentColumns = ["code"],
            childColumns = ["currencyCode"],
            onDelete = ForeignKey.RESTRICT
        ),
        ForeignKey(
            entity = AccountEntity::class,
            parentColumns = ["id"],
            childColumns = ["accountId"],
            onDelete = ForeignKey.SET_NULL
        )
    ],
    indices = [
        Index(value = ["personId"]),
        Index(value = ["debtType"]),
        Index(value = ["currencyCode"]),
        Index(value = ["accountId"]),
        Index(value = ["status"]),
        Index(value = ["date"])
    ]
)
data class DebtEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val personId: Long,
    val debtType: DebtType,
    val originalAmount: Long,
    val currencyCode: String,
    val accountId: Long? = null,
    val description: String,
    val date: Long,
    val status: DebtStatus,
    val createdAt: Long,
    val updatedAt: Long
)
