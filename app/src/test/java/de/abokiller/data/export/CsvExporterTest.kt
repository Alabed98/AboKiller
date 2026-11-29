package de.abokiller.data.export

import com.google.common.truth.Truth.assertThat
import de.abokiller.domain.model.BillingInterval
import de.abokiller.domain.model.Subscription
import de.abokiller.domain.model.SubscriptionCategory
import de.abokiller.domain.model.SubscriptionStatus
import de.abokiller.domain.usecase.CalculateCostsUseCase
import java.nio.charset.StandardCharsets
import java.time.Instant
import java.time.LocalDate
import org.junit.Test

class CsvExporterTest {

    private val calculateCostsUseCase = CalculateCostsUseCase()

    @Test
    fun `encode starts with UTF-8 BOM, uses semicolon delimiter, CRLF line endings and German headers`() {
        val csv = CsvExporter.encode(emptyList(), calculateCostsUseCase)

        assertThat(csv).startsWith("\uFEFF")
        val bytes = csv.toByteArray(StandardCharsets.UTF_8)
        assertThat(bytes[0]).isEqualTo(0xEF.toByte())
        assertThat(bytes[1]).isEqualTo(0xBB.toByte())
        assertThat(bytes[2]).isEqualTo(0xBF.toByte())

        assertThat(csv).endsWith("\r\n")
        val withoutBom = csv.removePrefix("\uFEFF")
        val lines = withoutBom.split("\r\n").dropLast(1)
        assertThat(lines).hasSize(1)
        assertThat(lines.first()).isEqualTo(
            listOf(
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
            ).joinToString(";"),
        )
    }

    @Test
    fun `encode formats German amounts, dates, booleans and full subscription details accurately`() {
        val subscription = sampleSubscription(
            id = 7L,
            uuid = "11111111-2222-4333-8444-555555555555",
            name = "Netflix Standard",
            provider = "Netflix International B.V.",
            category = SubscriptionCategory.STREAMING,
            priceCents = 1399L,
            billingInterval = BillingInterval.MONTHLY,
            status = SubscriptionStatus.ACTIVE,
            isTrial = false,
            isMonthlyCancellable = true,
            cancellationDeadline = LocalDate.of(2026, 11, 28),
            nextPaymentDate = LocalDate.of(2026, 12, 5),
            contractEndDate = LocalDate.of(2027, 1, 1),
            noticePeriodText = "Jederzeit zum Abrechnungszeitraum",
            customerNumber = "KD-123456",
            cancellationEmail = "kuendigung@example.de",
            cancellationUrl = "https://www.netflix.com/cancelplan",
            notes = "Familienkonto mit ÄÖÜß",
        )

        val csv = CsvExporter.encode(listOf(subscription), calculateCostsUseCase)
        val rows = parseRfc4180SemicolonCsv(csv)

        assertThat(rows).hasSize(2)
        assertThat(rows[0]).isEqualTo(CsvExporter.HEADERS)
        assertThat(rows[1]).containsExactly(
            "Netflix Standard",
            "Netflix International B.V.",
            "Streaming",
            "Aktiv",
            "Nein",
            "13,99",
            "EUR",
            "Monatlich",
            "13,99",
            "167,88",
            "Ja",
            "28.11.2026",
            "05.12.2026",
            "01.01.2027",
            "Jederzeit zum Abrechnungszeitraum",
            "KD-123456",
            "kuendigung@example.de",
            "https://www.netflix.com/cancelplan",
            "Familienkonto mit ÄÖÜß",
        ).inOrder()
    }

