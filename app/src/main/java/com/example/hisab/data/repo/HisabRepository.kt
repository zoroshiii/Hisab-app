package com.example.hisab.data.repo

import com.example.hisab.data.db.HisabDao
import com.example.hisab.data.prefs.SecurityAndPrefsStore
import com.example.hisab.domain.AllocationEngine
import com.example.hisab.domain.BackupManager
import com.example.hisab.model.AccountTier
import com.example.hisab.model.AllocationCategory
import com.example.hisab.model.AllocationRuleEntity
import com.example.hisab.model.BillPaymentEntity
import com.example.hisab.model.BillPaymentStatus
import com.example.hisab.model.BudgetAllocationEntity
import com.example.hisab.model.ConfirmedPayoutEntity
import com.example.hisab.model.CorrectionLogEntity
import com.example.hisab.model.DebtEntity
import com.example.hisab.model.DebtRepaymentEntity
import com.example.hisab.model.DefaultPlatformCatalog
import com.example.hisab.model.DeliveryOrderEntity
import com.example.hisab.model.DetectionSource
import com.example.hisab.model.ExpenseEntity
import com.example.hisab.model.HouseholdBillEntity
import com.example.hisab.model.NotificationLogEntity
import com.example.hisab.model.OrderStatus
import com.example.hisab.model.ParseOutcome
import com.example.hisab.model.PlatformConfigEntity
import com.example.hisab.model.UserEntity
import com.example.hisab.notifications.NotificationParser
import com.example.hisab.notifications.ParsedNotificationResult
import kotlinx.coroutines.flow.Flow
import java.security.MessageDigest
import java.util.UUID

