package com.isycat.cardstudio.ptcg.render

import androidx.compose.ui.InternalComposeUiApi
import androidx.compose.ui.platform.registerSkikoComposeImplementation

@OptIn(InternalComposeUiApi::class)
internal actual fun useComposeGraphics() = registerSkikoComposeImplementation()

internal actual val runsOnLinux: Boolean = false
