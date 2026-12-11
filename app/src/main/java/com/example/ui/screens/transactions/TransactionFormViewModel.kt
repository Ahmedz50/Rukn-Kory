package com.example.ui.screens.transactions

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.local.preferences.UserPreferencesRepository
import com.example.data.repository.FinanceRepository
import com.example.domain.model.Account
import com.example.domain.model.Currency
import com.example.domain.model.Person
import com.example.domain.model.TransactionType
import com.example.domain.util.DateTimeUtils
import com.example.domain.util.MoneyFormatter
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class TransactionFormState(
    val existingId: Long? = null,
    val type: TransactionType = TransactionType.DEPOSIT,
    val selectedAccountId: Long? = null,
    val selectedCurrencyCode: String = "SDG",
    val selectedPersonId: Long? = null,
    val amountInput: String = "",
    val commissionInput: String = "",
    val isCommissionEditable: Boolean = true,
    val description: String = "",
    val notes: String = "",
    val dateTimeMillis: Long = System.currentTimeMillis(),
    val isInitialized: Boolean = false,
    val isSaving: Boolean = false,
    val errorMessage: String? = null
)

data class TransactionFormUiModel(
    val form: TransactionFormState = TransactionFormState(),
    val accounts: List<Account> = emptyList(),
    val currencies: List<Currency> = emptyList(),
    val persons: List<Person> = emptyList()
) {
    val selectedAccount: Account?
        get() = accounts.firstOrNull { it.id == form.selectedAccountId }

    val showCommissionField: Boolean
        get() = form.type == TransactionType.WITHDRAWAL &&
            selectedAccount?.accountType?.isBankOrElectronic == true &&
            form.isCommissionEditable

    val previewAmountMinor: Long?
        get() = MoneyFormatter.parseAmountToMinor(form.amountInput)

    val previewCommissionMinor: Long
        get() = if (showCommissionField) {
            MoneyFormatter.parseNonNegativeAmountToMinor(form.commissionInput) ?: 0L
        } else {
            0L
        }

    val previewTotalDeductedMinor: Long?
        get() = previewAmountMinor?.let { it + previewCommissionMinor }
}

