package com.isycat.cardstudio.ptcg

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.toAwtImage
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.SkikoComposeUiTest
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextInputSelection
import androidx.compose.ui.test.runSkikoComposeUiTest
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.unit.Density
import com.isycat.cardstudio.kit.desktop.GeneratorMicroApp
import com.isycat.cardstudio.kit.desktop.asGeneratorHost
import com.isycat.cardstudio.kit.dev.DevHost
import com.isycat.cardstudio.kit.dev.DevShell
import com.isycat.cardstudio.kit.dev.DevTheme
import com.isycat.cardstudio.kit.ui.PREVIEW_TAG
import com.isycat.cardstudio.kit.ui.rect
import com.isycat.cardstudio.ptcg.model.ArtLayer
import com.isycat.cardstudio.ptcg.model.ArtPlacement
import com.isycat.cardstudio.ptcg.model.CardCodec
import com.isycat.cardstudio.ptcg.model.CardInfo
import com.isycat.cardstudio.ptcg.model.CardKind
import com.isycat.cardstudio.ptcg.model.Design
import com.isycat.cardstudio.ptcg.model.EnergyType
import com.isycat.cardstudio.ptcg.model.LayerTags
import com.isycat.cardstudio.ptcg.model.Move
import com.isycat.cardstudio.ptcg.model.MoveKind
import com.isycat.cardstudio.ptcg.model.PtcgCard
import com.isycat.cardstudio.ptcg.model.TextStyle
import com.isycat.cardstudio.ptcg.model.TypedAmount
import com.isycat.cardstudio.ptcg.plugin.EditorSession
import com.isycat.cardstudio.ptcg.plugin.PtcgGenerator
import com.isycat.cardstudio.ptcg.ui.Sections
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import org.junit.jupiter.api.Tag
import java.awt.AlphaComposite
import java.awt.Color
import java.awt.GradientPaint
import java.awt.RadialGradientPaint
import java.awt.RenderingHints
import java.awt.image.BufferedImage
import java.io.File
import java.nio.file.Files
import javax.imageio.ImageIO
import kotlin.random.Random
import kotlin.test.Test

/**
 * Renders the editor's screens into `build/screenshots`, inside the stand-in for cardSTUDIO, for reviewing how a
 * change looks. Run with `gradlew :plugin:screenshots` (with `PTCG_ASSETS` naming the design pictures); the normal test
 * run skips these.
 */
@Tag("screenshots")
@OptIn(ExperimentalTestApi::class)
class ScreenshotTest {
    private val out = File(System.getProperty("ptcg.screenshotsDir") ?: "build/screenshots").apply { mkdirs() }

    /** A fresh editor in a folder of its own, with two cards saved in it to open. */
    class Scene {
        val dir: File = Files.createTempDirectory("ptcg-shots").toFile()
        val host = DevHost(File(dir, "config"))
        val session = EditorSession(host.asGeneratorHost(), scope = CoroutineScope(Dispatchers.Unconfined))
        val app = GeneratorMicroApp(PtcgGenerator { session })
        val editor get() = session.editor
        val cards = File(dir, "Cards").apply { mkdirs() }
        val mewtwo = File(cards, "Mewtwo ex.ptcgcard")
        val research = File(cards, "Professor's Research.ptcgcard")
        val espurr = File(cards, "Espurr.ptcgcard")

        init {
            Art.write(File(cards, "mewtwo.png"), Art.COSMIC)
            Art.write(File(cards, "lab.png"), Art.WARM)
            CardCodec.write(Cards.mewtwo(session), mewtwo)
            CardCodec.write(Cards.research(session), research)
            CardCodec.write(Cards.espurr(session), espurr)
        }

        fun open(file: File) = check(editor.open(file).isSuccess) { "Couldn't open $file" }
    }

    private fun shoot(
        name: String,
        widthDp: Int = 1400,
        heightDp: Int = 900,
        arrange: Scene.() -> Unit = {},
        act: SkikoComposeUiTest.(Scene) -> Unit = {},
    ) = runSkikoComposeUiTest(Size(widthDp * DENSITY, heightDp * DENSITY), Density(DENSITY)) {
        val scene = Scene().apply(arrange)
        setContent { DevTheme { DevShell(scene.app, scene.host) } }
        settle(scene)
        act(scene)
        settle(scene)
        ImageIO.write(captureToImage().toAwtImage(), "png", File(out, "$name.png"))
    }

