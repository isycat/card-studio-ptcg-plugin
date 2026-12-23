package com.isycat.cardstudio.ptcg.render

import com.isycat.cardstudio.kit.io.BundledFiles
import kotlinx.coroutines.runBlocking
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class FrameLayerIndexTest {
    @Test
    fun `the index read in pieces is the same as read whole`() {
        val bytes = checkNotNull(BundledFiles.read(FrameLayerIndex.INDEX))
        var pauses = 0
        val pieces = runBlocking { FrameLayerIndex.parse(bytes) { pauses++ } }
        assertTrue(pauses > 1, "$pauses pieces for ${bytes.size} bytes")
        assertTrue(pieces.size > 1000, "${pieces.size} frames")
        assertEquals(FrameLayerIndex.parse(bytes.decodeToString()), pieces)
    }
}
