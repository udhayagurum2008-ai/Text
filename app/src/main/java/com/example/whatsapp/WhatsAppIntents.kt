package com.example.whatsapp

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import com.example.data.DailyThumbSettings
import java.net.URLEncoder

object WhatsAppIntents {

    fun sanitizePhoneNumber(raw: String): String = raw.filter { it.isDigit() }

    fun isValidPhoneNumber(raw: String): Boolean {
        val digits = sanitizePhoneNumber(raw)
        return digits.length in 7..15
    }

    fun buildWhatsAppUrlString(phoneNumber: String, message: String): String {
        val digits = sanitizePhoneNumber(phoneNumber)
        val encodedText = URLEncoder.encode(message, Charsets.UTF_8.name()).replace("+", "%20")
        return "https://wa.me/$digits?text=$encodedText"
    }

    fun buildChatIntent(
        phoneNumber: String,
        message: String,
        targetPackage: String,
    ): Intent {
        val url = buildWhatsAppUrlString(phoneNumber, message)
        return Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
            setPackage(targetPackage)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        }
    }

    fun isPackageInstalled(context: Context, packageName: String): Boolean {
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                context.packageManager.getPackageInfo(
                    packageName,
                    PackageManager.PackageInfoFlags.of(0),
                )
            } else {
                @Suppress("DEPRECATION")
                context.packageManager.getPackageInfo(packageName, 0)
            }
            true
        } catch (_: PackageManager.NameNotFoundException) {
            false
        }
    }

    fun resolveTargetPackageName(useBusiness: Boolean): String =
        if (useBusiness) {
            DailyThumbSettings.PACKAGE_WHATSAPP_BUSINESS
        } else {
            DailyThumbSettings.PACKAGE_WHATSAPP
        }
}
