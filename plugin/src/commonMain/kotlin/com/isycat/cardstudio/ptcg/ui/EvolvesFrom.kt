package com.isycat.cardstudio.ptcg.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.onPointerEvent
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties
import com.isycat.cardstudio.kit.ui.GroupTitle
import com.isycat.cardstudio.kit.ui.PanelField
import com.isycat.cardstudio.kit.ui.PopupMenu
import com.isycat.cardstudio.kit.ui.SettingHint
import com.isycat.cardstudio.kit.ui.SettingRow
import com.isycat.cardstudio.kit.ui.SliderField
import com.isycat.cardstudio.kit.ui.SmallIconButton
import com.isycat.cardstudio.kit.ui.partArea
import com.isycat.cardstudio.kit.ui.partField
import com.isycat.cardstudio.ptcg.model.ArtLayer
import com.isycat.cardstudio.ptcg.model.Markup
import com.isycat.cardstudio.ptcg.model.Pokedex
import com.isycat.cardstudio.ptcg.model.PtcgCard
import com.isycat.cardstudio.ptcg.plugin.EditorSession

/**
 * The Pokémon this one evolves from. Any name can be typed; while it's typed, the Pokémon whose names fit are offered
 * with their pictures, and taking one ties the card to that Pokémon's official artwork (each form apart, so Alolan
 * Raichu has its own). Up and Down move through the offers, Enter or a click takes one, Escape puts them away. The
 * field shows the picture the card will use at its end.
 */
@OptIn(ExperimentalComposeUiApi::class)
@Composable
internal fun EvolvesFromField(session: EditorSession, card: PtcgCard, printed: Boolean, pictured: Boolean) {
    val editor = session.editor
    var focused by remember { mutableStateOf(false) }
    var dismissed by remember { mutableStateOf(false) }
    var highlighted by remember { mutableIntStateOf(0) }
    var fieldSize by remember { mutableStateOf(IntSize.Zero) }
    val text = card.evolvesFrom
    val chosen = card.evolvesFromEntry
    val offers = remember(text) { Pokedex.search(Markup.plainText(text), OFFERS) }
    val showing = focused && !dismissed && offers.isNotEmpty() && !(offers.size == 1 && offers[0] == chosen)
    val current = highlighted.coerceIn(0, (offers.size - 1).coerceAtLeast(0))

    fun take(entry: Pokedex.Entry) {
        editor.edit(name = "Change evolves from") { it.copy(evolvesFrom = entry.name, evolvesFromPokemon = entry.id) }
        dismissed = true
    }

    SettingRow("Evolves from") {
        Box(Modifier.weight(1f)) {
            PanelField(
                text,
                { v ->
                    dismissed = false
                    highlighted = 0
                    editor.edit("evolves-from") { it.copy(evolvesFrom = v, evolvesFromPokemon = null) }
                },
                Modifier
                    .fillMaxWidth()
                    .onSizeChanged { fieldSize = it }
                    .partField("evolves-from")
                    .onFocusChanged { focused = it.hasFocus }
                    .onPreviewKeyEvent { event ->
                        if (!showing || event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                        when (event.key) {
                            Key.DirectionDown -> highlighted = (current + 1) % offers.size
                            Key.DirectionUp -> highlighted = (current - 1 + offers.size) % offers.size
                            Key.Enter, Key.NumPadEnter -> take(offers[current])
                            Key.Escape -> dismissed = true
                            else -> return@onPreviewKeyEvent false
                        }
                        true
                    },
                placeholder = "e.g. Lampent",
                trailing = {
                    if (pictured) card.evolvesFromPicture?.let { Thumbnail(session, it.source, TRAILING_THUMB) }
                },
            )
            if (showing) {
                val width = with(LocalDensity.current) { fieldSize.width.toDp() }
                Popup(
                    offset = IntOffset(0, fieldSize.height + with(LocalDensity.current) { 4.dp.roundToPx() }),
                    properties = PopupProperties(focusable = false),
                ) {
                    Offers(session, offers, current, Modifier.width(width), onHover = { highlighted = it }, onTake = ::take)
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

/** The Pokémon offered for what's typed, each with its picture and Pokédex number; taken on press, before focus moves. */
@OptIn(ExperimentalComposeUiApi::class)
@Composable
private fun Offers(
    session: EditorSession,
    offers: List<Pokedex.Entry>,
    highlighted: Int,
    modifier: Modifier,
    onHover: (Int) -> Unit,
    onTake: (Pokedex.Entry) -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    Surface(modifier, shape = MaterialTheme.shapes.small, color = colors.surfaceContainerHigh, shadowElevation = 6.dp) {
        Column(Modifier.padding(vertical = 4.dp)) {
            offers.forEachIndexed { i, entry ->
                Row(
                    Modifier
                        .fillMaxWidth()
                        .height(OFFER_HEIGHT)
                        .padding(horizontal = 4.dp)
                        .clip(MaterialTheme.shapes.small)
                        .background(if (i == highlighted) colors.secondaryContainer else Color.Transparent)
                        .onPointerEvent(PointerEventType.Enter) { onHover(i) }
                        .pointerHoverIcon(PointerIcon.Hand)
                        .pointerInput(entry) {
                            awaitEachGesture {
                                awaitFirstDown()
                                onTake(entry)
                            }
                        }.padding(horizontal = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Thumbnail(session, entry.source, OFFER_THUMB)
                    Text(
                        entry.name,
                        Modifier.weight(1f),
                        style = MaterialTheme.typography.bodyMedium,
                        color = if (i == highlighted) colors.onSecondaryContainer else colors.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        "#" + entry.dex.toString().padStart(4, '0'),
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

/**
 * Misc's evolves-from picture: the official artwork of the Pokémon the card evolves from, which real cards use, or a
 * picture of your own in its place, with its size.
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
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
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
            style = MaterialTheme.typography.bodyMedium,
            color = if (own == null &&
                official == null
            ) {
                MaterialTheme.colorScheme.onSurfaceVariant
            } else {
                MaterialTheme.colorScheme.onSurface
            },
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        if (own != null) {
            SmallIconButton("Use the official artwork", Icons.Outlined.Delete) {
                editor.edit(name = "Use the official artwork") { it.copy(evolvesFromArt = null) }
            }
            var menu by remember { mutableStateOf(false) }
            Box {
                SmallIconButton("More", Icons.Default.MoreVert) { menu = true }
                PopupMenu(expanded = menu, onDismissRequest = { menu = false }) {
                    PictureMenu(session, own.source, session.art.fileOf(own.source), close = { menu = false }, replace = ::choose)
                }
            }
        } else {
            TextButton(onClick = ::choose) { Text("Use your own…") }
        }
    }
    if (own != null) {
        SettingRow("Size") {
            SliderField(
                own.scale,
                { v -> editor.edit(key = "evolves-from-art:scale") { c -> c.copy(evolvesFromArt = c.evolvesFromArt?.copy(scale = v)) } },
                0.2..3.0,
                unit = "%",
                shownScale = PERCENT,
                default = 1.0,
            )
        }
    }
}

private const val OFFERS = 8
private val OFFER_HEIGHT = 44.dp
private val OFFER_THUMB = 32.dp
private val TRAILING_THUMB = 22.dp
private val MISC_THUMB = 32.dp
