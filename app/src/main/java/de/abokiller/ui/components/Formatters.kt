package de.abokiller.ui.components

import java.math.BigDecimal
import java.text.NumberFormat
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * Thread-sichere Formatierung von Cent-Beträgen nach deutschem EUR-Standard (z. B. "9,99 €").
 */
object CurrencyFormatter {
    private val euroFormatThreadLocal: ThreadLocal<NumberFormat> =
        ThreadLocal.withInitial { NumberFormat.getCurrencyInstance(Locale.GERMANY) }

    fun formatCents(cents: Long): String {
        val formatter = euroFormatThreadLocal.get()
            ?: NumberFormat.getCurrencyInstance(Locale.GERMANY)
        return formatter.format(BigDecimal.valueOf(cents, 2))
    }
}

/**
 * Formatierung von Kalendertagen und Uhrzeiten im deutschen Format.
 */
object DateFormatter {
    private val shortDateFormatter: DateTimeFormatter =
        DateTimeFormatter.ofPattern("dd.MM.yyyy", Locale.GERMANY)

    fun formatShort(date: LocalDate): String = date.format(shortDateFormatter)

    fun formatTime(hour: Int, minute: Int): String =
        String.format(Locale.GERMANY, "%02d:%02d", hour, minute)
}
