package com.example.ui.screens.reports

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.local.export.ReportExporter
import com.example.data.repository.FinanceRepository
import com.example.domain.model.Account
import com.example.domain.model.ReportData
import com.example.domain.model.ReportType
import com.example.domain.util.DateTimeUtils
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class ReportDetailUiState(
    val isLoading: Boolean = true,
    val report: ReportData? = null,
    val startDate: Long? = null,
    val endDate: Long? = null,
    val selectedAccountId: Long? = null,
    val isExporting: Boolean = false,
    val statusMessage: String? = null
)

class ReportsViewModel(
    private val repository: FinanceRepository,
    val exporter: ReportExporter
) : ViewModel() {

    val accounts: StateFlow<List<Account>> = repository.observeAccounts()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    private val _detailState = MutableStateFlow(ReportDetailUiState())
    val detailState: StateFlow<ReportDetailUiState> = _detailState.asStateFlow()

    fun loadReport(
        reportType: ReportType,
        startDate: Long? = null,
        endDate: Long? = null,
        accountId: Long? = null
    ) {
        val defaultStart = startDate ?: when (reportType) {
            ReportType.CUSTOM_RANGE -> DateTimeUtils.startOfCurrentMonth()
            else -> null
        }
        val defaultEnd = endDate ?: when (reportType) {
            ReportType.CUSTOM_RANGE -> DateTimeUtils.endOfDay()
            else -> null
        }

        _detailState.value = _detailState.value.copy(
            isLoading = true,
            startDate = defaultStart,
            endDate = defaultEnd,
            selectedAccountId = accountId,
            statusMessage = null
        )

        viewModelScope.launch {
            val report = repository.buildReport(
                reportType = reportType,
                startDate = defaultStart,
                endDate = defaultEnd,
                accountId = accountId
            )
            _detailState.value = _detailState.value.copy(
                isLoading = false,
                report = report,
                startDate = report.startDate,
                endDate = report.endDate
            )
        }
    }

    fun exportCsv(uri: Uri) {
        val report = _detailState.value.report ?: return
        _detailState.value = _detailState.value.copy(isExporting = true, statusMessage = null)
        viewModelScope.launch {
            val res = exporter.exportCsvToUri(report, uri)
            _detailState.value = _detailState.value.copy(
                isExporting = false,
                statusMessage = res.fold(
                    onSuccess = { "تم تصدير ملف CSV بنجاح (متوافق مع Excel)" },
                    onFailure = { "فشل التصدير: ${it.message}" }
                )
            )
        }
    }

    fun exportPdf(uri: Uri) {
        val report = _detailState.value.report ?: return
        _detailState.value = _detailState.value.copy(isExporting = true, statusMessage = null)
        viewModelScope.launch {
            val res = exporter.exportPdfToUri(report, uri)
            _detailState.value = _detailState.value.copy(
                isExporting = false,
                statusMessage = res.fold(
                    onSuccess = { "تم تصدير ملف PDF بنجاح" },
                    onFailure = { "فشل تصدير PDF: ${it.message}" }
                )
            )
        }
    }

    fun clearStatusMessage() {
        _detailState.value = _detailState.value.copy(statusMessage = null)
    }

    companion object {
        fun factory(
            repository: FinanceRepository,
            exporter: ReportExporter
        ): ViewModelProvider.Factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T =
                ReportsViewModel(repository, exporter) as T
        }
    }
}
