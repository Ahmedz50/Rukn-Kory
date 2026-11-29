package com.example.ui.navigation

object Routes {
    const val SPLASH = "splash"
    const val DASHBOARD = "dashboard"
    const val TRANSACTIONS = "transactions"
    const val DEBTS = "debts"
    const val REPORTS = "reports"
    const val SETTINGS = "settings"

    const val TRANSACTION_FORM = "transaction_form?txId={txId}&type={type}&accountId={accountId}"
    const val TRANSACTION_DETAIL = "transaction_detail/{txId}"
    const val ACCOUNTS = "accounts"
    const val ACCOUNT_DETAIL = "account_detail/{accountId}"
    const val DEBT_FORM = "debt_form?personId={personId}&type={type}"
    const val PERSON_DETAIL = "person_detail/{personId}"
    const val DEBT_DETAIL = "debt_detail/{debtId}"
    const val DEBT_PAYMENT_FORM = "debt_payment_form/{debtId}?full={full}"
    const val REPORT_DETAIL = "report_detail/{reportType}"
    const val BACKUP = "backup"
    const val RESTORE = "restore"
    const val CURRENCIES = "currencies"

    fun transactionForm(
        txId: Long? = null,
        type: String? = null,
        accountId: Long? = null
    ): String {
        val params = buildList {
            if (txId != null) add("txId=$txId")
            if (type != null) add("type=$type")
            if (accountId != null) add("accountId=$accountId")
        }.joinToString("&")
        return if (params.isEmpty()) "transaction_form" else "transaction_form?$params"
    }

    fun transactionDetail(txId: Long) = "transaction_detail/$txId"
    fun accountDetail(accountId: Long) = "account_detail/$accountId"

    fun debtForm(personId: Long? = null, type: String? = null): String {
        val params = buildList {
            if (personId != null) add("personId=$personId")
            if (type != null) add("type=$type")
        }.joinToString("&")
        return if (params.isEmpty()) "debt_form" else "debt_form?$params"
    }

    fun personDetail(personId: Long) = "person_detail/$personId"
    fun debtDetail(debtId: Long) = "debt_detail/$debtId"
    fun debtPaymentForm(debtId: Long, full: Boolean = false) = "debt_payment_form/$debtId?full=$full"
    fun reportDetail(reportType: String) = "report_detail/$reportType"
}
