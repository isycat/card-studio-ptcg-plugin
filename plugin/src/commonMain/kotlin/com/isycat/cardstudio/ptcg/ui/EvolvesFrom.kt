package com.isycat.cardstudio.ptcg.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import com.isycat.cardstudio.kit.ui.GroupTitle
import com.isycat.cardstudio.kit.ui.NumberField
import com.isycat.cardstudio.kit.ui.PanelField
import com.isycat.cardstudio.kit.ui.SettingHint
import com.isycat.cardstudio.kit.ui.SettingRow
import com.isycat.cardstudio.kit.ui.SliderField
import com.isycat.cardstudio.kit.ui.SmallIconButton
import com.isycat.cardstudio.kit.ui.SmallTextButton
import com.isycat.cardstudio.kit.ui.Suggestion
import com.isycat.cardstudio.kit.ui.SuggestionKey
import com.isycat.cardstudio.kit.ui.SuggestionMenu
import com.isycat.cardstudio.kit.ui.backTo
import com.isycat.cardstudio.kit.ui.partArea
import com.isycat.cardstudio.kit.ui.partField
import com.isycat.cardstudio.kit.ui.pictureFileMenu
import com.isycat.cardstudio.kit.ui.suggestionKey
import com.isycat.cardstudio.ptcg.model.ArtLayer
import com.isycat.cardstudio.ptcg.model.Markup
import com.isycat.cardstudio.ptcg.model.Pokedex
import com.isycat.cardstudio.ptcg.model.PtcgCard
import com.isycat.cardstudio.ptcg.plugin.EditorSession
import com.isycat.compose.ditto.Ditto
import com.isycat.compose.ditto.DittoIcons
import com.isycat.compose.ditto.Menu
import com.isycat.compose.ditto.Text

/**
 * The Pokémon this one evolves from. Any name can be typed; while it's typed, the Pokémon whose names fit are offered
 * with their pictures, and taking one ties the card to that Pokémon's official artwork (each form apart, so Alolan
 * Raichu has its own). Up and Down move through the offers, Enter or a click takes one, Escape puts them away. The
 * field shows the picture the card will use at its end.
 */
@Composable
internal fun EvolvesFromField(session: EditorSession, card: PtcgCard, printed: Boolean, pictured: Boolean) {
    val editor = session.editor
    var focused by remember { mutableStateOf(false) }
    var dismissed by remember { mutableStateOf(false) }
    var highlighted by remember { mutableIntStateOf(0) }
    var width by remember { mutableIntStateOf(0) }
    val text = card.evolvesFrom
    val chosen = card.evolvesFromEntry
    val found = remember(text) { Pokedex.search(Markup.plainText(text), OFFERS) }
    val entries = found.takeUnless { !focused || dismissed || (it.size == 1 && it[0] == chosen) }.orEmpty()
    val offers = entries.map { Suggestion(it.name, text.indices, "#" + it.dex.toString().padStart(4, '0')) }
    val current = highlighted.coerceIn(0, (offers.size - 1).coerceAtLeast(0))

    fun take(offer: Suggestion) {
        val entry = entries[offers.indexOf(offer)]
        editor.edit(name = "Change evolves from") { it.copy(evolvesFrom = entry.name, evolvesFromPokemon = entry.id) }
        dismissed = true
    }

    SettingRow("Evolves from") {
        Box(Modifier.weight(1f).onSizeChanged { width = it.width }) {
            PanelField(
                text,
                { v ->
                    dismissed = false
                    highlighted = 0
                    editor.edit("evolves-from") { it.copy(evolvesFrom = v, evolvesFromPokemon = null) }
                },
                Modifier
                    .fillMaxWidth()
                    .partField("evolves-from")
                    .onFocusChanged { focused = it.hasFocus }
                    .onPreviewKeyEvent { event ->
                        when (val key = suggestionKey(event, offers.size, current)) {
                            is SuggestionKey.Move -> highlighted = key.to
                            SuggestionKey.Accept -> take(offers[current])
                            SuggestionKey.Close -> dismissed = true
                            null -> return@onPreviewKeyEvent false
                        }
                        true
                    },
                placeholder = "e.g. Lampent",
                trailing = {
                    if (pictured) card.evolvesFromPicture?.let { Thumbnail(session, it.source, TRAILING_THUMB) }
                },
            )
            SuggestionMenu(offers, current, with(LocalDensity.current) { width.toDp() }, ::take, { dismissed = true }) { offer ->
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                    Thumbnail(session, entries[offers.indexOf(offer)].source, OFFER_THUMB)
                    Text(offer.text)
                }
            }
        }
    }
    when {
        !printed -> SettingHint(NOT_PRINTED)
        pictured && text.isNotBlank() && chosen == null && card.evolvesFromArt == null ->
            SettingHint("No Pokémon has this name, so there's no picture. Choose your own in Misc.")
    }
}

