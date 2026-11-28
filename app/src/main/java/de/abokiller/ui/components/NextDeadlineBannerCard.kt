package de.abokiller.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import de.abokiller.R
import de.abokiller.domain.model.BillingInterval
import de.abokiller.domain.model.DeadlineState
import de.abokiller.domain.model.Subscription
import de.abokiller.ui.theme.AboKillerTheme

/**
 * Hervorgehobene Fristkarte für die Dashboard-Sektion „Als Nächstes kündigen“.
 * Nutzt einen 4-dp-Akzentstreifen links, Kategorie-Icon, konkretes Datum, [DeadlineStatusBadge]
 * und den Vertragspreis.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun NextDeadlineBannerCard(
    subscription: Subscription,
    deadlineState: DeadlineState,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val spacing = AboKillerTheme.spacing
    val numericStyles = AboKillerTheme.numericStyles
    val role = deadlineStateColorRole(deadlineState)
    val isLargeFont = LocalConfiguration.current.fontScale >= 1.4f
    val isActiveTrial = subscription.isTrial && subscription.status.isActiveForCostsAndReminders
    val showMonthlyCancellableBadge = subscription.isMonthlyCancellable &&
        !subscription.isTrial &&
        subscription.status.isActiveForCostsAndReminders &&
        deadlineState !is DeadlineState.MonthlyCancellable

    val intervalLabel = if (
        subscription.billingInterval == BillingInterval.CUSTOM &&
        !subscription.customIntervalLabel.isNullOrBlank()
    ) {
        subscription.customIntervalLabel
    } else {
        stringResource(subscription.billingInterval.shortLabelRes())
    }

    val trialAfterwardsText = if (isActiveTrial && subscription.priceCents > 0L) {
        stringResource(
            R.string.trial_afterwards_price,
            CurrencyFormatter.formatCents(subscription.priceCents),
            intervalLabel,
        )
    } else {
        null
    }

    Surface(
        onClick = onClick,
        modifier = modifier
            .fillMaxWidth()
            .semantics(mergeDescendants = true) {},
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, role.border.copy(alpha = 0.55f)),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(IntrinsicSize.Min),
        ) {
            // 4-dp-Akzentstreifen für sofortige visuelle Dringlichkeitsführung
            Box(
                modifier = Modifier
                    .width(4.dp)
                    .fillMaxHeight()
                    .background(role.accent),
            )

            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(spacing.cardPadding),
                verticalArrangement = Arrangement.spacedBy(spacing.sm),
            ) {
                // Status-Badge, optionales Probeabo-Badge und konkretes Kündigungsdatum
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalArrangement = Arrangement.spacedBy(spacing.xxs),
                ) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(spacing.xxs),
                        verticalArrangement = Arrangement.spacedBy(spacing.xxs),
                    ) {
                        DeadlineStatusBadge(deadlineState = deadlineState)
                        if (isActiveTrial) {
                            TrialBadge()
                        } else if (showMonthlyCancellableBadge) {
                            MonthlyCancellableBadge()
                        }
                    }
                    subscription.cancellationDeadline?.let { deadline ->
                        Text(
                            text = stringResource(
                                R.string.deadline_date_prefix,
                                DateFormatter.formatShort(deadline),
                            ),
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontFeatureSettings = "tnum",
                            ),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.align(Alignment.CenterVertically),
                        )
                    }
                }

                // Abo-Identität und Preis
                if (isLargeFont) {
                    Column(verticalArrangement = Arrangement.spacedBy(spacing.xs)) {
                        NextDeadlineIdentityRow(subscription = subscription)
                        if (isActiveTrial) {
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = CurrencyFormatter.formatCents(0L),
                                    style = numericStyles.moneyRow,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                                trialAfterwardsText?.let { text ->
                                    Text(
                                        text = text,
                                        style = numericStyles.moneySub,
                                        color = MaterialTheme.colorScheme.tertiary,
                                    )
                                }
                            }
                        } else {
                            NextDeadlinePriceText(
                                priceCents = subscription.priceCents,
                                intervalLabel = intervalLabel,
                                numericStyle = numericStyles.moneyRow,
                            )
                        }
                    }
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(spacing.sm),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        NextDeadlineIdentityRow(
                            subscription = subscription,
                            modifier = Modifier.weight(1f),
                        )
                        Column(horizontalAlignment = Alignment.End) {
                            if (isActiveTrial) {
                                Text(
                                    text = CurrencyFormatter.formatCents(0L),
                                    style = numericStyles.moneyRow,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                                trialAfterwardsText?.let { text ->
                                    Text(
                                        text = text,
                                        style = numericStyles.moneySub,
                                        color = MaterialTheme.colorScheme.tertiary,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            } else {
                                Text(
                                    text = CurrencyFormatter.formatCents(subscription.priceCents),
                                    style = numericStyles.moneyRow,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                                Text(
                                    text = intervalLabel,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun NextDeadlineIdentityRow(
    subscription: Subscription,
    modifier: Modifier = Modifier,
) {
    val spacing = AboKillerTheme.spacing
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(spacing.sm),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.secondaryContainer),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = subscription.category.icon(),
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSecondaryContainer,
                modifier = Modifier.size(20.dp),
            )
        }
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = subscription.name,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            val subtitle = subscription.provider?.takeIf { it.isNotBlank() }
                ?: stringResource(subscription.category.labelRes())
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun NextDeadlinePriceText(
    priceCents: Long,
    intervalLabel: String,
    numericStyle: androidx.compose.ui.text.TextStyle,
) {
    val spacing = AboKillerTheme.spacing
    Row(
        horizontalArrangement = Arrangement.spacedBy(spacing.xs),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = CurrencyFormatter.formatCents(priceCents),
            style = numericStyle,
            color = MaterialTheme.colorScheme.onSurface,
        )
        Text(
            text = intervalLabel,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
