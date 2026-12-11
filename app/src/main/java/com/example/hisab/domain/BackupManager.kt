package com.example.hisab.domain

import com.example.hisab.data.db.HisabDao
import org.json.JSONArray
import org.json.JSONObject

object BackupManager {

    suspend fun exportUserSnapshotJson(dao: HisabDao, userId: String): String {
        val user = dao.getUserById(userId)
        val orders = dao.getOrdersSync(userId)
        val payouts = dao.getConfirmedPayoutsSync(userId)
        val expenses = dao.getExpensesSync(userId)
        val bills = dao.getBillsSync(userId)
        val billPayments = dao.getBillPaymentsSync(userId)
        val debts = dao.getDebtsSync(userId)
        val debtRepayments = dao.getDebtRepaymentsSync(userId)
        val rules = dao.getAllocationRulesSync(userId)
        val corrections = dao.getCorrectionLogsSync(userId)

        val root = JSONObject().apply {
            put("app", "HISAB")
            put("schemaVersion", 1)
            put("exportedAt", System.currentTimeMillis())
            put("user", JSONObject().apply {
                put("name", user?.name.orEmpty())
                put("email", user?.email.orEmpty())
                put("tier", user?.accountTier.orEmpty())
            })
            put("orders", JSONArray().apply {
                orders.forEach { o ->
                    put(JSONObject().apply {
                        put("platformName", o.platformName)
                        put("externalOrderId", o.externalOrderId)
                        put("status", o.status)
                        put("reportedAmount", o.reportedAmount)
                        put("confirmedPayout", o.confirmedPayout)
                        put("payoutVerified", o.payoutVerified)
                        put("detectionSource", o.detectionSource)
                        put("updatedAt", o.updatedAt)
                    })
                }
            })
            put("confirmedPayoutsCount", payouts.size)
            put("expenses", JSONArray().apply {
                expenses.forEach { e ->
                    put(JSONObject().apply {
                        put("title", e.title)
                        put("category", e.category)
                        put("amount", e.amount)
                        put("spentAt", e.spentAt)
                    })
                }
            })
            put("bills", JSONArray().apply {
                bills.forEach { b ->
                    put(JSONObject().apply {
                        put("name", b.name)
                        put("category", b.category)
                        put("monthlyAmount", b.monthlyAmount)
                        put("dueDayOfMonth", b.dueDayOfMonth)
                        put("amountReserved", b.amountReserved)
                        put("paymentStatus", b.paymentStatus)
                    })
                }
            })
            put("billPaymentsCount", billPayments.size)
            put("debts", JSONArray().apply {
                debts.forEach { d ->
                    put(JSONObject().apply {
                        put("creditorName", d.creditorName)
                        put("borrowedAmount", d.borrowedAmount)
                        put("annualInterestRate", d.annualInterestRate)
                        put("remainingBalance", d.remainingBalance)
                        put("totalRepaid", d.totalRepaid)
                    })
                }
            })
            put("debtRepaymentsCount", debtRepayments.size)
            put("allocationRules", JSONArray().apply {
                rules.forEach { r ->
                    put(JSONObject().apply {
                        put("category", r.category)
                        put("mode", r.mode)
                        put("value", r.value)
                        put("isEnabled", r.isEnabled)
                    })
                }
            })
            put("correctionLogsCount", corrections.size)
        }
        return root.toString(2)
    }
}
