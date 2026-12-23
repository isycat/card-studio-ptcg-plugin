package com.isycat.cardstudio.ptcg.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.unit.dp
import com.isycat.cardstudio.kit.ui.ControlIconSize
import com.isycat.cardstudio.kit.ui.PickOption
import com.isycat.cardstudio.ptcg.model.EraDefaults
import com.isycat.cardstudio.ptcg.model.RaritySymbols
import com.isycat.cardstudio.ptcg.plugin.EditorSession
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * The rarity marks a card of [era] can print, each with its picture: the era's own, none, and every symbol real cards of
 * the era print ([RaritySymbols]), by name. The card's own picture is offered apart.
 */
internal fun rarityMarks(session: EditorSession, era: String): List<PickOption<String?>> {
    val own = EraDefaults.of(era).raritySymbol
    val ownIcon = when (own) {
        "none" -> NO_MARK
        EraDefaults.ERA_PICTURE -> RaritySymbols.of(era).firstOrNull()?.let { markIcon(session, it.value) } ?: NO_MARK
        else -> markIcon(session, own)
    }
    return listOf(PickOption<String?>(null, "The era's own", icon = ownIcon), PickOption<String?>("none", "None", icon = NO_MARK)) +
        RaritySymbols.of(era).map { PickOption(it.value, it.name, icon = markIcon(session, it.value)) }
}

/** A rarity mark's name: a symbol's own ([RaritySymbols.named]), else its picture file's. */
internal fun rarityMarkName(value: String): String = RaritySymbols.named(value)?.name ?: pictureName(value)

/** A rarity mark's picture: the shape the designs draw for the three plain ones, else the picture itself. */
internal fun markIcon(session: EditorSession, value: String): @Composable () -> Unit = when (value) {
    RaritySymbols.COMMON.value, RaritySymbols.UNCOMMON.value, RaritySymbols.RARE.value -> {
        { MarkShape(value) }
    }
    else -> {
        { Thumbnail(session, value, ControlIconSize) }
    }
}

// The plain marks' shapes, as the designs draw them: a circle, a diamond, a star.
@Composable
private fun MarkShape(shape: String) {
    val colour = MaterialTheme.colorScheme.onSurface
    Canvas(Modifier.size(SHAPE)) {
        val r = size.minDimension / 2
        val c = Offset(size.width / 2, size.height / 2)
        when (shape) {
            RaritySymbols.COMMON.value -> drawCircle(colour, r * CIRCLE, c)
            RaritySymbols.UNCOMMON.value -> drawPath(
                polygon(c, listOf(0.0 to r, 90.0 to r * DIAMOND, 180.0 to r, 270.0 to r * DIAMOND)),
                colour,
            )
            else -> drawPath(
                polygon(
                    c,
                    (0 until STAR_POINTS * 2).map { i ->
                        i * 180.0 / STAR_POINTS to
                            if (i % 2 == 0) r else r * STAR_INNER
                    },
                ),
                colour,
            )
        }
    }
}

// The polygon through [corners] (each an angle in degrees from straight up, clockwise, and a distance from [c]).
private fun polygon(c: Offset, corners: List<Pair<Double, Float>>): Path = Path().apply {
    corners.forEachIndexed { i, (degrees, distance) ->
        val a = degrees * PI / 180
        val x = c.x + distance * sin(a).toFloat()
        val y = c.y - distance * cos(a).toFloat()
        if (i == 0) moveTo(x, y) else lineTo(x, y)
    }
    close()
}

// No mark: an empty square, so the list's names line up.
private val NO_MARK: @Composable () -> Unit = { Box(Modifier.size(SHAPE)) }

private val SHAPE = 16.dp
private const val CIRCLE = 0.7f
private const val DIAMOND = 0.6f
private const val STAR_POINTS = 5
private const val STAR_INNER = 0.42f
