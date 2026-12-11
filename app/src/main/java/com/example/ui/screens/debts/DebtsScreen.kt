package com.example.ui.screens.debts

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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.domain.model.DebtType
import com.example.ui.components.AlRuknTopBar
import com.example.ui.components.CurrencyBalancesFlow
import com.example.ui.components.DebtRowCard
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.bringIntoViewOnFocus
import com.example.ui.theme.semanticColors
import kotlinx.coroutines.launch

@Composable
fun DebtsScreen(
    viewModel: DebtsViewModel,
    onAddDebt: () -> Unit,
    onOpenDebtDetail: (Long) -> Unit,
    onOpenPersonDetail: (Long) -> Unit
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    var selectedTab by remember { mutableIntStateOf(0) } // 0 = الديون, 1 = الأشخاص
    var showAddPersonDialog by remember { mutableStateOf(false) }
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val semantics = MaterialTheme.semanticColors

    if (showAddPersonDialog) {
        AddPersonDialog(
            onConfirm = { name, phone, notes ->
                viewModel.addPerson(name, phone, notes) { res ->
                    res.onSuccess {
                        showAddPersonDialog = false
                        scope.launch { snackbarHostState.showSnackbar("تمت إضافة الشخص بنجاح") }
                    }.onFailure { err ->
                        scope.launch { snackbarHostState.showSnackbar(err.message ?: "تعذر الإضافة") }
                    }
                }
            },
            onDismiss = { showAddPersonDialog = false }
        )
    }

    Scaffold(
        topBar = {
            AlRuknTopBar(
                title = "إدارة الديون",
                subtitle = "${uiState.debts.size} سجل • ${uiState.persons.size} شخص",
                actions = {
                    IconButton(
                        onClick = { showAddPersonDialog = true },
                        modifier = Modifier.testTag("add_person_top_button")
                    ) {
                        Icon(Icons.Default.PersonAdd, contentDescription = "إضافة شخص")
                    }
                }
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
        floatingActionButton = {
            FloatingActionButton(
                onClick = onAddDebt,
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier.testTag("fab_add_debt")
            ) {
                Icon(Icons.Default.Add, contentDescription = "إضافة دين جديد")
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
                TabRow(selectedTabIndex = selectedTab) {
                    Tab(
                        selected = selectedTab == 0,
                        onClick = { selectedTab = 0 },
                        text = { Text("سجل الديون") }
                    )
                    Tab(
                        selected = selectedTab == 1,
                        onClick = { selectedTab = 1 },
                        text = { Text("العملاء والموردون (${uiState.persons.size})") }
                    )
                }

                OutlinedTextField(
                    value = uiState.filter.query,
                    onValueChange = viewModel::updateQuery,
                    placeholder = { Text("ابحث بالاسم أو البيان أو الهاتف...") },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = "بحث") },
                    trailingIcon = {
                        if (uiState.filter.query.isNotEmpty()) {
                            IconButton(onClick = { viewModel.updateQuery("") }) {
                                Icon(Icons.Default.Clear, contentDescription = "مسح")
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 10.dp)
                        .testTag("debts_search_input")
                )

                if (selectedTab == 0) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                            .padding(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilterChip(
                            selected = uiState.filter.debtType == null,
                            onClick = { viewModel.updateDebtType(null) },
                            label = { Text("الكل") }
                        )
                        FilterChip(
                            selected = uiState.filter.debtType == DebtType.RECEIVABLE,
                            onClick = {
                                viewModel.updateDebtType(
                                    if (uiState.filter.debtType == DebtType.RECEIVABLE) null else DebtType.RECEIVABLE
                                )
                            },
                            label = { Text("عليه (مستحق للمحل)") }
                        )
                        FilterChip(
                            selected = uiState.filter.debtType == DebtType.PAYABLE,
                            onClick = {
                                viewModel.updateDebtType(
                                    if (uiState.filter.debtType == DebtType.PAYABLE) null else DebtType.PAYABLE
                                )
                            },
                            label = { Text("له (مستحق على المحل)") }
                        )
                        FilterChip(
                            selected = uiState.filter.onlyOpen,
                            onClick = { viewModel.updateOnlyOpen(!uiState.filter.onlyOpen) },
                            label = { Text("غير المسددة فقط") }
                        )
                    }

                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 88.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        item {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Card(
                                    modifier = Modifier.weight(1f),
                                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                    shape = RoundedCornerShape(14.dp)
                                ) {
                                    Column(modifier = Modifier.padding(12.dp)) {
                                        Text("مستحق للمحل (عليه)", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        Spacer(modifier = Modifier.height(6.dp))
                                        CurrencyBalancesFlow(
                                            balances = uiState.totalReceivablesByCurrency,
                                            emptyText = "0 ج.س",
                                            textColor = semantics.success,
                                            pillContainerColor = semantics.successContainer
                                        )
                                    }
                                }
                                Card(
                                    modifier = Modifier.weight(1f),
                                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                    shape = RoundedCornerShape(14.dp)
                                ) {
                                    Column(modifier = Modifier.padding(12.dp)) {
                                        Text("مستحق على المحل (له)", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        Spacer(modifier = Modifier.height(6.dp))
                                        CurrencyBalancesFlow(
                                            balances = uiState.totalPayablesByCurrency,
                                            emptyText = "0 ج.س",
                                            textColor = semantics.danger,
                                            pillContainerColor = semantics.dangerContainer
                                        )
                                    }
                                }
                            }
                        }

                        if (uiState.debts.isEmpty()) {
                            item {
                                EmptyStateCard(
                                    title = "لا توجد ديون مطابقة",
                                    message = "اضغط على (+) لتسجيل دين جديد لعميل أو مورد.",
                                    actionLabel = "إضافة دين جديد",
                                    onActionClick = onAddDebt
                                )
                            }
                        } else {
                            items(uiState.debts, key = { it.id }) { debt ->
                                DebtRowCard(
                                    debt = debt,
                                    onClick = { onOpenDebtDetail(debt.id) }
                                )
                            }
                        }
                    }
                } else {
                    val filteredPersons = remember(uiState.persons, uiState.filter.query) {
                        val q = uiState.filter.query.trim().lowercase()
                        if (q.isEmpty()) uiState.persons
                        else uiState.persons.filter { p ->
                            p.name.lowercase().contains(q) || (p.phone?.contains(q) == true)
                        }
                    }

                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 88.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        if (filteredPersons.isEmpty()) {
                            item {
                                EmptyStateCard(
                                    title = "لا يوجد أشخاص مسجلون",
                                    message = "أضف عميلاً أو مورداً لمتابعة ديونه وسداداته.",
                                    icon = Icons.Default.Person,
                                    actionLabel = "إضافة شخص",
                                    onActionClick = { showAddPersonDialog = true }
                                )
                            }
                        } else {
                            items(filteredPersons, key = { it.id }) { person ->
                                Card(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { onOpenPersonDetail(person.id) },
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
                                        Box(
                                            modifier = Modifier
                                                .size(42.dp)
                                                .clip(CircleShape)
                                                .background(MaterialTheme.colorScheme.primaryContainer),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                Icons.Default.Person,
                                                contentDescription = person.name,
                                                tint = MaterialTheme.colorScheme.primary
                                            )
                                        }
                                        Spacer(modifier = Modifier.width(12.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(person.name, style = MaterialTheme.typography.titleMedium)
                                            if (!person.phone.isNullOrBlank()) {
                                                Text(
                                                    person.phone,
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                            if (person.notes.isNotBlank()) {
                                                Text(
                                                    person.notes,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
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
    }
}

@Composable
fun AddPersonDialog(
    initialName: String = "",
    initialPhone: String = "",
    initialNotes: String = "",
    title: String = "إضافة شخص جديد",
    onConfirm: (name: String, phone: String?, notes: String) -> Unit,
    onDismiss: () -> Unit
) {
    var name by remember { mutableStateOf(initialName) }
    var phone by remember { mutableStateOf(initialPhone) }
    var notes by remember { mutableStateOf(initialNotes) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title, style = MaterialTheme.typography.titleLarge) },
        text = {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .imePadding(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("الاسم *") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .bringIntoViewOnFocus()
                        .testTag("person_name_input")
                )
                OutlinedTextField(
                    value = phone,
                    onValueChange = { phone = it },
                    label = { Text("رقم الهاتف (اختياري)") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .bringIntoViewOnFocus()
                )
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("ملاحظات (اختياري)") },
                    maxLines = 3,
                    modifier = Modifier
                        .fillMaxWidth()
                        .bringIntoViewOnFocus()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(name, phone.ifBlank { null }, notes) },
                enabled = name.trim().isNotEmpty(),
                modifier = Modifier.testTag("confirm_add_person_button")
            ) {
                Text("حفظ")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("إلغاء")
            }
        }
    )
}
