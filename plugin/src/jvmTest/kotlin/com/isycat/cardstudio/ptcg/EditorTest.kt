package com.isycat.cardstudio.ptcg

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isFocused
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextReplacement
import com.isycat.cardstudio.kit.testing.EditorWindow
import com.isycat.cardstudio.kit.ui.CardFrame
import com.isycat.cardstudio.kit.ui.PREVIEW_TAG
import com.isycat.cardstudio.ptcg.model.Design
import com.isycat.cardstudio.ptcg.model.Effects
import com.isycat.cardstudio.ptcg.model.Misc
import com.isycat.cardstudio.ptcg.model.TypedAmount
import com.isycat.cardstudio.ptcg.plugin.EditorSession
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/** The editor in a window. Each test saves how it looks into `build/screenshots`. */
@OptIn(ExperimentalTestApi::class)
class EditorTest {
    @Test
    fun `Tab hides the panels after a click on the card, and F6 goes round them`() = TestCards.ex.inEditor { checkPanelKeys() }

    @Test
    fun `a double click on a printed field gives its editor the keyboard`() = TestCards.ex.inEditor { checkDoubleClick("name") }

    @Test
    fun `no field is too narrow for its value in the narrowest columns`() = TestCards.ex.inEditor(height = 2400) {
        assertEquals(emptyList(), crampedFields())
        screenshot("narrowest-panels")
    }

    @Test
    fun `a cost too long for its field is drawn cut off`() {
        val card = TestCards.ex.copy(moves = TestCards.ex.moves.map { it.copy(cost = "PPPPPCCCCCPPPPP") })
        card.inEditor(height = 2400) {
            crampedFields()
            drawn()
        }
    }

    @Test
    fun `the symbols open beside their panel`() = TestCards.ex.inEditor {
        checkSymbolPicker("Insert a symbol")
        screenshot("symbols")
    }

    @Test
    fun `a card is shown as it's printed, and typing in a panel changes it`() = TestCards.ex.withArt().inEditor { session ->
        screenshot("ex")
        onAllNodes(hasSetTextAction() and hasText("Ink Ball")).onFirst().performTextReplacement("Ink Storm")
        drawn()
        assertEquals("Ink Storm", session.editor.card.moves[1].name)
        assertEquals("Ink Storm", session.scenes.scene?.card?.moves?.get(1)?.name)
        assertTrue(session.editor.dirty)
    }

    @Test
    fun `a new card is drawn`() = TestCards.game.starter().inEditor {
        assertTrue(drawn().scene.parts.isNotEmpty())
        screenshot("new")
    }

    @Test
    fun `a trainer has an effect, no moves`() = TestCards.trainer.withArt().inEditor {
        onNodeWithText("Effect").assertExists()
        onNodeWithText("Attacks").assertDoesNotExist()
        onNodeWithText("Weakness and retreat").assertDoesNotExist()
        screenshot("trainer")
    }

    @Test
    fun `a click on a printed field edits it there`() = TestCards.ex.inEditor { session ->
        opensEach("name", "hp", "type", "weakness", "resistance", "retreat", "illustrator", "number", "regulation", "rarity")
        opensEach("move:0:name", "move:0:text", "move:1:name", "move:1:cost", "move:1:damage")
        clickOnCard("move:1:text")
        screenshot("on-card-move-text")
    }

    /** "We can't click on ... when they are currently empty". */
    @Test
    fun `an empty field is edited where it would print`() {
        val empty = TestCards.ex.copy(
            name = "",
            retreat = 0,
            weakness = TypedAmount(),
            resistance = TypedAmount(),
            moves = TestCards.ex.moves.map { it.copy(cost = "", damage = "", text = "") },
            info = TestCards.ex.info.copy(illustrator = "", number = "", total = "", regulation = ""),
        )
        empty.inEditor {
            opensEach("name", "retreat", "weakness", "resistance", "move:0:text", "move:1:text", "move:1:cost", "move:1:damage")
            opensEach("illustrator", "number", "regulation")
        }
        TestCards.ex.copy(info = TestCards.ex.info.copy(setText = ""), misc = Misc(setSymbol = "none")).inEditor { opensEach("set") }
        TestCards.ex.copy(misc = Misc(raritySymbol = "none")).inEditor { opensEach("rarity") }
        TestCards.basic.copy(flavor = "", dex = "").inEditor { opensEach("flavor", "dex") }
    }

    @Test
    fun `the rarity mark is chosen on the card without changing the design`() = TestCards.ex.inEditor { session ->
        val design = session.editor.card.design
        clickOnCard("rarity")
        screenshot("on-card-rarity")
        onAllNodesWithText("Uncommon").onFirst().performClick()
        waitForIdle()
        assertEquals("uncommon", session.editor.card.misc.raritySymbol)
        assertEquals(design, session.editor.card.design)
    }

    @Test
    fun `the border strip has its settings on the card`() = TestCards.fullArt.inEditor {
        clickOnCard("strip:left")
        screenshot("on-card-strip")
        for (label in listOf("Opacity", "Brightness")) onNodeWithText(label, useUnmergedTree = true).assertExists()
    }

