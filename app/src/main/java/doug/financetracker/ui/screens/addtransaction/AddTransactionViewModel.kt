package doug.financetracker.ui.screens.addtransaction

import doug.financetracker.domain.parser.SpanishVoiceParser
import kotlinx.coroutines.flow.first
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import doug.financetracker.data.repository.RoomTransactionRepository
import doug.financetracker.domain.model.Account
import doug.financetracker.domain.model.Tag
import doug.financetracker.domain.model.Transaction
import doug.financetracker.domain.model.TransactionType
import doug.financetracker.domain.parser.TransactionKind
import doug.financetracker.domain.repository.AccountRepository
import doug.financetracker.domain.repository.PendingReviewRepository
import doug.financetracker.domain.repository.TagRepository
import doug.financetracker.domain.repository.TransactionRepository
import doug.financetracker.util.combineDateAndTime
import doug.financetracker.util.hourOf
import doug.financetracker.util.minuteOf
import doug.financetracker.util.parseAmountToPesos
import doug.financetracker.util.startOfLocalDayUtc
import doug.financetracker.util.startOfUtcDay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** Validation code for the account pickers; the screen resolves the text. */
enum class AccountFormError {
    BOTH_REQUIRED,
    MUST_DIFFER,
    REQUIRED
}

enum class VoiceMatch { PENDING, SAVED }

data class AddTransactionUiState(
    val voiceTranscript: String? = null,
    val possibleDuplicate: VoiceMatch? = null,
    val isEditMode: Boolean = false,
    val type: TransactionType = TransactionType.EXPENSE,
    val amountText: String = "",
    /** Validation flag; the screen resolves the localized message. */
    val amountInvalid: Boolean = false,
    val dateMillis: Long = System.currentTimeMillis(),
    val hour: Int = 12,
    val minute: Int = 0,
    val description: String = "",
    val counterparty: String = "",
    val sourceAccountId: Long? = null,
    val destinationAccountId: Long? = null,
    /** Validation code; the screen resolves the localized message. */
    val accountError: AccountFormError? = null,
    /**
     * Set when a pending item carried an account hint that matched nothing:
     * the form must NOT fall back to an arbitrary first account — the user
     * has to pick explicitly.
     */
    val suppressAccountDefault: Boolean = false,
    /**
     * Unmatched hint display labels (e.g. "card ****0757"); raw values only,
     * the screen composes the localized warning around them.
     */
    val unmatchedHints: List<String> = emptyList(),
    val tagText: String = "",
    val selectedTagIds: Set<Long> = emptySet(),
    val accounts: List<Account> = emptyList(),
    val existingTags: List<Tag> = emptyList(),
    val isSaving: Boolean = false,
    val saved: Boolean = false,
    val deleted: Boolean = false,
    val formError: String? = null
)

