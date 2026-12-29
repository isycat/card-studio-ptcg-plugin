package com.isycat.cardstudio.ptcg.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import com.isycat.cardstudio.kit.text.MarkupPart
import com.isycat.cardstudio.kit.ui.SymbolPicker
import com.isycat.cardstudio.kit.ui.SymbolTextField
import com.isycat.cardstudio.kit.ui.letterPick
import com.isycat.cardstudio.kit.ui.symbolPick
import com.isycat.cardstudio.ptcg.model.CardSymbols
import com.isycat.cardstudio.ptcg.model.EnergyType
import com.isycat.cardstudio.ptcg.model.Markup
import com.isycat.compose.ditto.DittoIcons
import com.isycat.compose.ditto.PickGroup

/**
 * A text field for card text with icon markup, edited in place ([SymbolTextField]): `[psychic]`, `{P}` and `[ex]` show
 * as their icons unless the caret is inside them. With [symbols], a button in the field offers every icon to insert at
 * the caret, or with [typesOnly] just the types, inserted as their names.
 *
 * [parse] finds the icons and [printed] says how the other characters show: the typed fields read type names without
 * brackets and print `x` as `×`.
 */
@Composable
fun IconTextField(
    value: String,
    onValueChange: (String) -> Unit,
    icons: FieldIcons,
    modifier: Modifier = Modifier,
    singleLine: Boolean = true,
    placeholder: String? = null,
    symbols: Boolean = true,
    typesOnly: Boolean = false,
    parse: (String) -> List<MarkupPart> = Markup::parse,
    printed: ((String, Int) -> Char)? = null,
    onSubmit: (() -> Unit)? = null,
    onFocusLost: () -> Unit = {},
) {
    val picker = remember(icons, symbols, typesOnly) {
        when {
            !symbols -> null
            typesOnly -> SymbolPicker("Add a type", spaced = true, DittoIcons.KeyboardArrowDown) { symbolGroups(icons, typesOnly = true) }
            else -> SymbolPicker("Insert a symbol") { symbolGroups(icons, typesOnly = false) }
        }
    }
    SymbolTextField(
        value,
        onValueChange,
        icons,
        parse,
        modifier,
        singleLine = singleLine,
        placeholder = placeholder,
        picker = picker,
        printed = printed,
        onSubmit = onSubmit,
        onFocusLost = onFocusLost,
    )
}

/**
 * Every icon card text can show, to pick one: the types (inserted as `[psychic]`), then the other symbols (`[ex]`) and
 * the letters keyboards lack (é). Each says what to type for it when pointed at, so the shorthand is learnt by using
 * it. With [typesOnly], just the types, inserted as their names (`psychic`).
 */
private fun symbolGroups(icons: FieldIcons, typesOnly: Boolean): List<PickGroup<String>> {
    val types =
        PickGroup("Types", EnergyType.entries.map { symbolPick(if (typesOnly) it.word else it.token, it.displayName, icons.type(it)) })
    if (typesOnly) return listOf(types)
    val symbols = CardSymbols.ALL.mapNotNull { symbol ->
        FieldIcons.symbol(symbol)?.let { symbolPick("[${symbol.token}]", symbol.displayName, it) }
    }
    return listOf(types, PickGroup("Letters", LETTERS), PickGroup("Symbols", symbols))
}

// The letters card text needs that keyboards don't have.
private val LETTERS =
    listOf(
        letterPick("é", "e acute", "As in Pokémon"),
        letterPick("É", "E acute", "As in POKÉMON"),
    )
