package com.example.service

import android.app.KeyguardManager
import android.content.ActivityNotFoundException
import android.content.Context
import android.os.PowerManager
import com.example.R
import com.example.data.PendingAutoSend
import com.example.data.SendResultStatus
import com.example.data.SettingsRepository
import com.example.notifications.NotificationHelper
import com.example.permissions.PermissionChecker
import com.example.whatsapp.WhatsAppIntents
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

object AutoSendCoordinator {

    const val AUTO_SEND_TIMEOUT_MS = 15_000L

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    @Volatile private var activeAttemptId: Long = 0L
    @Volatile private var watchdogJob: Job? = null

    fun startAutoSend(
        context: Context,
        phoneNumber: String,
        messageText: String,
        targetPackage: String,
        wakeScreen: Boolean,
    ) {
        val appContext = context.applicationContext
        val repository = SettingsRepository(appContext)

        if (!WhatsAppIntents.isValidPhoneNumber(phoneNumber) || messageText.isBlank()) {
            scope.launch {
                repository.recordResult(
                    status = SendResultStatus.FAILED,
                    detail = "Invalid phone number or empty message",
                )
            }
            return
        }

        scope.launch {
            var wakeLock: PowerManager.WakeLock? = null
            if (wakeScreen) {
                wakeLock = acquireScreenWakeLock(appContext)
                delay(300L)
            }

            try {
                val keyguardManager =
                    appContext.getSystemService(Context.KEYGUARD_SERVICE) as? KeyguardManager
                if (keyguardManager?.isKeyguardLocked == true) {
                    val reason = appContext.getString(R.string.reason_phone_locked)
                    repository.clearPendingAutoSend()
                    repository.recordResult(
                        status = SendResultStatus.NEEDS_TAP,
                        detail = reason,
                    )
                    NotificationHelper.showTapToSendNotification(
                        context = appContext,
                        phoneNumber = phoneNumber,
                        messageText = messageText,
                        targetPackage = targetPackage,
                        reason = reason,
                    )
                    return@launch
                }

                val now = System.currentTimeMillis()
                val attemptId = now
                val pending =
                    PendingAutoSend(
                        attemptId = attemptId,
                        expiresAtMillis = now + AUTO_SEND_TIMEOUT_MS,
                        phoneNumber = phoneNumber,
                        messageText = messageText,
                        targetPackage = targetPackage,
                    )

                activeAttemptId = attemptId
                watchdogJob?.cancel()
                repository.setPendingAutoSend(pending)

                watchdogJob =
                    scope.launch {
                        delay(AUTO_SEND_TIMEOUT_MS + 750L)
                        if (activeAttemptId == attemptId) {
                            val serviceOn =
                                PermissionChecker.isAccessibilityServiceEnabled(appContext)
                            val reason =
                                if (!serviceOn) {
                                    appContext.getString(R.string.reason_service_off)
                                } else {
                                    appContext.getString(R.string.reason_button_not_found)
                                }
                            markNeedsTap(appContext, attemptId, reason)
                        }
                    }

                val chatIntent =
                    WhatsAppIntents.buildChatIntent(
                        phoneNumber = phoneNumber,
                        message = messageText,
                        targetPackage = targetPackage,
                    )

                val launchedViaService = DailyThumbAccessibilityService.launchChat(chatIntent)
                if (!launchedViaService) {
                    try {
                        appContext.startActivity(chatIntent)
                    } catch (_: ActivityNotFoundException) {
                        cancelAttempt(appContext, attemptId)
                        repository.recordResult(
                            status = SendResultStatus.FAILED,
                            detail = appContext.getString(R.string.reason_whatsapp_missing),
                        )
                    } catch (_: SecurityException) {
                        markNeedsTap(
                            appContext,
                            attemptId,
                            appContext.getString(R.string.reason_service_off),
                        )
                    }
                }
            } finally {
                try {
                    if (wakeLock?.isHeld == true) {
                        wakeLock.release()
                    }
                } catch (_: Throwable) {
                    // Ignore release errors if already timed out
                }
            }
        }
    }

    suspend fun getActivePendingSend(context: Context): PendingAutoSend? {
        val pending = SettingsRepository(context.applicationContext).getPendingAutoSend() ?: return null
        if (System.currentTimeMillis() > pending.expiresAtMillis) {
            return null
        }
        return pending
    }

    suspend fun markSent(context: Context, attemptId: Long) {
        val appContext = context.applicationContext
        if (activeAttemptId == attemptId) {
            activeAttemptId = 0L
            watchdogJob?.cancel()
            watchdogJob = null
        }
        val repository = SettingsRepository(appContext)
        repository.clearPendingAutoSend()
        repository.recordResult(
            status = SendResultStatus.SENT,
            timestampMillis = System.currentTimeMillis(),
            detail = "",
        )
    }

    suspend fun markNeedsTap(context: Context, attemptId: Long, reason: String) {
        val appContext = context.applicationContext
        val repository = SettingsRepository(appContext)
        val pending = repository.getPendingAutoSend()
        if (activeAttemptId == attemptId) {
            activeAttemptId = 0L
            watchdogJob?.cancel()
            watchdogJob = null
        }
        repository.clearPendingAutoSend()
        repository.recordResult(
            status = SendResultStatus.NEEDS_TAP,
            timestampMillis = System.currentTimeMillis(),
            detail = reason,
        )

        val settings = repository.getSettings()
        val phone = pending?.phoneNumber ?: settings.phoneNumber
        val message = pending?.messageText ?: settings.messageText
        val pkg = pending?.targetPackage ?: settings.targetPackage

        if (WhatsAppIntents.isValidPhoneNumber(phone)) {
            NotificationHelper.showTapToSendNotification(
                context = appContext,
                phoneNumber = phone,
                messageText = message,
                targetPackage = pkg,
                reason = reason,
            )
        }
    }

    private suspend fun cancelAttempt(context: Context, attemptId: Long) {
        if (activeAttemptId == attemptId) {
            activeAttemptId = 0L
            watchdogJob?.cancel()
            watchdogJob = null
        }
        SettingsRepository(context.applicationContext).clearPendingAutoSend()
    }

    @Suppress("DEPRECATION")
    private fun acquireScreenWakeLock(context: Context): PowerManager.WakeLock? {
        return try {
            val powerManager = context.getSystemService(Context.POWER_SERVICE) as? PowerManager
            powerManager
                ?.newWakeLock(
                    PowerManager.SCREEN_BRIGHT_WAKE_LOCK or
                        PowerManager.ACQUIRE_CAUSES_WAKEUP or
                        PowerManager.ON_AFTER_RELEASE,
                    "DailyThumb:AutoSendWakeLock",
                )
                ?.apply { acquire(20_000L) }
        } catch (_: Throwable) {
            null
        }
    }
}
