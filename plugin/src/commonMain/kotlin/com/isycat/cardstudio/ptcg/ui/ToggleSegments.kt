package com.isycat.cardstudio.ptcg.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.isycat.cardstudio.kit.ui.ControlHeight
import com.isycat.cardstudio.kit.ui.ControlShape

/** Like the kit's `Segmented`, but each segment is on or off by itself; the ones that are on are filled. */
@Composable
fun <T> ToggleSegments(options: List<Pair<T, String>>, on: Set<T>, onToggle: (T, Boolean) -> Unit, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    Row(
        modifier
            .fillMaxWidth()
            .height(ControlHeight)
            .clip(ControlShape)
            .border(1.dp, colors.outline, ControlShape),
    ) {
        options.forEachIndexed { index, (option, label) ->
            if (index > 0) Box(Modifier.width(1.dp).fillMaxHeight().background(colors.outline))
            val chosen = option in on
            Box(
                Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .background(if (chosen) colors.secondaryContainer else Color.Transparent)
                    .toggleable(value = chosen, role = Role.Checkbox, onValueChange = { onToggle(option, it) })
                    .padding(horizontal = 6.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    label,
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (chosen) colors.onSecondaryContainer else colors.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}
