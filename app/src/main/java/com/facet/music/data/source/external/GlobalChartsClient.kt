package com.facet.music.data.source.external

import android.util.Log
import com.facet.music.core.network.ApiClient
import com.facet.music.data.model.Source
import com.facet.music.data.model.Track
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class GlobalChartsClient @Inject constructor(
    @ApiClient private val client: OkHttpClient,
    private val json: Json,
) {

    suspend fun fetchTopCharts(limit: Int = 25): Result<List<Track>> = withContext(Dispatchers.IO) {
        val country = resolveCountryCode()
        val apple = runCatching {
            val body = requestBody(
                "https://rss.marketingtools.apple.com/api/v2/$country/music/most-played/${limit.coerceIn(1, 50)}/songs.json",
            )
            parseAppleRss(body, json)
        }.onFailure { error ->
            Log.w(TAG, "Apple RSS charts failed ($country): ${error.message}")
        }.getOrNull()

        if (!apple.isNullOrEmpty()) {
            return@withContext Result.success(apple)
        }

        val deezer = runCatching {
            val body = requestBody("https://api.deezer.com/chart/0/tracks?limit=${limit.coerceIn(1, 50)}")
            parseDeezerChart(body, json)
        }.onFailure { error ->
            Log.w(TAG, "Deezer chart fallback failed: ${error.message}")
        }

        deezer
    }

    private fun resolveCountryCode(): String {
        val lang = Locale.getDefault().language.lowercase(Locale.ROOT)
        val region = Locale.getDefault().country.lowercase(Locale.ROOT)
        return when {
            region in SUPPORTED_COUNTRIES -> region
            lang == "ru" -> "ru"
            lang == "uk" -> "ua"
            lang == "kk" -> "kz"
            lang == "be" -> "by"
            else -> "us"
        }
    }

    private fun requestBody(url: String): String {
        val request = Request.Builder()
            .url(url)
            .header("Accept", "application/json")
            .header("User-Agent", "Facet/2.0")
            .build()
        client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) error("Charts HTTP ${response.code}")
            return response.body?.string().orEmpty()
        }
    }

    companion object {
        private const val TAG = "GlobalChartsClient"
        private val SUPPORTED_COUNTRIES = setOf("ru", "us", "gb", "de", "fr", "ua", "kz", "by", "jp", "kr")

        fun parseAppleRss(body: String, json: Json): List<Track> {
            val root = json.parseToJsonElement(body).jsonObject
            val results = root["feed"]?.jsonObject?.get("results")?.jsonArray ?: return emptyList()
            return results.mapNotNull { element ->
                val item = element.jsonObject
                val id = item["id"]?.jsonPrimitive?.contentOrNull?.takeIf { it.isNotBlank() }
                    ?: return@mapNotNull null
                val title = item["name"]?.jsonPrimitive?.contentOrNull?.trim().orEmpty()
                val artist = item["artistName"]?.jsonPrimitive?.contentOrNull?.trim().orEmpty()
                if (title.isBlank() || artist.isBlank()) return@mapNotNull null
                val rawArtwork = item["artworkUrl100"]?.jsonPrimitive?.contentOrNull
                val artwork = rawArtwork
                    ?.replace("100x100bb", "500x500bb")
                    ?.replace("100x100-", "500x500-")
                val genre = item["genres"]?.jsonArray
                    ?.firstOrNull()
                    ?.jsonObject
                    ?.get("name")
                    ?.jsonPrimitive
                    ?.contentOrNull
                    ?.takeIf { it.isNotBlank() && !it.equals("Music", ignoreCase = true) }
                val url = item["url"]?.jsonPrimitive?.contentOrNull

                Track(
                    id = "chart_apple:$id",
                    source = Source.DEEZER,
                    title = title,
                    artist = artist,
                    artworkUrl = artwork,
                    streamUrl = null,
                    durationMs = 0L,
                    genre = genre,
                    transcodingUrl = url,
                )
            }
        }

        fun parseDeezerChart(body: String, json: Json): List<Track> {
            val root = json.parseToJsonElement(body).jsonObject
            val data = root["data"]?.jsonArray ?: return emptyList()
            return data.mapNotNull { element -> parseDeezerItem(element.jsonObject) }
        }

        private fun parseDeezerItem(item: JsonObject): Track? {
            val id = item["id"]?.jsonPrimitive?.longOrNull ?: return null
            val title = item["title"]?.jsonPrimitive?.contentOrNull?.trim().orEmpty()
            val artist = item["artist"]?.jsonObject?.get("name")?.jsonPrimitive?.contentOrNull
                ?.trim().orEmpty()
            if (title.isBlank() || artist.isBlank()) return null
            val album = item["album"]?.jsonObject
            val artwork = album?.get("cover_big")?.jsonPrimitive?.contentOrNull
                ?: album?.get("cover_medium")?.jsonPrimitive?.contentOrNull
            val durationSec = item["duration"]?.jsonPrimitive?.intOrNull ?: 0
            return Track(
                id = "chart_deezer:$id",
                source = Source.DEEZER,
                title = title,
                artist = artist,
                artworkUrl = artwork,
                streamUrl = null,
                durationMs = durationSec * 1000L,
                genre = null,
                transcodingUrl = "https://www.deezer.com/track/$id",
                isrc = item["isrc"]?.jsonPrimitive?.contentOrNull?.takeIf { it.isNotBlank() },
            )
        }
    }
}
