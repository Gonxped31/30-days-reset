package com.thirtydayreset.app.feature.onboarding.letter

/** Limits and text helpers for ON-07 and ON-08 (docs/design/screens.md). Pure, so they are unit tested. */
internal object LetterText {
    const val MAX_LETTER_CHARS = 2000
    const val MIN_LETTER_CHARS = 40

    /** Longest line the block screen is offered. Longer sentences are shown trimmed. */
    const val MAX_SHOWN_LINE_CHARS = 140

    /** Longest line the person can type themselves. */
    const val MAX_CUSTOM_LINE_CHARS = 120

    private const val ELLIPSIS = "…"
    private val sentenceBreak = Regex("(?<=[.!?…])\\s+")

    fun isLongEnough(body: String): Boolean = body.trim().length >= MIN_LETTER_CHARS

    fun isOverLimit(body: String): Boolean = body.length > MAX_LETTER_CHARS

    /**
     * Appends [starter] on a new paragraph, ready for the person to keep typing. Does nothing when the
     * starter is already in the letter.
     */
    fun withStarter(
        body: String,
        starter: String,
    ): String {
        if (body.contains(starter.trim())) return body
        val separator =
            when {
                body.isEmpty() || body.endsWith("\n\n") -> ""
                body.endsWith("\n") -> "\n"
                else -> "\n\n"
            }
        return body + separator + starter
    }

    /**
     * The letter split into sentences for ON-08. A line break always ends a sentence. [skip] is the
     * pre-filled greeting, which is never offered as a line.
     */
    fun sentences(
        body: String,
        skip: String? = null,
    ): List<String> {
        val skipped = skip?.trim()
        return body
            .lines()
            .flatMap { sentenceBreak.split(it) }
            .map { it.trim() }
            .filter { sentence -> sentence.any { it.isLetterOrDigit() } && sentence != skipped }
    }

    /** What the block screen shows for [sentence]: itself, or a word-boundary cut ending in an ellipsis. */
    fun shown(sentence: String): String =
        if (sentence.length <= MAX_SHOWN_LINE_CHARS) {
            sentence
        } else {
            cutAtWord(sentence, MAX_SHOWN_LINE_CHARS - ELLIPSIS.length).trimEnd(',', ';', ':', ' ') + ELLIPSIS
        }

    /** Starting point for the "edit" option on a long sentence: it has to fit the custom-line limit. */
    fun editSeed(sentence: String): String = cutAtWord(sentence, MAX_CUSTOM_LINE_CHARS).trim()

    private fun cutAtWord(
        text: String,
        max: Int,
    ): String {
        if (text.length <= max) return text
        val cut = text.take(max)
        val lastSpace = cut.lastIndexOf(' ')
        return if (lastSpace > max / 2) cut.substring(0, lastSpace) else cut
    }
}