    private fun SkikoComposeUiTest.settle(scene: Scene) {
        repeat(SETTLE_ROUNDS) {
            waitForIdle()
            waitUntil(timeoutMillis = SCENE_TIMEOUT_MS) {
                scene.editor.card == null ||
                    (!scene.session.scenes.busy && scene.session.scenes.scene != null)
            }
            Thread.sleep(PAUSE_MS)
            mainClock.advanceTimeBy(ANIMATION_MS)
        }
        waitForIdle()
    }

    /** The field whose text contains [text]. */
    private fun SkikoComposeUiTest.field(text: String): SemanticsNodeInteraction =
        onAllNodes(hasSetTextAction() and hasText(text, substring = true)).onFirst()

    /** Focuses the field holding [text] with the caret [offset] characters into [at] within it. */
    private fun SkikoComposeUiTest.caret(text: String, at: String, offset: Int) {
        val node = field(text)
        node.performScrollTo()
        node.performSemanticsAction(SemanticsActions.RequestFocus)
        val whole = Cards.ERASURE_TEXT
        node.performTextInputSelection(TextRange(whole.indexOf(at) + offset))
    }

    /** Clicks the middle of [field]'s box on the card, the way a person clicks the thing they want to change. */
    private fun SkikoComposeUiTest.clickOnCard(scene: Scene, field: String) {
        val box = scene.session.scenes.scene!!.scene.hits.of(field) ?: error("The card doesn't print $field")
        val at = scene.session.view.toScreen(box.rect()).center
        onNodeWithTag(PREVIEW_TAG).performMouseInput {
            moveTo(at)
            press()
            release()
        }
        waitForIdle()
        check(scene.editor.onCard.field == field) {
            "Clicking $field opened ${scene.editor.onCard.field ?: "nothing"} instead"
        }
    }

    @Test
    fun `01 start prompt with recent cards`() = shoot("01-start-recent", arrange = {
        editor.prefs.rememberCard(research)
        editor.prefs.rememberCard(mewtwo)
    })

    @Test
    fun `02 a Pokemon ex`() = shoot("02-pokemon-ex", arrange = { open(mewtwo) })

    @Test
    fun `03 a trainer`() = shoot("03-trainer", arrange = { open(research) })

    @Test
    fun `04 misc expanded`() = shoot("04-misc", arrange = {
        open(mewtwo)
        session.sections.expand(Sections.MISC)
    }, act = { onNodeWithText("Wording").performScrollTo() })

    @Test
    fun `05 misc text colours and print layers`() = shoot("05-misc-layers", arrange = {
        open(mewtwo)
        session.sections.expand(Sections.MISC)
        editor.edit { it.copy(layers = mapOf("name" to listOf("Color"))) }
    }, act = { onNodeWithText("Put all of these back to the design's own").performScrollTo() })

    @Test
    fun `06 editing a move, caret outside the icons`() = shoot("06-move-caret-outside", arrange = { open(mewtwo) }, act = {
        caret(Cards.ERASURE_TEXT.take(20), "Energy from", 0)
    })

    @Test
    fun `07 editing a move, caret inside an icon`() = shoot("07-move-caret-inside", arrange = { open(mewtwo) }, act = {
        caret(Cards.ERASURE_TEXT.take(20), "[P]", 2)
    })

    /** Points at the middle of [field]'s box on the card, as a person does on their way to clicking it. */
    private fun SkikoComposeUiTest.pointAtOnCard(scene: Scene, field: String) {
        val box = scene.session.scenes.scene!!.scene.hits.of(field) ?: error("The card doesn't print $field")
        val at = scene.session.view.toScreen(box.rect()).center
        onNodeWithTag(PREVIEW_TAG).performMouseInput {
            moveTo(Offset(at.x - HOVER_NUDGE, at.y))
            moveTo(at)
        }
    }

