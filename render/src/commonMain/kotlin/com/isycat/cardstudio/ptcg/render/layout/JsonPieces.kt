package com.isycat.cardstudio.ptcg.render.layout

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

/**
 * A large JSON object parsed a piece at a time: in the browser, parsing it whole holds up the UI. An object longer than
 * [PIECE] is split into its members, each parsed by itself, and so are they in turn. The result is the same as parsing
 * it whole.
 */
internal object JsonPieces {
    /** The object in [bytes] (UTF-8 JSON), with a [pause] before each piece. */
    suspend fun parse(bytes: ByteArray, pause: suspend () -> Unit): JsonObject = parse(bytes, 0, bytes.size, pause).jsonObject

    private suspend fun parse(bytes: ByteArray, from: Int, to: Int, pause: suspend () -> Unit): JsonElement {
        val start = (from until to).first { !blank(bytes[it]) }
        if (to - start <= PIECE || bytes[start] != OPEN) {
            pause()
            return Json.parseToJsonElement(bytes.decodeToString(start, to))
        }
        // The members too short to be split are parsed together, up to a piece at a time, and keep their places.
        val members = members(bytes, start, to, pause)
        val found = LinkedHashMap<String, JsonElement?>()
        members.forEach { found[it.name(bytes)] = null }
        var at = 0
        while (at < members.size) {
            val first = members[at]
            if (first.to - first.from > PIECE) {
                found[first.name(bytes)] = parse(bytes, first.value, first.to, pause)
                at++
                continue
            }
            var end = at + 1
            while (end < members.size && members[end].to - first.from <= PIECE) end++
            pause()
            val text = bytes.decodeToString(first.from, members[end - 1].to)
            found.putAll(Json.parseToJsonElement("{$text}").jsonObject)
            at = end
        }
        return JsonObject(found.mapValues { it.value!! })
    }

    /** A member of an object: its name and value from [from] to [to], the value from [value]. */
    private class Member(val from: Int, val value: Int, val to: Int) {
        fun name(bytes: ByteArray): String =
            Json.parseToJsonElement(bytes.decodeToString(from, value).trim().removeSuffix(":")).jsonPrimitive.content
    }

    // The members of the object that starts at [start], found by its own commas and colons: those outside any string and
    // any object or array in it.
    private suspend fun members(bytes: ByteArray, start: Int, to: Int, pause: suspend () -> Unit): List<Member> {
        val members = ArrayList<Member>()
        var depth = 0
        var quoted = false
        var from = start + 1
        var value = -1
        var i = start
        var next = start + SCANNED
        while (i < to) {
            if (i >= next) {
                pause()
                next = i + SCANNED
            }
            val b = bytes[i]
            when {
                quoted -> if (b == ESCAPE) {
                    i++
                } else if (b == QUOTE) {
                    quoted = false
                }
                b == QUOTE -> quoted = true
                b == OPEN || b == OPEN_LIST -> depth++
                b == COLON && depth == 1 && value < 0 -> value = i + 1
                b == CLOSE || b == CLOSE_LIST || (b == COMMA && depth == 1) -> {
                    if (depth == 1 && value >= 0) members += Member(from, value, i)
                    if (depth == 1) {
                        from = i + 1
                        value = -1
                    }
                    if (b != COMMA) depth--
                    if (depth == 0) break
                }
            }
            i++
        }
        return members
    }

    private fun blank(b: Byte): Boolean =
        b == ' '.code.toByte() || b == '\n'.code.toByte() || b == '\r'.code.toByte() || b == '\t'.code.toByte()

    // How many bytes are looked through for members at once.
    private const val SCANNED = 500_000

    /** The longest piece parsed at once, in bytes. */
    internal const val PIECE = 100_000

    private const val OPEN = '{'.code.toByte()
    private const val CLOSE = '}'.code.toByte()
    private const val OPEN_LIST = '['.code.toByte()
    private const val CLOSE_LIST = ']'.code.toByte()
    private const val QUOTE = '"'.code.toByte()
    private const val ESCAPE = '\\'.code.toByte()
    private const val COLON = ':'.code.toByte()
    private const val COMMA = ','.code.toByte()
}
