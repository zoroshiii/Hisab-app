package com.example.hisab.domain

import com.example.hisab.model.AllocationCategory
import com.example.hisab.model.AllocationMode
import com.example.hisab.model.AllocationRuleEntity
import com.example.hisab.model.BudgetAllocationEntity
import kotlin.math.min
import kotlin.math.roundToInt

object AllocationEngine {

    fun defaultRulesForUser(userId: String): List<AllocationRuleEntity> {
        return AllocationCategory.entries.mapIndexed { index, category ->
            AllocationRuleEntity(
                userId = userId,
                category = category.name,
                mode = AllocationMode.PERCENTAGE.name,
                value = category.defaultPercent,
                isEnabled = true,
                priority = index
            )
        }
    }

    /**
     * Computes virtual budget reservations for a single confirmed payout.
     * Fixed-amount rules are reserved first in priority order, then percentage rules
     * are computed against the payout amount and capped so total virtual reservations
     * never exceed the confirmed payout.
     */
    fun calculateAllocationsForPayout(
        userId: String,
        payoutId: Long,
        payoutAmount: Double,
        rules: List<AllocationRuleEntity>
    ): List<BudgetAllocationEntity> {
        if (payoutAmount <= 0.0) return emptyList()

        val activeRules = rules.filter { it.isEnabled && it.value > 0.0 }.sortedBy { it.priority }
        val fixedRules = activeRules.filter { it.mode == AllocationMode.FIXED_AMOUNT.name }
        val percentRules = activeRules.filter { it.mode != AllocationMode.FIXED_AMOUNT.name }

        var remaining = payoutAmount
        val results = mutableListOf<BudgetAllocationEntity>()

        for (rule in fixedRules) {
            if (remaining <= 0.0) break
            val reserve = round2(min(rule.value, remaining))
            if (reserve > 0.0) {
                results += BudgetAllocationEntity(
                    userId = userId,
                    payoutId = payoutId,
                    category = rule.category,
                    allocatedAmount = reserve,
                    ruleSummary = "Fixed ₹${"%.0f".format(rule.value)} (virtual reserve)"
                )
                remaining = round2(remaining - reserve)
            }
        }

        val totalPercent = percentRules.sumOf { it.value }.coerceAtLeast(0.0)
        val scale = if (totalPercent > 100.0) 100.0 / totalPercent else 1.0

        for (rule in percentRules) {
            if (remaining <= 0.0) break
            val effectivePct = rule.value * scale
            val rawAmount = payoutAmount * (effectivePct / 100.0)
            val reserve = round2(min(rawAmount, remaining))
            if (reserve > 0.0) {
                results += BudgetAllocationEntity(
                    userId = userId,
                    payoutId = payoutId,
                    category = rule.category,
                    allocatedAmount = reserve,
                    ruleSummary = "${"%.1f".format(effectivePct)}% of ₹${"%.0f".format(payoutAmount)} (virtual reserve)"
                )
                remaining = round2(remaining - reserve)
            }
        }

        return results
    }

    private fun round2(value: Double): Double = (value * 100.0).roundToInt() / 100.0
}
