package com.manjeetrajput.otamission.notification

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.manjeetrajput.otamission.OtaMissionApp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class TimerCompleteReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val pending = goAsync()
        val app = context.applicationContext as OtaMissionApp
        CoroutineScope(Dispatchers.IO).launch {
            try {
                app.repository.ensureSeeded()
                app.timerEngine.completeNow(autoCompleted = true)
            } finally {
                pending.finish()
            }
        }
    }
}
