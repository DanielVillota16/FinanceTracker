package doug.financetracker.ui.screens.transactions

import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.selection.selectable
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import doug.financetracker.R
import doug.financetracker.data.local.preferences.AppSettings.Chart
import doug.financetracker.domain.model.*
import doug.financetracker.ui.theme.*
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.ChronoUnit
import java.time.format.DateTimeFormatter

internal data class Slice(val category: Tag?, val amount: Long, val other: Boolean = false)

internal fun categorySpending(rows: List<TransactionDetails>): List<Slice> {
    val parts = rows.filter { it.transaction.type == TransactionType.EXPENSE }
        .groupBy { it.primaryCategory }
        .map { (tag, items) -> Slice(tag, items.sumOf { it.transaction.amount }) }
        .sortedByDescending { it.amount }
    return if (parts.size <= 5) parts else
        parts.take(4) + Slice(null, parts.drop(4).sumOf { it.amount }, true)
}

internal data class Bar(val first: LocalDate, val last: LocalDate, val amount: Long)

internal fun dailySpending(state: TransactionsUiState, zone: ZoneId = ZoneId.systemDefault()): List<Bar> {
    val expenses = state.items.map { it.transaction }.filter { it.type == TransactionType.EXPENSE }
    if (expenses.isEmpty()) return emptyList()
    val byDay = expenses.groupBy { Instant.ofEpochMilli(it.dateTime).atZone(zone).toLocalDate() }
    val today = LocalDate.now(zone)
    val start = state.range?.start ?: when (state.dateFilter) {
        DateFilter.ALL -> byDay.keys.min()
        DateFilter.TODAY -> today
        DateFilter.LAST_7_DAYS -> today.minusDays(6)
        DateFilter.LAST_30_DAYS -> today.minusDays(29)
        DateFilter.THIS_MONTH -> today.withDayOfMonth(1)
    }
    val end = state.range?.end ?: if (state.dateFilter == DateFilter.ALL) byDay.keys.max()
        else maxOf(today, byDay.keys.max())
    val days = ChronoUnit.DAYS.between(start, end) + 1
    val bucketSize = (days + 15) / 16
    val groups = byDay.entries.groupBy { ChronoUnit.DAYS.between(start, it.key) / bucketSize }
    return (0L until days step bucketSize).map { offset ->
        Bar(start.plusDays(offset), minOf(end, start.plusDays(offset + bucketSize - 1)),
            groups[offset / bucketSize].orEmpty().sumOf { entry -> entry.value.sumOf { it.amount } })
    }
}

@Composable
internal fun SpendingChart(chart: Chart, state: TransactionsUiState) {
    val animation = remember(chart) { Animatable(0f) }
    LaunchedEffect(animation) { animation.animateTo(1f, tween(420)) }
    val ring = chart == Chart.RING
    val total = state.totals.totalExpenses
    Column(Modifier.fillMaxWidth().padding(vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(stringResource(if (ring) R.string.chart_categories else R.string.chart_time),
            style = MaterialTheme.typography.titleMedium)
        if (total == 0L) {
            Text(stringResource(R.string.chart_empty), color = MaterialTheme.colorScheme.onSurfaceVariant)
        } else if (ring) {
            val slices = remember(state.items) { categorySpending(state.items) }
            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                Canvas(Modifier.size(168.dp).padding(11.dp)) {
                    var angle = -90f
                    slices.forEachIndexed { i, slice ->
                        val sweep = 360f * (slice.amount.toDouble() / total).toFloat() * animation.value
                        drawArc(Pastels[i], angle, if (slices.size == 1) sweep else sweep - minOf(2f, sweep / 5),
                            false, style = Stroke(20.dp.toPx()))
                        angle += sweep
                    }
                }
                androidx.compose.foundation.text.BasicText(Money.formatCop(total), Modifier.width(120.dp),
                    style = MaterialTheme.typography.titleLarge.copy(color = MaterialTheme.colorScheme.onSurface,
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center),
                    maxLines = 1, autoSize = androidx.compose.foundation.text.TextAutoSize.StepBased())
            }
            slices.forEachIndexed { i, slice ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(11.dp).background(Pastels[i], CircleShape))
                    slice.category?.let {
                        Spacer(Modifier.width(8.dp))
                        doug.financetracker.ui.components.CategoryIcon(it)
                    }
                    Text(slice.category?.name ?: stringResource(if (slice.other) R.string.chart_other else R.string.chart_none),
                        Modifier.padding(horizontal = 8.dp).weight(1f))
                    Text(Money.formatCop(slice.amount), color = Pastels[i])
                }
            }
        } else {
            val bars = remember(state.items, state.dateFilter, state.range) { dailySpending(state) }
            val peak = bars.maxOf { it.amount }
            var selected by remember(bars) { mutableIntStateOf(bars.indexOfFirst { it.amount == peak }) }
            val format = DateTimeFormatter.ofPattern("dd/MM/yy")
            val bar = bars[selected]
            val range = if (bar.first == bar.last) format.format(bar.first)
                else format.format(bar.first) + " – " + format.format(bar.last)
            Text(range + "  ·  " + Money.formatCop(bar.amount), color = Peach)
            Row(Modifier.fillMaxWidth().height(105.dp), horizontalArrangement = Arrangement.SpaceEvenly) {
                bars.forEachIndexed { index, entry ->
                    val ratio = (entry.amount.toDouble() / peak).toFloat()
                    val description = format.format(entry.first) + " – " + format.format(entry.last) +
                        " " + Money.formatCop(entry.amount)
                    Box(Modifier.weight(1f).fillMaxHeight().selectBar(description, index == selected) { selected = index },
                        contentAlignment = Alignment.BottomCenter) {
                        Box(Modifier.widthIn(max = 35.dp).fillMaxWidth(.76f)
                            .height((3 + 100 * ratio * animation.value).dp)
                            .background(if (index == selected) Peach else Mint.copy(alpha = if (entry.amount == 0L) .16f else .56f), RoundedCornerShape(8.dp)))
                    }
                }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(format.format(bars.first().first), style = MaterialTheme.typography.labelMedium)
                if (bars.size > 1) Text(format.format(bars.last().last), style = MaterialTheme.typography.labelMedium)
            }
        }
    }
}

private fun Modifier.selectBar(label: String, active: Boolean, click: () -> Unit) =
    semantics { contentDescription = label }.selectable(selected = active, onClick = click)
