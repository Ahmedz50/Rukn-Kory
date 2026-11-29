package com.example

import android.content.Context
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.db.AppDatabase
import com.example.data.repository.FinanceRepository
import com.example.domain.model.AccountType
import com.example.domain.model.DebtStatus
import com.example.domain.model.DebtType
import com.example.domain.model.ReportType
import com.example.domain.model.TransactionType
import com.example.domain.util.MoneyFormatter
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class FinanceRepositoryRobolectricTest {

    private lateinit var db: AppDatabase
    private lateinit var repository: FinanceRepository

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .addCallback(object : RoomDatabase.Callback() {
                override fun onCreate(db: SupportSQLiteDatabase) {
                    super.onCreate(db)
                    AppDatabase.seedDefaults(db)
                }
            })
            .build()
        repository = FinanceRepository(db)
        runBlocking { repository.ensureSeeded() }
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun `deposit withdrawal edit and delete recalculate account balance accurately`() = runBlocking {
        // 1. Deposit 500 SDG to Cash (id=1)
        val depId = repository.saveTransaction(
            existingId = null,
            type = TransactionType.DEPOSIT,
            accountId = 1L,
            amountMinor = 50_000L,
            currencyCode = "SDG",
            description = "مبيعات قطع غيار",
            notes = "",
            date = System.currentTimeMillis()
        ).getOrThrow()

        var cash = repository.observeAccount(1L).first()!!
        assertEquals(50_000L, cash.balances.first { it.currencyCode == "SDG" }.amountMinor)

        // 2. Withdraw 150 SDG
        val withId = repository.saveTransaction(
            existingId = null,
            type = TransactionType.WITHDRAWAL,
            accountId = 1L,
            amountMinor = 15_000L,
            currencyCode = "SDG",
            description = "مصروف نقل",
            notes = "",
            date = System.currentTimeMillis()
        ).getOrThrow()

        cash = repository.observeAccount(1L).first()!!
        assertEquals(35_000L, cash.balances.first { it.currencyCode == "SDG" }.amountMinor)

        // 3. Edit withdrawal to 200 SDG
        repository.saveTransaction(
            existingId = withId,
            type = TransactionType.WITHDRAWAL,
            accountId = 1L,
            amountMinor = 20_000L,
            currencyCode = "SDG",
            description = "مصروف نقل معدل",
            notes = "",
            date = System.currentTimeMillis()
        ).getOrThrow()

        cash = repository.observeAccount(1L).first()!!
        assertEquals(30_000L, cash.balances.first { it.currencyCode == "SDG" }.amountMinor)

        // 4. Delete deposit -> balance becomes -200 SDG
        repository.deleteTransaction(depId).getOrThrow()
        cash = repository.observeAccount(1L).first()!!
        assertEquals(-20_000L, cash.balances.first { it.currencyCode == "SDG" }.amountMinor)
    }

    @Test
    fun `multi currency balances stay independent unless exchange rate is set`() = runBlocking {
        repository.saveTransaction(
            existingId = null,
            type = TransactionType.DEPOSIT,
            accountId = 1L,
            amountMinor = 100_000L, // 1,000 SDG
            currencyCode = "SDG",
            description = "مبيعات نقدية",
            notes = "",
            date = System.currentTimeMillis()
        ).getOrThrow()

        repository.saveTransaction(
            existingId = null,
            type = TransactionType.DEPOSIT,
            accountId = 2L,
            amountMinor = 10_000L, // 100 USD
            currencyCode = "USD",
            description = "تحويل دولار",
            notes = "",
            date = System.currentTimeMillis()
        ).getOrThrow()

        var dashboard = repository.observeDashboardSummary().first()
        assertEquals(2, dashboard.totalBalancesByCurrency.size)
        assertNull(dashboard.estimatedBaseTotalMinor)

        // Configure USD -> SDG exchange rate: 1 USD = 2500 SDG
        val rate = MoneyFormatter.parseExchangeRateScaled("2500")!!
        repository.updateCurrencyExchangeRate("USD", rate).getOrThrow()

        dashboard = repository.observeDashboardSummary().first()
        assertNotNull(dashboard.estimatedBaseTotalMinor)
        // 1,000 + (100 * 2500) = 251,000.00 SDG -> 25,100,000 minor units
        assertEquals(25_100_000L, dashboard.estimatedBaseTotalMinor)
    }

    @Test
    fun `debt partial and full payment update remaining and post to account`() = runBlocking {
        val personId = repository.addPerson("أحمد محمد", "0912345678", "ورشة السلام").getOrThrow()
        val debtId = repository.addDebt(
            personId = personId,
            debtType = DebtType.RECEIVABLE,
            amountMinor = 100_000L,
            currencyCode = "SDG",
            accountId = null,
            postAccountTransaction = false,
            description = "دين طقم كلتش",
            date = System.currentTimeMillis()
        ).getOrThrow()

        // Overpayment without adjustment flag must fail
        val overpay = repository.recordDebtPayment(
            debtId = debtId,
            amountMinor = 120_000L,
            accountId = 1L,
            postAccountTransaction = true,
            paymentDate = System.currentTimeMillis(),
            description = "دفعة زائدة",
            isDocumentedAdjustment = false
        )
        assertTrue(overpay.isFailure)

        // Partial payment 400 SDG into Bankak (id=2)
        repository.recordDebtPayment(
            debtId = debtId,
            amountMinor = 40_000L,
            accountId = 2L,
            postAccountTransaction = true,
            paymentDate = System.currentTimeMillis(),
            description = "دفعة أولى",
            isDocumentedAdjustment = false
        ).getOrThrow()

        var debt = repository.observeDebt(debtId).first()!!
        assertEquals(40_000L, debt.paidAmountMinor)
        assertEquals(60_000L, debt.remainingAmountMinor)
        assertEquals(DebtStatus.PARTIALLY_PAID, debt.status)

        // Full remaining payment 600 SDG into Bankak
        repository.recordDebtPayment(
            debtId = debtId,
            amountMinor = 60_000L,
            accountId = 2L,
            postAccountTransaction = true,
            paymentDate = System.currentTimeMillis(),
            description = "سداد باقي المبلغ",
            isDocumentedAdjustment = false
        ).getOrThrow()

        debt = repository.observeDebt(debtId).first()!!
        assertEquals(100_000L, debt.paidAmountMinor)
        assertEquals(0L, debt.remainingAmountMinor)
        assertEquals(DebtStatus.PAID, debt.status)

        val bankak = repository.observeAccount(2L).first()!!
        assertEquals(100_000L, bankak.balances.first { it.currencyCode == "SDG" }.amountMinor)
    }

    @Test
    fun `cannot delete account with existing transactions but can disable it`() = runBlocking {
        val accId = repository.addAccount("خزينة إضافية", AccountType.OTHER).getOrThrow()
        repository.saveTransaction(
            existingId = null,
            type = TransactionType.DEPOSIT,
            accountId = accId,
            amountMinor = 5_000L,
            currencyCode = "SDG",
            description = "رصيد افتتاحي",
            notes = "",
            date = System.currentTimeMillis()
        ).getOrThrow()

        assertTrue(repository.deleteAccountIfUnused(accId).isFailure)
        repository.setAccountActive(accId, false).getOrThrow()
        assertEquals(false, repository.observeAccount(accId).first()!!.isActive)
    }

    @Test
    fun `daily report aggregates deposits withdrawals and net movement accurately`() = runBlocking {
        val now = System.currentTimeMillis()
        repository.saveTransaction(null, TransactionType.DEPOSIT, 1L, 80_000L, "SDG", "إيداع 1", "", now).getOrThrow()
        repository.saveTransaction(null, TransactionType.WITHDRAWAL, 1L, 30_000L, "SDG", "سحب 1", "", now).getOrThrow()

        val report = repository.buildReport(ReportType.DAILY, null, null, null)
        val sdg = report.currencySummaries.first { it.currencyCode == "SDG" }
        assertEquals(80_000L, sdg.totalDepositsMinor)
        assertEquals(30_000L, sdg.totalWithdrawalsMinor)
        assertEquals(50_000L, sdg.netMinor)
        assertEquals(2, sdg.transactionCount)
    }
}
