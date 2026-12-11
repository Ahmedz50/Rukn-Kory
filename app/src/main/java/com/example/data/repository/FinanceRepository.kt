package com.example.data.repository

import androidx.room.withTransaction
import com.example.data.local.db.AppDatabase
import com.example.data.local.db.dao.AccountBalanceTuple
import com.example.data.local.db.dao.AccountTxCountTuple
import com.example.data.local.db.dao.DebtJoinedRow
import com.example.data.local.db.dao.DebtPaymentJoinedRow
import com.example.data.local.db.dao.TransactionJoinedRow
import com.example.data.local.db.entities.AccountEntity
import com.example.data.local.db.entities.CurrencyEntity
import com.example.data.local.db.entities.DebtEntity
import com.example.data.local.db.entities.DebtPaymentEntity
import com.example.data.local.db.entities.PersonEntity
import com.example.data.local.db.entities.SettingEntity
import com.example.data.local.db.entities.TransactionEntity
import com.example.domain.model.Account
import com.example.domain.model.AccountType
import com.example.domain.model.Currency
import com.example.domain.model.CurrencyAmount
import com.example.domain.model.CurrencyMovementSummary
import com.example.domain.model.DashboardSummary
import com.example.domain.model.DebtPaymentRecord
import com.example.domain.model.DebtRecord
import com.example.domain.model.DebtStatus
import com.example.domain.model.DebtType
import com.example.domain.model.Person
import com.example.domain.model.ReportData
import com.example.domain.model.ReportType
import com.example.domain.model.TransactionRecord
import com.example.domain.model.TransactionType
import com.example.domain.util.DateTimeUtils
import com.example.domain.util.MoneyFormatter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext

enum class AccountDeleteBlockedReason {
    DEFAULT_ACCOUNT,
    NON_ZERO_BALANCE,
    HAS_TRANSACTIONS,
    NOT_FOUND
}

class AccountDeletionBlockedException(
    val reason: AccountDeleteBlockedReason,
    val accountName: String,
    val txCount: Int,
    val nonZeroBalances: List<CurrencyAmount>,
    override val message: String
) : IllegalStateException(message)

class FinanceRepository(private val database: AppDatabase) {

    companion object {
        const val BANK_COMMISSION_CATEGORY = "عمولة بنكية"
    }

    private val accountDao = database.accountDao()
    private val currencyDao = database.currencyDao()
    private val personDao = database.personDao()
    private val transactionDao = database.transactionDao()
    private val debtDao = database.debtDao()
    private val settingDao = database.settingDao()

    suspend fun ensureSeeded() {
        if (accountDao.count() == 0 || currencyDao.count() == 0) {
            val now = System.currentTimeMillis()
            database.withTransaction {
                if (currencyDao.count() == 0) {
                    currencyDao.insertAll(
                        listOf(
                            CurrencyEntity("SDG", "جنيه سوداني", "ج.س", true, 10_000L, true, now),
                            CurrencyEntity("USD", "دولار أمريكي", "$", false, null, true, now),
                            CurrencyEntity("AED", "درهم إماراتي", "د.إ", false, null, true, now)
                        )
                    )
                }
                if (accountDao.count() == 0) {
                    accountDao.insertAll(
                        listOf(
                            AccountEntity(1L, "كاش", AccountType.CASH, isActive = true, isDefault = true, createdAt = now),
                            AccountEntity(2L, "بنكك", AccountType.BANKAK, isActive = true, isDefault = true, createdAt = now),
                            AccountEntity(3L, "أوكاش", AccountType.OKASH, isActive = true, isDefault = true, createdAt = now),
                            AccountEntity(4L, "فوري", AccountType.FAWRI, isActive = true, isDefault = true, createdAt = now)
                        )
                    )
                }
            }
        }
    }

    fun observeCurrencies(): Flow<List<Currency>> =
        currencyDao.observeAll().map { list -> list.map { it.toDomain() } }

    fun observeActiveCurrencies(): Flow<List<Currency>> =
        currencyDao.observeActive().map { list -> list.map { it.toDomain() } }

    fun observeAccounts(): Flow<List<Account>> = combine(
        accountDao.observeAll(),
        accountDao.observeAccountBalances(),
        accountDao.observeAccountTxCounts()
    ) { accounts, balances, counts ->
        mapAccounts(accounts, balances, counts)
    }

    fun observeActiveAccounts(): Flow<List<Account>> = combine(
        accountDao.observeActive(),
        accountDao.observeAccountBalances(),
        accountDao.observeAccountTxCounts()
    ) { accounts, balances, counts ->
        mapAccounts(accounts, balances, counts)
    }

