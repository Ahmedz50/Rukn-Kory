package com.example

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.core.content.res.ResourcesCompat
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.db.AppDatabase
import com.example.data.local.preferences.UserPreferencesRepository
import com.example.data.repository.FinanceRepository
import com.example.di.AppContainer
import com.example.domain.model.AccountType
import com.example.domain.model.DebtType
import com.example.domain.model.TransactionType
import com.example.ui.navigation.AlRuknAppShell
import com.example.ui.screens.accounts.AccountsScreen
import com.example.ui.screens.accounts.AccountsViewModel
import com.example.ui.screens.dashboard.DashboardScreen
import com.example.ui.screens.dashboard.DashboardViewModel
import com.example.ui.screens.debts.DebtFormScreen
import com.example.ui.screens.debts.DebtPaymentFormScreen
import com.example.ui.screens.debts.DebtsViewModel
import com.example.ui.screens.transactions.TransactionFormScreen
import com.example.ui.screens.transactions.TransactionFormViewModel
import com.example.ui.theme.AlRuknTheme
import com.example.ui.theme.AppTypography
import com.example.ui.theme.CairoFontFamily
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class AlRuknUiRobolectricTest {

    @get:Rule
    val composeRule = createComposeRule()

    private lateinit var context: Context
    private lateinit var db: AppDatabase
    private lateinit var prefs: UserPreferencesRepository
    private lateinit var repository: FinanceRepository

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
        runBlocking { repository.ensureSeeded() }
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun `cairo font resources load across all weights and apply to AppTypography`() {
        assertNotNull(ResourcesCompat.getFont(context, R.font.cairo))
        assertNotNull(ResourcesCompat.getFont(context, R.font.cairo_500))
        assertNotNull(ResourcesCompat.getFont(context, R.font.cairo_600))
        assertNotNull(ResourcesCompat.getFont(context, R.font.cairo_700))

        assertEquals(CairoFontFamily, AppTypography.displayLarge.fontFamily)
        assertEquals(CairoFontFamily, AppTypography.headlineLarge.fontFamily)
        assertEquals(CairoFontFamily, AppTypography.titleMedium.fontFamily)
        assertEquals(CairoFontFamily, AppTypography.bodyMedium.fontFamily)
        assertEquals(CairoFontFamily, AppTypography.labelSmall.fontFamily)
    }

    @Test
    fun `dashboard hero total balance renders prominently for large amounts`() {
        runBlocking {
            repository.saveTransaction(
                existingId = null,
                type = TransactionType.DEPOSIT,
                accountId = 2L,
                amountMinor = 987_654_321_00L, // 987,654,321.00 SDG
                currencyCode = "SDG",
                description = "إيداع كبير",
                notes = "",
                date = System.currentTimeMillis()
            ).getOrThrow()
        }

        val vm = DashboardViewModel(repository)
        composeRule.setContent {
            AlRuknTheme {
                DashboardScreen(
                    viewModel = vm,
                    onQuickDeposit = {},
                    onQuickWithdrawal = {},
                    onQuickAddDebt = {},
                    onQuickPayDebt = {},
                    onOpenAccounts = {},
                    onOpenAccountDetail = {},
                    onOpenTransactions = {},
                    onOpenTransactionDetail = {},
                    onOpenDebts = {}
                )
            }
        }
        composeRule.waitUntil(timeoutMillis = 15_000) {
            composeRule.onAllNodesWithTag("dashboard_hero_total_balance").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("dashboard_hero_total_balance").assertIsDisplayed()
        composeRule.onNodeWithText("إجمالي الأرصدة الحالية").assertIsDisplayed()
    }

    @Test
    fun `transaction form toggles bank commission by account and type and scrolls to save button`() {
        val vm = TransactionFormViewModel(
            repository = repository,
            preferences = prefs,
            editTxId = null,
            initialType = TransactionType.WITHDRAWAL,
            initialAccountId = 2L // BANKAK
        )

        composeRule.setContent {
            AlRuknTheme {
                TransactionFormScreen(
                    viewModel = vm,
                    onBack = {},
                    onSavedSuccess = {}
                )
            }
        }

        composeRule.waitUntil(timeoutMillis = 15_000) {
            composeRule.onAllNodesWithTag("transaction_commission_input").fetchSemanticsNodes().isNotEmpty()
        }

        // Bankak + Withdrawal -> Commission field visible
        assertTrue(vm.uiState.value.showCommissionField)
        composeRule.onNodeWithTag("transaction_commission_input").performScrollTo().assertIsDisplayed()

        // Enter commission and verify Cash hides & clears it
        composeRule.onNodeWithTag("transaction_commission_input").performTextInput("2500")
        composeRule.waitForIdle()
        assertEquals("2500", vm.uiState.value.form.commissionInput)

        vm.onAccountChange(1L) // CASH
        composeRule.waitForIdle()
        assertFalse(vm.uiState.value.showCommissionField)
        assertEquals("", vm.uiState.value.form.commissionInput)
        assertEquals(0, composeRule.onAllNodesWithTag("transaction_commission_input").fetchSemanticsNodes().size)

        // Switch to Okash (id = 3) -> Commission visible again
        vm.onAccountChange(3L)
        composeRule.waitForIdle()
        assertTrue(vm.uiState.value.showCommissionField)
        composeRule.onNodeWithTag("transaction_commission_input").performScrollTo().assertIsDisplayed()

        // Save button scrolls into view reliably
        composeRule.onNodeWithTag("save_transaction_button").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun `debt form and quick payment highlight selected customer, switch customers, and keep state on edit`() {
        val (p1, p2, d1) = runBlocking {
            val person1 = repository.addPerson("العميل الأول", "0911111111", "").getOrThrow()
            val person2 = repository.addPerson("العميل الثاني", "0922222222", "").getOrThrow()
            val debt1 = repository.addDebt(person1, DebtType.RECEIVABLE, 50_000L, "SDG", null, false, "دين العميل الأول", System.currentTimeMillis()).getOrThrow()
            repository.addDebt(person2, DebtType.RECEIVABLE, 75_000L, "SDG", null, false, "دين العميل الثاني", System.currentTimeMillis()).getOrThrow()
            Triple(person1, person2, debt1)
        }

        val debtsVm = DebtsViewModel(repository)

        composeRule.setContent {
            AlRuknTheme {
                DebtFormScreen(
                    viewModel = debtsVm,
                    initialPersonId = p1,
                    initialDebtType = DebtType.RECEIVABLE,
                    onBack = {},
                    onSaved = {}
                )
            }
        }

        composeRule.waitUntil(timeoutMillis = 15_000) {
            composeRule.onAllNodesWithTag("customer_selected_badge_$p1", useUnmergedTree = true)
                .fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("customer_selected_badge_$p1", useUnmergedTree = true).assertIsDisplayed()

        // Edit amount & description -> selection of p1 must remain intact
        composeRule.onNodeWithTag("debt_amount_input").performScrollTo().performTextInput("1500")
        composeRule.onNodeWithTag("debt_description_input").performScrollTo().performTextInput("بضاعة")
        composeRule.onNodeWithTag("customer_selected_badge_$p1", useUnmergedTree = true)
            .performScrollTo()
            .assertIsDisplayed()

        // Switch to p2 -> selection indicator moves to p2
        composeRule.onNodeWithTag("customer_option_$p2").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("customer_selected_badge_$p2", useUnmergedTree = true).assertIsDisplayed()
        assertEquals(
            0,
            composeRule.onAllNodesWithTag("customer_selected_badge_$p1", useUnmergedTree = true)
                .fetchSemanticsNodes().size
        )

        composeRule.onNodeWithTag("save_debt_button").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun `debt payment quick mode supports customer switching and highlighting`() {
        val (p1, p2) = runBlocking {
            val person1 = repository.addPerson("العميل الأول", "0911111111", "").getOrThrow()
            val person2 = repository.addPerson("العميل الثاني", "0922222222", "").getOrThrow()
            repository.addDebt(person1, DebtType.RECEIVABLE, 50_000L, "SDG", null, false, "دين العميل الأول", System.currentTimeMillis()).getOrThrow()
            repository.addDebt(person2, DebtType.RECEIVABLE, 75_000L, "SDG", null, false, "دين العميل الثاني", System.currentTimeMillis()).getOrThrow()
            person1 to person2
        }

        val debtsVm = DebtsViewModel(repository)
        composeRule.setContent {
            AlRuknTheme {
                DebtPaymentFormScreen(
                    debtId = 0L, // Quick Pay Debt mode
                    isFullDefault = false,
                    viewModel = debtsVm,
                    onBack = {},
                    onSaved = {}
                )
            }
        }
        composeRule.waitUntil(timeoutMillis = 15_000) {
            composeRule.onAllNodesWithTag("selected_payment_customer_card").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("selected_payment_customer_card").assertIsDisplayed()
        composeRule.onNodeWithTag("customer_option_$p2").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("customer_selected_badge_$p2", useUnmergedTree = true)
            .performScrollTo()
            .assertIsDisplayed()
        assertEquals(
            0,
            composeRule.onAllNodesWithTag("customer_selected_badge_$p1", useUnmergedTree = true)
                .fetchSemanticsNodes().size
        )
        composeRule.onNodeWithTag("save_payment_button").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun `accounts screen triggers deletion dialog and protects default accounts`() {
        val accountsVm = AccountsViewModel(repository)
        composeRule.setContent {
            AlRuknTheme {
                AccountsScreen(
                    viewModel = accountsVm,
                    onBack = {},
                    onOpenAccountDetail = {}
                )
            }
        }
        composeRule.waitUntil(timeoutMillis = 15_000) {
            composeRule.onAllNodesWithTag("delete_account_1").fetchSemanticsNodes().isNotEmpty()
        }

        // Click delete on default Cash account (id=1) -> blocks with explanation dialog
        composeRule.onNodeWithTag("delete_account_1").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("حساب أساسي محمي").assertIsDisplayed()
        composeRule.onNodeWithText("إغلاق").performClick()
    }

    @Test
    fun `app shell navigates smoothly between main tabs without crash`() {
        val app = context.applicationContext as? AlRuknApplication
        val ownsContainer = app == null
        val container = app?.container ?: AppContainer(context)
        composeRule.setContent {
            AlRuknTheme {
                AlRuknAppShell(container = container)
            }
        }
        composeRule.waitUntil(timeoutMillis = 15_000) {
            composeRule.onAllNodesWithTag("nav_transactions").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("nav_transactions").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("nav_debts").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("nav_reports").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("nav_settings").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("nav_dashboard").performClick()
        composeRule.waitForIdle()
        if (ownsContainer) {
            container.database.close()
        }
    }
}