    @Test
    fun `08 a part picked in the preview, another pointed at`() = shoot("08-preview-picked", arrange = { open(mewtwo) }, act = { scene ->
        scene.editor.pick("move:1")
        waitForIdle()
        pointAtOnCard(scene, "name")
    })

    @Test
    fun `09 unsaved changes`() = shoot("09-unsaved-dialog", arrange = {
        open(mewtwo)
        editor.edit { it.copy(hp = "240") }
        session.actions.newCard()
    })

    @Test
    fun `10 type picker`() = shoot("10-type-picker", arrange = { open(mewtwo) }, act = {
        onAllNodesWithText("Psychic").onFirst().performClick()
    })

    @Test
    fun `10b type picker of an older era`() = shoot("10b-type-picker-sword-shield", arrange = {
        open(mewtwo)
        editor.edit { it.copy(design = session.catalog.normalise(Design("sword-and-shield", type = "psychic", subtype = "basic"))) }
    }, act = {
        onAllNodesWithText("Psychic").onFirst().performClick()
    })

    @Test
    fun `11 symbols menu`() = shoot("11-symbols-menu", arrange = { open(mewtwo) }, act = {
        field(Cards.ERASURE_TEXT.take(20)).performScrollTo()
        onAllNodes(androidx.compose.ui.test.hasContentDescription("Insert a symbol")).onFirst().performClick()
    })

    @Test
    fun `12 rail menu`() = shoot("12-rail-menu", arrange = { open(mewtwo) }, act = {
        onNodeWithContentDescription("Project menu").performClick()
    })

    @Test
    fun `13 artwork picked`() = shoot("13-art-picked", arrange = {
        open(mewtwo)
        editor.pick("art:0")
    })

    @Test
    fun `14 recent cards dialog`() = shoot("14-recent-dialog", arrange = {
        editor.prefs.rememberCard(research)
        open(mewtwo)
        session.actions.showingRecent = true
    })

    @Test
    fun `15 frames not installed`() = shoot("15-frames-missing", arrange = {
        open(mewtwo)
        editor.edit { it.copy(design = session.catalog.normalise(Design(era = "pocket", type = "psychic"))) }
    })

    @Test
    fun `16 short window`() = shoot("16-short-window", widthDp = 1280, heightDp = 720, arrange = { open(mewtwo) })

    @Test
    fun `17 sent to the sheet`() = shoot("17-sent-to-sheet", arrange = { open(mewtwo) }, act = { scene ->
        scene.session.actions.sendToSheet()
        waitUntil(timeoutMillis = SCENE_TIMEOUT_MS) { scene.host.cards.isNotEmpty() }
        check(scene.host.cards.single().layers.map { it.tag } == listOf("White", "Color")) { "Unexpected layers" }
    })

    @Test
    fun `18 misc, a boxed mark's colours`() = shoot("18-misc-boxed-mark", arrange = {
        open(mewtwo)
        session.sections.expand(Sections.MISC)
        editor.edit { c ->
            val styles = mapOf("regulation" to TextStyle(color = "#FFFFFF", background = "#7B3FC4"), "name" to TextStyle(color = "#2A0E4F"))
            c.copy(misc = c.misc.copy(textStyles = styles, frameHue = 24.0))
        }
    }, act = {
        // Scrolled past it first, so it isn't under the panel's fade at the bottom.
        onNodeWithText("Print layers").performScrollTo()
        onNodeWithText("Every text").performClick()
        onAllNodes(hasText("Regulation mark") and hasClickAction()).onFirst().performClick()
        onNodeWithText("Box fill").performScrollTo()
    })

    @Test
    fun `19 a Mega ex on a borrowed 30th frame`() = shoot("19-mega-30th", arrange = {
        open(mewtwo)
        editor.edit {
            it.copy(name = "Gardevoir", design = Design(type = "psychic", subtype = "ex-mega-basic", rarity = "futuristic"))
        }
    }, act = { onNodeWithText("30th Futuristic").performClick() })