    fun observeAccount(accountId: Long): Flow<Account?> = combine(
        accountDao.observeById(accountId),
        accountDao.observeAccountBalances(),
        accountDao.observeAccountTxCounts()
    ) { entity, balances, counts ->
        entity?.let { mapAccounts(listOf(it), balances, counts).firstOrNull() }
    }

    fun observePersons(): Flow<List<Person>> =
        personDao.observeAll().map { list -> list.map { it.toDomain() } }

    fun observePerson(personId: Long): Flow<Person?> =
        personDao.observeById(personId).map { it?.toDomain() }

    fun observeTransactions(): Flow<List<TransactionRecord>> =
        transactionDao.observeAllJoined().map { rows -> rows.map { it.toDomain() } }

    fun observeTransaction(id: Long): Flow<TransactionRecord?> =
        transactionDao.observeJoinedById(id).map { it?.toDomain() }

    fun observeDebts(): Flow<List<DebtRecord>> =
        debtDao.observeAllJoined().map { rows -> rows.map { it.toDomain() } }

    fun observeDebt(debtId: Long): Flow<DebtRecord?> =
        debtDao.observeJoinedById(debtId).map { it?.toDomain() }

    fun observeDebtPayments(debtId: Long): Flow<List<DebtPaymentRecord>> =
        debtDao.observePaymentsForDebt(debtId).map { rows -> rows.map { it.toDomain() } }

    fun observeDashboardSummary(): Flow<DashboardSummary> = combine(
        observeAccounts(),
        observeTransactions(),
        observeDebts(),
        observeCurrencies()
    ) { accounts, transactions, debts, currencies ->
        val baseCurrency = currencies.firstOrNull { it.isBase }?.code ?: "SDG"

        val totalBalancesByCurrency = aggregateAccountBalances(accounts)
        val cashBalances = aggregateAccountBalances(accounts.filter { it.accountType == AccountType.CASH })
        val bankakBalances = aggregateAccountBalances(accounts.filter { it.accountType == AccountType.BANKAK })
        val otherAccountsBalances = aggregateAccountBalances(
            accounts.filter { it.accountType != AccountType.CASH && it.accountType != AccountType.BANKAK }
        )

        // Only calculate estimated total in base currency if user explicitly set exchange rates for all present non-base currencies
        val estimatedBaseTotal = calculateBaseTotalIfConfigured(
            balances = totalBalancesByCurrency,
            currencies = currencies,
            baseCode = baseCurrency
        )

        val openDebts = debts.filter { it.remainingAmountMinor > 0L }
        val receivablesByCurrency = openDebts
            .filter { it.debtType == DebtType.RECEIVABLE }
            .groupBy { it.currencyCode }
            .map { (code, list) -> CurrencyAmount(code, list.sumOf { it.remainingAmountMinor }) }
            .sortedBy { it.currencyCode }

        val payablesByCurrency = openDebts
            .filter { it.debtType == DebtType.PAYABLE }
            .groupBy { it.currencyCode }
            .map { (code, list) -> CurrencyAmount(code, list.sumOf { it.remainingAmountMinor }) }
            .sortedBy { it.currencyCode }

        val todayStart = DateTimeUtils.startOfDay()
        val todayEnd = DateTimeUtils.endOfDay()
        val todayTxs = transactions.filter { it.date in todayStart..todayEnd }
        val todaySummary = summarizeTransactionsByCurrency(todayTxs)

        DashboardSummary(
            totalBalancesByCurrency = totalBalancesByCurrency,
            estimatedBaseTotalMinor = estimatedBaseTotal,
            baseCurrencyCode = baseCurrency,
            cashBalances = cashBalances,
            bankakBalances = bankakBalances,
            otherAccountsBalances = otherAccountsBalances,
            accounts = accounts,
            receivablesByCurrency = receivablesByCurrency,
            payablesByCurrency = payablesByCurrency,
            todaySummaryByCurrency = todaySummary,
            todayTotalTransactions = todayTxs.size,
            recentTransactions = transactions.take(8)
        )
    }

