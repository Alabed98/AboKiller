package de.abokiller.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.SystemUpdate
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import de.abokiller.R
import de.abokiller.ui.theme.AboKillerTheme
import de.abokiller.update.UpdateErrorReason
import de.abokiller.update.UpdateManifest
import de.abokiller.update.UpdateSheetState
import java.util.Locale
import kotlin.math.roundToInt

/**
 * Material-3-Bottom-Sheet für den vollständigen In-App-Update-Ablauf (Details, Download,
 * Verifizierung, Installationsberechtigung, Installationsstart und Fehlerzustände).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun UpdateSheet(
    installedVersionName: String,
    state: UpdateSheetState,
    onStartDownload: () -> Unit,
    onCancelDownload: () -> Unit,
    onOpenInstallPermissionSettings: () -> Unit,
    onTriggerInstall: () -> Unit,
    onLaterClick: () -> Unit,
    onDismiss: () -> Unit,
) {
    val spacing = AboKillerTheme.spacing
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val manifest = state.manifestOrNull()

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = MaterialTheme.shapes.extraLarge,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            // Zone 1: Fixer Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = spacing.md)
                    .padding(bottom = spacing.sm),
                horizontalArrangement = Arrangement.spacedBy(spacing.sm),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primaryContainer),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Outlined.SystemUpdate,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.size(20.dp),
                    )
                }

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Text(
                        text = stringResource(R.string.update_sheet_title),
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.semantics { heading() },
                    )
                    Text(
                        text = stringResource(
                            R.string.update_sheet_version_transition,
                            installedVersionName,
                            manifest.versionName,
                        ),
                        style = MaterialTheme.typography.bodySmall.copy(
                            fontFeatureSettings = "tnum",
                        ),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            // Zone 2: Scrollbarer Body
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f, fill = false)
                    .verticalScroll(rememberScrollState())
                    .padding(spacing.md)
                    .then(
                        if (state is UpdateSheetState.Verifying) {
                            Modifier.navigationBarsPadding()
                        } else {
                            Modifier
                        },
                    ),
                verticalArrangement = Arrangement.spacedBy(spacing.md),
            ) {
                when (state) {
                    is UpdateSheetState.Available -> UpdateAvailableBody(manifest = state.manifest)
                    is UpdateSheetState.Downloading -> UpdateDownloadingBody(state = state)
                    is UpdateSheetState.Verifying -> UpdateVerifyingBody()
                    is UpdateSheetState.NeedsInstallPermission -> UpdatePermissionBody()
                    is UpdateSheetState.ReadyToInstall -> UpdateReadyBody()
                    is UpdateSheetState.Error -> UpdateErrorBody(reason = state.reason)
                }
            }

            // Zone 3: Sticky Footer mit vollbreiten vertikal gestapelten Buttons (>= 48 dp)
            if (state !is UpdateSheetState.Verifying) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    tonalElevation = 2.dp,
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .navigationBarsPadding()
                            .padding(horizontal = spacing.md, vertical = spacing.sm),
                        verticalArrangement = Arrangement.spacedBy(spacing.xs),
                    ) {
                        when (state) {
                            is UpdateSheetState.Available -> {
                                Button(
                                    onClick = onStartDownload,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = spacing.minTouchTarget),
                                ) {
                                    Text(text = stringResource(R.string.update_action_now))
                                }
                                TextButton(
                                    onClick = onLaterClick,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = spacing.minTouchTarget),
                                ) {
                                    Text(text = stringResource(R.string.update_action_later))
                                }
                            }

                            is UpdateSheetState.Downloading -> {
                                OutlinedButton(
                                    onClick = onCancelDownload,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = spacing.minTouchTarget),
                                ) {
                                    Text(text = stringResource(R.string.action_cancel))
                                }
                            }

                            is UpdateSheetState.NeedsInstallPermission -> {
                                Button(
                                    onClick = onOpenInstallPermissionSettings,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = spacing.minTouchTarget),
                                ) {
                                    Text(text = stringResource(R.string.update_permission_action))
                                }
                                TextButton(
                                    onClick = onCancelDownload,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = spacing.minTouchTarget),
                                ) {
                                    Text(text = stringResource(R.string.action_cancel))
                                }
                            }

                            is UpdateSheetState.ReadyToInstall -> {
                                Button(
                                    onClick = onTriggerInstall,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = spacing.minTouchTarget),
                                ) {
                                    Text(text = stringResource(R.string.update_action_install))
                                }
                                TextButton(
                                    onClick = onDismiss,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = spacing.minTouchTarget),
                                ) {
                                    Text(text = stringResource(R.string.action_close))
                                }
                            }

                            is UpdateSheetState.Error -> {
                                val retryAction = if (
                                    state.reason == UpdateErrorReason.INSTALLER_UNAVAILABLE
                                ) {
                                    onTriggerInstall
                                } else {
                                    onStartDownload
                                }
                                Button(
                                    onClick = retryAction,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = spacing.minTouchTarget),
                                ) {
                                    Text(text = stringResource(R.string.action_retry))
                                }
                                TextButton(
                                    onClick = onDismiss,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = spacing.minTouchTarget),
                                ) {
                                    Text(text = stringResource(R.string.action_close))
                                }
                            }

                            is UpdateSheetState.Verifying -> Unit
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun UpdateAvailableBody(manifest: UpdateManifest) {
    val spacing = AboKillerTheme.spacing
    val notesText = manifest.releaseNotes.trim().ifEmpty {
        stringResource(R.string.update_sheet_notes_fallback)
    }

    Column(verticalArrangement = Arrangement.spacedBy(spacing.xs)) {
        Text(
            text = stringResource(R.string.update_sheet_whats_new),
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurface,
        )
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = MaterialTheme.shapes.medium,
            color = MaterialTheme.colorScheme.surfaceContainerLowest,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        ) {
            Text(
                text = notesText,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.padding(spacing.cardPadding),
            )
        }
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(spacing.xs),
        verticalAlignment = Alignment.Top,
    ) {
        Icon(
            imageVector = Icons.Outlined.Shield,
            contentDescription = null,
            tint = AboKillerTheme.colors.ok.accent,
            modifier = Modifier
                .padding(top = 1.dp)
                .size(18.dp),
        )
        Text(
            text = stringResource(R.string.update_sheet_data_safe_hint),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun UpdateDownloadingBody(state: UpdateSheetState.Downloading) {
    val spacing = AboKillerTheme.spacing
    val totalBytes = state.totalBytes

    Column(verticalArrangement = Arrangement.spacedBy(spacing.sm)) {
        Text(
            text = stringResource(R.string.update_downloading_title),
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
        )

        if (totalBytes != null && totalBytes > 0L) {
            val progress = (state.downloadedBytes.toFloat() / totalBytes.toFloat())
                .coerceIn(0f, 1f)
            val percent = (progress * 100f).roundToInt()

            LinearProgressIndicator(
                progress = { progress },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(8.dp)
                    .clip(MaterialTheme.shapes.extraSmall),
            )
            // Bewusst ohne LiveRegion, um TalkBack bei laufendem Fortschritt nicht zu überfluten.
            Text(
                text = stringResource(
                    R.string.update_downloading_progress,
                    percent,
                    formatMegabytes(state.downloadedBytes),
                    formatMegabytes(totalBytes),
                ),
                style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        } else {
            LinearProgressIndicator(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(8.dp)
                    .clip(MaterialTheme.shapes.extraSmall),
            )
            // Bewusst ohne LiveRegion, um TalkBack bei laufendem Fortschritt nicht zu überfluten.
            Text(
                text = stringResource(
                    R.string.update_downloading_bytes_only,
                    formatMegabytes(state.downloadedBytes),
                ),
                style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun UpdateVerifyingBody() {
    val spacing = AboKillerTheme.spacing

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .semantics { liveRegion = LiveRegionMode.Polite },
        verticalArrangement = Arrangement.spacedBy(spacing.sm),
    ) {
        Text(
            text = stringResource(R.string.update_verifying_title),
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
        )
        LinearProgressIndicator(
            modifier = Modifier
                .fillMaxWidth()
                .height(8.dp)
                .clip(MaterialTheme.shapes.extraSmall),
        )
    }
}

@Composable
private fun UpdatePermissionBody() {
    UpdateStatusCard(
        icon = Icons.Outlined.Settings,
        title = stringResource(R.string.update_permission_title),
        body = stringResource(R.string.update_permission_body),
        containerColor = MaterialTheme.colorScheme.secondaryContainer,
        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
        borderColor = MaterialTheme.colorScheme.outlineVariant,
    )
}

@Composable
private fun UpdateReadyBody() {
    val okRole = AboKillerTheme.colors.ok
    UpdateStatusCard(
        icon = Icons.Outlined.CheckCircle,
        title = stringResource(R.string.update_ready_title),
        body = stringResource(R.string.update_ready_body),
        containerColor = okRole.container,
        contentColor = okRole.onContainer,
        borderColor = okRole.border.copy(alpha = 0.45f),
    )
}

@Composable
private fun UpdateErrorBody(reason: UpdateErrorReason) {
    val title: String
    val body: String?
    when (reason) {
        UpdateErrorReason.DOWNLOAD_FAILED -> {
            title = stringResource(R.string.update_error_download_title)
            body = stringResource(R.string.update_error_download_body)
        }
        UpdateErrorReason.VERIFICATION_FAILED -> {
            title = stringResource(R.string.update_error_checksum_title)
            body = stringResource(R.string.update_error_checksum_body)
        }
        UpdateErrorReason.INSTALLER_UNAVAILABLE -> {
            title = stringResource(R.string.update_error_installer_unavailable)
            body = null
        }
    }

    UpdateStatusCard(
        icon = Icons.Outlined.ErrorOutline,
        title = title,
        body = body,
        containerColor = MaterialTheme.colorScheme.errorContainer,
        contentColor = MaterialTheme.colorScheme.onErrorContainer,
        borderColor = MaterialTheme.colorScheme.error.copy(alpha = 0.5f),
    )
}

@Composable
private fun UpdateStatusCard(
    icon: ImageVector,
    title: String,
    body: String?,
    containerColor: Color,
    contentColor: Color,
    borderColor: Color,
) {
    val spacing = AboKillerTheme.spacing

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .semantics { liveRegion = LiveRegionMode.Polite },
        shape = MaterialTheme.shapes.medium,
        color = containerColor,
        border = BorderStroke(1.dp, borderColor),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(spacing.cardPadding),
            horizontalArrangement = Arrangement.spacedBy(spacing.sm),
            verticalAlignment = Alignment.Top,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = contentColor,
                modifier = Modifier
                    .padding(top = 2.dp)
                    .size(22.dp),
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(spacing.xxs),
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    color = contentColor,
                )
                if (body != null) {
                    Text(
                        text = body,
                        style = MaterialTheme.typography.bodyMedium,
                        color = contentColor,
                    )
                }
            }
        }
    }
}

private fun UpdateSheetState.manifestOrNull(): UpdateManifest = when (this) {
    is UpdateSheetState.Available -> manifest
    is UpdateSheetState.Downloading -> manifest
    is UpdateSheetState.Verifying -> manifest
    is UpdateSheetState.NeedsInstallPermission -> manifest
    is UpdateSheetState.ReadyToInstall -> manifest
    is UpdateSheetState.Error -> manifest
}

private fun formatMegabytes(bytes: Long): String {
    val megabytes = bytes.coerceAtLeast(0L) / (1024.0 * 1024.0)
    return String.format(Locale.GERMANY, "%.1f MB", megabytes)
}