    @Test
    fun `20 evolves-from suggestions`() = shoot("20-evolves-from-offers", arrange = {
        open(mewtwo)
        editor.edit { it.copy(name = "Chandelure", design = Design(type = "fire", subtype = "stage-2"), evolvesFrom = "Lamp") }
    }, act = { scene ->
        val node = field("Lamp")
        node.performScrollTo()
        node.performSemanticsAction(SemanticsActions.RequestFocus)
        waitUntilArtwork(scene, "lampent")
    })

    @Test
    fun `21 evolves-from picture in Misc`() = shoot("21-misc-evolves-from", arrange = {
        open(mewtwo)
        editor.edit {
            it.copy(
                name = "Chandelure",
                design = Design(type = "fire", subtype = "stage-2"),
                evolvesFrom = "Lampent",
                evolvesFromPokemon = "lampent",
            )
        }
        session.sections.expand(Sections.MISC)
    }, act = { scene ->
        waitUntilArtwork(scene, "lampent")
        onNodeWithText("Use your own…").performScrollTo()
    })

    @Test
    fun `22 a white-ink picture`() = shoot("22-white-ink", arrange = {
        open(mewtwo)
        editor.edit { c ->
            val ink = c.art.first().copy(placement = ArtPlacement.ABOVE_TEXT, layers = listOf(LayerTags.WHITE), whiteFromBrightness = true)
            c.copy(art = c.art + ink)
        }
        editor.pick("art:1")
    })

    @Test
    fun `23 a picture over the border`() = shoot("23-over-border", arrange = {
        open(mewtwo)
        editor.edit { c -> c.copy(art = c.art.mapIndexed { i, a -> if (i == 0) a.copy(placement = ArtPlacement.OVER_BORDER) else a }) }
        editor.pick("art:0")
    })

    @Test
    fun `24 the export menu by Send to sheet`() = shoot("24-export-menu", arrange = { open(mewtwo) }, act = {
        onNodeWithContentDescription("More ways to export").performClick()
    })

    @Test
    fun `25 the copyright line under Small print`() = shoot("25-copyright", arrange = {
        open(mewtwo)
        session.sections.expand(Sections.INFO)
    }, act = { onNodeWithText("Misc").performScrollTo() })

    @Test
    fun `26 a reworded copyright line`() = shoot("26-copyright-own", arrange = {
        open(mewtwo)
        editor.edit { it.copy(info = it.info.copy(copyright = "©2026 isycat / Pokémon / Nintendo / Creatures / GAME FREAK")) }
        session.sections.expand(Sections.INFO)
    }, act = { onNodeWithText("Misc").performScrollTo() })

    @Test
    fun `27 a move offset, dragged on the card`() = shoot("27-move-offset", arrange = {
        open(mewtwo)
        session.sections.expand(Sections.MISC)
        editor.pick("move:1")
    }, act = { scene ->
        val built = scene.session.scenes.scene!!.scene
        val move = scene.session.view.toScreen(built.boundsOf("move:1")!!)
        onNodeWithTag(PREVIEW_TAG).performMouseInput {
            moveTo(move.center)
            press()
            repeat(DRAG_STEPS) { moveBy(Offset(0f, MOVE_DRAG / DRAG_STEPS)) }
            release()
        }
        waitForIdle()
        check(scene.editor.card!!.moves[1].offsetY > 0) { "The drag didn't offset the move" }
        onNodeWithText("Ability badges").performScrollTo()
    })

    @Test
    fun `28 a Diamond & Pearl Pokemon's level`() = shoot("28-dp-level", arrange = {
        open(mewtwo)
        editor.edit {
            it.copy(
                name = "Groudon",
                level = "45",
                hp = "100",
                design = Design(era = "diamond-and-pearl", type = "fighting", subtype = "basic"),
            )
        }
    })

    @Test
    fun `29 the name edited where it's printed`() = shoot("29-on-card-name", arrange = { open(mewtwo) }, act = { scene ->
        clickOnCard(scene, "name")
    })

    @Test
    fun `30 an attack's text edited on the card`() = shoot("30-on-card-move-text", arrange = { open(mewtwo) }, act = { scene ->
        clickOnCard(scene, "move:1:text")
    })

    @Test
    fun `31 an attack's energy cost on the card`() = shoot("31-on-card-cost", arrange = { open(mewtwo) }, act = { scene ->
        clickOnCard(scene, "move:1:cost")
    })