    suspend fun buildReport(
        reportType: ReportType,
        startDate: Long?,
        endDate: Long?,
        accountId: Long?
    ): ReportData = withContext(Dispatchers.Default) {
        val allTransactions = observeTransactions().first()
        val allDebts = observeDebts().first()
        val accounts = observeAccounts().first()

        val now = System.currentTimeMillis()
        val (effectiveStart, effectiveEnd) = when (reportType) {
            ReportType.DAILY -> DateTimeUtils.startOfDay() to DateTimeUtils.endOfDay()
            ReportType.WEEKLY -> DateTimeUtils.startOfCurrentWeek() to DateTimeUtils.endOfDay()
            ReportType.MONTHLY -> DateTimeUtils.startOfCurrentMonth() to DateTimeUtils.endOfDay()
            ReportType.CUSTOM_RANGE -> startDate to endDate
            else -> startDate to endDate
        }

        val filteredTxs = when (reportType) {
            ReportType.DAILY, ReportType.WEEKLY, ReportType.MONTHLY, ReportType.CUSTOM_RANGE -> {
                allTransactions.filter { tx ->
                    (effectiveStart == null || tx.date >= effectiveStart) &&
                        (effectiveEnd == null || tx.date <= effectiveEnd)
                }
            }
            ReportType.DEPOSITS -> {
                allTransactions.filter { tx ->
                    tx.type == TransactionType.DEPOSIT &&
                        (effectiveStart == null || tx.date >= effectiveStart) &&
                        (effectiveEnd == null || tx.date <= effectiveEnd)
                }
            }
            ReportType.WITHDRAWALS -> {
                allTransactions.filter { tx ->
                    tx.type == TransactionType.WITHDRAWAL &&
                        (effectiveStart == null || tx.date >= effectiveStart) &&
                        (effectiveEnd == null || tx.date <= effectiveEnd)
                }
            }
            ReportType.ACCOUNT_MOVEMENT -> {
                allTransactions.filter { tx ->
                    (accountId == null || tx.accountId == accountId) &&
                        (effectiveStart == null || tx.date >= effectiveStart) &&
                        (effectiveEnd == null || tx.date <= effectiveEnd)
                }
            }
            ReportType.BY_CURRENCY -> {
                allTransactions.filter { tx ->
                    (effectiveStart == null || tx.date >= effectiveStart) &&
                        (effectiveEnd == null || tx.date <= effectiveEnd)
                }
            }
            ReportType.RECEIVABLES, ReportType.PAYABLES -> emptyList()
        }

        val filteredDebts = when (reportType) {
            ReportType.RECEIVABLES -> allDebts.filter { it.debtType == DebtType.RECEIVABLE }
            ReportType.PAYABLES -> allDebts.filter { it.debtType == DebtType.PAYABLE }
            else -> emptyList()
        }

        val summaries = if (reportType == ReportType.RECEIVABLES || reportType == ReportType.PAYABLES) {
            filteredDebts.groupBy { it.currencyCode }.map { (code, list) ->
                val original = list.sumOf { it.originalAmountMinor }
                val paid = list.sumOf { it.paidAmountMinor }
                val remaining = list.sumOf { it.remainingAmountMinor }
                CurrencyMovementSummary(
                    currencyCode = code,
                    totalDepositsMinor = paid,
                    totalWithdrawalsMinor = original,
                    netMinor = remaining,
                    transactionCount = list.size
                )
            }
        } else {
            summarizeTransactionsByCurrency(filteredTxs)
        }

        val accountName = accountId?.let { id -> accounts.firstOrNull { it.id == id }?.name }

        ReportData(
            reportType = reportType,
            generatedAt = now,
            startDate = effectiveStart,
            endDate = effectiveEnd,
            selectedAccountName = accountName,
            currencySummaries = summaries,
            transactions = filteredTxs,
            debts = filteredDebts,
            totalTransactionCount = if (reportType == ReportType.RECEIVABLES || reportType == ReportType.PAYABLES) {
                filteredDebts.size
            } else {
                filteredTxs.size
            }
        )
    }

    // --- Transactions ---

