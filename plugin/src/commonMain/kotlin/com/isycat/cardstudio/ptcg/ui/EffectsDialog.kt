package com.isycat.cardstudio.ptcg.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import com.isycat.cardstudio.kit.platform.ConcurrentMap
import com.isycat.cardstudio.kit.platform.ioDispatcher
import com.isycat.cardstudio.kit.ui.Hint
import com.isycat.cardstudio.ptcg.model.Effects
import com.isycat.cardstudio.ptcg.render.AssetPack
import com.isycat.compose.ditto.Button
import com.isycat.compose.ditto.ButtonGroup
import com.isycat.compose.ditto.Choice
import com.isycat.compose.ditto.DialogFrame
import com.isycat.compose.ditto.Ditto
import com.isycat.compose.ditto.DittoIcons
import com.isycat.compose.ditto.Icon
import com.isycat.compose.ditto.SearchField
import com.isycat.compose.ditto.Text
import com.isycat.compose.ditto.Tooltip
import com.isycat.compose.ditto.pressable
import kotlinx.coroutines.withContext
import org.jetbrains.skia.FilterMipmap
import org.jetbrains.skia.FilterMode
import org.jetbrains.skia.MipmapMode
import org.jetbrains.skia.Rect
import org.jetbrains.skia.Surface
import kotlin.math.roundToInt
import org.jetbrains.skia.Image as SkiaImage

/**
 * The overlays real cards print ([Effects.offered]), to put one on the card: a grid of them over a chequered ground,
 * narrowed by a search and a group (effects, foils). A click on one, or Enter for the lit one, calls [onPick].
 */
@Composable
internal fun EffectsDialog(pack: AssetPack, onPick: (Effects.Effect) -> Unit, onClose: () -> Unit) {
    var query by rememberSaveable { mutableStateOf("") }
    var group by rememberSaveable { mutableStateOf<Effects.Group?>(null) }
    val words = query.trim().lowercase().split(Regex("\\s+")).filter { it.isNotEmpty() }
    val shown = remember(words, group) {
        Effects.offered.filter { e ->
            (group == null || e.group == group) && words.all { w -> e.name.lowercase().contains(w) || e.author.lowercase().contains(w) }
        }
    }
    // The one Enter takes: the first shown, until another is pointed at.
    var lit by remember(words, group) { mutableStateOf(shown.firstOrNull()) }
    val take = { lit?.let(onPick) ?: Unit }
    val grid = rememberLazyGridState()
    LaunchedEffect(words, group) { grid.scrollToItem(0) }
    DialogFrame("Add an effect", onClose, Modifier.width(DIALOG), closes = true, onEnter = take, foot = { Foot(shown.size, onClose) }) {
        Row(Modifier.padding(horizontal = EDGE), Arrangement.spacedBy(8.dp), Alignment.CenterVertically) {
            SearchField(query, { query = it }, "Search by name or maker", Modifier.weight(1f), onEnter = take, focused = true)
            ButtonGroup(listOf(Choice<Effects.Group?>(null, "All")) + offeredGroups.map { Choice(it, it.title) }, group, { group = it })
        }
        LazyVerticalGrid(
            GridCells.Fixed(COLUMNS),
            Modifier.padding(start = EDGE, end = EDGE, top = 8.dp).height(GRID),
            grid,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            items(shown, key = { it.id }) { effect -> EffectTile(pack, effect, effect == lit, { lit = effect }) { onPick(effect) } }
            if (shown.isEmpty()) item(span = { GridItemSpan(maxLineSpan) }) { Hint("No effects match.") }
        }
    }
}

@Composable
private fun Foot(shown: Int, onClose: () -> Unit) = Row(verticalAlignment = Alignment.CenterVertically) {
    Hint("$shown of ${Effects.offered.size}. Each goes on as a picture you can move, resize and recolour.", Modifier.weight(1f))
    Button("Cancel", onClose)
}

