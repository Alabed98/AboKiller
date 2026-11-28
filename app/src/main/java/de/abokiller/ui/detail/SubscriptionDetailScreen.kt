package de.abokiller.ui.detail

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.outlined.Archive
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.EventBusy
import androidx.compose.material.icons.outlined.MailOutline
import androidx.compose.material.icons.outlined.SwapHoriz
import androidx.compose.material.icons.outlined.Upgrade
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import de.abokiller.R
import de.abokiller.domain.model.BillingInterval
import de.abokiller.domain.model.Subscription
import de.abokiller.domain.model.SubscriptionStatus
import de.abokiller.ui.components.BannerSeverity
import de.abokiller.ui.components.CancellationTemplateSheet
import de.abokiller.ui.components.CurrencyFormatter
import de.abokiller.ui.components.DateFormatter
import de.abokiller.ui.components.DeadlineStatusBadge
import de.abokiller.ui.components.DestructiveConfirmDialog
import de.abokiller.ui.components.EmptyStateView
import de.abokiller.ui.components.InlineWarningBanner
import de.abokiller.ui.components.MonthlyCancellableBadge
import de.abokiller.ui.components.TrialBadge
import de.abokiller.ui.components.descriptionRes
import de.abokiller.ui.components.icon
import de.abokiller.ui.components.labelRes
import de.abokiller.ui.components.shortLabelRes
import de.abokiller.ui.navigation.SystemIntents
import de.abokiller.ui.theme.AboKillerTheme

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SubscriptionDetailScreen(
    onNavigateBack: () -> Unit,
    onNavigateToDashboard: () -> Unit,
    onEditSubscription: (Long) -> Unit,
    onShowSnackbar: (message: String, actionLabel: String?, onAction: (suspend () -> Unit)?) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: SubscriptionDetailViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val spacing = AboKillerTheme.spacing
    val numericStyles = AboKillerTheme.numericStyles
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
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        notificationsEnabled = granted && SystemIntents.isNotificationPermissionGranted(context)
        if (notificationsEnabled) {
            onShowSnackbar(context.getString(R.string.snackbar_notifications_enabled), null, null)
        }
    }

    var showStatusSheet by remember { mutableStateOf(false) }
    var showCancellationSheet by remember { mutableStateOf(false) }
    var showDeleteDialog by remember { mutableStateOf(false) }
    var showOpenLinkDialog by remember { mutableStateOf(false) }

    val subscription = uiState.subscription

    Scaffold(
        modifier = modifier.fillMaxSize(),
        topBar = {
            TopAppBar(
                title = { Text(text = stringResource(R.string.detail_title)) },
                navigationIcon = {
                    IconButton(
                        onClick = onNavigateBack,
                        modifier = Modifier.sizeIn(
                            minWidth = spacing.minTouchTarget,
                            minHeight = spacing.minTouchTarget,
                        ),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                            contentDescription = stringResource(R.string.action_back),
                        )
                    }
                },
                actions = {
                    if (subscription != null) {
                        IconButton(
                            onClick = { onEditSubscription(subscription.id) },
                            modifier = Modifier.sizeIn(
                                minWidth = spacing.minTouchTarget,
                                minHeight = spacing.minTouchTarget,
                            ),
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Edit,
                                contentDescription = stringResource(R.string.action_edit),
                            )
                        }
                    }
                },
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

            subscription == null -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding),
                    contentAlignment = Alignment.Center,
                ) {
                    EmptyStateView(
                        icon = Icons.Outlined.EventBusy,
                        title = stringResource(R.string.detail_not_found_title),
                        description = stringResource(R.string.detail_not_found_body),
                        primaryActionLabel = stringResource(R.string.detail_back_to_dashboard),
                        onPrimaryAction = onNavigateToDashboard,
                    )
                }
            }

            else -> {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = horizontalPadding, vertical = spacing.sm)
                        .navigationBarsPadding(),
                    verticalArrangement = Arrangement.spacedBy(spacing.sectionGap),
                ) {
                    // Header-Karte: Identität, Status, Probeabo-Badge & Preis
                    DetailHeaderCard(
                        subscription = subscription,
                        monthlyCents = uiState.normalizedCost?.monthlyCents,
                        yearlyCents = uiState.normalizedCost?.yearlyCents,
                        moneyRowStyle = numericStyles.moneyHero,
                        moneySubStyle = numericStyles.moneySub,
                    )

                    // Hinweis bei möglicherweise abgelaufenem aktivem Probeabo
                    if (uiState.isTrialExpired) {
                        InlineWarningBanner(
                            severity = BannerSeverity.Warning,
                            title = stringResource(R.string.detail_trial_expired_title),
                            body = stringResource(R.string.detail_trial_expired_body),
                        )
                    }

                    // Sektion: Kündigung & Erinnerungen
                    Column(verticalArrangement = Arrangement.spacedBy(spacing.sm)) {
                        Text(
                            text = stringResource(R.string.detail_section_deadline),
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.semantics { heading() },
                        )

                        if (
                            !notificationsEnabled &&
                            subscription.status.isActiveForCostsAndReminders &&
                            subscription.cancellationDeadline != null &&
                            subscription.reminderDaysBefore.isNotEmpty()
                        ) {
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

                        val isEffectiveMonthlyCancellable =
                            subscription.isMonthlyCancellable && !subscription.isTrial

                        if (!subscription.status.isActiveForCostsAndReminders) {
                            InlineWarningBanner(
                                severity = BannerSeverity.Info,
                                title = stringResource(subscription.status.labelRes()),
                                body = stringResource(R.string.detail_inactive_reminders_info),
                            )
                        } else if (subscription.cancellationDeadline == null && isEffectiveMonthlyCancellable) {
                            InlineWarningBanner(
                                severity = BannerSeverity.Info,
                                title = stringResource(R.string.detail_monthly_cancellable_title),
                                body = stringResource(R.string.detail_monthly_cancellable_body),
                                actionLabel = stringResource(R.string.detail_monthly_cancellable_action),
                                onActionClick = { onEditSubscription(subscription.id) },
                            )
                        } else if (subscription.cancellationDeadline == null) {
                            InlineWarningBanner(
                                severity = BannerSeverity.Info,
                                title = stringResource(R.string.detail_no_deadline_title),
                                body = stringResource(R.string.dashboard_no_deadlines_body),
                                actionLabel = stringResource(R.string.detail_no_deadline_action),
                                onActionClick = { onEditSubscription(subscription.id) },
                            )
                        } else {
                            Surface(
                                modifier = Modifier.fillMaxWidth(),
                                shape = MaterialTheme.shapes.medium,
                                color = MaterialTheme.colorScheme.surfaceContainerLow,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(spacing.cardPadding),
                                    verticalArrangement = Arrangement.spacedBy(spacing.sm),
                                ) {
                                    DeadlineStatusBadge(deadlineState = uiState.deadlineState)

                                    DetailKeyValueRow(
                                        label = stringResource(
                                            when {
                                                subscription.isTrial -> R.string.editor_field_deadline_trial
                                                isEffectiveMonthlyCancellable ->
                                                    R.string.detail_reminder_date_label
                                                else -> R.string.detail_deadline_label
                                            },
                                        ),
                                        value = DateFormatter.formatShort(subscription.cancellationDeadline),
                                    )

                                    val remindersText = formatRemindersSummary(
                                        daysBefore = subscription.reminderDaysBefore,
                                        hour = uiState.reminderHour,
                                        minute = uiState.reminderMinute,
                                    )

                                    DetailKeyValueRow(
                                        label = stringResource(R.string.detail_reminders_label),
                                        value = remindersText,
                                    )

                                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                                    Text(
                                        text = stringResource(R.string.legal_disclaimer_short),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                    }

                    // Schnellaktionen
                    Column(verticalArrangement = Arrangement.spacedBy(spacing.xs)) {
                        if (subscription.status.isActiveForCostsAndReminders) {
                            Button(
                                onClick = {
                                    viewModel.changeStatus(SubscriptionStatus.CANCELLED) { previous, name ->
                                        onShowSnackbar(
                                            context.getString(R.string.snackbar_marked_cancelled, name),
                                            context.getString(R.string.action_undo),
                                        ) {
                                            viewModel.restoreStatus(previous)
                                        }
                                    }
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = spacing.minTouchTarget),
                            ) {
                                Text(text = stringResource(R.string.detail_action_mark_cancelled))
                            }
                        }

                        // Offline-Kündigungsvorlage für aktive und pausierte Abos
                        if (
                            subscription.status == SubscriptionStatus.ACTIVE ||
                            subscription.status == SubscriptionStatus.PAUSED
                        ) {
                            FilledTonalButton(
                                onClick = { showCancellationSheet = true },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = spacing.minTouchTarget),
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.MailOutline,
                                    contentDescription = null,
                                    modifier = Modifier
                                        .padding(end = spacing.xs)
                                        .size(18.dp),
                                )
                                Text(text = stringResource(R.string.detail_action_prepare_cancellation))
                            }
                        }

                        // 1-Tipp-Umwandlung Probeabo -> reguläres Abo mit Undo-Snackbar
                        if (subscription.isTrial && subscription.status.isActiveForCostsAndReminders) {
                            OutlinedButton(
                                onClick = {
                                    viewModel.convertTrialToRegular { name ->
                                        onShowSnackbar(
                                            context.getString(R.string.snackbar_converted_to_regular, name),
                                            context.getString(R.string.action_undo),
                                        ) {
                                            viewModel.restoreTrialState(wasTrial = true)
                                        }
                                    }
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = spacing.minTouchTarget),
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Upgrade,
                                    contentDescription = null,
                                    modifier = Modifier
                                        .padding(end = spacing.xs)
                                        .size(18.dp),
                                )
                                Text(text = stringResource(R.string.detail_action_convert_to_regular))
                            }
                        }

                        OutlinedButton(
                            onClick = { showStatusSheet = true },
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = spacing.minTouchTarget),
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.SwapHoriz,
                                contentDescription = null,
                                modifier = Modifier
                                    .padding(end = spacing.xs)
                                    .size(18.dp),
                            )
                            Text(text = stringResource(R.string.detail_action_change_status))
                        }

                        if (uiState.safeCancellationHost != null && !subscription.cancellationUrl.isNullOrBlank()) {
                            FilledTonalButton(
                                onClick = { showOpenLinkDialog = true },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = spacing.minTouchTarget),
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Outlined.OpenInNew,
                                    contentDescription = null,
                                    modifier = Modifier
                                        .padding(end = spacing.xs)
                                        .size(18.dp),
                                )
                                Text(text = stringResource(R.string.detail_action_open_link))
                            }
                        }
                    }

                    // Sektion: Vertragsdetails (nur befüllte Felder)
                    Column(verticalArrangement = Arrangement.spacedBy(spacing.sm)) {
                        Text(
                            text = stringResource(R.string.detail_section_contract),
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.semantics { heading() },
                        )

                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = MaterialTheme.shapes.medium,
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(spacing.cardPadding),
                                verticalArrangement = Arrangement.spacedBy(spacing.sm),
                            ) {
                                DetailKeyValueRow(
                                    label = stringResource(R.string.detail_field_category),
                                    value = stringResource(subscription.category.labelRes()),
                                )
                                if (subscription.isMonthlyCancellable && !subscription.isTrial) {
                                    DetailKeyValueRow(
                                        label = stringResource(R.string.detail_cancellability_label),
                                        value = stringResource(R.string.monthly_cancellable_badge),
                                    )
                                }
                                subscription.provider?.takeIf { it.isNotBlank() }?.let { provider ->
                                    DetailKeyValueRow(
                                        label = stringResource(R.string.editor_field_provider),
                                        value = provider,
                                    )
                                }
                                subscription.customerNumber?.takeIf { it.isNotBlank() }?.let { customerNumber ->
                                    DetailKeyValueRow(
                                        label = stringResource(R.string.editor_field_customer_number),
                                        value = customerNumber,
                                    )
                                }
                                subscription.cancellationEmail?.takeIf { it.isNotBlank() }?.let { email ->
                                    DetailKeyValueRow(
                                        label = stringResource(R.string.editor_field_cancellation_email),
                                        value = email,
                                    )
                                }
                                subscription.nextPaymentDate?.let { date ->
                                    DetailKeyValueRow(
                                        label = stringResource(R.string.editor_field_next_payment),
                                        value = DateFormatter.formatShort(date),
                                    )
                                }
                                subscription.startDate?.let { date ->
                                    DetailKeyValueRow(
                                        label = stringResource(R.string.editor_field_start_date),
                                        value = DateFormatter.formatShort(date),
                                    )
                                }
                                subscription.contractEndDate?.let { date ->
                                    DetailKeyValueRow(
                                        label = stringResource(R.string.editor_field_contract_end),
                                        value = DateFormatter.formatShort(date),
                                    )
                                }
                                subscription.noticePeriodText?.takeIf { it.isNotBlank() }?.let { notice ->
                                    DetailKeyValueRow(
                                        label = stringResource(R.string.editor_field_notice_period),
                                        value = notice,
                                    )
                                }
                                DetailKeyValueRow(
                                    label = stringResource(R.string.editor_field_auto_renew),
                                    value = stringResource(
                                        if (subscription.autoRenew) {
                                            R.string.detail_auto_renew_yes
                                        } else {
                                            R.string.detail_auto_renew_no
                                        },
                                    ),
                                )
                                subscription.notes?.takeIf { it.isNotBlank() }?.let { notes ->
                                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                                    DetailKeyValueRow(
                                        label = stringResource(R.string.editor_field_notes),
                                        value = notes,
                                    )
                                }
                            }
                        }
                    }

                    // Unterer Aktionsbereich: Archivieren & Endgültig löschen
                    Column(verticalArrangement = Arrangement.spacedBy(spacing.xs)) {
                        if (subscription.status != SubscriptionStatus.ARCHIVED) {
                            OutlinedButton(
                                onClick = {
                                    viewModel.changeStatus(SubscriptionStatus.ARCHIVED) { previous, name ->
                                        onShowSnackbar(
                                            context.getString(R.string.snackbar_moved_to_archive, name),
                                            context.getString(R.string.action_undo),
                                        ) {
                                            viewModel.restoreStatus(previous)
                                        }
                                    }
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = spacing.minTouchTarget),
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Archive,
                                    contentDescription = null,
                                    modifier = Modifier
                                        .padding(end = spacing.xs)
                                        .size(18.dp),
                                )
                                Text(text = stringResource(R.string.detail_action_move_to_archive))
                            }
                        }

                        TextButton(
                            onClick = { showDeleteDialog = true },
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = spacing.minTouchTarget),
                            colors = ButtonDefaults.textButtonColors(
                                contentColor = MaterialTheme.colorScheme.error,
                            ),
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.DeleteOutline,
                                contentDescription = null,
                                modifier = Modifier
                                    .padding(end = spacing.xs)
                                    .size(18.dp),
                            )
                            Text(text = stringResource(R.string.action_delete_permanently))
                        }
                    }
                }
            }
        }
    }

    // Offline-Kündigungsvorlage (ModalBottomSheet)
    if (showCancellationSheet && subscription != null) {
        CancellationTemplateSheet(
            subscriptionName = subscription.name,
            provider = subscription.provider,
            deadline = subscription.cancellationDeadline,
            isTrial = subscription.isTrial,
            isMonthlyCancellable = subscription.isMonthlyCancellable && !subscription.isTrial,
            initialRecipientEmail = subscription.cancellationEmail,
            initialCustomerNumber = subscription.customerNumber,
            onValidateEmail = viewModel::isValidCancellationEmail,
            onCopyText = { text, saveDetails, recipientEmail, customerNumber ->
                if (saveDetails) {
                    viewModel.updateCancellationDetails(recipientEmail, customerNumber)
                }
                SystemIntents.copySensitiveTextToClipboard(
                    context = context,
                    label = context.getString(R.string.cancellation_sheet_title),
                    text = text,
                )
                showCancellationSheet = false
                onShowSnackbar(
                    context.getString(R.string.snackbar_cancellation_copied),
                    null,
                    null,
                )
            },
            onOpenEmailDraft = { recipientEmail, subject, body, saveDetails, customerNumber ->
                if (saveDetails) {
                    viewModel.updateCancellationDetails(recipientEmail, customerNumber)
                }
                val opened = SystemIntents.openCancellationEmailDraft(
                    context = context,
                    recipientEmail = recipientEmail,
                    subject = subject,
                    body = body,
                )
                if (opened) {
                    showCancellationSheet = false
                }
                opened
            },
            onDismiss = { showCancellationSheet = false },
        )
    }

    // Status-Auswahl Bottom-Sheet mit semantischer RadioButton-Rolle
    if (showStatusSheet && subscription != null) {
        ModalBottomSheet(
            onDismissRequest = { showStatusSheet = false },
            shape = MaterialTheme.shapes.extraLarge,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = spacing.lg)
                    .padding(bottom = spacing.lg),
                verticalArrangement = Arrangement.spacedBy(spacing.xs),
            ) {
                Text(
                    text = stringResource(R.string.detail_status_sheet_title),
                    style = MaterialTheme.typography.titleLarge,
                    modifier = Modifier
                        .padding(bottom = spacing.xs)
                        .semantics { heading() },
                )

                SubscriptionStatus.entries.forEach { statusOption ->
                    val isCurrent = subscription.status == statusOption
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = spacing.minTouchTarget)
                            .clip(MaterialTheme.shapes.medium)
                            .selectable(
                                selected = isCurrent,
                                role = Role.RadioButton,
                                onClick = {
                                    showStatusSheet = false
                                    viewModel.changeStatus(statusOption) { previous, _ ->
                                        onShowSnackbar(
                                            context.getString(R.string.snackbar_status_updated),
                                            context.getString(R.string.action_undo),
                                        ) {
                                            viewModel.restoreStatus(previous)
                                        }
                                    }
                                },
                            )
                            .padding(horizontal = spacing.sm, vertical = spacing.xs),
                        horizontalArrangement = Arrangement.spacedBy(spacing.sm),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(statusOption.labelRes()),
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                text = stringResource(statusOption.descriptionRes()),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        if (isCurrent) {
                            Icon(
                                imageVector = Icons.Outlined.Check,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                            )
                        }
                    }
                }
            }
        }
    }

    // Bestätigungsdialog vor externem Kündigungslink (mit Hostname)
    val safeHost = uiState.safeCancellationHost
    if (showOpenLinkDialog && subscription != null && safeHost != null) {
        AlertDialog(
            onDismissRequest = { showOpenLinkDialog = false },
            title = { Text(text = stringResource(R.string.detail_open_link_dialog_title)) },
            text = {
                Text(
                    text = stringResource(
                        R.string.detail_open_link_dialog_body,
                        safeHost,
                    ),
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showOpenLinkDialog = false
                        val opened = SystemIntents.openExternalHttpsUrl(
                            context = context,
                            rawUrl = subscription.cancellationUrl.orEmpty(),
                        )
                        if (!opened) {
                            onShowSnackbar(context.getString(R.string.error_no_browser), null, null)
                        }
                    },
                    modifier = Modifier.heightIn(min = spacing.minTouchTarget),
                ) {
                    Text(text = stringResource(R.string.detail_open_link_confirm))
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { showOpenLinkDialog = false },
                    modifier = Modifier.heightIn(min = spacing.minTouchTarget),
                ) {
                    Text(text = stringResource(R.string.action_cancel))
                }
            },
        )
    }

    // Destruktiver Löschdialog
    if (showDeleteDialog && subscription != null) {
        DestructiveConfirmDialog(
            title = stringResource(R.string.detail_delete_title, subscription.name),
            body = stringResource(R.string.detail_delete_body),
            confirmLabel = stringResource(R.string.action_delete_permanently),
            onConfirm = {
                showDeleteDialog = false
                viewModel.deleteSubscription { deletedName ->
                    onNavigateBack()
                    onShowSnackbar(
                        context.getString(R.string.snackbar_deleted, deletedName),
                        null,
                        null,
                    )
                }
            },
            onDismiss = { showDeleteDialog = false },
        )
    }
}

