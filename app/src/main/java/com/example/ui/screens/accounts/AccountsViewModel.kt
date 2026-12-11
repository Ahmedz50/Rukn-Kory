package com.example.ui.screens.accounts

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.repository.FinanceRepository
import com.example.domain.model.Account
import com.example.domain.model.AccountType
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

data class AccountDetailUiState(
    val account: Account? = null,
    val transactions: List<TransactionRecord> = emptyList(),
    val summaries: List<CurrencyMovementSummary> = emptyList(),
    val startDate: Long? = null,
    val endDate: Long? = null
)

class AccountsViewModel(
    private val repository: FinanceRepository
) : ViewModel() {

    val accounts: StateFlow<List<Account>> = repository.observeAccounts()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    private val detailDateRange = MutableStateFlow<Pair<Long?, Long?>>(null to null)

    fun observeAccountDetail(accountId: Long): StateFlow<AccountDetailUiState> = combine(
        repository.observeAccount(accountId),
        repository.observeTransactions(),
        detailDateRange
    ) { account, allTxs, range ->
        val (start, end) = range
        val filtered = allTxs.filter { tx ->
            tx.accountId == accountId &&
                (start == null || tx.date >= start) &&
                (end == null || tx.date <= end)
        }
        val summaries = filtered.groupBy { it.currencyCode }.map { (code, list) ->
            val dep = list.filter { it.type == TransactionType.DEPOSIT }.sumOf { it.amountMinor }
            val with = list.filter { it.type == TransactionType.WITHDRAWAL }.sumOf { it.amountMinor }
            val comm = list.filter { it.category == FinanceRepository.BANK_COMMISSION_CATEGORY }.sumOf { it.amountMinor }
            CurrencyMovementSummary(code, dep, with, dep - with, list.size, comm)
        }.sortedBy { it.currencyCode }

        AccountDetailUiState(
            account = account,
            transactions = filtered,
            summaries = summaries,
            startDate = start,
            endDate = end
        )
    }
        .flowOn(Dispatchers.Default)
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = AccountDetailUiState()
        )

    fun setDetailDateRange(start: Long?, end: Long?) {
        detailDateRange.value = start to end
    }

    fun addAccount(name: String, type: AccountType, onResult: (Result<Long>) -> Unit) {
        viewModelScope.launch {
            onResult(repository.addAccount(name, type))
        }
    }

    fun renameAccount(accountId: Long, newName: String, onResult: (Result<Unit>) -> Unit) {
        viewModelScope.launch {
            onResult(repository.renameAccount(accountId, newName))
        }
    }

    fun setAccountActive(accountId: Long, active: Boolean, onResult: (Result<Unit>) -> Unit) {
        viewModelScope.launch {
            onResult(repository.setAccountActive(accountId, active))
        }
    }

    fun deleteAccount(accountId: Long, onResult: (Result<Unit>) -> Unit) {
        viewModelScope.launch {
            onResult(repository.deleteAccount(accountId))
        }
    }

    fun deleteAccountIfUnused(accountId: Long, onResult: (Result<Unit>) -> Unit) {
        deleteAccount(accountId, onResult)
    }

    companion object {
        fun factory(repository: FinanceRepository): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T =
                    AccountsViewModel(repository) as T
            }
    }
}
