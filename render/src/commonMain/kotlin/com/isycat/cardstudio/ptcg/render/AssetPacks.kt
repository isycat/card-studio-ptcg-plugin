package com.isycat.cardstudio.ptcg.render

import com.isycat.cardstudio.kit.io.BundledFiles
import com.isycat.cardstudio.kit.io.LocalFile
import com.isycat.cardstudio.kit.io.canonicalPath
import com.isycat.cardstudio.kit.io.isFile
import com.isycat.cardstudio.kit.io.localFile
import com.isycat.cardstudio.kit.io.readBytes

/*
 * The asset pack where there are folders to read it from: from them, and from what the plugin bundles.
 */

/**
 * The pack: our own drawings of the type icons ([TypeIcons]) first, then [folders] (better pictures, then the ripped
 * frames), then what the plugin bundles.
 */
fun AssetPack.Companion.of(vararg folders: LocalFile?): AssetPack = AssetPack(roots(folders.toList()))

/** The roots [of] reads: our type icons, then [folders] in order, then what the plugin bundles. */
fun AssetPack.Companion.roots(folders: List<LocalFile?>): List<AssetPack.Root> {
    val bundled = AssetPack.Root { path -> BundledFiles.read("ptcg/assets/$path") }
    return listOf(TypeIcons) + folders.filterNotNull().map(::folder) + bundled
}

/**
 * A folder of pack files. A PNG may be kept there as lossless WebP under the same name (`basic.webp` for `basic.png`),
 * as the upscaled frames are: it's about half the size.
 */
fun AssetPack.Companion.folder(dir: LocalFile): AssetPack.Root = AssetPack.Root { path ->
    val webp = path.takeIf { it.endsWith(".png") }?.let { it.removeSuffix(".png") + ".webp" }
    val inside = canonicalPath(dir) ?: return@Root null
    listOfNotNull(path, webp).mapNotNull { localFile(dir, it) }
        .firstOrNull { it.isFile && canonicalPath(it)?.startsWith(inside) == true }?.readBytes()
}
