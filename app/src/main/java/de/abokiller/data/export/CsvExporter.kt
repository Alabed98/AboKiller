package de.abokiller.data.export

import de.abokiller.domain.model.BillingInterval
import de.abokiller.domain.model.Subscription
import de.abokiller.domain.model.SubscriptionCategory
import de.abokiller.domain.model.SubscriptionStatus
import de.abokiller.domain.usecase.CalculateCostsUseCase
import java.math.BigInteger
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * Reiner Kotlin-CSV-Exporter (0 `android.*`-Imports) für deutsches Microsoft Excel
 * und gängige Haushaltsbuch-Apps.
 *
 * - UTF-8 mit BOM (`\uFEFF`) für verlustfreie Umlaute und Sonderzeichen in Excel
 * - Semikolon (`;`) als Feldtrenner und `CRLF` (`\r\n`) nach RFC 4180
 * - Exakte Cent-Formatierung mit deutschem Dezimalkomma (ohne `Float`/`Double`)
 * - OWASP-Schutz gegen CSV-/Excel-Formula-Injection für alle Nicht-Zahlen-Zellen
 */
object CsvExporter {

    const val UTF8_BOM: String = "\uFEFF"
    const val DELIMITER: Char = ';'
    const val CRLF: String = "\r\n"

    val HEADERS: List<String> = listOf(
        "Name",
        "Anbieter",
        "Kategorie",
        "Status",
        "Probeabo",
        "Preis",
        "Währung",
        "Intervall",
        "Monatlich (rechnerisch)",
        "Jährlich (rechnerisch)",
        "Monatlich kündbar",
        "Spätester Kündigungstermin",
        "Nächste Zahlung",
        "Vertragsende",
        "Kündigungsfrist",
        "Kunden-/Vertragsnummer",
        "Kündigungs-E-Mail",
        "Kündigungslink",
        "Notizen",
    )

    private val GERMAN_DATE_FORMATTER: DateTimeFormatter =
        DateTimeFormatter.ofPattern("dd.MM.yyyy", Locale.GERMANY)

    private val HUNDRED_BIG_INT: BigInteger = BigInteger.valueOf(100L)

    private val FORMULA_TRIGGER_CHARS: CharArray = charArrayOf('=', '+', '-', '@')
    private val FORMULA_DIRECT_PREFIXES: CharArray = charArrayOf('=', '+', '-', '@', '\t', '\r')

    private val EXPORT_ORDER: Comparator<Subscription> = compareBy<Subscription>(
        { it.status.ordinal },
        { it.name.lowercase(Locale.GERMANY) },
        { it.name },
        { it.uuid },
        { it.id },
    )

    fun encode(
        subscriptions: List<Subscription>,
        calculateCostsUseCase: CalculateCostsUseCase = CalculateCostsUseCase(),
    ): String {
        val sorted = subscriptions.sortedWith(EXPORT_ORDER)
        val sb = StringBuilder(256 + sorted.size * 256)
        sb.append(UTF8_BOM)
        appendRow(sb, HEADERS.map(::formatTextCell))

        for (subscription in sorted) {
            appendRow(sb, buildRowCells(subscription, calculateCostsUseCase))
        }
        return sb.toString()
    }

    private fun buildRowCells(
        subscription: Subscription,
        calculateCostsUseCase: CalculateCostsUseCase,
    ): List<String> {
        val (monthlyFormatted, yearlyFormatted) = resolveRunningCosts(
            subscription = subscription,
            calculateCostsUseCase = calculateCostsUseCase,
        )

        return listOf(
            formatTextCell(subscription.name),
            formatTextCell(subscription.provider.orEmpty()),
            formatTextCell(formatCategory(subscription.category)),
            formatTextCell(formatStatus(subscription.status)),
            formatTextCell(formatBoolean(subscription.isTrial)),
            formatNumericCell(formatCentsGerman(subscription.priceCents)),
            formatTextCell(subscription.currencyCode),
            formatTextCell(formatInterval(subscription)),
            formatNumericCell(monthlyFormatted),
            formatNumericCell(yearlyFormatted),
            formatTextCell(formatBoolean(subscription.isMonthlyCancellable)),
            formatTextCell(formatDateGerman(subscription.cancellationDeadline)),
            formatTextCell(formatDateGerman(subscription.nextPaymentDate)),
            formatTextCell(formatDateGerman(subscription.contractEndDate)),
            formatTextCell(subscription.noticePeriodText.orEmpty()),
            formatTextCell(subscription.customerNumber.orEmpty()),
            formatTextCell(subscription.cancellationEmail.orEmpty()),
            formatTextCell(subscription.cancellationUrl.orEmpty()),
            formatTextCell(subscription.notes.orEmpty()),
        )
    }

