package com.example.hisab.data.db

import androidx.room.Database
import androidx.room.RoomDatabase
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

@Database(
    entities = [
        UserEntity::class,
        PlatformConfigEntity::class,
        DeliveryOrderEntity::class,
        ConfirmedPayoutEntity::class,
        NotificationLogEntity::class,
        AllocationRuleEntity::class,
        BudgetAllocationEntity::class,
        HouseholdBillEntity::class,
        BillPaymentEntity::class,
        DebtEntity::class,
        DebtRepaymentEntity::class,
        ExpenseEntity::class,
        CorrectionLogEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class HisabDatabase : RoomDatabase() {
    abstract fun hisabDao(): HisabDao
}
