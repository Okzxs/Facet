package com.facet.music.data.local

import com.facet.music.data.local.dao.PlaylistDao
import com.facet.music.data.local.entity.PlaylistEntity
import com.facet.music.data.local.entity.PlaylistTrackEntity
import com.facet.music.data.local.entity.PlaylistWithCount
import com.facet.music.data.model.Playlist
import com.facet.music.data.model.Source
import com.facet.music.data.model.Track
import com.facet.music.data.repository.PlaylistRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class PlaylistRepositoryImpl @Inject constructor(
    private val dao: PlaylistDao,
) : PlaylistRepository {

    override fun observePlaylists(): Flow<List<Playlist>> =
        dao.observeAllWithCounts().map { rows -> rows.map { it.toPlaylist() } }

    override fun observePlaylist(playlistId: Long): Flow<Playlist?> =
        dao.observePlaylistWithCount(playlistId).map { it?.toPlaylist() }

    override fun observeTracks(playlistId: Long): Flow<List<Track>> =
        dao.observeTracks(playlistId).map { rows -> rows.map { it.toTrack() } }

    override suspend fun createPlaylist(name: String): Long =
        dao.insertPlaylist(PlaylistEntity(name = name.trim()))

    override suspend fun addTrack(playlistId: Long, track: Track) {
        dao.insertTrack(track.toPlaylistEntity(playlistId))
    }

    override suspend fun addTracks(playlistId: Long, tracks: List<Track>) {
        if (tracks.isEmpty()) return
        dao.insertTracks(tracks.map { it.toPlaylistEntity(playlistId) })
    }

    private fun Track.toPlaylistEntity(playlistId: Long) = PlaylistTrackEntity(
        playlistId = playlistId,
        trackId = id,
        title = title,
        artist = artist,
        artworkUrl = artworkUrl,
        durationMs = durationMs,
        source = source.name,
        transcodingUrl = transcodingUrl,
        artistUrl = artistUrl,
    )

    override suspend fun removeTrack(playlistId: Long, trackId: String) {
        dao.deleteTrack(playlistId, trackId)
    }

    override suspend fun deletePlaylist(playlistId: Long) {
        dao.deletePlaylist(playlistId)
    }

    override suspend fun rename(playlistId: Long, name: String) {
        dao.rename(playlistId, name.trim())
    }
}

private fun PlaylistWithCount.toPlaylist(): Playlist = Playlist(
    id = id,
    name = name,
    createdAt = createdAt,
    trackCount = trackCount,
    coverUrl = coverUrl,
)

private fun PlaylistTrackEntity.toTrack(): Track = Track(
    id = trackId,
    source = runCatching { Source.valueOf(source) }.getOrDefault(Source.LOCAL),
    title = title,
    artist = artist,
    artistUrl = artistUrl,
    artworkUrl = artworkUrl,
    streamUrl = null,
    durationMs = durationMs,
    genre = null,
    transcodingUrl = transcodingUrl,
)
