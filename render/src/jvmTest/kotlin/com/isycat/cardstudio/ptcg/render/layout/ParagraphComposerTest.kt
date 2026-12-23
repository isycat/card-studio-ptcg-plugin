package com.isycat.cardstudio.ptcg.render.layout

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

class ParagraphComposerTest {
    private val composer = ParagraphComposer()

    @Test
    fun `a line stretches its spaces alone first, then mostly its letters`() {
        val small = assertNotNull(composer.fit(ink = 500.0, space = 60.0, extra = 6.0))
        assertEquals(6.0, small.spaces, 1e-9)
        assertEquals(0.0, small.letters, 1e-9)
        val big = assertNotNull(composer.fit(ink = 500.0, space = 60.0, extra = 29.0))
        // 9 of it (15% of the spaces) to the spaces, then 80% of the other 20 to the letters.
        assertEquals(16.0, big.letters, 1e-9)
        assertEquals(13.0, big.spaces, 1e-9)
    }

    @Test
    fun `a line can't squeeze past its spaces' and letters' limits`() {
        val f = assertNotNull(composer.fit(ink = 500.0, space = 60.0, extra = -30.0))
        assertEquals(-30.0, f.spaces + f.letters, 1e-9)
        // 24 from the spaces (to 60%) and 15 from the letters (to 97%) is all there is.
        assertNull(composer.fit(ink = 500.0, space = 60.0, extra = -40.0))
    }

    @Test
    fun `a line doesn't start where it may not`() {
        // Four words 100 wide with 10 between, on lines 220 wide: two to a line, unless the third may not start one.
        val boxes = List(4) { 100.0 }
        val glues = List(4) { 10.0 }
        assertEquals(listOf(2), composer.breaks(boxes, glues, 220.0))
        assertEquals(listOf(1, 3), composer.breaks(boxes, glues, 220.0, listOf(true, true, false, true)))
    }
}
