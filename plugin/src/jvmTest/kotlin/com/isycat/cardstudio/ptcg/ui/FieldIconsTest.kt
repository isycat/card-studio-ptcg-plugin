package com.isycat.cardstudio.ptcg.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.runSkikoComposeUiTest
import com.isycat.cardstudio.kit.pictures.PictureFile
import com.isycat.cardstudio.ptcg.model.Design
import com.isycat.cardstudio.ptcg.model.EnergyType
import com.isycat.cardstudio.ptcg.model.PtcgCard
import com.isycat.cardstudio.ptcg.render.AssetPack
import com.isycat.cardstudio.ptcg.render.TypeIcons
import com.isycat.cardstudio.ptcg.render.layout.DesignCatalog
import org.jetbrains.skia.EncodedImageFormat
import org.jetbrains.skia.Image
import org.jetbrains.skia.Surface
import java.util.concurrent.ConcurrentLinkedQueue
import java.util.concurrent.atomic.AtomicInteger
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/** The type symbols in the pickers and text fields: the design's own, however late they arrive, and never letters. */
@OptIn(ExperimentalTestApi::class)
class FieldIconsTest {
    @Test
    fun `the type icons are drawn one a frame and never through a picture file`() = runSkikoComposeUiTest {
        val drawn = AtomicInteger()
        val encoded = AtomicInteger()
        val pack = AssetPack(
            listOf(
                object : AssetPack.Root {
                    override fun read(path: String): ByteArray? = TypeIcons.read(path)?.also { encoded.incrementAndGet() }

                    override fun picture(path: String): Image? = TypeIcons.picture(path)?.also { drawn.incrementAndGet() }
                },
            ),
        )
        val catalog = DesignCatalog.bundled
        val era = catalog.eras.first { "scarlet" in it }
        val card = PtcgCard(design = catalog.normalise(Design(era = era, type = "psychic", subtype = "basic")))
        var icons = FieldIcons.DRAWN
        mainClock.autoAdvance = false
        setContent { icons = FieldIcons.remember(card, pack) }
        var frames = 0
        while (icons == FieldIcons.DRAWN && frames < MOST_FRAMES) {
            val before = drawn.get()
            mainClock.advanceTimeByFrame()
            Thread.sleep(FRAME_MS)
            frames++
            assertTrue(drawn.get() - before <= 1, "${drawn.get() - before} icons drawn in frame $frames")
        }
        assertEquals(EnergyType.entries.size, drawn.get())
        assertEquals(0, encoded.get())
    }

    @Test
    fun `an era's type pictures show once they're fetched, and the next era's after them`() = runSkikoComposeUiTest {
        val remote = LateRemote()
        val pack = AssetPack(listOf(TypeIcons), remote)
        var card by mutableStateOf(card("sword-and-shield"))
        var icons = FieldIcons.DRAWN
        setContent { icons = FieldIcons.remember(card, pack) }
        for (era in listOf("sword-and-shield", "sun-and-moon")) {
            card = card(era)
            waitUntil(timeoutMillis = WAIT_MS) { remote.asked.size == EnergyType.entries.size }
            waitForIdle()
            assertTrue(EnergyType.entries.none { icons.width(it) == LateRemote.WIDTH + remote.answered }, "$era's shown early")
            val width = remote.answer()
            waitUntil(timeoutMillis = WAIT_MS) { EnergyType.entries.all { icons.width(it) == width } }
        }
    }

    @Test
    fun `without pictures every type of every era shows its symbol`() = runSkikoComposeUiTest {
        val pack = AssetPack(emptyList())
        var card by mutableStateOf(card(DesignCatalog.bundled.eras.first()))
        var icons = FieldIcons.DRAWN
        setContent { icons = FieldIcons.remember(card, pack) }
        for (era in DesignCatalog.bundled.eras) {
            card = card(era)
            waitForIdle()
            for (type in EnergyType.entries) {
                val shown = icons.type(type).image
                val symbol = assertNotNull(TypeIcons.draw("scarletAndViolet", type.slug, shown.width)).toComposeImageBitmap()
                assertContentEquals(symbol.toPixelMap().buffer, shown.toPixelMap().buffer, "$era ${type.slug}")
            }
        }
    }

    private fun card(era: String) =
        PtcgCard(design = DesignCatalog.bundled.normalise(Design(era = era, type = "psychic", subtype = "basic")))

    private fun FieldIcons.width(type: EnergyType): Int = type(type).image.width

    /** A site that answers when told to, each time with pictures of another width. */
    private class LateRemote : AssetPack.Remote {
        val asked = ConcurrentLinkedQueue<(PictureFile?) -> Unit>()
        var answered = 0
            private set

        override fun fetch(path: String, arrived: (PictureFile?) -> Unit) {
            asked += arrived
        }

        /** Answers everything asked for, and tells the pictures' width. */
        fun answer(): Int {
            val width = WIDTH + answered++
            val png = Surface.makeRasterN32Premul(width, width).makeImageSnapshot().encodeToData(EncodedImageFormat.PNG)!!.bytes
            while (true) (asked.poll() ?: break)(PictureFile(png))
            return width
        }

        companion object {
            const val WIDTH = 40
        }
    }

    private companion object {
        const val WAIT_MS = 10_000L
        const val MOST_FRAMES = 200
        const val FRAME_MS = 16L
    }
}
