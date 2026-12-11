package com.example.ui.screens.settings

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.domain.model.Currency
import com.example.domain.util.MoneyFormatter
import com.example.ui.components.AlRuknTopBar
import com.example.ui.components.bringIntoViewOnFocus
import kotlinx.coroutines.launch

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CurrenciesScreen(
    viewModel: SettingsViewModel,
    onBack: () -> Unit
) {
    val currencies by viewModel.currencies.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    var showAddDialog by remember { mutableStateOf(false) }
    var rateEditTarget by remember { mutableStateOf<Currency?>(null) }

    if (showAddDialog) {
        AddCurrencyDialog(
            onConfirm = { code, nameAr, symbol, rateText ->
                val rateScaled = if (rateText.isBlank()) null else MoneyFormatter.parseExchangeRateScaled(rateText)
                if (rateText.isNotBlank() && rateScaled == null) {
                    scope.launch { snackbarHostState.showSnackbar("صيغة سعر الصرف غير صحيحة") }
                    return@AddCurrencyDialog
                }
                viewModel.addCurrency(code, nameAr, symbol, rateScaled) { res ->
                    res.onSuccess {
                        showAddDialog = false
                        scope.launch { snackbarHostState.showSnackbar("تمت إضافة العملة بنجاح") }
                    }.onFailure { err ->
                        scope.launch { snackbarHostState.showSnackbar(err.message ?: "تعذر إضافة العملة") }
                    }
                }
            },
            onDismiss = { showAddDialog = false }
        )
    }

    rateEditTarget?.let { target ->
        EditExchangeRateDialog(
            currency = target,
            baseCode = currencies.firstOrNull { it.isBase }?.code ?: "SDG",
            onConfirm = { rateText ->
                val scaled = if (rateText.isBlank()) null else MoneyFormatter.parseExchangeRateScaled(rateText)
                if (rateText.isNotBlank() && scaled == null) {
                    scope.launch { snackbarHostState.showSnackbar("صيغة سعر الصرف غير صحيحة") }
                    return@EditExchangeRateDialog
                }
                viewModel.updateExchangeRate(target.code, scaled) { res ->
                    res.onSuccess {
                        rateEditTarget = null
                        scope.launch { snackbarHostState.showSnackbar("تم تحديث سعر الصرف") }
                    }.onFailure { err ->
                        scope.launch { snackbarHostState.showSnackbar(err.message ?: "تعذر التحديث") }
                    }
                }
            },
            onDismiss = { rateEditTarget = null }
        )
    }

    Scaffold(
        topBar = {
            AlRuknTopBar(
                title = "إدارة العملات",
                subtitle = "تعيين العملة الأساسية وأسعار الصرف المعتمدة",
                onBackClick = onBack
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
        floatingActionButton = {
            FloatingActionButton(
                onClick = { showAddDialog = true },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier.testTag("fab_add_currency")
            ) {
                Icon(Icons.Default.Add, contentDescription = "إضافة عملة")
            }
        }
    ) { innerPadding ->
        val baseCode = currencies.firstOrNull { it.isBase }?.code ?: "SDG"

        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .consumeWindowInsets(innerPadding)
                .imePadding()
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
                item {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Text(
                            text = "قاعدة تعدد العملات: يحتفظ كل حساب برصيده مستقلاً لكل عملة، ولا تُدمج العملات في إجمالي موحد إلا إذا قمت بتحديد أسعار صرف واضحة مقابل العملة الأساسية ($baseCode).",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.padding(14.dp)
                        )
                    }
                }

                items(currencies, key = { it.code }) { cur ->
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
                                        text = "${cur.nameAr} (${cur.code})",
                                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                                    )
                                    if (cur.isBase) {
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Surface(
                                            color = MaterialTheme.colorScheme.primaryContainer,
                                            shape = RoundedCornerShape(6.dp)
                                        ) {
                                            Text(
                                                text = "الأساسية",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                            )
                                        }
                                    }
                                }
                                Spacer(modifier = Modifier.height(4.dp))
                                val rateText = when {
                                    cur.isBase -> "العملة الأساسية المرجعية (1.0)"
                                    cur.exchangeRateToBaseScaled != null ->
                                        "1 ${cur.code} = ${MoneyFormatter.formatExchangeRate(cur.exchangeRateToBaseScaled)} $baseCode"
                                    else -> "سعر الصرف غير محدد (تُعرض مستقلة)"
                                }
                                Text(
                                    text = rateText,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }

                            if (!cur.isBase) {
                                IconButton(onClick = { rateEditTarget = cur }) {
                                    Icon(Icons.Default.Edit, contentDescription = "تعديل سعر الصرف")
                                }
                                OutlinedButton(
                                    onClick = {
                                        viewModel.setBaseCurrency(cur.code) { res ->
                                            res.onSuccess {
                                                scope.launch { snackbarHostState.showSnackbar("تم تعيين ${cur.nameAr} كعملة أساسية") }
                                            }
                                        }
                                    }
                                ) {
                                    Text("تعيين كأساسية", style = MaterialTheme.typography.labelSmall)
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
private fun AddCurrencyDialog(
    onConfirm: (code: String, nameAr: String, symbol: String, rateText: String) -> Unit,
    onDismiss: () -> Unit
) {
    var code by remember { mutableStateOf("") }
    var nameAr by remember { mutableStateOf("") }
    var symbol by remember { mutableStateOf("") }
    var rate by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("إضافة عملة جديدة", style = MaterialTheme.typography.titleLarge) },
        text = {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .imePadding(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = code,
                    onValueChange = { code = it.uppercase().take(6) },
                    label = { Text("رمز العملة بالإنجليزية (مثال: SAR)") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .bringIntoViewOnFocus()
                )
                OutlinedTextField(
                    value = nameAr,
                    onValueChange = { nameAr = it },
                    label = { Text("اسم العملة بالعربية (مثال: ريال سعودي)") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .bringIntoViewOnFocus()
                )
                OutlinedTextField(
                    value = symbol,
                    onValueChange = { symbol = it },
                    label = { Text("الرمز المختصر (مثال: ر.س)") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .bringIntoViewOnFocus()
                )
                OutlinedTextField(
                    value = rate,
                    onValueChange = { rate = it },
                    label = { Text("سعر الصرف مقابل الأساسية (اختياري)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .bringIntoViewOnFocus()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(code, nameAr, symbol, rate) },
                enabled = code.isNotBlank() && nameAr.isNotBlank()
            ) {
                Text("حفظ")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("إلغاء") }
        }
    )
}

@Composable
private fun EditExchangeRateDialog(
    currency: Currency,
    baseCode: String,
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var rateText by remember {
        mutableStateOf(
            currency.exchangeRateToBaseScaled?.let { MoneyFormatter.formatExchangeRate(it).replace(",", "") } ?: ""
        )
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("سعر صرف ${currency.nameAr}", style = MaterialTheme.typography.titleLarge) },
        text = {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .imePadding(),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    "أدخل قيمة 1 ${currency.code} مقابل $baseCode (أو اتركه فارغاً لإلغاء التحويل التلقائي):",
                    style = MaterialTheme.typography.bodySmall
                )
                OutlinedTextField(
                    value = rateText,
                    onValueChange = { rateText = it },
                    label = { Text("سعر الصرف") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .bringIntoViewOnFocus()
                )
            }
        },
        confirmButton = {
            Button(onClick = { onConfirm(rateText) }) { Text("حفظ") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("إلغاء") }
        }
    )
}
