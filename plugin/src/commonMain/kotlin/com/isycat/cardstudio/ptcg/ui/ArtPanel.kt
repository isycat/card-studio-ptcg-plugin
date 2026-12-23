package com.isycat.cardstudio.ptcg.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.isycat.cardstudio.kit.io.LocalFile
import com.isycat.cardstudio.kit.ui.AddButton
import com.isycat.cardstudio.kit.ui.ControlHeight
import com.isycat.cardstudio.kit.ui.PickOption
import com.isycat.cardstudio.kit.ui.Picker
import com.isycat.cardstudio.kit.ui.PictureFileMenu
import com.isycat.cardstudio.kit.ui.PictureLayersSection
import com.isycat.cardstudio.kit.ui.PictureSettings
import com.isycat.cardstudio.kit.ui.PictureThumbnail
import com.isycat.cardstudio.kit.ui.SettingHint
import com.isycat.cardstudio.kit.ui.SettingRow
import com.isycat.cardstudio.kit.ui.SwitchRow
import com.isycat.cardstudio.kit.ui.SwitchSetting
import com.isycat.cardstudio.kit.ui.TagToggle
import com.isycat.cardstudio.kit.ui.partArea
import com.isycat.cardstudio.kit.ui.pictureFileName
import com.isycat.cardstudio.kit.ui.setPicture
import com.isycat.cardstudio.ptcg.editor.ArtLayers
import com.isycat.cardstudio.ptcg.model.ArtLayer
import com.isycat.cardstudio.ptcg.model.ArtPlacement
import com.isycat.cardstudio.ptcg.model.CardElement
import com.isycat.cardstudio.ptcg.model.Effects
import com.isycat.cardstudio.ptcg.model.LayerTags
import com.isycat.cardstudio.ptcg.model.PtcgCard
import com.isycat.cardstudio.ptcg.plugin.EditorSession

/** The card's pictures: the kit's picture list, with the effects, PTCG's placement, print layers and Golden. */
@Composable
internal fun ArtSection(session: EditorSession, card: PtcgCard) {
    PictureLayersSection(
        document = session.editor,
        actions = session.actions,
        store = session.art,
        reading = session.scenes.dispatcher,
        stack = ArtLayers,
        card = card,
        detail = { _, layer -> describe(layer) },
        name = ::pictureName,
        rowModifier = { Modifier.partArea("art:$it") },
        addButtons = { AddButton("Add effect…", Icons.Outlined.AutoAwesome) { session.actions.showingEffects = true } },
    ) { index, layer -> ArtSettings(session, card, index, layer) }
}

/** What a picture's menu offers: reading its file again, choosing another, and finding its file. */
@Composable
internal fun PictureMenu(session: EditorSession, source: String, file: LocalFile?, close: () -> Unit, replace: () -> Unit) {
    val actions = session.actions
    PictureFileMenu(file, session.art.canReload(source), close, {
        actions.reloadPicture(source)
    }, replace, actions::reveal, actions::copyPath)
}

/** The picked picture's settings, with its placement, print layers and Golden. */
@Composable
private fun ArtSettings(session: EditorSession, card: PtcgCard, index: Int, layer: ArtLayer) {
    fun set(property: String, change: (ArtLayer) -> ArtLayer) = session.editor.setPicture(ArtLayers, index, property, change)
    PictureSettings(
        session.editor,
        ArtLayers,
        index,
        layer,
        layout = {
            SettingRow("Placement") {
                Picker(
                    options = ArtPlacement.entries.map { PickOption(it, it.displayName, it.detail) },
                    selected = layer.placement,
                    onSelect = { p -> set("placement") { it.copy(placement = p) } },
                    modifier = Modifier.weight(1f),
                )
            }
            PrintRows(card, layer) { change -> set("layers", change) }
        },
        colourExtraChanged = layer.golden,
        resetColourExtra = { it.copy(golden = false) },
    ) {
        SwitchSetting("Golden", layer.golden, hint = "Recolours the picture gold") { v -> set("golden") { it.copy(golden = v) } }
    }
}

/**
 * Which print layers the picture goes on (the artwork's, from Print layers, until it's given its own; switching back
 * to those makes it follow them again), and on White, whether its shape or its light is the ink.
 */
@Composable
private fun PrintRows(card: PtcgCard, layer: ArtLayer, change: ((ArtLayer) -> ArtLayer) -> Unit) {
    val tags = card.tagsOf(layer)
    SettingRow("Print on") {
        Row(Modifier.weight(1f).height(ControlHeight), Arrangement.spacedBy(6.dp), Alignment.CenterVertically) {
            LAYER_TAGS.forEach { tag ->
                TagToggle(tag, tag in tags) {
                    val next = LAYER_TAGS.filter { (it == tag) != (it in tags) } + tags.filter { it !in LAYER_TAGS }
                    change { a -> a.copy(layers = next.takeUnless { it == card.tagsOf(CardElement.ART) }) }
                }
            }
        }
    }
    if (tags == listOf(LayerTags.WHITE)) SettingHint("White ink goes under all the colour, wherever the picture is placed.")
    if (LayerTags.WHITE in tags) {
        SwitchSetting(
            "White from brightness",
            layer.whiteFromBrightness,
            hint = "For a black-and-white mask: white prints white ink, black prints none",
        ) { v -> change { it.copy(whiteFromBrightness = v) } }
    } else if (tags.isEmpty()) {
        SettingHint("On no print layer, so it isn't printed.")
    }
}

/** What the list says of [layer]: where it's placed, or that it's white ink, and when it's on white too. */
private fun describe(layer: ArtLayer): String {
    val tags = layer.layers ?: return layer.placement.displayName
    return when {
        tags.isEmpty() -> "Not printed"
        tags == listOf(LayerTags.WHITE) -> "White ink"
        LayerTags.WHITE in tags -> "${layer.placement.displayName}, white too"
        else -> layer.placement.displayName
    }
}

/** A picture's name, for lists: an effect's own name, and a file's name (`art/mewtwo.png` as `mewtwo.png`). */
internal fun pictureName(source: String): String = Effects.of(source)?.name ?: pictureFileName(source)

/** A small square of [source], cropped to fill it, or a picture icon while it loads (or if it can't be read). */
@Composable
internal fun Thumbnail(session: EditorSession, source: String, size: Dp) =
    PictureThumbnail(session.art, source, size, session.scenes.dispatcher)

internal const val PERCENT = 100.0
