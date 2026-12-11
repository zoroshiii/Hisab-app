package com.example.hisab.model

data class DailyFinancialDashboard(
    val ordersCompletedToday: Int = 0,
    val earningsToday: Double = 0.0,
    val pendingEarnings: Double = 0.0,
    val unverifiedOrdersCount: Int = 0,
    val cancelledOrdersCount: Int = 0,
    val confirmedEarningsTotal: Double = 0.0,
    val debtPaidToday: Double = 0.0,
    val householdBudgetReserved: Double = 0.0,
    val actualExpensesTotal: Double = 0.0,
    val actualBillPaymentsTotal: Double = 0.0,
    val actualDebtRepaymentsTotal: Double = 0.0,
    val availableBalance: Double = 0.0,
    val totalRemainingDebt: Double = 0.0,
    val upcomingBills: List<HouseholdBillEntity> = emptyList(),
    val debtForecast: DebtForecast = DebtForecast()
)

data class DebtForecast(
    val totalRemainingDebt: Double = 0.0,
    val avgDailyConfirmedEarnings: Double = 0.0,
    val monthlyDebtAllocationEstimate: Double = 0.0,
    val availableForDebtNow: Double = 0.0,
    val estimatedMonthsToDebtFree: Int? = null,
    val estimatedDebtFreeDateText: String = "Add verified earnings to forecast",
    val explanation: String = "Calculated from confirmed payouts, actual available funds, and Debt Repayment rule."
)

data class CategoryAllocationSummary(
    val category: AllocationCategory,
    val totalReserved: Double,
    val rule: AllocationRuleEntity?
)

data class LedgerTransaction(
    val id: String,
    val type: LedgerEntryType,
    val title: String,
    val subtitle: String,
    val amount: Double,
    val isInflow: Boolean,
    val isVirtual: Boolean,
    val timestamp: Long
)

