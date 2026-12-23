package com.isycat.cardstudio.ptcg.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import com.isycat.cardstudio.kit.ui.CardEditorScreen
import com.isycat.cardstudio.kit.ui.EditorPanes
import com.isycat.cardstudio.ptcg.editor.DesignLook
import com.isycat.cardstudio.ptcg.plugin.EditorSession

/** The card editor tab: the kit's screen with the design and artwork, the card, and its words, and the effects dialog. */
@Composable
fun CardEditorScreen(session: EditorSession) {
    val editor = session.editor
    val actions = session.actions
    LaunchedEffect(session) { session.scenes.follow({ editor.card }, { session.art.version }) }
    CardEditorScreen(
        editor,
        actions,
        session.fields,
        session.sections,
        dialogs = {
            if (actions.showingEffects) {
                EffectsDialog(editor.art, onPick = actions::addEffect, onDismiss = { actions.showingEffects = false })
            }
        },
    ) { card ->
        val icons = FieldIcons.remember(card, session.pack)
        val look = remember(card.design, card.misc) { DesignLook.of(card, session.catalog) }
        EditorPanes(
            left = { DesignPanel(session, card, icons, it) },
            preview = { CardPreview(session, look, icons, it) },
            right = { TextPanel(session, card, look, icons, it) },
        )
    }
}
