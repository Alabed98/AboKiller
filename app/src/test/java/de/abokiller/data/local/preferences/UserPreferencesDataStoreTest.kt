package de.abokiller.data.local.preferences

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import com.google.common.truth.Truth.assertThat
import de.abokiller.data.repository.UserPreferencesRepositoryImpl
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
