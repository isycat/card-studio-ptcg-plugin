package com.isycat.cardstudio.ptcg.plugin

import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import com.isycat.cardstudio.generator.GeneratorHost
import com.isycat.cardstudio.kit.editor.SessionGenerator
import com.isycat.cardstudio.ptcg.editor.EditorActions
import com.isycat.cardstudio.ptcg.model.CardCodec
import com.isycat.cardstudio.ptcg.model.PtcgCard
import com.isycat.cardstudio.ptcg.ui.CardEditorScreen
import com.isycat.cardstudio.ptcg.ui.PokeBall

/** The card editor: a tab of cardSTUDIO's, on the desktop through [PtcgPlugin] and in the web app. */
class PtcgGenerator(newSession: (GeneratorHost) -> EditorSession = { EditorSession(it) }) :
    SessionGenerator<PtcgCard, EditorSession>(newSession, CardCodec::decode) {
    override val id = ID
    override val title = "Pokemon Card"
    override val cardFiles = EditorActions.CARDS

    @Composable
    override fun Icon() = Icon(PokeBall, null)

    override val tabIcon get() = PokeBall

    // What the editor reads as it starts (its designs, fonts and frames index) is the platform's to have ready first.
    @Composable
    override fun WhenReady(content: @Composable () -> Unit) = WhenEditorReady(content)

    @Composable
    override fun Screen(session: EditorSession) = CardEditorScreen(session)

    companion object {
        const val ID = "com.isycat.cardstudio.ptcg"
    }
}
