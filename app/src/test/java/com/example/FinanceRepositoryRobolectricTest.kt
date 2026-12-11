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

    @Test
    fun `default accounts seed Kash Bankak Okash Fawri as default without duplicates`() = runBlocking {
        repository.ensureSeeded()
        repository.ensureSeeded()

        val accounts = repository.observeAccounts().first()
        assertEquals(4, accounts.size)
        assertEquals(listOf("كاش", "بنكك", "أوكاش", "فوري"), accounts.map { it.name })
        assertEquals(
            listOf(AccountType.CASH, AccountType.BANKAK, AccountType.OKASH, AccountType.FAWRI),
            accounts.map { it.accountType }
        )
        assertTrue(accounts.all { it.isDefault })
    }

    @Test
    fun `account deletion enforces empty non-default, non-zero balance, linked records, and default protection`() = runBlocking {
        // 1. Default accounts cannot be deleted even with 0 balance & 0 transactions
        for (defaultAccId in listOf(1L, 2L, 3L, 4L)) {
            val res = repository.deleteAccount(defaultAccId)
            assertTrue(res.isFailure)
            val err = res.exceptionOrNull() as? com.example.data.repository.AccountDeletionBlockedException
            assertNotNull(err)
            assertEquals(com.example.data.repository.AccountDeleteBlockedReason.DEFAULT_ACCOUNT, err?.reason)
        }

        // 2. Empty non-default account can be deleted cleanly
        val emptyAccId = repository.addAccount("حساب مؤقت", AccountType.OTHER).getOrThrow()
        val delEmpty = repository.deleteAccount(emptyAccId)
        assertTrue(delEmpty.isSuccess)
        assertNull(repository.observeAccount(emptyAccId).first())

        // 3. Account with non-zero balance is blocked with NON_ZERO_BALANCE
        val nonZeroAccId = repository.addAccount("حساب برصيد", AccountType.BANKAK).getOrThrow()
        repository.saveTransaction(null, TransactionType.DEPOSIT, nonZeroAccId, 25_000L, "SDG", "إيداع", "", System.currentTimeMillis()).getOrThrow()
        val resNonZero = repository.deleteAccount(nonZeroAccId)
        assertTrue(resNonZero.isFailure)
        val errNonZero = resNonZero.exceptionOrNull() as? com.example.data.repository.AccountDeletionBlockedException
        assertEquals(com.example.data.repository.AccountDeleteBlockedReason.NON_ZERO_BALANCE, errNonZero?.reason)

        // 4. Account with 0 net balance but linked historical transactions is blocked with HAS_TRANSACTIONS
        repository.saveTransaction(null, TransactionType.WITHDRAWAL, nonZeroAccId, 25_000L, "SDG", "سحب كامل", "", System.currentTimeMillis()).getOrThrow()
        val resLinked = repository.deleteAccount(nonZeroAccId)
        assertTrue(resLinked.isFailure)
        val errLinked = resLinked.exceptionOrNull() as? com.example.data.repository.AccountDeletionBlockedException
        assertEquals(com.example.data.repository.AccountDeleteBlockedReason.HAS_TRANSACTIONS, errLinked?.reason)
        assertEquals(2, errLinked?.txCount)

        // Transactions remain intact and hiding still works
        repository.setAccountActive(nonZeroAccId, false).getOrThrow()
        assertEquals(false, repository.observeAccount(nonZeroAccId).first()?.isActive)
        assertEquals(2, repository.observeTransactions().first().count { it.accountId == nonZeroAccId })
    }

    @Test
    fun `bank withdrawal with commission deducts once, creates linked expense, and avoids double counting`() = runBlocking {
        val now = System.currentTimeMillis()
        // Deposit 200,000 minor (2,000.00 SDG) into Bankak (id = 2)
        repository.saveTransaction(null, TransactionType.DEPOSIT, 2L, 20_000_000L, "SDG", "تغذية بنكك", "", now).getOrThrow()

        // Withdraw 100,000 + 2,500 commission (10,000,000 + 250,000 minor)
        val mainWithdrawId = repository.saveTransaction(
            existingId = null,
            type = TransactionType.WITHDRAWAL,
            accountId = 2L,
            amountMinor = 10_000_000L,
            currencyCode = "SDG",
            description = "سحب لمورد قطع غيار",
            notes = "",
            date = now + 1000,
            commissionMinor = 250_000L
        ).getOrThrow()

        val txs = repository.observeTransactions().first().filter { it.accountId == 2L }
        assertEquals(3, txs.size)

        val mainTx = txs.first { it.id == mainWithdrawId }
        assertEquals(10_000_000L, mainTx.amountMinor)
        assertEquals(250_000L, mainTx.commissionAmountMinor)
        assertEquals(10_250_000L, mainTx.totalDeductedMinor)

        val commissionChild = txs.first { it.parentTransactionId == mainWithdrawId }
        assertEquals(TransactionType.WITHDRAWAL, commissionChild.type)
        assertEquals(250_000L, commissionChild.amountMinor)
        assertEquals(FinanceRepository.BANK_COMMISSION_CATEGORY, commissionChild.category)
        assertEquals(0L, commissionChild.commissionAmountMinor)

        // Bankak balance = 20,000,000 - 10,000,000 - 250,000 = 9,750,000 (NO double deduction)
        val bankak = repository.observeAccount(2L).first()!!
        assertEquals(9_750_000L, bankak.balances.first { it.currencyCode == "SDG" }.amountMinor)

        // Report withdrawal total = 10,000,000 + 250,000 = 10,250,000; net = 9,750,000; totalCommissionMinor = 250,000
        val report = repository.buildReport(ReportType.DAILY, null, null, null)
        val sdg = report.currencySummaries.first { it.currencyCode == "SDG" }
        assertEquals(20_000_000L, sdg.totalDepositsMinor)
        assertEquals(10_250_000L, sdg.totalWithdrawalsMinor)
        assertEquals(250_000L, sdg.totalCommissionMinor)
        assertEquals(9_750_000L, sdg.netMinor)

        // Cash withdrawal ignores commission even if passed
        val cashWithdrawId = repository.saveTransaction(
            existingId = null,
            type = TransactionType.WITHDRAWAL,
            accountId = 1L, // CASH
            amountMinor = 50_000L,
            currencyCode = "SDG",
            description = "سحب كاش",
            notes = "",
            date = now + 2000,
            commissionMinor = 1_000L
        ).getOrThrow()
        val cashTx = repository.observeTransaction(cashWithdrawId).first()!!
        assertEquals(0L, cashTx.commissionAmountMinor)
        assertEquals(-50_000L, repository.observeAccount(1L).first()!!.balances.first().amountMinor)

        // Edit main withdrawal commission to 400_000 -> updates child & balance accurately
        repository.saveTransaction(
            existingId = mainWithdrawId,
            type = TransactionType.WITHDRAWAL,
            accountId = 2L,
            amountMinor = 10_000_000L,
            currencyCode = "SDG",
            description = "سحب معدل لمورد",
            notes = "",
            date = now + 1000,
            commissionMinor = 400_000L
        ).getOrThrow()
        assertEquals(9_600_000L, repository.observeAccount(2L).first()!!.balances.first { it.currencyCode == "SDG" }.amountMinor)

        // Delete main withdrawal -> cascades child commission and restores full 20,000,000 balance
        repository.deleteTransaction(mainWithdrawId).getOrThrow()
        assertEquals(20_000_000L, repository.observeAccount(2L).first()!!.balances.first { it.currencyCode == "SDG" }.amountMinor)
        assertNull(repository.observeTransaction(commissionChild.id).first())
    }
}
