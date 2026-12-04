package com.facet.music.feature.settings

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.BugReport
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Hub
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.facet.music.BuildConfig
import com.facet.music.R
import com.facet.music.core.diagnostics.CrashReporter
import com.facet.music.data.repository.AppSettings
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private const val SUPPORT_URL = "https://www.donationalerts.com/r/facetapp"
private const val LICENSES_URL = "https://github.com/Okzxs/Facet/blob/main/LICENSE"

@Composable
fun SettingsHubScreen(
    onBack: () -> Unit,
    onOpenStudio: () -> Unit,
    onOpenLanguage: () -> Unit,
    onOpenPlayback: () -> Unit,
    onOpenIntegrations: () -> Unit,
    onOpenPrivacy: () -> Unit,
    onOpenDiagnostics: () -> Unit,
    onOpenAbout: () -> Unit,
    onOpenAdvanced: () -> Unit,
) {
    val context = LocalContext.current
    var query by rememberSaveable { mutableStateOf("") }
    val q = query.trim().lowercase()
    val appearanceTitle = stringResource(R.string.settings_appearance)
    val appearanceHint = stringResource(R.string.settings_theme_hint)
    val languageTitle = stringResource(R.string.settings_language_section)
    val languageHint = stringResource(R.string.settings_language_hint)
    val playbackTitle = stringResource(R.string.settings_playback_title)
    val playbackHint = stringResource(R.string.settings_playback_hint)
    val integrationsTitle = stringResource(R.string.settings_integrations)
    val integrationsHint = stringResource(R.string.settings_integrations_hint)
    val privacyTitle = stringResource(R.string.settings_privacy_title)
    val privacyHint = stringResource(R.string.settings_privacy_hint)
    val diagnosticsTitle = stringResource(R.string.settings_diagnostics_title)
    val diagnosticsHint = stringResource(R.string.settings_diagnostics_hint)
    val aboutTitle = stringResource(R.string.settings_about_title)
    val aboutHint = stringResource(R.string.settings_about_hint)
    fun matches(vararg values: String): Boolean =
        q.isBlank() || values.any { it.lowercase().contains(q) }
    SettingsPage(
        title = stringResource(R.string.settings_title),
        subtitle = stringResource(R.string.settings_hub_subtitle),
        onBack = onBack,
    ) {
        item {
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 8.dp),
                singleLine = true,
                shape = MaterialTheme.shapes.large,
                placeholder = { Text(stringResource(R.string.settings_search_hint)) },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
            )
        }
        item {
            SettingsHubRow(
                icon = Icons.Rounded.Favorite,
                title = stringResource(R.string.settings_support_title),
                subtitle = stringResource(R.string.settings_support_hint),
                highlighted = true,
                onClick = {
                    runCatching {
                        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(SUPPORT_URL)))
                    }
                },
            )
        }
        item { HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp)) }
        if (matches(appearanceTitle, appearanceHint)) item {
            SettingsHubRow(Icons.Rounded.Palette, appearanceTitle, appearanceHint, onClick = onOpenStudio)
        }
        if (matches(languageTitle, languageHint)) item {
            SettingsHubRow(Icons.Rounded.Language, languageTitle, languageHint, onClick = onOpenLanguage)
        }
        if (matches(playbackTitle, playbackHint)) item {
            SettingsHubRow(Icons.Rounded.GraphicEq, playbackTitle, playbackHint, onClick = onOpenPlayback)
        }
        if (matches(integrationsTitle, integrationsHint)) item {
            SettingsHubRow(Icons.Rounded.Hub, integrationsTitle, integrationsHint, onClick = onOpenIntegrations)
        }
        if (matches(privacyTitle, privacyHint)) item {
            SettingsHubRow(Icons.Rounded.Shield, privacyTitle, privacyHint, onClick = onOpenPrivacy)
        }
        if (matches(diagnosticsTitle, diagnosticsHint)) item {
            SettingsHubRow(Icons.Rounded.BugReport, diagnosticsTitle, diagnosticsHint, onClick = onOpenDiagnostics)
        }
        if (matches(aboutTitle, aboutHint)) item {
            SettingsHubRow(Icons.Rounded.Info, aboutTitle, aboutHint, onClick = onOpenAbout)
        }
        item {
            TextButton(
                onClick = onOpenAdvanced,
                modifier = Modifier.padding(horizontal = 16.dp),
            ) {
                Text(stringResource(R.string.settings_advanced))
            }
        }
    }
}

