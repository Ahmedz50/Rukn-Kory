package com.example.ui.screens.transactions

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.FilterAltOff
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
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
import com.example.domain.model.TransactionType
import com.example.domain.util.DateTimeUtils
import com.example.domain.util.MoneyFormatter
import com.example.ui.components.AlRuknTopBar
import com.example.ui.components.DatePickerModal
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.TransactionRowCard
import com.example.ui.theme.semanticColors

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TransactionsScreen(
    viewModel: TransactionsViewModel,
    onAddTransaction: () -> Unit,
    onOpenDetail: (Long) -> Unit
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    var showStartPicker by remember { mutableStateOf(false) }
    var showEndPicker by remember { mutableStateOf(false) }
    val semantics = MaterialTheme.semanticColors

    if (showStartPicker) {
        DatePickerModal(
            initialMillis = uiState.filters.startDate ?: System.currentTimeMillis(),
            onDateSelected = { millis ->
                val start = DateTimeUtils.startOfDay(DateTimeUtils.toLocalDate(millis))
                viewModel.updateDateRange(start, uiState.filters.endDate)
            },
            onDismiss = { showStartPicker = false }
        )
    }

    if (showEndPicker) {
        DatePickerModal(
            initialMillis = uiState.filters.endDate ?: System.currentTimeMillis(),
            onDateSelected = { millis ->
                val end = DateTimeUtils.endOfDay(DateTimeUtils.toLocalDate(millis))
                viewModel.updateDateRange(uiState.filters.startDate, end)
            },
            onDismiss = { showEndPicker = false }
        )
    }

    val hasActiveFilters = uiState.filters.query.isNotBlank() ||
        uiState.filters.type != null ||
        uiState.filters.accountId != null ||
        uiState.filters.currencyCode != null ||
        uiState.filters.startDate != null ||
        uiState.filters.endDate != null

    Scaffold(
        topBar = {
            AlRuknTopBar(
                title = "العمليات المالية",
                subtitle = "${uiState.transactions.size} عملية",
                actions = {
                    if (hasActiveFilters) {
                        IconButton(onClick = viewModel::clearFilters) {
                            Icon(Icons.Default.FilterAltOff, contentDescription = "مسح الفلاتر")
                        }
                    }
                }
            )
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = onAddTransaction,
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier.testTag("fab_add_transaction")
            ) {
                Icon(Icons.Default.Add, contentDescription = "إضافة عملية مالية")
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .background(MaterialTheme.colorScheme.background),
            contentAlignment = Alignment.TopCenter
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = 680.dp)
                    .fillMaxSize()
            ) {
                // Instant Search Field
                OutlinedTextField(
                    value = uiState.filters.query,
                    onValueChange = viewModel::updateQuery,
                    placeholder = { Text("ابحث في البيان أو اسم الشخص...") },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = "بحث") },
                    trailingIcon = {
                        if (uiState.filters.query.isNotEmpty()) {
                            IconButton(onClick = { viewModel.updateQuery("") }) {
                                Icon(Icons.Default.Clear, contentDescription = "مسح البحث")
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 10.dp)
                        .testTag("transactions_search_input")
                )

                // Type & Date Filter Chips
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = uiState.filters.type == null,
                        onClick = { viewModel.updateType(null) },
                        label = { Text("الكل") }
                    )
                    FilterChip(
                        selected = uiState.filters.type == TransactionType.DEPOSIT,
                        onClick = {
                            viewModel.updateType(
                                if (uiState.filters.type == TransactionType.DEPOSIT) null else TransactionType.DEPOSIT
                            )
                        },
                        label = { Text("إيداع") }
                    )
                    FilterChip(
                        selected = uiState.filters.type == TransactionType.WITHDRAWAL,
                        onClick = {
                            viewModel.updateType(
                                if (uiState.filters.type == TransactionType.WITHDRAWAL) null else TransactionType.WITHDRAWAL
                            )
                        },
                        label = { Text("سحب") }
                    )
                    FilterChip(
                        selected = uiState.filters.startDate != null,
                        onClick = { showStartPicker = true },
                        leadingIcon = {
                            Icon(Icons.Default.CalendarMonth, contentDescription = null, modifier = Modifier.size(16.dp))
                        },
                        label = {
                            Text(uiState.filters.startDate?.let { "من: ${DateTimeUtils.formatDate(it)}" } ?: "من تاريخ")
                        }
                    )
                    FilterChip(
                        selected = uiState.filters.endDate != null,
                        onClick = { showEndPicker = true },
                        leadingIcon = {
                            Icon(Icons.Default.CalendarMonth, contentDescription = null, modifier = Modifier.size(16.dp))
                        },
                        label = {
                            Text(uiState.filters.endDate?.let { "إلى: ${DateTimeUtils.formatDate(it)}" } ?: "إلى تاريخ")
                        }
                    )
                }

                // Account & Currency Filter Chips
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    uiState.accounts.forEach { acc ->
                        FilterChip(
                            selected = uiState.filters.accountId == acc.id,
                            onClick = {
                                viewModel.updateAccount(if (uiState.filters.accountId == acc.id) null else acc.id)
                            },
                            label = { Text(acc.name) }
                        )
                    }
                    uiState.currencies.forEach { cur ->
                        FilterChip(
                            selected = uiState.filters.currencyCode == cur.code,
                            onClick = {
                                viewModel.updateCurrency(if (uiState.filters.currencyCode == cur.code) null else cur.code)
                            },
                            label = { Text(cur.code) }
                        )
                    }
                }

                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 88.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (uiState.summaries.isNotEmpty()) {
                        item {
                            Card(
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                shape = RoundedCornerShape(14.dp)
                            ) {
                                Column(
                                    modifier = Modifier.padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    uiState.summaries.forEach { s ->
                                        val sym = MoneyFormatter.currencyDisplayLabel(s.currencyCode)
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Text(
                                                text = "إيداع: ${MoneyFormatter.formatMinor(s.totalDepositsMinor, sym)}",
                                                style = MaterialTheme.typography.labelMedium,
                                                color = semantics.success
                                            )
                                            Text(
                                                text = "سحب: ${MoneyFormatter.formatMinor(s.totalWithdrawalsMinor, sym)}",
                                                style = MaterialTheme.typography.labelMedium,
                                                color = semantics.danger
                                            )
                                            Text(
                                                text = "صافي: ${MoneyFormatter.formatMinor(s.netMinor, sym, true)}",
                                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                                color = MaterialTheme.colorScheme.onSurface
                                            )
                                        }
                                        if (s.totalCommissionMinor > 0L) {
                                            Text(
                                                text = "منها عمولات بنكية: ${MoneyFormatter.formatMinor(s.totalCommissionMinor, sym)}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = semantics.warning
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    if (uiState.transactions.isEmpty()) {
                        item {
                            EmptyStateCard(
                                title = if (hasActiveFilters) "لا توجد نتائج مطابقة" else "لا توجد عمليات مسجلة",
                                message = if (hasActiveFilters) {
                                    "جرّب تعديل كلمات البحث أو مسح الفلاتر."
                                } else {
                                    "اضغط على زر (+) لتسجيل أول إيداع أو سحب."
                                },
                                icon = Icons.AutoMirrored.Filled.ReceiptLong,
                                actionLabel = if (hasActiveFilters) "مسح الفلاتر" else "تسجيل عملية",
                                onActionClick = if (hasActiveFilters) viewModel::clearFilters else onAddTransaction
                            )
                        }
                    } else {
                        items(uiState.transactions, key = { it.id }) { tx ->
                            TransactionRowCard(
                                transaction = tx,
                                onClick = { onOpenDetail(tx.id) }
                            )
                        }
                    }
                }
            }
        }
    }
}
