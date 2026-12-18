package com.example.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.DailyThumbSettings
import com.example.data.SettingsRepository
import com.example.data.Weekday
import com.example.notifications.NotificationHelper
import com.example.permissions.PermissionChecker
import com.example.permissions.PermissionStatus
import com.example.scheduler.AlarmScheduler
import com.example.service.AutoSendCoordinator
import com.example.service.DailyThumbAccessibilityService
import com.example.whatsapp.WhatsAppIntents
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class DailyThumbUiState(
    val settings: DailyThumbSettings = DailyThumbSettings(),
    val permissions: PermissionStatus = PermissionStatus(),
    val phoneError: Boolean = false,
    val messageError: Boolean = false,
    val isSendingTest: Boolean = false,
    val statusBannerMessage: String? = null,
)

class DailyThumbViewModel(application: Application) : AndroidViewModel(application) {

    private val appContext = application.applicationContext
    private val repository = SettingsRepository(appContext)

    private val permissionStatusFlow = MutableStateFlow(PermissionChecker.checkAll(appContext))
    private val transientState = MutableStateFlow(TransientUiState())

    val uiState: StateFlow<DailyThumbUiState> =
        combine(
                repository.settingsFlow,
                permissionStatusFlow,
                DailyThumbAccessibilityService.isConnected,
                transientState,
            ) { settings, perms, serviceConnected, transient ->
                DailyThumbUiState(
                    settings = settings,
                    permissions =
                        perms.copy(
                            accessibilityEnabled = perms.accessibilityEnabled || serviceConnected,
                        ),
                    phoneError = transient.phoneError,
                    messageError = transient.messageError,
                    isSendingTest = transient.isSendingTest,
                    statusBannerMessage = transient.statusBannerMessage,
                )
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5_000),
                initialValue =
                    DailyThumbUiState(permissions = PermissionChecker.checkAll(appContext)),
            )

    init {
        NotificationHelper.ensureChannel(appContext)
    }

    fun refreshPermissions() {
        permissionStatusFlow.value = PermissionChecker.checkAll(appContext)
    }

    fun onPhoneNumberChanged(raw: String) {
        val cleaned = raw.filter { it.isDigit() || it == '+' || it == ' ' || it == '-' }
        transientState.update { it.copy(phoneError = false, statusBannerMessage = null) }
        viewModelScope.launch {
            repository.updatePhoneNumber(cleaned)
            val updated = repository.getSettings().copy(phoneNumber = cleaned)
            if (updated.isEnabled) {
                AlarmScheduler.rescheduleFromSettings(appContext, updated, repository)
            }
        }
    }

    fun onMessageTextChanged(text: String) {
        transientState.update { it.copy(messageError = false, statusBannerMessage = null) }
        viewModelScope.launch {
            repository.updateMessageText(text)
            val updated = repository.getSettings().copy(messageText = text)
            if (updated.isEnabled) {
                AlarmScheduler.rescheduleFromSettings(appContext, updated, repository)
            }
        }
    }

    fun onTimeChanged(hour: Int, minute: Int) {
        viewModelScope.launch {
            repository.updateTime(hour, minute)
            val updated = repository.getSettings().copy(hour = hour, minute = minute)
            AlarmScheduler.rescheduleFromSettings(appContext, updated, repository)
        }
    }

    fun onDayToggled(day: Weekday) {
        viewModelScope.launch {
            val current = repository.getSettings()
            val updatedDays =
                if (day in current.enabledDays) {
                    current.enabledDays - day
                } else {
                    current.enabledDays + day
                }
            repository.updateEnabledDays(updatedDays)
            val updated = current.copy(enabledDays = updatedDays)
            AlarmScheduler.rescheduleFromSettings(appContext, updated, repository)
        }
    }

    fun onDailySendToggled(enabled: Boolean) {
        viewModelScope.launch {
            val current = repository.getSettings()
            if (enabled) {
                val phoneValid = WhatsAppIntents.isValidPhoneNumber(current.phoneNumber)
                val messageValid = current.messageText.isNotBlank()
                if (!phoneValid || !messageValid) {
                    transientState.update {
                        it.copy(
                            phoneError = !phoneValid,
                            messageError = !messageValid,
                            statusBannerMessage =
                                if (!phoneValid) {
                                    "Enter a valid WhatsApp number with country code first."
                                } else {
                                    "Message text cannot be empty."
                                },
                        )
                    }
                    return@launch
                }
                if (current.enabledDays.isEmpty()) {
                    transientState.update {
                        it.copy(statusBannerMessage = "Select at least one active day first.")
                    }
                    return@launch
                }
            }

            repository.updateEnabled(enabled)
            val updated = current.copy(isEnabled = enabled)
            AlarmScheduler.rescheduleFromSettings(appContext, updated, repository)
        }
    }

    fun onUseWhatsAppBusinessChanged(useBusiness: Boolean) {
        viewModelScope.launch {
            repository.updateUseWhatsAppBusiness(useBusiness)
        }
    }

    fun onDarkModeToggled() {
        viewModelScope.launch {
            val current = repository.getSettings()
            repository.updateDarkMode(!current.darkMode)
        }
    }

    fun onSendTestNow() {
        viewModelScope.launch {
            val current = repository.getSettings()
            val phoneValid = WhatsAppIntents.isValidPhoneNumber(current.phoneNumber)
            val messageValid = current.messageText.isNotBlank()
            if (!phoneValid || !messageValid) {
                transientState.update {
                    it.copy(
                        phoneError = !phoneValid,
                        messageError = !messageValid,
                        statusBannerMessage =
                            if (!phoneValid) {
                                "Enter a valid WhatsApp number with country code."
                            } else {
                                "Message text cannot be empty."
                            },
                    )
                }
                return@launch
            }

            transientState.update { it.copy(isSendingTest = true, statusBannerMessage = null) }
            AutoSendCoordinator.startAutoSend(
                context = appContext,
                phoneNumber = current.phoneNumber,
                messageText = current.messageText,
                targetPackage = current.targetPackage,
                wakeScreen = false,
            )
            transientState.update { it.copy(isSendingTest = false) }
        }
    }

    fun clearBannerMessage() {
        transientState.update { it.copy(statusBannerMessage = null) }
    }

    private data class TransientUiState(
        val phoneError: Boolean = false,
        val messageError: Boolean = false,
        val isSendingTest: Boolean = false,
        val statusBannerMessage: String? = null,
    )
}
