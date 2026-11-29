package com.example.ui.screens.debts

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.domain.util.DateTimeUtils
import com.example.domain.util.MoneyFormatter
import com.example.ui.components.AlRuknTopBar
import com.example.ui.components.DatePickerModal
import com.example.ui.components.EmptyStateCard
import com.example.ui.theme.semanticColors

@Composable
fun DebtPaymentFormScreen(
    debtId: Long,
    isFullDefault: Boolean,
    viewModel: DebtsViewModel,
    onBack: () -> Unit,
    onSaved: () -> Unit
) {
    val debtDetailFlow = remember(debtId) { viewModel.observeDebtDetail(debtId) }
    val debtState by debtDetailFlow.collectAsStateWithLifecycle()
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val semantics = MaterialTheme.semanticColors

    var isFullMode by rememberSaveable { mutableStateOf(isFullDefault) }
    var amountInput by rememberSaveable { mutableStateOf("") }
    var selectedAccountId by rememberSaveable { mutableStateOf<Long?>(null) }
    var postAccountTx by rememberSaveable { mutableStateOf(true) }
    var paymentDateMillis by rememberSaveable { mutableLongStateOf(System.currentTimeMillis()) }
    var description by rememberSaveable { mutableStateOf("سداد دفعة") }
    var isDocumentedAdjustment by rememberSaveable { mutableStateOf(false) }

    var showDatePicker by remember { mutableStateOf(false) }
    var isSaving by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var initializedAmount by rememberSaveable { mutableStateOf(false) }

    val debt = debtState.debt
    LaunchedEffect(debt?.id, isFullDefault) {
        if (debt != null && !initializedAmount) {
            initializedAmount = true
            if (isFullDefault && debt.remainingAmountMinor > 0L) {
                amountInput = MoneyFormatter.formatMinorForInput(debt.remainingAmountMinor)
                description = "سداد كامل للدين"
            }
            if (selectedAccountId == null) {
                selectedAccountId = debt.accountId ?: uiState.accounts.firstOrNull()?.id
            }
        }
    }
    LaunchedEffect(uiState.accounts) {
        if (selectedAccountId == null && uiState.accounts.isNotEmpty()) {
            selectedAccountId = uiState.accounts.first().id
        }
    }

    if (showDatePicker) {
        DatePickerModal(
            initialMillis = paymentDateMillis,
            onDateSelected = { millis ->
                val d = DateTimeUtils.toLocalDate(millis)
                paymentDateMillis = DateTimeUtils.combineDateAndTime(d, DateTimeUtils.toLocalTime(paymentDateMillis))
            },
            onDismiss = { showDatePicker = false }
        )
    }

    Scaffold(
        topBar = {
            AlRuknTopBar(
                title = "تسجيل سداد",
                subtitle = debt?.personName,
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
            if (debt == null) {
                Box(modifier = Modifier.padding(16.dp)) {
                    EmptyStateCard(title = "الدين غير موجود", message = "تعذر تحميل تفاصيل الدين.")
                }
            } else {
                val sym = MoneyFormatter.currencyDisplayLabel(debt.currencyCode)
                Column(
                    modifier = Modifier
                        .widthIn(max = 640.dp)
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Text(debt.description, style = MaterialTheme.typography.titleMedium)
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = "المتبقي للسداد: ${MoneyFormatter.formatMinor(debt.remainingAmountMinor, sym)}",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }

                    // Full vs Partial Selector
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilterChip(
                            selected = isFullMode,
                            onClick = {
                                isFullMode = true
                                if (debt.remainingAmountMinor > 0L) {
                                    amountInput = MoneyFormatter.formatMinorForInput(debt.remainingAmountMinor)
                                }
                                description = "سداد كامل للدين"
                                errorMessage = null
                            },
                            label = { Text("سداد كامل") },
                            modifier = Modifier.weight(1f)
                        )
                        FilterChip(
                            selected = !isFullMode,
                            onClick = {
                                isFullMode = false
                                amountInput = ""
                                description = "سداد جزئي"
                                errorMessage = null
                            },
                            label = { Text("سداد جزئي") },
                            modifier = Modifier.weight(1f)
                        )
                    }

                    OutlinedTextField(
                        value = amountInput,
                        onValueChange = {
                            amountInput = it
                            isFullMode = false
                            errorMessage = null
                        },
                        label = { Text("المبلغ المدفوع ($sym)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("payment_amount_input")
                    )

                    // Account Selector
                    Text("الحساب المالي", style = MaterialTheme.typography.titleSmall)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        uiState.accounts.forEach { acc ->
                            FilterChip(
                                selected = selectedAccountId == acc.id,
                                onClick = { selectedAccountId = acc.id },
                                label = { Text(acc.name) }
                            )
                        }
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { postAccountTx = !postAccountTx }
                    ) {
                        Checkbox(checked = postAccountTx, onCheckedChange = { postAccountTx = it })
                        Text(
                            text = "تسجيل السداد في حركة الحساب تلقائياً",
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }

                    OutlinedButton(
                        onClick = { showDatePicker = true },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Default.CalendarMonth, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("تاريخ السداد: ${DateTimeUtils.formatDate(paymentDateMillis)}")
                    }

                    OutlinedTextField(
                        value = description,
                        onValueChange = { description = it; errorMessage = null },
                        label = { Text("البيان") },
                        minLines = 2,
                        maxLines = 3,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    )

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { isDocumentedAdjustment = !isDocumentedAdjustment }
                    ) {
                        Checkbox(
                            checked = isDocumentedAdjustment,
                            onCheckedChange = { isDocumentedAdjustment = it }
                        )
                        Column {
                            Text("عملية تصحيح موثقة", style = MaterialTheme.typography.bodyMedium)
                            Text(
                                "يسمح بتسجيل مبلغ يتجاوز المتبقي فقط عند توثيق السبب في البيان",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    if (!errorMessage.isNullOrBlank()) {
                        Surface(
                            color = semantics.dangerContainer,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = errorMessage!!,
                                color = semantics.danger,
                                style = MaterialTheme.typography.bodyMedium,
                                modifier = Modifier.padding(12.dp)
                            )
                        }
                    }

                    Button(
                        onClick = {
                            if (isSaving) return@Button
                            val amountMinor = MoneyFormatter.parseAmountToMinor(amountInput)
                            if (amountMinor == null || amountMinor <= 0L) {
                                errorMessage = "يرجى إدخال مبلغ صحيح أكبر من صفر"
                                return@Button
                            }
                            isSaving = true
                            viewModel.recordPayment(
                                debtId = debt.id,
                                amountMinor = amountMinor,
                                accountId = selectedAccountId,
                                postAccountTransaction = postAccountTx,
                                paymentDate = paymentDateMillis,
                                description = description,
                                isDocumentedAdjustment = isDocumentedAdjustment
                            ) { res ->
                                isSaving = false
                                res.onSuccess { onSaved() }
                                    .onFailure { err -> errorMessage = err.message ?: "تعذر تسجيل السداد" }
                            }
                        },
                        enabled = !isSaving,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                            .testTag("save_payment_button")
                    ) {
                        if (isSaving) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(20.dp),
                                color = MaterialTheme.colorScheme.onPrimary,
                                strokeWidth = 2.dp
                            )
                        } else {
                            Text("تأكيد السداد", style = MaterialTheme.typography.titleMedium)
                        }
                    }
                }
            }
        }
    }
}