class TransactionFormViewModel(
    private val repository: FinanceRepository,
    private val preferences: UserPreferencesRepository,
    private val editTxId: Long?,
    private val initialType: TransactionType?,
    private val initialAccountId: Long?
) : ViewModel() {

    private val formState = MutableStateFlow(TransactionFormState())

    val uiState: StateFlow<TransactionFormUiModel> = combine(
        formState,
        repository.observeActiveAccounts(),
        repository.observeActiveCurrencies(),
        repository.observePersons()
    ) { form, accounts, currencies, persons ->
        TransactionFormUiModel(
            form = form,
            accounts = accounts,
            currencies = currencies,
            persons = persons
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = TransactionFormUiModel()
    )

    init {
        viewModelScope.launch {
            repository.ensureSeeded()
            if (editTxId != null) {
                val existing = repository.observeTransaction(editTxId).first()
                if (existing != null) {
                    val isCommissionChild =
                        existing.category == FinanceRepository.BANK_COMMISSION_CATEGORY &&
                            existing.parentTransactionId != null
                    formState.value = TransactionFormState(
                        existingId = existing.id,
                        type = existing.type,
                        selectedAccountId = existing.accountId,
                        selectedCurrencyCode = existing.currencyCode,
                        selectedPersonId = existing.personId,
                        amountInput = MoneyFormatter.formatMinorForInput(existing.amountMinor),
                        commissionInput = if (existing.commissionAmountMinor > 0L) {
                            MoneyFormatter.formatMinorForInput(existing.commissionAmountMinor)
                        } else "",
                        isCommissionEditable = !isCommissionChild,
                        description = existing.description,
                        notes = existing.notes,
                        dateTimeMillis = existing.date,
                        isInitialized = true
                    )
                    return@launch
                }
            }
            val accounts = repository.observeActiveAccounts().first()
            val lastAcc = preferences.lastAccountId.first()
            val lastCurr = preferences.lastCurrencyCode.first()
            val defaultAccountId = when {
                initialAccountId != null && accounts.any { it.id == initialAccountId } -> initialAccountId
                lastAcc != null && accounts.any { it.id == lastAcc } -> lastAcc
                else -> accounts.firstOrNull()?.id
            }
            formState.value = formState.value.copy(
                type = initialType ?: TransactionType.DEPOSIT,
                selectedAccountId = defaultAccountId,
                selectedCurrencyCode = lastCurr,
                isInitialized = true
            )
        }
    }

    fun onTypeChange(type: TransactionType) {
        formState.value = formState.value.copy(
            type = type,
            commissionInput = if (type == TransactionType.DEPOSIT) "" else formState.value.commissionInput,
            errorMessage = null
        )
    }

    fun onAccountChange(accountId: Long) {
        val account = uiState.value.accounts.firstOrNull { it.id == accountId }
        val clearCommission = account?.accountType?.isBankOrElectronic == false
        formState.value = formState.value.copy(
            selectedAccountId = accountId,
            commissionInput = if (clearCommission) "" else formState.value.commissionInput,
            errorMessage = null
        )
    }

    fun onCurrencyChange(code: String) {
        formState.value = formState.value.copy(selectedCurrencyCode = code, errorMessage = null)
    }

    fun onPersonChange(personId: Long?) {
        formState.value = formState.value.copy(selectedPersonId = personId)
    }

    fun onAmountChange(value: String) {
        formState.value = formState.value.copy(amountInput = value, errorMessage = null)
    }

    fun onCommissionChange(value: String) {
        formState.value = formState.value.copy(commissionInput = value, errorMessage = null)
    }

    fun onDescriptionChange(value: String) {
        formState.value = formState.value.copy(description = value, errorMessage = null)
    }

    fun onNotesChange(value: String) {
        formState.value = formState.value.copy(notes = value)
    }

    fun onDatePicked(utcMidnightMillis: Long) {
        val current = formState.value.dateTimeMillis
        val pickedDate = DateTimeUtils.toLocalDate(utcMidnightMillis)
        val currentTime = DateTimeUtils.toLocalTime(current)
        formState.value = formState.value.copy(
            dateTimeMillis = DateTimeUtils.combineDateAndTime(pickedDate, currentTime)
        )
    }

    fun onTimePicked(hour: Int, minute: Int) {
        val current = formState.value.dateTimeMillis
        val currentDate = DateTimeUtils.toLocalDate(current)
        val newTime = java.time.LocalTime.of(hour, minute)
        formState.value = formState.value.copy(
            dateTimeMillis = DateTimeUtils.combineDateAndTime(currentDate, newTime)
        )
    }

    fun save(onSuccess: () -> Unit) {
        val model = uiState.value
        val current = formState.value
        if (current.isSaving) return // double-tap guard

        val accountId = current.selectedAccountId
        if (accountId == null) {
            formState.value = current.copy(errorMessage = "يرجى اختيار الحساب المالي")
            return
        }
        val amountMinor = MoneyFormatter.parseAmountToMinor(current.amountInput)
        if (amountMinor == null || amountMinor <= 0L) {
            formState.value = current.copy(errorMessage = "يرجى إدخال مبلغ صحيح أكبر من صفر")
            return
        }
        val commissionMinor = if (model.showCommissionField) {
            MoneyFormatter.parseNonNegativeAmountToMinor(current.commissionInput)
                ?: run {
                    formState.value = current.copy(errorMessage = "قيمة عمولة البنك غير صحيحة (يجب أن تكون 0 أو موجبة)")
                    return
                }
        } else {
            0L
        }
        if (current.description.trim().isEmpty()) {
            formState.value = current.copy(errorMessage = "يرجى إدخال البيان أو وصف العملية")
            return
        }

        formState.value = current.copy(isSaving = true, errorMessage = null)
        viewModelScope.launch {
            val result = repository.saveTransaction(
                existingId = current.existingId,
                type = current.type,
                accountId = accountId,
                amountMinor = amountMinor,
                currencyCode = current.selectedCurrencyCode,
                description = current.description,
                notes = current.notes,
                date = current.dateTimeMillis,
                personId = current.selectedPersonId,
                commissionMinor = commissionMinor
            )
            result.onSuccess {
                preferences.setLastUsedAccountAndCurrency(accountId, current.selectedCurrencyCode)
                formState.value = formState.value.copy(isSaving = false)
                onSuccess()
            }.onFailure { err ->
                formState.value = formState.value.copy(
                    isSaving = false,
                    errorMessage = err.message ?: "تعذر حفظ العملية"
                )
            }
        }
    }

    companion object {
        fun factory(
            repository: FinanceRepository,
            preferences: UserPreferencesRepository,
            editTxId: Long?,
            initialType: TransactionType?,
            initialAccountId: Long?
        ): ViewModelProvider.Factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T =
                TransactionFormViewModel(repository, preferences, editTxId, initialType, initialAccountId) as T
        }
    }
}