class HisabRepository(
    private val dao: HisabDao,
    private val prefs: SecurityAndPrefsStore
) {
    fun observeUser(userId: String): Flow<UserEntity?> = dao.observeUser(userId)
    fun observePlatformConfigs(userId: String): Flow<List<PlatformConfigEntity>> = dao.observePlatformConfigs(userId)
    fun observeOrders(userId: String): Flow<List<DeliveryOrderEntity>> = dao.observeOrders(userId)
    fun observeConfirmedPayouts(userId: String): Flow<List<ConfirmedPayoutEntity>> = dao.observeConfirmedPayouts(userId)
    fun observeNotificationLogs(userId: String): Flow<List<NotificationLogEntity>> = dao.observeNotificationLogs(userId)
    fun observeAllocationRules(userId: String): Flow<List<AllocationRuleEntity>> = dao.observeAllocationRules(userId)
    fun observeBudgetAllocations(userId: String): Flow<List<BudgetAllocationEntity>> = dao.observeBudgetAllocations(userId)
    fun observeBills(userId: String): Flow<List<HouseholdBillEntity>> = dao.observeBills(userId)
    fun observeBillPayments(userId: String): Flow<List<BillPaymentEntity>> = dao.observeBillPayments(userId)
    fun observeDebts(userId: String): Flow<List<DebtEntity>> = dao.observeDebts(userId)
    fun observeDebtRepayments(userId: String): Flow<List<DebtRepaymentEntity>> = dao.observeDebtRepayments(userId)
    fun observeExpenses(userId: String): Flow<List<ExpenseEntity>> = dao.observeExpenses(userId)
    fun observeCorrectionLogs(userId: String): Flow<List<CorrectionLogEntity>> = dao.observeCorrectionLogs(userId)

    suspend fun registerUser(
        name: String,
        email: String,
        password: String,
        isFounder: Boolean = false
    ): Result<UserEntity> {
        val cleanEmail = email.trim().lowercase()
        val cleanName = name.trim()
        if (cleanName.length < 2) return Result.failure(IllegalArgumentException("Enter your name"))
        if (!cleanEmail.contains("@")) return Result.failure(IllegalArgumentException("Enter a valid email"))
        if (password.length < 6) return Result.failure(IllegalArgumentException("Password must be at least 6 characters"))

        val existing = dao.getUserByEmail(cleanEmail)
        if (existing != null) {
            return Result.failure(IllegalStateException("Account already exists for this email"))
        }

        val salt = SecurityAndPrefsStore.generateSaltHex()
        val hash = SecurityAndPrefsStore.hashSecret(password, salt)
        val tier = if (isFounder || cleanEmail == FOUNDER_EMAIL) {
            AccountTier.FOUNDER.name
        } else {
            AccountTier.FREE.name
        }
        val user = UserEntity(
            id = UUID.randomUUID().toString(),
            name = cleanName,
            email = cleanEmail,
            passwordHash = hash,
            passwordSalt = salt,
            accountTier = tier
        )
        dao.insertUser(user)
        ensureUserSeeded(user.id)
        prefs.setActiveUserId(user.id)
        return Result.success(user)
    }

    suspend fun loginUser(email: String, password: String): Result<UserEntity> {
        val cleanEmail = email.trim().lowercase()
        val user = dao.getUserByEmail(cleanEmail)
            ?: return Result.failure(IllegalArgumentException("No account found for $cleanEmail"))
        val candidateHash = SecurityAndPrefsStore.hashSecret(password, user.passwordSalt)
        if (!MessageDigest.isEqual(user.passwordHash.toByteArray(), candidateHash.toByteArray())) {
            return Result.failure(IllegalArgumentException("Incorrect password"))
        }
        ensureUserSeeded(user.id)
        prefs.setActiveUserId(user.id)
        return Result.success(user)
    }

    suspend fun logout() {
        prefs.setActiveUserId(null)
    }

    suspend fun ensureUserSeeded(userId: String) {
        if (dao.getPlatformConfigsSync(userId).isEmpty()) {
            dao.insertPlatformConfigs(DefaultPlatformCatalog.defaultsForUser(userId))
        }
        if (dao.getAllocationRulesSync(userId).isEmpty()) {
            dao.insertAllocationRules(AllocationEngine.defaultRulesForUser(userId))
        }
    }

    suspend fun processIncomingNotification(
        userId: String,
        packageName: String,
        title: String,
        text: String,
        config: PlatformConfigEntity
    ): ParsedNotificationResult {
        val parsed = NotificationParser.parse(title, text, config)
        val now = System.currentTimeMillis()

        if (parsed.orderId == null || parsed.status == null) {
            dao.insertNotificationLog(
                NotificationLogEntity(
                    userId = userId,
                    packageName = packageName,
                    platformName = config.platformName,
                    extractedOrderId = parsed.orderId,
                    extractedStatus = parsed.status?.name,
                    extractedAmount = parsed.amount,
                    outcome = parsed.outcome.name,
                    message = parsed.reason,
                    rawTitle = title.take(160),
                    rawText = text.take(400),
                    receivedAt = now
                )
            )
            return parsed
        }

        val existing = dao.findOrderByExternalId(userId, config.platformName, parsed.orderId)
        if (existing == null) {
            val amount = parsed.amount ?: 0.0
            val newOrder = DeliveryOrderEntity(
                userId = userId,
                platformName = config.platformName,
                externalOrderId = parsed.orderId,
                status = parsed.status.name,
                reportedAmount = if (parsed.status == OrderStatus.CANCELLED) 0.0 else amount,
                confirmedPayout = if (parsed.status == OrderStatus.CONFIRMED && parsed.payoutVerified) amount else 0.0,
                payoutVerified = parsed.payoutVerified,
                detectionSource = DetectionSource.AUTO_NOTIFICATION.name,
                rawNotificationTitle = title.take(160),
                rawNotificationText = text.take(400),
                createdAt = now,
                updatedAt = now
            )
            val insertedId = dao.insertOrder(newOrder)
            if (insertedId > 0L && parsed.status == OrderStatus.CONFIRMED && parsed.payoutVerified && amount > 0.0) {
                confirmPayoutAndAllocate(userId, newOrder.copy(id = insertedId), amount)
            }
            dao.insertNotificationLog(
                NotificationLogEntity(
                    userId = userId,
                    packageName = packageName,
                    platformName = config.platformName,
                    extractedOrderId = parsed.orderId,
                    extractedStatus = parsed.status.name,
                    extractedAmount = parsed.amount,
                    outcome = parsed.outcome.name,
                    message = parsed.reason,
                    rawTitle = title.take(160),
                    rawText = text.take(400),
                    receivedAt = now
                )
            )
            return parsed
        }

        // Existing order found — prevent duplicates and update status cleanly
        val sameStatus = existing.status == parsed.status.name
        val sameAmount = parsed.amount == null || parsed.amount == existing.confirmedPayout || parsed.amount == existing.reportedAmount
        if (sameStatus && sameAmount) {
            dao.insertNotificationLog(
                NotificationLogEntity(
                    userId = userId,
                    packageName = packageName,
                    platformName = config.platformName,
                    extractedOrderId = parsed.orderId,
                    extractedStatus = parsed.status.name,
                    extractedAmount = parsed.amount,
                    outcome = ParseOutcome.DUPLICATE_SKIPPED.name,
                    message = "Duplicate notification ignored for ${parsed.orderId}",
                    rawTitle = title.take(160),
                    rawText = text.take(400),
                    receivedAt = now
                )
            )
            return parsed.copy(outcome = ParseOutcome.DUPLICATE_SKIPPED, reason = "Duplicate skipped for ${parsed.orderId}")
        }

        if (existing.isManuallyCorrected && parsed.status != OrderStatus.CANCELLED) {
            dao.insertNotificationLog(
                NotificationLogEntity(
                    userId = userId,
                    packageName = packageName,
                    platformName = config.platformName,
                    extractedOrderId = parsed.orderId,
                    extractedStatus = parsed.status.name,
                    extractedAmount = parsed.amount,
                    outcome = ParseOutcome.DUPLICATE_SKIPPED.name,
                    message = "Preserved manual correction for ${parsed.orderId}",
                    rawTitle = title.take(160),
                    rawText = text.take(400),
                    receivedAt = now
                )
            )
            return parsed
        }

        val incomingAmount = parsed.amount ?: 0.0
        val nextConfirmedPayout = when {
            parsed.status == OrderStatus.CANCELLED -> 0.0
            parsed.status == OrderStatus.CONFIRMED && parsed.payoutVerified -> incomingAmount
            else -> existing.confirmedPayout
        }
        val nextReportedAmount = when {
            parsed.status == OrderStatus.CANCELLED -> 0.0
            incomingAmount > 0.0 -> incomingAmount
            else -> existing.reportedAmount
        }
        val updated = existing.copy(
            status = parsed.status.name,
            reportedAmount = nextReportedAmount,
            confirmedPayout = nextConfirmedPayout,
            payoutVerified = if (parsed.status == OrderStatus.CANCELLED) false else (existing.payoutVerified || parsed.payoutVerified),
            rawNotificationTitle = title.take(160),
            rawNotificationText = text.take(400),
            updatedAt = now
        )
        dao.updateOrder(updated)

        if (parsed.status == OrderStatus.CANCELLED) {
            removePayoutAndAllocationsForOrder(existing.id)
        } else if (parsed.status == OrderStatus.CONFIRMED && parsed.payoutVerified && incomingAmount > 0.0) {
            confirmPayoutAndAllocate(userId, updated, incomingAmount)
        }

        val outcome = if (parsed.status == OrderStatus.CANCELLED) ParseOutcome.CANCELLED_IGNORED else ParseOutcome.UPDATED
        dao.insertNotificationLog(
            NotificationLogEntity(
                userId = userId,
                packageName = packageName,
                platformName = config.platformName,
                extractedOrderId = parsed.orderId,
                extractedStatus = parsed.status.name,
                extractedAmount = parsed.amount,
                outcome = outcome.name,
                message = "Updated ${parsed.orderId} -> ${parsed.status.label}",
                rawTitle = title.take(160),
                rawText = text.take(400),
                receivedAt = now
            )
        )
        return parsed.copy(outcome = outcome)
    }

    suspend fun addManualOrder(
        userId: String,
        platformName: String,
        externalOrderId: String,
        status: OrderStatus,
        amount: Double,
        notes: String
    ): Result<Unit> {
        val cleanId = externalOrderId.trim().uppercase()
        if (cleanId.isBlank()) return Result.failure(IllegalArgumentException("Order ID is required"))
        if (amount < 0.0) return Result.failure(IllegalArgumentException("Amount cannot be negative"))

        val existing = dao.findOrderByExternalId(userId, platformName, cleanId)
        if (existing != null) {
            return Result.failure(IllegalStateException("Order $cleanId already exists for $platformName"))
        }

        val now = System.currentTimeMillis()
        val isVerified = status == OrderStatus.CONFIRMED && amount > 0.0
        val order = DeliveryOrderEntity(
            userId = userId,
            platformName = platformName,
            externalOrderId = cleanId,
            status = status.name,
            reportedAmount = if (status == OrderStatus.CANCELLED) 0.0 else amount,
            confirmedPayout = if (isVerified) amount else 0.0,
            payoutVerified = isVerified,
            detectionSource = DetectionSource.MANUAL.name,
            notes = notes.trim(),
            createdAt = now,
            updatedAt = now
        )
        val id = dao.insertOrder(order)
        if (id > 0L && isVerified) {
            confirmPayoutAndAllocate(userId, order.copy(id = id), amount)
        }
        return Result.success(Unit)
    }

    suspend fun verifyOrCorrectOrder(
        userId: String,
        order: DeliveryOrderEntity,
        newStatus: OrderStatus,
        newAmount: Double,
        reason: String
    ): Result<Unit> {
        if (newAmount < 0.0) return Result.failure(IllegalArgumentException("Amount cannot be negative"))
        val now = System.currentTimeMillis()
        val isVerified = newStatus == OrderStatus.CONFIRMED && newAmount > 0.0
        val updated = order.copy(
            status = newStatus.name,
            reportedAmount = if (newStatus == OrderStatus.CANCELLED) 0.0 else newAmount,
            confirmedPayout = if (isVerified) newAmount else 0.0,
            payoutVerified = isVerified,
            isManuallyCorrected = true,
            updatedAt = now
        )
        dao.updateOrder(updated)

        dao.insertCorrectionLog(
            CorrectionLogEntity(
                userId = userId,
                entityType = "ORDER",
                entityId = order.id,
                summary = "${order.platformName} #${order.externalOrderId}",
                previousValue = "${order.status} / ₹${"%.2f".format(order.confirmedPayout.takeIf { it > 0 } ?: order.reportedAmount)}",
                newValue = "${newStatus.name} / ₹${"%.2f".format(newAmount)}",
                reason = reason.ifBlank { "Manual correction" }
            )
        )

        if (isVerified) {
            confirmPayoutAndAllocate(userId, updated, newAmount)
        } else {
            removePayoutAndAllocationsForOrder(order.id)
        }
        return Result.success(Unit)
    }

    private suspend fun confirmPayoutAndAllocate(
        userId: String,
        order: DeliveryOrderEntity,
        payoutAmount: Double
    ) {
        val existingPayout = dao.getConfirmedPayoutByOrderId(order.id)
        val payoutId = if (existingPayout == null) {
            val createdId = dao.insertConfirmedPayout(
                ConfirmedPayoutEntity(
                    userId = userId,
                    orderId = order.id,
                    platformName = order.platformName,
                    externalOrderId = order.externalOrderId,
                    amount = payoutAmount
                )
            )
            if (createdId <= 0L) return
            createdId
        } else {
            dao.updateConfirmedPayout(existingPayout.copy(amount = payoutAmount))
            dao.deleteBudgetAllocationsForPayout(existingPayout.id)
            existingPayout.id
        }

        val rules = dao.getAllocationRulesSync(userId)
        val allocations = AllocationEngine.calculateAllocationsForPayout(
            userId = userId,
            payoutId = payoutId,
            payoutAmount = payoutAmount,
            rules = rules
        )
        if (allocations.isNotEmpty()) {
            dao.insertBudgetAllocations(allocations)
            applyVirtualReservationsToBills(userId, allocations)
        }
    }

    private suspend fun removePayoutAndAllocationsForOrder(orderId: Long) {
        val existingPayout = dao.getConfirmedPayoutByOrderId(orderId) ?: return
        dao.deleteBudgetAllocationsForPayout(existingPayout.id)
        dao.deleteConfirmedPayoutByOrderId(orderId)
    }

    private suspend fun applyVirtualReservationsToBills(
        userId: String,
        allocations: List<BudgetAllocationEntity>
    ) {
        val bills = dao.getBillsSync(userId).filter { it.paymentStatus != BillPaymentStatus.PAID.name }
        if (bills.isEmpty()) return

        for (allocation in allocations) {
            var remainingPool = allocation.allocatedAmount
            val matchingBills = bills.filter { it.category == allocation.category }
            for (bill in matchingBills) {
                if (remainingPool <= 0.0) break
                val needed = bill.remainingToReserve
                if (needed > 0.0) {
                    val addReserve = minOf(needed, remainingPool)
                    dao.updateBill(bill.copy(amountReserved = bill.amountReserved + addReserve))
                    remainingPool -= addReserve
                }
            }
        }
    }

    suspend fun updatePlatformConfig(config: PlatformConfigEntity) {
        dao.upsertPlatformConfig(config)
    }

    suspend fun addCustomPlatform(
        userId: String,
        platformName: String,
        packageName: String,
        orderIdRegex: String,
        amountRegex: String
    ): Result<Unit> {
        val cleanName = platformName.trim()
        if (cleanName.isBlank()) return Result.failure(IllegalArgumentException("Platform name is required"))
        val defaultTemplate = DefaultPlatformCatalog.defaultsForUser(userId).first()
        dao.upsertPlatformConfig(
            defaultTemplate.copy(
                id = 0,
                platformName = cleanName,
                packageNamesCsv = packageName.trim(),
                autoDetectEnabled = packageName.trim().isNotEmpty(),
                supportsAutoNotification = packageName.trim().isNotEmpty(),
                isCustom = true,
                orderIdRegex = orderIdRegex.ifBlank { defaultTemplate.orderIdRegex },
                amountRegex = amountRegex.ifBlank { defaultTemplate.amountRegex }
            )
        )
        return Result.success(Unit)
    }

    suspend fun clearNotificationLogs(userId: String) = dao.clearNotificationLogs(userId)

    suspend fun updateAllocationRule(rule: AllocationRuleEntity) = dao.updateAllocationRule(rule)

    suspend fun addOrUpdateBill(bill: HouseholdBillEntity): Result<Unit> {
        if (bill.name.isBlank()) return Result.failure(IllegalArgumentException("Bill name is required"))
        if (bill.monthlyAmount <= 0.0) return Result.failure(IllegalArgumentException("Monthly amount must be > ₹0"))
        if (bill.id == 0L) dao.insertBill(bill) else dao.updateBill(bill)
        return Result.success(Unit)
    }

    suspend fun deleteBill(billId: Long) = dao.deleteBill(billId)

    suspend fun recordBillPayment(
        userId: String,
        bill: HouseholdBillEntity,
        amount: Double,
        note: String
    ): Result<Unit> {
        if (amount <= 0.0) return Result.failure(IllegalArgumentException("Payment amount must be > ₹0"))
        val now = System.currentTimeMillis()
        dao.insertBillPayment(
            BillPaymentEntity(
                userId = userId,
                billId = bill.id,
                billName = bill.name,
                amount = amount,
                paidAt = now,
                note = note.trim()
            )
        )
        val newReserved = (bill.amountReserved - amount).coerceAtLeast(0.0)
        dao.updateBill(
            bill.copy(
                paymentStatus = BillPaymentStatus.PAID.name,
                amountReserved = newReserved,
                lastPaidAt = now
            )
        )
        return Result.success(Unit)
    }

    suspend fun startNewCycleForBill(bill: HouseholdBillEntity) {
        dao.updateBill(bill.copy(paymentStatus = BillPaymentStatus.UPCOMING.name))
    }

    suspend fun markBillReminderSent(bill: HouseholdBillEntity, dayEpoch: Long) {
        dao.updateBill(bill.copy(lastReminderSentDayEpoch = dayEpoch))
    }

    suspend fun addDebt(
        userId: String,
        creditorName: String,
        borrowedAmount: Double,
        interestRate: Double,
        minPayment: Double,
        dueDay: Int,
        notes: String
    ): Result<Unit> {
        if (creditorName.isBlank()) return Result.failure(IllegalArgumentException("Creditor name is required"))
        if (borrowedAmount <= 0.0) return Result.failure(IllegalArgumentException("Borrowed amount must be > ₹0"))
        dao.insertDebt(
            DebtEntity(
                userId = userId,
                creditorName = creditorName.trim(),
                borrowedAmount = borrowedAmount,
                annualInterestRate = interestRate.coerceAtLeast(0.0),
                minimumMonthlyPayment = minPayment.coerceAtLeast(0.0),
                dueDayOfMonth = dueDay.coerceIn(1, 31),
                totalRepaid = 0.0,
                remainingBalance = borrowedAmount,
                notes = notes.trim()
            )
        )
        return Result.success(Unit)
    }

    suspend fun deleteDebt(debtId: Long) = dao.deleteDebt(debtId)

    suspend fun recordDebtRepayment(
        userId: String,
        debt: DebtEntity,
        amount: Double,
        note: String
    ): Result<Unit> {
        if (amount <= 0.0) return Result.failure(IllegalArgumentException("Repayment amount must be > ₹0"))
        val now = System.currentTimeMillis()
        dao.insertDebtRepayment(
            DebtRepaymentEntity(
                userId = userId,
                debtId = debt.id,
                creditorName = debt.creditorName,
                amount = amount,
                paidAt = now,
                note = note.trim()
            )
        )
        dao.updateDebt(
            debt.copy(
                totalRepaid = debt.totalRepaid + amount,
                remainingBalance = (debt.remainingBalance - amount).coerceAtLeast(0.0)
            )
        )
        return Result.success(Unit)
    }

    suspend fun addExpense(
        userId: String,
        title: String,
        category: String,
        amount: Double,
        note: String
    ): Result<Unit> {
        if (title.isBlank()) return Result.failure(IllegalArgumentException("Expense title is required"))
        if (amount <= 0.0) return Result.failure(IllegalArgumentException("Amount must be > ₹0"))
        dao.insertExpense(
            ExpenseEntity(
                userId = userId,
                title = title.trim(),
                category = category,
                amount = amount,
                note = note.trim()
            )
        )
        return Result.success(Unit)
    }

    suspend fun deleteExpense(userId: String, expense: ExpenseEntity) {
        dao.deleteExpense(expense.id)
        dao.insertCorrectionLog(
            CorrectionLogEntity(
                userId = userId,
                entityType = "EXPENSE",
                entityId = expense.id,
                summary = "Removed expense: ${expense.title}",
                previousValue = "₹${"%.2f".format(expense.amount)}",
                newValue = "Deleted",
                reason = "User removed expense entry"
            )
        )
    }

    suspend fun updateUserCategoryTag(category: AllocationCategory) = category

    suspend fun exportBackupJson(userId: String): String =
        BackupManager.exportUserSnapshotJson(dao, userId)

    companion object {
        const val FOUNDER_EMAIL = "abhigyro360@gmail.com"
    }
}
