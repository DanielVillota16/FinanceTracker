package doug.financetracker.ui.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.background
import androidx.compose.foundation.shape.CircleShape
import doug.financetracker.ui.theme.*
import androidx.compose.material3.Card
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import doug.financetracker.domain.model.Money
import doug.financetracker.domain.model.TransactionDetails
import doug.financetracker.domain.model.TransactionType
import doug.financetracker.util.formatDateTime

@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
fun TransactionRow(
    item: TransactionDetails,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val t = item.transaction
    val (icon, tint) = when (t.type) {
        TransactionType.EXPENSE -> Icons.Filled.ArrowUpward to Peach
        TransactionType.INCOME -> Icons.Filled.ArrowDownward to Mint
        TransactionType.TRANSFER -> Icons.Filled.SwapHoriz to Sky
    }
    val category = item.primaryCategory?.symbol()
    val title = when (t.type) {
        TransactionType.TRANSFER -> buildString {
            append(item.sourceAccount?.displayLabel ?: "?")
            append(" → ")
            append(item.destinationAccount?.displayLabel ?: "?")
        }
        else -> if (t.counterparty.isNotBlank()) t.counterparty
        else if (t.description.isNotBlank()) t.description else androidx.compose.ui.res.stringResource(
            if (t.type == TransactionType.EXPENSE) doug.financetracker.R.string.filter_type_expense
            else doug.financetracker.R.string.filter_type_income)
    }
    val subtitle = when (t.type) {
        TransactionType.TRANSFER ->
            listOfNotNull(t.description.takeIf { it.isNotBlank() && it != title }, formatDateTime(t.dateTime))
                .joinToString(" · ")
        else -> listOfNotNull(
            t.description.takeIf { it.isNotBlank() && it != title },
            accountLabel(item),
            formatDateTime(t.dateTime)
        ).joinToString(" · ")
    }

    Card(onClick = onClick, modifier = modifier.fillMaxWidth()) {
        androidx.compose.foundation.layout.FlowRow(
            modifier = Modifier.padding(13.dp).fillMaxWidth(),
            itemVerticalAlignment = Alignment.CenterVertically,
            verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(5.dp)
        ) {
            Row(Modifier.weight(1f).widthIn(min = 140.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(40.dp).background(tint, CircleShape), contentAlignment = Alignment.Center) {
                    Icon(imageVector = category?.image?.invoke() ?: icon,
                        contentDescription = category?.let { androidx.compose.ui.res.stringResource(it.label) }, tint = Ink)
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(text = title, style = MaterialTheme.typography.titleMedium)
                    if (subtitle.isNotBlank()) {
                        Text(
                            text = subtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    if (item.tags.isNotEmpty()) {
                        Text(item.tags.joinToString(" · ") { it.name },
                            style = MaterialTheme.typography.labelSmall, color = tint)
                    }
                }
            }
            Text(
                modifier = Modifier.padding(start = 8.dp),
                text = (when (t.type) {
                    TransactionType.EXPENSE -> "−"
                    TransactionType.INCOME -> "+"
                    TransactionType.TRANSFER -> "↔ "
                }) + Money.formatCop(t.amount),
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                color = tint
            )
        }
    }
}

private fun accountLabel(item: TransactionDetails): String? {
    val t = item.transaction
    return when (t.type) {
        TransactionType.EXPENSE -> item.sourceAccount?.displayLabel
        TransactionType.INCOME -> item.destinationAccount?.displayLabel
        TransactionType.TRANSFER -> null
    }
}
