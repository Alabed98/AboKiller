package de.abokiller.security

import androidx.compose.runtime.staticCompositionLocalOf

/**
 * Erlaubt Screens (z. B. Einstellungen vor SAF-Pickern oder System-Einstellungen),
 * ein einzelnes automatisches Sperren bei der unmittelbaren Rückkehr aus dem Systemdialog
 * sauber zu unterdrücken.
 */
val LocalAppLockSuppressor = staticCompositionLocalOf<() -> Unit> { {} }
