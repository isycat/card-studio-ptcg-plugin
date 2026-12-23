package com.isycat.cardstudio.ptcg

import com.isycat.cardstudio.kit.desktop.GeneratorMicroApp
import com.isycat.cardstudio.kit.dev.runInStandIn
import com.isycat.cardstudio.ptcg.plugin.PtcgGenerator

/**
 * `gradlew :plugin:run`: the card editor in a window of its own, inside a stand-in for cardSTUDIO, keeping its settings
 * where the app would (`~/.cardstudio/plugins/<id>`).
 */
fun main() = runInStandIn { GeneratorMicroApp(PtcgGenerator()) }
