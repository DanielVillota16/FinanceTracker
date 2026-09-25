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
        if (hint.isCash) {
            return allAccounts.firstOrNull { it.accountType == "CASH" && it.isOwnedByUser }
                ?: allAccounts.firstOrNull {
                    it.name.equals("Cash", ignoreCase = true) && it.isOwnedByUser
                }
        }
        if (hint.lastDigits.isNotEmpty()) {
            allAccounts.firstOrNull {
                it.identifierSuffix == hint.lastDigits && it.isOwnedByUser
            }?.let { return it }
        }
        institution?.takeIf { it.isNotBlank() }?.let { inst ->
            val owned = allAccounts.filter {
                it.institution.equals(inst, ignoreCase = true) && it.isOwnedByUser
            }
            if (owned.size == 1) return owned.single()
        }
        // Label-only hints (e.g. "Nequi") match by institution or account name.
        hint.label?.takeIf { it.isNotBlank() }?.let { label ->
            allAccounts.firstOrNull {
                (it.institution.equals(label, ignoreCase = true) ||
                    it.name.equals(label, ignoreCase = true)) && it.isOwnedByUser
            }?.let { return it }
        }
        return null
    }
}
