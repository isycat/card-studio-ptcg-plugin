package com.isycat.cardstudio.ptcg.editor

import com.isycat.cardstudio.kit.editor.CardDocument
import com.isycat.cardstudio.kit.editor.PluginPrefs
import com.isycat.cardstudio.ptcg.model.CardCodec
import com.isycat.cardstudio.ptcg.model.PtcgCard

/**
 * The card being edited, and everything about it that isn't the card itself (see [CardDocument]), with the pictures it
 * uses in [art]. A picked part is an element's id (`name`), or `move:N` and `art:N` for one of several.
 */
class CardEditor(prefs: PluginPrefs, val art: ArtStore) : CardDocument<PtcgCard>(prefs, art, CardCodec) {
    override fun stepName(key: Any?): String = StepNames.of(key) ?: super.stepName(key)
}