@Composable
fun LanguageSettingsScreen(
    onBack: () -> Unit,
    viewModel: SettingsViewModel = hiltViewModel(),
) {
    val settings by viewModel.settings.collectAsState()
    SettingsPage(
        title = stringResource(R.string.settings_language_section),
        subtitle = stringResource(R.string.settings_language_hint),
        onBack = onBack,
    ) {
        item {
            Column(modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp)) {
                Text(
                    text = stringResource(R.string.settings_language),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Spacer(Modifier.height(12.dp))
                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    AppSettings.SUPPORTED_LANGUAGES.forEachIndexed { index, language ->
                        SegmentedButton(
                            selected = settings.appLanguage == language,
                            onClick = { viewModel.setAppLanguage(language) },
                            shape = SegmentedButtonDefaults.itemShape(index, AppSettings.SUPPORTED_LANGUAGES.size),
                        ) {
                            Text(languageLabel(language), maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
                Spacer(Modifier.height(26.dp))
                Text(
                    text = stringResource(R.string.settings_lyrics_translation_section),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = stringResource(R.string.settings_lyrics_translation_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    AppSettings.SUPPORTED_LANGUAGES.forEach { language ->
                        FilterChip(
                            selected = settings.lyricsTranslationLanguage == language,
                            onClick = { viewModel.setLyricsTranslationLanguage(language) },
                            label = { Text(languageLabel(language)) },
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun PlaybackSettingsScreen(
    onBack: () -> Unit,
    viewModel: SettingsViewModel = hiltViewModel(),
) {
    val settings by viewModel.settings.collectAsState()
    val cacheBytes by viewModel.cacheBytes.collectAsState()
    val cacheCount by viewModel.cacheCount.collectAsState()
    SettingsPage(
        title = stringResource(R.string.settings_playback_title),
        subtitle = stringResource(R.string.settings_playback_hint),
        onBack = onBack,
    ) {
        item {
            SwitchSetting(
                title = stringResource(R.string.settings_dynamic_cover),
                hint = stringResource(R.string.settings_dynamic_cover_hint),
                checked = settings.dynamicCoverColors,
                onCheckedChange = viewModel::setDynamicCoverColors,
            )
        }
        item {
            SwitchSetting(
                title = stringResource(R.string.settings_focus_resume_title),
                hint = stringResource(R.string.settings_focus_resume_hint),
                checked = settings.resumeAfterFocusLoss,
                onCheckedChange = viewModel::setResumeAfterFocusLoss,
            )
        }
        item {
            SwitchSetting(
                title = stringResource(R.string.settings_skip_silence),
                hint = stringResource(R.string.settings_skip_silence_hint),
                checked = settings.skipSilenceEnabled,
                onCheckedChange = viewModel::setSkipSilenceEnabled,
            )
        }
        item {
            Column(modifier = Modifier.padding(horizontal = 20.dp, vertical = 14.dp)) {
                Text(stringResource(R.string.settings_download_quality), style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(128, 256, 320).forEach { kbps ->
                        FilterChip(
                            selected = settings.downloadQualityKbps == kbps,
                            onClick = { viewModel.setDownloadQuality(kbps) },
                            label = { Text("$kbps") },
                        )
                    }
                }
                Spacer(Modifier.height(22.dp))
                Text(
                    text = stringResource(R.string.settings_cache_title),
                    style = MaterialTheme.typography.titleMedium,
                )
                Text(
                    text = if (cacheCount == 0) stringResource(R.string.settings_cache_empty) else stringResource(
                        R.string.settings_cache_summary,
                        "%.1f".format(Locale.US, cacheBytes / 1_048_576.0),
                        cacheCount,
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (cacheCount > 0) {
                    TextButton(onClick = viewModel::clearAudioCache) {
                        Text(stringResource(R.string.settings_cache_clear))
                    }
                }
            }
        }
    }
}

@Composable
fun IntegrationsSettingsScreen(
    onBack: () -> Unit,
    onOpenAdvanced: () -> Unit,
    viewModel: SettingsViewModel = hiltViewModel(),
) {
    val settings by viewModel.settings.collectAsState()
    SettingsPage(
        title = stringResource(R.string.settings_integrations),
        subtitle = stringResource(R.string.settings_integrations_hint),
        onBack = onBack,
    ) {
        item { IntegrationRow("Spotify", if (settings.isSpotifyConfigured) stringResource(R.string.settings_connected) else stringResource(R.string.settings_not_configured)) }
        item { IntegrationRow("SoundCloud", if (settings.soundcloudClientId.isNotBlank()) stringResource(R.string.settings_connected) else stringResource(R.string.settings_not_configured)) }
        item { IntegrationRow("YouTube", stringResource(R.string.settings_always_available)) }
        item {
            OutlinedButton(onClick = onOpenAdvanced, modifier = Modifier.padding(horizontal = 20.dp, vertical = 18.dp)) {
                Text(stringResource(R.string.settings_integrations_advanced))
            }
        }
    }
}

@Composable
fun PrivacySettingsScreen(
    onBack: () -> Unit,
    onOpenDiagnostics: () -> Unit,
    viewModel: SettingsViewModel = hiltViewModel(),
) {
    val settings by viewModel.settings.collectAsState()
    val context = LocalContext.current
    SettingsPage(
        title = stringResource(R.string.settings_privacy_title),
        subtitle = stringResource(R.string.settings_privacy_hint),
        onBack = onBack,
    ) {
        item {
            SwitchSetting(
                title = stringResource(R.string.settings_analytics_title),
                hint = stringResource(R.string.settings_analytics_hint),
                checked = settings.analyticsEnabled,
                onCheckedChange = viewModel::setAnalyticsEnabled,
            )
        }
        item {
            Column(modifier = Modifier.padding(horizontal = 20.dp, vertical = 14.dp)) {
                Text(
                    text = stringResource(R.string.settings_privacy_note),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(14.dp))
                Button(onClick = onOpenDiagnostics) {
                    Text(stringResource(R.string.settings_diagnostics_open))
                }
                Spacer(Modifier.height(8.dp))
                Text(
                    text = stringResource(R.string.settings_crash_count, CrashReporter.reports(context).size),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
fun DiagnosticsScreen(
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    var selected by remember { mutableStateOf<String?>(null) }
    val reports = remember { CrashReporter.reports(context) }
    SettingsPage(
        title = stringResource(R.string.settings_diagnostics_title),
        subtitle = stringResource(R.string.settings_diagnostics_hint),
        onBack = onBack,
    ) {
        item {
            Column(modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp)) {
                Text(
                    text = stringResource(R.string.settings_diagnostics_build, BuildConfig.VERSION_NAME, BuildConfig.VERSION_CODE),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(16.dp))
                if (reports.isEmpty()) {
                    Text(stringResource(R.string.settings_diagnostics_empty), style = MaterialTheme.typography.bodyMedium)
                } else {
                    reports.forEach { file ->
                        Text(
                            text = file.name.removeSuffix(".txt"),
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { selected = CrashReporter.read(file) }
                                .padding(vertical = 10.dp),
                        )
                    }
                    TextButton(onClick = { CrashReporter.clear(context) }) {
                        Text(stringResource(R.string.settings_diagnostics_clear))
                    }
                }
            }
        }
    }
    selected?.let { text ->
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { selected = null },
            confirmButton = {
                TextButton(onClick = {
                    val intent = Intent(Intent.ACTION_SEND).apply {
                        type = "text/plain"
                        putExtra(Intent.EXTRA_TEXT, text)
                    }
                    context.startActivity(Intent.createChooser(intent, null))
                }) { Text(stringResource(R.string.settings_diagnostics_share)) }
            },
            dismissButton = { TextButton(onClick = { selected = null }) { Text(stringResource(R.string.settings_licenses_close)) } },
            title = { Text(stringResource(R.string.settings_diagnostics_title)) },
            text = { Text(text, maxLines = 18, overflow = TextOverflow.Ellipsis) },
        )
    }
}

@Composable
fun AboutSettingsScreen(
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    SettingsPage(
        title = stringResource(R.string.settings_about_title),
        subtitle = stringResource(R.string.settings_about_hint),
        onBack = onBack,
    ) {
        item {
            Column(modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp)) {
                Text(stringResource(R.string.settings_version, BuildConfig.VERSION_NAME), style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(8.dp))
                Text(stringResource(R.string.settings_about_body), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(20.dp))
                Button(onClick = {
                    runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(SUPPORT_URL))) }
                }) { Text(stringResource(R.string.settings_support_title)) }
                TextButton(onClick = {
                    runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(LICENSES_URL))) }
                }) { Text(stringResource(R.string.settings_licenses)) }
            }
        }
    }
}

@Composable
private fun SettingsPage(
    title: String,
    subtitle: String,
    onBack: () -> Unit,
    content: androidx.compose.foundation.lazy.LazyListScope.() -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .padding(top = 8.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = null)
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.headlineSmall)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
        }
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(bottom = 32.dp),
            content = content,
        )
    }
}

@Composable
private fun SettingsHubRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    highlighted: Boolean = false,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 20.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Surface(
            modifier = Modifier.size(44.dp),
            shape = CircleShape,
            color = if (highlighted) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerLow,
        ) {
            Column(modifier = Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                Icon(icon, contentDescription = null, modifier = Modifier.size(21.dp))
            }
        }
        Spacer(Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f))
    }
}

@Composable
private fun SwitchSetting(
    title: String,
    hint: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) }
            .padding(horizontal = 20.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            Text(hint, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun IntegrationRow(name: String, status: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(name, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
        Text(status, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun languageLabel(language: String): String = when (language) {
    AppSettings.LANGUAGE_SYSTEM -> stringResource(R.string.settings_language_system)
    "ru" -> stringResource(R.string.settings_language_ru)
    else -> stringResource(R.string.settings_language_en)
}
