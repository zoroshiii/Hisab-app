package com.example.hisab.ui.viewmodel

import android.app.Application
import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.hisab.data.cloud.CloudBackupRepository
import com.example.hisab.data.cloud.CloudBackupSummary
import com.example.hisab.data.db.DatabaseProvider
import com.example.hisab.data.db.HisabDao
import com.example.hisab.data.prefs.SecurityAndPrefsStore
import com.example.hisab.data.repo.HisabRepository
import com.example.hisab.domain.LedgerCalculator
import com.example.hisab.model.AccountTier
import com.example.hisab.model.AllocationRuleEntity
import com.example.hisab.model.BillPaymentEntity
import com.example.hisab.model.BudgetAllocationEntity
import com.example.hisab.model.CategoryAllocationSummary
import com.example.hisab.model.ConfirmedPayoutEntity
import com.example.hisab.model.CorrectionLogEntity
import com.example.hisab.model.DailyFinancialDashboard
import com.example.hisab.model.DebtEntity
import com.example.hisab.model.DebtRepaymentEntity
import com.example.hisab.model.DeliveryOrderEntity
import com.example.hisab.model.ExpenseEntity
import com.example.hisab.model.HouseholdBillEntity
import com.example.hisab.model.LedgerTransaction
import com.example.hisab.model.NotificationLogEntity
import com.example.hisab.model.OrderStatus
import com.example.hisab.model.PlatformConfigEntity
import com.example.hisab.model.UserEntity
import com.example.hisab.notifications.BillReminderHelper
import com.example.hisab.notifications.HisabNotificationListenerService
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class HisabUiState(
    val user: UserEntity? = null,
    val dashboard: DailyFinancialDashboard = DailyFinancialDashboard(),
    val orders: List<DeliveryOrderEntity> = emptyList(),
    val platformConfigs: List<PlatformConfigEntity> = emptyList(),
    val notificationLogs: List<NotificationLogEntity> = emptyList(),
    val allocationRules: List<AllocationRuleEntity> = emptyList(),
    val categorySummaries: List<CategoryAllocationSummary> = emptyList(),
    val bills: List<HouseholdBillEntity> = emptyList(),
    val billPayments: List<BillPaymentEntity> = emptyList(),
    val debts: List<DebtEntity> = emptyList(),
    val debtRepayments: List<DebtRepaymentEntity> = emptyList(),
    val expenses: List<ExpenseEntity> = emptyList(),
    val ledgerTransactions: List<LedgerTransaction> = emptyList(),
    val correctionLogs: List<CorrectionLogEntity> = emptyList(),
    val cloudBackups: List<CloudBackupSummary> = emptyList(),
    val cloudError: String? = null,
    val notificationAccessEnabled: Boolean = false
)

