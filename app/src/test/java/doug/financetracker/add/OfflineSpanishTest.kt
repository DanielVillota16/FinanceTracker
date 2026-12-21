package doug.financetracker.add

import doug.financetracker.ui.screens.addtransaction.OfflineSpanish
import org.junit.Assert.assertEquals
import org.junit.Test

class OfflineSpanishTest {
    @Test fun missingPackOnGalaxy() {
        assertEquals(OfflineSpanish.Download("es-US"),
            OfflineSpanish.resolve(listOf("en-US"), emptyList(), listOf("es-ES", "es-US")))
    }

    @Test fun installedBeatsDownload() {
        assertEquals(OfflineSpanish.Ready("es-ES"),
            OfflineSpanish.resolve(listOf("es_ES"), listOf("es-US"), listOf("es-CO")))
    }

    @Test fun installedColombianFirst() {
        assertEquals(OfflineSpanish.Ready("es-CO"),
            OfflineSpanish.resolve(listOf("es-US", "es-CO"), emptyList(), emptyList()))
    }

    @Test fun queuedIsNotRequestedAgain() {
        assertEquals(OfflineSpanish.Pending,
            OfflineSpanish.resolve(emptyList(), listOf("es-US"), listOf("es-ES")))
    }

    @Test fun unsupportedIsDistinct() {
        assertEquals(OfflineSpanish.Missing,
            OfflineSpanish.resolve(listOf("en"), emptyList(), listOf("pt-BR")))
    }
}
