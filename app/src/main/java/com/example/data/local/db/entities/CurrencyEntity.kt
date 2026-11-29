package com.example.data.local.db.entities

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "currencies")
data class CurrencyEntity(
    @PrimaryKey val code: String,
    val nameAr: String,
    val symbol: String,
    val isBase: Boolean,
    val exchangeRateToBaseScaled: Long?,
    val isActive: Boolean = true,
    val createdAt: Long
)
