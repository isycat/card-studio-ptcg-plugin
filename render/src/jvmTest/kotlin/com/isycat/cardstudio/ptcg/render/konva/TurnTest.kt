package com.isycat.cardstudio.ptcg.render.konva

import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals

class TurnTest {
    /** Where [turnOf]'s matrix takes the point ([x], [y]). */
    private fun turned(deg: Float, x: Float, y: Float): Pair<Float, Float> {
        val m = turnOf(deg).mat
        return (m[0] * x + m[1] * y + m[2]) to (m[3] * x + m[4] * y + m[5])
    }

    @Test
    fun `a quarter turn is exact and clockwise, as Konva turns`() {
        assertContentEquals(floatArrayOf(0f, -1f, 0f, 1f, 0f, 0f, 0f, 0f, 1f), turnOf(90f).mat)
        assertEquals(0f to 1f, turned(90f, 1f, 0f))
    }

    @Test
    fun `any other angle turns by that many degrees`() {
        val (x, y) = turned(30f, 1f, 0f)
        assertEquals(0.8660254f, x, 1e-6f)
        assertEquals(0.5f, y, 1e-6f)
    }
}
