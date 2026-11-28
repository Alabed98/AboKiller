package de.abokiller.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

/**
 * Farbrolle für einen semantischen Kündigungsfrist-Status.
 * Alle Kombinationen erfüllen WCAG 2.2 AA (>= 4,5:1 für Text, >= 3,0:1 für UI-Rahmen).
 */
@Immutable
data class StatusColorRole(
    val accent: Color,
    val container: Color,
    val onContainer: Color,
    val border: Color
)

/**
 * Semantische Statusfarben für Kündigungsfristen.
 * Bleiben auch bei aktivem Dynamic Color (Material You) stabil, damit gelernte Signale zuverlässig wirken.
 */
@Immutable
data class DeadlineStatusColors(
    val overdue: StatusColorRole,
    val urgent: StatusColorRole,
    val soon: StatusColorRole,
    val ok: StatusColorRole,
    val missing: StatusColorRole
)

val LightDeadlineStatusColors = DeadlineStatusColors(
    overdue = StatusColorRole(
        accent = Color(0xFFB3261E),
        container = Color(0xFFFFDAD6),
        onContainer = Color(0xFF690005),
        border = Color(0xFFD9382E)
    ),
    urgent = StatusColorRole(
        accent = Color(0xFFB54708),
        container = Color(0xFFFFE0C2),
        onContainer = Color(0xFF5C2100),
        border = Color(0xFFD4580A)
    ),
    soon = StatusColorRole(
        accent = Color(0xFF8A5A00),
        container = Color(0xFFFCE7B2),
        onContainer = Color(0xFF452B00),
        border = Color(0xFFA67100)
    ),
    ok = StatusColorRole(
        accent = Color(0xFF146C43),
        container = Color(0xFFD1F2DF),
        onContainer = Color(0xFF073822),
        border = Color(0xFF1E8454)
    ),
    missing = StatusColorRole(
        accent = Color(0xFF4D585B),
        container = Color(0xFFE3E9EA),
        onContainer = Color(0xFF2B3538),
        border = Color(0xFF6E7779)
    )
)

val DarkDeadlineStatusColors = DeadlineStatusColors(
    overdue = StatusColorRole(
        accent = Color(0xFFFFB4AB),
        container = Color(0xFF6E1412),
        onContainer = Color(0xFFFFDAD6),
        border = Color(0xFFF28B82)
    ),
    urgent = StatusColorRole(
        accent = Color(0xFFFFB77C),
        container = Color(0xFF662C00),
        onContainer = Color(0xFFFFE0C2),
        border = Color(0xFFF49D52)
    ),
    soon = StatusColorRole(
        accent = Color(0xFFF5C96B),
        container = Color(0xFF573B00),
        onContainer = Color(0xFFFCE7B2),
        border = Color(0xFFDFB24D)
    ),
    ok = StatusColorRole(
        accent = Color(0xFF7ADAA5),
        container = Color(0xFF0F4D2F),
        onContainer = Color(0xFFD1F2DF),
        border = Color(0xFF57C087)
    ),
    missing = StatusColorRole(
        accent = Color(0xFFBFC8CA),
        container = Color(0xFF2B3436),
        onContainer = Color(0xFFDFE4E4),
        border = Color(0xFF899294)
    )
)

val LocalAboKillerColors = staticCompositionLocalOf { LightDeadlineStatusColors }