    suspend fun saveTransaction(
        existingId: Long?,
        type: TransactionType,
        accountId: Long,
        amountMinor: Long,
        currencyCode: String,
        description: String,
        notes: String,
        date: Long,
        personId: Long? = null,
        commissionMinor: Long = 0L
    ): Result<Long> = runCatching {
        require(amountMinor > 0L) { "المبلغ يجب أن يكون أكبر من صفر" }
        require(commissionMinor >= 0L) { "عمولة البنك لا يمكن أن تكون سالبة" }
        val cleanDesc = description.trim()
        require(cleanDesc.isNotEmpty()) { "يرجى إدخال البيان أو وصف العملية" }
        val account = accountDao.getByIdOnce(accountId)
            ?: error("الحساب المحدد غير موجود")
        require(existingId != null || account.isActive) { "الحساب المحدد معطل حالياً" }
        val currency = currencyDao.getByCodeOnce(currencyCode)
            ?: error("العملة المحددة غير موجودة")
        require(currency.isActive || existingId != null) { "العملة المحددة معطلة" }

        val effectiveCommission = if (type == TransactionType.WITHDRAWAL && account.accountType.isBankOrElectronic) {
            commissionMinor
        } else {
            0L
        }

        val now = System.currentTimeMillis()
        database.withTransaction {
            if (existingId == null) {
                val mainId = transactionDao.insert(
                    TransactionEntity(
                        type = type,
                        accountId = accountId,
                        personId = personId,
                        amount = amountMinor,
                        currencyCode = currencyCode,
                        description = cleanDesc,
                        notes = notes.trim(),
                        date = date,
                        createdAt = now,
                        updatedAt = now,
                        commissionAmount = effectiveCommission,
                        category = "",
                        parentTransactionId = null
                    )
                )
                if (effectiveCommission > 0L) {
                    transactionDao.insert(
                        TransactionEntity(
                            type = TransactionType.WITHDRAWAL,
                            accountId = accountId,
                            personId = personId,
                            amount = effectiveCommission,
                            currencyCode = currencyCode,
                            description = "عمولة بنكية — $cleanDesc",
                            notes = "عمولة بنكية مرتبطة بعملية السحب رقم #$mainId",
                            date = date,
                            createdAt = now,
                            updatedAt = now,
                            commissionAmount = 0L,
                            category = BANK_COMMISSION_CATEGORY,
                            parentTransactionId = mainId
                        )
                    )
                }
                mainId
            } else {
                val old = transactionDao.getByIdOnce(existingId)
                    ?: error("العملية المطلوب تعديلها غير موجودة")
                val isStandaloneCommissionChild =
                    old.category == BANK_COMMISSION_CATEGORY && old.parentTransactionId != null
                val finalCommission = if (isStandaloneCommissionChild) 0L else effectiveCommission

                transactionDao.update(
                    old.copy(
                        type = type,
                        accountId = accountId,
                        personId = personId,
                        amount = amountMinor,
                        currencyCode = currencyCode,
                        description = cleanDesc,
                        notes = notes.trim(),
                        date = date,
                        updatedAt = now,
                        commissionAmount = finalCommission
                    )
                )

                if (!isStandaloneCommissionChild) {
                    val existingChild = transactionDao.getByParentTransactionId(existingId)
                    if (finalCommission > 0L) {
                        if (existingChild != null) {
                            transactionDao.update(
                                existingChild.copy(
                                    type = TransactionType.WITHDRAWAL,
                                    accountId = accountId,
                                    personId = personId,
                                    amount = finalCommission,
                                    currencyCode = currencyCode,
                                    description = "عمولة بنكية — $cleanDesc",
                                    notes = "عمولة بنكية مرتبطة بعملية السحب رقم #$existingId",
                                    date = date,
                                    updatedAt = now,
                                    category = BANK_COMMISSION_CATEGORY,
                                    parentTransactionId = existingId
                                )
                            )
                        } else {
                            transactionDao.insert(
                                TransactionEntity(
                                    type = TransactionType.WITHDRAWAL,
                                    accountId = accountId,
                                    personId = personId,
                                    amount = finalCommission,
                                    currencyCode = currencyCode,
                                    description = "عمولة بنكية — $cleanDesc",
                                    notes = "عمولة بنكية مرتبطة بعملية السحب رقم #$existingId",
                                    date = date,
                                    createdAt = now,
                                    updatedAt = now,
                                    commissionAmount = 0L,
                                    category = BANK_COMMISSION_CATEGORY,
                                    parentTransactionId = existingId
                                )
                            )
                        }
                    } else if (existingChild != null) {
                        transactionDao.deleteByParentTransactionId(existingId)
                    }
                }
                existingId
            }
        }
    }

    suspend fun deleteTransaction(id: Long): Result<Unit> = runCatching {
        database.withTransaction {
            val existing = transactionDao.getByIdOnce(id)
                ?: error("العملية غير موجودة")
            if (existing.linkedDebtPaymentId != null) {
                error("هذه العملية مرتبطة بسداد دين؛ يرجى حذف السداد من صفحة تفاصيل الدين للحفاظ على دقة السجلات")
            }
            existing.parentTransactionId?.let { parentId ->
                transactionDao.getByIdOnce(parentId)?.let { parent ->
                    transactionDao.update(
                        parent.copy(
                            commissionAmount = 0L,
                            updatedAt = System.currentTimeMillis()
                        )
                    )
                }
            }
            transactionDao.deleteByParentTransactionId(id)
            transactionDao.deleteById(id)
        }
    }

    // --- Accounts ---

    suspend fun addAccount(name: String, accountType: AccountType): Result<Long> = runCatching {
        val cleanName = name.trim()
        require(cleanName.isNotEmpty()) { "يرجى إدخال اسم الحساب" }
        database.withTransaction {
            accountDao.insert(
                AccountEntity(
                    name = cleanName,
                    accountType = accountType,
                    isActive = true,
                    isDefault = false,
                    createdAt = System.currentTimeMillis()
                )
            )
        }
    }

