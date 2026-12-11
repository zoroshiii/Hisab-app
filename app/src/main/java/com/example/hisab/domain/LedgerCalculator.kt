package com.example.hisab.domain

import com.example.hisab.model.AllocationCategory
import com.example.hisab.model.AllocationRuleEntity
import com.example.hisab.model.BillPaymentEntity
import com.example.hisab.model.BillPaymentStatus
import com.example.hisab.model.BudgetAllocationEntity
import com.example.hisab.model.CategoryAllocationSummary
import com.example.hisab.model.ConfirmedPayoutEntity
import com.example.hisab.model.DailyFinancialDashboard
import com.example.hisab.model.DebtEntity
import com.example.hisab.model.DebtRepaymentEntity
import com.example.hisab.model.DeliveryOrderEntity
import com.example.hisab.model.ExpenseEntity
import com.example.hisab.model.HouseholdBillEntity
import com.example.hisab.model.LedgerEntryType
import com.example.hisab.model.LedgerTransaction
import com.example.hisab.model.OrderStatus
import java.util.Calendar

object LedgerCalculator {

    fun startOfTodayMillis(nowMillis: Long = System.currentTimeMillis()): Long {
        return Calendar.getInstance().apply {
            timeInMillis = nowMillis
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
    }

    fun buildDashboard(
        orders: List<DeliveryOrderEntity>,
        payouts: List<ConfirmedPayoutEntity>,
        expenses: List<ExpenseEntity>,
        allocations: List<BudgetAllocationEntity>,
        allocationRules: List<AllocationRuleEntity>,
        bills: List<HouseholdBillEntity>,
        billPayments: List<BillPaymentEntity>,
        debts: List<DebtEntity>,
        debtRepayments: List<DebtRepaymentEntity>,
        nowMillis: Long = System.currentTimeMillis()
    ): DailyFinancialDashboard {
        val todayStart = startOfTodayMillis(nowMillis)

        val ordersCompletedToday = orders.count {
            it.status == OrderStatus.CONFIRMED.name && it.updatedAt >= todayStart
        }
        val earningsToday = payouts.filter { it.confirmedAt >= todayStart }.sumOf { it.amount }
        val confirmedEarningsTotal = payouts.sumOf { it.amount }

        // Pending earnings strictly exclude CANCELLED and CONFIRMED orders
        val pendingEarnings = orders
            .filter {
                it.status == OrderStatus.PENDING.name ||
                    it.status == OrderStatus.PICKED_UP.name ||
                    it.status == OrderStatus.DELIVERED_UNVERIFIED.name
            }
            .sumOf { it.reportedAmount }

        val unverifiedCount = orders.count {
            it.status == OrderStatus.DELIVERED_UNVERIFIED.name || (!it.payoutVerified && it.status != OrderStatus.CANCELLED.name)
        }
        val cancelledCount = orders.count { it.status == OrderStatus.CANCELLED.name }

        val actualExpensesTotal = expenses.sumOf { it.amount }
        val actualBillPaymentsTotal = billPayments.sumOf { it.amount }
        val actualDebtRepaymentsTotal = debtRepayments.sumOf { it.amount }
        val debtPaidToday = debtRepayments.filter { it.paidAt >= todayStart }.sumOf { it.amount }

        // CRITICAL FINANCIAL ACCURACY:
        // Available balance = Confirmed Payouts - Actual Expenses - Actual Bill Payments - Actual Debt Repayments.
        // Virtual budget allocations are NEVER subtracted as actual outflows.
        val availableBalance = confirmedEarningsTotal - actualExpensesTotal - actualBillPaymentsTotal - actualDebtRepaymentsTotal

        val householdBudgetReserved = bills.sumOf { it.amountReserved.coerceAtLeast(0.0) }
            .takeIf { it > 0.0 }
            ?: allocations.filter {
                val cat = AllocationCategory.entries.firstOrNull { c -> c.name == it.category }
                cat?.isBillCategory == true || cat == AllocationCategory.GROCERIES || cat == AllocationCategory.FAMILY_EXPENSES
            }.sumOf { it.allocatedAmount }

        val totalRemainingDebt = debts.sumOf { it.remainingBalance.coerceAtLeast(0.0) }

        val upcomingBills = bills
            .filter { it.paymentStatus != BillPaymentStatus.PAID.name }
            .sortedBy { it.dueDayOfMonth }

        val forecast = DebtForecastEngine.calculateForecast(
            debts = debts,
            confirmedPayouts = payouts,
            allocationRules = allocationRules,
            availableBalance = availableBalance,
            nowMillis = nowMillis
        )

        return DailyFinancialDashboard(
            ordersCompletedToday = ordersCompletedToday,
            earningsToday = earningsToday,
            pendingEarnings = pendingEarnings,
            unverifiedOrdersCount = unverifiedCount,
            cancelledOrdersCount = cancelledCount,
            confirmedEarningsTotal = confirmedEarningsTotal,
            debtPaidToday = debtPaidToday,
            householdBudgetReserved = householdBudgetReserved,
            actualExpensesTotal = actualExpensesTotal,
            actualBillPaymentsTotal = actualBillPaymentsTotal,
            actualDebtRepaymentsTotal = actualDebtRepaymentsTotal,
            availableBalance = availableBalance,
            totalRemainingDebt = totalRemainingDebt,
            upcomingBills = upcomingBills,
            debtForecast = forecast
        )
    }

    fun buildCategorySummaries(
        rules: List<AllocationRuleEntity>,
        allocations: List<BudgetAllocationEntity>
    ): List<CategoryAllocationSummary> {
        val grouped = allocations.groupBy { it.category }
        val ruleMap = rules.associateBy { it.category }
        return AllocationCategory.entries.map { cat ->
            CategoryAllocationSummary(
                category = cat,
                totalReserved = grouped[cat.name]?.sumOf { it.allocatedAmount } ?: 0.0,
                rule = ruleMap[cat.name]
            )
        }
    }

    fun buildUnifiedLedger(
        payouts: List<ConfirmedPayoutEntity>,
        expenses: List<ExpenseEntity>,
        billPayments: List<BillPaymentEntity>,
        debtRepayments: List<DebtRepaymentEntity>,
        allocations: List<BudgetAllocationEntity>
    ): List<LedgerTransaction> {
        val list = mutableListOf<LedgerTransaction>()

        payouts.forEach {
            list += LedgerTransaction(
                id = "payout_${it.id}",
                type = LedgerEntryType.EARNING_CONFIRMED,
                title = "${it.platformName} #${it.externalOrderId}",
                subtitle = "Confirmed Payout",
                amount = it.amount,
                isInflow = true,
                isVirtual = false,
                timestamp = it.confirmedAt
            )
        }

        expenses.forEach {
            list += LedgerTransaction(
                id = "exp_${it.id}",
                type = LedgerEntryType.EXPENSE,
                title = it.title,
                subtitle = "Expense • ${it.category}",
                amount = it.amount,
                isInflow = false,
                isVirtual = false,
                timestamp = it.spentAt
            )
        }

        billPayments.forEach {
            list += LedgerTransaction(
                id = "bill_${it.id}",
                type = LedgerEntryType.BILL_PAYMENT,
                title = it.billName,
                subtitle = if (it.note.isBlank()) "Actual Bill Payment" else "Actual Bill Payment • ${it.note}",
                amount = it.amount,
                isInflow = false,
                isVirtual = false,
                timestamp = it.paidAt
            )
        }

        debtRepayments.forEach {
            list += LedgerTransaction(
                id = "debt_${it.id}",
                type = LedgerEntryType.DEBT_REPAYMENT,
                title = "Paid to ${it.creditorName}",
                subtitle = if (it.note.isBlank()) "Actual Debt Repayment" else "Debt Repayment • ${it.note}",
                amount = it.amount,
                isInflow = false,
                isVirtual = false,
                timestamp = it.paidAt
            )
        }

        allocations.forEach {
            val catLabel = AllocationCategory.entries.firstOrNull { c -> c.name == it.category }?.label ?: it.category
            list += LedgerTransaction(
                id = "alloc_${it.id}",
                type = LedgerEntryType.VIRTUAL_ALLOCATION,
                title = "Reserved: $catLabel",
                subtitle = "${it.ruleSummary} (Not a cash outflow)",
                amount = it.allocatedAmount,
                isInflow = false,
                isVirtual = true,
                timestamp = it.createdAt
            )
        }

        return list.sortedByDescending { it.timestamp }
    }
}
