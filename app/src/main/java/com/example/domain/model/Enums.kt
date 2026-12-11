package com.example.domain.model

enum class TransactionType(val labelAr: String) {
    DEPOSIT("إيداع"),
    WITHDRAWAL("سحب")
}

enum class AccountType(val labelAr: String, val isBankOrElectronic: Boolean) {
    CASH("كاش", false),
    BANKAK("بنكك", true),
    OKASH("أوكاش", true),
    FAWRI("فوري", true),
    OTHER("حساب بنكي آخر", true)
}

enum class DebtType(val labelAr: String, val shortLabelAr: String, val detailLabelAr: String) {
    RECEIVABLE("عليه (مستحق للمحل)", "عليه", "مستحق للمحل على العميل/الجهة"),
    PAYABLE("له (مستحق على المحل)", "له", "مستحق للعميل/المورد عند المحل")
}

enum class DebtStatus(val labelAr: String) {
    OPEN("مفتوح"),
    PARTIALLY_PAID("مسدد جزئياً"),
    PAID("مسدد بالكامل"),
    OVERPAID_ADJUSTED("مسدد (مع تصحيح)")
}

enum class ThemeMode(val labelAr: String) {
    LIGHT("الوضع الفاتح"),
    DARK("الوضع الداكن"),
    SYSTEM("حسب النظام")
}

enum class ReportType(val titleAr: String, val subtitleAr: String) {
    DAILY("التقرير اليومي", "حركة اليوم الحالي من الإيداعات والسحوبات"),
    WEEKLY("التقرير الأسبوعي", "ملخص حركة الأسبوع الحالي"),
    MONTHLY("التقرير الشهري", "ملخص حركة الشهر الحالي"),
    CUSTOM_RANGE("تقرير فترة محددة", "اختيار تاريخ البداية والنهاية"),
    DEPOSITS("تقرير الإيداعات", "جميع عمليات الإيداع المسجلة"),
    WITHDRAWALS("تقرير السحوبات", "جميع عمليات السحب المسجلة"),
    ACCOUNT_MOVEMENT("تقرير حركة حساب", "كشف تفصيلي لحساب مالي محدد"),
    RECEIVABLES("تقرير الديون المستحقة للمحل", "المبالغ التي على العملاء والجهات للمحل (عليه)"),
    PAYABLES("تقرير الديون المستحقة على المحل", "المبالغ المستحقة للموردين والعملاء عند المحل (له)"),
    BY_CURRENCY("تقرير العمليات حسب العملة", "إجماليات الإيداع والسحب والصافي لكل عملة")
}
