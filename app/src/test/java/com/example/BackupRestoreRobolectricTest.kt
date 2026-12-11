package com.example

import android.content.Context
import android.net.Uri
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.backup.BackupManager
import com.example.data.local.db.AppDatabase
import com.example.data.local.preferences.UserPreferencesRepository
import com.example.data.repository.FinanceRepository
import com.example.domain.model.DebtType
import com.example.domain.model.TransactionType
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
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class BackupRestoreRobolectricTest {

    private lateinit var context: Context
    private lateinit var db: AppDatabase
    private lateinit var prefs: UserPreferencesRepository
    private lateinit var repository: FinanceRepository
    private lateinit var backupManager: BackupManager
    private lateinit var tempDir: File

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .addCallback(object : RoomDatabase.Callback() {
                override fun onCreate(db: SupportSQLiteDatabase) {
                    super.onCreate(db)
                    AppDatabase.seedDefaults(db)
                }
            })
            .build()
        prefs = UserPreferencesRepository(context)
        repository = FinanceRepository(db)
        backupManager = BackupManager(context, db, prefs)
        tempDir = File(context.cacheDir, "backup_tests").apply { mkdirs() }
        runBlocking { repository.ensureSeeded() }
    }

    @After
    fun tearDown() {
        db.close()
        tempDir.deleteRecursively()
    }

    @Test
    fun `encrypted backup and restore preserves all transactions persons and debts`() = runBlocking {
        val personId = repository.addPerson("خالد عثمان", "0999888777", "تاجر جملة").getOrThrow()
        repository.saveTransaction(
            existingId = null,
            type = TransactionType.DEPOSIT,
            accountId = 1L,
            amountMinor = 95_000L,
            currencyCode = "SDG",
            description = "إيداع اختبار النسخة",
            notes = "ملاحظة مهمة",
            date = System.currentTimeMillis(),
            personId = personId
        ).getOrThrow()
        val debtId = repository.addDebt(
            personId = personId,
            debtType = DebtType.PAYABLE,
            amountMinor = 45_000L,
            currencyCode = "SDG",
            accountId = null,
            postAccountTransaction = false,
            description = "دين مورد بضاعة",
            date = System.currentTimeMillis()
        ).getOrThrow()
        repository.recordDebtPayment(
            debtId = debtId,
            amountMinor = 15_000L,
            accountId = 1L,
            postAccountTransaction = true,
            paymentDate = System.currentTimeMillis(),
            description = "دفعة مقدمة",
            isDocumentedAdjustment = false
        ).getOrThrow()

        val backupFile = File(tempDir, "encrypted_test.zip")
        val uri = Uri.fromFile(backupFile)

        // Create encrypted backup
        val createRes = backupManager.createBackupToUri(uri, "Pass1234!").getOrThrow()
        assertTrue(backupFile.exists() && backupFile.length() > 0L)
        assertTrue(createRes.totalRecords > 0)

        // Inspect without password should indicate password needed
        val lockedPreview = backupManager.inspectBackupUri(uri, null).getOrThrow()
        assertTrue(lockedPreview.isEncrypted)
        assertTrue(lockedPreview.needsPassword)

        // Wrong password must fail
        val wrongPass = backupManager.inspectBackupUri(uri, "WrongPass")
        assertTrue(wrongPass.isFailure)

        // Wipe / mutate live DB before restoring
        repository.saveTransaction(null, TransactionType.WITHDRAWAL, 1L, 10_000L, "SDG", "مؤقت", "", System.currentTimeMillis()).getOrThrow()
        assertEquals(3, repository.observeTransactions().first().size)

        // Correct password restores exact snapshot (2 transactions: deposit + payment tx)
        val restoreRes = backupManager.restoreFromUri(uri, "Pass1234!").getOrThrow()
        assertEquals(2, restoreRes.restoredTransactions)
        assertEquals(1, restoreRes.restoredPersons)
        assertEquals(1, restoreRes.restoredDebts)
        assertEquals(1, restoreRes.restoredPayments)

        val restoredTxs = repository.observeTransactions().first()
        assertEquals(2, restoredTxs.size)
        val restoredDebt = repository.observeDebt(debtId).first()!!
        assertEquals(30_000L, restoredDebt.remainingAmountMinor)
    }

    @Test
    fun `corrupted backup file fails cleanly without deleting existing data`() = runBlocking {
        repository.saveTransaction(null, TransactionType.DEPOSIT, 1L, 50_000L, "SDG", "بيانات حقيقية", "", System.currentTimeMillis()).getOrThrow()

        val corruptFile = File(tempDir, "corrupt.zip")
        corruptFile.writeBytes("not-a-valid-zip-archive".toByteArray())
        val uri = Uri.fromFile(corruptFile)

        val inspectRes = backupManager.inspectBackupUri(uri, null)
        assertFalse(inspectRes.isSuccess)

        val restoreRes = backupManager.restoreFromUri(uri, null)
        assertFalse(restoreRes.isSuccess)

        // Existing data remains completely intact
        assertEquals(1, repository.observeTransactions().first().size)
    }

    @Test
    fun `backup and restore preserves bank withdrawal commission and default account flags`() = runBlocking {
        val now = System.currentTimeMillis()
        repository.saveTransaction(null, TransactionType.DEPOSIT, 2L, 10_000_000L, "SDG", "رصيد بنكك", "", now).getOrThrow()
        val mainId = repository.saveTransaction(
            existingId = null,
            type = TransactionType.WITHDRAWAL,
            accountId = 2L,
            amountMinor = 4_000_000L,
            currencyCode = "SDG",
            description = "تحويل بعمولة",
            notes = "",
            date = now + 500,
            commissionMinor = 150_000L
        ).getOrThrow()

        val backupFile = File(tempDir, "commission_v2.zip")
        val uri = Uri.fromFile(backupFile)
        backupManager.createBackupToUri(uri, null).getOrThrow()

        // Mutate DB before restore
        repository.saveTransaction(null, TransactionType.DEPOSIT, 1L, 50_000L, "SDG", "تغيير مؤقت", "", now).getOrThrow()
        backupManager.restoreFromUri(uri, null).getOrThrow()

        val bankak = repository.observeAccount(2L).first()!!
        assertTrue(bankak.isDefault)
        assertEquals(5_850_000L, bankak.balances.first { it.currencyCode == "SDG" }.amountMinor)

        val restoredMain = repository.observeTransaction(mainId).first()!!
        assertEquals(150_000L, restoredMain.commissionAmountMinor)
        val restoredTxs = repository.observeTransactions().first()
        val restoredCommission = restoredTxs.first { it.parentTransactionId == mainId }
        assertEquals(FinanceRepository.BANK_COMMISSION_CATEGORY, restoredCommission.category)
        assertEquals(150_000L, restoredCommission.amountMinor)
    }
}
