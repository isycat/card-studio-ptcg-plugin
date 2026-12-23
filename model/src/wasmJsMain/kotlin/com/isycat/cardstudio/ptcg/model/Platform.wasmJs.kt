@file:OptIn(ExperimentalWasmJsInterop::class)
@file:Suppress("UnusedParameter") // The JavaScript calls use their parameters, which detekt can't see.

package com.isycat.cardstudio.ptcg.model

import kotlin.io.encoding.Base64

internal actual fun decomposed(text: String): String = normalizeNfd(text)

private fun normalizeNfd(text: String): String = js("text.normalize('NFD')")

private val base64 = Base64.withPadding(Base64.PaddingOption.PRESENT_OPTIONAL)

internal actual fun decodeBase64(text: String): ByteArray? = runCatching { base64.decode(text) }.getOrNull()

// What java.net.URI refuses in an address.
private const val NOT_IN_ADDRESSES = " \"<>"

private val ADDRESS = Regex("""^[A-Za-z][A-Za-z0-9+.-]*://([^/?#]*)([^?#]*)""")

actual fun webHostAndPath(address: String): Pair<String?, String?>? {
    if (address.any { it in NOT_IN_ADDRESSES }) return null
    val match = ADDRESS.find(address) ?: return null to address.substringBefore('?').substringBefore('#')
    val host = match.groupValues[1].substringAfterLast('@').substringBefore(':').ifEmpty { null }
    val path = runCatching { decodeUriComponent(match.groupValues[2]) }.getOrNull() ?: return null
    return host to path
}

private fun decodeUriComponent(text: String): String = js("decodeURIComponent(text)")
