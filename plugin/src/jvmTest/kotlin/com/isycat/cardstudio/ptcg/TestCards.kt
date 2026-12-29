package com.isycat.cardstudio.ptcg

import com.isycat.cardstudio.kit.editor.CardPrefs
import com.isycat.cardstudio.kit.editor.CardStart
import com.isycat.cardstudio.kit.editor.FramesFolder
import com.isycat.cardstudio.kit.testing.EditorWindow
import com.isycat.cardstudio.kit.testing.TestProgram
import com.isycat.cardstudio.kit.testing.editorWindow
import com.isycat.cardstudio.ptcg.editor.BuiltScene
import com.isycat.cardstudio.ptcg.editor.DesignLook
import com.isycat.cardstudio.ptcg.model.ArtLayer
import com.isycat.cardstudio.ptcg.model.CardInfo
import com.isycat.cardstudio.ptcg.model.CardKind
import com.isycat.cardstudio.ptcg.model.Design
import com.isycat.cardstudio.ptcg.model.EnergyType
import com.isycat.cardstudio.ptcg.model.Move
import com.isycat.cardstudio.ptcg.model.MoveKind
import com.isycat.cardstudio.ptcg.model.PtcgCard
import com.isycat.cardstudio.ptcg.model.TypedAmount
import com.isycat.cardstudio.ptcg.plugin.EditorSession
import com.isycat.cardstudio.ptcg.plugin.PokemonCards
import com.isycat.cardstudio.ptcg.ui.FieldIcons
import com.isycat.cardstudio.ptcg.ui.cardView
import kotlinx.coroutines.runBlocking
import toolkit.files.FilePath
import java.awt.Color
import java.awt.GradientPaint
import java.awt.image.BufferedImage
import java.io.File
import java.nio.file.Files
import javax.imageio.ImageIO

/** Made-up cards that print every kind of field. */
internal object TestCards {
    const val BALL =
        "You may discard up to 2 [P] Energy from your Benched Pokémon. This attack does 60 more damage for each card you discarded in this way."

    /**
     * The game's files, its designs loaded once for all the tests. It keeps its settings in a folder of the tests' own,
     * with [TestFrames] for the ex and full-art cards; the others have no frame.
     */
    val game: PokemonCards by lazy {
        val folder = Files.createTempDirectory("ptcg-tests").toFile()
        PokemonCards(FilePath.of(folder.path)).also { game ->
            runBlocking { game.load() }
            for (design in listOf(EX, FULL_ART)) TestFrames.write(game.catalog.normalise(design), folder.resolve(FramesFolder.FRAMES))
        }
    }

    private val EX = Design(type = "psychic", subtype = "ex-basic")
    private val FULL_ART = Design(type = "psychic", subtype = "basic", rarity = "full-art")

    val ex = PtcgCard(
        design = design(EX),
        name = "Isycat",
        hp = "230",
        moves = listOf(
            Move(MoveKind.ABILITY, "Ink Barrier", text = "Prevent all damage done to this Pokémon by your opponent's Basic [P] Pokémon."),
            Move(MoveKind.ATTACK, "Ink Ball", cost = "PPC", damage = "160+", text = BALL),
        ),
        weakness = TypedAmount(listOf(EnergyType.DARKNESS), "x2"),
        resistance = TypedAmount(listOf(EnergyType.FIGHTING), "-30"),
        retreat = 2,
        info = CardInfo(illustrator = "isycat", regulation = "H", setText = "ISY", number = "007", total = "120"),
    )

    /** [ex] with words before and after its name. */
    val owned = ex.copy(prefix = "Lotte's", suffix = "Star")

    /** A full-art Basic with every field of the foot filled in, flavour text and all. */
    val fullArt = PtcgCard(
        design = design(FULL_ART),
        name = "Isycat",
        hp = "60",
        moves = listOf(Move(MoveKind.ATTACK, "Ink Study", cost = "C", damage = "10+", text = "Draw a card.")),
        weakness = TypedAmount(listOf(EnergyType.DARKNESS), "x2"),
        resistance = TypedAmount(listOf(EnergyType.FIGHTING), "-30"),
        retreat = 1,
        flavor = "It remembers every page it has turned.",
        info = CardInfo(illustrator = "isycat", regulation = "H", setText = "ISY", number = "6", total = "120"),
    )

    val basic = fullArt.copy(design = design(Design(type = "psychic", subtype = "basic")))

    val evolved = basic.copy(
        design = design(Design(type = "fire", subtype = "stage-2")),
        name = "Chandelure",
        evolvesFrom = "Lampent",
        evolvesFromPokemon = "lampent",
    )

    val trainer = PtcgCard(
        design = design(Design(kind = CardKind.TRAINER, type = "supporter", subtype = null)),
        name = "Isycat's Research",
        effect = "Discard your hand and draw 7 cards.",
        info = CardInfo(illustrator = "isycat", regulation = "H", setText = "ISY", number = "100", total = "120"),
    )

    /** A Supporter of an era that prints a rule box over its effect. */
    val supporter by lazy {
        game.catalog.eras.asReversed().firstNotNullOf { era ->
            trainer.copy(design = design(Design(kind = CardKind.TRAINER, era = era, type = "supporter", subtype = null))).takeIf { card ->
                game.catalog.styles(game.catalog.ids(card))["ruleBox"].bool("isVisible")
            }
        }
    }

    fun design(design: Design): Design = game.catalog.normalise(design)
}

/** A picture file of a violet gradient, in a folder of its own. */
internal fun picture(): String {
    val file: File = Files.createTempDirectory("ptcg-art").resolve("study.png").toFile()
    val image = BufferedImage(750, 1050, BufferedImage.TYPE_INT_ARGB)
    image.createGraphics().apply {
        paint = GradientPaint(0f, 0f, Color(0x2A0E4F), 750f, 1050f, Color(0xF3C6FF))
        fillRect(0, 0, 750, 1050)
        dispose()
    }
    ImageIO.write(image, "png", file)
    return file.path
}

/** This card with a picture. */
internal fun PtcgCard.withArt(): PtcgCard = copy(art = listOf(ArtLayer(picture())))

/** The editor of this card, open from a file, in a [program]. */
internal fun PtcgCard.session(program: TestProgram = TestProgram(), game: PokemonCards = TestCards.game): EditorSession {
    val start = CardStart(this, FilePath.of("$name.ptcgcard"), untitled = false)
    return EditorSession(program, CardPrefs(program.preferences, "ptcg"), start, game)
}

/** Runs [test] on this card's editor in a window. */
internal fun PtcgCard.inEditor(height: Int = 900, opensAt: Int = 1440, test: EditorWindow<PtcgCard, BuiltScene>.(EditorSession) -> Unit) {
    val session = session()
    val view = cardView(session, DesignLook.of(this, session.catalog), FieldIcons.DRAWN)
    editorWindow(session, view, height = height, opensAt = opensAt) { test(session) }
}