    @Test
    fun `32 the type symbol's choices on the card`() = shoot("32-on-card-type", arrange = { open(mewtwo) }, act = { scene ->
        clickOnCard(scene, "type")
    })

    @Test
    fun `33 weakness edited on the card`() = shoot("33-on-card-weakness", arrange = { open(mewtwo) }, act = { scene ->
        clickOnCard(scene, "weakness")
    })

    @Test
    fun `34 the small print at the foot of the card`() = shoot("34-on-card-small-print", arrange = { open(mewtwo) }, act = { scene ->
        clickOnCard(scene, "illustrator")
    })

    @Test
    fun `35 pointing at the flavour text`() = shoot("35-hover-flavour", arrange = { open(espurr) }, act = { scene ->
        pointAtOnCard(scene, "flavor")
    })

    @Test
    fun `36 pointing at the resistance`() = shoot("36-hover-resistance", arrange = { open(espurr) }, act = { scene ->
        pointAtOnCard(scene, "resistance")
    })

    @Test
    fun `37 pointing at the HP, at the top`() = shoot("37-hover-hp", arrange = { open(espurr) }, act = { scene ->
        pointAtOnCard(scene, "hp")
    })

    @Test
    fun `38 pointing at the small print, zoomed in`() = shoot("38-hover-small-print-zoomed", arrange = { open(espurr) }, act = { scene ->
        val view = scene.session.view
        val box = scene.session.scenes.scene!!.scene.hits.of("number")!!
        view.zoom(ZOOM_IN, view.toScreen(box.rect()).center)
        waitForIdle()
        pointAtOnCard(scene, "number")
    })

    @Test
    fun `39 the whole picture picked`() = shoot("39-art-picked-outline", arrange = { open(mewtwo) }, act = { scene ->
        scene.editor.pick("art:0")
        waitForIdle()
        pointAtOnCard(scene, "retreat")
    })

    // "We can't change the rarity star thing on its own by clicking it, because it changes the whole
    // frame type instead." The mark opens the marks, and picking one leaves the design's rarity, and so the frame, as it was.
    @Test
    fun `40 the rarity mark chosen on the card, not the frame`() = shoot("40-on-card-rarity-mark", arrange = {
        open(mewtwo)
    }, act = { scene ->
        val design = scene.editor.card!!.design
        clickOnCard(scene, "rarity")
        onAllNodesWithText("Uncommon").onFirst().performClick()
        waitForIdle()
        val card = scene.editor.card!!
        check(card.misc.raritySymbol == "uncommon") { "The mark is ${card.misc.raritySymbol}, not uncommon" }
        check(card.design == design) { "Picking the mark changed the design to ${card.design}" }
        clickOnCard(scene, "rarity")
    })

    // "We can't click on retreat costs, mana costs, resistance etc. when they are currently empty.
    // Same with empty text of abilities/attacks, name, pokemon bottom-left footer stuff." Each empty field is clicked where
    // the design lays it out, and opens its editor, empty.
    private fun emptied(change: (PtcgCard) -> PtcgCard): Scene.() -> Unit = {
        open(mewtwo)
        editor.edit { change(it) }
    }

    private fun emptyMove(change: (Move) -> Move): Scene.() -> Unit = emptied { it.copy(moves = it.moves.map(change)) }

    @Test
    fun `41 an empty name edited where it would print`() =
        shoot("41-on-card-empty-name", arrange = emptied { it.copy(name = "") }, act = { clickOnCard(it, "name") })

    @Test
    fun `42 no retreat cost, edited where it would print`() =
        shoot("42-on-card-empty-retreat", arrange = emptied { it.copy(retreat = 0) }, act = { clickOnCard(it, "retreat") })

    @Test
    fun `43 no weakness, edited where it would print`() =
        shoot("43-on-card-empty-weakness", arrange = emptied { it.copy(weakness = TypedAmount()) }, act = { clickOnCard(it, "weakness") })

    @Test
    fun `44 no resistance, edited where it would print`() = shoot(
        "44-on-card-empty-resistance",
        arrange = emptied {
            it.copy(resistance = TypedAmount())
        },
        act = { clickOnCard(it, "resistance") },
    )

