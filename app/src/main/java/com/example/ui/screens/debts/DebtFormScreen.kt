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
import androidx.compose.material.icons.filled.PersonAdd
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
import androidx.compose.material3.TextButton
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
import com.example.domain.model.DebtType
import com.example.domain.util.DateTimeUtils
import com.example.domain.util.MoneyFormatter
import com.example.ui.components.AlRuknTopBar
import com.example.ui.components.DatePickerModal
import com.example.ui.theme.semanticColors

@Composable
fun DebtFormScreen(
    viewModel: DebtsViewModel,
    initialPersonId: Long? = null,
    initialDebtType: DebtType? = null,
    onBack: () -> Unit,
    onSaved: (Long) -> Unit
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val semantics = MaterialTheme.semanticColors

    var selectedPersonId by rememberSaveable { mutableStateOf(initialPersonId) }
    var debtTypeName by rememberSaveable { mutableStateOf((initialDebtType ?: DebtType.RECEIVABLE).name) }
    var amountInput by rememberSaveable { mutableStateOf("") }
    var selectedCurrency by rememberSaveable { mutableStateOf("SDG") }
    var selectedAccountId by rememberSaveable { mutableStateOf<Long?>(null) }
    var postAccountTx by rememberSaveable { mutableStateOf(false) }
    var description by rememberSaveable { mutableStateOf("") }
    var dateMillis by rememberSaveable { mutableLongStateOf(System.currentTimeMillis()) }

    var showDatePicker by remember { mutableStateOf(false) }
    var showAddPerson by remember { mutableStateOf(false) }
    var isSaving by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(uiState.persons) {
        if (selectedPersonId == null && uiState.persons.isNotEmpty()) {
            selectedPersonId = uiState.persons.first().id
        }
    }
    LaunchedEffect(uiState.accounts) {
        if (selectedAccountId == null && uiState.accounts.isNotEmpty()) {
            selectedAccountId = uiState.accounts.first().id
        }
    }

    if (showDatePicker) {
        DatePickerModal(
            initialMillis = dateMillis,
            onDateSelected = { millis ->
                val localDate = DateTimeUtils.toLocalDate(millis)
                dateMillis = DateTimeUtils.combineDateAndTime(localDate, DateTimeUtils.toLocalTime(dateMillis))
            },
            onDismiss = { showDatePicker = false }
        )
    }

    if (showAddPerson) {
        AddPersonDialog(
            onConfirm = { name, phone, notes ->
                viewModel.addPerson(name, phone, notes) { res ->
                    res.onSuccess { newId ->
                        selectedPersonId = newId
                        showAddPerson = false
                        errorMessage = null
                    }.onFailure { err ->
                        errorMessage = err.message
                    }
                }
            },
            onDismiss = { showAddPerson = false }
        )
    }

    val currentDebtType = DebtType.valueOf(debtTypeName)

    Scaffold(
        topBar = {
            AlRuknTopBar(
                title = "تسجيل دين جديد",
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
            Column(
                modifier = Modifier
                    .widthIn(max = 640.dp)
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Person Picker + quick add
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("الشخص / الجهة", style = MaterialTheme.typography.titleSmall)
                    TextButton(
                        onClick = { showAddPerson = true },
                        modifier = Modifier.testTag("debt_form_add_person_button")
                    ) {
                        Icon(Icons.Default.PersonAdd, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("إضافة شخص جديد")
                    }
                }

                if (uiState.persons.isEmpty()) {
                    OutlinedButton(
                        onClick = { showAddPerson = true },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Icon(Icons.Default.PersonAdd, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("أضف أول عميل أو مورد")
                    }
                } else {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        uiState.persons.forEach { p ->
                            FilterChip(
                                selected = selectedPersonId == p.id,
                                onClick = { selectedPersonId = p.id },
                                label = { Text(p.name) }
                            )
                        }
                    }
                }

                // Debt Type
                Text("نوع الدين", style = MaterialTheme.typography.titleSmall)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    DebtType.entries.forEach { dt ->
                        val selected = currentDebtType == dt
                        val accent = if (dt == DebtType.RECEIVABLE) semantics.success else semantics.danger
                        val bg = if (dt == DebtType.RECEIVABLE) semantics.successContainer else semantics.dangerContainer
                        Card(
                            modifier = Modifier
                                .weight(1f)
                                .clickable { debtTypeName = dt.name }
                                .testTag("debt_type_${dt.name}"),
                            colors = CardDefaults.cardColors(
                                containerColor = if (selected) bg else MaterialTheme.colorScheme.surface
                            ),
                            border = BorderStroke(
                                if (selected) 2.dp else 1.dp,
                                if (selected) accent else MaterialTheme.colorScheme.outlineVariant
                            ),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text(
                                    text = dt.shortLabelAr,
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                    color = if (selected) accent else MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = if (dt == DebtType.RECEIVABLE) "مستحق للمحل" else "مستحق على المحل",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }

                // Currency
                Text("العملة", style = MaterialTheme.typography.titleSmall)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    uiState.currencies.forEach { c ->
                        FilterChip(
                            selected = selectedCurrency == c.code,
                            onClick = { selectedCurrency = c.code },
                            label = { Text("${c.nameAr} (${c.code})") }
                        )
                    }
                }

                // Amount
                OutlinedTextField(
                    value = amountInput,
                    onValueChange = { amountInput = it; errorMessage = null },
                    label = { Text("المبلغ ($selectedCurrency)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("debt_amount_input")
                )

                // Description
                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it; errorMessage = null },
                    label = { Text("البيان / التفاصيل") },
                    placeholder = { Text("مثال: طقم فرامل هيونداي إلنترا آجل") },
                    minLines = 2,
                    maxLines = 3,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("debt_description_input")
                )

                // Date
                OutlinedButton(
                    onClick = { showDatePicker = true },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Default.CalendarMonth, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("التاريخ: ${DateTimeUtils.formatDate(dateMillis)}")
                }

                // Optional Linked Account
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { postAccountTx = !postAccountTx }
                        ) {
                            Checkbox(
                                checked = postAccountTx,
                                onCheckedChange = { postAccountTx = it }
                            )
                            Column {
                                Text(
                                    text = "ترحيل حركة نقدية في الحساب المرتبط",
                                    style = MaterialTheme.typography.titleSmall
                                )
                                Text(
                                    text = "فعّله إذا تم استلام أو صرف مبلغ نقدي فعلي مع هذا الدين",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        if (uiState.accounts.isNotEmpty()) {
                            Spacer(modifier = Modifier.height(8.dp))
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
                        }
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
                        val personId = selectedPersonId
                        if (personId == null) {
                            errorMessage = "يرجى اختيار الشخص أو إضافة شخص جديد أولاً"
                            return@Button
                        }
                        val amountMinor = MoneyFormatter.parseAmountToMinor(amountInput)
                        if (amountMinor == null || amountMinor <= 0L) {
                            errorMessage = "يرجى إدخال مبلغ صحيح أكبر من صفر"
                            return@Button
                        }
                        if (description.trim().isEmpty()) {
                            errorMessage = "يرجى إدخال بيان الدين"
                            return@Button
                        }
                        isSaving = true
                        viewModel.addDebt(
                            personId = personId,
                            debtType = currentDebtType,
                            amountMinor = amountMinor,
                            currencyCode = selectedCurrency,
                            accountId = selectedAccountId,
                            postAccountTransaction = postAccountTx,
                            description = description,
                            date = dateMillis
                        ) { res ->
                            isSaving = false
                            res.onSuccess { id -> onSaved(id) }
                                .onFailure { err -> errorMessage = err.message ?: "تعذر حفظ الدين" }
                        }
                    },
                    enabled = !isSaving,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("save_debt_button")
                ) {
                    if (isSaving) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            color = MaterialTheme.colorScheme.onPrimary,
                            strokeWidth = 2.dp
                        )
                    } else {
                        Text("حفظ الدين", style = MaterialTheme.typography.titleMedium)
                    }
                }
            }
        }
    }
}
