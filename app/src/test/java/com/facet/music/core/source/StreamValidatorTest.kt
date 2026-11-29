package com.facet.music.core.source

import kotlinx.coroutines.runBlocking
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.Assert.assertEquals
import org.junit.Test

class StreamValidatorTest {

    @Test
    fun `transient server failure is not cached as invalid`() = runBlocking {
        val server = MockWebServer()
        server.enqueue(MockResponse().setResponseCode(500))
        server.enqueue(
            MockResponse()
                .setResponseCode(200)
                .addHeader("Content-Type", "audio/mpeg")
                .setBody("ID3-audio"),
        )
        server.start()
        try {
            val validator = StreamValidator(OkHttpClient())
            val url = server.url("/audio").toString()

            assertEquals(StreamValidator.StreamKind.INVALID, validator.kind(url, false))
            assertEquals(StreamValidator.StreamKind.PROGRESSIVE, validator.kind(url, false))
            assertEquals(2, server.requestCount)
        } finally {
            server.shutdown()
        }
    }
}