    @Test
    fun `formatCentsGerman converts exact cent longs without floating point rounding errors`() {
        assertThat(CsvExporter.formatCentsGerman(0L)).isEqualTo("0,00")
        assertThat(CsvExporter.formatCentsGerman(5L)).isEqualTo("0,05")
        assertThat(CsvExporter.formatCentsGerman(99L)).isEqualTo("0,99")
        assertThat(CsvExporter.formatCentsGerman(999L)).isEqualTo("9,99")
        assertThat(CsvExporter.formatCentsGerman(12000L)).isEqualTo("120,00")
        assertThat(CsvExporter.formatCentsGerman(1234567L)).isEqualTo("12345,67")
    }

    @Test
    fun `normalizes monthly and yearly costs identically to CalculateCostsUseCase for all intervals`() {
        val subscriptions = listOf(
            sampleSubscription(
                id = 1L,
                name = "01 Wöchentlich",
                priceCents = 500L, // 5,00 * 52 = 260,00 / Jahr; 26000 / 12 = 2166,67 -> 21,67 / Mon.
                billingInterval = BillingInterval.WEEKLY,
            ),
            sampleSubscription(
                id = 2L,
                name = "02 Monatlich",
                priceCents = 999L, // 9,99 / Mon.; 119,88 / Jahr
                billingInterval = BillingInterval.MONTHLY,
            ),
            sampleSubscription(
                id = 3L,
                name = "03 Vierteljährlich",
                priceCents = 2999L, // 119,96 / Jahr; 11996 / 12 = 999,67 -> 10,00 / Mon.
                billingInterval = BillingInterval.QUARTERLY,
            ),
            sampleSubscription(
                id = 4L,
                name = "04 Halbjährlich",
                priceCents = 6000L, // 120,00 / Jahr; 10,00 / Mon.
                billingInterval = BillingInterval.SEMI_ANNUALLY,
            ),
            sampleSubscription(
                id = 5L,
                name = "05 Jährlich",
                priceCents = 12000L, // 120,00 / Jahr; 10,00 / Mon.
                billingInterval = BillingInterval.YEARLY,
            ),
            sampleSubscription(
                id = 6L,
                name = "06 Individuell mit Text",
                priceCents = 4900L,
                billingInterval = BillingInterval.CUSTOM,
                customIntervalLabel = "Alle 2 Jahre",
            ),
            sampleSubscription(
                id = 7L,
                name = "07 Individuell ohne Text",
                priceCents = 1500L,
                billingInterval = BillingInterval.CUSTOM,
                customIntervalLabel = "   ",
            ),
        )

        val csv = CsvExporter.encode(subscriptions, calculateCostsUseCase)
        val dataRows = parseRfc4180SemicolonCsv(csv).drop(1)

        assertThat(dataRows).hasSize(7)

        // Spalte 5 = Preis, Spalte 7 = Intervall, Spalte 8 = Monatlich, Spalte 9 = Jährlich
        assertThat(Triple(dataRows[0][7], dataRows[0][8], dataRows[0][9]))
            .isEqualTo(Triple("Wöchentlich", "21,67", "260,00"))
        assertThat(Triple(dataRows[1][7], dataRows[1][8], dataRows[1][9]))
            .isEqualTo(Triple("Monatlich", "9,99", "119,88"))
        assertThat(Triple(dataRows[2][7], dataRows[2][8], dataRows[2][9]))
            .isEqualTo(Triple("Vierteljährlich", "10,00", "119,96"))
        assertThat(Triple(dataRows[3][7], dataRows[3][8], dataRows[3][9]))
            .isEqualTo(Triple("Halbjährlich", "10,00", "120,00"))
        assertThat(Triple(dataRows[4][7], dataRows[4][8], dataRows[4][9]))
            .isEqualTo(Triple("Jährlich", "10,00", "120,00"))
        assertThat(Triple(dataRows[5][7], dataRows[5][8], dataRows[5][9]))
            .isEqualTo(Triple("Alle 2 Jahre", "", ""))
        assertThat(Triple(dataRows[6][7], dataRows[6][8], dataRows[6][9]))
            .isEqualTo(Triple("Individuell", "", ""))

        // Gegencheck: Jahressumme der CSV-Spalte stimmt exakt mit CalculateCostsUseCase überein
        val summary = calculateCostsUseCase(subscriptions)
        val csvYearlyTotalCents = dataRows
            .mapNotNull { row -> row[9].takeIf { it.isNotEmpty() } }
            .sumOf(::parseGermanCents)
        assertThat(csvYearlyTotalCents).isEqualTo(summary.yearlyTotalCents)
    }

