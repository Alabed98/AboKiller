package de.abokiller.ui.editor

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import de.abokiller.domain.model.BillingInterval
import de.abokiller.domain.model.Subscription
import de.abokiller.domain.model.SubscriptionCategory
import de.abokiller.domain.model.SubscriptionStatus
import de.abokiller.domain.model.ValidationError
import de.abokiller.domain.repository.SubscriptionRepository
import de.abokiller.domain.repository.UserPreferencesRepository
import de.abokiller.domain.usecase.CalculateCostsUseCase
import de.abokiller.domain.usecase.SaveSubscriptionResult
import de.abokiller.domain.usecase.SaveSubscriptionUseCase
import de.abokiller.domain.usecase.ValidateSubscriptionUseCase
import de.abokiller.ui.navigation.AboKillerRoutes
import java.time.Clock
import java.time.LocalDate
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * ViewModel für das Anlegen (< 30 Sekunden) und Bearbeiten von regulären Abos und Probeabos.
 */
@HiltViewModel
class SubscriptionEditorViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val subscriptionRepository: SubscriptionRepository,
    private val userPreferencesRepository: UserPreferencesRepository,
    private val saveSubscriptionUseCase: SaveSubscriptionUseCase,
    private val calculateCostsUseCase: CalculateCostsUseCase,
    private val clock: Clock,
) : ViewModel() {

    private val editSubscriptionId: Long = savedStateHandle
        .get<Long>(AboKillerRoutes.ARG_SUBSCRIPTION_ID)
        ?.takeIf { it > 0L }
        ?: 0L

    private var existingSubscription: Subscription? = null
    private var initialSnapshot: FormSnapshot? = null
    private var permissionPromptAlreadyShown: Boolean = false
    private var defaultRegularReminderDays: List<Int> = Subscription.DEFAULT_REMINDER_DAYS

    private val _uiState = MutableStateFlow(
        SubscriptionEditorUiState(
            subscriptionId = editSubscriptionId,
            isEditMode = editSubscriptionId > 0L,
            isLoading = true,
            todayDate = LocalDate.now(clock),
        ),
    )
    val uiState: StateFlow<SubscriptionEditorUiState> = _uiState.asStateFlow()

    private val _events = MutableSharedFlow<SubscriptionEditorEvent>(extraBufferCapacity = 1)
    val events: SharedFlow<SubscriptionEditorEvent> = _events.asSharedFlow()

    init {
        loadInitialData()
    }

    private fun loadInitialData() {
        viewModelScope.launch {
            val prefs = userPreferencesRepository.getPreferences()
            val today = LocalDate.now(clock)
            permissionPromptAlreadyShown = prefs.notificationPermissionPromptShown
            defaultRegularReminderDays = prefs.defaultReminderDays

            if (editSubscriptionId > 0L) {
                val loaded = subscriptionRepository.getById(editSubscriptionId)
                existingSubscription = loaded
                if (loaded != null) {
                    val hasOptionalContent = loaded.status != SubscriptionStatus.ACTIVE ||
                        !loaded.provider.isNullOrBlank() ||
                        !loaded.customerNumber.isNullOrBlank() ||
                        !loaded.cancellationEmail.isNullOrBlank() ||
                        loaded.nextPaymentDate != null ||
                        loaded.startDate != null ||
                        loaded.contractEndDate != null ||
                        !loaded.noticePeriodText.isNullOrBlank() ||
                        !loaded.autoRenew ||
                        !loaded.cancellationUrl.isNullOrBlank() ||
                        !loaded.notes.isNullOrBlank()

                    val loadedState = _uiState.value.copy(
                        isLoading = false,
                        optionalSectionExpanded = hasOptionalContent,
                        isTrial = loaded.isTrial,
                        isMonthlyCancellable = loaded.isMonthlyCancellable && !loaded.isTrial,
                        reminderDaysManuallyEdited = true,
                        showTrialPresetAppliedHint = false,
                        todayDate = today,
                        name = loaded.name,
                        priceInput = EuroPriceParser.formatForInput(loaded.priceCents),
                        billingInterval = loaded.billingInterval,
                        customIntervalLabel = loaded.customIntervalLabel.orEmpty(),
                        category = loaded.category,
                        cancellationDeadline = loaded.cancellationDeadline,
                        reminderDaysBefore = loaded.reminderDaysBefore.toSet(),
                        defaultReminderHour = loaded.reminderHour ?: prefs.defaultReminderHour,
                        defaultReminderMinute = loaded.reminderMinute ?: prefs.defaultReminderMinute,
                        status = loaded.status,
                        provider = loaded.provider.orEmpty(),
                        customerNumber = loaded.customerNumber.orEmpty(),
                        cancellationEmail = loaded.cancellationEmail.orEmpty(),
                        nextPaymentDate = loaded.nextPaymentDate,
                        startDate = loaded.startDate,
                        contractEndDate = loaded.contractEndDate,
                        noticePeriodText = loaded.noticePeriodText.orEmpty(),
                        autoRenew = loaded.autoRenew,
                        cancellationUrl = loaded.cancellationUrl.orEmpty(),
                        notes = loaded.notes.orEmpty(),
                    ).recomputeDerived(today = today)

                    initialSnapshot = loadedState.toSnapshot()
                    _uiState.value = loadedState.copy(hasUnsavedChanges = false)
                    return@launch
                }
            }

            val freshState = _uiState.value.copy(
                isLoading = false,
                isEditMode = false,
                subscriptionId = 0L,
                isTrial = false,
                reminderDaysManuallyEdited = false,
                showTrialPresetAppliedHint = false,
                todayDate = today,
                reminderDaysBefore = prefs.defaultReminderDays.toSet(),
                defaultReminderHour = prefs.defaultReminderHour,
                defaultReminderMinute = prefs.defaultReminderMinute,
            ).recomputeDerived(today = today)

            initialSnapshot = freshState.toSnapshot()
            _uiState.value = freshState.copy(hasUnsavedChanges = false)
        }
    }

    fun onTrialModeChanged(isTrial: Boolean) = updateForm { state ->
        if (state.isTrial == isTrial) return@updateForm state

        val updatedMonthlyCancellable = if (isTrial) false else state.isMonthlyCancellable
        if (!state.reminderDaysManuallyEdited) {
            val presetDays = if (isTrial) {
                Subscription.DEFAULT_TRIAL_REMINDER_DAYS.toSet()
            } else {
                defaultRegularReminderDays.toSet()
            }
            state.copy(
                isTrial = isTrial,
                isMonthlyCancellable = updatedMonthlyCancellable,
                reminderDaysBefore = presetDays,
                showTrialPresetAppliedHint = isTrial,
                saveFailed = false,
            )
        } else {
            state.copy(
                isTrial = isTrial,
                isMonthlyCancellable = updatedMonthlyCancellable,
                showTrialPresetAppliedHint = false,
                saveFailed = false,
            )
        }
    }

    fun onMonthlyCancellableChanged(enabled: Boolean) = updateForm { state ->
        state.copy(
            isMonthlyCancellable = if (state.isTrial) false else enabled,
            saveFailed = false,
        )
    }

    fun onSelectTrialQuickDays(daysFromToday: Int) = updateForm { state ->
        val targetDate = LocalDate.now(clock).plusDays(daysFromToday.toLong())
        state.copy(
            cancellationDeadline = targetDate,
            deadlineDateOutOfRange = false,
            saveFailed = false,
        )
    }

    fun onNameChanged(value: String) = updateForm {
        it.copy(name = value, nameError = null, saveFailed = false)
    }

    fun onPriceChanged(value: String) = updateForm {
        it.copy(priceInput = value, priceError = null, saveFailed = false)
    }

    fun onBillingIntervalChanged(interval: BillingInterval) = updateForm {
        it.copy(billingInterval = interval, saveFailed = false)
    }

    fun onCustomIntervalLabelChanged(value: String) = updateForm {
        it.copy(customIntervalLabel = value, customIntervalError = null, saveFailed = false)
    }

    fun onCategoryChanged(category: SubscriptionCategory) = updateForm {
        it.copy(category = category, saveFailed = false)
    }

    fun onDateSelected(field: EditorDateField, date: LocalDate?) = updateForm { state ->
        when (field) {
            EditorDateField.CANCELLATION_DEADLINE -> state.copy(
                cancellationDeadline = date,
                deadlineDateOutOfRange = false,
                saveFailed = false,
            )

            EditorDateField.NEXT_PAYMENT_DATE -> state.copy(
                nextPaymentDate = date,
                nextPaymentDateOutOfRange = false,
                saveFailed = false,
            )

            EditorDateField.START_DATE -> state.copy(
                startDate = date,
                startDateOutOfRange = false,
                saveFailed = false,
            )

            EditorDateField.CONTRACT_END_DATE -> state.copy(
                contractEndDate = date,
                contractEndDateOutOfRange = false,
                saveFailed = false,
            )
        }
    }

    fun onToggleReminderDay(day: Int) = updateForm { state ->
        val updated = state.reminderDaysBefore.toMutableSet()
        if (day in updated) {
            updated.remove(day)
        } else if (updated.size < ValidateSubscriptionUseCase.MAX_REMINDER_STAGES) {
            updated.add(day)
        }
        state.copy(
            reminderDaysBefore = updated,
            reminderDaysManuallyEdited = true,
            showTrialPresetAppliedHint = false,
            saveFailed = false,
        )
    }

    fun onToggleOptionalSection() {
        _uiState.update { it.copy(optionalSectionExpanded = !it.optionalSectionExpanded) }
    }

    fun onStatusChanged(status: SubscriptionStatus) = updateForm {
        it.copy(status = status, saveFailed = false)
    }

    fun onProviderChanged(value: String) = updateForm {
        it.copy(provider = value, providerError = null, saveFailed = false)
    }

    fun onCustomerNumberChanged(value: String) = updateForm {
        it.copy(customerNumber = value, customerNumberError = null, saveFailed = false)
    }

    fun onCancellationEmailChanged(value: String) = updateForm {
        it.copy(cancellationEmail = value, cancellationEmailError = false, saveFailed = false)
    }

    fun onNoticePeriodChanged(value: String) = updateForm {
        it.copy(noticePeriodText = value, noticePeriodError = null, saveFailed = false)
    }

    fun onAutoRenewChanged(enabled: Boolean) = updateForm {
        it.copy(autoRenew = enabled, saveFailed = false)
    }

    fun onCancellationUrlChanged(value: String) = updateForm {
        it.copy(cancellationUrl = value, cancellationUrlError = null, saveFailed = false)
    }

    fun onNotesChanged(value: String) = updateForm {
        it.copy(notes = value, notesError = null, saveFailed = false)
    }

    fun markNotificationPermissionPromptShown() {
        permissionPromptAlreadyShown = true
        viewModelScope.launch {
            userPreferencesRepository.setNotificationPermissionPromptShown(true)
        }
    }

    fun save(
        notificationsCurrentlyGranted: Boolean,
        requiresRuntimePermission: Boolean,
    ) {
        val current = _uiState.value
        if (current.isSaving) return

        val parsedPrice = EuroPriceParser.parse(current.priceInput)
        val priceError = when (parsedPrice) {
            is EuroPriceParser.Result.Valid -> null
            EuroPriceParser.Result.Negative -> EditorPriceError.NEGATIVE
            EuroPriceParser.Result.TooHigh -> EditorPriceError.TOO_HIGH
            EuroPriceParser.Result.Invalid -> EditorPriceError.INVALID
        }

        if (priceError != null) {
            val nameError = if (current.name.trim().isEmpty()) EditorNameError.BLANK else null
            _uiState.update {
                it.copy(
                    priceError = priceError,
                    nameError = nameError ?: it.nameError,
                    validationErrorTick = it.validationErrorTick + 1,
                )
            }
            return
        }

        val validCents = (parsedPrice as EuroPriceParser.Result.Valid).cents
        val base = existingSubscription

        val candidate = Subscription(
            id = current.subscriptionId,
            uuid = base?.uuid.orEmpty(),
            name = current.name,
            provider = current.provider.ifBlank { null },
            category = current.category,
            priceCents = validCents,
            currencyCode = base?.currencyCode ?: Subscription.DEFAULT_CURRENCY_CODE,
            billingInterval = current.billingInterval,
            customIntervalLabel = if (current.billingInterval == BillingInterval.CUSTOM) {
                current.customIntervalLabel.ifBlank { null }
            } else {
                null
            },
            status = current.status,
            startDate = current.startDate,
            nextPaymentDate = current.nextPaymentDate,
            cancellationDeadline = current.cancellationDeadline,
            contractEndDate = current.contractEndDate,
            noticePeriodText = current.noticePeriodText.ifBlank { null },
            autoRenew = current.autoRenew,
            reminderDaysBefore = current.reminderDaysBefore.sortedDescending(),
            reminderHour = base?.reminderHour,
            reminderMinute = base?.reminderMinute,
            cancellationUrl = current.cancellationUrl.ifBlank { null },
            notes = current.notes.ifBlank { null },
            createdAt = base?.createdAt ?: clock.instant(),
            updatedAt = clock.instant(),
            statusChangedAt = base?.statusChangedAt,
            isTrial = current.isTrial,
            customerNumber = current.customerNumber.ifBlank { null },
            cancellationEmail = current.cancellationEmail.ifBlank { null },
            isMonthlyCancellable = if (current.isTrial) false else current.isMonthlyCancellable,
        )

        viewModelScope.launch {
            _uiState.update { it.copy(isSaving = true, saveFailed = false) }
            try {
                when (val result = saveSubscriptionUseCase(candidate)) {
                    is SaveSubscriptionResult.ValidationFailed -> {
                        applyValidationErrors(result.errors)
                    }

                    is SaveSubscriptionResult.Success -> {
                        val saved = result.subscription
                        _uiState.update { it.copy(isSaving = false, hasUnsavedChanges = false) }

                        val deadline = saved.cancellationDeadline
                        if (
                            deadline != null &&
                            requiresRuntimePermission &&
                            !notificationsCurrentlyGranted &&
                            !permissionPromptAlreadyShown &&
                            saved.status.isActiveForCostsAndReminders &&
                            saved.reminderDaysBefore.isNotEmpty()
                        ) {
                            _events.emit(
                                SubscriptionEditorEvent.SavedNeedsNotificationPermission(
                                    subscriptionName = saved.name,
                                    deadline = deadline,
                                ),
                            )
                        } else {
                            _events.emit(
                                SubscriptionEditorEvent.SavedAndExit(subscriptionName = saved.name),
                            )
                        }
                    }
                }
            } catch (_: Exception) {
                _uiState.update { it.copy(isSaving = false, saveFailed = true) }
            }
        }
    }

    private fun applyValidationErrors(errors: List<ValidationError>) {
        val expandOptional = errors.any {
            it == ValidationError.PROVIDER_TOO_LONG ||
                it == ValidationError.PROVIDER_INVALID_CONTROL_CHARS ||
                it == ValidationError.CUSTOMER_NUMBER_TOO_LONG ||
                it == ValidationError.CUSTOMER_NUMBER_INVALID_CONTROL_CHARS ||
                it == ValidationError.CANCELLATION_EMAIL_INVALID ||
                it == ValidationError.NOTES_TOO_LONG ||
                it == ValidationError.NOTES_INVALID_CONTROL_CHARS ||
                it == ValidationError.CANCELLATION_URL_INVALID ||
                it == ValidationError.CANCELLATION_URL_TOO_LONG ||
                it == ValidationError.NOTICE_PERIOD_TEXT_TOO_LONG ||
                it == ValidationError.NOTICE_PERIOD_TEXT_INVALID_CONTROL_CHARS ||
                it == ValidationError.START_DATE_OUT_OF_RANGE ||
                it == ValidationError.NEXT_PAYMENT_DATE_OUT_OF_RANGE ||
                it == ValidationError.CONTRACT_END_DATE_OUT_OF_RANGE
        }

        _uiState.update { state ->
            state.copy(
                isSaving = false,
                optionalSectionExpanded = state.optionalSectionExpanded || expandOptional,
                nameError = when {
                    ValidationError.NAME_BLANK in errors -> EditorNameError.BLANK
                    ValidationError.NAME_TOO_LONG in errors -> EditorNameError.TOO_LONG
                    ValidationError.NAME_INVALID_CONTROL_CHARS in errors -> EditorNameError.INVALID_CHARS
                    else -> null
                },
                priceError = if (ValidationError.PRICE_OUT_OF_RANGE in errors) {
                    EditorPriceError.TOO_HIGH
                } else {
                    null
                },
                providerError = when {
                    ValidationError.PROVIDER_TOO_LONG in errors -> EditorTextError.TOO_LONG
                    ValidationError.PROVIDER_INVALID_CONTROL_CHARS in errors -> EditorTextError.INVALID_CHARS
                    else -> null
                },
                customerNumberError = when {
                    ValidationError.CUSTOMER_NUMBER_INVALID_CONTROL_CHARS in errors ->
                        EditorTextError.INVALID_CHARS
                    ValidationError.CUSTOMER_NUMBER_TOO_LONG in errors ->
                        EditorTextError.TOO_LONG
                    else -> null
                },
                cancellationEmailError = ValidationError.CANCELLATION_EMAIL_INVALID in errors,
                customIntervalError = when {
                    ValidationError.CUSTOM_INTERVAL_LABEL_TOO_LONG in errors -> EditorTextError.TOO_LONG
                    ValidationError.CUSTOM_INTERVAL_LABEL_INVALID_CONTROL_CHARS in errors -> EditorTextError.INVALID_CHARS
                    else -> null
                },
                noticePeriodError = when {
                    ValidationError.NOTICE_PERIOD_TEXT_TOO_LONG in errors -> EditorTextError.TOO_LONG
                    ValidationError.NOTICE_PERIOD_TEXT_INVALID_CONTROL_CHARS in errors -> EditorTextError.INVALID_CHARS
                    else -> null
                },
                cancellationUrlError = when {
                    ValidationError.CANCELLATION_URL_TOO_LONG in errors -> EditorUrlError.TOO_LONG
                    ValidationError.CANCELLATION_URL_INVALID in errors -> EditorUrlError.INVALID
                    else -> null
                },
                notesError = when {
                    ValidationError.NOTES_TOO_LONG in errors -> EditorTextError.TOO_LONG
                    ValidationError.NOTES_INVALID_CONTROL_CHARS in errors -> EditorTextError.INVALID_CHARS
                    else -> null
                },
                deadlineDateOutOfRange = ValidationError.CANCELLATION_DEADLINE_OUT_OF_RANGE in errors,
                startDateOutOfRange = ValidationError.START_DATE_OUT_OF_RANGE in errors,
                nextPaymentDateOutOfRange = ValidationError.NEXT_PAYMENT_DATE_OUT_OF_RANGE in errors,
                contractEndDateOutOfRange = ValidationError.CONTRACT_END_DATE_OUT_OF_RANGE in errors,
                validationErrorTick = state.validationErrorTick + 1,
            )
        }
    }

    private fun updateForm(transform: (SubscriptionEditorUiState) -> SubscriptionEditorUiState) {
        val today = LocalDate.now(clock)
        _uiState.update { current ->
            val updated = transform(current).recomputeDerived(today = today)
            val dirty = initialSnapshot?.let { updated.toSnapshot() != it } ?: true
            updated.copy(hasUnsavedChanges = dirty, todayDate = today)
        }
    }

    private fun SubscriptionEditorUiState.recomputeDerived(today: LocalDate): SubscriptionEditorUiState {
        val parsed = EuroPriceParser.parse(priceInput)
        val previewCost = if (parsed is EuroPriceParser.Result.Valid) {
            calculateCostsUseCase.calculateForSubscription(
                Subscription(
                    name = "preview",
                    category = category,
                    priceCents = parsed.cents,
                    billingInterval = billingInterval,
                ),
            )
        } else {
            null
        }

        return copy(
            previewMonthlyCents = previewCost?.monthlyCents,
            previewYearlyCents = previewCost?.yearlyCents,
            isPriceZero = parsed is EuroPriceParser.Result.Valid && parsed.cents == 0L,
            isDeadlineInPast = cancellationDeadline != null && cancellationDeadline.isBefore(today),
        )
    }

    private fun SubscriptionEditorUiState.toSnapshot(): FormSnapshot = FormSnapshot(
        isTrial = isTrial,
        isMonthlyCancellable = isMonthlyCancellable,
        name = name,
        priceInput = priceInput,
        billingInterval = billingInterval,
        customIntervalLabel = customIntervalLabel,
        category = category,
        cancellationDeadline = cancellationDeadline,
        reminderDaysBefore = reminderDaysBefore,
        status = status,
        provider = provider,
        customerNumber = customerNumber,
        cancellationEmail = cancellationEmail,
        nextPaymentDate = nextPaymentDate,
        startDate = startDate,
        contractEndDate = contractEndDate,
        noticePeriodText = noticePeriodText,
        autoRenew = autoRenew,
        cancellationUrl = cancellationUrl,
        notes = notes,
    )

    private data class FormSnapshot(
        val isTrial: Boolean,
        val isMonthlyCancellable: Boolean,
        val name: String,
        val priceInput: String,
        val billingInterval: BillingInterval,
        val customIntervalLabel: String,
        val category: SubscriptionCategory,
        val cancellationDeadline: LocalDate?,
        val reminderDaysBefore: Set<Int>,
        val status: SubscriptionStatus,
        val provider: String,
        val customerNumber: String,
        val cancellationEmail: String,
        val nextPaymentDate: LocalDate?,
        val startDate: LocalDate?,
        val contractEndDate: LocalDate?,
        val noticePeriodText: String,
        val autoRenew: Boolean,
        val cancellationUrl: String,
        val notes: String,
    )
}
