package com.facet.music.core.spotify

import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Base64
import kotlin.random.Random

object SpotifyPkce {

    private const val ALPHABET =
        "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789-._~"

    const val VERIFIER_LENGTH: Int = 64

    const val STATE_LENGTH: Int = 24

    private val secureRandom = SecureRandom()

    fun generateVerifier(): String = secureToken(VERIFIER_LENGTH)

    fun generateVerifier(random: Random): String = randomToken(VERIFIER_LENGTH, random)

    fun generateState(): String = secureToken(STATE_LENGTH)

    fun generateState(random: Random): String = randomToken(STATE_LENGTH, random)

    fun challenge(verifier: String): String {
        val digest = MessageDigest.getInstance("SHA-256")
            .digest(verifier.toByteArray(Charsets.US_ASCII))
        return Base64.getUrlEncoder().withoutPadding().encodeToString(digest)
    }

    private fun secureToken(length: Int): String = buildString(length) {
        repeat(length) { append(ALPHABET[secureRandom.nextInt(ALPHABET.length)]) }
    }

    private fun randomToken(length: Int, random: Random): String = buildString(length) {
        repeat(length) { append(ALPHABET[random.nextInt(ALPHABET.length)]) }
    }
}
