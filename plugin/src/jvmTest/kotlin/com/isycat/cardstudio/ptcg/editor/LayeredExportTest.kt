package com.isycat.cardstudio.ptcg.editor

import androidx.compose.ui.geometry.Rect
import com.isycat.cardstudio.kit.dev.useComposeGraphics
import com.isycat.cardstudio.layered.LayeredFiles
import com.isycat.cardstudio.layered.PixelLayer
import com.isycat.cardstudio.ptcg.model.CardElement
import com.isycat.cardstudio.ptcg.model.Design
import com.isycat.cardstudio.ptcg.model.Move
import com.isycat.cardstudio.ptcg.model.PtcgCard
import com.isycat.cardstudio.ptcg.render.CardExport
import com.isycat.cardstudio.ptcg.render.CardScene
import com.isycat.cardstudio.ptcg.render.layout.CardViewer
import java.nio.file.Files
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class LayeredExportTest {
    @BeforeTest
    fun graphics() = useComposeGraphics()

    private val card = PtcgCard(
        design = Design(type = "psychic", subtype = "basic"),
        name = "Mew",
        hp = "60",
        moves = listOf(Move(name = "Psypower", cost = "P", damage = "30"), Move(name = "Barrier", cost = "PC")),
    )

    @Test
    fun `each part of the card is a layer of its own, cut to what it draws`() {
        val scene = CardScene.of(card, CardViewer({ null }))
        val height = 520
        val parts = CardExport.drawParts(scene, height)
        val width = CardExport.width(scene, height)
        val names = parts.map { it.part.displayName }
        assertTrue(listOf("Name", "HP", "Move 1", "Move 2").all { it in names }, "$names")
        for (p in parts) {
            assertTrue(p.x >= 0 && p.y >= 0 && p.x + p.width <= width && p.y + p.height <= height, "${p.part.key} at ${p.x},${p.y}")
            assertEquals(p.width * p.height * 4, p.rgba.size)
            // Cut to what it draws: its first row and column have something in them.
            assertTrue((0 until p.width).any { x -> p.rgba[x * 4 + 3].toInt() != 0 }, "${p.part.key}'s top row is empty")
            assertTrue((0 until p.height).any { y -> p.rgba[y * p.width * 4 + 3].toInt() != 0 }, "${p.part.key}'s left column is empty")
        }

        val file = Files.createTempFile("ptcg-layers", ".psd").toFile()
        LayeredFiles.write(file, width, height, parts.map { PixelLayer(it.part.displayName, it.width, it.height, it.rgba, it.x, it.y) })
        val bytes = file.readBytes()
        assertEquals("8BPS", bytes.copyOfRange(0, 4).decodeToString())
        assertTrue(names.all { name -> bytes.decodeToString(throwOnInvalidSequence = false).contains(name) })
    }

    @Test
    fun `pictures are numbered as the Artwork list shows them, top first`() {
        fun nameOf(index: Int) =
            CardScene.Part(CardElement.ART, "art:$index", Rect(0f, 0f, 1f, 1f), emptyList(), pictures = 2) {}.displayName
        assertEquals("Picture 1", nameOf(1))
        assertEquals("Picture 2", nameOf(0))
    }
}
