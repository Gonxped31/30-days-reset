package com.thirtydayreset.core.data

import androidx.room.TypeConverter
import java.time.LocalDate

/** Stores LocalDate as an ISO-8601 string (yyyy-MM-dd), which sorts correctly as text. */
internal class Converters {
    @TypeConverter
    fun dateToString(value: LocalDate?): String? = value?.toString()

    @TypeConverter
    fun stringToDate(value: String?): LocalDate? = value?.let(LocalDate::parse)
}

/**
 * Minimal JSON array of strings, used for Letter.blockScreenLines. kotlinx.serialization is not a
 * dependency of this module, so this is a small, fully escaped encoder and a lenient decoder.
 */
internal object StringListJson {
    fun encode(items: List<String>): String =
        buildString {
            append('[')
            items.forEachIndexed { index, item ->
                if (index > 0) append(',')
                append('"')
                for (ch in item) {
                    when {
                        ch == '"' -> append("\\\"")
                        ch == '\\' -> append("\\\\")
                        ch == '\n' -> append("\\n")
                        ch == '\r' -> append("\\r")
                        ch == '\t' -> append("\\t")
                        ch < ' ' -> append("\\u%04x".format(ch.code))
                        else -> append(ch)
                    }
                }
                append('"')
            }
            append(']')
        }

    /** Returns the decoded list, or an empty list when [json] is malformed (never throws). */
    fun decode(json: String): List<String> = runCatching { parse(json) }.getOrDefault(emptyList())

    private fun parse(json: String): List<String> {
        var i = 0

        fun skipSpace() {
            while (i < json.length && json[i].isWhitespace()) i++
        }

        skipSpace()
        require(i < json.length && json[i] == '[')
        i++
        val out = mutableListOf<String>()
        skipSpace()
        if (i < json.length && json[i] == ']') return out
        while (true) {
            skipSpace()
            require(i < json.length && json[i] == '"')
            i++
            val sb = StringBuilder()
            while (true) {
                require(i < json.length)
                val ch = json[i++]
                when (ch) {
                    '"' -> break
                    '\\' -> {
                        require(i < json.length)
                        when (val esc = json[i++]) {
                            'n' -> sb.append('\n')
                            'r' -> sb.append('\r')
                            't' -> sb.append('\t')
                            'u' -> {
                                require(i + 4 <= json.length)
                                sb.append(json.substring(i, i + 4).toInt(16).toChar())
                                i += 4
                            }
                            else -> sb.append(esc)
                        }
                    }
                    else -> sb.append(ch)
                }
            }
            out += sb.toString()
            skipSpace()
            require(i < json.length)
            when (json[i++]) {
                ',' -> continue
                ']' -> return out
                else -> throw IllegalArgumentException()
            }
        }
    }
}
