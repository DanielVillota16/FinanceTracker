# Home and transaction editing

[TransactionsViewModel](../../app/src/main/java/doug/financetracker/ui/screens/transactions/TransactionsViewModel.kt) combines filters and records. [TransactionsScreen](../../app/src/main/java/doug/financetracker/ui/screens/transactions/TransactionsScreen.kt) owns the list, filter controls, search and floating Add interaction. Keep row width stable when scrolling. Reselecting Home returns to the top.

Edit the [form](../../app/src/main/java/doug/financetracker/ui/screens/addtransaction/AddTransactionScreen.kt) and [view model](../../app/src/main/java/doug/financetracker/ui/screens/addtransaction/AddTransactionViewModel.kt) together. [PesoGrouping](../../app/src/main/java/doug/financetracker/ui/screens/addtransaction/PesoGrouping.kt) handles the display and caret. Preserve the $ prefix, grouped digits and integer storage. Date picker values represent UTC midnight for the selected calendar date. Follow [Format](../../app/src/main/java/doug/financetracker/util/Format.kt) when combining a date with local time.

Use [TransactionsFilterTest](../../app/src/test/java/doug/financetracker/transactions/TransactionsFilterTest.kt), PesoGroupingTest, FormatDateTest and emulator cases `groupedAmount`, `doubleSave`, `customDaysAndEdit`. Include both boundaries of a custom range.
