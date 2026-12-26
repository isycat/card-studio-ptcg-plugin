package com.isycat.cardstudio.ptcg.render

import androidx.compose.ui.InternalComposeUiApi
import androidx.compose.ui.platform.registerSkikoComposeImplementation
import kotlin.experimental.ExperimentalNativeApi

@OptIn(InternalComposeUiApi::class)
internal actual fun useComposeGraphics() = registerSkikoComposeImplementation()

@OptIn(ExperimentalNativeApi::class)
internal actual val runsOnLinux: Boolean = Platform.osFamily == OsFamily.LINUX
