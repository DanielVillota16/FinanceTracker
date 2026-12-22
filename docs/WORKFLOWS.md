# WORKFLOWS.md

## 1. Live SMS capture → review

```text
SMS_RECEIVED broadcast
  ↓ SmsReceiver: action check, multipart join, blank check
  ↓ SupportedSmsSenders.isSupported(sender, DataStore extras) — fail-closed
  ↓ IngestSourceMessage("SMS", sender, body, smsTimestamp) on IO via goAsync
  ↓ fingerprint = sha256(norm(type|id|content|eventTime)); existing → Duplicate
  ↓ ParserRegistry.parse(raw, sender=sender) — sender ground truth, text fallback
  ↓ withTransaction: insertIgnore SourceEvent → PendingReview row → correlate
  ↓ Nequi cross-channel check, else CandidateMerger (purchase) else TransferMatcher (solo candidates) else new candidate
  ↓ Pending Review card (confirm/edit/dismiss, evidence expandable)
```

Edge cases: multipart reassembly; unknown sender → dropped before any row; unparseable shape → LOW+UNKNOWN review, never dropped silently; `RECEIVE_SMS` (not just `READ_SMS`) required for delivery — tracked separately in Settings with three-state text.

## 2. Historical SMS import → review

```text
Settings 7/30/90d/All → READ_SMS check
  ↓ SmsHistoryImporter.importFromInbox: inbox query ADDRESS,BODY,DATE_SENT,DATE ordered by DATE ASC, DATE>=since
  ↓ importRows (pure loop, oldest-first): blank skip → sender gate → ingest → tally
  ↓ check sent and legacy receipt fingerprints, then the same IngestSourceMessage pipeline (idempotent re-runs → Duplicate counts)
  ↓ summary: examined/new/duplicates/unsupported/other-senders
```

## 3. Notification capture → review

```text
onNotificationPosted → MonitoredPackages check → skip FLAG_ONGOING_EVENT
  ↓ title + (bigText ?: text), blank → drop
  ↓ IngestSourceMessage("NOTIFICATION", package, body, postTime) on IO
  ↓ NotificationParserRegistry.parserFor(package) → a known parser rejecting the alert stops ingestion before storage
  ↓ same correlate → review path; Wallet body has no date → postTime is event time
```

## 4. Manual add/edit

```text
Form state (formOnly + accounts + tags flows)
  ↓ type selector → dynamic account pickers (suppressed defaults on unmatched hints)
  ↓ validation: parseAmountToPesos, AccountFormError codes
  ↓ tagText split on ,; → resolveTagNames (getByName else insert)
  ↓ combineDateAndTime (UTC-midnight contract) → create (PENDING_UPLOAD) / update (PENDING_UPDATE)
  ↓ pending-save → pendingRepo.confirm links evidence; edit-mode delete available
```

## 5. Confirm from review

```text
One-tap confirm / bulk confirm / edit-prefill
  ↓ transfer candidate? → confirmTransfer (OUT+IN legs → one TRANSFER)
  ↓ else single snapshot: amount+date required; resolve hints+institution
  ↓ UNKNOWN → AmbiguousKind → OpenEdit; unresolvable → NeedsAccountSelection → OpenEdit
  ↓ create and confirm atomically → confirmation links ALL members to same tx id
```

Bulk: per-candidate try/catch counting confirmed/needsReview/failed → `BulkConfirmed` event; dismiss retires whole candidates (evidence kept).

## 6. Sync run

```text
syncNow (guarded: unconfigured → NotConfigured; no session → SignedOut;
         retrieveUserForCurrentSession returns HTTP 401 → SessionExpired)
  ↓ replay tombstones (delete remote, delete tombstone)
  ↓ push accounts → tags → transactions+links (claim remoteId locally first,
    natural-key adoption, save_finance_row RPC checks timestamps and replaces links atomically)
  ↓ pull UUID-ordered pages of accounts → tags → transactions with embedded links (newer wins,
    retry missing references, skip local tombstones, never apply remote deletes)
  ↓ Success(pushed, pulled, errors, firstError) — per-row isolation, retry next run
```

Auto-sync fires on app start (best-effort, swallowed). Signed-in users can run Sync now or enable the daily network job.

## 7. Reset

```text
Danger zone → live counts → optional remote wipe (session required, FK order,
  remote FIRST so failure leaves local intact)
  ↓ clearAllTables → reseed 5 defaults → signOut (extras senders kept)
  ↓ navigate to Transactions; snackbar confirmation
Restore path: sign in → sync FIRST (pure pull into empty DB) → then work queue
```

Failure modes: sync-running blocks reset; remote failure aborts with local intact; phrase mismatch disables Delete.

## Voice entry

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
