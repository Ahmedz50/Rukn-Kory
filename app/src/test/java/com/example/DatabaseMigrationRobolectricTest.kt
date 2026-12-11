package com.example

import android.content.Context
import androidx.room.Room
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.db.AppDatabase
import com.example.data.repository.FinanceRepository
import com.example.domain.model.AccountType
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class DatabaseMigrationRobolectricTest {

    private val testDbName = "migration_test_v1_v2.db"
    private lateinit var context: Context
    private var migratedDb: AppDatabase? = null

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        context.deleteDatabase(testDbName)
    }

    @After
    fun tearDown() {
        migratedDb?.close()
        context.deleteDatabase(testDbName)
    }

    @Test
    fun `migration 1 to 2 preserves all user data, marks defaults, and seeds Okash once`() = runBlocking {
        // 1. Create a genuine v1 SQLite database and insert pre-existing user data
        val helperConfig = SupportSQLiteOpenHelper.Configuration.builder(context)
            .name(testDbName)
            .callback(object : SupportSQLiteOpenHelper.Callback(1) {
                override fun onCreate(db: SupportSQLiteDatabase) {
                    createV1Schema(db)
                    val now = 1_700_000_000_000L
                    db.execSQL(
                        "INSERT INTO currencies (code, nameAr, symbol, isBase, exchangeRateToBaseScaled, isActive, createdAt) " +
                            "VALUES ('SDG', 'جنيه سوداني', 'ج.س', 1, 10000, 1, $now)"
                    )
                    // v1 default accounts (id 1..3) + user custom account (id 4)
                    db.execSQL(
                        "INSERT INTO accounts (id, name, accountType, isActive, createdAt) VALUES " +
                            "(1, 'كاش', 'CASH', 1, $now), " +
                            "(2, 'بنكك', 'BANKAK', 1, $now), " +
                            "(3, 'فوري', 'FAWRI', 1, $now), " +
                            "(4, 'خزينة الورشة', 'OTHER', 1, $now)"
                    )
                    db.execSQL(
                        "INSERT INTO persons (id, name, phone, notes, createdAt) " +
                            "VALUES (10, 'صالح علي', '0911112222', 'عميل قديم', $now)"
                    )
                    db.execSQL(
                        "INSERT INTO transactions (id, type, accountId, personId, amount, currencyCode, description, notes, date, createdAt, updatedAt, linkedDebtId, linkedDebtPaymentId) " +
                            "VALUES (100, 'DEPOSIT', 2, 10, 750000, 'SDG', 'مبيعات قديمة قبل التحديث', '', $now, $now, $now, NULL, NULL)"
                    )
                    db.execSQL(
                        "INSERT INTO debts (id, personId, debtType, originalAmount, currencyCode, accountId, description, date, status, createdAt, updatedAt) " +
                            "VALUES (20, 10, 'RECEIVABLE', 300000, 'SDG', NULL, 'دين قديم', $now, 'PARTIALLY_PAID', $now, $now)"
                    )
                    db.execSQL(
                        "INSERT INTO debt_payments (id, debtId, accountId, amount, paymentDate, description, isAdjustment, createdAt) " +
                            "VALUES (30, 20, 1, 100000, $now, 'دفعة قديمة', 0, $now)"
                    )
                }

                override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
            })
            .build()

        FrameworkSQLiteOpenHelperFactory().create(helperConfig).writableDatabase.close()

        // 2. Open with Room v2 + MIGRATION_1_2 (Room validates exact schema match)
        val db = Room.databaseBuilder(context, AppDatabase::class.java, testDbName)
            .addMigrations(AppDatabase.MIGRATION_1_2)
            .allowMainThreadQueries()
            .build()
        migratedDb = db

        val repo = FinanceRepository(db)
        repo.ensureSeeded()

        val accounts = repo.observeAccounts().first()
        assertEquals(5, accounts.size) // كاش, بنكك, فوري, خزينة الورشة, أوكاش

        val kash = accounts.first { it.id == 1L }
        val bankak = accounts.first { it.id == 2L }
        val fawri = accounts.first { it.id == 3L }
        val custom = accounts.first { it.id == 4L }
        val okash = accounts.first { it.accountType == AccountType.OKASH }

        assertTrue(kash.isDefault)
        assertTrue(bankak.isDefault)
        assertTrue(fawri.isDefault)
        assertFalse(custom.isDefault)
        assertTrue(okash.isDefault)
        assertEquals("أوكاش", okash.name)

        // Pre-existing transactions, balances, and debts remain intact
        assertEquals(750_000L, bankak.balances.first { it.currencyCode == "SDG" }.amountMinor)
        val oldTx = repo.observeTransaction(100L).first()!!
        assertEquals("مبيعات قديمة قبل التحديث", oldTx.description)
        assertEquals(0L, oldTx.commissionAmountMinor)

        val oldDebt = repo.observeDebt(20L).first()!!
        assertEquals(300_000L, oldDebt.originalAmountMinor)
        assertEquals(100_000L, oldDebt.paidAmountMinor)
        assertEquals(200_000L, oldDebt.remainingAmountMinor)

        // Repeated ensureSeeded never duplicates Okash
        repo.ensureSeeded()
        assertEquals(1, repo.observeAccounts().first().count { it.accountType == AccountType.OKASH })
    }

    private fun createV1Schema(db: SupportSQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `accounts` (
                `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                `name` TEXT NOT NULL,
                `accountType` TEXT NOT NULL,
                `isActive` INTEGER NOT NULL,
                `createdAt` INTEGER NOT NULL
            )
            """.trimIndent()
        )
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_accounts_isActive` ON `accounts` (`isActive`)")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_accounts_accountType` ON `accounts` (`accountType`)")

        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `currencies` (
                `code` TEXT NOT NULL,
                `nameAr` TEXT NOT NULL,
                `symbol` TEXT NOT NULL,
                `isBase` INTEGER NOT NULL,
                `exchangeRateToBaseScaled` INTEGER,
                `isActive` INTEGER NOT NULL,
                `createdAt` INTEGER NOT NULL,
                PRIMARY KEY(`code`)
            )
            """.trimIndent()
        )

        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `persons` (
                `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                `name` TEXT NOT NULL,
                `phone` TEXT,
                `notes` TEXT NOT NULL,
                `createdAt` INTEGER NOT NULL
            )
            """.trimIndent()
        )
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_persons_name` ON `persons` (`name`)")

        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `transactions` (
                `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                `type` TEXT NOT NULL,
                `accountId` INTEGER NOT NULL,
                `personId` INTEGER,
                `amount` INTEGER NOT NULL,
                `currencyCode` TEXT NOT NULL,
                `description` TEXT NOT NULL,
                `notes` TEXT NOT NULL,
                `date` INTEGER NOT NULL,
                `createdAt` INTEGER NOT NULL,
                `updatedAt` INTEGER NOT NULL,
                `linkedDebtId` INTEGER,
                `linkedDebtPaymentId` INTEGER,
                FOREIGN KEY(`accountId`) REFERENCES `accounts`(`id`) ON UPDATE NO ACTION ON DELETE RESTRICT,
                FOREIGN KEY(`personId`) REFERENCES `persons`(`id`) ON UPDATE NO ACTION ON DELETE SET NULL,
                FOREIGN KEY(`currencyCode`) REFERENCES `currencies`(`code`) ON UPDATE NO ACTION ON DELETE RESTRICT
            )
            """.trimIndent()
        )
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_transactions_accountId` ON `transactions` (`accountId`)")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_transactions_personId` ON `transactions` (`personId`)")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_transactions_currencyCode` ON `transactions` (`currencyCode`)")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_transactions_type` ON `transactions` (`type`)")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_transactions_date` ON `transactions` (`date`)")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_transactions_description` ON `transactions` (`description`)")

        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `debts` (
                `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                `personId` INTEGER NOT NULL,
                `debtType` TEXT NOT NULL,
                `originalAmount` INTEGER NOT NULL,
                `currencyCode` TEXT NOT NULL,
                `accountId` INTEGER,
                `description` TEXT NOT NULL,
                `date` INTEGER NOT NULL,
                `status` TEXT NOT NULL,
                `createdAt` INTEGER NOT NULL,
                `updatedAt` INTEGER NOT NULL,
                FOREIGN KEY(`personId`) REFERENCES `persons`(`id`) ON UPDATE NO ACTION ON DELETE RESTRICT,
                FOREIGN KEY(`currencyCode`) REFERENCES `currencies`(`code`) ON UPDATE NO ACTION ON DELETE RESTRICT,
                FOREIGN KEY(`accountId`) REFERENCES `accounts`(`id`) ON UPDATE NO ACTION ON DELETE SET NULL
            )
            """.trimIndent()
        )
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_debts_personId` ON `debts` (`personId`)")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_debts_debtType` ON `debts` (`debtType`)")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_debts_currencyCode` ON `debts` (`currencyCode`)")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_debts_accountId` ON `debts` (`accountId`)")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_debts_status` ON `debts` (`status`)")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_debts_date` ON `debts` (`date`)")

        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `debt_payments` (
                `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                `debtId` INTEGER NOT NULL,
                `accountId` INTEGER,
                `amount` INTEGER NOT NULL,
                `paymentDate` INTEGER NOT NULL,
                `description` TEXT NOT NULL,
                `isAdjustment` INTEGER NOT NULL,
                `createdAt` INTEGER NOT NULL,
                FOREIGN KEY(`debtId`) REFERENCES `debts`(`id`) ON UPDATE NO ACTION ON DELETE RESTRICT,
                FOREIGN KEY(`accountId`) REFERENCES `accounts`(`id`) ON UPDATE NO ACTION ON DELETE RESTRICT
            )
            """.trimIndent()
        )
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_debt_payments_debtId` ON `debt_payments` (`debtId`)")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_debt_payments_accountId` ON `debt_payments` (`accountId`)")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_debt_payments_paymentDate` ON `debt_payments` (`paymentDate`)")

        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `settings` (
                `key` TEXT NOT NULL,
                `value` TEXT NOT NULL,
                PRIMARY KEY(`key`)
            )
            """.trimIndent()
        )
    }
}
