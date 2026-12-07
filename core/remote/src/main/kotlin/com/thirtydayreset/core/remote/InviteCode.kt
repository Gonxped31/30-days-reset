package com.thirtydayreset.core.remote

import java.security.SecureRandom

/**
 * 6-character invite codes. Alphabet drops I, L, O, 0 and 1 to avoid misreading (matches the
 * helper text in docs/design/screens.md FR-04).
 * MUST stay in sync with the regex in firebase/firestore.rules (isInviteCode).
 */
object InviteCode {
    const val ALPHABET = "ABCDEFGHJKMNPQRSTUVWXYZ23456789"
    const val LENGTH = 6
    private val pattern = Regex("^[A-HJKMNP-Z2-9]{6}$")
    private val random = SecureRandom()

    fun generate(): String = buildString(LENGTH) { repeat(LENGTH) { append(ALPHABET[random.nextInt(ALPHABET.length)]) } }

    /** Normalizes what a person typed ("abc-234 " -> "ABC234"); returns null if it can't be a code. */
    fun normalize(input: String): String? {
        val cleaned = input.uppercase().filter { it.isLetterOrDigit() }
        return cleaned.takeIf { pattern.matches(it) }
    }

    fun isValid(code: String): Boolean = pattern.matches(code)
}
