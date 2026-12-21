package doug.financetracker.ui.screens.addtransaction

/** Availability comes before locale preference. Scheduled packs must not be requested again. */
internal sealed interface OfflineSpanish {
    data class Ready(val tag: String) : OfflineSpanish
    data class Download(val tag: String) : OfflineSpanish
    data object Pending : OfflineSpanish
    data object Missing : OfflineSpanish

    companion object {
        private val preferred = listOf("es-co", "es-419", "es-us", "es-mx", "es", "es-es")

        private fun select(tags: List<String>) = tags.asSequence()
            .map { it.replace('_', '-') }
            .filter { it.substringBefore('-').equals("es", ignoreCase = true) }
            .minByOrNull { preferred.indexOf(it.lowercase()).takeIf { index -> index >= 0 } ?: Int.MAX_VALUE }

        fun resolve(installed: List<String>, pending: List<String>, available: List<String>): OfflineSpanish {
            select(installed)?.let { return Ready(it) }
            if (select(pending) != null) return Pending
            select(available)?.let { return Download(it) }
            return Missing
        }
    }
}
