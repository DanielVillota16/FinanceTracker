package doug.financetracker.domain.parser

import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/** Shared deterministic helpers for the institution parsers. Internal — not public API. */
internal object ParserUtils {

    private val ZONE: ZoneId get() = ZoneId.systemDefault()

    private fun strict(pattern: String) = DateTimeFormatter.ofPattern(pattern)
        .withResolverStyle(java.time.format.ResolverStyle.STRICT)

    private val DATE_TIME_FORMATS = listOf(
        strict("uuuu-MM-dd HH:mm"),
        strict("uuuu-MM-dd HH:mm:ss"),
        strict("dd/MM/uuuu HH:mm"),
        strict("dd-MM-uuuu HH:mm"),
        strict("dd-MM-uuuu HH:mm:ss"),
        strict("dd/MM/uuuu HH:mm:ss")
    )
    private val DATE_FORMATS = listOf(
        strict("uuuu-MM-dd"),
        strict("dd/MM/uuuu"),
        strict("dd-MM-uuuu")
    )

    // Matches "2026-05-22 08:30", "21/09/2026 08:27", "21/09/2026 a las 08:27",
    // "21-09-2026 08:27", and short-year "22/09/26 a las 16:33",
    // with optional seconds. Four-digit years are tried before two-digit ones.
    private val DATE_TIME_RX =
        Regex(
            """(\d{4}-\d{2}-\d{2}|\d{2}[/-]\d{2}[/-]\d{4}|\d{2}[/-]\d{2}[/-]\d{2})(?:\s+a\s+las)?\s+(\d{2}:\d{2}(?::\d{2})?)""",
            RegexOption.IGNORE_CASE
        )
    private val DATE_RX =
        Regex("""(\d{4}-\d{2}-\d{2}|\d{2}[/-]\d{2}[/-]\d{4}|\d{2}[/-]\d{2}[/-]\d{2})""")

    private val SHORT_DATE_RX = Regex("""^(\d{2})[/-](\d{2})[/-](\d{2})$""")

    /** Masked account suffix like "*8494", "*0757", or longer "*3002503463". */
    private val ACCOUNT_SUFFIX_RX = Regex("""\*(\d{3,})""")

    /**
     * Two-digit years are bank shorthand for the contemporary century
     * (22/09/26 → 2026-09-22). Alerts are always near-present, so 2000+yy
     * is deterministic and documented here rather than guessed per message.
     */
    private fun parseShortDateTime(datePart: String, timePart: String): Long? {
        val dateMatch = SHORT_DATE_RX.matchEntire(datePart) ?: return null
        return try {
            val time = timePart.split(":")
            LocalDateTime.of(
                2000 + dateMatch.groupValues[3].toInt(),
                dateMatch.groupValues[2].toInt(),
                dateMatch.groupValues[1].toInt(),
                time[0].toInt(),
                time[1].toInt(),
                if (time.size > 2) time[2].toInt() else 0
            ).atZone(ZONE).toInstant().toEpochMilli()
        } catch (_: Exception) {
            null
        }
    }

    private fun parseShortDate(datePart: String): Long? {
        val dateMatch = SHORT_DATE_RX.matchEntire(datePart) ?: return null
        return try {
            LocalDate.of(
                2000 + dateMatch.groupValues[3].toInt(),
                dateMatch.groupValues[2].toInt(),
                dateMatch.groupValues[1].toInt()
            ).atStartOfDay(ZONE).toInstant().toEpochMilli()
        } catch (_: Exception) {
            null
        }
    }

    /** First parseable timestamp in the message, or null. */
    fun extractTimestamp(raw: String, warnings: MutableList<String>): Long? {
        val dateTimeMatch = DATE_TIME_RX.find(raw)
        if (dateTimeMatch != null) {
            val datePart = dateTimeMatch.groupValues[1]
            val timePart = dateTimeMatch.groupValues[2]
            if (SHORT_DATE_RX.matches(datePart)) {
                parseShortDateTime(datePart, timePart)?.let { return it }
                // Matched the shape but unparseable — fall through to date-only.
            } else {
                val text = "$datePart $timePart"
                for (fmt in DATE_TIME_FORMATS) {
                    try {
                        return LocalDateTime.parse(text, fmt).atZone(ZONE)
                            .toInstant().toEpochMilli()
                    } catch (_: Exception) {
                        continue
                    }
                }
                // Matched the shape but no format parsed — fall through to date-only.
            }
        }
        val dateMatch = DATE_RX.find(raw)
        if (dateMatch != null) {
            val text = dateMatch.value.trim()
            if (SHORT_DATE_RX.matches(text)) {
                parseShortDate(text)?.let {
                    warnings += "Message has a date but no time; using start of day."
                    return it
                }
            } else {
                for (fmt in DATE_FORMATS) {
                    try {
                        return LocalDate.parse(text, fmt).atStartOfDay(ZONE)
                            .toInstant().toEpochMilli().also {
                                warnings += "Message has a date but no time; using start of day."
                            }
                    } catch (_: Exception) {
                        continue
                    }
                }
            }
        }
        warnings += "No parseable date/time in message; ingestion time will be used."
        return null
    }

    fun extractAccountHint(raw: String): AccountHint? {
        val match = ACCOUNT_SUFFIX_RX.find(raw) ?: return null
        return AccountHint(lastDigits = match.groupValues[1])
    }

    fun extractAllAccountHints(raw: String): List<AccountHint> =
        ACCOUNT_SUFFIX_RX.findAll(raw)
            .map { AccountHint(lastDigits = it.groupValues[1]) }
            .toList()

    fun cleanCounterparty(raw: String?): String? {
        if (raw == null) return null
        val clean = raw.trim().replace(Regex("""\s+"""), " ")
            .trimEnd('.', ',', ';', ':')
            .trim()
        return clean.ifEmpty { null }
    }

    /** First "$"-style amount candidate near the match, normalized to pesos. */
    fun extractAmount(around: String): Long? {
        val match = Regex("""\$?\s*([\d.,]+)""").find(around) ?: return null
        return CopAmountParser.parse(match.groupValues[1])
    }
}
