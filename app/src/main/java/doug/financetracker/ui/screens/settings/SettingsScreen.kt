package doug.financetracker.ui.screens.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import kotlinx.coroutines.launch
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import doug.financetracker.FinanceTrackerApp
import doug.financetracker.R
import doug.financetracker.domain.model.Account
import doug.financetracker.service.DailyBackup
import doug.financetracker.data.local.preferences.AppSettings.Chart
import doug.financetracker.service.notification.MonitoredPackages
import doug.financetracker.service.notification.NotificationAccess
import doug.financetracker.ui.appContainer
import doug.financetracker.ui.vmFactory

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    onOpenPending: () -> Unit,
    onResetDone: () -> Unit
) {
    val context = LocalContext.current
    val vm: SettingsViewModel = viewModel(
        factory = vmFactory {
            val c = appContainer(context)
            val app = context.applicationContext as FinanceTrackerApp
            SettingsViewModel(app, c.accountRepository, c.tagRepository, c.ingestSourceMessage, c.authRepository, c.syncEngine, c.smsSenderSettings, c.resetManager, c.appSettings)
        }
    )
    val chart by appContainer(context).appSettings.chart.collectAsStateWithLifecycle(Chart.OFF)
    val state by vm.state.collectAsStateWithLifecycle()
    val ingestResult by vm.ingestResult.collectAsStateWithLifecycle()
    val notificationEnabled by vm.notificationEnabled.collectAsStateWithLifecycle()
    val smsGranted by vm.smsGranted.collectAsStateWithLifecycle()
    val liveSmsGranted by vm.liveSmsGranted.collectAsStateWithLifecycle()
    val smsImport by vm.smsImport.collectAsStateWithLifecycle()
    val authSession by vm.authSession.collectAsStateWithLifecycle()
    val authBusy by vm.authBusy.collectAsStateWithLifecycle()
    val authError by vm.authError.collectAsStateWithLifecycle()
    val syncStatus by vm.syncStatus.collectAsStateWithLifecycle()
    val extraSenders by vm.extraSenders.collectAsStateWithLifecycle()
    val resetCounts by vm.resetCounts.collectAsStateWithLifecycle()
    val resetState by vm.resetState.collectAsStateWithLifecycle()
    val appLanguage by vm.appLanguage.collectAsStateWithLifecycle()
    var editing by remember { mutableStateOf<Account?>(null) }
    var category by remember { mutableStateOf<doug.financetracker.domain.model.Tag?>(null) }
    var creating by remember { mutableStateOf(false) }
    var showAddAccount by remember { mutableStateOf(false) }

    val smsPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { vm.refreshSmsPermission() }

    LaunchedEffect(Unit) {
        vm.refreshNotificationStatus(context.applicationContext)
        vm.refreshSmsPermission()
    }

    // Permissions can change while the app is backgrounded (user grants SMS in
    // the system dialog, toggles notification access in Settings), so refresh
    // on every resume — not just on first composition.
    androidx.lifecycle.compose.LocalLifecycleOwner.current.let { owner ->
        androidx.compose.runtime.DisposableEffect(owner) {
            val observer = androidx.lifecycle.LifecycleEventObserver { _, event ->
                if (event == androidx.lifecycle.Lifecycle.Event.ON_RESUME) {
                    vm.refreshNotificationStatus(context.applicationContext)
                    vm.refreshSmsPermission()
                }
            }
            owner.lifecycle.addObserver(observer)
            onDispose { owner.lifecycle.removeObserver(observer) }
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Text(stringResource(R.string.settings_title), style = MaterialTheme.typography.headlineSmall)
        }
        item {
            Text(stringResource(R.string.chart_title), style = MaterialTheme.typography.titleMedium)
            SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                Chart.entries.forEachIndexed { index, option ->
                    SegmentedButton(
                        selected = chart == option, onClick = { vm.setChart(option) },
                        shape = SegmentedButtonDefaults.itemShape(index, Chart.entries.size)
                    ) {
                        Text(stringResource(when (option) {
                            Chart.OFF -> R.string.chart_off
                            Chart.RING -> R.string.chart_ring
                            Chart.BARS -> R.string.chart_bars
                        }))
                    }
                }
            }
            if (chart == Chart.RING) Text(stringResource(R.string.chart_note),
                style = MaterialTheme.typography.bodySmall)
        }
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(stringResource(R.string.settings_accounts_title), style = MaterialTheme.typography.titleMedium)
                IconButton(onClick = { showAddAccount = true }) {
                    Icon(Icons.Filled.Add, contentDescription = stringResource(R.string.desc_add_account))
                }
            }
        }
        items(state.accounts, key = { it.id }) { account ->
            Card(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(account.displayLabel, style = MaterialTheme.typography.titleSmall)
                        Text(
                            account.institution,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(onClick = { editing = account }) {
                        Icon(Icons.Filled.Edit, contentDescription = stringResource(R.string.edit_named, account.name))
                    }
                    IconButton(onClick = { vm.deleteAccount(account) }) {
                        Icon(Icons.Filled.Delete, contentDescription = stringResource(R.string.desc_delete_account, account.name))
                    }
                }
            }
        }
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(R.string.filter_label_tags), Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
                IconButton(onClick = { creating = true }) {
                    Icon(Icons.Default.Add, stringResource(R.string.new_category))
                }
            }
            if (state.tags.isNotEmpty()) Text(stringResource(R.string.category_help), style = MaterialTheme.typography.bodySmall)
            Spacer(modifier = Modifier.height(4.dp))
            if (state.tags.isEmpty()) {
                Text(
                    stringResource(R.string.settings_tags_empty),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    state.tags.forEach { tag ->
                        AssistChip(
                            onClick = { category = tag },
                            leadingIcon = { doug.financetracker.ui.components.CategoryIcon(tag) },
                            label = { Text(tag.name) },
                            trailingIcon = {
                                IconButton(onClick = { vm.deleteTag(tag) }) {
                                    Icon(
                                        Icons.Filled.Delete,
                                        contentDescription = stringResource(R.string.desc_delete_tag, tag.name)
                                    )
                                }
                            }
                        )
                    }
                }
            }
        }
        item {
            Text(stringResource(R.string.settings_about_title), style = MaterialTheme.typography.titleMedium)
            Text(
                stringResource(R.string.settings_about_text),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        item {
            PendingBadgeSetting()
            NotificationSourcesCard(
                enabled = notificationEnabled,
                onRefresh = { vm.refreshNotificationStatus(context.applicationContext) },
                onOpenSettings = { NotificationAccess.openSystemSettings(context.applicationContext) }
            )
        }
        item {
            SmsSourcesCard(
                granted = smsGranted,
                liveGranted = liveSmsGranted,
                importState = smsImport,
                onGrant = {
                    smsPermissionLauncher.launch(
                        arrayOf(
                            android.Manifest.permission.READ_SMS,
                            android.Manifest.permission.RECEIVE_SMS
                        )
                    )
                },
                onImport = { days -> vm.runSmsImport(days) },
                onOpenPending = onOpenPending
            )
        }
        item {
            ExtraSendersCard(
                senders = extraSenders,
                onAdd = vm::addExtraSender,
                onRemove = vm::removeExtraSender
            )
        }
        item {
            SupabaseAuthCard(
                configured = vm.authConfigured,
                sessionEmail = authSession?.email,
                signedIn = authSession != null,
                busy = authBusy,
                error = authError,
                onSignIn = vm::signIn,
                onSignUp = vm::signUp,
                onSignOut = vm::signOut,
                onClearError = vm::clearAuthError
            )
        }
        val owner = authSession?.userId
        if (vm.authConfigured && owner != null) {
            item {
                var daily by remember(owner) { mutableStateOf(DailyBackup.enabled(context, owner)) }
                var failed by remember(owner) { mutableStateOf(false) }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(stringResource(R.string.daily_backup), Modifier.weight(1f))
                    androidx.compose.material3.Switch(checked = daily, onCheckedChange = { enable ->
                        if (!enable) DailyBackup.disable(context)
                        failed = enable && !DailyBackup.enable(context, owner)
                        daily = DailyBackup.enabled(context, owner)
                    })
                }
                if (failed) Text(stringResource(R.string.daily_failed), color = MaterialTheme.colorScheme.error)
                SyncCard(
                    status = syncStatus,
                    onSyncNow = vm::syncNow
                )
            }
        }
        item {
            if (doug.financetracker.data.local.preferences.isAppLanguageSwitchSupported()) {
                LanguageCard(
                    current = appLanguage,
                    onSelect = { language ->
                        vm.setAppLanguage(language)
                        (context as? android.app.Activity)?.recreate()
                    }
                )
            }
        }
        item {
            DangerZoneCard(
                counts = resetCounts,
                resetState = resetState,
                syncing = syncStatus == doug.financetracker.data.remote.supabase.SyncEngine.Status.Syncing,
                signedIn = authSession != null,
                onOpen = vm::refreshResetCounts,
                onConfirm = vm::resetAll,
                onDismiss = vm::clearReset,
                onDone = onResetDone
            )
        }
        item {
            IngestTestCard(
                result = ingestResult,
                onIngest = vm::ingestTestMessage,
                onClearResult = vm::clearIngestResult,
                onOpenPending = onOpenPending
            )
            Spacer(modifier = Modifier.height(32.dp))
        }
    }

    editing?.let { account ->
        AddAccountDialog(
            initial = account,
            onDismiss = { editing = null },
            onConfirm = { name, institution, suffix ->
                vm.editAccount(account, name, institution, suffix)
                editing = null
            }
        )
    }
    if (creating || category != null) {
        val close = { creating = false; category = null }
        doug.financetracker.ui.components.CategoryDialog(category, state.tags, close) { close() }
    }
    if (showAddAccount) {
        AddAccountDialog(
            onDismiss = { showAddAccount = false },
            onConfirm = { name, institution, suffix ->
                vm.addAccount(name, institution, suffix)
                showAddAccount = false
            }
        )
    }
}

