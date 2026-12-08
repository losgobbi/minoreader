package org.dev.minoreader.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import org.dev.minoreader.db.Feed
import org.dev.minoreader.sync.SyncStatus

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SettingsSubScaffold(
    title: String,
    onBack: () -> Unit,
    content: @Composable () -> Unit,
) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(title) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
            )
        },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
        ) { content() }
    }
}

@Composable
fun ManageFeedsScreen(vm: MainViewModel, onBack: () -> Unit) {
    val feeds by vm.feeds.collectAsState()
    var url by remember { mutableStateOf("") }
    var category by remember { mutableStateOf("") }
    var editing by remember { mutableStateOf<Feed?>(null) }

    SettingsSubScaffold("Manage feeds", onBack) {
        Text("Add feed", style = MaterialTheme.typography.titleMedium)
        OutlinedTextField(
            value = url,
            onValueChange = { url = it },
            label = { Text("RSS/Atom URL") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
        )
        OutlinedTextField(
            value = category,
            onValueChange = { category = it },
            label = { Text("Category (e.g. Tech, News)") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
        )
        Button(
            onClick = {
                vm.addFeed(url, category)
                url = ""
                category = ""
            },
            enabled = url.isNotBlank(),
            modifier = Modifier.padding(top = 8.dp),
        ) {
            Text("Add")
        }

        HorizontalDivider(modifier = Modifier.padding(vertical = 16.dp))

        Text("Feeds (${feeds.size})", style = MaterialTheme.typography.titleMedium)
        if (feeds.isEmpty()) {
            Text(
                "No feeds yet.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 8.dp),
            )
        }
        feeds.forEach { feed ->
            Row(
                modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(feed.title, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodyLarge)
                    Text(
                        "${feed.category} · ${feed.url}",
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                IconButton(onClick = { editing = feed }) {
                    Icon(Icons.Filled.Edit, contentDescription = "Edit feed")
                }
                IconButton(onClick = { vm.deleteFeed(feed.id) }) {
                    Icon(Icons.Filled.Delete, contentDescription = "Remove feed")
                }
            }
            HorizontalDivider()
        }

        editing?.let { feed ->
            EditFeedDialog(
                feed = feed,
                onDismiss = { editing = null },
                onSave = { newUrl, newTitle, newCategory ->
                    vm.updateFeed(feed.id, newUrl, newTitle, newCategory)
                    editing = null
                },
            )
        }
    }
}

@Composable
fun MutedWordsScreen(vm: MainViewModel, onBack: () -> Unit) {
    val blacklist by vm.blacklist.collectAsState()
    var newTerm by remember { mutableStateOf("") }

    SettingsSubScaffold("Muted words", onBack) {
        Text("Muted words (${blacklist.size})", style = MaterialTheme.typography.titleMedium)
        Text(
            "Hide unread and search items whose title contains any of these " +
                "words or phrases (case-insensitive).",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 4.dp),
        )
        Row(
            modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            OutlinedTextField(
                value = newTerm,
                onValueChange = { newTerm = it },
                label = { Text("Word or phrase") },
                singleLine = true,
                modifier = Modifier.weight(1f),
            )
            Button(
                onClick = {
                    vm.addBlacklistTerm(newTerm)
                    newTerm = ""
                },
                enabled = newTerm.isNotBlank(),
                modifier = Modifier.padding(start = 8.dp),
            ) {
                Text("Mute")
            }
        }
        if (blacklist.isEmpty()) {
            Text(
                "No muted words yet.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 8.dp),
            )
        }
        blacklist.forEach { term ->
            Row(
                modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    term,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.bodyLarge,
                    modifier = Modifier.weight(1f),
                )
                IconButton(onClick = { vm.removeBlacklistTerm(term) }) {
                    Icon(Icons.Filled.Delete, contentDescription = "Remove muted word")
                }
            }
            HorizontalDivider()
        }
    }
}

@Composable
fun SyncSettingsScreen(vm: MainViewModel, onBack: () -> Unit) {
    val syncStatus by vm.syncStatus.collectAsState()
    var syncOwner by remember { mutableStateOf(vm.syncOwner) }
    var syncRepo by remember { mutableStateOf(vm.syncRepo) }
    var syncToken by remember { mutableStateOf(vm.syncToken) }

    SettingsSubScaffold("Sync", onBack) {
        Text("Sync (private GitHub repo)", style = MaterialTheme.typography.titleMedium)
        Text(
            "Reads, favorites and feeds sync through a private repo. Paste a fine-grained token " +
                "with Contents read/write, scoped to that repo.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 4.dp),
        )
        OutlinedTextField(
            value = syncOwner,
            onValueChange = { syncOwner = it },
            label = { Text("Repo owner (e.g. losgobbi)") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
        )
        OutlinedTextField(
            value = syncRepo,
            onValueChange = { syncRepo = it },
            label = { Text("Repo name (e.g. minoreader-sync)") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
        )
        OutlinedTextField(
            value = syncToken,
            onValueChange = { syncToken = it },
            label = { Text("Access token (PAT)") },
            singleLine = true,
            visualTransformation = PasswordVisualTransformation(),
            modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
        )
        val syncReady = syncOwner.isNotBlank() && syncRepo.isNotBlank() && syncToken.isNotBlank()
        Row(
            modifier = Modifier.padding(top = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Button(
                onClick = { vm.saveSyncConfig(syncOwner, syncRepo, syncToken) },
                enabled = syncReady,
            ) { Text("Save") }
            OutlinedButton(
                onClick = {
                    vm.saveSyncConfig(syncOwner, syncRepo, syncToken)
                    vm.syncNow()
                },
                enabled = syncReady && syncStatus !is SyncStatus.Syncing,
            ) { Text("Sync now") }
        }
        SyncStatusLine(syncStatus)
    }
}

@Composable
fun AiSettingsScreen(onBack: () -> Unit) {
    SettingsSubScaffold("AI summaries", onBack) {
        Text("AI (summaries)", style = MaterialTheme.typography.titleMedium)
        Text(
            "Provider (Claude/OpenAI) and API key settings coming soon.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 8.dp),
        )
    }
}

@Composable
private fun SyncStatusLine(status: SyncStatus) {
    when (status) {
        SyncStatus.Idle -> Unit
        SyncStatus.Syncing -> Row(
            modifier = Modifier.padding(top = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
            Text("  Syncing…", style = MaterialTheme.typography.bodyMedium)
        }
        is SyncStatus.Ok -> Text(
            "Synced ✓",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.padding(top = 8.dp),
        )
        is SyncStatus.Error -> Text(
            status.message,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.error,
            modifier = Modifier.padding(top = 8.dp),
        )
    }
}

@Composable
private fun EditFeedDialog(
    feed: Feed,
    onDismiss: () -> Unit,
    onSave: (url: String, title: String, category: String) -> Unit,
) {
    var url by remember(feed.id) { mutableStateOf(feed.url) }
    var title by remember(feed.id) { mutableStateOf(feed.title) }
    var category by remember(feed.id) { mutableStateOf(feed.category) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Edit feed") },
        text = {
            Column {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Title") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = category,
                    onValueChange = { category = it },
                    label = { Text("Category") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                )
                OutlinedTextField(
                    value = url,
                    onValueChange = { url = it },
                    label = { Text("RSS/Atom URL") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onSave(url, title, category) },
                enabled = url.isNotBlank(),
            ) { Text("Save") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        },
    )
}
