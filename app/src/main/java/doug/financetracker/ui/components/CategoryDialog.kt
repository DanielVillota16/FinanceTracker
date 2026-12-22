package doug.financetracker.ui.components

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import doug.financetracker.R
import doug.financetracker.domain.model.Tag
import doug.financetracker.ui.appContainer
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

@Composable
internal fun CategoryDialog(
    existing: Tag?, tags: List<Tag>, dismiss: () -> Unit, onSaved: (Long) -> Unit
) {
    val c = appContainer(LocalContext.current)
    val scope = rememberCoroutineScope()
    var name by rememberSaveable { mutableStateOf(existing?.name.orEmpty()) }
    var query by rememberSaveable { mutableStateOf("") }
    var choice by rememberSaveable { mutableStateOf<String?>(null) }
    var saving by remember { mutableStateOf(false) }
    var failed by remember { mutableStateOf(false) }
    val clean = name.trim().trimStart('#').trim()
    val duplicate = existing == null && tags.any { it.name.equals(clean, true) }
    val selected = choice ?: existing?.symbol()?.key ?: suggestedIcon(clean)
    val chosen = symbols.first { it.key == selected }
    val resources = LocalResources.current
    val matches = remember(query, LocalConfiguration.current.locales) {
        val needle = query.foldName()
        val suggestion = suggestedIcon(needle).takeUnless { it == "Category" }
        symbols.filter {
            it.key == suggestion || needle in it.key.lowercase() ||
                needle in resources.getString(it.label).foldName()
        }
    }
    Dialog(onDismissRequest = { if (!saving) dismiss() }) {
        Surface(shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.surfaceContainer) {
            Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(9.dp)) {
                Text(if (existing == null) stringResource(R.string.new_category)
                    else stringResource(R.string.choose_icon) + " · " + existing.name,
                    style = MaterialTheme.typography.titleLarge)
                if (existing == null) OutlinedTextField(
                    name, { name = it }, label = { Text(stringResource(R.string.category_name)) },
                    singleLine = true, isError = duplicate, modifier = Modifier.fillMaxWidth()
                )
                if (duplicate) Text(stringResource(R.string.category_exists), color = MaterialTheme.colorScheme.error)
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(chosen.image(), null, tint = MaterialTheme.colorScheme.primary)
                    Text(stringResource(chosen.label), style = MaterialTheme.typography.titleMedium)
                }
                OutlinedTextField(query, { query = it }, label = { Text(stringResource(R.string.find_icon)) },
                    singleLine = true, modifier = Modifier.fillMaxWidth())
                if (matches.isEmpty()) Text(stringResource(R.string.no_icon))
                key(query) {
                    LazyVerticalGrid(
                        columns = GridCells.Adaptive(48.dp),
                        modifier = Modifier.fillMaxWidth().height(228.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        items(matches, key = { it.key }) { icon ->
                            Box(contentAlignment = Alignment.Center) {
                                FilledTonalIconToggleButton(
                                    modifier = Modifier.size(48.dp),
                                    checked = selected == icon.key,
                                    onCheckedChange = { choice = icon.key }
                                ) { Icon(icon.image(), stringResource(icon.label)) }
                            }
                        }
                    }
                }
                if (failed) Text(stringResource(R.string.category_failed), color = MaterialTheme.colorScheme.error)
                Button(modifier = Modifier.fillMaxWidth(), enabled = clean.isNotBlank() && !duplicate && !saving,
                    onClick = {
                        saving = true
                        scope.launch {
                            try {
                                val id = existing?.id ?: c.tagRepository.getOrCreate(clean)
                                check(id > 0)
                                c.appSettings.setIcon(id, selected)
                                onSaved(id)
                            } catch (e: CancellationException) {
                                throw e
                            } catch (_: Exception) {
                                failed = true
                                saving = false
                            }
                        }
                    }) {
                    Text(stringResource(if (existing == null) R.string.create_category else R.string.action_save_changes))
                }
                TextButton(enabled = !saving, onClick = dismiss, modifier = Modifier.align(Alignment.CenterHorizontally)) {
                    Text(stringResource(R.string.action_cancel))
                }
            }
        }
    }
}
