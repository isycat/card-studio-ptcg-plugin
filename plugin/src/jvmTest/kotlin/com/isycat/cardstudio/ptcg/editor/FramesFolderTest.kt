package com.isycat.cardstudio.ptcg.editor

import com.isycat.cardstudio.kit.editor.PluginPrefs
import com.isycat.cardstudio.ptcg.render.AssetPack
import java.io.File
import kotlin.io.path.createTempDirectory
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class FramesFolderTest {
    private val dir = createTempDirectory("frames").toFile()

    @AfterTest
    fun cleanUp() {
        dir.deleteRecursively()
    }

    @Test
    fun `frames come from the chosen folder, then the plugin's own, the upscaled ones first`() {
        val config = File(dir, "config").apply { mkdirs() }
        val repo = File(dir, "repo").apply { mkdirs() }
        // PTCG_ASSETS, when it's set, comes after these.
        assertEquals(listOf(File(config, "assets-hq"), File(config, "assets")), FramesFolder.folders(null, config).take(2))
        val chosen = listOf(File(repo, "assets-hq"), File(repo, "assets"), File(config, "assets-hq"), File(config, "assets"))
        assertEquals(chosen, FramesFolder.folders(repo, config).take(4))
        assertEquals(2, FramesFolder.folders(config, config).count { it.parentFile == config }, "The plugin's own folder is read once")
    }

    @Test
    fun `the chosen folder is kept, and only a folder of frames is one`() {
        val repo = File(dir, "repo").apply { mkdirs() }
        val file = File(dir, PluginPrefs.FILE_NAME)
        PluginPrefs(file).framesDir = repo
        assertEquals(repo.absoluteFile, PluginPrefs(file).framesDir)

        assertFalse(FramesFolder.holdsFrames(repo))
        File(repo, "assets-hq/${AssetPack.CDN_HOST}").mkdirs()
        assertTrue(FramesFolder.holdsFrames(repo))
    }
}
