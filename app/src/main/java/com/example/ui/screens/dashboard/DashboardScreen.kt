package com.example.ui.screens.dashboard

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
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.automirrored.filled.TrendingDown
import androidx.compose.material.icons.automirrored.filled.TrendingUp
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.AddCircle
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.CheckCircleOutline
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.domain.model.Account
import com.example.domain.model.CurrencyAmount
import com.example.domain.model.DashboardSummary
import com.example.domain.util.MoneyFormatter
import com.example.ui.components.CurrencyBalancesFlow
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.SectionHeader
import com.example.ui.components.TransactionRowCard
import com.example.ui.components.accountTypeIcon
import com.example.ui.theme.semanticColors

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DashboardScreen(
    viewModel: DashboardViewModel,
    onQuickDeposit: () -> Unit,
    onQuickWithdrawal: () -> Unit,
    onQuickAddDebt: () -> Unit,
    onQuickPayDebt: () -> Unit,
    onOpenAccounts: () -> Unit,
    onOpenAccountDetail: (Long) -> Unit,
    onOpenTransactions: () -> Unit,
    onOpenTransactionDetail: (Long) -> Unit,
    onOpenDebts: () -> Unit
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = "الركن الكوري للإسبيرات",
                            style = MaterialTheme.typography.titleLarge
                        )
                        Text(
                            text = "لوحة التحكم المالية",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                actions = {
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .padding(end = 12.dp)
                            .clickable(onClick = onOpenAccounts)
                            .testTag("dashboard_accounts_chip")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Default.AccountBalanceWallet,
                                contentDescription = "الحسابات",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "الحسابات",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface
                )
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
            when (val state = uiState) {
                DashboardUiState.Loading -> {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator()
                    }
                }
                is DashboardUiState.Error -> {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(16.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        EmptyStateCard(
                            title = "حدث خطأ",
                            message = state.message
                        )
                    }
                }
                is DashboardUiState.Success -> {
                    DashboardContent(
                        summary = state.summary,
                        onQuickDeposit = onQuickDeposit,
                        onQuickWithdrawal = onQuickWithdrawal,
                        onQuickAddDebt = onQuickAddDebt,
                        onQuickPayDebt = onQuickPayDebt,
                        onOpenAccounts = onOpenAccounts,
                        onOpenAccountDetail = onOpenAccountDetail,
                        onOpenTransactions = onOpenTransactions,
                        onOpenTransactionDetail = onOpenTransactionDetail,
                        onOpenDebts = onOpenDebts
                    )
                }
            }
        }
    }
}