    suspend fun renameAccount(accountId: Long, newName: String): Result<Unit> = runCatching {
        val cleanName = newName.trim()
        require(cleanName.isNotEmpty()) { "يرجى إدخال اسم الحساب" }
        database.withTransaction {
            accountDao.getByIdOnce(accountId) ?: error("الحساب غير موجود")
            accountDao.rename(accountId, cleanName)
        }
    }

    suspend fun setAccountActive(accountId: Long, active: Boolean): Result<Unit> = runCatching {
        database.withTransaction {
            accountDao.getByIdOnce(accountId) ?: error("الحساب غير موجود")
            accountDao.setActive(accountId, active)
        }
    }

    suspend fun deleteAccount(accountId: Long): Result<Unit> = runCatching {
        val allAccounts = observeAccounts().first()
        val domainAcc = allAccounts.firstOrNull { it.id == accountId }
        database.withTransaction {
            val entity = accountDao.getByIdOnce(accountId)
                ?: throw AccountDeletionBlockedException(
                    reason = AccountDeleteBlockedReason.NOT_FOUND,
                    accountName = "",
                    txCount = 0,
                    nonZeroBalances = emptyList(),
                    message = "الحساب غير موجود"
                )
            if (entity.isDefault) {
                throw AccountDeletionBlockedException(
                    reason = AccountDeleteBlockedReason.DEFAULT_ACCOUNT,
                    accountName = entity.name,
                    txCount = domainAcc?.transactionCount ?: 0,
                    nonZeroBalances = domainAcc?.balances?.filter { it.amountMinor != 0L } ?: emptyList(),
                    message = "الحساب (${entity.name}) حساب أساسي في النظام ولا يمكن حذفه؛ يمكنك فقط إخفاؤه أو تعطيله مع بقاء كافة السجلات محفوظة."
                )
            }
            val nonZeroBalances = (domainAcc?.balances ?: emptyList()).filter { it.amountMinor != 0L }
            if (nonZeroBalances.isNotEmpty()) {
                val summary = nonZeroBalances.joinToString("، ") {
                    MoneyFormatter.formatMinor(it.amountMinor, MoneyFormatter.currencyDisplayLabel(it.currencyCode))
                }
                throw AccountDeletionBlockedException(
                    reason = AccountDeleteBlockedReason.NON_ZERO_BALANCE,
                    accountName = entity.name,
                    txCount = domainAcc?.transactionCount ?: 0,
                    nonZeroBalances = nonZeroBalances,
                    message = "لا يمكن حذف الحساب (${entity.name}) لأن لديه رصيداً مالياً غير صفري ($summary). سيؤدي الحذف إلى فقدان توازن الأرصدة."
                )
            }
            val txCount = accountDao.countTransactionsForAccount(accountId)
            val debtPaymentCount = accountDao.countDebtPaymentsForAccount(accountId)
            if (txCount > 0 || debtPaymentCount > 0) {
                val totalLinks = txCount + debtPaymentCount
                throw AccountDeletionBlockedException(
                    reason = AccountDeleteBlockedReason.HAS_TRANSACTIONS,
                    accountName = entity.name,
                    txCount = totalLinks,
                    nonZeroBalances = emptyList(),
                    message = "لا يمكن حذف حساب يحتوي على عمليات أو دفعات سابقة ($totalLinks سجل). يمكنك تعطيله بدلاً من الحذف للحفاظ على التقارير."
                )
            }
            accountDao.deleteById(accountId)
        }
    }

    suspend fun deleteAccountIfUnused(accountId: Long): Result<Unit> = deleteAccount(accountId)

    // --- Persons ---

    suspend fun addPerson(name: String, phone: String?, notes: String): Result<Long> = runCatching {
        val cleanName = name.trim()
        require(cleanName.isNotEmpty()) { "يرجى إدخال اسم الشخص أو الجهة" }
        database.withTransaction {
            personDao.insert(
                PersonEntity(
                    name = cleanName,
                    phone = phone?.trim()?.takeIf { it.isNotEmpty() },
                    notes = notes.trim(),
                    createdAt = System.currentTimeMillis()
                )
            )
        }
    }

    suspend fun updatePerson(id: Long, name: String, phone: String?, notes: String): Result<Unit> = runCatching {
        val cleanName = name.trim()
        require(cleanName.isNotEmpty()) { "يرجى إدخال اسم الشخص أو الجهة" }
        database.withTransaction {
            val existing = personDao.getByIdOnce(id) ?: error("الشخص غير موجود")
            personDao.update(
                existing.copy(
                    name = cleanName,
                    phone = phone?.trim()?.takeIf { it.isNotEmpty() },
                    notes = notes.trim()
                )
            )
        }
    }

    // --- Debts & Payments ---

