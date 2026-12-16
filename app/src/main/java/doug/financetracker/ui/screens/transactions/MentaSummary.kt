package doug.financetracker.ui.screens.transactions

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import doug.financetracker.R
import doug.financetracker.domain.model.Money
import doug.financetracker.ui.theme.*

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun MentaSummary(
    totals: Money.Totals, period: String, onDate: () -> Unit, onType: (TypeFilter) -> Unit
) {
    Surface(color = Mint, contentColor = Ink, shape = RoundedCornerShape(28.dp), onClick = onDate) {
        Box(Modifier.fillMaxWidth()) {
            Canvas(Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(60.dp)) {
                val w = size.width
                val h = size.height
                repeat(34) { i ->
                    val t = i / 33f
                    val path = Path().apply {
                        moveTo(0f, h * (.28f + t))
                        cubicTo(w * .25f, -h * t, w * .36f, h * (1.5f + t), w * .61f, h * (.66f + t))
                        cubicTo(w * .82f, h * (-.64f + 2 * t), w * .88f, h * (.24f + t), w, h * (.65f - t))
                    }
                    drawPath(path, Ink.copy(alpha = .43f), style = Stroke(.76.dp.toPx()))
                }
            }
            Column(Modifier.padding(start = 19.dp, end = 19.dp, top = 16.dp, bottom = 55.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.CalendarToday, null, Modifier.size(17.dp))
                    Text(period, Modifier.weight(1f, fill = false).padding(horizontal = 6.dp), style = MaterialTheme.typography.labelLarge)
                    Icon(Icons.Default.ExpandMore, null, Modifier.size(17.dp))
                    Spacer(Modifier.weight(1f))
                    Text("COP", style = MaterialTheme.typography.labelMedium)
                }
                androidx.compose.foundation.text.BasicText(
                    Money.formatCop(totals.net), Modifier.fillMaxWidth().padding(top = 6.dp),
                    autoSize = androidx.compose.foundation.text.TextAutoSize.StepBased(14.sp, 36.sp, 1.sp),
                    maxLines = 1,
                    style = MaterialTheme.typography.headlineLarge.copy(
                        color = Ink, fontWeight = FontWeight.Bold, letterSpacing = (-1.4).sp))
                Text(stringResource(R.string.net_flow), style = MaterialTheme.typography.labelLarge)
            }
        }
    }
    val largeText = androidx.compose.ui.platform.LocalDensity.current.fontScale > 1.25f
    FlowRow(Modifier.fillMaxWidth().padding(top = 9.dp),
        horizontalArrangement = Arrangement.spacedBy(9.dp), verticalArrangement = Arrangement.spacedBy(6.dp),
        maxItemsInEachRow = if (largeText && totals.totalIncome.coerceAtLeast(totals.totalExpenses) >= 100000) 1 else 2) {
        listOf(true, false).forEach { income ->
            Surface(
                onClick = { onType(if (income) TypeFilter.INCOME else TypeFilter.EXPENSE) },
                modifier = Modifier.weight(1f), shape = MaterialTheme.shapes.medium,
                color = if (income) Sky else Peach, contentColor = Ink
            ) {
                Column(Modifier.padding(13.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(if (income) Icons.Default.SouthWest else Icons.Default.NorthEast, null, Modifier.size(17.dp))
                        Text(stringResource(if (income) R.string.totals_income else R.string.totals_expenses),
                            Modifier.padding(start = 4.dp), style = MaterialTheme.typography.labelLarge)
                    }
                    val value = Money.formatCop(if (income) totals.totalIncome else totals.totalExpenses)
                    Text(value, Modifier.padding(top = 4.dp), fontWeight = FontWeight.Bold,
                        fontSize = if (value.length > 11) 15.sp else 19.sp, letterSpacing = (-.5).sp)
                }
            }
        }
    }
}
