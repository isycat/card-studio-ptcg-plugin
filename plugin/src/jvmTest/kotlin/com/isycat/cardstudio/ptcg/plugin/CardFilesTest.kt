package com.isycat.cardstudio.ptcg.plugin

import com.isycat.cardstudio.kit.desktop.GeneratorMicroApp
import com.isycat.cardstudio.kit.dev.DevHost
import com.isycat.cardstudio.kit.dev.useComposeGraphics
import com.isycat.cardstudio.kit.print.PrintSize
import com.isycat.cardstudio.ptcg.model.CardCodec
import com.isycat.cardstudio.ptcg.model.Design
import com.isycat.cardstudio.ptcg.model.PtcgCard
import kotlinx.coroutines.runBlocking
import java.io.File
import java.nio.file.Files
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * "i can't drag a ptcgcard, etc. into a sheet" and "sheet does not allow me to navigate to the card
 * file for editing". The sheet asks the tab to draw a .ptcgcard, and to open one, before the tab has been shown.
 */
class CardFilesTest {
    @BeforeTest
    fun graphics() = useComposeGraphics()

    private val dir = Files.createTempDirectory("ptcg-files").toFile()
    private val host = DevHost(File(dir, "config"))
    private val app = GeneratorMicroApp(PtcgGenerator())
    private val mew = File(dir, "Mew.ptcgcard").also {
        CardCodec.write(PtcgCard(design = Design(type = "psychic", subtype = "basic"), name = "Mew", hp = "60"), it)
    }

    @Test
    fun `the tab's own files are ptcgcard files`() {
        assertEquals(listOf("ptcgcard"), app.fileTypes.map { it.extension })
    }

    @Test
    fun `a ptcgcard file is drawn for the sheet, at 63 by 88 mm, its file the source`() {
        val cards = runBlocking { app.sheetCards(mew, host) }
        val layers = cards.single().layers
        assertTrue(layers.isNotEmpty())
        for (layer in layers) {
            assertEquals(PrintSize.CARD_WIDTH_PX to PrintSize.CARD_HEIGHT_PX, layer.image.width to layer.image.height, layer.tag)
            assertEquals(mew.absolutePath, layer.source)
        }
    }

    @Test
    fun `a ptcgcard file opens in the tab for editing`() {
        assertTrue(app.openFile(mew, host))
        assertEquals(listOf("Mew"), app.documents.map { it.name })
    }
}
