package com.isycat.cardstudio.ptcg.plugin

import com.isycat.editormodule.extension.EditorExtension
import com.isycat.editormodule.extension.EditorExtensionHost
import com.isycat.editormodule.extension.EditorModuleApi

/** The Pokémon card maker, for a program to add to its modules: it opens `.ptcgcard` files ([cards]) in tabs. */
class PokemonModule : EditorExtension {
    /** The card files, for the program to print as well. */
    val cards = PokemonCards()

    override val id = PokemonCards.ID
    override val name = "Pokémon cards"
    override val apiVersion = EditorModuleApi.VERSION

    override fun install(host: EditorExtensionHost) = host.files(cards)
}
