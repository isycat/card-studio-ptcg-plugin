package com.isycat.cardstudio.ptcg.render

/** [text]'s characters as code points, each a string of its own: a surrogate pair is one. */
internal fun codePoints(text: String): List<String> {
    val out = ArrayList<String>(text.length)
    var i = 0
    while (i < text.length) {
        val n = if (text[i].isHighSurrogate() && i + 1 < text.length && text[i + 1].isLowSurrogate()) 2 else 1
        out.add(text.substring(i, i + n))
        i += n
    }
    return out
}
