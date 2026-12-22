package doug.financetracker.ui.screens.transactions

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.Surface
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.ui.semantics.Role
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DateRangePicker
import androidx.compose.material3.rememberDateRangePickerState
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import doug.financetracker.R
import doug.financetracker.data.local.preferences.AppSettings.Chart
import doug.financetracker.ui.appContainer
import doug.financetracker.ui.components.TransactionRow
import doug.financetracker.ui.vmFactory

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun TransactionsScreen(
    listState: LazyListState,
    onAdd: () -> Unit,
    onVoice: () -> Unit,
    onEdit: (Long) -> Unit
) {
    val context = LocalContext.current
    val resources = LocalResources.current
    val vm: TransactionsViewModel = viewModel(
        factory = vmFactory {
            val c = appContainer(context)
            TransactionsViewModel(c.observeTransactionDetails, c.tagRepository, c.deleteTransaction)
        }
    )
    val chart by appContainer(context).appSettings.chart.collectAsStateWithLifecycle(Chart.OFF)
    val state by vm.state.collectAsStateWithLifecycle()

    var expanded by rememberSaveable { mutableStateOf(false) }
    var picking by rememberSaveable { mutableStateOf(false) }
    val rangeText = state.range?.let {
        val format = DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM)
            .withLocale(LocalConfiguration.current.locales[0])
        "${format.format(it.start)} – ${format.format(it.end)}"
    }
    if (picking) {
        val picker = rememberDateRangePickerState(
            initialSelectedStartDateMillis = state.range?.start?.toEpochDay()?.times(86_400_000),
            initialSelectedEndDateMillis = state.range?.end?.toEpochDay()?.times(86_400_000)
        )
        DatePickerDialog(
            onDismissRequest = { picking = false },
            confirmButton = {
                TextButton(enabled = picker.selectedEndDateMillis != null, onClick = {
                    vm.selectRange(requireNotNull(picker.selectedStartDateMillis), requireNotNull(picker.selectedEndDateMillis))
                    picking = false
                    expanded = false
                }) { Text(stringResource(R.string.apply_range)) }
            },
            dismissButton = {
                TextButton(onClick = { picking = false }) { Text(stringResource(R.string.action_cancel)) }
            }
        ) {
            DateRangePicker(state = picker, modifier = Modifier.weight(1f), title = null)
        }
    }

    var searching by rememberSaveable { mutableStateOf(false) }
    // Track actual vertical drags. A fling settling at the end of the list
    // must not reverse the user's last gesture or consume any of the scroll.
    var scrollingDown by rememberSaveable { mutableStateOf(false) }
    val scrollObserver = remember {
        object : NestedScrollConnection {
            override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
                if (source == NestedScrollSource.UserInput && consumed.y != 0f) {
                    scrollingDown = consumed.y < 0f
                }
                return Offset.Zero
            }
        }
    }
    Scaffold(
        contentWindowInsets = androidx.compose.foundation.layout.WindowInsets(0),
        floatingActionButton = {
            AnimatedVisibility(
                visible = !listState.canScrollBackward || !scrollingDown,
                enter = fadeIn(tween(180, easing = LinearOutSlowInEasing)) +
                    scaleIn(tween(220, easing = LinearOutSlowInEasing), initialScale = 0.68f),
                exit = fadeOut(tween(180, easing = FastOutSlowInEasing)) +
                    scaleOut(tween(180, easing = FastOutSlowInEasing), targetScale = 0.68f)
            ) {
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                    shadowElevation = 6.dp
                ) {
                    Box(
                        modifier = Modifier.size(56.dp).combinedClickable(
                            role = Role.Button,
                            onClick = onAdd,
                            onLongClickLabel = stringResource(R.string.voice_title),
                            onLongClick = onVoice
                        ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Default.Add, stringResource(R.string.desc_add_transaction))
                    }
                }
            }
        }
    ) { padding ->
        // Single scrolling list: at large font/display scales (e.g. Samsung
        // Easy Mode) a fixed header would consume the whole viewport and
        // starve the inner list of height, making it look empty/unscrollable.
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize().padding(padding).padding(horizontal = 16.dp)
                .nestedScroll(scrollObserver),
            contentPadding = PaddingValues(top = 8.dp, bottom = 88.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            item {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text(stringResource(R.string.overview), Modifier.weight(1f), style = MaterialTheme.typography.headlineSmall)
                    OverviewButton(
                        icon = Icons.Default.Search,
                        label = stringResource(R.string.search_label),
                        active = searching || state.query.isNotBlank(),
                        onClick = { searching = !searching }
                    )
                    OverviewButton(
                        icon = Icons.Default.Tune,
                        label = stringResource(R.string.filters_toggle),
                        active = expanded,
                        onClick = { expanded = !expanded }
                    )
                }
            }
            if (searching) item {
                OutlinedTextField(
                    value = state.query, onValueChange = vm::onQueryChange,
                    label = { Text(stringResource(R.string.search_label)) },
                    singleLine = true, modifier = Modifier.fillMaxWidth()
                )
            }
            item {
                MentaSummary(state.totals, rangeText ?: if (state.dateFilter == DateFilter.ALL)
                    stringResource(R.string.date_range) else dateLabel(state.dateFilter),
                    onDate = { picking = true },
                    onType = { vm.onTypeFilterChange(if (state.typeFilter == it) TypeFilter.ALL else it) })
            }
            if (expanded) {
                item {
                    FilterLabel(stringResource(R.string.filter_label_type))
                    // Horizontally scrollable: chips must never clip or pile up
                    // when the font scale grows.
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.horizontalScroll(rememberScrollState())
                    ) {
                        TypeFilter.entries.forEach { tf ->
                            FilterChip(
                                selected = state.typeFilter == tf,
                                onClick = { vm.onTypeFilterChange(tf) },
                                leadingIcon = {
                                    // Same icon language as TransactionRow.
                                    when (tf) {
                                        TypeFilter.EXPENSE -> Icon(
                                            Icons.Filled.ArrowUpward,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.error
                                        )
                                        TypeFilter.INCOME -> Icon(
                                            Icons.Filled.ArrowDownward,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary
                                        )
                                        TypeFilter.TRANSFER -> Icon(
                                            Icons.Filled.SwapHoriz,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.tertiary
                                        )
                                        TypeFilter.ALL -> Unit
                                    }
                                },
                                label = { Text(typeLabel(tf)) }
                            )
                        }
                    }
                }
                item {
                    FilterLabel(stringResource(R.string.filter_label_period))
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.horizontalScroll(rememberScrollState())
                    ) {
                        DateFilter.entries.forEach { df ->
                            FilterChip(
                                selected = state.range == null && state.dateFilter == df,
                                onClick = { vm.onDateFilterChange(df) },
                                label = { Text(dateLabel(df)) }
                            )
                        }
                    }
                }
                if (state.allTags.isNotEmpty()) {
                    item {
                        FilterLabel(stringResource(R.string.filter_label_tags))
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            state.allTags.forEach { tag ->
                                FilterChip(
                                    selected = state.tagFilterId == tag.id,
                                    onClick = {
                                        vm.onTagFilterChange(
                                            if (state.tagFilterId == tag.id) null else tag.id
                                        )
                                    },
                                    leadingIcon = { doug.financetracker.ui.components.CategoryIcon(tag) },
                                    label = { Text(tag.name) }
                                )
                            }
                        }
                    }
                }
            }
            val activeTagName = state.tagFilterId?.let { id ->
                state.allTags.firstOrNull { it.id == id }?.name
            }
            val activeParts = buildList {
                state.query.trim().takeIf { it.isNotEmpty() }?.let { add("\"$it\"") }
                if (state.typeFilter != TypeFilter.ALL) {
                    add(resources.getString(typeLabelRes(state.typeFilter)))
                }
                rangeText?.let { add(it) }
                if (state.dateFilter != DateFilter.ALL) {
                    add(resources.getString(dateLabelRes(state.dateFilter)))
                }
                activeTagName?.let { add("#$it") }
            }
            if (activeParts.isNotEmpty()) {
                item {
                    ActiveFilterSummary(
                        parts = activeParts,
                        onClear = vm::clearFilters
                    )
                }
            }
            if (chart != Chart.OFF) item { SpendingChart(chart, state) }
            item {
                Text(stringResource(R.string.activity_title), Modifier.padding(top = 9.dp),
                    style = MaterialTheme.typography.titleLarge)
            }
            if (state.items.isEmpty()) {
                item {
                    Text(
                        text = stringResource(R.string.home_empty),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else {
                items(state.items, key = { it.transaction.id }) { item ->
                    TransactionRow(
                        item = item,
                        onClick = { onEdit(item.transaction.id) }
                    )
                }
            }
        }
    }
}

