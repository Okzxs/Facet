package com.facet.music.core.player

import android.content.Context
import androidx.media3.common.MimeTypes
import androidx.media3.common.util.UnstableApi
import androidx.media3.database.StandaloneDatabaseProvider
import androidx.media3.datasource.DataSpec
import androidx.media3.datasource.cache.LeastRecentlyUsedCacheEvictor
import androidx.media3.datasource.cache.SimpleCache
import androidx.test.core.app.ApplicationProvider
import com.facet.music.core.source.PlaybackResolver
import com.facet.music.core.source.ResolvedStream
import com.facet.music.data.model.Source
import io.mockk.coEvery
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.runBlocking
import okhttp3.OkHttpClient
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.util.UUID

@OptIn(UnstableApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class PlaybackDataSourceFactoryTest {

    @Test
    fun `downloaded file opens through the media data source chain`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val trackId = "offline-${UUID.randomUUID()}"
        val payload = "offline-audio".toByteArray()
        val file = File(context.cacheDir, "$trackId.mp3").apply { writeBytes(payload) }
        val cacheDir = File(context.noBackupFilesDir, "test-cache-${UUID.randomUUID()}")
        val simpleCache = SimpleCache(
            cacheDir,
            LeastRecentlyUsedCacheEvictor(1024 * 1024),
            StandaloneDatabaseProvider(context),
        )
        val cache = mockk<PlaybackCache>(relaxed = true)
        every { cache.cache } returns simpleCache

        val resolver = mockk<PlaybackResolver>(relaxed = true)
        every { resolver.cached(trackId) } returns null
        coEvery { resolver.resolveById(trackId) } returns Result.success(
            ResolvedStream(
                url = "file://${file.absolutePath}",
                mimeType = MimeTypes.AUDIO_MPEG,
                isHls = false,
                source = Source.SOUNDCLOUD,
            ),
        )

        val factory = PlaybackDataSourceFactory(context, cache, resolver, OkHttpClient())
        val source = factory.cacheDataSourceFactory.createDataSource()
        val dataSpec = DataSpec(PlaybackUri.forTrack(trackId))
        val length = source.open(dataSpec)
        val buffer = ByteArray(payload.size)
        var offset = 0
        while (offset < buffer.size) {
            val read = source.read(buffer, offset, buffer.size - offset)
            if (read < 0) break
            offset += read
        }
        source.close()
        file.delete()

        assertTrue(length > 0L || offset == payload.size)
        assertArrayEquals(payload, buffer.copyOf(offset))
    }
}
