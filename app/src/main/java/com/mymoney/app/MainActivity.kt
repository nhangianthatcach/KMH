package com.mymoney.app

import android.Manifest
import android.os.Build
import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.*
import androidx.fragment.app.FragmentActivity
import com.mymoney.app.core.security.BiometricHelper
import com.mymoney.app.core.theme.MyMoneyTheme
import com.mymoney.app.domain.model.UserPreferences
import com.mymoney.app.presentation.components.PinLockScreen
import com.mymoney.app.presentation.navigation.MyMoneyNavHost

class MainActivity : FragmentActivity() {

    private val notificationPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { _ -> }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val container = (application as MyMoneyApplication).container

        setContent {
            val prefs by container.preferencesRepository.observePreferences()
                .collectAsState(initial = UserPreferences())
            var unlocked by remember { mutableStateOf(false) }

            MyMoneyTheme(
                darkTheme = prefs.isDarkMode,
                accentColorLong = prefs.accentColorHex
            ) {
                if (prefs.appLockEnabled && !unlocked && prefs.pinHash.isNotBlank()) {
                    PinLockScreen(
                        pinHash = prefs.pinHash,
                        pinSalt = prefs.pinSalt,
                        biometricEnabled = prefs.biometricEnabled,
                        onUnlockSuccess = { unlocked = true },
                        onRequestBiometric = {
                            if (BiometricHelper.isBiometricAvailable(this@MainActivity)) {
                                BiometricHelper.authenticate(
                                    activity = this@MainActivity,
                                    onSuccess = { unlocked = true },
                                    onError = { }
                                )
                            }
                        }
                    )
                } else {
                    MyMoneyNavHost(
                        container = container,
                        onRequestNotificationPermission = {
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                            }
                        }
                    )
                }
            }
        }
    }
}
