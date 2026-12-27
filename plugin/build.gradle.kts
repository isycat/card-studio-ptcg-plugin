// The plugin: the Pokémon card editor and card files (PokemonModule), for a program built on the editor module host. The
// card plugins' shared build sets up the rest: the kit, the platforms and the tests.
plugins {
    id("com.isycat.cardstudio.card-plugin-multiplatform")
}

group = "com.isycat.cardstudio.ptcg"

kotlin {
    sourceSets {
        commonMain.dependencies {
            implementation(project(":model"))
            implementation(project(":render"))
        }
    }
}
