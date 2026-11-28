package de.abokiller.domain.usecase

import de.abokiller.domain.model.Subscription
import de.abokiller.domain.model.ValidationError
import de.abokiller.domain.model.ValidationResult
import java.net.URI
import java.net.URISyntaxException
import java.time.LocalDate
import javax.inject.Inject

/**
 * Validiert und bereinigt alle Nutzereingaben eines Abonnements rein auf JVM-Ebene.
 */
class ValidateSubscriptionUseCase @Inject constructor() {

    operator fun invoke(subscription: Subscription): ValidationResult {
        val errors = mutableListOf<ValidationError>()

        validateName(subscription.name, errors)
        validateOptionalSingleLineText(
            value = subscription.provider,
            maxLength = MAX_PROVIDER_LENGTH,
            tooLongError = ValidationError.PROVIDER_TOO_LONG,
            controlCharsError = ValidationError.PROVIDER_INVALID_CONTROL_CHARS,
            errors = errors,
        )
        validateOptionalSingleLineText(
            value = subscription.customIntervalLabel,
            maxLength = MAX_CUSTOM_INTERVAL_LABEL_LENGTH,
            tooLongError = ValidationError.CUSTOM_INTERVAL_LABEL_TOO_LONG,
            controlCharsError = ValidationError.CUSTOM_INTERVAL_LABEL_INVALID_CONTROL_CHARS,
            errors = errors,
        )
        validateOptionalSingleLineText(
            value = subscription.noticePeriodText,
            maxLength = MAX_NOTICE_PERIOD_TEXT_LENGTH,
            tooLongError = ValidationError.NOTICE_PERIOD_TEXT_TOO_LONG,
            controlCharsError = ValidationError.NOTICE_PERIOD_TEXT_INVALID_CONTROL_CHARS,
            errors = errors,
        )
        validatePrice(subscription.priceCents, errors)
        validateNotes(subscription.notes, errors)
        validateCancellationUrl(subscription.cancellationUrl, errors)
        validateCustomerNumber(subscription.customerNumber, errors)
        validateCancellationEmail(subscription.cancellationEmail, errors)
        validateDateRange(subscription.startDate, ValidationError.START_DATE_OUT_OF_RANGE, errors)
        validateDateRange(
            subscription.nextPaymentDate,
            ValidationError.NEXT_PAYMENT_DATE_OUT_OF_RANGE,
            errors,
        )
        validateDateRange(
            subscription.cancellationDeadline,
            ValidationError.CANCELLATION_DEADLINE_OUT_OF_RANGE,
            errors,
        )
        validateDateRange(
            subscription.contractEndDate,
            ValidationError.CONTRACT_END_DATE_OUT_OF_RANGE,
            errors,
        )
        validateReminderDays(subscription.reminderDaysBefore, errors)
        validateReminderTime(subscription.reminderHour, subscription.reminderMinute, errors)

        val distinctErrors = errors.distinct()
        val customerNumberError = when {
            ValidationError.CUSTOMER_NUMBER_INVALID_CONTROL_CHARS in distinctErrors ->
                ValidationError.CUSTOMER_NUMBER_INVALID_CONTROL_CHARS
            ValidationError.CUSTOMER_NUMBER_TOO_LONG in distinctErrors ->
                ValidationError.CUSTOMER_NUMBER_TOO_LONG
            else -> null
        }
        val cancellationEmailError = if (ValidationError.CANCELLATION_EMAIL_INVALID in distinctErrors) {
            ValidationError.CANCELLATION_EMAIL_INVALID
        } else {
            null
        }

        return ValidationResult(
            errors = distinctErrors,
            customerNumberError = customerNumberError,
            cancellationEmailError = cancellationEmailError,
        )
    }

    /**
     * Normalisiert getrimmte Texte, leere optionale Felder auf null sowie eindeutige Vorlauftage.
     */
    fun sanitize(subscription: Subscription): Subscription = subscription.copy(
        name = subscription.name.trim(),
        provider = subscription.provider?.trim()?.ifEmpty { null },
        customIntervalLabel = subscription.customIntervalLabel?.trim()?.ifEmpty { null },
        noticePeriodText = subscription.noticePeriodText?.trim()?.ifEmpty { null },
        cancellationUrl = subscription.cancellationUrl?.trim()?.ifEmpty { null },
        customerNumber = subscription.customerNumber?.trim()?.ifEmpty { null },
        cancellationEmail = subscription.cancellationEmail?.trim()?.ifEmpty { null },
        isMonthlyCancellable = if (subscription.isTrial) false else subscription.isMonthlyCancellable,
        notes = subscription.notes?.trim()?.ifEmpty { null },
        reminderDaysBefore = subscription.reminderDaysBefore.distinct().sortedDescending(),
    )