@Composable
private fun formatRemindersSummary(
    daysBefore: List<Int>,
    hour: Int,
    minute: Int,
): String {
    if (daysBefore.isEmpty()) {
        return stringResource(R.string.detail_reminders_none)
    }

    val context = LocalContext.current
    val timeText = DateFormatter.formatTime(hour, minute)
    val sorted = daysBefore.distinct().sortedDescending()
    val hasSameDay = 0 in sorted
    val priorDays = sorted.filter { it > 0 }

    return when {
        priorDays.isEmpty() && hasSameDay -> {
            stringResource(R.string.detail_reminders_same_day_only, timeText)
        }

        priorDays.isNotEmpty() && hasSameDay -> {
            val daysLabel = priorDays.joinToString(", ") { day ->
                if (day == 1) {
                    context.getString(R.string.editor_reminder_day_1)
                } else {
                    context.getString(R.string.editor_reminder_day_n, day)
                }
            }
            stringResource(R.string.detail_reminders_days_and_same_day, daysLabel, timeText)
        }

        else -> {
            val daysLabel = priorDays.joinToString(", ") { day ->
                if (day == 1) {
                    context.getString(R.string.editor_reminder_day_1)
                } else {
                    context.getString(R.string.editor_reminder_day_n, day)
                }
            }
            stringResource(R.string.detail_reminders_summary, daysLabel, timeText)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DetailHeaderCard(
    subscription: Subscription,
    monthlyCents: Long?,
    yearlyCents: Long?,
    moneyRowStyle: androidx.compose.ui.text.TextStyle,
    moneySubStyle: androidx.compose.ui.text.TextStyle,
) {
    val spacing = AboKillerTheme.spacing
    val isLargeFont = LocalConfiguration.current.fontScale >= 1.4f
    val isActiveTrial = subscription.isTrial && subscription.status.isActiveForCostsAndReminders
    val intervalLabel = if (
        subscription.billingInterval == BillingInterval.CUSTOM &&
        !subscription.customIntervalLabel.isNullOrBlank()
    ) {
        subscription.customIntervalLabel
    } else {
        stringResource(subscription.billingInterval.shortLabelRes())
    }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(spacing.cardPadding),
            verticalArrangement = Arrangement.spacedBy(spacing.sm),
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(spacing.sm),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.secondaryContainer),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = subscription.category.icon(),
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.size(24.dp),
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = subscription.name,
                        style = MaterialTheme.typography.headlineSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    subscription.provider?.takeIf { it.isNotBlank() }?.let { provider ->
                        Text(
                            text = provider,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(spacing.xs),
                verticalArrangement = Arrangement.spacedBy(spacing.xs),
            ) {
                Text(
                    text = stringResource(subscription.status.labelRes()),
                    style = MaterialTheme.typography.labelMedium,
                    color = if (subscription.status.isActiveForCostsAndReminders) {
                        MaterialTheme.colorScheme.onPrimaryContainer
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    modifier = Modifier
                        .clip(MaterialTheme.shapes.small)
                        .background(
                            if (subscription.status.isActiveForCostsAndReminders) {
                                MaterialTheme.colorScheme.primaryContainer
                            } else {
                                MaterialTheme.colorScheme.surfaceContainerHighest
                            },
                        )
                        .padding(horizontal = spacing.xs, vertical = spacing.xxs),
                )
                if (isActiveTrial) {
                    TrialBadge()
                }
                if (
                    subscription.isMonthlyCancellable &&
                    !subscription.isTrial &&
                    subscription.status.isActiveForCostsAndReminders
                ) {
                    MonthlyCancellableBadge()
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            if (isActiveTrial) {
                Column(verticalArrangement = Arrangement.spacedBy(spacing.xxs)) {
                    Text(
                        text = stringResource(R.string.trial_current_free),
                        style = moneyRowStyle,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    if (subscription.priceCents > 0L) {
                        Text(
                            text = stringResource(
                                R.string.trial_afterwards_price,
                                CurrencyFormatter.formatCents(subscription.priceCents),
                                intervalLabel,
                            ),
                            style = moneySubStyle,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        if (
                            subscription.billingInterval != BillingInterval.MONTHLY &&
                            monthlyCents != null
                        ) {
                            Text(
                                text = stringResource(
                                    R.string.trial_afterwards_monthly,
                                    CurrencyFormatter.formatCents(monthlyCents),
                                ),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            } else {
                if (isLargeFont) {
                    Column(verticalArrangement = Arrangement.spacedBy(spacing.xxs)) {
                        Text(
                            text = CurrencyFormatter.formatCents(subscription.priceCents),
                            style = moneyRowStyle,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = intervalLabel,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                } else {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(spacing.xs),
                        verticalAlignment = Alignment.Bottom,
                    ) {
                        Text(
                            text = CurrencyFormatter.formatCents(subscription.priceCents),
                            style = moneyRowStyle,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = intervalLabel,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(bottom = spacing.xxs),
                        )
                    }
                }

                if (subscription.billingInterval == BillingInterval.CUSTOM) {
                    Text(
                        text = stringResource(R.string.editor_custom_interval_hint),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                } else if (monthlyCents != null && yearlyCents != null) {
                    Text(
                        text = stringResource(
                            R.string.editor_cost_preview,
                            CurrencyFormatter.formatCents(monthlyCents),
                            CurrencyFormatter.formatCents(yearlyCents),
                        ),
                        style = moneySubStyle,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

@Composable
private fun DetailKeyValueRow(
    label: String,
    value: String,
) {
    val spacing = AboKillerTheme.spacing
    Column(verticalArrangement = Arrangement.spacedBy(spacing.xxs)) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurface,
        )
    }
}