class AddTransactionViewModel(
    private val editId: Long?,
    private val pendingId: Long?,
    private val transactions: TransactionRepository,
    private val tagRepository: TagRepository,
    private val accountRepository: AccountRepository,
    private val pendingRepo: PendingReviewRepository
) : ViewModel() {

    private val formOnly = MutableStateFlow(
        AddTransactionUiState(
            isEditMode = editId != null && editId >= 0,
            dateMillis = startOfLocalDayUtc(System.currentTimeMillis()),
            hour = hourOf(System.currentTimeMillis()),
            minute = minuteOf(System.currentTimeMillis())
        )
    )

    val state: StateFlow<AddTransactionUiState> = combine(
        formOnly,
        accountRepository.observeAccounts(),
        tagRepository.observeTags()
    ) { form, accounts, tags ->
        val now = System.currentTimeMillis()
        form.copy(
            accounts = accounts,
            existingTags = tags,
            // Default account selections once accounts load — unless a pending
            // hint went unmatched, in which case no silent default is applied.
            sourceAccountId = form.sourceAccountId
                ?: if (form.suppressAccountDefault) null else accounts.firstOrNull()?.id,
            destinationAccountId = form.destinationAccountId ?: when (form.type) {
                TransactionType.TRANSFER -> if (form.suppressAccountDefault) null
                else accounts.getOrNull(1)?.id ?: accounts.firstOrNull()?.id
                TransactionType.INCOME -> if (form.suppressAccountDefault) null
                else accounts.firstOrNull()?.id
                TransactionType.EXPENSE -> form.destinationAccountId
            },
            dateMillis = if (form.dateMillis == 0L) startOfLocalDayUtc(now) else form.dateMillis
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), AddTransactionUiState())

    init {
        if (editId != null && editId >= 0) {
            viewModelScope.launch {
                val details = transactions.getDetails(editId) ?: return@launch
                val t = details.transaction
                formOnly.update {
                    it.copy(
                        isEditMode = true,
                        type = t.type,
                        amountText = t.amount.toString(),
                        dateMillis = startOfLocalDayUtc(t.dateTime),
                        hour = hourOf(t.dateTime),
                        minute = minuteOf(t.dateTime),
                        description = t.description,
                        counterparty = t.counterparty,
                        sourceAccountId = t.sourceAccountId,
                        destinationAccountId = t.destinationAccountId,
                        selectedTagIds = t.tagIds.toSet()
                    )
                }
            }
        } else if (pendingId != null && pendingId >= 0) {
            viewModelScope.launch {
                val item = pendingRepo.getItem(pendingId) ?: return@launch
                val parsed = item.parsed
                val accounts = accountRepository.getAll()
                val dateTime = parsed.timestampMillis
                    ?: item.sourceEvent.eventTime
                    ?: item.sourceEvent.receivedAt
                val resolvedType = when (parsed.transactionKind) {
                    TransactionKind.EXPENSE -> TransactionType.EXPENSE
                    TransactionKind.INCOME -> TransactionType.INCOME
                    TransactionKind.TRANSFER -> TransactionType.TRANSFER
                    TransactionKind.UNKNOWN -> null
                }
                val srcResolved = doug.financetracker.domain.correlation.AccountResolver.resolve(
                    parsed.sourceAccountHint, accounts, parsed.institution
                )
                val dstResolved = doug.financetracker.domain.correlation.AccountResolver.resolve(
                    parsed.destinationAccountHint, accounts, parsed.institution
                )
                val needsSource = resolvedType != TransactionType.INCOME
                val needsDest = resolvedType != TransactionType.EXPENSE
                val unmatched = mutableListOf<String>()
                if (needsSource && parsed.sourceAccountHint != null && srcResolved == null) {
                    unmatched += hintLabel(parsed.sourceAccountHint)
                }
                if (needsDest && parsed.destinationAccountHint != null && dstResolved == null) {
                    unmatched += hintLabel(parsed.destinationAccountHint)
                }
                formOnly.update {
                    it.copy(
                        type = resolvedType ?: it.type,
                        amountText = parsed.amountPesos?.toString().orEmpty(),
                        dateMillis = startOfLocalDayUtc(dateTime),
                        hour = hourOf(dateTime),
                        minute = minuteOf(dateTime),
                        counterparty = parsed.counterparty.orEmpty(),
                        sourceAccountId = srcResolved?.id ?: it.sourceAccountId,
                        destinationAccountId = dstResolved?.id ?: it.destinationAccountId,
                        suppressAccountDefault = unmatched.isNotEmpty(),
                        unmatchedHints = unmatched.distinct()
                    )
                }
            }
        }
    }

    private fun hintLabel(hint: doug.financetracker.domain.parser.AccountHint): String =
        when {
            hint.isCash -> "Cash"
            hint.lastDigits.isNotEmpty() -> "card ****${hint.lastDigits}"
            !hint.label.isNullOrBlank() -> "\"${hint.label}\""
            else -> "the account"
        }

    fun onTypeChange(type: TransactionType) {
        formOnly.update { it.copy(type = type, accountError = null) }
    }

    fun onAmountChange(v: String) {
        val digits = pesoDigits(v)
        formOnly.update { it.copy(amountText = digits ?: it.amountText, amountInvalid = digits == null) }
    }
    fun onDescriptionChange(v: String) = formOnly.update { it.copy(description = v) }
    fun onCounterpartyChange(v: String) = formOnly.update { it.copy(counterparty = v) }
    fun onSourceAccountChange(id: Long?) =
        formOnly.update { it.copy(sourceAccountId = id, accountError = null, unmatchedHints = emptyList()) }
    fun onDestinationAccountChange(id: Long?) =
        formOnly.update { it.copy(destinationAccountId = id, accountError = null, unmatchedHints = emptyList()) }

    fun onDateChange(millis: Long) =
        formOnly.update { it.copy(dateMillis = startOfUtcDay(millis)) }
    fun onTimeChange(hour: Int, minute: Int) = formOnly.update { it.copy(hour = hour, minute = minute) }
    fun onTagTextChange(v: String) = formOnly.update { it.copy(tagText = v) }

    fun toggleTag(id: Long) {
        formOnly.update {
            val next = it.selectedTagIds.toMutableSet()
            if (!next.add(id)) next.remove(id)
            it.copy(selectedTagIds = next)
        }
    }

    fun prepareVoice(text: String) {
        if (editId != null || pendingId != null || text.isBlank()) return
        val current = state.value
        val draft = SpanishVoiceParser.parse(text, current.accounts, current.existingTags)
        val now = System.currentTimeMillis()
        formOnly.value = AddTransactionUiState(
            voiceTranscript = text,
            type = draft.type,
            amountText = draft.amount?.toString().orEmpty(),
            sourceAccountId = draft.source,
            destinationAccountId = draft.destination,
            suppressAccountDefault = true,
            counterparty = draft.counterparty,
            description = draft.description,
            selectedTagIds = setOfNotNull(draft.category),
            dateMillis = startOfLocalDayUtc(now) - draft.daysAgo * 86_400_000L,
            hour = hourOf(now),
            minute = minuteOf(now)
        )
    }

    fun retryVoice() = formOnly.update { it.copy(voiceTranscript = null) }
    fun cancelDuplicate() = formOnly.update { it.copy(possibleDuplicate = null) }

    // Same amount and local day is a warning only. Never merge or dismiss
    // bank evidence automatically, even if the user saves a separate entry.
    private suspend fun findVoiceMatch(amount: Long, day: Long): VoiceMatch? {
        if (pendingRepo.observePending().first().any { item ->
                val time = item.parsed.timestampMillis ?: item.sourceEvent.eventTime ?: item.sourceEvent.receivedAt
                item.parsed.amountPesos == amount && startOfLocalDayUtc(time) == day
            }) return VoiceMatch.PENDING
        if (transactions.observeDetails().first().any {
                it.transaction.amount == amount && startOfLocalDayUtc(it.transaction.dateTime) == day
            }) return VoiceMatch.SAVED
        return null
    }

    fun save(displayedSource: Long? = null, displayedDestination: Long? = null, allowDuplicate: Boolean = false) {
        val raw = formOnly.value
        if (raw.isSaving || raw.saved || raw.amountInvalid) return
        // The account dropdown can be populated by the reactive defaults in state.
        val s = raw.copy(
            sourceAccountId = raw.sourceAccountId ?: displayedSource,
            destinationAccountId = raw.destinationAccountId ?: displayedDestination
        )
        val amount = parseAmountToPesos(s.amountText)
        if (amount == null) {
            formOnly.update { it.copy(amountInvalid = true) }
            return
        }
        val accountError = when (s.type) {
            TransactionType.TRANSFER ->
                if (s.sourceAccountId == null || s.destinationAccountId == null)
                    AccountFormError.BOTH_REQUIRED
                else if (s.sourceAccountId == s.destinationAccountId)
                    AccountFormError.MUST_DIFFER
                else null
            TransactionType.EXPENSE ->
                if (s.sourceAccountId == null) AccountFormError.REQUIRED else null
            TransactionType.INCOME ->
                if (s.destinationAccountId == null) AccountFormError.REQUIRED else null
        }
        if (accountError != null) {
            formOnly.update { it.copy(accountError = accountError) }
            return
        }
        if (!formOnly.compareAndSet(raw, s.copy(isSaving = true, formError = null, possibleDuplicate = null))) return
        viewModelScope.launch {
            try {
                if (s.voiceTranscript != null && !allowDuplicate) {
                    val match = findVoiceMatch(amount, s.dateMillis)
                    if (match != null) {
                        formOnly.update { it.copy(isSaving = false, possibleDuplicate = match) }
                        return@launch
                    }
                }
                pendingRepo.atomic {
                    val typedTagNames = s.tagText.split(",", ";")
                        .map { it.trim().trimStart('#') }
                        .filter { it.isNotEmpty() }
                    val typedIds = if (typedTagNames.isEmpty()) {
                        emptyList()
                    } else {
                        val roomRepo = transactions as? RoomTransactionRepository
                        if (roomRepo != null) roomRepo.resolveTagNames(typedTagNames)
                        else s.selectedTagIds.toList()
                    }
                    val tagIds = (s.selectedTagIds + typedIds).distinct()
                    val dateTime = combineDateAndTime(s.dateMillis, s.hour, s.minute)
                    if (s.isEditMode && editId != null && editId >= 0) {
                        val current = transactions.getDetails(editId)?.transaction
                        val base = current ?: Transaction(
                            type = s.type, amount = amount, dateTime = dateTime
                        )
                        transactions.update(
                            base.copy(
                                type = s.type,
                                amount = amount,
                                dateTime = dateTime,
                                description = s.description.trim(),
                                counterparty = s.counterparty.trim(),
                                sourceAccountId = if (s.type == TransactionType.INCOME) null else s.sourceAccountId,
                                destinationAccountId = if (s.type == TransactionType.EXPENSE) null else s.destinationAccountId,
                                tagIds = tagIds
                            )
                        )
                    } else {
                        val newId = transactions.create(
                            Transaction(
                                type = s.type,
                                amount = amount,
                                dateTime = dateTime,
                                description = s.description.trim(),
                                counterparty = s.counterparty.trim(),
                                sourceAccountId = if (s.type == TransactionType.INCOME) null else s.sourceAccountId,
                                destinationAccountId = if (s.type == TransactionType.EXPENSE) null else s.destinationAccountId,
                                tagIds = tagIds
                            )
                        )
                        // Saving from a pending item converts it: link evidence, leave queue.
                        if (pendingId != null && pendingId >= 0) {
                            pendingRepo.confirm(pendingId, newId)
                        }
                    }
                }
                formOnly.update { it.copy(isSaving = false, saved = true) }
            } catch (e: Exception) {
                formOnly.update { it.copy(isSaving = false, formError = e.message ?: "Could not save") }
            }
        }
    }

    fun delete() {
        val id = editId ?: return
        if (id < 0) return
        viewModelScope.launch {
            transactions.delete(id)
            formOnly.update { it.copy(deleted = true) }
        }
    }
}
