package com.example.ui.screens.transactions

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.repository.FinanceRepository
import com.example.domain.model.Account
import com.example.domain.model.Currency
import com.example.domain.model.CurrencyMovementSummary
import com.example.domain.model.TransactionRecord
import com.example.domain.model.TransactionType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class TransactionFilters(
    val query: String = "",
    val type: TransactionType? = null,
    val accountId: Long? = null,
    val currencyCode: String? = null,
    val startDate: Long? = null,
    val endDate: Long? = null
)

data class TransactionsUiState(
    val isLoading: Boolean = true,
    val filters: TransactionFilters = TransactionFilters(),
    val transactions: List<TransactionRecord> = emptyList(),
    val summaries: List<CurrencyMovementSummary> = emptyList(),
    val accounts: List<Account> = emptyList(),
    val currencies: List<Currency> = emptyList()
)

class TransactionsViewModel(
    private val repository: FinanceRepository
) : ViewModel() {

    private val filtersFlow = MutableStateFlow(TransactionFilters())

    val uiState: StateFlow<TransactionsUiState> = combine(
        repository.observeTransactions(),
        repository.observeAccounts(),
        repository.observeCurrencies(),
        filtersFlow
    ) { allTxs, accounts, currencies, filters ->
        val q = filters.query.trim().lowercase()
        val filtered = allTxs.filter { tx ->
            val matchesQuery = q.isEmpty() ||
                tx.description.lowercase().contains(q) ||
                (tx.personName?.lowercase()?.contains(q) == true) ||
                tx.notes.lowercase().contains(q)
            val matchesType = filters.type == null || tx.type == filters.type
            val matchesAccount = filters.accountId == null || tx.accountId == filters.accountId
            val matchesCurrency = filters.currencyCode == null || tx.currencyCode == filters.currencyCode
            val matchesStart = filters.startDate == null || tx.date >= filters.startDate
            val matchesEnd = filters.endDate == null || tx.date <= filters.endDate
            matchesQuery && matchesType && matchesAccount && matchesCurrency && matchesStart && matchesEnd
        }

        val summaries = filtered.groupBy { it.currencyCode }.map { (code, list) ->
            val dep = list.filter { it.type == TransactionType.DEPOSIT }.sumOf { it.amountMinor }
            val with = list.filter { it.type == TransactionType.WITHDRAWAL }.sumOf { it.amountMinor }
            val comm = list.filter { it.category == FinanceRepository.BANK_COMMISSION_CATEGORY }.sumOf { it.amountMinor }
            CurrencyMovementSummary(code, dep, with, dep - with, list.size, comm)
        }.sortedBy { it.currencyCode }

        TransactionsUiState(
            isLoading = false,
            filters = filters,
            transactions = filtered,
            summaries = summaries,
            accounts = accounts,
            currencies = currencies
        )
    }
        .flowOn(Dispatchers.Default)
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = TransactionsUiState()
        )

    fun updateQuery(query: String) {
        filtersFlow.value = filtersFlow.value.copy(query = query)
    }

    fun updateType(type: TransactionType?) {
        filtersFlow.value = filtersFlow.value.copy(type = type)
    }

    fun updateAccount(accountId: Long?) {
        filtersFlow.value = filtersFlow.value.copy(accountId = accountId)
    }

    fun updateCurrency(currencyCode: String?) {
        filtersFlow.value = filtersFlow.value.copy(currencyCode = currencyCode)
    }

    fun updateDateRange(start: Long?, end: Long?) {
        filtersFlow.value = filtersFlow.value.copy(startDate = start, endDate = end)
    }

    fun clearFilters() {
        filtersFlow.value = TransactionFilters()
    }

    fun observeTransactionDetail(txId: Long): StateFlow<TransactionRecord?> =
        repository.observeTransaction(txId).stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = null
        )

    fun deleteTransaction(txId: Long, onResult: (Result<Unit>) -> Unit) {
        viewModelScope.launch {
            onResult(repository.deleteTransaction(txId))
        }
    }

    companion object {
        fun factory(repository: FinanceRepository): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T =
                    TransactionsViewModel(repository) as T
            }
    }
}
