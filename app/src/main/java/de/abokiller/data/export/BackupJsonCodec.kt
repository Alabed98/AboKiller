package de.abokiller.data.export

import de.abokiller.domain.model.BillingInterval
import de.abokiller.domain.model.Subscription
import de.abokiller.domain.model.SubscriptionCategory
import de.abokiller.domain.model.SubscriptionStatus
import de.abokiller.domain.usecase.ValidateSubscriptionUseCase
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.format.DateTimeParseException
import java.util.UUID

/**
 * Reiner Kotlin-JSON-Codec für lokale AboCheck-Backups (0 `android.*`- & 0 `org.json`-Imports).
 * Arbeitet strikt fail-closed: ungültige Header, doppelte UUIDs, tiefe Verschachtelungen
 * oder fehlerhafte Einzeleinträge lehnen die gesamte Datei ab, ohne bestehende Daten zu berühren.
 */
object BackupJsonCodec {

    const val SCHEMA_VERSION: Int = 1
    const val APP_IDENTIFIER: String = "AboCheck"
    const val MAX_BACKUP_BYTES: Int = 2_097_152 // 2 MB
    const val MAX_SUBSCRIPTIONS: Int = 1_000
    const val MAX_JSON_DEPTH: Int = 16

    private val MIN_INSTANT: Instant = LocalDate.of(1970, 1, 1).atStartOfDay().toInstant(ZoneOffset.UTC)
    private val MAX_INSTANT: Instant = LocalDate.of(2100, 12, 31).atTime(23, 59, 59).toInstant(ZoneOffset.UTC)

    fun encode(
        subscriptions: List<Subscription>,
        exportedAt: Instant,
    ): String {
        val sb = StringBuilder(256 + subscriptions.size * 384)
        sb.append("{\n")
        sb.append("  \"schemaVersion\": ").append(SCHEMA_VERSION).append(",\n")
        sb.append("  \"app\": "); appendJsonString(sb, APP_IDENTIFIER); sb.append(",\n")
        sb.append("  \"exportedAt\": "); appendJsonString(sb, exportedAt.toString()); sb.append(",\n")
        sb.append("  \"subscriptions\": [")
        if (subscriptions.isNotEmpty()) {
            sb.append('\n')
            subscriptions.forEachIndexed { index, sub ->
                appendSubscriptionObject(sb, sub)
                if (index < subscriptions.lastIndex) sb.append(',')
                sb.append('\n')
            }
            sb.append("  ")
        }
        sb.append("]\n")
        sb.append("}\n")
        return sb.toString()
    }