    private fun validateName(name: String, errors: MutableList<ValidationError>) {
        if (containsDisallowedControlChars(name, allowNewlines = false)) {
            errors.add(ValidationError.NAME_INVALID_CONTROL_CHARS)
        }
        val trimmed = name.trim()
        if (trimmed.isEmpty()) {
            errors.add(ValidationError.NAME_BLANK)
        } else if (trimmed.length > MAX_NAME_LENGTH) {
            errors.add(ValidationError.NAME_TOO_LONG)
        }
    }

    private fun validateOptionalSingleLineText(
        value: String?,
        maxLength: Int,
        tooLongError: ValidationError,
        controlCharsError: ValidationError,
        errors: MutableList<ValidationError>,
    ) {
        if (value == null) return
        if (containsDisallowedControlChars(value, allowNewlines = false)) {
            errors.add(controlCharsError)
        }
        if (value.trim().length > maxLength) {
            errors.add(tooLongError)
        }
    }

    private fun validateCustomerNumber(value: String?, errors: MutableList<ValidationError>) {
        if (value == null) return
        if (containsDisallowedControlChars(value, allowNewlines = false)) {
            errors.add(ValidationError.CUSTOMER_NUMBER_INVALID_CONTROL_CHARS)
        }
        if (value.trim().length > MAX_CUSTOMER_NUMBER_LENGTH) {
            errors.add(ValidationError.CUSTOMER_NUMBER_TOO_LONG)
        }
    }

    private fun validateCancellationEmail(value: String?, errors: MutableList<ValidationError>) {
        if (value == null) return
        if (containsDisallowedControlChars(value, allowNewlines = false)) {
            errors.add(ValidationError.CANCELLATION_EMAIL_INVALID)
            return
        }
        if (value.trim().isEmpty()) return
        if (!isValidCancellationEmail(value)) {
            errors.add(ValidationError.CANCELLATION_EMAIL_INVALID)
        }
    }

    private fun validatePrice(priceCents: Long, errors: MutableList<ValidationError>) {
        if (priceCents !in MIN_PRICE_CENTS..MAX_PRICE_CENTS) {
            errors.add(ValidationError.PRICE_OUT_OF_RANGE)
        }
    }

    private fun validateNotes(notes: String?, errors: MutableList<ValidationError>) {
        if (notes == null) return
        if (containsDisallowedControlChars(notes, allowNewlines = true)) {
            errors.add(ValidationError.NOTES_INVALID_CONTROL_CHARS)
        }
        if (notes.trim().length > MAX_NOTES_LENGTH) {
            errors.add(ValidationError.NOTES_TOO_LONG)
        }
    }

    private fun validateCancellationUrl(url: String?, errors: MutableList<ValidationError>) {
        if (url.isNullOrBlank()) return
        val trimmed = url.trim()
        if (trimmed.length > MAX_URL_LENGTH) {
            errors.add(ValidationError.CANCELLATION_URL_TOO_LONG)
            return
        }
        if (containsDisallowedControlChars(trimmed, allowNewlines = false) || trimmed.any { it.isWhitespace() }) {
            errors.add(ValidationError.CANCELLATION_URL_INVALID)
            return
        }

        val uri = try {
            URI(trimmed)
        } catch (_: URISyntaxException) {
            errors.add(ValidationError.CANCELLATION_URL_INVALID)
            return
        }

        val scheme = uri.scheme
        val host = uri.host
        val rawAuthority = uri.rawAuthority

        val hasValidScheme = scheme != null && scheme.equals("https", ignoreCase = true)
        val hasNoUserInfo = uri.userInfo == null &&
            uri.rawUserInfo == null &&
            (rawAuthority == null || !rawAuthority.contains('@'))
        val hasValidHost = isValidHttpsHost(host)

        if (!hasValidScheme || !hasNoUserInfo || !hasValidHost) {
            errors.add(ValidationError.CANCELLATION_URL_INVALID)
        }
    }

    private fun validateDateRange(
        date: LocalDate?,
        error: ValidationError,
        errors: MutableList<ValidationError>,
    ) {
        if (date == null) return
        if (date.isBefore(MIN_DATE) || date.isAfter(MAX_DATE)) {
            errors.add(error)
        }
    }