    @Test
    fun `active trials show 0,00 running costs with follow-up price, inactive subscriptions leave running costs empty`() {
        val activeTrial = sampleSubscription(
            id = 1L,
            name = "A Aktiv Probeabo",
            priceCents = 1499L,
            billingInterval = BillingInterval.MONTHLY,
            status = SubscriptionStatus.ACTIVE,
            isTrial = true,
        )
        val paused = sampleSubscription(
            id = 2L,
            name = "B Pausiert",
            priceCents = 999L,
            billingInterval = BillingInterval.MONTHLY,
            status = SubscriptionStatus.PAUSED,
            isTrial = false,
        )
        val cancelledTrial = sampleSubscription(
            id = 3L,
            name = "C Gekündigtes Probeabo",
            priceCents = 1999L,
            billingInterval = BillingInterval.MONTHLY,
            status = SubscriptionStatus.CANCELLED,
            isTrial = true,
        )
        val ended = sampleSubscription(
            id = 4L,
            name = "D Beendet",
            priceCents = 2500L,
            billingInterval = BillingInterval.QUARTERLY,
            status = SubscriptionStatus.ENDED,
        )
        val archived = sampleSubscription(
            id = 5L,
            name = "E Archiviert",
            priceCents = 12000L,
            billingInterval = BillingInterval.YEARLY,
            status = SubscriptionStatus.ARCHIVED,
        )

        val csv = CsvExporter.encode(
            listOf(archived, ended, cancelledTrial, paused, activeTrial),
            calculateCostsUseCase,
        )
        val dataRows = parseRfc4180SemicolonCsv(csv).drop(1)

        assertThat(dataRows.map { it[0] }).containsExactly(
            "A Aktiv Probeabo",
            "B Pausiert",
            "C Gekündigtes Probeabo",
            "D Beendet",
            "E Archiviert",
        ).inOrder()

        // Aktives Probeabo: Probeabo=Ja, Preis=14,99, laufend 0,00 / 0,00
        assertThat(dataRows[0][3]).isEqualTo("Aktiv")
        assertThat(dataRows[0][4]).isEqualTo("Ja")
        assertThat(dataRows[0][5]).isEqualTo("14,99")
        assertThat(dataRows[0][8]).isEqualTo("0,00")
        assertThat(dataRows[0][9]).isEqualTo("0,00")

        // Alle inaktiven Abos (auch gekündigtes Probeabo): laufende Kosten leer
        assertThat(dataRows[1][3]).isEqualTo("Pausiert")
        assertThat(dataRows[1][8]).isEmpty()
        assertThat(dataRows[1][9]).isEmpty()

        assertThat(dataRows[2][3]).isEqualTo("Gekündigt")
        assertThat(dataRows[2][4]).isEqualTo("Ja")
        assertThat(dataRows[2][5]).isEqualTo("19,99")
        assertThat(dataRows[2][8]).isEmpty()
        assertThat(dataRows[2][9]).isEmpty()

        assertThat(dataRows[3][3]).isEqualTo("Beendet")
        assertThat(dataRows[3][8]).isEmpty()
        assertThat(dataRows[3][9]).isEmpty()

        assertThat(dataRows[4][3]).isEqualTo("Archiviert")
        assertThat(dataRows[4][8]).isEmpty()
        assertThat(dataRows[4][9]).isEmpty()
    }

