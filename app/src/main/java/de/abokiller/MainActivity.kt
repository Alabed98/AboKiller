package de.abokiller

import android.content.Intent
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import android.os.SystemClock
import android.view.WindowManager
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dagger.hilt.android.AndroidEntryPoint
import de.abokiller.domain.model.ThemeMode
import de.abokiller.notifications.ReminderConstants
import de.abokiller.security.AppLockPolicy
import de.abokiller.security.AuthResult
import de.abokiller.security.BiometricAuthManager
import de.abokiller.security.DeviceAuthAvailability
import de.abokiller.security.LocalAppLockSuppressor
import de.abokiller.ui.navigation.AboKillerNavHost
import de.abokiller.ui.navigation.MainViewModel
import de.abokiller.ui.security.AppLockScreen
import de.abokiller.ui.theme.AboKillerTheme
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Haupteinstiegspunkt der App mit Edge-to-Edge-Layout, Fail-Closed-App-Sperre (Biometrie /
 * Geräte-PIN), dauerhaftem Recents-Schutz (ab API 33 bzw. via `FLAG_SECURE` bei aktiver
 * App-Sperre unter API 33), optionalem Bildschirmschutz (`FLAG_SECURE`) und sicherer
 * Verarbeitung von Deep-Link-Intents aus lokalen Benachrichtigungen.
 */
@AndroidEntryPoint
class MainActivity : FragmentActivity() {

    @Inject
    lateinit var biometricAuthManager: BiometricAuthManager

    private val mainViewModel: MainViewModel by viewModels()

    private val _pendingDeepLinkSubscriptionId = MutableStateFlow<Long?>(null)
    private val pendingDeepLinkSubscriptionId = _pendingDeepLinkSubscriptionId.asStateFlow()

    private var deviceAuthAvailability by mutableStateOf(DeviceAuthAvailability.UNSUPPORTED)
    private var isDeviceSecure by mutableStateOf(true)
    private var pendingLockDisabledNotice by mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        refreshDeviceAuthState()
        if (!biometricAuthManager.isPromptActive && mainViewModel.lockState.value.isAuthenticating) {
            mainViewModel.setAuthenticating(false)
        }

