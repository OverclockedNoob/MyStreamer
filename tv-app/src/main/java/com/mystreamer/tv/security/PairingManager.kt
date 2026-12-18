package com.mystreamer.tv.security

import android.content.Context
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton

/** A displayed PIN authorizes a random bearer token. HTTP is still plaintext: use trusted Wi-Fi. */
@Singleton
class PairingManager @Inject constructor(@ApplicationContext context: Context) {
    private val random = SecureRandom()
    private val preferences = context.getSharedPreferences("pairing", Context.MODE_PRIVATE)
    private val mutablePin = MutableStateFlow(newPin())
    val pin = mutablePin.asStateFlow()
    private val attempts = ArrayDeque<Long>()
    private fun newPin() = String.format(Locale.US, "%06d", random.nextInt(1_000_000))
    private fun hash(value: String): String = MessageDigest.getInstance("SHA-256")
        .digest(value.toByteArray(Charsets.UTF_8)).joinToString("") { "%02x".format(it) }
    @Synchronized fun pair(code: String): String? {
        val now = System.currentTimeMillis()
        while (attempts.isNotEmpty() && now - attempts.first() > 60_000) attempts.removeFirst()
        if (attempts.size >= 5) return null
        attempts.addLast(now)
        if (!MessageDigest.isEqual(code.toByteArray(), mutablePin.value.toByteArray())) return null
        val bytes = ByteArray(32).also(random::nextBytes)
        val token = bytes.joinToString("") { "%02x".format(it) }
        val tokens = preferences.getStringSet("tokens", emptySet()).orEmpty().toMutableSet()
        // Avoid unbounded growth on shared TVs. Re-pair if an old token is evicted.
        if (tokens.size >= 16) tokens.remove(tokens.first())
        tokens.add(hash(token))
        preferences.edit().putStringSet("tokens", tokens).apply()
        attempts.clear()
        mutablePin.value = newPin()
        return token
    }
    @Synchronized fun authorized(token: String?): Boolean {
        if (token == null || !token.matches(Regex("[0-9a-f]{64}"))) return false
        val candidate = hash(token)
        return preferences.getStringSet("tokens", emptySet()).orEmpty().any {
            MessageDigest.isEqual(it.toByteArray(), candidate.toByteArray())
        }
    }
}
