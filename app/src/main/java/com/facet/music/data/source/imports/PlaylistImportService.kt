package com.facet.music.data.source.imports

import android.util.Log
import com.facet.music.core.import.ImportError
import com.facet.music.core.import.ImportService
import com.facet.music.core.import.ImportedPlaylist
import com.facet.music.core.import.PlaylistLinkParseResult
import com.facet.music.core.import.PlaylistLinkParser
import com.facet.music.core.import.PlaylistPayloadParser
import com.facet.music.core.import.ProfileLinkParser
import com.facet.music.core.import.ProfilePlaylist
import com.facet.music.core.network.ApiClient
import com.facet.music.core.network.NewPipeDownloader
import com.facet.music.core.network.RateLimiter
import com.facet.music.core.network.RateLimiterKeys
import com.facet.music.core.network.SourceRateLimiter
import com.facet.music.core.util.rethrowCancellation
import com.facet.music.data.model.Source
import com.facet.music.data.model.Track
import com.facet.music.data.source.external.SpotifyProvider
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import okhttp3.Request
import org.schabi.newpipe.extractor.ServiceList
import org.schabi.newpipe.extractor.channel.ChannelInfo
import org.schabi.newpipe.extractor.StreamingService
import org.schabi.newpipe.extractor.playlist.PlaylistInfoItem
import org.schabi.newpipe.extractor.stream.StreamInfoItem
import javax.inject.Inject
import javax.inject.Singleton

sealed interface PlaylistImportResult {
    data class Success(val playlist: ImportedPlaylist) : PlaylistImportResult

    data class Failure(
        val error: ImportError,
        val message: String,
    ) : PlaylistImportResult
}

sealed interface ProfileImportResult {
    data class Success(val playlists: List<ProfilePlaylist>) : ProfileImportResult
    data class Failure(val error: ImportError, val message: String) : ProfileImportResult
}

interface PlaylistImportService {

    suspend fun load(link: String): PlaylistImportResult

    suspend fun loadProfile(link: String): ProfileImportResult
}

