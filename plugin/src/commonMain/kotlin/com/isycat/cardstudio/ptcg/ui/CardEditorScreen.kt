package com.isycat.cardstudio.ptcg.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import com.isycat.cardstudio.kit.ui.CardEditorScreen
import com.isycat.cardstudio.kit.ui.FramesNotice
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
    val icons = FieldIcons.remember(card, session.pack)
    val look = remember(card.design, card.misc) { DesignLook.of(card, session.catalog) }
    val pictures = remember(session) { ArtPanels(session) }
    CardEditorScreen(
        session,
        remember(session, look, icons) { cardView(session, look, icons) },
        leftPanels(session, card, icons, pictures) + rightPanels(session, card, look, icons),
        modifier,
        notice = { if (session.scenes.scene?.frameMissing == true) FramesNotice(actions, it) },
    ) {
        if (actions.showingEffects) {
            EffectsDialog(session.pack, onPick = actions::addEffect, onClose = { actions.showingEffects = false })
        }
    }
}

private fun leftPanels(session: EditorSession, card: PtcgCard, icons: FieldIcons, pictures: ArtPanels): List<PanelSpec> =
    listOf(PanelSpec(Sections.DESIGN, "Design") { DesignSection(session, card, icons) }) + pictures.of(card) + listOfNotNull(
        PanelSpec(Sections.VARIATION, "Variation") { VariationRow(session, card, icons) }.takeIf {
            variations(session.choices, card).size >
                1
        },
    )

private fun rightPanels(session: EditorSession, card: PtcgCard, look: DesignLook, icons: FieldIcons): List<PanelSpec> {
    val moves = if (card.moves.any { it.kind == MoveKind.ABILITY }) "Abilities and attacks" else "Attacks"
    return listOfNotNull(
        PanelSpec(Sections.CARD, "Card") { CardSection(session, card, look, icons) },
        PanelSpec(Sections.MOVES, moves) { MovesSection(session, card, icons) }.takeIf { look.moves || card.moves.isNotEmpty() },
        PanelSpec(Sections.EFFECT, "Effect") {
            EffectSection(session, card, look, icons)
        }.takeIf { look.effect || card.effect.isNotEmpty() },
        PanelSpec(Sections.STATS, "Weakness and retreat") { StatsSection(session, card, look, icons) }.takeIf { hasStats(card, look) },
        PanelSpec(Sections.INFO, "Small print") { InfoSection(session, card, look, icons) },
        PanelSpec(Sections.MISC, "Misc") { MiscSection(session, card, look, icons) },
    )
}
