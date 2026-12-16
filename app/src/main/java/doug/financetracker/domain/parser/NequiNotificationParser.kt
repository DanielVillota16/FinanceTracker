package doug.financetracker.domain.parser

/** Use the package as attribution even when the title omits the bank name. */
class NequiNotificationParser : NotificationParser {
    override val institution = "Nequi"
    override fun matchesPackage(packageName: String) = packageName == PACKAGE
    override fun canHandle(raw: String) = parse(raw) != null

    override fun parse(raw: String): ParsedTransaction? =
        NequiParser().parse("NEQUI: $raw")?.takeIf {
            it.direction != null && (it.amountPesos ?: 0) > 0
        }

    companion object {
        const val PACKAGE = "com.nequi.MobileApp"
    }
}
