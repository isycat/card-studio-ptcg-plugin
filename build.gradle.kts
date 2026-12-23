// card-studio-ptcg-plugin: a cardSTUDIO plugin that designs Pokémon TCG cards. :model is the card and its files,
// :render draws a card from the asset pack, and :plugin is the editor microapp, built as ptcg.csplugin.

// The same lint as cardSTUDIO, from the card plugins' shared build: ktlint for formatting (.editorconfig), detekt for
// code smells (config/detekt/detekt.yml). Both run as part of `check`.
plugins {
    id("com.isycat.cardstudio.lint")
}
