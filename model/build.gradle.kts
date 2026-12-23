import com.isycat.cardstudio.gradle.CARD_STUDIO

// The card: its model, the .ptcgcard file, the inline icon markup, the typed weakness/resistance/damage values, and
// importers for cards other card makers saved. No Compose, so it's quick to test. Built for the desktop (jvm) and the
// browser (wasmJs).
plugins {
    kotlin("multiplatform")
    kotlin("plugin.serialization")
    // The bundle of fonts, symbols and card designs, kept out of git (basics.txt).
    id("com.isycat.cardstudio.basics")
    id("com.isycat.cardstudio.publish")
}

group = "com.isycat.cardstudio.ptcg"

kotlin {
    jvmToolchain(21)
    compilerOptions {
        freeCompilerArgs.add("-Xexpect-actual-classes")
    }
    jvm()
    // The browser target only in the web app's build, which includes this one, or with -Pbrowser, to publish it (cardSTUDIO's README).
    if (gradle.parent != null || hasProperty("browser")) {
        @OptIn(org.jetbrains.kotlin.gradle.ExperimentalWasmDsl::class)
        wasmJs {
            browser {
                testTask { enabled = false }
            }
        }
    }

    sourceSets {
        commonMain.dependencies {
            // The icon markup and files the card plugins share: cardSTUDIO's module, bundled into the plugin like layered-export.
            api("com.isycat.cardstudio:kit-model:$CARD_STUDIO")
            // The same YAML library and serialization runtime cardSTUDIO uses for .cshproj files.
            api("org.jetbrains.kotlinx:kotlinx-serialization-core:1.12.0")
            implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.12.0")
            implementation("com.charleskorn.kaml:kaml:0.104.0")
        }
        jvmTest.dependencies {
            implementation(kotlin("test"))
        }
    }
}

tasks.named<Test>("jvmTest") {
    useJUnitPlatform()
}
