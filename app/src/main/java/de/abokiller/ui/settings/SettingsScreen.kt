package de.abokiller.ui.settings

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BatteryAlert
import androidx.compose.material.icons.outlined.DeleteForever
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Fingerprint
import androidx.compose.material.icons.outlined.Gavel
import androidx.compose.material.icons.outlined.NotificationAdd
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.NotificationsOff
import androidx.compose.material.icons.outlined.PrivacyTip
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.TableChart
import androidx.compose.material.icons.outlined.UploadFile
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.fragment.app.FragmentActivity
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import de.abokiller.BuildConfig
import de.abokiller.R
import de.abokiller.data.export.BackupError
import de.abokiller.data.export.BackupImportMode
import de.abokiller.domain.model.AppLockTimeout
import de.abokiller.domain.model.ThemeMode
import de.abokiller.security.AuthResult
import de.abokiller.security.DeviceAuthAvailability
import de.abokiller.security.LocalAppLockSuppressor
import de.abokiller.ui.components.DateFormatter
import de.abokiller.ui.components.DestructiveConfirmDialog
import de.abokiller.ui.components.UpdateSheet
import de.abokiller.ui.navigation.SystemIntents
import de.abokiller.ui.navigation.SystemIntents.findActivity
import de.abokiller.ui.theme.AboKillerTheme
import de.abokiller.update.UpdateCheckStatus
import java.time.ZoneId

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    onShowSnackbar: (String) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: SettingsViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val suppressNextBackgroundLock = LocalAppLockSuppressor.current
    val spacing = AboKillerTheme.spacing
    val horizontalPadding = if (LocalConfiguration.current.screenWidthDp >= 600) {
        spacing.screenHorizontalExpanded
    } else {
        spacing.screenHorizontalCompact
    }

    var notificationsEnabled by remember {
        mutableStateOf(SystemIntents.isNotificationPermissionGranted(context))
    }
    var deviceAuthAvailability by remember {
        mutableStateOf(viewModel.checkDeviceAuthAvailability(context))
    }
    var requestedInSession by rememberSaveable { mutableStateOf(false) }
    var pendingTestNotificationAfterGrant by remember { mutableStateOf(false) }

    DisposableEffect(lifecycleOwner, context) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                notificationsEnabled = SystemIntents.isNotificationPermissionGranted(context)
                deviceAuthAvailability = viewModel.checkDeviceAuthAvailability(context)
                viewModel.onResumeCheckInstallPermission(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        val shouldSendTest = pendingTestNotificationAfterGrant
        pendingTestNotificationAfterGrant = false
        // Nach Ablehnung im Systemdialog bewusst in den Einstellungen bleiben (kein automatischer Redirect)
        notificationsEnabled = granted && SystemIntents.isNotificationPermissionGranted(context)
        if (notificationsEnabled) {
            if (shouldSendTest && viewModel.sendTestNotification()) {
                onShowSnackbar(context.getString(R.string.snackbar_test_notification_sent))
            } else {
                onShowSnackbar(context.getString(R.string.snackbar_notifications_enabled))
            }
        }
    }

    val createBackupDocumentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json"),
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        viewModel.exportBackup(uri) { result ->
            result.onSuccess { count ->
                val message = if (count == 1) {
                    context.getString(R.string.snackbar_backup_saved_one)
                } else {
                    context.getString(R.string.snackbar_backup_saved_many, count)
                }
                onShowSnackbar(message)
            }.onFailure {
                onShowSnackbar(context.getString(R.string.error_backup_export_failed))
            }
        }
    }

    val openBackupDocumentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) {
            viewModel.inspectBackupFile(uri)
        }
    }

    val createCsvDocumentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/csv"),
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        viewModel.exportCsv(uri) { result ->
            result.onSuccess { count ->
                val message = if (count == 1) {
                    context.getString(R.string.snackbar_csv_saved_one)
                } else {
                    context.getString(R.string.snackbar_csv_saved_many, count)
                }
                onShowSnackbar(message)
            }.onFailure {
                onShowSnackbar(context.getString(R.string.error_csv_export_failed))
            }
        }
    }

    var showExportTransparencyDialog by rememberSaveable { mutableStateOf(false) }
    var showCsvExportTransparencyDialog by rememberSaveable { mutableStateOf(false) }
    var selectedImportMode by remember { mutableStateOf(BackupImportMode.MERGE) }
    var deleteStep by remember { mutableStateOf(0) } // 0 = zu, 1 = Schritt 1, 2 = Schritt 2
    var deleteConfirmedCheckbox by remember { mutableStateOf(false) }
    var showLegalDialog by rememberSaveable { mutableStateOf(false) }
    var showPrivacyDialog by rememberSaveable { mutableStateOf(false) }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        topBar = {
            TopAppBar(
                title = { Text(text = stringResource(R.string.nav_settings)) },
            )
        },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = horizontalPadding, vertical = spacing.sm)
                .navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(spacing.sectionGap),
        ) {
            // Sektion 1: Benachrichtigungen
            SettingsSection(title = stringResource(R.string.settings_section_notifications)) {
                val canRequestRuntime = SystemIntents.canRequestRuntimeNotificationPermission(
                    context = context,
                    wasRequestedBefore = uiState.preferences.notificationPermissionPromptShown || requestedInSession,
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = spacing.minTouchTarget)
                        .clickable(role = Role.Button) {
                            if (notificationsEnabled) {
                                suppressNextBackgroundLock()
                                SystemIntents.openNotificationSettings(context)
                            } else if (canRequestRuntime && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                pendingTestNotificationAfterGrant = false
                                requestedInSession = true
                                viewModel.markNotificationPermissionPromptShown()
                                notificationPermissionLauncher.launch(
                                    Manifest.permission.POST_NOTIFICATIONS,
                                )
                            } else {
                                suppressNextBackgroundLock()
                                SystemIntents.openNotificationSettings(context)
                            }
                        }
                        .padding(spacing.cardPadding),
                    horizontalArrangement = Arrangement.spacedBy(spacing.sm),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = if (notificationsEnabled) {
                            Icons.Outlined.NotificationsActive
                        } else {
                            Icons.Outlined.NotificationsOff
                        },
                        contentDescription = null,
                        tint = if (notificationsEnabled) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.error
                        },
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.settings_notification_status_label),
                            style = MaterialTheme.typography.titleSmall,
                        )
                        Text(
                            text = stringResource(
                                if (notificationsEnabled) {
                                    R.string.settings_notification_status_on
                                } else {
                                    R.string.settings_notification_status_off
                                },
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }

                HorizontalDivider(
                    modifier = Modifier.padding(horizontal = spacing.cardPadding),
                    color = MaterialTheme.colorScheme.outlineVariant,
                )

                // Test-Erinnerung senden
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = spacing.minTouchTarget)
                        .clickable(role = Role.Button) {
                            if (notificationsEnabled) {
                                val sent = viewModel.sendTestNotification()
                                if (sent) {
                                    onShowSnackbar(
                                        context.getString(R.string.snackbar_test_notification_sent),
                                    )
                                } else {
                                    onShowSnackbar(
                                        context.getString(R.string.snackbar_test_notification_disabled),
                                    )
                                }
                            } else if (canRequestRuntime && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                pendingTestNotificationAfterGrant = true
                                requestedInSession = true
                                viewModel.markNotificationPermissionPromptShown()
                                notificationPermissionLauncher.launch(
                                    Manifest.permission.POST_NOTIFICATIONS,
                                )
                            } else {
                                onShowSnackbar(
                                    context.getString(R.string.snackbar_test_notification_disabled),
                                )
                                suppressNextBackgroundLock()
                                SystemIntents.openNotificationSettings(context)
                            }
                        }
                        .padding(spacing.cardPadding),
                    horizontalArrangement = Arrangement.spacedBy(spacing.sm),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = Icons.Outlined.NotificationAdd,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.settings_test_notification_title),
                            style = MaterialTheme.typography.titleSmall,
                        )
                        Text(
                            text = stringResource(
                                if (notificationsEnabled) {
                                    R.string.settings_test_notification_body
                                } else {
                                    R.string.settings_test_notification_disabled_hint
                                },
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }

                HorizontalDivider(
                    modifier = Modifier.padding(horizontal = spacing.cardPadding),
                    color = MaterialTheme.colorScheme.outlineVariant,
                )

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(spacing.cardPadding),
                    verticalArrangement = Arrangement.spacedBy(spacing.xxs),
                ) {
                    Text(
                        text = stringResource(R.string.settings_default_reminders_title),
                        style = MaterialTheme.typography.titleSmall,
                    )
                    val timeText = DateFormatter.formatTime(
                        uiState.preferences.defaultReminderHour,
                        uiState.preferences.defaultReminderMinute,
                    )
                    Text(
                        text = stringResource(R.string.settings_default_reminders_body, timeText),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                HorizontalDivider(
                    modifier = Modifier.padding(horizontal = spacing.cardPadding),
                    color = MaterialTheme.colorScheme.outlineVariant,
                )

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(spacing.cardPadding),
                    verticalArrangement = Arrangement.spacedBy(spacing.xs),
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(spacing.sm),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.BatteryAlert,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            text = stringResource(R.string.settings_battery_title),
                            style = MaterialTheme.typography.titleSmall,
                        )
                    }
                    Text(
                        text = stringResource(R.string.settings_battery_body),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    OutlinedButton(
                        onClick = {
                            suppressNextBackgroundLock()
                            SystemIntents.openAppDetailsSettings(context)
                        },
                        modifier = Modifier.heightIn(min = spacing.minTouchTarget),
                    ) {
                        Text(text = stringResource(R.string.settings_battery_action))
                    }
                }
            }

            // Sektion 2: Darstellung
            SettingsSection(title = stringResource(R.string.settings_section_appearance)) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(spacing.cardPadding),
                    verticalArrangement = Arrangement.spacedBy(spacing.xs),
                ) {
                    Text(
                        text = stringResource(R.string.settings_theme_label),
                        style = MaterialTheme.typography.titleSmall,
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(spacing.xs),
                        verticalArrangement = Arrangement.spacedBy(spacing.xs),
                    ) {
                        ThemeMode.entries.forEach { mode ->
                            val labelRes = when (mode) {
                                ThemeMode.SYSTEM -> R.string.settings_theme_system
                                ThemeMode.LIGHT -> R.string.settings_theme_light
                                ThemeMode.DARK -> R.string.settings_theme_dark
                            }
                            FilterChip(
                                selected = uiState.preferences.themeMode == mode,
                                onClick = { viewModel.updateThemeMode(mode) },
                                label = { Text(text = stringResource(labelRes)) },
                            )
                        }
                    }
                }

                // Dynamic Color erst ab Android 12 (API 31) anzeigen
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    HorizontalDivider(
                        modifier = Modifier.padding(horizontal = spacing.cardPadding),
                        color = MaterialTheme.colorScheme.outlineVariant,
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = spacing.minTouchTarget)
                            .toggleable(
                                value = uiState.preferences.dynamicColorEnabled,
                                role = Role.Switch,
                                onValueChange = viewModel::setDynamicColorEnabled,
                            )
                            .padding(spacing.cardPadding),
                        horizontalArrangement = Arrangement.spacedBy(spacing.sm),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(R.string.settings_dynamic_color_title),
                                style = MaterialTheme.typography.titleSmall,
                            )
                            Text(
                                text = stringResource(R.string.settings_dynamic_color_body),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Switch(
                            checked = uiState.preferences.dynamicColorEnabled,
                            onCheckedChange = null,
                        )
                    }
                }
            }

            // Sektion 3: Daten & Datenschutz
            SettingsSection(title = stringResource(R.string.settings_section_data)) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(spacing.cardPadding),
                    horizontalArrangement = Arrangement.spacedBy(spacing.sm),
                    verticalAlignment = Alignment.Top,
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Shield,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(spacing.xxs)) {
                        Text(
                            text = stringResource(R.string.settings_offline_title),
                            style = MaterialTheme.typography.titleSmall,
                        )
                        Text(
                            text = stringResource(R.string.settings_offline_body),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }

                HorizontalDivider(
                    modifier = Modifier.padding(horizontal = spacing.cardPadding),
                    color = MaterialTheme.colorScheme.outlineVariant,
                )

                // App-Sperre (Biometrie / Geräte-PIN via AndroidX BiometricPrompt)
                val isDeviceAuthAvailable = deviceAuthAvailability == DeviceAuthAvailability.AVAILABLE
                val appLockChecked = isDeviceAuthAvailable && uiState.preferences.appLockEnabled
                val appLockSubtitle = when (deviceAuthAvailability) {
                    DeviceAuthAvailability.AVAILABLE ->
                        stringResource(R.string.settings_app_lock_body)
                    DeviceAuthAvailability.NOT_ENROLLED ->
                        stringResource(R.string.settings_app_lock_not_enrolled_body)
                    DeviceAuthAvailability.HW_UNAVAILABLE ->
                        stringResource(R.string.settings_app_lock_hw_unavailable_body)
                    DeviceAuthAvailability.UNSUPPORTED ->
                        stringResource(R.string.settings_app_lock_unsupported_body)
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = spacing.minTouchTarget)
                        .toggleable(
                            value = appLockChecked,
                            enabled = isDeviceAuthAvailable,
                            role = Role.Switch,
                            onValueChange = { targetEnabled ->
                                val activity = context.findActivity() as? FragmentActivity
                                if (activity == null) {
                                    onShowSnackbar(
                                        context.getString(R.string.snackbar_app_lock_auth_failed),
                                    )
                                    return@toggleable
                                }
                                val title = context.getString(
                                    if (targetEnabled) {
                                        R.string.biometric_prompt_enable_title
                                    } else {
                                        R.string.biometric_prompt_disable_title
                                    },
                                )
                                val subtitle = context.getString(
                                    if (targetEnabled) {
                                        R.string.biometric_prompt_enable_subtitle
                                    } else {
                                        R.string.biometric_prompt_disable_subtitle
                                    },
                                )
                                suppressNextBackgroundLock()
                                viewModel.authenticateAppLockToggle(
                                    activity = activity,
                                    title = title,
                                    subtitle = subtitle,
                                ) { authResult ->
                                    when (authResult) {
                                        AuthResult.Success -> {
                                            viewModel.setAppLockEnabled(targetEnabled)
                                            onShowSnackbar(
                                                context.getString(
                                                    if (targetEnabled) {
                                                        R.string.snackbar_app_lock_enabled
                                                    } else {
                                                        R.string.snackbar_app_lock_disabled
                                                    },
                                                ),
                                            )
                                        }

                                        AuthResult.Cancelled -> Unit

                                        AuthResult.Lockout -> {
                                            onShowSnackbar(
                                                context.getString(R.string.app_lock_error_lockout),
                                            )
                                        }

                                        AuthResult.LockoutPermanent -> {
                                            onShowSnackbar(
                                                context.getString(
                                                    R.string.app_lock_error_lockout_permanent,
                                                ),
                                            )
                                        }

                                        AuthResult.Error -> {
                                            onShowSnackbar(
                                                context.getString(
                                                    R.string.snackbar_app_lock_auth_failed,
                                                ),
                                            )
                                        }
                                    }
                                }
                            },
                        )
                        .padding(spacing.cardPadding),
                    horizontalArrangement = Arrangement.spacedBy(spacing.sm),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Fingerprint,
                        contentDescription = null,
                        tint = when {
                            !isDeviceAuthAvailable ->
                                MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
                            appLockChecked -> MaterialTheme.colorScheme.primary
                            else -> MaterialTheme.colorScheme.onSurfaceVariant
                        },
                    )
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(spacing.xxs),
                    ) {
                        Text(
                            text = stringResource(R.string.settings_app_lock_title),
                            style = MaterialTheme.typography.titleSmall,
                            color = if (isDeviceAuthAvailable) {
                                MaterialTheme.colorScheme.onSurface
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f)
                            },
                        )
                        Text(
                            text = appLockSubtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Switch(
                        checked = appLockChecked,
                        onCheckedChange = null,
                        enabled = isDeviceAuthAvailable,
                    )
                }

                if (deviceAuthAvailability == DeviceAuthAvailability.NOT_ENROLLED) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(
                                start = spacing.cardPadding,
                                end = spacing.cardPadding,
                                bottom = spacing.cardPadding,
                            ),
                    ) {
                        OutlinedButton(
                            onClick = {
                                suppressNextBackgroundLock()
                                SystemIntents.openSecuritySettings(context)
                            },
                            modifier = Modifier.heightIn(min = spacing.minTouchTarget),
                        ) {
                            Text(
                                text = stringResource(
                                    R.string.settings_app_lock_open_security_settings,
                                ),
                            )
                        }
                    }
                }

                AnimatedVisibility(visible = appLockChecked) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(
                                start = spacing.cardPadding,
                                end = spacing.cardPadding,
                                bottom = spacing.cardPadding,
                            ),
                        verticalArrangement = Arrangement.spacedBy(spacing.xs),
                    ) {
                        Text(
                            text = stringResource(R.string.settings_app_lock_timeout_label),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = stringResource(R.string.settings_app_lock_timeout_hint),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        FlowRow(
                            modifier = Modifier.selectableGroup(),
                            horizontalArrangement = Arrangement.spacedBy(spacing.xs),
                            verticalArrangement = Arrangement.spacedBy(spacing.xs),
                        ) {
                            AppLockTimeout.entries.forEach { timeout ->
                                val labelRes = when (timeout) {
                                    AppLockTimeout.IMMEDIATE ->
                                        R.string.settings_app_lock_timeout_immediate
                                    AppLockTimeout.ONE_MINUTE ->
                                        R.string.settings_app_lock_timeout_1_min
                                    AppLockTimeout.FIVE_MINUTES ->
                                        R.string.settings_app_lock_timeout_5_min
                                }
                                FilterChip(
                                    selected = uiState.preferences.appLockTimeout == timeout,
                                    onClick = { viewModel.setAppLockTimeout(timeout) },
                                    label = { Text(text = stringResource(labelRes)) },
                                    modifier = Modifier.semantics { role = Role.RadioButton },
                                )
                            }
                        }
                    }
                }

                HorizontalDivider(
                    modifier = Modifier.padding(horizontal = spacing.cardPadding),
                    color = MaterialTheme.colorScheme.outlineVariant,
                )

                // Bildschirmschutz (FLAG_SECURE: Recents-Schutz & Blockieren von Screenshots/Aufnahmen)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = spacing.minTouchTarget)
                        .toggleable(
                            value = uiState.preferences.screenProtectionEnabled,
                            role = Role.Switch,
                            onValueChange = viewModel::setScreenProtectionEnabled,
                        )
                        .padding(spacing.cardPadding),
                    horizontalArrangement = Arrangement.spacedBy(spacing.sm),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = Icons.Outlined.VisibilityOff,
                        contentDescription = null,
                        tint = if (uiState.preferences.screenProtectionEnabled) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                    )
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(spacing.xxs),
                    ) {
                        Text(
                            text = stringResource(R.string.settings_screen_protection_title),
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = stringResource(R.string.settings_screen_protection_body),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Switch(
                        checked = uiState.preferences.screenProtectionEnabled,
                        onCheckedChange = null,
                    )
                }

                HorizontalDivider(
                    modifier = Modifier.padding(horizontal = spacing.cardPadding),
                    color = MaterialTheme.colorScheme.outlineVariant,
                )

                // Backup erstellen (JSON via SAF)
                val canExportBackup = uiState.totalSubscriptionCount > 0 &&
                    !uiState.isBackupBusy &&
                    !uiState.isCsvExportBusy
                val exportSubtitle = when (uiState.totalSubscriptionCount) {
                    0 -> stringResource(R.string.settings_backup_create_empty)
                    1 -> stringResource(R.string.settings_backup_create_body_one)
                    else -> stringResource(
                        R.string.settings_backup_create_body_many,
                        uiState.totalSubscriptionCount,
                    )
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = spacing.minTouchTarget)
                        .clickable(enabled = canExportBackup, role = Role.Button) {
                            showExportTransparencyDialog = true
                        }
                        .padding(spacing.cardPadding),
                    horizontalArrangement = Arrangement.spacedBy(spacing.sm),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = Icons.Outlined.UploadFile,
                        contentDescription = null,
                        tint = if (canExportBackup) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
                        },
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.settings_backup_create_title),
                            style = MaterialTheme.typography.titleSmall,
                            color = if (canExportBackup) {
                                MaterialTheme.colorScheme.onSurface
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f)
                            },
                        )
                        Text(
                            text = exportSubtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    if (uiState.isBackupBusy) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            strokeWidth = 2.dp,
                        )
                    }
                }

                HorizontalDivider(
                    modifier = Modifier.padding(horizontal = spacing.cardPadding),
                    color = MaterialTheme.colorScheme.outlineVariant,
                )

                // Backup wiederherstellen (JSON via SAF)
                val canRestoreBackup = !uiState.isBackupBusy && !uiState.isCsvExportBusy
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = spacing.minTouchTarget)
                        .clickable(enabled = canRestoreBackup, role = Role.Button) {
                            selectedImportMode = BackupImportMode.MERGE
                            suppressNextBackgroundLock()
                            openBackupDocumentLauncher.launch(
                                arrayOf(
                                    "application/json",
                                    "text/plain",
                                    "application/octet-stream",
                                ),
                            )
                        }
                        .padding(spacing.cardPadding),
                    horizontalArrangement = Arrangement.spacedBy(spacing.sm),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Download,
                        contentDescription = null,
                        tint = if (canRestoreBackup) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
                        },
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.settings_backup_restore_title),
                            style = MaterialTheme.typography.titleSmall,
                        )
                        Text(
                            text = stringResource(R.string.settings_backup_restore_body),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }

                HorizontalDivider(
                    modifier = Modifier.padding(horizontal = spacing.cardPadding),
                    color = MaterialTheme.colorScheme.outlineVariant,
                )

                // Als CSV exportieren (Excel via SAF)
                val canExportCsv = uiState.totalSubscriptionCount > 0 &&
                    !uiState.isBackupBusy &&
                    !uiState.isCsvExportBusy
                val csvExportSubtitle = when (uiState.totalSubscriptionCount) {
                    0 -> stringResource(R.string.settings_csv_export_empty)
                    1 -> stringResource(R.string.settings_csv_export_body_one)
                    else -> stringResource(
                        R.string.settings_csv_export_body_many,
                        uiState.totalSubscriptionCount,
                    )
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = spacing.minTouchTarget)
                        .clickable(enabled = canExportCsv, role = Role.Button) {
                            showCsvExportTransparencyDialog = true
                        }
                        .padding(spacing.cardPadding),
                    horizontalArrangement = Arrangement.spacedBy(spacing.sm),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = Icons.Outlined.TableChart,
                        contentDescription = null,
                        tint = if (canExportCsv) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
                        },
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.settings_csv_export_title),
                            style = MaterialTheme.typography.titleSmall,
                            color = if (canExportCsv) {
                                MaterialTheme.colorScheme.onSurface
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f)
                            },
                        )
                        Text(
                            text = csvExportSubtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    if (uiState.isCsvExportBusy) {
                        val csvLoadingDescription = stringResource(R.string.cd_csv_export_loading)
                        CircularProgressIndicator(
                            modifier = Modifier
                                .size(20.dp)
                                .semantics { contentDescription = csvLoadingDescription },
                            strokeWidth = 2.dp,
                        )
                    }
                }

                HorizontalDivider(
                    modifier = Modifier.padding(horizontal = spacing.cardPadding),
                    color = MaterialTheme.colorScheme.outlineVariant,
                )

                val canDeleteAll = !uiState.isDeletingAll &&
                    !uiState.isBackupBusy &&
                    !uiState.isCsvExportBusy
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = spacing.minTouchTarget)
                        .clickable(enabled = canDeleteAll, role = Role.Button) {
                            deleteConfirmedCheckbox = false
                            deleteStep = 1
                        }
                        .padding(spacing.cardPadding),
                    horizontalArrangement = Arrangement.spacedBy(spacing.sm),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = Icons.Outlined.DeleteForever,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.error,
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.settings_delete_all_title),
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.error,
                        )
                        if (uiState.totalSubscriptionCount == 0) {
                            Text(
                                text = stringResource(R.string.settings_delete_all_empty),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }

            // Sektion 4: App-Updates (GitHub Releases, ohne Abo-Daten)
            SettingsSection(title = stringResource(R.string.settings_section_updates)) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = spacing.minTouchTarget)
                        .toggleable(
                            value = uiState.preferences.autoUpdateCheckEnabled,
                            role = Role.Switch,
                            onValueChange = viewModel::setAutoUpdateCheckEnabled,
                        )
                        .padding(spacing.cardPadding),
                    horizontalArrangement = Arrangement.spacedBy(spacing.sm),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.settings_auto_update_title),
                            style = MaterialTheme.typography.titleSmall,
                        )
                        Text(
                            text = stringResource(R.string.settings_auto_update_body),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Switch(
                        checked = uiState.preferences.autoUpdateCheckEnabled,
                        onCheckedChange = null,
                    )
                }

                HorizontalDivider(
                    modifier = Modifier.padding(horizontal = spacing.cardPadding),
                    color = MaterialTheme.colorScheme.outlineVariant,
                )

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(spacing.cardPadding),
                    verticalArrangement = Arrangement.spacedBy(spacing.xs),
                ) {
                    Text(
                        text = stringResource(
                            R.string.settings_update_installed_version,
                            uiState.installedVersionName.ifEmpty { BuildConfig.VERSION_NAME },
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )

                    OutlinedButton(
                        onClick = viewModel::checkForUpdatesManually,
                        enabled = uiState.updateCheckStatus !is UpdateCheckStatus.Checking,
                        modifier = Modifier.heightIn(min = spacing.minTouchTarget),
                    ) {
                        Text(text = stringResource(R.string.settings_check_update_action))
                    }

                    val statusText: String? = when (val status = uiState.updateCheckStatus) {
                        UpdateCheckStatus.Idle -> null
                        UpdateCheckStatus.Checking ->
                            stringResource(R.string.settings_update_status_checking)
                        UpdateCheckStatus.UpToDate -> stringResource(
                            R.string.settings_update_status_up_to_date,
                            uiState.installedVersionName.ifEmpty { BuildConfig.VERSION_NAME },
                        )
                        is UpdateCheckStatus.Available -> stringResource(
                            R.string.settings_update_status_available,
                            status.manifest.versionName,
                        )
                        UpdateCheckStatus.Offline ->
                            stringResource(R.string.settings_update_status_offline)
                        UpdateCheckStatus.NotConfigured ->
                            stringResource(R.string.settings_update_status_not_configured)
                        UpdateCheckStatus.Error ->
                            stringResource(R.string.settings_update_status_error)
                    }

                    if (statusText != null) {
                        val isErrorStatus = uiState.updateCheckStatus is UpdateCheckStatus.Offline ||
                            uiState.updateCheckStatus is UpdateCheckStatus.Error
                        Text(
                            text = statusText,
                            style = MaterialTheme.typography.bodySmall,
                            color = if (isErrorStatus) {
                                MaterialTheme.colorScheme.error
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                        )
                    }

                    if (uiState.updateCheckStatus is UpdateCheckStatus.Available) {
                        Button(
                            onClick = viewModel::openAvailableUpdateSheet,
                            modifier = Modifier.heightIn(min = spacing.minTouchTarget),
                        ) {
                            Text(text = stringResource(R.string.settings_update_status_open_details))
                        }
                    }
                }
            }

            // Sektion 5: Rechtliches & Info
            SettingsSection(title = stringResource(R.string.settings_section_legal)) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = spacing.minTouchTarget)
                        .clickable(role = Role.Button) { showLegalDialog = true }
                        .padding(spacing.cardPadding),
                    horizontalArrangement = Arrangement.spacedBy(spacing.sm),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Gavel,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        text = stringResource(R.string.settings_legal_notice_title),
                        style = MaterialTheme.typography.titleSmall,
                        modifier = Modifier.weight(1f),
                    )
                }

                HorizontalDivider(
                    modifier = Modifier.padding(horizontal = spacing.cardPadding),
                    color = MaterialTheme.colorScheme.outlineVariant,
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = spacing.minTouchTarget)
                        .clickable(role = Role.Button) { showPrivacyDialog = true }
                        .padding(spacing.cardPadding),
                    horizontalArrangement = Arrangement.spacedBy(spacing.sm),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = Icons.Outlined.PrivacyTip,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        text = stringResource(R.string.settings_privacy_title),
                        style = MaterialTheme.typography.titleSmall,
                        modifier = Modifier.weight(1f),
                    )
                }

                HorizontalDivider(
                    modifier = Modifier.padding(horizontal = spacing.cardPadding),
                    color = MaterialTheme.colorScheme.outlineVariant,
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(spacing.cardPadding),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = stringResource(R.string.settings_version_label),
                        style = MaterialTheme.typography.titleSmall,
                    )
                    Text(
                        text = BuildConfig.VERSION_NAME,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }

    // Backup-Export Transparenz-Dialog vor SAF-Speicherort-Auswahl
    if (showExportTransparencyDialog) {
        val bodyText = if (uiState.totalSubscriptionCount == 1) {
            stringResource(R.string.settings_backup_export_dialog_body_one)
        } else {
            stringResource(
                R.string.settings_backup_export_dialog_body_many,
                uiState.totalSubscriptionCount,
            )
        }
        AlertDialog(
            onDismissRequest = { showExportTransparencyDialog = false },
            title = { Text(text = stringResource(R.string.settings_backup_export_dialog_title)) },
            text = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState()),
                ) {
                    Text(
                        text = bodyText,
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        showExportTransparencyDialog = false
                        suppressNextBackgroundLock()
                        createBackupDocumentLauncher.launch(viewModel.buildSuggestedBackupFileName())
                    },
                    modifier = Modifier.heightIn(min = spacing.minTouchTarget),
                ) {
                    Text(text = stringResource(R.string.settings_backup_choose_location))
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { showExportTransparencyDialog = false },
                    modifier = Modifier.heightIn(min = spacing.minTouchTarget),
                ) {
                    Text(text = stringResource(R.string.action_cancel))
                }
            },
        )
    }

    // CSV-Export Transparenz-Dialog vor SAF-Speicherort-Auswahl
    if (showCsvExportTransparencyDialog) {
        val bodyText = if (uiState.totalSubscriptionCount == 1) {
            stringResource(R.string.settings_csv_export_dialog_body_one)
        } else {
            stringResource(
                R.string.settings_csv_export_dialog_body_many,
                uiState.totalSubscriptionCount,
            )
        }
        AlertDialog(
            onDismissRequest = { showCsvExportTransparencyDialog = false },
            title = { Text(text = stringResource(R.string.settings_csv_export_dialog_title)) },
            text = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState()),
                ) {
                    Text(
                        text = bodyText,
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        showCsvExportTransparencyDialog = false
                        suppressNextBackgroundLock()
                        createCsvDocumentLauncher.launch(viewModel.buildSuggestedCsvFileName())
                    },
                    modifier = Modifier.heightIn(min = spacing.minTouchTarget),
                ) {
                    Text(text = stringResource(R.string.settings_csv_choose_location))
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { showCsvExportTransparencyDialog = false },
                    modifier = Modifier.heightIn(min = spacing.minTouchTarget),
                ) {
                    Text(text = stringResource(R.string.action_cancel))
                }
            },
        )
    }

    // Backup-Import Fehler-Dialog
    uiState.backupImportError?.let { error ->
        val errorMessage = when (error) {
            BackupError.INVALID_FORMAT -> stringResource(R.string.error_backup_invalid_format)
            BackupError.FILE_TOO_LARGE -> stringResource(R.string.error_backup_file_too_large)
            BackupError.UNSUPPORTED_VERSION -> stringResource(R.string.error_backup_unsupported_version)
            BackupError.CORRUPTED_DATA -> stringResource(R.string.error_backup_corrupted_data)
            BackupError.EMPTY_FILE -> stringResource(R.string.error_backup_empty_file)
        }
        AlertDialog(
            onDismissRequest = viewModel::dismissBackupErrorDialog,
            title = { Text(text = stringResource(R.string.error_backup_import_title)) },
            text = { Text(text = errorMessage) },
            confirmButton = {
                TextButton(
                    onClick = viewModel::dismissBackupErrorDialog,
                    modifier = Modifier.heightIn(min = spacing.minTouchTarget),
                ) {
                    Text(text = stringResource(R.string.action_close))
                }
            },
        )
    }

    // Backup-Wiederherstellung Vorschau-Dialog
    uiState.pendingRestorePayload?.let { payload ->
        val exportDateText = DateFormatter.formatShort(
            payload.exportedAt.atZone(ZoneId.systemDefault()).toLocalDate(),
        )
        val previewText = if (payload.subscriptions.size == 1) {
            stringResource(R.string.settings_backup_restore_preview_one, exportDateText)
        } else {
            stringResource(
                R.string.settings_backup_restore_preview_many,
                exportDateText,
                payload.subscriptions.size,
            )
        }
        val hasExistingSubscriptions = uiState.totalSubscriptionCount > 0
        val effectiveMode = if (hasExistingSubscriptions) selectedImportMode else BackupImportMode.MERGE
        val isReplaceSelected = hasExistingSubscriptions && effectiveMode == BackupImportMode.REPLACE

        AlertDialog(
            onDismissRequest = viewModel::dismissRestoreDialog,
            title = { Text(text = stringResource(R.string.settings_backup_restore_dialog_title)) },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(spacing.sm),
                ) {
                    Text(
                        text = previewText,
                        style = MaterialTheme.typography.bodyMedium,
                    )

                    if (hasExistingSubscriptions) {
                        Column(
                            modifier = Modifier.selectableGroup(),
                            verticalArrangement = Arrangement.spacedBy(spacing.xs),
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = spacing.minTouchTarget)
                                    .selectable(
                                        selected = selectedImportMode == BackupImportMode.MERGE,
                                        role = Role.RadioButton,
                                        onClick = { selectedImportMode = BackupImportMode.MERGE },
                                    ),
                                verticalAlignment = Alignment.Top,
                                horizontalArrangement = Arrangement.spacedBy(spacing.xs),
                            ) {
                                RadioButton(
                                    selected = selectedImportMode == BackupImportMode.MERGE,
                                    onClick = null,
                                )
                                Column(verticalArrangement = Arrangement.spacedBy(spacing.xxs)) {
                                    Text(
                                        text = stringResource(R.string.settings_backup_restore_mode_merge_title),
                                        style = MaterialTheme.typography.titleSmall,
                                    )
                                    Text(
                                        text = stringResource(R.string.settings_backup_restore_mode_merge_body),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }

                            val replaceBody = if (uiState.totalSubscriptionCount == 1) {
                                stringResource(R.string.settings_backup_restore_mode_replace_body_one)
                            } else {
                                stringResource(
                                    R.string.settings_backup_restore_mode_replace_body_many,
                                    uiState.totalSubscriptionCount,
                                )
                            }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = spacing.minTouchTarget)
                                    .selectable(
                                        selected = selectedImportMode == BackupImportMode.REPLACE,
                                        role = Role.RadioButton,
                                        onClick = { selectedImportMode = BackupImportMode.REPLACE },
                                    ),
                                verticalAlignment = Alignment.Top,
                                horizontalArrangement = Arrangement.spacedBy(spacing.xs),
                            ) {
                                RadioButton(
                                    selected = selectedImportMode == BackupImportMode.REPLACE,
                                    onClick = null,
                                )
                                Column(verticalArrangement = Arrangement.spacedBy(spacing.xxs)) {
                                    Text(
                                        text = stringResource(R.string.settings_backup_restore_mode_replace_title),
                                        style = MaterialTheme.typography.titleSmall,
                                    )
                                    Text(
                                        text = replaceBody,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }

                        if (isReplaceSelected) {
                            Text(
                                text = stringResource(R.string.settings_backup_restore_replace_warning),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error,
                                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                            )
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.confirmImport(effectiveMode) { result ->
                            result.onSuccess { importResult ->
                                val message = when {
                                    importResult.mode == BackupImportMode.REPLACE || !hasExistingSubscriptions -> {
                                        if (importResult.addedCount == 1) {
                                            context.getString(R.string.snackbar_backup_restored_one)
                                        } else {
                                            context.getString(
                                                R.string.snackbar_backup_restored_many,
                                                importResult.addedCount,
                                            )
                                        }
                                    }

                                    importResult.addedCount == 0 && importResult.skippedCount > 0 -> {
                                        context.getString(
                                            R.string.snackbar_backup_merged_all_existing,
                                            importResult.skippedCount,
                                        )
                                    }

                                    importResult.addedCount > 0 && importResult.skippedCount > 0 -> {
                                        context.getString(
                                            R.string.snackbar_backup_merged_mixed,
                                            importResult.addedCount,
                                            importResult.skippedCount,
                                        )
                                    }

                                    importResult.addedCount == 1 -> {
                                        context.getString(R.string.snackbar_backup_merged_added_one)
                                    }

                                    else -> {
                                        context.getString(
                                            R.string.snackbar_backup_merged_added_many,
                                            importResult.addedCount,
                                        )
                                    }
                                }
                                onShowSnackbar(message)
                            }.onFailure {
                                onShowSnackbar(context.getString(R.string.error_backup_corrupted_data))
                            }
                        }
                    },
                    modifier = Modifier.heightIn(min = spacing.minTouchTarget),
                    colors = if (isReplaceSelected) {
                        ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.error,
                            contentColor = MaterialTheme.colorScheme.onError,
                        )
                    } else {
                        ButtonDefaults.buttonColors()
                    },
                ) {
                    Text(
                        text = stringResource(
                            if (isReplaceSelected) {
                                R.string.settings_backup_restore_confirm_replace
                            } else {
                                R.string.settings_backup_restore_confirm_merge
                            },
                        ),
                    )
                }
            },
            dismissButton = {
                TextButton(
                    onClick = viewModel::dismissRestoreDialog,
                    modifier = Modifier.heightIn(min = spacing.minTouchTarget),
                ) {
                    Text(text = stringResource(R.string.action_cancel))
                }
            },
        )
    }

    // Update-Bottom-Sheet (Download, SHA-256/Signatur-Verifizierung, Installation)
    uiState.updateSheetState?.let { sheetState ->
        UpdateSheet(
            installedVersionName = uiState.installedVersionName.ifEmpty { BuildConfig.VERSION_NAME },
            state = sheetState,
            onStartDownload = viewModel::startUpdateDownload,
            onCancelDownload = viewModel::cancelUpdateDownload,
            onOpenInstallPermissionSettings = {
                suppressNextBackgroundLock()
                viewModel.openUnknownSourcesSettings(context)
            },
            onTriggerInstall = { viewModel.launchUpdateInstall(context) },
            onLaterClick = {
                viewModel.dismissUpdateSheet()
                viewModel.dismissUpdateBanner()
            },
            onDismiss = viewModel::dismissUpdateSheet,
        )
    }

    // Alle Daten löschen – Schritt 1 (kontextabhängiger Text für 0 / 1 / N Abos)
    if (deleteStep == 1) {
        val step1Body = when (uiState.totalSubscriptionCount) {
            0 -> stringResource(R.string.settings_delete_all_step1_body_zero)
            1 -> stringResource(R.string.settings_delete_all_step1_body_one)
            else -> stringResource(
                R.string.settings_delete_all_step1_body,
                uiState.totalSubscriptionCount,
            )
        }
        DestructiveConfirmDialog(
            title = stringResource(R.string.settings_delete_all_step1_title),
            body = step1Body,
            confirmLabel = stringResource(R.string.action_continue),
            onConfirm = { deleteStep = 2 },
            onDismiss = { deleteStep = 0 },
        )
    }

    // Alle Daten löschen – Schritt 2 mit eigenem Unwiderruflichkeits-Text & Pflicht-Checkbox
    if (deleteStep == 2) {
        DestructiveConfirmDialog(
            title = stringResource(R.string.settings_delete_all_step2_title),
            body = stringResource(R.string.settings_delete_all_step2_body),
            confirmLabel = stringResource(R.string.settings_delete_all_step2_confirm),
            confirmEnabled = deleteConfirmedCheckbox,
            extraContent = {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = spacing.minTouchTarget)
                        .toggleable(
                            value = deleteConfirmedCheckbox,
                            role = Role.Checkbox,
                            onValueChange = { deleteConfirmedCheckbox = it },
                        ),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(spacing.xs),
                ) {
                    Checkbox(
                        checked = deleteConfirmedCheckbox,
                        onCheckedChange = null,
                    )
                    Text(
                        text = stringResource(R.string.settings_delete_all_step2_checkbox),
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
            },
            onConfirm = {
                deleteStep = 0
                viewModel.deleteAllData {
                    onShowSnackbar(context.getString(R.string.snackbar_all_deleted))
                }
            },
            onDismiss = { deleteStep = 0 },
        )
    }

    if (showLegalDialog) {
        AlertDialog(
            onDismissRequest = { showLegalDialog = false },
            title = { Text(text = stringResource(R.string.settings_legal_notice_title)) },
            text = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState()),
                ) {
                    Text(
                        text = stringResource(R.string.legal_disclaimer),
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = { showLegalDialog = false },
                    modifier = Modifier.heightIn(min = spacing.minTouchTarget),
                ) {
                    Text(text = stringResource(R.string.action_close))
                }
            },
        )
    }

    if (showPrivacyDialog) {
        AlertDialog(
            onDismissRequest = { showPrivacyDialog = false },
            title = { Text(text = stringResource(R.string.settings_privacy_title)) },
            text = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState()),
                ) {
                    Text(
                        text = stringResource(R.string.settings_privacy_body),
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = { showPrivacyDialog = false },
                    modifier = Modifier.heightIn(min = spacing.minTouchTarget),
                ) {
                    Text(text = stringResource(R.string.action_close))
                }
            },
        )
    }
}

@Composable
private fun SettingsSection(
    title: String,
    content: @Composable () -> Unit,
) {
    val spacing = AboKillerTheme.spacing
    Column(verticalArrangement = Arrangement.spacedBy(spacing.xs)) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.semantics { heading() },
        )
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = MaterialTheme.shapes.medium,
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                content()
            }
        }
    }
}