@Composable
private fun typeLabel(type: TypeFilter): String = stringResource(typeLabelRes(type))

private fun typeLabelRes(type: TypeFilter): Int = when (type) {
    TypeFilter.ALL -> R.string.filter_type_all
    TypeFilter.EXPENSE -> R.string.filter_type_expense
    TypeFilter.INCOME -> R.string.filter_type_income
    TypeFilter.TRANSFER -> R.string.filter_type_transfer
}

@Composable
private fun dateLabel(filter: DateFilter): String = stringResource(dateLabelRes(filter))

private fun dateLabelRes(filter: DateFilter): Int = when (filter) {
    DateFilter.ALL -> R.string.filter_period_all
    DateFilter.TODAY -> R.string.filter_period_today
    DateFilter.LAST_7_DAYS -> R.string.filter_period_7days
    DateFilter.LAST_30_DAYS -> R.string.filter_period_30days
    DateFilter.THIS_MONTH -> R.string.filter_period_month
}

@Composable
private fun FilterLabel(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )
}

@Composable
private fun ActiveFilterSummary(
    parts: List<String>,
    onClear: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = parts.joinToString(" · "),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f)
        )
        TextButton(onClick = onClear) { Text(stringResource(R.string.action_clear), maxLines = 1) }
    }
}

@Composable
private fun OverviewButton(icon: ImageVector, label: String, active: Boolean, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    FilledTonalIconButton(
        onClick = onClick,
        modifier = Modifier.semantics { selected = active },
        colors = IconButtonDefaults.filledTonalIconButtonColors(
            containerColor = if (active) colors.primary else colors.secondaryContainer,
            contentColor = if (active) colors.onPrimary else colors.onSecondaryContainer
        )
    ) {
        Icon(icon, contentDescription = label)
    }
}
