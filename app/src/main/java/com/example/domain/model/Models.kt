package com.example.domain.model

data class Currency(
    val code: String,
    val nameAr: String,
    val symbol: String,
    val isBase: Boolean,
    val exchangeRateToBaseScaled: Long?,
    val isActive: Boolean,
    val createdAt: Long
)

data class CurrencyAmount(
    val currencyCode: String,
    val amountMinor: Long
)

data class Account(
    val id: Long,
    val name: String,
    val accountType: AccountType,
    val isActive: Boolean,
    val isDefault: Boolean = false,
    val createdAt: Long,
    val balances: List<CurrencyAmount> = emptyList(),
    val transactionCount: Int = 0
) {
    val totalAbsBalanceMinor: Long
        get() = balances.sumOf { kotlin.math.abs(it.amountMinor) }

    val hasNonZeroBalance: Boolean
        get() = balances.any { it.amountMinor != 0L }
}

data class Person(
    val id: Long,
    val name: String,
    val phone: String?,
    val notes: String,
    val createdAt: Long
)

data class TransactionRecord(
    val id: Long,
    val type: TransactionType,
    val accountId: Long,
    val accountName: String,
    val accountType: AccountType,
    val personId: Long?,
    val personName: String?,
    val amountMinor: Long,
    val currencyCode: String,
    val description: String,
    val notes: String,
    val date: Long,
    val createdAt: Long,
    val updatedAt: Long,
    val linkedDebtId: Long?,
    val linkedDebtPaymentId: Long?,
    val commissionAmountMinor: Long = 0L,
    val category: String = "",
    val parentTransactionId: Long? = null
) {
    val totalDeductedMinor: Long
        get() = amountMinor + commissionAmountMinor
}

data class DebtRecord(
    val id: Long,
    val personId: Long,
    val personName: String,
    val personPhone: String?,
    val debtType: DebtType,
    val originalAmountMinor: Long,
    val paidAmountMinor: Long,
    val remainingAmountMinor: Long,
    val currencyCode: String,
    val accountId: Long?,
    val accountName: String?,
    val description: String,
    val date: Long,
    val status: DebtStatus,
    val createdAt: Long,
    val updatedAt: Long
)

data class DebtPaymentRecord(
    val id: Long,
    val debtId: Long,
    val accountId: Long?,
    val accountName: String?,
    val amountMinor: Long,
    val paymentDate: Long,
    val description: String,
    val isAdjustment: Boolean,
    val createdAt: Long
)

data class CurrencyMovementSummary(
    val currencyCode: String,
    val totalDepositsMinor: Long,
    val totalWithdrawalsMinor: Long,
    val netMinor: Long,
    val transactionCount: Int,
    val totalCommissionMinor: Long = 0L
)

data class DashboardSummary(
    val totalBalancesByCurrency: List<CurrencyAmount>,
    val estimatedBaseTotalMinor: Long?,
    val baseCurrencyCode: String,
    val cashBalances: List<CurrencyAmount>,
    val bankakBalances: List<CurrencyAmount>,
    val otherAccountsBalances: List<CurrencyAmount>,
    val accounts: List<Account>,
    val receivablesByCurrency: List<CurrencyAmount>,
    val payablesByCurrency: List<CurrencyAmount>,
    val todaySummaryByCurrency: List<CurrencyMovementSummary>,
    val todayTotalTransactions: Int,
    val recentTransactions: List<TransactionRecord>
)

data class ReportData(
    val reportType: ReportType,
    val generatedAt: Long,
    val startDate: Long?,
    val endDate: Long?,
    val selectedAccountName: String?,
    val currencySummaries: List<CurrencyMovementSummary>,
    val transactions: List<TransactionRecord>,
    val debts: List<DebtRecord>,
    val totalTransactionCount: Int
)

data class BackupPreview(
    val formatVersion: Int,
    val appVersionCode: Int,
    val createdAtIso: String,
    val isEncrypted: Boolean,
    val needsPassword: Boolean,
    val accountsCount: Int,
    val currenciesCount: Int,
    val personsCount: Int,
    val transactionsCount: Int,
    val debtsCount: Int,
    val debtPaymentsCount: Int,
    val settingsCount: Int
)

data class BackupResult(
    val fileName: String,
    val createdAtMillis: Long,
    val totalRecords: Int
)

data class RestoreResult(
    val safetyBackupFileName: String,
    val restoredAccounts: Int,
    val restoredTransactions: Int,
    val restoredPersons: Int,
    val restoredDebts: Int,
    val restoredPayments: Int
)
