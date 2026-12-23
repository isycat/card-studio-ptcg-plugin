package com.isycat.cardstudio.ptcg.ui

import androidx.compose.foundation.layout.RowScope
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.outlined.EmojiSymbols
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.isycat.cardstudio.kit.text.MarkupPart
import com.isycat.cardstudio.kit.ui.MarkupTextField
import com.isycat.cardstudio.kit.ui.MenuGroup
import com.isycat.cardstudio.kit.ui.MenuIcon
import com.isycat.cardstudio.kit.ui.MenuLetter
import com.isycat.cardstudio.kit.ui.SymbolMenu
import com.isycat.cardstudio.kit.ui.SymbolPicker
import com.isycat.cardstudio.ptcg.model.CardSymbols
import com.isycat.cardstudio.ptcg.model.EnergyType
import com.isycat.cardstudio.ptcg.model.Markup

/**
 * A text field for card text with icon markup, edited in place ([MarkupTextField]): `[psychic]`, `{P}` and `[ex]` show
 * as their icons unless the caret is inside them. With [symbols], a button in the field offers every icon to insert at
 * the caret, or with [typesOnly] just the types, inserted as their names.
 *
 * [parse] and [printed] are [com.isycat.cardstudio.kit.ui.IconLayout]'s: the typed fields read type names without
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
    printed: (String, Int) -> Char = { text, i -> text[i] },
    onSubmit: () -> Unit = {},
    onFocusLost: () -> Unit = {},
    trailing: @Composable RowScope.() -> Unit = {},
) {
    val picker =
        if (!symbols) {
            null
        } else if (typesOnly) {
            SymbolPicker("Add a type", Icons.Default.ArrowDropDown, spaced = true) { onPick -> SymbolMenu(icons, true, onPick) }
        } else {
            SymbolPicker("Insert a symbol", Icons.Outlined.EmojiSymbols) { onPick -> SymbolMenu(icons, false, onPick) }
        }
    MarkupTextField(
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
        trailing = trailing,
    )
}

/**
 * Every icon card text can show, to pick one: the types (inserted as `[psychic]`), then the other symbols (`[ex]`) and
 * the letters keyboards lack (é). Each says what to type for it when pointed at, so the shorthand is learnt by using
 * it. With [typesOnly], just the types, inserted as their names (`psychic`).
 */
@Composable
private fun SymbolMenu(icons: FieldIcons, typesOnly: Boolean, onPick: (String) -> Unit) = SymbolMenu(MENU_WIDTH) {
    MenuGroup("Types") {
        EnergyType.entries.forEach { type ->
            val typed = if (typesOnly) type.word else type.token
            MenuIcon("${type.displayName}  $typed", icons.type(type)) { onPick(typed) }
        }
    }
    if (typesOnly) return@SymbolMenu
    MenuGroup("Letters") {
        LETTERS.forEach { (letter, name) -> MenuLetter(letter, name) { onPick(letter) } }
    }
    MenuGroup("Symbols") {
        CardSymbols.ALL.forEach { symbol ->
            val icon = FieldIcons.symbol(symbol) ?: return@forEach
            MenuIcon("${symbol.displayName}  [${symbol.token}]", icon) { onPick("[${symbol.token}]") }
        }
    }
}

// The letters card text needs that keyboards don't have, with what they're called.
private val LETTERS = listOf("é" to "e with an acute accent, as in Pokémon", "É" to "Capital E with an acute accent, as in POKÉMON")

private val MENU_WIDTH = 300.dp
