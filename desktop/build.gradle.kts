import org.jetbrains.compose.desktop.application.dsl.TargetFormat

plugins {
    id("org.jetbrains.kotlin.jvm")
    id("org.jetbrains.kotlin.plugin.compose")
    id("org.jetbrains.kotlin.plugin.serialization")
    id("org.jetbrains.compose")
}

kotlin {
    jvmToolchain(17)
    // The phone app's core (tasks, XP, streaks, focus, badges, countdowns) is shared as-is.
    sourceSets["main"].kotlin.srcDir("../app/src/main/java/com/prismtechbd/leveluptodo/data")
}

sourceSets["main"].java.exclude("**/Store.kt", "**/Backups.kt")
tasks.withType<org.jetbrains.kotlin.gradle.tasks.KotlinCompile>().configureEach {
    exclude("**/data/Store.kt", "**/data/Backups.kt")
    exclude { it.file.name == "Store.kt" || it.file.name == "Backups.kt" }
}

dependencies {
    implementation(compose.desktop.currentOs)
    implementation(compose.material3)
    implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.7.3")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-swing:1.8.1")
}

compose.desktop {
    application {
        mainClass = "com.prismtechbd.leveluptodo.pc.MainKt"
        nativeDistributions {
            targetFormats(TargetFormat.Exe)
            packageName = "Level Up To-Do"
            packageVersion = "1.0.0"
            description = "Level Up To-Do for Windows"
            vendor = "PrismTechBD"
            modules("jdk.unsupported", "java.naming")
            windows {
                iconFile.set(project.file("icon.ico"))
                menuGroup = "Level Up To-Do"
                shortcut = true
                menu = true
                perUserInstall = true
                dirChooser = false
                upgradeUuid = "7b0c2f9e-4d1a-4e57-9a63-2f5b8c1d7e40"
            }
        }
    }
}
