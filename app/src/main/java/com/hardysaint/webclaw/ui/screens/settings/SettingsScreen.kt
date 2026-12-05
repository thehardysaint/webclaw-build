package com.hardysaint.webclaw.ui.screens.settings

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ArrowOutward
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.PrivacyTip
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.hardysaint.webclaw.BuildConfig
import com.hardysaint.webclaw.domain.model.ThemeMode
import com.hardysaint.webclaw.ui.components.BrandHeader

private enum class ClearTarget(val title: String, val message: String) {
    BROWSING("Clear viewing history?", "Recently opened media will be removed from this device."),
    SEARCH("Clear search history?", "Recent search queries will be removed from this device."),
}

@Composable
fun SettingsScreen(
    viewModel: SettingsViewModel,
    modifier: Modifier = Modifier,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var clearTarget by remember { mutableStateOf<ClearTarget?>(null) }

    Column(modifier = modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        Row(modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 12.dp)) {
            BrandHeader(title = "Settings", subtitle = "YOUR WEBCLAW, YOUR WAY")
        }
        SettingsSectionTitle("Appearance", Icons.Outlined.Palette)
        Card(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        ) {
            Column(Modifier.padding(16.dp)) {
                Text("Theme", style = MaterialTheme.typography.titleMedium)
                Text("Choose how WebClaw looks on this device.", color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
                Spacer(Modifier.size(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ThemeMode.entries.forEach { mode ->
                        FilterChip(
                            selected = state.themeMode == mode,
                            onClick = { viewModel.setThemeMode(mode) },
                            label = { Text(mode.label) },
                        )
                    }
                }
                HorizontalDivider(Modifier.padding(vertical = 12.dp))
                Text("Grid density", style = MaterialTheme.typography.titleMedium)
                Text("Columns shown in discovery and library grids.", color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
                Spacer(Modifier.size(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(2, 3, 4).forEach { columns ->
                        FilterChip(
                            selected = state.gridColumns == columns,
                            onClick = { viewModel.setGridColumns(columns) },
                            label = { Text("$columns columns") },
                        )
                    }
                }
            }
        }

        SettingsSectionTitle("Privacy", Icons.Outlined.PrivacyTip)
        Card(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        ) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("History is stored on this device", style = MaterialTheme.typography.titleMedium)
                Text(
                    "WebClaw does not include an account or analytics service. You can clear locally stored viewing and search history at any time.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodySmall,
                )
                OutlinedButton(onClick = { clearTarget = ClearTarget.BROWSING }, modifier = Modifier.fillMaxWidth()) {
                    Icon(Icons.Outlined.DeleteOutline, contentDescription = null)
                    Spacer(Modifier.size(8.dp))
                    Text("Clear viewing history")
                }
                OutlinedButton(onClick = { clearTarget = ClearTarget.SEARCH }, modifier = Modifier.fillMaxWidth()) {
                    Icon(Icons.Outlined.DeleteOutline, contentDescription = null)
                    Spacer(Modifier.size(8.dp))
                    Text("Clear search history")
                }
            }
        }

        SettingsSectionTitle("Discovery", Icons.Outlined.Tune)
        Card(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        ) {
            Column(Modifier.padding(16.dp)) {
                Text("Connected source", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.size(4.dp))
                Text("Wikimedia Commons · public search API · no API key required", style = MaterialTheme.typography.bodyMedium)
                Spacer(Modifier.size(8.dp))
                Text(
                    "Other provider integrations, offline downloads, and playback preferences are not part of this MVP yet.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        SettingsSectionTitle("About", Icons.Outlined.ArrowOutward)
        Card(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        ) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("WebClaw ${BuildConfig.VERSION_NAME}", style = MaterialTheme.typography.titleMedium)
                Text("A native window into the visual internet.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                Button(
                    onClick = {
                        runCatching {
                            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(BuildConfig.GITHUB_URL)))
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text("GitHub repository")
                    Spacer(Modifier.size(8.dp))
                    Icon(Icons.Outlined.ArrowOutward, contentDescription = null)
                }
                Text(
                    "Media remains hosted by its source. Review each item's source page for license and attribution requirements. App license: Apache-2.0.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        Spacer(Modifier.size(24.dp))
    }

    clearTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { clearTarget = null },
            title = { Text(target.title) },
            text = { Text(target.message) },
            confirmButton = {
                TextButton(onClick = {
                    when (target) {
                        ClearTarget.BROWSING -> viewModel.clearBrowsingHistory()
                        ClearTarget.SEARCH -> viewModel.clearSearchHistory()
                    }
                    clearTarget = null
                }) { Text("Clear", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = { TextButton(onClick = { clearTarget = null }) { Text("Cancel") } },
        )
    }
}

@Composable
private fun SettingsSectionTitle(title: String, icon: androidx.compose.ui.graphics.vector.ImageVector) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(start = 20.dp, end = 16.dp, top = 24.dp, bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
        Spacer(Modifier.size(10.dp))
        Text(title, style = MaterialTheme.typography.titleLarge)
    }
}