        // Sensible Finanzdaten in der Android-App-Übersicht ab Android 13 ausblenden.
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            setRecentsScreenshotEnabled(false)
        }

        handleDeepLinkIntent(intent)

        setContent {
            val shellState by mainViewModel.uiState.collectAsStateWithLifecycle()
            val lockState by mainViewModel.lockState.collectAsStateWithLifecycle()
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

            val requireSecureFlag = shellState.userPreferences.screenProtectionEnabled ||
                (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU &&
                    shellState.userPreferences.appLockEnabled)

            LaunchedEffect(requireSecureFlag) {
                if (requireSecureFlag) {
                    window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
                } else {
                    window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
                }
            }

            AboKillerTheme(
                darkTheme = darkTheme,
                dynamicColor = shellState.userPreferences.dynamicColorEnabled,
            ) {
                if (!shellState.isPreferencesLoaded) {
                    // Fail-Closed während DataStore geladen wird: keine Abo-Daten im Tree
                    Surface(
                        modifier = Modifier.fillMaxSize(),
                        color = MaterialTheme.colorScheme.background,
                    ) {}
                } else {
                    LaunchedEffect(shellState.isPreferencesLoaded) {
                        if (!mainViewModel.hasResolvedInitialLock) {
                            mainViewModel.hasResolvedInitialLock = true
                            if (!shellState.userPreferences.appLockEnabled) {
                                mainViewModel.markSessionUnlocked()
                            }
                        }
                    }

                    val deviceExplicitlyUnsecured = isDeviceExplicitlyUnsecured(
                        availability = deviceAuthAvailability,
                        deviceSecure = isDeviceSecure,
                    )

                    // Edge-Case: Displaysperre wurde in Android eindeutig entfernt -> Sperre sauber deaktivieren
                    LaunchedEffect(
                        shellState.userPreferences.appLockEnabled,
                        deviceExplicitlyUnsecured,
                    ) {
                        if (shellState.userPreferences.appLockEnabled && deviceExplicitlyUnsecured) {
                            disableAppLockForUnsecuredDevice()
                        }
                    }

                    val showLockScreen = shellState.userPreferences.appLockEnabled &&
                        !deviceExplicitlyUnsecured &&
                        !lockState.isSessionUnlocked

                    if (showLockScreen) {
                        LaunchedEffect(
                            showLockScreen,
                            deviceAuthAvailability,
                            isDeviceSecure,
                            lockState.hasPromptedForCurrentLock,
                        ) {
                            if (!showLockScreen) return@LaunchedEffect
                            when (deviceAuthAvailability) {
                                DeviceAuthAvailability.AVAILABLE -> {
                                    if (!lockState.hasPromptedForCurrentLock &&
                                        !lockState.isAuthenticating &&
                                        !biometricAuthManager.isPromptActive
                                    ) {
                                        mainViewModel.markPromptedForCurrentLock()
                                        triggerUnlockPrompt()
                                    }
                                }

                                DeviceAuthAvailability.HW_UNAVAILABLE -> {
                                    mainViewModel.setLockStatus(
                                        messageRes = R.string.settings_app_lock_hw_unavailable_body,
                                        isError = true,
                                    )
                                }

                                DeviceAuthAvailability.UNSUPPORTED,
                                DeviceAuthAvailability.NOT_ENROLLED,
                                -> {
                                    // Fail-Closed (NOT_ENROLLED hier nur erreichbar bei isDeviceSecure == true)
                                    mainViewModel.setLockStatus(
                                        messageRes = R.string.app_lock_error_generic,
                                        isError = true,
                                    )
                                }
                            }
                        }

                        AppLockScreen(
                            isAuthenticating = lockState.isAuthenticating,
                            statusMessage = lockState.statusMessageRes?.let { stringResource(it) },
                            isError = lockState.statusIsError,
                            onUnlockClick = ::handleUnlockButtonClick,
                            onBackPressed = { moveTaskToBack(true) },
                        )
                    } else {
                        CompositionLocalProvider(
                            LocalAppLockSuppressor provides {
                                mainViewModel.requestSuppressNextBackgroundLock(
                                    SystemClock.elapsedRealtime(),
                                )
                            },
                        ) {
                            AboKillerNavHost(
                                hasAnySubscriptions = shellState.hasAnySubscriptions,
                                pendingDeepLinkSubscriptionId = pendingDeepLinkSubscriptionId,
                                onConsumeDeepLink = { _pendingDeepLinkSubscriptionId.value = null },
                                pendingSystemMessage = pendingLockDisabledNotice,
                                onConsumeSystemMessage = { pendingLockDisabledNotice = null },
                            )
                        }
                    }
                }
            }
        }
    }

    override fun onStart() {
        super.onStart()
        val (availability, secure) = refreshDeviceAuthState()
        val isDeviceAuthAvailableForPolicy = !isDeviceExplicitlyUnsecured(availability, secure)

        val backgroundedAt = mainViewModel.backgroundedAtElapsedMs
        val shellState = mainViewModel.uiState.value
        if (shellState.isPreferencesLoaded && backgroundedAt != null) {
            val shouldLock = AppLockPolicy.shouldLockOnForeground(
                appLockEnabled = shellState.userPreferences.appLockEnabled,
                isDeviceAuthAvailable = isDeviceAuthAvailableForPolicy,
                timeout = shellState.userPreferences.appLockTimeout,
                backgroundedAtElapsedMs = backgroundedAt,
                nowElapsedMs = SystemClock.elapsedRealtime(),
                suppressUntilElapsedMs = mainViewModel.suppressNextLockUntilElapsedMs,
            )
            if (shouldLock) {
                val wasUnlocked = mainViewModel.lockState.value.isSessionUnlocked
                if (wasUnlocked || !biometricAuthManager.isPromptActive) {
                    mainViewModel.lockSession()
                }
            }
        }

        if (backgroundedAt != null) {
            mainViewModel.clearSuppressNextBackgroundLock()
            mainViewModel.backgroundedAtElapsedMs = null
        }
    }

    override fun onResume() {
        super.onResume()
        if (mainViewModel.backgroundedAtElapsedMs == null) {
            mainViewModel.clearSuppressNextBackgroundLock()
        }
    }

    override fun onStop() {
        super.onStop()
        if (!isChangingConfigurations) {
            mainViewModel.backgroundedAtElapsedMs = SystemClock.elapsedRealtime()
        }
    }

    override fun onDestroy() {
        if (!isChangingConfigurations) {
            biometricAuthManager.resetPromptState()
        }
        super.onDestroy()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleDeepLinkIntent(intent)
    }

    private fun refreshDeviceAuthState(): Pair<DeviceAuthAvailability, Boolean> {
        val availability = biometricAuthManager.checkAvailability(this)
        val secure = biometricAuthManager.isDeviceSecure(this)
        deviceAuthAvailability = availability
        isDeviceSecure = secure
        return availability to secure
    }

    private fun isDeviceExplicitlyUnsecured(
        availability: DeviceAuthAvailability,
        deviceSecure: Boolean,
    ): Boolean = availability == DeviceAuthAvailability.NOT_ENROLLED && !deviceSecure

    private fun disableAppLockForUnsecuredDevice() {
        mainViewModel.disableAppLockIfDeviceUnsecured()
        mainViewModel.markSessionUnlocked()
        pendingLockDisabledNotice = getString(R.string.snackbar_app_lock_disabled_no_device_lock)
    }

    private fun handleUnlockButtonClick() {
        if (mainViewModel.lockState.value.isAuthenticating || biometricAuthManager.isPromptActive) {
            return
        }
        val (availability, secure) = refreshDeviceAuthState()
        when {
            availability == DeviceAuthAvailability.AVAILABLE -> {
                mainViewModel.markPromptedForCurrentLock()
                triggerUnlockPrompt()
            }

            isDeviceExplicitlyUnsecured(availability, secure) -> {
                disableAppLockForUnsecuredDevice()
            }

            availability == DeviceAuthAvailability.HW_UNAVAILABLE -> {
                mainViewModel.setLockStatus(
                    messageRes = R.string.settings_app_lock_hw_unavailable_body,
                    isError = true,
                )
            }

            else -> {
                mainViewModel.setLockStatus(
                    messageRes = R.string.app_lock_error_generic,
                    isError = true,
                )
            }
        }
    }

    private fun triggerUnlockPrompt() {
        if (mainViewModel.lockState.value.isAuthenticating || biometricAuthManager.isPromptActive) {
            return
        }
        mainViewModel.setAuthenticating(true)

        biometricAuthManager.authenticate(
            activity = this,
            title = getString(R.string.biometric_prompt_unlock_title),
            subtitle = getString(R.string.biometric_prompt_unlock_subtitle),
        ) { result ->
            when (result) {
                AuthResult.Success -> mainViewModel.markSessionUnlocked()

                AuthResult.Cancelled -> mainViewModel.setLockStatus(
                    messageRes = R.string.app_lock_status_cancelled,
                    isError = false,
                )

                AuthResult.Lockout -> mainViewModel.setLockStatus(
                    messageRes = R.string.app_lock_error_lockout,
                    isError = true,
                )

                AuthResult.LockoutPermanent -> mainViewModel.setLockStatus(
                    messageRes = R.string.app_lock_error_lockout_permanent,
                    isError = true,
                )

                AuthResult.Error -> mainViewModel.setLockStatus(
                    messageRes = R.string.app_lock_error_generic,
                    isError = true,
                )
            }
        }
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
