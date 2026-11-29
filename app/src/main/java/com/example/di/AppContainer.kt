package com.example.di

import android.content.Context
import com.example.data.local.backup.BackupManager
import com.example.data.local.db.AppDatabase
import com.example.data.local.export.ReportExporter
import com.example.data.local.preferences.UserPreferencesRepository
import com.example.data.repository.FinanceRepository

class AppContainer(context: Context) {
    val database: AppDatabase = AppDatabase.create(context)
    val preferencesRepository: UserPreferencesRepository = UserPreferencesRepository(context)
    val financeRepository: FinanceRepository = FinanceRepository(database)
    val backupManager: BackupManager = BackupManager(context, database, preferencesRepository)
    val reportExporter: ReportExporter = ReportExporter(context)
}
