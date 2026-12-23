// The plugin: the card editor, built for the desktop as ptcg.csplugin (the editor microapp, with the model, renderer and
// asset pack inside it) and for the browser as the generator the web app compiles in.
// `gradlew :plugin:run` opens the editor in a window of its own, with a stand-in for cardSTUDIO, for working on it;
// `gradlew :plugin:screenshots` renders its screens to build/screenshots for review. The card plugins' shared build
// sets up the rest: the kit, cardSTUDIO's API, the .csplugin, the tests and both tasks.
plugins {
    id("com.isycat.cardstudio.card-plugin-multiplatform")
}

group = "com.isycat.cardstudio.ptcg"

cardPlugin {
    name = "ptcg"
    devMain = "com.isycat.cardstudio.ptcg.DevMainKt"
}

kotlin {
    sourceSets {
        commonMain.dependencies {
            implementation(project(":model"))
            implementation(project(":render"))
        }
    }
}
