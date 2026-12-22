# Bank detection

SMS enters via [SmsReceiver](../../app/src/main/java/doug/financetracker/service/sms/SmsReceiver.kt) or [inbox import](../../app/src/main/java/doug/financetracker/service/sms/SmsHistoryImporter.kt). Respect the sender allowlist and sender-first [ParserRegistry](../../app/src/main/java/doug/financetracker/domain/parser/ParserRegistry.kt). Reimport must recognize legacy receipt fingerprints.

For Nequi push follow [FinanceNotificationListener](../../app/src/main/java/doug/financetracker/service/notification/FinanceNotificationListener.kt) → [MonitoredPackages](../../app/src/main/java/doug/financetracker/service/notification/MonitoredPackages.kt) → [NotificationParserRegistry](../../app/src/main/java/doug/financetracker/domain/parser/NotificationParserRegistry.kt) → [NequiNotificationParser](../../app/src/main/java/doug/financetracker/domain/parser/NequiNotificationParser.kt).
[IngestSourceMessage](../../app/src/main/java/doug/financetracker/domain/usecase/IngestSourceMessage.kt) rejects a known parser's null result before storage. An unrelated BBVA login year must never become an amount. Preserve low-confidence review for plausible payments.

Check [pairing coverage by channel and direction](../development/coverage.md). Accepted evidence continues to [pending review](pending-review.md). Run [NequiPushTest](../../app/src/test/java/doug/financetracker/parser/NequiPushTest.kt), BbvaParserTest, registry tests and the emulator case `nequiEvidence`.