    private fun validateReminderDays(days: List<Int>, errors: MutableList<ValidationError>) {
        if (days.distinct().size > MAX_REMINDER_STAGES) {
            errors.add(ValidationError.REMINDER_DAYS_TOO_MANY)
        }
        if (days.any { it !in MIN_REMINDER_DAYS..MAX_REMINDER_DAYS }) {
            errors.add(ValidationError.REMINDER_DAYS_OUT_OF_RANGE)
        }
    }

    private fun validateReminderTime(
        hour: Int?,
        minute: Int?,
        errors: MutableList<ValidationError>,
    ) {
        if (hour == null && minute == null) return
        if (hour == null || minute == null || hour !in 0..23 || minute !in 0..59) {
            errors.add(ValidationError.REMINDER_TIME_INVALID)
        }
    }

    private fun containsDisallowedControlChars(text: String, allowNewlines: Boolean): Boolean =
        text.any { ch ->
            if (allowNewlines && (ch == '\n' || ch == '\r' || ch == '\t')) {
                false
            } else {
                Character.isISOControl(ch)
            }
        }

    companion object {
        const val MAX_NAME_LENGTH: Int = 100
        const val MAX_PROVIDER_LENGTH: Int = 100
        const val MAX_CUSTOM_INTERVAL_LABEL_LENGTH: Int = 100
        const val MAX_NOTICE_PERIOD_TEXT_LENGTH: Int = 200
        const val MAX_CUSTOMER_NUMBER_LENGTH: Int = 64
        const val MAX_EMAIL_LENGTH: Int = 254
        const val MAX_EMAIL_LOCAL_PART_LENGTH: Int = 64
        const val MAX_NOTES_LENGTH: Int = 2000
        const val MAX_URL_LENGTH: Int = 500
        const val MIN_PRICE_CENTS: Long = 0L
        const val MAX_PRICE_CENTS: Long = 99_999_999L
        const val MIN_REMINDER_DAYS: Int = 0
        const val MAX_REMINDER_DAYS: Int = 365
        const val MAX_REMINDER_STAGES: Int = 5
        val MIN_DATE: LocalDate = LocalDate.of(1970, 1, 1)
        val MAX_DATE: LocalDate = LocalDate.of(2100, 12, 31)

        /**
         * Prüft eine E-Mail-Adresse streng in O(n) ohne Backtracking-Regex (ReDoS-frei)
         * und wehrt CRLF-Header-Injection sowie Multi-Recipient-Trennzeichen ab.
         */
        fun isValidCancellationEmail(raw: String): Boolean {
            if (raw.any { Character.isISOControl(it) }) return false
            val trimmed = raw.trim()
            if (trimmed.isEmpty() || trimmed.length > MAX_EMAIL_LENGTH) return false

            for (ch in trimmed) {
                if (ch.isWhitespace() || ch in FORBIDDEN_EMAIL_CHARS) return false
            }

            val atIndex = trimmed.indexOf('@')
            if (atIndex <= 0 || atIndex != trimmed.lastIndexOf('@')) return false

            val localPart = trimmed.substring(0, atIndex)
            val domainPart = trimmed.substring(atIndex + 1)

            if (localPart.length !in 1..MAX_EMAIL_LOCAL_PART_LENGTH) return false
            if (localPart.startsWith('.') || localPart.endsWith('.') || localPart.contains("..")) {
                return false
            }
            for (ch in localPart) {
                if (!isAllowedEmailLocalChar(ch)) return false
            }

            return isValidHttpsHost(domainPart)
        }

        fun isValidHttpsHost(host: String?): Boolean {
            if (host.isNullOrBlank()) return false
            if (host.startsWith('.') || host.endsWith('.') || host.contains("..")) return false
            val labels = host.split('.')
            if (labels.size < 2) return false
            return labels.all { label ->
                label.isNotEmpty() &&
                    label.length <= 63 &&
                    !label.startsWith('-') &&
                    !label.endsWith('-') &&
                    label.all { ch -> ch in 'a'..'z' || ch in 'A'..'Z' || ch in '0'..'9' || ch == '-' }
            }
        }

        private val FORBIDDEN_EMAIL_CHARS: Set<Char> = setOf(',', ';', '<', '>', '"', '\\')

        private fun isAllowedEmailLocalChar(ch: Char): Boolean =
            ch in 'a'..'z' ||
                ch in 'A'..'Z' ||
                ch in '0'..'9' ||
                ch == '.' ||
                ch == '_' ||
                ch == '%' ||
                ch == '+' ||
                ch == '-'
    }
}
