package com.isycat.cardstudio.ptcg.editor

import com.isycat.cardstudio.generator.GeneratorHost
import com.isycat.cardstudio.kit.editor.PluginPrefs
import com.isycat.cardstudio.kit.io.BundledFiles
import com.isycat.cardstudio.kit.io.LocalFile
import com.isycat.cardstudio.kit.pictures.PictureFile
import com.isycat.cardstudio.kit.platform.SiteFiles
import com.isycat.cardstudio.ptcg.render.AssetPack
import com.isycat.cardstudio.ptcg.render.TypeIcons
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/** Where the web app's site keeps the asset pack's files, under the paths the pack has them by. */
const val SITE_PACK = "assets/ptcg/"

/**
 * The pack's files the web app's site has: fetched when first asked for, and asked again while the site can't be
 * reached (its server restarting), so a frame isn't missing for good. A PNG may be there as lossless WebP under the same
 * name (`basic.webp` for `basic.png`), as the upscaled frames are, which is asked for first.
 */
object SitePack : AssetPack.Remote {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    override fun fetch(path: String, arrived: (PictureFile?) -> Unit) {
        scope.launch {
            val webp = path.takeIf { it.endsWith(".png") }?.let { it.removeSuffix(".png") + ".webp" }
            arrived(listOfNotNull(webp, path).firstNotNullOfOrNull { SiteFiles.pictureWhenReachable(SITE_PACK + it) })
        }
    }
}

/** What the plugin bundles (the strike marks) and the pack's index, fetched before the editor started. */
private val bundled = AssetPack.Root { path -> BundledFiles.read("ptcg/assets/$path") }

actual fun designPictures(prefs: PluginPrefs, host: GeneratorHost): AssetPack = AssetPack(listOf(TypeIcons, bundled), SitePack)

actual fun packRoots(folders: List<LocalFile>): List<AssetPack.Root> = listOf(TypeIcons, bundled)

actual fun assetsFromEnvironment(): LocalFile? = null
