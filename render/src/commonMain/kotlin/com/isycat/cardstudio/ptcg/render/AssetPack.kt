package com.isycat.cardstudio.ptcg.render

import com.isycat.cardstudio.kit.io.LocalFile
import com.isycat.cardstudio.kit.io.canonicalPath
import com.isycat.cardstudio.kit.io.isAbsolutePath
import com.isycat.cardstudio.kit.io.isFile
import com.isycat.cardstudio.kit.io.localFile
import com.isycat.cardstudio.kit.io.readBytes
import com.isycat.cardstudio.kit.pictures.PictureCache
import com.isycat.cardstudio.kit.pictures.PictureFile
import com.isycat.cardstudio.kit.pictures.decodePicture
import com.isycat.cardstudio.kit.pictures.rasterOf
import com.isycat.cardstudio.kit.platform.concurrentSet
import com.isycat.cardstudio.ptcg.model.Effects
import com.isycat.cardstudio.ptcg.model.Pokedex
import com.isycat.cardstudio.ptcg.model.webHostAndPath
import com.isycat.cardstudio.ptcg.render.layout.CardViewer
import com.isycat.cardstudio.ptcg.render.layout.ImageSource
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlin.concurrent.Volatile
import kotlin.coroutines.resume
import kotlin.coroutines.suspendCoroutine
import org.jetbrains.skia.Image as SkiaImage

/**
 * Where card pictures come from. The designs name theirs by their picture server's addresses
 * (`https://<host>/web/…/assets/cards/…png`); [roots] hold copies under the same path
 * (`<host>/web/…`), first root first, so a folder of better pictures put before the ripped pack
 * replaces just those. The era marks are `library:<id>`, found through the pack's `library.tsv` (id, then its path), and
 * the overlays `effect:<id>` ([Effects]), and our own pictures `pack:<path>`.
 * Anything else is a card's own picture: a file, relative to the card's folder when it isn't absolute.
 *
 * Every picture is decoded once, into its pixels, and kept while it's among those used last, up to [cacheBytes] of
 * pixels ([PictureCache]): drawn from an encoded file, Skia decodes it again whenever its own cache has let it go,
 * which a frame's three layers at four times the size (some 50 MB each) do on every draw. One that isn't found is
 * null, and the card is drawn without it. Where the roots don't have a picture and there's a [remote] (the web app's
 * site), it's fetched and decoded in the background ([decodePicture]): null until it's ready, when [onArrival] is told,
 * so the card can be drawn again.
 */
class AssetPack(roots: List<Root>, private val remote: Remote? = null, cacheBytes: Long = CACHE_BYTES) {
    /** Somewhere the pack's files are: a folder, or the plugin's own resources. */
    fun interface Root {
        fun read(path: String): ByteArray?

        /** The picture at [path], decoded; a root that draws its pictures itself hands them over without a file between. */
        fun picture(path: String): SkiaImage? = read(path)?.let(::rasterOf)
    }

    /** Somewhere the pack's files are fetched from, taking a while: the web app's site. */
    fun interface Remote {
        /** Fetches the file at [path] in the background, and hands it to [arrived] (null when there's none). */
        fun fetch(path: String, arrived: (PictureFile?) -> Unit)
    }

    private val cache = PictureCache(cacheBytes)

    /** How many bytes of pixels the pictures kept hold. */
    val cachedBytes: Long get() = cache.bytes

    // The pictures the remote is fetching, by their pack paths.
    private val fetching = concurrentSet<String>()

    // How many pictures the remote has fetched.
    private val arrivals = MutableStateFlow(0)

    /** Told whenever a picture the remote fetched arrives. */
    var onArrival: () -> Unit = {}

    @Volatile
    private var roots: List<Root> = roots

    @Volatile
    private var libraryIndex: Map<String, String>? = null

    private val library: Map<String, String>
        get() = libraryIndex ?: readLibrary().also { libraryIndex = it }

    private fun readLibrary(): Map<String, String> = read(LIBRARY_INDEX)?.decodeToString()?.lines().orEmpty()
        .filter { it.isNotBlank() && !it.startsWith("#") }
        .mapNotNull { line -> line.split('\t').takeIf { it.size >= 2 }?.let { it[0] to it[1] } }
        .toMap()

    /** Reads from [roots] from now on, as when the pack's folder moves, forgetting every picture read so far. */
    fun use(roots: List<Root>) {
        this.roots = roots
        libraryIndex = null
        cache.clear()
    }

    /** The file at [path] in the pack, from the first root that has it. */
    fun read(path: String): ByteArray? = roots.firstNotNullOfOrNull { root -> runCatching { root.read(path) }.getOrNull() }

