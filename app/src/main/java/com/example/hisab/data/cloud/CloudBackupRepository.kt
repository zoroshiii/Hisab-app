package com.example.hisab.data.cloud

import android.content.Context
import androidx.annotation.Keep
import com.example.R
import com.example.hisab.data.db.HisabDao
import com.example.hisab.data.repo.HisabRepository
import com.example.hisab.model.AccountTier
import com.example.hisab.model.AllocationRuleEntity
import com.example.hisab.model.DailyFinancialDashboard
import com.example.hisab.model.DebtEntity
import com.example.hisab.model.DeliveryOrderEntity
import com.example.hisab.model.ExpenseEntity
import com.example.hisab.model.HouseholdBillEntity
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.util.UUID

@Keep
@IgnoreExtraProperties
data class CloudBackupSummary(
    val id: String = "",
    val userId: String = "",
    val label: String = "",
    val confirmedTotal: Double = 0.0,
    val availableBalance: Double = 0.0,
    val remainingDebt: Double = 0.0,
    val ordersCount: Int = 0,
    val billsCount: Int = 0,
    val debtsCount: Int = 0,
    val createdAt: Timestamp? = null
)

class CloudBackupRepository(
    private val db: FirebaseFirestore,
    private val dao: HisabDao,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context, dao: HisabDao) : this(
        db = FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        ),
        dao = dao
    )

    private fun requireUserId(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing cloud backup.")
    }

    suspend fun syncUserProfile(
        userId: String,
        displayName: String,
        email: String,
        isEmailVerified: Boolean
    ): Result<Unit> {
        val docPath = "users/$userId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user mismatch" }
            val safeName = displayName.ifBlank { "HISAB Rider" }.take(80)
            val safeEmail = email.ifBlank { "rider@hisab.app" }.take(160)
            val docRef = db.collection("users").document(uid)
            val existing = docRef.get().await()
            if (!existing.exists()) {
                val tier = if (safeEmail.equals(HisabRepository.FOUNDER_EMAIL, true) && isEmailVerified) {
                    AccountTier.FOUNDER.name
                } else {
                    AccountTier.FREE.name
                }
                val payload = mapOf(
                    "userId" to uid,
                    "displayName" to safeName,
                    "email" to safeEmail,
                    "accountTier" to tier,
                    "cloudBackupEnabled" to true,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.set(payload).await()
            } else {
                docRef.update(
                    mapOf(
                        "displayName" to safeName,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    fun observeCloudBackups(userId: String): Flow<List<CloudBackupSummary>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Cross-user backup query blocked" }
        val path = "users/$uid/backups"
        emitAll(
            db.collection("users").document(uid).collection("backups")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .snapshots()
                .map { snapshot ->
                    snapshot.documents.mapNotNull { doc ->
                        val data = doc.data ?: return@mapNotNull null
                        val orders = data["orders"] as? List<*> ?: emptyList<Any>()
                        val bills = data["bills"] as? List<*> ?: emptyList<Any>()
                        val debts = data["debts"] as? List<*> ?: emptyList<Any>()
                        CloudBackupSummary(
                            id = doc.id,
                            userId = data["userId"] as? String ?: uid,
                            label = data["label"] as? String ?: "Ledger Snapshot",
                            confirmedTotal = (data["confirmedTotal"] as? Number)?.toDouble() ?: 0.0,
                            availableBalance = (data["availableBalance"] as? Number)?.toDouble() ?: 0.0,
                            remainingDebt = (data["remainingDebt"] as? Number)?.toDouble() ?: 0.0,
                            ordersCount = orders.size,
                            billsCount = bills.size,
                            debtsCount = debts.size,
                            createdAt = doc.getTimestamp("createdAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        )
                    }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun uploadCloudBackup(
        userId: String,
        label: String,
        dashboard: DailyFinancialDashboard,
        orders: List<DeliveryOrderEntity>,
        bills: List<HouseholdBillEntity>,
        debts: List<DebtEntity>,
        expenses: List<ExpenseEntity>,
        rules: List<AllocationRuleEntity>
    ): Result<Unit> {
        val backupId = "bkp_${UUID.randomUUID().toString().replace("-", "").take(16)}"
        val docPath = "users/$userId/backups/$backupId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user mismatch" }

            // Privacy guarantee: NEVER upload rawNotificationTitle or rawNotificationText to cloud!
            val orderMaps = orders.take(500).map { o ->
                mapOf(
                    "platformName" to o.platformName,
                    "externalOrderId" to o.externalOrderId,
                    "status" to o.status,
                    "reportedAmount" to o.reportedAmount,
                    "confirmedPayout" to o.confirmedPayout,
                    "payoutVerified" to o.payoutVerified,
                    "detectionSource" to o.detectionSource,
                    "createdAt" to o.createdAt,
                    "updatedAt" to o.updatedAt
                )
            }
            val billMaps = bills.take(100).map { b ->
                mapOf(
                    "name" to b.name,
                    "category" to b.category,
                    "monthlyAmount" to b.monthlyAmount,
                    "dueDayOfMonth" to b.dueDayOfMonth,
                    "isRecurring" to b.isRecurring,
                    "reminderEnabled" to b.reminderEnabled,
                    "reminderDaysBefore" to b.reminderDaysBefore,
                    "paymentStatus" to b.paymentStatus,
                    "amountReserved" to b.amountReserved
                )
            }
            val debtMaps = debts.take(100).map { d ->
                mapOf(
                    "creditorName" to d.creditorName,
                    "borrowedAmount" to d.borrowedAmount,
                    "annualInterestRate" to d.annualInterestRate,
                    "minimumMonthlyPayment" to d.minimumMonthlyPayment,
                    "dueDayOfMonth" to d.dueDayOfMonth,
                    "totalRepaid" to d.totalRepaid,
                    "remainingBalance" to d.remainingBalance
                )
            }
            val expenseMaps = expenses.take(500).map { e ->
                mapOf(
                    "title" to e.title,
                    "category" to e.category,
                    "amount" to e.amount,
                    "note" to e.note,
                    "spentAt" to e.spentAt
                )
            }
            val ruleMaps = rules.take(25).map { r ->
                mapOf(
                    "category" to r.category,
                    "mode" to r.mode,
                    "value" to r.value,
                    "isEnabled" to r.isEnabled,
                    "priority" to r.priority
                )
            }

            val payload = mapOf(
                "userId" to uid,
                "label" to label.trim().ifBlank { "Manual Cloud Backup" }.take(120),
                "confirmedTotal" to dashboard.confirmedEarningsTotal.coerceAtLeast(0.0),
                "availableBalance" to dashboard.availableBalance,
                "remainingDebt" to dashboard.totalRemainingDebt.coerceAtLeast(0.0),
                "orders" to orderMaps,
                "bills" to billMaps,
                "debts" to debtMaps,
                "expenses" to expenseMaps,
                "allocationRules" to ruleMaps,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )

            db.collection("users").document(uid)
                .collection("backups").document(backupId)
                .set(payload)
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteCloudBackup(userId: String, backupId: String): Result<Unit> {
        val docPath = "users/$userId/backups/$backupId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user mismatch" }
            db.collection("users").document(uid)
                .collection("backups").document(backupId)
                .delete()
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    suspend fun restoreCloudBackup(userId: String, backupId: String): Result<Int> {
        val docPath = "users/$userId/backups/$backupId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user mismatch" }
            val doc = db.collection("users").document(uid)
                .collection("backups").document(backupId)
                .get()
                .await()
            if (!doc.exists()) return Result.failure(IllegalStateException("Backup not found"))
            val data = doc.data ?: return Result.failure(IllegalStateException("Empty backup"))

            var restoredItems = 0
            @Suppress("UNCHECKED_CAST")
            val orders = data["orders"] as? List<Map<String, Any?>> ?: emptyList()
            for (o in orders) {
                val platform = o["platformName"] as? String ?: continue
                val extId = o["externalOrderId"] as? String ?: continue
                val existing = dao.findOrderByExternalId(uid, platform, extId)
                if (existing == null) {
                    dao.insertOrder(
                        DeliveryOrderEntity(
                            userId = uid,
                            platformName = platform,
                            externalOrderId = extId,
                            status = o["status"] as? String ?: "PENDING",
                            reportedAmount = (o["reportedAmount"] as? Number)?.toDouble() ?: 0.0,
                            confirmedPayout = (o["confirmedPayout"] as? Number)?.toDouble() ?: 0.0,
                            payoutVerified = o["payoutVerified"] as? Boolean ?: false,
                            detectionSource = o["detectionSource"] as? String ?: "MANUAL",
                            createdAt = (o["createdAt"] as? Number)?.toLong() ?: System.currentTimeMillis(),
                            updatedAt = (o["updatedAt"] as? Number)?.toLong() ?: System.currentTimeMillis()
                        )
                    )
                    restoredItems++
                }
            }

            @Suppress("UNCHECKED_CAST")
            val bills = data["bills"] as? List<Map<String, Any?>> ?: emptyList()
            val existingBillNames = dao.getBillsSync(uid).map { it.name.lowercase() }.toSet()
            for (b in bills) {
                val name = b["name"] as? String ?: continue
                if (name.lowercase() !in existingBillNames) {
                    dao.insertBill(
                        HouseholdBillEntity(
                            userId = uid,
                            name = name,
                            category = b["category"] as? String ?: "RENT",
                            monthlyAmount = (b["monthlyAmount"] as? Number)?.toDouble() ?: 0.0,
                            dueDayOfMonth = (b["dueDayOfMonth"] as? Number)?.toInt() ?: 1,
                            isRecurring = b["isRecurring"] as? Boolean ?: true,
                            reminderEnabled = b["reminderEnabled"] as? Boolean ?: true,
                            reminderDaysBefore = (b["reminderDaysBefore"] as? Number)?.toInt() ?: 3,
                            paymentStatus = b["paymentStatus"] as? String ?: "UPCOMING",
                            amountReserved = (b["amountReserved"] as? Number)?.toDouble() ?: 0.0
                        )
                    )
                    restoredItems++
                }
            }

            @Suppress("UNCHECKED_CAST")
            val debts = data["debts"] as? List<Map<String, Any?>> ?: emptyList()
            val existingDebtCreditors = dao.getDebtsSync(uid).map { it.creditorName.lowercase() }.toSet()
            for (d in debts) {
                val creditor = d["creditorName"] as? String ?: continue
                if (creditor.lowercase() !in existingDebtCreditors) {
                    dao.insertDebt(
                        DebtEntity(
                            userId = uid,
                            creditorName = creditor,
                            borrowedAmount = (d["borrowedAmount"] as? Number)?.toDouble() ?: 0.0,
                            annualInterestRate = (d["annualInterestRate"] as? Number)?.toDouble() ?: 0.0,
                            minimumMonthlyPayment = (d["minimumMonthlyPayment"] as? Number)?.toDouble() ?: 0.0,
                            dueDayOfMonth = (d["dueDayOfMonth"] as? Number)?.toInt() ?: 1,
                            totalRepaid = (d["totalRepaid"] as? Number)?.toDouble() ?: 0.0,
                            remainingBalance = (d["remainingBalance"] as? Number)?.toDouble() ?: 0.0
                        )
                    )
                    restoredItems++
                }
            }

            Result.success(restoredItems)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, docPath)
            Result.failure(e)
        }
    }
}
