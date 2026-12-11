package com.example.hisab.notifications

import android.app.Notification
import android.content.Context
import android.content.Intent
import android.provider.Settings
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import androidx.core.app.NotificationManagerCompat
import com.example.hisab.data.db.DatabaseProvider
import com.example.hisab.data.prefs.SecurityAndPrefsStore
import com.example.hisab.data.repo.HisabRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

class HisabNotificationListenerService : NotificationListenerService() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        val statusBarNotification = sbn ?: return
        val pkg = statusBarNotification.packageName ?: return

        // Privacy boundary: Never read notifications from our own app or system UI before checking enabled platforms.
        if (pkg == packageName || pkg == "android" || pkg == "com.android.systemui") return

        serviceScope.launch {
            try {
                val prefs = SecurityAndPrefsStore(applicationContext)
                val activeUserId = prefs.getActiveUserIdSync() ?: return@launch
                val dao = DatabaseProvider.getDatabase(applicationContext).hisabDao()
                val configs = dao.getPlatformConfigsSync(activeUserId)

                // Strictly match ONLY user-enabled delivery platform package names.
                // Unrelated apps (SMS, WhatsApp, banking, OTP apps) are ignored BEFORE reading title/text.
                val matchingConfig = configs.firstOrNull { config ->
                    config.autoDetectEnabled &&
                        config.packageNamesCsv
                            .split(",")
                            .map { it.trim().lowercase() }
                            .any { it.isNotEmpty() && it == pkg.lowercase() }
                } ?: return@launch

                val extras = statusBarNotification.notification?.extras ?: return@launch
                val title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString().orEmpty()
                val text = (extras.getCharSequence(Notification.EXTRA_BIG_TEXT)
                    ?: extras.getCharSequence(Notification.EXTRA_TEXT))?.toString().orEmpty()

                val repository = HisabRepository(dao, prefs)
                repository.processIncomingNotification(
                    userId = activeUserId,
                    packageName = pkg,
                    title = title,
                    text = text,
                    config = matchingConfig
                )
            } catch (_: Exception) {
                // Fail safely without crashing listener service
            }
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        serviceScope.cancel()
    }

    companion object {
        fun isNotificationAccessEnabled(context: Context): Boolean {
            return NotificationManagerCompat.getEnabledListenerPackages(context)
                .contains(context.packageName)
        }

        fun openNotificationListenerSettingsIntent(): Intent {
            return Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
        }
    }
}