    fun decode(
        rawJson: String,
        validateSubscriptionUseCase: ValidateSubscriptionUseCase,
    ): BackupParseResult {
        val cleaned = rawJson.removePrefix("\uFEFF")
        if (cleaned.isBlank()) {
            return BackupParseResult.Failure(BackupError.INVALID_FORMAT)
        }

        val root = try {
            StrictJsonParser(cleaned, MAX_JSON_DEPTH).parseRoot()
        } catch (_: JsonParseException) {
            return BackupParseResult.Failure(BackupError.INVALID_FORMAT)
        }

        val rootObject = root as? Map<*, *>
            ?: return BackupParseResult.Failure(BackupError.INVALID_FORMAT)

        val schemaVersionLong = rootObject["schemaVersion"] as? Long
            ?: return BackupParseResult.Failure(BackupError.INVALID_FORMAT)
        if (schemaVersionLong < Int.MIN_VALUE || schemaVersionLong > Int.MAX_VALUE) {
            return BackupParseResult.Failure(BackupError.UNSUPPORTED_VERSION)
        }
        val schemaVersion = schemaVersionLong.toInt()
        if (schemaVersion != SCHEMA_VERSION) {
            return BackupParseResult.Failure(BackupError.UNSUPPORTED_VERSION)
        }

        val appName = rootObject["app"] as? String
            ?: return BackupParseResult.Failure(BackupError.INVALID_FORMAT)
        if (appName != APP_IDENTIFIER) {
            return BackupParseResult.Failure(BackupError.INVALID_FORMAT)
        }

        val exportedAtRaw = rootObject["exportedAt"] as? String
            ?: return BackupParseResult.Failure(BackupError.INVALID_FORMAT)
        val exportedAt = parseValidatedInstant(exportedAtRaw)
            ?: return BackupParseResult.Failure(BackupError.INVALID_FORMAT)

        val rawSubscriptions = rootObject["subscriptions"] as? List<*>
            ?: return BackupParseResult.Failure(BackupError.INVALID_FORMAT)

        if (rawSubscriptions.isEmpty()) {
            return BackupParseResult.Failure(BackupError.EMPTY_FILE)
        }
        if (rawSubscriptions.size > MAX_SUBSCRIPTIONS) {
            return BackupParseResult.Failure(BackupError.FILE_TOO_LARGE)
        }

        val seenUuids = HashSet<String>(rawSubscriptions.size)
        val decodedSubscriptions = ArrayList<Subscription>(rawSubscriptions.size)

        for (item in rawSubscriptions) {
            val obj = item as? Map<*, *>
                ?: return BackupParseResult.Failure(BackupError.CORRUPTED_DATA)
            val parsed = parseSubscriptionEntry(obj, seenUuids, validateSubscriptionUseCase)
                ?: return BackupParseResult.Failure(BackupError.CORRUPTED_DATA)
            decodedSubscriptions.add(parsed)
        }

        return BackupParseResult.Success(
            BackupPayload(
                schemaVersion = schemaVersion,
                exportedAt = exportedAt,
                subscriptions = decodedSubscriptions,
            ),
        )
    }

