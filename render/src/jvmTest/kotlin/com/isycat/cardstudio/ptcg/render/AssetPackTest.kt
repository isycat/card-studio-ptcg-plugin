package com.isycat.cardstudio.ptcg.render

import java.io.File
import kotlin.io.path.createTempDirectory
import kotlin.random.Random
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.test.assertTrue
import org.jetbrains.skia.ColorAlphaType
import org.jetbrains.skia.ColorType
import org.jetbrains.skia.EncodedImageFormat
import org.jetbrains.skia.Image
import org.jetbrains.skia.ImageInfo
import toolkit.files.FilePath

class AssetPackTest {
    private val dir = createTempDirectory("pack").toFile()

    @AfterTest
    fun cleanUp() {
        dir.deleteRecursively()
    }

    private fun File.put(path: String, text: String) = File(this, path).apply { parentFile.mkdirs() }.writeText(text)

    @Test
    fun `a folder serves a PNG's lossless WebP by the PNG's name, and nothing outside it`() {
        val hq = File(dir, "assets-hq")
        hq.put("a/frame.webp", "webp")
        hq.put("a/both.png", "png")
        hq.put("a/both.webp", "webp")
        dir.put("secret.png", "secret")
        val root = AssetPack.folder(FilePath.of(hq.path))
        assertEquals("webp", root.read("a/frame.png")?.decodeToString())
        assertEquals("png", root.read("a/both.png")?.decodeToString())
        assertNull(root.read("a/missing.png"))
        assertNull(root.read("../secret.png"))
    }

    @Test
    fun `a pack can be pointed at other folders`() {
        val one = FilePath.of(File(dir, "one").apply { put("x.png", "one") }.path)
        val two = FilePath.of(File(dir, "two").apply { put("x.png", "two") }.path)
        val pack = AssetPack.of(one)
        assertEquals("one", pack.read("x.png")?.decodeToString())
        pack.use(AssetPack.roots(listOf(two, one)))
        assertEquals("two", pack.read("x.png")?.decodeToString())
    }

    @Test
    fun `pictures are read and decoded once, and drawn from their pixels, round after round`() {
        // Counts, not timings: a timing limit depends on the machine the test runs on.
        val random = Random(1)
        val pixels = ByteArray(BIG_W * BIG_H * 4) { i -> if (i % 4 == 3) -1 else random.nextInt(256).toByte() }
        val info = ImageInfo(BIG_W, BIG_H, ColorType.RGBA_8888, ColorAlphaType.UNPREMUL)
        val png = Image.makeRaster(info, pixels, BIG_W * 4).encodeToData(EncodedImageFormat.PNG)!!.bytes
        val paths = (1..LAYERS).map { "layers/$it.png" }
        val reads = mutableMapOf<String, Int>()
        val pack = AssetPack(
            listOf(
                AssetPack.Root { path ->
                    png.takeIf { path in paths }?.also { reads[path] = (reads[path] ?: 0) + 1 }
                },
            ),
        )
        val first = paths.associateWith { pack.image("pack:$it")!! }
        for ((path, image) in first) {
            // Decoded pixels in memory: an image drawn from its encoded file has none, and Skia decodes it again
            // whenever its own cache lets it go.
            assertTrue(image.peekPixels() != null, "$path is not decoded")
            assertEquals(BIG_W, image.width)
            assertEquals(BIG_H, image.height)
        }
        repeat(ROUNDS) { round ->
            for (path in paths) {
                assertSame(first.getValue(path), pack.image("pack:$path"), "round ${round + 2}, $path decoded again")
            }
        }
        assertEquals(paths.associateWith { 1 }, reads.toMap(), "reads per picture")
        assertTrue(pack.cachedBytes <= AssetPack.CACHE_BYTES, "${pack.cachedBytes} bytes kept")

        // A pack that may keep less lets the oldest go, and keeps no more than it may.
        val small = AssetPack(listOf(AssetPack.Root { path -> png.takeIf { path in paths } }), cacheBytes = 2L * BIG_W * BIG_H * 4)
        paths.forEach { assertTrue(small.image("pack:$it") != null) }
        assertEquals(2L * BIG_W * BIG_H * 4, small.cachedBytes)
    }

    private companion object {
        const val BIG_W = 2980
        const val BIG_H = 4160
        const val LAYERS = 6
        const val ROUNDS = 3
    }
}