    suspend fun addDebt(
        personId: Long,
        debtType: DebtType,
        amountMinor: Long,
        currencyCode: String,
        accountId: Long?,
        postAccountTransaction: Boolean,
        description: String,
        date: Long
    ): Result<Long> = runCatching {
        require(amountMinor > 0L) { "المبلغ يجب أن يكون أكبر من صفر" }
        val cleanDesc = description.trim()
        require(cleanDesc.isNotEmpty()) { "يرجى إدخال بيان الدين" }
        val person = personDao.getByIdOnce(personId) ?: error("الشخص المحدد غير موجود")
        currencyDao.getByCodeOnce(currencyCode) ?: error("العملة غير موجودة")
        if (postAccountTransaction) {
            require(accountId != null) { "يرجى اختيار الحساب لتسجيل الحركة المالية" }
            accountDao.getByIdOnce(accountId) ?: error("الحساب المحدد غير موجود")
        }

        val now = System.currentTimeMillis()
        database.withTransaction {
            val debtId = debtDao.insertDebt(
                DebtEntity(
                    personId = personId,
                    debtType = debtType,
                    originalAmount = amountMinor,
                    currencyCode = currencyCode,
                    accountId = accountId,
                    description = cleanDesc,
                    date = date,
                    status = DebtStatus.OPEN,
                    createdAt = now,
                    updatedAt = now
                )
            )

            if (postAccountTransaction && accountId != null) {
                // RECEIVABLE (عليه): giving cash out -> WITHDRAWAL; PAYABLE (له): receiving cash/credit -> DEPOSIT
                val txType = if (debtType == DebtType.RECEIVABLE) {
                    TransactionType.WITHDRAWAL
                } else {
                    TransactionType.DEPOSIT
                }
                transactionDao.insert(
                    TransactionEntity(
                        type = txType,
                        accountId = accountId,
                        personId = personId,
                        amount = amountMinor,
                        currencyCode = currencyCode,
                        description = "قيد دين (${debtType.shortLabelAr} - ${person.name}): $cleanDesc",
                        notes = "حركة مرتبطة بالدين رقم #$debtId",
                        date = date,
                        createdAt = now,
                        updatedAt = now,
                        linkedDebtId = debtId
                    )
                )
            }
            debtId
        }
    }

    suspend fun recordDebtPayment(
        debtId: Long,
        amountMinor: Long,
        accountId: Long?,
        postAccountTransaction: Boolean,
        paymentDate: Long,
        description: String,
        isDocumentedAdjustment: Boolean
    ): Result<Long> = runCatching {
        require(amountMinor > 0L) { "مبلغ السداد يجب أن يكون أكبر من صفر" }
        val cleanDesc = description.trim().ifEmpty { "سداد دين" }
        if (postAccountTransaction) {
            require(accountId != null) { "يرجى اختيار الحساب الذي تم السداد منه أو إليه" }
            accountDao.getByIdOnce(accountId) ?: error("الحساب المحدد غير موجود")
        }

        val now = System.currentTimeMillis()
        database.withTransaction {
            val debt = debtDao.getDebtByIdOnce(debtId) ?: error("سجل الدين غير موجود")
            val person = personDao.getByIdOnce(debt.personId) ?: error("بيانات الشخص غير موجودة")
            val paidBefore = debtDao.getTotalPaidForDebt(debtId)
            val remainingBefore = (debt.originalAmount - paidBefore).coerceAtLeast(0L)

            if (amountMinor > remainingBefore && !isDocumentedAdjustment) {
                error(
                    "المبلغ المدخل (${MoneyFormatter.formatMinor(amountMinor, debt.currencyCode)}) أكبر من المتبقي (${MoneyFormatter.formatMinor(remainingBefore, debt.currencyCode)}). فعّل خيار التصحيح الموثق إذا كان هذا تعديلاً مقصوداً."
                )
            }
            if (isDocumentedAdjustment && description.trim().length < 4) {
                error("يرجى كتابة سبب واضح للتصحيح الموثق في حقل البيان")
            }

            val paymentId = debtDao.insertPayment(
                DebtPaymentEntity(
                    debtId = debtId,
                    accountId = accountId,
                    amount = amountMinor,
                    paymentDate = paymentDate,
                    description = cleanDesc,
                    isAdjustment = isDocumentedAdjustment,
                    createdAt = now
                )
            )

            val newPaidTotal = paidBefore + amountMinor
            val newStatus = when {
                newPaidTotal <= 0L -> DebtStatus.OPEN
                newPaidTotal < debt.originalAmount -> DebtStatus.PARTIALLY_PAID
                newPaidTotal == debt.originalAmount -> DebtStatus.PAID
                else -> DebtStatus.OVERPAID_ADJUSTED
            }
            debtDao.updateDebt(debt.copy(status = newStatus, updatedAt = now))

            if (postAccountTransaction && accountId != null) {
                // RECEIVABLE (عليه): customer pays shop -> DEPOSIT; PAYABLE (له): shop pays supplier -> WITHDRAWAL
                val txType = if (debt.debtType == DebtType.RECEIVABLE) {
                    TransactionType.DEPOSIT
                } else {
                    TransactionType.WITHDRAWAL
                }
                transactionDao.insert(
                    TransactionEntity(
                        type = txType,
                        accountId = accountId,
                        personId = debt.personId,
                        amount = amountMinor,
                        currencyCode = debt.currencyCode,
                        description = "سداد دين (${person.name}): $cleanDesc",
                        notes = "سداد مرتبط بالدين #$debtId",
                        date = paymentDate,
                        createdAt = now,
                        updatedAt = now,
                        linkedDebtId = debtId,
                        linkedDebtPaymentId = paymentId
                    )
                )
            }

            paymentId
        }
    }

