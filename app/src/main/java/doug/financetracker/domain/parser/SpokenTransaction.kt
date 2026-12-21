package doug.financetracker.domain.parser

import doug.financetracker.domain.model.Account
import doug.financetracker.domain.model.Tag
import doug.financetracker.domain.model.TransactionType
import java.text.Normalizer

/** Editable suggestions only. No implicit accounts, new categories or writes. */
data class SpokenTransaction(
    val amount: Long?,
    val type: TransactionType,
    val source: Long?,
    val destination: Long?,
    val counterparty: String,
    val category: Long?,
    val daysAgo: Int,
    val description: String = ""
)

object SpanishVoiceParser {
    private fun normalize(text: String) = Normalizer.normalize(text.lowercase(), Normalizer.Form.NFD)
        .replace(Regex("""\p{M}+"""), "")

    private val small = listOf(
        "cero","uno","dos","tres","cuatro","cinco","seis","siete","ocho","nueve",
        "diez","once","doce","trece","catorce","quince","dieciseis","diecisiete",
        "dieciocho","diecinueve","veinte","veintiuno","veintidos","veintitres",
        "veinticuatro","veinticinco","veintiseis","veintisiete","veintiocho","veintinueve"
    ).withIndex().associate { it.value to it.index } + mapOf(
        "un" to 1, "una" to 1, "veintiun" to 21, "treinta" to 30, "cuarenta" to 40,
        "cincuenta" to 50, "sesenta" to 60, "setenta" to 70, "ochenta" to 80,
        "noventa" to 90, "cien" to 100, "ciento" to 100, "doscientos" to 200,
        "trescientos" to 300, "cuatrocientos" to 400, "quinientos" to 500,
        "seiscientos" to 600, "setecientos" to 700, "ochocientos" to 800,
        "novecientos" to 900, "doscientas" to 200, "trescientas" to 300,
        "cuatrocientas" to 400, "quinientas" to 500, "seiscientas" to 600,
        "setecientas" to 700, "ochocientas" to 800, "novecientas" to 900
    )
    private val thousands = setOf("mil", "luca", "lucas", "luka", "lukas")
    private val millions = setOf("millon", "millones")
    private val one = setOf("un", "una", "uno")
    private val units = thousands + millions + "pesos"
    // Speech services can use spaces (including thin or non-breaking spaces)
    // between thousands. Validate the whole run before removing separators.
    private val wholePesos = Regex("""[0-9]+|[0-9]{1,3}(?: [0-9]{3})+|[0-9]{1,3}(?:[.,][0-9]{3})+""")
    private val token = Regex("""[a-z]+[0-9]+[a-z0-9]*|\d+(?:[., ]\d+)*|[a-z]+""")

    private fun amount(text: String): Long? {
        val words = token.findAll(text).map { it.value }.toList()
        val amounts = mutableListOf<Long>()
        var i = 0
        while (i < words.size) {
            val first = words[i]
            if (first in one && words.getOrNull(i + 1) !in units) {
                i++
                continue
            }
            var total = 0L
            var group = 0L
            val start = i
            var lastScale = Long.MAX_VALUE
            var previous = 0L
            while (i < words.size) {
                val word = words[i]
                val next = words.getOrNull(i + 1)
                when {
                    word == "y" && next == "medio" && lastScale == 1_000_000L && group == 0L -> {
                        total += 500_000
                        i += 2
                        break
                    }
                    word == "y" && previous in 30..90 && (small[next] ?: 0) in 1..9 -> Unit
                    word in thousands || word in millions -> {
                        val scale = if (word in millions) 1_000_000L else 1000L
                        if (scale >= lastScale || group > 999_999L) return null
                        if (group == 0L && word != "mil") return null
                        total += group.coerceAtLeast(1) * scale
                        lastScale = scale
                        group = 0
                        previous = 0
                    }
                    word in small || word.first().isDigit() -> {
                        if (word in one && (group > 0 || total > 0) &&
                            words.getOrNull(i - 1) != "y") break
                        val n = small[word]?.toLong() ?: when {
                            wholePesos.matches(word) ->
                                word.filter(Char::isDigit).toLongOrNull() ?: return null
                            next in millions && word.matches(Regex("""\d{1,3}[.,]\d{1,2}""")) -> {
                                if (group != 0L || total != 0L) return null
                                total = word.replace(',', '.').toBigDecimal().movePointRight(6).longValueExact()
                                lastScale = 1_000_000L
                                i += 2
                                continue
                            }
                            else -> return null
                        }
                        if (n == 0L || n > 999_999_999_999 || (previous != 0L &&
                            !(previous in 100..900 && n < 100 || previous in 30..90 && n < 10))) return null
                        group += n
                        previous = n
                    }
                    else -> break
                }
                i++
            }
            if (i == start) i++ else {
                if (group >= lastScale || amounts.isNotEmpty()) return null
                amounts += total + group
            }
        }
        return amounts.singleOrNull()?.takeIf { it > 0 }
    }

