package com.example.data

import java.util.Calendar

enum class Weekday(
    val calendarDay: Int,
    val shortLabel: String,
    val fullLabel: String,
) {
    MON(Calendar.MONDAY, "Mon", "Monday"),
    TUE(Calendar.TUESDAY, "Tue", "Tuesday"),
    WED(Calendar.WEDNESDAY, "Wed", "Wednesday"),
    THU(Calendar.THURSDAY, "Thu", "Thursday"),
    FRI(Calendar.FRIDAY, "Fri", "Friday"),
    SAT(Calendar.SATURDAY, "Sat", "Saturday"),
    SUN(Calendar.SUNDAY, "Sun", "Sunday");

    companion object {
        val DEFAULT_ENABLED: Set<Weekday> = setOf(MON, TUE, WED, THU, FRI, SAT)

        fun fromCalendarDay(day: Int): Weekday? = entries.firstOrNull { it.calendarDay == day }
    }
}

enum class SendResultStatus {
    NONE,
    SENT,
    FAILED,
    NEEDS_TAP,
}

data class SendResult(
    val status: SendResultStatus = SendResultStatus.NONE,
    val timestampMillis: Long = 0L,
    val detail: String = "",
)

data class DailyThumbSettings(
    val phoneNumber: String = "",
    val messageText: String = DEFAULT_MESSAGE,
    val hour: Int = DEFAULT_HOUR,
    val minute: Int = DEFAULT_MINUTE,
    val isEnabled: Boolean = false,
    val enabledDays: Set<Weekday> = Weekday.DEFAULT_ENABLED,
    val useWhatsAppBusiness: Boolean = false,
    val darkMode: Boolean = true,
    val lastResult: SendResult = SendResult(),
    val nextScheduledMillis: Long = 0L,
) {
    val targetPackage: String
        get() = if (useWhatsAppBusiness) PACKAGE_WHATSAPP_BUSINESS else PACKAGE_WHATSAPP

    companion object {
        const val DEFAULT_MESSAGE = "👍"
        const val DEFAULT_HOUR = 20
        const val DEFAULT_MINUTE = 0
        const val PACKAGE_WHATSAPP = "com.whatsapp"
        const val PACKAGE_WHATSAPP_BUSINESS = "com.whatsapp.w4b"
    }
}

data class PendingAutoSend(
    val attemptId: Long,
    val expiresAtMillis: Long,
    val phoneNumber: String,
    val messageText: String,
    val targetPackage: String,
)
