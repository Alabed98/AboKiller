package de.abokiller.ui.navigation

import android.Manifest
import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ClipDescription
import android.content.ClipboardManager
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.PersistableBundle
import android.provider.Settings
import androidx.core.app.ActivityCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import de.abokiller.domain.usecase.ValidateSubscriptionUseCase
import de.abokiller.security.BiometricAuthManager
import java.net.URI
import java.net.URISyntaxException

/**
 * Hilfsfunktionen für Android-Systemeinstellungen, Berechtigungsstatus,
 * sichere externe Links, E-Mail-Entwürfe und sensible Zwischenablage-Einträge.
 */
object SystemIntents {

    private const val MAX_URL_LENGTH: Int = 500
    private const val EXTRA_IS_SENSITIVE_COMPAT: String = "android.content.extra.IS_SENSITIVE"

    fun isNotificationPermissionGranted(context: Context): Boolean {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS,
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) return false
        }
        return NotificationManagerCompat.from(context).areNotificationsEnabled()
    }

    /**
     * Bestimmt, ob auf Android 13+ noch der System-Berechtigungsdialog angezeigt werden kann
     * oder ob der Nutzer direkt in die Android-Benachrichtigungseinstellungen geleitet werden muss.
     */
    fun canRequestRuntimeNotificationPermission(
        context: Context,
        wasRequestedBefore: Boolean,
    ): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return false
        val activity = context.findActivity() ?: return false
        val showRationale = ActivityCompat.shouldShowRequestPermissionRationale(
            activity,
            Manifest.permission.POST_NOTIFICATIONS,
        )
        return !wasRequestedBefore || showRationale
    }

    fun Context.findActivity(): Activity? {
        var current: Context? = this
        while (current is ContextWrapper) {
            if (current is Activity) return current
            current = current.baseContext
        }
        return null
    }

    fun openNotificationSettings(context: Context) {
        val intent = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
            putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        try {
            context.startActivity(intent)
        } catch (_: ActivityNotFoundException) {
            openAppDetailsSettings(context)
        }
    }

    fun openAppDetailsSettings(context: Context) {
        val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
            data = Uri.fromParts("package", context.packageName, null)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        try {
            context.startActivity(intent)
        } catch (_: ActivityNotFoundException) {
            // Kein Einstellungs-Handler auf dem Gerät verfügbar
        }
    }

    /**
     * Öffnet ab Android 11 den Systemdialog zum Einrichten einer Biometrie-/Displaysperre
     * und fällt ansonsten (oder bei fehlendem Handler) sicher auf die allgemeinen
     * Android-Sicherheitseinstellungen zurück.
     */
    fun openSecuritySettings(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val enrollIntent = Intent(Settings.ACTION_BIOMETRIC_ENROLL).apply {
                putExtra(
                    Settings.EXTRA_BIOMETRIC_AUTHENTICATORS_ALLOWED,
                    BiometricAuthManager.ALLOWED_AUTHENTICATORS,
                )
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            try {
                context.startActivity(enrollIntent)
                return
            } catch (_: ActivityNotFoundException) {
                // Fallback auf allgemeine Sicherheitseinstellungen unten
            }
        }

        val fallbackIntent = Intent(Settings.ACTION_SECURITY_SETTINGS).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        try {
            context.startActivity(fallbackIntent)
        } catch (_: ActivityNotFoundException) {
            // Kein Sicherheits-Einstellungs-Handler auf dem Gerät verfügbar
        }
    }

    /**
     * Prüft eine Kündigungs-URL strikt nach denselben Regeln wie [ValidateSubscriptionUseCase]
     * (Länge <= 500, keine ISO-Control-Chars/Whitespace, `https://`, `userInfo == null`,
     * gültige RFC-Host-Labels) und liefert den Hostnamen für den Bestätigungsdialog zurück.
     */
    fun extractSafeHttpsHost(rawUrl: String?): String? =
        parseStrictHttpsUri(rawUrl)?.host

    /**
     * Öffnet eine zuvor strikt geprüfte `https://`-URL sicher im externen Standardbrowser
     * (ohne WebView). Gegenprüfung des geparsten Android-URI-Schemas als Defense-in-Depth.
     */
    fun openExternalHttpsUrl(context: Context, rawUrl: String): Boolean {
        val validatedUri = parseStrictHttpsUri(rawUrl) ?: return false
        val androidUri = Uri.parse(validatedUri.toASCIIString())
        if (!androidUri.scheme.equals("https", ignoreCase = true)) return false

        val intent = Intent(Intent.ACTION_VIEW, androidUri).apply {
            addCategory(Intent.CATEGORY_BROWSABLE)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return try {
            context.startActivity(intent)
            true
        } catch (_: ActivityNotFoundException) {
            false
        }
    }

    /**
     * Öffnet einen vorausgefüllten E-Mail-Entwurf ausschließlich über `ACTION_SENDTO` mit
     * statischer `mailto:`-URI und separaten Extras (niemals String-Konkatenation in `mailto:`).
     */
    fun openCancellationEmailDraft(
        context: Context,
        recipientEmail: String?,
        subject: String,
        body: String,
    ): Boolean {
        val validRecipient = recipientEmail
            ?.trim()
            ?.takeIf { it.isNotEmpty() }
            ?.also { candidate ->
                if (!ValidateSubscriptionUseCase.isValidCancellationEmail(candidate)) {
                    return false
                }
            }

        val sanitizedSubject = subject
            .replace('\r', ' ')
            .replace('\n', ' ')
            .trim()

        val intent = Intent(Intent.ACTION_SENDTO).apply {
            data = Uri.parse("mailto:")
            if (validRecipient != null) {
                putExtra(Intent.EXTRA_EMAIL, arrayOf(validRecipient))
            }
            putExtra(Intent.EXTRA_SUBJECT, sanitizedSubject)
            putExtra(Intent.EXTRA_TEXT, body)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }

        return try {
            context.startActivity(intent)
            true
        } catch (_: ActivityNotFoundException) {
            false
        }
    }

    /**
     * Kopiert sensible Texte (z. B. Kündigungsvorlage mit Kundennummer) mit Android-Sensitivitäts-Flag
     * in die lokale Zwischenablage, damit das System Vorschauen auf dem Sperrbildschirm ausblendet.
     */
    fun copySensitiveTextToClipboard(
        context: Context,
        label: String,
        text: String,
    ): Boolean {
        val clipboard = context.getSystemService(ClipboardManager::class.java) ?: return false
        val clip = ClipData.newPlainText(label, text).apply {
            description.extras = PersistableBundle().apply {
                val sensitiveKey = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    ClipDescription.EXTRA_IS_SENSITIVE
                } else {
                    EXTRA_IS_SENSITIVE_COMPAT
                }
                putBoolean(sensitiveKey, true)
            }
        }
        clipboard.setPrimaryClip(clip)
        return true
    }

    internal fun parseStrictHttpsUri(rawUrl: String?): URI? {
        val trimmed = rawUrl?.trim().orEmpty()
        if (trimmed.isEmpty() || trimmed.length > MAX_URL_LENGTH) return null
        if (trimmed.any { Character.isISOControl(it) || it.isWhitespace() }) return null

        val uri = try {
            URI(trimmed)
        } catch (_: URISyntaxException) {
            return null
        }

        val schemeValid = uri.scheme?.equals("https", ignoreCase = true) == true
        val noUserInfo = uri.userInfo == null &&
            uri.rawUserInfo == null &&
            (uri.rawAuthority == null || !uri.rawAuthority.contains('@'))
        val host = uri.host

        return if (schemeValid && noUserInfo && ValidateSubscriptionUseCase.isValidHttpsHost(host)) {
            uri
        } else {
            null
        }
    }
}