@Singleton
class PlaylistImportServiceImpl @Inject constructor(
    @ApiClient private val client: OkHttpClient,
    private val json: Json,
    private val spotifyProvider: SpotifyProvider,
    @SourceRateLimiter(RateLimiterKeys.DEEZER) private val deezerRateLimiter: RateLimiter,
    private val newPipeDownloader: NewPipeDownloader,
) : PlaylistImportService {

    override suspend fun load(link: String): PlaylistImportResult =
        withContext(Dispatchers.IO) {
            when (val parsed = PlaylistLinkParser.parse(link)) {
                is PlaylistLinkParseResult.Failure -> PlaylistImportResult.Failure(
                    error = parsed.error,
                    message = parsed.message,
                )
                is PlaylistLinkParseResult.Success -> loadParsed(parsed)
            }
        }

    private suspend fun loadParsed(link: PlaylistLinkParseResult.Success): PlaylistImportResult =
        when (link.service) {
            ImportService.SPOTIFY -> loadSpotify(link.id)
            ImportService.DEEZER -> loadDeezer(link.id)
            ImportService.YANDEX -> failure(
                ImportError.YANDEX_UNSUPPORTED,
                "Импорт плейлистов Яндекс Музыки недоступен: нужен закрытый API",
            )
            ImportService.YOUTUBE -> loadWithNewPipe(
                service = ServiceList.YouTube,
                url = "https://www.youtube.com/playlist?list=${link.id}",
                importService = ImportService.YOUTUBE,
            )
            ImportService.SOUNDCLOUD -> loadWithNewPipe(
                service = ServiceList.SoundCloud,
                url = link.id,
                importService = ImportService.SOUNDCLOUD,
            )
        }

    private suspend fun loadWithNewPipe(
        service: StreamingService,
        url: String,
        importService: ImportService,
    ): PlaylistImportResult = try {
        withTimeout(NEWPIPE_TIMEOUT_MS) {
            newPipeDownloader.withCancellation {
                runCatching {
                    val handler = service.playlistLHFactory.fromUrl(url)
                    val extractor = service.getPlaylistExtractor(handler)
                    extractor.fetchPage()

                    val items = mutableListOf<StreamInfoItem>()
                    var page = extractor.initialPage
                    items += page.items.filterIsInstance<StreamInfoItem>()
                    var pages = 1
                    while (pages < MAX_NEWPIPE_PAGES && page.hasNextPage()) {
                        page = extractor.getPage(page.nextPage)
                        items += page.items.filterIsInstance<StreamInfoItem>()
                        pages++
                    }

                    val tracks = items.mapNotNull { it.toImportedTrack(importService) }
                    successOrEmpty(
                        extractor.name,
                        importService,
                        tracks,
                        isIncomplete = pages == MAX_NEWPIPE_PAGES && page.hasNextPage(),
                    )
                }.rethrowCancellation()
                    .getOrElse { error -> networkFailure(error) }
            }
        }
    } catch (e: TimeoutCancellationException) {
        failure(ImportError.NETWORK, "Импорт занял слишком много времени")
    } catch (e: CancellationException) {
        throw e
    }

    private fun StreamInfoItem.toImportedTrack(service: ImportService): Track? {
        if (url.isBlank() || name.isBlank()) return null
        return Track(
            id = url,
            source = if (service == ImportService.YOUTUBE) Source.YOUTUBE else Source.SOUNDCLOUD,
            title = name,
            artist = uploaderName.orEmpty().ifBlank { UNKNOWN_ARTIST },
            artistUrl = uploaderUrl?.takeIf { it.isNotBlank() },
            artworkUrl = thumbnails.lastOrNull()?.url,
            streamUrl = null,
            durationMs = duration.coerceAtLeast(0L) * 1_000L,
            genre = null,
            transcodingUrl = url,
        )
    }

    private suspend fun loadSpotify(playlistId: String): PlaylistImportResult {
        if (!spotifyProvider.isConfigured()) {
            return failure(ImportError.SPOTIFY_NOT_CONFIGURED, SPOTIFY_NOT_CONFIGURED_MESSAGE)
        }
        return spotifyProvider.fetchPlaylist(playlistId).fold(
            onSuccess = { playlist ->
                successOrEmpty(playlist.name, ImportService.SPOTIFY, playlist.tracks)
            },
            onFailure = { error -> networkFailure(error) },
        )
    }

    private suspend fun loadDeezer(playlistId: String): PlaylistImportResult =
        runCatching {
            val body = deezerRateLimiter.acquire {
                requestBody("$DEEZER_PLAYLIST_URL$playlistId")
            }
            val playlist = PlaylistPayloadParser.deezerPlaylist(body, json)
            successOrEmpty(playlist.name, ImportService.DEEZER, playlist.tracks)
        }.rethrowCancellation()
            .getOrElse { error -> networkFailure(error) }

    private fun successOrEmpty(
        name: String,
        service: ImportService,
        tracks: List<Track>,
        isIncomplete: Boolean = false,
    ): PlaylistImportResult =
        if (tracks.isEmpty()) {
            failure(ImportError.EMPTY_PLAYLIST, "В плейлисте нет треков")
        } else {
            PlaylistImportResult.Success(ImportedPlaylist(name, service, tracks, isIncomplete))
        }

    private fun networkFailure(error: Throwable): PlaylistImportResult {
        Log.w(TAG, "Импорт плейлиста не удался: ${error.message}", error)
        return failure(
            error = ImportError.NETWORK,
            message = error.message ?: "Не удалось загрузить плейлист",
        )
    }

    private fun failure(error: ImportError, message: String): PlaylistImportResult.Failure =
        PlaylistImportResult.Failure(error = error, message = message)

    private fun requestBody(url: String): String {
        val request = Request.Builder()
            .url(url)
            .header("Accept", "application/json")
            .build()
        client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) error("HTTP ${response.code} для $url")
            return response.body?.string().orEmpty()
        }
    }

    override suspend fun loadProfile(link: String): ProfileImportResult =
        withContext(Dispatchers.IO) {
            val parsed = ProfileLinkParser.parse(link)
                ?: return@withContext ProfileImportResult.Failure(
                    ImportError.UNSUPPORTED_LINK,
                    "Ссылка должна вести на профиль Spotify или SoundCloud",
                )
            when (parsed.service) {
                ImportService.SPOTIFY -> loadSpotifyProfile(parsed.id)
                ImportService.SOUNDCLOUD -> loadSoundCloudProfile(parsed.id)
                ImportService.YOUTUBE -> loadYouTubeProfile(parsed.id)
                else -> ProfileImportResult.Failure(
                    ImportError.UNSUPPORTED_LINK,
                    "Импорт профилей этого сервиса не поддерживается",
                )
            }
        }

    private suspend fun loadYouTubeProfile(channelUrl: String): ProfileImportResult = try {
        withTimeout(NEWPIPE_TIMEOUT_MS) {
            newPipeDownloader.withCancellation {
                runCatching {
                    val service = ServiceList.YouTube
                    val channel = ChannelInfo.getInfo(service, channelUrl)
                    val tab = channel.tabs.firstOrNull { handler ->
                        handler.contentFilters.any { it.contains("playlist", ignoreCase = true) }
                    } ?: channel.tabs.firstOrNull()
                        ?: return@runCatching ProfileImportResult.Failure(
                            ImportError.EMPTY_PLAYLIST,
                            NO_PUBLIC_PLAYLISTS,
                        )
                    val extractor = service.getChannelTabExtractor(tab)
                    extractor.fetchPage()
                    val playlists = extractor.initialPage.items
                        .filterIsInstance<PlaylistInfoItem>()
                        .map { item ->
                            ProfilePlaylist(
                                service = ImportService.YOUTUBE,
                                id = item.url,
                                url = item.url,
                                name = item.name,
                                coverUrl = item.thumbnails.lastOrNull()?.url,
                                trackCount = item.streamCount.toInt(),
                            )
                        }
                    if (playlists.isEmpty()) {
                        ProfileImportResult.Failure(ImportError.EMPTY_PLAYLIST, NO_PUBLIC_PLAYLISTS)
                    } else {
                        ProfileImportResult.Success(playlists)
                    }
                }.rethrowCancellation()
                    .getOrElse { error ->
                        ProfileImportResult.Failure(
                            ImportError.NETWORK,
                            error.message ?: "Не удалось загрузить канал YouTube",
                        )
                    }
            }
        }
    } catch (e: TimeoutCancellationException) {
        ProfileImportResult.Failure(ImportError.NETWORK, "Импорт занял слишком много времени")
    } catch (e: CancellationException) {
        throw e
    }

    private suspend fun loadSpotifyProfile(userId: String): ProfileImportResult {
        if (!spotifyProvider.isConfigured()) {
            return ProfileImportResult.Failure(
                ImportError.SPOTIFY_NOT_CONFIGURED,
                SPOTIFY_NOT_CONFIGURED_MESSAGE,
            )
        }
        return spotifyProvider.fetchUserPlaylists(userId).fold(
            onSuccess = { playlists ->
                if (playlists.isEmpty()) {
                    ProfileImportResult.Failure(ImportError.EMPTY_PLAYLIST, NO_PUBLIC_PLAYLISTS)
                } else {
                    ProfileImportResult.Success(
                        playlists.map { playlist ->
                            ProfilePlaylist(
                                service = ImportService.SPOTIFY,
                                id = playlist.id,
                                url = "https://open.spotify.com/playlist/${playlist.id}",
                                name = playlist.name,
                                coverUrl = playlist.coverUrl,
                                trackCount = playlist.trackCount,
                            )
                        },
                    )
                }
            },
            onFailure = { error ->
                ProfileImportResult.Failure(ImportError.NETWORK, error.message.orEmpty())
            },
        )
    }

    private suspend fun loadSoundCloudProfile(profileUrl: String): ProfileImportResult = try {
        withTimeout(NEWPIPE_TIMEOUT_MS) {
            newPipeDownloader.withCancellation {
                runCatching {
                    val service = ServiceList.SoundCloud
                    val handler = service.channelLHFactory.fromUrl(profileUrl)
                    val extractor = service.getChannelExtractor(handler)
                    extractor.fetchPage()

                    val found = LinkedHashMap<String, ProfilePlaylist>()
                    for (tab in extractor.tabs) {
                        val tabExtractor = runCatching {
                            service.getChannelTabExtractor(tab)
                        }.getOrNull() ?: continue
                        tabExtractor.fetchPage()
                        var page = tabExtractor.initialPage
                        var pages = 1
                        while (true) {
                            page.items.filterIsInstance<PlaylistInfoItem>().forEach { item ->
                                if (item.url.isNotBlank() && item.name.isNotBlank()) {
                                    found.putIfAbsent(
                                        item.url,
                                        ProfilePlaylist(
                                            service = ImportService.SOUNDCLOUD,
                                            id = item.url,
                                            url = item.url,
                                            name = item.name,
                                            coverUrl = item.thumbnails.lastOrNull()?.url,
                                            trackCount = item.streamCount.coerceAtLeast(0L).toInt(),
                                        ),
                                    )
                                }
                            }
                            if (!page.hasNextPage() || pages >= MAX_NEWPIPE_PAGES) break
                            page = tabExtractor.getPage(page.nextPage)
                            pages++
                        }
                    }
                    if (found.isEmpty()) {
                        ProfileImportResult.Failure(ImportError.EMPTY_PLAYLIST, NO_PUBLIC_PLAYLISTS)
                    } else {
                        ProfileImportResult.Success(found.values.toList())
                    }
                }.rethrowCancellation()
                    .getOrElse { error ->
                        ProfileImportResult.Failure(ImportError.NETWORK, error.message.orEmpty())
                    }
            }
        }
    } catch (e: TimeoutCancellationException) {
        ProfileImportResult.Failure(ImportError.NETWORK, "Импорт занял слишком много времени")
    } catch (e: CancellationException) {
        throw e
    }

    private companion object {
        const val TAG = "PlaylistImportService"

        const val MAX_NEWPIPE_PAGES = 5
        const val NEWPIPE_TIMEOUT_MS = 20_000L
        const val UNKNOWN_ARTIST = "Unknown artist"
        const val DEEZER_PLAYLIST_URL = "https://api.deezer.com/playlist/"
        const val SPOTIFY_NOT_CONFIGURED_MESSAGE = "Добавьте ключи Spotify в настройках"
        const val NO_PUBLIC_PLAYLISTS = "В профиле нет публичных плейлистов"
    }
}
