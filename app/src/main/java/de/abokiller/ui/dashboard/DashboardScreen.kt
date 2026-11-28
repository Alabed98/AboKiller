package de.abokiller.ui.dashboard

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ReceiptLong
import androidx.compose.material.icons.outlined.EventAvailable
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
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
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import de.abokiller.R
import de.abokiller.ui.components.BannerSeverity
import de.abokiller.ui.components.CategoryBreakdownCard
import de.abokiller.ui.components.EmptyStateView
import de.abokiller.ui.components.InlineWarningBanner
import de.abokiller.ui.components.MonthlyCostHeroCard
import de.abokiller.ui.components.NextDeadlineBannerCard
import de.abokiller.ui.components.UpdateBannerCard
import de.abokiller.ui.components.UpdateSheet
import de.abokiller.ui.navigation.SubscriptionTab
import de.abokiller.ui.navigation.SystemIntents
import de.abokiller.ui.theme.AboKillerTheme

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DashboardScreen(
    onOpenSubscription: (Long) -> Unit,
    onAddSubscription: () -> Unit,
    onOpenSubscriptionsTab: (SubscriptionTab) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: DashboardViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val spacing = AboKillerTheme.spacing
    val horizontalPadding = if (LocalConfiguration.current.screenWidthDp >= 600) {
        spacing.screenHorizontalExpanded
    } else {
        spacing.screenHorizontalCompact
    }

    var notificationsEnabled by remember {
        mutableStateOf(SystemIntents.isNotificationPermissionGranted(context))
    }
    var requestedInSession by rememberSaveable { mutableStateOf(false) }

    DisposableEffect(lifecycleOwner, context) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                notificationsEnabled = SystemIntents.isNotificationPermissionGranted(context)
                viewModel.onResumeCheckInstallPermission(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        // Nach Ablehnung im Systemdialog bewusst in der App bleiben (kein automatischer Redirect)
        notificationsEnabled = granted && SystemIntents.isNotificationPermissionGranted(context)
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        topBar = {
            TopAppBar(
                title = { Text(text = stringResource(R.string.app_name)) },
            )
        },
    ) { innerPadding ->
        when {
            uiState.isLoading -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding),
                    contentAlignment = Alignment.Center,
                ) {
                    CircularProgressIndicator()
                }
            }

            uiState.totalSubscriptionCount == 0 -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding),
                    contentAlignment = Alignment.Center,
                ) {
                    EmptyStateView(
                        icon = Icons.AutoMirrored.Outlined.ReceiptLong,
                        title = stringResource(R.string.dashboard_empty_title),
                        description = stringResource(R.string.dashboard_empty_body),
                        primaryActionLabel = stringResource(R.string.action_first_subscription),
                        onPrimaryAction = onAddSubscription,
                    )
                }
            }

            uiState.activeSubscriptionCount == 0 -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding),
                    contentAlignment = Alignment.Center,
                ) {
                    val noActiveDescription = if (uiState.inactiveSubscriptionCount == 1) {
                        stringResource(R.string.dashboard_no_active_body_one)
                    } else {
                        stringResource(
                            R.string.dashboard_no_active_body,
                            uiState.inactiveSubscriptionCount,
                        )
                    }
                    EmptyStateView(
                        icon = Icons.Outlined.EventAvailable,
                        title = stringResource(R.string.dashboard_no_active_title),
                        description = noActiveDescription,
                        primaryActionLabel = stringResource(R.string.action_add_subscription),
                        onPrimaryAction = onAddSubscription,
                        secondaryActionLabel = stringResource(R.string.dashboard_view_inactive),
                        onSecondaryAction = { onOpenSubscriptionsTab(uiState.preferredInactiveTab) },
                    )
                }
            }

            else -> {
                val showNotificationBanner = !notificationsEnabled && uiState.hasActiveRemindersConfigured
                val updateManifest = uiState.availableUpdateBanner

                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding),
                    contentPadding = PaddingValues(
                        start = horizontalPadding,
                        end = horizontalPadding,
                        top = spacing.sm,
                        bottom = spacing.fabListClearance,
                    ),
                    verticalArrangement = Arrangement.spacedBy(spacing.sectionGap),
                ) {
                    if (showNotificationBanner) {
                        item(key = "notification_permission_banner") {
                            val canRequestRuntime = SystemIntents.canRequestRuntimeNotificationPermission(
                                context = context,
                                wasRequestedBefore = uiState.notificationPermissionPromptShown || requestedInSession,
                            )
                            InlineWarningBanner(
                                severity = BannerSeverity.Warning,
                                title = stringResource(R.string.permission_banner_title),
                                body = stringResource(R.string.permission_banner_body),
                                actionLabel = if (canRequestRuntime) {
                                    stringResource(R.string.permission_banner_action_enable)
                                } else {
                                    stringResource(R.string.permission_banner_action_settings)
                                },
                                onActionClick = {
                                    if (canRequestRuntime && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                        requestedInSession = true
                                        viewModel.markNotificationPermissionPromptShown()
                                        notificationPermissionLauncher.launch(
                                            Manifest.permission.POST_NOTIFICATIONS,
                                        )
                                    } else {
                                        SystemIntents.openNotificationSettings(context)
                                    }
                                },
                            )
                        }
                    } else if (updateManifest != null) {
                        // Update-Banner nur anzeigen, wenn kein POST_NOTIFICATIONS-Warnbanner aktiv ist (Fristschutz hat Vorrang).
                        item(key = "app_update_banner") {
                            UpdateBannerCard(
                                versionName = updateManifest.versionName,
                                onReviewClick = viewModel::openUpdateSheet,
                                onDismissClick = viewModel::dismissUpdateBanner,
                            )
                        }
                    }

                    // Sektion 1: Als Nächstes kündigen
                    item(key = "section_upcoming_header") {
                        Column(verticalArrangement = Arrangement.spacedBy(spacing.sm)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = stringResource(R.string.dashboard_section_upcoming),
                                    style = MaterialTheme.typography.titleLarge,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier
                                        .weight(1f)
                                        .semantics { heading() },
                                )
                                TextButton(
                                    onClick = { onOpenSubscriptionsTab(SubscriptionTab.ACTIVE) },
                                    modifier = Modifier.heightIn(min = spacing.minTouchTarget),
                                ) {
                                    Text(text = stringResource(R.string.action_view_all))
                                }
                            }

                            if (uiState.activeWithDeadlineCount == 0 && uiState.missingDeadlineCount == 0) {
                                InlineWarningBanner(
                                    severity = BannerSeverity.Info,
                                    title = stringResource(R.string.dashboard_all_monthly_cancellable_title),
                                    body = stringResource(R.string.dashboard_all_monthly_cancellable_body),
                                )
                            } else if (uiState.activeWithDeadlineCount == 0) {
                                InlineWarningBanner(
                                    severity = BannerSeverity.Info,
                                    title = stringResource(R.string.dashboard_no_deadlines_title),
                                    body = stringResource(R.string.dashboard_no_deadlines_body),
                                    actionLabel = stringResource(R.string.dashboard_no_deadlines_action),
                                    onActionClick = { onOpenSubscriptionsTab(SubscriptionTab.ACTIVE) },
                                )
                            } else if (!uiState.hasDeadlineWithin30Days) {
                                InlineWarningBanner(
                                    severity = BannerSeverity.Info,
                                    title = stringResource(R.string.dashboard_all_clear_title),
                                    body = stringResource(R.string.dashboard_all_clear_body),
                                )
                            }
                        }
                    }

                    if (uiState.upcomingDeadlines.isNotEmpty()) {
                        items(
                            items = uiState.upcomingDeadlines,
                            key = { "deadline_${it.subscription.id}" },
                        ) { item ->
                            NextDeadlineBannerCard(
                                subscription = item.subscription,
                                deadlineState = item.deadlineState,
                                onClick = { onOpenSubscription(item.subscription.id) },
                            )
                        }
                    }

                    if (uiState.activeWithDeadlineCount > 0 && uiState.missingDeadlineCount > 0) {
                        item(key = "missing_deadlines_hint") {
                            val hintText = if (uiState.missingDeadlineCount == 1) {
                                stringResource(R.string.dashboard_missing_deadlines_one)
                            } else {
                                stringResource(
                                    R.string.dashboard_missing_deadlines_many,
                                    uiState.missingDeadlineCount,
                                )
                            }
                            InlineWarningBanner(
                                severity = BannerSeverity.Info,
                                title = stringResource(R.string.deadline_missing),
                                body = hintText,
                                actionLabel = stringResource(R.string.dashboard_no_deadlines_action),
                                onActionClick = { onOpenSubscriptionsTab(SubscriptionTab.ACTIVE) },
                            )
                        }
                    }

                    // Sektion 2: Kostenübersicht
                    item(key = "section_costs") {
                        Column(verticalArrangement = Arrangement.spacedBy(spacing.sm)) {
                            Text(
                                text = stringResource(R.string.dashboard_section_costs),
                                style = MaterialTheme.typography.titleLarge,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.semantics { heading() },
                            )
                            MonthlyCostHeroCard(costSummary = uiState.costSummary)
                        }
                    }

                    // Sektion 3: Ausgaben nach Kategorie
                    if (uiState.costSummary.categoryBreakdowns.isNotEmpty()) {
                        item(key = "section_categories") {
                            Column(verticalArrangement = Arrangement.spacedBy(spacing.sm)) {
                                Text(
                                    text = stringResource(R.string.dashboard_section_categories),
                                    style = MaterialTheme.typography.titleLarge,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.semantics { heading() },
                                )
                                CategoryBreakdownCard(
                                    breakdowns = uiState.costSummary.categoryBreakdowns,
                                    monthlyTotalCents = uiState.costSummary.monthlyTotalCents,
                                )
                            }
                        }
                    }

                    // Dezenter Hinweis auf ausgeblendete inaktive Abos
                    if (uiState.inactiveSubscriptionCount > 0) {
                        item(key = "inactive_hidden_link") {
                            val label = if (uiState.inactiveSubscriptionCount == 1) {
                                stringResource(R.string.dashboard_inactive_hidden_one)
                            } else {
                                stringResource(
                                    R.string.dashboard_inactive_hidden_many,
                                    uiState.inactiveSubscriptionCount,
                                )
                            }
                            TextButton(
                                onClick = { onOpenSubscriptionsTab(uiState.preferredInactiveTab) },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = spacing.minTouchTarget),
                            ) {
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.bodyMedium,
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    // Update-Bottom-Sheet (Download, SHA-256/Signatur-Verifizierung, Installation)
    uiState.updateSheetState?.let { sheetState ->
        UpdateSheet(
            installedVersionName = uiState.installedVersionName,
            state = sheetState,
            onStartDownload = viewModel::startUpdateDownload,
            onCancelDownload = viewModel::cancelUpdateDownload,
            onOpenInstallPermissionSettings = { viewModel.openUnknownSourcesSettings(context) },
            onTriggerInstall = { viewModel.launchUpdateInstall(context) },
            onLaterClick = {
                viewModel.dismissUpdateSheet()
                viewModel.dismissUpdateBanner()
            },
            onDismiss = viewModel::dismissUpdateSheet,
        )
    }
}