    @Test
    fun `maps all categories to German app-consistent labels and sorts deterministically`() {
        val subscriptions = listOf(
            sampleSubscription(id = 1L, name = "Zebra", category = SubscriptionCategory.OTHER, status = SubscriptionStatus.ACTIVE),
            sampleSubscription(id = 2L, name = "Alpha", category = SubscriptionCategory.TELECOM, status = SubscriptionStatus.PAUSED),
            sampleSubscription(id = 3L, name = "beta", category = SubscriptionCategory.UTILITIES, status = SubscriptionStatus.ACTIVE),
            sampleSubscription(id = 4L, name = "Fitness", category = SubscriptionCategory.FITNESS, status = SubscriptionStatus.ACTIVE),
            sampleSubscription(id = 5L, name = "Software", category = SubscriptionCategory.SOFTWARE, status = SubscriptionStatus.ACTIVE),
            sampleSubscription(id = 6L, name = "Versicherung", category = SubscriptionCategory.INSURANCE, status = SubscriptionStatus.ACTIVE),
            sampleSubscription(id = 7L, name = "News", category = SubscriptionCategory.NEWS_MEDIA, status = SubscriptionStatus.ACTIVE),
            sampleSubscription(id = 8L, name = "BahnCard", category = SubscriptionCategory.MOBILITY, status = SubscriptionStatus.ACTIVE),
            sampleSubscription(id = 9L, name = "Abo Streaming", category = SubscriptionCategory.STREAMING, status = SubscriptionStatus.ACTIVE),
        )

        val rows = parseRfc4180SemicolonCsv(CsvExporter.encode(subscriptions, calculateCostsUseCase)).drop(1)

        // Aktive Abos alphabetisch zuerst, danach Pausiert ("Alpha")
        assertThat(rows.map { it[0] }).containsExactly(
            "Abo Streaming",
            "BahnCard",
            "beta",
            "Fitness",
            "News",
            "Software",
            "Versicherung",
            "Zebra",
            "Alpha",
        ).inOrder()

        assertThat(rows.map { it[2] }).containsExactly(
            "Streaming",
            "Mobilität",
            "Haushalt & Energie",
            "Fitness",
            "News & Medien",
            "Software",
            "Versicherung",
            "Sonstiges",
            "Mobilfunk & Internet",
        ).inOrder()
    }

    @Test
    fun `escapes semicolons, quotes, multiline notes and leading or trailing whitespace per RFC 4180`() {
        val tricky = sampleSubscription(
            name = "Fitness \"Fit; Aktiv\"",
            provider = "  Müller & Söhne  ",
            noticePeriodText = "30 Tage; zum Quartalsende",
            notes = "Zeile 1 mit \"Zitat\"\nZeile 2 mit ; Semikolon\r\nZeile 3",
        )

        val csv = CsvExporter.encode(listOf(tricky), calculateCostsUseCase)

        // Roh-CSV enthält korrekt verdoppelte Quotes und gequotete Felder
        assertThat(csv).contains("\"Fitness \"\"Fit; Aktiv\"\"\"")
        assertThat(csv).contains("\"  Müller & Söhne  \"")
        assertThat(csv).contains("\"30 Tage; zum Quartalsende\"")

        // RFC-4180-Parsing rekonstruiert exakt alle 19 Felder inkl. Zeilenumbrüchen
        val rows = parseRfc4180SemicolonCsv(csv)
        assertThat(rows).hasSize(2)
        assertThat(rows[1]).hasSize(CsvExporter.HEADERS.size)
        assertThat(rows[1][0]).isEqualTo("Fitness \"Fit; Aktiv\"")
        assertThat(rows[1][1]).isEqualTo("  Müller & Söhne  ")
        assertThat(rows[1][14]).isEqualTo("30 Tage; zum Quartalsende")
        assertThat(rows[1][18]).isEqualTo("Zeile 1 mit \"Zitat\"\nZeile 2 mit ; Semikolon\r\nZeile 3")
    }

