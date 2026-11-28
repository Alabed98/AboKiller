package de.abokiller.ui.theme

import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color

// Ruhige Finanz- & Vertragspalette: tiefes Petrol, mineralisches Schiefergrau, gedämpftes Nachtblau.
// Alle Text-/Container-Kombinationen sind nach WCAG 2.2 AA (>= 4,5:1) geprüft.

// Light-Farbwerte
private val PetrolPrimaryLight = Color(0xFF0F5C66)
private val PetrolOnPrimaryLight = Color(0xFFFFFFFF)
private val PetrolPrimaryContainerLight = Color(0xFFCBEBF0)
private val PetrolOnPrimaryContainerLight = Color(0xFF002024)

private val SlateSecondaryLight = Color(0xFF4A6267)
private val SlateOnSecondaryLight = Color(0xFFFFFFFF)
private val SlateSecondaryContainerLight = Color(0xFFD3E6EA)
private val SlateOnSecondaryContainerLight = Color(0xFF0C2024)

private val NightBlueTertiaryLight = Color(0xFF4A5A7D)
private val NightBlueOnTertiaryLight = Color(0xFFFFFFFF)
private val NightBlueTertiaryContainerLight = Color(0xFFD9E2FF)
private val NightBlueOnTertiaryContainerLight = Color(0xFF0B1B3B)

private val ErrorLight = Color(0xFFB3261E)
private val OnErrorLight = Color(0xFFFFFFFF)
private val ErrorContainerLight = Color(0xFFFFDAD6)
private val OnErrorContainerLight = Color(0xFF410002)

private val SurfaceLight = Color(0xFFF7FAFA)
private val OnSurfaceLight = Color(0xFF161D1E)
private val SurfaceVariantLight = Color(0xFFDCE4E5)
private val OnSurfaceVariantLight = Color(0xFF40484A)
private val SurfaceDimLight = Color(0xFFD8DCDC)
private val SurfaceBrightLight = Color(0xFFF7FAFA)
private val SurfaceContainerLowestLight = Color(0xFFFFFFFF)
private val SurfaceContainerLowLight = Color(0xFFF1F5F5)
private val SurfaceContainerLight = Color(0xFFEBF0F0)
private val SurfaceContainerHighLight = Color(0xFFE5EAEA)
private val SurfaceContainerHighestLight = Color(0xFFDFE4E4)

private val OutlineLight = Color(0xFF6E7779)
private val OutlineVariantLight = Color(0xFFC0C8CA)
private val InverseSurfaceLight = Color(0xFF2B3233)
private val InverseOnSurfaceLight = Color(0xFFEDF2F2)
private val InversePrimaryLight = Color(0xFF7CD4E0)

// Dark-Farbwerte
private val PetrolPrimaryDark = Color(0xFF7CD4E0)
private val PetrolOnPrimaryDark = Color(0xFF00363D)
private val PetrolPrimaryContainerDark = Color(0xFF004F58)
private val PetrolOnPrimaryContainerDark = Color(0xFFCBEBF0)

private val SlateSecondaryDark = Color(0xFFB1CBD0)
private val SlateOnSecondaryDark = Color(0xFF1B3438)
private val SlateSecondaryContainerDark = Color(0xFF324A4F)
private val SlateOnSecondaryContainerDark = Color(0xFFD3E6EA)

private val NightBlueTertiaryDark = Color(0xFFB4C5EE)
private val NightBlueOnTertiaryDark = Color(0xFF1A2B4C)
private val NightBlueTertiaryContainerDark = Color(0xFF324364)
private val NightBlueOnTertiaryContainerDark = Color(0xFFD9E2FF)

private val ErrorDark = Color(0xFFFFB4AB)
private val OnErrorDark = Color(0xFF690005)
private val ErrorContainerDark = Color(0xFF93000A)
private val OnErrorContainerDark = Color(0xFFFFDAD6)

private val SurfaceDark = Color(0xFF0F1415)
private val OnSurfaceDark = Color(0xFFDFE4E4)
private val SurfaceVariantDark = Color(0xFF40484A)
private val OnSurfaceVariantDark = Color(0xFFBFC8CA)
private val SurfaceDimDark = Color(0xFF0F1415)
private val SurfaceBrightDark = Color(0xFF353B3C)
private val SurfaceContainerLowestDark = Color(0xFF0A0F10)
private val SurfaceContainerLowDark = Color(0xFF171D1E)
private val SurfaceContainerDark = Color(0xFF1B2122)
private val SurfaceContainerHighDark = Color(0xFF252C2D)
private val SurfaceContainerHighestDark = Color(0xFF303738)

