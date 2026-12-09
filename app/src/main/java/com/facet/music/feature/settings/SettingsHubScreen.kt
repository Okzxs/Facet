package com.facet.music.feature.settings

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.BugReport
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Hub
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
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
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.facet.music.BuildConfig
import com.facet.music.R
import com.facet.music.core.diagnostics.CrashReporter
import com.facet.music.core.spotify.SpotifyAuthState
import com.facet.music.core.ui.theme.cloudPress
import com.facet.music.core.ui.theme.springItemEntrance
import com.facet.music.data.repository.AppSettings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Locale

private const val SUPPORT_URL = "https://www.donationalerts.com/r/facetapp"
private const val LICENSES_URL = "https://github.com/Okzxs/Facet/blob/main/LICENSE"
private const val SPOTIFY_DASHBOARD_URL = "https://developer.spotify.com/dashboard"

private enum class HubDestination {
    STUDIO,
    LANGUAGE,
    PLAYBACK,
    INTEGRATIONS,
    PRIVACY,
    DIAGNOSTICS,
    ABOUT,
}

private data class HubSearchItem(
    val icon: ImageVector,
    val title: String,
    val subtitle: String,
    val keywords: String,
    val destination: HubDestination,
)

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

    val deepIndex = listOf(
        HubSearchItem(
            Icons.Rounded.Palette,
            stringResource(R.string.studio_themes),
            appearanceTitle,
            "тема темы theme classic cloud flow amoled акцент accent палитра palette шрифт font serif размер scale",
            HubDestination.STUDIO,
        ),
        HubSearchItem(
            Icons.Rounded.Palette,
            stringResource(R.string.studio_glass),
            appearanceTitle,
            "стекло liquid glass blur размытие прозрачность линза haze",
            HubDestination.STUDIO,
        ),
        HubSearchItem(
            Icons.Rounded.Palette,
            stringResource(R.string.studio_transitions),
            appearanceTitle,
            "переходы transition шторка sheet яндекс yandex spotify анимация док dock вкладки tabs плотность density",
            HubDestination.STUDIO,
        ),
        HubSearchItem(
            Icons.Rounded.Language,
            stringResource(R.string.settings_language),
            languageTitle,
            "язык language русский english перевод translation lyrics текст",
            HubDestination.LANGUAGE,
        ),
        HubSearchItem(
            Icons.Rounded.GraphicEq,
            stringResource(R.string.settings_dynamic_cover),
            playbackTitle,
            "обложка cover цвета динамические dynamic",
            HubDestination.PLAYBACK,
        ),
        HubSearchItem(
            Icons.Rounded.GraphicEq,
            stringResource(R.string.settings_skip_silence),
            playbackTitle,
            "тишина silence пропуск кроссфейд fade буфер buffer цензура uncensored фокус focus батарея battery фон background",
            HubDestination.PLAYBACK,
        ),
        HubSearchItem(
            Icons.Rounded.GraphicEq,
            stringResource(R.string.settings_cache_title),
            playbackTitle,
            "кэш cache очистить clear загрузка download качество quality kbps 128 256 320",
            HubDestination.PLAYBACK,
        ),
        HubSearchItem(
            Icons.Rounded.Hub,
            "Spotify & SoundCloud",
            integrationsTitle,
            "spotify спотифай soundcloud youtube oauth client id secret ключ ключи интеграции",
            HubDestination.INTEGRATIONS,
        ),
        HubSearchItem(
            Icons.Rounded.Shield,
            stringResource(R.string.settings_analytics_title),
            privacyTitle,
            "аналитика analytics приватность privacy статистика телеметрия",
            HubDestination.PRIVACY,
        ),
        HubSearchItem(
            Icons.Rounded.BugReport,
            diagnosticsTitle,
            diagnosticsHint,
            "краш краши crash ошибки error логи logs диагностика diagnostics",
            HubDestination.DIAGNOSTICS,
        ),
        HubSearchItem(
            Icons.Rounded.Info,
            aboutTitle,
            aboutHint,
            "версия version лицензии licenses о приложении about донат support поддержать",
            HubDestination.ABOUT,
        ),
    )

    fun openDestination(destination: HubDestination) {
        when (destination) {
            HubDestination.STUDIO -> onOpenStudio()
            HubDestination.LANGUAGE -> onOpenLanguage()
            HubDestination.PLAYBACK -> onOpenPlayback()
            HubDestination.INTEGRATIONS -> onOpenIntegrations()
            HubDestination.PRIVACY -> onOpenPrivacy()
            HubDestination.DIAGNOSTICS -> onOpenDiagnostics()
            HubDestination.ABOUT -> onOpenAbout()
        }
    }

    val searchMatches = if (q.isBlank()) {
        emptyList()
    } else {
        deepIndex.filter { item ->
            item.title.lowercase().contains(q) ||
                item.subtitle.lowercase().contains(q) ||
                item.keywords.contains(q)
        }
    }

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
                trailingIcon = if (query.isNotEmpty()) {
                    {
                        IconButton(onClick = { query = "" }) {
                            Icon(
                                Icons.Rounded.Close,
                                contentDescription = stringResource(R.string.settings_search_clear),
                            )
                        }
                    }
                } else {
                    null
                },
            )
        }

        if (q.isNotBlank()) {
            if (searchMatches.isEmpty()) {
                item {
                    Text(
                        text = stringResource(R.string.settings_search_empty),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 24.dp, vertical = 20.dp),
                    )
                }
            } else {
                searchMatches.forEach { entry ->
                    item {
                        SettingsHubRow(
                            icon = entry.icon,
                            title = entry.title,
                            subtitle = entry.subtitle,
                            onClick = { openDestination(entry.destination) },
                        )
                    }
                }
            }
        } else {
            item {
                Spacer(Modifier.height(6.dp))
                SettingsHubRow(
                    icon = Icons.Rounded.Favorite,
                    title = stringResource(R.string.settings_support_title),
                    subtitle = stringResource(R.string.settings_support_hint),
                    highlighted = true,
                    position = SettingsCardPosition.SINGLE,
                    onClick = {
                        runCatching {
                            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(SUPPORT_URL)))
                        }
                    },
                )
            }
            item { Spacer(Modifier.height(14.dp)) }
            item {
                SettingsHubRow(
                    icon = Icons.Rounded.Palette,
                    title = appearanceTitle,
                    subtitle = appearanceHint,
                    position = SettingsCardPosition.TOP,
                    onClick = onOpenStudio,
                )
            }
            item {
                SettingsHubRow(
                    icon = Icons.Rounded.Language,
                    title = languageTitle,
                    subtitle = languageHint,
                    position = SettingsCardPosition.BOTTOM,
                    onClick = onOpenLanguage,
                )
            }
            item { Spacer(Modifier.height(14.dp)) }
            item {
                SettingsHubRow(
                    icon = Icons.Rounded.GraphicEq,
                    title = playbackTitle,
                    subtitle = playbackHint,
                    position = SettingsCardPosition.TOP,
                    onClick = onOpenPlayback,
                )
            }
            item {
                SettingsHubRow(
                    icon = Icons.Rounded.Hub,
                    title = integrationsTitle,
                    subtitle = integrationsHint,
                    position = SettingsCardPosition.BOTTOM,
                    onClick = onOpenIntegrations,
                )
            }
            item { Spacer(Modifier.height(14.dp)) }
            item {
                SettingsHubRow(
                    icon = Icons.Rounded.Shield,
                    title = privacyTitle,
                    subtitle = privacyHint,
                    position = SettingsCardPosition.TOP,
                    onClick = onOpenPrivacy,
                )
            }
            item {
                SettingsHubRow(
                    icon = Icons.Rounded.BugReport,
                    title = diagnosticsTitle,
                    subtitle = diagnosticsHint,
                    position = SettingsCardPosition.MIDDLE,
                    onClick = onOpenDiagnostics,
                )
            }
            item {
                SettingsHubRow(
                    icon = Icons.Rounded.Info,
                    title = aboutTitle,
                    subtitle = aboutHint,
                    position = SettingsCardPosition.BOTTOM,
                    onClick = onOpenAbout,
                )
            }
            item {
                Spacer(Modifier.height(10.dp))
                TextButton(
                    onClick = onOpenAdvanced,
                    modifier = Modifier.padding(horizontal = 16.dp),
                ) {
                    Text(stringResource(R.string.settings_advanced))
                }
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
    val context = LocalContext.current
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
            SwitchSetting(
                title = stringResource(R.string.studio_prefer_uncensored),
                hint = stringResource(R.string.studio_prefer_uncensored_hint),
                checked = settings.preferUncensored,
                onCheckedChange = viewModel::setPreferUncensored,
            )
        }
        item {
            SwitchSetting(
                title = stringResource(R.string.queue_autoplay_title),
                hint = stringResource(R.string.queue_autoplay_subtitle),
                checked = settings.autoplayEnabled,
                onCheckedChange = viewModel::setAutoplayEnabled,
            )
        }
        item {
            SwitchSetting(
                title = stringResource(R.string.settings_loudness_norm_title),
                hint = stringResource(R.string.settings_loudness_norm_hint),
                checked = settings.loudnessNormalizationEnabled,
                onCheckedChange = viewModel::setLoudnessNormalizationEnabled,
            )
        }
        item {
            Column(modifier = Modifier.padding(horizontal = 20.dp, vertical = 14.dp)) {
                val crossfadeSeconds = (settings.fadeMs / 1000f).coerceIn(0f, 12f)
                val roundedSec = kotlin.math.round(crossfadeSeconds).toInt()
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = stringResource(R.string.studio_fade),
                        style = MaterialTheme.typography.titleMedium,
                    )
                    Surface(
                        shape = RoundedCornerShape(percent = 50),
                        color = if (roundedSec > 0) {
                            MaterialTheme.colorScheme.primaryContainer
                        } else {
                            MaterialTheme.colorScheme.surfaceContainerHigh
                        },
                    ) {
                        Text(
                            text = if (roundedSec == 0) {
                                stringResource(R.string.studio_fade_off)
                            } else {
                                stringResource(R.string.settings_crossfade_seconds, roundedSec)
                            },
                            style = MaterialTheme.typography.labelMedium,
                            color = if (roundedSec > 0) {
                                MaterialTheme.colorScheme.onPrimaryContainer
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
                        )
                    }
                }
                Spacer(Modifier.height(4.dp))
                Text(
                    text = stringResource(R.string.settings_crossfade_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(6.dp))
                Slider(
                    value = roundedSec.toFloat(),
                    onValueChange = { value ->
                        viewModel.setFadeMs(kotlin.math.round(value).toInt() * 1_000)
                    },
                    valueRange = 0f..12f,
                    steps = 11,
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = stringResource(R.string.studio_fade_off),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        text = stringResource(R.string.settings_crossfade_seconds, 6),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        text = stringResource(R.string.settings_crossfade_seconds, 12),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Spacer(Modifier.height(18.dp))
                Text(stringResource(R.string.studio_buffer), style = MaterialTheme.typography.titleMedium)
                Text(
                    text = stringResource(R.string.studio_buffer_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(
                        "SMALL" to R.string.studio_buffer_small,
                        "MEDIUM" to R.string.studio_buffer_medium,
                        "LARGE" to R.string.studio_buffer_large,
                    ).forEach { (profile, labelRes) ->
                        FilterChip(
                            selected = settings.audioBufferProfile == profile,
                            onClick = { viewModel.setAudioBufferProfile(profile) },
                            label = { Text(stringResource(labelRes)) },
                        )
                    }
                }
                Spacer(Modifier.height(18.dp))
                Text(stringResource(R.string.settings_download_quality), style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(128, 256, 320).forEach { kbps ->
                        FilterChip(
                            selected = settings.downloadQualityKbps == kbps,
                            onClick = { viewModel.setDownloadQuality(kbps) },
                            label = { Text("$kbps kbps") },
                        )
                    }
                }
                Spacer(Modifier.height(22.dp))
                Text(
                    text = stringResource(R.string.settings_cache_title),
                    style = MaterialTheme.typography.titleMedium,
                )
                Text(
                    text = if (cacheCount == 0) {
                        stringResource(R.string.settings_cache_empty)
                    } else {
                        stringResource(
                            R.string.settings_cache_summary,
                            "%.1f".format(Locale.US, cacheBytes / 1_048_576.0),
                            cacheCount,
                        )
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (cacheCount > 0) {
                    TextButton(onClick = viewModel::clearAudioCache) {
                        Text(stringResource(R.string.settings_cache_clear))
                    }
                }
                Spacer(Modifier.height(18.dp))
                Text(
                    text = stringResource(R.string.settings_background_section),
                    style = MaterialTheme.typography.titleMedium,
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = stringResource(R.string.settings_battery_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(8.dp))
                OutlinedButton(
                    onClick = {
                        runCatching {
                            context.startActivity(
                                Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS),
                            )
                        }.onFailure {
                            runCatching {
                                context.startActivity(
                                    Intent(
                                        Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                                        Uri.fromParts("package", context.packageName, null),
                                    ),
                                )
                            }
                        }
                    },
                ) {
                    Text(stringResource(R.string.settings_battery_open))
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
    val context = LocalContext.current
    val settings by viewModel.settings.collectAsState()
    val spotifyAuth by viewModel.spotifyAuth.collectAsState()
    val spotifyAuthUrl by viewModel.spotifyAuthUrl.collectAsState()
    val spotifyAuthError by viewModel.spotifyAuthError.collectAsState()

    var clientId by rememberSaveable(settings.spotifyClientId) {
        mutableStateOf(settings.spotifyClientId)
    }
    var clientSecret by rememberSaveable(settings.spotifyClientSecret) {
        mutableStateOf(settings.spotifyClientSecret)
    }
    var soundcloudClientId by rememberSaveable(settings.soundcloudClientId) {
        mutableStateOf(settings.soundcloudClientId)
    }
    val savedToast = stringResource(R.string.settings_saved)

    LaunchedEffect(spotifyAuthUrl) {
        val url = spotifyAuthUrl ?: return@LaunchedEffect
        viewModel.consumeSpotifyAuthUrl()
        runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) }
    }
    LaunchedEffect(spotifyAuthError) {
        if (spotifyAuthError) {
            viewModel.consumeSpotifyAuthError()
            Toast.makeText(context, context.getString(R.string.import_error_spotify_keys), Toast.LENGTH_SHORT).show()
        }
    }

    SettingsPage(
        title = stringResource(R.string.settings_integrations),
        subtitle = stringResource(R.string.settings_integrations_hint),
        onBack = onBack,
    ) {
        item {
            Column(modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("Spotify", style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
                    Text(
                        text = if (spotifyAuth.connected) {
                            spotifyAuth.displayName?.takeIf { it.isNotBlank() }
                                ?: stringResource(R.string.settings_spotify_connected)
                        } else if (settings.isSpotifyConfigured) {
                            stringResource(R.string.settings_connected)
                        } else {
                            stringResource(R.string.settings_spotify_not_connected)
                        },
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    text = stringResource(R.string.settings_spotify_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(12.dp))
                OutlinedTextField(
                    value = clientId,
                    onValueChange = { clientId = it },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    label = { Text(stringResource(R.string.settings_spotify_client_id)) },
                )
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = clientSecret,
                    onValueChange = { clientSecret = it },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    label = { Text(stringResource(R.string.settings_spotify_client_secret)) },
                )
                Spacer(Modifier.height(12.dp))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                ) {
                    FilledTonalButton(
                        onClick = {
                            viewModel.saveSpotifyCredentials(clientId.trim(), clientSecret.trim())
                            Toast.makeText(context, savedToast, Toast.LENGTH_SHORT).show()
                        },
                    ) {
                        Text(stringResource(R.string.settings_save))
                    }
                    if (spotifyAuth.connected) {
                        OutlinedButton(onClick = viewModel::signOutSpotify) {
                            Text(stringResource(R.string.spotify_sign_out))
                        }
                    } else {
                        Button(
                            enabled = clientId.isNotBlank(),
                            onClick = { viewModel.signInSpotify(clientId.trim(), clientSecret.trim()) },
                        ) {
                            Text(stringResource(R.string.spotify_sign_in))
                        }
                    }
                    TextButton(
                        onClick = {
                            runCatching {
                                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(SPOTIFY_DASHBOARD_URL)))
                            }
                        },
                    ) {
                        Text(stringResource(R.string.spotify_guide_open_dashboard))
                    }
                }
            }
        }

        item { HorizontalDivider(modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp)) }

        item {
            Column(modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("SoundCloud", style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
                    Text(
                        text = if (settings.soundcloudClientId.isNotBlank()) {
                            stringResource(R.string.settings_connected)
                        } else {
                            stringResource(R.string.settings_not_configured)
                        },
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    text = stringResource(R.string.settings_soundcloud_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(
                    value = soundcloudClientId,
                    onValueChange = { soundcloudClientId = it },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    label = { Text(stringResource(R.string.settings_soundcloud_client_id)) },
                )
                Spacer(Modifier.height(10.dp))
                FilledTonalButton(
                    onClick = {
                        viewModel.saveSoundCloudClientId(soundcloudClientId)
                        Toast.makeText(context, savedToast, Toast.LENGTH_SHORT).show()
                    },
                ) {
                    Text(stringResource(R.string.settings_save))
                }
            }
        }

        item { HorizontalDivider(modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp)) }

        item { IntegrationRow("YouTube", stringResource(R.string.settings_always_available)) }

        item {
            TextButton(
                onClick = onOpenAdvanced,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
            ) {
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
    var reportCount by remember { mutableStateOf(0) }
    LaunchedEffect(Unit) {
        reportCount = withContext(Dispatchers.IO) { CrashReporter.reports(context).size }
    }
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
                    text = stringResource(R.string.settings_crash_count, reportCount),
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
    val scope = rememberCoroutineScope()
    var selected by remember { mutableStateOf<String?>(null) }
    var reports by remember { mutableStateOf<List<File>>(emptyList()) }
    val copiedToast = stringResource(R.string.settings_diagnostics_copied)

    LaunchedEffect(Unit) {
        reports = withContext(Dispatchers.IO) { CrashReporter.reports(context) }
    }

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
                                .clickable {
                                    scope.launch {
                                        selected = withContext(Dispatchers.IO) { CrashReporter.read(file) }
                                    }
                                }
                                .padding(vertical = 10.dp),
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    TextButton(
                        onClick = {
                            scope.launch {
                                withContext(Dispatchers.IO) { CrashReporter.clear(context) }
                                reports = emptyList()
                                selected = null
                            }
                        },
                    ) {
                        Text(stringResource(R.string.settings_diagnostics_clear))
                    }
                }
            }
        }
    }
    selected?.let { text ->
        AlertDialog(
            onDismissRequest = { selected = null },
            confirmButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    TextButton(
                        onClick = {
                            val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                            clipboard?.setPrimaryClip(ClipData.newPlainText("crash", text))
                            Toast.makeText(context, copiedToast, Toast.LENGTH_SHORT).show()
                        },
                    ) { Text(stringResource(R.string.settings_diagnostics_copy)) }
                    TextButton(
                        onClick = {
                            val intent = Intent(Intent.ACTION_SEND).apply {
                                type = "text/plain"
                                putExtra(Intent.EXTRA_TEXT, text)
                            }
                            context.startActivity(Intent.createChooser(intent, null))
                        },
                    ) { Text(stringResource(R.string.settings_diagnostics_share)) }
                }
            },
            dismissButton = {
                TextButton(onClick = { selected = null }) {
                    Text(stringResource(R.string.settings_licenses_close))
                }
            },
            title = { Text(stringResource(R.string.settings_diagnostics_title)) },
            text = {
                Column(
                    modifier = Modifier
                        .heightIn(max = 360.dp)
                        .verticalScroll(rememberScrollState()),
                ) {
                    Text(
                        text = text,
                        style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                    )
                }
            },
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
    content: LazyListScope.() -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(top = 8.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onBack) {
                Icon(
                    Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = stringResource(R.string.settings_back),
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.headlineSmall)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
        }
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = 32.dp),
            content = content,
        )
    }
}

