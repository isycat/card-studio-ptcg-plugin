package com.isycat.cardstudio.ptcg.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.isycat.cardstudio.kit.ui.FieldNote
import com.isycat.cardstudio.kit.ui.PanelField
import com.isycat.cardstudio.kit.ui.SettingHint
import com.isycat.cardstudio.kit.ui.SettingRow
import com.isycat.cardstudio.kit.ui.SmallIconButton
import com.isycat.cardstudio.kit.ui.partField
import com.isycat.cardstudio.kit.ui.selectsPart
import com.isycat.cardstudio.ptcg.editor.DesignLook
import com.isycat.cardstudio.ptcg.model.CardInfo
import com.isycat.cardstudio.ptcg.model.PtcgCard
import com.isycat.cardstudio.ptcg.plugin.EditorSession
import com.isycat.compose.ditto.DittoIcons

/** The small print along the bottom: who drew it, the regulation mark, the set and number, and the Pokédex text. */
@Composable
internal fun InfoSection(session: EditorSession, card: PtcgCard, look: DesignLook, icons: FieldIcons) {
    val editor = session.editor
    fun info(property: String, change: (CardInfo) -> CardInfo) = editor.edit(property) { it.copy(info = change(it.info)) }
    val info = card.info
    if (look.illustrator || info.illustrator.isNotEmpty()) {
        SettingRow("Illustrator") {
            PanelField(info.illustrator, { v ->
                info("illustrator") { it.copy(illustrator = v) }
            }, Modifier.weight(1f).partField("illustrator"))
        }
    }
    if (look.regulation || info.regulation.isNotEmpty()) {
        SettingRow("Regulation") {
            PanelField(info.regulation, { v ->
                info("regulation") { it.copy(regulation = v.take(2)) }
            }, Modifier.width(64.dp).partField("regulation"), placeholder = "G")
        }
    }
    if (look.setSymbol || info.setText.isNotEmpty()) {
        SettingRow("Set") {
            PanelField(info.setText, { v ->
                info("set") { it.copy(setText = v) }
            }, Modifier.weight(1f).partField("set"), placeholder = "e.g. SVI")
        }
    }
    if (look.number || info.number.isNotEmpty() || info.total.isNotEmpty()) {
        SettingRow("Number") {
            CardNumberField(info, Modifier.weight(1f).partField("number"), edit = ::info)
        }
        SettingRow("Out of") {
            SetTotalField(info, Modifier.weight(1f).selectsPart("number"), edit = ::info)
        }
    }
    if (look.flavor || card.flavor.isNotEmpty()) {
        LabelledText("Flavour", "flavor", card.flavor, look.flavor, icons, singleLine = false, symbols = false) { v ->
            editor.edit("flavor") { it.copy(flavor = v) }
        }
    }
    if (look.copyright != null || info.copyright.isNotEmpty() || info.hideCopyright) CopyrightRow(info, look.copyright, ::info)
}

@Composable
private fun CardNumberField(
    info: CardInfo,
    modifier: Modifier,
    onSubmit: (() -> Unit)? = null,
    edit: (String, (CardInfo) -> CardInfo) -> Unit,
) = PanelField(info.number, { v ->
    edit("number") { it.copy(number = v) }
}, modifier, placeholder = "2", onSubmit = onSubmit)

@Composable
private fun SetTotalField(
    info: CardInfo,
    modifier: Modifier,
    onSubmit: (() -> Unit)? = null,
    edit: (String, (CardInfo) -> CardInfo) -> Unit,
) = PanelField(info.total, { v ->
    edit("total") { it.copy(total = v) }
}, modifier, placeholder = "198", onSubmit = onSubmit)

/** The card's number and how many are in the set, as the small print prints them. [edit] is told the property and its change. */
@Composable
internal fun RowScope.NumberFields(info: CardInfo, onSubmit: (() -> Unit)? = null, edit: (String, (CardInfo) -> CardInfo) -> Unit) {
    CardNumberField(info, Modifier.weight(1f), onSubmit, edit)
    Box(Modifier.width(SLASH), Alignment.Center) { FieldNote("/") }
    SetTotalField(info, Modifier.weight(1f), onSubmit, edit)
}

private val SLASH = 12.dp

/**
 * The copyright line along the bottom: blank for the frame's own wording (shown greyed in the field), or the card's.
 * The eye at the end leaves the line off; typing brings it back.
 */
@Composable
internal fun CopyrightRow(info: CardInfo, framesLine: String?, edit: (String, (CardInfo) -> CardInfo) -> Unit) {
    val hidden = info.hideCopyright
    SettingRow("Copyright") {
        PanelField(
            info.copyright,
            { v -> edit("copyright") { it.copy(copyright = v, hideCopyright = false) } },
            Modifier.weight(1f).partField("copyright"),
            placeholder = if (hidden) "Not printed" else framesLine,
            trailing = {
                SmallIconButton(
                    if (hidden) "Print the copyright line" else "Leave the copyright line off",
                    if (hidden) DittoIcons.VisibilityOff else DittoIcons.Visibility,
                ) { edit("copyright") { it.copy(hideCopyright = !hidden) } }
            },
        )
    }
    if (framesLine == null) SettingHint(NOT_PRINTED)
}
