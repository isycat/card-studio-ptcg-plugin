package com.isycat.cardstudio.ptcg.plugin

import androidx.compose.runtime.Composable
import com.isycat.cardstudio.kit.ui.WhenLoaded

@Composable
internal actual fun WhenEditorReady(content: @Composable () -> Unit) =
    WhenLoaded("the card designs", EditorFiles, EditorFiles.ready, EditorFiles::load, content)
