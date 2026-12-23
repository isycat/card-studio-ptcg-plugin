package com.isycat.cardstudio.ptcg.render.layout

import kotlin.test.Test
import kotlin.test.assertEquals

class ViewerTextTest {
    @Test
    fun `quotes and apostrophes print curly, except as feet and inches`() {
        assertEquals("1 Ability that has “Last-Ditch” in its name", ViewerText.of("1 Ability that has \"Last-Ditch\" in its name"))
        assertEquals("can’t", ViewerText.of("can't"))
        assertEquals("5'11\"", ViewerText.of("5'11\""))
    }
}
