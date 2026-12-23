package com.isycat.cardstudio.ptcg.model

/** The names files use for designs and options. */
object Slugs {
    private val BOUNDARY = Regex("(?<=[a-z0-9])(?=[A-Z])|(?<=[A-Z])(?=[A-Z][a-z])|(?<=[a-zA-Z])(?=[0-9])")

    /** The design catalogue's camelCase names as this plugin's slugs: `exMegaStage1` as `ex-mega-stage-1`. */
    fun kebab(camel: String): String = camel.split(BOUNDARY).joinToString("-") { it.lowercase() }
}
