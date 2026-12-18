package com.example.scheduler

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.example.data.SettingsRepository
import com.example.data.Weekday
import com.example.service.AutoSendCoordinator
import java.util.Calendar
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class AlarmReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent?) {
        val pendingResult = goAsync()
        val appContext = context.applicationContext

        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                val repository = SettingsRepository(appContext)
                val settings = repository.getSettings()

                // Schedule the next allowed day immediately
                AlarmScheduler.rescheduleFromSettings(appContext, settings, repository)

                if (!settings.isEnabled) {
                    return@launch
                }

                val todayWeekday =
                    Weekday.fromCalendarDay(Calendar.getInstance().get(Calendar.DAY_OF_WEEK))
                if (todayWeekday == null || todayWeekday !in settings.enabledDays) {
                    return@launch
                }

                AutoSendCoordinator.startAutoSend(
                    context = appContext,
                    phoneNumber = settings.phoneNumber,
                    messageText = settings.messageText,
                    targetPackage = settings.targetPackage,
                    wakeScreen = true,
                )
            } finally {
                pendingResult.finish()
            }
        }
    }
}
