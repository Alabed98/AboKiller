package de.abokiller.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Verbindliches 4/8-dp-Abstandsraster sowie Material-3-Touch-Zielgrößen für Abo-Killer.
 */
@Immutable
data class AboKillerSpacing(
    val xxs: Dp = 4.dp,
    val xs: Dp = 8.dp,
    val sm: Dp = 12.dp,
    val md: Dp = 16.dp,
    val lg: Dp = 24.dp,
    val xl: Dp = 32.dp,
    val xxl: Dp = 48.dp,
    val screenHorizontalCompact: Dp = 16.dp,
    val screenHorizontalExpanded: Dp = 24.dp,
    val cardPadding: Dp = 16.dp,
    val listItemGap: Dp = 12.dp,
    val sectionGap: Dp = 24.dp,
    val minTouchTarget: Dp = 48.dp,
    val fabListClearance: Dp = 88.dp
)

val LocalAboKillerSpacing = staticCompositionLocalOf { AboKillerSpacing() }
