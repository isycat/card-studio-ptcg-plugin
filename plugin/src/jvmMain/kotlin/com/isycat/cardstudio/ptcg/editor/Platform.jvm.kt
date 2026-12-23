package com.isycat.cardstudio.ptcg.editor

import com.isycat.cardstudio.generator.GeneratorHost
import com.isycat.cardstudio.kit.editor.PluginPrefs
import com.isycat.cardstudio.kit.io.LocalFile
import com.isycat.cardstudio.ptcg.render.AssetPack
import com.isycat.cardstudio.ptcg.render.roots
import kotlinx.coroutines.CoroutineDispatcher
import java.io.File

actual fun designPictures(prefs: PluginPrefs, host: GeneratorHost): AssetPack =
    AssetPack(AssetPack.roots(FramesFolder.folders(prefs.framesDir, host.configDir)))

actual fun packRoots(folders: List<LocalFile>): List<AssetPack.Root> = AssetPack.roots(folders)

actual fun assetsFromEnvironment(): LocalFile? = System.getenv("PTCG_ASSETS")?.let(::File)
