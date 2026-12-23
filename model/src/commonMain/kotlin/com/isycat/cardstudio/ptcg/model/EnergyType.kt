package com.isycat.cardstudio.ptcg.model

import com.isycat.cardstudio.kit.text.MarkupToken
import kotlinx.serialization.Serializable

/**
 * The Pokémon TCG types, which are also the energy symbols in attack costs and texts. [word] is the name card text
 * writes them by (`[psychic]`), [code] the one-letter shorthand card databases use (`{P}`), [slug] the name files use
 * (the design catalogue's, so `dark` rather than `darkness`). They're in the catalogue's order, which its ids follow.
 */
@Serializable(with = EnergyTypeSerializer::class)
enum class EnergyType(val code: Char, val slug: String, val displayName: String) {
    GRASS('G', "grass", "Grass"),
    FIRE('R', "fire", "Fire"),
    WATER('W', "water", "Water"),
    LIGHTNING('L', "lightning", "Lightning"),
    PSYCHIC('P', "psychic", "Psychic"),
    FIGHTING('F', "fighting", "Fighting"),
    DARKNESS('D', "dark", "Darkness"),
    METAL('M', "metal", "Metal"),
    FAIRY('Y', "fairy", "Fairy"),
    DRAGON('N', "dragon", "Dragon"),
    COLORLESS('C', "colorless", "Colorless"),
    ;

    /** This type's name as it's typed: `psychic`, `darkness`. */
    val word: String get() = displayName.lowercase()

    /** The token for this type in card text: its name in brackets, `[psychic]`. */
    val token: String get() = "[$word]"

    companion object {
        // Other names the two web card makers and people use for the same types.
        private val ALIASES =
            mapOf(
                "darkness" to DARKNESS,
                "normal" to COLORLESS,
                "colourless" to COLORLESS,
                "electric" to LIGHTNING,
                "steel" to METAL,
            )

        /** Every name a type goes by, lower case: its word, its slug and the aliases. */
        private val NAMES: Map<String, EnergyType> = entries.associateBy { it.word } + entries.associateBy { it.slug } + ALIASES

        private const val MIN_PREFIX = 2
        private const val MIN_ABBREVIATION = 3

        /**
         * The type a typed [word] means: a name (`psychic`, `dark`, `steel`), the start of names only one type has
         * (`psy`, `fir`, `col`), or three or more of one type's letters in order from its first (`drk`, `fgt`). Case
         * doesn't matter. Null for a single letter, and for anything that fits no type or more than one (`fi`).
         */
        fun match(word: String): EnergyType? {
            val key = word.trim().lowercase()
            val starting = NAMES.filterKeys { it.startsWith(key) }.values.toSet()
            return when {
                key.length < MIN_PREFIX -> null
                key in NAMES -> NAMES[key]
                starting.isNotEmpty() -> starting.singleOrNull()
                key.length < MIN_ABBREVIATION -> null
                else -> NAMES.filterKeys { it[0] == key[0] && key.isLettersOf(it) }.values.toSet().singleOrNull()
            }
        }

        // Whether this string's letters all appear in [name], in order.
        private fun String.isLettersOf(name: String): Boolean {
            var at = 0
            for (c in this) {
                at = name.indexOf(c, at) + 1
                if (at == 0) return false
            }
            return true
        }

        /**
         * The type [name] means: a one-letter code (`P`), a slug (`psychic`), a display name or a common alias
         * (`dark`, `normal`). Case doesn't matter. Null for anything else.
         */
        fun parse(name: String?): EnergyType? {
            val key = name?.trim()?.lowercase()?.takeIf { it.isNotEmpty() } ?: return null
            if (key.length == 1) return entries.firstOrNull { it.code.lowercaseChar() == key[0] }
            return NAMES[key]
        }

        /**
         * The type a markup token stands for: a name or a short form of one ([match]: `[psychic]`, `[psy]`), a capital
         * letter (`[P]`, `{P}`, as card databases write them), or `[type:psychic]` / `[energy:psychic]`. A lowercase
         * letter is another symbol (`[d]` is the delta, `[D]` darkness), and a short form never hides a symbol's name.
         */
        fun of(token: MarkupToken): EnergyType? = when {
            token.argument == null && token.name.length == 1 -> entries.firstOrNull { it.code == token.name[0] }
            token.name.equals("type", ignoreCase = true) || token.name.equals("energy", ignoreCase = true) -> parse(token.argument)
            token.argument != null -> null
            else -> NAMES[token.name.lowercase()] ?: match(token.name).takeIf { CardSymbols.of(token) == null }
        }
    }
}
