package com.manjeetrajput.otamission.notification

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.manjeetrajput.otamission.OtaMissionApp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class BootAndTimeChangeReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action ?: return
        val relevant = setOf(
            Intent.ACTION_BOOT_COMPLETED,
            Intent.ACTION_LOCKED_BOOT_COMPLETED,
            "android.intent.action.QUICKBOOT_POWERON",
            Intent.ACTION_MY_PACKAGE_REPLACED,
            Intent.ACTION_TIMEZONE_CHANGED,
            Intent.ACTION_TIME_CHANGED,
            Intent.ACTION_DATE_CHANGED
        )
        if (action !in relevant) return

        val userManager = context.getSystemService(Context.USER_SERVICE) as? android.os.UserManager
        if (userManager != null && !userManager.isUserUnlocked) return

        val pending = goAsync()
        val app = context.applicationContext as OtaMissionApp
        CoroutineScope(Dispatchers.IO).launch {
            try {
                app.repository.ensureSeeded()
                NotificationHelper.ensureChannels(context)
                app.timerEngine.restoreAndSyncState()
                app.repository.recordPlannedSessionsForDate()
                app.repository.recordMissedSessionsForToday()
                AlarmScheduler.rescheduleAll(context, app.repository)
            } finally {
                pending.finish()
            }
        }
    }
}
