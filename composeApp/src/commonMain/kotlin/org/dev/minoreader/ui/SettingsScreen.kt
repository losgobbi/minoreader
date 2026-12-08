package org.dev.minoreader.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CloudSync
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.VolumeOff
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.Modifier

enum class SettingsSection { Feeds, MutedWords, Sync, Ai }

internal const val AI_SUMMARY = "Coming soon"

internal fun feedsSummary(count: Int) = "$count feeds"

internal fun mutedSummary(count: Int) = "$count muted"

/** "owner/repo" once owner, repo and token are all set; otherwise "Not configured". */
internal fun syncSummary(owner: String, repo: String, token: String) =
    if (owner.isNotBlank() && repo.isNotBlank() && token.isNotBlank()) "$owner/$repo" else "Not configured"

/** Settings hub: one row per section, each opening its own screen. */
@Composable
fun SettingsScreen(vm: MainViewModel, onOpenSection: (SettingsSection) -> Unit) {
    val feeds by vm.feeds.collectAsState()
    val blacklist by vm.blacklist.collectAsState()

    val syncSummary = syncSummary(vm.syncOwner, vm.syncRepo, vm.syncToken)

    Column(modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        SettingsRow(Icons.Filled.Edit, "Manage feeds", feedsSummary(feeds.size)) { onOpenSection(SettingsSection.Feeds) }
        SettingsRow(Icons.Filled.VolumeOff, "Muted words", mutedSummary(blacklist.size)) { onOpenSection(SettingsSection.MutedWords) }
        SettingsRow(Icons.Filled.CloudSync, "Sync", syncSummary) { onOpenSection(SettingsSection.Sync) }
        SettingsRow(Icons.Filled.AutoAwesome, "AI summaries", AI_SUMMARY) { onOpenSection(SettingsSection.Ai) }
    }
}

@Composable
private fun SettingsRow(icon: ImageVector, title: String, summary: String, onClick: () -> Unit) {
    ListItem(
        headlineContent = { Text(title) },
        supportingContent = { Text(summary) },
        leadingContent = { Icon(icon, contentDescription = null) },
        trailingContent = { Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null) },
        modifier = Modifier.clickable(onClick = onClick),
    )
    HorizontalDivider()
}
