package com.isycat.cardstudio.ptcg.editor

import com.isycat.cardstudio.kit.editor.PluginPrefs
import com.isycat.cardstudio.ptcg.model.CardCodec
import com.isycat.cardstudio.ptcg.model.PtcgCard
import com.isycat.cardstudio.ptcg.render.AssetPack
import com.isycat.cardstudio.ptcg.render.of
import java.io.File
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class CardEditorTest {
    private val dir: File = Files.createTempDirectory("ptcg-editor").toFile()
    private val editor = CardEditor(PluginPrefs(File(dir, PluginPrefs.FILE_NAME)), ArtStore(AssetPack.of()))

    @Test
    fun `typing into one field is one step to undo, and redo brings it back`() {
        editor.newCard(PtcgCard(name = ""))
        "Mew".forEachIndexed { i, _ -> editor.edit("name") { it.copy(name = "Mew".take(i + 1)) } }
        editor.edit("hp") { it.copy(hp = "60") }
        editor.undo()
        assertEquals("Mew", editor.card?.name)
        assertEquals("", editor.card?.hp)
        editor.undo()
        assertEquals("", editor.card?.name)
        editor.redo()
        assertEquals("Mew", editor.card?.name)
    }

    @Test
    fun `a saved card is clean until it's changed, and is remembered`() {
        val file = File(dir, "Mew.ptcgcard")
        CardCodec.write(PtcgCard(name = "Mew"), file)
        assertTrue(editor.open(file).isSuccess)
        assertFalse(editor.dirty)
        editor.edit { it.copy(hp = "60") }
        assertTrue(editor.dirty)
        assertTrue(editor.save().isSuccess)
        assertFalse(editor.dirty)
        assertEquals("60", CardCodec.read(file).hp)
        assertEquals(listOf(file.absoluteFile), editor.prefs.recentCards.map { it.absoluteFile })
    }
}
