import com.isycat.cardstudio.gradle.COMPOSE
import com.isycat.cardstudio.gradle.SKIKO_RUNTIME
import com.isycat.cardstudio.gradle.cardTargets

// Draws a card: its frame, artwork, text and icons, from the asset pack, at any size. The editor's preview and the
// exported layers are both drawn here, so what's seen is what's printed. The tools that prepare the asset pack run on
// the JVM (jvmMain).
plugins {
    kotlin("multiplatform")
    kotlin("plugin.compose")
    kotlin("plugin.serialization")
    id("com.isycat.cardstudio.publish")
}

group = "com.isycat.cardstudio.ptcg"

cardTargets()

kotlin {
    sourceSets {
        commonMain.dependencies {
            api(project(":model"))
            api("com.isycat.compose:ui:$COMPOSE")
            implementation("com.charleskorn.kaml:kaml:0.104.0")
            implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.12.0")
        }
        commonTest.dependencies {
            implementation(kotlin("test"))
        }
        jvmTest.dependencies {
            runtimeOnly(SKIKO_RUNTIME)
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
