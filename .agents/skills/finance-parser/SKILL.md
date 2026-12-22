---
name: finance-parser
description: Add or repair a FinanceTracker bank SMS or notification parser and validate routing, evidence and deduplication.
---

# Bank parser change

1. Start from [detection](../../../docs/features/bank-detection.md). Record the channel and expected direction, whole pesos, hints and confidence. Reproduce with synthetic names, amounts, dates and identifiers. Preserve separators, spacing and title boundaries.
2. Add a failing parser test and a negative case such as a login, a year or a missing amount. For a new sender or package, test allowlisting, registry priority and unrelated sources. Keep speech changes on the [voice route](../../../docs/features/voice-input.md).
3. Change the narrowest parser. Reuse CopAmountParser. A known notification parser can reject unrelated content before persistence. Check ambiguous evidence in [review](../../../docs/features/pending-review.md).
4. Run the parser and pipeline tests below. Check replay and cross-channel order when touching matching. Use the [emulator](../../../docs/development/emulator.md) for listener or UI changes.

```sh
./gradlew :app:testDebugUnitTest --tests 'doug.financetracker.parser.*' --tests '*DatabasePipelineTest' --tests 'doug.financetracker.correlation.*'
```

Report the failing example, negative control and observed row counts. Flag any format still needing device confirmation.
