package com.isycat.cardstudio.ptcg.render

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
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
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
 * packs), it's fetched and decoded in the background ([decodePicture]): null until it's ready, when [arrivals] goes up,
 * so the card can be drawn again.
 */
class AssetPack(roots: List<Root>, private val remote: Remote? = null, cacheBytes: Long = CACHE_BYTES) {
    /** Somewhere the pack's files are: a folder, or the plugin's own resources. */
    fun interface Root {
        fun read(path: String): ByteArray?

        /** The picture at [path], decoded; a root that draws its pictures itself hands them over without a file between. */
        fun picture(path: String): SkiaImage? = read(path)?.let(::rasterOf)
    }

    /** Somewhere the pack's files are fetched from, taking a while: the web app's packs. */
    fun interface Remote {
        /** Fetches the file at [path] in the background, and hands it to [arrived] (null when there's none). */
        fun fetch(path: String, arrived: (PictureFile?) -> Unit)
    }

    private val cache = PictureCache(cacheBytes)

    /** How many bytes of pixels the pictures kept hold. */
    val cachedBytes: Long get() = cache.bytes

    // The pictures the remote is fetching, by their pack paths.
    private val fetching = concurrentSet<String>()

    private val changes = MutableStateFlow(0)

    /** Goes up whenever a picture the [remote] fetched arrives, and when the pack reads from somewhere else ([use]). */
    val arrivals: StateFlow<Int> = changes.asStateFlow()

    @Volatile
    private var roots: List<Root> = roots

    @Volatile
    private var libraryIndex: Map<String, String>? = null

    private val library: Map<String, String>
        get() = libraryIndex ?: libraryOf(read(LIBRARY_INDEX)).also { libraryIndex = it }

    private fun libraryOf(index: ByteArray?): Map<String, String> = index?.decodeToString()?.lines().orEmpty()
        .filter { it.isNotBlank() && !it.startsWith("#") }
        .mapNotNull { line -> line.split('\t').takeIf { it.size >= 2 }?.let { it[0] to it[1] } }
        .toMap()

    /** Reads from [roots] from now on, as when the pack's folder moves, forgetting every picture read so far. */
    fun use(roots: List<Root>) {
        this.roots = roots
        libraryIndex = null
        cache.clear()
        changes.update { it + 1 }
    }

    /** Reads the library's index, from the [remote] where only it has one. Before that, its pictures aren't known. */
    suspend fun loadIndex() {
        libraryIndex = libraryOf(load(LIBRARY_INDEX))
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

    /** The pack's pictures alone, for a card with none of its own. */
    fun images(): ImageSource = object : ImageSource {
        override fun image(src: String): SkiaImage? = this@AssetPack.image(src)

        override fun pending(src: String): Boolean = isFetching(src)
    }

    /** The pack's picture that [src] names, or null when it names none (yet, while the [remote] fetches it). */
    fun image(src: String): SkiaImage? {
        val path = packPath(src) ?: return null
        return if (remote != null) remoteImage(path, remote) else cache.getOrPut(path) { picture(path) }
    }

    /** [image], waiting for the [remote] to fetch it if it has to. */
    suspend fun arrivedImage(src: String): SkiaImage? = image(src) ?: run {
        changes.first { !isFetching(src) }
        image(src)
    }

    /** Whether [src]'s picture is being fetched, so it isn't missing, just not here yet. */
    fun isFetching(src: String): Boolean = packPath(src)?.let { it in fetching } == true

    /** Waits until no picture is being fetched, and says whether any was. */
    suspend fun awaitFetches(): Boolean {
        if (fetching.isEmpty()) return false
        changes.first { fetching.isEmpty() }
        return true
    }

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
        changes.update { it + 1 }
    }

    companion object {
        const val CDN_HOST = "cdn.customcardmaker.net"
        const val LIBRARY_INDEX = "library.tsv"

        /** How many bytes of pixels a pack keeps by default: about five frames' layers at four times the size. */
        const val CACHE_BYTES = PictureCache.DEFAULT_LIMIT
    }
}
