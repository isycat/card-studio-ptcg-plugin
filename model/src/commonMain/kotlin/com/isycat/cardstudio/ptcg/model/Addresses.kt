package com.isycat.cardstudio.ptcg.model

import kotlin.io.encoding.Base64

private val base64 = Base64.withPadding(Base64.PaddingOption.PRESENT_OPTIONAL)

/** What the base64 [text] decodes to, or null when it isn't base64. */
internal fun decodeBase64(text: String): ByteArray? = runCatching { base64.decode(text) }.getOrNull()

// Characters an address (RFC 3986) can't have unless they're written as %XX.
private const val NOT_IN_ADDRESSES = " \"<>\\^`{|}"

private val ADDRESS = Regex("""^[A-Za-z][A-Za-z0-9+.-]*://([^/?#]*)([^?#]*)""")

/**
 * The host and the path (decoded: `%20` is a space) of the web address [address], either null when it has none, or null
 * altogether when [address] isn't an address at all.
 */
fun webHostAndPath(address: String): Pair<String?, String?>? {
    if (address.any { it in NOT_IN_ADDRESSES || it.isISOControl() }) return null
    val match = ADDRESS.find(address) ?: return null to address.substringBefore('?').substringBefore('#')
    val host = match.groupValues[1].substringAfterLast('@').substringBefore(':').ifEmpty { null }
    val path = decoded(match.groupValues[2]) ?: return null
    return host to path
}

/** [text] with each %XX as the byte it stands for, read as UTF-8; null when a % has no two hex digits after it. */
private fun decoded(text: String): String? {
    if ('%' !in text) return text
    val bytes = text.encodeToByteArray()
    val out = ByteArray(bytes.size)
    var size = 0
    var at = 0
    while (at < bytes.size) {
        if (bytes[at] == '%'.code.toByte()) {
            out[size++] = hexByte(bytes, at + 1) ?: return null
            at += ESCAPE
        } else {
            out[size++] = bytes[at++]
        }
    }
    return out.decodeToString(endIndex = size)
}

/** The byte the two hex digits at [at] in [text] write, or null when they aren't there. */
private fun hexByte(text: ByteArray, at: Int): Byte? {
    val high = text.getOrNull(at)?.toInt()?.toChar()?.digitToIntOrNull(HEX) ?: return null
    val low = text.getOrNull(at + 1)?.toInt()?.toChar()?.digitToIntOrNull(HEX) ?: return null
    return (high * HEX + low).toByte()
}

private const val HEX = 16

/** How many characters an escaped byte is: % and its two digits. */
private const val ESCAPE = 3
