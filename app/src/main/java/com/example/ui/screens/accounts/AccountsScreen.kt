package com.example.ui.screens.accounts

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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.repository.AccountDeleteBlockedReason
import com.example.data.repository.AccountDeletionBlockedException
import com.example.domain.model.Account
import com.example.domain.model.AccountType
import com.example.domain.util.MoneyFormatter
import com.example.ui.components.AlRuknTopBar
import com.example.ui.components.ConfirmDangerDialog
import com.example.ui.components.CurrencyBalancesFlow
import com.example.ui.components.accountTypeIcon
import com.example.ui.components.bringIntoViewOnFocus
import com.example.ui.theme.semanticColors
import kotlinx.coroutines.launch

@Composable
fun AccountsScreen(
    viewModel: AccountsViewModel,
    onBack: () -> Unit,
    onOpenAccountDetail: (Long) -> Unit
) {
    val accounts by viewModel.accounts.collectAsStateWithLifecycle()
    var showAddDialog by remember { mutableStateOf(false) }
    var renameTarget by remember { mutableStateOf<Account?>(null) }
    var confirmDeleteTarget by remember { mutableStateOf<Account?>(null) }
    var blockedDeleteInfo by remember { mutableStateOf<AccountDeletionBlockedException?>(null) }
    var blockedTargetAccount by remember { mutableStateOf<Account?>(null) }
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val semantics = MaterialTheme.semanticColors

    if (showAddDialog) {
        AccountEditDialog(
            title = "إضافة حساب جديد",
            initialName = "",
            showTypePicker = true,
            onConfirm = { name, type ->
                viewModel.addAccount(name, type) { res ->
                    res.onSuccess {
                        showAddDialog = false
                        scope.launch { snackbarHostState.showSnackbar("تمت إضافة الحساب بنجاح") }
                    }.onFailure { err ->
                        scope.launch { snackbarHostState.showSnackbar(err.message ?: "تعذر إضافة الحساب") }
                    }
                }
            },
            onDismiss = { showAddDialog = false }
        )
    }

    renameTarget?.let { target ->
        AccountEditDialog(
            title = "تعديل اسم الحساب",
            initialName = target.name,
            showTypePicker = false,
            onConfirm = { newName, _ ->
                viewModel.renameAccount(target.id, newName) { res ->
                    res.onSuccess {
                        renameTarget = null
                        scope.launch { snackbarHostState.showSnackbar("تم تحديث اسم الحساب") }
                    }.onFailure { err ->
                        scope.launch { snackbarHostState.showSnackbar(err.message ?: "تعذر تعديل الاسم") }
                    }
                }
            },
            onDismiss = { renameTarget = null }
        )
    }

    confirmDeleteTarget?.let { target ->
        ConfirmDangerDialog(
            title = "تأكيد حذف الحساب",
            message = "هل أنت متأكد من حذف الحساب \"${target.name}\"؟\nلا يحتوي هذا الحساب على أي رصيد أو عمليات مسجلة، وسيتم إزالته نهائياً.",
            confirmText = "حذف الحساب",
            isDestructive = true,
            onConfirm = {
                val targetId = target.id
                confirmDeleteTarget = null
                viewModel.deleteAccount(targetId) { res ->
                    res.onSuccess {
                        scope.launch { snackbarHostState.showSnackbar("تم حذف الحساب بنجاح") }
                    }.onFailure { err ->
                        if (err is AccountDeletionBlockedException) {
                            blockedTargetAccount = target
                            blockedDeleteInfo = err
                        } else {
                            scope.launch { snackbarHostState.showSnackbar(err.message ?: "تعذر حذف الحساب") }
                        }
                    }
                }
            },
            onDismiss = { confirmDeleteTarget = null }
        )
    }

    blockedDeleteInfo?.let { info ->
        val acc = blockedTargetAccount
        val titleText = when (info.reason) {
            AccountDeleteBlockedReason.DEFAULT_ACCOUNT -> "حساب أساسي محمي"
            AccountDeleteBlockedReason.NON_ZERO_BALANCE -> "لا يمكن حذف حساب به رصيد"
            AccountDeleteBlockedReason.HAS_TRANSACTIONS -> "الحساب مرتبط بعمليات مالية"
            AccountDeleteBlockedReason.NOT_FOUND -> "الحساب غير موجود"
        }
        AlertDialog(
            onDismissRequest = {
                blockedDeleteInfo = null
                blockedTargetAccount = null
            },
            icon = {
                Icon(
                    imageVector = Icons.Default.Warning,
                    contentDescription = null,
                    tint = semantics.warning
                )
            },
            title = { Text(titleText, style = MaterialTheme.typography.titleLarge) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(info.message, style = MaterialTheme.typography.bodyMedium)
                    if (info.nonZeroBalances.isNotEmpty()) {
                        Surface(
                            color = semantics.dangerContainer,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(10.dp)) {
                                Text(
                                    text = "الأرصدة الحالية في ${info.accountName}:",
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                    color = semantics.danger
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                info.nonZeroBalances.forEach { bal ->
                                    Text(
                                        text = "• ${MoneyFormatter.formatMinor(bal.amountMinor, MoneyFormatter.currencyDisplayLabel(bal.currencyCode))}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = semantics.danger
                                    )
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                if (acc != null && acc.isActive &&
                    (info.reason == AccountDeleteBlockedReason.DEFAULT_ACCOUNT || info.reason == AccountDeleteBlockedReason.HAS_TRANSACTIONS)
                ) {
                    Button(
                        onClick = {
                            val accId = acc.id
                            blockedDeleteInfo = null
                            blockedTargetAccount = null
                            viewModel.setAccountActive(accId, false) { res ->
                                res.onSuccess {
                                    scope.launch { snackbarHostState.showSnackbar("تم إخفاء وتعطيل الحساب مع حفظ كافة السجلات") }
                                }.onFailure { err ->
                                    scope.launch { snackbarHostState.showSnackbar(err.message ?: "تعذر تعطيل الحساب") }
                                }
                            }
                        }
                    ) {
                        Icon(Icons.Default.VisibilityOff, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("إخفاء / تعطيل الحساب")
                    }
                } else {
                    Button(
                        onClick = {
                            blockedDeleteInfo = null
                            blockedTargetAccount = null
                        }
                    ) {
                        Text("فهمت")
                    }
                }
            },
            dismissButton = {
                if (acc != null && acc.isActive &&
                    (info.reason == AccountDeleteBlockedReason.DEFAULT_ACCOUNT || info.reason == AccountDeleteBlockedReason.HAS_TRANSACTIONS)
                ) {
                    TextButton(
                        onClick = {
                            blockedDeleteInfo = null
                            blockedTargetAccount = null
                        }
                    ) {
                        Text("إغلاق")
                    }
                }
            }
        )
    }

    Scaffold(
        topBar = {
            AlRuknTopBar(
                title = "إدارة الحسابات",
                subtitle = "${accounts.size} حساب",
                onBackClick = onBack
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
        floatingActionButton = {
            FloatingActionButton(
                onClick = { showAddDialog = true },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier.testTag("fab_add_account")
            ) {
                Icon(Icons.Default.Add, contentDescription = "إضافة حساب جديد")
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
            LazyColumn(
                modifier = Modifier
                    .widthIn(max = 680.dp)
                    .fillMaxSize(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 88.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(accounts, key = { it.id }) { account ->
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onOpenAccountDetail(account.id) }
                            .testTag("account_card_${account.id}"),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        shape = RoundedCornerShape(16.dp)
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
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
                                        imageVector = accountTypeIcon(account.accountType),
                                        contentDescription = account.name,
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                }
                                Spacer(modifier = Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Text(
                                            text = account.name,
                                            style = MaterialTheme.typography.titleMedium
                                        )
                                        if (account.isDefault) {
                                            Surface(
                                                color = MaterialTheme.colorScheme.primaryContainer,
                                                shape = RoundedCornerShape(6.dp)
                                            ) {
                                                Text(
                                                    text = "أساسي",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.primary,
                                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                                )
                                            }
                                        }
                                    }
                                    Text(
                                        text = "${account.accountType.labelAr} • ${account.transactionCount} عملية",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                IconButton(onClick = { renameTarget = account }) {
                                    Icon(Icons.Default.Edit, contentDescription = "تعديل اسم الحساب")
                                }
                                IconButton(
                                    onClick = {
                                        when {
                                            account.isDefault -> {
                                                blockedTargetAccount = account
                                                blockedDeleteInfo = AccountDeletionBlockedException(
                                                    reason = AccountDeleteBlockedReason.DEFAULT_ACCOUNT,
                                                    accountName = account.name,
                                                    txCount = account.transactionCount,
                                                    nonZeroBalances = account.balances.filter { it.amountMinor != 0L },
                                                    message = "الحساب (${account.name}) حساب أساسي في النظام ولا يمكن حذفه؛ يمكنك فقط إخفاؤه أو تعطيله مع بقاء كافة السجلات محفوظة."
                                                )
                                            }
                                            account.hasNonZeroBalance -> {
                                                val nonZero = account.balances.filter { it.amountMinor != 0L }
                                                blockedTargetAccount = account
                                                blockedDeleteInfo = AccountDeletionBlockedException(
                                                    reason = AccountDeleteBlockedReason.NON_ZERO_BALANCE,
                                                    accountName = account.name,
                                                    txCount = account.transactionCount,
                                                    nonZeroBalances = nonZero,
                                                    message = "لا يمكن حذف الحساب (${account.name}) لوجود رصيد حالي فيه. قد يؤدي حذفه إلى خلل في توازن الحسابات والتقارير."
                                                )
                                            }
                                            account.transactionCount > 0 -> {
                                                blockedTargetAccount = account
                                                blockedDeleteInfo = AccountDeletionBlockedException(
                                                    reason = AccountDeleteBlockedReason.HAS_TRANSACTIONS,
                                                    accountName = account.name,
                                                    txCount = account.transactionCount,
                                                    nonZeroBalances = emptyList(),
                                                    message = "لا يمكن حذف الحساب (${account.name}) لأنه مرتبط بـ ${account.transactionCount} عملية مالية. يمكنك تعطيله أو إخفاؤه بدلاً من الحذف للحفاظ على التقارير."
                                                )
                                            }
                                            else -> {
                                                confirmDeleteTarget = account
                                            }
                                        }
                                    },
                                    modifier = Modifier.testTag("delete_account_${account.id}")
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.DeleteOutline,
                                        contentDescription = "حذف الحساب",
                                        tint = if (account.isDefault) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.error
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.height(12.dp))
                            CurrencyBalancesFlow(
                                balances = account.balances,
                                emptyText = "لا توجد أرصدة بعد"
                            )

                            Spacer(modifier = Modifier.height(12.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Surface(
                                    color = if (account.isActive) semantics.successContainer else MaterialTheme.colorScheme.surfaceVariant,
                                    shape = RoundedCornerShape(8.dp)
                                ) {
                                    Text(
                                        text = if (account.isActive) "ظاهر / نشط" else "مخفي / معطل",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = if (account.isActive) semantics.success else MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                    )
                                }
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        text = if (account.isActive) "مفعّل" else "مخفي",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Switch(
                                        checked = account.isActive,
                                        onCheckedChange = { checked ->
                                            viewModel.setAccountActive(account.id, checked) { res ->
                                                res.onFailure { err ->
                                                    scope.launch {
                                                        snackbarHostState.showSnackbar(err.message ?: "تعذر تحديث الحالة")
                                                    }
                                                }
                                            }
                                        }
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

@Composable
private fun AccountEditDialog(
    title: String,
    initialName: String,
    showTypePicker: Boolean,
    onConfirm: (String, AccountType) -> Unit,
    onDismiss: () -> Unit
) {
    var name by remember { mutableStateOf(initialName) }
    var selectedType by remember { mutableStateOf(AccountType.OTHER) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title, style = MaterialTheme.typography.titleLarge) },
        text = {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .imePadding(),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("اسم الحساب") },
                    placeholder = { Text("مثال: خزينة الورشة / بنك الخرطوم") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .bringIntoViewOnFocus()
                        .testTag("account_name_input")
                )
                if (showTypePicker) {
                    Text("نوع الحساب", style = MaterialTheme.typography.labelLarge)
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        AccountType.entries.forEach { t ->
                            FilterChip(
                                selected = selectedType == t,
                                onClick = { selectedType = t },
                                label = { Text(t.labelAr) }
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(name, selectedType) },
                enabled = name.trim().isNotEmpty()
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
