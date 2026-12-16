package doug.financetracker.ui.screens.addtransaction

import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation

/** Keep the editable value in whole pesos. Commas exist only in the rendered string. */
object PesoGrouping : VisualTransformation {
    override fun filter(text: AnnotatedString): TransformedText {
        val digits = text.text
        val positions = IntArray(digits.length + 1)
        val grouped = buildString {
            digits.forEachIndexed { index, digit ->
                if (index > 0 && (digits.length - index) % 3 == 0) append(',')
                append(digit)
                positions[index + 1] = length
            }
        }
        return TransformedText(AnnotatedString(grouped), object : OffsetMapping {
            override fun originalToTransformed(offset: Int) = positions[offset]
            override fun transformedToOriginal(offset: Int) = grouped.take(offset).count { it != ',' }
        })
    }
}

// Reject ambiguous pastes rather than silently changing the amount.
internal fun pesoDigits(input: String): String? {
    val raw = input.trim().removePrefix("$").trim()
    if (raw.isEmpty()) return ""
    if (!Regex("""(?:[0-9]+|[0-9]{1,3}(?:,[0-9]{3})+|[0-9]{1,3}(?:\.[0-9]{3})+)(?:[.,]00)?""").matches(raw)) return null
    val digits = raw.replace(Regex("""[.,]00$"""), "").filter { it in '0'..'9' }
    return digits.takeIf { it.toLongOrNull() != null && it.length <= 19 }
}
