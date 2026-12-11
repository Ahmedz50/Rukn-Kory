package com.example.ui.screens.settings

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ui.components.AlRuknTopBar
import com.example.ui.components.ConfirmDangerDialog
import com.example.ui.components.bringIntoViewOnFocus
import com.example.ui.theme.semanticColors

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun RestoreScreen(
    viewModel: SettingsViewModel,
    onBack: () -> Unit
) {
    val state by viewModel.restoreState.collectAsStateWithLifecycle()
    val semantics = MaterialTheme.semanticColors
    var password by remember { mutableStateOf("") }
    var showConfirmRestore by remember { mutableStateOf(false) }

    DisposableEffect(Unit) {
        onDispose { viewModel.resetRestoreState() }
    }

    val openBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            password = ""
            viewModel.inspectBackupFile(uri, null)
        }
    }

    if (showConfirmRestore) {
        ConfirmDangerDialog(
            title = "تأكيد استعادة النسخة الاحتياطية",
            message = "ستقوم هذه العملية باستبدال جميع البيانات الحالية بمحتويات النسخة الاحتياطية المختارة. سيتم إنشاء نسخة أمان تلقائية من بياناتك الحالية قبل الاستبدال.",
            confirmText = "نعم، استعادة الآن",
            isDestructive = true,
            onConfirm = {
                showConfirmRestore = false
                viewModel.executeRestore(password.ifEmpty { null })
            },
            onDismiss = { showConfirmRestore = false }
        )
    }

    Scaffold(
        topBar = {
            AlRuknTopBar(
                title = "استعادة نسخة احتياطية",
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
                    .consumeWindowInsets(innerPadding)
                    .imePadding()
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                OutlinedButton(
                    onClick = {
                        openBackupLauncher.launch(arrayOf("application/zip", "application/octet-stream", "*/*"))
                    },
                    enabled = !state.isInspecting && !state.isRestoring,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("pick_backup_file_button")
                ) {
                    Icon(Icons.Default.FolderOpen, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("اختيار ملف النسخة الاحتياطية (.zip)", style = MaterialTheme.typography.titleMedium)
                }

                if (state.isInspecting) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(22.dp), strokeWidth = 2.dp)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("جاري فحص سلامة وتوافق النسخة الاحتياطية...")
                    }
                }

                if (!state.errorMessage.isNullOrBlank()) {
                    Surface(
                        color = semantics.dangerContainer,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = state.errorMessage!!,
                            color = semantics.danger,
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }

                if (state.needsPasswordPrompt) {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        shape = RoundedCornerShape(16.dp)
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text("هذه النسخة مشفرة بكلمة مرور", style = MaterialTheme.typography.titleMedium)
                            OutlinedTextField(
                                value = password,
                                onValueChange = { password = it },
                                label = { Text("أدخل كلمة المرور لفك التشفير") },
                                visualTransformation = PasswordVisualTransformation(),
                                singleLine = true,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .bringIntoViewOnFocus()
                            )
                            Button(
                                onClick = { viewModel.unlockEncryptedBackup(password) },
                                enabled = password.isNotEmpty(),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Icon(Icons.Default.LockOpen, contentDescription = null)
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("فك التشفير ومعاينة المحتويات")
                            }
                        }
                    }
                }

                val preview = state.preview
                if (preview != null && !preview.needsPassword) {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        shape = RoundedCornerShape(16.dp)
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text("ملخص محتويات النسخة", style = MaterialTheme.typography.titleMedium)
                            Text(
                                "إصدار التنسيق: ${preview.formatVersion} • التاريخ: ${preview.createdAtIso.take(19).replace('T', ' ')}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            HorizontalDivider(modifier = Modifier.padding(vertical = 6.dp))
                            PreviewRow("الحسابات", preview.accountsCount)
                            PreviewRow("العملات", preview.currenciesCount)
                            PreviewRow("العمليات المالية", preview.transactionsCount)
                            PreviewRow("الأشخاص", preview.personsCount)
                            PreviewRow("الديون", preview.debtsCount)
                            PreviewRow("دفعات السداد", preview.debtPaymentsCount)
                        }
                    }

                    Surface(
                        color = semantics.warningContainer,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Default.Warning, contentDescription = null, tint = semantics.warning)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                "تحذير: الاستعادة ستستبدل البيانات الحالية بالكامل بعد أخذ نسخة أمان تلقائية.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }

                    Button(
                        onClick = { showConfirmRestore = true },
                        enabled = !state.isRestoring,
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                            .testTag("confirm_restore_button")
                    ) {
                        if (state.isRestoring) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(20.dp),
                                color = MaterialTheme.colorScheme.onPrimary,
                                strokeWidth = 2.dp
                            )
                        } else {
                            Icon(Icons.Default.Restore, contentDescription = null)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("بدء الاستعادة الآمنة", style = MaterialTheme.typography.titleMedium)
                        }
                    }
                }

                state.restoreResult?.let { res ->
                    Card(
                        colors = CardDefaults.cardColors(containerColor = semantics.successContainer),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Default.CheckCircle, contentDescription = null, tint = semantics.success)
                            Spacer(modifier = Modifier.width(10.dp))
                            Column {
                                Text("تمت الاستعادة بنجاح!", style = MaterialTheme.typography.titleMedium, color = semantics.success)
                                Text(
                                    "تمت استعادة ${res.restoredAccounts} حساب، ${res.restoredTransactions} عملية، ${res.restoredDebts} دين، و${res.restoredPayments} سداد.",
                                    style = MaterialTheme.typography.bodySmall
                                )
                                Text(
                                    "نسخة الأمان التلقائية: ${res.safetyBackupFileName}",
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

@Composable
private fun PreviewRow(label: String, count: Int) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text("$count", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold))
    }
}
