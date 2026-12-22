# What the tests establish

Selected behaviors only. Read the fixture and assertions in the [test inventory](../generated/tests.md) before extrapolating. A listed case describes coverage, not a passing run.

| Scenario | Evidence | Scope |
| --- | --- | --- |
| Nequi outgoing send alert | `NequiPushTest.completeAndCollapsedSends` | Amount and direction for full and truncated text |
| Nequi incoming Bre-B alert | `NequiPushTest.breBReceiptExcludesSentencePeriod` | Amount, direction and destination hint |
| Nequi outgoing purchase push + SMS | `ReviewFlowTest.nequiEvidence` | Two pending rows share one candidate. The same test ingests a separate Bre-B receipt and checks zero official transactions. |
| Incoming Bre-B receipt + matching SMS | Gap | No dedicated pairing assertion identified. The Bre-B push lacks a counterparty. Check this separately from the purchase case. |
| BBVA login alert | `DatabasePipelineTest.bbvaLoginDoesNotCreateSourceOrReview` | No stored event or review |
| Spoken peso grouping | `SpanishVoiceParserTest.equivalentTranscriptions` | Includes narrow nonbreaking spaces |
| Arepa draft | `ReviewFlowTest.voiceArepa` | Synthetic transcript, grouped amount, category and no auto-save |
| Microphone and transcription quality | Manual | Use an authorized device with a Spanish model |
| Home filters and search | `ReviewFlowTest.chartOptions` | Filter panel visibility and Search selected state |
| Category icon choice | `ReviewFlowTest.categoryChoice` | Selection and persistence |
| Icon spacing and filter highlight | Manual | Inspect both languages and large fonts |
| Room upgrade | `MigrationChainTest.migrates v1 to v5 preserving data` | Seeded legacy database, records, tag links and backfills |
| Cloud backup round trip | `LocalBackupTest.roundTrip` | Disposable localhost only. Skips without a test key. |

Update the relevant row when assertions change. The automated check verifies references only.
