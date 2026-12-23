package com.isycat.cardstudio.ptcg.model

/**
 * The numbers people type for weakness, resistance and attack damage, read the way they're typed (`x2`, `+10`, `-30`,
 * `30x`, `160+`) and printed with the card's own symbols (`×2`, `−30`, `30×`). Files keep the plain typed form, so they
 * can be written by hand.
 */
enum class Operator(val typed: Char, val printed: Char) {
    TIMES('x', '×'),
    PLUS('+', '+'),
    MINUS('-', '−'),
    ;

    companion object {
        /** The operator [c] stands for: x, X, ×, * for times; + for plus; -, −, – and — for minus. */
        fun of(c: Char): Operator? = when (c) {
            'x', 'X', '×', '*', '✕' -> TIMES
            '+' -> PLUS
            '-', '−', '–', '—' -> MINUS
            else -> null
        }
    }
}

/**
 * A weakness or resistance amount: an [operator] in front of a [number] (`×2`, `+10`, `−30`). On a card it's printed as
 * [printed]; in a file and in the editor's field it's [typed].
 */
data class Modifier(val operator: Operator, val number: String) {
    val typed: String get() = "${operator.typed}$number"
    val printed: String get() = "${operator.printed}$number"

    companion object {
        private val PATTERN = Regex("""^\s*([xX×*✕+\-−–—])?\s*(\d+)\s*$""")

        /**
         * Reads what was typed: an operator and a number (`x2`, `×2`, `+ 10`, `-30`), or a bare number, which takes
         * [default] (× for a weakness, − for a resistance). Null when it isn't one of those.
         */
        fun parse(text: String, default: Operator): Modifier? {
            val match = PATTERN.matchEntire(text) ?: return null
            val operator = match.groupValues[1].firstOrNull()?.let(Operator::of) ?: default
            return Modifier(operator, match.groupValues[2].trimStart('0').ifEmpty { "0" })
        }
    }
}

/**
 * An attack's damage: a number with the operator printed after it (`30×`, `160+`, `20−`), or any other text as it was
 * typed. Typed as `30x`, `160+`, `20-`.
 */
data class Damage(val number: String, val operator: Operator?) {
    val typed: String get() = number + (operator?.typed ?: "")
    val printed: String get() = number + (operator?.printed ?: "")

    companion object {
        private val PATTERN = Regex("""^\s*(\d+)\s*([xX×*✕+\-−–—])?\s*$""")

        /** The damage [text] means, or null when it's something other than a number and an optional operator. */
        fun parse(text: String): Damage? {
            val match = PATTERN.matchEntire(text) ?: return null
            return Damage(match.groupValues[1], match.groupValues[2].firstOrNull()?.let(Operator::of))
        }

        /** [text] in its plain typed form when it's a damage amount (`30 ×` reads as `30x`), or as it was otherwise. */
        fun normalise(text: String): String = parse(text)?.typed ?: text.trim()

        /** How [text] is printed on a card: `30x` as `30×`, anything that isn't an amount as it was typed. */
        fun print(text: String): String = parse(text)?.printed ?: text.trim()
    }
}

/**
 * An attack's energy cost: its types, and an optional `+` or `-` after them for the cost modifier some older cards
 * print. Typed as type names or short forms (`psychic psychic colorless`, `psy psy col`), type tokens (`[P][P]{C}`), or
 * the type codes costs used to be written as (`PPC`).
 */
data class Cost(val types: List<EnergyType>, val modifier: Operator?) {
    /** The plain typed form, as files keep it: `psychic psychic colorless`, and `+` or `-` after. */
    val typed: String get() = (types.map { it.word } + listOfNotNull(modifier?.typed?.toString())).joinToString(" ")

    companion object {
        /** The cost [text] spells out. Anything that isn't a type, or a trailing `+`/`-`, is skipped. */
        fun parse(text: String): Cost {
            val trimmed = text.trim()
            val modifier = trimmed.lastOrNull()?.let(Operator::of)?.takeIf { it != Operator.TIMES }
            val body = if (modifier != null) trimmed.dropLast(1) else trimmed
            return Cost(TypeWords.types(body, codes = true), modifier)
        }

        /** [text] in its plain typed form: `[P][P] c +` reads as `psychic psychic colorless +`. */
        fun normalise(text: String): String = parse(text).typed
    }
}
