package com.isycat.cardstudio.ptcg.render

import androidx.compose.ui.graphics.ImageBitmap
import com.isycat.cardstudio.kit.text.MarkupToken
import com.isycat.cardstudio.ptcg.model.Markup

/** The picture a markup token stands for, and its width for its height, so text can leave it the right room. */
class InlineIcon(val image: ImageBitmap, val aspect: Float = image.width.toFloat() / image.height)

/** Finds the picture for a token (`[P]`, `[ex]`); null leaves the token as the text it is. */
fun interface InlineIcons {
    fun resolve(token: MarkupToken): InlineIcon?

    companion object {
        /** No icons at all: every token shows as text. */
        val NONE = InlineIcons { null }
    }
}
