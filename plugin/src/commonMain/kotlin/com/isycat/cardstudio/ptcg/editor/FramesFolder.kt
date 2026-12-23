package com.isycat.cardstudio.ptcg.editor

import com.isycat.cardstudio.kit.editor.PluginPrefs
import com.isycat.cardstudio.kit.io.LocalFile
import com.isycat.cardstudio.kit.io.isDirectory
import com.isycat.cardstudio.kit.io.localFile
import com.isycat.cardstudio.ptcg.render.AssetPack

/**
 * The folder the card frames are kept in: `assets` holds the original frames and `assets-hq` better ones, read first.
 * It's the folder chosen with Frames folder… ([framesDir]), else the plugin's own.
 */
object FramesFolder {
    const val FRAMES = "assets"
    const val HQ_FRAMES = "assets-hq"

    /**
     * The folders the design pictures are read from, first first: [chosen]'s, then [configDir]'s, then a folder
     * `PTCG_ASSETS` names, for working on the plugin.
     */
    fun folders(chosen: LocalFile?, configDir: LocalFile?): List<LocalFile> =
        listOfNotNull(chosen, configDir).distinct().flatMap { listOfNotNull(localFile(it, HQ_FRAMES), localFile(it, FRAMES)) } +
            listOfNotNull(assetsFromEnvironment())

    /** Whether [dir] is a frames folder: it has `assets`, `assets-hq` or both. */
    fun holdsFrames(dir: LocalFile): Boolean =
        listOf(HQ_FRAMES, FRAMES).any { localFile(dir, "$it/${AssetPack.CDN_HOST}")?.isDirectory == true }
}

/** The folder the card frames are kept in, chosen with Frames folder…; unset, they're in the plugin's own. */
var PluginPrefs.framesDir: LocalFile?
    get() = folder("frames")
    set(value) = setFolder("frames", value)
