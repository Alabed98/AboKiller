package de.abokiller.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.HelpOutline
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.EventRepeat
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.NotificationsOff
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import de.abokiller.R
import de.abokiller.domain.model.DeadlineState
import de.abokiller.ui.theme.AboKillerTheme
import de.abokiller.ui.theme.StatusColorRole

/**
 * Liefert die semantische Farbrolle zu einem [DeadlineState].
 */
@Composable
fun deadlineStateColorRole(deadlineState: DeadlineState): StatusColorRole = when (deadlineState) {
    is DeadlineState.Overdue -> AboKillerTheme.colors.overdue
    is DeadlineState.DueToday,
    is DeadlineState.Urgent -> AboKillerTheme.colors.urgent
    is DeadlineState.Upcoming -> AboKillerTheme.colors.soon
    is DeadlineState.Safe -> AboKillerTheme.colors.ok
    DeadlineState.MonthlyCancellable -> StatusColorRole(
        accent = MaterialTheme.colorScheme.secondary,
        container = MaterialTheme.colorScheme.secondaryContainer,
        onContainer = MaterialTheme.colorScheme.onSecondaryContainer,
        border = MaterialTheme.colorScheme.secondary,
    )
    DeadlineState.Missing,
    DeadlineState.Inactive -> AboKillerTheme.colors.missing
}

/**
 * Kompaktes, barrierefreies Status-Pill für Kündigungsfristen mit Doppelkodierung
 * (semantische Farbe + Icon + Klartext; gestrichelter Rahmen bei fehlender Frist).
 */
@Composable
fun DeadlineStatusBadge(
    deadlineState: DeadlineState,
    modifier: Modifier = Modifier,
) {
    val role = deadlineStateColorRole(deadlineState)
    val icon = deadlineStateIcon(deadlineState)
    val label = deadlineStateLabel(deadlineState)
    val shape = MaterialTheme.shapes.small
    val spacing = AboKillerTheme.spacing

    val borderModifier = if (deadlineState is DeadlineState.Missing) {
        val dashColor = role.border
        Modifier.drawBehind {
            val strokeWidth = 1.dp.toPx()
            val radius = 8.dp.toPx()
            drawRoundRect(
                color = dashColor,
                cornerRadius = CornerRadius(radius, radius),
                style = Stroke(
                    width = strokeWidth,
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f), 0f),
                ),
            )
        }
    } else {
        val borderAlpha = if (deadlineState is DeadlineState.MonthlyCancellable) 0.40f else 0.45f
        Modifier.border(
            border = BorderStroke(1.dp, role.border.copy(alpha = borderAlpha)),
            shape = shape,
        )
    }

    Row(
        modifier = modifier
            .clip(shape)
            .background(role.container)
            .then(borderModifier)
            .padding(horizontal = spacing.xs, vertical = spacing.xxs),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(spacing.xxs),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = role.onContainer,
            modifier = Modifier.size(16.dp),
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
            color = role.onContainer,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

private fun deadlineStateIcon(deadlineState: DeadlineState): ImageVector = when (deadlineState) {
    is DeadlineState.Overdue -> Icons.Outlined.ErrorOutline
    is DeadlineState.DueToday,
    is DeadlineState.Urgent -> Icons.Outlined.NotificationsActive
    is DeadlineState.Upcoming -> Icons.Outlined.Schedule
    is DeadlineState.Safe -> Icons.Outlined.CheckCircle
    DeadlineState.MonthlyCancellable -> Icons.Outlined.EventRepeat
    DeadlineState.Missing -> Icons.AutoMirrored.Outlined.HelpOutline
    DeadlineState.Inactive -> Icons.Outlined.NotificationsOff
}

@Composable
private fun deadlineStateLabel(deadlineState: DeadlineState): String = when (deadlineState) {
    is DeadlineState.Overdue -> {
        if (deadlineState.daysOverdue <= 1L) {
            stringResource(R.string.deadline_overdue_one_day)
        } else {
            stringResource(R.string.deadline_overdue_days, deadlineState.daysOverdue)
        }
    }
    is DeadlineState.DueToday -> stringResource(R.string.deadline_due_today)
    is DeadlineState.Urgent -> {
        if (deadlineState.daysRemaining <= 1L) {
            stringResource(R.string.deadline_remaining_one_day)
        } else {
            stringResource(R.string.deadline_remaining_days, deadlineState.daysRemaining)
        }
    }
    is DeadlineState.Upcoming -> {
        stringResource(R.string.deadline_remaining_days, deadlineState.daysRemaining)
    }
    is DeadlineState.Safe -> {
        stringResource(
            R.string.deadline_date_prefix,
            DateFormatter.formatShort(deadlineState.deadline),
        )
    }
    DeadlineState.MonthlyCancellable -> stringResource(R.string.monthly_cancellable_badge)
    DeadlineState.Missing -> stringResource(R.string.deadline_missing)
    DeadlineState.Inactive -> stringResource(R.string.deadline_inactive)
}