object DefaultPlatformCatalog {
    fun defaultsForUser(userId: String): List<PlatformConfigEntity> {
        val standardOrderRegex = "(?i)(?:(?:order|trip|job|task|ride|awb|id)\\s*(?:id|no|num|number|#)?[\\s#:.-]+|#)(?=[A-Z0-9-]*[0-9])([A-Z0-9][A-Z0-9-]{3,20})"
        val standardAmountRegex = "(?:₹|Rs\\.?|INR)\\s*([0-9]+(?:,[0-9]{2,3})*(?:\\.[0-9]{1,2})?)"
        val delivered = "delivered,completed,payout credited,earned,trip completed,order completed,settled,credited"
        val cancelled = "cancelled,canceled,rejected,failed,unassigned"
        val pending = "assigned,new order,accepted,picked up,on the way,in transit,out for delivery,arriving"
        val codGuard = "cod,collect cash,cash on delivery,cash to collect,collect rs,collect ₹,order value"

        return listOf(
            PlatformConfigEntity(
                userId = userId,
                platformName = "Pidge",
                packageNamesCsv = "com.pidge.rider,com.pidge.partner,com.pidge.delivery,in.pidge.rider,com.pidge.app",
                autoDetectEnabled = true,
                supportsAutoNotification = true,
                orderIdRegex = "(?i)(?:(?:pidge|order|task|trip|id)\\s*(?:id|no|num|number|#)?[\\s#:.-]+|#)(?=[A-Z0-9-]*[0-9])([A-Z0-9][A-Z0-9-]{3,20})",
                amountRegex = standardAmountRegex,
                deliveredKeywordsCsv = delivered,
                cancelledKeywordsCsv = cancelled,
                pendingKeywordsCsv = pending,
                codOrNonPayoutKeywordsCsv = codGuard
            ),
            PlatformConfigEntity(
                userId = userId,
                platformName = "Swiggy",
                packageNamesCsv = "in.swiggy.deliveryapp,com.swiggy.delivery",
                autoDetectEnabled = false,
                supportsAutoNotification = true,
                orderIdRegex = standardOrderRegex,
                amountRegex = standardAmountRegex,
                deliveredKeywordsCsv = delivered,
                cancelledKeywordsCsv = cancelled,
                pendingKeywordsCsv = pending,
                codOrNonPayoutKeywordsCsv = codGuard
            ),
            PlatformConfigEntity(
                userId = userId,
                platformName = "Zomato",
                packageNamesCsv = "com.zomato.delivery,com.application.zomato.rider",
                autoDetectEnabled = false,
                supportsAutoNotification = true,
                orderIdRegex = standardOrderRegex,
                amountRegex = standardAmountRegex,
                deliveredKeywordsCsv = delivered,
                cancelledKeywordsCsv = cancelled,
                pendingKeywordsCsv = pending,
                codOrNonPayoutKeywordsCsv = codGuard
            ),
            PlatformConfigEntity(
                userId = userId,
                platformName = "Blinkit",
                packageNamesCsv = "com.grofers.delivery,com.blinkit.rider",
                autoDetectEnabled = false,
                supportsAutoNotification = true,
                orderIdRegex = standardOrderRegex,
                amountRegex = standardAmountRegex,
                deliveredKeywordsCsv = delivered,
                cancelledKeywordsCsv = cancelled,
                pendingKeywordsCsv = pending,
                codOrNonPayoutKeywordsCsv = codGuard
            ),
            PlatformConfigEntity(
                userId = userId,
                platformName = "Zepto",
                packageNamesCsv = "com.zeptonow.rider,com.zepto.delivery",
                autoDetectEnabled = false,
                supportsAutoNotification = true,
                orderIdRegex = standardOrderRegex,
                amountRegex = standardAmountRegex,
                deliveredKeywordsCsv = delivered,
                cancelledKeywordsCsv = cancelled,
                pendingKeywordsCsv = pending,
                codOrNonPayoutKeywordsCsv = codGuard
            ),
            PlatformConfigEntity(
                userId = userId,
                platformName = "Porter",
                packageNamesCsv = "com.theporter.android.driverapp",
                autoDetectEnabled = false,
                supportsAutoNotification = true,
                orderIdRegex = standardOrderRegex,
                amountRegex = standardAmountRegex,
                deliveredKeywordsCsv = delivered,
                cancelledKeywordsCsv = cancelled,
                pendingKeywordsCsv = pending,
                codOrNonPayoutKeywordsCsv = codGuard
            ),
            PlatformConfigEntity(
                userId = userId,
                platformName = "Amazon Flex",
                packageNamesCsv = "com.amazon.rabbit",
                autoDetectEnabled = false,
                supportsAutoNotification = true,
                orderIdRegex = standardOrderRegex,
                amountRegex = standardAmountRegex,
                deliveredKeywordsCsv = delivered,
                cancelledKeywordsCsv = cancelled,
                pendingKeywordsCsv = pending,
                codOrNonPayoutKeywordsCsv = codGuard
            ),
            PlatformConfigEntity(
                userId = userId,
                platformName = "Flipkart",
                packageNamesCsv = "com.flipkart.fkdelivery,com.ekart.rider",
                autoDetectEnabled = false,
                supportsAutoNotification = true,
                orderIdRegex = standardOrderRegex,
                amountRegex = standardAmountRegex,
                deliveredKeywordsCsv = delivered,
                cancelledKeywordsCsv = cancelled,
                pendingKeywordsCsv = pending,
                codOrNonPayoutKeywordsCsv = codGuard
            ),
            PlatformConfigEntity(
                userId = userId,
                platformName = "Rapido",
                packageNamesCsv = "com.rapido.rider",
                autoDetectEnabled = false,
                supportsAutoNotification = true,
                orderIdRegex = standardOrderRegex,
                amountRegex = standardAmountRegex,
                deliveredKeywordsCsv = delivered,
                cancelledKeywordsCsv = cancelled,
                pendingKeywordsCsv = pending,
                codOrNonPayoutKeywordsCsv = codGuard
            ),
            PlatformConfigEntity(
                userId = userId,
                platformName = "Uber",
                packageNamesCsv = "com.ubercab.driver",
                autoDetectEnabled = false,
                supportsAutoNotification = true,
                orderIdRegex = standardOrderRegex,
                amountRegex = standardAmountRegex,
                deliveredKeywordsCsv = delivered,
                cancelledKeywordsCsv = cancelled,
                pendingKeywordsCsv = pending,
                codOrNonPayoutKeywordsCsv = codGuard
            ),
            PlatformConfigEntity(
                userId = userId,
                platformName = "Ola",
                packageNamesCsv = "com.olacabs.oladriver",
                autoDetectEnabled = false,
                supportsAutoNotification = true,
                orderIdRegex = standardOrderRegex,
                amountRegex = standardAmountRegex,
                deliveredKeywordsCsv = delivered,
                cancelledKeywordsCsv = cancelled,
                pendingKeywordsCsv = pending,
                codOrNonPayoutKeywordsCsv = codGuard
            ),
            PlatformConfigEntity(
                userId = userId,
                platformName = "Shadowfax",
                packageNamesCsv = "in.shadowfax.gandalf,com.shadowfax.rider",
                autoDetectEnabled = false,
                supportsAutoNotification = true,
                orderIdRegex = standardOrderRegex,
                amountRegex = standardAmountRegex,
                deliveredKeywordsCsv = delivered,
                cancelledKeywordsCsv = cancelled,
                pendingKeywordsCsv = pending,
                codOrNonPayoutKeywordsCsv = codGuard
            )
        )
    }
}