private enum class SettingsCardPosition { SINGLE, TOP, MIDDLE, BOTTOM }

@Composable
private fun SettingsHubRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    highlighted: Boolean = false,
    position: SettingsCardPosition = SettingsCardPosition.SINGLE,
) {
    val shape = when (position) {
        SettingsCardPosition.SINGLE -> androidx.compose.foundation.shape.RoundedCornerShape(22.dp)
        SettingsCardPosition.TOP -> androidx.compose.foundation.shape.RoundedCornerShape(
            topStart = 22.dp,
            topEnd = 22.dp,
            bottomStart = 6.dp,
            bottomEnd = 6.dp,
        )
        SettingsCardPosition.MIDDLE -> androidx.compose.foundation.shape.RoundedCornerShape(6.dp)
        SettingsCardPosition.BOTTOM -> androidx.compose.foundation.shape.RoundedCornerShape(
            topStart = 6.dp,
            topEnd = 6.dp,
            bottomStart = 22.dp,
            bottomEnd = 22.dp,
        )
    }
    val containerColor = if (highlighted) {
        MaterialTheme.colorScheme.primaryContainer
    } else {
        MaterialTheme.colorScheme.surfaceContainerLow
    }
    val titleColor = if (highlighted) {
        MaterialTheme.colorScheme.onPrimaryContainer
    } else {
        MaterialTheme.colorScheme.onSurface
    }
    val subtitleColor = if (highlighted) {
        MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.78f)
    } else {
        MaterialTheme.colorScheme.onSurfaceVariant
    }

    val interactionSource = remember { MutableInteractionSource() }
    Surface(
        onClick = onClick,
        interactionSource = interactionSource,
        shape = shape,
        color = containerColor,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 1.5.dp)
            .springItemEntrance(key = "hub_$title", index = 0, offsetDp = 24.dp, initialScale = 0.94f)
            .cloudPress(interactionSource, pressedScale = 0.94f),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 13.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Surface(
                modifier = Modifier.size(42.dp),
                shape = CircleShape,
                color = if (highlighted) {
                    MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.12f)
                } else {
                    MaterialTheme.colorScheme.secondaryContainer
                },
                contentColor = if (highlighted) {
                    MaterialTheme.colorScheme.onPrimaryContainer
                } else {
                    MaterialTheme.colorScheme.onSecondaryContainer
                },
            ) {
                Column(
                    modifier = Modifier.fillMaxSize(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    Icon(icon, contentDescription = null, modifier = Modifier.size(20.dp))
                }
            }
            Spacer(Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = titleColor,
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = subtitleColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                contentDescription = null,
                tint = subtitleColor.copy(alpha = 0.65f),
            )
        }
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