    private fun parseSubscriptionEntry(
        obj: Map<*, *>,
        seenUuids: MutableSet<String>,
        validateSubscriptionUseCase: ValidateSubscriptionUseCase,
    ): Subscription? {
        val rawUuid = obj["uuid"] as? String ?: return null
        if (!isValidStrictUuid(rawUuid)) return null
        val normalizedUuid = rawUuid.lowercase()
        if (!seenUuids.add(normalizedUuid)) return null

        val name = obj["name"] as? String ?: return null
        val provider = optionalString(obj, "provider") ?: return null

        val categoryRaw = obj["category"] as? String ?: return null
        val category = SubscriptionCategory.entries.firstOrNull { it.dbValue == categoryRaw }
            ?: return null

        val priceCents = obj["priceCents"] as? Long ?: return null

        val currencyCode = obj["currencyCode"] as? String ?: return null
        if (currencyCode != Subscription.DEFAULT_CURRENCY_CODE) return null

        val intervalRaw = obj["billingInterval"] as? String ?: return null
        val billingInterval = BillingInterval.entries.firstOrNull { it.dbValue == intervalRaw }
            ?: return null

        val customIntervalLabel = optionalString(obj, "customIntervalLabel") ?: return null

        val statusRaw = obj["status"] as? String ?: return null
        val status = SubscriptionStatus.entries.firstOrNull { it.dbValue == statusRaw }
            ?: return null

        val startDate = optionalLocalDate(obj, "startDate") ?: return null
        val nextPaymentDate = optionalLocalDate(obj, "nextPaymentDate") ?: return null
        val cancellationDeadline = optionalLocalDate(obj, "cancellationDeadline") ?: return null
        val contractEndDate = optionalLocalDate(obj, "contractEndDate") ?: return null
        val noticePeriodText = optionalString(obj, "noticePeriodText") ?: return null

        val autoRenew = obj["autoRenew"] as? Boolean ?: return null

        val reminderDaysRaw = obj["reminderDaysBefore"] as? List<*> ?: return null
        val reminderDays = ArrayList<Int>(reminderDaysRaw.size)
        for (entry in reminderDaysRaw) {
            val dayLong = entry as? Long ?: return null
            if (dayLong < Int.MIN_VALUE || dayLong > Int.MAX_VALUE) return null
            reminderDays.add(dayLong.toInt())
        }

        val reminderHour = optionalInt(obj, "reminderHour") ?: return null
        val reminderMinute = optionalInt(obj, "reminderMinute") ?: return null

        val cancellationUrl = optionalString(obj, "cancellationUrl") ?: return null
        val notes = optionalString(obj, "notes") ?: return null

        val createdAtRaw = obj["createdAt"] as? String ?: return null
        val createdAt = parseValidatedInstant(createdAtRaw) ?: return null

        val updatedAtRaw = obj["updatedAt"] as? String ?: return null
        val updatedAt = parseValidatedInstant(updatedAtRaw) ?: return null

        val statusChangedAt = optionalInstant(obj, "statusChangedAt") ?: return null

        val isTrial = if (obj.containsKey("isTrial")) {
            obj["isTrial"] as? Boolean ?: return null
        } else {
            false
        }
        val customerNumber = optionalString(obj, "customerNumber") ?: return null
        val cancellationEmail = optionalString(obj, "cancellationEmail") ?: return null
        val isMonthlyCancellable = if (obj.containsKey("isMonthlyCancellable")) {
            obj["isMonthlyCancellable"] as? Boolean ?: return null
        } else {
            false
        }

        val candidate = Subscription(
            id = 0L,
            uuid = normalizedUuid,
            name = name,
            provider = provider.value,
            category = category,
            priceCents = priceCents,
            currencyCode = currencyCode,
            billingInterval = billingInterval,
            customIntervalLabel = customIntervalLabel.value,
            status = status,
            startDate = startDate.value,
            nextPaymentDate = nextPaymentDate.value,
            cancellationDeadline = cancellationDeadline.value,
            contractEndDate = contractEndDate.value,
            noticePeriodText = noticePeriodText.value,
            autoRenew = autoRenew,
            reminderDaysBefore = reminderDays,
            reminderHour = reminderHour.value,
            reminderMinute = reminderMinute.value,
            cancellationUrl = cancellationUrl.value,
            notes = notes.value,
            createdAt = createdAt,
            updatedAt = updatedAt,
            statusChangedAt = statusChangedAt.value,
            isTrial = isTrial,
            customerNumber = customerNumber.value,
            cancellationEmail = cancellationEmail.value,
            isMonthlyCancellable = isMonthlyCancellable,
        )

        if (!validateSubscriptionUseCase(candidate).isValid) {
            return null
        }

        return validateSubscriptionUseCase.sanitize(candidate)
    }

    private fun isValidStrictUuid(raw: String): Boolean {
        if (raw.length != 36) return false
        if (raw.any { Character.isISOControl(it) || it.isWhitespace() }) return false
        return try {
            UUID.fromString(raw).toString().equals(raw, ignoreCase = true)
        } catch (_: IllegalArgumentException) {
            false
        }
    }

    private fun parseValidatedInstant(raw: String): Instant? {
        if (raw.any { Character.isISOControl(it) }) return null
        val instant = try {
            Instant.parse(raw)
        } catch (_: DateTimeParseException) {
            return null
        }
        return if (instant.isBefore(MIN_INSTANT) || instant.isAfter(MAX_INSTANT)) null else instant
    }

    private data class NullableBox<T>(val value: T?)

    private fun optionalString(obj: Map<*, *>, key: String): NullableBox<String>? {
        if (!obj.containsKey(key) || obj[key] == null) return NullableBox(null)
        val value = obj[key] as? String ?: return null
        return NullableBox(value)
    }

    private fun optionalInt(obj: Map<*, *>, key: String): NullableBox<Int>? {
        if (!obj.containsKey(key) || obj[key] == null) return NullableBox(null)
        val longVal = obj[key] as? Long ?: return null
        if (longVal < Int.MIN_VALUE || longVal > Int.MAX_VALUE) return null
        return NullableBox(longVal.toInt())
    }

