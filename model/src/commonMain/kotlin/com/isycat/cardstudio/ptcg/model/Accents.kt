package com.isycat.cardstudio.ptcg.model

// Each letter without its accent, then that letter with every accent it has in Latin-1 and Latin Extended-A.
private const val LETTERS =
    "AÀÁÂÃÄÅĀĂĄ aàáâãäåāăą CÇĆĈĊČ cçćĉċč DĎ dď EÈÉÊËĒĔĖĘĚ eèéêëēĕėęě GĜĞĠĢ gĝğġģ HĤ hĥ IÌÍÎÏĨĪĬĮİ iìíîïĩīĭį JĴ jĵ KĶ kķ LĹĻĽ lĺļľ " +
        "NÑŃŅŇ nñńņň OÒÓÔÕÖŌŎŐ oòóôõöōŏő RŔŖŘ rŕŗř SŚŜŞŠ sśŝşš TŢŤ tţť UÙÚÛÜŨŪŬŮŰŲ uùúûüũūŭůűų WŴ wŵ YÝŶŸ yýÿŷ ZŹŻŽ zźżž"

private val PLAIN: Map<Char, Char> = LETTERS.split(' ').flatMap { group -> group.drop(1).map { it to group[0] } }.toMap()

private val MARKS = Regex("\\p{M}+")

/** [text] without the accents on its letters, whether they're part of the letter or marks after it. */
internal fun withoutAccents(text: String): String =
    buildString(text.length) { text.forEach { append(PLAIN[it] ?: it) } }.replace(MARKS, "")