    @Test
    fun `a copyright line left off is clicked where it would print, and printed again`() {
        val off = TestCards.fullArt.copy(info = TestCards.fullArt.info.copy(hideCopyright = true))
        off.inEditor { session ->
            clickOnCard("copyright")
            // The panel has the same button, scrolled out of sight here.
            val shown = SemanticsMatcher("is in sight") { !it.boundsInRoot.isEmpty }
            onNode(hasContentDescription("Print the copyright line") and shown).performClick()
            waitForIdle()
            assertFalse(session.editor.card.info.hideCopyright)
        }
    }

    @Test
    fun `the picture's panels show while it's picked`() = TestCards.ex.withArt().inEditor { session ->
        session.editor.pick("art:0")
        drawn()
        for (label in listOf("Placement", "Print on", "Golden")) onNodeWithText(label).assertExists()
        screenshot("picture")
    }

    @Test
    fun `an effect is found by name and put on the card`() = TestCards.ex.withArt().inEditor { session ->
        onNodeWithText("Add effect…").performClick()
        screenshot("effects")
        val effect = Effects.offered.last()
        onAllNodes(hasSetTextAction() and hasText("")).onLast().performTextReplacement(effect.name)
        waitForIdle()
        onAllNodes(hasText(effect.name) and hasClickAction()).onLast().performClick()
        waitForIdle()
        assertEquals(effect, Effects.of(session.editor.card.art.last().source))
        assertFalse(session.actions.showingEffects)
        assertFalse(drawn().frame is CardFrame.Missing)
    }

    @Test
    fun `a dragged move is offset`() = TestCards.ex.inEditor { session ->
        session.editor.pick("move:1")
        val move = session.view.toScreen(checkNotNull(drawn().scene.boundsOf("move:1")))
        onNodeWithTag(PREVIEW_TAG).performMouseInput {
            moveTo(move.center)
            press()
            repeat(DRAG_STEPS) { moveBy(Offset(0f, DRAG_STEP)) }
            release()
        }
        waitForIdle()
        assertTrue(session.editor.card.moves[1].offsetY > 0)
    }

    /** Selecting text with the mouse in a move's field moves the caret, not the move. */
    @Test
    fun `dragging in a move's text doesn't reorder the moves`() = TestCards.ex.inEditor(height = 1400) { session ->
        val names = session.editor.card.moves.map { it.name }
        onAllNodes(hasSetTextAction() and hasText("Ink Ball")).onFirst().performMouseInput {
            moveTo(center)
            press()
            repeat(DRAG_STEPS) { moveBy(Offset(0f, -LONG_STEP)) }
            release()
        }
        waitForIdle()
        assertEquals(names, session.editor.card.moves.map { it.name })
    }

    @Test
    fun `the Pokémon it evolves from is offered while its name is typed`() =
        TestCards.evolved.copy(evolvesFrom = "", evolvesFromPokemon = null).inEditor { session ->
            session.editor.pick("evolves-from", "evolves-from")
            waitForIdle()
            onAllNodes(hasSetTextAction() and isFocused()).onFirst().performTextReplacement("Lamp")
            screenshot("evolves-from")
            onNodeWithText("Lampent").performClick()
            waitForIdle()
            assertEquals("lampent", session.editor.card.evolvesFromPokemon)
            assertEquals("Lampent", session.editor.card.evolvesFrom)
        }

    @Test
    fun `the evolves-from picture is moved within its window`() {
        val own = TestCards.evolved.withArt().let { it.copy(evolvesFromArt = it.art.first()) }
        own.inEditor(height = 2600) { session ->
            openMisc()
            screenshot("misc-evolves-from")
            val before = drawn()
            session.editor.edit(name = "Move") { it.copy(evolvesFromArt = it.evolvesFromArt?.copy(x = 0.25, y = 0.1)) }
            val after = drawn()
            assertTrue(before !== after)
            onNodeWithContentDescription("Use the official artwork").performClick()
            waitForIdle()
            assertEquals(null, session.editor.card.evolvesFromArt)
        }
    }

    @Test
    fun `misc unfolds`() = TestCards.ex.copy(misc = Misc(frameHue = 24.0)).inEditor(height = 2600) {
        openMisc()
        screenshot("misc")
        onNodeWithText("Reset all overrides").performScrollTo().performClick()
        assertEquals(Misc(), it.editor.card.misc)
    }

    @Test
    fun `without frames the editor says so and asks for their directory`() = TestCards.basic.inEditor { session ->
        assertNotNull(session.scenes.scene)
        assertEquals(
            session.scenes.scene!!.frame is CardFrame.Missing,
            onAllNodesWithText("Frames directory…").fetchSemanticsNodes().isNotEmpty(),
        )
        screenshot("no-frames")
    }

    /** The Frame setting shows only where the look lacks a frame for some of the era's types, so a type can borrow one. */
    @Test
    fun `the Frame setting shows only where it changes the frame`() {
        val futuristic = TestCards.design(Design(type = "psychic", subtype = "ex-basic", rarity = "futuristic"))
        for (card in listOf(TestCards.basic, TestCards.basic.copy(design = futuristic))) {
            card.inEditor { session ->
                val matters = session.choices.frameMatters(card, card.design.type)
                assertEquals(matters, onAllNodesWithText("Frame").fetchSemanticsNodes().isNotEmpty())
            }
        }
    }

    private fun EditorWindow<*, *>.openMisc() {
        onNodeWithContentDescription("Misc").performClick()
        waitForIdle()
    }

    private companion object {
        const val DRAG_STEPS = 4
        const val DRAG_STEP = 10f
        const val LONG_STEP = 60f
    }
}
