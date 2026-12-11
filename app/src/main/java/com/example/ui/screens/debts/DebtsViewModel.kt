package com.example.ui.screens.debts

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.repository.FinanceRepository
import com.example.domain.model.Account
import com.example.domain.model.Currency
import com.example.domain.model.CurrencyAmount
import com.example.domain.model.DebtPaymentRecord
import com.example.domain.model.DebtRecord
import com.example.domain.model.DebtStatus
import com.example.domain.model.DebtType
import com.example.domain.model.Person
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class DebtsFilter(
    val query: String = "",
    val debtType: DebtType? = null,
    val onlyOpen: Boolean = false
)

data class DebtsUiState(
    val isLoading: Boolean = true,
    val filter: DebtsFilter = DebtsFilter(),
    val debts: List<DebtRecord> = emptyList(),
    val persons: List<Person> = emptyList(),
    val accounts: List<Account> = emptyList(),
    val currencies: List<Currency> = emptyList(),
    val totalReceivablesByCurrency: List<CurrencyAmount> = emptyList(),
    val totalPayablesByCurrency: List<CurrencyAmount> = emptyList()
)

data class DebtDetailUiState(
    val debt: DebtRecord? = null,
    val payments: List<DebtPaymentRecord> = emptyList()
)

data class PersonDetailUiState(
    val person: Person? = null,
    val debts: List<DebtRecord> = emptyList(),
    val receivableRemainingByCurrency: List<CurrencyAmount> = emptyList(),
    val payableRemainingByCurrency: List<CurrencyAmount> = emptyList()
)

class DebtsViewModel(
    private val repository: FinanceRepository
) : ViewModel() {

    private val filterFlow = MutableStateFlow(DebtsFilter())

    val uiState: StateFlow<DebtsUiState> = combine(
        repository.observeDebts(),
        repository.observePersons(),
        repository.observeActiveAccounts(),
        repository.observeActiveCurrencies(),
        filterFlow
    ) { allDebts, persons, accounts, currencies, filter ->
        val q = filter.query.trim().lowercase()
        val filtered = allDebts.filter { d ->
            val matchesQ = q.isEmpty() ||
                d.personName.lowercase().contains(q) ||
                d.description.lowercase().contains(q) ||
                (d.personPhone?.contains(q) == true)
            val matchesType = filter.debtType == null || d.debtType == filter.debtType
            val matchesOpen = !filter.onlyOpen || d.status != DebtStatus.PAID && d.status != DebtStatus.OVERPAID_ADJUSTED
            matchesQ && matchesType && matchesOpen
        }

        val receivables = allDebts
            .filter { it.debtType == DebtType.RECEIVABLE && it.remainingAmountMinor > 0L }
            .groupBy { it.currencyCode }
            .map { (code, list) -> CurrencyAmount(code, list.sumOf { it.remainingAmountMinor }) }
            .sortedBy { it.currencyCode }

        val payables = allDebts
            .filter { it.debtType == DebtType.PAYABLE && it.remainingAmountMinor > 0L }
            .groupBy { it.currencyCode }
            .map { (code, list) -> CurrencyAmount(code, list.sumOf { it.remainingAmountMinor }) }
            .sortedBy { it.currencyCode }

        DebtsUiState(
            isLoading = false,
            filter = filter,
            debts = filtered,
            persons = persons,
            accounts = accounts,
            currencies = currencies,
            totalReceivablesByCurrency = receivables,
            totalPayablesByCurrency = payables
        )
    }
        .flowOn(Dispatchers.Default)
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = DebtsUiState()
        )

    fun updateQuery(query: String) {
        filterFlow.value = filterFlow.value.copy(query = query)
    }

    fun updateDebtType(type: DebtType?) {
        filterFlow.value = filterFlow.value.copy(debtType = type)
    }

    fun updateOnlyOpen(onlyOpen: Boolean) {
        filterFlow.value = filterFlow.value.copy(onlyOpen = onlyOpen)
    }

    fun observeDebtDetail(debtId: Long): StateFlow<DebtDetailUiState> = combine(
        repository.observeDebt(debtId),
        repository.observeDebtPayments(debtId)
    ) { debt, payments ->
        DebtDetailUiState(debt = debt, payments = payments)
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = DebtDetailUiState()
    )

    fun observePersonDetail(personId: Long): StateFlow<PersonDetailUiState> = combine(
        repository.observePerson(personId),
        repository.observeDebts()
    ) { person, allDebts ->
        val personDebts = allDebts.filter { it.personId == personId }
        val rec = personDebts
            .filter { it.debtType == DebtType.RECEIVABLE && it.remainingAmountMinor > 0L }
            .groupBy { it.currencyCode }
            .map { (code, list) -> CurrencyAmount(code, list.sumOf { it.remainingAmountMinor }) }
        val pay = personDebts
            .filter { it.debtType == DebtType.PAYABLE && it.remainingAmountMinor > 0L }
            .groupBy { it.currencyCode }
            .map { (code, list) -> CurrencyAmount(code, list.sumOf { it.remainingAmountMinor }) }
        PersonDetailUiState(
            person = person,
            debts = personDebts,
            receivableRemainingByCurrency = rec,
            payableRemainingByCurrency = pay
        )
    }
        .flowOn(Dispatchers.Default)
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = PersonDetailUiState()
        )

    fun addPerson(name: String, phone: String?, notes: String, onResult: (Result<Long>) -> Unit) {
        viewModelScope.launch {
            onResult(repository.addPerson(name, phone, notes))
        }
    }

    fun updatePerson(id: Long, name: String, phone: String?, notes: String, onResult: (Result<Unit>) -> Unit) {
        viewModelScope.launch {
            onResult(repository.updatePerson(id, name, phone, notes))
        }
    }

    fun addDebt(
        personId: Long,
        debtType: DebtType,
        amountMinor: Long,
        currencyCode: String,
        accountId: Long?,
        postAccountTransaction: Boolean,
        description: String,
        date: Long,
        onResult: (Result<Long>) -> Unit
    ) {
        viewModelScope.launch {
            onResult(
                repository.addDebt(
                    personId = personId,
                    debtType = debtType,
                    amountMinor = amountMinor,
                    currencyCode = currencyCode,
                    accountId = accountId,
                    postAccountTransaction = postAccountTransaction,
                    description = description,
                    date = date
                )
            )
        }
    }

    fun recordPayment(
        debtId: Long,
        amountMinor: Long,
        accountId: Long?,
        postAccountTransaction: Boolean,
        paymentDate: Long,
        description: String,
        isDocumentedAdjustment: Boolean,
        onResult: (Result<Long>) -> Unit
    ) {
        viewModelScope.launch {
            onResult(
                repository.recordDebtPayment(
                    debtId = debtId,
                    amountMinor = amountMinor,
                    accountId = accountId,
                    postAccountTransaction = postAccountTransaction,
                    paymentDate = paymentDate,
                    description = description,
                    isDocumentedAdjustment = isDocumentedAdjustment
                )
            )
        }
    }

    fun deletePayment(paymentId: Long, onResult: (Result<Unit>) -> Unit) {
        viewModelScope.launch {
            onResult(repository.deleteDebtPayment(paymentId))
        }
    }

    fun deleteDebt(debtId: Long, onResult: (Result<Unit>) -> Unit) {
        viewModelScope.launch {
            onResult(repository.deleteDebt(debtId))
        }
    }

    companion object {
        fun factory(repository: FinanceRepository): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T =
                    DebtsViewModel(repository) as T
            }
    }
}
