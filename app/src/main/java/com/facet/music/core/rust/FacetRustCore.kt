package com.facet.music.core.rust

import com.facet.music.core.player.RustAudioDsp

object FacetRustCore {

    val isAvailable: Boolean
        get() = RustAudioDsp.isAvailable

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
}
