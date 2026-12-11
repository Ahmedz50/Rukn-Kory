package com.example.ui.screens.reports

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.TableView
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.domain.model.ReportType
import com.example.domain.util.DateTimeUtils
import com.example.domain.util.MoneyFormatter
import com.example.ui.components.AlRuknTopBar
import com.example.ui.components.DatePickerModal
import com.example.ui.components.DebtRowCard
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.SectionHeader
import com.example.ui.components.TransactionRowCard
import com.example.ui.theme.semanticColors

@Composable
fun ReportDetailScreen(
    reportType: ReportType,
    viewModel: ReportsViewModel,
    onBack: () -> Unit,
    onOpenTransactionDetail: (Long) -> Unit,
    onOpenDebtDetail: (Long) -> Unit
) {
    val state by viewModel.detailState.collectAsStateWithLifecycle()
    val accounts by viewModel.accounts.collectAsStateWithLifecycle()
    val semantics = MaterialTheme.semanticColors
    val snackbarHostState = remember { SnackbarHostState() }

    var showStartPicker by remember { mutableStateOf(false) }
    var showEndPicker by remember { mutableStateOf(false) }

    val pdfLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/pdf")
    ) { uri ->
        if (uri != null) viewModel.exportPdf(uri)
    }

    val csvLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/csv")
    ) { uri ->
        if (uri != null) viewModel.exportCsv(uri)
    }

    LaunchedEffect(reportType) {
        val defaultAcc = if (reportType == ReportType.ACCOUNT_MOVEMENT) accounts.firstOrNull()?.id else null
        viewModel.loadReport(reportType = reportType, accountId = defaultAcc)
    }

    LaunchedEffect(state.statusMessage) {
        state.statusMessage?.let { msg ->
            snackbarHostState.showSnackbar(msg)
            viewModel.clearStatusMessage()
        }
    }

    if (showStartPicker) {
        DatePickerModal(
            initialMillis = state.startDate ?: System.currentTimeMillis(),
            onDateSelected = { millis ->
                val start = DateTimeUtils.startOfDay(DateTimeUtils.toLocalDate(millis))
                viewModel.loadReport(reportType, start, state.endDate, state.selectedAccountId)
            },
            onDismiss = { showStartPicker = false }
        )
    }
    if (showEndPicker) {
        DatePickerModal(
            initialMillis = state.endDate ?: System.currentTimeMillis(),
            onDateSelected = { millis ->
                val end = DateTimeUtils.endOfDay(DateTimeUtils.toLocalDate(millis))
                viewModel.loadReport(reportType, state.startDate, end, state.selectedAccountId)
            },
            onDismiss = { showEndPicker = false }
        )
    }

    val isDebtReport = reportType == ReportType.RECEIVABLES || reportType == ReportType.PAYABLES

    Scaffold(
        topBar = {
            AlRuknTopBar(
                title = reportType.titleAr,
                subtitle = state.report?.let { "${it.totalTransactionCount} سجل" },
                onBackClick = onBack
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .background(MaterialTheme.colorScheme.background),
            contentAlignment = Alignment.TopCenter
        ) {
            if (state.isLoading && state.report == null) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
            } else {
                val report = state.report
                LazyColumn(
                    modifier = Modifier
                        .widthIn(max = 680.dp)
                        .fillMaxSize(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // Date pickers for custom / period-capable reports
                    if (!isDebtReport && reportType != ReportType.DAILY && reportType != ReportType.WEEKLY && reportType != ReportType.MONTHLY) {
                        item {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                FilterChip(
                                    selected = state.startDate != null,
                                    onClick = { showStartPicker = true },
                                    leadingIcon = { Icon(Icons.Default.CalendarMonth, contentDescription = null, modifier = Modifier.size(16.dp)) },
                                    label = { Text(state.startDate?.let { "من: ${DateTimeUtils.formatDate(it)}" } ?: "من تاريخ") }
                                )
                                FilterChip(
                                    selected = state.endDate != null,
                                    onClick = { showEndPicker = true },
                                    leadingIcon = { Icon(Icons.Default.CalendarMonth, contentDescription = null, modifier = Modifier.size(16.dp)) },
                                    label = { Text(state.endDate?.let { "إلى: ${DateTimeUtils.formatDate(it)}" } ?: "إلى تاريخ") }
                                )
                            }
                        }
                    }

                    // Account selector for ACCOUNT_MOVEMENT
                    if (reportType == ReportType.ACCOUNT_MOVEMENT && accounts.isNotEmpty()) {
                        item {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                FilterChip(
                                    selected = state.selectedAccountId == null,
                                    onClick = { viewModel.loadReport(reportType, state.startDate, state.endDate, null) },
                                    label = { Text("جميع الحسابات") }
                                )
                                accounts.forEach { acc ->
                                    FilterChip(
                                        selected = state.selectedAccountId == acc.id,
                                        onClick = { viewModel.loadReport(reportType, state.startDate, state.endDate, acc.id) },
                                        label = { Text(acc.name) }
                                    )
                                }
                            }
                        }
                    }

                    // Export Actions (Local PDF & CSV)
                    if (report != null) {
                        item {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Button(
                                    onClick = { pdfLauncher.launch(viewModel.exporter.defaultPdfFileName(reportType)) },
                                    enabled = !state.isExporting,
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("export_pdf_button")
                                ) {
                                    Icon(Icons.Default.PictureAsPdf, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("تصدير PDF")
                                }
                                OutlinedButton(
                                    onClick = { csvLauncher.launch(viewModel.exporter.defaultCsvFileName(reportType)) },
                                    enabled = !state.isExporting,
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("export_csv_button")
                                ) {
                                    Icon(Icons.Default.TableView, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("تصدير Excel/CSV")
                                }
                            }
                        }

                        // Summary Cards per Currency
                        item {
                            Card(
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                shape = RoundedCornerShape(16.dp)
                            ) {
                                Column(modifier = Modifier.padding(16.dp)) {
                                    Text("ملخص التقرير", style = MaterialTheme.typography.titleMedium)
                                    if (report.startDate != null && report.endDate != null) {
                                        Text(
                                            text = "${DateTimeUtils.formatDate(report.startDate)} — ${DateTimeUtils.formatDate(report.endDate)}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Spacer(modifier = Modifier.height(10.dp))

                                    if (report.currencySummaries.isEmpty()) {
                                        Text(
                                            text = "لا توجد سجلات مطابقة في هذا التقرير.",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    } else {
                                        report.currencySummaries.forEachIndexed { idx, s ->
                                            if (idx > 0) {
                                                HorizontalDivider(
                                                    modifier = Modifier.padding(vertical = 10.dp),
                                                    color = MaterialTheme.colorScheme.outlineVariant
                                                )
                                            }
                                            val sym = MoneyFormatter.currencyDisplayLabel(s.currencyCode)
                                            Text(
                                                text = "العملة: ${s.currencyCode} (${s.transactionCount} سجل)",
                                                style = MaterialTheme.typography.titleSmall,
                                                color = MaterialTheme.colorScheme.primary
                                            )
                                            Spacer(modifier = Modifier.height(6.dp))
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween
                                            ) {
                                                if (isDebtReport) {
                                                    Column {
                                                        Text("أصل الدين", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                                        Text(MoneyFormatter.formatMinor(s.totalWithdrawalsMinor, sym), style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold))
                                                    }
                                                    Column {
                                                        Text("المسدد", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                                        Text(MoneyFormatter.formatMinor(s.totalDepositsMinor, sym), style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = semantics.success)
                                                    }
                                                    Column(horizontalAlignment = Alignment.End) {
                                                        Text("المتبقي", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                                        Text(MoneyFormatter.formatMinor(s.netMinor, sym), style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = semantics.danger)
                                                    }
                                                } else {
                                                    Column {
                                                        Text("الإيداعات", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                                        Text(MoneyFormatter.formatMinor(s.totalDepositsMinor, sym), style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = semantics.success)
                                                    }
                                                    Column {
                                                        Text("السحوبات", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                                        Text(MoneyFormatter.formatMinor(s.totalWithdrawalsMinor, sym), style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = semantics.danger)
                                                    }
                                                    Column(horizontalAlignment = Alignment.End) {
                                                        Text("الصافي", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                                        Text(
                                                            MoneyFormatter.formatMinor(s.netMinor, sym, true),
                                                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                                            color = if (s.netMinor >= 0) semantics.success else semantics.danger
                                                        )
                                                    }
                                                }
                                            }
                                            if (!isDebtReport && s.totalCommissionMinor > 0L) {
                                                Spacer(modifier = Modifier.height(6.dp))
                                                Text(
                                                    text = "منها عمولات بنكية (محتسبة ضمن السحوبات دون تكرار): ${MoneyFormatter.formatMinor(s.totalCommissionMinor, sym)}",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = semantics.warning
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        item {
                            SectionHeader(title = "التفاصيل (${report.totalTransactionCount})")
                        }

                        if (isDebtReport) {
                            if (report.debts.isEmpty()) {
                                item {
                                    EmptyStateCard(title = "لا توجد ديون", message = "لا توجد سجلات ديون مطابقة.")
                                }
                            } else {
                                items(report.debts, key = { it.id }) { debt ->
                                    DebtRowCard(debt = debt, onClick = { onOpenDebtDetail(debt.id) })
                                }
                            }
                        } else {
                            if (report.transactions.isEmpty()) {
                                item {
                                    EmptyStateCard(title = "لا توجد عمليات", message = "لا توجد عمليات مطابقة لمعايير التقرير.")
                                }
                            } else {
                                items(report.transactions, key = { it.id }) { tx ->
                                    TransactionRowCard(transaction = tx, onClick = { onOpenTransactionDetail(tx.id) })
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
