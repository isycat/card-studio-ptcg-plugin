package com.isycat.cardstudio.ptcg.model

import com.isycat.cardstudio.kit.text.MarkupToken

/**
 * The symbols card text can show besides the types: name marks like `[ex]` and the old special marks. Each has a
 * [token] name, other names it answers to, and the character the symbol font draws it with, which is also
 * what a one-character token (`[e]`, `[*]`) means, as on that site.
 */
object CardSymbols {
    data class Symbol(val token: String, val char: Char, val displayName: String, val aliases: List<String> = emptyList())

    val ALL: List<Symbol> =
        listOf(
            Symbol("ex", 'e', "ex"),
            Symbol("EX", 'E', "EX"),
            Symbol("gx", 'X', "GX"),
            Symbol("mega", 'm', "Mega"),
            Symbol("break", 'b', "BREAK"),
            Symbol("star", '*', "Gold Star", listOf("gold-star")),
            Symbol("prism", 'p', "Prism Star", listOf("prism-star")),
            Symbol("delta", 'd', "Delta Species"),
            Symbol("female", '+', "Female"),
            Symbol("male", '>', "Male"),
            Symbol("frontier-brain", 'f', "Frontier Brain"),
            Symbol("galactic", 'g', "Team Galactic"),
            Symbol("gym-leader", 'l', "Gym Leader"),
            Symbol("elite-four", '4', "Elite Four"),
            Symbol("champion", 'c', "Champion"),
            Symbol("movie", 'v', "Movie"),
            Symbol("rainbow", '7', "Rainbow"),
            Symbol("miracle-energy", '9', "Miracle Energy"),
        )

    private val byName: Map<String, Symbol> =
        buildMap {
            for (s in ALL.filter { it.token != "EX" }) {
                for (n in listOf(s.token) + s.aliases) put(n.lowercase(), s)
            }
        }

    /**
     * The symbol [token] stands for: a one-character token by its font character (case matters: `[e]` and `[E]`
     * differ), a name in any case except `ex`/`EX`, which differ by case as printed.
     */
    fun of(token: MarkupToken): Symbol? {
        if (token.argument != null) return null
        val name = token.name
        if (name.length == 1) return ALL.firstOrNull { it.char == name[0] }
        if (name == "EX") return ALL.first { it.token == "EX" }
        return byName[name.lowercase()]
    }
}
