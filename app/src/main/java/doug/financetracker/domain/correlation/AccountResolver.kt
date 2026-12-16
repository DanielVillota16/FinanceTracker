package doug.financetracker.domain.correlation

import doug.financetracker.domain.model.Account
import doug.financetracker.domain.parser.AccountHint

/**
 * Matches parser account hints (suffixes, labels, Cash) to configured
 * accounts. Shared by one-tap confirm and transfer matching so both resolve
 * identically. Pure and unit-tested.
 *
 * Order, strongest first:
 * 1. exact suffix on an owned account ("****8494")
 * 2. single owned account of the message's institution ("Bancolombia" SMS →
 *    your Bancolombia account when suffixes were never entered)
 * 3. label match by institution or account name ("Nequi")
 *
 * Institutional fallback requires EXACTLY one owned candidate — two
 * same-bank accounts stay ambiguous (null) instead of guessing. All matches
 * require ownership: a hint identifies one of YOUR accounts.
 */
object AccountResolver {

    fun resolve(
        hint: AccountHint?,
        allAccounts: List<Account>,
        institution: String? = null
    ): Account? {
        if (hint == null) return null
        val owned = allAccounts.filter { it.isOwnedByUser }
        if (hint.isCash) {
            val cash = owned.filter { it.accountType == "CASH" }
            return if (cash.isEmpty()) owned.singleOrNull { it.name.equals("Cash", true) }
            else cash.singleOrNull()
        }
        // Wallet identifies the channel, not the issuing bank.
        val bank = institution?.takeIf { it.isNotBlank() && !it.equals("Google Wallet", true) }
        if (hint.lastDigits.isNotEmpty()) {
            val matches = allAccounts.filter { it.identifierSuffix == hint.lastDigits }
            if (matches.isNotEmpty()) {
                val sameBank = matches.filter { bank == null || it.institution.equals(bank, true) }
                return sameBank.singleOrNull()?.takeIf { it.isOwnedByUser }
            }
        }
        if (bank != null) {
            val matches = owned.filter { it.institution.equals(bank, true) }
            if (matches.isNotEmpty()) return matches.singleOrNull()?.takeIf {
                hint.lastDigits.isEmpty() || it.identifierSuffix.isBlank()
            }
        }
        if (hint.lastDigits.isEmpty()) {
            hint.label?.takeIf { it.isNotBlank() }?.let { label ->
                return owned.singleOrNull {
                    it.institution.equals(label, true) || it.name.equals(label, true)
                }
            }
        }
        return null
    }
}
