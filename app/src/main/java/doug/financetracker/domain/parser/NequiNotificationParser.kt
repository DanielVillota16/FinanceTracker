package doug.financetracker.domain.parser

/** Use the package as attribution even when the title omits the bank name. */
class NequiNotificationParser : NotificationParser {
    override val institution = "Nequi"
    override fun matchesPackage(packageName: String) = packageName == PACKAGE
    override fun canHandle(raw: String) = parse(raw) != null

    private val sent = Regex(
        """^env[ií]o de plata exitoso\s+te contamos que el env[ií]o de plata por\s+\$\s*([\d.,]+)\s+fue (?:exitoso\b|ex(?:i(?:t(?:o(?:s)?)?)?)?(?:…|\.{3})$)""",
        RegexOption.IGNORE_CASE
    )
    private val received = Regex(
        """^te enviaron plata por bre[-‑]b\s+te enviaron\s+\$\s*(\d+(?:[.,]\d+)*)(?:\.(?=\s|$)|$)""",
        RegexOption.IGNORE_CASE
    )

    override fun parse(raw: String): ParsedTransaction? {
        val text = raw.trim().replace(Regex("""\s+"""), " ")
        val outgoing = sent.find(text)
        val movement = outgoing ?: received.find(text)
        if (movement != null) {
            val amount = CopAmountParser.parse(movement.groupValues[1])?.takeIf { it > 0 } ?: return null
            val account = AccountHint(lastDigits = "", label = institution)
            val incoming = outgoing == null
            val warnings = mutableListOf<String>()
            val timestamp = ParserUtils.extractTimestamp(raw, warnings)
            // Neither alert identifies the other account. An own-account transfer
            // can still be paired with the other bank's evidence during review.
            return ParsedTransaction(
                amountPesos = amount,
                direction = if (incoming) Direction.INCOMING else Direction.OUTGOING,
                transactionKind = if (incoming) TransactionKind.INCOME else TransactionKind.UNKNOWN,
                possibleKinds = listOf(
                    if (incoming) TransactionKind.INCOME else TransactionKind.EXPENSE,
                    TransactionKind.TRANSFER
                ),
                institution = institution,
                sourceAccountHint = if (incoming) null else account,
                destinationAccountHint = if (incoming) account else null,
                counterparty = null,
                timestampMillis = timestamp,
                reference = null,
                confidence = Confidence.MEDIUM,
                warnings = warnings
            )
        }
        return NequiParser().parse("NEQUI: $raw")?.takeIf {
            it.direction != null && (it.amountPesos ?: 0) > 0
        }
    }

    companion object {
        const val PACKAGE = "com.nequi.MobileApp"
    }
}
