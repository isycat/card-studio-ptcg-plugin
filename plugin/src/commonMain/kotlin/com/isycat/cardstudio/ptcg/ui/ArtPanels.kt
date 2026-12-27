package com.isycat.cardstudio.ptcg.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.isycat.cardstudio.kit.ui.AddButton
import com.isycat.cardstudio.kit.ui.ControlHeight
import com.isycat.cardstudio.kit.ui.KitIcons
import com.isycat.cardstudio.kit.ui.PickOption
import com.isycat.cardstudio.kit.ui.Picker
import com.isycat.cardstudio.kit.ui.PicturePanels
import com.isycat.cardstudio.kit.ui.PictureThumbnail
import com.isycat.cardstudio.kit.ui.SettingHint
import com.isycat.cardstudio.kit.ui.SettingRow
import com.isycat.cardstudio.kit.ui.SwitchSetting
import com.isycat.cardstudio.kit.ui.TagToggle
import com.isycat.cardstudio.kit.ui.pictureFileName
import com.isycat.cardstudio.ptcg.editor.ArtLayers
import com.isycat.cardstudio.ptcg.model.ArtLayer
import com.isycat.cardstudio.ptcg.model.ArtPlacement
import com.isycat.cardstudio.ptcg.model.CardElement
import com.isycat.cardstudio.ptcg.model.Effects
import com.isycat.cardstudio.ptcg.model.LayerTags
import com.isycat.cardstudio.ptcg.model.PtcgCard
import com.isycat.cardstudio.ptcg.plugin.EditorSession

/** The card's pictures: the kit's panels, with the effects, and Pokémon cards' placement, print layers and Golden. */
internal class ArtPanels(private val session: EditorSession) :
    PicturePanels<PtcgCard, ArtLayer>(session.editor, session.actions, session.art, session.scenes.dispatcher, ArtLayers) {
    /** Where the picture is placed, or that it's white ink, and when it's on white too. */
    override fun detail(card: PtcgCard, index: Int, layer: ArtLayer): String {
        val placement = layer.placement.displayName
        val tags = layer.layers ?: return placement
        return when {
            tags.isEmpty() -> "Not printed"
            tags == listOf(LayerTags.WHITE) -> "White ink"
            LayerTags.WHITE in tags -> "$placement, white too"
            else -> placement
        }
    }

    override fun name(source: String): String = pictureName(source)

    @Composable
    override fun AddButtons() = AddButton("Add effect…", KitIcons.Wand) { session.actions.showingEffects = true }

    @Composable
    override fun LayoutRows(card: PtcgCard, index: Int, layer: ArtLayer) = SettingRow("Placement") {
        Picker(
            options = ArtPlacement.entries.map { PickOption(it, it.displayName, it.detail) },
            selected = layer.placement,
            onSelect = { p -> set(index, "placement") { it.copy(placement = p) } },
            modifier = Modifier.weight(1f),
        )
    }

    /**
     * Which print layers the picture goes on (the artwork's, from Print layers, until it's given its own; switching back
     * to those makes it follow them again), and on White, whether its shape or its light is the ink.
     */
    @Composable
    override fun PrintRows(card: PtcgCard, index: Int, layer: ArtLayer) {
        val tags = card.tagsOf(layer)
        SettingRow("Print on") {
            Row(Modifier.weight(1f).height(ControlHeight), Arrangement.spacedBy(6.dp), Alignment.CenterVertically) {
                LAYER_TAGS.forEach { tag ->
                    TagToggle(tag, tag in tags) {
                        val next = LAYER_TAGS.filter { (it == tag) != (it in tags) } + tags.filter { it !in LAYER_TAGS }
                        set(index, "layers") { a -> a.copy(layers = next.takeUnless { it == card.tagsOf(CardElement.ART) }) }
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
            ) { v -> set(index, "layers") { it.copy(whiteFromBrightness = v) } }
        } else if (tags.isEmpty()) {
            SettingHint("On no print layer, so it isn't printed.")
        }
    }

    @Composable
    override fun ColourRows(index: Int, layer: ArtLayer) =
        SwitchSetting("Golden", layer.golden, hint = "Recolours the picture gold") { v -> set(index, "golden") { it.copy(golden = v) } }

    override fun colourRowsChanged(layer: ArtLayer): Boolean = layer.golden

    override fun resetColourRows(layer: ArtLayer): ArtLayer = layer.copy(golden = false)
}

/** A picture's name, for lists: an effect's own name, and a file's name (`art/mewtwo.png` as `mewtwo.png`). */
internal fun pictureName(source: String): String = Effects.of(source)?.name ?: pictureFileName(source)

/** A small square of [source], cropped to fill it, or a picture icon while it loads (or if it can't be read). */
@Composable
internal fun Thumbnail(session: EditorSession, source: String, size: Dp) =
    PictureThumbnail(session.art, source, size, session.scenes.dispatcher)

internal const val PERCENT = 100.0
