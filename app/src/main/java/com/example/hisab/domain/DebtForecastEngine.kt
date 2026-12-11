package com.example.hisab.domain

import com.example.hisab.model.AllocationCategory
import com.example.hisab.model.AllocationMode
import com.example.hisab.model.AllocationRuleEntity
import com.example.hisab.model.ConfirmedPayoutEntity
import com.example.hisab.model.DebtEntity
import com.example.hisab.model.DebtForecast
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import kotlin.math.ceil

object DebtForecastEngine {

    fun calculateForecast(
        debts: List<DebtEntity>,
        confirmedPayouts: List<ConfirmedPayoutEntity>,
        allocationRules: List<AllocationRuleEntity>,
        availableBalance: Double,
        nowMillis: Long = System.currentTimeMillis()
    ): DebtForecast {
        val totalRemainingDebt = debts.sumOf { it.remainingBalance.coerceAtLeast(0.0) }
        if (totalRemainingDebt <= 0.0) {
            return DebtForecast(
                totalRemainingDebt = 0.0,
                avgDailyConfirmedEarnings = computeAvgDailyEarnings(confirmedPayouts, nowMillis),
                monthlyDebtAllocationEstimate = 0.0,
                availableForDebtNow = availableBalance.coerceAtLeast(0.0),
                estimatedMonthsToDebtFree = 0,
                estimatedDebtFreeDateText = if (debts.isEmpty()) "No active debts recorded" else "Debt-Free Achieved!",
                explanation = if (debts.isEmpty()) {
                    "Add debt records to simulate payoff timelines from confirmed earnings."
                } else {
                    "All recorded debts have ₹0 remaining balance."
                }
            )
        }

        val avgDailyEarnings = computeAvgDailyEarnings(confirmedPayouts, nowMillis)
        val debtRule = allocationRules.firstOrNull {
            it.category == AllocationCategory.DEBT_REPAYMENT.name && it.isEnabled
        }

        val monthlyEarningsProjected = avgDailyEarnings * 30.0
        val estimatedOrdersPerMonth = if (confirmedPayouts.isNotEmpty()) 30.0 else 0.0
        val monthlyDebtCapacity = when {
            debtRule == null -> debts.sumOf { it.minimumMonthlyPayment }.coerceAtLeast(0.0)
            debtRule.mode == AllocationMode.FIXED_AMOUNT.name -> debtRule.value * estimatedOrdersPerMonth
            else -> monthlyEarningsProjected * (debtRule.value / 100.0)
        }

        val availableNow = availableBalance.coerceAtLeast(0.0)

        if (monthlyDebtCapacity <= 0.0 && availableNow <= 0.0) {
            return DebtForecast(
                totalRemainingDebt = totalRemainingDebt,
                avgDailyConfirmedEarnings = avgDailyEarnings,
                monthlyDebtAllocationEstimate = 0.0,
                availableForDebtNow = 0.0,
                estimatedMonthsToDebtFree = null,
                estimatedDebtFreeDateText = "Needs confirmed earnings",
                explanation = "Record or verify delivery payouts and keep Debt Repayment rule active to calculate your debt-free date."
            )
        }

        // Simulate month-by-month with weighted average interest
        val weightedMonthlyInterestRate = if (totalRemainingDebt > 0.0) {
            debts.sumOf { it.remainingBalance * (it.annualInterestRate / 100.0 / 12.0) } / totalRemainingDebt
        } else 0.0

        var balance = (totalRemainingDebt - (availableNow * 0.25)).coerceAtLeast(0.0)
        var months = 0
        val effectiveMonthlyPay = monthlyDebtCapacity.coerceAtLeast(
            debts.sumOf { it.minimumMonthlyPayment }
        )

        if (effectiveMonthlyPay <= balance * weightedMonthlyInterestRate && effectiveMonthlyPay > 0.0) {
            return DebtForecast(
                totalRemainingDebt = totalRemainingDebt,
                avgDailyConfirmedEarnings = avgDailyEarnings,
                monthlyDebtAllocationEstimate = monthlyDebtCapacity,
                availableForDebtNow = availableNow,
                estimatedMonthsToDebtFree = null,
                estimatedDebtFreeDateText = "Payment below monthly interest",
                explanation = "Current monthly debt allocation (₹${"%.0f".format(monthlyDebtCapacity)}) is lower than monthly interest. Increase Debt Repayment % or verified daily trips."
            )
        }

        if (effectiveMonthlyPay <= 0.0) {
            return DebtForecast(
                totalRemainingDebt = totalRemainingDebt,
                avgDailyConfirmedEarnings = avgDailyEarnings,
                monthlyDebtAllocationEstimate = 0.0,
                availableForDebtNow = availableNow,
                estimatedMonthsToDebtFree = null,
                estimatedDebtFreeDateText = "Needs confirmed earnings",
                explanation = "No confirmed earnings or minimum payments available yet to project payoff."
            )
        }

        while (balance > 0.01 && months < 240) {
            val interest = balance * weightedMonthlyInterestRate
            balance = (balance + interest - effectiveMonthlyPay).coerceAtLeast(0.0)
            months++
        }

        val cal = Calendar.getInstance().apply {
            timeInMillis = nowMillis
            add(Calendar.MONTH, months)
        }
        val dateText = SimpleDateFormat("dd MMM yyyy", Locale.getDefault()).format(cal.time)

        return DebtForecast(
            totalRemainingDebt = totalRemainingDebt,
            avgDailyConfirmedEarnings = avgDailyEarnings,
            monthlyDebtAllocationEstimate = monthlyDebtCapacity,
            availableForDebtNow = availableNow,
            estimatedMonthsToDebtFree = months,
            estimatedDebtFreeDateText = if (months >= 240) "20+ years" else dateText,
            explanation = "Based on ₹${"%.0f".format(avgDailyEarnings)}/day avg confirmed earnings & ₹${"%.0f".format(effectiveMonthlyPay)}/mo debt repayment capacity."
        )
    }

    private fun computeAvgDailyEarnings(
        payouts: List<ConfirmedPayoutEntity>,
        nowMillis: Long
    ): Double {
        if (payouts.isEmpty()) return 0.0
        val total = payouts.sumOf { it.amount }
        val earliest = payouts.minOf { it.confirmedAt }
        val daysSpan = ceil(((nowMillis - earliest).coerceAtLeast(86_400_000L)) / 86_400_000.0)
            .coerceIn(1.0, 30.0)
        return total / daysSpan
    }
}
