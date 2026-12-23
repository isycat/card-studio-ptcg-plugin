package com.isycat.cardstudio.ptcg.render.layout

import com.isycat.cardstudio.kit.io.BundledFiles
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class JsonPiecesTest {
    @Test
    fun `the card designs parsed in pieces are the same as parsed whole, in the same order`() {
        val bytes = checkNotNull(BundledFiles.read("ptcg/designs/catalog.json"))
        val pauses = assertSameAsWhole(bytes.decodeToString())
        assertTrue(pauses >= bytes.size / JsonPieces.PIECE, "$pauses pieces for ${bytes.size} bytes")
    }

    @Test
    fun `braces, commas, colons and quotes inside strings and lists don't split a member`() {
        val long = "x".repeat(JsonPieces.PIECE)
        assertSameAsWhole(
            """ { "a:{,": "}\\", "q\"}": [1, {"b": "],"}], "long" : { "é": "$long", "in": {"c": ":\"," } , "none": {} },
                "after": null, "list": ["$long", {"d": 1}], "last": true } """,
        )
    }

    @Test
    fun `an object short enough is parsed in one piece`() {
        assertEquals(1, assertSameAsWhole("{}"))
        assertEquals(1, assertSameAsWhole("""{"a": 1, "b": {"c": 2}}"""))
    }

    // How many pieces [json] was parsed in, once its result is the same as parsing it whole.
    private fun assertSameAsWhole(json: String): Int {
        var pauses = 0
        val pieces = runBlocking { JsonPieces.parse(json.encodeToByteArray()) { pauses++ } }
        val whole: JsonObject = Json.parseToJsonElement(json).jsonObject
        assertEquals(whole, pieces)
        assertEquals(whole.toString(), pieces.toString())
        return pauses
    }
}
