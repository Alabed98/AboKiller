package de.abokiller.domain.model

/**
 * Lokale Nutzereinstellungen für Standard-Erinnerungen, Hinweise, Darstellung, Schutz und App-Updates.
 */
data class UserPreferences(
    val defaultReminderHour: Int = 9,
    val defaultReminderMinute: Int = 0,
    val defaultReminderDays: List<Int> = Subscription.DEFAULT_REMINDER_DAYS,
    val notificationPermissionPromptShown: Boolean = false,
    val batteryOptimizationHintDismissed: Boolean = false,
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val dynamicColorEnabled: Boolean = false,
    val autoUpdateCheckEnabled: Boolean = false,
    val lastUpdateCheckEpochMillis: Long = 0L,
    val dismissedUpdateVersionCode: Int = 0,
    val screenProtectionEnabled: Boolean = false,
    val appLockEnabled: Boolean = false,
    val appLockTimeout: AppLockTimeout = AppLockTimeout.IMMEDIATE,
)
