package com.example.hisab.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.example.hisab.model.AllocationRuleEntity
import com.example.hisab.model.BillPaymentEntity
import com.example.hisab.model.BudgetAllocationEntity
import com.example.hisab.model.ConfirmedPayoutEntity
import com.example.hisab.model.CorrectionLogEntity
import com.example.hisab.model.DebtEntity
import com.example.hisab.model.DebtRepaymentEntity
import com.example.hisab.model.DeliveryOrderEntity
import com.example.hisab.model.ExpenseEntity
import com.example.hisab.model.HouseholdBillEntity
import com.example.hisab.model.NotificationLogEntity
import com.example.hisab.model.PlatformConfigEntity
import com.example.hisab.model.UserEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface HisabDao {
    // Users
    @Query("SELECT * FROM users WHERE email = :email LIMIT 1")
    suspend fun getUserByEmail(email: String): UserEntity?

    @Query("SELECT * FROM users WHERE id = :userId LIMIT 1")
    fun observeUser(userId: String): Flow<UserEntity?>

    @Query("SELECT * FROM users WHERE id = :userId LIMIT 1")
    suspend fun getUserById(userId: String): UserEntity?

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertUser(user: UserEntity)

    @Update
    suspend fun updateUser(user: UserEntity)

    // Platform Configs
    @Query("SELECT * FROM platform_configs WHERE userId = :userId ORDER BY isCustom ASC, id ASC")
    fun observePlatformConfigs(userId: String): Flow<List<PlatformConfigEntity>>

    @Query("SELECT * FROM platform_configs WHERE userId = :userId")
    suspend fun getPlatformConfigsSync(userId: String): List<PlatformConfigEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPlatformConfigs(configs: List<PlatformConfigEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertPlatformConfig(config: PlatformConfigEntity): Long

    // Delivery Orders
    @Query("SELECT * FROM delivery_orders WHERE userId = :userId ORDER BY updatedAt DESC")
    fun observeOrders(userId: String): Flow<List<DeliveryOrderEntity>>

    @Query("SELECT * FROM delivery_orders WHERE userId = :userId ORDER BY updatedAt DESC")
    suspend fun getOrdersSync(userId: String): List<DeliveryOrderEntity>

    @Query("SELECT * FROM delivery_orders WHERE userId = :userId AND platformName = :platformName AND externalOrderId = :externalOrderId LIMIT 1")
    suspend fun findOrderByExternalId(userId: String, platformName: String, externalOrderId: String): DeliveryOrderEntity?

    @Query("SELECT * FROM delivery_orders WHERE id = :orderId LIMIT 1")
    suspend fun getOrderById(orderId: Long): DeliveryOrderEntity?

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertOrder(order: DeliveryOrderEntity): Long

    @Update
    suspend fun updateOrder(order: DeliveryOrderEntity)

    // Confirmed Payouts
    @Query("SELECT * FROM confirmed_payouts WHERE userId = :userId ORDER BY confirmedAt DESC")
    fun observeConfirmedPayouts(userId: String): Flow<List<ConfirmedPayoutEntity>>

    @Query("SELECT * FROM confirmed_payouts WHERE userId = :userId ORDER BY confirmedAt DESC")
    suspend fun getConfirmedPayoutsSync(userId: String): List<ConfirmedPayoutEntity>

    @Query("SELECT * FROM confirmed_payouts WHERE orderId = :orderId LIMIT 1")
    suspend fun getConfirmedPayoutByOrderId(orderId: Long): ConfirmedPayoutEntity?

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertConfirmedPayout(payout: ConfirmedPayoutEntity): Long

    @Update
    suspend fun updateConfirmedPayout(payout: ConfirmedPayoutEntity)

    @Query("DELETE FROM confirmed_payouts WHERE orderId = :orderId")
    suspend fun deleteConfirmedPayoutByOrderId(orderId: Long)

    // Notification Logs
    @Query("SELECT * FROM notification_logs WHERE userId = :userId ORDER BY receivedAt DESC LIMIT 200")
    fun observeNotificationLogs(userId: String): Flow<List<NotificationLogEntity>>

    @Insert
    suspend fun insertNotificationLog(log: NotificationLogEntity): Long

    @Query("DELETE FROM notification_logs WHERE userId = :userId")
    suspend fun clearNotificationLogs(userId: String)

    // Allocation Rules & Virtual Reservations
    @Query("SELECT * FROM allocation_rules WHERE userId = :userId ORDER BY priority ASC, id ASC")
    fun observeAllocationRules(userId: String): Flow<List<AllocationRuleEntity>>

    @Query("SELECT * FROM allocation_rules WHERE userId = :userId ORDER BY priority ASC, id ASC")
    suspend fun getAllocationRulesSync(userId: String): List<AllocationRuleEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAllocationRules(rules: List<AllocationRuleEntity>)

    @Update
    suspend fun updateAllocationRule(rule: AllocationRuleEntity)

    @Query("SELECT * FROM budget_allocations WHERE userId = :userId ORDER BY createdAt DESC")
    fun observeBudgetAllocations(userId: String): Flow<List<BudgetAllocationEntity>>

    @Query("SELECT * FROM budget_allocations WHERE userId = :userId ORDER BY createdAt DESC")
    suspend fun getBudgetAllocationsSync(userId: String): List<BudgetAllocationEntity>

    @Insert
    suspend fun insertBudgetAllocations(allocations: List<BudgetAllocationEntity>)

    @Query("DELETE FROM budget_allocations WHERE payoutId = :payoutId")
    suspend fun deleteBudgetAllocationsForPayout(payoutId: Long)

    // Household Bills & Payments
    @Query("SELECT * FROM household_bills WHERE userId = :userId ORDER BY dueDayOfMonth ASC, id ASC")
    fun observeBills(userId: String): Flow<List<HouseholdBillEntity>>

    @Query("SELECT * FROM household_bills WHERE userId = :userId ORDER BY dueDayOfMonth ASC")
    suspend fun getBillsSync(userId: String): List<HouseholdBillEntity>

    @Query("SELECT * FROM household_bills WHERE id = :billId LIMIT 1")
    suspend fun getBillById(billId: Long): HouseholdBillEntity?

    @Insert
    suspend fun insertBill(bill: HouseholdBillEntity): Long

    @Update
    suspend fun updateBill(bill: HouseholdBillEntity)

    @Query("DELETE FROM household_bills WHERE id = :billId")
    suspend fun deleteBill(billId: Long)

    @Query("SELECT * FROM bill_payments WHERE userId = :userId ORDER BY paidAt DESC")
    fun observeBillPayments(userId: String): Flow<List<BillPaymentEntity>>

    @Query("SELECT * FROM bill_payments WHERE userId = :userId ORDER BY paidAt DESC")
    suspend fun getBillPaymentsSync(userId: String): List<BillPaymentEntity>

    @Insert
    suspend fun insertBillPayment(payment: BillPaymentEntity): Long

    // Debts & Repayments
    @Query("SELECT * FROM debts WHERE userId = :userId ORDER BY remainingBalance DESC, dueDayOfMonth ASC")
    fun observeDebts(userId: String): Flow<List<DebtEntity>>

    @Query("SELECT * FROM debts WHERE userId = :userId ORDER BY remainingBalance DESC")
    suspend fun getDebtsSync(userId: String): List<DebtEntity>

    @Query("SELECT * FROM debts WHERE id = :debtId LIMIT 1")
    suspend fun getDebtById(debtId: Long): DebtEntity?

    @Insert
    suspend fun insertDebt(debt: DebtEntity): Long

    @Update
    suspend fun updateDebt(debt: DebtEntity)

    @Query("DELETE FROM debts WHERE id = :debtId")
    suspend fun deleteDebt(debtId: Long)

    @Query("SELECT * FROM debt_repayments WHERE userId = :userId ORDER BY paidAt DESC")
    fun observeDebtRepayments(userId: String): Flow<List<DebtRepaymentEntity>>

    @Query("SELECT * FROM debt_repayments WHERE userId = :userId ORDER BY paidAt DESC")
    suspend fun getDebtRepaymentsSync(userId: String): List<DebtRepaymentEntity>

    @Insert
    suspend fun insertDebtRepayment(repayment: DebtRepaymentEntity): Long

    // Expenses
    @Query("SELECT * FROM expenses WHERE userId = :userId ORDER BY spentAt DESC")
    fun observeExpenses(userId: String): Flow<List<ExpenseEntity>>

    @Query("SELECT * FROM expenses WHERE userId = :userId ORDER BY spentAt DESC")
    suspend fun getExpensesSync(userId: String): List<ExpenseEntity>

    @Insert
    suspend fun insertExpense(expense: ExpenseEntity): Long

    @Query("DELETE FROM expenses WHERE id = :expenseId")
    suspend fun deleteExpense(expenseId: Long)

    // Correction Logs
    @Query("SELECT * FROM correction_logs WHERE userId = :userId ORDER BY createdAt DESC LIMIT 200")
    fun observeCorrectionLogs(userId: String): Flow<List<CorrectionLogEntity>>

    @Query("SELECT * FROM correction_logs WHERE userId = :userId ORDER BY createdAt DESC")
    suspend fun getCorrectionLogsSync(userId: String): List<CorrectionLogEntity>

    @Insert
    suspend fun insertCorrectionLog(log: CorrectionLogEntity): Long
}