/**
 * Misc's evolves-from picture: the official artwork of the Pokémon the card evolves from, which real cards use, or a
 * picture of your own in its place, with its size and its place in the design's little window.
 */
@Composable
internal fun EvolvesFromPictureGroup(session: EditorSession, card: PtcgCard) {
    val editor = session.editor
    val own = card.evolvesFromArt
    fun choose() = session.actions.choosePicture("Choose the evolves-from picture") { source ->
        editor.edit(name = "Change evolves-from picture") {
            it.copy(evolvesFromArt = (it.evolvesFromArt ?: ArtLayer(source)).copy(source = source))
        }
    }
    GroupTitle("Evolves-from picture")
    Row(
        Modifier.fillMaxWidth().partArea("evolves-from-art"),
        Arrangement.spacedBy(8.dp),
        Alignment.CenterVertically,
    ) {
        card.evolvesFromPicture?.let { Thumbnail(session, it.source, MISC_THUMB) }
        val official = card.evolvesFromEntry
        Text(
            when {
                own != null -> pictureName(own.source)
                official != null -> "${official.name}'s official artwork"
                else -> "None"
            },
            Modifier.weight(1f),
            color = if (own == null && official == null) Ditto.colors.onSurfaceVariant else Ditto.colors.onSurface,
        )
        if (own != null) OwnPictureButtons(session, own, ::choose) else SmallTextButton("Use your own…", onClick = ::choose)
    }
    if (own != null) OwnPicturePlace(own) { property, change ->
        editor.edit(key = "evolves-from-art:$property") { c -> c.copy(evolvesFromArt = c.evolvesFromArt?.let(change)) }
    }
}

/** Takes the card's own picture away, or opens the menu of what else to do with its file. */
@Composable
private fun OwnPictureButtons(session: EditorSession, own: ArtLayer, choose: () -> Unit) {
    val actions = session.actions
    SmallIconButton("Use the official artwork", DittoIcons.Delete) {
        session.editor.edit(name = "Use the official artwork") { it.copy(evolvesFromArt = null) }
    }
    var open by remember { mutableStateOf(false) }
    Box {
        SmallIconButton("More", DittoIcons.MoreHoriz) { open = true }
        if (open) {
            Menu({ open = false }) {
                pictureFileMenu(
                    session.art.fileOf(own.source),
                    session.art.canReload(own.source),
                    { actions.reloadPicture(own.source) },
                    choose,
                    actions.reveal,
                    actions::copyPath,
                )
            }
        }
    }
}

@Composable
private fun OwnPicturePlace(own: ArtLayer, change: (property: String, (ArtLayer) -> ArtLayer) -> Unit) {
    val scale = { v: Double -> change("scale") { it.copy(scale = v) } }
    SettingRow("Size", menu = backTo("100%") { scale(1.0) }) { SliderField(own.scale, scale, SCALES, unit = "%", shownScale = PERCENT) }
    SettingRow("Across") {
        NumberField(own.x * PERCENT, { v ->
            change("x") { it.copy(x = v / PERCENT) }
        }, Modifier.weight(1f), "%", decimals = 1, axis = Ditto.colors.axisX)
    }
    SettingRow("Down") {
        NumberField(own.y * PERCENT, { v ->
            change("y") { it.copy(y = v / PERCENT) }
        }, Modifier.weight(1f), "%", decimals = 1, axis = Ditto.colors.axisY)
    }
}

private const val OFFERS = 8
private val OFFER_THUMB = 24.dp
private val TRAILING_THUMB = 20.dp
private val MISC_THUMB = 32.dp
private val SCALES = 0.2..3.0