    @Test
    fun `45 an attack's empty text edited under its name`() =
        shoot("45-on-card-empty-attack-text", arrange = emptyMove { it.copy(text = "") }, act = { clickOnCard(it, "move:1:text") })

    @Test
    fun `46 an ability's empty text edited under its name`() =
        shoot("46-on-card-empty-ability-text", arrange = emptyMove { it.copy(text = "") }, act = { clickOnCard(it, "move:0:text") })

    @Test
    fun `47 an attack's empty energy cost edited at the start of its line`() =
        shoot("47-on-card-empty-attack-cost", arrange = emptyMove { it.copy(cost = "") }, act = { clickOnCard(it, "move:1:cost") })

    @Test
    fun `48 an attack's empty damage edited at the end of its line`() =
        shoot("48-on-card-empty-attack-damage", arrange = emptyMove { it.copy(damage = "") }, act = { clickOnCard(it, "move:1:damage") })

    @Test
    fun `49 an empty illustrator edited in the footer`() = shoot(
        "49-on-card-empty-illustrator",
        arrange = emptied {
            it.copy(info = it.info.copy(illustrator = ""))
        },
        act = { clickOnCard(it, "illustrator") },
    )

    @Test
    fun `50 an empty card number edited in the footer`() = shoot(
        "50-on-card-empty-number",
        arrange = emptied {
            it.copy(info = it.info.copy(number = "", total = ""))
        },
        act = { clickOnCard(it, "number") },
    )

    @Test
    fun `51 an empty regulation mark edited in the footer`() = shoot(
        "51-on-card-empty-regulation",
        arrange = emptied {
            it.copy(info = it.info.copy(regulation = ""))
        },
        act = { clickOnCard(it, "regulation") },
    )

    @Test
    fun `52 an empty set symbol edited in the footer`() = shoot(
        "52-on-card-empty-set",
        arrange = emptied {
            it.copy(info = it.info.copy(setText = ""), misc = it.misc.copy(setSymbol = "none"))
        },
        act = { clickOnCard(it, "set") },
    )

    @Test
    fun `53 no rarity mark, chosen where it would print`() = shoot(
        "53-on-card-no-rarity",
        arrange = emptied {
            it.copy(misc = it.misc.copy(raritySymbol = "none"))
        },
        act = { clickOnCard(it, "rarity") },
    )

    @Test
    fun `54 flavour text the card hasn't got, edited where it would print`() = shoot("54-on-card-empty-flavour", arrange = {
        open(espurr)
        editor.edit { it.copy(flavor = "") }
    }, act = { clickOnCard(it, "flavor") })

    @Test
    fun `55 an empty Pokédex line edited where it would print`() = shoot("55-on-card-empty-dex", arrange = {
        open(espurr)
        editor.edit { it.copy(design = session.catalog.normalise(Design(type = "psychic", subtype = "basic")), dex = "") }
    }, act = { clickOnCard(it, "dex") })

    // the rarity menu listed only the three plain marks and a picture's file name, laid out two
    // ways. It lists the symbols real cards of the era print, each by its name with its picture, the same in both.
    private fun rarityMenu(era: String): Scene.() -> Unit = {
        open(mewtwo)
        editor.edit { it.copy(design = session.catalog.normalise(it.design.copy(era = era))) }
    }

    @Test
    fun `56 the rarity marks of Scarlet & Violet`() =
        shoot("56-rarity-marks-scarlet-violet", arrange = rarityMenu("scarlet-and-violet"), act = { clickOnCard(it, "rarity") })

    @Test
    fun `57 the rarity marks of Sword & Shield`() =
        shoot("57-rarity-marks-sword-shield", arrange = rarityMenu("sword-and-shield"), act = { clickOnCard(it, "rarity") })

