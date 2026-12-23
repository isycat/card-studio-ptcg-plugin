package com.isycat.cardstudio.ptcg.ui

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp

/**
 * The tab's icon: a Poké Ball outline in Material's 24dp grid and stroke weight, so it sits among the rail's Material
 * icons. One colour (tinted by the rail like the others).
 */
val PokeBall: ImageVector by lazy {
    ImageVector.Builder(name = "PokeBall", defaultWidth = 24.dp, defaultHeight = 24.dp, viewportWidth = 24f, viewportHeight = 24f).apply {
        // The ball's rim: a ring 2 units thick.
        path(fill = SolidColor(Color.Black), pathFillType = PathFillType.EvenOdd) {
            moveTo(12f, 2f)
            arcTo(10f, 10f, 0f, isMoreThanHalf = true, isPositiveArc = true, x1 = 12f, y1 = 22f)
            arcTo(10f, 10f, 0f, isMoreThanHalf = true, isPositiveArc = true, x1 = 12f, y1 = 2f)
            close()
            moveTo(12f, 4f)
            arcTo(8f, 8f, 0f, isMoreThanHalf = true, isPositiveArc = false, x1 = 12f, y1 = 20f)
            arcTo(8f, 8f, 0f, isMoreThanHalf = true, isPositiveArc = false, x1 = 12f, y1 = 4f)
            close()
        }
        // The band across the middle, broken by the button.
        path(fill = SolidColor(Color.Black)) {
            moveTo(3f, 11f)
            lineTo(8.6f, 11f)
            lineTo(8.6f, 13f)
            lineTo(3f, 13f)
            close()
            moveTo(15.4f, 11f)
            lineTo(21f, 11f)
            lineTo(21f, 13f)
            lineTo(15.4f, 13f)
            close()
        }
        // The button: a ring around a hollow centre.
        path(fill = SolidColor(Color.Black), pathFillType = PathFillType.EvenOdd) {
            moveTo(12f, 8.6f)
            arcTo(3.4f, 3.4f, 0f, isMoreThanHalf = true, isPositiveArc = true, x1 = 12f, y1 = 15.4f)
            arcTo(3.4f, 3.4f, 0f, isMoreThanHalf = true, isPositiveArc = true, x1 = 12f, y1 = 8.6f)
            close()
            moveTo(12f, 10.4f)
            arcTo(1.6f, 1.6f, 0f, isMoreThanHalf = true, isPositiveArc = false, x1 = 12f, y1 = 13.6f)
            arcTo(1.6f, 1.6f, 0f, isMoreThanHalf = true, isPositiveArc = false, x1 = 12f, y1 = 10.4f)
            close()
        }
    }.build()
}
