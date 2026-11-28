package de.abokiller.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import de.abokiller.R
import de.abokiller.domain.model.CategoryCostBreakdown
import de.abokiller.domain.model.SubscriptionCategory
import de.abokiller.ui.theme.AboKillerTheme
import kotlin.math.roundToInt

/**
 * Vertikale Kategorie-Kostenaufschlüsselung mit horizontalen Fortschrittsbalken
 * ohne externe Chart-Bibliothek.
 */
@Composable
fun CategoryBreakdownCard(
    breakdowns: List<CategoryCostBreakdown>,
    monthlyTotalCents: Long,
    modifier: Modifier = Modifier,
    onCategoryClick: ((SubscriptionCategory) -> Unit)? = null,
) {
    if (breakdowns.isEmpty()) return

    val spacing = AboKillerTheme.spacing

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = spacing.xs),
        ) {
            breakdowns.forEachIndexed { index, breakdown ->
                val fraction = if (monthlyTotalCents > 0L) {
                    (breakdown.monthlyCents.toFloat() / monthlyTotalCents.toFloat())
                        .coerceIn(0f, 1f)
                } else {
                    0f
                }
                val percent = (fraction * 100f).roundToInt()
                val barColor = when (index) {
                    0 -> MaterialTheme.colorScheme.primary
                    1 -> MaterialTheme.colorScheme.tertiary
                    else -> MaterialTheme.colorScheme.secondary
                }

                CategoryBreakdownRow(
                    breakdown = breakdown,
                    fraction = fraction,
                    percent = percent,
                    barColor = barColor,
                    onClick = onCategoryClick?.let { callback ->
                        { callback(breakdown.category) }
                    },
                )

                if (index < breakdowns.lastIndex) {
                    HorizontalDivider(
                        modifier = Modifier.padding(horizontal = spacing.cardPadding),
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f),
                    )
                }
            }
        }
    }
}

@Composable
private fun CategoryBreakdownRow(
    breakdown: CategoryCostBreakdown,
    fraction: Float,
    percent: Int,
    barColor: Color,
    onClick: (() -> Unit)?,
) {
    val spacing = AboKillerTheme.spacing
    val numericStyles = AboKillerTheme.numericStyles
    val isLargeFont = LocalConfiguration.current.fontScale >= 1.5f

    val countText = if (breakdown.subscriptionCount == 1) {
        stringResource(R.string.dashboard_active_count_one)
    } else {
        stringResource(R.string.dashboard_active_count_many, breakdown.subscriptionCount)
    }
    val amountText = stringResource(
        R.string.dashboard_per_month_value,
        CurrencyFormatter.formatCents(breakdown.monthlyCents),
    )
    val shareText = stringResource(R.string.dashboard_category_share, percent)

    val rowModifier = Modifier
        .fillMaxWidth()
        .heightIn(min = spacing.minTouchTarget)
        .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
        .padding(horizontal = spacing.cardPadding, vertical = spacing.sm)
        .semantics(mergeDescendants = true) {}

    Column(
        modifier = rowModifier,
        verticalArrangement = Arrangement.spacedBy(spacing.xs),
    ) {
        if (isLargeFont) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(spacing.xs),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    imageVector = breakdown.category.icon(),
                    contentDescription = null,
                    tint = barColor,
                    modifier = Modifier.size(20.dp),
                )
                Text(
                    text = stringResource(breakdown.category.labelRes()),
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }
            Text(
                text = countText,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Row(
                horizontalArrangement = Arrangement.spacedBy(spacing.xs),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = amountText,
                    style = numericStyles.moneyRow,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = shareText,
                    style = numericStyles.moneySub,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        } else {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(spacing.sm),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    imageVector = breakdown.category.icon(),
                    contentDescription = null,
                    tint = barColor,
                    modifier = Modifier.size(20.dp),
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(breakdown.category.labelRes()),
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = countText,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = amountText,
                        style = numericStyles.moneyRow,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = shareText,
                        style = numericStyles.moneySub,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        // Horizontaler Fortschrittsbalken (4-dp-Radius)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(8.dp)
                .clip(MaterialTheme.shapes.extraSmall)
                .background(MaterialTheme.colorScheme.surfaceContainerHighest),
        ) {
            if (fraction > 0f) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(fraction = fraction.coerceAtLeast(0.02f))
                        .fillMaxHeight()
                        .clip(MaterialTheme.shapes.extraSmall)
                        .background(barColor),
                )
            }
        }
    }
}
