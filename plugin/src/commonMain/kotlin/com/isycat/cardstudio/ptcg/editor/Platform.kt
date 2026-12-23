package com.isycat.cardstudio.ptcg.editor

import com.isycat.cardstudio.generator.GeneratorHost
import com.isycat.cardstudio.kit.editor.PluginPrefs
import com.isycat.cardstudio.kit.io.LocalFile
import com.isycat.cardstudio.ptcg.render.AssetPack

/**
 * The design pictures for an editor in [host]: on the desktop, better ones first (`assets-hq`), then the original
 * frames (`assets`), in the frames folder the user chose and then the plugin's own folder, then `PTCG_ASSETS`
 * ([FramesFolder.folders]); in the browser, the web app's site's.
 */
expect fun designPictures(prefs: PluginPrefs, host: GeneratorHost): AssetPack

/** Where the design pictures in [folders] are read from, as the desktop reads them ([FramesFolder]). */
expect fun packRoots(folders: List<LocalFile>): List<AssetPack.Root>

/** The folder the `PTCG_ASSETS` environment variable names, for working on the plugin; null when it names none. */
expect fun assetsFromEnvironment(): LocalFile?
