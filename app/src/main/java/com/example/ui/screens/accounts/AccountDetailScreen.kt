package com.example.ui.screens.accounts

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.domain.util.DateTimeUtils
import com.example.domain.util.MoneyFormatter
import com.example.ui.components.AlRuknTopBar
import com.example.ui.components.CurrencyBalancesFlow
import com.example.ui.components.DatePickerModal
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.TransactionRowCard
import com.example.ui.theme.semanticColors

@Composable
fun AccountDetailScreen(
    accountId: Long,
    viewModel: AccountsViewModel,
    onBack: () -> Unit,
    onDepositToAccount: (Long) -> Unit,
    onWithdrawFromAccount: (Long) -> Unit,
    onOpenTransactionDetail: (Long) -> Unit
) {
    val detailFlow = remember(accountId) { viewModel.observeAccountDetail(accountId) }
    val state by detailFlow.collectAsStateWithLifecycle()
    val semantics = MaterialTheme.semanticColors

    var showStartPicker by remember { mutableStateOf(false) }
    var showEndPicker by remember { mutableStateOf(false) }

    if (showStartPicker) {
        DatePickerModal(
            initialMillis = state.startDate ?: System.currentTimeMillis(),
            onDateSelected = { millis ->
                val start = DateTimeUtils.startOfDay(DateTimeUtils.toLocalDate(millis))
                viewModel.setDetailDateRange(start, state.endDate)
            },
            onDismiss = { showStartPicker = false }
        )
    }

    if (showEndPicker) {
        DatePickerModal(
            initialMillis = state.endDate ?: System.currentTimeMillis(),
            onDateSelected = { millis ->
                val end = DateTimeUtils.endOfDay(DateTimeUtils.toLocalDate(millis))
                viewModel.setDetailDateRange(state.startDate, end)
            },
            onDismiss = { showEndPicker = false }
        )
    }

    Scaffold(
        topBar = {
            AlRuknTopBar(
                title = state.account?.name ?: "كشف الحساب",
                subtitle = state.account?.let { if (it.isActive) "كشف حساب مستقل" else "حساب معطل" },
                onBackClick = onBack
            )
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .background(MaterialTheme.colorScheme.background),
            contentAlignment = Alignment.TopCenter
        ) {
            val account = state.account
            if (account == null) {
                Box(modifier = Modifier.padding(16.dp)) {
                    EmptyStateCard(title = "الحساب غير موجود", message = "تعذر العثور على الحساب المطلوب.")
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .widthIn(max = 680.dp)
                        .fillMaxSize(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    item {
                        Card(
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            shape = RoundedCornerShape(16.dp)
                        ) {
                            Column(modifier = Modifier.padding(16.dp)) {
                                Text(
                                    text = "الأرصدة الحالية للحساب",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Spacer(modifier = Modifier.height(10.dp))
                                CurrencyBalancesFlow(
                                    balances = account.balances,
                                    emptyText = "0 ج.س"
                                )
                                if (account.isActive) {
                                    Spacer(modifier = Modifier.height(14.dp))
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        Button(
                                            onClick = { onDepositToAccount(account.id) },
                                            colors = ButtonDefaults.buttonColors(containerColor = semantics.success),
                                            modifier = Modifier.weight(1f)
                                        ) {
                                            Icon(Icons.Default.ArrowDownward, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text("إيداع")
                                        }
                                        OutlinedButton(
                                            onClick = { onWithdrawFromAccount(account.id) },
                                            modifier = Modifier.weight(1f)
                                        ) {
                                            Icon(Icons.Default.ArrowUpward, contentDescription = null, modifier = Modifier.size(16.dp), tint = semantics.danger)
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text("سحب", color = semantics.danger)
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Date Filter Row
                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            FilterChip(
                                selected = state.startDate != null,
                                onClick = { showStartPicker = true },
                                leadingIcon = { Icon(Icons.Default.CalendarMonth, contentDescription = null, modifier = Modifier.size(16.dp)) },
                                label = { Text(state.startDate?.let { "من ${DateTimeUtils.formatDate(it)}" } ?: "من تاريخ") }
                            )
                            FilterChip(
                                selected = state.endDate != null,
                                onClick = { showEndPicker = true },
                                leadingIcon = { Icon(Icons.Default.CalendarMonth, contentDescription = null, modifier = Modifier.size(16.dp)) },
                                label = { Text(state.endDate?.let { "إلى ${DateTimeUtils.formatDate(it)}" } ?: "إلى تاريخ") }
                            )
                            if (state.startDate != null || state.endDate != null) {
                                IconButton(onClick = { viewModel.setDetailDateRange(null, null) }) {
                                    Icon(Icons.Default.Clear, contentDescription = "مسح التاريخ")
                                }
                            }
                        }
                    }

                    // Period Summary
                    if (state.summaries.isNotEmpty()) {
                        item {
                            Card(
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                shape = RoundedCornerShape(14.dp)
                            ) {
                                Column(
                                    modifier = Modifier.padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text("ملخص الحركة (${state.transactions.size} عملية)", style = MaterialTheme.typography.titleSmall)
                                    state.summaries.forEach { s ->
                                        val sym = MoneyFormatter.currencyDisplayLabel(s.currencyCode)
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Text("إيداع: ${MoneyFormatter.formatMinor(s.totalDepositsMinor, sym)}", style = MaterialTheme.typography.bodySmall, color = semantics.success)
                                            Text("سحب: ${MoneyFormatter.formatMinor(s.totalWithdrawalsMinor, sym)}", style = MaterialTheme.typography.bodySmall, color = semantics.danger)
                                            Text("صافي: ${MoneyFormatter.formatMinor(s.netMinor, sym, true)}", style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Bold))
                                        }
                                    }
                                }
                            }
                        }
                    }

                    if (state.transactions.isEmpty()) {
                        item {
                            EmptyStateCard(
                                title = "لا توجد عمليات لهذا الحساب",
                                message = "لم تُسجل عمليات في الفترة المحددة.",
                                icon = Icons.AutoMirrored.Filled.ReceiptLong
                            )
                        }
                    } else {
                        items(state.transactions, key = { it.id }) { tx ->
                            TransactionRowCard(
                                transaction = tx,
                                onClick = { onOpenTransactionDetail(tx.id) }
                            )
                        }
                    }
                }
            }
        }
    }
}