    private fun resolveRunningCosts(
        subscription: Subscription,
        calculateCostsUseCase: CalculateCostsUseCase,
    ): Pair<String, String> {
        if (!subscription.status.isActiveForCostsAndReminders) {
            return "" to ""
        }
        if (subscription.isTrial) {
            return ZERO_EUR_GERMAN to ZERO_EUR_GERMAN
        }
        val normalized = calculateCostsUseCase.calculateForSubscription(subscription)
        val monthlyCents = normalized.monthlyCents
        val yearlyCents = normalized.yearlyCents
        if (!normalized.isNormalized || monthlyCents == null || yearlyCents == null) {
            return "" to ""
        }
        return formatCentsGerman(monthlyCents) to formatCentsGerman(yearlyCents)
    }

    private fun appendRow(sb: StringBuilder, escapedCells: List<String>) {
        escapedCells.forEachIndexed { index, cell ->
            if (index > 0) sb.append(DELIMITER)
            sb.append(cell)
        }
        sb.append(CRLF)
    }

    internal fun formatCentsGerman(cents: Long): String {
        val absCents = BigInteger.valueOf(cents).abs()
        val (euros, remainingCents) = absCents.divideAndRemainder(HUNDRED_BIG_INT)
        val centsInt = remainingCents.toInt()
        val sign = if (cents < 0L) "-" else ""
        val centsFormatted = if (centsInt < 10) "0$centsInt" else centsInt.toString()
        return "$sign$euros,$centsFormatted"
    }

    internal fun formatDateGerman(date: LocalDate?): String =
        date?.format(GERMAN_DATE_FORMATTER).orEmpty()

    internal fun formatTextCell(raw: String): String =
        escapeCsvField(sanitizeFormulaCell(raw))

    private fun formatNumericCell(formattedAmount: String): String =
        escapeCsvField(formattedAmount)

    internal fun sanitizeFormulaCell(value: String): String {
        if (value.isEmpty()) return value
        if (value[0] in FORMULA_DIRECT_PREFIXES) {
            return "'$value"
        }
        val firstContentChar = value.firstOrNull { !isLeadingIgnorable(it) }
        if (firstContentChar != null && firstContentChar in FORMULA_TRIGGER_CHARS) {
            return "'$value"
        }
        return value
    }

    internal fun escapeCsvField(value: String): String {
        if (!needsQuoting(value)) return value
        val escaped = StringBuilder(value.length + 4)
        escaped.append('"')
        for (ch in value) {
            if (ch == '"') {
                escaped.append("\"\"")
            } else {
                escaped.append(ch)
            }
        }
        escaped.append('"')
        return escaped.toString()
    }

    private fun needsQuoting(value: String): Boolean {
        if (value.isEmpty()) return false
        if (value.first().isWhitespace() || value.last().isWhitespace()) return true
        return value.any { ch ->
            ch == DELIMITER || ch == '"' || ch == '\n' || ch == '\r' || ch == '\t'
        }
    }

    private fun isLeadingIgnorable(ch: Char): Boolean =
        ch.isWhitespace() ||
            Character.isSpaceChar(ch) ||
            Character.isISOControl(ch) ||
            Character.getType(ch) == Character.FORMAT.toInt()

    private fun formatBoolean(value: Boolean): String = if (value) "Ja" else "Nein"

    private fun formatCategory(category: SubscriptionCategory): String = when (category) {
        SubscriptionCategory.STREAMING -> "Streaming"
        SubscriptionCategory.FITNESS -> "Fitness"
        SubscriptionCategory.SOFTWARE -> "Software"
        SubscriptionCategory.TELECOM -> "Mobilfunk & Internet"
        SubscriptionCategory.INSURANCE -> "Versicherung"
        SubscriptionCategory.NEWS_MEDIA -> "News & Medien"
        SubscriptionCategory.MOBILITY -> "Mobilität"
        SubscriptionCategory.UTILITIES -> "Haushalt & Energie"
        SubscriptionCategory.OTHER -> "Sonstiges"
    }

    private fun formatStatus(status: SubscriptionStatus): String = when (status) {
        SubscriptionStatus.ACTIVE -> "Aktiv"
        SubscriptionStatus.PAUSED -> "Pausiert"
        SubscriptionStatus.CANCELLED -> "Gekündigt"
        SubscriptionStatus.ENDED -> "Beendet"
        SubscriptionStatus.ARCHIVED -> "Archiviert"
    }

    private fun formatInterval(subscription: Subscription): String = when (subscription.billingInterval) {
        BillingInterval.WEEKLY -> "Wöchentlich"
        BillingInterval.MONTHLY -> "Monatlich"
        BillingInterval.QUARTERLY -> "Vierteljährlich"
        BillingInterval.SEMI_ANNUALLY -> "Halbjährlich"
        BillingInterval.YEARLY -> "Jährlich"
        BillingInterval.CUSTOM -> subscription.customIntervalLabel
            ?.takeIf { it.isNotBlank() }
            ?: "Individuell"
    }

    private const val ZERO_EUR_GERMAN: String = "0,00"
}
