package com.isycat.cardstudio.ptcg.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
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
import com.isycat.compose.ditto.Pick
import com.isycat.compose.ditto.PickerGrid
import kotlinx.coroutines.withContext
import org.jetbrains.skia.FilterMipmap
import org.jetbrains.skia.FilterMode
import org.jetbrains.skia.MipmapMode
import org.jetbrains.skia.Rect
import org.jetbrains.skia.Surface
import kotlin.math.roundToInt
import org.jetbrains.skia.Image as SkiaImage

/**
 * The overlays real cards print ([Effects.offered]), to put one on the card: a grid of their pictures, narrowed by a search
 * (by name or maker) and a group (effects, foils). A press on one, or Enter for the lit one, calls [onPick].
 */
@Composable
internal fun EffectsDialog(pack: AssetPack, onPick: (Effects.Effect) -> Unit, onClose: () -> Unit) {
    var group by rememberSaveable { mutableStateOf<Effects.Group?>(null) }
    val shown = remember(group) {
        Effects.offered.filter { group == null || it.group == group }.map { effect ->
            val credit = effect.author.takeIf { it.isNotBlank() }?.let { "by $it" }.orEmpty()
            Pick(effect, effect.name, credit) { EffectPicture(pack, effect) }
        }
    }
    DialogFrame("Add an effect", onClose, Modifier.width(DIALOG), closes = true, foot = { Foot(shown.size, onClose) }) {
        Column(Modifier.padding(horizontal = EDGE), Arrangement.spacedBy(8.dp)) {
            ButtonGroup(listOf(Choice<Effects.Group?>(null, "All")) + offeredGroups.map { Choice(it, it.title) }, group, { group = it })
            PickerGrid(shown, null, onPick, "Search by name or maker", columns = COLUMNS, height = GRID, onEscape = { false })
        }
    }
}

@Composable
private fun Foot(shown: Int, onClose: () -> Unit) = Row(verticalAlignment = Alignment.CenterVertically) {
    Hint("$shown of ${Effects.offered.size}. Each goes on as a picture you can move, resize and recolour.", Modifier.weight(1f))
    Button("Cancel", onClose)
}

@Composable
private fun EffectPicture(pack: AssetPack, effect: Effects.Effect) {
    effectThumbnail(pack, effect)?.let { Image(it, null, contentScale = ContentScale.Fit) }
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
private const val THUMB_PX = 240
