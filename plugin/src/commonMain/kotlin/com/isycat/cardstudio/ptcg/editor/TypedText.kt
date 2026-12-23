package com.isycat.cardstudio.ptcg.editor

import com.isycat.cardstudio.kit.text.MarkupText
import com.isycat.cardstudio.kit.text.MarkupToken
import com.isycat.cardstudio.ptcg.model.Cost
import com.isycat.cardstudio.ptcg.model.Damage
import com.isycat.cardstudio.ptcg.model.EnergyType
import com.isycat.cardstudio.ptcg.model.Markup
import com.isycat.cardstudio.ptcg.model.Modifier
import com.isycat.cardstudio.ptcg.model.Operator
import com.isycat.cardstudio.ptcg.model.PtcgCard
import com.isycat.cardstudio.ptcg.model.TypeWords
import com.isycat.cardstudio.ptcg.model.TypedAmount

/**
 * The short texts the editor's typed fields hold, and how they're shown: a weakness is typed as its types and its
 * amount (`darkness x2`, `firex2`, `{F}-30`), an attack's cost as its types (`psychic psychic colorless`, `psy psy col`),
 * its damage as a number and an operator (`30x`). Each field shows the types as their symbols ([TypeWords]) and the
 * operators as the card prints them (`×2`, `−30`).
 */
object TypedText {
    /** The weakness or resistance typed as [text]: its types, then the amount. Null when nothing is typed. */
    fun parseAmount(text: String): TypedAmount? {
        val trimmed = text.trim()
        if (trimmed.isEmpty()) return null
        val types = mutableListOf<EnergyType>()
        var amountStart = trimmed.length
        for (part in TypeWords.parse(trimmed)) {
            val type = (part as? MarkupToken)?.let(EnergyType::of)
            if (type != null) {
                types += type
            } else if (!(part is MarkupText && part.text.all { it.isWhitespace() || it in SEPARATORS })) {
                amountStart = part.range.first
                break
            }
        }
        return TypedAmount(types, tidy(trimmed.substring(amountStart).trim()))
    }

    // An amount typed the way the card prints it (`×2`, `−30`) is kept the way it's typed (`x2`, `-30`).
    private fun tidy(amount: String): String =
        if (amount.firstOrNull()?.let(Operator::of) != null) Modifier.parse(amount, Operator.TIMES)?.typed ?: amount else amount

    private const val SEPARATORS = ",/&"

    /** How a weakness or resistance is typed: `darkness x2`. */
    fun typed(amount: TypedAmount?): String =
        amount?.let { a -> (a.types.map { it.word } + a.amount.trim()).filter { it.isNotEmpty() }.joinToString(" ") }.orEmpty()

    /** [text] as the weakness field shows it once it's left: `firex2` as `fire x2`. */
    fun normaliseAmount(text: String): String = typed(parseAmount(text))

    /**
     * The [index]th character of a weakness's or resistance's text as the card prints it: in the amount after the
     * types, `x` as `×` and `-` as `−` when the amount reads as one.
     */
    fun printedAmount(text: String, index: Int): Char {
        val c = text[index]
        val op = Operator.of(c) ?: return c
        val typesEnd = TypeWords.parse(text).lastOrNull { it is MarkupToken && EnergyType.of(it) != null }?.range?.last?.plus(1) ?: 0
        return if (index >= typesEnd && Modifier.parse(text.substring(typesEnd), Operator.TIMES) != null) op.printed else c
    }

    /** The [index]th character of a cost's text as the card prints it: a `-` after the types as `−`. */
    fun printedCost(text: String, index: Int): Char {
        val op = Operator.of(text[index])?.takeIf { it != Operator.TIMES } ?: return text[index]
        return if (text.substring(index + 1).isBlank() && Cost.parse(text).modifier != null) op.printed else text[index]
    }

    /** The [index]th character of a damage's text as the card prints it: `30x` as `30×`. */
    fun printedDamage(text: String, index: Int): Char {
        val op = Operator.of(text[index]) ?: return text[index]
        return if (Damage.parse(text) != null) op.printed else text[index]
    }

    /**
     * A card's stats line as card databases print it (pkmncards.com: `weak: {D}×2 | resist: {F}-30 | retreat: 2`): the
     * stats it gives, each as a [Stat]. Null when [text] isn't one. `n/a` or a dash is none; the retreat cost is a
     * number or its symbols (`{C}{C}`).
     */
    fun parseStats(text: String): Stats? {
        val found =
            text.split('|', '\n').mapNotNull { piece ->
                val match = STAT.matchEntire(piece.trim()) ?: return@mapNotNull null
                val label = match.groupValues[1].lowercase()
                val value = match.groupValues[2].trim().takeUnless { it.lowercase() in NONE }.orEmpty()
                when {
                    label.startsWith("weak") -> Stat.Weakness(parseAmount(value))
                    label.startsWith("resist") -> Stat.Resistance(parseAmount(value))
                    else -> Stat.Retreat(value.toIntOrNull() ?: TypeWords.types(value, codes = true).size)
                }
            }
        return found.takeIf { it.isNotEmpty() }?.let(::Stats)
    }

    /** What a stats line gives. */
    sealed interface Stat {
        data class Weakness(val amount: TypedAmount?) : Stat

        data class Resistance(val amount: TypedAmount?) : Stat

        data class Retreat(val count: Int) : Stat
    }

    data class Stats(val stats: List<Stat>) {
        /** [card] with these stats, keeping the rest. */
        fun applyTo(card: PtcgCard): PtcgCard = stats.fold(card) { c, stat ->
            when (stat) {
                is Stat.Weakness -> c.copy(weakness = stat.amount)
                is Stat.Resistance -> c.copy(resistance = stat.amount)
                is Stat.Retreat -> c.copy(retreat = stat.count)
            }
        }
    }

    private val STAT = Regex("""(weak(?:ness)?|resist(?:ance)?|retreat(?: cost)?)\s*:\s*(.*)""", RegexOption.IGNORE_CASE)
    private val NONE = setOf("", "n/a", "na", "none", "-", "–", "—", "×", "x")
}
