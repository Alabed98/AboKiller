package de.abokiller.ui.editor

import android.Manifest
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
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
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import de.abokiller.R
import de.abokiller.domain.model.BillingInterval
import de.abokiller.domain.model.SubscriptionCategory
import de.abokiller.domain.model.SubscriptionStatus
import de.abokiller.ui.components.BannerSeverity
import de.abokiller.ui.components.CurrencyFormatter
import de.abokiller.ui.components.CurrencyInputField
import de.abokiller.ui.components.DateFormatter
import de.abokiller.ui.components.DatePickerField
import de.abokiller.ui.components.InlineWarningBanner
import de.abokiller.ui.components.NotificationPermissionSheet
import de.abokiller.ui.components.ReminderLeadTimeSelector
import de.abokiller.ui.components.icon
import de.abokiller.ui.components.labelRes
import de.abokiller.ui.navigation.SystemIntents
import de.abokiller.ui.theme.AboKillerTheme
import java.time.Instant
import java.time.ZoneOffset

private val TrialQuickDayOptions: List<Int> = listOf(7, 14, 30)

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SubscriptionEditorScreen(
    onNavigateBack: () -> Unit,
    onSaved: (String) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: SubscriptionEditorViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val configuration = LocalConfiguration.current
    val spacing = AboKillerTheme.spacing
    val scrollState = rememberScrollState()
    val isLargeFont = configuration.fontScale >= 1.4f
    val horizontalPadding = if (configuration.screenWidthDp >= 600) {
        spacing.screenHorizontalExpanded
    } else {
        spacing.screenHorizontalCompact
    }

    var showDiscardDialog by remember { mutableStateOf(false) }
    var activeDatePickerField by remember { mutableStateOf<EditorDateField?>(null) }
    var intervalMenuExpanded by remember { mutableStateOf(false) }
    var statusMenuExpanded by remember { mutableStateOf(false) }
    var pendingPermissionPrompt by remember {
        mutableStateOf<SubscriptionEditorEvent.SavedNeedsNotificationPermission?>(null)
    }

    val triggerSave: () -> Unit = {
        viewModel.save(
            notificationsCurrentlyGranted = SystemIntents.isNotificationPermissionGranted(context),
            requiresRuntimePermission = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU,
        )
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        val prompt = pendingPermissionPrompt
        pendingPermissionPrompt = null
        val savedName = prompt?.subscriptionName.orEmpty()
        val message = if (granted) {
            context.getString(R.string.snackbar_notifications_enabled)
        } else {
            context.getString(R.string.snackbar_saved, savedName)
        }
        onSaved(message)
    }

    LaunchedEffect(viewModel) {
        viewModel.events.collect { event ->
            when (event) {
                is SubscriptionEditorEvent.SavedAndExit -> {
                    onSaved(context.getString(R.string.snackbar_saved, event.subscriptionName))
                }

                is SubscriptionEditorEvent.SavedNeedsNotificationPermission -> {
                    pendingPermissionPrompt = event
                }
            }
        }
    }

    // Bei Validierungsfehler automatisch zum Anfang des Formulars scrollen
    LaunchedEffect(uiState.validationErrorTick) {
        if (uiState.validationErrorTick > 0) {
            scrollState.animateScrollTo(0)
        }
    }

    BackHandler(enabled = uiState.hasUnsavedChanges && !uiState.isSaving) {
        showDiscardDialog = true
    }

    val requestExit: () -> Unit = {
        if (uiState.hasUnsavedChanges && !uiState.isSaving) {
            showDiscardDialog = true
        } else {
            onNavigateBack()
        }
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = stringResource(
                            if (uiState.isEditMode) R.string.editor_title_edit else R.string.editor_title_new,
                        ),
                    )
                },
                navigationIcon = {
                    IconButton(
                        onClick = requestExit,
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
                    TextButton(
                        onClick = triggerSave,
                        enabled = !uiState.isSaving && !uiState.isLoading,
                        modifier = Modifier.heightIn(min = spacing.minTouchTarget),
                    ) {
                        Text(text = stringResource(R.string.action_save))
                    }
                },
            )
        },
    ) { innerPadding ->
        if (uiState.isLoading) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                contentAlignment = Alignment.Center,
            ) {
                CircularProgressIndicator()
            }
        } else {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .imePadding()
                    .verticalScroll(scrollState)
                    .padding(horizontal = horizontalPadding, vertical = spacing.sm)
                    .navigationBarsPadding(),
                verticalArrangement = Arrangement.spacedBy(spacing.md),
            ) {
                if (uiState.saveFailed) {
                    InlineWarningBanner(
                        severity = BannerSeverity.Error,
                        title = stringResource(R.string.error_save_failed_title),
                        body = stringResource(R.string.error_save_failed),
                    )
                }

                // Prominenter Abo-Typ-Umschalter: Reguläres Abo vs. Probeabo
                SubscriptionTypeSelector(
                    isTrial = uiState.isTrial,
                    isLargeFont = isLargeFont,
                    onSelectTrial = viewModel::onTrialModeChanged,
                )

                // Sektion 1: Kerndaten (< 30 Sekunden Erfassung)
                Text(
                    text = stringResource(R.string.editor_section_core),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.semantics { heading() },
                )

                val nameErrorText = when (uiState.nameError) {
                    EditorNameError.BLANK -> stringResource(R.string.error_name_blank)
                    EditorNameError.TOO_LONG -> stringResource(R.string.error_name_too_long)
                    EditorNameError.INVALID_CHARS -> stringResource(R.string.error_name_blank)
                    null -> null
                }

                OutlinedTextField(
                    value = uiState.name,
                    onValueChange = viewModel::onNameChanged,
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    shape = MaterialTheme.shapes.small,
                    isError = nameErrorText != null,
                    label = { Text(text = stringResource(R.string.editor_field_name)) },
                    placeholder = { Text(text = stringResource(R.string.editor_field_name_placeholder)) },
                    supportingText = nameErrorText?.let {
                        {
                            Text(
                                text = it,
                                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                            )
                        }
                    },
                    keyboardOptions = KeyboardOptions(
                        capitalization = KeyboardCapitalization.Words,
                        imeAction = ImeAction.Next,
                    ),
                )

                val priceErrorText = when (uiState.priceError) {
                    EditorPriceError.INVALID -> stringResource(R.string.error_price_invalid)
                    EditorPriceError.NEGATIVE -> stringResource(R.string.error_price_negative)
                    EditorPriceError.TOO_HIGH -> stringResource(R.string.error_price_too_high)
                    null -> null
                }

                val priceSupportingText = when {
                    uiState.isTrial && uiState.isPriceZero ->
                        stringResource(R.string.editor_field_price_trial_zero_hint)
                    uiState.isTrial ->
                        stringResource(R.string.editor_field_price_trial_hint)
                    uiState.isPriceZero ->
                        stringResource(R.string.editor_field_price_zero_hint)
                    else -> null
                }

                CurrencyInputField(
                    value = uiState.priceInput,
                    onValueChange = viewModel::onPriceChanged,
                    label = stringResource(
                        if (uiState.isTrial) {
                            R.string.editor_field_price_trial
                        } else {
                            R.string.editor_field_price
                        },
                    ),
                    placeholder = stringResource(R.string.editor_field_price_placeholder),
                    supportingText = priceSupportingText,
                    errorText = priceErrorText,
                )

                // Zahlungsintervall-Dropdown + Live-Kostenvorschau
                ExposedDropdownMenuBox(
                    expanded = intervalMenuExpanded,
                    onExpandedChange = { intervalMenuExpanded = it },
                ) {
                    OutlinedTextField(
                        value = stringResource(uiState.billingInterval.labelRes()),
                        onValueChange = {},
                        readOnly = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .menuAnchor(MenuAnchorType.PrimaryNotEditable),
                        shape = MaterialTheme.shapes.small,
                        label = {
                            Text(
                                text = stringResource(
                                    if (uiState.isTrial) {
                                        R.string.editor_field_interval_trial
                                    } else {
                                        R.string.editor_field_interval
                                    },
                                ),
                            )
                        },
                        trailingIcon = {
                            ExposedDropdownMenuDefaults.TrailingIcon(expanded = intervalMenuExpanded)
                        },
                        supportingText = {
                            val monthly = uiState.previewMonthlyCents
                            val yearly = uiState.previewYearlyCents
                            when {
                                uiState.billingInterval == BillingInterval.CUSTOM -> {
                                    Text(text = stringResource(R.string.editor_custom_interval_hint))
                                }

                                monthly != null && yearly != null -> {
                                    val previewRes = if (uiState.isTrial) {
                                        R.string.editor_cost_preview_trial
                                    } else {
                                        R.string.editor_cost_preview
                                    }
                                    Text(
                                        text = stringResource(
                                            previewRes,
                                            CurrencyFormatter.formatCents(monthly),
                                            CurrencyFormatter.formatCents(yearly),
                                        ),
                                    )
                                }
                            }
                        },
                    )
                    ExposedDropdownMenu(
                        expanded = intervalMenuExpanded,
                        onDismissRequest = { intervalMenuExpanded = false },
                    ) {
                        BillingInterval.entries.forEach { interval ->
                            DropdownMenuItem(
                                text = { Text(text = stringResource(interval.labelRes())) },
                                onClick = {
                                    viewModel.onBillingIntervalChanged(interval)
                                    intervalMenuExpanded = false
                                },
                            )
                        }
                    }
                }

                if (uiState.billingInterval == BillingInterval.CUSTOM) {
                    val customIntervalErrorText = uiState.customIntervalError?.let {
                        stringResource(R.string.error_custom_interval_too_long)
                    }
                    OutlinedTextField(
                        value = uiState.customIntervalLabel,
                        onValueChange = viewModel::onCustomIntervalLabelChanged,
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        shape = MaterialTheme.shapes.small,
                        isError = customIntervalErrorText != null,
                        label = { Text(text = stringResource(R.string.editor_field_custom_interval)) },
                        placeholder = {
                            Text(text = stringResource(R.string.editor_field_custom_interval_placeholder))
                        },
                        supportingText = customIntervalErrorText?.let {
                            {
                                Text(
                                    text = it,
                                    modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                                )
                            }
                        },
                    )
                }

                // 1-Tipp-Kategorie-Auswahl
                Column(verticalArrangement = Arrangement.spacedBy(spacing.xs)) {
                    Text(
                        text = stringResource(R.string.editor_field_category),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(spacing.xs),
                        verticalArrangement = Arrangement.spacedBy(spacing.xs),
                    ) {
                        SubscriptionCategory.entries.forEach { category ->
                            val selected = uiState.category == category
                            FilterChip(
                                selected = selected,
                                onClick = { viewModel.onCategoryChanged(category) },
                                shape = MaterialTheme.shapes.small,
                                leadingIcon = {
                                    Icon(
                                        imageVector = category.icon(),
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp),
                                    )
                                },
                                label = { Text(text = stringResource(category.labelRes())) },
                            )
                        }
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                // Sektion 2: Kündigung & Erinnerungen
                Text(
                    text = stringResource(R.string.editor_section_deadlines),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.semantics { heading() },
                )

                val isEffectiveMonthlyCancellable = uiState.isMonthlyCancellable && !uiState.isTrial
                if (!uiState.isTrial) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = spacing.minTouchTarget)
                            .toggleable(
                                value = uiState.isMonthlyCancellable,
                                role = Role.Switch,
                                onValueChange = viewModel::onMonthlyCancellableChanged,
                            ),
                        horizontalArrangement = Arrangement.spacedBy(spacing.sm),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(spacing.xxs),
                        ) {
                            Text(
                                text = stringResource(R.string.editor_field_monthly_cancellable),
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                text = stringResource(R.string.editor_field_monthly_cancellable_hint),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Switch(
                            checked = uiState.isMonthlyCancellable,
                            onCheckedChange = null,
                        )
                    }
                }

                val deadlineSupporting = when {
                    uiState.isDeadlineInPast -> stringResource(R.string.error_deadline_past_warning)
                    uiState.isTrial -> stringResource(R.string.editor_field_deadline_trial_hint)
                    isEffectiveMonthlyCancellable ->
                        stringResource(R.string.editor_field_deadline_optional_hint)
                    else -> stringResource(R.string.editor_field_deadline_hint)
                }

                DatePickerField(
                    label = stringResource(
                        when {
                            uiState.isTrial -> R.string.editor_field_deadline_trial
                            isEffectiveMonthlyCancellable -> R.string.editor_field_deadline_optional
                            else -> R.string.editor_field_deadline
                        },
                    ),
                    formattedDate = uiState.cancellationDeadline?.let { DateFormatter.formatShort(it) },
                    placeholder = stringResource(R.string.editor_field_deadline_placeholder),
                    supportingText = deadlineSupporting,
                    errorText = if (uiState.deadlineDateOutOfRange) {
                        stringResource(R.string.error_date_out_of_range)
                    } else {
                        null
                    },
                    onOpenPicker = { activeDatePickerField = EditorDateField.CANCELLATION_DEADLINE },
                    onClear = { viewModel.onDateSelected(EditorDateField.CANCELLATION_DEADLINE, null) },
                )

                // 1-Tipp-Schnell-Datums-Chips im Probeabo-Modus (+7 / +14 / +30 Tage)
                if (uiState.isTrial) {
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(spacing.xs),
                        verticalArrangement = Arrangement.spacedBy(spacing.xs),
                    ) {
                        TrialQuickDayOptions.forEach { days ->
                            val targetDate = uiState.todayDate.plusDays(days.toLong())
                            val formattedTarget = DateFormatter.formatShort(targetDate)
                            val quickCd = stringResource(
                                R.string.editor_trial_quick_days_cd,
                                days,
                                formattedTarget,
                            )
                            FilterChip(
                                selected = uiState.cancellationDeadline == targetDate,
                                onClick = { viewModel.onSelectTrialQuickDays(days) },
                                shape = MaterialTheme.shapes.small,
                                modifier = Modifier.semantics { contentDescription = quickCd },
                                label = {
                                    Text(text = stringResource(R.string.editor_trial_quick_days, days))
                                },
                            )
                        }
                    }
                }

                val remindersEnabled = uiState.cancellationDeadline != null &&
                    uiState.status.isActiveForCostsAndReminders

                val reminderHint = when {
                    !uiState.status.isActiveForCostsAndReminders -> {
                        stringResource(R.string.editor_status_inactive_hint)
                    }

                    uiState.cancellationDeadline == null && isEffectiveMonthlyCancellable -> {
                        stringResource(R.string.editor_reminder_optional_monthly_hint)
                    }

                    uiState.cancellationDeadline == null -> {
                        stringResource(R.string.editor_reminder_needs_deadline_hint)
                    }

                    else -> {
                        val timeText = DateFormatter.formatTime(
                            uiState.defaultReminderHour,
                            uiState.defaultReminderMinute,
                        )
                        "${stringResource(R.string.editor_reminder_time_hint, timeText)} ${stringResource(R.string.editor_reminder_past_hint)}"
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(spacing.xs)) {
                    Text(
                        text = stringResource(R.string.editor_field_reminders),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    ReminderLeadTimeSelector(
                        selectedDays = uiState.reminderDaysBefore,
                        onToggleDay = viewModel::onToggleReminderDay,
                        enabled = remindersEnabled,
                        hintText = reminderHint,
                    )
                    if (uiState.showTrialPresetAppliedHint) {
                        Text(
                            text = stringResource(R.string.editor_trial_reminders_preset_hint),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                        )
                    }
                }

                Text(
                    text = stringResource(R.string.legal_disclaimer_short),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                // Sektion 3: Einklappbare optionale Vertragsdetails
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = spacing.minTouchTarget)
                        .clickable(
                            role = Role.Button,
                            onClick = viewModel::onToggleOptionalSection,
                        )
                        .padding(vertical = spacing.xs),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = stringResource(R.string.editor_section_optional),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier
                            .weight(1f)
                            .semantics { heading() },
                    )
                    Icon(
                        imageVector = if (uiState.optionalSectionExpanded) {
                            Icons.Outlined.ExpandLess
                        } else {
                            Icons.Outlined.ExpandMore
                        },
                        contentDescription = null,
                    )
                }

                AnimatedVisibility(visible = uiState.optionalSectionExpanded) {
                    Column(verticalArrangement = Arrangement.spacedBy(spacing.md)) {
                        // Status
                        ExposedDropdownMenuBox(
                            expanded = statusMenuExpanded,
                            onExpandedChange = { statusMenuExpanded = it },
                        ) {
                            OutlinedTextField(
                                value = stringResource(uiState.status.labelRes()),
                                onValueChange = {},
                                readOnly = true,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .menuAnchor(MenuAnchorType.PrimaryNotEditable),
                                shape = MaterialTheme.shapes.small,
                                label = { Text(text = stringResource(R.string.editor_field_status)) },
                                trailingIcon = {
                                    ExposedDropdownMenuDefaults.TrailingIcon(expanded = statusMenuExpanded)
                                },
                                supportingText = if (!uiState.status.isActiveForCostsAndReminders) {
                                    { Text(text = stringResource(R.string.editor_status_inactive_hint)) }
                                } else {
                                    null
                                },
                            )
                            ExposedDropdownMenu(
                                expanded = statusMenuExpanded,
                                onDismissRequest = { statusMenuExpanded = false },
                            ) {
                                SubscriptionStatus.entries.forEach { status ->
                                    DropdownMenuItem(
                                        text = { Text(text = stringResource(status.labelRes())) },
                                        onClick = {
                                            viewModel.onStatusChanged(status)
                                            statusMenuExpanded = false
                                        },
                                    )
                                }
                            }
                        }

                        // Anbieter
                        OutlinedTextField(
                            value = uiState.provider,
                            onValueChange = viewModel::onProviderChanged,
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true,
                            shape = MaterialTheme.shapes.small,
                            isError = uiState.providerError != null,
                            label = { Text(text = stringResource(R.string.editor_field_provider)) },
                            supportingText = if (uiState.providerError != null) {
                                {
                                    Text(
                                        text = stringResource(R.string.error_provider_too_long),
                                        modifier = Modifier.semantics {
                                            liveRegion = LiveRegionMode.Polite
                                        },
                                    )
                                }
                            } else {
                                null
                            },
                            keyboardOptions = KeyboardOptions(
                                capitalization = KeyboardCapitalization.Words,
                                imeAction = ImeAction.Next,
                            ),
                        )

                        // Kunden- oder Vertragsnummer (optional, für Kündigungsvorlage)
                        val customerNumberErrorText = when (uiState.customerNumberError) {
                            EditorTextError.TOO_LONG ->
                                stringResource(R.string.error_customer_number_too_long)
                            EditorTextError.INVALID_CHARS ->
                                stringResource(R.string.error_customer_number_invalid)
                            null -> null
                        }
                        OutlinedTextField(
                            value = uiState.customerNumber,
                            onValueChange = viewModel::onCustomerNumberChanged,
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true,
                            shape = MaterialTheme.shapes.small,
                            isError = customerNumberErrorText != null,
                            label = { Text(text = stringResource(R.string.editor_field_customer_number)) },
                            placeholder = {
                                Text(text = stringResource(R.string.editor_field_customer_number_placeholder))
                            },
                            supportingText = {
                                if (customerNumberErrorText != null) {
                                    Text(
                                        text = customerNumberErrorText,
                                        modifier = Modifier.semantics {
                                            liveRegion = LiveRegionMode.Polite
                                        },
                                    )
                                } else {
                                    Text(text = stringResource(R.string.editor_field_customer_number_hint))
                                }
                            },
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                        )

                        // Kündigungs-E-Mail (optional, für Kündigungsvorlage)
                        OutlinedTextField(
                            value = uiState.cancellationEmail,
                            onValueChange = viewModel::onCancellationEmailChanged,
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true,
                            shape = MaterialTheme.shapes.small,
                            isError = uiState.cancellationEmailError,
                            label = { Text(text = stringResource(R.string.editor_field_cancellation_email)) },
                            placeholder = {
                                Text(text = stringResource(R.string.editor_field_cancellation_email_placeholder))
                            },
                            supportingText = if (uiState.cancellationEmailError) {
                                {
                                    Text(
                                        text = stringResource(R.string.error_email_invalid),
                                        modifier = Modifier.semantics {
                                            liveRegion = LiveRegionMode.Polite
                                        },
                                    )
                                }
                            } else {
                                null
                            },
                            keyboardOptions = KeyboardOptions(
                                keyboardType = KeyboardType.Email,
                                imeAction = ImeAction.Next,
                            ),
                        )

                        DatePickerField(
                            label = stringResource(R.string.editor_field_next_payment),
                            formattedDate = uiState.nextPaymentDate?.let { DateFormatter.formatShort(it) },
                            placeholder = stringResource(R.string.editor_field_deadline_placeholder),
                            errorText = if (uiState.nextPaymentDateOutOfRange) {
                                stringResource(R.string.error_date_out_of_range)
                            } else {
                                null
                            },
                            onOpenPicker = { activeDatePickerField = EditorDateField.NEXT_PAYMENT_DATE },
                            onClear = { viewModel.onDateSelected(EditorDateField.NEXT_PAYMENT_DATE, null) },
                        )

                        DatePickerField(
                            label = stringResource(R.string.editor_field_start_date),
                            formattedDate = uiState.startDate?.let { DateFormatter.formatShort(it) },
                            placeholder = stringResource(R.string.editor_field_deadline_placeholder),
                            errorText = if (uiState.startDateOutOfRange) {
                                stringResource(R.string.error_date_out_of_range)
                            } else {
                                null
                            },
                            onOpenPicker = { activeDatePickerField = EditorDateField.START_DATE },
                            onClear = { viewModel.onDateSelected(EditorDateField.START_DATE, null) },
                        )

                        DatePickerField(
                            label = stringResource(R.string.editor_field_contract_end),
                            formattedDate = uiState.contractEndDate?.let { DateFormatter.formatShort(it) },
                            placeholder = stringResource(R.string.editor_field_deadline_placeholder),
                            errorText = if (uiState.contractEndDateOutOfRange) {
                                stringResource(R.string.error_date_out_of_range)
                            } else {
                                null
                            },
                            onOpenPicker = { activeDatePickerField = EditorDateField.CONTRACT_END_DATE },
                            onClear = { viewModel.onDateSelected(EditorDateField.CONTRACT_END_DATE, null) },
                        )

                        val noticePeriodErrorText = uiState.noticePeriodError?.let {
                            stringResource(R.string.error_notice_period_too_long)
                        }
                        OutlinedTextField(
                            value = uiState.noticePeriodText,
                            onValueChange = viewModel::onNoticePeriodChanged,
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true,
                            shape = MaterialTheme.shapes.small,
                            isError = noticePeriodErrorText != null,
                            label = { Text(text = stringResource(R.string.editor_field_notice_period)) },
                            placeholder = {
                                Text(text = stringResource(R.string.editor_field_notice_period_placeholder))
                            },
                            supportingText = {
                                if (noticePeriodErrorText != null) {
                                    Text(
                                        text = noticePeriodErrorText,
                                        modifier = Modifier.semantics {
                                            liveRegion = LiveRegionMode.Polite
                                        },
                                    )
                                } else {
                                    Text(text = stringResource(R.string.editor_field_notice_period_hint))
                                }
                            },
                        )

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = spacing.minTouchTarget)
                                .toggleable(
                                    value = uiState.autoRenew,
                                    role = Role.Switch,
                                    onValueChange = viewModel::onAutoRenewChanged,
                                ),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = stringResource(R.string.editor_field_auto_renew),
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.weight(1f),
                            )
                            Switch(
                                checked = uiState.autoRenew,
                                onCheckedChange = null,
                            )
                        }

                        OutlinedTextField(
                            value = uiState.cancellationUrl,
                            onValueChange = viewModel::onCancellationUrlChanged,
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true,
                            shape = MaterialTheme.shapes.small,
                            isError = uiState.cancellationUrlError != null,
                            label = { Text(text = stringResource(R.string.editor_field_cancellation_url)) },
                            placeholder = {
                                Text(text = stringResource(R.string.editor_field_cancellation_url_placeholder))
                            },
                            supportingText = if (uiState.cancellationUrlError != null) {
                                {
                                    Text(
                                        text = stringResource(R.string.error_url_invalid),
                                        modifier = Modifier.semantics {
                                            liveRegion = LiveRegionMode.Polite
                                        },
                                    )
                                }
                            } else {
                                null
                            },
                            keyboardOptions = KeyboardOptions(
                                keyboardType = KeyboardType.Uri,
                                imeAction = ImeAction.Next,
                            ),
                        )

                        OutlinedTextField(
                            value = uiState.notes,
                            onValueChange = viewModel::onNotesChanged,
                            modifier = Modifier.fillMaxWidth(),
                            minLines = 3,
                            maxLines = 6,
                            shape = MaterialTheme.shapes.small,
                            isError = uiState.notesError != null,
                            label = { Text(text = stringResource(R.string.editor_field_notes)) },
                            supportingText = {
                                if (uiState.notesError != null) {
                                    Text(
                                        text = stringResource(R.string.error_notes_too_long),
                                        modifier = Modifier.semantics {
                                            liveRegion = LiveRegionMode.Polite
                                        },
                                    )
                                } else {
                                    Text(text = stringResource(R.string.editor_field_notes_hint))
                                }
                            },
                        )
                    }
                }

                Spacer(modifier = Modifier.height(spacing.xs))

                Button(
                    onClick = triggerSave,
                    enabled = !uiState.isSaving,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = spacing.minTouchTarget),
                ) {
                    Text(
                        text = stringResource(
                            if (uiState.isEditMode) {
                                R.string.action_save_changes
                            } else {
                                R.string.action_save_subscription
                            },
                        ),
                    )
                }
            }
        }
    }

    // Material-3-DatePickerDialog für alle Datumsfelder (UTC-Tag-Umrechnung ohne Zeitzonen-Shift)
    activeDatePickerField?.let { field ->
        val currentDate = when (field) {
            EditorDateField.CANCELLATION_DEADLINE -> uiState.cancellationDeadline
            EditorDateField.NEXT_PAYMENT_DATE -> uiState.nextPaymentDate
            EditorDateField.START_DATE -> uiState.startDate
            EditorDateField.CONTRACT_END_DATE -> uiState.contractEndDate
        }
        val initialMillis = currentDate?.atStartOfDay(ZoneOffset.UTC)?.toInstant()?.toEpochMilli()
        val datePickerState = rememberDatePickerState(initialSelectedDateMillis = initialMillis)

        DatePickerDialog(
            onDismissRequest = { activeDatePickerField = null },
            confirmButton = {
                TextButton(
                    onClick = {
                        val selectedDate = datePickerState.selectedDateMillis?.let { millis ->
                            Instant.ofEpochMilli(millis).atZone(ZoneOffset.UTC).toLocalDate()
                        }
                        viewModel.onDateSelected(field, selectedDate)
                        activeDatePickerField = null
                    },
                    modifier = Modifier.heightIn(min = spacing.minTouchTarget),
                ) {
                    Text(text = stringResource(R.string.action_save))
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { activeDatePickerField = null },
                    modifier = Modifier.heightIn(min = spacing.minTouchTarget),
                ) {
                    Text(text = stringResource(R.string.action_cancel))
                }
            },
        ) {
            DatePicker(state = datePickerState)
        }
    }

    // Änderungen verwerfen?
    if (showDiscardDialog) {
        AlertDialog(
            onDismissRequest = { showDiscardDialog = false },
            title = { Text(text = stringResource(R.string.editor_discard_title)) },
            text = { Text(text = stringResource(R.string.editor_discard_body)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        showDiscardDialog = false
                        onNavigateBack()
                    },
                    modifier = Modifier.heightIn(min = spacing.minTouchTarget),
                ) {
                    Text(text = stringResource(R.string.action_discard))
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { showDiscardDialog = false },
                    modifier = Modifier.heightIn(min = spacing.minTouchTarget),
                ) {
                    Text(text = stringResource(R.string.action_keep_editing))
                }
            },
        )
    }

    // Kontextuelles Permission-Bottom-Sheet nach dem ersten Abo mit Frist (API 33+)
    pendingPermissionPrompt?.let { prompt ->
        NotificationPermissionSheet(
            subscriptionName = prompt.subscriptionName,
            formattedDeadline = DateFormatter.formatShort(prompt.deadline),
            onConfirm = {
                viewModel.markNotificationPermissionPromptShown()
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                } else {
                    pendingPermissionPrompt = null
                    onSaved(context.getString(R.string.snackbar_saved, prompt.subscriptionName))
                }
            },
            onDismiss = {
                viewModel.markNotificationPermissionPromptShown()
                pendingPermissionPrompt = null
                onSaved(context.getString(R.string.snackbar_saved, prompt.subscriptionName))
            },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SubscriptionTypeSelector(
    isTrial: Boolean,
    isLargeFont: Boolean,
    onSelectTrial: (Boolean) -> Unit,
) {
    val spacing = AboKillerTheme.spacing

    if (isLargeFont) {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = MaterialTheme.shapes.medium,
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .selectableGroup(),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = spacing.minTouchTarget)
                        .selectable(
                            selected = !isTrial,
                            role = Role.RadioButton,
                            onClick = { onSelectTrial(false) },
                        )
                        .padding(horizontal = spacing.cardPadding, vertical = spacing.xs),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(spacing.sm),
                ) {
                    RadioButton(selected = !isTrial, onClick = null)
                    Text(
                        text = stringResource(R.string.editor_type_regular),
                        style = MaterialTheme.typography.bodyLarge,
                    )
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = spacing.minTouchTarget)
                        .selectable(
                            selected = isTrial,
                            role = Role.RadioButton,
                            onClick = { onSelectTrial(true) },
                        )
                        .padding(horizontal = spacing.cardPadding, vertical = spacing.xs),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(spacing.sm),
                ) {
                    RadioButton(selected = isTrial, onClick = null)
                    Text(
                        text = stringResource(R.string.editor_type_trial),
                        style = MaterialTheme.typography.bodyLarge,
                    )
                }
            }
        }
    } else {
        SingleChoiceSegmentedButtonRow(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = spacing.minTouchTarget),
        ) {
            SegmentedButton(
                selected = !isTrial,
                onClick = { onSelectTrial(false) },
                shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2),
            ) {
                Text(text = stringResource(R.string.editor_type_regular))
            }
            SegmentedButton(
                selected = isTrial,
                onClick = { onSelectTrial(true) },
                shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2),
            ) {
                Text(text = stringResource(R.string.editor_type_trial))
            }
        }
    }
}