@Composable
private fun SmsSourcesCard(
    granted: Boolean,
    liveGranted: Boolean,
    importState: SettingsViewModel.SmsImportState,
    onGrant: () -> Unit,
    onImport: (Long?) -> Unit,
    onOpenPending: () -> Unit
) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(stringResource(R.string.settings_sms_title), style = MaterialTheme.typography.titleMedium)
            val statusText = when {
                granted && liveGranted ->
                    stringResource(R.string.settings_sms_status_full)
                granted ->
                    stringResource(R.string.settings_sms_status_live_only)
                else -> stringResource(R.string.settings_sms_status_grant)
            }
            Text(
                statusText,
                style = MaterialTheme.typography.bodySmall,
                color = if (granted && liveGranted) MaterialTheme.colorScheme.primary
                else MaterialTheme.colorScheme.error
            )
            Text(
                stringResource(R.string.settings_sms_explainer),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (!granted || !liveGranted) {
                TextButton(onClick = onGrant) { Text(stringResource(R.string.action_grant_sms)) }
            }
            Text(stringResource(R.string.settings_import_title), style = MaterialTheme.typography.labelLarge)
            val running = importState == SettingsViewModel.SmsImportState.Running
            // FlowRow: same Easy-Mode overflow guard as the review buttons.
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                TextButton(
                    enabled = granted && !running,
                    onClick = { onImport(7L) }
                ) { Text(stringResource(R.string.settings_import_7d)) }
                TextButton(
                    enabled = granted && !running,
                    onClick = { onImport(30L) }
                ) { Text(stringResource(R.string.settings_import_30d)) }
                TextButton(
                    enabled = granted && !running,
                    onClick = { onImport(90L) }
                ) { Text(stringResource(R.string.settings_import_90d)) }
                TextButton(
                    enabled = granted && !running,
                    onClick = { onImport(null) }
                ) { Text(stringResource(R.string.settings_import_all)) }
            }
            when (importState) {
                SettingsViewModel.SmsImportState.Idle -> Unit
                SettingsViewModel.SmsImportState.Running -> Text(
                    stringResource(R.string.settings_import_running),
                    style = MaterialTheme.typography.bodySmall
                )
                is SettingsViewModel.SmsImportState.Done -> {
                    val r = importState.result
                    Text(
                        if (r.error != null) r.error
                        else stringResource(R.string.settings_import_summary, r.examined, r.created, r.duplicates, r.unsupported, r.skippedSenders),
                        style = MaterialTheme.typography.bodySmall
                    )
                    TextButton(onClick = onOpenPending) { Text(stringResource(R.string.action_view_pending)) }
                }
            }
        }
    }
}

