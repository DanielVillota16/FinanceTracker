package doug.financetracker.ui.screens.pending

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import doug.financetracker.R
import doug.financetracker.domain.model.Money
import doug.financetracker.domain.model.PendingCandidate
import doug.financetracker.domain.parser.AccountHint
import doug.financetracker.domain.parser.Confidence
import doug.financetracker.domain.parser.TransactionKind
import doug.financetracker.ui.appContainer
import doug.financetracker.ui.vmFactory
import doug.financetracker.util.formatDateTime
import kotlinx.coroutines.flow.collectLatest

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PendingScreen(
    onEdit: (Long) -> Unit,
    snackbar: SnackbarHostState
) {
    val context = LocalContext.current
    val vm: PendingViewModel = viewModel(
        factory = vmFactory {
            val c = appContainer(context)
            PendingViewModel(c.pendingReviewRepository, c.confirmPendingItem)
        }
    )
    val candidates by vm.candidates.collectAsStateWithLifecycle()
    val selecting by vm.selecting.collectAsStateWithLifecycle()
    val selected by vm.selected.collectAsStateWithLifecycle()
    var dismissTarget by remember { mutableStateOf<Long?>(null) }

    LaunchedEffect(vm) {
        val res = context.resources
        vm.events.collectLatest { event ->
            when (event) {
                is PendingViewModel.Event.OpenEdit -> onEdit(event.pendingId)
                is PendingViewModel.Event.Error ->
                    snackbar.showSnackbar(event.message)
                is PendingViewModel.Event.BulkConfirmed -> {
                    val parts = buildList {
                        add(
                            res.getQuantityString(
                                R.plurals.pending_bulk_confirmed,
                                event.confirmed,
                                event.confirmed
                            )
                        )
                        if (event.needsReview > 0) {
                            add(
                                res.getQuantityString(
                                    R.plurals.pending_bulk_needs_review,
                                    event.needsReview,
                                    event.needsReview
                                )
                            )
                        }
                        if (event.failed > 0) {
                            add(
                                res.getQuantityString(
                                    R.plurals.pending_bulk_failed,
                                    event.failed,
                                    event.failed
                                )
                            )
                        }
                    }
                    snackbar.showSnackbar(parts.joinToString(" · "))
                }
                is PendingViewModel.Event.BulkDismissed ->
                    snackbar.showSnackbar(
                        res.getQuantityString(
                            R.plurals.pending_bulk_dismissed,
                            event.count,
                            event.count
                        )
                    )
            }
        }
    }

    // Single scrolling list (same Easy-Mode rationale as TransactionsScreen:
    // a fixed header would starve the inner list of height at large scales).
    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(16.dp),
        contentPadding = PaddingValues(bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    stringResource(R.string.pending_title),
                    style = MaterialTheme.typography.headlineSmall,
                    modifier = Modifier.weight(1f)
                )
                TextButton(onClick = { vm.setSelecting(!selecting) }) {
                    Text(
                        if (selecting) stringResource(R.string.action_cancel)
                        else stringResource(R.string.action_select),
                        maxLines = 1
                    )
                }
            }
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                pluralStringResource(
                    R.plurals.pending_count,
                    candidates.size,
                    candidates.size
                ),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        if (selecting) {
            item {
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        stringResource(R.string.pending_selected, selected.size),
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.weight(1f)
                    )
                    Button(
                        enabled = selected.isNotEmpty(),
                        onClick = vm::confirmSelected
                    ) { Text(stringResource(R.string.action_confirm)) }
                    OutlinedButton(
                        enabled = selected.isNotEmpty(),
                        onClick = vm::dismissSelected
                    ) { Text(stringResource(R.string.action_dismiss)) }
                }
            }
        }
        if (candidates.isEmpty()) {
                item {
                    Text(
                        stringResource(R.string.pending_empty),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
        } else {
            items(candidates, key = { it.id }) { candidate ->
                val isSelected = candidate.id in selected
                PendingCard(
                    candidate = candidate,
                    selectionMode = selecting,
                    isSelected = isSelected,
                    onToggleSelect = { vm.toggleSelect(candidate.id) },
                    onConfirm = { vm.confirmCandidate(candidate) },
                    onEdit = { onEdit(candidate.primary.id) },
                    onDismiss = { dismissTarget = candidate.id }
                )
            }
        }
    }

    dismissTarget?.let { id ->
        AlertDialog(
            onDismissRequest = { dismissTarget = null },
            confirmButton = {
                TextButton(onClick = {
                    vm.dismissCandidate(id)
                    dismissTarget = null
                }) { Text(stringResource(R.string.action_dismiss)) }
            },
            dismissButton = {
                TextButton(onClick = { dismissTarget = null }) {
                    Text(stringResource(R.string.action_cancel))
                }
            },
            title = { Text(stringResource(R.string.pending_dismiss_title)) },
            text = { Text(stringResource(R.string.pending_dismiss_text)) }
        )
    }
}

@Composable
private fun kindLabel(kind: TransactionKind): String = stringResource(kindLabelRes(kind))

private fun kindLabelRes(kind: TransactionKind): Int = when (kind) {
    TransactionKind.EXPENSE -> R.string.filter_type_expense
    TransactionKind.INCOME -> R.string.filter_type_income
    TransactionKind.TRANSFER -> R.string.filter_type_transfer
    TransactionKind.UNKNOWN -> R.string.filter_type_all
}