private val OutlineDark = Color(0xFF899294)
private val OutlineVariantDark = Color(0xFF41494B)
private val InverseSurfaceDark = Color(0xFFDFE4E4)
private val InverseOnSurfaceDark = Color(0xFF2B3233)
private val InversePrimaryDark = Color(0xFF0F5C66)

private val ScrimColor = Color(0xFF000000)

val AboKillerLightColorScheme = lightColorScheme(
    primary = PetrolPrimaryLight,
    onPrimary = PetrolOnPrimaryLight,
    primaryContainer = PetrolPrimaryContainerLight,
    onPrimaryContainer = PetrolOnPrimaryContainerLight,
    secondary = SlateSecondaryLight,
    onSecondary = SlateOnSecondaryLight,
    secondaryContainer = SlateSecondaryContainerLight,
    onSecondaryContainer = SlateOnSecondaryContainerLight,
    tertiary = NightBlueTertiaryLight,
    onTertiary = NightBlueOnTertiaryLight,
    tertiaryContainer = NightBlueTertiaryContainerLight,
    onTertiaryContainer = NightBlueOnTertiaryContainerLight,
    error = ErrorLight,
    onError = OnErrorLight,
    errorContainer = ErrorContainerLight,
    onErrorContainer = OnErrorContainerLight,
    background = SurfaceLight,
    onBackground = OnSurfaceLight,
    surface = SurfaceLight,
    onSurface = OnSurfaceLight,
    surfaceVariant = SurfaceVariantLight,
    onSurfaceVariant = OnSurfaceVariantLight,
    surfaceTint = PetrolPrimaryLight,
    inverseSurface = InverseSurfaceLight,
    inverseOnSurface = InverseOnSurfaceLight,
    inversePrimary = InversePrimaryLight,
    outline = OutlineLight,
    outlineVariant = OutlineVariantLight,
    scrim = ScrimColor,
    surfaceBright = SurfaceBrightLight,
    surfaceDim = SurfaceDimLight,
    surfaceContainerLowest = SurfaceContainerLowestLight,
    surfaceContainerLow = SurfaceContainerLowLight,
    surfaceContainer = SurfaceContainerLight,
    surfaceContainerHigh = SurfaceContainerHighLight,
    surfaceContainerHighest = SurfaceContainerHighestLight
)

val AboKillerDarkColorScheme = darkColorScheme(
    primary = PetrolPrimaryDark,
    onPrimary = PetrolOnPrimaryDark,
    primaryContainer = PetrolPrimaryContainerDark,
    onPrimaryContainer = PetrolOnPrimaryContainerDark,
    secondary = SlateSecondaryDark,
    onSecondary = SlateOnSecondaryDark,
    secondaryContainer = SlateSecondaryContainerDark,
    onSecondaryContainer = SlateOnSecondaryContainerDark,
    tertiary = NightBlueTertiaryDark,
    onTertiary = NightBlueOnTertiaryDark,
    tertiaryContainer = NightBlueTertiaryContainerDark,
    onTertiaryContainer = NightBlueOnTertiaryContainerDark,
    error = ErrorDark,
    onError = OnErrorDark,
    errorContainer = ErrorContainerDark,
    onErrorContainer = OnErrorContainerDark,
    background = SurfaceDark,
    onBackground = OnSurfaceDark,
    surface = SurfaceDark,
    onSurface = OnSurfaceDark,
    surfaceVariant = SurfaceVariantDark,
    onSurfaceVariant = OnSurfaceVariantDark,
    surfaceTint = PetrolPrimaryDark,
    inverseSurface = InverseSurfaceDark,
    inverseOnSurface = InverseOnSurfaceDark,
    inversePrimary = InversePrimaryDark,
    outline = OutlineDark,
    outlineVariant = OutlineVariantDark,
    scrim = ScrimColor,
    surfaceBright = SurfaceBrightDark,
    surfaceDim = SurfaceDimDark,
    surfaceContainerLowest = SurfaceContainerLowestDark,
    surfaceContainerLow = SurfaceContainerLowDark,
    surfaceContainer = SurfaceContainerDark,
    surfaceContainerHigh = SurfaceContainerHighDark,
    surfaceContainerHighest = SurfaceContainerHighestDark
)