    private fun optionalLocalDate(obj: Map<*, *>, key: String): NullableBox<LocalDate>? {
        if (!obj.containsKey(key) || obj[key] == null) return NullableBox(null)
        val raw = obj[key] as? String ?: return null
        if (raw.any { Character.isISOControl(it) }) return null
        val date = try {
            LocalDate.parse(raw)
        } catch (_: DateTimeParseException) {
            return null
        }
        return NullableBox(date)
    }

    private fun optionalInstant(obj: Map<*, *>, key: String): NullableBox<Instant>? {
        if (!obj.containsKey(key) || obj[key] == null) return NullableBox(null)
        val raw = obj[key] as? String ?: return null
        val instant = parseValidatedInstant(raw) ?: return null
        return NullableBox(instant)
    }

    private fun appendSubscriptionObject(sb: StringBuilder, sub: Subscription) {
        sb.append("    {\n")
        appendFieldString(sb, "uuid", sub.uuid, trailingComma = true)
        appendFieldString(sb, "name", sub.name, trailingComma = true)
        appendFieldNullableString(sb, "provider", sub.provider, trailingComma = true)
        appendFieldString(sb, "category", sub.category.dbValue, trailingComma = true)
        appendFieldLong(sb, "priceCents", sub.priceCents, trailingComma = true)
        appendFieldString(sb, "currencyCode", sub.currencyCode, trailingComma = true)
        appendFieldString(sb, "billingInterval", sub.billingInterval.dbValue, trailingComma = true)
        appendFieldNullableString(sb, "customIntervalLabel", sub.customIntervalLabel, trailingComma = true)
        appendFieldString(sb, "status", sub.status.dbValue, trailingComma = true)
        appendFieldNullableString(sb, "startDate", sub.startDate?.toString(), trailingComma = true)
        appendFieldNullableString(sb, "nextPaymentDate", sub.nextPaymentDate?.toString(), trailingComma = true)
        appendFieldNullableString(sb, "cancellationDeadline", sub.cancellationDeadline?.toString(), trailingComma = true)
        appendFieldNullableString(sb, "contractEndDate", sub.contractEndDate?.toString(), trailingComma = true)
        appendFieldNullableString(sb, "noticePeriodText", sub.noticePeriodText, trailingComma = true)
        appendFieldBoolean(sb, "autoRenew", sub.autoRenew, trailingComma = true)
        sb.append("      \"reminderDaysBefore\": [")
        sub.reminderDaysBefore.forEachIndexed { i, day ->
            if (i > 0) sb.append(", ")
            sb.append(day)
        }
        sb.append("],\n")
        appendFieldNullableInt(sb, "reminderHour", sub.reminderHour, trailingComma = true)
        appendFieldNullableInt(sb, "reminderMinute", sub.reminderMinute, trailingComma = true)
        appendFieldNullableString(sb, "cancellationUrl", sub.cancellationUrl, trailingComma = true)
        appendFieldNullableString(sb, "notes", sub.notes, trailingComma = true)
        appendFieldString(sb, "createdAt", sub.createdAt.toString(), trailingComma = true)
        appendFieldString(sb, "updatedAt", sub.updatedAt.toString(), trailingComma = true)
        appendFieldNullableString(sb, "statusChangedAt", sub.statusChangedAt?.toString(), trailingComma = true)
        appendFieldBoolean(sb, "isTrial", sub.isTrial, trailingComma = true)
        appendFieldNullableString(sb, "customerNumber", sub.customerNumber, trailingComma = true)
        appendFieldNullableString(sb, "cancellationEmail", sub.cancellationEmail, trailingComma = true)
        appendFieldBoolean(sb, "isMonthlyCancellable", sub.isMonthlyCancellable, trailingComma = false)
        sb.append("    }")
    }

