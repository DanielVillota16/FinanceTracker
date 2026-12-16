package doug.financetracker.correlation

import doug.financetracker.domain.correlation.AccountResolver
import doug.financetracker.domain.model.Account
import doug.financetracker.domain.parser.AccountHint
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class AccountResolverTest {

    private val bancolombia = Account(
        id = 1, name = "Bancolombia", institution = "Bancolombia",
        identifierSuffix = "8494", isOwnedByUser = true
    )
    private val nequi = Account(
        id = 2, name = "Nequi", institution = "Nequi", isOwnedByUser = true
    )
    private val cash = Account(
        id = 3, name = "Cash", institution = "Cash",
        accountType = "CASH", isOwnedByUser = true
    )
    private val external = Account(
        id = 9, name = "Family", institution = "Bancolombia",
        identifierSuffix = "1111", isOwnedByUser = false
    )

    @Test fun walletMatchesUniqueIssuerBySuffix() {
        assertEquals(bancolombia, AccountResolver.resolve(
            AccountHint("8494"), listOf(bancolombia, nequi), "Google Wallet"
        ))
    }

    @Test fun conflictingSuffixNeverFallsBackToAnotherAccount() {
        val accounts = listOf(bancolombia, nequi, external)
        assertNull(AccountResolver.resolve(AccountHint("1111"), accounts, "Bancolombia"))
        assertNull(AccountResolver.resolve(AccountHint("8494"), accounts, "Nequi"))
        assertNull(AccountResolver.resolve(AccountHint("9999"), accounts, "Bancolombia"))
        assertNull(AccountResolver.resolve(AccountHint("8494"), accounts + bancolombia.copy(id = 5)))
    }

    @Test
    fun `exact suffix wins`() {
        assertEquals(
            bancolombia,
            AccountResolver.resolve(AccountHint("8494"), listOf(bancolombia, nequi), "Bancolombia")
        )
    }

    @Test
    fun `institution fallback when no suffix stored`() {
        val suffixLess = bancolombia.copy(id = 1, identifierSuffix = "")
        assertEquals(
            suffixLess,
            AccountResolver.resolve(AccountHint("0757"), listOf(suffixLess, nequi), "Bancolombia")
        )
    }

    @Test
    fun `ambiguous institution stays unresolved`() {
        val second = bancolombia.copy(id = 7, name = "Bancolombia Ahorros", identifierSuffix = "")
        val first = bancolombia.copy(id = 1, identifierSuffix = "")
        assertNull(
            AccountResolver.resolve(AccountHint("0757"), listOf(first, second, nequi), "Bancolombia")
        )
    }

    @Test
    fun `label fallback still works`() {
        assertEquals(
            nequi,
            AccountResolver.resolve(
                AccountHint(lastDigits = "", label = "Nequi"),
                listOf(bancolombia, nequi), "Nequi"
            )
        )
    }

    @Test
    fun `non-owned accounts never resolve`() {
        assertNull(
            AccountResolver.resolve(AccountHint("1111"), listOf(external), "Bancolombia")
        )
        assertNull(
            AccountResolver.resolve(AccountHint("9999"), listOf(external), "Bancolombia")
        )
    }

    @Test
    fun `cash resolves by type`() {
        assertEquals(
            cash,
            AccountResolver.resolve(AccountHint.CASH, listOf(bancolombia, cash), "Bancolombia")
        )
    }

    @Test
    fun `null hint resolves to null`() {
        assertNull(AccountResolver.resolve(null, listOf(bancolombia), "Bancolombia"))
    }
}
