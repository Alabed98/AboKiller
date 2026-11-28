package de.abokiller.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.HourglassTop
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.ui.unit.dp
import de.abokiller.R
import de.abokiller.domain.model.CostSummary
import de.abokiller.ui.theme.AboKillerTheme

/**
 * Komfort-Überladung für [MonthlyCostHeroCard] direkt auf Basis von [CostSummary].
 */
@Composable
fun MonthlyCostHeroCard(
    costSummary: CostSummary,
    modifier: Modifier = Modifier,
) {
    MonthlyCostHeroCard(
        monthlyTotalCents = costSummary.monthlyTotalCents,
        yearlyTotalCents = costSummary.yearlyTotalCents,
        activeSubscriptionCount = costSummary.activeSubscriptionCount,
        excludedCustomCount = costSummary.excludedCustomIntervalCount,
        activeTrialCount = costSummary.activeTrialCount,
        trialPostMonthlyTotalCents = costSummary.trialPostMonthlyTotalCents,
        modifier = modifier,
    )
}

/**
 * Zentrale Kostenkarte für das Dashboard mit monatlicher und jährlicher Gesamtsumme.
 * Bricht ab [fontScale] >= 1,4 automatisch von nebeneinander auf untereinander um.
 */
@Composable
fun MonthlyCostHeroCard(
    monthlyTotalCents: Long,
    yearlyTotalCents: Long,
    activeSubscriptionCount: Int,
    excludedCustomCount: Int,
    modifier: Modifier = Modifier,
    activeTrialCount: Int = 0,
    trialPostMonthlyTotalCents: Long = 0L,
) {
    val spacing = AboKillerTheme.spacing
    val numericStyles = AboKillerTheme.numericStyles
    val isLargeFont = LocalConfiguration.current.fontScale >= 1.4f

    val activeCountText = if (activeSubscriptionCount == 1) {
        stringResource(R.string.dashboard_active_count_one)
    } else {
        stringResource(R.string.dashboard_active_count_many, activeSubscriptionCount)
    }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .semantics(mergeDescendants = true) {},
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceContainer,
        tonalElevation = 1.dp,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(spacing.cardPadding),
            verticalArrangement = Arrangement.spacedBy(spacing.sm),
        ) {
            // Kopfzeile: Monats-Label und Aktiv-Zähler (bricht bei großer Schrift sauber um)
            if (isLargeFont) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(spacing.xs),
                ) {
                    Text(
                        text = stringResource(R.string.dashboard_monthly_label),
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        text = activeCountText,
                        style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier
                            .clip(MaterialTheme.shapes.small)
                            .background(MaterialTheme.colorScheme.primaryContainer)
                            .padding(horizontal = spacing.xs, vertical = spacing.xxs),
                    )
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = stringResource(R.string.dashboard_monthly_label),
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f),
                    )
                    Text(
                        text = activeCountText,
                        style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier
                            .clip(MaterialTheme.shapes.small)
                            .background(MaterialTheme.colorScheme.primaryContainer)
                            .padding(horizontal = spacing.xs, vertical = spacing.xxs),
                    )
                }
            }

            if (isLargeFont) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(spacing.sm),
                ) {
                    Text(
                        text = CurrencyFormatter.formatCents(monthlyTotalCents),
                        style = numericStyles.moneyHero,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    Column(verticalArrangement = Arrangement.spacedBy(spacing.xxs)) {
                        Text(
                            text = stringResource(R.string.dashboard_yearly_label),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            text = CurrencyFormatter.formatCents(yearlyTotalCents),
                            style = numericStyles.moneySecondary,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Bottom,
                ) {
                    Text(
                        text = CurrencyFormatter.formatCents(monthlyTotalCents),
                        style = numericStyles.moneyHero,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.weight(1f),
                    )
                    Column(
                        horizontalAlignment = Alignment.End,
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.dashboard_yearly_label),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            text = CurrencyFormatter.formatCents(yearlyTotalCents),
                            style = numericStyles.moneySecondary,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            Column(verticalArrangement = Arrangement.spacedBy(spacing.xxs)) {
                Text(
                    text = stringResource(R.string.dashboard_normalized_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (activeTrialCount > 0) {
                    Spacer(modifier = Modifier.height(2.dp))
                    val trialText = when {
                        trialPostMonthlyTotalCents > 0L && activeTrialCount == 1 -> stringResource(
                            R.string.dashboard_trials_active_one,
                            CurrencyFormatter.formatCents(trialPostMonthlyTotalCents),
                        )
                        trialPostMonthlyTotalCents > 0L -> stringResource(
                            R.string.dashboard_trials_active_many,
                            activeTrialCount,
                            CurrencyFormatter.formatCents(trialPostMonthlyTotalCents),
                        )
                        activeTrialCount == 1 -> stringResource(
                            R.string.dashboard_trials_active_free_one,
                        )
                        else -> stringResource(
                            R.string.dashboard_trials_active_free_many,
                            activeTrialCount,
                        )
                    }
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(spacing.xxs),
                        verticalAlignment = Alignment.Top,
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.HourglassTop,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.tertiary,
                            modifier = Modifier
                                .padding(top = 1.dp)
                                .size(16.dp),
                        )
                        Text(
                            text = trialText,
                            style = MaterialTheme.typography.bodySmall.copy(
                                fontFeatureSettings = "tnum",
                            ),
                            color = MaterialTheme.colorScheme.tertiary,
                        )
                    }
                }
                if (excludedCustomCount > 0) {
                    Spacer(modifier = Modifier.height(2.dp))
                    val customText = if (excludedCustomCount == 1) {
                        stringResource(R.string.dashboard_custom_excluded_one)
                    } else {
                        stringResource(R.string.dashboard_custom_excluded_many, excludedCustomCount)
                    }
                    Text(
                        text = customText,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.tertiary,
                    )
                }
            }
        }
    }
}
