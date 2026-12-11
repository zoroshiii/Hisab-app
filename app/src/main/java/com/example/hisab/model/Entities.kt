package com.example.hisab.model

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "users",
    indices = [Index(value = ["email"], unique = true)]
)
data class UserEntity(
    @PrimaryKey val id: String,
    val name: String,
    val email: String,
    val passwordHash: String,
    val passwordSalt: String,
    val accountTier: String = AccountTier.FREE.name,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "platform_configs",
    indices = [Index(value = ["userId", "platformName"], unique = true)]
)
data class PlatformConfigEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val userId: String,
    val platformName: String,
    val packageNamesCsv: String,
    val autoDetectEnabled: Boolean,
    val supportsAutoNotification: Boolean,
    val isCustom: Boolean = false,
    val orderIdRegex: String,
    val amountRegex: String,
    val deliveredKeywordsCsv: String,
    val cancelledKeywordsCsv: String,
    val pendingKeywordsCsv: String,
    val codOrNonPayoutKeywordsCsv: String
)

@Entity(
    tableName = "delivery_orders",
    indices = [
        Index(value = ["userId", "platformName", "externalOrderId"], unique = true),
        Index(value = ["userId", "updatedAt"])
    ]
)
data class DeliveryOrderEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val userId: String,
    val platformName: String,
    val externalOrderId: String,
    val status: String,
    val reportedAmount: Double,
    val confirmedPayout: Double,
    val payoutVerified: Boolean,
    val detectionSource: String,
    val isManuallyCorrected: Boolean = false,
    val notes: String = "",
    val rawNotificationTitle: String = "",
    val rawNotificationText: String = "",
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "confirmed_payouts",
    foreignKeys = [
        ForeignKey(
            entity = DeliveryOrderEntity::class,
            parentColumns = ["id"],
            childColumns = ["orderId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index(value = ["orderId"], unique = true),
        Index(value = ["userId", "confirmedAt"])
    ]
)
data class ConfirmedPayoutEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val userId: String,
    val orderId: Long,
    val platformName: String,
    val externalOrderId: String,
    val amount: Double,
    val confirmedAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "notification_logs",
    indices = [Index(value = ["userId", "receivedAt"])]
)
data class NotificationLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val userId: String,
    val packageName: String,
    val platformName: String,
    val extractedOrderId: String?,
    val extractedStatus: String?,
    val extractedAmount: Double?,
    val outcome: String,
    val message: String,
    val rawTitle: String,
    val rawText: String,
    val receivedAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "allocation_rules",
    indices = [Index(value = ["userId", "category"], unique = true)]
)
data class AllocationRuleEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val userId: String,
    val category: String,
    val mode: String = AllocationMode.PERCENTAGE.name,
    val value: Double,
    val isEnabled: Boolean = true,
    val priority: Int = 0
)

@Entity(
    tableName = "budget_allocations",
    foreignKeys = [
        ForeignKey(
            entity = ConfirmedPayoutEntity::class,
            parentColumns = ["id"],
            childColumns = ["payoutId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index(value = ["payoutId"]),
        Index(value = ["userId", "category"])
    ]
)
data class BudgetAllocationEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val userId: String,
    val payoutId: Long,
    val category: String,
    val allocatedAmount: Double,
    val ruleSummary: String,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "household_bills",
    indices = [Index(value = ["userId", "dueDayOfMonth"])]
)
data class HouseholdBillEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val userId: String,
    val name: String,
    val category: String,
    val monthlyAmount: Double,
    val dueDayOfMonth: Int,
    val isRecurring: Boolean = true,
    val reminderEnabled: Boolean = true,
    val reminderDaysBefore: Int = 3,
    val paymentStatus: String = BillPaymentStatus.UPCOMING.name,
    val amountReserved: Double = 0.0,
    val lastPaidAt: Long? = null,
    val lastReminderSentDayEpoch: Long = -1L,
    val createdAt: Long = System.currentTimeMillis()
) {
    val remainingToReserve: Double
        get() = (monthlyAmount - amountReserved).coerceAtLeast(0.0)
}

@Entity(
    tableName = "bill_payments",
    foreignKeys = [
        ForeignKey(
            entity = HouseholdBillEntity::class,
            parentColumns = ["id"],
            childColumns = ["billId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["billId"]), Index(value = ["userId", "paidAt"])]
)
data class BillPaymentEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val userId: String,
    val billId: Long,
    val billName: String,
    val amount: Double,
    val paidAt: Long = System.currentTimeMillis(),
    val note: String = ""
)

@Entity(
    tableName = "debts",
    indices = [Index(value = ["userId", "dueDayOfMonth"])]
)
data class DebtEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val userId: String,
    val creditorName: String,
    val borrowedAmount: Double,
    val annualInterestRate: Double,
    val minimumMonthlyPayment: Double,
    val dueDayOfMonth: Int,
    val totalRepaid: Double = 0.0,
    val remainingBalance: Double = borrowedAmount,
    val notes: String = "",
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "debt_repayments",
    foreignKeys = [
        ForeignKey(
            entity = DebtEntity::class,
            parentColumns = ["id"],
            childColumns = ["debtId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["debtId"]), Index(value = ["userId", "paidAt"])]
)
data class DebtRepaymentEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val userId: String,
    val debtId: Long,
    val creditorName: String,
    val amount: Double,
    val paidAt: Long = System.currentTimeMillis(),
    val note: String = ""
)

@Entity(
    tableName = "expenses",
    indices = [Index(value = ["userId", "spentAt"])]
)
data class ExpenseEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val userId: String,
    val title: String,
    val category: String,
    val amount: Double,
    val note: String = "",
    val spentAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "correction_logs",
    indices = [Index(value = ["userId", "createdAt"])]
)
data class CorrectionLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val userId: String,
    val entityType: String,
    val entityId: Long,
    val summary: String,
    val previousValue: String,
    val newValue: String,
    val reason: String,
    val createdAt: Long = System.currentTimeMillis()
)
