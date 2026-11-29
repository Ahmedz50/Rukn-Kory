package com.example.ui.screens.debts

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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ui.components.AlRuknTopBar
import com.example.ui.components.CurrencyBalancesFlow
import com.example.ui.components.DebtRowCard
import com.example.ui.components.EmptyStateCard
import com.example.ui.theme.semanticColors
import kotlinx.coroutines.launch

@Composable
fun PersonDetailScreen(
    personId: Long,
    viewModel: DebtsViewModel,
    onBack: () -> Unit,
    onAddDebtForPerson: (Long) -> Unit,
    onOpenDebtDetail: (Long) -> Unit
) {
    val detailFlow = remember(personId) { viewModel.observePersonDetail(personId) }
    val state by detailFlow.collectAsStateWithLifecycle()
    var showEditDialog by remember { mutableStateOf(false) }
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val semantics = MaterialTheme.semanticColors

    val person = state.person
    if (showEditDialog && person != null) {
        AddPersonDialog(
            title = "تعديل بيانات الشخص",
            initialName = person.name,
            initialPhone = person.phone ?: "",
            initialNotes = person.notes,
            onConfirm = { name, phone, notes ->
                viewModel.updatePerson(person.id, name, phone, notes) { res ->
                    res.onSuccess {
                        showEditDialog = false
                        scope.launch { snackbarHostState.showSnackbar("تم تحديث البيانات") }
                    }.onFailure { err ->
                        scope.launch { snackbarHostState.showSnackbar(err.message ?: "تعذر التحديث") }
                    }
                }
            },
            onDismiss = { showEditDialog = false }
        )
    }

    Scaffold(
        topBar = {
            AlRuknTopBar(
                title = person?.name ?: "ملف الشخص",
                subtitle = person?.phone,
                onBackClick = onBack,
                actions = {
                    if (person != null) {
                        IconButton(onClick = { showEditDialog = true }) {
                            Icon(Icons.Default.Edit, contentDescription = "تعديل بيانات الشخص")
                        }
                    }
                }
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
        floatingActionButton = {
            if (person != null) {
                FloatingActionButton(
                    onClick = { onAddDebtForPerson(person.id) },
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                ) {
                    Icon(Icons.Default.Add, contentDescription = "إضافة دين لهذا الشخص")
                }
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
            if (person == null) {
                Box(modifier = Modifier.padding(16.dp)) {
                    EmptyStateCard(title = "الشخص غير موجود", message = "تعذر العثور على السجل.")
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .widthIn(max = 680.dp)
                        .fillMaxSize(),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 88.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    if (person.notes.isNotBlank()) {
                        item {
                            Card(
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                shape = RoundedCornerShape(14.dp)
                            ) {
                                Column(modifier = Modifier.padding(14.dp)) {
                                    Text("ملاحظات", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(person.notes, style = MaterialTheme.typography.bodyMedium)
                                }
                            }
                        }
                    }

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
                                Column(modifier = Modifier.padding(14.dp)) {
                                    Text("مستحق للمحل (عليه)", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    Spacer(modifier = Modifier.height(6.dp))
                                    CurrencyBalancesFlow(
                                        balances = state.receivableRemainingByCurrency,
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
                                Column(modifier = Modifier.padding(14.dp)) {
                                    Text("مستحق له عند المحل", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    Spacer(modifier = Modifier.height(6.dp))
                                    CurrencyBalancesFlow(
                                        balances = state.payableRemainingByCurrency,
                                        emptyText = "0 ج.س",
                                        textColor = semantics.danger,
                                        pillContainerColor = semantics.dangerContainer
                                    )
                                }
                            }
                        }
                    }

                    if (state.debts.isEmpty()) {
                        item {
                            EmptyStateCard(
                                title = "لا توجد ديون مسجلة لهذا الشخص",
                                message = "اضغط على (+) لإضافة دين جديد.",
                                actionLabel = "إضافة دين",
                                onActionClick = { onAddDebtForPerson(person.id) }
                            )
                        }
                    } else {
                        items(state.debts, key = { it.id }) { debt ->
                            DebtRowCard(
                                debt = debt,
                                onClick = { onOpenDebtDetail(debt.id) }
                            )
                        }
                    }
                }
            }
        }
    }
}
