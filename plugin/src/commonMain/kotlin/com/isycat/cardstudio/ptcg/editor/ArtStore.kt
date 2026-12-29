package com.isycat.cardstudio.ptcg.editor

import com.isycat.cardstudio.kit.editor.PictureStore
import com.isycat.cardstudio.kit.pictures.SiteLoading
import com.isycat.cardstudio.ptcg.model.ArtLayer
import com.isycat.cardstudio.ptcg.model.CardCodec
import com.isycat.cardstudio.ptcg.model.Pokedex
import com.isycat.cardstudio.ptcg.model.PtcgCard
import com.isycat.cardstudio.ptcg.render.AssetPack
import com.isycat.cardstudio.ptcg.render.layout.ImageSource
import kotlinx.coroutines.CoroutineScope
import toolkit.files.FileStore
import org.jetbrains.skia.Image as SkiaImage

/**
 * Every picture a card draws, as the renderer asks for them ([ImageSource]): the card's own by their
 * [ArtLayer.source] (see [PictureStore]), the design's own from the asset [pack], and a Pokémon's official artwork
 * ([PokemonArt]) by its [Pokedex] source.
 */
class ArtStore(val pack: AssetPack, private val pokemon: PokemonArt, files: FileStore, scope: CoroutineScope) :
    PictureStore<PtcgCard>(CardCodec, files, scope),
    ImageSource {
    override fun image(src: String): SkiaImage? = picture(src)

    // A web address the pack has a picture for is the pack's.
    override fun isWeb(src: String): Boolean = super.isWeb(src) && pack.packPath(src) == null

    override fun own(src: String): SkiaImage? = if (src.startsWith(Pokedex.PREFIX)) pokemonImage(src) else pack.image(src)

    /** A Pokémon's official artwork ([PokemonArt]): kept from before, or null while it's fetched (once). */
    private fun pokemonImage(src: String): SkiaImage? {
        val entry = Pokedex.ofSource(src) ?: return null
        return fetched(src, cached = { pokemon.cached(entry) }) { pokemon.load(entry) }
    }

    /**
     * True when [source] can be read again: a file or a web address. A pasted picture has nowhere to come from until
     * the card is saved, and the pack's pictures and the Pokémon artwork don't change.
     */
    override fun canReload(source: String): Boolean =
        super.canReload(source) && !source.startsWith(Pokedex.PREFIX) && (CardCodec.isFile(source) || isWeb(source))

    /**
     * What [draw] makes of [card] with every picture it has: its own are read first, and it's drawn again until no design
     * picture is still on its way.
     */
    suspend fun <T> withAll(card: PtcgCard, draw: suspend () -> T): T {
        load((sources(card) + listOfNotNull(card.evolvesFromPicture?.source)).distinct())
        var drawn = draw()
        while (SiteLoading.needed(pack::awaitFetches)) drawn = draw()
        return drawn
    }

    override fun rename(card: PtcgCard, renames: Map<String, String>): PtcgCard {
        fun ArtLayer.renamed() = renames[source]?.let { copy(source = it) } ?: this
        return card.copy(art = card.art.map { it.renamed() }, evolvesFromArt = card.evolvesFromArt?.renamed())
    }

    override fun sources(card: PtcgCard): List<String> = card.art.map { it.source } + listOfNotNull(card.evolvesFromArt?.source)
}
