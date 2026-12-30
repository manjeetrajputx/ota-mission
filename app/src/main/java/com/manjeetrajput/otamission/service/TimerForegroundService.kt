package com.manjeetrajput.otamission.service

import android.app.Service
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import com.manjeetrajput.otamission.OtaMissionApp
import com.manjeetrajput.otamission.data.model.TimerStatus
import com.manjeetrajput.otamission.notification.NotificationHelper
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

class TimerForegroundService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val app = application as OtaMissionApp
        serviceScope.launch {
            val state = app.repository.getTimerState()
            if (state.status != TimerStatus.RUNNING && state.status != TimerStatus.PAUSED) {
                stopForeground(STOP_FOREGROUND_REMOVE)
                stopSelf()
                return@launch
            }
            val now = System.currentTimeMillis()
            val notif = NotificationHelper.buildTimerNotification(
                context = this@TimerForegroundService,
                title = state.sessionTitle.ifBlank { "Study Session" },
                subjectName = state.subjectName.ifBlank { "CDS OTA Prep" },
                sessionType = state.sessionType,
                isRunning = state.status == TimerStatus.RUNNING,
                targetEndMillis = state.targetEndMillis,
                remainingMillis = state.remainingMillisAt(now)
            )
            runCatching {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                    startForeground(
                        NotificationHelper.NOTIF_ID_TIMER_FOREGROUND,
                        notif,
                        ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
                    )
                } else {
                    startForeground(NotificationHelper.NOTIF_ID_TIMER_FOREGROUND, notif)
                }
            }
        }
        return START_STICKY
    }

    override fun onDestroy() {
        serviceScope.cancel()
        super.onDestroy()
    }

    companion object {
        const val ACTION_SYNC = "com.manjeetrajput.otamission.service.ACTION_SYNC"
    }
}
