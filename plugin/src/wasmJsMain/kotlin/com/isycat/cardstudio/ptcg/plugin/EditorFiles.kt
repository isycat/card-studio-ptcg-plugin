package com.isycat.cardstudio.ptcg.plugin

import com.isycat.cardstudio.kit.io.BundledFiles
import com.isycat.cardstudio.kit.platform.SiteFiles
import com.isycat.cardstudio.kit.platform.pause
import com.isycat.cardstudio.ptcg.editor.SITE_PACK
import com.isycat.cardstudio.ptcg.render.AssetPack
import com.isycat.cardstudio.ptcg.render.CopyrightLine
import com.isycat.cardstudio.ptcg.render.FrameLayerIndex
import com.isycat.cardstudio.ptcg.render.layout.DesignCatalog

/**
 * What the editor reads as it starts, fetched from the web app's site: the plugin's bundled files (its designs, fonts,
 * the Pokédex and effects), listed in the site's `res/index.txt`, and the asset pack's index of library pictures.
 */
internal object EditorFiles {
    private const val OWN = "ptcg/"
    private const val LIBRARY_INDEX = "${OWN}assets/${AssetPack.LIBRARY_INDEX}"
    private var packIndexRead = false

    private var parsed = false

    val ready: Boolean get() = SiteFiles.has(OWN) && packIndexRead && parsed

    /**
     * Fetches what isn't here yet, and parses the designs and frame indexes: the editor's first frame would otherwise do
     * it, on top of laying the editor out. Fails, to be tried again, when the site can't be reached.
     */
    suspend fun load() {
        SiteFiles.load(OWN)
        if (!packIndexRead) {
            // A site without the pack has no index, and the library is empty.
            if (!BundledFiles.has(LIBRARY_INDEX)) {
                SiteFiles.file(SITE_PACK + AssetPack.LIBRARY_INDEX)?.let {
                    BundledFiles.keep(LIBRARY_INDEX, it)
                }
            }
            packIndexRead = true
        }
        if (!parsed) {
            DesignCatalog.load(::pause)
            pause()
            EditorSession.warmUp(DesignCatalog.bundled)
            pause()
            CopyrightLine.load(::pause)
            pause()
            FrameLayerIndex.load(::pause)
            // The editor is laid out next.
            pause()
            parsed = true
        }
    }
}
