package com.example.ui.screens.settings

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.local.backup.BackupManager
import com.example.data.local.preferences.UserPreferencesRepository
import com.example.data.repository.FinanceRepository
import com.example.domain.model.BackupPreview
import com.example.domain.model.BackupResult
import com.example.domain.model.Currency
import com.example.domain.model.RestoreResult
import com.example.domain.model.ThemeMode
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class BackupUiState(
    val isBusy: Boolean = false,
    val lastSuccess: BackupResult? = null,
    val errorMessage: String? = null
)

data class RestoreUiState(
    val selectedUri: Uri? = null,
    val isInspecting: Boolean = false,
    val isRestoring: Boolean = false,
    val preview: BackupPreview? = null,
    val needsPasswordPrompt: Boolean = false,
    val restoreResult: RestoreResult? = null,
    val errorMessage: String? = null
)

class SettingsViewModel(
    private val repository: FinanceRepository,
    private val preferences: UserPreferencesRepository,
    val backupManager: BackupManager
) : ViewModel() {

    val themeMode: StateFlow<ThemeMode> = preferences.themeMode
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = ThemeMode.LIGHT
        )

    val currencies: StateFlow<List<Currency>> = repository.observeCurrencies()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    private val _backupState = MutableStateFlow(BackupUiState())
    val backupState: StateFlow<BackupUiState> = _backupState.asStateFlow()

    private val _restoreState = MutableStateFlow(RestoreUiState())
    val restoreState: StateFlow<RestoreUiState> = _restoreState.asStateFlow()

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch {
            preferences.setThemeMode(mode)
            repository.saveSetting("theme_mode", mode.name)
        }
    }

    fun addCurrency(
        code: String,
        nameAr: String,
        symbol: String,
        rateScaled: Long?,
        onResult: (Result<Unit>) -> Unit
    ) {
        viewModelScope.launch {
            onResult(repository.addCurrency(code, nameAr, symbol, rateScaled))
        }
    }

    fun updateExchangeRate(code: String, rateScaled: Long?, onResult: (Result<Unit>) -> Unit) {
        viewModelScope.launch {
            onResult(repository.updateCurrencyExchangeRate(code, rateScaled))
        }
    }

    fun setBaseCurrency(code: String, onResult: (Result<Unit>) -> Unit) {
        viewModelScope.launch {
            onResult(repository.setBaseCurrency(code))
        }
    }

    fun createBackup(uri: Uri, password: String?) {
        if (_backupState.value.isBusy) return
        _backupState.value = BackupUiState(isBusy = true)
        viewModelScope.launch {
            val res = backupManager.createBackupToUri(uri, password)
            _backupState.value = res.fold(
                onSuccess = { BackupUiState(isBusy = false, lastSuccess = it) },
                onFailure = { BackupUiState(isBusy = false, errorMessage = it.message ?: "فشل إنشاء النسخة الاحتياطية") }
            )
        }
    }

    fun clearBackupMessages() {
        _backupState.value = BackupUiState()
    }

    fun inspectBackupFile(uri: Uri, password: String? = null) {
        _restoreState.value = RestoreUiState(
            selectedUri = uri,
            isInspecting = true
        )
        viewModelScope.launch {
            val res = backupManager.inspectBackupUri(uri, password)
            _restoreState.value = res.fold(
                onSuccess = { preview ->
                    RestoreUiState(
                        selectedUri = uri,
                        isInspecting = false,
                        preview = preview,
                        needsPasswordPrompt = preview.needsPassword
                    )
                },
                onFailure = { err ->
                    RestoreUiState(
                        selectedUri = uri,
                        isInspecting = false,
                        needsPasswordPrompt = false,
                        errorMessage = err.message ?: "الملف المحدد غير صالح أو تالف"
                    )
                }
            )
        }
    }

    fun unlockEncryptedBackup(password: String) {
        val uri = _restoreState.value.selectedUri ?: return
        inspectBackupFile(uri, password)
    }

    fun executeRestore(password: String?) {
        val uri = _restoreState.value.selectedUri ?: return
        if (_restoreState.value.isRestoring) return
        _restoreState.value = _restoreState.value.copy(isRestoring = true, errorMessage = null)
        viewModelScope.launch {
            val res = backupManager.restoreFromUri(uri, password)
            _restoreState.value = res.fold(
                onSuccess = { result ->
                    RestoreUiState(
                        selectedUri = uri,
                        isRestoring = false,
                        restoreResult = result
                    )
                },
                onFailure = { err ->
                    _restoreState.value.copy(
                        isRestoring = false,
                        errorMessage = err.message ?: "فشلت عملية الاستعادة، وتم الحفاظ على بياناتك الحالية"
                    )
                }
            )
        }
    }

    fun resetRestoreState() {
        _restoreState.value = RestoreUiState()
    }

    companion object {
        fun factory(
            repository: FinanceRepository,
            preferences: UserPreferencesRepository,
            backupManager: BackupManager
        ): ViewModelProvider.Factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T =
                SettingsViewModel(repository, preferences, backupManager) as T
        }
    }
}
