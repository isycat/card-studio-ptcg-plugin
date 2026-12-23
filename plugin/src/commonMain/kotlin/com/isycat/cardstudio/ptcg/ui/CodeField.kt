package com.isycat.cardstudio.ptcg.ui

import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.sp
import com.isycat.cardstudio.kit.ui.ControlHeight
import com.isycat.cardstudio.kit.ui.FieldFrame
import com.isycat.cardstudio.kit.ui.IconLayout
import com.isycat.cardstudio.kit.ui.Placeholder
import com.isycat.cardstudio.kit.ui.textFieldFocus
import com.isycat.cardstudio.ptcg.editor.TypedText
import com.isycat.cardstudio.ptcg.model.Cost
import com.isycat.cardstudio.ptcg.model.EnergyType
import com.isycat.cardstudio.ptcg.model.TypeWords

/**
 * A short typed value shown as the card prints it: each type code that [typeAt] finds is drawn as its symbol, and every
 * other character as [printedAt] gives it (`x` as `×`). One typed character is one shown character, so the caret moves
 * through the symbols as through letters, and Backspace takes one away. [normalise] tidies what's typed as it's typed
 * (`ppc` to `PPC`).
 */
@Composable
fun CodeField(
    value: String,
    onValueChange: (String) -> Unit,
    icons: FieldIcons,
    typeAt: (String, Int) -> EnergyType?,
    modifier: Modifier = Modifier,
    printedAt: (String, Int) -> Char = { text, i -> text[i] },
    normalise: (String) -> String = { it },
    placeholder: String? = null,
    isError: Boolean = false,
    onFocusLost: () -> Unit = {},
    trailing: @Composable RowScope.() -> Unit = {},
) {
    val colors = MaterialTheme.colorScheme
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    var wasFocused by remember { mutableStateOf(false) }
    val focusManager = LocalFocusManager.current
    var held by remember { mutableStateOf(TextFieldValue(value)) }
    val field = if (held.text ==
        value
    ) {
        held
    } else {
        held.copy(text = value, selection = TextRange(held.selection.end.coerceAtMost(value.length)))
    }
    var textLayout by remember { mutableStateOf<TextLayoutResult?>(null) }
    val textStyle = MaterialTheme.typography.bodyMedium.copy(color = colors.onSurface)
    val iconSize = (textStyle.fontSize.value * CODE_ICON_SCALE).sp
    val textColor = colors.onSurface
    val shownTypes = remember(value) { value.indices.associateWith { typeAt(value, it) }.filterValues { it != null } }
    val transformation =
        remember(value, icons) {
            VisualTransformation { text ->
                val shown =
                    buildAnnotatedString {
                        for (i in text.indices) {
                            val type = typeAt(text.text, i)
                            if (type != null) {
                                withStyle(IconLayout.iconBlank(iconSize, icons.type(type).aspect)) { append(IconLayout.ICON_CHAR) }
                            } else {
                                append(printedAt(text.text, i))
                            }
                        }
                    }
                TransformedText(shown, OffsetMapping.Identity)
            }
        }

    fun update(next: TextFieldValue) {
        val tidy = normalise(next.text)
        val caret = if (tidy ==
            next.text
        ) {
            next.selection
        } else {
            TextRange(normalise(next.text.take(next.selection.end)).length.coerceAtMost(tidy.length))
        }
        held = TextFieldValue(tidy, caret)
        if (tidy != value) onValueChange(tidy)
    }

    BasicTextField(
        value = field,
        onValueChange = ::update,
        singleLine = true,
        textStyle = textStyle,
        cursorBrush = SolidColor(colors.primary),
        interactionSource = interaction,
        visualTransformation = transformation,
        onTextLayout = { textLayout = it },
        modifier =
        modifier
            .height(ControlHeight)
            .textFieldFocus()
            .onFocusChanged {
                if (wasFocused && !it.isFocused) onFocusLost()
                wasFocused = it.isFocused
            }.onPreviewKeyEvent { event ->
                if (event.type == KeyEventType.KeyDown && event.key in LEAVING_KEYS) {
                    focusManager.clearFocus()
                    true
                } else {
                    false
                }
            },
        decorationBox = { inner ->
            FieldFrame(focused = focused, isError = isError) {
                Box(Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                    if (value.isEmpty() && placeholder != null) Placeholder(placeholder)
                    Box(
                        Modifier.drawWithContent {
                            drawContent()
                            val layout = textLayout ?: return@drawWithContent
                            for ((i, type) in shownTypes) {
                                if (i >= layout.layoutInput.text.length || type == null) continue
                                val icon = icons.type(type)
                                val box = layout.getBoundingBox(i)
                                val line = layout.getLineForOffset(i)
                                val h = minOf(
                                    (layout.getLineBottom(line) - layout.getLineTop(line)) * CODE_LINE_SHARE,
                                    box.width / icon.aspect,
                                )
                                val w = h * icon.aspect
                                icon.draw(this, Rect(Offset(box.center.x - w / 2, box.center.y - h / 2), Size(w, h)), textColor)
                            }
                        },
                    ) { inner() }
                }
                trailing()
            }
        },
    )
    LaunchedEffect(focused) { if (!focused) held = held.copy(selection = TextRange(value.length)) }
}

private const val CODE_ICON_SCALE = 1.25f

/** The keys that finish typing a code and leave its field. */
private val LEAVING_KEYS = setOf(Key.Escape, Key.Enter, Key.NumPadEnter)
private const val CODE_LINE_SHARE = 0.92f

/** An attack's damage typed as `30`, `30x`, `160+`, shown as the card prints it (`30×`). Anything else is kept as typed. */
@Composable
fun DamageField(value: String, onValueChange: (String) -> Unit, icons: FieldIcons, modifier: Modifier = Modifier) {
    CodeField(
        value = value,
        onValueChange = onValueChange,
        icons = icons,
        typeAt = { _, _ -> null },
        modifier = modifier,
        printedAt = TypedText::printedDamage,
        placeholder = "30x",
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
