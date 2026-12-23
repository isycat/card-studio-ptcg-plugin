package com.isycat.cardstudio.ptcg.plugin

import com.isycat.cardstudio.kit.desktop.GeneratorMicroApp
import com.isycat.cardstudio.plugin.MicroApp
import com.isycat.cardstudio.plugin.Plugin

/** The PTCG plugin, named in `META-INF/services/com.isycat.cardstudio.plugin.Plugin`: one tab, the card editor. */
class PtcgPlugin : Plugin {
    override val name = "Pokémon cards"
    override val version = VERSION
    override val microApps: List<MicroApp> = listOf(GeneratorMicroApp(PtcgGenerator()))

    companion object {
        const val VERSION = "0.2"
    }
}
