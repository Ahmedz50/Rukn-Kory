package com.example.ui.screens.reports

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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.TrendingDown
import androidx.compose.material.icons.automirrored.filled.TrendingUp
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Assessment
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.CurrencyExchange
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Today
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.domain.model.ReportType
import com.example.ui.components.AlRuknTopBar
import com.example.ui.theme.semanticColors

@Composable
fun ReportsScreen(
    onOpenReport: (ReportType) -> Unit
) {
    val semantics = MaterialTheme.semanticColors

    Scaffold(
        topBar = {
            AlRuknTopBar(
                title = "التقارير المالية",
                subtitle = "10 تقارير شاملة قابلة للتصدير محلياً (PDF / CSV)"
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
            LazyColumn(
                modifier = Modifier
                    .widthIn(max = 680.dp)
                    .fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(ReportType.entries, key = { it.name }) { reportType ->
                    val (icon, tint, bg) = reportVisuals(reportType, semantics)
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onOpenReport(reportType) }
                            .testTag("report_card_${reportType.name}"),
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
                                    .size(44.dp)
                                    .clip(CircleShape)
                                    .background(bg),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = icon,
                                    contentDescription = reportType.titleAr,
                                    tint = tint,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = reportType.titleAr,
                                    style = MaterialTheme.typography.titleMedium
                                )
                                Text(
                                    text = reportType.subtitleAr,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun reportVisuals(
    type: ReportType,
    semantics: com.example.ui.theme.SemanticColors
): Triple<ImageVector, Color, Color> = when (type) {
    ReportType.DAILY -> Triple(Icons.Default.Today, MaterialTheme.colorScheme.primary, MaterialTheme.colorScheme.primaryContainer)
    ReportType.WEEKLY -> Triple(Icons.Default.DateRange, MaterialTheme.colorScheme.primary, MaterialTheme.colorScheme.primaryContainer)
    ReportType.MONTHLY -> Triple(Icons.Default.CalendarMonth, MaterialTheme.colorScheme.primary, MaterialTheme.colorScheme.primaryContainer)
    ReportType.CUSTOM_RANGE -> Triple(Icons.Default.Assessment, semantics.warning, semantics.warningContainer)
    ReportType.DEPOSITS -> Triple(Icons.Default.ArrowDownward, semantics.success, semantics.successContainer)
    ReportType.WITHDRAWALS -> Triple(Icons.Default.ArrowUpward, semantics.danger, semantics.dangerContainer)
    ReportType.ACCOUNT_MOVEMENT -> Triple(Icons.Default.AccountBalance, MaterialTheme.colorScheme.primary, MaterialTheme.colorScheme.primaryContainer)
    ReportType.RECEIVABLES -> Triple(Icons.AutoMirrored.Filled.TrendingUp, semantics.success, semantics.successContainer)
    ReportType.PAYABLES -> Triple(Icons.AutoMirrored.Filled.TrendingDown, semantics.danger, semantics.dangerContainer)
    ReportType.BY_CURRENCY -> Triple(Icons.Default.CurrencyExchange, semantics.warning, semantics.warningContainer)
}
