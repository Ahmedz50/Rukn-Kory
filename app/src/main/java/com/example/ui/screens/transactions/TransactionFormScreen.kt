package com.example.ui.screens.transactions

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccessTime
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.domain.model.TransactionType
import com.example.domain.util.DateTimeUtils
import com.example.domain.util.MoneyFormatter
import com.example.ui.components.AlRuknTopBar
import com.example.ui.components.DatePickerModal
import com.example.ui.components.TimePickerModal
import com.example.ui.components.bringIntoViewOnFocus
import com.example.ui.theme.semanticColors

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TransactionFormScreen(
    viewModel: TransactionFormViewModel,
    onBack: () -> Unit,
    onSavedSuccess: () -> Unit
) {
    val uiModel by viewModel.uiState.collectAsStateWithLifecycle()
    val form = uiModel.form
    val semantics = MaterialTheme.semanticColors

    var showDatePicker by remember { mutableStateOf(false) }
    var showTimePicker by remember { mutableStateOf(false) }

    if (showDatePicker) {
        DatePickerModal(
            initialMillis = form.dateTimeMillis,
            onDateSelected = viewModel::onDatePicked,
            onDismiss = { showDatePicker = false }
        )
    }
    if (showTimePicker) {
        val currentTime = DateTimeUtils.toLocalTime(form.dateTimeMillis)
        TimePickerModal(
            initialHour = currentTime.hour,
            initialMinute = currentTime.minute,
            onTimeSelected = viewModel::onTimePicked,
            onDismiss = { showTimePicker = false }
        )
    }

    Scaffold(
        topBar = {
            AlRuknTopBar(
                title = if (form.existingId == null) "تسجيل عملية مالية" else "تعديل العملية المالية",
                onBackClick = onBack
            )
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .consumeWindowInsets(innerPadding)
                .imePadding()
                .background(MaterialTheme.colorScheme.background),
            contentAlignment = Alignment.TopCenter
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = 640.dp)
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .navigationBarsPadding()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // 1. Transaction Type Toggle
                Text("نوع العملية", style = MaterialTheme.typography.titleSmall)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    val isDeposit = form.type == TransactionType.DEPOSIT
                    TypeChoiceCard(
                        label = "إيداع (وارد)",
                        icon = Icons.Default.ArrowDownward,
                        selected = isDeposit,
                        accentColor = semantics.success,
                        containerColor = semantics.successContainer,
                        onClick = { viewModel.onTypeChange(TransactionType.DEPOSIT) },
                        tag = "type_deposit_button",
                        modifier = Modifier.weight(1f)
                    )
                    TypeChoiceCard(
                        label = "سحب (منصرف)",
                        icon = Icons.Default.ArrowUpward,
                        selected = !isDeposit,
                        accentColor = semantics.danger,
                        containerColor = semantics.dangerContainer,
                        onClick = { viewModel.onTypeChange(TransactionType.WITHDRAWAL) },
                        tag = "type_withdrawal_button",
                        modifier = Modifier.weight(1f)
                    )
                }

                // 2. Account Selection
                Text("الحساب المالي", style = MaterialTheme.typography.titleSmall)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    uiModel.accounts.forEach { acc ->
                        FilterChip(
                            selected = form.selectedAccountId == acc.id,
                            onClick = { viewModel.onAccountChange(acc.id) },
                            label = { Text(acc.name) },
                            leadingIcon = if (form.selectedAccountId == acc.id) {
                                { Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(16.dp)) }
                            } else null,
                            modifier = Modifier.testTag("account_chip_${acc.id}")
                        )
                    }
                }

                // 3. Currency Selection
                Text("العملة", style = MaterialTheme.typography.titleSmall)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    uiModel.currencies.forEach { cur ->
                        FilterChip(
                            selected = form.selectedCurrencyCode == cur.code,
                            onClick = { viewModel.onCurrencyChange(cur.code) },
                            label = { Text("${cur.nameAr} (${cur.code})") },
                            modifier = Modifier.testTag("currency_chip_${cur.code}")
                        )
                    }
                }

                // 4. Amount Input
                OutlinedTextField(
                    value = form.amountInput,
                    onValueChange = viewModel::onAmountChange,
                    label = { Text("المبلغ (${form.selectedCurrencyCode})") },
                    placeholder = { Text("مثال: 25000") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .bringIntoViewOnFocus()
                        .testTag("transaction_amount_input")
                )

                // 4b. Optional Bank Commission Input (only for Withdrawal on Bank/Electronic account)
                AnimatedVisibility(visible = uiModel.showCommissionField) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedTextField(
                            value = form.commissionInput,
                            onValueChange = viewModel::onCommissionChange,
                            label = { Text("عمولة البنك (اختياري) (${form.selectedCurrencyCode})") },
                            placeholder = { Text("0") },
                            supportingText = {
                                Text("تُسجل العمولة كعملية مصروف مستقلة بتصنيف (عمولة بنكية) وتُخصم مرة واحدة من رصيد الحساب.")
                            },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Default.AccountBalance,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .bringIntoViewOnFocus()
                                .testTag("transaction_commission_input")
                        )

                        val previewAmount = uiModel.previewAmountMinor
                        if (previewAmount != null && uiModel.previewCommissionMinor > 0L) {
                            val sym = MoneyFormatter.currencyDisplayLabel(form.selectedCurrencyCode)
                            val totalDeducted = uiModel.previewTotalDeductedMinor ?: previewAmount
                            Card(
                                colors = CardDefaults.cardColors(containerColor = semantics.warningContainer),
                                border = BorderStroke(1.dp, semantics.warning.copy(alpha = 0.45f)),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("commission_summary_card")
                            ) {
                                Column(
                                    modifier = Modifier.padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text("مبلغ السحب الأصلي", style = MaterialTheme.typography.bodySmall)
                                        Text(
                                            MoneyFormatter.formatMinor(previewAmount, sym),
                                            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold)
                                        )
                                    }
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text("عمولة بنكية (مصروف مستقل)", style = MaterialTheme.typography.bodySmall)
                                        Text(
                                            MoneyFormatter.formatMinor(uiModel.previewCommissionMinor, sym),
                                            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                                            color = semantics.warning
                                        )
                                    }
                                    HorizontalDivider(color = semantics.warning.copy(alpha = 0.25f))
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(
                                            "إجمالي المخصوم من الحساب",
                                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold)
                                        )
                                        Text(
                                            MoneyFormatter.formatMinor(totalDeducted, sym),
                                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                            color = semantics.danger
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // 5. Description
                OutlinedTextField(
                    value = form.description,
                    onValueChange = viewModel::onDescriptionChange,
                    label = { Text("البيان / وصف العملية") },
                    placeholder = { Text("مثال: مبيعات قطع غيار توسان / شراء فلاتر") },
                    singleLine = false,
                    minLines = 2,
                    maxLines = 3,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .bringIntoViewOnFocus()
                        .testTag("transaction_description_input")
                )

                // 6. Optional Person link
                if (uiModel.persons.isNotEmpty()) {
                    Text("ربط بشخص (اختياري)", style = MaterialTheme.typography.titleSmall)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilterChip(
                            selected = form.selectedPersonId == null,
                            onClick = { viewModel.onPersonChange(null) },
                            label = { Text("بدون شخص") }
                        )
                        uiModel.persons.forEach { p ->
                            FilterChip(
                                selected = form.selectedPersonId == p.id,
                                onClick = { viewModel.onPersonChange(p.id) },
                                label = { Text(p.name) }
                            )
                        }
                    }
                }

                // 7. Date & Time
                Text("التاريخ والوقت", style = MaterialTheme.typography.titleSmall)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = { showDatePicker = true },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Default.CalendarMonth, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(DateTimeUtils.formatDate(form.dateTimeMillis))
                    }
                    OutlinedButton(
                        onClick = { showTimePicker = true },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Default.AccessTime, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(DateTimeUtils.formatTime(form.dateTimeMillis))
                    }
                }

                // 8. Optional Notes
                OutlinedTextField(
                    value = form.notes,
                    onValueChange = viewModel::onNotesChange,
                    label = { Text("ملاحظات إضافية (اختياري)") },
                    minLines = 2,
                    maxLines = 4,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .bringIntoViewOnFocus()
                )

                if (!form.errorMessage.isNullOrBlank()) {
                    Surface(
                        color = semantics.dangerContainer,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = form.errorMessage,
                            color = semantics.danger,
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }

                Button(
                    onClick = { viewModel.save(onSavedSuccess) },
                    enabled = !form.isSaving,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("save_transaction_button")
                ) {
                    if (form.isSaving) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            color = MaterialTheme.colorScheme.onPrimary,
                            strokeWidth = 2.dp
                        )
                    } else {
                        Text(
                            text = if (form.existingId == null) "حفظ العملية" else "حفظ التعديلات",
                            style = MaterialTheme.typography.titleMedium
                        )
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }
}

@Composable
private fun TypeChoiceCard(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    selected: Boolean,
    accentColor: androidx.compose.ui.graphics.Color,
    containerColor: androidx.compose.ui.graphics.Color,
    onClick: () -> Unit,
    tag: String,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier
            .clickable(onClick = onClick)
            .testTag(tag),
        colors = CardDefaults.cardColors(
            containerColor = if (selected) containerColor else MaterialTheme.colorScheme.surface
        ),
        border = BorderStroke(
            width = if (selected) 2.dp else 1.dp,
            color = if (selected) accentColor else MaterialTheme.colorScheme.outlineVariant
        ),
        shape = RoundedCornerShape(14.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 14.dp, horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = if (selected) accentColor else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(20.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.titleSmall.copy(
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold
                ),
                color = if (selected) accentColor else MaterialTheme.colorScheme.onSurface
            )
        }
    }
}
