package com.isycat.cardstudio.ptcg.model

/** [text] decomposed (Unicode's NFD), so its accents are marks of their own that can be taken off. */
internal expect fun decomposed(text: String): String

/** What the base64 [text] decodes to, or null when it isn't base64. */
internal expect fun decodeBase64(text: String): ByteArray?

/**
 * The host and the path (decoded: `%20` is a space) of the web address [address], either null when it has none, or null
 * altogether when [address] isn't an address at all.
 */
expect fun webHostAndPath(address: String): Pair<String?, String?>?
