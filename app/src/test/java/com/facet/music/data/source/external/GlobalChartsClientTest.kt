package com.facet.music.data.source.external

import com.facet.music.data.model.Source
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Test

class GlobalChartsClientTest {

    private val json = Json { ignoreUnknownKeys = true }

    @Test
    fun `parses apple rss chart and upscales artwork`() {
        val payload = """
            {
              "feed": {
                "results": [
                  {
                    "id": "1789001",
                    "name": "One Way Ticket",
                    "artistName": "ONDA ANDAR",
                    "artworkUrl100": "https://is1-ssl.mzstatic.com/image/thumb/100x100bb.jpg",
                    "url": "https://music.apple.com/ru/song/1789001",
                    "genres": [{"name": "Hip-Hop/Rap"}]
                  }
                ]
              }
            }
        """.trimIndent()

        val tracks = GlobalChartsClient.parseAppleRss(payload, json)
        assertEquals(1, tracks.size)
        val first = tracks.first()
        assertEquals("chart_apple:1789001", first.id)
        assertEquals(Source.DEEZER, first.source)
        assertEquals("One Way Ticket", first.title)
        assertEquals("ONDA ANDAR", first.artist)
        assertEquals("https://is1-ssl.mzstatic.com/image/thumb/500x500bb.jpg", first.artworkUrl)
        assertEquals("Hip-Hop/Rap", first.genre)
    }

    @Test
    fun `parses deezer chart payload`() {
        val payload = """
            {
              "data": [
                {
                  "id": 99123,
                  "title": "Midnight Pulse",
                  "duration": 212,
                  "isrc": "US1234567890",
                  "artist": {"name": "Facet Artist"},
                  "album": {"cover_big": "https://cdn-images.dzcdn.net/cover_big.jpg"}
                }
              ]
            }
        """.trimIndent()

        val tracks = GlobalChartsClient.parseDeezerChart(payload, json)
        assertEquals(1, tracks.size)
        val first = tracks.first()
        assertEquals("chart_deezer:99123", first.id)
        assertEquals("Midnight Pulse", first.title)
        assertEquals("Facet Artist", first.artist)
        assertEquals(212_000L, first.durationMs)
        assertEquals("US1234567890", first.isrc)
        assertEquals("https://cdn-images.dzcdn.net/cover_big.jpg", first.artworkUrl)
    }
}