@Composable
private fun SupabaseAuthCard(
    configured: Boolean,
    sessionEmail: String?,
    signedIn: Boolean,
    busy: Boolean,
    error: String?,
    onSignIn: (String, String) -> Unit,
    onSignUp: (String, String) -> Unit,
    onSignOut: () -> Unit,
    onClearError: () -> Unit
) {
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(stringResource(R.string.settings_auth_title), style = MaterialTheme.typography.titleMedium)
            if (!configured) {
                Text(
                    stringResource(R.string.settings_auth_unconfigured),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                return@Column
            }
            Text(
                if (signedIn) stringResource(R.string.settings_auth_signed_in, sessionEmail ?: stringResource(R.string.settings_auth_user))
                else stringResource(R.string.settings_auth_signed_out),
                style = MaterialTheme.typography.bodySmall,
                color = if (signedIn) MaterialTheme.colorScheme.primary
                else MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (!signedIn) {
                OutlinedTextField(
                    value = email,
                    onValueChange = { email = it; onClearError() },
                    label = { Text(stringResource(R.string.settings_auth_email)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = password,
                    onValueChange = { password = it; onClearError() },
                    label = { Text(stringResource(R.string.settings_auth_password)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                error?.let {
                    Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TextButton(
                        enabled = !busy && email.isNotBlank() && password.isNotBlank(),
                        onClick = { onSignIn(email, password) }
                    ) { Text(stringResource(R.string.action_sign_in)) }
                    TextButton(
                        enabled = !busy && email.isNotBlank() && password.isNotBlank(),
                        onClick = { onSignUp(email, password) }
                    ) { Text(stringResource(R.string.action_create_account)) }
                }
            } else {
                error?.let {
                    Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                }
                TextButton(enabled = !busy, onClick = onSignOut) { Text(stringResource(R.string.action_sign_out)) }
            }
        }
    }
}

@Composable
private fun SyncCard(
    status: doug.financetracker.data.remote.supabase.SyncEngine.Status,
    onSyncNow: () -> Unit
) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(stringResource(R.string.settings_sync_title), style = MaterialTheme.typography.titleMedium)
            val message = when (status) {
                doug.financetracker.data.remote.supabase.SyncEngine.Status.Idle ->
                    stringResource(R.string.settings_sync_idle)
                doug.financetracker.data.remote.supabase.SyncEngine.Status.NotConfigured ->
                    stringResource(R.string.settings_sync_not_configured)
                doug.financetracker.data.remote.supabase.SyncEngine.Status.SignedOut ->
                    stringResource(R.string.settings_sync_signed_out)
                doug.financetracker.data.remote.supabase.SyncEngine.Status.SessionExpired ->
                    stringResource(R.string.settings_sync_expired)
                doug.financetracker.data.remote.supabase.SyncEngine.Status.Syncing ->
                    stringResource(R.string.settings_sync_syncing)
                is doug.financetracker.data.remote.supabase.SyncEngine.Status.Success ->
                    stringResource(R.string.settings_sync_success, status.pushed, status.pulled) +
                        if (status.errors > 0) stringResource(R.string.settings_sync_success_errors, status.errors)
                        else stringResource(R.string.settings_sync_success_clean)
                is doug.financetracker.data.remote.supabase.SyncEngine.Status.Error ->
                    stringResource(R.string.settings_sync_error, status.message)
            }
            Text(
                message,
                style = MaterialTheme.typography.bodySmall,
                color = if (status is doug.financetracker.data.remote.supabase.SyncEngine.Status.Error) {
                    MaterialTheme.colorScheme.error
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                }
            )
            Text(
                stringResource(R.string.settings_sync_explainer),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            val firstError =
                (status as? doug.financetracker.data.remote.supabase.SyncEngine.Status.Success)
                    ?.firstError
            if (firstError != null) {
                Text(
                    // Trimmed: raw failures can embed the full request
                    // (headers, JWT). Enough to diagnose, nothing to leak.
                    stringResource(R.string.settings_sync_first_error, firstError.take(300)),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error
                )
            }
            TextButton(
                enabled = status != doug.financetracker.data.remote.supabase.SyncEngine.Status.Syncing,
                onClick = onSyncNow
            ) { Text(stringResource(R.string.action_sync_now)) }
        }
    }
}

@Composable
private fun ExtraSendersCard(
    senders: Set<String>,
    onAdd: (String) -> Unit,
    onRemove: (String) -> Unit
) {
    var draft by remember { mutableStateOf("") }
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(stringResource(R.string.settings_extra_title), style = MaterialTheme.typography.titleMedium)
            Text(
                stringResource(R.string.settings_extra_explainer),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            senders.sorted().forEach { sender ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(sender, style = MaterialTheme.typography.bodyMedium)
                    IconButton(onClick = { onRemove(sender) }) {
                        Icon(Icons.Filled.Delete, contentDescription = stringResource(R.string.desc_remove_sender, sender))
                    }
                }
            }
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = draft,
                    onValueChange = { draft = it },
                    label = { Text(stringResource(R.string.settings_extra_sender_id)) },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                TextButton(
                    enabled = draft.isNotBlank(),
                    onClick = { onAdd(draft); draft = "" }
                ) { Text(stringResource(R.string.action_add)) }
            }
        }
    }
}