    suspend fun deleteDebtPayment(paymentId: Long): Result<Unit> = runCatching {
        database.withTransaction {
            val allPayments = debtDao.getAllPaymentsOnce()
            val target = allPayments.firstOrNull { it.id == paymentId }
                ?: error("سجل السداد غير موجود")
            val debt = debtDao.getDebtByIdOnce(target.debtId) ?: error("الدين غير موجود")

            transactionDao.deleteByLinkedPaymentId(paymentId)
            debtDao.deletePaymentById(paymentId)

            val newPaidTotal = debtDao.getTotalPaidForDebt(debt.id)
            val newStatus = when {
                newPaidTotal <= 0L -> DebtStatus.OPEN
                newPaidTotal < debt.originalAmount -> DebtStatus.PARTIALLY_PAID
                newPaidTotal == debt.originalAmount -> DebtStatus.PAID
                else -> DebtStatus.OVERPAID_ADJUSTED
            }
            debtDao.updateDebt(debt.copy(status = newStatus, updatedAt = System.currentTimeMillis()))
        }
    }

    suspend fun deleteDebt(debtId: Long): Result<Unit> = runCatching {
        database.withTransaction {
            debtDao.getDebtByIdOnce(debtId) ?: error("الدين غير موجود")
            transactionDao.deleteByLinkedDebtId(debtId)
            debtDao.deletePaymentsByDebtId(debtId)
            debtDao.deleteDebtById(debtId)
        }
    }

    // --- Currencies & Settings ---

    suspend fun addCurrency(
        code: String,
        nameAr: String,
        symbol: String,
        exchangeRateScaled: Long?
    ): Result<Unit> = runCatching {
        val cleanCode = code.trim().uppercase()
        val cleanName = nameAr.trim()
        val cleanSymbol = symbol.trim().ifEmpty { cleanCode }
        require(cleanCode.length in 2..6 && cleanCode.all { it.isLetter() }) {
            "رمز العملة يجب أن يتكون من 2 إلى 6 أحرف إنجليزية (مثل SAR)"
        }
        require(cleanName.isNotEmpty()) { "يرجى إدخال اسم العملة بالعربية" }
        require(currencyDao.getByCodeOnce(cleanCode) == null) { "العملة $cleanCode مضافة مسبقاً" }

        database.withTransaction {
            currencyDao.insert(
                CurrencyEntity(
                    code = cleanCode,
                    nameAr = cleanName,
                    symbol = cleanSymbol,
                    isBase = false,
                    exchangeRateToBaseScaled = exchangeRateScaled,
                    isActive = true,
                    createdAt = System.currentTimeMillis()
                )
            )
        }
    }

    suspend fun updateCurrencyExchangeRate(code: String, rateScaled: Long?): Result<Unit> = runCatching {
        database.withTransaction {
            val currency = currencyDao.getByCodeOnce(code) ?: error("العملة غير موجودة")
            if (currency.isBase) {
                currencyDao.updateExchangeRate(code, 10_000L)
            } else {
                currencyDao.updateExchangeRate(code, rateScaled)
            }
        }
    }

    suspend fun setBaseCurrency(code: String): Result<Unit> = runCatching {
        database.withTransaction {
            currencyDao.getByCodeOnce(code) ?: error("العملة غير موجودة")
            currencyDao.setBaseCurrency(code)
            currencyDao.updateExchangeRate(code, 10_000L)
        }
    }

    suspend fun saveSetting(key: String, value: String) {
        settingDao.upsert(SettingEntity(key, value))
    }

    // --- Helpers ---

