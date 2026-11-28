package de.abokiller.domain.model

/**
 * Ergebnis der fachlichen Eingabevalidierung eines Abonnements.
 */
data class ValidationResult(
    val errors: List<ValidationError> = emptyList(),
    val customerNumberError: ValidationError? = null,
    val cancellationEmailError: ValidationError? = null,
) {
    val isValid: Boolean
        get() = errors.isEmpty()
}

/**
 * Typsichere Validierungsfehler für gezielte Fehlermeldungen in der UI (via strings.xml).
 */
enum class ValidationError {
    NAME_BLANK,
    NAME_TOO_LONG,
    NAME_INVALID_CONTROL_CHARS,
    PROVIDER_TOO_LONG,
    PROVIDER_INVALID_CONTROL_CHARS,
    CUSTOM_INTERVAL_LABEL_TOO_LONG,
    CUSTOM_INTERVAL_LABEL_INVALID_CONTROL_CHARS,
    NOTICE_PERIOD_TEXT_TOO_LONG,
    NOTICE_PERIOD_TEXT_INVALID_CONTROL_CHARS,
    PRICE_OUT_OF_RANGE,
    NOTES_TOO_LONG,
    NOTES_INVALID_CONTROL_CHARS,
    CANCELLATION_URL_INVALID,
    CANCELLATION_URL_TOO_LONG,
    CUSTOMER_NUMBER_TOO_LONG,
    CUSTOMER_NUMBER_INVALID_CONTROL_CHARS,
    CANCELLATION_EMAIL_INVALID,
    START_DATE_OUT_OF_RANGE,
    NEXT_PAYMENT_DATE_OUT_OF_RANGE,
    CANCELLATION_DEADLINE_OUT_OF_RANGE,
    CONTRACT_END_DATE_OUT_OF_RANGE,
    REMINDER_DAYS_TOO_MANY,
    REMINDER_DAYS_OUT_OF_RANGE,
    REMINDER_TIME_INVALID,
}
