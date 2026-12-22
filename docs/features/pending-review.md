# Pending review

[Ingestion](../../app/src/main/java/doug/financetracker/domain/usecase/IngestSourceMessage.kt) checks exact fingerprints and links related evidence without deleting source rows. For Nequi, pair SMS and push only for one unambiguous solo match with the same party, amount and direction within two minutes.

[PurchaseCorrelation](../../app/src/main/java/doug/financetracker/domain/correlation/PurchaseCorrelation.kt) requires matching card evidence within 15 minutes. [TransferMatcher](../../app/src/main/java/doug/financetracker/domain/correlation/TransferMatcher.kt) uses opposite directions, distinct owned accounts and a 60-minute window. Keep weak matches separate.

[ConfirmPendingItem](../../app/src/main/java/doug/financetracker/domain/usecase/ConfirmPendingItem.kt) routes ambiguous items to editing. Confirming a group creates one official movement and links its members atomically. Dismissal keeps evidence. [PendingBadge](../../app/src/main/java/doug/financetracker/service/notification/PendingBadge.kt) tracks pending candidates.

Exercise both arrival orders and negative matches in correlation tests. Run [DatabasePipelineTest](../../app/src/test/java/doug/financetracker/db/DatabasePipelineTest.kt), ConfirmPendingItemTest, PendingBulkTest and emulator cases `pendingBadge` and `purchaseRequiresExplicitConfirmation`.