    // "the now-separate frame border strip should be clickable and we should be able to set
    // opacity, saturation, etc. there in the popup". Clicking the strip opens its own settings, Omit frame and the
    // copyright line with them.
    @Test
    fun `58 the border strip clicked on the card`() = shoot("58-on-card-border-strip", arrange = { open(espurr) }, act = { scene ->
        // The left panel has some of the same labels (the frame's Hue, Omit frame): the popup adds one of each.
        val labels = listOf("Opacity", "Hue", "Saturation", "Brightness", "Omit frame", "Print the copyright line")
        fun count(label: String) = onAllNodesWithText(label).fetchSemanticsNodes().size +
            onAllNodesWithContentDescription(label).fetchSemanticsNodes().size
        val before = labels.associateWith(::count)
        clickOnCard(scene, "strip:left")
        waitForIdle()
        for (label in labels) check(count(label) > before.getValue(label)) { "the strip's popup has no $label" }
    })

    // "copyright should be able to toggle from the wysiwyg popup, not just the text". Left off,
    // the line is still clicked where it would print, and its popup prints it again.
    @Test
    fun `59 a copyright line left off, clicked where it would print`() = shoot("59-on-card-copyright-off", arrange = {
        open(espurr)
        editor.edit { it.copy(info = it.info.copy(hideCopyright = true)) }
    }, act = { scene ->
        clickOnCard(scene, "copyright")
        // The popup's toggle, drawn after the left panel's.
        onAllNodesWithContentDescription("Print the copyright line").onLast().performClick()
        waitForIdle()
        check(scene.editor.card?.info?.hideCopyright == false) { "The copyright line's popup didn't print it again" }
    })

    // Omit frame isn't Misc, and goes on the left pane; Variation, the least used setting there,
    // goes to the bottom of it.
    @Test
    fun `60 the left pane's end, Omit frame and Variation`() = shoot("60-left-pane-end", arrange = {
        open(espurr)
        editor.edit { it.copy(design = session.catalog.normalise(Design(type = "psychic", subtype = "ex-basic"))) }
    }, act = {
        onNodeWithText("Variation").performScrollTo()
        val variation = onNodeWithText("Variation").fetchSemanticsNode().boundsInRoot
        val artwork = onNodeWithText("Artwork").fetchSemanticsNode().boundsInRoot
        val omit = onNodeWithText("Omit frame").fetchSemanticsNode().boundsInRoot
        check(variation.top > artwork.top) { "Variation is above Artwork" }
        check(omit.top < artwork.top) { "Omit frame isn't in the Design section" }
    })

    // the Frame setting was shown even where it changes nothing. It's shown only where the look
    // lacks a frame for some of the era's types (the futuristic ex), so a type can borrow one ([DesignChoices.frameMatters]).
    @Test
    fun `61 the Frame setting only where it changes the frame`() = shoot("61-frame-setting", arrange = {
        open(espurr)
        editor.edit {
            it.copy(design = session.catalog.normalise(Design(type = "psychic", subtype = "ex-basic", rarity = "futuristic")))
        }
    }, act = { scene ->
        val card = scene.editor.card!!
        val matters = scene.session.choices.frameMatters(card, card.design.type)
        val shown = onAllNodesWithText("Frame").fetchSemanticsNodes().isNotEmpty()
        check(shown == matters) { "The Frame setting is shown: $shown, though picking a frame changes the picture: $matters" }
    })

    /** Waits for [id]'s official artwork to be fetched into the stand-in's config folder (or gives up after a while). */
    private fun SkikoComposeUiTest.waitUntilArtwork(scene: Scene, id: String) {
        runCatching { waitUntil(timeoutMillis = SCENE_TIMEOUT_MS) { File(scene.host.configDir, "pokemon/whole/$id.png").isFile } }
        Thread.sleep(PAUSE_MS)
    }

    /** The cards the screenshots show. */
    object Cards {
        const val ERASURE_TEXT =
            "You may discard up to 2 [P] Energy from your Benched Pokémon. " +
                "This attack does 60 more damage for each card you discarded in this way."

