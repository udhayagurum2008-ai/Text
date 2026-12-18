package com.example.notifications

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.example.R
import com.example.permissions.PermissionChecker
import com.example.whatsapp.WhatsAppIntents

object NotificationHelper {

    private const val CHANNEL_ID = "dailythumb_fallback_alerts"
    private const val NOTIFICATION_ID_NEEDS_TAP = 2001

    fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = context.getSystemService(NotificationManager::class.java) ?: return
            val existing = manager.getNotificationChannel(CHANNEL_ID)
            if (existing == null) {
                val channel =
                    NotificationChannel(
                            CHANNEL_ID,
                            context.getString(R.string.notif_channel_name),
                            NotificationManager.IMPORTANCE_HIGH,
                        )
                        .apply {
                            description = context.getString(R.string.notif_channel_desc)
                            enableVibration(true)
                            setShowBadge(true)
                        }
                manager.createNotificationChannel(channel)
            }
        }
    }

    fun showTapToSendNotification(
        context: Context,
        phoneNumber: String,
        messageText: String,
        targetPackage: String,
        reason: String,
    ) {
        ensureChannel(context)

        if (!PermissionChecker.areNotificationsGranted(context)) {
            return
        }

        val chatIntent = WhatsAppIntents.buildChatIntent(phoneNumber, messageText, targetPackage)
        val pendingIntent =
            PendingIntent.getActivity(
                context,
                NOTIFICATION_ID_NEEDS_TAP,
                chatIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )

        val preview = messageText.trim().ifEmpty { "👍" }.take(24)
        val title = context.getString(R.string.notif_tap_to_send_title, preview)
        val body = context.getString(R.string.notif_tap_to_send_body, reason)

        val notification =
            NotificationCompat.Builder(context, CHANNEL_ID)
                .setSmallIcon(R.mipmap.ic_launcher)
                .setContentTitle(title)
                .setContentText(body)
                .setStyle(NotificationCompat.BigTextStyle().bigText(body))
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setCategory(NotificationCompat.CATEGORY_REMINDER)
                .setDefaults(NotificationCompat.DEFAULT_ALL)
                .setAutoCancel(true)
                .setContentIntent(pendingIntent)
                .build()

        try {
            NotificationManagerCompat.from(context).notify(NOTIFICATION_ID_NEEDS_TAP, notification)
        } catch (_: SecurityException) {
            // POST_NOTIFICATIONS denied or revoked
        }
    }
}
