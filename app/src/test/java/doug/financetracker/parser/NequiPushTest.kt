package doug.financetracker.parser

import doug.financetracker.domain.parser.*
import org.junit.Assert.*
import org.junit.Test

class NequiPushTest {
    private val parser = NequiNotificationParser()
    private val sent = "Envío de plata exitoso\nTe contamos que el envío de plata por "
    private val received = "Te enviaron plata por Bre-B\nTe enviaron "

    @Test fun completeAndCollapsedSends() {
        for ((body, amount) in listOf(
            "\$4.300 fue exit..." to 4300L,
            "\$44.640 fue ex…" to 44640L,
            "\$8.000 fue exitoso. Puedes revisar en tus movimientos." to 8000L
        )) {
            val result = requireNotNull(parser.parse(sent + body))
            assertEquals(amount, result.amountPesos)
            assertEquals(Direction.OUTGOING, result.direction)
            assertEquals("Nequi", result.sourceAccountHint?.label)
            assertEquals(TransactionKind.UNKNOWN, result.transactionKind)
            assertTrue(TransactionKind.TRANSFER in result.possibleKinds)
        }
    }

    @Test fun breBReceiptExcludesSentencePeriod() {
        val parsed = requireNotNull(parser.parse(received + "\$300.000. Entra a tu app y revisa tu saldo."))
        assertEquals(300000L, parsed.amountPesos)
        assertEquals(Direction.INCOMING, parsed.direction)
        assertEquals("Nequi", parsed.destinationAccountHint?.label)
    }

    @Test fun skipDeliveryUpdatesFailuresAndIncompleteAmounts() {
        assertNull(parser.parse("Tu plata llegó con éxito 💜\nEnvío exitoso, la plata ya está en el Nequi destino."))
        assertNull(parser.parse(sent + "\$8.000 fue rechazado."))
        assertNull(parser.parse(sent + "\$8.0..."))
        assertNull(parser.parse(received + "\$0."))
        assertNull(parser.parse(received + "\$300.00..."))
    }
}
