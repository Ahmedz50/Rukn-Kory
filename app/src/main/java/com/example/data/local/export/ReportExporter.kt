package com.example.data.local.export

import android.content.Context
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.net.Uri
import androidx.core.content.res.ResourcesCompat
import com.example.R
import com.example.domain.model.ReportData
import com.example.domain.model.ReportType
import com.example.domain.model.TransactionType
import com.example.domain.util.DateTimeUtils
import com.example.domain.util.MoneyFormatter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class ReportExporter(private val context: Context) {

    fun defaultPdfFileName(reportType: ReportType): String {
        val ts = DateTimeUtils.formatBackupFileTimestamp(System.currentTimeMillis())
        return "AlRukn_${reportType.name}_$ts.pdf"
    }

    fun defaultCsvFileName(reportType: ReportType): String {
        val ts = DateTimeUtils.formatBackupFileTimestamp(System.currentTimeMillis())
        return "AlRukn_${reportType.name}_$ts.csv"
    }

    suspend fun exportCsvToUri(report: ReportData, outputUri: Uri): Result<Unit> =
        withContext(Dispatchers.IO) {
            runCatching {
                val csv = buildCsvContent(report)
                context.contentResolver.openOutputStream(outputUri)?.use { out ->
                    // UTF-8 BOM ensures Excel opens Arabic characters properly
                    out.write(byteArrayOf(0xEF.toByte(), 0xBB.toByte(), 0xBF.toByte()))
                    out.write(csv.toByteArray(Charsets.UTF_8))
                    out.flush()
                } ?: error("تعذر فتح الملف للكتابة")
            }
        }

    suspend fun exportPdfToUri(report: ReportData, outputUri: Uri): Result<Unit> =
        withContext(Dispatchers.IO) {
            runCatching {
                val pdf = buildPdfDocument(report)
                try {
                    context.contentResolver.openOutputStream(outputUri)?.use { out ->
                        pdf.writeTo(out)
                        out.flush()
                    } ?: error("تعذر فتح ملف PDF للكتابة")
                } finally {
                    pdf.close()
                }
            }
        }

    fun buildCsvContent(report: ReportData): String {
        val sb = StringBuilder()
        sb.appendLine(csvRow("الركن الكوري للإسبيرات", report.reportType.titleAr))
        sb.appendLine(csvRow("تاريخ التقرير", DateTimeUtils.formatDateTime(report.generatedAt)))
        if (report.startDate != null && report.endDate != null) {
            sb.appendLine(
                csvRow(
                    "الفترة",
                    "${DateTimeUtils.formatDate(report.startDate)} إلى ${DateTimeUtils.formatDate(report.endDate)}"
                )
            )
        }
        sb.appendLine()

        val isDebtReport = report.reportType == ReportType.RECEIVABLES || report.reportType == ReportType.PAYABLES

        sb.appendLine(
            if (isDebtReport) {
                csvRow("العملة", "إجمالي المسدد", "إجمالي الدين", "المتبقي", "عدد الديون")
            } else {
                csvRow("العملة", "إجمالي الإيداعات", "إجمالي السحوبات", "منها عمولات بنكية", "صافي الحركة", "عدد العمليات")
            }
        )
        report.currencySummaries.forEach { summary ->
            sb.appendLine(
                if (isDebtReport) {
                    csvRow(
                        summary.currencyCode,
                        MoneyFormatter.formatMinorForInput(summary.totalDepositsMinor),
                        MoneyFormatter.formatMinorForInput(summary.totalWithdrawalsMinor),
                        MoneyFormatter.formatMinorForInput(summary.netMinor),
                        summary.transactionCount.toString()
                    )
                } else {
                    csvRow(
                        summary.currencyCode,
                        MoneyFormatter.formatMinorForInput(summary.totalDepositsMinor),
                        MoneyFormatter.formatMinorForInput(summary.totalWithdrawalsMinor),
                        MoneyFormatter.formatMinorForInput(summary.totalCommissionMinor),
                        MoneyFormatter.formatMinorForInput(summary.netMinor),
                        summary.transactionCount.toString()
                    )
                }
            )
        }
        sb.appendLine()

        if (isDebtReport) {
            sb.appendLine(csvRow("المعرف", "الشخص", "النوع", "المبلغ الأصلي", "المسدد", "المتبقي", "العملة", "الحالة", "البيان", "التاريخ"))
            report.debts.forEach { d ->
                sb.appendLine(
                    csvRow(
                        d.id.toString(),
                        d.personName,
                        d.debtType.shortLabelAr,
                        MoneyFormatter.formatMinorForInput(d.originalAmountMinor),
                        MoneyFormatter.formatMinorForInput(d.paidAmountMinor),
                        MoneyFormatter.formatMinorForInput(d.remainingAmountMinor),
                        d.currencyCode,
                        d.status.labelAr,
                        d.description,
                        DateTimeUtils.formatDate(d.date)
                    )
                )
            }
        } else {
            sb.appendLine(csvRow("المعرف", "النوع", "التصنيف", "المبلغ", "عمولة البنك المرفقة", "العملة", "الحساب", "الشخص", "البيان", "التاريخ والوقت"))
            report.transactions.forEach { tx ->
                sb.appendLine(
                    csvRow(
                        tx.id.toString(),
                        tx.type.labelAr,
                        tx.category.ifBlank { "عملية عادية" },
                        MoneyFormatter.formatMinorForInput(tx.amountMinor),
                        MoneyFormatter.formatMinorForInput(tx.commissionAmountMinor),
                        tx.currencyCode,
                        tx.accountName,
                        tx.personName ?: "",
                        tx.description,
                        DateTimeUtils.formatDateTime(tx.date)
                    )
                )
            }
        }
        return sb.toString()
    }

    private fun buildPdfDocument(report: ReportData): PdfDocument {
        val document = PdfDocument()
        val pageWidth = 595 // A4 width in points
        val pageHeight = 842 // A4 height in points
        val margin = 36f
        val rightEdge = pageWidth - margin

        val cairoRegular = runCatching {
            ResourcesCompat.getFont(context, R.font.cairo)
        }.getOrNull() ?: Typeface.DEFAULT
        val cairoBold = runCatching {
            ResourcesCompat.getFont(context, R.font.cairo_700)
        }.getOrNull() ?: Typeface.create(cairoRegular, Typeface.BOLD)

        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = cairoBold
            textSize = 18f
            color = Color.parseColor("#155DFC")
            textAlign = Paint.Align.RIGHT
        }
        val subtitlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = cairoBold
            textSize = 14f
            color = Color.parseColor("#172033")
            textAlign = Paint.Align.RIGHT
        }
        val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = cairoRegular
            textSize = 10.5f
            color = Color.parseColor("#172033")
            textAlign = Paint.Align.RIGHT
        }
        val mutedPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = cairoRegular
            textSize = 9.5f
            color = Color.parseColor("#788397")
            textAlign = Paint.Align.RIGHT
        }
        val linePaint = Paint().apply {
            color = Color.parseColor("#E1E6EF")
            strokeWidth = 1f
        }

        var pageNumber = 1
        var page = document.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNumber).create())
        var canvas = page.canvas
        var y = 48f

        fun newPage() {
            document.finishPage(page)
            pageNumber++
            page = document.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNumber).create())
            canvas = page.canvas
            y = 44f
        }

        // Header
        canvas.drawText("الركن الكوري للإسبيرات", rightEdge, y, titlePaint)
        y += 22f
        canvas.drawText(report.reportType.titleAr, rightEdge, y, subtitlePaint)
        y += 18f
        canvas.drawText("تاريخ الإنشاء: ${DateTimeUtils.formatDateTime(report.generatedAt)}", rightEdge, y, mutedPaint)
        if (report.startDate != null && report.endDate != null) {
            y += 15f
            canvas.drawText(
                "الفترة: ${DateTimeUtils.formatDate(report.startDate)} إلى ${DateTimeUtils.formatDate(report.endDate)}",
                rightEdge,
                y,
                mutedPaint
            )
        }
        if (report.selectedAccountName != null) {
            y += 15f
            canvas.drawText("الحساب: ${report.selectedAccountName}", rightEdge, y, mutedPaint)
        }
        y += 14f
        canvas.drawLine(margin, y, rightEdge, y, linePaint)
        y += 20f

        val isDebtReport = report.reportType == ReportType.RECEIVABLES || report.reportType == ReportType.PAYABLES

        // Summary Section
        canvas.drawText("ملخص التقرير", rightEdge, y, subtitlePaint)
        y += 18f
        if (report.currencySummaries.isEmpty()) {
            canvas.drawText("لا توجد بيانات مطابقة للفترة المحددة.", rightEdge, y, mutedPaint)
            y += 20f
        } else {
            report.currencySummaries.forEach { s ->
                if (y > pageHeight - 60f) newPage()
                val line = if (isDebtReport) {
                    "${s.currencyCode}: الإجمالي ${MoneyFormatter.formatMinor(s.totalWithdrawalsMinor)} | المسدد ${MoneyFormatter.formatMinor(s.totalDepositsMinor)} | المتبقي ${MoneyFormatter.formatMinor(s.netMinor)} (${s.transactionCount})"
                } else {
                    val commPart = if (s.totalCommissionMinor > 0L) " (عمولات: ${MoneyFormatter.formatMinor(s.totalCommissionMinor)})" else ""
                    "${s.currencyCode}: إيداع ${MoneyFormatter.formatMinor(s.totalDepositsMinor)} | سحب ${MoneyFormatter.formatMinor(s.totalWithdrawalsMinor)}$commPart | الصافي ${MoneyFormatter.formatMinor(s.netMinor)} (${s.transactionCount} عملية)"
                }
                canvas.drawText(line, rightEdge, y, bodyPaint)
                y += 17f
            }
        }

        y += 10f
        canvas.drawLine(margin, y, rightEdge, y, linePaint)
        y += 20f
        canvas.drawText("التفاصيل", rightEdge, y, subtitlePaint)
        y += 18f

        if (isDebtReport) {
            report.debts.forEach { d ->
                if (y > pageHeight - 60f) newPage()
                val primary = "${d.personName} (${d.debtType.shortLabelAr}) — المتبقي: ${MoneyFormatter.formatMinor(d.remainingAmountMinor, d.currencyCode)}"
                val secondary = "الأصلي: ${MoneyFormatter.formatMinor(d.originalAmountMinor)} | المسدد: ${MoneyFormatter.formatMinor(d.paidAmountMinor)} | ${DateTimeUtils.formatDate(d.date)} | ${d.description.take(40)}"
                canvas.drawText(primary, rightEdge, y, bodyPaint)
                y += 14f
                canvas.drawText(secondary, rightEdge, y, mutedPaint)
                y += 18f
            }
        } else {
            report.transactions.forEach { tx ->
                if (y > pageHeight - 60f) newPage()
                val sign = if (tx.type == TransactionType.DEPOSIT) "+" else "-"
                val commTag = if (tx.commissionAmountMinor > 0L) " [عمولة: ${MoneyFormatter.formatMinor(tx.commissionAmountMinor)}]" else if (tx.category.isNotBlank()) " [${tx.category}]" else ""
                val primary = "${tx.type.labelAr}: $sign${MoneyFormatter.formatMinor(tx.amountMinor, tx.currencyCode)}$commTag — ${tx.accountName}"
                val secondary = "${tx.description.take(45)} | ${DateTimeUtils.formatDateTime(tx.date)}"
                canvas.drawText(primary, rightEdge, y, bodyPaint)
                y += 14f
                canvas.drawText(secondary, rightEdge, y, mutedPaint)
                y += 18f
            }
        }

        document.finishPage(page)
        return document
    }

    private fun csvRow(vararg cells: String): String {
        return cells.joinToString(",") { cell ->
            val escaped = cell.replace("\"", "\"\"")
            "\"$escaped\""
        }
    }
}
