package doug.financetracker.ui.screens.pending

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import doug.financetracker.R

// Historical Room snapshots contain English text. Translate at display time
// so language changes work without rewriting original evidence.
@Composable
internal fun localizedWarning(raw: String): String = when (raw) {
    "Amount could not be parsed." ->
        stringResource(R.string.review_warning_amount)
    "Billed entity not identified." ->
        stringResource(R.string.review_warning_biller)
    "Merchant not identified." ->
        stringResource(R.string.review_warning_merchant)
    "Message has a date but no time; using start of day." ->
        stringResource(R.string.review_warning_no_time)
    "No parseable date/time in message; ingestion time will be used." ->
        stringResource(R.string.review_warning_date)
    "Purchase counterparty not identified." ->
        stringResource(R.string.review_warning_purchase)
    "QR merchant not identified." ->
        stringResource(R.string.review_warning_qr)
    "Sender not identified." ->
        stringResource(R.string.review_warning_sender)
    "Source account not identified." ->
        stringResource(R.string.review_warning_source)
    "Transfer destination could not be identified." ->
        stringResource(R.string.review_warning_destination)
    else -> when {
        raw.startsWith("Recognized as ") && raw.contains(" but no known ") ->
            stringResource(R.string.review_warning_format, raw.removePrefix("Recognized as ").substringBefore(" but no known "))
        raw.contains(" to llave ") && raw.endsWith("destination ownership is unknown.") ->
            stringResource(R.string.review_warning_key, raw.substringAfter(" to llave ").substringBeforeLast(";"))
        raw.contains(" ownership is unknown;") -> {
            val destination = raw.substringBefore(" ownership is unknown;")
                .removePrefix("Transfer destination ").removePrefix("Destination ").trim('"')
            if (destination == "unknown") stringResource(R.string.review_warning_unknown)
            else stringResource(R.string.review_warning_owner, destination)
        }
        else -> raw
    }
}
