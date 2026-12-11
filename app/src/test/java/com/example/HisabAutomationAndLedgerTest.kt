package com.example

import com.example.hisab.domain.AllocationEngine
import com.example.hisab.domain.DebtForecastEngine
import com.example.hisab.domain.LedgerCalculator
import com.example.hisab.model.AllocationCategory
import com.example.hisab.model.AllocationMode
import com.example.hisab.model.ConfirmedPayoutEntity
import com.example.hisab.model.DebtEntity
import com.example.hisab.model.DebtRepaymentEntity
import com.example.hisab.model.DefaultPlatformCatalog
import com.example.hisab.model.DeliveryOrderEntity
import com.example.hisab.model.ExpenseEntity
import com.example.hisab.model.OrderStatus
import com.example.hisab.model.ParseOutcome
import com.example.hisab.notifications.NotificationParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class HisabAutomationAndLedgerTest {

    private val pidgeConfig = DefaultPlatformCatalog.defaultsForUser("u1").first { it.platformName == "Pidge" }
    private val swiggyConfig = DefaultPlatformCatalog.defaultsForUser("u1").first { it.platformName == "Swiggy" }

    @Test
    fun `pidge pending notification parses as PENDING and unverified`() {
        val result = NotificationParser.parse(
            title = "Pidge Task Assigned",
            text = "New order #PDG-84921 assigned. Estimated fare ₹85.",
            config = pidgeConfig
        )
        assertEquals("PDG-84921", result.orderId)
        assertEquals(OrderStatus.PENDING, result.status)
        assertFalse(result.payoutVerified)
        assertEquals(85.0, result.amount ?: 0.0, 0.01)
    }

    @Test
    fun `pidge delivered notification with payout parses as CONFIRMED`() {
        val result = NotificationParser.parse(
            title = "Pidge Order Delivered",
            text = "Order #PDG-84921 delivered successfully. Rider payout ₹92.50 credited.",
            config = pidgeConfig
        )
        assertEquals("PDG-84921", result.orderId)
        assertEquals(OrderStatus.CONFIRMED, result.status)
        assertTrue(result.payoutVerified)
        assertEquals(92.50, result.amount ?: 0.0, 0.01)
    }

    @Test
    fun `pidge delivered COD notification without rider payout marks unverified and zero payout`() {
        val result = NotificationParser.parse(
            title = "Pidge COD Order",
            text = "Order #PDG-84922 delivered. Collect COD cash ₹640 from customer.",
            config = pidgeConfig
        )
        assertEquals("PDG-84922", result.orderId)
        assertEquals(OrderStatus.DELIVERED_UNVERIFIED, result.status)
        assertFalse(result.payoutVerified)
        assertEquals(0.0, result.amount ?: -1.0, 0.01)
        assertEquals(ParseOutcome.UNVERIFIED_NEEDS_INPUT, result.outcome)
    }

    @Test
    fun `pidge delivered notification missing amount marks unverified`() {
        val result = NotificationParser.parse(
            title = "Pidge Trip Completed",
            text = "Order #PDG-84923 completed.",
            config = pidgeConfig
        )
        assertEquals("PDG-84923", result.orderId)
        assertEquals(OrderStatus.DELIVERED_UNVERIFIED, result.status)
        assertFalse(result.payoutVerified)
        assertEquals(ParseOutcome.UNVERIFIED_NEEDS_INPUT, result.outcome)
    }

    @Test
    fun `pidge cancelled notification parses as CANCELLED with zero earnings`() {
        val result = NotificationParser.parse(
            title = "Pidge Order Cancelled",
            text = "Order #PDG-84921 has been cancelled by customer.",
            config = pidgeConfig
        )
        assertEquals("PDG-84921", result.orderId)
        assertEquals(OrderStatus.CANCELLED, result.status)
        assertFalse(result.payoutVerified)
        assertEquals(0.0, result.amount ?: -1.0, 0.01)
        assertEquals(ParseOutcome.CANCELLED_IGNORED, result.outcome)
    }

    @Test
    fun `otp message is ignored by privacy guard`() {
        val result = NotificationParser.parse(
            title = "Pidge Login Verification",
            text = "Your OTP for Order #PDG-1111 is 482910. Do not share.",
            config = pidgeConfig
        )
        assertNull(result.orderId)
        assertEquals(ParseOutcome.IGNORED_NON_ORDER, result.outcome)
    }

    @Test
    fun `swiggy multi-platform notification parses order id and payout`() {
        val result = NotificationParser.parse(
            title = "Swiggy Order Completed",
            text = "Order ID: SWG90812 delivered. Earning ₹64 credited.",
            config = swiggyConfig
        )
        assertEquals("SWG90812", result.orderId)
        assertEquals(OrderStatus.CONFIRMED, result.status)
        assertTrue(result.payoutVerified)
        assertEquals(64.0, result.amount ?: 0.0, 0.01)
    }

    @Test
    fun `virtual allocations never exceed payout and never reduce available balance`() {
        val rules = AllocationEngine.defaultRulesForUser("u1").map { rule ->
            if (rule.category == AllocationCategory.RENT.name) {
                rule.copy(mode = AllocationMode.FIXED_AMOUNT.name, value = 100.0)
            } else {
                rule
            }
        }
        val payout = ConfirmedPayoutEntity(
            id = 1L,
            userId = "u1",
            orderId = 10L,
            platformName = "Pidge",
            externalOrderId = "PDG-84921",
            amount = 500.0
        )
        val allocations = AllocationEngine.calculateAllocationsForPayout("u1", 1L, payout.amount, rules)
        assertTrue(allocations.sumOf { it.allocatedAmount } <= 500.0 + 0.01)

        val dashboard = LedgerCalculator.buildDashboard(
            orders = listOf(
                DeliveryOrderEntity(
                    id = 10L,
                    userId = "u1",
                    platformName = "Pidge",
                    externalOrderId = "PDG-84921",
                    status = OrderStatus.CONFIRMED.name,
                    reportedAmount = 500.0,
                    confirmedPayout = 500.0,
                    payoutVerified = true,
                    detectionSource = "AUTO_NOTIFICATION"
                )
            ),
            payouts = listOf(payout),
            expenses = listOf(ExpenseEntity(id = 1L, userId = "u1", title = "Petrol", category = "Fuel", amount = 120.0)),
            allocations = allocations,
            allocationRules = rules,
            bills = emptyList(),
            billPayments = emptyList(),
            debts = emptyList(),
            debtRepayments = emptyList()
        )
        // Available balance = 500 - 120 = 380 (virtual allocations do NOT reduce balance!)
        assertEquals(380.0, dashboard.availableBalance, 0.01)
    }

    @Test
    fun `debt forecast estimates positive payoff timeline from confirmed payouts`() {
        val now = System.currentTimeMillis()
        val forecast = DebtForecastEngine.calculateForecast(
            debts = listOf(
                DebtEntity(
                    id = 1L,
                    userId = "u1",
                    creditorName = "Bike EMI",
                    borrowedAmount = 10_000.0,
                    annualInterestRate = 12.0,
                    minimumMonthlyPayment = 1_500.0,
                    dueDayOfMonth = 5,
                    remainingBalance = 6_000.0
                )
            ),
            confirmedPayouts = listOf(
                ConfirmedPayoutEntity(
                    id = 1L,
                    userId = "u1",
                    orderId = 1L,
                    platformName = "Pidge",
                    externalOrderId = "PDG-101",
                    amount = 800.0,
                    confirmedAt = now - 86_400_000L
                )
            ),
            allocationRules = AllocationEngine.defaultRulesForUser("u1"),
            availableBalance = 800.0,
            nowMillis = now
        )
        assertNotNull(forecast.estimatedMonthsToDebtFree)
        assertTrue((forecast.estimatedMonthsToDebtFree ?: 0) in 1..24)
    }
}