@Composable
private fun LanguageCard(
    current: doug.financetracker.data.local.preferences.AppSettings.AppLanguage,
    onSelect: (doug.financetracker.data.local.preferences.AppSettings.AppLanguage) -> Unit
) {
    val options = listOf(
        doug.financetracker.data.local.preferences.AppSettings.AppLanguage.SYSTEM to
            stringResource(R.string.settings_lang_system),
        doug.financetracker.data.local.preferences.AppSettings.AppLanguage.ENGLISH to
            stringResource(R.string.settings_lang_english),
        doug.financetracker.data.local.preferences.AppSettings.AppLanguage.SPANISH to
            stringResource(R.string.settings_lang_spanish)
    )
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(stringResource(R.string.settings_lang_title), style = MaterialTheme.typography.titleMedium)
            SingleChoiceSegmentedButtonRow(
                modifier = Modifier.fillMaxWidth()
            ) {
                options.forEachIndexed { index, (language, label) ->
                    SegmentedButton(
                        selected = current == language,
                        onClick = { onSelect(language) },
                        shape = SegmentedButtonDefaults.itemShape(
                            index,
                            options.size
                        ),
                        label = { Text(label, maxLines = 1) }
                    )
                }
            }
        }
    }
}

@Composable
private fun DangerZoneCard(
    counts: doug.financetracker.data.remote.supabase.ResetManager.LocalCounts?,
    resetState: SettingsViewModel.ResetState,
    syncing: Boolean,
    signedIn: Boolean,
    onOpen: () -> Unit,
    onConfirm: (Boolean) -> Unit,
    onDismiss: () -> Unit,
    onDone: () -> Unit
) {
    var showDialog by remember { mutableStateOf(false) }
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.errorContainer
        )
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(stringResource(R.string.settings_danger_title), style = MaterialTheme.typography.titleMedium)
            Text(
                stringResource(R.string.settings_danger_subtitle),
                style = MaterialTheme.typography.bodySmall
            )
            TextButton(
                enabled = !syncing,
                onClick = {
                    onOpen()
                    showDialog = true
                }
            ) { Text(stringResource(R.string.settings_danger_button), color = MaterialTheme.colorScheme.error) }
        }
    }

    if (showDialog) {
        ResetDialog(
            counts = counts,
            resetState = resetState,
            signedIn = signedIn,
            onConfirm = onConfirm,
            onClose = {
                onDismiss()
                showDialog = false
            },
            onDone = {
                onDismiss()
                showDialog = false
                onDone()
            }
        )
    }
}

