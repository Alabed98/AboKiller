package de.abokiller.data.local.preferences

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.edit
import com.google.common.truth.Truth.assertThat
import de.abokiller.data.repository.UserPreferencesRepositoryImpl
import de.abokiller.domain.model.AppLockTimeout
import de.abokiller.domain.model.UserPreferences
import java.io.File
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class UserPreferencesDataStoreTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    @Test
    fun `empty datastore emits opt-in defaults matching UserPreferences`() = runTest {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        try {
            val repository = createRepository(scope, "defaults.preferences_pb")

            val prefs = repository.getPreferences()

            assertThat(prefs).isEqualTo(UserPreferences())
            assertThat(prefs.autoUpdateCheckEnabled).isFalse()
            assertThat(prefs.screenProtectionEnabled).isFalse()
            assertThat(prefs.appLockEnabled).isFalse()
            assertThat(prefs.appLockTimeout).isEqualTo(AppLockTimeout.IMMEDIATE)
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun `persists screenProtectionEnabled and autoUpdateCheckEnabled and resets cleanly`() = runTest {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        try {
            val repository = createRepository(scope, "flags.preferences_pb")

            repository.setScreenProtectionEnabled(true)
            repository.setAutoUpdateCheckEnabled(true)

            val updated = repository.observePreferences().first()
            assertThat(updated.screenProtectionEnabled).isTrue()
            assertThat(updated.autoUpdateCheckEnabled).isTrue()

            repository.setScreenProtectionEnabled(false)
            assertThat(repository.getPreferences().screenProtectionEnabled).isFalse()
            assertThat(repository.getPreferences().autoUpdateCheckEnabled).isTrue()

            repository.resetAll()
            val afterReset = repository.getPreferences()
            assertThat(afterReset).isEqualTo(UserPreferences())
            assertThat(afterReset.autoUpdateCheckEnabled).isFalse()
            assertThat(afterReset.screenProtectionEnabled).isFalse()
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun `persists appLockEnabled and appLockTimeout and resets cleanly via resetAll and clearAll`() = runTest {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        try {
            val rawDataStore = PreferenceDataStoreFactory.create(
                scope = scope,
                produceFile = { File(tempFolder.root, "app_lock.preferences_pb") },
            )
            val prefsDataStore = UserPreferencesDataStore(rawDataStore)
            val repository = UserPreferencesRepositoryImpl(prefsDataStore)

            repository.setAppLockEnabled(true)
            repository.setAppLockTimeout(AppLockTimeout.FIVE_MINUTES)

            val updated = repository.observePreferences().first()
            assertThat(updated.appLockEnabled).isTrue()
            assertThat(updated.appLockTimeout).isEqualTo(AppLockTimeout.FIVE_MINUTES)
            assertThat(updated.appLockTimeout.timeoutMillis).isEqualTo(300_000L)

            repository.setAppLockTimeout(AppLockTimeout.ONE_MINUTE)
            val afterTimeoutChange = repository.getPreferences()
            assertThat(afterTimeoutChange.appLockEnabled).isTrue()
            assertThat(afterTimeoutChange.appLockTimeout).isEqualTo(AppLockTimeout.ONE_MINUTE)
            assertThat(afterTimeoutChange.appLockTimeout.timeoutMillis).isEqualTo(60_000L)

            repository.resetAll()
            val afterResetAll = repository.getPreferences()
            assertThat(afterResetAll.appLockEnabled).isFalse()
            assertThat(afterResetAll.appLockTimeout).isEqualTo(AppLockTimeout.IMMEDIATE)
            assertThat(afterResetAll.appLockTimeout.timeoutMillis).isEqualTo(0L)

            prefsDataStore.setAppLockEnabled(true)
            prefsDataStore.setAppLockTimeout(AppLockTimeout.FIVE_MINUTES)
            prefsDataStore.clearAll()

            val afterClearAll = prefsDataStore.userPreferences.first()
            assertThat(afterClearAll.appLockEnabled).isFalse()
            assertThat(afterClearAll.appLockTimeout).isEqualTo(AppLockTimeout.IMMEDIATE)
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun `AppLockTimeout fromDbValue and corrupt datastore value fall back fail-closed to IMMEDIATE`() = runTest {
        assertThat(AppLockTimeout.fromDbValue("IMMEDIATE")).isEqualTo(AppLockTimeout.IMMEDIATE)
        assertThat(AppLockTimeout.fromDbValue("ONE_MINUTE")).isEqualTo(AppLockTimeout.ONE_MINUTE)
        assertThat(AppLockTimeout.fromDbValue("FIVE_MINUTES")).isEqualTo(AppLockTimeout.FIVE_MINUTES)
        assertThat(AppLockTimeout.fromDbValue("")).isEqualTo(AppLockTimeout.IMMEDIATE)
        assertThat(AppLockTimeout.fromDbValue("UNKNOWN_VALUE")).isEqualTo(AppLockTimeout.IMMEDIATE)
        assertThat(AppLockTimeout.fromDbValue("five_minutes")).isEqualTo(AppLockTimeout.IMMEDIATE)

        val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        try {
            val rawDataStore = PreferenceDataStoreFactory.create(
                scope = scope,
                produceFile = { File(tempFolder.root, "corrupt_timeout.preferences_pb") },
            )
            rawDataStore.edit { prefs ->
                prefs[UserPreferencesDataStore.Companion.Keys.APP_LOCK_ENABLED] = true
                prefs[UserPreferencesDataStore.Companion.Keys.APP_LOCK_TIMEOUT] = "CORRUPT_OR_FUTURE_VALUE"
            }

            val prefsDataStore = UserPreferencesDataStore(rawDataStore)
            val loaded = prefsDataStore.userPreferences.first()

            assertThat(loaded.appLockEnabled).isTrue()
            assertThat(loaded.appLockTimeout).isEqualTo(AppLockTimeout.IMMEDIATE)
        } finally {
            scope.cancel()
        }
    }

    private fun createRepository(
        scope: CoroutineScope,
        fileName: String,
    ): UserPreferencesRepositoryImpl {
        val dataStore = PreferenceDataStoreFactory.create(
            scope = scope,
            produceFile = { File(tempFolder.root, fileName) },
        )
        return UserPreferencesRepositoryImpl(UserPreferencesDataStore(dataStore))
    }
}