    private fun mapAccounts(
        accounts: List<AccountEntity>,
        balances: List<AccountBalanceTuple>,
        counts: List<AccountTxCountTuple>
    ): List<Account> {
        val balanceMap = balances.groupBy { it.accountId }
        val countMap = counts.associateBy({ it.accountId }, { it.txCount })
        return accounts.map { entity ->
            val currencyAmounts = (balanceMap[entity.id] ?: emptyList())
                .map { CurrencyAmount(it.currencyCode, it.balanceMinor) }
                .sortedBy { it.currencyCode }
            Account(
                id = entity.id,
                name = entity.name,
                accountType = entity.accountType,
                isActive = entity.isActive,
                isDefault = entity.isDefault,
                createdAt = entity.createdAt,
                balances = currencyAmounts,
                transactionCount = countMap[entity.id] ?: 0
            )
        }
    }

    private fun aggregateAccountBalances(accounts: List<Account>): List<CurrencyAmount> {
        val map = linkedMapOf<String, Long>()
        for (acc in accounts) {
            for (bal in acc.balances) {
                map[bal.currencyCode] = (map[bal.currencyCode] ?: 0L) + bal.amountMinor
            }
        }
        return map.entries
            .map { CurrencyAmount(it.key, it.value) }
            .sortedBy { it.currencyCode }
    }

    private fun calculateBaseTotalIfConfigured(
        balances: List<CurrencyAmount>,
        currencies: List<Currency>,
        baseCode: String
    ): Long? {
        if (balances.isEmpty()) return 0L
        val rateMap = currencies.associateBy { it.code }
        var totalBase = 0L
        for (item in balances) {
            if (item.amountMinor == 0L) continue
            if (item.currencyCode == baseCode) {
                totalBase += item.amountMinor
            } else {
                val rate = rateMap[item.currencyCode]?.exchangeRateToBaseScaled ?: return null
                totalBase += MoneyFormatter.convertToBaseMinor(item.amountMinor, rate)
            }
        }
        return totalBase
    }

    private fun summarizeTransactionsByCurrency(
        transactions: List<TransactionRecord>
    ): List<CurrencyMovementSummary> {
        return transactions.groupBy { it.currencyCode }.map { (code, list) ->
            val deposits = list.filter { it.type == TransactionType.DEPOSIT }.sumOf { it.amountMinor }
            val withdrawals = list.filter { it.type == TransactionType.WITHDRAWAL }.sumOf { it.amountMinor }
            val commissionTotal = list.filter { it.category == BANK_COMMISSION_CATEGORY }.sumOf { it.amountMinor }
            CurrencyMovementSummary(
                currencyCode = code,
                totalDepositsMinor = deposits,
                totalWithdrawalsMinor = withdrawals,
                netMinor = deposits - withdrawals,
                transactionCount = list.size,
                totalCommissionMinor = commissionTotal
            )
        }.sortedBy { it.currencyCode }
    }

    private fun CurrencyEntity.toDomain() = Currency(
        code = code,
        nameAr = nameAr,
        symbol = symbol,
        isBase = isBase,
        exchangeRateToBaseScaled = exchangeRateToBaseScaled,
        isActive = isActive,
        createdAt = createdAt
    )

    private fun PersonEntity.toDomain() = Person(
        id = id,
        name = name,
        phone = phone,
        notes = notes,
        createdAt = createdAt
    )

    private fun TransactionJoinedRow.toDomain() = TransactionRecord(
        id = id,
        type = type,
        accountId = accountId,
        accountName = accountName,
        accountType = accountType,
        personId = personId,
        personName = personName,
        amountMinor = amount,
        currencyCode = currencyCode,
        description = description,
        notes = notes,
        date = date,
        createdAt = createdAt,
        updatedAt = updatedAt,
        linkedDebtId = linkedDebtId,
        linkedDebtPaymentId = linkedDebtPaymentId,
        commissionAmountMinor = commissionAmount,
        category = category,
        parentTransactionId = parentTransactionId
    )

    private fun DebtJoinedRow.toDomain(): DebtRecord {
        val remaining = (originalAmount - paidAmount).coerceAtLeast(0L)
        return DebtRecord(
            id = id,
            personId = personId,
            personName = personName,
            personPhone = personPhone,
            debtType = debtType,
            originalAmountMinor = originalAmount,
            paidAmountMinor = paidAmount,
            remainingAmountMinor = remaining,
            currencyCode = currencyCode,
            accountId = accountId,
            accountName = accountName,
            description = description,
            date = date,
            status = status,
            createdAt = createdAt,
            updatedAt = updatedAt
        )
    }

    private fun DebtPaymentJoinedRow.toDomain() = DebtPaymentRecord(
        id = id,
        debtId = debtId,
        accountId = accountId,
        accountName = accountName,
        amountMinor = amount,
        paymentDate = paymentDate,
        description = description,
        isAdjustment = isAdjustment,
        createdAt = createdAt
    )
}
