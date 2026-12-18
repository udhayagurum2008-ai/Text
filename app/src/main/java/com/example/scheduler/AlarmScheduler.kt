package com.example.scheduler

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import com.example.data.DailyThumbSettings
import com.example.data.SettingsRepository
import com.example.permissions.PermissionChecker
import com.example.whatsapp.WhatsAppIntents

object AlarmScheduler {

    private const val ALARM_REQUEST_CODE = 1001

    suspend fun rescheduleFromSettings(
        context: Context,
        settings: DailyThumbSettings,
        repository: SettingsRepository = SettingsRepository(context),
    ): Long? {
        val nextMillis = scheduleNextAlarm(context, settings)
        repository.updateNextScheduledMillis(nextMillis ?: 0L)
        return nextMillis
    }

    fun scheduleNextAlarm(context: Context, settings: DailyThumbSettings): Long? {
        val appContext = context.applicationContext
        cancelAlarm(appContext)

        if (!settings.isEnabled ||
            settings.enabledDays.isEmpty() ||
            !WhatsAppIntents.isValidPhoneNumber(settings.phoneNumber) ||
            settings.messageText.isBlank()
        ) {
            return null
        }

        val triggerAtMillis =
            ScheduleCalculator.calculateNextTriggerMillis(
                nowMillis = System.currentTimeMillis(),
                hour = settings.hour,
                minute = settings.minute,
                enabledDays = settings.enabledDays,
            ) ?: return null

        val alarmManager = appContext.getSystemService(AlarmManager::class.java) ?: return null
        val pendingIntent = buildAlarmPendingIntent(appContext)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
            !PermissionChecker.isExactAlarmGranted(appContext)
        ) {
            alarmManager.setAndAllowWhileIdle(
                AlarmManager.RTC_WAKEUP,
                triggerAtMillis,
                pendingIntent,
            )
            return triggerAtMillis
        }

        try {
            alarmManager.setExactAndAllowWhileIdle(
                AlarmManager.RTC_WAKEUP,
                triggerAtMillis,
                pendingIntent,
            )
        } catch (_: SecurityException) {
            alarmManager.setAndAllowWhileIdle(
                AlarmManager.RTC_WAKEUP,
                triggerAtMillis,
                pendingIntent,
            )
        }

        return triggerAtMillis
    }

    fun cancelAlarm(context: Context) {
        val appContext = context.applicationContext
        val alarmManager = appContext.getSystemService(AlarmManager::class.java) ?: return
        val existingIntent =
            PendingIntent.getBroadcast(
                appContext,
                ALARM_REQUEST_CODE,
                Intent(appContext, AlarmReceiver::class.java),
                PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE,
            )
        if (existingIntent != null) {
            alarmManager.cancel(existingIntent)
            existingIntent.cancel()
        }
    }

    private fun buildAlarmPendingIntent(context: Context): PendingIntent {
        val intent = Intent(context, AlarmReceiver::class.java)
        return PendingIntent.getBroadcast(
            context,
            ALARM_REQUEST_CODE,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }
}
