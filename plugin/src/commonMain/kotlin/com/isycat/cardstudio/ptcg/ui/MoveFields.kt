package com.isycat.cardstudio.ptcg.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import com.isycat.cardstudio.kit.text.MarkupText
import com.isycat.cardstudio.ptcg.editor.TypedText
import com.isycat.cardstudio.ptcg.model.Cost
import com.isycat.cardstudio.ptcg.model.TypeWords

/** An attack's damage typed as `30`, `30x`, `160+`, shown as the card prints it (`30×`). Anything else is kept as typed. */
@Composable
fun DamageField(value: String, onValueChange: (String) -> Unit, icons: FieldIcons, modifier: Modifier = Modifier) {
    IconTextField(
        value,
        onValueChange,
        icons,
        modifier,
        placeholder = "30x",
        symbols = false,
        parse = { listOf(MarkupText(it, it.indices)) },
        printed = TypedText::printedDamage,
    )
}

/**
 * A short value of types and maybe an amount, typed: an attack's cost (`fire fire colorless`, `psy psy col`) or a
 * weakness (`darkness x2`, `firex2`, `{D}×2`). Type names, short forms and tokens show as their symbols ([TypeWords])
 * and the other characters as [printed] gives them; the arrow at the end lists the types to add one. While the field
 * has focus it keeps what's typed, as long as it means what [value] does; leaving it tidies it to [normalise]'s form.
 * With [codes], capital type codes (`PPC`) read as types too, as costs used to be written.
 */
@Composable
fun TypesField(
    value: String,
    onValueChange: (String) -> Unit,
    icons: FieldIcons,
    normalise: (String) -> String,
    modifier: Modifier = Modifier,
    placeholder: String? = null,
    codes: Boolean = false,
    printed: (String, Int) -> Char = { text, i -> text[i] },
) {
    var typed by remember { mutableStateOf<String?>(null) }
    val shown = typed?.takeIf { normalise(it) == normalise(value) } ?: value
    IconTextField(
        shown,
        { text ->
            typed = text
            onValueChange(text)
        },
        icons,
        modifier,
        placeholder = placeholder,
        typesOnly = true,
        parse = { TypeWords.parse(it, codes) },
        printed = printed,
        onFocusLost = {
            typed = null
            normalise(shown).let { if (it != value) onValueChange(it) }
        },
    )
}

/** An attack's cost, typed as its types (`psychic psychic colorless`, `psy psy col`) and kept in that tidy form. */
@Composable
fun CostField(value: String, onValueChange: (String) -> Unit, icons: FieldIcons, modifier: Modifier = Modifier) {
    TypesField(
        value,
        onValueChange,
        icons,
        normalise = Cost::normalise,
        modifier = modifier,
        placeholder = "psy psy col",
        codes = true,
        printed = TypedText::printedCost,
    )
}
