package de.abokiller.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.MailOutline
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import de.abokiller.R
import de.abokiller.ui.theme.AboKillerTheme
import java.time.LocalDate
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private const val MAX_CUSTOMER_NUMBER_LENGTH = 64
private const val MAX_SENDER_NAME_LENGTH = 100
private const val COPIED_FEEDBACK_DURATION_MS = 2_000L

/**
 * Offline-Kündigungsvorlage als 3-Zonen-Bottom-Sheet (fixer Header, scrollbarer Body,
 * sticky Footer mit Tastatur- und System-Navigations-Insets).
 *
 * Der Absendername bleibt rein flüchtig im Arbeitsspeicher und wird niemals persistiert.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CancellationTemplateSheet(
    subscriptionName: String,
    provider: String?,
    deadline: LocalDate?,
    isTrial: Boolean,
    initialRecipientEmail: String?,
    initialCustomerNumber: String?,
    onValidateEmail: (String) -> Boolean,
    onCopyText: (text: String, saveDetails: Boolean, recipientEmail: String?, customerNumber: String?) -> Unit,
    onOpenEmailDraft: (recipientEmail: String?, subject: String, body: String, saveDetails: Boolean, customerNumber: String?) -> Boolean,
    onDismiss: () -> Unit,
    isMonthlyCancellable: Boolean = false,
) {
    val spacing = AboKillerTheme.spacing
    val isLargeFont = LocalConfiguration.current.fontScale >= 1.4f
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scrollState = rememberScrollState()
    val coroutineScope = rememberCoroutineScope()

    val normalizedInitialEmail = remember(initialRecipientEmail) {
        initialRecipientEmail?.trim().orEmpty()
    }
    val normalizedInitialNumber = remember(initialCustomerNumber) {
        initialCustomerNumber?.trim().orEmpty()
    }

    var recipientEmail by rememberSaveable { mutableStateOf(normalizedInitialEmail) }
    var customerNumber by rememberSaveable { mutableStateOf(normalizedInitialNumber) }
    // Absendername bewusst flüchtig (nicht persistiert, nicht in SavedState).
    var senderName by remember { mutableStateOf("") }
    var saveDetails by remember { mutableStateOf(false) }
    var showEmailError by remember { mutableStateOf(false) }
    var showNoEmailAppError by remember { mutableStateOf(false) }
    var isManuallyEdited by remember { mutableStateOf(false) }
    var copiedFeedback by remember { mutableStateOf(false) }

    LaunchedEffect(copiedFeedback) {
        if (copiedFeedback) {
            delay(COPIED_FEEDBACK_DURATION_MS)
            copiedFeedback = false
        }
    }

    val trimmedNumber = customerNumber.trim()
    val senderDisplay = senderName.trim().ifEmpty {
        stringResource(R.string.cancellation_sender_placeholder)
    }
    val contractLine = if (trimmedNumber.isNotEmpty()) {
        stringResource(R.string.cancellation_body_contract_line, trimmedNumber)
    } else {
        ""
    }

    val generatedSubject = when {
        isTrial && trimmedNumber.isNotEmpty() -> stringResource(
            R.string.cancellation_subject_trial_with_number,
            subscriptionName,
            trimmedNumber,
        )
        isTrial -> stringResource(R.string.cancellation_subject_trial, subscriptionName)
        trimmedNumber.isNotEmpty() -> stringResource(
            R.string.cancellation_subject_regular_with_number,
            subscriptionName,
            trimmedNumber,
        )
        else -> stringResource(R.string.cancellation_subject_regular, subscriptionName)
    }

    val generatedBody = when {
        isTrial -> stringResource(
            R.string.cancellation_body_trial,
            subscriptionName,
            contractLine,
            senderDisplay,
        )
        isMonthlyCancellable -> stringResource(
            R.string.cancellation_body_monthly_cancellable,
            subscriptionName,
            contractLine,
            senderDisplay,
        )
        else -> stringResource(
            R.string.cancellation_body_regular,
            subscriptionName,
            contractLine,
            senderDisplay,
        )
    }

    var subject by remember { mutableStateOf(generatedSubject) }
    var body by remember { mutableStateOf(generatedBody) }

    LaunchedEffect(generatedSubject, generatedBody, isManuallyEdited) {
        if (!isManuallyEdited) {
            subject = generatedSubject
            body = generatedBody
        }
    }

    val trimmedEmail = recipientEmail.trim()
    val isEmailValid = trimmedEmail.isEmpty() || onValidateEmail(trimmedEmail)
    val emailErrorActive = showEmailError && !isEmailValid
    val hasDetailsChanged = trimmedEmail != normalizedInitialEmail ||
        trimmedNumber != normalizedInitialNumber

    val subtitleParts = buildList {
        add(subscriptionName)
        provider?.trim()?.takeIf { it.isNotEmpty() && !it.equals(subscriptionName, ignoreCase = true) }
            ?.let { add(it) }
        deadline?.let { date ->
            add(
                stringResource(
                    R.string.cancellation_sheet_deadline_subtitle,
                    DateFormatter.formatShort(date),
                ),
            )
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = MaterialTheme.shapes.extraLarge,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            // Zone 1: Fixer Header
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = spacing.md)
                    .padding(bottom = spacing.sm),
                verticalArrangement = Arrangement.spacedBy(spacing.xxs),
            ) {
                Text(
                    text = stringResource(R.string.cancellation_sheet_title),
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.semantics { heading() },
                )
                Text(
                    text = subtitleParts.joinToString(separator = " · "),
                    style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            // Zone 2: Scrollbarer Body
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f, fill = false)
                    .verticalScroll(scrollState)
                    .padding(spacing.md),
                verticalArrangement = Arrangement.spacedBy(spacing.sm),
            ) {
                if (showNoEmailAppError) {
                    InlineWarningBanner(
                        severity = BannerSeverity.Warning,
                        title = stringResource(R.string.cancellation_action_open_email),
                        body = stringResource(R.string.error_no_email_app),
                        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                    )
                }

                OutlinedTextField(
                    value = recipientEmail,
                    onValueChange = { input ->
                        val cleaned = stripLineBreaks(input)
                        recipientEmail = cleaned
                        if (showEmailError) {
                            val t = cleaned.trim()
                            if (t.isEmpty() || onValidateEmail(t)) {
                                showEmailError = false
                            }
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    isError = emailErrorActive,
                    shape = MaterialTheme.shapes.small,
                    label = { Text(text = stringResource(R.string.cancellation_field_recipient)) },
                    placeholder = {
                        Text(text = stringResource(R.string.editor_field_cancellation_email_placeholder))
                    },
                    trailingIcon = if (emailErrorActive) {
                        {
                            Icon(
                                imageVector = Icons.Outlined.ErrorOutline,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.error,
                            )
                        }
                    } else {
                        null
                    },
                    supportingText = if (emailErrorActive) {
                        {
                            Text(
                                text = stringResource(R.string.error_email_invalid),
                                style = MaterialTheme.typography.bodySmall,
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

                OutlinedTextField(
                    value = customerNumber,
                    onValueChange = { input ->
                        customerNumber = sanitizeSingleLineControlChars(input)
                            .take(MAX_CUSTOMER_NUMBER_LENGTH)
                    },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    shape = MaterialTheme.shapes.small,
                    textStyle = MaterialTheme.typography.bodyLarge.copy(fontFeatureSettings = "tnum"),
                    label = {
                        Text(text = stringResource(R.string.cancellation_field_customer_number))
                    },
                    placeholder = {
                        Text(text = stringResource(R.string.editor_field_customer_number_placeholder))
                    },
                    supportingText = {
                        Text(
                            text = stringResource(R.string.editor_field_customer_number_hint),
                            style = MaterialTheme.typography.bodySmall,
                        )
                    },
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                )

                OutlinedTextField(
                    value = senderName,
                    onValueChange = { input ->
                        senderName = sanitizeSingleLineControlChars(input).take(MAX_SENDER_NAME_LENGTH)
                    },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    shape = MaterialTheme.shapes.small,
                    label = { Text(text = stringResource(R.string.cancellation_field_sender_name)) },
                    supportingText = {
                        Text(
                            text = stringResource(R.string.cancellation_field_sender_name_hint),
                            style = MaterialTheme.typography.bodySmall,
                        )
                    },
                    keyboardOptions = KeyboardOptions(
                        capitalization = KeyboardCapitalization.Words,
                        imeAction = ImeAction.Next,
                    ),
                )

                if (hasDetailsChanged) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = spacing.minTouchTarget)
                            .clip(MaterialTheme.shapes.small)
                            .toggleable(
                                value = saveDetails,
                                role = Role.Checkbox,
                                onValueChange = { saveDetails = it },
                            )
                            .padding(vertical = spacing.xs),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(spacing.xs),
                    ) {
                        Checkbox(
                            checked = saveDetails,
                            onCheckedChange = null,
                        )
                        Text(
                            text = stringResource(R.string.cancellation_save_details_checkbox),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                }

                OutlinedTextField(
                    value = subject,
                    onValueChange = { input ->
                        subject = sanitizeSingleLineControlChars(input)
                        isManuallyEdited = true
                    },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    shape = MaterialTheme.shapes.small,
                    label = { Text(text = stringResource(R.string.cancellation_field_subject)) },
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                )

                OutlinedTextField(
                    value = body,
                    onValueChange = { input ->
                        body = input
                        isManuallyEdited = true
                    },
                    modifier = Modifier.fillMaxWidth(),
                    minLines = 7,
                    maxLines = 12,
                    shape = MaterialTheme.shapes.medium,
                    textStyle = MaterialTheme.typography.bodyMedium,
                    label = { Text(text = stringResource(R.string.cancellation_field_body)) },
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
                        unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
                    ),
                )

                if (isManuallyEdited) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End,
                    ) {
                        TextButton(
                            onClick = {
                                isManuallyEdited = false
                                subject = generatedSubject
                                body = generatedBody
                            },
                            modifier = Modifier.heightIn(min = spacing.minTouchTarget),
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Refresh,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(modifier = Modifier.width(spacing.xs))
                            Text(text = stringResource(R.string.cancellation_action_reset))
                        }
                    }
                }

                // Rechtlicher Kurzhinweis
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(spacing.xs),
                    verticalAlignment = Alignment.Top,
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Info,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier
                            .padding(top = 2.dp)
                            .size(16.dp),
                    )
                    Text(
                        text = stringResource(R.string.cancellation_disclaimer),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            // Zone 3: Sticky Footer mit System- und Tastatur-Insets
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainer,
                tonalElevation = 2.dp,
            ) {
                val handleCopy: () -> Unit = {
                    val shouldSave = hasDetailsChanged && saveDetails
                    if (shouldSave && trimmedEmail.isNotEmpty() && !onValidateEmail(trimmedEmail)) {
                        showEmailError = true
                        coroutineScope.launch { scrollState.animateScrollTo(0) }
                    } else {
                        showNoEmailAppError = false
                        copiedFeedback = true
                        onCopyText(
                            body,
                            shouldSave,
                            trimmedEmail.takeIf { it.isNotEmpty() },
                            trimmedNumber.takeIf { it.isNotEmpty() },
                        )
                    }
                }

                val handleOpenEmail: () -> Unit = {
                    if (trimmedEmail.isNotEmpty() && !onValidateEmail(trimmedEmail)) {
                        showEmailError = true
                        coroutineScope.launch { scrollState.animateScrollTo(0) }
                    } else {
                        val shouldSave = hasDetailsChanged && saveDetails
                        val opened = onOpenEmailDraft(
                            trimmedEmail.takeIf { it.isNotEmpty() },
                            subject.trim(),
                            body,
                            shouldSave,
                            trimmedNumber.takeIf { it.isNotEmpty() },
                        )
                        if (opened) {
                            showNoEmailAppError = false
                        } else {
                            showNoEmailAppError = true
                            coroutineScope.launch { scrollState.animateScrollTo(0) }
                        }
                    }
                }

                val footerModifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .imePadding()
                    .padding(horizontal = spacing.md, vertical = spacing.sm)

                if (isLargeFont) {
                    Column(
                        modifier = footerModifier,
                        verticalArrangement = Arrangement.spacedBy(spacing.xs),
                    ) {
                        Button(
                            onClick = handleOpenEmail,
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = spacing.minTouchTarget),
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.MailOutline,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(modifier = Modifier.width(spacing.xs))
                            Text(text = stringResource(R.string.cancellation_action_open_email))
                        }
                        OutlinedButton(
                            onClick = handleCopy,
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = spacing.minTouchTarget),
                        ) {
                            Icon(
                                imageVector = if (copiedFeedback) {
                                    Icons.Outlined.Check
                                } else {
                                    Icons.Outlined.ContentCopy
                                },
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(modifier = Modifier.width(spacing.xs))
                            Text(
                                text = stringResource(
                                    if (copiedFeedback) {
                                        R.string.cancellation_action_copied
                                    } else {
                                        R.string.cancellation_action_copy
                                    },
                                ),
                            )
                        }
                    }
                } else {
                    Row(
                        modifier = footerModifier,
                        horizontalArrangement = Arrangement.spacedBy(spacing.sm),
                    ) {
                        OutlinedButton(
                            onClick = handleCopy,
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = spacing.minTouchTarget),
                        ) {
                            Icon(
                                imageVector = if (copiedFeedback) {
                                    Icons.Outlined.Check
                                } else {
                                    Icons.Outlined.ContentCopy
                                },
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(modifier = Modifier.width(spacing.xs))
                            Text(
                                text = stringResource(
                                    if (copiedFeedback) {
                                        R.string.cancellation_action_copied
                                    } else {
                                        R.string.cancellation_action_copy
                                    },
                                ),
                            )
                        }
                        Button(
                            onClick = handleOpenEmail,
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = spacing.minTouchTarget),
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.MailOutline,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(modifier = Modifier.width(spacing.xs))
                            Text(text = stringResource(R.string.cancellation_action_open_email))
                        }
                    }
                }
            }
        }
    }
}

private fun stripLineBreaks(value: String): String =
    value.replace("\r", "").replace("\n", "")

private fun sanitizeSingleLineControlChars(value: String): String =
    value.filter { ch -> ch != '\r' && ch != '\n' && !ch.isISOControl() }
