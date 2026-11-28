package de.abokiller.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.platform.LocalContext

private val DefaultSpacing = AboKillerSpacing()
private val DefaultNumericStyles = AboKillerNumericStyles()

/**
 * Zentrales Material-3-Theme für Abo-Killer.
 *
 * @param darkTheme Aktiviert das dunkle Farbschema (Standard: Systemeinstellung).
 * @param dynamicColor Aktiviert optional Material You ab Android 12 (API 31).
 *   Semantische Kündigungsfrist-Farben bleiben davon bewusst unberührt.
 */
@Composable
fun AboKillerTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    dynamicColor: Boolean = false,
    content: @Composable () -> Unit
) {
    val colorScheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            val context = LocalContext.current
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }
        darkTheme -> AboKillerDarkColorScheme
        else -> AboKillerLightColorScheme
    }

    val deadlineColors = if (darkTheme) {
        DarkDeadlineStatusColors
    } else {
        LightDeadlineStatusColors
    }

    CompositionLocalProvider(
        LocalAboKillerColors provides deadlineColors,
        LocalAboKillerSpacing provides DefaultSpacing,
        LocalAboKillerNumericStyles provides DefaultNumericStyles
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = AboKillerTypography,
            shapes = AboKillerShapes,
            content = content
        )
    }
}

/**
 * Zentraler Zugriffspunkt für Abo-Killer-spezifische Design-Tokens neben [MaterialTheme].
 */
object AboKillerTheme {
    val colors: DeadlineStatusColors
        @Composable
        @ReadOnlyComposable
        get() = LocalAboKillerColors.current

    val spacing: AboKillerSpacing
        @Composable
        @ReadOnlyComposable
        get() = LocalAboKillerSpacing.current

    val numericStyles: AboKillerNumericStyles
        @Composable
        @ReadOnlyComposable
        get() = LocalAboKillerNumericStyles.current
}
