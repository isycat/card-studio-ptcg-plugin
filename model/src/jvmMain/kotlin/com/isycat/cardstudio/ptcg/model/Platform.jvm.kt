package com.isycat.cardstudio.ptcg.model

import java.net.URI
import java.text.Normalizer
import java.util.Base64

internal actual fun decomposed(text: String): String = Normalizer.normalize(text, Normalizer.Form.NFD)

internal actual fun decodeBase64(text: String): ByteArray? = runCatching { Base64.getDecoder().decode(text) }.getOrNull()

actual fun webHostAndPath(address: String): Pair<String?, String?>? = runCatching { URI(address) }.getOrNull()?.let { it.host to it.path }
