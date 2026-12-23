package com.isycat.cardstudio.ptcg.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.isycat.cardstudio.kit.platform.ConcurrentMap
import com.isycat.cardstudio.kit.platform.ioDispatcher
import com.isycat.cardstudio.kit.platform.set
import com.isycat.cardstudio.kit.ui.EditorDialog
import com.isycat.cardstudio.kit.ui.Hint
import com.isycat.cardstudio.kit.ui.Hover
import com.isycat.cardstudio.kit.ui.PanelField
import com.isycat.cardstudio.kit.ui.Segmented
import com.isycat.cardstudio.ptcg.editor.ArtStore
import com.isycat.cardstudio.ptcg.model.Effects
import kotlinx.coroutines.withContext
import org.jetbrains.skia.FilterMipmap
import org.jetbrains.skia.FilterMode
import org.jetbrains.skia.MipmapMode
import org.jetbrains.skia.Rect
import org.jetbrains.skia.Surface
import kotlin.math.roundToInt
import org.jetbrains.skia.Image as SkiaImage

/**
 * The overlays real cards print ([Effects.offered]), to put one on the card: a grid of them on a see-through backdrop,
 * narrowed by a search and a group (effects, foils). Clicking one, or Enter for the first shown, calls [onPick].
 */
@Composable
fun EffectsDialog(art: ArtStore, onPick: (Effects.Effect) -> Unit, onDismiss: () -> Unit) {
    var query by rememberSaveable { mutableStateOf("") }
    var group by rememberSaveable { mutableStateOf<Effects.Group?>(null) }
    val words = query.trim().lowercase().split(Regex("\\s+")).filter { it.isNotEmpty() }
    val shown = remember(words, group) {
        Effects.offered.filter { e ->
            (group == null || e.group == group) && words.all { w -> e.name.lowercase().contains(w) || e.author.lowercase().contains(w) }
        }
    }
    EditorDialog("Add an effect", onDismiss = onDismiss, width = DIALOG_WIDTH) {
        val search = remember { FocusRequester() }
        LaunchedEffect(Unit) { search.requestFocus() }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            PanelField(
                query,
                { query = it },
                Modifier.weight(1f).focusRequester(search),
                placeholder = "Search by name or maker",
                onSubmit = { shown.firstOrNull()?.let(onPick) },
                trailing = { Icon(Icons.Outlined.Search, null, Modifier.size(18.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant) },
            )
            Segmented(
                listOf<Pair<Effects.Group?, String>>(null to "All") + offeredGroups.map { it to it.title },
                selected = group,
                onSelect = { group = it },
                modifier = Modifier.width(SEGMENTS_WIDTH),
            )
        }
        Spacer(Modifier.height(12.dp))
        val grid = rememberLazyGridState()
        LaunchedEffect(words, group) { grid.scrollToItem(0) }
        Box(Modifier.fillMaxWidth().height(GRID_HEIGHT)) {
            if (shown.isEmpty()) {
                Hint("No effects match.", Modifier.align(Alignment.Center))
            } else {
                LazyVerticalGrid(
                    columns = GridCells.Adaptive(TILE_WIDTH),
                    state = grid,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    contentPadding = PaddingValues(bottom = 4.dp),
                ) {
                    items(shown, key = { it.id }) { effect -> EffectTile(art, effect) { onPick(effect) } }
                }
            }
        }
        Spacer(Modifier.height(12.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Hint(
                "${shown.size} of ${Effects.offered.size}. " +
                    "Each goes on as a picture you can move, resize and recolour.",
                Modifier.weight(1f),
            )
            Spacer(Modifier.width(12.dp))
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    }
}

/** One effect: its picture over a checkerboard in the card's shape, and its name. */
@Composable
private fun EffectTile(art: ArtStore, effect: Effects.Effect, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val interaction = remember { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()
    val credit = effect.author.takeIf { it.isNotBlank() }?.let { ", by $it" }.orEmpty()
    Hover("${effect.name}$credit") {
        Column(
            Modifier
                .clip(TileShape)
                .hoverable(interaction)
                .pointerHoverIcon(PointerIcon.Hand)
                .clickable(onClick = onClick),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(
                Modifier
                    .fillMaxWidth()
                    .aspectRatio(CARD_ASPECT)
                    .clip(TileShape)
                    .border(if (hovered) 2.dp else 1.dp, if (hovered) colors.primary else colors.outlineVariant, TileShape),
                contentAlignment = Alignment.Center,
            ) {
                Checkerboard()
                val thumb = effectThumbnail(art, effect)
                if (thumb != null) {
                    Image(thumb, effect.name, Modifier.fillMaxSize().padding(2.dp), contentScale = ContentScale.Fit)
                } else {
                    Icon(Icons.Outlined.Image, null, Modifier.size(24.dp), tint = colors.onSurfaceVariant)
                }
            }
            Text(
                effect.name,
                Modifier.padding(top = 4.dp, start = 2.dp, end = 2.dp),
                style = MaterialTheme.typography.bodySmall,
                color = if (hovered) colors.primary else colors.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/** Two greys in squares, the usual sign that what's over it is see-through. */
@Composable
private fun Checkerboard() {
    val light = MaterialTheme.colorScheme.surfaceContainerHighest
    val dark = MaterialTheme.colorScheme.surfaceVariant
    Canvas(Modifier.fillMaxSize().background(light)) {
        val cell = CHECKER.toPx()
        val cols = (size.width / cell).toInt() + 1
        val rows = (size.height / cell).toInt() + 1
        for (r in 0 until rows) {
            for (c in 0 until cols) {
                if ((r + c) % 2 == 1) drawRect(dark, Offset(c * cell, r * cell), Size(cell, cell))
            }
        }
    }
}

/**
 * [effect]'s picture, small, once it's read (null until then, or when the asset pack hasn't got it). Thumbnails are
 * made from the pack's file and kept for the session; the full picture isn't kept.
 */
@Composable
private fun effectThumbnail(art: ArtStore, effect: Effects.Effect): ImageBitmap? {
    val image by produceState(thumbnails[effect.id]?.image, effect.id) {
        if (value == null && !thumbnails.containsKey(effect.id)) {
            val made = withContext(thumbnailing) { runCatching { art.pack.load(effect.path)?.let(::thumbnail) }.getOrNull() }
            thumbnails[effect.id] = Thumb(made)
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

private val DIALOG_WIDTH = 820.dp
private val SEGMENTS_WIDTH = 260.dp
private val GRID_HEIGHT = 470.dp
private val TILE_WIDTH = 104.dp
private val CHECKER = 6.dp
private val TileShape = RoundedCornerShape(6.dp)
private const val CARD_ASPECT = 745f / 1040f
private const val THUMB_PX = 240
