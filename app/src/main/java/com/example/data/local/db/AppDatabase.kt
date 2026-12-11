package com.example.data.local.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.example.data.local.db.dao.AccountDao
import com.example.data.local.db.dao.CurrencyDao
import com.example.data.local.db.dao.DebtDao
import com.example.data.local.db.dao.PersonDao
import com.example.data.local.db.dao.SettingDao
import com.example.data.local.db.dao.TransactionDao
import com.example.data.local.db.entities.AccountEntity
import com.example.data.local.db.entities.CurrencyEntity
import com.example.data.local.db.entities.DebtEntity
import com.example.data.local.db.entities.DebtPaymentEntity
import com.example.data.local.db.entities.PersonEntity
import com.example.data.local.db.entities.SettingEntity
import com.example.data.local.db.entities.TransactionEntity
import com.example.domain.model.AccountType

@Database(
    entities = [
        AccountEntity::class,
        CurrencyEntity::class,
        PersonEntity::class,
        TransactionEntity::class,
        DebtEntity::class,
        DebtPaymentEntity::class,
        SettingEntity::class
    ],
    version = 2,
    exportSchema = false
)
@TypeConverters(Converters::class)
abstract class AppDatabase : RoomDatabase() {
    abstract fun accountDao(): AccountDao
    abstract fun currencyDao(): CurrencyDao
    abstract fun personDao(): PersonDao
    abstract fun transactionDao(): TransactionDao
    abstract fun debtDao(): DebtDao
    abstract fun settingDao(): SettingDao

    companion object {
        const val DB_NAME = "alrukn_spare_parts.db"

        /**
         * Explicit forward migration from v1 to v2 preserving all existing accounts,
         * transactions, debts, persons, and balances without data loss.
         */
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                val now = System.currentTimeMillis()
                db.execSQL("ALTER TABLE accounts ADD COLUMN isDefault INTEGER NOT NULL DEFAULT 0")
                db.execSQL(
                    """
                    UPDATE accounts
                    SET isDefault = 1
                    WHERE id IN (1, 2, 3) AND accountType IN ('CASH', 'BANKAK', 'FAWRI')
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    INSERT INTO accounts (name, accountType, isActive, isDefault, createdAt)
                    SELECT 'أوكاش', '${AccountType.OKASH.name}', 1, 1, $now
                    WHERE NOT EXISTS (
                        SELECT 1 FROM accounts WHERE accountType = '${AccountType.OKASH.name}' OR name = 'أوكاش'
                    )
                    """.trimIndent()
                )

                db.execSQL("ALTER TABLE transactions ADD COLUMN commissionAmount INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE transactions ADD COLUMN category TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE transactions ADD COLUMN parentTransactionId INTEGER")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_transactions_parentTransactionId ON transactions(parentTransactionId)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_transactions_category ON transactions(category)")
            }
        }

        fun create(context: Context): AppDatabase {
            return Room.databaseBuilder(
                context.applicationContext,
                AppDatabase::class.java,
                DB_NAME
            )
                .addMigrations(MIGRATION_1_2)
                .addCallback(object : Callback() {
                    override fun onCreate(db: SupportSQLiteDatabase) {
                        super.onCreate(db)
                        seedDefaults(db)
                    }

                    override fun onOpen(db: SupportSQLiteDatabase) {
                        super.onOpen(db)
                        db.execSQL("PRAGMA foreign_keys = ON;")
                    }
                })
                .build()
        }

        fun seedDefaults(db: SupportSQLiteDatabase) {
            val now = System.currentTimeMillis()
            db.execSQL(
                """
                INSERT OR IGNORE INTO currencies (code, nameAr, symbol, isBase, exchangeRateToBaseScaled, isActive, createdAt)
                VALUES
                  ('SDG', 'جنيه سوداني', 'ج.س', 1, 10000, 1, $now),
                  ('USD', 'دولار أمريكي', '$', 0, NULL, 1, $now),
                  ('AED', 'درهم إماراتي', 'د.إ', 0, NULL, 1, $now)
                """.trimIndent()
            )
            db.execSQL(
                """
                INSERT OR IGNORE INTO accounts (id, name, accountType, isActive, isDefault, createdAt)
                VALUES
                  (1, 'كاش', '${AccountType.CASH.name}', 1, 1, $now),
                  (2, 'بنكك', '${AccountType.BANKAK.name}', 1, 1, $now),
                  (3, 'أوكاش', '${AccountType.OKASH.name}', 1, 1, $now),
                  (4, 'فوري', '${AccountType.FAWRI.name}', 1, 1, $now)
                """.trimIndent()
            )
        }
    }
}