/** One effect: its picture over a chequered ground in the card's shape, and its name. Filled while it's [lit]. */
@Composable
private fun EffectTile(pack: AssetPack, effect: Effects.Effect, lit: Boolean, onHover: () -> Unit, onClick: () -> Unit) {
    val interaction = remember { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()
    LaunchedEffect(hovered) { if (hovered) onHover() }
    val credit = effect.author.takeIf { it.isNotBlank() }?.let { ", by $it" }.orEmpty()
    Tooltip("${effect.name}$credit") {
        Column(
            Modifier.pressable(
                TILE,
                source = interaction,
                ground = if (lit) Ditto.colors.primaryContainer else Color.Transparent,
                onClick = onClick,
            )
                .padding(start = 10.dp, end = 10.dp, top = 6.dp, bottom = 6.dp),
            Arrangement.spacedBy(4.dp),
            Alignment.CenterHorizontally,
        ) {
            Box(Modifier.fillMaxWidth().aspectRatio(CARD_ASPECT).clip(PICTURE), Alignment.Center) {
                Chequers()
                val thumb = effectThumbnail(pack, effect)
                if (thumb !=
                    null
                ) {
                    Image(thumb, null, Modifier.fillMaxSize(), contentScale = ContentScale.Fit)
                } else {
                    Icon(DittoIcons.Image, null, size = 24.dp)
                }
            }
            Text(effect.name, color = if (lit) Ditto.colors.onPrimaryContainer else Ditto.colors.onSurface)
        }
    }
}

/** Two greys in squares, the usual sign that what's over it is see-through. */
@Composable
private fun Chequers() {
    val light = Ditto.colors.surfaceHighest
    val dark = Ditto.colors.surfaceLow
    Canvas(Modifier.fillMaxSize().background(dark)) {
        val cell = CHEQUER.toPx()
        for (row in 0..(size.height / cell).toInt()) {
            for (column in 0..(size.width / cell).toInt()) {
                if ((row + column) % 2 == 1) drawRect(light, Offset(column * cell, row * cell), Size(cell, cell))
            }
        }
    }
}

/**
 * [effect]'s picture, small, once it's read (null until then, or when the asset pack hasn't got it). Thumbnails are
 * made from the pack's file and kept for the session; the full picture isn't kept.
 */
@Composable
private fun effectThumbnail(pack: AssetPack, effect: Effects.Effect): ImageBitmap? {
    val image by produceState(thumbnails[effect.id]?.image, effect.id) {
        if (value == null && !thumbnails.containsKey(effect.id)) {
            val made = withContext(thumbnailing) { runCatching { pack.load(effect.path)?.let(::thumbnail) }.getOrNull() }
            thumbnails.put(effect.id, Thumb(made))
            value = made
        }
    }
    return image
}

private class Thumb(val image: ImageBitmap?)

private val thumbnails = ConcurrentMap<String, Thumb>()

@Suppress("MagicNumber") // A few at once: enough to fill a screen quickly without crowding out the card's drawing.
private val thumbnailing = ioDispatcher.limitedParallelism(4)

/** The picture in [bytes] scaled down to [THUMB_PX] on its longer side, smoothly. */
private fun thumbnail(bytes: ByteArray): ImageBitmap? {
    val image = SkiaImage.makeFromEncoded(bytes)
    try {
        val scale = minOf(1f, THUMB_PX.toFloat() / maxOf(image.width, image.height))
        val w = (image.width * scale).roundToInt().coerceAtLeast(1)
        val h = (image.height * scale).roundToInt().coerceAtLeast(1)
        val surface = Surface.makeRasterN32Premul(w, h)
        surface.canvas.drawImageRect(
            image,
            Rect.makeWH(image.width.toFloat(), image.height.toFloat()),
            Rect.makeWH(w.toFloat(), h.toFloat()),
            FilterMipmap(FilterMode.LINEAR, MipmapMode.LINEAR),
            null,
            true,
        )
        return surface.makeImageSnapshot().toComposeImageBitmap()
    } finally {
        image.close()
    }
}

// The groups the picker has any of (no real card prints a border overlay).
private val offeredGroups by lazy { Effects.Group.entries.filter { g -> Effects.offered.any { it.group == g } } }

private val DIALOG = 740.dp
private val EDGE = 24.dp
private val GRID = 396.dp
private const val COLUMNS = 5
private val CHEQUER = 6.dp
private val TILE = RoundedCornerShape(16.dp)
private val PICTURE = RoundedCornerShape(10.dp)
private const val CARD_ASPECT = 745f / 1040f
private const val THUMB_PX = 240
