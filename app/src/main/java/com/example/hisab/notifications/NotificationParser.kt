package com.example.hisab.notifications

import com.example.hisab.model.OrderStatus
import com.example.hisab.model.ParseOutcome
import com.example.hisab.model.PlatformConfigEntity

data class ParsedNotificationResult(
    val platformName: String,
    val orderId: String?,
    val status: OrderStatus?,
    val amount: Double?,
    val payoutVerified: Boolean,
    val outcome: ParseOutcome,
    val reason: String
)

object NotificationParser {

    private val otpPrivacyGuardKeywords = listOf(
        "otp",
        "one time password",
        "one-time password",
        "verification code",
        "login code",
        "do not share this code",
        "passcode"
    )

    private val payoutConfirmKeywords = listOf(
        "payout",
        "earning",
        "earnings",
        "earned",
        "credited",
        "your pay",
        "trip pay",
        "delivery fee",
        "rider fee",
        "incentive",
        "settled",
        "you made"
    )

    fun parse(
        title: String,
        text: String,
        config: PlatformConfigEntity
    ): ParsedNotificationResult {
        val combined = "$title $text".trim()
        val lower = combined.lowercase()

        if (combined.isBlank()) {
            return ParsedNotificationResult(
                platformName = config.platformName,
                orderId = null,
                status = null,
                amount = null,
                payoutVerified = false,
                outcome = ParseOutcome.IGNORED_NON_ORDER,
                reason = "Empty notification content"
            )
        }

        if (otpPrivacyGuardKeywords.any { lower.contains(it) }) {
            return ParsedNotificationResult(
                platformName = config.platformName,
                orderId = null,
                status = null,
                amount = null,
                payoutVerified = false,
                outcome = ParseOutcome.IGNORED_NON_ORDER,
                reason = "Privacy guard: ignored OTP / login verification message"
            )
        }

        val orderId = extractOrderId(combined, config.orderIdRegex)
        if (orderId == null) {
            return ParsedNotificationResult(
                platformName = config.platformName,
                orderId = null,
                status = null,
                amount = null,
                payoutVerified = false,
                outcome = ParseOutcome.IGNORED_NON_ORDER,
                reason = "No matching order ID found using pattern"
            )
        }

        val cancelledKeywords = splitCsv(config.cancelledKeywordsCsv)
        val deliveredKeywords = splitCsv(config.deliveredKeywordsCsv)
        val pendingKeywords = splitCsv(config.pendingKeywordsCsv)
        val codKeywords = splitCsv(config.codOrNonPayoutKeywordsCsv)

        val isCancelled = cancelledKeywords.any { lower.contains(it) }
        val isDelivered = deliveredKeywords.any { lower.contains(it) }
        val isPending = pendingKeywords.any { lower.contains(it) }
        val rawAmount = extractAmount(combined, config.amountRegex)
        val hasCodOnlyMarker = codKeywords.any { lower.contains(it) }
        val hasExplicitPayoutKeyword = payoutConfirmKeywords.any { lower.contains(it) }

        if (isCancelled) {
            return ParsedNotificationResult(
                platformName = config.platformName,
                orderId = orderId,
                status = OrderStatus.CANCELLED,
                amount = 0.0,
                payoutVerified = false,
                outcome = ParseOutcome.CANCELLED_IGNORED,
                reason = "Order $orderId cancelled; excluded from completed earnings"
            )
        }

        if (isDelivered) {
            val isVerifiedPayout = rawAmount != null && rawAmount > 0.0 && (!hasCodOnlyMarker || hasExplicitPayoutKeyword)
            return if (isVerifiedPayout) {
                ParsedNotificationResult(
                    platformName = config.platformName,
                    orderId = orderId,
                    status = OrderStatus.CONFIRMED,
                    amount = rawAmount,
                    payoutVerified = true,
                    outcome = ParseOutcome.CREATED,
                    reason = "Delivered order $orderId with verified rider payout ₹${"%.2f".format(rawAmount)}"
                )
            } else {
                ParsedNotificationResult(
                    platformName = config.platformName,
                    orderId = orderId,
                    status = OrderStatus.DELIVERED_UNVERIFIED,
                    amount = 0.0,
                    payoutVerified = false,
                    outcome = ParseOutcome.UNVERIFIED_NEEDS_INPUT,
                    reason = if (hasCodOnlyMarker) {
                        "Order $orderId mentions COD/order value without rider payout; marked unverified"
                    } else {
                        "Delivered order $orderId missing rider payout amount; manual entry requested"
                    }
                )
            }
        }

        if (isPending || rawAmount != null) {
            val pendingStatus = if (lower.contains("picked") || lower.contains("transit") || lower.contains("out for")) {
                OrderStatus.PICKED_UP
            } else {
                OrderStatus.PENDING
            }
            val safeEstimatedAmount = if (rawAmount != null && (!hasCodOnlyMarker || hasExplicitPayoutKeyword)) {
                rawAmount
            } else {
                0.0
            }
            return ParsedNotificationResult(
                platformName = config.platformName,
                orderId = orderId,
                status = pendingStatus,
                amount = safeEstimatedAmount,
                payoutVerified = false,
                outcome = ParseOutcome.CREATED,
                reason = "Order $orderId tracked as ${pendingStatus.label} (pending earnings)"
            )
        }

        return ParsedNotificationResult(
            platformName = config.platformName,
            orderId = orderId,
            status = OrderStatus.PENDING,
            amount = 0.0,
            payoutVerified = false,
            outcome = ParseOutcome.UNVERIFIED_NEEDS_INPUT,
            reason = "Order $orderId detected without status/payout; awaiting update or manual check"
        )
    }

    private fun extractOrderId(text: String, pattern: String): String? {
        return try {
            val regex = Regex(pattern)
            val match = regex.find(text) ?: return null
            val groupVal = (1 until match.groupValues.size)
                .asSequence()
                .map { match.groupValues[it].trim() }
                .firstOrNull { it.isNotEmpty() }
            groupVal?.uppercase()
        } catch (_: Exception) {
            null
        }
    }

    private fun extractAmount(text: String, pattern: String): Double? {
        return try {
            val payoutSpecificRegex = Regex(
                "(?i)(?:payout|earning|earnings|earned|credited|your pay|trip pay|delivery fee|rider fee|incentive|settled|you made)[^0-9₹RsINR]{0,20}(?:₹|Rs\\.?|INR)\\s*([0-9]+(?:,[0-9]{2,3})*(?:\\.[0-9]{1,2})?)"
            )
            val payoutMatch = payoutSpecificRegex.find(text)
            if (payoutMatch != null) {
                val explicit = payoutMatch.groupValues.getOrNull(1)?.replace(",", "")?.trim()
                val parsed = explicit?.toDoubleOrNull()?.takeIf { it > 0.0 && it <= 100_000.0 }
                if (parsed != null) return parsed
            }
            val regex = Regex(pattern)
            val match = regex.find(text) ?: return null
            val raw = match.groupValues.getOrNull(1)?.replace(",", "")?.trim() ?: return null
            raw.toDoubleOrNull()?.takeIf { it > 0.0 && it <= 100_000.0 }
        } catch (_: Exception) {
            null
        }
    }

    private fun splitCsv(csv: String): List<String> =
        csv.split(",").map { it.trim().lowercase() }.filter { it.isNotEmpty() }
}
