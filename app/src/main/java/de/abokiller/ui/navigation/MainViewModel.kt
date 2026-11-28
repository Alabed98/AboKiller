package de.abokiller.ui.navigation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import de.abokiller.domain.model.UserPreferences
import de.abokiller.domain.repository.SubscriptionRepository
import de.abokiller.domain.repository.UserPreferencesRepository
import javax.inject.Inject
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

data class AppShellUiState(
    val userPreferences: UserPreferences = UserPreferences(),
    val hasAnySubscriptions: Boolean = false,
)

/**
 * Hält App-übergreifende Zustände (Theme-Präferenzen und Sichtbarkeit des Dashboard-FAB).
 */
@HiltViewModel
class MainViewModel @Inject constructor(
    userPreferencesRepository: UserPreferencesRepository,
    subscriptionRepository: SubscriptionRepository,
) : ViewModel() {

    val uiState: StateFlow<AppShellUiState> = combine(
        userPreferencesRepository.observePreferences(),
        subscriptionRepository.observeAll().map { it.isNotEmpty() },
    ) { preferences, hasAnySubscriptions ->
        AppShellUiState(
            userPreferences = preferences,
            hasAnySubscriptions = hasAnySubscriptions,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = AppShellUiState(),
    )
}
