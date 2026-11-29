package de.abokiller.data.export

import android.content.Context
import android.net.Uri
import dagger.hilt.android.qualifiers.ApplicationContext
import de.abokiller.di.IoDispatcher
import de.abokiller.domain.repository.SubscriptionRepository
import de.abokiller.domain.usecase.CalculateCostsUseCase
import java.nio.charset.StandardCharsets
import java.time.Clock
import java.time.LocalDate
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext

/**
 * Exportiert alle gespeicherten Abonnements als Excel-kompatible CSV-Datei (UTF-8 mit BOM)
 * über das Android Storage Access Framework (SAF) – ohne Speicherberechtigungen, ohne
 * persistierte URI-Rechte und ohne Logging sensibler Vertragsdaten.
 */
@Singleton
class CsvExportFileManager @Inject constructor(
    @param:ApplicationContext private val context: Context,
    private val subscriptionRepository: SubscriptionRepository,
    private val calculateCostsUseCase: CalculateCostsUseCase,
    private val clock: Clock,
    @param:IoDispatcher private val ioDispatcher: CoroutineDispatcher,
) {

    fun buildSuggestedFileName(): String =
        "AboCheck-Export-${LocalDate.now(clock)}.csv"

    suspend fun exportToUri(uri: Uri): Result<Int> = withContext(ioDispatcher) {
        try {
            val allSubscriptions = subscriptionRepository.getAll()
            val encodedCsv = CsvExporter.encode(
                subscriptions = allSubscriptions,
                calculateCostsUseCase = calculateCostsUseCase,
            )
            val outputStream = context.contentResolver.openOutputStream(uri, "wt")
                ?: throw IllegalStateException("Ausgabestream konnte nicht geöffnet werden.")
            outputStream.use { stream ->
                stream.write(encodedCsv.toByteArray(StandardCharsets.UTF_8))
                stream.flush()
            }
            Result.success(allSubscriptions.size)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