    @Test
    fun `protects against OWASP CSV and Excel formula injection across all dangerous prefixes`() {
        val payloads = listOf(
            "=SUM(A1:A2)",
            "+cmd|' /C calc'!A0",
            "-2+3+cmd|' /C calc'!A0",
            "@SUM(1+1)*cmd|' /C calc'!A0",
            "\t=1+1",
            "\tHarmlosNachTab",
            "\r=1+1",
            "\rHarmlosNachCr",
            " =HYPERLINK(\"https://evil.example\",\"Klick\")",
            "\n=1+1",
            "\u0000+1+1",
            "\u00A0@SUM(A1:A2)",
            "\uFEFF=1+1",
            "\u200B=1+1",
        )

        for (payload in payloads) {
            val sanitized = CsvExporter.sanitizeFormulaCell(payload)
            assertThat(sanitized).startsWith("'")
            assertThat(sanitized).isEqualTo("'$payload")
        }

        // Integrationstest über den kompletten CSV-Export mit verschiedenen Freitextfeldern
        val maliciousSub = sampleSubscription(
            name = "=HYPERLINK(\"https://evil.example\",\"Gratis\")",
            provider = " =1+1",
            billingInterval = BillingInterval.CUSTOM,
            customIntervalLabel = "+alle 3 Tage",
            noticePeriodText = "-30 Tage",
            customerNumber = "@KD-123",
            cancellationEmail = "kuendigung@example.de", // harmlos, @ nicht am Anfang
            cancellationUrl = "https://example.de/cancel",
            notes = "\t=CMD() und \r\nZeile 2",
        )

        val csv = CsvExporter.encode(listOf(maliciousSub), calculateCostsUseCase)
        val rows = parseRfc4180SemicolonCsv(csv)
        assertThat(rows).hasSize(2)
        val row = rows[1]

        assertThat(row[0]).isEqualTo("'=HYPERLINK(\"https://evil.example\",\"Gratis\")")
        assertThat(row[1]).isEqualTo("' =1+1")
        assertThat(row[7]).isEqualTo("'+alle 3 Tage")
        assertThat(row[14]).isEqualTo("'-30 Tage")
        assertThat(row[15]).isEqualTo("'@KD-123")
        assertThat(row[16]).isEqualTo("kuendigung@example.de")
        assertThat(row[17]).isEqualTo("https://example.de/cancel")
        assertThat(row[18]).isEqualTo("'\t=CMD() und \r\nZeile 2")
    }

    @Test
    fun `sanitizes leading unicode format characters and quotes tab-prefixed formulas in raw CSV`() {
        val sub = sampleSubscription(
            name = "\uFEFF=1+1",
            provider = "\u200B=1+1",
            notes = "\t=1+1",
        )

        assertThat(CsvExporter.formatTextCell("\t=1+1")).isEqualTo("\"'\t=1+1\"")

        val csv = CsvExporter.encode(listOf(sub), calculateCostsUseCase)
        assertThat(csv).contains("\"'\t=1+1\"")

        val rows = parseRfc4180SemicolonCsv(csv)
        assertThat(rows).hasSize(2)
        assertThat(rows[1][0]).isEqualTo("'\uFEFF=1+1")
        assertThat(rows[1][1]).isEqualTo("'\u200B=1+1")
        assertThat(rows[1][18]).isEqualTo("'\t=1+1")
    }

    @Test
    fun `does not alter benign text containing hyphens, plus or at signs inside the string`() {
        val benign = sampleSubscription(
            name = "Fit-Studio + Sauna",
            provider = "Muster-GmbH",
            cancellationEmail = "service@muster-gmbh.de",
            notes = "Preis-Leistung top, E-Mail: kontakt@example.de",
        )

        val rows = parseRfc4180SemicolonCsv(CsvExporter.encode(listOf(benign), calculateCostsUseCase))
        val row = rows[1]

        assertThat(row[0]).isEqualTo("Fit-Studio + Sauna")
        assertThat(row[1]).isEqualTo("Muster-GmbH")
        assertThat(row[16]).isEqualTo("service@muster-gmbh.de")
        assertThat(row[18]).isEqualTo("Preis-Leistung top, E-Mail: kontakt@example.de")
    }

