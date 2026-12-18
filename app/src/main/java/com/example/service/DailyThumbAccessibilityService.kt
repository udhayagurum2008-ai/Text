package com.example.service

import android.accessibilityservice.AccessibilityService
import android.content.Intent
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import com.example.R
import com.example.data.DailyThumbSettings
import java.util.ArrayDeque
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class DailyThumbAccessibilityService : AccessibilityService() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    @Volatile private var activeAttemptId: Long = 0L
    @Volatile private var sendJob: Job? = null

    override fun onServiceConnected() {
        super.onServiceConnected()
        instance = this
        _isConnected.value = true
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        val eventPackage = event?.packageName?.toString() ?: return
        if (!isAllowedWhatsAppPackage(eventPackage)) {
            return
        }

        serviceScope.launch {
            val pending = AutoSendCoordinator.getActivePendingSend(this@DailyThumbAccessibilityService)
                ?: return@launch

            if (pending.targetPackage != eventPackage) {
                return@launch
            }

            if (activeAttemptId == pending.attemptId && sendJob?.isActive == true) {
                return@launch
            }

            activeAttemptId = pending.attemptId
            sendJob?.cancel()
            sendJob =
                serviceScope.launch {
                    attemptAutoSend(
                        attemptId = pending.attemptId,
                        expectedPackage = pending.targetPackage,
                        expiresAtMillis = pending.expiresAtMillis,
                    )
                }
        }
    }

    override fun onInterrupt() {
        sendJob?.cancel()
    }

    override fun onUnbind(intent: Intent?): Boolean {
        _isConnected.value = false
        if (instance === this) {
            instance = null
        }
        return super.onUnbind(intent)
    }

    override fun onDestroy() {
        _isConnected.value = false
        if (instance === this) {
            instance = null
        }
        serviceScope.cancel()
        super.onDestroy()
    }

    private suspend fun attemptAutoSend(
        attemptId: Long,
        expectedPackage: String,
        expiresAtMillis: Long,
    ) {
        try {
            while (System.currentTimeMillis() < expiresAtMillis) {
                val root = rootInActiveWindow
                if (root != null && root.packageName?.toString() == expectedPackage) {
                    val sendNode = findSendButton(root)
                    if (sendNode != null) {
                        sendNode.performAction(AccessibilityNodeInfo.ACTION_CLICK)
                        delay(900L)

                        val afterFirstRoot = rootInActiveWindow
                        val stillPresentNode =
                            if (afterFirstRoot != null &&
                                afterFirstRoot.packageName?.toString() == expectedPackage
                            ) {
                                findSendButton(afterFirstRoot)
                            } else {
                                null
                            }

                        if (stillPresentNode != null) {
                            // Retry once as required
                            stillPresentNode.performAction(AccessibilityNodeInfo.ACTION_CLICK)
                            delay(800L)

                            val afterRetryRoot = rootInActiveWindow
                            val stillStuck =
                                afterRetryRoot != null &&
                                    afterRetryRoot.packageName?.toString() == expectedPackage &&
                                    findSendButton(afterRetryRoot) != null

                            if (stillStuck) {
                                AutoSendCoordinator.markNeedsTap(
                                    context = this,
                                    attemptId = attemptId,
                                    reason = getString(R.string.reason_button_not_found),
                                )
                                return
                            }
                        }

                        AutoSendCoordinator.markSent(this, attemptId)
                        delay(300L)
                        performGlobalAction(GLOBAL_ACTION_BACK)
                        delay(250L)
                        performGlobalAction(GLOBAL_ACTION_HOME)
                        return
                    }
                }
                delay(450L)
            }

            AutoSendCoordinator.markNeedsTap(
                context = this,
                attemptId = attemptId,
                reason = getString(R.string.reason_button_not_found),
            )
        } finally {
            if (activeAttemptId == attemptId) {
                activeAttemptId = 0L
            }
        }
    }

    private fun findSendButton(root: AccessibilityNodeInfo): AccessibilityNodeInfo? {
        val queue = ArrayDeque<AccessibilityNodeInfo>()
        queue.add(root)

        while (queue.isNotEmpty()) {
            val node = queue.removeFirst()
            val desc = node.contentDescription?.toString()?.trim()
            if (desc != null &&
                desc.equals("Send", ignoreCase = true) &&
                node.isVisibleToUser &&
                node.isEnabled
            ) {
                return resolveClickableNode(node)
            }

            for (i in 0 until node.childCount) {
                val child = node.getChild(i)
                if (child != null) {
                    queue.addLast(child)
                }
            }
        }
        return null
    }

    private fun resolveClickableNode(node: AccessibilityNodeInfo): AccessibilityNodeInfo {
        var current: AccessibilityNodeInfo? = node
        repeat(3) {
            if (current != null && current.isClickable && current.isEnabled) {
                return current
            }
            current = current?.parent
        }
        return node
    }

    private fun isAllowedWhatsAppPackage(packageName: String): Boolean =
        packageName == DailyThumbSettings.PACKAGE_WHATSAPP ||
            packageName == DailyThumbSettings.PACKAGE_WHATSAPP_BUSINESS

    companion object {
        private val _isConnected = MutableStateFlow(false)
        val isConnected: StateFlow<Boolean> = _isConnected.asStateFlow()

        @Volatile private var instance: DailyThumbAccessibilityService? = null

        fun launchChat(intent: Intent): Boolean {
            val service = instance ?: return false
            return try {
                service.startActivity(intent)
                true
            } catch (_: Throwable) {
                false
            }
        }
    }
}
