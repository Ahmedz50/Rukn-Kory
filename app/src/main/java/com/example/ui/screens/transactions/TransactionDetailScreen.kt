package com.example.ui.screens.transactions

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import com.example.ui.components.ConfirmDangerDialog
import com.example.ui.components.EmptyStateCard
import com.example.ui.theme.semanticColors

@Composable
fun TransactionDetailScreen(
    txId: Long,
    viewModel: TransactionsViewModel,
    onBack: () -> Unit,
    onEdit: (Long) -> Unit,
    onDeleted: () -> Unit
) {
    val txFlow = remember(txId) { viewModel.observeTransactionDetail(txId) }
    val tx by txFlow.collectAsStateWithLifecycle()
    var showDeleteConfirm by remember { mutableStateOf(false) }
    var deleteError by remember { mutableStateOf<String?>(null) }
    val semantics = MaterialTheme.semanticColors

    if (showDeleteConfirm) {
        ConfirmDangerDialog(
            title = "حذف العملية المالية",
            message = "هل أنت متأكد من حذف هذه العملية؟ سيتم إعادة احتساب رصيد الحساب والتقارير تلقائياً.",
            confirmText = "حذف نهائي",
            onConfirm = {
                showDeleteConfirm = false
                viewModel.deleteTransaction(txId) { result ->
                    result.onSuccess { onDeleted() }
                        .onFailure { deleteError = it.message ?: "تعذر حذف العملية" }
                }
            },
            onDismiss = { showDeleteConfirm = false }
        )
    }

    Scaffold(
        topBar = {
            AlRuknTopBar(
                title = "تفاصيل العملية",
                subtitle = "#TX-$txId",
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
            val record = tx
            if (record == null) {
                Box(modifier = Modifier.padding(16.dp)) {
                    EmptyStateCard(
                        title = "العملية غير موجودة",
                        message = "ربما تم حذف هذه العملية مسبقاً."
                    )
                }
            } else {
                val isDeposit = record.type == TransactionType.DEPOSIT
                val accent = if (isDeposit) semantics.success else semantics.danger
                val bg = if (isDeposit) semantics.successContainer else semantics.dangerContainer

                Column(
                    modifier = Modifier
                        .widthIn(max = 640.dp)
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        shape = RoundedCornerShape(18.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(20.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Surface(color = bg, shape = RoundedCornerShape(10.dp)) {
                                Text(
                                    text = record.type.labelAr,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = accent,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                )
                            }
                            Spacer(modifier = Modifier.height(12.dp))
                            Text(
                                text = (if (isDeposit) "+" else "-") + MoneyFormatter.formatMinor(
                                    record.amountMinor,
                                    MoneyFormatter.currencyDisplayLabel(record.currencyCode)
                                ),
                                style = MaterialTheme.typography.displayMedium.copy(fontWeight = FontWeight.Bold),
                                color = accent
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = record.description,
                                style = MaterialTheme.typography.titleMedium
                            )
                        }
                    }

                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            val sym = MoneyFormatter.currencyDisplayLabel(record.currencyCode)
                            DetailRow("رقم العملية", "#TX-${record.id}")
                            if (record.category.isNotBlank()) {
                                DetailDivider()
                                DetailRow("التصنيف", record.category)
                            }
                            if (record.parentTransactionId != null) {
                                DetailDivider()
                                DetailRow("مرتبط بعملية السحب", "#TX-${record.parentTransactionId}")
                            }
                            if (record.commissionAmountMinor > 0L) {
                                DetailDivider()
                                DetailRow("مبلغ السحب الأصلي", MoneyFormatter.formatMinor(record.amountMinor, sym))
                                DetailDivider()
                                DetailRow("عمولة البنك المرفقة", MoneyFormatter.formatMinor(record.commissionAmountMinor, sym))
                                DetailDivider()
                                DetailRow("إجمالي المخصوم من الحساب", MoneyFormatter.formatMinor(record.totalDeductedMinor, sym))
                            }
                            DetailDivider()
                            DetailRow("الحساب", record.accountName)
                            DetailDivider()
                            DetailRow("العملة", record.currencyCode)
                            if (!record.personName.isNullOrBlank()) {
                                DetailDivider()
                                DetailRow("الشخص", record.personName)
                            }
                            DetailDivider()
                            DetailRow("تاريخ العملية", DateTimeUtils.formatDateTime(record.date))
                            if (record.notes.isNotBlank()) {
                                DetailDivider()
                                DetailRow("ملاحظات", record.notes)
                            }
                            DetailDivider()
                            DetailRow("تاريخ الإنشاء", DateTimeUtils.formatDateTime(record.createdAt))
                            DetailDivider()
                            DetailRow("آخر تحديث", DateTimeUtils.formatDateTime(record.updatedAt))
                        }
                    }

                    if (!deleteError.isNullOrBlank()) {
                        Surface(
                            color = semantics.dangerContainer,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = deleteError!!,
                                color = semantics.danger,
                                style = MaterialTheme.typography.bodyMedium,
                                modifier = Modifier.padding(12.dp)
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        OutlinedButton(
                            onClick = { onEdit(record.id) },
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("edit_transaction_button")
                        ) {
                            Icon(Icons.Default.Edit, contentDescription = null)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("تعديل")
                        }
                        Button(
                            onClick = { showDeleteConfirm = true },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.error,
                                contentColor = MaterialTheme.colorScheme.onError
                            ),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("delete_transaction_button")
                        ) {
                            Icon(Icons.Default.Delete, contentDescription = null)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("حذف")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DetailRow(label: String, value: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(modifier = Modifier.width(12.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

@Composable
private fun DetailDivider() {
    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
}
