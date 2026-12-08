package com.facet.music.data.source.soundcloud

import android.util.Log
import com.facet.music.core.network.NewPipeDownloader
import com.facet.music.data.local.dao.ChartCacheDao
import com.facet.music.data.local.entity.toChartEntity
import com.facet.music.data.local.entity.toTrack
import com.facet.music.data.model.Source
import com.facet.music.data.model.Track
import com.facet.music.data.repository.SoundCloudChartsRepository
import com.facet.music.data.source.external.GlobalChartsClient
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import org.schabi.newpipe.extractor.NewPipe
import org.schabi.newpipe.extractor.ServiceList
import org.schabi.newpipe.extractor.kiosk.KioskInfo
import org.schabi.newpipe.extractor.stream.StreamInfoItem
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class SoundCloudChartsRepositoryImpl @Inject constructor(
    private val chartCacheDao: ChartCacheDao,
    private val newPipeDownloader: NewPipeDownloader,
    private val globalChartsClient: GlobalChartsClient,
) : SoundCloudChartsRepository {

    private val tag = "ChartsRepo"

    companion object {
        const val CHART_NEW_AND_HOT = "NEW_AND_HOT"
        const val CHART_TOP_50 = "TOP_50_GLOBAL"

        private const val URL_NEW_AND_HOT = "https://soundcloud.com/charts/new?country=BY"
        private const val URL_TOP_50 = "https://soundcloud.com/charts/top?country=BY"

        private const val CACHE_TTL_MS = 30 * 60 * 1000L
    }

    override fun observeNewAndHot(): Flow<List<Track>> =
        chartCacheDao.getTracksByChart(CHART_NEW_AND_HOT).map { entities ->
            entities.map { it.toTrack() }
        }

    override fun observeTop50(): Flow<List<Track>> =
        chartCacheDao.getTracksByChart(CHART_TOP_50).map { entities ->
            entities.map { it.toTrack() }
        }

    override suspend fun getNewAndHot(forceRefresh: Boolean): Result<List<Track>> =
        fetchChartWithCache(
            chartType = CHART_NEW_AND_HOT,
            url = URL_NEW_AND_HOT,
            preferGlobal = false,
            forceRefresh = forceRefresh,
        )

    override suspend fun getTop50(forceRefresh: Boolean): Result<List<Track>> =
        fetchChartWithCache(
            chartType = CHART_TOP_50,
            url = URL_TOP_50,
            preferGlobal = true,
            forceRefresh = forceRefresh,
        )

    private suspend fun fetchChartWithCache(
        chartType: String,
        url: String,
        preferGlobal: Boolean,
        forceRefresh: Boolean,
    ): Result<List<Track>> = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        val lastCached = chartCacheDao.getLastCachedTime(chartType)
        val isCacheValid = lastCached != null && (now - lastCached < CACHE_TTL_MS)

        if (isCacheValid && !forceRefresh) {
            val cachedTracks = chartCacheDao.getTracksByChartSync(chartType).map { it.toTrack() }
            if (cachedTracks.isNotEmpty()) {
                return@withContext Result.success(cachedTracks)
            }
        }

        if (preferGlobal) {
            val globalTracks = globalChartsClient.fetchTopCharts(limit = 25).getOrNull().orEmpty()
            if (globalTracks.isNotEmpty()) {
                val entities = globalTracks.mapIndexed { index, track ->
                    track.toChartEntity(
                        chartType = chartType,
                        position = index,
                        cachedAt = now,
                    )
                }
                chartCacheDao.replaceChart(chartType, entities)
                return@withContext Result.success(globalTracks)
            }
        }

        runCatching {
            val service = NewPipe.getService(ServiceList.SoundCloud.serviceId)
            val kioskInfo = newPipeDownloader.withCancellation {
                KioskInfo.getInfo(service, url)
            }
            val tracks = filterJunk(
                kioskInfo.relatedItems.filterIsInstance<StreamInfoItem>(),
            ).map { it.toDomain() }

            if (tracks.isNotEmpty()) {
                val entities = tracks.mapIndexed { index, track ->
                    track.toChartEntity(
                        chartType = chartType,
                        position = index,
                        cachedAt = now,
                    )
                }
                chartCacheDao.replaceChart(chartType, entities)
            }

            tracks
        }.recoverCatching { error ->
            if (error is CancellationException) throw error
            Log.w(tag, "[$chartType] Fallback to stale Room cache: ${error.message}")
            val staleCache = chartCacheDao.getTracksByChartSync(chartType).map { it.toTrack() }
            if (staleCache.isNotEmpty()) {
                staleCache
            } else {
                throw error
            }
        }
    }

    private fun filterJunk(items: List<StreamInfoItem>): List<StreamInfoItem> {
        val filtered = items.filter { item ->
            val tooShort = item.duration in 1..29
            !tooShort
        }
        return filtered.ifEmpty { items }
    }

    private fun StreamInfoItem.toDomain(): Track {
        val artworkUrl = thumbnails.maxByOrNull { it.height }?.url
        return Track(
            id = url,
            source = Source.SOUNDCLOUD,
            title = name,
            artist = uploaderName ?: "Unknown",
            artistUrl = uploaderUrl?.takeIf { it.isNotBlank() },
            artworkUrl = artworkUrl,
            streamUrl = null,
            durationMs = duration * 1000L,
            genre = null,
            transcodingUrl = url,
            playCount = viewCount.coerceAtLeast(0L),
        )
    }
}
