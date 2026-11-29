package de.abokiller.ui.navigation

import androidx.annotation.StringRes
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import de.abokiller.domain.model.UserPreferences
import de.abokiller.domain.repository.SubscriptionRepository
import de.abokiller.domain.repository.UserPreferencesRepository
import de.abokiller.security.AppLockPolicy
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class AppShellUiState(
    val userPreferences: UserPreferences = UserPreferences(),
    val hasAnySubscriptions: Boolean = false,
    val isPreferencesLoaded: Boolean = false,
)

data class AppLockUiState(
    val isSessionUnlocked: Boolean = false,
    val isAuthenticating: Boolean = false,
    val hasPromptedForCurrentLock: Boolean = false,
    @StringRes val statusMessageRes: Int? = null,
    val statusIsError: Boolean = false,
)

/**
 * Hält App-übergreifende Zustände (Theme-Präferenzen, Sichtbarkeit des Dashboard-FAB
 * sowie konfigurationsstabile Sitzungszustände der App-Sperre).
 */
@HiltViewModel
class MainViewModel @Inject constructor(
    private val userPreferencesRepository: UserPreferencesRepository,
    subscriptionRepository: SubscriptionRepository,
) : ViewModel() {

    var hasResolvedInitialLock: Boolean = false
    var backgroundedAtElapsedMs: Long? = null
    var suppressNextLockUntilElapsedMs: Long? = null
        private set

    private val _lockState = MutableStateFlow(AppLockUiState())
    val lockState: StateFlow<AppLockUiState> = _lockState.asStateFlow()

    val uiState: StateFlow<AppShellUiState> = combine(
        userPreferencesRepository.observePreferences(),
        subscriptionRepository.observeAll().map { it.isNotEmpty() },
    ) { preferences, hasAnySubscriptions ->
        AppShellUiState(
            userPreferences = preferences,
            hasAnySubscriptions = hasAnySubscriptions,
            isPreferencesLoaded = true,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = AppShellUiState(),
    )

    fun requestSuppressNextBackgroundLock(nowElapsedMs: Long) {
        suppressNextLockUntilElapsedMs = nowElapsedMs + AppLockPolicy.MAX_SUPPRESSION_WINDOW_MS
    }

    fun clearSuppressNextBackgroundLock() {
        suppressNextLockUntilElapsedMs = null
    }

    fun markSessionUnlocked() {
        _lockState.update {
            it.copy(
                isSessionUnlocked = true,
                isAuthenticating = false,
                hasPromptedForCurrentLock = false,
                statusMessageRes = null,
                statusIsError = false,
            )
        }
    }

    fun lockSession() {
        _lockState.update {
            it.copy(
                isSessionUnlocked = false,
                isAuthenticating = false,
                hasPromptedForCurrentLock = false,
                statusMessageRes = null,
                statusIsError = false,
            )
        }
    }

    fun markPromptedForCurrentLock() {
        _lockState.update { it.copy(hasPromptedForCurrentLock = true) }
    }

    fun setAuthenticating(authenticating: Boolean) {
        _lockState.update { state ->
            if (authenticating) {
                state.copy(
                    isAuthenticating = true,
                    statusMessageRes = null,
                    statusIsError = false,
                )
            } else {
                state.copy(isAuthenticating = false)
            }
        }
    }

    fun setLockStatus(
        @StringRes messageRes: Int?,
        isError: Boolean,
    ) {
        _lockState.update {
            it.copy(
                isAuthenticating = false,
                statusMessageRes = messageRes,
                statusIsError = isError,
            )
        }
    }

    fun disableAppLockIfDeviceUnsecured() {
        viewModelScope.launch {
            userPreferencesRepository.setAppLockEnabled(false)
        }
    }
}