class HisabViewModel(
    private val appContext: Context,
    private val dao: HisabDao,
    private val prefs: SecurityAndPrefsStore,
    private val repository: HisabRepository,
    private val cloudRepo: CloudBackupRepository,
    val currentUserId: String,
    private val userDisplayName: String,
    private val userEmail: String,
    private val isEmailVerified: Boolean
) : ViewModel() {

    val pinEnabled: StateFlow<Boolean> = prefs.pinEnabledFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), false)

    val biometricEnabled: StateFlow<Boolean> = prefs.biometricEnabledFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), false)

    val billRemindersEnabled: StateFlow<Boolean> = prefs.billRemindersEnabledFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), true)

    val darkTheme: StateFlow<Boolean> = prefs.darkThemeFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), true)

    private val _isUnlocked = MutableStateFlow(false)
    val isUnlocked: StateFlow<Boolean> = _isUnlocked.asStateFlow()

    private val _notificationAccessEnabled = MutableStateFlow(
        HisabNotificationListenerService.isNotificationAccessEnabled(appContext)
    )

    private val _snackbarMessage = MutableStateFlow<String?>(null)
    val snackbarMessage: StateFlow<String?> = _snackbarMessage.asStateFlow()

    private val _cloudError = MutableStateFlow<String?>(null)

    private val cloudBackupsFlow: Flow<List<CloudBackupSummary>> = cloudRepo.observeCloudBackups(currentUserId)
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val root = firestoreError ?: error
            _cloudError.value = root.message ?: "Cloud backup sync unavailable"
            emit(emptyList())
        }

    val uiState: StateFlow<HisabUiState> = buildWorkspaceFlow()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = HisabUiState(notificationAccessEnabled = _notificationAccessEnabled.value)
        )

    init {
        viewModelScope.launch {
            ensureLocalUserProvisioned()
            prefs.setActiveUserId(currentUserId)
            cloudRepo.syncUserProfile(
                userId = currentUserId,
                displayName = userDisplayName,
                email = userEmail,
                isEmailVerified = isEmailVerified
            )
        }
    }

    private suspend fun ensureLocalUserProvisioned() {
        val existing = dao.getUserById(currentUserId)
        if (existing == null) {
            val tier = if (userEmail.equals(HisabRepository.FOUNDER_EMAIL, ignoreCase = true) && isEmailVerified) {
                AccountTier.FOUNDER.name
            } else {
                AccountTier.FREE.name
            }
            dao.insertUser(
                UserEntity(
                    id = currentUserId,
                    name = userDisplayName.ifBlank { "HISAB Rider" },
                    email = userEmail.ifBlank { "rider@hisab.app" },
                    passwordHash = "google_auth",
                    passwordSalt = "google_auth",
                    accountTier = tier
                )
            )
        }
        repository.ensureUserSeeded(currentUserId)
    }

    private fun buildWorkspaceFlow(): Flow<HisabUiState> {
        val coreFlow = combine(
            repository.observeUser(currentUserId),
            repository.observeOrders(currentUserId),
            repository.observeConfirmedPayouts(currentUserId),
            repository.observeExpenses(currentUserId),
            repository.observeBudgetAllocations(currentUserId)
        ) { user, orders, payouts, expenses, allocations ->
            CoreBundle(user, orders, payouts, expenses, allocations)
        }

        val planningFlow = combine(
            repository.observeAllocationRules(currentUserId),
            repository.observeBills(currentUserId),
            repository.observeBillPayments(currentUserId),
            repository.observeDebts(currentUserId),
            repository.observeDebtRepayments(currentUserId)
        ) { rules, bills, billPayments, debts, debtRepayments ->
            PlanningBundle(rules, bills, billPayments, debts, debtRepayments)
        }

        val metaFlow = combine(
            repository.observePlatformConfigs(currentUserId),
            repository.observeNotificationLogs(currentUserId),
            repository.observeCorrectionLogs(currentUserId),
            _notificationAccessEnabled,
            cloudBackupsFlow,
            _cloudError
        ) { values ->
            @Suppress("UNCHECKED_CAST")
            MetaBundle(
                configs = values[0] as List<PlatformConfigEntity>,
                logs = values[1] as List<NotificationLogEntity>,
                corrections = values[2] as List<CorrectionLogEntity>,
                accessEnabled = values[3] as Boolean,
                cloudBackups = values[4] as List<CloudBackupSummary>,
                cloudError = values[5] as String?
            )
        }

        return combine(coreFlow, planningFlow, metaFlow) { core, planning, meta ->
            val dashboard = LedgerCalculator.buildDashboard(
                orders = core.orders,
                payouts = core.payouts,
                expenses = core.expenses,
                allocations = core.allocations,
                allocationRules = planning.rules,
                bills = planning.bills,
                billPayments = planning.billPayments,
                debts = planning.debts,
                debtRepayments = planning.debtRepayments
            )
            val summaries = LedgerCalculator.buildCategorySummaries(planning.rules, core.allocations)
            val ledger = LedgerCalculator.buildUnifiedLedger(
                payouts = core.payouts,
                expenses = core.expenses,
                billPayments = planning.billPayments,
                debtRepayments = planning.debtRepayments,
                allocations = core.allocations
            )

            BillReminderHelper.postDueRemindersIfNeeded(
                context = appContext,
                bills = planning.bills,
                remindersEnabled = billRemindersEnabled.value
            ) { bill, dayEpoch ->
                viewModelScope.launch { repository.markBillReminderSent(bill, dayEpoch) }
            }

            HisabUiState(
                user = core.user,
                dashboard = dashboard,
                orders = core.orders,
                platformConfigs = meta.configs,
                notificationLogs = meta.logs,
                allocationRules = planning.rules,
                categorySummaries = summaries,
                bills = planning.bills,
                billPayments = planning.billPayments,
                debts = planning.debts,
                debtRepayments = planning.debtRepayments,
                expenses = core.expenses,
                ledgerTransactions = ledger,
                correctionLogs = meta.corrections,
                cloudBackups = meta.cloudBackups,
                cloudError = meta.cloudError,
                notificationAccessEnabled = meta.accessEnabled
            )
        }
    }

    fun refreshNotificationAccess() {
        _notificationAccessEnabled.value =
            HisabNotificationListenerService.isNotificationAccessEnabled(appContext)
    }

    fun clearSnackbar() {
        _snackbarMessage.value = null
    }

    fun unlockWithBiometric() {
        _isUnlocked.value = true
    }

    fun verifyPinAndUnlock(pin: String, onError: (String) -> Unit) {
        viewModelScope.launch {
            if (prefs.verifyPin(pin)) {
                _isUnlocked.value = true
            } else {
                onError("Incorrect PIN")
            }
        }
    }

    fun setPin(pin: String) {
        viewModelScope.launch {
            if (pin.length < 4) {
                _snackbarMessage.value = "PIN must be 4–6 digits"
                return@launch
            }
            prefs.setPin(pin)
            _isUnlocked.value = true
            _snackbarMessage.value = "App PIN lock enabled"
        }
    }

    fun disablePin() {
        viewModelScope.launch {
            prefs.disablePin()
            _snackbarMessage.value = "PIN lock disabled"
        }
    }

    fun setBiometricEnabled(enabled: Boolean) {
        viewModelScope.launch {
            prefs.setBiometricEnabled(enabled)
            _snackbarMessage.value = if (enabled) "Biometric unlock enabled" else "Biometric unlock disabled"
        }
    }

    fun setBillRemindersEnabled(enabled: Boolean) {
        viewModelScope.launch { prefs.setBillRemindersEnabled(enabled) }
    }

    fun setDarkTheme(dark: Boolean) {
        viewModelScope.launch { prefs.setDarkTheme(dark) }
    }

    fun addManualOrder(
        platformName: String,
        externalOrderId: String,
        status: OrderStatus,
        amount: Double,
        notes: String
    ) {
        viewModelScope.launch {
            repository.addManualOrder(currentUserId, platformName, externalOrderId, status, amount, notes)
                .onSuccess { _snackbarMessage.value = "Saved $platformName order #$externalOrderId" }
                .onFailure { _snackbarMessage.value = it.message ?: "Failed to save order" }
        }
    }

    fun verifyOrCorrectOrder(
        order: DeliveryOrderEntity,
        status: OrderStatus,
        amount: Double,
        reason: String
    ) {
        viewModelScope.launch {
            repository.verifyOrCorrectOrder(currentUserId, order, status, amount, reason)
                .onSuccess { _snackbarMessage.value = "Updated #${order.externalOrderId}" }
                .onFailure { _snackbarMessage.value = it.message ?: "Failed to update order" }
        }
    }

    fun testSampleNotification(platformName: String, title: String, text: String) {
        val config = uiState.value.platformConfigs.firstOrNull { it.platformName == platformName } ?: return
        viewModelScope.launch {
            val result = repository.processIncomingNotification(
                userId = currentUserId,
                packageName = config.packageNamesCsv.split(",").firstOrNull()?.trim().orEmpty().ifEmpty { "sample.test" },
                title = title,
                text = text,
                config = config
            )
            _snackbarMessage.value = result.reason
        }
    }

    fun updatePlatformConfig(config: PlatformConfigEntity) {
        viewModelScope.launch {
            repository.updatePlatformConfig(config)
            _snackbarMessage.value = "Updated ${config.platformName} rules"
        }
    }

    fun addCustomPlatform(name: String, packageName: String, orderRegex: String, amountRegex: String) {
        viewModelScope.launch {
            repository.addCustomPlatform(currentUserId, name, packageName, orderRegex, amountRegex)
                .onSuccess { _snackbarMessage.value = "Added custom platform $name" }
                .onFailure { _snackbarMessage.value = it.message }
        }
    }

    fun clearNotificationLogs() {
        viewModelScope.launch {
            repository.clearNotificationLogs(currentUserId)
            _snackbarMessage.value = "Notification logs cleared"
        }
    }

    fun updateAllocationRule(rule: AllocationRuleEntity) {
        viewModelScope.launch {
            repository.updateAllocationRule(rule)
            _snackbarMessage.value = "Allocation rule updated"
        }
    }

    fun saveBill(bill: HouseholdBillEntity) {
        viewModelScope.launch {
            repository.addOrUpdateBill(bill)
                .onSuccess { _snackbarMessage.value = "Saved bill: ${bill.name}" }
                .onFailure { _snackbarMessage.value = it.message }
        }
    }

    fun deleteBill(billId: Long) {
        viewModelScope.launch {
            repository.deleteBill(billId)
            _snackbarMessage.value = "Bill deleted"
        }
    }

    fun recordBillPayment(bill: HouseholdBillEntity, amount: Double, note: String) {
        viewModelScope.launch {
            repository.recordBillPayment(currentUserId, bill, amount, note)
                .onSuccess { _snackbarMessage.value = "Recorded ₹${"%.0f".format(amount)} payment for ${bill.name}" }
                .onFailure { _snackbarMessage.value = it.message }
        }
    }

    fun startNewBillCycle(bill: HouseholdBillEntity) {
        viewModelScope.launch {
            repository.startNewCycleForBill(bill)
            _snackbarMessage.value = "Started new cycle for ${bill.name}"
        }
    }

    fun addDebt(
        creditorName: String,
        borrowedAmount: Double,
        interestRate: Double,
        minPayment: Double,
        dueDay: Int,
        notes: String
    ) {
        viewModelScope.launch {
            repository.addDebt(currentUserId, creditorName, borrowedAmount, interestRate, minPayment, dueDay, notes)
                .onSuccess { _snackbarMessage.value = "Added debt: $creditorName" }
                .onFailure { _snackbarMessage.value = it.message }
        }
    }

    fun deleteDebt(debtId: Long) {
        viewModelScope.launch {
            repository.deleteDebt(debtId)
            _snackbarMessage.value = "Debt removed"
        }
    }

    fun recordDebtRepayment(debt: DebtEntity, amount: Double, note: String) {
        viewModelScope.launch {
            repository.recordDebtRepayment(currentUserId, debt, amount, note)
                .onSuccess { _snackbarMessage.value = "Paid ₹${"%.0f".format(amount)} toward ${debt.creditorName}" }
                .onFailure { _snackbarMessage.value = it.message }
        }
    }

    fun addExpense(title: String, category: String, amount: Double, note: String) {
        viewModelScope.launch {
            repository.addExpense(currentUserId, title, category, amount, note)
                .onSuccess { _snackbarMessage.value = "Logged expense ₹${"%.0f".format(amount)}" }
                .onFailure { _snackbarMessage.value = it.message }
        }
    }

    fun deleteExpense(expense: ExpenseEntity) {
        viewModelScope.launch {
            repository.deleteExpense(currentUserId, expense)
            _snackbarMessage.value = "Expense removed (logged to audit)"
        }
    }

    fun uploadCloudBackup(label: String) {
        val state = uiState.value
        viewModelScope.launch {
            _cloudError.value = null
            cloudRepo.uploadCloudBackup(
                userId = currentUserId,
                label = label,
                dashboard = state.dashboard,
                orders = state.orders,
                bills = state.bills,
                debts = state.debts,
                expenses = state.expenses,
                rules = state.allocationRules
            )
                .onSuccess { _snackbarMessage.value = "Cloud backup saved (raw notifications excluded)" }
                .onFailure { _snackbarMessage.value = it.message ?: "Cloud backup failed" }
        }
    }

    fun restoreCloudBackup(backupId: String) {
        viewModelScope.launch {
            cloudRepo.restoreCloudBackup(currentUserId, backupId)
                .onSuccess { count -> _snackbarMessage.value = "Restored $count records from cloud backup" }
                .onFailure { _snackbarMessage.value = it.message ?: "Restore failed" }
        }
    }

    fun deleteCloudBackup(backupId: String) {
        viewModelScope.launch {
            cloudRepo.deleteCloudBackup(currentUserId, backupId)
                .onSuccess { _snackbarMessage.value = "Cloud backup deleted" }
                .onFailure { _snackbarMessage.value = it.message ?: "Delete failed" }
        }
    }

    suspend fun exportBackupJson(): String = repository.exportBackupJson(currentUserId)

    private data class CoreBundle(
        val user: UserEntity?,
        val orders: List<DeliveryOrderEntity>,
        val payouts: List<ConfirmedPayoutEntity>,
        val expenses: List<ExpenseEntity>,
        val allocations: List<BudgetAllocationEntity>
    )

    private data class PlanningBundle(
        val rules: List<AllocationRuleEntity>,
        val bills: List<HouseholdBillEntity>,
        val billPayments: List<BillPaymentEntity>,
        val debts: List<DebtEntity>,
        val debtRepayments: List<DebtRepaymentEntity>
    )

    private data class MetaBundle(
        val configs: List<PlatformConfigEntity>,
        val logs: List<NotificationLogEntity>,
        val corrections: List<CorrectionLogEntity>,
        val accessEnabled: Boolean,
        val cloudBackups: List<CloudBackupSummary>,
        val cloudError: String?
    )

    companion object {
        fun create(
            application: Application,
            uid: String,
            displayName: String,
            email: String,
            isEmailVerified: Boolean
        ): HisabViewModel {
            val dao = DatabaseProvider.getDatabase(application).hisabDao()
            val prefs = SecurityAndPrefsStore(application)
            val repo = HisabRepository(dao, prefs)
            val cloudRepo = CloudBackupRepository(application, dao)
            return HisabViewModel(
                appContext = application,
                dao = dao,
                prefs = prefs,
                repository = repo,
                cloudRepo = cloudRepo,
                currentUserId = uid,
                userDisplayName = displayName,
                userEmail = email,
                isEmailVerified = isEmailVerified
            )
        }
    }
}
