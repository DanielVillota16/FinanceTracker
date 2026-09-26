package doug.financetracker.sync

import doug.financetracker.data.remote.supabase.ResetManager
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ResetPhraseTest {

    @Test
    fun `only the exact phrase confirms`() {
        assertTrue(ResetManager.isConfirmPhraseValid("delete my data"))
    }

    @Test
    fun `near misses are rejected`() {
        assertFalse(ResetManager.isConfirmPhraseValid(""))
        assertFalse(ResetManager.isConfirmPhraseValid("Delete my data"))
        assertFalse(ResetManager.isConfirmPhraseValid("delete my data "))
        assertFalse(ResetManager.isConfirmPhraseValid(" delete my data"))
        assertFalse(ResetManager.isConfirmPhraseValid("DELETE MY DATA"))
        assertFalse(ResetManager.isConfirmPhraseValid("delete"))
    }
}
