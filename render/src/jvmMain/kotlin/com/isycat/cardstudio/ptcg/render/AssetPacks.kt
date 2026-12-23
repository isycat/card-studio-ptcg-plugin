package com.isycat.cardstudio.ptcg.render

import com.isycat.cardstudio.kit.io.BundledFiles
import java.io.File

/*
 * The asset pack on the desktop: read from folders of pack files and from what the plugin bundles.
 */

/**
 * The pack: our own drawings of the type icons ([TypeIcons]) first, then [folders] (better pictures, then the ripped
 * frames), then what the plugin bundles.
 */
fun AssetPack.Companion.of(vararg folders: File?): AssetPack = AssetPack(roots(folders.toList()))

/** The roots [of] reads: our type icons, then [folders] in order, then what the plugin bundles. */
fun AssetPack.Companion.roots(folders: List<File?>): List<AssetPack.Root> {
    val bundled = AssetPack.Root { path -> BundledFiles.read("ptcg/assets/$path") }
    return listOf(TypeIcons) + folders.filterNotNull().map(::folder) + bundled
}

/**
 * A folder of pack files. A PNG may be kept there as lossless WebP under the same name (`basic.webp` for `basic.png`),
 * as the upscaled frames are: it's about half the size.
 */
fun AssetPack.Companion.folder(dir: File): AssetPack.Root = AssetPack.Root { path ->
    val webp = path.takeIf { it.endsWith(".png") }?.let { it.removeSuffix(".png") + ".webp" }
    listOfNotNull(path, webp).map { File(dir, it) }
        .firstOrNull { it.isFile && it.canonicalPath.startsWith(dir.canonicalPath) }?.readBytes()
}