    private const val food = "almuerzo|almorzar|cena|desayuno|cafe|restaurante|comida|pizza|arepas?"
    private val categories = listOf(
        "comida|alimentacion|restaurantes|food|comidas" to food,
        "transporte|transport|movilidad" to "uber|didi|taxi|bus|transporte|gasolina|cabify",
        "mercado|supermercado|groceries" to "mercado|supermercado",
        "salario|sueldo|nomina|salary" to "sueldo|salario|nomina",
        "arriendo|alquiler|rent" to "arriendo|alquiler",
        "salud|health" to "farmacia|medicamentos|consulta medica"
    )
    private fun String.has(pattern: String) = Regex("\\b(?:" + pattern + ")\\b").containsMatchIn(this)

    fun parse(raw: String, accounts: List<Account>, tags: List<Tag>): SpokenTransaction {
        val phrase = raw.trim().take(500).replace(Regex("""[\s\p{Zs}]+"""), " ")
        val text = normalize(phrase)
        val owned = accounts.filter { it.isOwnedByUser }
        fun resolve(fragment: String): Account? {
            val names = owned.filter { fragment.has(Regex.escape(normalize(it.name))) }
            val matches = names.ifEmpty {
                owned.filter {
                    it.institution.isNotBlank() && fragment.has(Regex.escape(normalize(it.institution))) ||
                        it.accountType == "CASH" && fragment.has("efectivo|cash|billete") ||
                        it.institution.equals("Bancolombia", true) && fragment.has("banco colombia") ||
                        it.institution.equals("Nequi", true) && fragment.has("neki|neky")
                }
            }
            return matches.singleOrNull()
        }
        val route = Regex("""\b(?:de|desde)\s+(.+?)\s+(?:a|hacia|para)\s+(.+)""").find(text)
        val from = route?.let { resolve(it.groupValues[1]) }
        val to = route?.let { resolve(it.groupValues[2]) }
        val transfer = text.has("pase|movi|traslade|transferi|transferencia|envie|mande")
        val income = text.has("me (?:llego|llegaron|pagaron|consignaron|depositaron|enviaron|transfirieron)|recibi|ingreso|cobre|gane")
        val type = when {
            income -> TransactionType.INCOME
            transfer && route != null && (to != null || text.has("pase|movi|traslade")) -> TransactionType.TRANSFER
            else -> TransactionType.EXPENSE
        }
        val account = resolve(text)
        val direct = tags.filter { text.has(Regex.escape(normalize(it.name))) }
        val category = direct.ifEmpty {
            tags.filter { tag -> categories.any { (names, cues) ->
                normalize(tag.name) in names.split('|') && text.has(cues)
            } }
        }.singleOrNull()
        val parties = Regex("""\b(?:en|a|de|para)\s+(.+?)(?=\s+(?:en|con|por|ayer|hoy|anteayer|desde|para|a|pague|usando|categoria)\b|[,;.]|$)""")
            .findAll(text).map { it.groups[1]!!.range }.filter { range ->
                val value = text.substring(range)
                resolve(value) == null && !value.has("pesos|efectivo|sueldo|salario|nomina|mi cuenta") &&
                    value.first().isLetter() && value.substringBefore(' ') !in small.keys - "un" - "una"
            }.lastOrNull()
        val party = if (type == TransactionType.TRANSFER || parties == null || text.length != phrase.length) ""
            else phrase.substring(parties).replace(Regex("""(?i)^(un|una)\s+"""), "").trim()
        // An item such as “una arepa” describes the purchase, not the merchant.
        val isFoodItem = parties != null && text.substring(parties).matches(Regex("(?:un|una) (?:" + food + ")"))
        return SpokenTransaction(
            amount = amount(text),
            type = type,
            source = when (type) {
                TransactionType.TRANSFER -> from?.id
                TransactionType.INCOME -> null
                else -> account?.id
            },
            destination = when (type) {
                TransactionType.TRANSFER -> to?.id?.takeIf { it != from?.id }
                TransactionType.INCOME -> account?.id
                else -> null
            },
            counterparty = if (isFoodItem) "" else party,
            description = if (isFoodItem) party else "",
            category = category?.id,
            daysAgo = when {
                text.has("anteayer|antier") -> 2
                text.has("ayer") -> 1
                else -> 0
            }
        )
    }
}
