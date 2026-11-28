package de.abokiller.ui.components

import androidx.annotation.StringRes
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Apps
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.Category
import androidx.compose.material.icons.outlined.DirectionsTransit
import androidx.compose.material.icons.outlined.FitnessCenter
import androidx.compose.material.icons.outlined.Newspaper
import androidx.compose.material.icons.outlined.PlayCircle
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.Smartphone
import androidx.compose.ui.graphics.vector.ImageVector
import de.abokiller.R
import de.abokiller.domain.model.BillingInterval
import de.abokiller.domain.model.SubscriptionCategory
import de.abokiller.domain.model.SubscriptionStatus

@StringRes
fun SubscriptionCategory.labelRes(): Int = when (this) {
    SubscriptionCategory.STREAMING -> R.string.category_streaming
    SubscriptionCategory.FITNESS -> R.string.category_fitness
    SubscriptionCategory.SOFTWARE -> R.string.category_software
    SubscriptionCategory.TELECOM -> R.string.category_telecom
    SubscriptionCategory.INSURANCE -> R.string.category_insurance
    SubscriptionCategory.NEWS_MEDIA -> R.string.category_news_media
    SubscriptionCategory.MOBILITY -> R.string.category_mobility
    SubscriptionCategory.UTILITIES -> R.string.category_utilities
    SubscriptionCategory.OTHER -> R.string.category_other
}

fun SubscriptionCategory.icon(): ImageVector = when (this) {
    SubscriptionCategory.STREAMING -> Icons.Outlined.PlayCircle
    SubscriptionCategory.FITNESS -> Icons.Outlined.FitnessCenter
    SubscriptionCategory.SOFTWARE -> Icons.Outlined.Apps
    SubscriptionCategory.TELECOM -> Icons.Outlined.Smartphone
    SubscriptionCategory.INSURANCE -> Icons.Outlined.Shield
    SubscriptionCategory.NEWS_MEDIA -> Icons.Outlined.Newspaper
    SubscriptionCategory.MOBILITY -> Icons.Outlined.DirectionsTransit
    SubscriptionCategory.UTILITIES -> Icons.Outlined.Bolt
    SubscriptionCategory.OTHER -> Icons.Outlined.Category
}

@StringRes
fun BillingInterval.labelRes(): Int = when (this) {
    BillingInterval.WEEKLY -> R.string.interval_weekly
    BillingInterval.MONTHLY -> R.string.interval_monthly
    BillingInterval.QUARTERLY -> R.string.interval_quarterly
    BillingInterval.SEMI_ANNUALLY -> R.string.interval_semi_annually
    BillingInterval.YEARLY -> R.string.interval_yearly
    BillingInterval.CUSTOM -> R.string.interval_custom
}

@StringRes
fun BillingInterval.shortLabelRes(): Int = when (this) {
    BillingInterval.WEEKLY -> R.string.interval_short_weekly
    BillingInterval.MONTHLY -> R.string.interval_short_monthly
    BillingInterval.QUARTERLY -> R.string.interval_short_quarterly
    BillingInterval.SEMI_ANNUALLY -> R.string.interval_short_semi_annually
    BillingInterval.YEARLY -> R.string.interval_short_yearly
    BillingInterval.CUSTOM -> R.string.interval_short_custom
}

@StringRes
fun SubscriptionStatus.labelRes(): Int = when (this) {
    SubscriptionStatus.ACTIVE -> R.string.status_active
    SubscriptionStatus.PAUSED -> R.string.status_paused
    SubscriptionStatus.CANCELLED -> R.string.status_cancelled
    SubscriptionStatus.ENDED -> R.string.status_ended
    SubscriptionStatus.ARCHIVED -> R.string.status_archived
}

@StringRes
fun SubscriptionStatus.descriptionRes(): Int = when (this) {
    SubscriptionStatus.ACTIVE -> R.string.status_desc_active
    SubscriptionStatus.PAUSED -> R.string.status_desc_paused
    SubscriptionStatus.CANCELLED -> R.string.status_desc_cancelled
    SubscriptionStatus.ENDED -> R.string.status_desc_ended
    SubscriptionStatus.ARCHIVED -> R.string.status_desc_archived
}
