// Draws a card: its frame, artwork, text and icons, from the asset pack, at any size. The editor's preview and the
// exported layers are both drawn here, so what's seen is what's printed. Built for the desktop (jvm) and the browser
// (wasmJs); the tools that prepare the asset pack are the desktop's (jvmMain).
plugins {
    kotlin("multiplatform")
    id("org.jetbrains.compose")
    kotlin("plugin.compose")
    kotlin("plugin.serialization")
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
        sourceSets.wasmJsMain.dependencies {
            api(compose.runtime)
            api(compose.ui)
        }
    }

    sourceSets {
        commonMain.dependencies {
            api(project(":model"))
            // The shell provides Compose: cardSTUDIO when it loads the plugin, the web app it's compiled into.
            compileOnly(compose.runtime)
            compileOnly(compose.ui)
            implementation("com.charleskorn.kaml:kaml:0.104.0")
            implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.12.0")
        }
        jvmMain.dependencies {
            compileOnly(compose.desktop.currentOs)
        }
        jvmTest.dependencies {
            implementation(compose.desktop.currentOs)
            implementation(kotlin("test"))
        }
        // The example cards the importers are tested with are drawn here too.
        jvmTest.get().resources.srcDir("../model/src/jvmTest/resources")
    }
}

tasks.named<Test>("jvmTest") {
    useJUnitPlatform()
    maxHeapSize = "2g"
    // The unit tests draw without the real frames, whatever the machine has.
    environment("PTCG_ASSETS", "")
}