@Composable
private fun ResetDialog(
    counts: doug.financetracker.data.remote.supabase.ResetManager.LocalCounts?,
    resetState: SettingsViewModel.ResetState,
    signedIn: Boolean,
    onConfirm: (Boolean) -> Unit,
    onClose: () -> Unit,
    onDone: () -> Unit
) {
    var wipeRemote by remember { mutableStateOf(false) }
    var phrase by remember { mutableStateOf("") }
    val working = resetState == SettingsViewModel.ResetState.Working
    val done = resetState as? SettingsViewModel.ResetState.Done
    val failed = resetState as? SettingsViewModel.ResetState.Failed
    val phraseOk =
        phrase == stringResource(R.string.settings_reset_phrase_value)

    AlertDialog(
        onDismissRequest = { if (!working) onClose() },
        title = { Text(stringResource(R.string.settings_reset_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                when {
                    done != null -> Text(
                        if (done.wipedRemote) stringResource(R.string.settings_reset_done_remote)
                        else stringResource(R.string.settings_reset_done_local)
                    )
                    working -> {
                        androidx.compose.material3.CircularProgressIndicator()
                        Text(stringResource(R.string.settings_reset_working))
                    }
                    else -> {
                        Text(
                            (counts?.let {
                                    stringResource(
                                        R.string.settings_reset_counts,
                                        it.transactions, it.sourceEvents, it.candidates, it.tags
                                    )
                                } ?: stringResource(R.string.settings_reset_counts_fallback)) +
                                " " + stringResource(R.string.settings_reset_suffix)
                        )
                        if (signedIn) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Checkbox(
                                    checked = wipeRemote,
                                    onCheckedChange = { wipeRemote = it }
                                )
                                Text(
                                    stringResource(R.string.settings_reset_check_remote),
                                    style = MaterialTheme.typography.bodyMedium
                                )
                            }
                            if (!wipeRemote) {
                                Text(
                                    stringResource(R.string.settings_reset_remote_warning),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.error
                                )
                            }
                        } else {
                            Text(
                                stringResource(R.string.settings_reset_not_signed_in),
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                        failed?.let {
                            Text(it.message, color = MaterialTheme.colorScheme.error)
                        }
                        OutlinedTextField(
                            value = phrase,
                            onValueChange = { phrase = it },
                            label = { Text(stringResource(R.string.settings_reset_phrase_label, stringResource(R.string.settings_reset_phrase_value))) },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }
        },
        confirmButton = {
            if (done != null) {
                TextButton(onClick = onDone) { Text(stringResource(R.string.action_back_to_start)) }
            } else {
                TextButton(
                    enabled = !working && phraseOk,
                    onClick = { onConfirm(wipeRemote && signedIn) }
                ) { Text(stringResource(R.string.action_delete), color = MaterialTheme.colorScheme.error) }
            }
        },
        dismissButton = {
            if (!working && done == null) {
                TextButton(onClick = onClose) { Text(stringResource(R.string.action_cancel)) }
            }
        }
    )
}

@Composable
private fun IngestTestCard(
    result: SettingsViewModel.TestIngestResult?,
    onIngest: (String, String) -> Unit,
    onClearResult: () -> Unit,
    onOpenPending: () -> Unit
) {
    var sender by remember { mutableStateOf("Bancolombia") }
    var message by remember { mutableStateOf("") }
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(stringResource(R.string.settings_test_title), style = MaterialTheme.typography.titleMedium)
            Text(
                stringResource(R.string.settings_test_explainer),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            OutlinedTextField(
                value = sender, onValueChange = { sender = it; onClearResult() },
                label = { Text(stringResource(R.string.settings_test_sender)) }, singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = message, onValueChange = { message = it; onClearResult() },
                label = { Text(stringResource(R.string.settings_test_message)) }, minLines = 3,
                modifier = Modifier.fillMaxWidth()
            )
            result?.let {
                Text(
                    when (it) {
                        SettingsViewModel.TestIngestResult.BlankInput ->
                            stringResource(R.string.settings_test_blank)
                        is SettingsViewModel.TestIngestResult.Queued ->
                            stringResource(R.string.settings_test_queued, it.pendingId)
                        SettingsViewModel.TestIngestResult.Duplicate ->
                            stringResource(R.string.settings_test_duplicate)
                        SettingsViewModel.TestIngestResult.Unsupported ->
                            stringResource(R.string.settings_test_unsupported)
                        is SettingsViewModel.TestIngestResult.Failed -> it.message
                    },
                    style = MaterialTheme.typography.bodySmall
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TextButton(onClick = { onIngest(sender, message) }) { Text(stringResource(R.string.action_ingest)) }
                TextButton(onClick = onOpenPending) { Text(stringResource(R.string.action_view_pending)) }
            }
        }
    }
}

@Composable
private fun NotificationSourcesCard(
    enabled: Boolean,
    onRefresh: () -> Unit,
    onOpenSettings: () -> Unit
) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(stringResource(R.string.settings_notif_title), style = MaterialTheme.typography.titleMedium)
            Text(
                if (enabled) stringResource(R.string.settings_notif_on)
                else stringResource(R.string.settings_notif_off),
                style = MaterialTheme.typography.bodySmall,
                color = if (enabled) MaterialTheme.colorScheme.primary
                else MaterialTheme.colorScheme.error
            )
            MonitoredPackages.MONITORED.forEach { source ->
                Column {
                    Text(source.label, style = MaterialTheme.typography.bodyMedium)
                    Text(
                        source.packageName,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TextButton(onClick = onOpenSettings) { Text(stringResource(R.string.action_system_settings)) }
                TextButton(onClick = onRefresh) { Text(stringResource(R.string.action_refresh)) }
            }
        }
    }
}

@Composable
private fun AddAccountDialog(
    initial: Account? = null,
    onDismiss: () -> Unit,
    onConfirm: (String, String, String) -> Unit
) {
    var name by remember { mutableStateOf(initial?.name.orEmpty()) }
    var institution by remember { mutableStateOf(initial?.institution.orEmpty()) }
    var suffix by remember { mutableStateOf(initial?.identifierSuffix.orEmpty()) }
    AlertDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(
                enabled = name.isNotBlank() && (suffix.isEmpty() || suffix.length == 4),
                onClick = { onConfirm(name, institution, suffix) }
            ) { Text(stringResource(if (initial == null) R.string.action_add else R.string.action_save_changes)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) } },
        title = { Text(stringResource(if (initial == null) R.string.settings_account_add_title else R.string.edit_account)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = name, onValueChange = { name = it },
                    label = { Text(stringResource(R.string.settings_account_name)) }, singleLine = true
                )
                OutlinedTextField(
                    value = institution, onValueChange = { institution = it },
                    label = { Text(stringResource(R.string.settings_account_institution)) }, singleLine = true
                )
                OutlinedTextField(
                    value = suffix, onValueChange = { suffix = it.filter(Char::isDigit).take(4) },
                    label = { Text(stringResource(R.string.settings_account_suffix)) }, singleLine = true
                )
            }
        }
    )
}

@Composable
private fun PendingBadgeSetting() {
    val context = LocalContext.current
    val settings = appContainer(context).appSettings
    val enabled by settings.badgeEnabled.collectAsStateWithLifecycle(false)
    val scope = rememberCoroutineScope()
    val request = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        scope.launch { settings.enableBadge(it) }
    }
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(stringResource(R.string.badge_toggle), Modifier.weight(1f))
        androidx.compose.material3.Switch(checked = enabled, onCheckedChange = {
            if (it && android.os.Build.VERSION.SDK_INT >= 33) {
                request.launch(android.Manifest.permission.POST_NOTIFICATIONS)
            } else scope.launch { settings.enableBadge(it) }
        })
    }
}
