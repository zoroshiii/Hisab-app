package com.example.hisab.notifications

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.hisab.model.BillPaymentStatus
import com.example.hisab.model.HouseholdBillEntity
import java.util.Calendar

object BillReminderHelper {
    private const val CHANNEL_ID = "hisab_bill_reminders"
    private const val CHANNEL_NAME = "Household Bill Reminders"

    fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            val channel = NotificationChannel(
                CHANNEL_ID,
                CHANNEL_NAME,
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = "Reminders before monthly household bills are due"
            }
            manager.createNotificationChannel(channel)
        }
    }

    fun hasNotificationPermission(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    fun daysUntilDue(dueDayOfMonth: Int, nowMillis: Long = System.currentTimeMillis()): Int {
        val cal = Calendar.getInstance().apply { timeInMillis = nowMillis }
        val today = cal.get(Calendar.DAY_OF_MONTH)
        val maxDayThisMonth = cal.getActualMaximum(Calendar.DAY_OF_MONTH)
        val clampedDue = dueDayOfMonth.coerceIn(1, maxDayThisMonth)
        return if (clampedDue >= today) {
            clampedDue - today
        } else {
            (maxDayThisMonth - today) + clampedDue
        }
    }

    fun postDueRemindersIfNeeded(
        context: Context,
        bills: List<HouseholdBillEntity>,
        remindersEnabled: Boolean,
        onMarkNotified: (HouseholdBillEntity, Long) -> Unit
    ) {
        if (!remindersEnabled || !hasNotificationPermission(context)) return
        ensureChannel(context)

        val todayEpochDay = System.currentTimeMillis() / 86_400_000L
        val manager = NotificationManagerCompat.from(context)

        bills.forEach { bill ->
            if (!bill.reminderEnabled || bill.paymentStatus == BillPaymentStatus.PAID.name) return@forEach
            val daysLeft = daysUntilDue(bill.dueDayOfMonth)
            if (daysLeft <= bill.reminderDaysBefore && bill.lastReminderSentDayEpoch != todayEpochDay) {
                val dueLabel = if (daysLeft == 0) "due today" else "due in $daysLeft day(s)"
                val reserveInfo = if (bill.remainingToReserve > 0) {
                    "₹${"%.0f".format(bill.remainingToReserve)} left to reserve."
                } else {
                    "Full ₹${"%.0f".format(bill.monthlyAmount)} reserved."
                }
                val notification = NotificationCompat.Builder(context, CHANNEL_ID)
                    .setSmallIcon(android.R.drawable.ic_dialog_info)
                    .setContentTitle("${bill.name} ($dueLabel)")
                    .setContentText("Monthly ₹${"%.0f".format(bill.monthlyAmount)} • $reserveInfo")
                    .setPriority(NotificationCompat.PRIORITY_DEFAULT)
                    .setAutoCancel(true)
                    .build()
                try {
                    manager.notify(10_000 + bill.id.toInt(), notification)
                    onMarkNotified(bill, todayEpochDay)
                } catch (_: SecurityException) {
                    // Permission revoked dynamically
                }
            }
        }
    }
}
