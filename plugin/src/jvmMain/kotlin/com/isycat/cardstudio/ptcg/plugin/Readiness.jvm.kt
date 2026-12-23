package com.isycat.cardstudio.ptcg.plugin

import androidx.compose.runtime.Composable
import com.isycat.cardstudio.kit.ui.WhenBundledFilesReady

@Composable
internal actual fun WhenEditorReady(content: @Composable () -> Unit) = WhenBundledFilesReady("ptcg/", content)
