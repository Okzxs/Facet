package com.facet.music.core.rust

import com.facet.music.core.player.RustAudioDsp
import com.facet.music.data.model.LyricLine
import com.facet.music.data.model.LyricWord
import kotlinx.serialization.json.Json

object FacetRustCore {

    val isAvailable: Boolean
        get() = RustAudioDsp.isAvailable

    private val json = Json {
        ignoreUnknownKeys = true
    }

    @JvmStatic
    external fun nativeJaroWinkler(left: String, right: String): Double

    @JvmStatic
    external fun nativeScoreTrack(
        originalTitle: String,
        originalArtist: String,
        originalDurationMs: Long,
        originalIsrc: String,
        candidateTitle: String,
        candidateArtist: String,
        candidateDurationMs: Long,
        censorshipDelta: Double,
    ): Double

    @JvmStatic
    external fun nativeSelectWaveMmr(
        artistIds: IntArray,
        seedIds: IntArray,
        genreIds: IntArray,
        trackIds: IntArray,
        baseScores: DoubleArray,
        explorationScores: DoubleArray,
        artistAffinities: DoubleArray,
        flags: BooleanArray,
        slots: IntArray,
        recentArtists: IntArray,
        recentSeeds: IntArray,
        targetSize: Int,
        batchNumber: Int,
        isRadio: Boolean,
        radioArtistId: Int,
        artistWindow: Int,
        artistMaxPerTwenty: Int,
        seedRunMax: Int,
        mmrLambda: Double,
    ): IntArray

    @JvmStatic
    external fun nativeParseLrc(input: String): String?

    @JvmStatic
    external fun nativeParseElrc(input: String): String?

    @JvmStatic
    external fun nativeParseTtml(input: String): String?

    @JvmStatic
    external fun nativeSynthesizeWords(
        text: String,
        lineStartMs: Long,
        sungUntilMs: Long,
        nextLineStartMs: Long,
    ): String?

    @JvmStatic
    external fun nativeAnalyzeAndTagFile(
        filePath: String,
        title: String,
        artist: String,
        artwork: ByteArray?,
        artworkMime: String,
    ): FloatArray?

    fun parseLrc(input: String): List<LyricLine>? {
        if (!isAvailable) return null
        val raw = runCatching { nativeParseLrc(input) }.getOrNull() ?: return null
        return runCatching { json.decodeFromString<List<LyricLine>>(raw) }.getOrNull()
    }

    fun parseElrc(input: String): List<LyricLine>? {
        if (!isAvailable) return null
        val raw = runCatching { nativeParseElrc(input) }.getOrNull() ?: return null
        return runCatching { json.decodeFromString<List<LyricLine>>(raw) }.getOrNull()
    }

    fun parseTtml(input: String): List<LyricLine>? {
        if (!isAvailable) return null
        val raw = runCatching { nativeParseTtml(input) }.getOrNull() ?: return null
        return runCatching { json.decodeFromString<List<LyricLine>>(raw) }.getOrNull()
    }

    fun synthesizeWords(
        text: String,
        lineStartMs: Long,
        sungUntilMs: Long?,
        nextLineStartMs: Long?,
    ): List<LyricWord>? {
        if (!isAvailable) return null
        val raw = runCatching {
            nativeSynthesizeWords(
                text = text,
                lineStartMs = lineStartMs,
                sungUntilMs = sungUntilMs ?: -1L,
                nextLineStartMs = nextLineStartMs ?: -1L,
            )
        }.getOrNull() ?: return null
        return runCatching { json.decodeFromString<List<LyricWord>>(raw) }.getOrNull()
    }
}
