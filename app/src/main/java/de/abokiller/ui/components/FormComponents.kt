package de.abokiller.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CalendarToday
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import de.abokiller.R
import de.abokiller.ui.theme.AboKillerTheme

val DefaultReminderLeadTimeOptions: List<Int> = listOf(30, 14, 7, 3, 1, 0)

/**
 * Eingabefeld für EUR-Beträge mit Dezimal-Tastatur, Tabellenziffern ("tnum") und Fehleranzeige.
 */
@Composable
fun CurrencyInputField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    placeholder: String? = null,
    supportingText: String? = null,
    errorText: String? = null,
    enabled: Boolean = true,
    imeAction: ImeAction = ImeAction.Next,
    onImeAction: (() -> Unit)? = null,
) {
    val isError = errorText != null
    val effectiveSupport = errorText ?: supportingText

    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier.fillMaxWidth(),
        enabled = enabled,
        singleLine = true,
        isError = isError,
        shape = MaterialTheme.shapes.small,
        textStyle = MaterialTheme.typography.bodyLarge.copy(fontFeatureSettings = "tnum"),
        label = { Text(text = label) },
        placeholder = placeholder?.let { text -> { Text(text = text) } },
        suffix = {
            Text(
                text = stringResource(R.string.currency_symbol_eur),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        },
        trailingIcon = if (isError) {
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
        supportingText = effectiveSupport?.let { text ->
            {
                Text(
                    text = text,
                    style = MaterialTheme.typography.bodySmall,
                    modifier = if (isError) {
                        Modifier.semantics { liveRegion = LiveRegionMode.Polite }
                    } else {
                        Modifier
                    },
                )
            }
        },
        keyboardOptions = KeyboardOptions(
            keyboardType = KeyboardType.Decimal,
            imeAction = imeAction,
        ),
        keyboardActions = KeyboardActions(
            onDone = { onImeAction?.invoke() },
            onNext = { onImeAction?.invoke() },
        ),
    )
}

/**
 * Barrierefreies Datumsfeld zum Öffnen des Material-3-DatePickers.
 * Der gesamte Feldbereich ist für Touch, TalkBack, Switch Access und Tastatur als [Role.Button]
 * bedienbar; das optionale 48-dp-Löschen-Icon steht als eigenes Geschwister-Element bereit.
 */
@Composable
fun DatePickerField(
    label: String,
    formattedDate: String?,
    placeholder: String,
    onOpenPicker: () -> Unit,
    modifier: Modifier = Modifier,
    supportingText: String? = null,
    errorText: String? = null,
    enabled: Boolean = true,
    onClear: (() -> Unit)? = null,
) {
    val spacing = AboKillerTheme.spacing
    val isError = errorText != null
    val effectiveSupport = errorText ?: supportingText

    val activeColors = if (enabled) {
        val borderColor = if (isError) {
            MaterialTheme.colorScheme.error
        } else {
            MaterialTheme.colorScheme.outline
        }
        val labelColor = if (isError) {
            MaterialTheme.colorScheme.error
        } else {
            MaterialTheme.colorScheme.onSurfaceVariant
        }
        val supportColor = if (isError) {
            MaterialTheme.colorScheme.error
        } else {
            MaterialTheme.colorScheme.onSurfaceVariant
        }
        OutlinedTextFieldDefaults.colors(
            disabledTextColor = MaterialTheme.colorScheme.onSurface,
            disabledBorderColor = borderColor,
            disabledLabelColor = labelColor,
            disabledPlaceholderColor = MaterialTheme.colorScheme.onSurfaceVariant,
            disabledLeadingIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
            disabledSupportingTextColor = supportColor,
        )
    } else {
        OutlinedTextFieldDefaults.colors()
    }

    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(spacing.xxs),
    ) {
        Box(
            modifier = Modifier
                .weight(1f)
                .clip(MaterialTheme.shapes.small)
                .clickable(
                    enabled = enabled,
                    role = Role.Button,
                    onClickLabel = placeholder,
                    onClick = onOpenPicker,
                ),
        ) {
            OutlinedTextField(
                value = formattedDate.orEmpty(),
                onValueChange = {},
                modifier = Modifier.fillMaxWidth(),
                readOnly = true,
                enabled = false,
                singleLine = true,
                isError = isError,
                shape = MaterialTheme.shapes.small,
                colors = activeColors,
                textStyle = MaterialTheme.typography.bodyLarge.copy(fontFeatureSettings = "tnum"),
                label = { Text(text = label) },
                placeholder = { Text(text = placeholder) },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Outlined.CalendarToday,
                        contentDescription = null,
                    )
                },
                supportingText = effectiveSupport?.let { text ->
                    {
                        Text(
                            text = text,
                            style = MaterialTheme.typography.bodySmall,
                            modifier = if (isError) {
                                Modifier.semantics { liveRegion = LiveRegionMode.Polite }
                            } else {
                                Modifier
                            },
                        )
                    }
                },
            )
        }

        if (formattedDate != null && onClear != null && enabled) {
            IconButton(
                onClick = onClear,
                modifier = Modifier
                    .padding(top = spacing.xs)
                    .sizeIn(
                        minWidth = spacing.minTouchTarget,
                        minHeight = spacing.minTouchTarget,
                    ),
            ) {
                Icon(
                    imageVector = Icons.Outlined.Close,
                    contentDescription = stringResource(R.string.action_clear_date),
                )
            }
        }
    }
}

/**
 * Multi-Select-Auswahl für Erinnerungs-Vorlaufzeiten in Tagen.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ReminderLeadTimeSelector(
    selectedDays: Set<Int>,
    onToggleDay: (Int) -> Unit,
    enabled: Boolean,
    modifier: Modifier = Modifier,
    options: List<Int> = DefaultReminderLeadTimeOptions,
    hintText: String? = null,
) {
    val spacing = AboKillerTheme.spacing

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(spacing.xs),
    ) {
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(spacing.xs),
            verticalArrangement = Arrangement.spacedBy(spacing.xs),
        ) {
            options.forEach { day ->
                val selected = day in selectedDays
                val label = when (day) {
                    0 -> stringResource(R.string.editor_reminder_day_0)
                    1 -> stringResource(R.string.editor_reminder_day_1)
                    else -> stringResource(R.string.editor_reminder_day_n, day)
                }

                FilterChip(
                    selected = selected,
                    onClick = { onToggleDay(day) },
                    enabled = enabled,
                    shape = MaterialTheme.shapes.small,
                    label = {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelLarge.copy(
                                fontFeatureSettings = "tnum",
                            ),
                        )
                    },
                    leadingIcon = if (selected) {
                        {
                            Icon(
                                imageVector = Icons.Outlined.Check,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    } else {
                        null
                    },
                )
            }
        }

        hintText?.let { text ->
            Text(
                text = text,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