        fun mewtwo(session: EditorSession) = PtcgCard(
            design = session.catalog.normalise(Design(type = "psychic", subtype = "ex-basic")),
            name = "Mewtwo",
            hp = "230",
            moves =
            listOf(
                Move(
                    MoveKind.ABILITY,
                    "Psychic Barrier",
                    text = "Prevent all damage done to this Pokémon by attacks from your opponent's Basic [P] Pokémon.",
                ),
                Move(MoveKind.ATTACK, "Erasure Ball", cost = "PPC", damage = "160+", text = ERASURE_TEXT),
            ),
            weakness = TypedAmount(listOf(EnergyType.DARKNESS), "x2"),
            resistance = TypedAmount(listOf(EnergyType.FIGHTING), "-30"),
            retreat = 2,
            info = CardInfo(illustrator = "isycat", regulation = "G", setText = "MEW", number = "150", total = "165"),
            art = listOf(ArtLayer("mewtwo.png", scale = 1.0)),
        )

        /** A full-art Basic with every field of the foot filled in, flavour text and all. */
        fun espurr(session: EditorSession) = PtcgCard(
            design = session.catalog.normalise(Design(type = "psychic", subtype = "basic", rarity = "full-art")),
            name = "Espurr",
            hp = "60",
            moves = listOf(
                Move(
                    MoveKind.ATTACK,
                    "Buddy Attack",
                    cost = "C",
                    damage = "10+",
                    text = "If you played Emma from your hand during this turn, this attack does 60 more damage.",
                ),
            ),
            weakness = TypedAmount(listOf(EnergyType.DARKNESS), "x2"),
            resistance = TypedAmount(listOf(EnergyType.FIGHTING), "-30"),
            retreat = 1,
            flavor = "It keeps its intense psychic power from leaking out by using its ears to cover the organs emitting that power.",
            info = CardInfo(illustrator = "isycat", regulation = "A", setText = "SVC", number = "6", total = "9"),
            art = listOf(ArtLayer("mewtwo.png", scale = 1.0)),
        )

        fun research(session: EditorSession) = PtcgCard(
            design = session.catalog.normalise(Design(kind = CardKind.TRAINER, type = "supporter", subtype = null)),
            name = "Professor's Research",
            effect = "Discard your hand and draw 7 cards.",
            info = CardInfo(illustrator = "isycat", regulation = "G", setText = "SVI", number = "189", total = "198"),
            art = listOf(ArtLayer("lab.png")),
        )
    }

    /** Made-up artwork, so the screenshots need no pictures of their own. */
    private object Art {
        val COSMIC = listOf(Color(0x2A0E4F), Color(0x7B3FC4), Color(0xF3C6FF))
        val WARM = listOf(Color(0x4A2311), Color(0xD9823B), Color(0xFFE8B0))

        fun write(file: File, palette: List<Color>) {
            val w = 1500
            val h = 2100
            val image = BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB)
            image.createGraphics().apply {
                setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON)
                paint = GradientPaint(0f, 0f, palette[0], w.toFloat(), h.toFloat(), palette[1])
                fillRect(0, 0, w, h)
                val random = Random(palette.hashCode())
                composite = AlphaComposite.getInstance(AlphaComposite.SRC_OVER, 0.8f)
                repeat(STARS) {
                    color = palette[2]
                    val r = random.nextInt(2, 7)
                    fillOval(random.nextInt(w), random.nextInt(h), r, r)
                }
                composite = AlphaComposite.SrcOver
                paint =
                    RadialGradientPaint(
                        w / 2f,
                        h * 0.36f,
                        w * 0.42f,
                        floatArrayOf(0f, 0.55f, 1f),
                        arrayOf(palette[2], Color(palette[1].red, palette[1].green, palette[1].blue, 160), Color(0, 0, 0, 0)),
                    )
                fillOval((w * 0.08f).toInt(), (h * 0.06f).toInt(), (w * 0.84f).toInt(), (w * 0.84f).toInt())
                dispose()
            }
            ImageIO.write(image, "png", file)
        }
    }

    private companion object {
        const val DENSITY = 1.25f
        const val SETTLE_ROUNDS = 3
        const val SCENE_TIMEOUT_MS = 60_000L
        const val ANIMATION_MS = 600L
        const val PAUSE_MS = 150L
        const val STARS = 260
        const val HOVER_NUDGE = 20f
        const val ZOOM_IN = 3f
        const val MOVE_DRAG = 40f
        const val DRAG_STEPS = 4
    }
}