@Composable
private fun PendingCard(
    candidate: PendingCandidate,
    selectionMode: Boolean,
    isSelected: Boolean,
    onToggleSelect: () -> Unit,
    onConfirm: () -> Unit,
    onEdit: () -> Unit,
    onDismiss: () -> Unit
) {
    val primary = candidate.primary
    val p = primary.parsed
    var showSource by remember { mutableStateOf(false) }
    val context = LocalContext.current

    val isTransfer = candidate.suggestedKind == TransactionKind.TRANSFER
    val title = if (isTransfer) {
        kindLabel(TransactionKind.TRANSFER)
    } else when (p.transactionKind) {
        TransactionKind.EXPENSE -> kindLabel(TransactionKind.EXPENSE)
        TransactionKind.INCOME -> kindLabel(TransactionKind.INCOME)
        TransactionKind.TRANSFER -> kindLabel(TransactionKind.TRANSFER)
        TransactionKind.UNKNOWN ->
            stringResource(R.string.pending_possible) + " " + p.possibleKinds.joinToString(" / ") {
                context.getString(kindLabelRes(it))
            }
    }
    val amountText = p.amountPesos?.let { Money.formatCop(it) }
        ?: stringResource(R.string.pending_amount_unknown)
    val extraCounterparties = candidate.counterparties.drop(1)

    Card(
        modifier = Modifier.fillMaxWidth()
            .let { if (selectionMode) it.clickable(onClick = onToggleSelect) else it }
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (selectionMode) {
                    Checkbox(
                        checked = isSelected,
                        onCheckedChange = { onToggleSelect() }
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                }
                Text(
                    title,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                    modifier = Modifier.weight(1f)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    amountText,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1
                )
            }
            Spacer(modifier = Modifier.height(4.dp))
            if (!p.counterparty.isNullOrBlank()) {
                Text(p.counterparty, style = MaterialTheme.typography.bodyMedium)
            }
            extraCounterparties.forEach { cp ->
                Text(
                    stringResource(R.string.pending_also_reported, cp),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            accountLine(p.sourceAccountHint, p.destinationAccountHint)?.let {
                Text(it, style = MaterialTheme.typography.bodySmall)
            }
            if (isTransfer) {
                transferLine(candidate)?.let {
                    Text(
                        it,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
            Text(
                p.timestampMillis?.let { formatDateTime(it) }
                    ?: stringResource(R.string.pending_date_unknown),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (!p.reference.isNullOrBlank()) {
                Text(
                    stringResource(R.string.pending_ref, p.reference),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(modifier = Modifier.height(6.dp))
            // FlowRow for the same Easy-Mode reason as the action buttons.
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                AssistChip(onClick = {}, label = { Text(p.institution) })
                if (isTransfer) {
                    AssistChip(
                        onClick = {},
                        label = { Text(stringResource(R.string.pending_chip_transfer)) }
                    )
                } else if (candidate.isCorrelated) {
                    AssistChip(
                        onClick = {},
                        label = {
                            Text(
                                pluralStringResource(
                                    R.plurals.pending_sources_correlated,
                                    candidate.members.size,
                                    candidate.members.size
                                )
                            )
                        }
                    )
                }
                AssistChip(
                    onClick = {},
                    label = {
                        Text(
                            when (candidate.headlineConfidence) {
                                Confidence.HIGH -> stringResource(R.string.pending_conf_high)
                                Confidence.MEDIUM -> stringResource(R.string.pending_conf_medium)
                                Confidence.LOW -> stringResource(R.string.pending_conf_low)
                            }
                        )
                    }
                )
            }
            candidate.members.flatMap { it.parsed.warnings }.distinct().forEach { warning ->
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    warning,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error
                )
            }
            TextButton(onClick = { showSource = !showSource }) {
                Text(
                    if (showSource) stringResource(R.string.pending_hide_sources)
                    else stringResource(R.string.pending_show_sources, candidate.members.size)
                )
            }
            if (showSource) {
                candidate.members.forEach { member ->
                    Text(
                        "${member.sourceEvent.sourceType} · ${member.sourceEvent.sourceIdentifier} · ${member.parsed.institution}",
                        style = MaterialTheme.typography.labelMedium
                    )
                    Text(
                        member.sourceEvent.rawContent,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
            // Editable description/tags live in the edit form (spec §16).
            // FlowRow: at large font scales the buttons wrap instead of
            // crushing each other's text.
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(onClick = onConfirm) { Text(stringResource(R.string.action_confirm)) }
                OutlinedButton(onClick = onEdit) { Text(stringResource(R.string.action_edit)) }
                OutlinedButton(onClick = onDismiss) { Text(stringResource(R.string.action_dismiss)) }
            }
        }
    }
}

private fun transferLine(candidate: PendingCandidate): String? {
    val outgoing = candidate.members.firstOrNull {
        it.parsed.direction == doug.financetracker.domain.parser.Direction.OUTGOING
    } ?: return null
    val incoming = candidate.members.firstOrNull {
        it.parsed.direction == doug.financetracker.domain.parser.Direction.INCOMING
    } ?: return null
    return accountLine(outgoing.parsed.sourceAccountHint, incoming.parsed.destinationAccountHint)
}

private fun accountLine(source: AccountHint?, dest: AccountHint?): String? {
    fun label(h: AccountHint): String = when {
        h.isCash -> "Cash"
        h.label?.isNotBlank() == true && h.lastDigits.isEmpty() -> h.label
        h.lastDigits.isNotEmpty() -> "****${h.lastDigits}"
        else -> "?"
    }
    return when {
        source != null && dest != null -> "${label(source)} → ${label(dest)}"
        source != null -> label(source)
        dest != null -> label(dest)
        else -> null
    }
}
