# Spanish voice entry


Tap **+** for manual entry. Hold **+** until the dictation screen opens, then release.
Allow microphone access the first time and wait for the listening prompt. Say one
transaction in Spanish, e.g. “Gasté quince mil en un Uber en efectivo”.
Pause or tap **Done speaking**. Review the amount, date, account and suggested
category before saving. Use **Try again** to discard the draft and repeat.

Android handles speech recognition. The app requests on-device recognition first.
On Android 13 and later, if Android offers a Spanish model but none is
installed, tap **Download Spanish** and approve any Android prompt. Once ready,
tap **Dictate offline** to start a new recording. If the device reports a queued
download, retry after Android finishes. The app prefers Colombian Spanish and
can use an installed Spanish model from another region.

When offline recognition is unavailable, type the phrase or opt into system
dictation for a single attempt. The system provider may process audio online.
The app keeps the transcript in memory and does not attach it to the saved transaction.

The Spanish parser handles numeric and spoken peso amounts, “lucas”, today,
yesterday and the day before yesterday, and matches existing accounts and categories.
An unmatched account requires a manual choice. The date defaults to today and the
time defaults to the time of entry. A same-day amount match in Pending or saved
transactions prompts for confirmation. Saving separately leaves pending evidence
in the queue. Later bank alerts still follow the normal review workflow.

## Where to change it

- [VoiceCapture](../../app/src/main/java/doug/financetracker/ui/screens/addtransaction/VoiceCapture.kt) handles recognizer lifecycle. [OfflineSpanish](../../app/src/main/java/doug/financetracker/ui/screens/addtransaction/OfflineSpanish.kt) handles availability and model choice.
- [SpokenTransaction](../../app/src/main/java/doug/financetracker/domain/parser/SpokenTransaction.kt) parses phrases. [AddTransactionViewModel](../../app/src/main/java/doug/financetracker/ui/screens/addtransaction/AddTransactionViewModel.kt) prepares the draft and checks duplicates.
- Reproduce “me gasté 15 000 en una arepa” with [SpanishVoiceParserTest](../../app/src/test/java/doug/financetracker/parser/SpanishVoiceParserTest.kt) and the emulator case `voiceArepa`. Expect 15000 pesos, displayed as $15,000, and no account guessed. Test grouped digits separately from Android transcription.
