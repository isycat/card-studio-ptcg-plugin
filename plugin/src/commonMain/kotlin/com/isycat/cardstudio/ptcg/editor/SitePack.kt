package com.isycat.cardstudio.ptcg.editor

import com.isycat.cardstudio.kit.pictures.PictureFile
import com.isycat.cardstudio.kit.pictures.sitePicture
import com.isycat.cardstudio.ptcg.render.AssetPack
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * The asset pack from where the web app's packs are, for the browser. A PNG may be there as lossless WebP under the same
 * name (`basic.webp` for `basic.png`), as the upscaled frames are, which is asked for first.
 */
internal object SitePack : AssetPack.Remote {
    private const val PACK = "ptcg"
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    override fun fetch(path: String, arrived: (PictureFile?) -> Unit) {
        scope.launch {
            val webp = path.takeIf { it.endsWith(".png") }?.let { it.removeSuffix(".png") + ".webp" }
            arrived(listOfNotNull(webp, path).firstNotNullOfOrNull { sitePicture(PACK, it) })
        }
    }
}