    // The picture at [path] in the pack, from the first root that has it.
    private fun picture(path: String): SkiaImage? = roots.firstNotNullOfOrNull { root -> runCatching { root.picture(path) }.getOrNull() }

    /** The file at [path] in the pack, from the first root that has it, or else fetched by the [remote]. */
    suspend fun load(path: String): ByteArray? = read(path) ?: remote?.let { remote ->
        suspendCoroutine { done -> remote.fetch(path) { done.resume(it?.bytes) } }
    }

    /** The pack path for a design picture's address or library id, or null for a card's own picture. */
    fun packPath(src: String): String? = when {
        src.startsWith(CardViewer.LIBRARY) -> library[src.removePrefix(CardViewer.LIBRARY)]?.let { "$CDN_HOST/$it" }
        src.startsWith(CardViewer.PACK) -> src.removePrefix(CardViewer.PACK)
        src.startsWith(Effects.PREFIX) -> Effects.of(src)?.path
        src.startsWith("https://") || src.startsWith("http://") ->
            webHostAndPath(src)?.takeIf { it.first == CDN_HOST }?.let { "$CDN_HOST${it.second}" }
        else -> null
    }

    /** Pictures for one card, with its own pictures read relative to [cardDir]. */
    fun images(cardDir: LocalFile? = null): ImageSource = object : ImageSource {
        override fun image(src: String): SkiaImage? = image(src, cardDir)

        override fun pending(src: String): Boolean = isFetching(src)
    }

    /** The picture [src] names, or null when nothing has it (yet, while the [remote] fetches it). */
    fun image(src: String, cardDir: LocalFile? = null): SkiaImage? {
        val pack = packPath(src)
        val key = pack ?: localKey(src, cardDir) ?: src
        if (pack != null && remote != null) return remoteImage(pack, remote)
        return cache.getOrPut(key) {
            if (pack != null) picture(pack) else localFile(src, cardDir)?.takeIf { it.isFile }?.readBytes()?.let(::rasterOf)
        }
    }

    /** [image], waiting for the [remote] to fetch it if it has to. */
    suspend fun arrivedImage(src: String): SkiaImage? = image(src) ?: run {
        arrivals.first { !isFetching(src) }
        image(src)
    }

    /** Whether [src]'s picture is being fetched, so it isn't missing, just not here yet. */
    fun isFetching(src: String): Boolean = packPath(src)?.let { it in fetching } == true

    // A picture the roots have, or else one the remote fetches once, in the background.
    private fun remoteImage(path: String, remote: Remote): SkiaImage? {
        cache[path]?.let { return it.image }
        picture(path)?.let { picture -> return cache.getOrPut(path) { picture } }
        if (fetching.add(path)) {
            remote.fetch(path) { file ->
                // Decoded away from the UI thread where the platform can (the browser's worker), then drawn.
                if (file == null) arrived(path, null) else decodePicture(file) { arrived(path, it) }
            }
        }
        return null
    }

    private fun arrived(path: String, image: SkiaImage?) {
        cache.put(path, image)
        fetching.remove(path)
        arrivals.update { it + 1 }
        onArrival()
    }

    /** Forgets [src] (a card's own picture that changed on disk), so it's read again. */
    fun forget(src: String, cardDir: LocalFile? = null) {
        cache.remove(packPath(src) ?: localKey(src, cardDir) ?: src)
    }

    // A card's own picture is kept by its file's canonical path, when the system takes [src] as a file name at all.
    private fun localKey(src: String, cardDir: LocalFile?): String? = localFile(src, cardDir)?.let(::canonicalPath)

    private fun localFile(src: String, cardDir: LocalFile?): LocalFile? {
        // An era mark the library doesn't list isn't a card's own picture either, nor is a Pokémon's official artwork
        // (`pokemon:…`, which the editor fetches), and `library:…` or `pokemon:…` isn't a file name Windows accepts:
        // asking for its canonical path throws.
        val named = listOf(CardViewer.LIBRARY, CardViewer.PACK, Effects.PREFIX, Pokedex.PREFIX)
        if (src.contains("://") || named.any { src.startsWith(it) }) return null
        return if (isAbsolutePath(src) || cardDir == null) localFile(src) else localFile(cardDir, src)
    }

    companion object {
        const val CDN_HOST = "cdn.customcardmaker.net"
        const val LIBRARY_INDEX = "library.tsv"

        /** How many bytes of pixels a pack keeps by default: about five frames' layers at four times the size. */
        const val CACHE_BYTES = PictureCache.DEFAULT_LIMIT
    }
}