@Composable
private fun DashboardContent(
    summary: DashboardSummary,
    onQuickDeposit: () -> Unit,
    onQuickWithdrawal: () -> Unit,
    onQuickAddDebt: () -> Unit,
    onQuickPayDebt: () -> Unit,
    onOpenAccounts: () -> Unit,
    onOpenAccountDetail: (Long) -> Unit,
    onOpenTransactions: () -> Unit,
    onOpenTransactionDetail: (Long) -> Unit,
    onOpenDebts: () -> Unit
) {
    val semantics = MaterialTheme.semanticColors

    LazyColumn(
        modifier = Modifier
            .widthIn(max = 680.dp)
            .fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // 1. Hero Total Balances Card
        item {
            HeroTotalBalanceCard(summary = summary)
        }

        // 2. Quick Actions
        item {
            SectionHeader(title = "إجراءات سريعة")
            Spacer(modifier = Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                QuickActionButton(
                    label = "تسجيل إيداع",
                    icon = Icons.Default.ArrowDownward,
                    tint = semantics.success,
                    container = semantics.successContainer,
                    onClick = onQuickDeposit,
                    tag = "quick_deposit_button",
                    modifier = Modifier.weight(1f)
                )
                QuickActionButton(
                    label = "تسجيل سحب",
                    icon = Icons.Default.ArrowUpward,
                    tint = semantics.danger,
                    container = semantics.dangerContainer,
                    onClick = onQuickWithdrawal,
                    tag = "quick_withdrawal_button",
                    modifier = Modifier.weight(1f)
                )
                QuickActionButton(
                    label = "إضافة دين",
                    icon = Icons.Default.AddCircle,
                    tint = MaterialTheme.colorScheme.primary,
                    container = MaterialTheme.colorScheme.primaryContainer,
                    onClick = onQuickAddDebt,
                    tag = "quick_add_debt_button",
                    modifier = Modifier.weight(1f)
                )
                QuickActionButton(
                    label = "تسجيل سداد",
                    icon = Icons.Default.CheckCircleOutline,
                    tint = semantics.warning,
                    container = semantics.warningContainer,
                    onClick = onQuickPayDebt,
                    tag = "quick_pay_debt_button",
                    modifier = Modifier.weight(1f)
                )
            }
        }

        // 3. Debts Summary Row
        item {
            SectionHeader(
                title = "ملخص الديون المفتوحة",
                actionText = "عرض الكل",
                onActionClick = onOpenDebts
            )
            Spacer(modifier = Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                DebtSummaryCard(
                    title = "مستحق للمحل (عليه)",
                    balances = summary.receivablesByCurrency,
                    accentColor = semantics.success,
                    containerColor = semantics.successContainer,
                    icon = Icons.AutoMirrored.Filled.TrendingUp,
                    onClick = onOpenDebts,
                    modifier = Modifier.weight(1f)
                )
                DebtSummaryCard(
                    title = "مستحق على المحل (له)",
                    balances = summary.payablesByCurrency,
                    accentColor = semantics.danger,
                    containerColor = semantics.dangerContainer,
                    icon = Icons.AutoMirrored.Filled.TrendingDown,
                    onClick = onOpenDebts,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        // 4. Today's Summary
        item {
            SectionHeader(title = "ملخص حركة اليوم")
            Spacer(modifier = Modifier.height(8.dp))
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                shape = RoundedCornerShape(16.dp)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "عدد العمليات المسجلة اليوم",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Surface(
                            color = MaterialTheme.colorScheme.primaryContainer,
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Text(
                                text = "${summary.todayTotalTransactions} عملية",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                    }

                    if (summary.todaySummaryByCurrency.isEmpty()) {
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = "لم تُسجل عمليات مالية اليوم حتى الآن",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        Spacer(modifier = Modifier.height(12.dp))
                        summary.todaySummaryByCurrency.forEachIndexed { index, item ->
                            if (index > 0) {
                                HorizontalDivider(
                                    modifier = Modifier.padding(vertical = 10.dp),
                                    color = MaterialTheme.colorScheme.outlineVariant
                                )
                            }
                            val symbol = MoneyFormatter.currencyDisplayLabel(item.currencyCode)
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "الإيداعات ($symbol)",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Text(
                                        text = MoneyFormatter.formatMinor(item.totalDepositsMinor, symbol),
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                        color = semantics.success
                                    )
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "السحوبات ($symbol)",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Text(
                                        text = MoneyFormatter.formatMinor(item.totalWithdrawalsMinor, symbol),
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                        color = semantics.danger
                                    )
                                }
                                Column(
                                    modifier = Modifier.weight(1f),
                                    horizontalAlignment = Alignment.End
                                ) {
                                    Text(
                                        text = "الصافي",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Text(
                                        text = MoneyFormatter.formatMinor(item.netMinor, symbol, showPositiveSign = true),
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                        color = if (item.netMinor >= 0) semantics.success else semantics.danger
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // 5. Accounts Snapshot
        item {
            SectionHeader(
                title = "أرصدة الحسابات",
                actionText = "إدارة الحسابات",
                onActionClick = onOpenAccounts
            )
            Spacer(modifier = Modifier.height(8.dp))
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                summary.accounts.filter { it.isActive }.forEach { account ->
                    AccountSummaryRow(
                        account = account,
                        onClick = { onOpenAccountDetail(account.id) }
                    )
                }
            }
        }

        // 6. Recent Transactions
        item {
            SectionHeader(
                title = "العمليات الأخيرة",
                actionText = "عرض الكل",
                onActionClick = onOpenTransactions
            )
        }

        if (summary.recentTransactions.isEmpty()) {
            item {
                EmptyStateCard(
                    title = "لا توجد عمليات مسجلة بعد",
                    message = "ابدأ بتسجيل أول عملية إيداع أو سحب لتظهر هنا فوراً.",
                    icon = Icons.AutoMirrored.Filled.ReceiptLong,
                    actionLabel = "تسجيل عملية جديدة",
                    onActionClick = onQuickDeposit
                )
            }
        } else {
            items(summary.recentTransactions, key = { it.id }) { tx ->
                TransactionRowCard(
                    transaction = tx,
                    onClick = { onOpenTransactionDetail(tx.id) }
                )
            }
        }
    }
}

@Composable
private fun MiniBalanceColumn(
    label: String,
    balances: List<CurrencyAmount>,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = Color.White.copy(alpha = 0.78f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(modifier = Modifier.height(3.dp))
        val text = if (balances.isEmpty()) {
            "0 ج.س"
        } else {
            balances.joinToString("\n") {
                MoneyFormatter.formatMinor(
                    it.amountMinor,
                    MoneyFormatter.currencyDisplayLabel(it.currencyCode)
                )
            }
        }
        Text(
            text = text,
            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
            color = Color.White,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun QuickActionButton(
    label: String,
    icon: ImageVector,
    tint: Color,
    container: Color,
    onClick: () -> Unit,
    tag: String,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .clickable(onClick = onClick)
            .testTag(tag),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        shape = RoundedCornerShape(14.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 12.dp, horizontal = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(container),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = label,
                    tint = tint,
                    modifier = Modifier.size(20.dp)
                )
            }
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun DebtSummaryCard(
    title: String,
    balances: List<CurrencyAmount>,
    accentColor: Color,
    containerColor: Color,
    icon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier.clickable(onClick = onClick),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        shape = RoundedCornerShape(14.dp)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clip(CircleShape)
                        .background(containerColor),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = title,
                        tint = accentColor,
                        modifier = Modifier.size(16.dp)
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(modifier = Modifier.height(10.dp))
            CurrencyBalancesFlow(
                balances = balances,
                emptyText = "0 ج.س",
                textColor = accentColor,
                pillContainerColor = containerColor
            )
        }
    }
}

@Composable
private fun AccountSummaryRow(
    account: Account,
    onClick: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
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
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = accountTypeIcon(account.accountType),
                    contentDescription = account.name,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp)
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = account.name,
                    style = MaterialTheme.typography.titleSmall
                )
                Text(
                    text = "${account.transactionCount} عملية",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            CurrencyBalancesFlow(
                balances = account.balances,
                emptyText = "0 ج.س"
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun HeroTotalBalanceCard(
    summary: DashboardSummary
) {
    val gradient = Brush.linearGradient(
        colors = listOf(
            Color(0xFF0B3595),
            Color(0xFF155DFC),
            Color(0xFF2874FF)
        )
    )

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("dashboard_hero_card"),
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = Color.Transparent),
        elevation = CardDefaults.cardElevation(defaultElevation = 4.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(gradient)
                .padding(20.dp)
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "إجمالي الأرصدة الحالية",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = Color.White.copy(alpha = 0.92f)
                    )
                    Surface(
                        color = Color.White.copy(alpha = 0.18f),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Default.AccountBalanceWallet,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(15.dp)
                            )
                            Spacer(modifier = Modifier.width(5.dp))
                            Text(
                                text = "${summary.accounts.count { it.isActive }} حسابات",
                                style = MaterialTheme.typography.labelMedium,
                                color = Color.White
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                val balances = summary.totalBalancesByCurrency
                if (balances.size <= 1) {
                    val singleText = balances.firstOrNull()?.let {
                        MoneyFormatter.formatMinor(
                            it.amountMinor,
                            MoneyFormatter.currencyDisplayLabel(it.currencyCode)
                        )
                    } ?: "0 ج.س"
                    val adaptiveSize = when {
                        singleText.length > 22 -> 22.sp
                        singleText.length > 17 -> 26.sp
                        singleText.length > 13 -> 32.sp
                        else -> 38.sp
                    }
                    Text(
                        text = singleText,
                        style = MaterialTheme.typography.displayLarge.copy(
                            fontSize = adaptiveSize,
                            lineHeight = adaptiveSize * 1.2f,
                            fontWeight = FontWeight.Bold
                        ),
                        color = Color.White,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("dashboard_hero_total_balance")
                    )
                } else {
                    val primaryDisplay = if (summary.estimatedBaseTotalMinor != null) {
                        MoneyFormatter.formatMinor(
                            summary.estimatedBaseTotalMinor,
                            MoneyFormatter.currencyDisplayLabel(summary.baseCurrencyCode)
                        )
                    } else {
                        val baseItem = balances.firstOrNull { it.currencyCode == summary.baseCurrencyCode }
                            ?: balances.first()
                        MoneyFormatter.formatMinor(
                            baseItem.amountMinor,
                            MoneyFormatter.currencyDisplayLabel(baseItem.currencyCode)
                        )
                    }
                    val adaptiveSize = when {
                        primaryDisplay.length > 22 -> 22.sp
                        primaryDisplay.length > 17 -> 26.sp
                        primaryDisplay.length > 13 -> 30.sp
                        else -> 34.sp
                    }
                    Text(
                        text = primaryDisplay,
                        style = MaterialTheme.typography.displayLarge.copy(
                            fontSize = adaptiveSize,
                            lineHeight = adaptiveSize * 1.2f,
                            fontWeight = FontWeight.Bold
                        ),
                        color = Color.White,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("dashboard_hero_total_balance")
                    )

                    Spacer(modifier = Modifier.height(10.dp))

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        balances.forEach { item ->
                            val itemText = MoneyFormatter.formatMinor(
                                item.amountMinor,
                                MoneyFormatter.currencyDisplayLabel(item.currencyCode)
                            )
                            Surface(
                                color = Color.White.copy(alpha = 0.20f),
                                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.25f)),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Text(
                                    text = itemText,
                                    style = MaterialTheme.typography.titleLarge.copy(
                                        fontSize = if (itemText.length > 16) 15.sp else 18.sp,
                                        fontWeight = FontWeight.Bold,
                                        fontFeatureSettings = "tnum"
                                    ),
                                    color = Color.White,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = if (summary.estimatedBaseTotalMinor != null) {
                            "المعادل الإجمالي التقديري بالعملة الأساسية (${summary.baseCurrencyCode})"
                        } else {
                            "تُعرض كل عملة بشكل مستقل لعدم تحديد أسعار صرف موحدة"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White.copy(alpha = 0.85f)
                    )
                }

                Spacer(modifier = Modifier.height(16.dp))
                HorizontalDivider(color = Color.White.copy(alpha = 0.22f))
                Spacer(modifier = Modifier.height(12.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    MiniBalanceColumn(
                        label = "كاش (النقدي)",
                        balances = summary.cashBalances,
                        modifier = Modifier.weight(1f)
                    )
                    MiniBalanceColumn(
                        label = "بنكك",
                        balances = summary.bankakBalances,
                        modifier = Modifier.weight(1f)
                    )
                    MiniBalanceColumn(
                        label = "أوكاش / فوري",
                        balances = summary.otherAccountsBalances,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}

