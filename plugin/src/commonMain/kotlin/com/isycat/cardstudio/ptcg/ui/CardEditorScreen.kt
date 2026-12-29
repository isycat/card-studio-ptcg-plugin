package com.isycat.cardstudio.ptcg.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import com.isycat.cardstudio.kit.ui.CardEditorScreen
import com.isycat.cardstudio.kit.ui.CardFrame
import com.isycat.cardstudio.kit.ui.FramesNotice
import com.isycat.cardstudio.kit.ui.rememberPart
import com.isycat.cardstudio.ptcg.editor.DesignLook
import com.isycat.cardstudio.ptcg.model.MoveKind
import com.isycat.cardstudio.ptcg.model.PtcgCard
import com.isycat.cardstudio.ptcg.plugin.EditorSession
import com.isycat.compose.ditto.PanelSpec

/**
 * The card editor: the kit's screen with the design, the artwork and the design's variation at the left, the card's words
 * as they sit on the card at the right, and the effects dialog.
 */
@Composable
fun CardEditorScreen(session: EditorSession, modifier: Modifier = Modifier) {
    val editor = session.editor
    val actions = session.actions
    val arrivals by session.pack.arrivals.collectAsState()
    LaunchedEffect(session) { session.scenes.follow({ editor.card }, { session.art.version to arrivals }) }
    val card = editor.card
    val words = rememberPart(card.words())
    // The numbers on the card are in the Card panel only: a step of dragging one composes no other.
    val rest = rememberPart(words.copy(hp = ""))
    val other = rememberPart(card.copy(hp = ""))
    val icons = FieldIcons.remember(rest, session.pack)
    val look = remember(rest) { DesignLook.of(rest, session.catalog) }
    val pictures = remember(session) { ArtPanels(session) }
    CardEditorScreen(
        session,
        remember(session, look, icons) { cardView(session, look, icons) },
        leftPanels(session, other, rest, icons, pictures) + rightPanels(session, words, rest, look, icons) +
            PanelSpec(Sections.MISC, "Misc") { MiscSection(session, other, look, icons) },
        modifier,
        notice = { FramesNotice(actions, session.scenes.scene?.frame ?: CardFrame.Own, it) },
    ) {
        if (actions.showingEffects) {
            EffectsDialog(session.pack, onPick = actions::addEffect, onClose = { actions.showingEffects = false })
        }
    }
}

/** This card without its pictures and the numbers under Misc: all that the panels of its design and words show. */
private fun PtcgCard.words(): PtcgCard = copy(
    art = emptyList(),
    misc = misc.copy(
        frameHue = 0.0,
        frameSaturation = 1.0,
        omitFrame = false,
        stripOpacity = 1.0,
        stripHue = 0.0,
        stripSaturation = 1.0,
        stripBrightness = 1.0,
        textStyles = emptyMap(),
    ),
)

private fun leftPanels(session: EditorSession, card: PtcgCard, words: PtcgCard, icons: FieldIcons, pictures: ArtPanels): List<PanelSpec> =
    listOf(PanelSpec(Sections.DESIGN, "Design") { DesignSection(session, words, card.misc.omitFrame, card.misc.stripOpacity, icons) }) +
        pictures.of(card) +
        listOfNotNull(
            PanelSpec(Sections.VARIATION, "Variation") { VariationRow(session, words, icons) }.takeIf {
                variations(session.choices, card).size >
                    1
            },
        )

private fun rightPanels(session: EditorSession, words: PtcgCard, rest: PtcgCard, look: DesignLook, icons: FieldIcons): List<PanelSpec> {
    val moves = if (rest.moves.any { it.kind == MoveKind.ABILITY }) "Abilities and attacks" else "Attacks"
    return listOfNotNull(
        PanelSpec(Sections.CARD, "Card") { CardSection(session, words, look, icons) },
        PanelSpec(Sections.MOVES, moves) { MovesSection(session, rest, icons) }.takeIf { look.moves || rest.moves.isNotEmpty() },
        PanelSpec(Sections.EFFECT, "Effect") {
            EffectSection(session, rest, look, icons)
        }.takeIf { look.effect || rest.effect.isNotEmpty() },
        PanelSpec(Sections.STATS, "Weakness and retreat") { StatsSection(session, rest, look, icons) }.takeIf { hasStats(rest, look) },
        PanelSpec(Sections.INFO, "Small print") { InfoSection(session, rest, look, icons) },
    )
}