    private fun appendFieldString(sb: StringBuilder, key: String, value: String, trailingComma: Boolean) {
        sb.append("      \"").append(key).append("\": ")
        appendJsonString(sb, value)
        if (trailingComma) sb.append(',')
        sb.append('\n')
    }

    private fun appendFieldNullableString(sb: StringBuilder, key: String, value: String?, trailingComma: Boolean) {
        sb.append("      \"").append(key).append("\": ")
        if (value == null) sb.append("null") else appendJsonString(sb, value)
        if (trailingComma) sb.append(',')
        sb.append('\n')
    }

    private fun appendFieldLong(sb: StringBuilder, key: String, value: Long, trailingComma: Boolean) {
        sb.append("      \"").append(key).append("\": ").append(value)
        if (trailingComma) sb.append(',')
        sb.append('\n')
    }

    private fun appendFieldNullableInt(sb: StringBuilder, key: String, value: Int?, trailingComma: Boolean) {
        sb.append("      \"").append(key).append("\": ").append(value?.toString() ?: "null")
        if (trailingComma) sb.append(',')
        sb.append('\n')
    }

    private fun appendFieldBoolean(sb: StringBuilder, key: String, value: Boolean, trailingComma: Boolean) {
        sb.append("      \"").append(key).append("\": ").append(value)
        if (trailingComma) sb.append(',')
        sb.append('\n')
    }

    private fun appendJsonString(sb: StringBuilder, value: String) {
        sb.append('"')
        for (ch in value) {
            when (ch) {
                '"' -> sb.append("\\\"")
                '\\' -> sb.append("\\\\")
                '\b' -> sb.append("\\b")
                '\u000C' -> sb.append("\\f")
                '\n' -> sb.append("\\n")
                '\r' -> sb.append("\\r")
                '\t' -> sb.append("\\t")
                else -> {
                    if (ch.code < 0x20 || ch == '\u007F') {
                        sb.append("\\u")
                        sb.append(ch.code.toString(16).padStart(4, '0'))
                    } else {
                        sb.append(ch)
                    }
                }
            }
        }
        sb.append('"')
    }

    private class JsonParseException(message: String) : IllegalArgumentException(message)

