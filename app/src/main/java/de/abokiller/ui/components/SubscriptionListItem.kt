package de.abokiller.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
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
import de.abokiller.domain.model.NormalizedCost
import de.abokiller.domain.model.Subscription
import de.abokiller.ui.theme.AboKillerTheme

/**
 * Zentrale, wiederverwendbare Abo-Karte für Dashboard und Abo-Liste.
 * Inaktive Status werden mit reduzierter Sättigung und neutralem Status-Chip dargestellt.
 * Bricht ab [fontScale] >= 1,5 sauber um.
 */
@Composable
fun SubscriptionListItem(
    subscription: Subscription,
    deadlineState: DeadlineState,
    normalizedCost: NormalizedCost?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val spacing = AboKillerTheme.spacing
    val numericStyles = AboKillerTheme.numericStyles
    val isActive = subscription.status.isActiveForCostsAndReminders
    val isActiveTrial = subscription.isTrial && isActive
    val isLargeFont = LocalConfiguration.current.fontScale >= 1.4f

    val iconContainerColor = if (isActive) {
        MaterialTheme.colorScheme.secondaryContainer
    } else {
        MaterialTheme.colorScheme.surfaceContainerHighest
    }
    val iconTint = if (isActive) {
        MaterialTheme.colorScheme.onSecondaryContainer
    } else {
        MaterialTheme.colorScheme.onSurfaceVariant
    }
    val titleColor = if (isActive) {
        MaterialTheme.colorScheme.onSurface
    } else {
        MaterialTheme.colorScheme.onSurfaceVariant
    }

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

    val approxMonthlyText = if (
        !isActiveTrial &&
        subscription.billingInterval != BillingInterval.MONTHLY &&
        normalizedCost?.monthlyCents != null
    ) {
        stringResource(
            R.string.dashboard_per_month_approx,
            CurrencyFormatter.formatCents(normalizedCost.monthlyCents),
        )
    } else {
        null
    }

    Surface(
        onClick = onClick,
        modifier = modifier
            .fillMaxWidth()
            .semantics(mergeDescendants = true) {},
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        if (isLargeFont) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 64.dp)
                    .padding(spacing.cardPadding),
                verticalArrangement = Arrangement.spacedBy(spacing.sm),
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(spacing.sm),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    CategoryIconBadge(
                        subscription = subscription,
                        containerColor = iconContainerColor,
                        iconTint = iconTint,
                    )
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        Text(
                            text = subscription.name,
                            style = MaterialTheme.typography.titleMedium,
                            color = titleColor,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                        subscription.provider?.takeIf { it.isNotBlank() }?.let { provider ->
                            Text(
                                text = provider,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }

                SubscriptionStatusIndicator(
                    subscription = subscription,
                    deadlineState = deadlineState,
                    isActive = isActive,
                )

                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    if (isActiveTrial) {
                        Text(
                            text = CurrencyFormatter.formatCents(0L),
                            style = numericStyles.moneyRow,
                            color = titleColor,
                        )
                        trialAfterwardsText?.let { text ->
                            Text(
                                text = text,
                                style = numericStyles.moneySub,
                                color = MaterialTheme.colorScheme.tertiary,
                            )
                        }
                    } else {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(spacing.xs),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = CurrencyFormatter.formatCents(subscription.priceCents),
                                style = numericStyles.moneyRow,
                                color = titleColor,
                            )
                            Text(
                                text = intervalLabel,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        approxMonthlyText?.let { text ->
                            Text(
                                text = text,
                                style = numericStyles.moneySub,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        } else {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 64.dp)
                    .padding(spacing.cardPadding),
                horizontalArrangement = Arrangement.spacedBy(spacing.sm),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                CategoryIconBadge(
                    subscription = subscription,
                    containerColor = iconContainerColor,
                    iconTint = iconTint,
                )

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(spacing.xxs),
                ) {
                    Text(
                        text = subscription.name,
                        style = MaterialTheme.typography.titleMedium,
                        color = titleColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    subscription.provider?.takeIf { it.isNotBlank() }?.let { provider ->
                        Text(
                            text = provider,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    SubscriptionStatusIndicator(
                        subscription = subscription,
                        deadlineState = deadlineState,
                        isActive = isActive,
                    )
                }

                Column(
                    horizontalAlignment = Alignment.End,
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    if (isActiveTrial) {
                        Text(
                            text = CurrencyFormatter.formatCents(0L),
                            style = numericStyles.moneyRow,
                            color = titleColor,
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
                            color = titleColor,
                        )
                        Text(
                            text = intervalLabel,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        approxMonthlyText?.let { text ->
                            Text(
                                text = text,
                                style = numericStyles.moneySub,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CategoryIconBadge(
    subscription: Subscription,
    containerColor: androidx.compose.ui.graphics.Color,
    iconTint: androidx.compose.ui.graphics.Color,
) {
    Box(
        modifier = Modifier
            .size(40.dp)
            .clip(CircleShape)
            .background(containerColor),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = subscription.category.icon(),
            contentDescription = null,
            tint = iconTint,
            modifier = Modifier.size(20.dp),
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SubscriptionStatusIndicator(
    subscription: Subscription,
    deadlineState: DeadlineState,
    isActive: Boolean,
) {
    val spacing = AboKillerTheme.spacing
    if (isActive) {
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(spacing.xxs),
            verticalArrangement = Arrangement.spacedBy(spacing.xxs),
        ) {
            DeadlineStatusBadge(deadlineState = deadlineState)
            if (subscription.isTrial) {
                TrialBadge()
            } else if (
                subscription.isMonthlyCancellable &&
                deadlineState !is DeadlineState.MonthlyCancellable
            ) {
                MonthlyCancellableBadge()
            }
        }
    } else {
        Text(
            text = stringResource(subscription.status.labelRes()),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier
                .clip(MaterialTheme.shapes.small)
                .background(MaterialTheme.colorScheme.surfaceContainerHighest)
                .padding(horizontal = spacing.xs, vertical = spacing.xxs),
        )
    }
}
