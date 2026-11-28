package de.abokiller.data.export

import android.content.Context
import android.net.Uri
import dagger.hilt.android.qualifiers.ApplicationContext
import de.abokiller.di.IoDispatcher
import de.abokiller.domain.repository.ReminderScheduler
import de.abokiller.domain.repository.SubscriptionRepository
import de.abokiller.domain.repository.UserPreferencesRepository
import de.abokiller.domain.usecase.ValidateSubscriptionUseCase
import de.abokiller.notifications.RescheduleAllRemindersWorker
import java.io.ByteArrayOutputStream
import java.nio.charset.StandardCharsets
import java.time.Clock
import java.time.LocalDate
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext

/**
 * Verwaltet lokale JSON-Exporte und -Importe über das Android Storage Access Framework (SAF)
 * ohne Speicherberechtigungen und ohne persistierte URI-Zugriffsrechte.
 */
@Singleton
class BackupFileManager @Inject constructor(
    @ApplicationContext private val context: Context,
    private val subscriptionRepository: SubscriptionRepository,
    private val userPreferencesRepository: UserPreferencesRepository,
    private val reminderScheduler: ReminderScheduler,
    private val validateSubscriptionUseCase: ValidateSubscriptionUseCase,
    private val clock: Clock,
    @IoDispatcher private val ioDispatcher: CoroutineDispatcher,
) {

    fun buildSuggestedFileName(): String =
        "AboCheck-Backup-${LocalDate.now(clock)}.json"

    suspend fun exportToUri(uri: Uri): Result<Int> = withContext(ioDispatcher) {
        runCatching {
            val allSubscriptions = subscriptionRepository.getAll()
            val encodedJson = BackupJsonCodec.encode(
                subscriptions = allSubscriptions,
                exportedAt = clock.instant(),
            )
            val outputStream = context.contentResolver.openOutputStream(uri, "wt")
                ?: throw IllegalStateException("Ausgabestream konnte nicht geöffnet werden.")
            outputStream.use { stream ->
                stream.write(encodedJson.toByteArray(StandardCharsets.UTF_8))
                stream.flush()
            }
            allSubscriptions.size
        }
    }

    suspend fun readAndValidateBackup(uri: Uri): BackupParseResult = withContext(ioDispatcher) {
        val rawBytes = try {
            val inputStream = context.contentResolver.openInputStream(uri)
                ?: return@withContext BackupParseResult.Failure(BackupError.INVALID_FORMAT)

            inputStream.use { stream ->
                val output = ByteArrayOutputStream()
                val buffer = ByteArray(8_192)
                var totalRead = 0
                while (true) {
                    val read = stream.read(buffer)
                    if (read == -1) break
                    totalRead += read
                    if (totalRead > BackupJsonCodec.MAX_BACKUP_BYTES) {
                        return@withContext BackupParseResult.Failure(BackupError.FILE_TOO_LARGE)
                    }
                    output.write(buffer, 0, read)
                }
                output.toByteArray()
            }
        } catch (_: Exception) {
            return@withContext BackupParseResult.Failure(BackupError.INVALID_FORMAT)
        }

        val rawJson = String(rawBytes, StandardCharsets.UTF_8)
        BackupJsonCodec.decode(rawJson, validateSubscriptionUseCase)
    }

    suspend fun applyImport(
        payload: BackupPayload,
        mode: BackupImportMode,
    ): BackupImportResult = withContext(ioDispatcher) {
        if (mode == BackupImportMode.REPLACE) {
            reminderScheduler.cancelAll()
        }

        try {
            subscriptionRepository.importSubscriptions(
                subscriptions = payload.subscriptions,
                mode = mode,
            )
        } finally {
            runCatching {
                if (mode == BackupImportMode.REPLACE) {
                    RescheduleAllRemindersWorker.enqueuePeriodicSelfHeal(context)
                }
                val prefs = userPreferencesRepository.getPreferences()
                val activeSubscriptions = subscriptionRepository.getAllActive()
                reminderScheduler.rescheduleAll(
                    subscriptions = activeSubscriptions,
                    defaultReminderHour = prefs.defaultReminderHour,
                    defaultReminderMinute = prefs.defaultReminderMinute,
                )
            }
        }
    }
}
