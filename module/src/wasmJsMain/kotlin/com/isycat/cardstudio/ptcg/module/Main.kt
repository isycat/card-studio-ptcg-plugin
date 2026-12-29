package com.isycat.cardstudio.ptcg.module

import com.isycat.cardstudio.modules.entry.openModule
import com.isycat.cardstudio.ptcg.plugin.PokemonModule

/** What a page runs as it loads the module's script. */
fun main() = openModule { PokemonModule() }
