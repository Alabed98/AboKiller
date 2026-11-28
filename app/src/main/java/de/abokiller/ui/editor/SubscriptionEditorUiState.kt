package de.abokiller.ui.editor

import de.abokiller.domain.model.BillingInterval
import de.abokiller.domain.model.Subscription
import de.abokiller.domain.model.SubscriptionCategory
import de.abokiller.domain.model.SubscriptionStatus
import java.math.BigDecimal
import java.time.LocalDate

enum class EditorNameError { BLANK, TOO_LONG, INVALID_CHARS }
enum class EditorPriceError { INVALID, NEGATIVE, TOO_HIGH }
enum class EditorTextError { TOO_LONG, INVALID_CHARS }
enum class EditorUrlError { INVALID, TOO_LONG }

enum class EditorDateField {
    CANCELLATION_DEADLINE,
    NEXT_PAYMENT_DATE,
    START_DATE,
    CONTRACT_END_DATE,
}

sealed interface SubscriptionEditorEvent {
    data class SavedAndExit(val subscriptionName: String) : SubscriptionEditorEvent
    data class SavedNeedsNotificationPermission(
        val subscriptionName: String,
        val deadline: LocalDate,
    ) : SubscriptionEditorEvent
}

data class SubscriptionEditorUiState(
    val subscriptionId: Long = 0L,
    val isEditMode: Boolean = false,
    val isLoading: Boolean = false,
    val isSaving: Boolean = false,
    val hasUnsavedChanges: Boolean = false,
    val optionalSectionExpanded: Boolean = false,
    val isTrial: Boolean = false,
    val isMonthlyCancellable: Boolean = false,
    val reminderDaysManuallyEdited: Boolean = false,
    val showTrialPresetAppliedHint: Boolean = false,
    val todayDate: LocalDate = LocalDate.now(),
    val name: String = "",
    val priceInput: String = "",
    val billingInterval: BillingInterval = BillingInterval.MONTHLY,
    val customIntervalLabel: String = "",
    val category: SubscriptionCategory = SubscriptionCategory.STREAMING,
    val cancellationDeadline: LocalDate? = null,
    val reminderDaysBefore: Set<Int> = Subscription.DEFAULT_REMINDER_DAYS.toSet(),
    val defaultReminderHour: Int = 9,
    val defaultReminderMinute: Int = 0,
    val status: SubscriptionStatus = SubscriptionStatus.ACTIVE,
    val provider: String = "",
    val customerNumber: String = "",
    val cancellationEmail: String = "",
    val nextPaymentDate: LocalDate? = null,
    val startDate: LocalDate? = null,
    val contractEndDate: LocalDate? = null,
    val noticePeriodText: String = "",
    val autoRenew: Boolean = true,
    val cancellationUrl: String = "",
    val notes: String = "",
    val previewMonthlyCents: Long? = null,
    val previewYearlyCents: Long? = null,
    val isPriceZero: Boolean = false,
    val isDeadlineInPast: Boolean = false,
    val nameError: EditorNameError? = null,
    val priceError: EditorPriceError? = null,
    val providerError: EditorTextError? = null,
    val customIntervalError: EditorTextError? = null,
    val noticePeriodError: EditorTextError? = null,
    val customerNumberError: EditorTextError? = null,
    val cancellationEmailError: Boolean = false,
    val cancellationUrlError: EditorUrlError? = null,
    val notesError: EditorTextError? = null,
    val deadlineDateOutOfRange: Boolean = false,
    val startDateOutOfRange: Boolean = false,
    val nextPaymentDateOutOfRange: Boolean = false,
    val contractEndDateOutOfRange: Boolean = false,
    val saveFailed: Boolean = false,
    val validationErrorTick: Int = 0,
)

/**
 * Reines JVM-Parsing und Formatieren von EUR-Beträgen (akzeptiert Komma und Punkt, max. 2 Nachkommastellen).
 */
object EuroPriceParser {

    private const val MAX_PRICE_CENTS: Long = 99_999_999L
    private val VALID_PATTERN = Regex("^\\d+([.,]\\d{1,2})?$")

    sealed interface Result {
        data class Valid(val cents: Long) : Result
        data object Negative : Result
        data object TooHigh : Result
        data object Invalid : Result
    }

    fun parse(raw: String): Result {
        val trimmed = raw.trim().replace("€", "").replace(" ", "")
        if (trimmed.isEmpty()) return Result.Invalid
        if (trimmed.startsWith('-')) return Result.Negative
        if (!VALID_PATTERN.matches(trimmed)) return Result.Invalid

        val normalized = trimmed.replace(',', '.')
        val decimal = try {
            BigDecimal(normalized)
        } catch (_: NumberFormatException) {
            return Result.Invalid
        }

        val centsDecimal = decimal.movePointRight(2)
        return try {
            val cents = centsDecimal.longValueExact()
            if (cents > MAX_PRICE_CENTS) Result.TooHigh else Result.Valid(cents)
        } catch (_: ArithmeticException) {
            Result.TooHigh
        }
    }

    fun formatForInput(priceCents: Long): String {
        val euros = priceCents / 100L
        val cents = priceCents % 100L
        return "$euros,${cents.toString().padStart(2, '0')}"
    }
}
