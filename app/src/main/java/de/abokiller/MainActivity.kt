package de.abokiller

import android.content.Intent
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dagger.hilt.android.AndroidEntryPoint
import de.abokiller.domain.model.ThemeMode
import de.abokiller.notifications.ReminderConstants
import de.abokiller.ui.navigation.AboKillerNavHost
import de.abokiller.ui.navigation.MainViewModel
import de.abokiller.ui.theme.AboKillerTheme
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Haupteinstiegspunkt der App mit Edge-to-Edge-Layout, dauerhaftem Recents-Schutz (ab API 33),
 * optionalem Bildschirmschutz (`FLAG_SECURE`) und sicherer Verarbeitung von Deep-Link-Intents
 * aus lokalen Benachrichtigungen.
 */
@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    private val mainViewModel: MainViewModel by viewModels()

    private val _pendingDeepLinkSubscriptionId = MutableStateFlow<Long?>(null)
    private val pendingDeepLinkSubscriptionId = _pendingDeepLinkSubscriptionId.asStateFlow()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Sensible Finanzdaten in der Android-App-Übersicht ab Android 13 ausblenden.
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            setRecentsScreenshotEnabled(false)
        }

        handleDeepLinkIntent(intent)

        setContent {
            val shellState by mainViewModel.uiState.collectAsStateWithLifecycle()
            val systemDark = isSystemInDarkTheme()
            val darkTheme = when (shellState.userPreferences.themeMode) {
                ThemeMode.SYSTEM -> systemDark
                ThemeMode.LIGHT -> false
                ThemeMode.DARK -> true
            }

            LaunchedEffect(darkTheme) {
                enableEdgeToEdge(
                    statusBarStyle = if (darkTheme) {
                        SystemBarStyle.dark(Color.TRANSPARENT)
                    } else {
                        SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
                    },
                    navigationBarStyle = if (darkTheme) {
                        SystemBarStyle.dark(Color.TRANSPARENT)
                    } else {
                        SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
                    },
                )
            }

            LaunchedEffect(shellState.userPreferences.screenProtectionEnabled) {
                if (shellState.userPreferences.screenProtectionEnabled) {
                    window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
                } else {
                    window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
                }
            }

            AboKillerTheme(
                darkTheme = darkTheme,
                dynamicColor = shellState.userPreferences.dynamicColorEnabled,
            ) {
                AboKillerNavHost(
                    hasAnySubscriptions = shellState.hasAnySubscriptions,
                    pendingDeepLinkSubscriptionId = pendingDeepLinkSubscriptionId,
                    onConsumeDeepLink = { _pendingDeepLinkSubscriptionId.value = null },
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleDeepLinkIntent(intent)
    }

    private fun handleDeepLinkIntent(intent: Intent?) {
        if (intent == null) return
        val subscriptionId = runCatching {
            intent.getLongExtra(ReminderConstants.EXTRA_SUBSCRIPTION_ID, -1L)
        }.getOrDefault(-1L)
        if (subscriptionId > 0L) {
            _pendingDeepLinkSubscriptionId.value = subscriptionId
            runCatching { intent.removeExtra(ReminderConstants.EXTRA_SUBSCRIPTION_ID) }
        }
    }
}
