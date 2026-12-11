package com.example.data.local.db.entities

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import com.example.domain.model.AccountType

@Entity(
    tableName = "accounts",
    indices = [
        Index(value = ["isActive"]),
        Index(value = ["accountType"])
    ]
)
data class AccountEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val name: String,
    val accountType: AccountType,
    val isActive: Boolean = true,
    val isDefault: Boolean = false,
    val createdAt: Long
)
