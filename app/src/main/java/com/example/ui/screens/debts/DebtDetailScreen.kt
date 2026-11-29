package com.example.ui.screens.debts

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.domain.model.DebtType
import com.example.domain.util.DateTimeUtils
import com.example.domain.util.MoneyFormatter
import com.example.ui.components.AlRuknTopBar
import com.example.ui.components.ConfirmDangerDialog
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.SectionHeader
import com.example.ui.theme.semanticColors
import kotlinx.coroutines.launch

@Composable
fun DebtDetailScreen(
    debtId: Long,
    viewModel: DebtsViewModel,
    onBack: () -> Unit,
    onOpenPerson: (Long) -> Unit,
    onRecordPayment: (debtId: Long, full: Boolean) -> Unit,
    onDebtDeleted: () -> Unit
) {
    val detailFlow = remember(debtId) { viewModel.observeDebtDetail(debtId) }
    val state by detailFlow.collectAsStateWithLifecycle()
    val semantics = MaterialTheme.semanticColors
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    var showDeleteDebtConfirm by remember { mutableStateOf(false) }
    var deletePaymentTargetId by remember { mutableStateOf<Long?>(null) }

    if (showDeleteDebtConfirm) {
        ConfirmDangerDialog(
            title = "حذف سجل الدين",
            message = "سيتم حذف هذا الدين وجميع سجلات سداده والحركات المرتبطة به. هل أنت متأكد؟",
            confirmText = "حذف نهائي",
            onConfirm = {
                showDeleteDebtConfirm = false
                viewModel.deleteDebt(debtId) { res ->
                    res.onSuccess { onDebtDeleted() }
                        .onFailure { err ->
                            scope.launch { snackbarHostState.showSnackbar(err.message ?: "تعذر الحذف") }
                        }
                }
            },
            onDismiss = { showDeleteDebtConfirm = false }
        )
    }

    deletePaymentTargetId?.let { payId ->
        ConfirmDangerDialog(
            title = "حذف عملية سداد",
            message = "هل تريد حذف هذه الدفعة؟ سيتم إعادة احتساب المبلغ المتبقي وحركة الحساب تلقائياً.",
            confirmText = "حذف الدفعة",
            onConfirm = {
                deletePaymentTargetId = null
                viewModel.deletePayment(payId) { res ->
                    res.onSuccess {
                        scope.launch { snackbarHostState.showSnackbar("تم حذف السداد وإعادة الاحتساب") }
                    }.onFailure { err ->
                        scope.launch { snackbarHostState.showSnackbar(err.message ?: "تعذر حذف السداد") }
                    }
                }
            },
            onDismiss = { deletePaymentTargetId = null }
        )
    }

    Scaffold(
        topBar = {
            AlRuknTopBar(
                title = "تفاصيل الدين",
                subtitle = "#DB-$debtId",
                onBackClick = onBack,
                actions = {
                    if (state.debt != null) {
                        IconButton(onClick = { showDeleteDebtConfirm = true }) {
                            Icon(Icons.Default.Delete, contentDescription = "حذف الدين", tint = MaterialTheme.colorScheme.error)
                        }
                    }
                }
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
            val debt = state.debt
            if (debt == null) {
                Box(modifier = Modifier.padding(16.dp)) {
                    EmptyStateCard(title = "الدين غير موجود", message = "تعذر العثور على سجل الدين.")
                }
            } else {
                val isReceivable = debt.debtType == DebtType.RECEIVABLE
                val accent = if (isReceivable) semantics.success else semantics.danger
                val sym = MoneyFormatter.currencyDisplayLabel(debt.currencyCode)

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
                            shape = RoundedCornerShape(18.dp)
                        ) {
                            Column(modifier = Modifier.padding(18.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = debt.personName,
                                        style = MaterialTheme.typography.headlineSmall,
                                        color = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.clickable { onOpenPerson(debt.personId) }
                                    )
                                    Surface(
                                        color = accent.copy(alpha = 0.14f),
                                        shape = RoundedCornerShape(8.dp)
                                    ) {
                                        Text(
                                            text = debt.debtType.shortLabelAr,
                                            style = MaterialTheme.typography.labelLarge,
                                            color = accent,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                        )
                                    }
                                }
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = debt.description,
                                    style = MaterialTheme.typography.bodyLarge
                                )
                                Text(
                                    text = "التاريخ: ${DateTimeUtils.formatDate(debt.date)} • الحالة: ${debt.status.labelAr}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )

                                Spacer(modifier = Modifier.height(14.dp))
                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                                Spacer(modifier = Modifier.height(14.dp))

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    AmountStat("إجمالي المبلغ", MoneyFormatter.formatMinor(debt.originalAmountMinor, sym), MaterialTheme.colorScheme.onSurface)
                                    AmountStat("إجمالي المسدد", MoneyFormatter.formatMinor(debt.paidAmountMinor, sym), semantics.success)
                                    AmountStat(
                                        "المتبقي",
                                        MoneyFormatter.formatMinor(debt.remainingAmountMinor, sym),
                                        if (debt.remainingAmountMinor == 0L) semantics.success else accent
                                    )
                                }

                                Spacer(modifier = Modifier.height(16.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    if (debt.remainingAmountMinor > 0L) {
                                        Button(
                                            onClick = { onRecordPayment(debt.id, true) },
                                            shape = RoundedCornerShape(12.dp),
                                            modifier = Modifier
                                                .weight(1f)
                                                .testTag("full_payment_button")
                                        ) {
                                            Icon(Icons.Default.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text("سداد كامل")
                                        }
                                        OutlinedButton(
                                            onClick = { onRecordPayment(debt.id, false) },
                                            shape = RoundedCornerShape(12.dp),
                                            modifier = Modifier
                                                .weight(1f)
                                                .testTag("partial_payment_button")
                                        ) {
                                            Icon(Icons.Default.Payments, contentDescription = null, modifier = Modifier.size(18.dp))
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text("سداد جزئي")
                                        }
                                    } else {
                                        OutlinedButton(
                                            onClick = { onRecordPayment(debt.id, false) },
                                            shape = RoundedCornerShape(12.dp),
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Text("إضافة قيد تصحيح موثق")
                                        }
                                    }
                                }
                            }
                        }
                    }

                    item {
                        SectionHeader(title = "سجل عمليات السداد (${state.payments.size})")
                    }

                    if (state.payments.isEmpty()) {
                        item {
                            EmptyStateCard(
                                title = "لا توجد دفعات سداد بعد",
                                message = "سيتم حفظ كل عملية سداد كسجل مستقل مع الحفاظ على أصل الدين.",
                                icon = Icons.Default.Payments
                            )
                        }
                    } else {
                        items(state.payments, key = { it.id }) { payment ->
                            Card(
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                shape = RoundedCornerShape(14.dp)
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(14.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Text(
                                                text = MoneyFormatter.formatMinor(payment.amountMinor, sym),
                                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                                color = semantics.success
                                            )
                                            if (payment.isAdjustment) {
                                                Spacer(modifier = Modifier.width(8.dp))
                                                Surface(
                                                    color = semantics.warningContainer,
                                                    shape = RoundedCornerShape(6.dp)
                                                ) {
                                                    Text(
                                                        text = "تصحيح موثق",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = semantics.warning,
                                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                                    )
                                                }
                                            }
                                        }
                                        Text(
                                            text = payment.description,
                                            style = MaterialTheme.typography.bodyMedium
                                        )
                                        Text(
                                            text = "${payment.accountName ?: "بدون حساب"} • ${DateTimeUtils.formatDate(payment.paymentDate)}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    IconButton(onClick = { deletePaymentTargetId = payment.id }) {
                                        Icon(
                                            Icons.Default.Delete,
                                            contentDescription = "حذف السداد",
                                            tint = MaterialTheme.colorScheme.error
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AmountStat(label: String, value: String, color: androidx.compose.ui.graphics.Color) {
    Column {
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(modifier = Modifier.height(2.dp))
        Text(value, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = color)
    }
}
