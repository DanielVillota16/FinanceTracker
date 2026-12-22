# Room v5

Generated from [the schema](../../app/schemas/doug.financetracker.data.local.database.FinanceDatabase/5.json).

| Table | Primary key | Columns |
| --- | --- | --- |
| accounts | id | id, name, institution, accountType, identifierSuffix, isOwnedByUser, createdAt, remoteId, syncStatus, updatedAt |
| pending_reviews | id | id, sourceEventId, candidateId, amount, direction, kind, possibleKinds, institution, sourceHintDigits, sourceHintLabel, sourceHintCash, destHintDigits, destHintLabel, destHintCash, counterparty, eventTime, reference, confidence, warnings, status, linkedTransactionId, createdAt, updatedAt |
| source_events | id | id, sourceType, sourceIdentifier, receivedAt, eventTime, rawContent, fingerprint, parsedStatus |
| sync_tombstones | id | id, tableName, remoteId, createdAt |
| tags | id | id, name, createdAt, remoteId, syncStatus, updatedAt |
| transaction_candidates | id | id, status, linkedTransactionId, suggestedKind, createdAt, updatedAt |
| transaction_tags | transactionId, tagId | transactionId, tagId |
| transactions | id | id, type, amount, dateTime, description, counterparty, sourceAccountId, destinationAccountId, syncStatus, remoteId, createdAt, updatedAt |