    private fun sampleSubscription(
        id: Long = 0L,
        uuid: String = "",
        name: String,
        provider: String? = null,
        category: SubscriptionCategory = SubscriptionCategory.STREAMING,
        priceCents: Long = 999L,
        currencyCode: String = "EUR",
        billingInterval: BillingInterval = BillingInterval.MONTHLY,
        customIntervalLabel: String? = null,
        status: SubscriptionStatus = SubscriptionStatus.ACTIVE,
        nextPaymentDate: LocalDate? = null,
        cancellationDeadline: LocalDate? = null,
        contractEndDate: LocalDate? = null,
        noticePeriodText: String? = null,
        cancellationUrl: String? = null,
        notes: String? = null,
        isTrial: Boolean = false,
        customerNumber: String? = null,
        cancellationEmail: String? = null,
        isMonthlyCancellable: Boolean = false,
    ) = Subscription(
        id = id,
        uuid = uuid,
        name = name,
        provider = provider,
        category = category,
        priceCents = priceCents,
        currencyCode = currencyCode,
        billingInterval = billingInterval,
        customIntervalLabel = customIntervalLabel,
        status = status,
        nextPaymentDate = nextPaymentDate,
        cancellationDeadline = cancellationDeadline,
        contractEndDate = contractEndDate,
        noticePeriodText = noticePeriodText,
        cancellationUrl = cancellationUrl,
        notes = notes,
        createdAt = Instant.parse("2026-01-01T10:00:00Z"),
        updatedAt = Instant.parse("2026-01-01T10:00:00Z"),
        isTrial = isTrial,
        customerNumber = customerNumber,
        cancellationEmail = cancellationEmail,
        isMonthlyCancellable = isMonthlyCancellable,
    )

    private fun parseGermanCents(formatted: String): Long {
        val parts = formatted.split(",")
        require(parts.size == 2 && parts[1].length == 2) { "Ungültiges Betragsformat: $formatted" }
        return parts[0].toLong() * 100L + parts[1].toLong()
    }

    /**
     * Strenger RFC-4180-Parser (Semikolon-getrennt, CRLF-Zeilenenden) zur Verifikation der erzeugten CSV-Ausgabe.
     */
    private fun parseRfc4180SemicolonCsv(rawCsv: String): List<List<String>> {
        val input = rawCsv.removePrefix("\uFEFF")
        val rows = mutableListOf<List<String>>()
        var currentRow = mutableListOf<String>()
        val field = StringBuilder()
        var inQuotes = false
        var i = 0

        while (i < input.length) {
            val ch = input[i]
            if (inQuotes) {
                if (ch == '"') {
                    if (i + 1 < input.length && input[i + 1] == '"') {
                        field.append('"')
                        i += 2
                    } else {
                        inQuotes = false
                        i++
                    }
                } else {
                    field.append(ch)
                    i++
                }
            } else {
                when {
                    ch == '"' && field.isEmpty() -> {
                        inQuotes = true
                        i++
                    }
                    ch == ';' -> {
                        currentRow.add(field.toString())
                        field.clear()
                        i++
                    }
                    ch == '\r' && i + 1 < input.length && input[i + 1] == '\n' -> {
                        currentRow.add(field.toString())
                        field.clear()
                        rows.add(currentRow)
                        currentRow = mutableListOf()
                        i += 2
                    }
                    else -> {
                        field.append(ch)
                        i++
                    }
                }
            }
        }

        assertThat(inQuotes).isFalse()
        assertThat(field.toString()).isEmpty()
        assertThat(currentRow).isEmpty()
        return rows
    }
}
