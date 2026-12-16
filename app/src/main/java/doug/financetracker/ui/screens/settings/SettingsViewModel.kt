package doug.financetracker.ui.screens.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import doug.financetracker.domain.model.Account
import doug.financetracker.domain.model.Tag
import android.Manifest
import android.app.Application
import doug.financetracker.service.DailyBackup
import android.content.Context
import android.content.pm.PackageManager
import doug.financetracker.domain.repository.AccountRepository
import doug.financetracker.domain.repository.TagRepository
import doug.financetracker.domain.usecase.IngestSourceMessage
import doug.financetracker.service.notification.NotificationAccess
import doug.financetracker.service.sms.SmsHistoryImporter
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class SettingsUiState(
    val accounts: List<Account> = emptyList(),
    val tags: List<Tag> = emptyList()
)

class SettingsViewModel(
    private val app: Application,
    private val accounts: AccountRepository,
    private val tags: TagRepository,
    private val ingest: IngestSourceMessage,
    private val auth: doug.financetracker.data.remote.supabase.AuthRepository,
    private val sync: doug.financetracker.data.remote.supabase.SyncEngine,
    private val senders: doug.financetracker.data.local.preferences.SmsSenderSettings,
    private val reset: doug.financetracker.data.remote.supabase.ResetManager,
    private val appSettings: doug.financetracker.data.local.preferences.AppSettings
) : ViewModel() {

    val state: StateFlow<SettingsUiState> = combine(
        accounts.observeAccounts(),
        tags.observeTags()
    ) { accs, tgs -> SettingsUiState(accs, tgs) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), SettingsUiState())

    fun addAccount(name: String, institution: String, suffix: String) {
        val cleanName = name.trim()
        if (cleanName.isEmpty()) return
        viewModelScope.launch {
            accounts.create(
                Account(
                    name = cleanName,
                    institution = institution.trim().ifEmpty { cleanName },
                    identifierSuffix = suffix.trim().takeLast(4)
                )
            )
        }
    }

    fun editAccount(account: Account, name: String, institution: String, suffix: String) {
        if (name.isBlank() || (suffix.isNotEmpty() && !suffix.matches(Regex("[0-9]{4}")))) return
        viewModelScope.launch {
            val current = accounts.getById(account.id) ?: return@launch
            accounts.update(current.copy(
                name = name.trim(),
                institution = institution.trim().ifBlank { name.trim() },
                identifierSuffix = suffix
            ))
        }
    }

    fun deleteAccount(account: Account) {
        viewModelScope.launch { accounts.delete(account) }
    }

    fun setChart(chart: doug.financetracker.data.local.preferences.AppSettings.Chart) {
        viewModelScope.launch { appSettings.setChart(chart) }
    }

    fun deleteTag(tag: Tag) {
        viewModelScope.launch {
            tags.delete(tag)
            appSettings.setIcon(tag.id, null)
        }
    }

    /** Test-hook outcome as data; the screen composes the localized text. */
    sealed interface TestIngestResult {
        data object BlankInput : TestIngestResult
        data class Queued(val pendingId: Long) : TestIngestResult
        data object Duplicate : TestIngestResult
        data object Unsupported : TestIngestResult
        /** Unexpected failures stay raw (dev-facing, never translated). */
        data class Failed(val message: String) : TestIngestResult
    }

    private val _ingestResult = MutableStateFlow<TestIngestResult?>(null)
    val ingestResult: StateFlow<TestIngestResult?> = _ingestResult.asStateFlow()

    /** Dev/test hook until Phase 5 wires real SMS delivery into the same pipeline. */
    fun ingestTestMessage(sender: String, message: String) {
        val cleanSender = sender.trim()
        val cleanMessage = message.trim()
        if (cleanSender.isEmpty() || cleanMessage.isEmpty()) {
            _ingestResult.value = TestIngestResult.BlankInput
            return
        }
        viewModelScope.launch {
            _ingestResult.value = try {
                when (val r = ingest("SMS", cleanSender, cleanMessage)) {
                    is IngestSourceMessage.Result.Created ->
                        TestIngestResult.Queued(r.pendingId)
                    is IngestSourceMessage.Result.Duplicate ->
                        TestIngestResult.Duplicate
                    is IngestSourceMessage.Result.Unsupported ->
                        TestIngestResult.Unsupported
                }
            } catch (e: Exception) {
                TestIngestResult.Failed(e.message ?: "Ingest failed.")
            }
        }
    }

    fun clearIngestResult() {
        _ingestResult.value = null
    }

    private val _notificationEnabled = MutableStateFlow(false)
    val notificationEnabled: StateFlow<Boolean> = _notificationEnabled.asStateFlow()

    fun refreshNotificationStatus(context: Context) {
        _notificationEnabled.value = NotificationAccess.isListenerEnabled(context)
    }

    // SMS sources (Phase 5) -------------------------------------------------

    private val _smsGranted = MutableStateFlow(false)
    val smsGranted: StateFlow<Boolean> = _smsGranted.asStateFlow()

    /**
     * Live detection needs RECEIVE_SMS; the system only delivers the
     * SMS_RECEIVED broadcast to apps holding it. READ_SMS alone (enough for
     * historical import) leaves the receiver deaf — each permission is
     * granted individually, so both must be requested and tracked.
     */
    private val _liveSmsGranted = MutableStateFlow(false)
    val liveSmsGranted: StateFlow<Boolean> = _liveSmsGranted.asStateFlow()

    fun refreshSmsPermission() {
        _smsGranted.value = app.checkSelfPermission(Manifest.permission.READ_SMS) ==
            PackageManager.PERMISSION_GRANTED
        _liveSmsGranted.value = app.checkSelfPermission(Manifest.permission.RECEIVE_SMS) ==
            PackageManager.PERMISSION_GRANTED
    }

    sealed interface SmsImportState {
        data object Idle : SmsImportState
        data object Running : SmsImportState
        data class Done(val result: SmsHistoryImporter.Result) : SmsImportState
    }

    private val _smsImport = MutableStateFlow<SmsImportState>(SmsImportState.Idle)
    val smsImport: StateFlow<SmsImportState> = _smsImport.asStateFlow()

    /** Historical import over the same pipeline; safe to re-run (idempotent). */
    fun runSmsImport(daysBack: Long?) {
        if (_smsImport.value == SmsImportState.Running) return
        viewModelScope.launch {
            _smsImport.value = SmsImportState.Running
            val result = try {
                val extras = senders.observeExtraSenders().first()
                SmsHistoryImporter.importFromInbox(app, ingest, daysBack, extras)
            } catch (e: Exception) {
                SmsHistoryImporter.Result(error = e.message ?: "Import failed.")
            }
            _smsImport.value = SmsImportState.Done(result)
            refreshSmsPermission()
        }
    }

    fun clearSmsImport() {
        _smsImport.value = SmsImportState.Idle
    }

    // Extra SMS senders (user-managed allowlist additions) --------------------

    val extraSenders: StateFlow<Set<String>> = senders.observeExtraSenders()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptySet())

    fun addExtraSender(value: String) {
        viewModelScope.launch { senders.addSender(value) }
    }

    fun removeExtraSender(value: String) {
        viewModelScope.launch { senders.removeSender(value) }
    }

    // Supabase auth (Phase 7) ------------------------------------------------

    val authConfigured: Boolean get() = auth.isConfigured

    val authSession: StateFlow<doug.financetracker.data.remote.supabase.AuthRepository.Session?> =
        auth.observeSession()
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    private val _authError = MutableStateFlow<String?>(null)
    val authError: StateFlow<String?> = _authError.asStateFlow()

    private val _authBusy = MutableStateFlow(false)
    val authBusy: StateFlow<Boolean> = _authBusy.asStateFlow()

    fun signIn(email: String, password: String) = authAction {
        auth.signIn(email, password)
    }

    fun signUp(email: String, password: String) = authAction {
        auth.signUp(email, password)
    }

    fun signOut() {
        viewModelScope.launch {
            try {
                sync.exclusive {
                    DailyBackup.disable(app)
                    auth.signOut()
                }
                _authError.value = null
            } catch (e: Exception) {
                _authError.value = e.message ?: "Sign-out failed."
            }
        }
    }

    fun clearAuthError() {
        _authError.value = null
    }

    private fun authAction(block: suspend () -> Unit) {
        if (_authBusy.value) return
        viewModelScope.launch {
            _authBusy.value = true
            _authError.value = try {
                block()
                null
            } catch (e: Exception) {
                e.message ?: "Authentication failed."
            }
            _authBusy.value = false
        }
    }

    // Sync status (Phase 7) -------------------------------------------------

    val syncStatus: StateFlow<doug.financetracker.data.remote.supabase.SyncEngine.Status> =
        sync.status

    fun syncNow() {
        viewModelScope.launch { sync.syncNow() }
    }

    // App language ----------------------------------------------------------

    val appLanguage: StateFlow<doug.financetracker.data.local.preferences.AppSettings.AppLanguage> =
        appSettings.observeLanguage()
            .stateIn(
                viewModelScope,
                SharingStarted.WhileSubscribed(5_000),
                doug.financetracker.data.local.preferences.AppSettings.AppLanguage.SYSTEM
            )

    fun setAppLanguage(language: doug.financetracker.data.local.preferences.AppSettings.AppLanguage) {
        viewModelScope.launch {
            appSettings.setLanguage(language)
            doug.financetracker.data.local.preferences.applyAppLanguage(app, language)
        }
    }

    // Danger-zone reset ------------------------------------------------------

    sealed interface ResetState {
        data object Idle : ResetState
        data object Working : ResetState
        data class Done(val wipedRemote: Boolean) : ResetState
        data class Failed(val message: String) : ResetState
    }

    private val _resetCounts =
        MutableStateFlow<doug.financetracker.data.remote.supabase.ResetManager.LocalCounts?>(
            null
        )
    val resetCounts: StateFlow<doug.financetracker.data.remote.supabase.ResetManager.LocalCounts?> =
        _resetCounts.asStateFlow()

    private val _resetState: MutableStateFlow<ResetState> = MutableStateFlow(ResetState.Idle)
    val resetState: StateFlow<ResetState> = _resetState.asStateFlow()

    fun refreshResetCounts() {
        viewModelScope.launch {
            _resetCounts.value = try {
                reset.localCounts()
            } catch (_: Exception) {
                null
            }
        }
    }

    fun clearReset() {
        _resetState.value = ResetState.Idle
        _resetCounts.value = null
    }

    /**
     * Remote wipe (when requested) runs first so a failure leaves local data
     * intact; then local wipe + sign-out. Blocked while a sync is running.
     */
    fun resetAll(wipeRemote: Boolean) {
        if (_resetState.value == ResetState.Working) return
        if (sync.status.value == doug.financetracker.data.remote.supabase.SyncEngine.Status.Syncing) {
            _resetState.value = ResetState.Failed("Wait for the running sync to finish first.")
            return
        }
        viewModelScope.launch {
            _resetState.value = ResetState.Working
            _resetState.value = try {
                sync.exclusive {
                    DailyBackup.disable(app)
                    if (wipeRemote) reset.wipeRemote()
                    reset.wipeLocalData()
                    appSettings.clearIcons()
                    reset.signOut()
                }
                ResetState.Done(wipeRemote)
            } catch (e: Exception) {
                ResetState.Failed(e.message ?: "Reset failed; local data is intact.")
            }
        }
    }
}
