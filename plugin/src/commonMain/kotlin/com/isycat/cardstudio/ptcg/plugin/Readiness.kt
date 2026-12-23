package com.isycat.cardstudio.ptcg.plugin

import androidx.compose.runtime.Composable

/**
 * Shows [content] once what the editor reads as it starts is ready: at once on the desktop, where it's in the plugin's
 * jar; in the browser, once it's been fetched from the site, with a sign of it loading until then.
 */
@Composable
internal expect fun WhenEditorReady(content: @Composable () -> Unit)