    /**
     * Strenger RFC-8259-JSON-Parser mit harter Tiefenbegrenzung (Schutz gegen StackOverflow-DoS).
     */
    private class StrictJsonParser(
        private val input: String,
        private val maxDepth: Int,
    ) {
        private var pos: Int = 0

        fun parseRoot(): Any? {
            skipWhitespace()
            val value = parseValue(depth = 0)
            skipWhitespace()
            if (pos != input.length) {
                throw JsonParseException("Unerwartete Zeichen nach JSON-Ende")
            }
            return value
        }

        private fun parseValue(depth: Int): Any? {
            skipWhitespace()
            val ch = peek() ?: throw JsonParseException("Unerwartetes Ende")
            return when {
                ch == '{' -> parseObject(depth + 1)
                ch == '[' -> parseArray(depth + 1)
                ch == '"' -> parseString()
                ch == '-' || ch in '0'..'9' -> parseNumber()
                input.startsWith("true", pos) -> {
                    pos += 4
                    true
                }
                input.startsWith("false", pos) -> {
                    pos += 5
                    false
                }
                input.startsWith("null", pos) -> {
                    pos += 4
                    null
                }
                else -> throw JsonParseException("Ungültiges Token")
            }
        }

        private fun parseObject(depth: Int): Map<String, Any?> {
            if (depth > maxDepth) throw JsonParseException("Maximale Verschachtelungstiefe überschritten")
            pos++ // '{'
            val map = LinkedHashMap<String, Any?>()
            skipWhitespace()
            if (peek() == '}') {
                pos++
                return map
            }
            while (pos < input.length) {
                skipWhitespace()
                if (peek() != '"') throw JsonParseException("String-Schlüssel erwartet")
                val key = parseString()
                skipWhitespace()
                if (peek() != ':') throw JsonParseException("Doppelpunkt erwartet")
                pos++
                val value = parseValue(depth)
                map[key] = value
                skipWhitespace()
                when (peek()) {
                    ',' -> pos++
                    '}' -> {
                        pos++
                        return map
                    }
                    else -> throw JsonParseException("Komma oder schließende Klammer erwartet")
                }
            }
            throw JsonParseException("Unvollständiges Objekt")
        }

        private fun parseArray(depth: Int): List<Any?> {
            if (depth > maxDepth) throw JsonParseException("Maximale Verschachtelungstiefe überschritten")
            pos++ // '['
            val list = ArrayList<Any?>()
            skipWhitespace()
            if (peek() == ']') {
                pos++
                return list
            }
            while (pos < input.length) {
                list.add(parseValue(depth))
                skipWhitespace()
                when (peek()) {
                    ',' -> pos++
                    ']' -> {
                        pos++
                        return list
                    }
                    else -> throw JsonParseException("Komma oder schließende eckige Klammer erwartet")
                }
            }
            throw JsonParseException("Unvollständiges Array")
        }

        private fun parseString(): String {
            pos++ // '"'
            val sb = StringBuilder()
            while (pos < input.length) {
                val ch = input[pos++]
                when (ch) {
                    '"' -> return sb.toString()
                    '\\' -> {
                        if (pos >= input.length) throw JsonParseException("Unvollständige Escape-Sequenz")
                        when (val esc = input[pos++]) {
                            '"' -> sb.append('"')
                            '\\' -> sb.append('\\')
                            '/' -> sb.append('/')
                            'b' -> sb.append('\b')
                            'f' -> sb.append('\u000C')
                            'n' -> sb.append('\n')
                            'r' -> sb.append('\r')
                            't' -> sb.append('\t')
                            'u' -> {
                                if (pos + 4 > input.length) {
                                    throw JsonParseException("Unvollständige Unicode-Sequenz")
                                }
                                val hex = input.substring(pos, pos + 4)
                                val code = hex.toIntOrNull(16)
                                    ?: throw JsonParseException("Ungültiger Hex-Code")
                                sb.append(code.toChar())
                                pos += 4
                            }
                            else -> throw JsonParseException("Ungültige Escape-Sequenz")
                        }
                    }
                    else -> {
                        if (ch.code < 0x20) throw JsonParseException("Unescapetes Steuerzeichen")
                        sb.append(ch)
                    }
                }
            }
            throw JsonParseException("Unbeendeter String")
        }

        private fun parseNumber(): Number {
            val start = pos
            if (peek() == '-') pos++
            if (pos >= input.length || input[pos] !in '0'..'9') {
                throw JsonParseException("Ziffer erwartet")
            }
            if (input[pos] == '0') {
                pos++
            } else {
                while (pos < input.length && input[pos] in '0'..'9') pos++
            }
            var isFloat = false
            if (peek() == '.') {
                isFloat = true
                pos++
                if (pos >= input.length || input[pos] !in '0'..'9') {
                    throw JsonParseException("Nachkommaziffer erwartet")
                }
                while (pos < input.length && input[pos] in '0'..'9') pos++
            }
            if (peek() == 'e' || peek() == 'E') {
                isFloat = true
                pos++
                if (peek() == '+' || peek() == '-') pos++
                if (pos >= input.length || input[pos] !in '0'..'9') {
                    throw JsonParseException("Exponent erwartet")
                }
                while (pos < input.length && input[pos] in '0'..'9') pos++
            }
            val token = input.substring(start, pos)
            return if (isFloat) {
                token.toDoubleOrNull() ?: throw JsonParseException("Ungültige Fließkommazahl")
            } else {
                token.toLongOrNull() ?: throw JsonParseException("Ungültige Ganzzahl")
            }
        }

        private fun skipWhitespace() {
            while (pos < input.length && input[pos] in " \t\r\n") {
                pos++
            }
        }

        private fun peek(): Char? = if (pos < input.length) input[pos] else null
    }
}
