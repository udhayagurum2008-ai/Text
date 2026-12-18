package com.example

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.permissions.PermissionChecker
import com.example.ui.DailyThumbScreen
import com.example.ui.DailyThumbViewModel
import com.example.ui.theme.DailyThumbTheme

class MainActivity : ComponentActivity() {

    private val viewModel: DailyThumbViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        setContent {
            val state by viewModel.uiState.collectAsStateWithLifecycle()
            val lifecycleOwner = LocalLifecycleOwner.current

            LaunchedEffect(state.settings.darkMode) {
                enableEdgeToEdge(
                    statusBarStyle =
                        if (state.settings.darkMode) {
                            SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
                        } else {
                            SystemBarStyle.light(
                                android.graphics.Color.TRANSPARENT,
                                android.graphics.Color.TRANSPARENT,
                            )
                        },
                    navigationBarStyle =
                        if (state.settings.darkMode) {
                            SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
                        } else {
                            SystemBarStyle.light(
                                android.graphics.Color.TRANSPARENT,
                                android.graphics.Color.TRANSPARENT,
                            )
                        },
                )
            }

            DisposableEffect(lifecycleOwner) {
                val observer = LifecycleEventObserver { _, event ->
                    if (event == Lifecycle.Event.ON_RESUME) {
                        viewModel.refreshPermissions()
                    }
                }
                lifecycleOwner.lifecycle.addObserver(observer)
                onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
            }

            val notificationPermissionLauncher =
                rememberLauncherForActivityResult(
                    contract = ActivityResultContracts.RequestPermission(),
                ) { granted ->
                    viewModel.refreshPermissions()
                    if (!granted && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        if (!shouldShowRequestPermissionRationale(
                                Manifest.permission.POST_NOTIFICATIONS,
                            )
                        ) {
                            launchSafely(PermissionChecker.buildNotificationSettingsIntent(this))
                        }
                    }
                }

            DailyThumbTheme(darkTheme = state.settings.darkMode) {
                DailyThumbScreen(
                    state = state,
                    onPhoneNumberChanged = viewModel::onPhoneNumberChanged,
                    onMessageTextChanged = viewModel::onMessageTextChanged,
                    onTimeChanged = viewModel::onTimeChanged,
                    onDayToggled = viewModel::onDayToggled,
                    onDailySendToggled = viewModel::onDailySendToggled,
                    onUseWhatsAppBusinessChanged = viewModel::onUseWhatsAppBusinessChanged,
                    onDarkModeToggled = viewModel::onDarkModeToggled,
                    onSendTestNow = viewModel::onSendTestNow,
                    onFixExactAlarm = {
                        launchSafely(PermissionChecker.buildExactAlarmSettingsIntent(this))
                    },
                    onFixNotifications = {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            notificationPermissionLauncher.launch(
                                Manifest.permission.POST_NOTIFICATIONS,
                            )
                        } else {
                            launchSafely(PermissionChecker.buildNotificationSettingsIntent(this))
                        }
                    },
                    onFixAccessibility = {
                        Toast.makeText(
                                this,
                                "Enable \"DailyThumb Auto-Send\" under Installed apps",
                                Toast.LENGTH_LONG,
                            )
                            .show()
                        launchSafely(PermissionChecker.buildAccessibilitySettingsIntent())
                    },
                    onFixBatteryOptimization = {
                        val directIntent = PermissionChecker.buildBatteryOptimizationIntent(this)
                        if (!launchSafely(directIntent, showError = false)) {
                            launchSafely(PermissionChecker.buildBatteryOptimizationFallbackIntent())
                        }
                    },
                    onClearBanner = viewModel::clearBannerMessage,
                )
            }
        }
    }

    private fun launchSafely(intent: Intent, showError: Boolean = true): Boolean {
        return try {
            startActivity(intent)
            true
        } catch (_: ActivityNotFoundException) {
            if (showError) {
                launchSafely(PermissionChecker.buildAppDetailsIntent(this), showError = false)
            }
            false
        } catch (_: SecurityException) {
            if (showError) {
                launchSafely(PermissionChecker.buildAppDetailsIntent(this), showError = false)
            }
            false
        }
    }
}
