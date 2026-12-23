package com.isycat.cardstudio.ptcg.model

import com.isycat.cardstudio.kit.text.IconMarkup

/**
 * The inline icon markup every card text uses: `[psychic]`, `[psy]` or `[P]` for a type symbol, `[ex]` for a name
 * symbol, and so on. A token is a name, optionally with a `:`-separated argument, between square brackets or between
 * curly ones (`{D}`, as pkmncards.com and the card databases write them); `\[` and `\{` are literal brackets. Which names
 * exist is up to the asset pack's icon list, so a token nothing knows (`[bla]`) is shown as the text it is.
 *
 * A token's body is one line of name characters, colons, spaces and dashes, or one of the symbol font's characters (`[*]`
 * for the gold star, `[>]` for male).
 */
object Markup : IconMarkup(":-_ .+*>", readsArgument = true)
