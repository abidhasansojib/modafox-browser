package org.modafox.browser.passwords

import java.security.SecureRandom
import kotlin.math.log2

enum class PasswordStrength {
    WEAK,
    FAIR,
    STRONG,
    VERY_STRONG
}

object PasswordGenerator {

    private const val LOWER = "abcdefghijkmnopqrstuvwxyz"
    private const val UPPER = "ABCDEFGHJKLMNPQRSTUVWXYZ"
    private const val DIGITS = "23456789"
    private const val SYMBOLS = "!@#\$%^&*-_=+?"

    private val random = SecureRandom()

    fun generate(
        length: Int = 16,
        includeUpper: Boolean = true,
        includeLower: Boolean = true,
        includeDigits: Boolean = true,
        includeSymbols: Boolean = true
    ): String {
        val safeLength = length.coerceIn(8, 64)
        val pools = buildList {
            if (includeLower) add(LOWER)
            if (includeUpper) add(UPPER)
            if (includeDigits) add(DIGITS)
            if (includeSymbols) add(SYMBOLS)
        }.ifEmpty { listOf(LOWER, UPPER, DIGITS) }

        val chars = CharArray(safeLength)
        var idx = 0
        for (pool in pools) {
            if (idx < safeLength) {
                chars[idx++] = pool[random.nextInt(pool.length)]
            }
        }
        val combined = pools.joinToString("")
        while (idx < safeLength) {
            chars[idx++] = combined[random.nextInt(combined.length)]
        }
        // Fisher-Yates shuffle
        for (i in safeLength - 1 downTo 1) {
            val j = random.nextInt(i + 1)
            val tmp = chars[i]
            chars[i] = chars[j]
            chars[j] = tmp
        }
        return String(chars)
    }

    fun evaluateStrength(password: String): PasswordStrength {
        if (password.length < 8) return PasswordStrength.WEAK
        var poolSize = 0
        if (password.any { it in 'a'..'z' }) poolSize += 26
        if (password.any { it in 'A'..'Z' }) poolSize += 26
        if (password.any { it in '0'..'9' }) poolSize += 10
        if (password.any { !it.isLetterOrDigit() }) poolSize += 32
        if (poolSize == 0) return PasswordStrength.WEAK
        val entropyBits = password.length * log2(poolSize.toDouble())
        return when {
            entropyBits < 42.0 -> PasswordStrength.WEAK
            entropyBits < 60.0 -> PasswordStrength.FAIR
            entropyBits < 80.0 -> PasswordStrength.STRONG
            else -> PasswordStrength.VERY_STRONG
        }
    }
}
