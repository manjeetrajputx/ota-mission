package com.manjeetrajput.otamission.notification

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.manjeetrajput.otamission.OtaMissionApp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class NotificationActionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val pending = goAsync()
        val app = context.applicationContext as OtaMissionApp
        val action = intent.action ?: run {
            pending.finish()
            return
        }

        CoroutineScope(Dispatchers.IO).launch {
            try {
                app.repository.ensureSeeded()
                when (action) {
                    NotificationHelper.ACTION_PAUSE_TIMER -> app.timerEngine.pause()
                    NotificationHelper.ACTION_RESUME_TIMER -> app.timerEngine.resume()
                    NotificationHelper.ACTION_RESET_TIMER -> app.timerEngine.reset()
                    NotificationHelper.ACTION_START_SESSION -> {
                        val sessionId = intent.getLongExtra(NotificationHelper.EXTRA_SESSION_ID, -1L)
                        if (sessionId > 0L) {
                            app.repository.getSessionById(sessionId)?.let { session ->
                                app.timerEngine.startCustom(
                                    sessionId = session.id,
                                    title = session.title,
                                    subjectName = session.subjectName,
                                    sessionType = session.sessionType,
                                    durationMinutes = session.durationMinutes,
                                    scheduledStartMinutes = session.startMinutes,
                                    scheduledEndMinutes = session.endMinutes
                                )
                            }
                        }
                    }
                }
            } finally {
                pending.finish()
            }
        }
    }
}
