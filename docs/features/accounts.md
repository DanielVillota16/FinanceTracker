# Accounts

[FinanceDatabase](../../app/src/main/java/doug/financetracker/data/local/database/FinanceDatabase.kt) seeds five owned accounts, including Cash. [RoomAccountRepository](../../app/src/main/java/doug/financetracker/data/repository/RoomAccountRepository.kt) persists changes from [Settings](../../app/src/main/java/doug/financetracker/ui/screens/settings/SettingsViewModel.kt). Keep existing IDs when editing so history and sync links remain attached.

[AccountResolver](../../app/src/main/java/doug/financetracker/domain/correlation/AccountResolver.kt) evaluates suffix and institution evidence and labels against owned accounts. Conflicting or ambiguous evidence needs a user choice. Cover unknown suffixes, repeated institutions and external accounts with [AccountResolverTest](../../app/src/test/java/doug/financetracker/correlation/AccountResolverTest.kt), AddPrefillTest and `customDaysAndEdit` on the emulator.
