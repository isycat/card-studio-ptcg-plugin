package com.isycat.cardstudio.ptcg.render

import com.isycat.cardstudio.kit.io.fileInside
import com.isycat.cardstudio.ptcg.model.PTCG_FILES
import toolkit.files.FilePath

/*
 * The asset pack where there are folders to read it from: from them, and from what the plugin bundles.
 */

/**
 * The pack: our own drawings of the type icons ([TypeIcons]) first, then [folders] (better pictures, then the ripped
 * frames), then what the plugin bundles.
 */
fun AssetPack.Companion.of(vararg folders: FilePath?): AssetPack = AssetPack(roots(folders.toList()))

/** The roots [of] reads: our type icons, then [folders] in order, then what the plugin bundles. */
fun AssetPack.Companion.roots(folders: List<FilePath?>): List<AssetPack.Root> {
    val bundled = AssetPack.Root { path -> PTCG_FILES.read("ptcg/assets/$path") }
    return listOf(TypeIcons) + folders.filterNotNull().map(::folder) + bundled
}

/**
 * A folder of pack files. A PNG may be kept there as lossless WebP under the same name (`basic.webp` for `basic.png`),
 * as the upscaled frames are: it's about half the size.
 */
fun AssetPack.Companion.folder(dir: FilePath): AssetPack.Root = AssetPack.Root { path ->
    val webp = path.takeIf { it.endsWith(".png") }?.let { it.removeSuffix(".png") + ".webp" }
    listOfNotNull(path, webp).firstNotNullOfOrNull { fileInside(dir, it) }
}
