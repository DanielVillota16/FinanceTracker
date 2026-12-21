package doug.financetracker.parser

import doug.financetracker.domain.model.Account
import doug.financetracker.domain.model.Tag
import doug.financetracker.domain.model.TransactionType
import doug.financetracker.domain.parser.SpanishVoiceParser
import org.junit.Assert.*
import org.junit.Test

class SpanishVoiceParserTest {
    private val accounts = Account.defaults().mapIndexed { i, a -> a.copy(id = i + 1L) }
    private val tags = listOf(Tag(11, "Comida"), Tag(12, "Transporte"), Tag(13, "Salario"))
    private fun parse(text: String) = SpanishVoiceParser.parse(text, accounts, tags)

    @Test fun arepaWithSpaceGroupedAmount() {
        val draft = parse("me gasté 15 000 en una arepa")
        assertEquals(15_000L, draft.amount)
        assertEquals(TransactionType.EXPENSE, draft.type)
        assertNull(draft.source)
        assertEquals(11L, draft.category)
        assertEquals("arepa", draft.description)
        assertEquals("", draft.counterparty)
    }

    @Test fun equivalentTranscriptions() {
        for (value in listOf("15 000", "15\u00a0000", "15\u202f000", "15\u2009000", "15  000",
            "15.000", "15,000", "15000", "15 mil", "quince mil")) {
            assertEquals(value, 15_000L, parse("Me gasté " + value + " en una arepa.").amount)
        }
    }

    @Test fun multipleThousandsGroups() {
        assertEquals(1_250_500L, parse("Recibí $1 250 500 en Nequi").amount)
        assertEquals(45_900L, parse("Pagué 45 900 en D1 con Nequi").amount)
    }

    @Test fun incompleteAndSeparateAmountsStayBlank() {
        for (value in listOf("15 00", "15 000 y 10 000", "1 25 000", "100 50", "15 000 10",
            "15 000,50", "1 000 000 000 000")) {
            assertNull(value, parse("Pagué " + value).amount)
        }
    }

    @Test fun lunchYesterday() {
        val item = parse("Me gasté treinta y cinco mil pesos en un almuerzo en Crepes ayer, pagué con Nequi.")
        assertEquals(35_000L, item.amount)
        assertEquals(TransactionType.EXPENSE, item.type)
        assertEquals(2L, item.source)
        assertEquals(11L, item.category)
        assertEquals("Crepes", item.counterparty)
        assertEquals(1, item.daysAgo)
    }

    @Test fun personIsNotOwnAccount() {
        val item = parse("Le transferí doscientas lucas a Juan por Bancolombia")
        assertEquals(200_000L, item.amount)
        assertEquals("Juan", item.counterparty)
        assertEquals(TransactionType.EXPENSE, item.type)
        assertEquals(1L, item.source)
        assertNull(item.destination)
    }

    @Test fun paycheck() {
        val item = parse("Me llegaron tres millones de sueldo")
        assertEquals(3_000_000L, item.amount)
        assertEquals(TransactionType.INCOME, item.type)
        assertNull(item.destination)
        assertEquals(13L, item.category)
        assertEquals("", item.counterparty)
        assertEquals(2L, parse("Recibí 18.500 en Nequi").destination)
    }

    @Test fun rideInCash() {
        val item = parse("Gasté quince mil en un Uber en efectivo")
        assertEquals(15_000L, item.amount)
        assertEquals("Uber", item.counterparty)
        assertEquals(5L, item.source)
        assertEquals(12L, item.category)
    }

    @Test fun internalTransfer() {
        val item = parse("Pasé quinientos mil de Bancolombia a Nequi")
        assertEquals(500_000L, item.amount)
        assertEquals(TransactionType.TRANSFER, item.type)
        assertEquals(1L, item.source)
        assertEquals(2L, item.destination)
        assertEquals("", item.counterparty)
    }

    @Test fun spokenAndTranscribedAmounts() {
        mapOf(
            "1.500.000" to 1500000L, "20 mil" to 20000L, "mil" to 1000L,
            "1,5 millones" to 1500000L, "un millón y medio" to 1500000L,
            "un millón doscientos cincuenta mil" to 1250000L,
            "veintidós mil trescientos" to 22300L, "45,000" to 45000L
        ).forEach { (phrase, expected) -> assertEquals(phrase, expected, parse("Pagué " + phrase).amount) }
    }

    @Test fun storeNameWithDigits() {
        val item = parse("Pagué 18.500 en D1 con Nequi")
        assertEquals(18500L, item.amount)
        assertEquals("D1", item.counterparty)
    }

    @Test fun noGuessing() {
        for (bad in listOf("un café", "0", "10 mil y 20 mil", "15.50", "9999999999999999999999")) {
            assertNull(bad, parse(bad).amount)
        }
        val two = accounts + accounts[1].copy(id = 123)
        assertNull(SpanishVoiceParser.parse("Gasté 5000 con Nequi", two, tags).source)
    }
}
